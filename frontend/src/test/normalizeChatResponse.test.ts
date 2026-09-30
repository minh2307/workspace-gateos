import { describe, expect, it } from 'vitest';
import { InvalidChatResponseError, normalizeChatResponse } from '../features/chat/normalizeChatResponse';

describe('normalizeChatResponse', () => {
  it('normalizes the current API envelope and citation variants', () => {
    expect(normalizeChatResponse({ data: {
      sessionCode: ' CHAT-1 ',
      answer: ' Xin chào ',
      provider: 'spring-ai-ollama',
      model: 'qwen3:4b',
      grounded: true,
      citations: ['FAQ:1', null, { title: 'Giờ mở cửa', url: '/hours' }],
    }})).toEqual({
      sessionCode: 'CHAT-1',
      content: 'Xin chào',
      provider: 'spring-ai-ollama',
      model: 'qwen3:4b',
      grounded: true,
      citations: [{ title: 'FAQ:1' }, { title: 'Giờ mở cửa', url: '/hours' }],
    });
  });

  it('supports nested message content and defaults nullable fields', () => {
    expect(normalizeChatResponse({ data: { message: { content: 'OK' }, citations: null } }))
      .toEqual({ sessionCode: null, content: 'OK', provider: null, model: null, grounded: false, citations: [] });
  });

  it('rejects a blank or malformed response', () => {
    expect(() => normalizeChatResponse({ data: { answer: '   ' } })).toThrow(InvalidChatResponseError);
    expect(() => normalizeChatResponse(null)).toThrow(InvalidChatResponseError);
  });
});
