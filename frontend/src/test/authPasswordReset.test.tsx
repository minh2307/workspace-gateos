import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ForgotPasswordPage } from '../pages/auth';
import { authService } from '../services/authService';

vi.mock('../services/authService', () => ({
  authService: {
    requestPasswordResetOtp: vi.fn(),
    resendPasswordResetOtp: vi.fn(),
    verifyPasswordResetOtp: vi.fn(),
    resetPassword: vi.fn(),
  },
}));

describe('password recovery OTP UI', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
    sessionStorage.clear();
    window.history.replaceState({}, '', '/auth/forgot-password');
  });

  async function requestOtp() {
    vi.mocked(authService.requestPasswordResetOtp).mockResolvedValue({ status: 200, message: 'generic', data: null });
    render(<MemoryRouter><ForgotPasswordPage /></MemoryRouter>);
    await userEvent.type(screen.getByLabelText(/Email tài khoản/i), ' PERSON@Example.com ');
    await userEvent.click(screen.getByRole('button', { name: /Gửi mã xác nhận/i }));
  }

  it('uses a generic request response and advances to OTP entry', async () => {
    await requestOtp();
    expect(await screen.findByText(/Nếu email hợp lệ và tồn tại/i)).toBeInTheDocument();
    expect(screen.getByText(/Spam hoặc Quảng cáo \(Promotions\)/i)).toBeInTheDocument();
    expect(authService.requestPasswordResetOtp).toHaveBeenCalledWith('person@example.com');
    expect(screen.getByLabelText(/Mã xác nhận gồm 6 chữ số/i)).toBeInTheDocument();
  });

  it('does not call the request API for invalid email', async () => {
    render(<MemoryRouter><ForgotPasswordPage /></MemoryRouter>);
    await userEvent.type(screen.getByLabelText(/Email tài khoản/i), 'invalid');
    await userEvent.click(screen.getByRole('button', { name: /Gửi mã xác nhận/i }));
    expect(authService.requestPasswordResetOtp).not.toHaveBeenCalled();
  });

  it('requires exactly six OTP digits and keeps the reset session out of browser storage and URL', async () => {
    await requestOtp();
    await userEvent.type(screen.getByLabelText(/Mã xác nhận gồm 6 chữ số/i), '12ab34');
    await userEvent.click(screen.getByRole('button', { name: /Xác nhận mã/i }));
    expect(await screen.findByRole('alert')).toHaveTextContent(/đúng 6 chữ số/i);
    expect(authService.verifyPasswordResetOtp).not.toHaveBeenCalled();

    vi.mocked(authService.verifyPasswordResetOtp).mockResolvedValue({ status: 200, message: 'ok', data: { resetSessionToken: 'memory-only-session', expiresInSeconds: 600 } });
    await userEvent.clear(screen.getByLabelText(/Mã xác nhận gồm 6 chữ số/i));
    await userEvent.type(screen.getByLabelText(/Mã xác nhận gồm 6 chữ số/i), '123456');
    await userEvent.click(screen.getByRole('button', { name: /Xác nhận mã/i }));
    expect(await screen.findByLabelText(/^Mật khẩu mới/i)).toBeInTheDocument();
    expect(authService.verifyPasswordResetOtp).toHaveBeenCalledWith('person@example.com', '123456');
    expect(window.location.href).not.toContain('memory-only-session');
    expect(JSON.stringify({ ...localStorage })).not.toContain('memory-only-session');
    expect(JSON.stringify({ ...sessionStorage })).not.toContain('memory-only-session');
  });

  it('clears OTP state when changing email', async () => {
    await requestOtp();
    await userEvent.type(screen.getByLabelText(/Mã xác nhận gồm 6 chữ số/i), '123456');
    await userEvent.click(screen.getByRole('button', { name: /Đổi email/i }));
    expect(await screen.findByLabelText(/Email tài khoản/i)).toHaveValue('person@example.com');
    expect(screen.queryByLabelText(/Mã xác nhận gồm 6 chữ số/i)).not.toBeInTheDocument();
  });

  it('does not reset when confirmation differs', async () => {
    await requestOtp();
    vi.mocked(authService.verifyPasswordResetOtp).mockResolvedValue({ status: 200, message: 'ok', data: { resetSessionToken: 'memory-only-session', expiresInSeconds: 600 } });
    await userEvent.type(screen.getByLabelText(/Mã xác nhận gồm 6 chữ số/i), '123456');
    await userEvent.click(screen.getByRole('button', { name: /Xác nhận mã/i }));
    await userEvent.type(screen.getByLabelText(/^Mật khẩu mới/i), 'NewPassword1');
    await userEvent.type(screen.getByLabelText(/^Xác nhận mật khẩu/i), 'Different2');
    await userEvent.click(screen.getByRole('button', { name: /^Đặt lại mật khẩu$/i }));
    expect(await screen.findByRole('alert')).toHaveTextContent(/không khớp/i);
    expect(authService.resetPassword).not.toHaveBeenCalled();
  });
});
