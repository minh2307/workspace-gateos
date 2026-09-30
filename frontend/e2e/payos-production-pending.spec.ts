import { expect, test, type APIRequestContext, type Page } from '@playwright/test';
import { mkdirSync, writeFileSync } from 'node:fs';

const api = process.env.PAYOS_PROD_API_URL || 'http://localhost:8080/api/v1';
const password = 'E2e-Only-Password-2026!';
const evidenceDir = '../runtime-evidence/final-closure';

type Auth = { accessToken: string; refreshToken: string };
type Checkout = {
  orderCode: string;
  paymentId: number;
  payosOrderCode: number;
  paymentLinkId: string;
  qrCode: string;
  checkoutUrl: string;
  total: number | string;
  currency: string;
  description: string;
  expiresAt: string;
  paymentStatus: string;
};

function unique(prefix: string) {
  return `${prefix}-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
}

async function register(request: APIRequestContext) {
  const username = unique('payos-pending');
  const response = await request.post(`${api}/auth/register`, {
    data: { username, email: `${username}@invalid.test`, password },
  });
  expect(response.ok()).toBeTruthy();
  const login = await request.post(`${api}/auth/login`, {
    data: { username, password, deviceId: unique('payos-device') },
  });
  expect(login.ok()).toBeTruthy();
  return { username, auth: (await login.json()).data as Auth };
}

async function addTicket(request: APIRequestContext, auth: Auth) {
  const response = await request.post(`${api}/cart/items`, {
    headers: { Authorization: `Bearer ${auth.accessToken}` },
    data: { ticketTypeId: 1, quantity: 1 },
  });
  expect(response.ok()).toBeTruthy();
}

async function login(page: Page, username: string) {
  await page.goto('/login');
  await page.locator('input[autocomplete="username"]').fill(username);
  await page.locator('input[autocomplete="current-password"]').fill(password);
  await page.getByRole('button', { name: 'Đăng nhập', exact: true }).click();
  await expect(page).not.toHaveURL(/\/login(?:\?|$)/);
}

test('production creates one real PayOS PENDING QR and mobile controls remain usable', async ({ page, request, context }) => {
  test.setTimeout(120_000);
  mkdirSync(evidenceDir, { recursive: true });
  await context.grantPermissions(['clipboard-read', 'clipboard-write'], { origin: 'http://localhost:3000' });
  const customer = await register(request);
  await addTicket(request, customer.auth);

  const checkoutRequests: string[] = [];
  const pollTimes: number[] = [];
  page.on('request', req => {
    if (req.method() === 'POST' && req.url().endsWith('/orders/checkout')) checkoutRequests.push(req.url());
    if (req.method() === 'GET' && /\/payments\/\d+$/.test(req.url())) pollTimes.push(Date.now());
  });

  await login(page, customer.username);
  await page.goto('/checkout');
  await page.getByLabel('Số điện thoại *').fill('0900010098');
  const responsePromise = page.waitForResponse(response =>
    response.request().method() === 'POST' && response.url().endsWith('/orders/checkout'));
  await page.getByRole('button', { name: 'Đặt vé & tạo PayOS' }).click();
  const checkoutResponse = await responsePromise;
  expect(checkoutResponse.ok()).toBeTruthy();
  const checkout = (await checkoutResponse.json()).data as Checkout;

  expect(checkout.orderCode).toBeTruthy();
  expect(checkout.paymentId).toBeGreaterThan(0);
  expect(checkout.payosOrderCode).toBe(checkout.paymentId);
  expect(checkout.paymentLinkId).toBeTruthy();
  expect(checkout.qrCode).toBeTruthy();
  expect(new URL(checkout.checkoutUrl).hostname).toMatch(/(^|\.)payos\.vn$/);
  expect(Number(checkout.total)).toBeGreaterThan(0);
  expect(checkout.currency).toBe('VND');
  expect(checkout.description).toBeTruthy();
  expect(new Date(checkout.expiresAt).getTime()).toBeGreaterThan(Date.now());
  expect(checkout.paymentStatus).toBe('PENDING');

  await expect(page.getByTestId('embedded-payos-qr')).toBeVisible();
  await expect(page.getByLabel('Mã QR PayOS cho đơn SmartPark')).toBeVisible();
  await expect(page.getByText('Đang chờ thanh toán')).toBeVisible();
  await expect(page.getByRole('link', { name: 'Mở trang PayOS' })).toHaveAttribute('target', '_blank');
  expect(page.url()).toContain('/checkout');
  expect(checkoutRequests).toHaveLength(1);
  await page.screenshot({ path: `${evidenceDir}/payos-production-pending-desktop.png`, fullPage: true });

  await expect.poll(() => pollTimes.length, { timeout: 13_000 }).toBeGreaterThanOrEqual(3);
  const intervals = pollTimes.slice(1, 3).map((time, index) => time - pollTimes[index]);
  for (const interval of intervals) expect(interval).toBeGreaterThanOrEqual(2_500);
  for (const interval of intervals) expect(interval).toBeLessThan(3_700);

  await page.getByRole('button', { name: 'Sao chép nội dung chuyển khoản' }).click();
  await expect(page.getByText('Đã sao chép nội dung chuyển khoản.')).toBeVisible();
  const download = page.waitForEvent('download');
  await page.getByRole('button', { name: 'Tải mã QR' }).click();
  expect((await download).suggestedFilename()).toMatch(/^SmartPark-.+-PayOS\.svg$/);

  const fallback = page.getByRole('link', { name: 'Mở trang PayOS' });
  const popupPromise = page.waitForEvent('popup');
  await fallback.click();
  const popup = await popupPromise;
  await expect.poll(() => popup.url(), { timeout: 15_000 }).toMatch(/^https:\/\/pay\.payos\.vn\//);
  await popup.close();

  await page.setViewportSize({ width: 390, height: 844 });
  const qrBox = await page.getByLabel('Mã QR PayOS cho đơn SmartPark').boundingBox();
  expect(qrBox).not.toBeNull();
  expect(qrBox!.width).toBeLessThanOrEqual(390);
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
  expect(overflow).toBeLessThanOrEqual(1);
  await page.screenshot({ path: `${evidenceDir}/payos-production-pending-mobile.png`, fullPage: true });

  await page.getByRole('button', { name: 'Mở trang trạng thái riêng' }).click();
  await expect(page).toHaveURL(new RegExp(`/payments/${checkout.paymentId}$`));
  await page.goBack();
  await expect(page).toHaveURL(/\/checkout$/);
  expect(checkoutRequests).toHaveLength(1);

  writeFileSync(`${evidenceDir}/payos-production-pending-evidence.json`, JSON.stringify({
    environment: 'production-configured-payos',
    orderCode: checkout.orderCode,
    paymentId: checkout.paymentId,
    payosOrderCodePresent: Boolean(checkout.payosOrderCode),
    paymentLinkIdPresent: Boolean(checkout.paymentLinkId),
    qrCodePresent: Boolean(checkout.qrCode),
    checkoutUrlHost: new URL(checkout.checkoutUrl).hostname,
    amount: Number(checkout.total),
    currency: checkout.currency,
    descriptionPresent: Boolean(checkout.description),
    expiresAt: checkout.expiresAt,
    status: checkout.paymentStatus,
    checkoutRequestCount: checkoutRequests.length,
    pollingIntervalsMs: intervals,
  }, null, 2));
});
