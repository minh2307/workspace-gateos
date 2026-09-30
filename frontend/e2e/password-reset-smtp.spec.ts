import { expect, test } from '@playwright/test';

const api = process.env.E2E_API_URL || 'http://localhost:8080/api/v1';
const inboxApi = process.env.E2E_SMTP_INBOX_API_URL;
const recipient = process.env.E2E_SMTP_TEST_EMAIL;
const newPassword = process.env.E2E_SMTP_TEST_NEW_PASSWORD;

function maskEmail(value: string) {
  const [local, domain] = value.split('@');
  return `${local.slice(0, 1)}***@${domain}`;
}

test('real SMTP OTP reset is delivered, verified once, and never exposes a reset URL', async ({ request }) => {
  test.skip(process.env.E2E_REAL_SMTP_OTP_ENABLED !== 'true', 'Operator confirmation is required before changing a real account password');
  test.skip(!inboxApi || !recipient || !newPassword, 'Requires a real inbox adapter, recipient, and test password supplied outside Git');
  test.setTimeout(180_000);

  const requested = await request.post(`${api}/auth/forgot-password/request`, { data: { email: recipient } });
  expect(requested.ok(), await requested.text()).toBeTruthy();
  expect((await requested.json()).message).toContain('mã xác nhận');

  let body = '';
  await expect.poll(async () => {
    const response = await request.get(`${inboxApi}/messages?limit=100`);
    expect(response.ok()).toBeTruthy();
    const messages = ((await response.json()).items || []) as unknown[];
    body = JSON.stringify(messages.find(message => JSON.stringify(message).toLowerCase().includes(recipient.toLowerCase())) || '');
    return /\b\d{6}\b/.test(body);
  }, { timeout: 90_000 }).toBeTruthy();

  expect(body).not.toContain('/auth/reset-password?token=');
  const otp = body.match(/\b(\d{6})\b/)?.[1];
  expect(otp).toBeTruthy();
  const verified = await request.post(`${api}/auth/forgot-password/verify`, { data: { email: recipient, otp } });
  expect(verified.ok(), await verified.text()).toBeTruthy();
  const resetSessionToken = (await verified.json()).data.resetSessionToken as string;
  expect(resetSessionToken).toMatch(/^[A-Za-z0-9_-]{43}$/);

  const reset = await request.post(`${api}/auth/forgot-password/reset`, {
    data: { resetSessionToken, newPassword, confirmPassword: newPassword },
  });
  expect(reset.ok(), await reset.text()).toBeTruthy();
  expect(JSON.stringify({ recipient: maskEmail(recipient), reset })).not.toContain(resetSessionToken);
});
