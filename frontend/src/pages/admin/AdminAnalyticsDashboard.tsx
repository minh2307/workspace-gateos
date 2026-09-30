import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react';
import { useNavigate } from 'react-router-dom';
import { ROUTES } from '../../constants';
import {
  analyticsService,
  type AnalyticsFilterParams,
  type CheckInResponse,
  type IncidentResponse,
  type MaintenanceResponse,
  type OrderStatusResponse,
  type OrderTrendResponse,
  type OverviewResponse,
  type ParkRevenueResponse,
  type PaymentStatusResponse,
  type RevenueTrendResponse,
  type TicketSalesResponse,
  type TicketSalesTrendResponse,
} from '../../services/analyticsService';
import { formatCurrency } from '../../utils';
import { ErrorState } from '../../components/common';
import {
  AreaChart, Area, BarChart, Bar, PieChart, Pie, Cell, LineChart, Line,
  XAxis, YAxis, CartesianGrid, Tooltip, Legend, ResponsiveContainer,
} from 'recharts';
import {
  AlertTriangle, ArrowRight, BarChart3, Calendar, CircleDollarSign,
  CreditCard, DollarSign, RefreshCw, ShoppingCart, Ticket, TicketCheck,
  TicketX, UserRound, UserCog, WalletCards, Wrench, type LucideIcon,
} from 'lucide-react';

const CHART_COLORS = ['#1e4e66', '#008c95', '#f7b733', '#f9734d', '#168a4a', '#2563a8', '#c2413b', '#b87503'];
const STATUS_COLORS: Record<string, string> = {
  SUCCESS: '#168a4a', PAID: '#168a4a', FAILED: '#c2413b', PENDING: '#f7b733',
  PROCESSING: '#2563a8', EXPIRED: '#728789', CANCELLED: '#b87503', REFUNDED: '#1e4e66',
};
const SEVERITY_COLORS: Record<string, string> = { CRITICAL: '#c2413b', HIGH: '#f9734d', MEDIUM: '#f7b733', LOW: '#168a4a' };
const MAINT_COLORS: Record<string, string> = { CREATED: '#2563a8', SCHEDULED: '#008c95', IN_PROGRESS: '#f7b733', AWAITING_REVIEW: '#f9734d', COMPLETED: '#168a4a', CANCELLED: '#c2413b' };

type RangeKey = 'TODAY' | '7D' | '30D' | 'MONTH' | 'CUSTOM';
type SectionKey = 'overview' | 'revenue' | 'orders' | 'payments' | 'tickets' | 'ticketTrend' | 'orderStatus' | 'parkRevenue' | 'checkIns' | 'incidents' | 'maintenance';

function formatIso(date: Date): string {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

function daysAgo(days: number): string {
  const date = new Date();
  date.setDate(date.getDate() - days);
  return formatIso(date);
}

function monthStart(): string {
  const date = new Date();
  date.setDate(1);
  return formatIso(date);
}

function formatShortDate(value: string): string {
  const [year, month, day] = value.split('-');
  return year && month && day ? `${day}/${month}` : value;
}

function formatVndAxis(value: number): string {
  if (value >= 1_000_000_000) return `${(value / 1_000_000_000).toFixed(1)} tỷ`;
  if (value >= 1_000_000) return `${(value / 1_000_000).toFixed(1)} tr`;
  if (value >= 1_000) return `${Math.round(value / 1_000)} k`;
  return String(value);
}

function KpiSkeleton() {
  return <div className="kpi-card"><div className="skeleton skeleton-text" /><div className="skeleton skeleton-title" /></div>;
}

function KpiCard({ icon: Icon, label, value, color, note }: { icon: LucideIcon; label: string; value: string; color: string; note?: string }) {
  return (
    <article className="kpi-card analytics-kpi">
      <div className="analytics-kpi-icon" style={{ background: `${color}18`, color }}><Icon size={20} /></div>
      <p className="kpi-label">{label}</p>
      <p className="kpi-value" style={{ color }}>{value}</p>
      {note && <p className="analytics-kpi-note">{note}</p>}
    </article>
  );
}

function ChartFrame({ title, loading, error, empty, wide, onRetry, children }: {
  title: string; loading: boolean; error: boolean; empty: boolean; wide?: boolean; onRetry: () => void; children: ReactNode;
}) {
  return (
    <article className={`card analytics-chart-card${wide ? ' analytics-chart-wide' : ''}`}>
      <h3 className="analytics-chart-title">{title}</h3>
      {loading ? <div className="skeleton analytics-chart-skeleton" /> : error ? (
        <div className="analytics-chart-empty analytics-chart-error" role="alert">
          <AlertTriangle size={30} /><p>Không thể tải khối dữ liệu này.</p>
          <button className="btn btn-secondary btn-sm" onClick={onRetry}><RefreshCw size={14} /> Thử lại</button>
        </div>
      ) : empty ? (
        <div className="analytics-chart-empty"><BarChart3 size={30} /><p>Không có dữ liệu trong khoảng đã chọn.</p></div>
      ) : children}
    </article>
  );
}

function VndTooltip({ active, payload, label }: { active?: boolean; payload?: Array<{ name: string; value: number; color: string }>; label?: string }) {
  if (!active || !payload?.length) return null;
  return (
    <div className="analytics-tooltip">
      <p className="analytics-tooltip-label">{label}</p>
      {payload.map((entry) => <p key={entry.name} style={{ color: entry.color }}>{entry.name}: {entry.value > 999 ? formatCurrency(entry.value) : entry.value.toLocaleString('vi-VN')}</p>)}
    </div>
  );
}

export function AdminAnalyticsDashboard() {
  const navigate = useNavigate();
  const [from, setFrom] = useState(daysAgo(29));
  const [to, setTo] = useState(formatIso(new Date()));
  const [range, setRange] = useState<RangeKey>('30D');
  const [parkId, setParkId] = useState('');
  const [zoneId, setZoneId] = useState('');
  const [ticketTypeId, setTicketTypeId] = useState('');

  const [overview, setOverview] = useState<OverviewResponse | null>(null);
  const [revenue, setRevenue] = useState<RevenueTrendResponse | null>(null);
  const [orders, setOrders] = useState<OrderTrendResponse | null>(null);
  const [payments, setPayments] = useState<PaymentStatusResponse | null>(null);
  const [tickets, setTickets] = useState<TicketSalesResponse | null>(null);
  const [ticketTrend, setTicketTrend] = useState<TicketSalesTrendResponse | null>(null);
  const [orderStatus, setOrderStatus] = useState<OrderStatusResponse | null>(null);
  const [parkRevenue, setParkRevenue] = useState<ParkRevenueResponse | null>(null);
  const [checkIns, setCheckIns] = useState<CheckInResponse | null>(null);
  const [incidents, setIncidents] = useState<IncidentResponse | null>(null);
  const [maintenance, setMaintenance] = useState<MaintenanceResponse | null>(null);
  const [failed, setFailed] = useState<Set<SectionKey>>(new Set());
  const [loading, setLoading] = useState(true);

  const filter = useMemo<AnalyticsFilterParams>(() => ({
    from, to,
    parkId: parkId || undefined,
    zoneId: zoneId || undefined,
    ticketTypeId: ticketTypeId || undefined,
  }), [from, to, parkId, zoneId, ticketTypeId]);

  const loadData = useCallback(async () => {
    setLoading(true);
    const results = await Promise.allSettled([
      analyticsService.overview(filter), analyticsService.revenueTrend(filter), analyticsService.orderTrend(filter),
      analyticsService.paymentStatus(filter), analyticsService.ticketSales(filter), analyticsService.ticketSalesTrend(filter),
      analyticsService.orderStatus(filter), analyticsService.parkRevenue(filter), analyticsService.checkIns(filter),
      analyticsService.incidents(filter), analyticsService.maintenance(filter),
    ]);
    const keys: SectionKey[] = ['overview', 'revenue', 'orders', 'payments', 'tickets', 'ticketTrend', 'orderStatus', 'parkRevenue', 'checkIns', 'incidents', 'maintenance'];
    const nextFailed = new Set<SectionKey>();
    results.forEach((result, index) => { if (result.status === 'rejected') nextFailed.add(keys[index]); });
    setFailed(nextFailed);

    const [ov, rv, od, ps, ts, tt, os, pr, ci, inc, mt] = results;
    setOverview(ov.status === 'fulfilled' ? ov.value.data : null);
    setRevenue(rv.status === 'fulfilled' ? rv.value.data : null);
    setOrders(od.status === 'fulfilled' ? od.value.data : null);
    setPayments(ps.status === 'fulfilled' ? ps.value.data : null);
    setTickets(ts.status === 'fulfilled' ? ts.value.data : null);
    setTicketTrend(tt.status === 'fulfilled' ? tt.value.data : null);
    setOrderStatus(os.status === 'fulfilled' ? os.value.data : null);
    setParkRevenue(pr.status === 'fulfilled' ? pr.value.data : null);
    setCheckIns(ci.status === 'fulfilled' ? ci.value.data : null);
    setIncidents(inc.status === 'fulfilled' ? inc.value.data : null);
    setMaintenance(mt.status === 'fulfilled' ? mt.value.data : null);
    setLoading(false);
  }, [filter]);

  useEffect(() => { void loadData(); }, [loadData]);

  const chooseRange = (value: Exclude<RangeKey, 'CUSTOM'>) => {
    const today = formatIso(new Date());
    setRange(value);
    setTo(today);
    if (value === 'TODAY') setFrom(today);
    if (value === '7D') setFrom(daysAgo(6));
    if (value === '30D') setFrom(daysAgo(29));
    if (value === 'MONTH') setFrom(monthStart());
  };

  const partialFailure = failed.size > 0 && failed.size < 11;
  const allFailed = failed.size === 11;
  const chartError = (key: SectionKey) => failed.has(key);
  const hasRevenue = Boolean(revenue?.data.some((point) => point.revenue > 0));
  const hasOrders = Boolean(orders?.data.some((point) => point.orderCount > 0));
  const hasTicketTrend = Boolean(ticketTrend?.data.some((point) => point.ticketsSold > 0));
  const hasCheckInTrend = Boolean(checkIns?.trend.some((point) => point.checkIns > 0));

  return (
    <div className="analytics-dashboard">
      <header className="page-header analytics-page-header">
        <div>
          <span className="analytics-eyebrow">Operations intelligence</span>
          <h1>Trung tâm điều hành SmartPark</h1>
          <p>Dữ liệu thực từ PostgreSQL Analytics; số khách hàng và nhân sự từ MySQL nghiệp vụ.</p>
        </div>
        <button className="btn btn-secondary" onClick={() => navigate(ROUTES.ADMIN_ANALYTICS)}>
          <BarChart3 size={16} /> Phân tích nâng cao <ArrowRight size={14} />
        </button>
      </header>

      <section className="card analytics-filter-bar" aria-label="Bộ lọc dashboard">
        <div className="analytics-quick-ranges" role="group" aria-label="Khoảng thời gian nhanh">
          {([['TODAY', 'Hôm nay'], ['7D', '7 ngày'], ['30D', '30 ngày'], ['MONTH', 'Tháng này']] as const).map(([value, label]) => (
            <button key={value} className={`btn btn-sm ${range === value ? 'btn-primary' : 'btn-ghost'}`} onClick={() => chooseRange(value)}>{label}</button>
          ))}
          <span className={`analytics-custom-label${range === 'CUSTOM' ? ' active' : ''}`}>Tùy chỉnh</span>
        </div>
        <div className="analytics-filter-row">
          <label className="analytics-filter-group"><span className="form-label"><Calendar size={14} /> Từ ngày</span><input type="date" className="form-input" value={from} onChange={(event) => { setFrom(event.target.value); setRange('CUSTOM'); }} /></label>
          <label className="analytics-filter-group"><span className="form-label"><Calendar size={14} /> Đến ngày</span><input type="date" className="form-input" value={to} onChange={(event) => { setTo(event.target.value); setRange('CUSTOM'); }} /></label>
          <label className="analytics-filter-group"><span className="form-label">Park key</span><input type="text" className="form-input" placeholder="VD: DEV-PARK-001" value={parkId} onChange={(event) => setParkId(event.target.value)} /></label>
          <label className="analytics-filter-group"><span className="form-label">Zone key</span><input type="text" className="form-input" placeholder="VD: DEV-ZONE-001" value={zoneId} onChange={(event) => setZoneId(event.target.value)} /></label>
          <label className="analytics-filter-group"><span className="form-label">Loại vé ID</span><input type="text" className="form-input" placeholder="VD: 10" value={ticketTypeId} onChange={(event) => setTicketTypeId(event.target.value)} /></label>
          <button className="btn btn-primary analytics-refresh" onClick={() => void loadData()} disabled={loading}><RefreshCw size={14} className={loading ? 'analytics-spin' : ''} />{loading ? 'Đang tải' : 'Làm mới'}</button>
        </div>
      </section>

      {partialFailure && <div className="alert alert-warning analytics-partial-alert" role="alert"><AlertTriangle size={18} /><span>{failed.size} khối dữ liệu tạm thời không tải được. Các khối còn lại vẫn dùng dữ liệu thật.</span><button className="btn btn-secondary btn-sm" onClick={() => void loadData()}>Thử lại</button></div>}
      {allFailed && <ErrorState message="Không thể kết nối hệ thống Analytics. Không có dữ liệu giả nào được hiển thị." onRetry={loadData} />}

      {!allFailed && <>
        <section className="analytics-kpi-grid" aria-label="Chỉ số KPI chính">
          {loading && !overview ? Array.from({ length: 14 }, (_, index) => <KpiSkeleton key={index} />) : failed.has('overview') ? (
            <div className="card analytics-kpi-error"><AlertTriangle size={22} /><p>Không tải được KPI.</p><button className="btn btn-secondary btn-sm" onClick={() => void loadData()}>Thử lại</button></div>
          ) : overview && <>
            <KpiCard icon={DollarSign} label="Doanh thu hôm nay" value={formatCurrency(overview.todayRevenue)} color="#008c95" />
            <KpiCard icon={CircleDollarSign} label="Doanh thu tháng này" value={formatCurrency(overview.monthRevenue)} color="#1e4e66" />
            <KpiCard icon={WalletCards} label="Doanh thu kỳ chọn" value={formatCurrency(overview.totalRevenue)} color="#2563a8" note={`${overview.periodFrom} → ${overview.periodTo}`} />
            <KpiCard icon={ShoppingCart} label="Tổng đơn hàng" value={overview.totalOrders.toLocaleString('vi-VN')} color="#1e4e66" />
            <KpiCard icon={RefreshCw} label="Đơn đang chờ" value={overview.pendingOrders.toLocaleString('vi-VN')} color="#b87503" />
            <KpiCard icon={CreditCard} label="Thanh toán thành công" value={overview.successfulPayments.toLocaleString('vi-VN')} color="#168a4a" />
            <KpiCard icon={AlertTriangle} label="Thanh toán thất bại" value={overview.failedPayments.toLocaleString('vi-VN')} color="#c2413b" />
            <KpiCard icon={Ticket} label="Vé đã bán" value={overview.ticketsSold.toLocaleString('vi-VN')} color="#2563a8" />
            <KpiCard icon={TicketCheck} label="Vé đã check-in" value={overview.ticketsCheckedIn.toLocaleString('vi-VN')} color="#008c95" />
            <KpiCard icon={TicketX} label="Vé chưa sử dụng" value={overview.unusedTickets.toLocaleString('vi-VN')} color="#f9734d" />
            <KpiCard icon={AlertTriangle} label="Sự cố đang mở" value={overview.unresolvedIncidents.toLocaleString('vi-VN')} color="#c2413b" />
            <KpiCard icon={Wrench} label="Bảo trì đang diễn ra" value={overview.activeMaintenance.toLocaleString('vi-VN')} color="#b87503" />
            <KpiCard icon={UserRound} label="Tổng khách hàng" value={overview.totalCustomers.toLocaleString('vi-VN')} color="#1e4e66" />
            <KpiCard icon={UserCog} label="Nhân viên hoạt động" value={overview.activeEmployees.toLocaleString('vi-VN')} color="#168a4a" />
          </>}
        </section>

        <section className="analytics-charts-grid" aria-label="Biểu đồ phân tích">
          <ChartFrame title="Doanh thu theo ngày" wide loading={loading && !revenue} error={chartError('revenue')} empty={!hasRevenue} onRetry={loadData}>
            <ResponsiveContainer width="100%" height={300}><AreaChart data={revenue?.data}><defs><linearGradient id="revenueGradient" x1="0" y1="0" x2="0" y2="1"><stop offset="5%" stopColor="#008c95" stopOpacity={0.3} /><stop offset="95%" stopColor="#008c95" stopOpacity={0} /></linearGradient></defs><CartesianGrid strokeDasharray="3 3" stroke="#d9e4df" /><XAxis dataKey="date" tickFormatter={formatShortDate} /><YAxis tickFormatter={formatVndAxis} /><Tooltip content={<VndTooltip />} /><Area type="monotone" dataKey="revenue" name="Doanh thu" stroke="#008c95" fill="url(#revenueGradient)" strokeWidth={2.5} /></AreaChart></ResponsiveContainer>
          </ChartFrame>

          <ChartFrame title="Số vé bán theo ngày" wide loading={loading && !ticketTrend} error={chartError('ticketTrend')} empty={!hasTicketTrend} onRetry={loadData}>
            <ResponsiveContainer width="100%" height={280}><BarChart data={ticketTrend?.data}><CartesianGrid strokeDasharray="3 3" stroke="#d9e4df" /><XAxis dataKey="date" tickFormatter={formatShortDate} /><YAxis /><Tooltip /><Bar dataKey="ticketsSold" name="Vé bán" fill="#2563a8" radius={[5, 5, 0, 0]} /></BarChart></ResponsiveContainer>
          </ChartFrame>

          <ChartFrame title="Doanh thu theo loại vé" loading={loading && !tickets} error={chartError('tickets')} empty={!tickets?.data.length} onRetry={loadData}>
            <ResponsiveContainer width="100%" height={300}><BarChart data={tickets?.data} layout="vertical" margin={{ left: 55 }}><CartesianGrid strokeDasharray="3 3" stroke="#d9e4df" /><XAxis type="number" tickFormatter={formatVndAxis} /><YAxis type="category" dataKey="ticketTypeName" width={90} /><Tooltip content={<VndTooltip />} /><Bar dataKey="revenue" name="Doanh thu" fill="#008c95" radius={[0, 6, 6, 0]} /></BarChart></ResponsiveContainer>
          </ChartFrame>

          <ChartFrame title="Doanh thu theo công viên" loading={loading && !parkRevenue} error={chartError('parkRevenue')} empty={!parkRevenue?.data.length} onRetry={loadData}>
            <ResponsiveContainer width="100%" height={300}><BarChart data={parkRevenue?.data}><CartesianGrid strokeDasharray="3 3" stroke="#d9e4df" /><XAxis dataKey="parkName" /><YAxis tickFormatter={formatVndAxis} /><Tooltip content={<VndTooltip />} /><Bar dataKey="revenue" name="Doanh thu" fill="#1e4e66" radius={[6, 6, 0, 0]} /></BarChart></ResponsiveContainer>
          </ChartFrame>

          <ChartFrame title="Phân bố trạng thái đơn hàng" loading={loading && !orderStatus} error={chartError('orderStatus')} empty={!orderStatus?.data.length} onRetry={loadData}>
            <ResponsiveContainer width="100%" height={300}><PieChart><Pie data={orderStatus?.data} dataKey="count" nameKey="status" innerRadius={58} outerRadius={105} paddingAngle={2} label={({ name, percent }) => `${String(name ?? '')} ${((percent ?? 0) * 100).toFixed(0)}%`}>{orderStatus?.data.map((item, index) => <Cell key={item.status} fill={STATUS_COLORS[item.status] || CHART_COLORS[index % CHART_COLORS.length]} />)}</Pie><Tooltip /><Legend /></PieChart></ResponsiveContainer>
          </ChartFrame>

          <ChartFrame title="Phân bố trạng thái thanh toán" loading={loading && !payments} error={chartError('payments')} empty={!payments?.data.length} onRetry={loadData}>
            <ResponsiveContainer width="100%" height={300}><PieChart><Pie data={payments?.data} dataKey="count" nameKey="status" innerRadius={58} outerRadius={105} paddingAngle={2} label={({ name, percent }) => `${String(name ?? '')} ${((percent ?? 0) * 100).toFixed(0)}%`}>{payments?.data.map((item, index) => <Cell key={item.status} fill={STATUS_COLORS[item.status] || CHART_COLORS[index % CHART_COLORS.length]} />)}</Pie><Tooltip /><Legend /></PieChart></ResponsiveContainer>
          </ChartFrame>

          <ChartFrame title="Xu hướng check-in" wide loading={loading && !checkIns} error={chartError('checkIns')} empty={!hasCheckInTrend} onRetry={loadData}>
            <ResponsiveContainer width="100%" height={280}><LineChart data={checkIns?.trend}><CartesianGrid strokeDasharray="3 3" stroke="#d9e4df" /><XAxis dataKey="date" tickFormatter={formatShortDate} /><YAxis /><Tooltip /><Line type="monotone" dataKey="checkIns" name="Check-in" stroke="#f7b733" strokeWidth={2.5} dot={false} /></LineChart></ResponsiveContainer>
          </ChartFrame>

          <ChartFrame title="Sự cố theo mức độ" loading={loading && !incidents} error={chartError('incidents')} empty={!incidents?.data.length} onRetry={loadData}>
            <ResponsiveContainer width="100%" height={280}><BarChart data={incidents?.data}><CartesianGrid strokeDasharray="3 3" stroke="#d9e4df" /><XAxis dataKey="severity" /><YAxis allowDecimals={false} /><Tooltip /><Bar dataKey="count" name="Sự cố" radius={[6, 6, 0, 0]}>{incidents?.data.map((item, index) => <Cell key={item.severity} fill={SEVERITY_COLORS[item.severity] || CHART_COLORS[index % CHART_COLORS.length]} />)}</Bar></BarChart></ResponsiveContainer>
          </ChartFrame>

          <ChartFrame title="Trạng thái bảo trì" loading={loading && !maintenance} error={chartError('maintenance')} empty={!maintenance?.data.length} onRetry={loadData}>
            <ResponsiveContainer width="100%" height={280}><PieChart><Pie data={maintenance?.data} dataKey="count" nameKey="status" innerRadius={55} outerRadius={100} paddingAngle={2}>{maintenance?.data.map((item, index) => <Cell key={item.status} fill={MAINT_COLORS[item.status] || CHART_COLORS[index % CHART_COLORS.length]} />)}</Pie><Tooltip /><Legend /></PieChart></ResponsiveContainer>
          </ChartFrame>

          <ChartFrame title="Top loại vé bán chạy" loading={loading && !tickets} error={chartError('tickets')} empty={!tickets?.data.length} onRetry={loadData}>
            <ResponsiveContainer width="100%" height={280}><BarChart data={tickets?.data}><CartesianGrid strokeDasharray="3 3" stroke="#d9e4df" /><XAxis dataKey="ticketTypeName" /><YAxis allowDecimals={false} /><Tooltip /><Bar dataKey="ticketsSold" name="Vé bán" radius={[6, 6, 0, 0]}>{tickets?.data.map((item, index) => <Cell key={item.ticketTypeName} fill={CHART_COLORS[index % CHART_COLORS.length]} />)}</Bar></BarChart></ResponsiveContainer>
          </ChartFrame>

          <ChartFrame title="Số đơn hàng theo ngày" wide loading={loading && !orders} error={chartError('orders')} empty={!hasOrders} onRetry={loadData}>
            <ResponsiveContainer width="100%" height={280}><LineChart data={orders?.data}><CartesianGrid strokeDasharray="3 3" stroke="#d9e4df" /><XAxis dataKey="date" tickFormatter={formatShortDate} /><YAxis allowDecimals={false} /><Tooltip /><Line type="monotone" dataKey="orderCount" name="Đơn hàng" stroke="#1e4e66" strokeWidth={2.5} dot={false} /></LineChart></ResponsiveContainer>
          </ChartFrame>

          <ChartFrame title="Check-in ngày thường và cuối tuần" loading={loading && !checkIns} error={chartError('checkIns')} empty={!checkIns?.weekdayWeekend.length} onRetry={loadData}>
            <ResponsiveContainer width="100%" height={280}><PieChart><Pie data={checkIns?.weekdayWeekend} dataKey="count" nameKey="label" innerRadius={55} outerRadius={100} paddingAngle={3}><Cell fill="#1e4e66" /><Cell fill="#f7b733" /></Pie><Tooltip /><Legend /></PieChart></ResponsiveContainer>
          </ChartFrame>

          <ChartFrame title="Check-in theo công viên" loading={loading && !checkIns} error={chartError('checkIns')} empty={!checkIns?.byPark.length} onRetry={loadData}>
            <ResponsiveContainer width="100%" height={280}><BarChart data={checkIns?.byPark} layout="vertical" margin={{ left: 55 }}><CartesianGrid strokeDasharray="3 3" stroke="#d9e4df" /><XAxis type="number" /><YAxis type="category" dataKey="parkName" width={90} /><Tooltip /><Bar dataKey="checkIns" name="Check-in" fill="#008c95" radius={[0, 6, 6, 0]} /></BarChart></ResponsiveContainer>
          </ChartFrame>
        </section>
      </>}
    </div>
  );
}
