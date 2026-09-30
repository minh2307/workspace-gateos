import { act, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { PayOSPaymentPanel } from '../components/PayOSPaymentPanel';
import { paymentService } from '../services/orderService';
import type { Payment } from '../types';

vi.mock('../services/orderService', () => ({ paymentService: { getPayment: vi.fn(), cancel: vi.fn() } }));

const pending: Payment = {
  paymentId: 91, paymentCode: 'PAY-91', orderCode: 'ORD-91', payosOrderCode: 91,
  method: 'PAYOS', amount: 250000, currency: 'VND', status: 'PENDING',
  checkoutUrl: 'https://pay.payos.vn/web/real-link', paymentLinkId: 'real-link',
  qrCode: '00020101021238570010A00000072701270006970422011312345678901230208QRIBFTTA530370454062500005802VN',
  description: 'SP91', account: { bin: '970422', accountNumber: '1234567890', accountName: 'SMARTPARK' },
  expiresAt: new Date(Date.now() + 15 * 60_000).toISOString(),
};

describe('embedded PayOS payment panel', () => {
  beforeEach(() => { vi.clearAllMocks(); vi.mocked(paymentService.getPayment).mockResolvedValue({ status: 200, message: 'OK', data: pending }); });
  afterEach(() => vi.useRealTimers());

  it('renders QR from provider payload and never redirects automatically', () => {
    const before = window.location.href;
    render(<MemoryRouter><PayOSPaymentPanel initialPayment={pending} poll={false}/></MemoryRouter>);
    expect(screen.getByLabelText('Mã QR PayOS cho đơn SmartPark')).toBeInTheDocument();
    expect(screen.getByText(/250[.\s]000/)).toBeInTheDocument();
    expect(screen.getByText('SP91')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Mở trang PayOS/ })).toHaveAttribute('href', pending.checkoutUrl);
    expect(window.location.href).toBe(before);
  });

  it('copies the exact transfer description', async () => {
    const writeText = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText } });
    render(<MemoryRouter><PayOSPaymentPanel initialPayment={pending} poll={false}/></MemoryRouter>);
    await userEvent.click(screen.getByRole('button', { name: 'Sao chép nội dung chuyển khoản' }));
    expect(writeText).toHaveBeenCalledWith('SP91');
  });

  it('cleans up payment polling on unmount', async () => {
    vi.useFakeTimers();
    const view = render(<MemoryRouter><PayOSPaymentPanel initialPayment={pending}/></MemoryRouter>);
    await act(async () => { vi.advanceTimersByTime(3000); });
    expect(paymentService.getPayment).toHaveBeenCalledTimes(1);
    view.unmount();
    await act(async () => { vi.advanceTimersByTime(9000); });
    expect(paymentService.getPayment).toHaveBeenCalledTimes(1);
  });

  it('renders verified success and expired states', () => {
    const success = render(<MemoryRouter><PayOSPaymentPanel initialPayment={{ ...pending, status: 'SUCCESS' }} poll={false}/></MemoryRouter>);
    expect(screen.getByTestId('payos-success')).toHaveTextContent('Thanh toán thành công');
    success.unmount();
    render(<MemoryRouter><PayOSPaymentPanel initialPayment={{ ...pending, status: 'EXPIRED' }} poll={false}/></MemoryRouter>);
    expect(screen.getByText('Mã thanh toán không còn hiệu lực')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Hủy đơn/ })).not.toBeInTheDocument();
  });
});
