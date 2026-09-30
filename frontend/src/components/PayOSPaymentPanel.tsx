import { useCallback, useEffect, useId, useRef, useState } from 'react';
import { Check, CheckCircle2, Copy, Download, ExternalLink, QrCode, ShieldCheck, Smartphone, X } from 'lucide-react';
import { Link } from 'react-router-dom';
import { QRCodeSVG } from 'qrcode.react';
import { paymentService } from '../services/orderService';
import { useCartStore } from '../stores/cartStore';
import type { Payment } from '../types';
import { formatCurrency, formatTimeRemaining } from '../utils';
import { shouldPollPayment, TERMINAL_PAYMENT_STATUSES } from '../utils/payment';
import { ConfirmModal, StatusBadge } from './common';
import toast from 'react-hot-toast';

const MAX_POLL_MS = 5 * 60_000;

export function PayOSPaymentPanel({ initialPayment, poll = true }: { initialPayment: Payment; poll?: boolean }) {
  const [payment, setPayment] = useState(initialPayment);
  const [now, setNow] = useState(Date.now());
  const [cancelOpen, setCancelOpen] = useState(false);
  const [cancelling, setCancelling] = useState(false);
  const [copied, setCopied] = useState('');
  const started = useRef(Date.now());
  const svgId = `payos-qr-${useId().replaceAll(':', '')}`;
  const loadCart = useCartStore(state => state.load);

  const load = useCallback(async () => {
    try {
      const response = await paymentService.getPayment(payment.paymentId);
      setPayment(response.data);
      if (response.data.status === 'SUCCESS') await loadCart();
    } catch (exception) {
      toast.error((exception as { message?: string }).message || 'Không thể cập nhật trạng thái thanh toán.');
    }
  }, [loadCart, payment.paymentId]);

  useEffect(() => setPayment(initialPayment), [initialPayment]);
  useEffect(() => {
    if (!poll || TERMINAL_PAYMENT_STATUSES.has(payment.status)) return;
    const timer = window.setInterval(() => {
      if (shouldPollPayment(payment.status, started.current, Date.now(), MAX_POLL_MS)) void load();
      else window.clearInterval(timer);
    }, 3000);
    return () => window.clearInterval(timer);
  }, [load, payment.status, poll]);
  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, []);

  const remaining = payment.expiresAt
    ? Math.max(0, Math.floor((new Date(payment.expiresAt).getTime() - now) / 1000)) : 0;
  const inactive = payment.status === 'EXPIRED' || payment.status === 'CANCELLED' || remaining === 0;

  const copy = async (label: string, value?: string) => {
    if (!value) return;
    await navigator.clipboard.writeText(value);
    setCopied(label);
    window.setTimeout(() => setCopied(''), 1800);
    toast.success(`Đã sao chép ${label}.`);
  };

  const downloadQr = () => {
    const svg = document.getElementById(svgId);
    if (!svg) return;
    const source = new XMLSerializer().serializeToString(svg);
    const blob = new Blob([source], { type: 'image/svg+xml;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const anchor = document.createElement('a');
    anchor.href = url; anchor.download = `SmartPark-${payment.orderCode}-PayOS.svg`; anchor.click();
    URL.revokeObjectURL(url);
  };

  const cancel = async () => {
    setCancelling(true);
    try {
      const response = await paymentService.cancel(payment.paymentId);
      setPayment(response.data); setCancelOpen(false);
      await loadCart();
      toast.success('Đã hủy thanh toán và trả lại tồn kho.');
    } catch (exception) {
      toast.error((exception as { message?: string }).message || 'Không thể hủy thanh toán.');
    } finally { setCancelling(false); }
  };

  if (payment.status === 'SUCCESS') return <section className="payos-panel payos-success" data-testid="payos-success">
    <span className="payos-success-icon"><CheckCircle2 size={34}/></span>
    <div><p className="payos-eyebrow">PayOS đã xác minh webhook</p><h2>Thanh toán thành công</h2>
      <p>Đơn {payment.orderCode} đã được xác nhận và vé đã được phát hành.</p></div>
    <div className="payos-success-actions"><Link className="btn btn-primary" to="/my-tickets">Xem vé</Link><Link className="btn btn-secondary" to="/orders">Xem đơn</Link></div>
  </section>;

  return <section className={`payos-panel${inactive ? ' is-inactive' : ''}`} data-testid="embedded-payos-qr">
    <header className="payos-header">
      <div><p className="payos-eyebrow"><ShieldCheck size={15}/> Thanh toán bảo mật bởi PayOS</p>
        <h2>{inactive ? 'Mã thanh toán không còn hiệu lực' : 'Quét mã để hoàn tất đặt vé'}</h2>
        <p>SmartPark sẽ tự cập nhật sau khi PayOS xác minh giao dịch.</p></div>
      <div className="payos-status"><StatusBadge status={payment.status}/><strong>{formatTimeRemaining(remaining)}</strong></div>
    </header>

    <div className="payos-body">
      <div className="payos-qr-column">
        <div className="payos-qr-frame">
          {payment.qrCode ? <QRCodeSVG id={svgId} value={payment.qrCode} size={252} level="M" title="Mã QR PayOS cho đơn SmartPark" aria-label="Mã QR PayOS cho đơn SmartPark"/>
            : <div className="payos-qr-missing"><QrCode size={42}/><span>PayOS chưa trả mã QR</span></div>}
          {!inactive && <span className="payos-live-dot">Đang chờ thanh toán</span>}
        </div>
        <button className="btn btn-secondary payos-download" disabled={!payment.qrCode} onClick={downloadQr}><Download size={16}/> Tải mã QR</button>
      </div>

      <div className="payos-details">
        <div className="payos-amount"><span>Số tiền cần thanh toán</span><strong>{formatCurrency(payment.amount)}</strong></div>
        <dl>
          <div><dt>Mã đơn hàng</dt><dd>{payment.orderCode}</dd></div>
          <div><dt>Nội dung chuyển khoản</dt><dd><strong>{payment.description || '—'}</strong>
            <button aria-label="Sao chép nội dung chuyển khoản" onClick={() => void copy('nội dung chuyển khoản', payment.description)}>{copied === 'nội dung chuyển khoản' ? <Check size={15}/> : <Copy size={15}/>}</button></dd></div>
          <div><dt>Tài khoản nhận</dt><dd>{payment.account?.accountName || 'PayOS'}</dd></div>
          <div><dt>Số tài khoản</dt><dd>{payment.account?.accountNumber || '—'}
            <button aria-label="Sao chép số tài khoản" onClick={() => void copy('số tài khoản', payment.account?.accountNumber)}>{copied === 'số tài khoản' ? <Check size={15}/> : <Copy size={15}/>}</button></dd></div>
        </dl>
        <div className="payos-guide"><Smartphone size={20}/><p>Mở ứng dụng ngân hàng, chọn quét QR và kiểm tra đúng số tiền cùng nội dung trước khi xác nhận.</p></div>
        <div className="payos-actions">
          {payment.checkoutUrl && <a className="btn btn-primary" href={payment.checkoutUrl} target="_blank" rel="noopener noreferrer"><ExternalLink size={16}/> Mở trang PayOS</a>}
          {!inactive && <button className="btn btn-ghost payos-cancel-button" onClick={() => setCancelOpen(true)}><X size={16}/> Hủy đơn</button>}
          {inactive && <Link className="btn btn-primary" to="/cart">Tạo thanh toán mới</Link>}
        </div>
        <p className="payos-note">Không cần rời SmartPark. Trang này kiểm tra trạng thái từ backend mỗi 3 giây; frontend không tự đánh dấu thành công.</p>
      </div>
    </div>
    <ConfirmModal open={cancelOpen} title="Hủy thanh toán?" message="PayOS link sẽ bị hủy và tồn kho đang giữ được trả lại."
      confirmText={cancelling ? 'Đang hủy…' : 'Hủy thanh toán'} variant="danger" onCancel={() => setCancelOpen(false)} onConfirm={cancel}/>
  </section>;
}
