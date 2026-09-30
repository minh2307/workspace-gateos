import { type FormEvent, useEffect, useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { CalendarDays, CreditCard, MapPin, MessageCircle, Search, ShieldCheck, Sparkles, Ticket } from 'lucide-react';
import { ROUTES } from '../../constants';
import { parkService, ticketTypeService } from '../../services/parkService';
import { useAuthStore } from '../../stores/authStore';
import type { Park, TicketType } from '../../types';
import { mediaUrl } from '../../utils/media';
import './home.css';

export function HomePage() {
  const { isAuthenticated, user } = useAuthStore();
  const canPurchase = !isAuthenticated || user?.role === 'CUSTOMER';
  const navigate = useNavigate();
  const [parks, setParks] = useState<Park[]>([]);
  const [tickets, setTickets] = useState<TicketType[]>([]);
  const [booking, setBooking] = useState({ parkId: '', ticketTypeId: '', visitDate: new Date(Date.now() + 86_400_000).toISOString().slice(0, 10) });

  useEffect(() => {
    void Promise.allSettled([parkService.getParks(0, 6), ticketTypeService.getTicketTypes()])
      .then(([parkResult, ticketResult]) => {
        if (parkResult.status === 'fulfilled') setParks(parkResult.value.data.content);
        if (ticketResult.status === 'fulfilled') setTickets(ticketResult.value.data.filter(ticket => ticket.status === 'ACTIVE'));
      });
  }, []);

  const featuredParks = useMemo(() => parks.slice(0, 3), [parks]);
  const highlightedTickets = useMemo(() => tickets.slice(0, 3), [tickets]);

  const quickSearch = (event: FormEvent) => {
    event.preventDefault();
    navigate(ROUTES.TICKETS);
  };

  return (
    <div className="home-page">
      <section className="hero">
        <div className="container">
          <div className="hero-content">
            <div className="hero-copy">
              <span className="eyebrow"><Sparkles size={16} /> Khu vui chơi thông minh</span>
              <h1 className="hero-title">Một ngày vui chơi được chuẩn bị gọn gàng từ trước cổng.</h1>
              <p className="hero-subtitle">Khám phá công viên, chọn vé, thanh toán PayOS và nhận QR check-in trong cùng một trải nghiệm rõ ràng.</p>
              <div className="hero-actions">
                {canPurchase && <Link to={ROUTES.TICKETS} className="btn btn-primary btn-lg"><Ticket size={18} /> Đặt vé ngay</Link>}
                <Link to={ROUTES.PARKS} className="btn btn-secondary btn-lg">Khám phá công viên</Link>
              </div>
              <div className="trust-row" aria-label="Lợi ích">
                <span><ShieldCheck size={16} /> Thanh toán an toàn</span>
                <span><CreditCard size={16} /> PayOS QR</span>
                <span><MessageCircle size={16} /> Hỗ trợ AI</span>
              </div>
            </div>
            <div className="hero-visual" aria-hidden="true">
              <div className="ride-arc" />
              <div className="ride-track" />
              <div className="ride-card ride-card-main"><span>QR</span><strong>Check-in</strong></div>
              <div className="ride-card ride-card-alt"><span>PayOS</span><strong>Ready</strong></div>
            </div>
          </div>
        </div>
      </section>

      <section className="booking-band container" aria-label="Tìm vé nhanh">
        <form className="quick-booking" onSubmit={quickSearch}>
          <div>
            <label className="form-label" htmlFor="home-park">Công viên</label>
            <select id="home-park" className="form-select" value={booking.parkId} onChange={event => setBooking({ ...booking, parkId: event.target.value })}>
              <option value="">Tất cả công viên</option>
              {parks.map(park => <option key={park.id} value={park.id}>{park.name}</option>)}
            </select>
          </div>
          <div>
            <label className="form-label" htmlFor="home-date">Ngày đi</label>
            <input id="home-date" className="form-input" type="date" min={booking.visitDate} value={booking.visitDate} onChange={event => setBooking({ ...booking, visitDate: event.target.value })} />
          </div>
          <div>
            <label className="form-label" htmlFor="home-ticket">Loại vé</label>
            <select id="home-ticket" className="form-select" value={booking.ticketTypeId} onChange={event => setBooking({ ...booking, ticketTypeId: event.target.value })}>
              <option value="">Tất cả loại vé</option>
              {tickets.map(ticket => <option key={ticket.id} value={ticket.id}>{ticket.name}</option>)}
            </select>
          </div>
          <button className="btn btn-primary btn-lg" type="submit"><Search size={18} /> Tìm vé</button>
        </form>
      </section>

      <section className="section container">
        <div className="section-heading">
          <span className="eyebrow">Dịch vụ</span>
          <h2>Đi từ ý định đến cổng soát vé trong bốn bước</h2>
        </div>
        <div className="service-grid">
          {[
            { icon: Ticket, title: 'Chọn vé', desc: 'Chọn loại vé đang mở bán và ngày sử dụng.' },
            { icon: CalendarDays, title: 'Giữ chỗ', desc: 'Backend xác nhận tồn kho trước khi tạo thanh toán.' },
            { icon: CreditCard, title: 'Thanh toán QR', desc: 'Theo dõi trạng thái PayOS từ backend, không tự đánh dấu thành công.' },
            { icon: ShieldCheck, title: 'Check-in', desc: 'Vé điện tử có QR để nhân viên quét tại cổng.' },
          ].map((s, i) => (
            <div className="step-card" key={i}>
              <div className="step-number">{i + 1}</div>
              <s.icon size={22} />
              <h3>{s.title}</h3>
              <p className="text-sm text-muted">{s.desc}</p>
            </div>
          ))}
        </div>
      </section>

      <section className="section container">
        <div className="section-heading">
          <span className="eyebrow">Công viên</span>
          <h2>Các điểm đến đang mở từ dữ liệu hệ thống</h2>
        </div>
        {featuredParks.length ? (
          <div className="park-showcase">
            {featuredParks.map(park => (
              <Link to={`/parks/${park.id}`} key={park.id} className="card park-card">
                {park.imageUrl ? <img src={mediaUrl(park.imageUrl)} alt={park.imageAlt || park.name} className="visual-panel" style={{ width: '100%', objectFit: 'cover' }} /> : <div className="visual-panel"><span className="visual-line" /><span className="visual-dot" /></div>}
                <div className="park-card-body">
                  <span className="badge badge-info">{park.status}</span>
                  <h3>{park.name}</h3>
                  <p><MapPin size={15} /> {park.address}</p>
                  <small>{park.openTime} - {park.closeTime}</small>
                </div>
              </Link>
            ))}
          </div>
        ) : (
          <div className="card"><p className="text-muted">Danh sách công viên sẽ xuất hiện khi backend trả dữ liệu.</p></div>
        )}
      </section>

      <section className="section container">
        <div className="ticket-highlight">
          <div>
            <span className="eyebrow">Vé</span>
            <h2>Giá vé rõ ràng trước khi checkout</h2>
            <p className="text-secondary">Không hiển thị dữ liệu giả. Các loại vé bên dưới đến từ API ticket types hiện tại.</p>
          </div>
          <div className="ticket-mini-list">
            {highlightedTickets.length ? highlightedTickets.map(ticket => (
              <Link to={ROUTES.TICKETS} key={ticket.id} className="ticket-mini-card">
                <strong>{ticket.name}</strong>
                <span>{ticket.availableQuantity} vé còn lại</span>
              </Link>
            )) : <p className="text-muted">Chưa có vé đang mở bán.</p>}
          </div>
        </div>
      </section>

      <section className="section container">
        <div className="cta-card">
          <span className="eyebrow">Bắt đầu</span>
          <h2>Sẵn sàng lên lịch cho chuyến đi SmartPark?</h2>
          <p className="text-secondary">Tạo tài khoản để đồng bộ giỏ hàng, đơn hàng và vé QR theo đúng phiên đăng nhập.</p>
          <div className="flex-center gap-md cta-actions">
            {!isAuthenticated && <Link to={ROUTES.REGISTER} className="btn btn-primary btn-lg">Đăng ký tài khoản</Link>}
            {canPurchase && <Link to={ROUTES.TICKETS} className="btn btn-secondary btn-lg">Xem giá vé</Link>}
          </div>
        </div>
      </section>
    </div>
  );
}
