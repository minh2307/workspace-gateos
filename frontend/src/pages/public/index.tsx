import { useCallback, useState, useEffect } from 'react';
import { Link, useParams } from 'react-router-dom';
import { AlertTriangle, Clock, FerrisWheel, Lock, MapPin, Search, ShoppingCart, Ticket, Users } from 'lucide-react';
import { parkService, rideService, ticketTypeService } from '../../services/parkService';
import { Loading, EmptyState, ErrorState, SearchInput, StatusBadge, Pagination } from '../../components/common';
import { useCartStore } from '../../stores/cartStore';
import { useAuthStore } from '../../stores/authStore';
import { formatCurrency, getStatusLabel } from '../../utils';
import type { Park, Ride, Zone, TicketType } from '../../types';
import toast from 'react-hot-toast';
import { mediaUrl } from '../../utils/media';

export function ParksPage() {
  const [parks, setParks] = useState<Park[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => { setLoading(true); setError(''); try { const r = await parkService.getParks(); setParks(r.data.content); } catch { setError('Không thể tải danh sách công viên.'); } finally { setLoading(false); } };
  useEffect(() => { load(); }, []);

  if (loading) return <div className="container page-content"><Loading /></div>;
  if (error) return <div className="container page-content"><ErrorState message={error} onRetry={load} /></div>;
  if (!parks.length) return <div className="container page-content"><EmptyState title="Chưa có công viên nào" /></div>;

  return (
    <div className="container page-content">
      <div className="page-header"><h1>Công viên</h1><p>Khám phá các khu vui chơi SmartPark</p></div>
      <div className="grid grid-2">
        {parks.map(p => (
          <Link to={`/parks/${p.id}`} key={p.id} className="card card-clickable" style={{ textDecoration: 'none', color: 'inherit' }}>
            {p.imageUrl ? <img src={mediaUrl(p.imageUrl)} alt={p.imageAlt || p.name} className="visual-panel" style={{ marginBottom: 16, width: '100%', objectFit: 'cover' }} /> : <div className="visual-panel" style={{ marginBottom: 16 }}><span className="visual-line" /><span className="visual-dot" /></div>}
            <div className="flex-between"><h3>{p.name}</h3><StatusBadge status={p.status} /></div>
            <p className="text-sm text-muted" style={{ margin: '8px 0' }}>{p.address}</p>
            <p className="text-sm text-secondary">{p.description}</p>
            <p className="text-sm text-muted" style={{ marginTop: 8, display: 'flex', alignItems: 'center', gap: 6 }}><Clock size={15} /> {p.openTime} - {p.closeTime}</p>
          </Link>
        ))}
      </div>
    </div>
  );
}

export function ParkDetailPage() {
  const { id } = useParams<{ id: string }>();
  const [park, setPark] = useState<Park | null>(null);
  const [zones, setZones] = useState<Zone[]>([]);
  const [loading, setLoading] = useState(true);
  const user = useAuthStore(s => s.user);
  useEffect(() => {
    const load = async () => {
      try {
        const [pr, zr] = await Promise.all([parkService.getParkById(Number(id)), parkService.getZones(Number(id))]);
        setPark(pr.data); setZones(zr.data);
      } catch { /* handled */ } finally { setLoading(false); }
    };
    load();
  }, [id]);

  if (loading) return <div className="container page-content"><Loading /></div>;
  if (!park) return <div className="container page-content"><ErrorState message="Không tìm thấy công viên." /></div>;

  return (
    <div className="container page-content">
      <div className="page-header"><h1>{park.name}</h1><div className="flex gap-md" style={{ marginTop: 8, flexWrap: 'wrap' }}><StatusBadge status={park.status} /><span className="text-muted" style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}><MapPin size={15} /> {park.address}</span></div></div>
      <div className="card" style={{ marginBottom: 24 }}>{park.imageUrl ? <img src={mediaUrl(park.imageUrl)} alt={park.imageAlt || park.name} className="visual-panel" style={{ marginBottom: 18, width: '100%', objectFit: 'cover' }} /> : <div className="visual-panel" style={{ marginBottom: 18 }}><span className="visual-line" /><span className="visual-dot" /></div>}<p>{park.description}</p><p className="text-sm text-muted" style={{ marginTop: 12, display: 'flex', gap: 14, flexWrap: 'wrap' }}><span><Clock size={15} /> Giờ hoạt động: {park.openTime} - {park.closeTime}</span><span><Users size={15} /> Sức chứa: {park.maxCapacity.toLocaleString()}</span></p></div>
      <h2 style={{ marginBottom: 16 }}>Khu vực ({zones.length})</h2>
      <div className="grid grid-3" style={{ marginBottom: 32 }}>
        {zones.map(z => <div className="card" key={z.id}><div className="flex-between"><h4>{z.name}</h4><StatusBadge status={z.status} /></div><p className="text-sm text-muted" style={{ marginTop: 8 }}>{z.description}</p></div>)}
      </div>
      <div className="flex-center gap-md"><Link to="/rides" className="btn btn-primary"><FerrisWheel size={18} /> Xem trò chơi</Link>{user?.role === 'CUSTOMER' && <Link to="/tickets" className="btn btn-secondary"><Ticket size={18} /> Mua vé</Link>}</div>
    </div>
  );
}

export function RidesPage() {
  const [rides, setRides] = useState<Ride[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);

  const load = useCallback(async () => {
    setLoading(true); setError('');
    try {
      const r = await rideService.getRides(page, 6, { search: search || undefined, status: statusFilter || undefined });
      setRides(r.data.content); setTotalPages(r.data.totalPages);
    } catch { setError('Không thể tải danh sách trò chơi.'); } finally { setLoading(false); }
  }, [page, search, statusFilter]);
  useEffect(() => { load(); }, [load]);

  return (
    <div className="container page-content">
      <div className="page-header"><h1>Trò chơi</h1><p>Khám phá các trò chơi hấp dẫn tại SmartPark</p></div>
      <div className="flex gap-md" style={{ marginBottom: 24, flexWrap: 'wrap' }}>
        <div style={{ flex: 1, minWidth: 200 }}><SearchInput value={search} onChange={setSearch} placeholder="Tìm trò chơi..." /></div>
        <select className="form-select" style={{ width: 180 }} value={statusFilter} onChange={e => { setStatusFilter(e.target.value); setPage(0); }}>
          <option value="">Tất cả trạng thái</option>
          <option value="ACTIVE">Hoạt động</option>
          <option value="MAINTENANCE">Bảo trì</option>
          <option value="CLOSED">Đã đóng</option>
        </select>
        <button className="btn btn-primary" onClick={() => { setPage(0); load(); }}>Tìm</button>
      </div>
      {loading ? <Loading /> : error ? <ErrorState message={error} onRetry={load} /> : !rides.length ? <EmptyState title="Không tìm thấy trò chơi" icon={<FerrisWheel size={34} />} /> : (
        <>
          <div className="grid grid-3">
            {rides.map(r => (
              <Link to={`/rides/${r.id}`} key={r.id} className="card card-clickable" style={{ textDecoration: 'none', color: 'inherit' }}>
                {r.imageUrl ? <img src={mediaUrl(r.imageUrl)} alt={r.imageAlt || r.name} className="visual-panel" style={{ minHeight: 120, marginBottom: 12, width: '100%', objectFit: 'cover' }} /> : <div className="visual-panel" style={{ minHeight: 120, marginBottom: 12 }}><span className="visual-line" /><span className="visual-dot" /></div>}
                <div className="flex-between"><h3 style={{ fontSize: '1rem' }}>{r.name}</h3><StatusBadge status={r.status} /></div>
                <p className="text-sm text-muted" style={{ margin: '6px 0' }}>{r.zoneName}</p>
                <p className="text-sm text-secondary" style={{ display: '-webkit-box', WebkitLineClamp: 2, WebkitBoxOrient: 'vertical', overflow: 'hidden' }}>{r.description}</p>
                <div className="text-sm text-muted" style={{ marginTop: 8 }}>Sức chứa {r.capacity} người {r.minHeight ? `| Chiều cao từ ${r.minHeight}m` : ''}</div>
              </Link>
            ))}
          </div>
          <Pagination page={page} totalPages={totalPages} onPageChange={setPage} />
        </>
      )}
    </div>
  );
}

export function RideDetailPage() {
  const { id } = useParams<{ id: string }>();
  const [ride, setRide] = useState<Ride | null>(null);
  const [loading, setLoading] = useState(true);
  const user = useAuthStore(s => s.user);
  useEffect(() => { rideService.getRideById(Number(id)).then(r => setRide(r.data)).finally(() => setLoading(false)); }, [id]);
  if (loading) return <div className="container page-content"><Loading /></div>;
  if (!ride) return <div className="container page-content"><ErrorState message="Không tìm thấy trò chơi." /></div>;

  return (
    <div className="container page-content">
      <div className="page-header"><h1>{ride.name}</h1><div className="flex gap-md" style={{ marginTop: 8 }}><StatusBadge status={ride.status} /><span className="text-muted">{ride.zoneName}</span></div></div>
      <div className="grid grid-2" style={{ alignItems: 'start' }}>
        <div className="card">{ride.imageUrl ? <img src={mediaUrl(ride.imageUrl)} alt={ride.imageAlt || ride.name} className="visual-panel" style={{ minHeight: 250, width: '100%', objectFit: 'cover' }} /> : <div className="visual-panel" style={{ minHeight: 250 }}><span className="visual-line" /><span className="visual-dot" /></div>}</div>
        <div className="card">
          <h3>Thông tin chi tiết</h3>
          <div style={{ marginTop: 16, display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16 }}>
            <div><p className="text-sm text-muted">Sức chứa</p><p className="font-semibold">{ride.capacity} người</p></div>
            <div><p className="text-sm text-muted">Thời lượng</p><p className="font-semibold">{ride.durationSeconds ? `${Math.floor(ride.durationSeconds / 60)} phút` : 'N/A'}</p></div>
            {ride.minHeight && <div><p className="text-sm text-muted">Chiều cao tối thiểu</p><p className="font-semibold">{ride.minHeight}m</p></div>}
            <div><p className="text-sm text-muted">Trạng thái</p><StatusBadge status={ride.status} /></div>
          </div>
          <p style={{ marginTop: 16 }}>{ride.description}</p>
          {ride.status === 'ACTIVE' && user?.role === 'CUSTOMER' && <Link to="/tickets" className="btn btn-primary" style={{ marginTop: 20 }}><Ticket size={18} /> Đặt vé ngay</Link>}
          {ride.status === 'MAINTENANCE' && <p className="text-warning" style={{ marginTop: 16, display: 'flex', alignItems: 'center', gap: 6 }}><AlertTriangle size={16} /> Trò chơi đang bảo trì. Vui lòng quay lại sau.</p>}
        </div>
      </div>
    </div>
  );
}

export function TicketsPage() {
  const [ticketTypes, setTicketTypes] = useState<TicketType[]>([]);
  const [loading, setLoading] = useState(true);
  const [quantities, setQuantities] = useState<Record<number, number>>({});
  const addItem = useCartStore(s => s.addItem);
  const user = useAuthStore(s => s.user);
  const canBuyTickets = user?.role === 'CUSTOMER';

  useEffect(() => { ticketTypeService.getTicketTypes().then(r => setTicketTypes(r.data)).finally(() => setLoading(false)); }, []);

  const handleAdd = async (tt: TicketType) => {
    const qty = quantities[tt.id] || 1;
    if (qty < 1) return;
    try {
      await addItem(tt.id, qty);
      toast.success(`Đã thêm ${qty} ${tt.name} vào giỏ hàng`);
    } catch (err: unknown) {
      toast.error((err as { message?: string })?.message || 'Chức năng này chỉ dành cho khách hàng.');
      return;
    }
    setQuantities(q => ({ ...q, [tt.id]: 1 }));
  };

  if (loading) return <div className="container page-content"><Loading /></div>;

  return (
    <div className="container page-content">
      <div className="page-header"><h1>Mua vé</h1><p>Chọn loại vé; ngày sử dụng được xác nhận tại bước checkout</p></div>
      {!canBuyTickets && <div className="card" style={{ marginBottom: 24, background: 'rgba(245,158,11,0.1)', borderColor: 'rgba(245,158,11,0.3)' }}><p className="text-sm" style={{ color: '#fbbf24' }}>Bạn đang xem bảng giá công khai. Chỉ tài khoản Customer mới có thể thêm vé vào giỏ hàng.</p></div>}
      <div className="grid grid-3">
        {ticketTypes.filter(t => t.status === 'ACTIVE').map(tt => (
          <div className="card" key={tt.id} style={{ display: 'flex', flexDirection: 'column' }}>
            <div className="flex-between"><h3 style={{ fontSize: '1.1rem' }}>{tt.name}</h3><span className="badge badge-info">{getStatusLabel(tt.type)}</span></div>
            <p className="text-sm text-muted" style={{ margin: '8px 0', flex: 1 }}>{tt.description}</p>
            <div className="text-xl font-bold" style={{ color: 'var(--color-primary-light)', margin: '8px 0' }}>{formatCurrency(tt.standardPrice)}</div>
            <p className="text-sm text-muted">Còn {tt.availableQuantity} vé</p>
            {canBuyTickets && (
              <div className="flex gap-sm" style={{ marginTop: 12, alignItems: 'center' }}>
                <input className="form-input" type="number" min={1} max={10} value={quantities[tt.id] || 1} onChange={e => setQuantities(q => ({ ...q, [tt.id]: Number(e.target.value) }))} style={{ width: 80 }} />
                <button className="btn btn-primary btn-sm" onClick={() => void handleAdd(tt)}><ShoppingCart size={15} /> Thêm</button>
              </div>
            )}
          </div>
        ))}
      </div>
      {canBuyTickets && <div className="flex-center" style={{ marginTop: 32 }}><Link to="/cart" className="btn btn-primary btn-lg">Xem giỏ hàng →</Link></div>}
    </div>
  );
}

/* ─── Error Pages ─── */
export function NotFoundPage() {
  return <div className="container page-content"><div className="empty-state"><div className="empty-icon"><Search size={42} /></div><h3 style={{ fontSize: '2rem' }}>404 - Không tìm thấy trang</h3><p>Trang bạn tìm kiếm không tồn tại.</p><Link to="/" className="btn btn-primary">Về trang chủ</Link></div></div>;
}

export function ForbiddenPage() {
  return <div className="container page-content"><div className="empty-state"><div className="empty-icon"><Lock size={42} /></div><h3 style={{ fontSize: '2rem' }}>403 - Không có quyền truy cập</h3><p>Bạn không có quyền truy cập chức năng này.</p><Link to="/" className="btn btn-primary">Về trang chủ</Link></div></div>;
}

export function ServerErrorPage() {
  return <div className="container page-content"><div className="empty-state empty-state-error"><div className="empty-icon"><AlertTriangle size={42} /></div><h3 style={{ fontSize: '2rem' }}>500 - Lỗi hệ thống</h3><p>Đã xảy ra lỗi. Vui lòng thử lại sau.</p><Link to="/" className="btn btn-primary">Về trang chủ</Link></div></div>;
}
