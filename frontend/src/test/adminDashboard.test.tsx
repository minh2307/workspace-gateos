import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AdminAnalyticsDashboard } from '../pages/admin/AdminAnalyticsDashboard';
import { analyticsService } from '../services/analyticsService';

vi.mock('../services/analyticsService', () => ({
  analyticsService: {
    overview: vi.fn(), revenueTrend: vi.fn(), orderTrend: vi.fn(), paymentStatus: vi.fn(),
    ticketSales: vi.fn(), ticketSalesTrend: vi.fn(), orderStatus: vi.fn(), parkRevenue: vi.fn(),
    checkIns: vi.fn(), incidents: vi.fn(), maintenance: vi.fn(),
  },
}));

const ok = <T,>(data: T) => Promise.resolve({ status: 200, message: 'Success', data });
const day = '2026-07-18';

function mockDashboard() {
  vi.mocked(analyticsService.overview).mockImplementation(() => ok({
    todayRevenue: 10, monthRevenue: 100, totalRevenue: 90, totalOrders: 7, pendingOrders: 1,
    successfulPayments: 6, failedPayments: 1, ticketsSold: 12, ticketsCheckedIn: 9, unusedTickets: 3,
    unresolvedIncidents: 2, activeMaintenance: 1, totalCustomers: 40, activeEmployees: 8,
    periodFrom: day, periodTo: day,
  }));
  vi.mocked(analyticsService.revenueTrend).mockImplementation(() => ok({ data: [{ date: day, revenue: 90, paymentCount: 6, orderCount: 7 }], grandTotal: 90 }));
  vi.mocked(analyticsService.orderTrend).mockImplementation(() => ok({ data: [{ date: day, orderCount: 7, grossRevenue: 90 }], grandTotal: 7 }));
  vi.mocked(analyticsService.paymentStatus).mockImplementation(() => ok({ data: [{ status: 'SUCCESS', count: 6, amount: 90 }], total: 6 }));
  vi.mocked(analyticsService.ticketSales).mockImplementation(() => ok({ data: [{ ticketTypeName: 'Ngày', ticketsSold: 12, revenue: 90 }], totalSold: 12, totalRevenue: 90 }));
  vi.mocked(analyticsService.ticketSalesTrend).mockImplementation(() => ok({ data: [{ date: day, ticketsSold: 12, revenue: 90 }], totalSold: 12 }));
  vi.mocked(analyticsService.orderStatus).mockImplementation(() => ok({ data: [{ status: 'PAID', count: 7, amount: 90 }], total: 7 }));
  vi.mocked(analyticsService.parkRevenue).mockImplementation(() => ok({ data: [{ parkName: 'SmartPark', revenue: 90, paymentCount: 6 }], totalRevenue: 90 }));
  vi.mocked(analyticsService.checkIns).mockImplementation(() => ok({ byPark: [{ parkName: 'SmartPark', checkIns: 9 }], weekdayWeekend: [{ label: 'Ngày thường', count: 9 }], trend: [{ date: day, checkIns: 9 }], totalCheckIns: 9 }));
  vi.mocked(analyticsService.incidents).mockImplementation(() => ok({ data: [{ severity: 'HIGH', count: 2 }], total: 2 }));
  vi.mocked(analyticsService.maintenance).mockImplementation(() => ok({ data: [{ status: 'SCHEDULED', count: 1, estimatedCost: 10 }], total: 1 }));
}

function renderDashboard() {
  return render(<MemoryRouter><AdminAnalyticsDashboard /></MemoryRouter>);
}

describe('native admin analytics dashboard', () => {
  beforeEach(() => { vi.clearAllMocks(); mockDashboard(); });

  it('renders required real-data KPI and chart sections', async () => {
    renderDashboard();
    expect(await screen.findByText('Doanh thu hôm nay')).toBeInTheDocument();
    expect(screen.getByText('Tổng khách hàng')).toBeInTheDocument();
    expect(screen.getByText('Nhân viên hoạt động')).toBeInTheDocument();
    expect(screen.getByText('Vé chưa sử dụng')).toBeInTheDocument();
    expect(screen.getByText('Doanh thu theo ngày')).toBeInTheDocument();
    expect(screen.getByText('Số vé bán theo ngày')).toBeInTheDocument();
    expect(screen.getByText('Phân bố trạng thái đơn hàng')).toBeInTheDocument();
    expect(screen.getByText('Xu hướng check-in')).toBeInTheDocument();
    expect(screen.getByText('Top loại vé bán chạy')).toBeInTheDocument();
  });

  it('today filter sends an inclusive one-day range', async () => {
    renderDashboard();
    await screen.findByText('Doanh thu hôm nay');
    await userEvent.click(screen.getByRole('button', { name: 'Hôm nay' }));
    await waitFor(() => {
      const latest = vi.mocked(analyticsService.overview).mock.calls.at(-1)?.[0];
      expect(latest?.from).toBe(latest?.to);
    });
  });

  it('keeps healthy sections visible when one chart endpoint fails', async () => {
    vi.mocked(analyticsService.revenueTrend).mockRejectedValueOnce({ status: 503, message: 'warehouse unavailable' });
    renderDashboard();
    expect(await screen.findByText('Tổng khách hàng')).toBeInTheDocument();
    expect(await screen.findByText(/khối dữ liệu tạm thời không tải được/)).toBeInTheDocument();
    expect(screen.getByText('Không thể tải khối dữ liệu này.')).toBeInTheDocument();
    expect(screen.getByText('Top loại vé bán chạy')).toBeInTheDocument();
  });
});
