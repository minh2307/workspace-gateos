import { expect, test, type APIRequestContext } from '@playwright/test';
import { createHmac } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { mkdirSync, writeFileSync } from 'node:fs';

const api = process.env.PAYOS_E2E_API_URL || 'http://localhost:18080/api/v1';
const checksumKey = process.env.PAYOS_E2E_CHECKSUM_KEY || 'test-checksum-key';
const database = process.env.PAYOS_E2E_DB || 'smartpark_email_e2e_20260802';
const inboxApi = process.env.E2E_SMTP_INBOX_API_URL;
const password = 'E2e-Only-Password-2026!';
const evidenceDir = '../runtime-evidence/real-email-password-reset';

if (!/^smartpark_(?:payos|email)_e2e_[0-9]+$/.test(database)) {
  throw new Error('PAYOS_E2E_DB must name an isolated SmartPark PayOS/email E2E database');
}

type Auth = { accessToken: string };
type Payment = {
  paymentId: number;
  orderCode: string;
  payosOrderCode?: number;
  amount: number | string;
  status: string;
  paymentLinkId?: string;
};
type State = {
  orderStatus: string;
  paymentStatus: string;
  reservationStatus: string;
  ticketCount: number;
  ticketCode: string | null;
  cartQuantity: number;
  emailCount: number;
  emailSentCount: number;
  outboxCount: number;
  outboxPublishedCount: number;
};
type MimePart = { Body?: string; Headers?: Record<string, string[]>; MIME?: { Parts?: MimePart[] } };
type InboxMessage = {
  ID: string;
  Raw?: { Data?: string };
  Content?: { Body?: string; Headers?: Record<string, string[]>; MIME?: { Parts?: MimePart[] } };
  MIME?: { Parts?: MimePart[] };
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
  if (!json) throw new Error('Database query returned no JSON state');
  return JSON.parse(json) as State;
}

function paymentState(paymentId: number) {
  if (!Number.isSafeInteger(paymentId) || paymentId <= 0) throw new Error('Unsafe payment id');
  return dbJson(`
    SELECT JSON_OBJECT(
      'orderStatus', o.status,
      'paymentStatus', p.status,
      'reservationStatus', COALESCE((SELECT r.status FROM ticket_inventory_reservations r WHERE r.order_id=o.id LIMIT 1), 'NONE'),
      'ticketCount', (SELECT COUNT(*) FROM tickets t JOIN order_items oi ON oi.id=t.order_item_id WHERE oi.order_id=o.id),
      'ticketCode', (SELECT t.ticket_code FROM tickets t JOIN order_items oi ON oi.id=t.order_item_id WHERE oi.order_id=o.id ORDER BY t.id LIMIT 1),
      'cartQuantity', (SELECT COALESCE(SUM(ci.quantity),0) FROM customers cu JOIN carts c ON c.user_id=cu.user_id LEFT JOIN cart_items ci ON ci.cart_id=c.id WHERE cu.id=o.customer_id),
      'emailCount', (SELECT COUNT(*) FROM email_notifications e WHERE e.reference_type='ORDER' AND e.reference_id=CAST(o.id AS CHAR)),
      'emailSentCount', (SELECT COUNT(*) FROM email_notifications e WHERE e.reference_type='ORDER' AND e.reference_id=CAST(o.id AS CHAR) AND e.status='SENT'),
      'outboxCount', (SELECT COUNT(*) FROM transaction_outbox x WHERE JSON_UNQUOTE(JSON_EXTRACT(x.payload_json,'$.orderCode'))=o.order_code AND x.event_type IN ('payment.success','notification.email.requested','payment.audit.requested','order.paid','ticket.issued')),
      'outboxPublishedCount', (SELECT COUNT(*) FROM transaction_outbox x WHERE JSON_UNQUOTE(JSON_EXTRACT(x.payload_json,'$.orderCode'))=o.order_code AND x.event_type IN ('payment.success','notification.email.requested','payment.audit.requested','order.paid','ticket.issued') AND x.status='PUBLISHED')
    ) FROM payments p JOIN orders o ON o.id=p.order_id WHERE p.id=${paymentId}`);
}

async function registerAndLogin(request: APIRequestContext) {
  const username = unique('ticket-mail');
  const email = `${username}@example.test`;
  const registration = await request.post(`${api}/auth/register`, {
    data: { username, email, password },
  });
  expect(registration.ok(), await registration.text()).toBeTruthy();
  const login = await request.post(`${api}/auth/login`, {
    data: { username, password, deviceId: unique('device') },
  });
  expect(login.ok(), await login.text()).toBeTruthy();
  return { username, email, auth: (await login.json()).data as Auth };
}

async function createCheckout(request: APIRequestContext) {
  const customer = await registerAndLogin(request);
  const cart = await request.post(`${api}/cart/items`, {
    headers: { Authorization: `Bearer ${customer.auth.accessToken}` },
    data: { ticketTypeId: 1, quantity: 1 },
  });
  expect(cart.ok(), await cart.text()).toBeTruthy();
  const visitDate = new Date(Date.now() + 86_400_000).toISOString().slice(0, 10);
  const checkout = await request.post(`${api}/orders/checkout`, {
    headers: {
      Authorization: `Bearer ${customer.auth.accessToken}`,
      'X-Idempotency-Key': unique('ticket-mail'),
    },
    data: {
      fullName: customer.username,
      email: customer.email,
      phone: '0900010099',
      paymentMethod: 'PAYOS',
      items: [{ ticketTypeId: 1, quantity: 1, date: visitDate }],
    },
  });
  expect(checkout.ok(), await checkout.text()).toBeTruthy();
  return { customer, checkout: (await checkout.json()).data as { paymentId: number; orderCode: string } };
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
    reference: unique('ticket-mail-reference'),
    transactionDateTime: new Date().toISOString().slice(0, 19).replace('T', ' '),
    currency: 'VND',
    paymentLinkId: payment.paymentLinkId || '',
    code: '00', desc: 'success',
    counterAccountBankId: '', counterAccountBankName: '', counterAccountName: '', counterAccountNumber: '',
    virtualAccountName: '', virtualAccountNumber: '',
  };
  const canonical = Object.keys(data).sort().map(key => `${key}=${data[key] ?? ''}`).join('&');
  const signature = createHmac('sha256', checksumKey).update(canonical).digest('hex');
  return { code: '00', desc: 'success', success: true, data, signature };
}

async function mailMessages(request: APIRequestContext) {
  if (!inboxApi) return [] as InboxMessage[];
  const response = await request.get(`${inboxApi}/messages?limit=100`);
  expect(response.ok()).toBeTruthy();
  return ((await response.json()).items || []) as InboxMessage[];
}

function parts(message: InboxMessage): MimePart[] {
  const walk = (items: MimePart[]): MimePart[] => items.flatMap(item => [item, ...walk(item.MIME?.Parts || [])]);
  return walk(message.MIME?.Parts || message.Content?.MIME?.Parts || []);
}

function decoded(value: string) {
  return value.replace(/=\r?\n/g, '').replace(/=([0-9a-f]{2})/gi,
    (_match, hex: string) => String.fromCharCode(Number.parseInt(hex, 16)));
}

function textOf(message: InboxMessage) {
  return decoded([message.Raw?.Data || '', message.Content?.Body || '', ...parts(message).map(part => part.Body || '')].join('\n'));
}

function header(part: MimePart, name: string) {
  return Object.entries(part.Headers || {}).find(([key]) => key.toLowerCase() === name.toLowerCase())?.[1]?.[0] || '';
}

function maskEmail(email: string) {
  const [local, domain] = email.split('@');
  return `${local.slice(0, 2)}***@${domain}`;
}

function redactState(state: State) {
  return { ...state, ticketCode: state.ticketCode ? '[REDACTED_TEST_TICKET]' : null };
}

test('signed PayOS success sends one ticket email with inline ticket QR and duplicate stays one', async ({ page, request }) => {
  test.skip(!inboxApi, 'Requires an operator-provided real SMTP inbox API; no local mailbox server is allowed');
  test.setTimeout(180_000);
  mkdirSync(evidenceDir, { recursive: true });
  const { customer, checkout } = await createCheckout(request);
  const payment = await getPayment(request, customer.auth, checkout.paymentId);
  const before = paymentState(payment.paymentId);
  expect(before).toMatchObject({
    orderStatus: 'PENDING_PAYMENT', paymentStatus: 'PENDING', reservationStatus: 'RESERVED',
    ticketCount: 0, cartQuantity: 1, emailCount: 0, emailSentCount: 0, outboxCount: 0,
  });

  const webhook = signedWebhook(payment);
  const accepted = await request.post(`${api}/payments/payos-webhook`, { data: webhook });
  expect(accepted.ok(), await accepted.text()).toBeTruthy();

  await expect.poll(() => paymentState(payment.paymentId), { timeout: 60_000 }).toMatchObject({
    orderStatus: 'PAID', paymentStatus: 'SUCCESS', reservationStatus: 'CONFIRMED',
    ticketCount: 1, cartQuantity: 0, emailCount: 1, emailSentCount: 1,
    outboxCount: 5, outboxPublishedCount: 5,
  });
  const afterFirst = paymentState(payment.paymentId);
  expect(afterFirst.ticketCode).toBeTruthy();

  let ticketMail!: InboxMessage;
  await expect.poll(async () => {
    const matches = (await mailMessages(request)).filter(message => {
      const body = textOf(message);
      return body.includes(customer.email) && body.includes(payment.orderCode) && body.includes(afterFirst.ticketCode || '');
    });
    if (matches.length === 1) ticketMail = matches[0];
    return matches.length;
  }, { timeout: 45_000 }).toBe(1);

  const body = textOf(ticketMail);
  const payosQrPayload = `SMARTPARK-E2E-PAYOS-${payment.payosOrderCode || payment.paymentId}-${Number(payment.amount)}`;
  expect(body).toContain(afterFirst.ticketCode);
  expect(body).not.toContain(payosQrPayload);

  const qrPart = parts(ticketMail).find(part => header(part, 'Content-Type').toLowerCase().includes('image/png'));
  expect(qrPart).toBeTruthy();
  const contentId = header(qrPart!, 'Content-ID').replace(/[<>]/g, '');
  expect(contentId).toBeTruthy();
  expect(body).toContain(`cid:${contentId}`);
  const qrBase64 = (qrPart!.Body || '').replace(/\s/g, '');
  const qrBytes = Buffer.from(qrBase64, 'base64');
  expect(qrBytes.subarray(0, 8).toString('hex')).toBe('89504e470d0a1a0a');
  expect(qrBytes.readUInt32BE(16)).toBe(280);
  expect(qrBytes.readUInt32BE(20)).toBe(280);
  expect(qrBytes.length).toBeGreaterThan(200);

  const htmlPart = parts(ticketMail).find(part => header(part, 'Content-Type').toLowerCase().includes('text/html'));
  const renderedHtml = decoded(htmlPart?.Body || '')
    .replaceAll(customer.email, maskEmail(customer.email))
    .replaceAll(`cid:${contentId}`, `data:image/png;base64,${qrBase64}`);
  await page.setViewportSize({ width: 390, height: 844 });
  await page.setContent(renderedHtml);
  await page.screenshot({ path: `${evidenceDir}/ticket-confirmation-email-redacted-mobile.png`, fullPage: true });

  const duplicate = await request.post(`${api}/payments/payos-webhook`, { data: webhook });
  expect(duplicate.ok(), await duplicate.text()).toBeTruthy();
  await page.waitForTimeout(3_000);
  const afterDuplicate = paymentState(payment.paymentId);
  expect(afterDuplicate).toEqual(afterFirst);
  const duplicateMailCount = (await mailMessages(request)).filter(message => {
    const content = textOf(message);
    return content.includes(customer.email) && content.includes(payment.orderCode);
  }).length;
  expect(duplicateMailCount).toBe(1);

  writeFileSync(`${evidenceDir}/ticket-email-e2e.json`, JSON.stringify({
    profile: 'e2e',
    transport: 'SMTP_REAL_INBOX',
    recipient: maskEmail(customer.email),
    signedWebhookAccepted: true,
    before: redactState(before),
    afterFirst: redactState(afterFirst),
    afterDuplicate: redactState(afterDuplicate),
    confirmationEmailCount: duplicateMailCount,
    inlineQrContentIdPresent: true,
    inlineQrIsPng: true,
    qrUsesPersistedTicketCode: true,
    payosQrAbsent: true,
  }, null, 2));
});
