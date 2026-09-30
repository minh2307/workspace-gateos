import { useEffect, useState } from 'react';
import { Navigate, useParams, useSearchParams } from 'react-router-dom';
import { paymentService } from '../../services/orderService';
import { Loading, ErrorState } from '../../components/common';
import type { Payment } from '../../types';
import { PayOSPaymentPanel } from '../../components/PayOSPaymentPanel';

export function PaymentPage() {
  const { paymentId } = useParams<{paymentId:string}>();
  const [payment,setPayment] = useState<Payment|null>(null);
  const [loading,setLoading] = useState(true);
  const [error,setError] = useState('');
  useEffect(() => {
    let active = true;
    const load = async () => {
    try {
      const response = await paymentService.getPayment(Number(paymentId));
      if (active) { setPayment(response.data); setError(''); }
    } catch (exception) { setError((exception as {message?:string}).message || 'Không thể đọc trạng thái thanh toán.'); }
    finally { if (active) setLoading(false); }
    };
    void load();
    return () => { active = false; };
  }, [paymentId]);

  if (loading) return <Loading text="Đang đọc trạng thái thanh toán từ backend..."/>;
  if (error && !payment) return <ErrorState message={error}/>;
  if (!payment) return <ErrorState message="Không tìm thấy thanh toán."/>;
  return <div className="container page-content" data-testid="payment-status"><PayOSPaymentPanel initialPayment={payment}/></div>;
}

export function PaymentReturnPage({ cancelled = false }:{cancelled?:boolean}) {
  const [params] = useSearchParams();
  const paymentId = params.get('orderCode');
  if (paymentId && /^\d+$/.test(paymentId)) return <Navigate to={`/payments/${paymentId}`} replace/>;
  return <div className="container page-content"><ErrorState message={cancelled ? 'Thanh toán đã bị hủy. Không có trạng thái nào được thay đổi ở frontend.' : 'Không tìm thấy mã thanh toán trong URL trả về.'}/></div>;
}
