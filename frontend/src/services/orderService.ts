import apiClient, { createIdempotencyKey } from './apiClient';
import type { ApiResponse, CheckoutRequest, CheckoutResponse, Order, Payment, Ticket, PageResponse, CheckInHistory } from '../types';

export const orderService = {
  async checkout(data: CheckoutRequest, idempotencyKey = createIdempotencyKey()): Promise<ApiResponse<CheckoutResponse>> {
    return (await apiClient.post<ApiResponse<CheckoutResponse>>('/orders/checkout', data,
      { headers: { 'X-Idempotency-Key': idempotencyKey } })).data;
  },
  async getMyOrders(): Promise<ApiResponse<Order[]>> {
    return (await apiClient.get<ApiResponse<Order[]>>('/orders/my-orders')).data;
  },
  async getOrderByCode(code: string): Promise<ApiResponse<Order>> {
    return (await apiClient.get<ApiResponse<Order>>(`/orders/code/${encodeURIComponent(code)}`)).data;
  },
  async getAllOrders(page = 0, size = 10): Promise<ApiResponse<PageResponse<Order>>> {
    return (await apiClient.get<ApiResponse<PageResponse<Order>>>('/orders', { params: { page, size } })).data;
  },
  async cancelOrder(code: string): Promise<ApiResponse<Order>> {
    return (await apiClient.post<ApiResponse<Order>>(`/orders/code/${encodeURIComponent(code)}/cancel`)).data;
  },
};

export const paymentService = {
  async getPayment(paymentId: number): Promise<ApiResponse<Payment>> {
    return (await apiClient.get<ApiResponse<Payment>>(`/payments/${paymentId}`)).data;
  },
  async cancel(paymentId: number): Promise<ApiResponse<Payment>> {
    return (await apiClient.post<ApiResponse<Payment>>(`/payments/${paymentId}/cancel`)).data;
  },
  async getAll(page = 0, size = 20): Promise<ApiResponse<PageResponse<Payment>>> {
    return (await apiClient.get<ApiResponse<PageResponse<Payment>>>('/payments', { params: { page, size } })).data;
  },
};

export const ticketService = {
  async getMyTickets(page = 0, size = 50): Promise<ApiResponse<PageResponse<Ticket>>> {
    return (await apiClient.get<ApiResponse<PageResponse<Ticket>>>('/tickets', { params: { page, size } })).data;
  },
  async getTicketByCode(code: string): Promise<ApiResponse<Ticket>> {
    return (await apiClient.get<ApiResponse<Ticket>>(`/tickets/code/${encodeURIComponent(code)}`)).data;
  },
  async checkIn(code: string): Promise<ApiResponse<{ ticketCode: string; checkInTime: string; status: string }>> {
    return (await apiClient.post<ApiResponse<{ ticketCode: string; checkInTime: string; status: string }>>(`/tickets/check-in/${encodeURIComponent(code)}`)).data;
  },
  async checkInHistory(page=0,size=50):Promise<ApiResponse<PageResponse<CheckInHistory>>>{
    return (await apiClient.get<ApiResponse<PageResponse<CheckInHistory>>>('/tickets/check-ins',{params:{page,size}})).data;
  },
};
