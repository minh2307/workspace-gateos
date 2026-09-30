import apiClient from './apiClient';
import type { ApiResponse } from '../types';

/* ─── Analytics Filter Params ─── */
export interface AnalyticsFilterParams {
  from?: string;
  to?: string;
  parkId?: string;
  zoneId?: string;
  ticketTypeId?: string;
}

/* ─── Response DTOs (mirror backend contracts) ─── */
export interface OverviewResponse {
  todayRevenue: number;
  monthRevenue: number;
  totalRevenue: number;
  totalOrders: number;
  pendingOrders: number;
  successfulPayments: number;
  failedPayments: number;
  ticketsSold: number;
  ticketsCheckedIn: number;
  unusedTickets: number;
  unresolvedIncidents: number;
  activeMaintenance: number;
  totalCustomers: number;
  activeEmployees: number;
  periodFrom: string;
  periodTo: string;
}

export interface RevenueTrendPoint {
  date: string;
  revenue: number;
  paymentCount: number;
  orderCount: number;
}
export interface RevenueTrendResponse {
  data: RevenueTrendPoint[];
  grandTotal: number;
}

export interface OrderTrendPoint {
  date: string;
  orderCount: number;
  grossRevenue: number;
}
export interface OrderTrendResponse {
  data: OrderTrendPoint[];
  grandTotal: number;
}

export interface PaymentStatusItem {
  status: string;
  count: number;
  amount: number;
}
export interface PaymentStatusResponse {
  data: PaymentStatusItem[];
  total: number;
}

export interface TicketSalesItem {
  ticketTypeName: string;
  ticketsSold: number;
  revenue: number;
}
export interface TicketSalesResponse {
  data: TicketSalesItem[];
  totalSold: number;
  totalRevenue: number;
}

export interface TicketSalesTrendPoint {
  date: string;
  ticketsSold: number;
  revenue: number;
}
export interface TicketSalesTrendResponse {
  data: TicketSalesTrendPoint[];
  totalSold: number;
}

export interface OrderStatusItem {
  status: string;
  count: number;
  amount: number;
}
export interface OrderStatusResponse {
  data: OrderStatusItem[];
  total: number;
}

export interface ParkRevenueItem {
  parkName: string;
  revenue: number;
  paymentCount: number;
}
export interface ParkRevenueResponse {
  data: ParkRevenueItem[];
  totalRevenue: number;
}

export interface CheckInByPark {
  parkName: string;
  checkIns: number;
}
export interface WeekdayVsWeekend {
  label: string;
  count: number;
}
export interface CheckInResponse {
  byPark: CheckInByPark[];
  weekdayWeekend: WeekdayVsWeekend[];
  trend: Array<{ date: string; checkIns: number }>;
  totalCheckIns: number;
}

export interface IncidentBySeverity {
  severity: string;
  count: number;
}
export interface IncidentResponse {
  data: IncidentBySeverity[];
  total: number;
}

export interface MaintenanceByStatus {
  status: string;
  count: number;
  estimatedCost: number;
}
export interface MaintenanceResponse {
  data: MaintenanceByStatus[];
  total: number;
}

/* ─── API Client ─── */
function params(filter?: AnalyticsFilterParams): Record<string, string> {
  const p: Record<string, string> = {};
  if (filter?.from) p.from = filter.from;
  if (filter?.to) p.to = filter.to;
  if (filter?.parkId) p.parkId = filter.parkId;
  if (filter?.zoneId) p.zoneId = filter.zoneId;
  if (filter?.ticketTypeId) p.ticketTypeId = filter.ticketTypeId;
  return p;
}

export const analyticsService = {
  async overview(filter?: AnalyticsFilterParams): Promise<ApiResponse<OverviewResponse>> {
    return (await apiClient.get<ApiResponse<OverviewResponse>>('/admin/analytics/overview', { params: params(filter) })).data;
  },
  async revenueTrend(filter?: AnalyticsFilterParams): Promise<ApiResponse<RevenueTrendResponse>> {
    return (await apiClient.get<ApiResponse<RevenueTrendResponse>>('/admin/analytics/revenue-trend', { params: params(filter) })).data;
  },
  async orderTrend(filter?: AnalyticsFilterParams): Promise<ApiResponse<OrderTrendResponse>> {
    return (await apiClient.get<ApiResponse<OrderTrendResponse>>('/admin/analytics/order-trend', { params: params(filter) })).data;
  },
  async paymentStatus(filter?: AnalyticsFilterParams): Promise<ApiResponse<PaymentStatusResponse>> {
    return (await apiClient.get<ApiResponse<PaymentStatusResponse>>('/admin/analytics/payment-status', { params: params(filter) })).data;
  },
  async ticketSales(filter?: AnalyticsFilterParams): Promise<ApiResponse<TicketSalesResponse>> {
    return (await apiClient.get<ApiResponse<TicketSalesResponse>>('/admin/analytics/ticket-sales', { params: params(filter) })).data;
  },
  async ticketSalesTrend(filter?: AnalyticsFilterParams): Promise<ApiResponse<TicketSalesTrendResponse>> {
    return (await apiClient.get<ApiResponse<TicketSalesTrendResponse>>('/admin/analytics/ticket-sales-trend', { params: params(filter) })).data;
  },
  async orderStatus(filter?: AnalyticsFilterParams): Promise<ApiResponse<OrderStatusResponse>> {
    return (await apiClient.get<ApiResponse<OrderStatusResponse>>('/admin/analytics/order-status', { params: params(filter) })).data;
  },
  async parkRevenue(filter?: AnalyticsFilterParams): Promise<ApiResponse<ParkRevenueResponse>> {
    return (await apiClient.get<ApiResponse<ParkRevenueResponse>>('/admin/analytics/park-revenue', { params: params(filter) })).data;
  },
  async checkIns(filter?: AnalyticsFilterParams): Promise<ApiResponse<CheckInResponse>> {
    return (await apiClient.get<ApiResponse<CheckInResponse>>('/admin/analytics/check-ins', { params: params(filter) })).data;
  },
  async incidents(filter?: AnalyticsFilterParams): Promise<ApiResponse<IncidentResponse>> {
    return (await apiClient.get<ApiResponse<IncidentResponse>>('/admin/analytics/incidents', { params: params(filter) })).data;
  },
  async maintenance(filter?: AnalyticsFilterParams): Promise<ApiResponse<MaintenanceResponse>> {
    return (await apiClient.get<ApiResponse<MaintenanceResponse>>('/admin/analytics/maintenance', { params: params(filter) })).data;
  },
};
