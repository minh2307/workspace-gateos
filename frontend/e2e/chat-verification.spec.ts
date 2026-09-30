import { expect, test, type APIRequestContext, type Page } from '@playwright/test';

const api = 'http://localhost:8080/api/v1';
const password = 'E2e-Only-Password-2026!';
const evidence = '../runtime-evidence/spring-ai-ollama';

async function login(page: Page, username: string) {
  await page.goto('/login');
  await page.locator('input[autocomplete="username"]').fill(username);
  await page.locator('input[autocomplete="current-password"]').fill(password);
  await page.getByRole('button', { name: 'Đăng nhập', exact: true }).click();
  await expect(page).not.toHaveURL(/\/login$/);
}

async function apiLogin(request: APIRequestContext, username: string) {
  const response = await request.post(`${api}/auth/login`, {
    data: { username, password, deviceId: `chat-e2e-${Date.now()}` },
  });
  expect(response.ok()).toBeTruthy();
  return (await response.json()).data.accessToken as string;
}

async function sendAndAssertRealAssistant(page: Page, question: string, endpoint: '/api/v1/chat/stream' | '/api/v1/public/chat/stream') {
  const input = page.getByRole('textbox', { name: 'Câu hỏi', exact: true });
  await input.fill(question);
  const responsePromise = page.waitForResponse(response => response.url().endsWith(endpoint)
    && response.request().method() === 'POST');
  await page.getByRole('button', { name: 'Gửi', exact: true }).click();
  const response = await responsePromise;
  expect(response.status()).toBe(200);
  expect(response.headers()['content-type']).toContain('text/event-stream');
  const stream = await response.text();
  const completed = stream.match(/event:complete\r?\ndata:(\{.*\})/);
  expect(completed, stream).not.toBeNull();
  const body = JSON.parse(completed![1]);
  expect(['deterministic', 'spring-ai-ollama']).toContain(body.provider);
  expect(['smartpark-faq', 'smartpark-data-guard', 'qwen3:4b']).toContain(body.model);
  expect(typeof body.answer).toBe('string');
  expect(body.answer.trim().length).toBeGreaterThan(0);

  const assistant = page.locator('.chat-row.assistant').last();
  await expect(assistant.locator('.chat-bubble')).not.toHaveClass(/chat-bubble-loading/, { timeout: 120_000 });
  await expect(assistant.locator('.chat-bubble')).not.toHaveClass(/chat-bubble-error/);
  await expect(assistant).toContainText(body.provider);
  await expect(assistant).toContainText(body.model);
  const rendered = (await assistant.locator('.chat-bubble > p').textContent())?.trim() || '';
  expect(rendered.length).toBeGreaterThan(0);
  expect(rendered).not.toBe('Trợ lý đang trả lời...');
  return body.sessionCode as string | null;
}

function captureBrowserFailures(page: Page) {
  const failures: string[] = [];
  page.on('pageerror', error => failures.push(`pageerror: ${error.stack || error.message}`));
  page.on('console', message => {
    if (message.type() === 'error') failures.push(`console: ${message.text()}`);
  });
  return failures;
}

test('admin receives three real Ollama messages and restores the session after reload', async ({ page }) => {
  test.setTimeout(900_000);
  const failures = captureBrowserFailures(page);
  await login(page, 'e2e-admin');
  await page.goto('/admin/chat');
  await expect(page.getByRole('heading', { name: 'Trợ lý quản trị' })).toBeVisible();
  await expect(page.getByText('Trợ lý tạm thời không thể hiển thị')).toHaveCount(0);

  const questions = [
    'Giờ mở cửa công viên là khi nào?',
    'Các loại vé đang có là gì?',
    'Hãy tóm tắt dữ liệu đã xác minh.',
  ];
  for (const question of questions) await sendAndAssertRealAssistant(page, question, '/api/v1/chat/stream');
  await page.screenshot({ path: `${evidence}/admin-chat-assistant.png`, fullPage: true });

  await page.reload();
  const restored = page.getByRole('button', { name: questions[0], exact: true }).first();
  await expect(restored).toBeVisible();
  await restored.click();
  await expect(page.locator('.chat-row.assistant')).toHaveCount(3);
  await expect(page.getByText('Trợ lý tạm thời không thể hiển thị')).toHaveCount(0);
  expect(failures).toEqual([]);
});

test('guest and authenticated customer render real Ollama content with isolated history', async ({ page, request }) => {
  test.setTimeout(1_200_000);
  const failures = captureBrowserFailures(page);
  await page.setViewportSize({ width: 375, height: 667 });
  await page.goto('/parks');
  await page.screenshot({ path: `${evidence}/customer-bubble-closed.png`, fullPage: true });
  const bubble = page.getByRole('button', { name: 'Mở trợ lý SmartPark' });
  await bubble.focus();
  await expect(bubble).toBeFocused();
  await bubble.click();
  await expect(page.getByRole('dialog', { name: 'Trợ lý SmartPark' })).toBeVisible();
  await page.screenshot({ path: `${evidence}/customer-bubble-open-mobile.png`, fullPage: true });

  const guestInput = page.getByRole('textbox', { name: 'Câu hỏi', exact: true });
  await guestInput.fill('SmartPark mở cửa lúc mấy giờ?');
  const guestResponse = page.waitForResponse(response => response.url().endsWith('/api/v1/public/chat/stream')
    && response.request().method() === 'POST');
  await page.getByRole('button', { name: 'Gửi', exact: true }).click();
  await page.screenshot({ path: `${evidence}/customer-chat-user-message.png`, fullPage: true });
  const guestNetwork = await guestResponse;
  expect(guestNetwork.status()).toBe(200);
  const guestStream = await guestNetwork.text();
  expect(guestStream).toContain('event:complete');
  const guestAssistant = page.locator('.chat-row.assistant').last();
  await expect(guestAssistant.locator('.chat-bubble')).not.toHaveClass(/chat-bubble-loading/, { timeout: 120_000 });
  await expect(guestAssistant).toContainText('deterministic');
  await page.screenshot({ path: `${evidence}/customer-chat-assistant-response.png`, fullPage: true });
  await page.getByRole('button', { name: 'Thu nhỏ chat' }).click();
  await expect(page.getByRole('dialog', { name: 'Trợ lý SmartPark' })).toHaveCount(0);

  await login(page, 'e2e-customer-a');
  await page.goto('/customer/chat');
  const questions = ['Tôi cần hỗ trợ về loại vé.', 'Tôi có thể thanh toán thế nào?', 'Chính sách hoàn vé ra sao?'];
  let sessionCode: string | null = null;
  for (const question of questions) sessionCode = await sendAndAssertRealAssistant(page, question, '/api/v1/chat/stream');
  expect(sessionCode).toBeTruthy();
  await page.reload();
  const restored = page.getByRole('button', { name: questions[0], exact: true }).first();
  await expect(restored).toBeVisible();
  await restored.click();
  await expect(page.locator('.chat-row.assistant')).toHaveCount(3);

  const customerBToken = await apiLogin(request, 'e2e-customer-b');
  const historyB = await request.get(`${api}/chat/history`, { headers: { Authorization: `Bearer ${customerBToken}` } });
  expect(historyB.ok()).toBeTruthy();
  expect(JSON.stringify((await historyB.json()).data)).not.toContain(sessionCode);
  await expect(page.getByText('Trợ lý tạm thời không thể hiển thị')).toHaveCount(0);
  expect(failures).toEqual([]);
});

test('customer bubble stays inside all required viewports', async ({ page }) => {
  const viewports = [
    { width: 375, height: 667 },
    { width: 390, height: 844 },
    { width: 768, height: 1024 },
    { width: 1366, height: 768 },
    { width: 1920, height: 1080 },
  ];
  for (const viewport of viewports) {
    await page.setViewportSize(viewport);
    await page.goto('/parks');
    await page.getByRole('button', { name: 'Mở trợ lý SmartPark' }).click();
    const panel = page.locator('.chat-drawer-panel');
    await expect(panel).toBeVisible();
    const box = await panel.boundingBox();
    expect(box).not.toBeNull();
    expect(box!.x).toBeGreaterThanOrEqual(0);
    expect(box!.y).toBeGreaterThanOrEqual(0);
    expect(box!.x + box!.width).toBeLessThanOrEqual(viewport.width + 1);
    expect(box!.y + box!.height).toBeLessThanOrEqual(viewport.height + 1);
    await page.screenshot({ path: `${evidence}/viewport-${viewport.width}x${viewport.height}.png`, fullPage: true });
  }
});

test('bubble is absent from admin and employee portals', async ({ page }) => {
  await login(page, 'e2e-admin');
  await page.goto('/admin');
  await expect(page.getByRole('button', { name: 'Mở trợ lý SmartPark' })).toHaveCount(0);
  await page.evaluate(() => localStorage.clear());
  await page.context().clearCookies();
  await page.goto('/login');
  await login(page, 'e2e-employee-a');
  await page.goto('/employee');
  await expect(page.getByRole('button', { name: 'Mở trợ lý SmartPark' })).toHaveCount(0);
});
