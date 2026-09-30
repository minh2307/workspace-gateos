import React, { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Eye, EyeOff, FerrisWheel } from 'lucide-react';
import { useAuthStore } from '../../stores/authStore';
import { useCartStore } from '../../stores/cartStore';
import { authService } from '../../services/authService';
import { profileService } from '../../services/profileService';
import { ROUTES, MESSAGES } from '../../constants';
import { isValidEmail, getDeviceId } from '../../utils';
import { getDefaultRouteByRole } from '../../utils/auth';
import toast from 'react-hot-toast';
import './auth.css';
export { ForgotPasswordOtpPage as ForgotPasswordPage, ForgotPasswordOtpPage as ResetPasswordPage } from './ForgotPasswordOtpPage';

export function LoginPage() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPw, setShowPw] = useState(false);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [loading, setLoading] = useState(false);
  const navigate = useNavigate();
  const { login, isAuthenticated, user } = useAuthStore();
  const { load, resetMemory } = useCartStore();

  useEffect(() => {
    if (isAuthenticated && user) navigate(getDefaultRouteByRole(user.role), { replace: true });
  }, [isAuthenticated, navigate, user]);

  const validate = () => {
    const e: Record<string, string> = {};
    if (!email.trim()) e.email = 'Vui lòng nhập tên đăng nhập.';
    if (!password.trim()) e.password = 'Vui lòng nhập mật khẩu.';
    setErrors(e);
    return Object.keys(e).length === 0;
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!validate() || loading) return;
    setLoading(true);
    try {
      const res = await authService.login({ username: email, password, deviceId: getDeviceId() });
      const loggedInUser = login(res.data);
      if (loggedInUser.role === 'CUSTOMER') await load();
      else resetMemory();
      toast.success(MESSAGES.LOGIN_SUCCESS);
      navigate(getDefaultRouteByRole(loggedInUser.role));
    } catch (err: unknown) {
      const msg = (err as { message?: string })?.message || 'Đăng nhập thất bại.';
      toast.error(msg);
    } finally { setLoading(false); }
  };

  return (
    <div className="auth-page">
      <div className="auth-card">
        <div className="auth-header"><span className="auth-logo"><FerrisWheel size={34} /></span><h1>Đăng nhập</h1><p className="text-muted">Chào mừng bạn đến với SmartPark</p></div>
        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label className="form-label">Tên đăng nhập<span className="required">*</span></label>
            <input className={`form-input ${errors.email ? 'error' : ''}`} type="text" value={email} onChange={e => setEmail(e.target.value)} placeholder="Tên đăng nhập" autoComplete="username" />
            {errors.email && <p className="form-error">{errors.email}</p>}
          </div>
          <div className="form-group">
            <label className="form-label">Mật khẩu<span className="required">*</span></label>
            <div className="input-wrapper">
              <input className={`form-input ${errors.password ? 'error' : ''}`} type={showPw ? 'text' : 'password'} value={password} onChange={e => setPassword(e.target.value)} placeholder="••••••" autoComplete="current-password" />
              <button type="button" className="input-icon" onClick={() => setShowPw(!showPw)} aria-label={showPw ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}>{showPw ? <EyeOff size={17} /> : <Eye size={17} />}</button>
            </div>
            {errors.password && <p className="form-error">{errors.password}</p>}
          </div>
          <button className="btn btn-primary btn-lg" style={{ width: '100%' }} disabled={loading} type="submit">
            {loading ? <><span className="spinner" /> Đang xử lý...</> : 'Đăng nhập'}
          </button>
        </form>
        <div className="auth-links">
          <Link to={ROUTES.FORGOT_PASSWORD}>Quên mật khẩu?</Link>
          <p>Chưa có tài khoản? <Link to={ROUTES.REGISTER}>Đăng ký</Link></p>
        </div>
      </div>
    </div>
  );
}

export function RegisterPage() {
  const [form, setForm] = useState({ username: '', email: '', password: '', confirmPassword: '' });
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [loading, setLoading] = useState(false);
  const navigate = useNavigate();

  const validate = () => {
    const e: Record<string, string> = {};
    if (!form.username.trim() || form.username.length < 3) e.username = 'Tên đăng nhập tối thiểu 3 ký tự.';
    if (!isValidEmail(form.email)) e.email = 'Email không hợp lệ.';
    if (!/^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z]).{8,}$/.test(form.password)) e.password = 'Mật khẩu tối thiểu 8 ký tự, gồm chữ hoa, chữ thường và số.';
    if (form.password !== form.confirmPassword) e.confirmPassword = 'Mật khẩu không khớp.';
    setErrors(e);
    return Object.keys(e).length === 0;
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!validate() || loading) return;
    setLoading(true);
    try {
      await authService.register({ username: form.username, email: form.email, password: form.password });
      toast.success(MESSAGES.REGISTER_SUCCESS);
      navigate(ROUTES.LOGIN);
    } catch (err: unknown) { toast.error((err as { message?: string })?.message || 'Đăng ký thất bại.'); }
    finally { setLoading(false); }
  };

  const upd = (field: string) => (e: React.ChangeEvent<HTMLInputElement>) => setForm(f => ({ ...f, [field]: e.target.value }));

  return (
    <div className="auth-page">
      <div className="auth-card">
        <div className="auth-header"><span className="auth-logo"><FerrisWheel size={34} /></span><h1>Đăng ký</h1><p className="text-muted">Tạo tài khoản SmartPark mới</p></div>
        <form onSubmit={handleSubmit}>
          {(['username', 'email', 'password', 'confirmPassword'] as const).map(field => (
            <div className="form-group" key={field}>
              <label className="form-label">{{ username: 'Tên đăng nhập', email: 'Email', password: 'Mật khẩu', confirmPassword: 'Xác nhận mật khẩu' }[field]}<span className="required">*</span></label>
              <input className={`form-input ${errors[field] ? 'error' : ''}`} type={field.includes('assword') ? 'password' : field === 'email' ? 'email' : 'text'} value={form[field]} onChange={upd(field)} />
              {errors[field] && <p className="form-error">{errors[field]}</p>}
            </div>
          ))}
          <button className="btn btn-primary btn-lg" style={{ width: '100%' }} disabled={loading} type="submit">{loading ? 'Đang xử lý...' : 'Đăng ký'}</button>
        </form>
        <div className="auth-links"><p>Đã có tài khoản? <Link to={ROUTES.LOGIN}>Đăng nhập</Link></p></div>
      </div>
    </div>
  );
}

export function ProfilePage() {
  const { user } = useAuthStore();
  const [form, setForm] = useState({
    fullName: user?.fullName || '',
    phone: user?.phone || '',
    address: user?.address || '',
  });
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    profileService.get().then(response => setForm({ fullName: response.data.fullName || '', phone: response.data.phone || '', address: response.data.address || '' }))
      .catch(() => toast.error('Không thể tải hồ sơ.'));
  }, []);

  const validate = () => {
    const nextErrors: Record<string, string> = {};
    if (!form.fullName.trim() || form.fullName.trim().length < 2) nextErrors.fullName = 'Họ tên tối thiểu 2 ký tự.';
    if (form.phone && !/^[0-9+\-\s]{8,15}$/.test(form.phone)) nextErrors.phone = 'Số điện thoại không hợp lệ.';
    setErrors(nextErrors);
    return Object.keys(nextErrors).length === 0;
  };

  const handleSave = async (event: React.FormEvent) => {
    event.preventDefault();
    if (!user || !validate() || saving) return;
    setSaving(true);
    try {
      await profileService.update({ fullName: form.fullName.trim(), phone: form.phone.trim(), address: form.address.trim() });
      toast.success('Cập nhật hồ sơ thành công.');
    } catch {
      toast.error('Không thể cập nhật hồ sơ.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div><div className="page-header"><h1>Hồ sơ cá nhân</h1></div>
      <form className="card" style={{ maxWidth: 680 }} onSubmit={handleSave}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 16, marginBottom: 24 }}>
          {user?.avatarUrl ? <img src={user.avatarUrl} alt="" className="profile-avatar-img" /> : <div className="user-avatar" style={{ width: 64, height: 64, fontSize: '1.5rem' }}>{user?.fullName?.charAt(0)}</div>}
          <div><h2>{user?.fullName}</h2><p className="text-muted">{user?.email}</p><p className="text-sm text-muted">Hạng thành viên: {user?.membershipTier || 'Chưa có'}</p></div>
        </div>
        <div className="grid grid-2" style={{ gap: 16 }}>
          <div className="form-group">
            <label className="form-label">Họ tên<span className="required">*</span></label>
            <input className={`form-input ${errors.fullName ? 'error' : ''}`} value={form.fullName} onChange={e => setForm(f => ({ ...f, fullName: e.target.value }))} />
            {errors.fullName && <p className="form-error">{errors.fullName}</p>}
          </div>
          <div className="form-group">
            <label className="form-label">Số điện thoại</label>
            <input className={`form-input ${errors.phone ? 'error' : ''}`} value={form.phone} onChange={e => setForm(f => ({ ...f, phone: e.target.value }))} />
            {errors.phone && <p className="form-error">{errors.phone}</p>}
          </div>
          <div className="form-group" style={{ gridColumn: '1 / -1' }}>
            <label className="form-label">Địa chỉ</label>
            <input className="form-input" value={form.address} onChange={e => setForm(f => ({ ...f, address: e.target.value }))} />
          </div>
          <div><p className="text-sm text-muted">User ID</p><p className="font-semibold">{user?.id}</p></div>
          <div><p className="text-sm text-muted">Vai trò</p><p className="font-semibold">{user?.role}</p></div>
        </div>
        <div className="flex gap-sm" style={{ marginTop: 24 }}><button type="submit" className="btn btn-primary" disabled={saving}>{saving ? <><span className="spinner" /> Đang lưu...</> : 'Lưu thay đổi'}</button><Link to={ROUTES.CHANGE_PASSWORD} className="btn btn-secondary">Đổi mật khẩu</Link></div>
      </form>
    </div>
  );
}

export function ChangePasswordPage() {
  const [form, setForm] = useState({ currentPassword: '', newPassword: '', confirmPassword: '' });
  const [loading, setLoading] = useState(false);
  const navigate = useNavigate();
  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!/^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z]).{8,}$/.test(form.newPassword)) { toast.error('Mật khẩu mới tối thiểu 8 ký tự, gồm chữ hoa, chữ thường và số.'); return; }
    if (form.newPassword !== form.confirmPassword) { toast.error('Mật khẩu xác nhận không khớp.'); return; }
    setLoading(true);
    try {
      await authService.changePassword({ currentPassword: form.currentPassword, newPassword: form.newPassword });
      toast.success('Đổi mật khẩu thành công!');
      navigate(ROUTES.PROFILE);
    } catch (err: unknown) { toast.error((err as { message?: string })?.message || 'Đổi mật khẩu thất bại.'); }
    finally { setLoading(false); }
  };
  return (
    <div><div className="page-header"><h1>Đổi mật khẩu</h1></div>
      <form className="card" style={{ maxWidth: 500 }} onSubmit={handleSubmit}>
        {['currentPassword', 'newPassword', 'confirmPassword'].map(field => (
          <div className="form-group" key={field}>
            <label className="form-label">{{ currentPassword: 'Mật khẩu hiện tại', newPassword: 'Mật khẩu mới', confirmPassword: 'Xác nhận mật khẩu mới' }[field]}</label>
            <input className="form-input" type="password" value={form[field as keyof typeof form]} onChange={e => setForm(f => ({ ...f, [field]: e.target.value }))} />
          </div>
        ))}
        <button className="btn btn-primary" type="submit" disabled={loading}>{loading ? 'Đang xử lý...' : 'Đổi mật khẩu'}</button>
      </form>
    </div>
  );
}
