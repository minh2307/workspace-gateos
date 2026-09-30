import { useCallback, useEffect, useRef, useState } from 'react';
import { Bot, CircleStop, MessageCircle, RefreshCw, Send, Sparkles } from 'lucide-react';
import { chatService } from '../../services/otherServices';
import { ConfirmModal, EmptyState } from '../../components/common';
import { InvalidChatResponseError, normalizeChatResponse } from '../../features/chat/normalizeChatResponse';
import type { AppError, ChatMessage, ChatMode, ChatSession, ChatSource } from '../../types';
import toast from 'react-hot-toast';

function id() {
  return globalThis.crypto?.randomUUID?.() || String(Date.now() + Math.random());
}

const AI_ERROR_MESSAGES: Record<string, string> = {
  AI_CONFIG_MISSING: 'Cấu hình AI chưa đầy đủ. Vui lòng liên hệ quản trị viên.',
  AI_AUTHENTICATION_FAILED: 'Dịch vụ AI từ chối cấu hình backend.',
  AI_MODEL_NOT_FOUND: 'Model AI đang cấu hình không khả dụng.',
  AI_RATE_LIMITED: 'Dịch vụ AI đã đạt giới hạn lượt gọi. Vui lòng thử lại sau.',
  AI_PROVIDER_TIMEOUT: 'Trợ lý phản hồi quá thời gian cho phép. Vui lòng thử lại.',
  AI_PROVIDER_UNAVAILABLE: 'Trợ lý AI tạm thời không khả dụng. Vui lòng thử lại sau.',
  OLLAMA_UNAVAILABLE: 'Trợ lý AI cục bộ đang tạm thời không khả dụng. Vui lòng thử lại sau.',
  EMPTY_AI_RESPONSE: 'Trợ lý chưa tạo được câu trả lời. Vui lòng thử lại.',
  AI_INVALID_RESPONSE: 'Trợ lý trả về dữ liệu không hợp lệ. Vui lòng thử lại.',
  KNOWLEDGE_BASE_UNAVAILABLE: 'Kho tri thức tạm thời không khả dụng.',
  ANALYTICS_CONTEXT_UNAVAILABLE: 'Nguồn dữ liệu Analytics tạm thời không khả dụng.',
};

function chatError(exception: unknown): AppError {
  if (exception instanceof InvalidChatResponseError) {
    return { code: exception.code, message: exception.message, retryable: true };
  }
  const error = exception as Partial<AppError>;
  const code = typeof error?.code === 'string' ? error.code : undefined;
  return {
    code,
    message: (code && AI_ERROR_MESSAGES[code])
      || (typeof error?.message === 'string' && error.message.trim() ? error.message : 'Trợ lý AI hiện không khả dụng.'),
    retryable: error?.retryable !== false,
    provider: typeof error?.provider === 'string' ? error.provider : undefined,
  };
}

function citationLabel(citation: string | ChatSource): string {
  return typeof citation === 'string' ? citation : citation.title;
}

export function ChatPage({ mode, guest = false, compact = false }: {
  mode: 'CUSTOMER' | 'ADMIN';
  guest?: boolean;
  compact?: boolean;
}) {
  const [focus, setFocus] = useState<'KNOWLEDGE' | 'ANALYTICS' | 'FORECAST'>('KNOWLEDGE');
  const [sessions, setSessions] = useState<ChatSession[]>([]);
  const [sessionCode, setSessionCode] = useState<string>();
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [clearOpen, setClearOpen] = useState(false);
  const bottom = useRef<HTMLDivElement>(null);
  const textarea = useRef<HTMLTextAreaElement>(null);
  const activeRequest = useRef<AbortController | null>(null);
  const requestSequence = useRef(0);

  useEffect(() => () => activeRequest.current?.abort(), []);

  const loadHistory = useCallback(() => {
    if (guest) {
      setSessions([]);
      return Promise.resolve();
    }
    return chatService.history()
      .then(response => setSessions(Array.isArray(response?.data?.sessions) ? response.data.sessions : []))
      .catch(() => setSessions([]));
  }, [guest]);

  useEffect(() => { void loadHistory(); }, [loadHistory]);
  useEffect(() => { bottom.current?.scrollIntoView?.({ behavior: 'smooth' }); }, [messages]);
  useEffect(() => {
    if (!textarea.current) return;
    textarea.current.style.height = '0px';
    textarea.current.style.height = `${Math.min(textarea.current.scrollHeight, 128)}px`;
  }, [input]);

  const selectSession = (session: ChatSession) => {
    setSessionCode(typeof session.sessionCode === 'string' ? session.sessionCode : undefined);
    if (mode === 'ADMIN' && ['KNOWLEDGE', 'ANALYTICS', 'FORECAST'].includes(session.mode)) {
      setFocus(session.mode as 'KNOWLEDGE' | 'ANALYTICS' | 'FORECAST');
    }
    const history = Array.isArray(session.messages) ? session.messages : [];
    setMessages(history.flatMap(message => {
      if (!message || (message.role !== 'USER' && message.role !== 'ASSISTANT') || typeof message.content !== 'string') return [];
      return [{
        id: id(),
        sender: message.role,
        content: message.content,
        createdAt: typeof message.createdAt === 'string' ? message.createdAt : new Date().toISOString(),
        grounded: message.grounded === true,
        fallback: message.fallback === true,
        model: typeof message.model === 'string' ? message.model : undefined,
      } satisfies ChatMessage];
    }));
  };

  const newSession = () => {
    activeRequest.current?.abort();
    setSessionCode(undefined);
    setMessages([]);
    setInput('');
  };

  const changeAdminFocus = (value: 'KNOWLEDGE' | 'ANALYTICS' | 'FORECAST') => {
    if (value === focus) return;
    activeRequest.current?.abort();
    setSessionCode(undefined);
    setMessages([]);
    setInput('');
    setFocus(value);
  };

  const cancel = () => {
    activeRequest.current?.abort();
  };

  const send = async (questionOverride?: string) => {
    const question = (questionOverride ?? input).trim();
    if (!question || loading) return;
    const pendingId = id();
    const createdAt = new Date().toISOString();
    setMessages(current => [
      ...current,
      { id: id(), sender: 'USER', content: question, createdAt },
      { id: pendingId, sender: 'ASSISTANT', content: 'Trợ lý đang trả lời...', createdAt, state: 'loading' },
    ]);
    setInput('');
    setLoading(true);
    const sequence = ++requestSequence.current;
    const controller = new AbortController();
    activeRequest.current?.abort();
    activeRequest.current = controller;
    let completed = false;
    let firstToken = false;
    const slowTimer = window.setTimeout(() => {
      if (sequence !== requestSequence.current || firstToken) return;
      setMessages(current => current.map(message => message.id === pendingId
        ? { ...message, content: 'Mô hình local đang phản hồi chậm…', state: 'loading' }
        : message));
    }, 12_000);
    try {
      const requestMode: ChatMode = mode === 'CUSTOMER' ? 'CUSTOMER' : focus;
      await chatService.streamMessage({ question, mode: requestMode, sessionCode, guest }, {
        onStage: (_stage, message) => {
          if (sequence !== requestSequence.current || firstToken) return;
          setMessages(current => current.map(item => item.id === pendingId
            ? { ...item, content: message || 'Đang xử lý…', state: 'loading' }
            : item));
        },
        onToken: token => {
          if (sequence !== requestSequence.current || !token) return;
          firstToken = true;
          setMessages(current => current.map(item => item.id === pendingId
            ? { ...item, content: (item.state === 'loading' ? '' : item.content) + token, state: undefined }
            : item));
        },
        onComplete: raw => {
          if (sequence !== requestSequence.current) return;
          const response = normalizeChatResponse(raw);
          completed = true;
          setSessionCode(response.sessionCode || undefined);
          setMessages(current => current.map(message => message.id === pendingId ? {
            id: pendingId, sender: 'ASSISTANT', content: response.content,
            createdAt: new Date().toISOString(), grounded: response.grounded,
            provider: response.provider || undefined, model: response.model || undefined,
            citations: response.citations,
          } : message));
          void loadHistory();
        },
        onError: failure => {
          throw failure;
        },
      }, controller.signal);
      if (!completed && sequence === requestSequence.current) throw new Error('Luồng trả lời kết thúc chưa đầy đủ.');
    } catch (exception) {
      if (sequence !== requestSequence.current) return;
      const aborted = controller.signal.aborted;
      const failure = chatError(exception);
      setMessages(current => current.map(message => message.id === pendingId ? {
        id: pendingId,
        sender: 'ASSISTANT',
        content: aborted ? 'Bạn đã hủy yêu cầu. Có thể thử lại bất cứ lúc nào.' : failure.message,
        createdAt: new Date().toISOString(),
        state: 'error',
        errorCode: aborted ? 'AI_REQUEST_CANCELLED' : failure.code,
        provider: failure.provider,
        retryable: failure.retryable,
        retryQuestion: question,
      } : message));
    } finally {
      window.clearTimeout(slowTimer);
      if (sequence === requestSequence.current) {
        activeRequest.current = null;
        setLoading(false);
      }
    }
  };

  const clear = async () => {
    try {
      await chatService.clearHistory();
      setSessions([]);
      newSession();
      setClearOpen(false);
      toast.success('Đã xóa lịch sử chat.');
    } catch (exception) {
      toast.error((exception as { message?: string }).message || 'Không thể xóa lịch sử.');
    }
  };

  return <div className={`chat-layout${compact ? ' chat-layout-compact' : ''}`}>
    {!compact && !guest && <aside className="card chat-sidebar">
      <button className="btn btn-primary chat-new-button" onClick={newSession}>Chat mới</button>
      <h3 className="chat-history-title">Phiên gần đây</h3>
      {!sessions.length
        ? <p className="text-sm text-muted">Chưa có lịch sử</p>
        : sessions.map(session => <button key={session.sessionCode} className="btn btn-ghost chat-history-item" onClick={() => selectSession(session)}>{session.title}</button>)}
      {!!sessions.length && <button className="btn btn-danger btn-sm chat-clear-button" onClick={() => setClearOpen(true)}>Xóa lịch sử</button>}
    </aside>}

    <section className={`card chat-panel${compact ? ' chat-panel-compact' : ''}`}>
      {!compact && <div className="page-header chat-page-heading">
        <h1>{mode === 'CUSTOMER' ? 'Trợ lý SmartPark' : 'Trợ lý quản trị'}</h1>
        <p>{mode === 'CUSTOMER'
          ? (guest ? 'Thông tin công khai đã được xác minh.' : 'Chỉ dùng dữ liệu công khai và thông tin của tài khoản bạn.')
          : 'Trợ lý quản trị chỉ dùng context đã xác minh.'}</p>
      </div>}

      {mode === 'ADMIN' && <div className="tabs chat-mode-tabs" aria-label="Nguồn trợ lý">
        {(['KNOWLEDGE', 'ANALYTICS', 'FORECAST'] as const).map(value => <button key={value} className={`tab ${focus === value ? 'active' : ''}`} onClick={() => changeAdminFocus(value)}>{value}</button>)}
      </div>}

      {mode === 'CUSTOMER' && !messages.length && <div className="chat-welcome">
        <span className="chat-welcome-icon"><Sparkles size={18} /></span>
        <strong>Mình có thể giúp gì cho bạn?</strong>
        <p className="text-sm text-muted">Hỏi nhanh về giờ mở cửa, vé, thanh toán hoặc hoàn vé.</p>
        <div className="chat-suggestions" aria-label="Câu hỏi gợi ý">
          {['Giá vé hôm nay là bao nhiêu?', 'Khu vui chơi mở cửa lúc mấy giờ?', 'Trò chơi nào phù hợp với trẻ em?', 'Hướng dẫn tôi đặt vé'].map(question =>
            <button key={question} className="chat-suggestion" onClick={() => void send(question)}>{question}</button>)}
        </div>
      </div>}

      <div className="chat-messages" aria-live="polite">
        {!messages.length && mode === 'ADMIN' && <EmptyState icon={<MessageCircle size={34} />} title="Bắt đầu cuộc trò chuyện" message="Câu trả lời được hiển thị dưới dạng văn bản an toàn." />}
        {messages.map(message => <div key={message.id} className={`chat-row ${message.sender === 'USER' ? 'user' : 'assistant'}`}>
          {message.sender === 'ASSISTANT' && <span className="chat-avatar" aria-hidden="true"><Bot size={16} /></span>}
          <div className={`chat-bubble${message.state ? ` chat-bubble-${message.state}` : ''}`} role={message.state === 'error' ? 'alert' : undefined}>
            {message.state === 'loading' ? <p className="chat-loading"><span>{message.content}</span><span className="chat-dot"/><span className="chat-dot"/><span className="chat-dot"/></p> : <p>{message.content}</p>}
            {message.sender === 'ASSISTANT' && message.state !== 'loading' && <div className="chat-meta">
              {message.state === 'error' && message.errorCode && <span className="badge badge-danger">{message.errorCode}</span>}
              {message.grounded !== undefined && <span className={`badge ${message.grounded ? 'badge-success' : 'badge-warning'}`}>{message.grounded ? 'Đã kiểm chứng' : 'Chưa có nguồn'}</span>}
              {message.fallback && <span className="badge badge-danger">Fallback</span>}
              {message.provider && <span className="badge badge-info">{message.provider}</span>}
              {message.model && <span className="badge badge-neutral">{message.model}</span>}
              {message.citations?.map((citation, index) => <span key={`${citationLabel(citation)}-${index}`} className="badge badge-info">{citationLabel(citation)}</span>)}
            </div>}
            {message.state === 'error' && message.retryable && message.retryQuestion && <button className="chat-retry" onClick={() => void send(message.retryQuestion)}><RefreshCw size={14} /> Thử lại</button>}
          </div>
        </div>)}
        <div ref={bottom}/>
      </div>

      <div className="chat-composer">
        <label className="sr-only" htmlFor={`chat-input-${mode}-${compact ? 'compact' : 'page'}`}>Câu hỏi</label>
        <textarea
          ref={textarea}
          id={`chat-input-${mode}-${compact ? 'compact' : 'page'}`}
          className="chat-input"
          rows={1}
          maxLength={1500}
          placeholder="Nhập câu hỏi..."
          value={input}
          onChange={event => setInput(event.target.value)}
          onKeyDown={event => {
            if (event.key === 'Enter' && !event.shiftKey) {
              event.preventDefault();
              void send();
            }
          }}
        />
        {loading
          ? <button className="chat-send chat-cancel" aria-label="Hủy yêu cầu" onClick={cancel}><CircleStop size={18} /></button>
          : <button className="chat-send" aria-label="Gửi" disabled={!input.trim()} onClick={() => void send()}><Send size={18} /></button>}
      </div>
      <p className="chat-input-hint">Enter để gửi, Shift + Enter để xuống dòng · {input.length}/1500</p>
    </section>

    <ConfirmModal open={clearOpen} title="Xóa lịch sử chat" message="Xóa toàn bộ phiên chat của tài khoản này?" confirmText="Xóa lịch sử" variant="danger" onCancel={() => setClearOpen(false)} onConfirm={clear}/>
  </div>;
}
