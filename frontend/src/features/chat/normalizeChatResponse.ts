export interface ChatCitation {
  title: string;
  url?: string;
}

export interface NormalizedChatResponse {
  sessionCode: string | null;
  content: string;
  provider: string | null;
  model: string | null;
  grounded: boolean;
  citations: ChatCitation[];
}

export class InvalidChatResponseError extends Error {
  readonly code = 'AI_INVALID_RESPONSE';

  constructor() {
    super('Trợ lý trả về dữ liệu không hợp lệ. Vui lòng thử lại.');
    this.name = 'InvalidChatResponseError';
  }
}

function object(value: unknown): Record<string, unknown> | null {
  return value !== null && typeof value === 'object' && !Array.isArray(value)
    ? value as Record<string, unknown>
    : null;
}

function text(value: unknown): string | null {
  return typeof value === 'string' && value.trim() ? value.trim() : null;
}

function citation(value: unknown): ChatCitation | null {
  const direct = text(value);
  if (direct) return { title: direct };
  const candidate = object(value);
  if (!candidate) return null;
  const title = text(candidate.title) ?? text(candidate.label) ?? text(candidate.source);
  if (!title) return null;
  const url = text(candidate.url) ?? undefined;
  return { title, ...(url ? { url } : {}) };
}

/** Accepts the API envelope and legacy/current payload shapes, then returns one safe UI contract. */
export function normalizeChatResponse(raw: unknown): NormalizedChatResponse {
  const envelope = object(raw);
  const data = object(envelope?.data) ?? envelope;
  if (!data) throw new InvalidChatResponseError();

  const message = object(data.message);
  const content = text(data.answer) ?? text(data.content) ?? text(message?.content);
  if (!content) throw new InvalidChatResponseError();

  const rawCitations = Array.isArray(data.citations) ? data.citations : [];
  const citations = rawCitations.map(citation).filter((item): item is ChatCitation => item !== null)
    .filter((item, index, list) => list.findIndex(candidate => candidate.title === item.title && candidate.url === item.url) === index);

  return {
    sessionCode: text(data.sessionCode),
    content,
    provider: text(data.provider),
    model: text(data.model),
    grounded: data.grounded === true,
    citations,
  };
}
