import { useEffect } from 'react';
import { Navigate, Routes, Route } from 'react-router-dom';
import { ROUTES } from './constants';
import { PublicLayout, CustomerLayout, AdminLayout, EmployeeLayout, ProtectedRoute, RoleGuard } from './layouts';
import { useAuthStore } from './stores/authStore';
import { useCartStore } from './stores/cartStore';
import { ErrorBoundary } from './components/ErrorBoundary';
import { ChatModuleBoundary } from './components/ChatModuleBoundary';

// Public Pages
import { HomePage } from './pages/home';
import { ParksPage, ParkDetailPage, RidesPage, RideDetailPage, TicketsPage, NotFoundPage, ForbiddenPage } from './pages/public';
import { LoginPage, RegisterPage, ForgotPasswordPage, ProfilePage, ChangePasswordPage } from './pages/auth';
import { CartPage, CheckoutPage } from './pages/cart';
import { PaymentPage, PaymentReturnPage } from './pages/payment';
import { OrdersPage, OrderDetailPage, MyTicketsPage } from './pages/orders';
import { ChatPage } from './pages/chat';

// Admin Pages
import {
  AdminAuditLogsPage,
  AdminDashboardPage,
  AdminEmployeesPage,
  AdminIncidentsPage,
  AdminKnowledgeBasePage,
  AdminMaintenancePage,
  AdminOrdersPage,
  AdminParksPage,
  AdminPaymentsPage,
  AdminPromotionsPage,
  AdminRidesPage,
  AdminSettingsPage,
  AdminTicketTypesPage,
  AdminUsersPage,
  AdminZonesPage,
} from './pages/admin';
import { ForecastPage } from './pages/forecast';
import { AdminAnalyticsPage } from './pages/integrations';

// Employee Pages
import { EmployeeActionHistoryPage, EmployeeDashboardPage, EmployeeMaintenancePage, EmployeeProfilePage, EmployeeShiftsPage, TicketCheckPage, EmployeeAssignmentsPage, EmployeeIncidentsPage } from './pages/employee';

export default function AppRoutes() {
  const { user, isHydrated, initialize } = useAuthStore();
  const { load, resetMemory } = useCartStore();

  useEffect(() => { void initialize(); }, [initialize]);

  useEffect(() => {
    if (!isHydrated) return;
    if (user?.role === 'CUSTOMER') void load().catch(() => undefined);
    else resetMemory();
  }, [isHydrated, load, resetMemory, user]);

  if (!isHydrated) {
    return <div className="loading-container"><div className="spinner spinner-lg" /><p>Đang khôi phục phiên đăng nhập...</p></div>;
  }

  return (
    <ErrorBoundary>
    <Routes>
      {/* ─── PUBLIC LAYOUT (No Auth Required) ─── */}
      <Route element={<PublicLayout />}>
        <Route path={ROUTES.HOME} element={<HomePage />} />
        <Route path={ROUTES.LOGIN} element={<LoginPage />} />
        <Route path={ROUTES.REGISTER} element={<RegisterPage />} />
        <Route path={ROUTES.FORGOT_PASSWORD} element={<ForgotPasswordPage />} />
        <Route path={ROUTES.RESET_PASSWORD} element={<Navigate to={ROUTES.FORGOT_PASSWORD} replace />} />
        <Route path="/forgot-password" element={<Navigate to={ROUTES.FORGOT_PASSWORD} replace />} />
        <Route path="/reset-password" element={<Navigate to={ROUTES.FORGOT_PASSWORD} replace />} />
        <Route path={ROUTES.PAYMENT_SUCCESS_RETURN} element={<PaymentReturnPage />} />
        <Route path={ROUTES.PAYMENT_CANCEL_RETURN} element={<PaymentReturnPage cancelled />} />
      </Route>

      {/* ─── CUSTOMER LAYOUT (Public & Protected) ─── */}
      <Route element={<CustomerLayout />}>
        <Route path={ROUTES.PARKS} element={<ParksPage />} />
        <Route path={ROUTES.PARK_DETAIL} element={<ParkDetailPage />} />
        <Route path={ROUTES.RIDES} element={<RidesPage />} />
        <Route path={ROUTES.RIDE_DETAIL} element={<RideDetailPage />} />
        <Route path={ROUTES.TICKETS} element={<TicketsPage />} />
        
        {/* Protected Customer Routes */}
        <Route element={<ProtectedRoute><RoleGuard role="CUSTOMER" /></ProtectedRoute>}>
          <Route path={ROUTES.CART} element={<CartPage />} />
          <Route path={ROUTES.PROFILE} element={<ProfilePage />} />
          <Route path={ROUTES.CHANGE_PASSWORD} element={<ChangePasswordPage />} />
          <Route path={ROUTES.CHECKOUT} element={<CheckoutPage />} />
          <Route path={ROUTES.PAYMENT} element={<PaymentPage />} />
          <Route path={ROUTES.ORDERS} element={<OrdersPage />} />
          <Route path={ROUTES.ORDER_DETAIL} element={<OrderDetailPage />} />
          <Route path={ROUTES.MY_TICKETS} element={<MyTicketsPage />} />
          <Route path={ROUTES.CHAT} element={<ChatPage mode="CUSTOMER" />} />
          <Route path={ROUTES.CUSTOMER_CHAT} element={<ChatPage mode="CUSTOMER" />} />
        </Route>
      </Route>

      {/* ─── ADMIN LAYOUT ─── */}
      <Route element={<ProtectedRoute><RoleGuard role="ADMIN"><AdminLayout /></RoleGuard></ProtectedRoute>}>
        <Route path={ROUTES.ADMIN} element={<AdminDashboardPage />} />
        <Route path={ROUTES.ADMIN_USERS} element={<AdminUsersPage />} />
        <Route path={ROUTES.ADMIN_ORDERS} element={<AdminOrdersPage />} />
        <Route path={ROUTES.ADMIN_RIDES} element={<AdminRidesPage />} />
        <Route path={ROUTES.ADMIN_TICKET_TYPES} element={<AdminTicketTypesPage />} />
        <Route path={ROUTES.ADMIN_EMPLOYEES} element={<AdminEmployeesPage />} />
        <Route path={ROUTES.ADMIN_PARKS} element={<AdminParksPage />} />
        <Route path={ROUTES.ADMIN_ZONES} element={<AdminZonesPage />} />
        <Route path={ROUTES.ADMIN_PAYMENTS} element={<AdminPaymentsPage />} />
        <Route path={ROUTES.ADMIN_PROMOTIONS} element={<AdminPromotionsPage />} />
        <Route path={ROUTES.ADMIN_INCIDENTS} element={<AdminIncidentsPage />} />
        <Route path={ROUTES.ADMIN_MAINTENANCE} element={<AdminMaintenancePage />} />
        <Route path={ROUTES.ADMIN_FORECAST} element={<ForecastPage />} />
        <Route path={ROUTES.ADMIN_KNOWLEDGE_BASE} element={<AdminKnowledgeBasePage />} />
        <Route path={ROUTES.ADMIN_ANALYTICS} element={<AdminAnalyticsPage />} />
        <Route path={ROUTES.ADMIN_CHAT} element={<ChatModuleBoundary><ChatPage mode="ADMIN" /></ChatModuleBoundary>} />
        <Route path={ROUTES.ADMIN_AUDIT_LOGS} element={<AdminAuditLogsPage />} />
        <Route path={`${ROUTES.ADMIN_SETTINGS}/*`} element={<AdminSettingsPage />} />
      </Route>

      {/* ─── EMPLOYEE LAYOUT ─── */}
      <Route element={<ProtectedRoute><RoleGuard role="EMPLOYEE"><EmployeeLayout /></RoleGuard></ProtectedRoute>}>
        <Route path={ROUTES.EMPLOYEE} element={<EmployeeDashboardPage />} />
        <Route path={ROUTES.EMPLOYEE_PROFILE} element={<EmployeeProfilePage />} />
        <Route path={ROUTES.EMPLOYEE_SHIFTS} element={<EmployeeShiftsPage />} />
        <Route path={ROUTES.EMPLOYEE_TICKET_CHECK} element={<TicketCheckPage />} />
        <Route path={ROUTES.EMPLOYEE_ASSIGNMENTS} element={<EmployeeAssignmentsPage />} />
        <Route path={ROUTES.EMPLOYEE_INCIDENTS} element={<EmployeeIncidentsPage />} />
        <Route path={ROUTES.EMPLOYEE_INCIDENT_NEW} element={<EmployeeIncidentsPage />} />
        <Route path={ROUTES.EMPLOYEE_MAINTENANCE} element={<EmployeeMaintenancePage />} />
        <Route path={ROUTES.EMPLOYEE_ACTION_HISTORY} element={<EmployeeActionHistoryPage />} />
      </Route>

      <Route path={ROUTES.FORBIDDEN} element={<ForbiddenPage />} />
      <Route path="*" element={<NotFoundPage />} />
    </Routes>
    </ErrorBoundary>
  );
}
