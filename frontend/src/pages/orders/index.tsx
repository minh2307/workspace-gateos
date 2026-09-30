import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { QRCodeSVG } from 'qrcode.react';
import { Package, Ticket as TicketIcon } from 'lucide-react';
import { orderService, ticketService } from '../../services/orderService';
import { ConfirmModal, Loading, EmptyState, ErrorState, StatusBadge } from '../../components/common';
import { formatCurrency, formatDateTime } from '../../utils';
import type { Order, Ticket } from '../../types';
import toast from 'react-hot-toast';

export function OrdersPage() {
  const [orders,setOrders]=useState<Order[]>([]); const [loading,setLoading]=useState(true); const [error,setError]=useState('');
  useEffect(()=>{ orderService.getMyOrders().then(r=>setOrders(r.data)).catch(e=>setError(e.message)).finally(()=>setLoading(false)); },[]);
  if(loading)return <Loading/>; if(error)return <ErrorState message={error}/>;
  if(!orders.length)return <EmptyState icon={<Package size={34}/>} title="Chưa có đơn hàng" action={<Link to="/tickets" className="btn btn-primary">Mua vé</Link>}/>;
  return <div><div className="page-header"><h1>Đơn hàng của tôi</h1></div><div style={{display:'grid',gap:16}}>{orders.map(order=><div className="card" key={order.orderCode}>
    <div className="flex-between"><div><h3>{order.orderCode}</h3><p className="text-sm text-muted">{formatDateTime(order.createdAt)}</p></div><StatusBadge status={order.status}/></div>
    <div className="flex-between" style={{marginTop:12}}><strong>{formatCurrency(order.total)}</strong><Link className="btn btn-secondary btn-sm" to={`/orders/${order.orderCode}`}>Chi tiết →</Link></div>
  </div>)}</div></div>;
}

export function OrderDetailPage(){
  const {orderId}=useParams<{orderId:string}>(); const [order,setOrder]=useState<Order|null>(null); const [loading,setLoading]=useState(true); const [cancel,setCancel]=useState(false);
  useEffect(()=>{ if(orderId) orderService.getOrderByCode(orderId).then(r=>setOrder(r.data)).finally(()=>setLoading(false)); },[orderId]);
  if(loading)return <Loading/>; if(!order)return <ErrorState message="Không tìm thấy đơn hàng."/>;
  const cancelOrder=async()=>{ try{const r=await orderService.cancelOrder(order.orderCode);setOrder(r.data);toast.success('Đã hủy đơn.');setCancel(false);}catch(e){toast.error((e as {message?:string}).message||'Không thể hủy đơn.');} };
  return <div><div className="page-header"><div className="flex-between"><h1>{order.orderCode}</h1><StatusBadge status={order.status}/></div></div>
    <div className="grid grid-2"><div className="card"><h3>Chi tiết vé</h3>{order.items.map((item,index)=><div key={`${item.type}-${index}`} className="flex-between" style={{padding:'10px 0',borderBottom:'1px solid var(--color-border)'}}><span>{item.type} × {item.quantity}</span><strong>{formatCurrency(item.totalPrice)}</strong></div>)}</div>
    <div className="card"><div className="flex-between"><span>Tạm tính</span><span>{formatCurrency(order.subtotal)}</span></div><div className="flex-between"><span>Thuế</span><span>{formatCurrency(order.tax)}</span></div><div className="flex-between"><strong>Tổng</strong><strong>{formatCurrency(order.total)}</strong></div>
      {['PENDING','PENDING_PAYMENT'].includes(order.status)&&<button className="btn btn-danger" style={{width:'100%',marginTop:16}} onClick={()=>setCancel(true)}>Hủy đơn</button>}
      {order.status==='PAID'&&<Link className="btn btn-primary" style={{width:'100%',marginTop:16}} to="/my-tickets">Xem vé</Link>}
    </div></div><ConfirmModal open={cancel} title="Hủy đơn hàng" message="Hủy đơn trước thanh toán và giải phóng tồn kho?" confirmText="Hủy đơn" variant="danger" onCancel={()=>setCancel(false)} onConfirm={cancelOrder}/></div>;
}

export function MyTicketsPage(){
  const [tickets,setTickets]=useState<Ticket[]>([]);const[loading,setLoading]=useState(true);const[error,setError]=useState('');
  useEffect(()=>{ticketService.getMyTickets().then(r=>setTickets(r.data.content)).catch(e=>setError(e.message)).finally(()=>setLoading(false));},[]);
  if(loading)return <Loading/>;if(error)return <ErrorState message={error}/>;if(!tickets.length)return <EmptyState icon={<TicketIcon size={34}/>} title="Chưa có vé được phát hành"/>;
  return <div><div className="page-header"><h1>Vé của tôi</h1></div><div className="grid grid-2">{tickets.map(ticket=><div className="card" key={ticket.ticketCode}>
    <div className="flex-between"><div><h3>{ticket.ticketType}</h3><p className="text-sm text-muted">{ticket.ticketCode}</p></div><StatusBadge status={ticket.status}/></div>
    {ticket.status==='PAID'?<div style={{background:'#fff',padding:16,textAlign:'center',margin:'14px 0',borderRadius:10}}><QRCodeSVG value={ticket.ticketCode} size={150} className="ticket-qr-code" aria-label="Ticket QR"/></div>:<p className="text-sm text-muted" style={{margin:'14px 0'}}>QR chỉ hiển thị cho vé đã thanh toán và chưa sử dụng.</p>}
    <p>{ticket.parkName} · {ticket.visitDate}</p></div>)}</div></div>;
}
