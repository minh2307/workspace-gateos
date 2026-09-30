import { expect, test, type APIRequestContext, type Page } from '@playwright/test';
import { createHmac } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { mkdirSync, writeFileSync } from 'node:fs';

const api = process.env.PAYOS_E2E_API_URL || 'http://localhost:18080/api/v1';
const checksumKey = process.env.PAYOS_E2E_CHECKSUM_KEY || 'test-checksum-key';
const database = process.env.PAYOS_E2E_DB || 'smartpark_payos_e2e_20260802';
const password = 'E2e-Only-Password-2026!';
const evidenceDir = '../runtime-evidence/final-closure';

if (!/^smartpark_(?:payos|email)_e2e_[0-9]+$/.test(database)) {
  throw new Error('PAYOS_E2E_DB must name an isolated SmartPark PayOS/email E2E database');
}

type Auth = { accessToken: string; refreshToken: string };
type Payment = {
  paymentId: number;
  orderCode: string;
  payosOrderCode?: number;
  amount: number | string;
  status: string;
  paymentLinkId?: string;
};
type DbState = {
  orderStatus: string;
  paymentStatus: string;
  reservationStatus: string;
  ticketCount: number;
  cartQuantity: number;
  emailCount: number;
  emailSentCount: number;
  outboxCount: number;
  outboxPublishedCount: number;
};

function unique(prefix: string) {
  return `${prefix}-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
}

function dbJson(sql: string) {
  const output = execFileSync('docker', [
    'exec', '-e', `SMARTPARK_DB_QUERY=${sql}`, 'smartpark-mysql', 'sh', '-lc',
    `mysql --batch --skip-column-names -uroot -p"$MYSQL_ROOT_PASSWORD" ${database} -e "$SMARTPARK_DB_QUERY"`,
  ], { encoding: 'utf8' });
  const json = output.split(/\r?\n/).find(line => line.trim().startsWith('{'));
  if (!json) throw new Error(`Database query returned no JSON state: ${output}`);
  return JSON.parse(json) as DbState;
}

function paymentState(paymentId: number) {
  if (!Number.isSafeInteger(paymentId) || paymentId <= 0) throw new Error('Unsafe payment id');
  return dbJson(`
    SELECT JSON_OBJECT(
      'orderStatus', o.status,
      'paymentStatus', p.status,
      'reservationStatus', COALESCE((SELECT r.status FROM ticket_inventory_reservations r WHERE r.order_id=o.id LIMIT 1), 'NONE'),
      'ticketCount', (SELECT COUNT(*) FROM tickets t JOIN order_items oi ON oi.id=t.order_item_id WHERE oi.order_id=o.id),
      'cartQuantity', (SELECT COALESCE(SUM(ci.quantity),0) FROM customers cu JOIN carts c ON c.user_id=cu.user_id LEFT JOIN cart_items ci ON ci.cart_id=c.id WHERE cu.id=o.customer_id),
      'emailCount', (SELECT COUNT(*) FROM email_notifications e WHERE e.reference_type='ORDER' AND e.reference_id=CAST(o.id AS CHAR)),
      'emailSentCount', (SELECT COUNT(*) FROM email_notifications e WHERE e.reference_type='ORDER' AND e.reference_id=CAST(o.id AS CHAR) AND e.status='SENT'),
      'outboxCount', (SELECT COUNT(*) FROM transaction_outbox x WHERE JSON_UNQUOTE(JSON_EXTRACT(x.payload_json,'$.orderCode'))=o.order_code AND x.event_type IN ('payment.success','notification.email.requested','payment.audit.requested','order.paid','ticket.issued')),
      'outboxPublishedCount', (SELECT COUNT(*) FROM transaction_outbox x WHERE JSON_UNQUOTE(JSON_EXTRACT(x.payload_json,'$.orderCode'))=o.order_code AND x.event_type IN ('payment.success','notification.email.requested','payment.audit.requested','order.paid','ticket.issued') AND x.status='PUBLISHED')
    )
    FROM payments p JOIN orders o ON o.id=p.order_id WHERE p.id=${paymentId}`);
}

function forceExpired(paymentId: number) {
  if (!Number.isSafeInteger(paymentId) || paymentId <= 0) throw new Error('Unsafe payment id');
  const sql = `UPDATE payments p JOIN orders o ON o.id=p.order_id JOIN ticket_inventory_reservations r ON r.order_id=o.id SET p.expires_at=DATE_SUB(NOW(6), INTERVAL 1 MINUTE), r.expires_at=DATE_SUB(NOW(6), INTERVAL 1 MINUTE) WHERE p.id=${paymentId} AND p.status='PENDING' AND o.status='PENDING_PAYMENT' AND r.status='RESERVED'`;
  execFileSync('docker', [
    'exec', '-e', `SMARTPARK_DB_QUERY=${sql}`, 'smartpark-mysql', 'sh', '-lc',
    `mysql --batch --skip-column-names -uroot -p"$MYSQL_ROOT_PASSWORD" ${database} -e "$SMARTPARK_DB_QUERY"`,
  ]);
}

async function register(request: APIRequestContext, prefix: string) {
  const username = unique(prefix);
  const registration = await request.post(`${api}/auth/register`, {
    data: { username, email: `${username}@invalid.test`, password },
  });
  expect(registration.ok(), await registration.text()).toBeTruthy();
  const login = await request.post(`${api}/auth/login`, {
    data: { username, password, deviceId: unique('device') },
  });
  expect(login.ok(), await login.text()).toBeTruthy();
  return { username, auth: (await login.json()).data as Auth };
}

async function authenticate(page: Page, username: string, path: string) {
  await page.goto('/login');
  await page.locator('input[autocomplete="username"]').fill(username);
  await page.locator('input[autocomplete="current-password"]').fill(password);
  await page.getByRole('button', { name: 'Đăng nhập', exact: true }).click();
  await expect(page).not.toHaveURL(/\/login(?:\?|$)/);
  await page.goto(path);
  await expect(page).not.toHaveURL(/\/login(?:\?|$)/);
}

async function addCartItem(request: APIRequestContext, auth: Auth) {
  const response = await request.post(`${api}/cart/items`, {
    headers: { Authorization: `Bearer ${auth.accessToken}` },
    data: { ticketTypeId: 1, quantity: 1 },
  });
  expect(response.ok(), await response.text()).toBeTruthy();
}

async function createCheckout(request: APIRequestContext, prefix: string) {
  const customer = await register(request, prefix);
  await addCartItem(request, customer.auth);
  const visitDate = new Date(Date.now() + 86_400_000).toISOString().slice(0, 10);
  const response = await request.post(`${api}/orders/checkout`, {
    headers: {
      Authorization: `Bearer ${customer.auth.accessToken}`,
      'X-Idempotency-Key': unique(prefix),
    },
    data: {
      fullName: customer.username,
      email: `${customer.username}@invalid.test`,
      phone: '0900010099',
      paymentMethod: 'PAYOS',
      items: [{ ticketTypeId: 1, quantity: 1, date: visitDate }],
    },
  });
  expect(response.ok(), await response.text()).toBeTruthy();
  return { customer, checkout: (await response.json()).data as { paymentId: number; orderCode: string } };
}

async function getPayment(request: APIRequestContext, auth: Auth, paymentId: number) {
  const response = await request.get(`${api}/payments/${paymentId}`, {
    headers: { Authorization: `Bearer ${auth.accessToken}` },
  });
  expect(response.ok(), await response.text()).toBeTruthy();
  return (await response.json()).data as Payment;
}

function signedWebhook(payment: Payment) {
  const data: Record<string, string | number> = {
    orderCode: payment.payosOrderCode || payment.paymentId,
    amount: Number(payment.amount),
    description: `SmartPark ${payment.paymentId}`,
    accountNumber: '1234567890',
    reference: unique('payos-test-reference'),
    transactionDateTime: new Date().toISOString().slice(0, 19).replace('T', ' '),
    currency: 'VND',
    paymentLinkId: payment.paymentLinkId || '',
    code: '00', desc: 'success',
    counterAccountBankId: '', counterAccountBankName: '', counterAccountName: '', counterAccountNumber: '',
    virtualAccountName: '', virtualAccountNumber: '',
  };
  const raw = Object.keys(data).sort().map(key => `${key}=${data[key] ?? ''}`).join('&');
  const signature = createHmac('sha256', checksumKey).update(raw).digest('hex');
  return { code: '00', desc: 'success', success: true, data, signature };
}

test('test-profile signed PayOS webhook is SDK-verified and exactly-once end to end', async ({ page, request }) => {
  test.setTimeout(180_000);
  mkdirSync(evidenceDir, { recursive: true });
  const { customer, checkout } = await createCheckout(request, 'signed-webhook');
  const payment = await getPayment(request, customer.auth, checkout.paymentId);
  const before = paymentState(payment.paymentId);
  expect(before).toMatchObject({
    orderStatus: 'PENDING_PAYMENT', paymentStatus: 'PENDING', reservationStatus: 'RESERVED',
    ticketCount: 0, cartQuantity: 1, emailCount: 0, outboxCount: 0,
  });

  const webhook = signedWebhook(payment);
  const invalid = await request.post(`${api}/payments/payos-webhook`, {
    data: { ...webhook, signature: 'not-a-valid-test-signature' },
  });
  expect(invalid.status()).toBe(401);
  expect(paymentState(payment.paymentId)).toEqual(before);

  await authenticate(page, customer.username, `/payments/${payment.paymentId}`);
  await expect(page.getByTestId('embedded-payos-qr')).toBeVisible();
  const accepted = await request.post(`${api}/payments/payos-webhook`, { data: webhook });
  expect(accepted.ok(), await accepted.text()).toBeTruthy();
  await expect(page.getByTestId('payos-success')).toBeVisible({ timeout: 30_000 });
  await expect(page.getByRole('link', { name: 'Xem vé' })).toBeVisible();

  await expect.poll(() => paymentState(payment.paymentId), { timeout: 45_000 }).toMatchObject({
    orderStatus: 'PAID', paymentStatus: 'SUCCESS', reservationStatus: 'CONFIRMED',
    ticketCount: 1, cartQuantity: 0, emailCount: 1, emailSentCount: 1,
    outboxCount: 5, outboxPublishedCount: 5,
  });
  const afterFirst = paymentState(payment.paymentId);
  await page.screenshot({ path: `${evidenceDir}/payos-signed-webhook-success.png`, fullPage: true });

  const duplicate = await request.post(`${api}/payments/payos-webhook`, { data: webhook });
  expect(duplicate.ok(), await duplicate.text()).toBeTruthy();
  await page.waitForTimeout(4_000);
  const afterDuplicate = paymentState(payment.paymentId);
  expect(afterDuplicate).toEqual(afterFirst);

  writeFileSync(`${evidenceDir}/payos-webhook-db-evidence.json`, JSON.stringify({
    profile: 'e2e', signatureVerification: 'official-payos-java-sdk', paymentId: payment.paymentId,
    orderCode: payment.orderCode, before, afterFirst, afterDuplicate,
  }, null, 2));
});

test('cancelled payment is terminal and browser back does not create another link', async ({ page, request }) => {
  const { customer, checkout } = await createCheckout(request, 'cancelled');
  let checkoutPosts = 0;
  page.on('request', req => {
    if (req.method() === 'POST' && req.url().includes('/orders/checkout')) checkoutPosts += 1;
  });
  await authenticate(page, customer.username, `/payments/${checkout.paymentId}`);
  await page.getByRole('button', { name: 'Hủy đơn' }).click();
  await page.getByRole('dialog').getByRole('button', { name: 'Hủy thanh toán' }).click();
  await expect(page.getByText('Mã thanh toán không còn hiệu lực')).toBeVisible();
  await expect.poll(() => paymentState(checkout.paymentId)).toMatchObject({
    orderStatus: 'CANCELLED', paymentStatus: 'CANCELLED', reservationStatus: 'CANCELLED', ticketCount: 0,
  });
  await page.goBack();
  await page.goForward();
  expect(checkoutPosts).toBe(0);
  await page.screenshot({ path: `${evidenceDir}/payos-cancelled.png`, fullPage: true });
});

test('expiration scheduler produces the mobile EXPIRED state', async ({ page, request }) => {
  test.setTimeout(120_000);
  const { customer, checkout } = await createCheckout(request, 'expired');
  forceExpired(checkout.paymentId);
  await page.setViewportSize({ width: 390, height: 844 });
  await authenticate(page, customer.username, `/payments/${checkout.paymentId}`);
  await expect(page.getByText('Mã thanh toán không còn hiệu lực')).toBeVisible({ timeout: 70_000 });
  await expect.poll(() => paymentState(checkout.paymentId), { timeout: 70_000 }).toMatchObject({
    orderStatus: 'EXPIRED', paymentStatus: 'EXPIRED', reservationStatus: 'EXPIRED', ticketCount: 0,
  });
  await expect(page.getByTestId('embedded-payos-qr')).toBeVisible();
  await page.screenshot({ path: `${evidenceDir}/payos-expired-mobile.png`, fullPage: true });
});
