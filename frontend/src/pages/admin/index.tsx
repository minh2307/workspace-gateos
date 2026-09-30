import { useCallback, useState, useEffect } from 'react';
import { userService } from '../../services/otherServices';
import { rideService } from '../../services/parkService';
import { orderService } from '../../services/orderService';
import { ConfirmModal, EmptyState, Loading, ErrorState, Modal, SearchInput, StatusBadge, Pagination } from '../../components/common';
import { adminPortalService, type AdminRecord, type AdminResourceKey } from '../../services/adminPortalService';
import { formatCurrency, formatDateTime } from '../../utils';
import type { UserResponse, Ride, Order } from '../../types';
import toast from 'react-hot-toast';
import { KnowledgeBaseManager } from '../integrations';
import { mediaUrl } from '../../utils/media';

type FieldType = 'text' | 'number' | 'money' | 'date' | 'datetime' | 'status';
type ModuleField = { key: string; label: string; type?: FieldType };
type ModuleAction = { label: string; action: string; variant?: 'danger' | 'warning' };
type ModuleConfig = {
  resource: AdminResourceKey;
  title: string;
  description: string;
  fields: ModuleField[];
  editableFields?: ModuleField[];
  statusOptions?: string[];
  categoryOptions?: string[];
  extraFilter?: 'branchId' | 'parkId' | 'result';
  createEnabled?: boolean;
  editEnabled?: boolean;
  readOnly?: boolean;
  actions?: ModuleAction[];
};

function formatCell(value: unknown, field?: ModuleField) {
  if (value === undefined || value === '') return 'N/A';
  if (field?.key === 'imageUrl' && typeof value === 'string') return <img src={mediaUrl(value)} alt="" style={{ width: 72, height: 48, objectFit: 'cover', borderRadius: 10 }} />;
  if (field?.type === 'money') return formatCurrency(Number(value));
  if (field?.type === 'datetime') return formatDateTime(String(value));
  if (field?.type === 'date') return String(value).slice(0, 10);
  if (field?.type === 'status') return <StatusBadge status={String(value)} />;
  if (typeof value === 'object') return JSON.stringify(value).replace(/"?(token|secret|apiKey)"?:[^,}]+/gi, '$1:"••••••••"');
  return String(value);
}

function AdminResourcePage({ config }: { config: ModuleConfig }) {
  const [rows, setRows] = useState<AdminRecord[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('');
  const [category, setCategory] = useState('');
  const [extraFilter, setExtraFilter] = useState('');
  const [editing, setEditing] = useState<AdminRecord | null>(null);
  const [imageFile, setImageFile] = useState<File | null>(null);
  const [imageAlt, setImageAlt] = useState('');
  const [confirm, setConfirm] = useState<{ row: AdminRecord; action: ModuleAction } | null>(null);
  const [saving, setSaving] = useState(false);

  const load = useCallback(() => {
    setLoading(true);
    setError('');
    adminPortalService.list(config.resource, {
      search,
      status: status || undefined,
      category: category || undefined,
      branchId: config.extraFilter === 'branchId' ? extraFilter || undefined : undefined,
      parkId: config.extraFilter === 'parkId' ? extraFilter || undefined : undefined,
      result: config.extraFilter === 'result' ? extraFilter || undefined : undefined,
    }).then(setRows).catch(() => setError('Không thể tải dữ liệu.')).finally(() => setLoading(false));
  }, [category, config.extraFilter, config.resource, extraFilter, search, status]);

  useEffect(() => { load(); }, [load]);

  const editableFields = config.editableFields || config.fields.filter(field => !['id', 'createdAt', 'updatedAt', 'metadata'].includes(field.key));
  const submitEdit = async () => {
    if (!editing) return;
    setSaving(true);
    try {
      const saved = editing.id === 'new'
        ? await adminPortalService.create(config.resource, editing)
        : await adminPortalService.update(config.resource, editing.id, editing);
      if (config.resource === 'parks' && imageFile) {
        await adminPortalService.uploadParkImage(saved.id, imageFile, imageAlt || String(saved.name || 'SmartPark'));
      }
      toast.success('Đã lưu dữ liệu.');
      setEditing(null);
      setImageFile(null);
      setImageAlt('');
      load();
    } catch (err: unknown) {
      toast.error((err as { message?: string })?.message || 'Không thể lưu dữ liệu.');
    } finally {
      setSaving(false);
    }
  };

  const runAction = async () => {
    if (!confirm) return;
    setSaving(true);
    try {
      await adminPortalService.dangerousAction(config.resource, confirm.row.id, confirm.action.action);
      toast.success('Đã cập nhật dữ liệu.');
      setConfirm(null);
      load();
    } catch (err: unknown) {
      toast.error((err as { message?: string })?.message || 'Thao tác thất bại.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div>
      <div className="page-header">
        <div className="flex-between">
          <div><h1>{config.title}</h1><p>{config.description}</p></div>
          {config.createEnabled && !config.readOnly && <button className="btn btn-primary" onClick={() => { setImageFile(null); setImageAlt(''); setEditing({ id: 'new', status: config.statusOptions?.[0] || 'ACTIVE' }); }}>Thêm mới</button>}
        </div>
      </div>
      <div className="card" style={{ marginBottom: 16 }}>
        <div className="flex gap-md" style={{ flexWrap: 'wrap' }}>
          <div style={{ flex: 1, minWidth: 220 }}><SearchInput value={search} onChange={setSearch} placeholder="Tìm kiếm..." /></div>
          {config.statusOptions && <select className="form-select" style={{ width: 180 }} value={status} onChange={e => setStatus(e.target.value)}><option value="">Tất cả trạng thái</option>{config.statusOptions.map(option => <option key={option} value={option}>{option}</option>)}</select>}
          {config.categoryOptions && <select className="form-select" style={{ width: 180 }} value={category} onChange={e => setCategory(e.target.value)}><option value="">Tất cả nhóm</option>{config.categoryOptions.map(option => <option key={option} value={option}>{option}</option>)}</select>}
          {config.extraFilter && <input className="form-input" style={{ width: 160 }} value={extraFilter} onChange={e => setExtraFilter(e.target.value)} placeholder={config.extraFilter === 'parkId' ? 'Park ID' : config.extraFilter === 'branchId' ? 'Branch ID' : 'Result'} />}
          <button className="btn btn-secondary" onClick={load}>Lọc</button>
        </div>
      </div>
      {loading ? <Loading /> : error ? <ErrorState message={error} onRetry={load} /> : !rows.length ? <EmptyState title="Không có dữ liệu phù hợp" /> : (
        <div className="card table-container">
          <table className="table">
            <thead><tr>{config.fields.map(field => <th key={field.key}>{field.label}</th>)}{!config.readOnly && <th>Thao tác</th>}</tr></thead>
            <tbody>
              {rows.slice(0, 10).map(row => (
                <tr key={String(row.id)}>
                  {config.fields.map(field => <td key={field.key}>{formatCell(row[field.key], field)}</td>)}
                  {!config.readOnly && <td><div className="flex gap-sm">{config.editEnabled && <button className="btn btn-secondary btn-sm" onClick={() => { setImageFile(null); setImageAlt(String(row.imageAlt || row.name || '')); setEditing(row); }}>Sửa</button>}{config.actions?.map(action => <button key={action.action} className={`btn btn-sm ${action.variant === 'danger' ? 'btn-danger' : 'btn-secondary'}`} onClick={() => setConfirm({ row, action })}>{action.label}</button>)}</div></td>}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <Modal
        isOpen={!!editing}
        onClose={() => setEditing(null)}
        title={editing?.id === 'new' ? `Thêm ${config.title}` : `Sửa ${config.title}`}
        footer={<><button className="btn btn-secondary" onClick={() => setEditing(null)} disabled={saving}>Hủy</button><button className="btn btn-primary" onClick={submitEdit} disabled={saving}>{saving ? 'Đang lưu...' : 'Lưu'}</button></>}
      >
        {editing && editableFields.map(field => (
          <div className="form-group" key={field.key}>
            <label className="form-label">{field.label}</label>
            <input className="form-input" type={field.type === 'number' || field.type === 'money' ? 'number' : field.type === 'date' ? 'date' : 'text'} value={String(editing[field.key] || '')} onChange={e => setEditing(current => current ? { ...current, [field.key]: field.type === 'number' || field.type === 'money' ? Number(e.target.value) : e.target.value } : current)} />
          </div>
        ))}
        {editing && config.resource === 'parks' && (
          <div className="form-group">
            <label className="form-label" htmlFor="park-image">Ảnh công viên</label>
            {Boolean(editing.imageUrl) && !imageFile && <img src={mediaUrl(String(editing.imageUrl))} alt={String(editing.imageAlt || editing.name || 'Park image')} style={{ width: '100%', maxHeight: 160, objectFit: 'cover', borderRadius: 14, marginBottom: 10 }} />}
            <input id="park-image" className="form-input" type="file" accept="image/jpeg,image/png,image/webp" onChange={event => setImageFile(event.target.files?.[0] || null)} />
            <input className="form-input" style={{ marginTop: 8 }} placeholder="Alt text" value={imageAlt} onChange={event => setImageAlt(event.target.value)} />
            <p className="text-sm text-muted">JPG/PNG/WebP, tối đa 3MB. File được lưu ở backend local volume.</p>
          </div>
        )}
      </Modal>
      <ConfirmModal
        open={!!confirm}
        title="Xác nhận thao tác"
        message={`Bạn có chắc chắn muốn ${confirm?.action.label.toLowerCase()} bản ghi này?`}
        confirmText={confirm?.action.label || 'Xác nhận'}
        variant={confirm?.action.variant === 'danger' ? 'danger' : 'warning'}
        loading={saving}
        onCancel={() => setConfirm(null)}
        onConfirm={runAction}
      />
    </div>
  );
}

export { AdminAnalyticsDashboard as AdminDashboardPage } from './AdminAnalyticsDashboard';


export function AdminUsersPage() {
  const [users, setUsers] = useState<UserResponse[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [confirmAction, setConfirmAction] = useState<{ type: 'lock'; user: UserResponse } | null>(null);
  const [mutating, setMutating] = useState(false);

  const load = useCallback(() => { setLoading(true); userService.getUsers(page).then(r => { setUsers(r.data.content); setTotalPages(r.data.totalPages); }).finally(() => setLoading(false)); }, [page]);
  useEffect(() => { load(); }, [load]);

  const toggleStatus = async (user: UserResponse) => {
    const newStatus = user.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
    setMutating(true);
    try { await userService.updateUserStatus(user.id, newStatus); toast.success('Cập nhật trạng thái thành công.'); setConfirmAction(null); load(); }
    catch { toast.error('Lỗi khi cập nhật trạng thái.'); }
    finally { setMutating(false); }
  };

  if (loading && !users.length) return <Loading />;
  return (
    <div>
      <div className="page-header"><h1>Quản lý người dùng</h1></div>
      <div className="card table-container">
        <table className="table">
          <thead><tr><th>ID</th><th>Email/Username</th><th>Vai trò</th><th>Trạng thái</th><th>Thao tác</th></tr></thead>
          <tbody>
            {users.map(u => (
              <tr key={u.id}>
                <td>{u.id}</td>
                <td>{u.email}</td>
                <td>{u.roles.map(r => r.name).join(', ')}</td>
                <td><StatusBadge status={u.status} /></td>
                <td>
                  <div className="flex gap-sm">
                    <button className={`btn btn-sm ${u.status === 'ACTIVE' ? 'btn-danger' : 'btn-success'}`} onClick={() => setConfirmAction({ type: 'lock', user: u })}>{u.status === 'ACTIVE' ? 'Khóa' : 'Mở khóa'}</button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
        {totalPages > 1 && <div style={{ padding: 16 }}><Pagination page={page} totalPages={totalPages} onPageChange={setPage} /></div>}
      </div>
      <ConfirmModal
        open={!!confirmAction}
        title="Khóa/Mở khóa tài khoản"
        message="Xác nhận thay đổi trạng thái tài khoản?"
        confirmText="Xác nhận"
        variant="danger"
        loading={mutating}
        onCancel={() => setConfirmAction(null)}
        onConfirm={() => {
          if (!confirmAction) return;
          return toggleStatus(confirmAction.user);
        }}
      />
    </div>
  );
}

export function AdminOrdersPage() {
  const [orders, setOrders] = useState<Order[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);

  useEffect(() => { setLoading(true); orderService.getAllOrders(page).then(r => { setOrders(r.data.content); setTotalPages(r.data.totalPages); }).finally(() => setLoading(false)); }, [page]);

  if (loading && !orders.length) return <Loading />;
  return (
    <div>
      <div className="page-header"><h1>Quản lý Đơn hàng</h1></div>
      <div className="card table-container">
        <table className="table">
          <thead><tr><th>Mã Đơn</th><th>Khách hàng</th><th>Thời gian</th><th>Tổng tiền</th><th>Trạng thái</th></tr></thead>
          <tbody>
            {orders.map(o => (
              <tr key={o.orderCode}>
                <td className="font-semibold">{o.orderCode}</td>
                <td>Ẩn PII</td>
                <td>{formatDateTime(o.createdAt)}</td>
                <td>{formatCurrency(o.total)}</td>
                <td><StatusBadge status={o.status} /></td>
              </tr>
            ))}
          </tbody>
        </table>
        {totalPages > 1 && <div style={{ padding: 16 }}><Pagination page={page} totalPages={totalPages} onPageChange={setPage} /></div>}
      </div>
    </div>
  );
}

export function AdminRidesPage() {
  const [rides, setRides] = useState<Ride[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [uploadingRideId, setUploadingRideId] = useState<number | null>(null);

  const load = useCallback(() => { setLoading(true); rideService.getRides(page, 10).then(r => { setRides(r.data.content); setTotalPages(r.data.totalPages); }).finally(() => setLoading(false)); }, [page]);
  useEffect(() => { load(); }, [load]);

  const updateStatus = async (id: number, status: string) => {
    try { await rideService.updateStatus(id, status); toast.success('Cập nhật thành công.'); load(); }
    catch { toast.error('Lỗi khi cập nhật.'); }
  };

  const uploadRideImage = async (ride: Ride, file?: File) => {
    if (!file) return;
    setUploadingRideId(ride.id);
    try {
      await adminPortalService.uploadRideImage(ride.id, file, ride.name);
      toast.success('Đã upload ảnh trò chơi.');
      load();
    } catch (err: unknown) {
      toast.error((err as { message?: string })?.message || 'Không thể upload ảnh.');
    } finally {
      setUploadingRideId(null);
    }
  };

  if (loading && !rides.length) return <Loading />;
  return (
    <div>
      <div className="page-header"><div className="flex-between"><h1>Quản lý Trò chơi</h1><button className="btn btn-primary">Thêm trò chơi</button></div></div>
      <div className="card table-container">
        <table className="table">
          <thead><tr><th>Ảnh</th><th>Mã</th><th>Tên trò chơi</th><th>Khu vực</th><th>Sức chứa</th><th>Trạng thái</th><th>Thao tác</th></tr></thead>
          <tbody>
            {rides.map(r => (
              <tr key={r.id}>
                <td>{r.imageUrl ? <img src={mediaUrl(r.imageUrl)} alt={r.imageAlt || r.name} style={{ width: 72, height: 48, objectFit: 'cover', borderRadius: 10 }} /> : <span className="text-muted text-sm">Chưa có</span>}</td>
                <td>{r.code}</td>
                <td className="font-semibold">{r.name}</td>
                <td>{r.zoneName}</td>
                <td>{r.capacity}</td>
                <td><StatusBadge status={r.status} /></td>
                <td>
                  <select className="form-select" style={{ padding: '4px 8px', fontSize: '0.8rem', width: 130 }} value={r.status} onChange={e => updateStatus(r.id, e.target.value)}>
                    <option value="ACTIVE">Hoạt động</option><option value="MAINTENANCE">Bảo trì</option><option value="CLOSED">Đóng cửa</option>
                  </select>
                  <input aria-label={`Upload ảnh ${r.name}`} className="form-input" type="file" accept="image/jpeg,image/png,image/webp" disabled={uploadingRideId === r.id} style={{ marginTop: 8, minWidth: 170 }} onChange={event => void uploadRideImage(r, event.target.files?.[0])} />
                </td>
              </tr>
            ))}
          </tbody>
        </table>
        {totalPages > 1 && <div style={{ padding: 16 }}><Pagination page={page} totalPages={totalPages} onPageChange={setPage} /></div>}
      </div>
    </div>
  );
}

export function AdminEmployeesPage() {
  return <AdminResourcePage config={{
    resource: 'employees',
    title: 'Quản lý nhân viên',
    description: 'Danh sách nhân viên, chi nhánh, vị trí và trạng thái tài khoản',
    fields: [{ key: 'employeeCode', label: 'Mã NV' }, { key: 'fullName', label: 'Họ tên' }, { key: 'phone', label: 'SĐT' }, { key: 'email', label: 'Email' }, { key: 'hireDate', label: 'Ngày vào', type: 'date' }, { key: 'status', label: 'Trạng thái', type: 'status' }],
    editableFields: [{ key: 'fullName', label: 'Họ tên' }, { key: 'phone', label: 'Số điện thoại' }, { key: 'email', label: 'Email' }, { key: 'hireDate', label: 'Ngày vào', type: 'date' }, { key: 'status', label: 'Trạng thái' }],
    statusOptions: ['ACTIVE', 'INACTIVE', 'RESIGNED'],
    createEnabled: true,
    editEnabled: true,
    actions: [{ label: 'Vô hiệu hóa', action: 'disable', variant: 'danger' }],
  }} />;
}

export function AdminParksPage() {
  return <AdminResourcePage config={{
    resource: 'parks',
    title: 'Quản lý công viên',
    description: 'Cấu hình công viên, giờ mở cửa và trạng thái vận hành',
    fields: [{ key: 'imageUrl', label: 'Ảnh' }, { key: 'code', label: 'Mã' }, { key: 'name', label: 'Tên công viên' }, { key: 'address', label: 'Địa chỉ' }, { key: 'openTime', label: 'Mở cửa' }, { key: 'closeTime', label: 'Đóng cửa' }, { key: 'status', label: 'Trạng thái', type: 'status' }],
    editableFields: [{ key: 'code', label: 'Mã' }, { key: 'name', label: 'Tên công viên' }, { key: 'address', label: 'Địa chỉ' }, { key: 'description', label: 'Mô tả' }, { key: 'maxCapacity', label: 'Sức chứa', type: 'number' }, { key: 'openTime', label: 'Mở cửa' }, { key: 'closeTime', label: 'Đóng cửa' }, { key: 'status', label: 'Trạng thái' }],
    statusOptions: ['ACTIVE', 'CLOSED', 'MAINTENANCE'],
    createEnabled: true,
    editEnabled: true,
    actions: [{ label: 'Vô hiệu hóa', action: 'disable', variant: 'danger' }],
  }} />;
}

export function AdminZonesPage() {
  return <AdminResourcePage config={{
    resource: 'zones',
    title: 'Quản lý khu vực',
    description: 'Khu vực theo công viên và trạng thái khai thác',
    fields: [{ key: 'parkName', label: 'Park' }, { key: 'code', label: 'Mã' }, { key: 'name', label: 'Tên khu vực' }, { key: 'maxCapacity', label: 'Sức chứa', type: 'number' }, { key: 'status', label: 'Trạng thái', type: 'status' }],
    editableFields: [{ key: 'parkId', label: 'Park ID', type: 'number' }, { key: 'code', label: 'Mã' }, { key: 'name', label: 'Tên khu vực' }, { key: 'description', label: 'Mô tả' }, { key: 'maxCapacity', label: 'Sức chứa', type: 'number' }, { key: 'status', label: 'Trạng thái' }],
    statusOptions: ['ACTIVE', 'CLOSED'],
    extraFilter: 'parkId',
    createEnabled: true,
    editEnabled: true,
    actions: [{ label: 'Đóng khu vực', action: 'disable', variant: 'danger' }],
  }} />;
}

export function AdminTicketTypesPage() {
  return <AdminResourcePage config={{
    resource: 'ticketTypes',
    title: 'Quản lý loại vé',
    description: 'Giá vé, công viên áp dụng và trạng thái bán',
    fields: [{ key: 'id', label: 'ID' }, { key: 'name', label: 'Tên vé' }, { key: 'parkName', label: 'Park' }, { key: 'type', label: 'Loại' }, { key: 'standardPrice', label: 'Giá', type: 'money' }, { key: 'availableQuantity', label: 'Còn lại', type: 'number' }, { key: 'status', label: 'Bán', type: 'status' }],
    editableFields: [{ key: 'parkId', label: 'Park ID', type: 'number' }, { key: 'name', label: 'Tên vé' }, { key: 'description', label: 'Mô tả' }, { key: 'type', label: 'Loại vé' }, { key: 'standardPrice', label: 'Giá', type: 'money' }, { key: 'totalQuantity', label: 'Tổng số lượng', type: 'number' }, { key: 'availableQuantity', label: 'Còn lại', type: 'number' }, { key: 'status', label: 'Trạng thái' }],
    statusOptions: ['ACTIVE', 'INACTIVE'],
    extraFilter: 'parkId',
    createEnabled: true,
    editEnabled: true,
    actions: [{ label: 'Ngừng bán', action: 'disable', variant: 'danger' }],
  }} />;
}

export function AdminPaymentsPage() {
  return <AdminResourcePage config={{
    resource: 'payments',
    title: 'Quản lý thanh toán',
    description: 'Giao dịch QR và trạng thái đồng bộ gateway',
    fields: [{ key: 'paymentCode', label: 'Mã GD' }, { key: 'orderCode', label: 'Mã đơn' }, { key: 'amount', label: 'Số tiền', type: 'money' }, { key: 'method', label: 'PT' }, { key: 'status', label: 'Trạng thái', type: 'status' }, { key: 'paidAt', label: 'Thanh toán', type: 'datetime' }],
    statusOptions: ['PENDING', 'PROCESSING', 'SUCCESS', 'FAILED', 'EXPIRED', 'CANCELLED', 'REFUNDED'],
    readOnly: true,
  }} />;
}

export function AdminPromotionsPage() {
  return <AdminResourcePage config={{
    resource: 'promotions',
    title: 'Quản lý khuyến mãi',
    description: 'Mã giảm giá, giới hạn sử dụng và trạng thái hiệu lực',
    fields: [{ key: 'code', label: 'Mã' }, { key: 'name', label: 'Tên' }, { key: 'discountType', label: 'Loại' }, { key: 'discountValue', label: 'Giá trị' }, { key: 'usedCount', label: 'Đã dùng', type: 'number' }, { key: 'status', label: 'Trạng thái', type: 'status' }],
    statusOptions: ['DRAFT', 'ACTIVE', 'INACTIVE', 'EXPIRED'],
    readOnly: true,
  }} />;
}

export function AdminIncidentsPage() {
  return <AdminResourcePage config={{
    resource: 'incidents',
    title: 'Quản lý sự cố',
    description: 'Theo dõi sự cố, phân loại mức độ và trạng thái xử lý',
    fields: [{ key: 'incidentCode', label: 'Mã' }, { key: 'parkName', label: 'Park' }, { key: 'description', label: 'Mô tả' }, { key: 'severity', label: 'Mức độ', type: 'status' }, { key: 'status', label: 'Trạng thái', type: 'status' }, { key: 'createdAt', label: 'Thời gian', type: 'datetime' }],
    statusOptions: ['OPEN', 'INVESTIGATING', 'RESOLVED', 'CLOSED'],
    extraFilter: 'branchId',
    actions: [{ label: 'Đóng sự cố', action: 'close', variant: 'danger' }],
  }} />;
}

export function AdminMaintenancePage() {
  return <AdminResourcePage config={{
    resource: 'maintenance',
    title: 'Quản lý bảo trì',
    description: 'Lịch kiểm tra, sửa chữa và phân công nhân viên',
    fields: [{ key: 'maintenanceCode', label: 'Mã' }, { key: 'parkName', label: 'Park' }, { key: 'rideName', label: 'Trò chơi' }, { key: 'reason', label: 'Lý do' }, { key: 'startTime', label: 'Lịch', type: 'datetime' }, { key: 'status', label: 'Trạng thái', type: 'status' }],
    statusOptions: ['SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'],
    actions: [{ label: 'Hủy lịch', action: 'cancel', variant: 'danger' }],
  }} />;
}

export function AdminKnowledgeBasePage() {
  return <KnowledgeBaseManager />;
}

export function AdminAuditLogsPage() {
  return <AdminResourcePage config={{
    resource: 'auditLogs',
    title: 'Audit Log',
    description: 'Nhật ký hệ thống chỉ đọc, không cho sửa hoặc xóa',
    fields: [{ key: 'id', label: 'ID' }, { key: 'actorName', label: 'Actor' }, { key: 'actorRole', label: 'Role' }, { key: 'action', label: 'Action' }, { key: 'entityType', label: 'Entity' }, { key: 'result', label: 'Kết quả', type: 'status' }, { key: 'createdAt', label: 'Thời gian', type: 'datetime' }, { key: 'metadata', label: 'Metadata' }],
    statusOptions: ['SUCCESS', 'FAILED'],
    extraFilter: 'result',
    readOnly: true,
  }} />;
}

export function AdminSettingsPage() {
  return (
    <div>
      <div className="page-header"><h1>Cài đặt</h1><p>Backend chưa công bố Settings API có quyền ghi.</p></div>
      <div className="card"><h3>Production-safe state</h3><p>Frontend không hiển thị hoặc giả lập PayOS/Gemini credential, và không tạo form ghi cấu hình khi backend contract chưa cho phép.</p></div>
    </div>
  );
}
