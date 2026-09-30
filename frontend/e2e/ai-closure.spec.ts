import { expect, test, type Page } from '@playwright/test';

const password = 'E2e-Only-Password-2026!';
const evidence = '../runtime-evidence/final-closure';

type TraceEvent = { name: string; at: number; data: Record<string, unknown> };
type SseTrace = {
  url: string;
  startedAt: number;
  headersAt?: number;
  endedAt?: number;
  events: TraceEvent[];
  readError?: string;
};

async function installSseRecorder(page: Page) {
  await page.addInitScript(() => {
    const state = window as typeof window & { __sseTraces?: SseTrace[] };
    state.__sseTraces = [];
    const original = window.fetch.bind(window);
    window.fetch = async (...args) => {
      const startedAt = performance.now();
      const response = await original(...args);
      const requestUrl = typeof args[0] === 'string' ? args[0]
        : args[0] instanceof Request ? args[0].url : String(args[0]);
      if (!requestUrl.includes('/chat/stream')) return response;
      const trace: SseTrace = { url: requestUrl, startedAt, headersAt: performance.now(), events: [] };
      state.__sseTraces!.push(trace);
      const clone = response.clone();
      void (async () => {
        try {
          const reader = clone.body!.getReader();
          const decoder = new TextDecoder();
          let buffer = '';
          const consume = (block: string) => {
            let name = 'message';
            const dataLines: string[] = [];
            for (const line of block.split(/\r?\n/)) {
              if (line.startsWith('event:')) name = line.slice(6).trim();
              if (line.startsWith('data:')) dataLines.push(line.slice(5).trimStart());
            }
            if (!dataLines.length) return;
            let data: Record<string, unknown> = { raw: dataLines.join('\n') };
            try { data = JSON.parse(dataLines.join('\n')) as Record<string, unknown>; } catch { /* retain raw */ }
            trace.events.push({ name, at: performance.now(), data });
          };
          while (true) {
            const { done, value } = await reader.read();
            buffer += decoder.decode(value, { stream: !done });
            const blocks = buffer.split(/\r?\n\r?\n/);
            buffer = blocks.pop() || '';
            blocks.forEach(consume);
            if (done) break;
          }
          if (buffer.trim()) consume(buffer);
        } catch (error) {
          trace.readError = error instanceof Error ? error.name : String(error);
        } finally {
          trace.endedAt = performance.now();
        }
      })();
      return response;
    };
  });
}

async function login(page: Page, username: string) {
  await page.goto('/login');
  await page.locator('input[autocomplete="username"]').fill(username);
  await page.locator('input[autocomplete="current-password"]').fill(password);
  await page.getByRole('button', { name: 'Đăng nhập', exact: true }).click();
  await expect(page).not.toHaveURL(/\/login$/);
}

async function traceCount(page: Page) {
  return page.evaluate(() => ((window as typeof window & { __sseTraces?: SseTrace[] }).__sseTraces || []).length);
}

async function waitForEvent(page: Page, index: number, event: string, timeout = 120_000) {
  await expect.poll(() => page.evaluate(({ index, event }) => {
    const traces = (window as typeof window & { __sseTraces?: SseTrace[] }).__sseTraces || [];
    return traces[index]?.events.some(item => item.name === event) || false;
  }, { index, event }), { timeout }).toBe(true);
}

async function completedTrace(page: Page, index: number): Promise<SseTrace> {
  await waitForEvent(page, index, 'complete');
  return page.evaluate(index => {
    const traces = (window as typeof window & { __sseTraces?: SseTrace[] }).__sseTraces || [];
    return traces[index];
  }, index);
}

function summary(label: string, trace: SseTrace) {
  const firstToken = trace.events.find(event => event.name === 'token');
  const complete = trace.events.find(event => event.name === 'complete');
  return {
    label,
    firstTokenMs: firstToken ? Math.round(firstToken.at - trace.startedAt) : null,
    totalMs: complete ? Math.round(complete.at - trace.startedAt) : null,
    stages: trace.events.filter(event => event.name === 'stage').map(event => event.data.stage),
    tokenEvents: trace.events.filter(event => event.name === 'token').length,
    provider: complete?.data.provider,
    model: complete?.data.model,
    retrievedDocumentCount: Array.isArray(complete?.data.citations) ? complete?.data.citations.length : 0,
    outcome: complete ? 'SUCCESS_STREAM' : trace.readError || 'INCOMPLETE',
    sessionCode: complete?.data.sessionCode,
  };
}

async function send(page: Page, question: string, label: string) {
  const index = await traceCount(page);
  await page.getByRole('textbox', { name: 'Câu hỏi', exact: true }).fill(question);
  await page.getByRole('button', { name: 'Gửi', exact: true }).click();
  const trace = await completedTrace(page, index);
  const assistant = page.locator('.chat-row.assistant').last();
  await expect(assistant.locator('.chat-bubble')).not.toHaveClass(/chat-bubble-loading|chat-bubble-error/);
  const result = summary(label, trace);
  expect(result.tokenEvents).toBeGreaterThan(0);
  expect(result.totalMs).not.toBeNull();
  console.log(`AI_CLOSURE ${JSON.stringify(result)}`);
  return result;
}

async function cancelAndRetry(page: Page, question: string, label: string) {
  const cancelledIndex = await traceCount(page);
  await page.getByRole('textbox', { name: 'Câu hỏi', exact: true }).fill(question);
  await page.getByRole('button', { name: 'Gửi', exact: true }).click();
  await waitForEvent(page, cancelledIndex, 'stage');
  await expect(page.getByRole('button', { name: 'Hủy yêu cầu' })).toBeVisible();
  await page.getByRole('button', { name: 'Hủy yêu cầu' }).click();
  const cancelled = page.locator('.chat-row.assistant').last();
  await expect(cancelled).toContainText('AI_REQUEST_CANCELLED');
  await expect(cancelled.getByRole('button', { name: 'Thử lại' })).toBeVisible();
  const retryIndex = await traceCount(page);
  await cancelled.getByRole('button', { name: 'Thử lại' }).click();
  const trace = await completedTrace(page, retryIndex);
  await expect(page.locator('.chat-row.assistant').last().locator('.chat-bubble'))
    .not.toHaveClass(/chat-bubble-loading|chat-bubble-error/);
  const result = summary(label, trace);
  console.log(`AI_CLOSURE ${JSON.stringify({ cancelled: true, cancelTraceIndex: cancelledIndex, retry: result })}`);
  return result;
}

function captureBrowserFailures(page: Page) {
  const failures: string[] = [];
  page.on('pageerror', error => failures.push(`pageerror: ${error.message}`));
  page.on('console', message => {
    if (message.type() === 'error') failures.push(`console: ${message.text()}`);
  });
  return failures;
}

test('guest SSE exposes deterministic and real Ollama event sequences', async ({ page }) => {
  test.setTimeout(300_000);
  await installSseRecorder(page);
  const failures = captureBrowserFailures(page);
  await page.goto('/parks');
  await page.getByRole('button', { name: 'Mở trợ lý SmartPark' }).click();
  const faq = await send(page, 'SmartPark mở cửa lúc mấy giờ?', 'guest-faq');
  expect(faq.provider).toBe('deterministic');
  expect(faq.stages).toEqual(['retrieval']);
  const model = await send(page, 'Quy định tham quan và những vật dụng bị cấm ở SmartPark là gì?', 'guest-ollama');
  expect(model.provider).toBe('spring-ai-ollama');
  expect(model.stages).toEqual(['retrieval', 'model']);
  expect(model.retrievedDocumentCount).toBeGreaterThan(0);
  await page.screenshot({ path: `${evidence}/guest-streaming.png`, fullPage: true });
  expect(failures).toEqual([]);
});

test('customer persists only completed assistants and restores cancel retry session', async ({ page, request }) => {
  test.setTimeout(600_000);
  await installSseRecorder(page);
  const failures = captureBrowserFailures(page);
  await login(page, 'e2e-customer-a');
  await page.goto('/customer/chat');
  const marker = Date.now();
  const firstQuestion = `Giờ mở cửa SmartPark là khi nào? Mã kiểm tra ${marker}`;
  const faq = await send(page, firstQuestion, 'customer-faq');
  expect(faq.provider).toBe('deterministic');
  const knowledge = await send(page, 'Quy định tham quan và các vật dụng bị cấm tại SmartPark là gì?', 'customer-knowledge');
  expect(knowledge.retrievedDocumentCount).toBeGreaterThan(0);
  const outside = await send(page, 'Có dịch vụ sửa xe máy không?', 'customer-outside');
  expect(outside.provider).toBe('deterministic');
  expect(outside.model).toBe('smartpark-data-guard');
  expect(outside.retrievedDocumentCount).toBe(0);
  const retry = await cancelAndRetry(page,
    'Hãy tổng hợp chi tiết các quy định tham quan SmartPark thành ba lưu ý.', 'customer-retry');
  expect(retry.provider).toBe('spring-ai-ollama');
  const sessionCode = String(retry.sessionCode || faq.sessionCode);
  expect(sessionCode).toBeTruthy();
  await page.screenshot({ path: `${evidence}/customer-cancel-retry.png`, fullPage: true });

  const token = await page.evaluate(() => localStorage.getItem('sp_access_token'));
  const historyResponse = await request.get('http://localhost:8080/api/v1/chat/history', {
    headers: { Authorization: `Bearer ${token}` },
  });
  expect(historyResponse.ok()).toBeTruthy();
  const sessions = (await historyResponse.json()).data.sessions as Array<{
    sessionCode: string; messages: Array<{ role: string; content: string }>;
  }>;
  const persisted = sessions.find(session => session.sessionCode === sessionCode);
  expect(persisted).toBeTruthy();
  expect(persisted!.messages.filter(message => message.role === 'ASSISTANT')).toHaveLength(4);
  expect(persisted!.messages.filter(message => message.role === 'ASSISTANT')
    .some(message => message.content.includes('Bạn đã hủy yêu cầu'))).toBe(false);

  await page.reload();
  await page.getByRole('button', { name: firstQuestion, exact: true }).click();
  await expect(page.locator('.chat-row.assistant')).toHaveCount(4);
  await page.screenshot({ path: `${evidence}/customer-restored-history.png`, fullPage: true });
  expect(failures).toEqual([]);
});

test('admin keeps knowledge and analytics contexts isolated with cancel retry', async ({ page, request }) => {
  test.setTimeout(600_000);
  await installSseRecorder(page);
  const failures = captureBrowserFailures(page);
  await login(page, 'e2e-admin');
  await page.goto('/admin/chat');
  const marker = Date.now();
  const firstQuestion = `Quy định hoàn vé SmartPark là gì? Mã kiểm tra ${marker}`;
  const knowledge = await send(page, firstQuestion, 'admin-knowledge');
  expect(knowledge.provider).toBe('deterministic');
  await page.getByRole('button', { name: 'ANALYTICS', exact: true }).click();
  await expect(page.locator('.chat-row')).toHaveCount(0);
  const analyticsQuestion = `Doanh thu và lượng khách tháng này theo dữ liệu analytics là bao nhiêu? Mã ${marker}`;
  const analytics = await send(page, analyticsQuestion, 'admin-analytics');
  expect(analytics.provider).toBe('spring-ai-ollama');
  const analyticsTrace = await page.evaluate(() => {
    const traces = (window as typeof window & { __sseTraces?: SseTrace[] }).__sseTraces || [];
    return traces[traces.length - 1];
  });
  const complete = analyticsTrace.events.find(event => event.name === 'complete');
  const citations = (complete?.data.citations || []) as string[];
  expect(citations.some(value => value.startsWith('ANALYTICS:'))).toBe(true);
  expect(citations.some(value => value.startsWith('BUSINESS:'))).toBe(false);

  const retry = await cancelAndRetry(page,
    'Phân tích chi tiết xu hướng doanh thu theo dữ liệu analytics hiện có.', 'admin-retry');
  expect(retry.provider).toBe('spring-ai-ollama');
  const sessionCode = String(retry.sessionCode || analytics.sessionCode);
  await page.screenshot({ path: `${evidence}/admin-analytics-cancel-retry.png`, fullPage: true });

  const token = await page.evaluate(() => localStorage.getItem('sp_access_token'));
  const historyResponse = await request.get('http://localhost:8080/api/v1/chat/history', {
    headers: { Authorization: `Bearer ${token}` },
  });
  expect(historyResponse.ok()).toBeTruthy();
  const sessions = (await historyResponse.json()).data.sessions as Array<{
    sessionCode: string; messages: Array<{ role: string; content: string }>;
  }>;
  const persisted = sessions.find(session => session.sessionCode === sessionCode);
  expect(persisted).toBeTruthy();
  expect(persisted!.messages.filter(message => message.role === 'ASSISTANT')).toHaveLength(2);
  expect(persisted!.messages.filter(message => message.role === 'ASSISTANT')
    .some(message => message.content.includes('Bạn đã hủy yêu cầu'))).toBe(false);
  const knowledgeSession = sessions.find(session => session.sessionCode === String(knowledge.sessionCode));
  expect(knowledgeSession?.messages.filter(message => message.role === 'ASSISTANT')).toHaveLength(1);

  await page.reload();
  await page.getByRole('button', { name: analyticsQuestion, exact: true }).click();
  await expect(page.locator('.chat-row.assistant')).toHaveCount(2);
  await page.screenshot({ path: `${evidence}/admin-restored-history.png`, fullPage: true });
  expect(failures).toEqual([]);
});
