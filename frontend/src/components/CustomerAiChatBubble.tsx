import { useEffect, useState } from 'react';
import { Bot, MessageCircle, Minus, RotateCcw, X } from 'lucide-react';
import { ChatPage } from '../pages/chat';

export function CustomerAiChatBubble({ guest = false }: { guest?: boolean }) {
  const [open, setOpen] = useState(false);
  const [conversation, setConversation] = useState(0);
  useEffect(() => {
    if (!open) return;
    const escape = (event: KeyboardEvent) => { if (event.key === 'Escape') setOpen(false); };
    window.addEventListener('keydown', escape);
    return () => window.removeEventListener('keydown', escape);
  }, [open]);
  return <>
    <button type="button" className={`customer-chat-fab${open ? ' is-open' : ''}`} title="Hỗ trợ SmartPark" aria-label="Mở trợ lý SmartPark" aria-expanded={open} onClick={() => setOpen(true)}>
      <MessageCircle size={22} strokeWidth={2} /><span>Hỗ trợ</span>
    </button>
    {open && <div className="chat-drawer-shell" role="dialog" aria-modal="false" aria-label="Trợ lý SmartPark">
      <section className="chat-drawer-panel">
        <header className="chat-drawer-header">
          <span className="chat-drawer-avatar" aria-hidden="true"><Bot size={20}/></span>
          <div className="chat-drawer-identity"><strong>Trợ lý SmartPark</strong><p><span className="chat-status-dot"/>Sẵn sàng hỗ trợ</p></div>
          <div className="chat-drawer-actions">
            <button className="btn btn-ghost btn-icon" aria-label="Bắt đầu cuộc trò chuyện mới" onClick={() => setConversation(value => value + 1)}><RotateCcw size={17}/></button>
            <button className="btn btn-ghost btn-icon" aria-label="Thu nhỏ chat" onClick={() => setOpen(false)}><Minus size={18}/></button>
            <button className="btn btn-ghost btn-icon" aria-label="Đóng chat" onClick={() => setOpen(false)}><X size={18}/></button>
          </div>
        </header>
        <ChatPage key={conversation} mode="CUSTOMER" guest={guest} compact />
      </section>
    </div>}
  </>;
}
