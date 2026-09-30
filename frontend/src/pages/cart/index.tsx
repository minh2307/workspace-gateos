import { useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ShoppingCart, Trash2 } from 'lucide-react';
import { useCartStore } from '../../stores/cartStore';
import { useAuthStore } from '../../stores/authStore';
import { orderService } from '../../services/orderService';
import { createIdempotencyKey } from '../../services/apiClient';
import { formatCurrency } from '../../utils';
import { ConfirmModal, EmptyState, ErrorState, Loading } from '../../components/common';
import type { CartItem, CheckoutResponse } from '../../types';
import { PayOSPaymentPanel } from '../../components/PayOSPaymentPanel';
import toast from 'react-hot-toast';

export function CartPage() {
  const { items, total, loading, error, load, updateQuantity, removeItem, clearCart } = useCartStore();
  const [itemToRemove, setItemToRemove] = useState<CartItem | null>(null);
  const [clearOpen, setClearOpen] = useState(false);

  if (loading && !items.length) return <Loading text="Đang tải giỏ hàng từ máy chủ..." />;
  if (error && !items.length) return <ErrorState message={error} onRetry={() => void load()} />;
  if (!items.length) return <div><div className="page-header"><h1>Giỏ hàng</h1></div>
    <EmptyState icon={<ShoppingCart size={34} />} title="Giỏ hàng trống" message="Giỏ hàng được đồng bộ theo tài khoản hiện tại." action={<Link to="/tickets" className="btn btn-primary">Mua vé</Link>} /></div>;

  const mutate = async (action: () => Promise<void>, success: string) => {
    try { await action(); toast.success(success); } catch (exception) { toast.error((exception as {message?:string}).message || 'Không thể cập nhật giỏ hàng.'); }
  };

  return <div>
    <div className="page-header"><h1>Giỏ hàng ({items.length} loại vé)</h1><p>Dữ liệu và giá được lấy trực tiếp từ backend.</p></div>
    <div className="table-container"><table className="table">
      <thead><tr><th>Loại vé</th><th>Công viên</th><th>Đơn giá</th><th>Số lượng</th><th>Thành tiền</th><th /></tr></thead>
      <tbody>{items.map(item => <tr key={item.id}>
        <td className="font-semibold">{item.ticketTypeName}</td><td>{item.parkName}</td>
        <td>{formatCurrency(item.unitPrice)}</td>
        <td><div className="flex gap-sm" style={{alignItems:'center'}}>
          <button className="btn btn-secondary btn-sm btn-icon" disabled={loading || item.quantity <= 1} onClick={() => void mutate(() => updateQuantity(item.id,item.quantity-1),'Đã cập nhật số lượng.')}>−</button>
          <span>{item.quantity}</span>
          <button className="btn btn-secondary btn-sm btn-icon" disabled={loading || item.quantity >= 10} onClick={() => void mutate(() => updateQuantity(item.id,item.quantity+1),'Đã cập nhật số lượng.')}>+</button>
        </div></td>
        <td className="font-semibold">{formatCurrency(item.lineTotal)}</td>
        <td><button className="btn btn-ghost btn-sm btn-icon" onClick={() => setItemToRemove(item)} aria-label={`Xóa ${item.ticketTypeName}`}><Trash2 size={16} /></button></td>
      </tr>)}</tbody>
    </table></div>
    <div className="flex-between" style={{marginTop:24}}>
      <button className="btn btn-danger btn-sm" onClick={() => setClearOpen(true)}>Xóa tất cả</button>
      <div style={{textAlign:'right'}}><p className="text-lg font-bold">Tổng: {formatCurrency(total)}</p><Link to="/checkout" className="btn btn-primary btn-lg" style={{marginTop:12}}>Checkout →</Link></div>
    </div>
    <ConfirmModal open={!!itemToRemove} title="Xóa vé khỏi giỏ" message="Xóa loại vé này khỏi giỏ hàng trên máy chủ?" confirmText="Xóa" variant="danger"
      onCancel={() => setItemToRemove(null)} onConfirm={async () => { if(itemToRemove) await mutate(() => removeItem(itemToRemove.id),'Đã xóa vé.'); setItemToRemove(null); }} />
    <ConfirmModal open={clearOpen} title="Xóa toàn bộ giỏ hàng" message="Thao tác này xóa giỏ hàng của tài khoản hiện tại." confirmText="Xóa tất cả" variant="danger"
      onCancel={() => setClearOpen(false)} onConfirm={async () => { await mutate(clearCart,'Đã xóa giỏ hàng.'); setClearOpen(false); }} />
  </div>;
}

export function CheckoutPage() {
  const { items, total } = useCartStore();
  const user = useAuthStore(state => state.user);
  const navigate = useNavigate();
  const tomorrow = new Date(Date.now() + 86_400_000).toISOString().slice(0,10);
  const [form,setForm] = useState({ fullName:user?.fullName || '', email:user?.email || '', phone:user?.phone || '', visitDate:tomorrow });
  const [loading,setLoading] = useState(false);
  const [result,setResult] = useState<CheckoutResponse | null>(null);
  const idempotencyKey = useRef(createIdempotencyKey());

  if (!items.length && !result) return <EmptyState icon={<ShoppingCart size={34} />} title="Giỏ hàng trống" action={<Link to="/cart" className="btn btn-primary">Quay lại giỏ</Link>} />;

  const submit = async (event:React.FormEvent) => {
    event.preventDefault();
    if (loading) return;
    if (!form.phone.trim() || !form.visitDate) { toast.error('Vui lòng nhập số điện thoại và ngày sử dụng.'); return; }
    setLoading(true);
    try {
      const response = await orderService.checkout({ fullName:form.fullName, email:form.email, phone:form.phone, paymentMethod:'PAYOS',
        items:items.map(item => ({ ticketTypeId:item.ticketTypeId, quantity:item.quantity, date:form.visitDate })) }, idempotencyKey.current);
      setResult(response.data);
      toast.success('Đã giữ tồn kho và tạo thanh toán PayOS.');
    } catch (exception) { toast.error((exception as {message?:string}).message || 'Checkout thất bại.'); }
    finally { setLoading(false); }
  };

  if (result) {
    return <div className="checkout-payment-page" data-testid="checkout-result" data-payment-id={result.paymentId}>
      <div className="page-header"><h1>Đơn hàng {result.orderCode}</h1><p>Quét QR bên dưới; SmartPark không tự chuyển bạn sang website khác.</p></div>
      <button className="btn btn-ghost btn-sm" onClick={() => navigate(`/payments/${result.paymentId}`)}>Mở trang trạng thái riêng</button>
      <PayOSPaymentPanel initialPayment={{
        paymentId: result.paymentId, paymentCode: result.paymentCode, orderCode: result.orderCode,
        payosOrderCode: result.payosOrderCode, method: 'PAYOS', amount: result.total,
        currency: result.currency || 'VND', status: result.paymentStatus || 'PENDING',
        checkoutUrl: result.checkoutUrl || result.paymentUrl, paymentLinkId: result.paymentLinkId,
        qrCode: result.qrCode, description: result.description, account: result.account,
        expiresAt: result.expiresAt || result.reservationExpiresAt,
      }}/>
    </div>;
  }

  return <div className="checkout-page"><div className="page-header"><h1>Checkout</h1><p>Giá và tồn kho được backend xác nhận; mỗi lần submit có idempotency key.</p></div>
    <form onSubmit={submit} className="grid grid-2" style={{alignItems:'start'}}>
      <div className="card">
        <div className="form-group"><label className="form-label" htmlFor="checkout-name">Họ tên</label><input id="checkout-name" className="form-input" value={form.fullName} onChange={e=>setForm({...form,fullName:e.target.value})}/></div>
        <div className="form-group"><label className="form-label" htmlFor="checkout-email">Email</label><input id="checkout-email" type="email" className="form-input" value={form.email} onChange={e=>setForm({...form,email:e.target.value})}/></div>
        <div className="form-group"><label className="form-label" htmlFor="checkout-phone">Số điện thoại *</label><input id="checkout-phone" className="form-input" value={form.phone} onChange={e=>setForm({...form,phone:e.target.value})}/></div>
        <div className="form-group"><label className="form-label" htmlFor="visit-date">Ngày sử dụng *</label><input id="visit-date" type="date" min={tomorrow} className="form-input" value={form.visitDate} onChange={e=>setForm({...form,visitDate:e.target.value})}/></div>
      </div>
      <div className="card"><h3>Đơn hàng</h3>{items.map(item=><div key={item.id} className="flex-between" style={{padding:'8px 0'}}><span>{item.ticketTypeName} × {item.quantity}</span><strong>{formatCurrency(item.lineTotal)}</strong></div>)}
        <div className="flex-between" style={{borderTop:'1px solid var(--color-border)',paddingTop:12}}><strong>Tổng backend</strong><strong>{formatCurrency(total)}</strong></div>
        <button className="btn btn-primary btn-lg" style={{width:'100%',marginTop:16}} disabled={loading} type="submit">{loading ? 'Đang giữ chỗ...' : 'Đặt vé & tạo PayOS'}</button>
      </div>
    </form>
  </div>;
}
