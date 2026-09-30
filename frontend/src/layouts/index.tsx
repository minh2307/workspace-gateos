import React, { useEffect, useRef, useState } from 'react';
import { Link, NavLink, Navigate, Outlet, useLocation, useNavigate } from 'react-router-dom';
import {
  BarChart3,
  Bot,
  CalendarClock,
  ClipboardList,
  CreditCard,
  FerrisWheel,
  FileClock,
  Gauge,
  Landmark,
  LayoutDashboard,
  LogOut,
  Map,
  Menu,
  MessageCircle,
  Package,
  Settings,
  ShieldAlert,
  ShoppingCart,
  Tag,
  Ticket,
  User,
  Users,
  Wrench,
  X,
  type LucideIcon,
} from 'lucide-react';
import { useAuthStore } from '../stores/authStore';
import { useCartStore } from '../stores/cartStore';
import { ROUTES, APP_NAME } from '../constants';
import { ConfirmModal } from '../components/common';
import { CustomerAiChatBubble } from '../components/CustomerAiChatBubble';
import './layouts.css';

/* ─── Header ─── */
export function Header() {
  const { user, isAuthenticated, logout } = useAuthStore();
  const { resetMemory } = useCartStore();
  const cartCount = useCartStore(s => s.getItemCount());
  const navigate = useNavigate();
  const [mobileOpen, setMobileOpen] = useState(false);
  const [accountOpen, setAccountOpen] = useState(false);
  const [logoutOpen, setLogoutOpen] = useState(false);
  const menuRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!accountOpen) return;
    const closeOnOutside = (event: MouseEvent | TouchEvent) => {
      if (menuRef.current && !menuRef.current.contains(event.target as Node)) setAccountOpen(false);
    };
    const closeOnEscape = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setAccountOpen(false);
    };
    document.addEventListener('mousedown', closeOnOutside);
    document.addEventListener('touchstart', closeOnOutside);
    document.addEventListener('keydown', closeOnEscape);
    return () => {
      document.removeEventListener('mousedown', closeOnOutside);
      document.removeEventListener('touchstart', closeOnOutside);
      document.removeEventListener('keydown', closeOnEscape);
    };
  }, [accountOpen]);

  const handleLogout = async () => {
    setAccountOpen(false);
    await logout();
    resetMemory();
    navigate(ROUTES.LOGIN);
  };

  const isCustomer = !isAuthenticated || user?.role === 'CUSTOMER';

  return (
    <header className="app-header">
      <div className="header-inner">
        <Link to={ROUTES.HOME} className="header-logo">
          <span className="logo-icon" aria-hidden="true"><FerrisWheel size={28} /></span>
          <span className="logo-text">{APP_NAME}</span>
        </Link>
        <nav className={`header-nav ${mobileOpen ? 'open' : ''}`}>
          <NavLink to={ROUTES.HOME} onClick={() => setMobileOpen(false)}>Trang chủ</NavLink>
          <NavLink to={ROUTES.PARKS} onClick={() => setMobileOpen(false)}>Công viên</NavLink>
          <NavLink to={ROUTES.RIDES} onClick={() => setMobileOpen(false)}>Trò chơi</NavLink>
          <NavLink to={ROUTES.TICKETS} onClick={() => setMobileOpen(false)}>{isCustomer ? 'Mua vé' : 'Giá vé'}</NavLink>
          {user?.role === 'CUSTOMER' && <Link to={ROUTES.ORDERS} onClick={() => setMobileOpen(false)}>Đơn hàng</Link>}
        </nav>
        <div className="header-actions">
          {isCustomer && (
            <Link to={ROUTES.CART} className="cart-btn" aria-label="Giỏ hàng">
              <ShoppingCart size={21} />{cartCount > 0 && <span className="cart-badge">{cartCount}</span>}
            </Link>
          )}
          {isAuthenticated ? (
            <div className="user-menu" ref={menuRef}>
              <button
                className="user-btn"
                aria-label="Menu người dùng"
                aria-haspopup="menu"
                aria-expanded={accountOpen}
                onClick={() => setAccountOpen(open => !open)}
              >
                <span className="user-avatar">{user?.fullName?.charAt(0) || '?'}</span>
                <span className="user-name">{user?.fullName}</span>
              </button>
              {accountOpen && (
                <div className="user-dropdown" role="menu">
                  {user?.role === 'CUSTOMER' && <Link to={ROUTES.PROFILE} role="menuitem" onClick={() => setAccountOpen(false)}>Hồ sơ cá nhân</Link>}
                  {user?.role === 'CUSTOMER' && <Link to={ROUTES.ORDERS} role="menuitem" onClick={() => setAccountOpen(false)}>Đơn hàng của tôi</Link>}
                  {user?.role === 'CUSTOMER' && <Link to={ROUTES.MY_TICKETS} role="menuitem" onClick={() => setAccountOpen(false)}>Vé của tôi</Link>}
                  {user?.role === 'CUSTOMER' && <Link to={ROUTES.CART} role="menuitem" onClick={() => setAccountOpen(false)}>Giỏ hàng</Link>}
                  {user?.role === 'ADMIN' && <Link to={ROUTES.ADMIN} role="menuitem" onClick={() => setAccountOpen(false)}>Dashboard quản trị</Link>}
                  {user?.role === 'EMPLOYEE' && <Link to={ROUTES.EMPLOYEE} role="menuitem" onClick={() => setAccountOpen(false)}>Portal nhân viên</Link>}
                  <button role="menuitem" onClick={() => setLogoutOpen(true)}>Đăng xuất</button>
                </div>
              )}
            </div>
          ) : (
            <div className="auth-actions">
              <Link to={ROUTES.LOGIN} className="btn btn-primary btn-sm">Đăng nhập</Link>
              <Link to={ROUTES.REGISTER} className="btn btn-secondary btn-sm">Đăng ký</Link>
            </div>
          )}
          <button className="mobile-toggle" onClick={() => setMobileOpen(!mobileOpen)} aria-label="Menu">{mobileOpen ? <X size={22} /> : <Menu size={22} />}</button>
        </div>
      </div>
      <ConfirmModal
        open={logoutOpen}
        title="Xác nhận đăng xuất"
        message="Bạn có chắc chắn muốn đăng xuất khỏi hệ thống?"
        confirmText="Đăng xuất"
        variant="warning"
        onCancel={() => setLogoutOpen(false)}
        onConfirm={handleLogout}
      />
    </header>
  );
}

/* ─── Footer ─── */
export function Footer() {
  return (
    <footer className="app-footer">
      <div className="container">
        <div className="footer-grid">
          <div><h4><FerrisWheel size={18} aria-hidden="true" /> {APP_NAME}</h4><p className="text-muted text-sm">Nền tảng quản lý khu vui chơi thông minh</p></div>
          <div><h4>Liên kết</h4><Link to={ROUTES.PARKS}>Công viên</Link><Link to={ROUTES.RIDES}>Trò chơi</Link><Link to={ROUTES.TICKETS}>Giá vé</Link></div>
          <div><h4>Hỗ trợ</h4><Link to={ROUTES.CHAT}>Chatbot</Link><p className="text-sm text-muted">Email: support@smartpark.local</p></div>
        </div>
        <div className="footer-bottom"><p className="text-muted text-sm">© 2026 SmartPark Platform. Đồ án môn học.</p></div>
      </div>
    </footer>
  );
}

interface SidebarItem {
  id: string;
  label: string;
  path: string;
  icon: LucideIcon;
  end?: boolean;
}

/* ─── Admin/Employee Sidebar ─── */
function Sidebar({ items, title }: { items: SidebarItem[]; title: string }) {
  const [collapsed, setCollapsed] = useState(false);
  return (
    <aside className={`sidebar ${collapsed ? 'collapsed' : ''}`}>
      <div className="sidebar-header">
        {!collapsed && <h3>{title}</h3>}
        <button className="btn btn-ghost btn-icon" onClick={() => setCollapsed(!collapsed)} aria-label="Thu gọn sidebar">{collapsed ? '→' : '←'}</button>
      </div>
      <nav className="sidebar-nav">
        {items.map(item => (
          <NavLink key={item.id} to={item.path} end={item.end} className={({ isActive }) => `sidebar-link ${isActive ? 'active' : ''}`} title={collapsed ? item.label : undefined}>
            <span className="sidebar-icon"><item.icon size={18} /></span>
            {!collapsed && <span>{item.label}</span>}
          </NavLink>
        ))}
      </nav>
    </aside>
  );
}

/* ─── Layouts ─── */
export function PublicLayout() {
  const { user, isAuthenticated } = useAuthStore();
  const location = useLocation();
  const canUseCustomerChat = location.pathname === ROUTES.HOME && (!isAuthenticated || user?.role === 'CUSTOMER');
  return <>
    <a className="skip-link" href="#main-content">Bỏ qua menu</a>
    <Header />
    <main id="main-content"><Outlet /></main>
    {canUseCustomerChat && <CustomerAiChatBubble guest={!isAuthenticated} />}
    <Footer />
  </>;
}

export function CustomerLayout() {
  const { user, isAuthenticated } = useAuthStore();
  return <>
    <a className="skip-link" href="#main-content">Bỏ qua menu</a>
    <Header />
    <main id="main-content" className="container page-content"><Outlet /></main>
    {(!isAuthenticated || user?.role === 'CUSTOMER') && <CustomerAiChatBubble guest={!isAuthenticated} />}
    <Footer />
  </>;
}

const adminMenuItems: SidebarItem[] = [
  { id: 'dashboard', label: 'Dashboard', path: ROUTES.ADMIN, icon: LayoutDashboard, end: true },
  { id: 'users', label: 'Người dùng', path: ROUTES.ADMIN_USERS, icon: Users },
  { id: 'employees', label: 'Nhân viên', path: ROUTES.ADMIN_EMPLOYEES, icon: User },
  { id: 'parks', label: 'Công viên', path: ROUTES.ADMIN_PARKS, icon: Landmark },
  { id: 'zones', label: 'Khu vực', path: ROUTES.ADMIN_ZONES, icon: Map },
  { id: 'rides', label: 'Trò chơi', path: ROUTES.ADMIN_RIDES, icon: FerrisWheel },
  { id: 'ticket-types', label: 'Loại vé', path: ROUTES.ADMIN_TICKET_TYPES, icon: Ticket },
  { id: 'orders', label: 'Đơn hàng', path: ROUTES.ADMIN_ORDERS, icon: Package },
  { id: 'payments', label: 'Thanh toán', path: ROUTES.ADMIN_PAYMENTS, icon: CreditCard },
  { id: 'promotions', label: 'Khuyến mãi', path: ROUTES.ADMIN_PROMOTIONS, icon: Tag },
  { id: 'incidents', label: 'Sự cố', path: ROUTES.ADMIN_INCIDENTS, icon: ShieldAlert },
  { id: 'maintenance', label: 'Bảo trì', path: ROUTES.ADMIN_MAINTENANCE, icon: Wrench },
  { id: 'forecast', label: 'Forecast', path: ROUTES.ADMIN_FORECAST, icon: BarChart3 },
  { id: 'analytics', label: 'Analytics BI', path: ROUTES.ADMIN_ANALYTICS, icon: Gauge },
  { id: 'ai-chat', label: 'AI Assistant', path: ROUTES.ADMIN_CHAT, icon: MessageCircle },
  { id: 'knowledge-base', label: 'Knowledge Base', path: ROUTES.ADMIN_KNOWLEDGE_BASE, icon: Bot },
  { id: 'audit-logs', label: 'Audit log', path: ROUTES.ADMIN_AUDIT_LOGS, icon: FileClock },
  { id: 'settings', label: 'Cài đặt', path: ROUTES.ADMIN_SETTINGS, icon: Settings },
];

const employeeMenuItems: SidebarItem[] = [
  { id: 'dashboard', label: 'Dashboard', path: ROUTES.EMPLOYEE, icon: LayoutDashboard, end: true },
  { id: 'profile', label: 'Thông tin nhân viên', path: ROUTES.EMPLOYEE_PROFILE, icon: User },
  { id: 'shifts', label: 'Ca làm việc', path: ROUTES.EMPLOYEE_SHIFTS, icon: CalendarClock },
  { id: 'assignments', label: 'Phân công', path: ROUTES.EMPLOYEE_ASSIGNMENTS, icon: ClipboardList },
  { id: 'ticket-check', label: 'Soát vé', path: ROUTES.EMPLOYEE_TICKET_CHECK, icon: Ticket },
  { id: 'incidents', label: 'Sự cố', path: ROUTES.EMPLOYEE_INCIDENTS, icon: ShieldAlert },
  { id: 'maintenance', label: 'Bảo trì thiết bị', path: ROUTES.EMPLOYEE_MAINTENANCE, icon: Wrench },
  { id: 'history', label: 'Lịch sử thao tác', path: ROUTES.EMPLOYEE_ACTION_HISTORY, icon: FileClock },
];

function RoleTopbar({ title }: { title: string }) {
  const { user, logout } = useAuthStore();
  const { resetMemory } = useCartStore();
  const navigate = useNavigate();
  const [logoutOpen, setLogoutOpen] = useState(false);

  const handleLogout = async () => {
    await logout();
    resetMemory();
    navigate(ROUTES.LOGIN);
  };

  return (
    <header className="role-header">
      <Link to={user?.role === 'ADMIN' ? ROUTES.ADMIN : ROUTES.EMPLOYEE} className="header-logo">
        <span className="logo-icon" aria-hidden="true"><FerrisWheel size={27} /></span>
        <span className="logo-text">{APP_NAME} {title}</span>
      </Link>
      <div className="role-header-actions">
        <span className="role-user">{user?.fullName}</span>
        <button className="btn btn-danger btn-sm" onClick={() => setLogoutOpen(true)}><LogOut size={15} /> Đăng xuất</button>
      </div>
      <ConfirmModal
        open={logoutOpen}
        title="Xác nhận đăng xuất"
        message="Bạn có chắc chắn muốn đăng xuất khỏi hệ thống?"
        confirmText="Đăng xuất"
        variant="warning"
        onCancel={() => setLogoutOpen(false)}
        onConfirm={handleLogout}
      />
    </header>
  );
}

export function AdminLayout() {
  return (
    <div className="app-shell-admin">
      <a className="skip-link" href="#main-content">Bỏ qua menu</a>
      <RoleTopbar title="Admin" />
      <div className="layout-with-sidebar">
        <Sidebar items={adminMenuItems} title="Quản trị" />
        <main id="main-content" className="main-with-sidebar"><Outlet /></main>
      </div>
    </div>
  );
}

export function EmployeeLayout() {
  return (
    <div className="app-shell-employee">
      <a className="skip-link" href="#main-content">Bỏ qua menu</a>
      <RoleTopbar title="Employee" />
      <div className="layout-with-sidebar">
        <Sidebar items={employeeMenuItems} title="Nhân viên" />
        <main id="main-content" className="main-with-sidebar"><Outlet /></main>
      </div>
    </div>
  );
}

/* ─── Route Guards ─── */
export function ProtectedRoute({ children }: { children?: React.ReactNode }) {
  const { isAuthenticated } = useAuthStore();
  return isAuthenticated ? <>{children || <Outlet />}</> : <Navigate to={ROUTES.LOGIN} replace />;
}

export function RoleGuard({ role, children }: { role: string | string[]; children?: React.ReactNode }) {
  const { user } = useAuthStore();
  const roles = Array.isArray(role) ? role : [role];
  if (!user || !roles.includes(user.role)) return <Navigate to={ROUTES.FORBIDDEN} replace />;
  return <>{children || <Outlet />}</>;
}
