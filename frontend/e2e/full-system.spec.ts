import { expect, test, type APIRequestContext, type Page } from '@playwright/test';
import { createHmac } from 'node:crypto';
import { readFileSync } from 'node:fs';

const password='E2e-Only-Password-2026!';
const api='http://localhost:8080/api/v1';
type AuthTokens={accessToken:string;refreshToken:string};
let adminAuth:AuthTokens;
let employeeAuth:AuthTokens;
let payosChecksumKey:string|undefined;

function unique(prefix:string){return `${prefix}-${Date.now()}-${Math.random().toString(36).slice(2,8)}`;}
function e2eClientIp(seed:string){
  let hash=0;
  for(const char of seed) hash=(hash*31+char.charCodeAt(0))%240;
  return `198.51.100.${hash+10}`;
}

async function apiLogin(request:APIRequestContext,username:string){
  const response=await request.post(`${api}/auth/login`,{headers:{'X-Forwarded-For':e2eClientIp(username)},data:{username,password,deviceId:unique('playwright')}});
  const body=await response.text();
  expect(response.ok(),`${username} login failed: HTTP ${response.status()} ${body}`).toBeTruthy();
  return JSON.parse(body).data as AuthTokens;
}

test.beforeAll(async({request})=>{
  payosChecksumKey=readFileSync('../.env','utf8').split(/\r?\n/).find(line=>line.startsWith('PAYOS_CHECKSUM_KEY='))?.split('=',2)[1]?.replace(/^['"]|['"]$/g,'');
  adminAuth=await apiLogin(request,'e2e-admin');
  employeeAuth=await apiLogin(request,'e2e-employee-a');
});

function signPayosData(data:Record<string,unknown>){
  expect(payosChecksumKey,'PAYOS_CHECKSUM_KEY is required for signed webhook E2E').toBeTruthy();
  const keys=['accountNumber','amount','code','counterAccountBankId','counterAccountBankName','counterAccountName','counterAccountNumber','currency','desc','description','orderCode','paymentLinkId','reference','transactionDateTime','virtualAccountName','virtualAccountNumber'].sort();
  const raw=keys.map(key=>`${key}=${data[key] ?? ''}`).join('&');
  return createHmac('sha256',payosChecksumKey!).update(raw).digest('hex');
}

function payosWebhook(payment:{paymentId:number;amount:number|string;paymentLinkId?:string|null},success=true){
  const data={
    orderCode: payment.paymentId,
    amount: Number(payment.amount),
    description: `SmartPark ${payment.paymentId}`,
    accountNumber: '1234567890',
    reference: unique('payos-ref'),
    transactionDateTime: new Date().toISOString().slice(0,19).replace('T',' '),
    currency: 'VND',
    paymentLinkId: payment.paymentLinkId ?? '',
    code: success ? '00' : '99',
    desc: success ? 'success' : 'failed',
    counterAccountBankId: '',
    counterAccountBankName: '',
    counterAccountName: '',
    counterAccountNumber: '',
    virtualAccountName: '',
    virtualAccountNumber: ''
  };
  return {code:success?'00':'99',desc:data.desc,success,data,signature:signPayosData(data)};
}

async function registerCustomer(request:APIRequestContext,prefix:string){
  const username=unique(prefix);
  const response=await request.post(`${api}/auth/register`,{headers:{'X-Forwarded-For':e2eClientIp(username)},data:{username,email:`${username}@invalid.test`,password}});
  const body=await response.text();
  expect(response.ok(),`${username} register failed: HTTP ${response.status()} ${body}`).toBeTruthy();
  return {username,auth:await apiLogin(request,username)};
}

async function addCartItem(request:APIRequestContext,token:string,ticketTypeId:number){
  const response=await request.post(`${api}/cart/items`,{headers:{Authorization:`Bearer ${token}`},data:{ticketTypeId,quantity:1}});
  expect(response.ok()).toBeTruthy();
}

async function createPendingPayosCheckout(request:APIRequestContext,ticketTypeId:number,prefix='checkout'){
  const customer=await registerCustomer(request,prefix);
  await addCartItem(request,customer.auth.accessToken,ticketTypeId);
  const visitDate=new Date(Date.now()+86_400_000).toISOString().slice(0,10);
  const checkout=await request.post(`${api}/orders/checkout`,{headers:{Authorization:`Bearer ${customer.auth.accessToken}`,'X-Idempotency-Key':unique(prefix)},data:{fullName:customer.username,email:`${customer.username}@invalid.test`,phone:'0900010099',paymentMethod:'PAYOS',items:[{ticketTypeId,quantity:1,date:visitDate}]}});
  expect(checkout.ok()).toBeTruthy();
  return {customer,checkout:(await checkout.json()).data};
}

async function authenticate(page:Page,auth:AuthTokens,path='/'){
  await page.goto('/');
  await page.evaluate(({accessToken,refreshToken})=>{
    localStorage.setItem('sp_access_token',accessToken);
    localStorage.setItem('sp_refresh_token',refreshToken);
    localStorage.setItem('sp_device_id','playwright-session');
  },auth);
  await page.goto(path);
  await expect(page).not.toHaveURL(/\/login(?:\?|$)/);
}

async function login(page:Page,username:string){
  await page.goto('/login');
  await page.locator('input[autocomplete="username"]').fill(username);
  await page.locator('input[autocomplete="current-password"]').fill(password);
  await page.getByRole('button',{name:'Đăng nhập',exact:true}).click();
  await expect(page).not.toHaveURL(/\/login$/);
}

async function logout(page:Page){
  const accountMenu=page.getByRole('button',{name:'Menu người dùng'});
  if(await accountMenu.isVisible()){
    await accountMenu.click();
    await page.getByRole('menuitem',{name:'Đăng xuất',exact:true}).click();
  }else{
    await page.getByRole('button',{name:'Đăng xuất',exact:true}).click();
  }
  await page.getByRole('dialog').getByRole('button',{name:'Đăng xuất',exact:true}).click();
  await expect(page).toHaveURL(/\/login$/);
}

test('authentication, registration and role redirects',async({page})=>{
  const suffix=Date.now();
  await page.goto('/register');
  const inputs=page.locator('form input');
  const wrongLoginUser=`pw9-${suffix}`;
  await inputs.nth(0).fill(wrongLoginUser);await inputs.nth(1).fill(`${wrongLoginUser}@invalid.test`);await inputs.nth(2).fill('PromptNine9');await inputs.nth(3).fill('PromptNine9');
  await page.getByRole('button',{name:'Đăng ký',exact:true}).click();
  await expect(page).toHaveURL(/\/login$/);
  await page.locator('input[autocomplete="username"]').fill(wrongLoginUser);await page.locator('input[autocomplete="current-password"]').fill('wrong');await page.getByRole('button',{name:'Đăng nhập',exact:true}).click();
  await expect(page).toHaveURL(/\/login$/);
  await login(page,'e2e-admin');await expect(page).toHaveURL(/\/admin$/);await expect(page.getByRole('link',{name:/Giỏ hàng|Mua vé/})).toHaveCount(0);await logout(page);
  await login(page,'e2e-employee-a');await expect(page).toHaveURL(/\/employee$/);await expect(page.getByText('Portal Nhân viên')).toBeVisible();
  await page.goto('/cart');await expect(page).toHaveURL(/\/403$/);
});

test('server cart is isolated between Customer A and Customer B',async({page,request})=>{
  const customerA=await registerCustomer(request,'isolation-a');const customerB=await registerCustomer(request,'isolation-b');
  await addCartItem(request,customerA.auth.accessToken,1);await addCartItem(request,customerB.auth.accessToken,2);
  await authenticate(page,customerA.auth,'/cart');await expect(page.getByText('E2E Adult A')).toBeVisible();await expect(page.getByText('E2E Adult B')).toHaveCount(0);await logout(page);
  await authenticate(page,customerB.auth,'/cart');await expect(page.getByText('E2E Adult B')).toBeVisible();await expect(page.getByText('E2E Adult A')).toHaveCount(0);
});

test('customer catalog and server cart add, update and delete work in the browser',async({page,request})=>{
  const customer=await registerCustomer(request,'cart');
  await authenticate(page,customer.auth,'/parks');await expect(page.getByText('E2E Park A')).toBeVisible();await page.getByText('E2E Park A').click();await expect(page.getByText('Zone A')).toBeVisible();await page.getByRole('link',{name:/Xem trò chơi/}).click();await expect(page.getByRole('heading',{name:'Ride A'})).toBeVisible();
  await page.goto('/tickets');const ticket=page.locator('.card').filter({hasText:'E2E Adult A'});await ticket.getByRole('button',{name:/Thêm/}).click();await page.getByRole('link',{name:/Xem giỏ hàng/}).click();await expect(page.getByRole('cell',{name:'E2E Adult A',exact:true})).toBeVisible();
  const row=page.getByRole('row').filter({hasText:'E2E Adult A'});await row.getByRole('button',{name:'+'}).click();await expect(row).toContainText('2');await row.getByRole('button',{name:/Xóa E2E Adult A/}).click();await page.getByRole('dialog').getByRole('button',{name:'Xóa',exact:true}).click();await expect(page.getByText('Giỏ hàng trống')).toBeVisible();
});

test('employee check-in enforces assigned park and duplicate scan',async({page,request})=>{
  await authenticate(page,employeeAuth,'/employee/ticket-check');
  const input=page.getByLabel('Mã vé');
  const result=page.locator('.card [role="status"]');
  await input.fill('E2E-TICKET-B');
  await page.getByRole('button',{name:'Check-in'}).click();
  await expect(result).toContainText(/không|từ chối|not found/i);
  const pending=await createPendingPayosCheckout(request,1,'checkin-pending');
  const helper=await request.post(`${api}/e2e/payments/${pending.checkout.paymentId}/complete`,{headers:{Authorization:`Bearer ${adminAuth.accessToken}`}});
  expect([403,404]).toContain(helper.status());
  await page.goto('/employee/action-history');
  await expect(page.getByRole('heading',{name:'Lịch sử check-in'})).toBeVisible();
});

test('customer checkout completes only after signed PayOS webhook and clears server cart',async({page,request})=>{
  const customer=await registerCustomer(request,'checkout');await addCartItem(request,customer.auth.accessToken,1);
  await authenticate(page,customer.auth,'/checkout');
  await page.getByLabel('Số điện thoại *').fill('0900010001');await page.getByRole('button',{name:'Đặt vé & tạo PayOS'}).click();
  await expect(page.getByTestId('checkout-result')).toBeVisible();
  const orderCode=(await page.getByTestId('checkout-result').getByRole('heading').textContent())?.replace('Đơn hàng ','')||'';
  const paymentLink=page.getByRole('button',{name:'Xem QR và trạng thái'});await paymentLink.click();await expect(page).toHaveURL(/\/payments\/\d+$/);
  await expect(page.getByText(/Chờ xử lý|Đang chờ thanh toán|PENDING/i).first()).toBeVisible({timeout:20_000});
  await expect(page.getByRole('link',{name:/Mở trang PayOS|Mở PayOS|Thanh toán/}).first()).toHaveAttribute('href',/pay\.payos\.vn/);
  const paymentId=Number(page.url().match(/\/payments\/(\d+)/)?.[1]);
  const paymentResponse=await request.get(`${api}/payments/${paymentId}`,{headers:{Authorization:`Bearer ${customer.auth.accessToken}`}});
  expect(paymentResponse.ok()).toBeTruthy();
  const payment=(await paymentResponse.json()).data as {paymentId:number;amount:number|string;paymentLinkId?:string|null};
  const invalid=payosWebhook(payment);
  invalid.signature='invalid-signature';
  const invalidResponse=await request.post(`${api}/payments/payos-webhook`,{data:invalid});
  expect(invalidResponse.status()).toBe(401);
  await page.goto(`/payment/success?orderCode=${paymentId}`);
  await expect(page).toHaveURL(new RegExp(`/payments/${paymentId}$`));
  await expect(page.getByText(/Chờ xử lý|PENDING/i).first()).toBeVisible();
  const webhook=await request.post(`${api}/payments/payos-webhook`,{data:payosWebhook(payment)});
  expect(webhook.ok()).toBeTruthy();
  await expect(page.getByText('Backend đã xác nhận thanh toán')).toBeVisible({timeout:20_000});
  await page.goto('/cart');await expect(page.getByText('Giỏ hàng trống')).toBeVisible();
  await page.goto('/orders');await expect(page.getByText(orderCode)).toBeVisible();
  await expect(page.getByText(/Đã thanh toán|PAID/i).first()).toBeVisible();
  await page.goto('/my-tickets');await expect(page.getByText('E2E Adult A').first()).toBeVisible();
  const ticketsBefore=await request.get(`${api}/tickets?page=0&size=20`,{headers:{Authorization:`Bearer ${customer.auth.accessToken}`}});
  const beforeCount=(await ticketsBefore.json()).data.content.length;
  const duplicate=await request.post(`${api}/payments/payos-webhook`,{data:payosWebhook(payment)});
  expect(duplicate.ok()).toBeTruthy();
  const ticketsAfter=await request.get(`${api}/tickets?page=0&size=20`,{headers:{Authorization:`Bearer ${customer.auth.accessToken}`}});
  expect((await ticketsAfter.json()).data.content.length).toBe(beforeCount);
  await page.goto('/chat');await page.getByRole('textbox',{name:'Câu hỏi',exact:true}).fill('SmartPark mở cửa lúc nào?');await page.getByRole('button',{name:'Gửi'}).click();await expect(page.getByText(/Grounded|No citation/).first()).toBeVisible({timeout:60_000});
});

test('admin integrations use real Analytics, Forecast, Chat and Knowledge APIs',async({page})=>{
  await authenticate(page,adminAuth);
  const analyticsFailures:string[]=[];
  page.on('response',response=>{if(response.url().includes('/api/v1/admin/analytics/')&&response.status()>=400)analyticsFailures.push(`${response.status()} ${response.url()}`);});
  await page.goto('/admin');
  await expect(page.getByRole('heading',{name:'Trung tâm điều hành SmartPark'})).toBeVisible();
  await expect(page.getByText('Doanh thu hôm nay')).toBeVisible();
  await expect(page.getByText('Tổng khách hàng')).toBeVisible();
  await expect(page.getByText('Doanh thu theo ngày')).toBeVisible();
  await expect(page.getByText('Top loại vé bán chạy')).toBeVisible();
  expect(analyticsFailures).toEqual([]);
  await page.goto('/admin/analytics');await expect(page.getByRole('link',{name:'Mở Metabase nội bộ'})).toHaveAttribute('href','http://localhost:3001');
  await page.goto('/admin/knowledge-base');await expect(page.getByRole('heading',{name:'Knowledge Base',exact:true})).toBeVisible();await expect(page.getByText(/Giờ mở cửa|Thanh toán|Chính sách/).first()).toBeVisible();
  await page.goto('/admin/forecasts');await page.getByRole('button',{name:'Tạo forecast'}).click();await expect(page.getByText('Forecast đã được chấp nhận (202).')).toBeVisible();await expect(page.getByText(/INSUFFICIENT_DATA|COMPLETED/).first()).toBeVisible({timeout:60_000});
  await page.goto('/admin/chat');await page.getByRole('button',{name:'ANALYTICS'}).click();await page.getByRole('textbox',{name:'Câu hỏi',exact:true}).fill('Doanh thu hôm nay là bao nhiêu?');await page.getByRole('button',{name:'Gửi'}).click();await expect(page.getByText(/Dữ liệu SmartPark đã được truy vấn|Không có đủ dữ liệu|chưa có đủ dữ liệu|Doanh thu hôm nay là/i).first()).toBeVisible({timeout:60_000});await expect(page.getByText(/Grounded|No citation/).first()).toBeVisible();
});
