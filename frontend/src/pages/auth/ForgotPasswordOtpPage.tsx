import { useEffect, useState } from 'react';
import { Eye, EyeOff, KeyRound, Lock } from 'lucide-react';
import { Link, useNavigate } from 'react-router-dom';
import toast from 'react-hot-toast';
import { ROUTES } from '../../constants';
import { authService } from '../../services/authService';
import { isValidEmail } from '../../utils';

type Step = 'email' | 'otp' | 'password';

const PASSWORD_POLICY = /^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z]).{8,}$/;
const GENERIC_MESSAGE = 'Nếu email hợp lệ và tồn tại trong hệ thống, mã xác nhận sẽ được gửi.';

export function ForgotPasswordOtpPage() {
  const navigate = useNavigate();
  const [step, setStep] = useState<Step>('email');
  const [email, setEmail] = useState('');
  const [otp, setOtp] = useState('');
  const [resetSessionToken, setResetSessionToken] = useState('');
  const [passwords, setPasswords] = useState({ newPassword: '', confirmPassword: '' });
  const [cooldown, setCooldown] = useState(0);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [showNewPassword, setShowNewPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);

  useEffect(() => {
    if (cooldown <= 0) return;
    const timer = window.setInterval(() => setCooldown(value => Math.max(0, value - 1)), 1_000);
    return () => window.clearInterval(timer);
  }, [cooldown]);

  const normalizedEmail = () => email.trim().toLowerCase();
  const changeEmail = () => {
    setStep('email');
    setOtp('');
    setResetSessionToken('');
    setPasswords({ newPassword: '', confirmPassword: '' });
    setCooldown(0);
    setError('');
  };

  const requestOtp = async (event: React.FormEvent) => {
    event.preventDefault();
    const canonicalEmail = normalizedEmail();
    if (!isValidEmail(canonicalEmail)) {
      setError('Vui lòng nhập email hợp lệ.');
      return;
    }
    setLoading(true);
    setError('');
    try {
      await authService.requestPasswordResetOtp(canonicalEmail);
      setEmail(canonicalEmail);
      setStep('otp');
      setCooldown(60);
      toast.success(GENERIC_MESSAGE);
    } catch (err: unknown) {
      setError((err as { status?: number })?.status === 429 ? 'Bạn đã yêu cầu quá nhiều lần. Vui lòng thử lại sau.' : 'Không thể xử lý yêu cầu lúc này.');
    } finally {
      setLoading(false);
    }
  };

  const verifyOtp = async (event: React.FormEvent) => {
    event.preventDefault();
    if (!/^\d{6}$/.test(otp)) {
      setError('Mã xác nhận phải gồm đúng 6 chữ số.');
      return;
    }
    setLoading(true);
    setError('');
    try {
      const response = await authService.verifyPasswordResetOtp(normalizedEmail(), otp);
      setResetSessionToken(response.data.resetSessionToken);
      setOtp('');
      setStep('password');
    } catch (err: unknown) {
      const code = (err as { code?: string })?.code;
      setError(code === 'ERR-AUTH-OTP-EXPIRED' ? 'Mã xác nhận đã hết hạn. Vui lòng gửi mã mới.'
        : code === 'ERR-AUTH-OTP-LOCKED' ? 'Mã xác nhận đã bị khóa. Vui lòng gửi mã mới.'
          : 'Mã xác nhận không hợp lệ.');
    } finally {
      setLoading(false);
    }
  };

  const resendOtp = async () => {
    if (cooldown > 0 || loading) return;
    setLoading(true);
    setError('');
    try {
      await authService.resendPasswordResetOtp(normalizedEmail());
      setOtp('');
      setCooldown(60);
      toast.success(GENERIC_MESSAGE);
    } catch (err: unknown) {
      setError((err as { status?: number })?.status === 429 ? 'Bạn đã yêu cầu quá nhiều lần. Vui lòng thử lại sau.' : 'Không thể gửi mã mới lúc này.');
    } finally {
      setLoading(false);
    }
  };

  const resetPassword = async (event: React.FormEvent) => {
    event.preventDefault();
    if (!resetSessionToken) {
      changeEmail();
      setError('Phiên xác nhận đã hết hạn. Vui lòng yêu cầu mã mới.');
      return;
    }
    if (!PASSWORD_POLICY.test(passwords.newPassword)) {
      setError('Mật khẩu tối thiểu 8 ký tự, gồm chữ hoa, chữ thường và số.');
      return;
    }
    if (passwords.newPassword !== passwords.confirmPassword) {
      setError('Mật khẩu xác nhận không khớp.');
      return;
    }
    setLoading(true);
    setError('');
    try {
      await authService.resetPassword(resetSessionToken, passwords.newPassword, passwords.confirmPassword);
      setResetSessionToken('');
      setPasswords({ newPassword: '', confirmPassword: '' });
      toast.success('Đổi mật khẩu thành công. Vui lòng đăng nhập lại.');
      navigate(ROUTES.LOGIN, { replace: true });
    } catch (err: unknown) {
      const code = (err as { code?: string })?.code;
      setError(code === 'ERR-AUTH-RESET-EXPIRED' ? 'Phiên đặt lại mật khẩu đã hết hạn. Vui lòng yêu cầu mã mới.'
        : code === 'ERR-AUTH-RESET-USED' ? 'Phiên đặt lại mật khẩu đã được sử dụng. Vui lòng yêu cầu mã mới.'
          : 'Không thể đặt lại mật khẩu. Vui lòng xác nhận lại mã.');
    } finally {
      setLoading(false);
    }
  };

  return <div className="auth-page"><div className="auth-card">
    <div className="auth-header"><span className="auth-logo"><KeyRound size={32} /></span><h1>Quên mật khẩu</h1><p className="text-muted">Khôi phục tài khoản SmartPark</p></div>
    <p className="text-muted" aria-live="polite">Bước {step === 'email' ? '1/3: nhập email' : step === 'otp' ? '2/3: xác nhận mã' : '3/3: tạo mật khẩu mới'}</p>
    {error && <p className="auth-alert" role="alert">{error}</p>}
    {step === 'email' && <form onSubmit={requestOtp}>
      <div className="form-group"><label className="form-label" htmlFor="forgot-email">Email tài khoản<span className="required">*</span></label><input id="forgot-email" className="form-input" type="email" value={email} onChange={event => setEmail(event.target.value)} autoComplete="email" /></div>
      <button className="btn btn-primary btn-lg" style={{ width: '100%' }} disabled={loading}>{loading ? 'Đang gửi...' : 'Gửi mã xác nhận'}</button>
    </form>}
    {step === 'otp' && <form noValidate onSubmit={verifyOtp}>
      <div className="empty-state"><div className="empty-icon"><Lock size={30} /></div><h3>Kiểm tra email</h3><p>{GENERIC_MESSAGE} Hãy kiểm tra cả thư mục Spam hoặc Quảng cáo (Promotions).</p></div>
      <div className="form-group"><label className="form-label" htmlFor="reset-otp">Mã xác nhận gồm 6 chữ số<span className="required">*</span></label><input id="reset-otp" className="form-input" value={otp} onChange={event => setOtp(event.target.value.replace(/\D/g, '').slice(0, 6))} inputMode="numeric" autoComplete="one-time-code" pattern="\d{6}" maxLength={6} /></div>
      <button className="btn btn-primary btn-lg" style={{ width: '100%' }} disabled={loading}>{loading ? 'Đang xác nhận...' : 'Xác nhận mã'}</button>
      <button type="button" className="btn btn-secondary" style={{ width: '100%', marginTop: 12 }} disabled={loading || cooldown > 0} onClick={resendOtp}>{cooldown > 0 ? `Gửi lại mã sau ${cooldown}s` : 'Gửi lại mã'}</button>
    </form>}
    {step === 'password' && <form onSubmit={resetPassword}>
      <div className="form-group"><label className="form-label" htmlFor="new-password">Mật khẩu mới<span className="required">*</span></label><div className="input-wrapper"><input id="new-password" className="form-input" type={showNewPassword ? 'text' : 'password'} value={passwords.newPassword} onChange={event => setPasswords(value => ({ ...value, newPassword: event.target.value }))} autoComplete="new-password" /><button type="button" className="input-icon" onClick={() => setShowNewPassword(value => !value)} aria-label={showNewPassword ? 'Ẩn mật khẩu mới' : 'Hiện mật khẩu mới'}>{showNewPassword ? <EyeOff size={17} /> : <Eye size={17} />}</button></div><p className="password-requirements">Tối thiểu 8 ký tự, có chữ hoa, chữ thường và số.</p></div>
      <div className="form-group"><label className="form-label" htmlFor="confirm-password">Xác nhận mật khẩu<span className="required">*</span></label><div className="input-wrapper"><input id="confirm-password" className="form-input" type={showConfirmPassword ? 'text' : 'password'} value={passwords.confirmPassword} onChange={event => setPasswords(value => ({ ...value, confirmPassword: event.target.value }))} autoComplete="new-password" /><button type="button" className="input-icon" onClick={() => setShowConfirmPassword(value => !value)} aria-label={showConfirmPassword ? 'Ẩn mật khẩu xác nhận' : 'Hiện mật khẩu xác nhận'}>{showConfirmPassword ? <EyeOff size={17} /> : <Eye size={17} />}</button></div></div>
      <button className="btn btn-primary btn-lg" style={{ width: '100%' }} disabled={loading}>{loading ? 'Đang cập nhật...' : 'Đặt lại mật khẩu'}</button>
    </form>}
    {step !== 'password' && <div className="auth-links">{step === 'otp' && <button type="button" className="btn btn-link" onClick={changeEmail}>Đổi email</button>}<Link to={ROUTES.LOGIN}>← Quay lại đăng nhập</Link></div>}
  </div></div>;
}
