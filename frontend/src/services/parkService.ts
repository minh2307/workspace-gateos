import apiClient from './apiClient';
import type { ApiResponse, PageResponse, Park, Zone, Ride, TicketType } from '../types';

export const parkService = {
  async getParks(page = 0, size = 10): Promise<ApiResponse<PageResponse<Park>>> {
    return (await apiClient.get<ApiResponse<PageResponse<Park>>>('/parks', { params: { page, size } })).data;
  },
  async getParkById(id: number): Promise<ApiResponse<Park>> {
    return (await apiClient.get<ApiResponse<Park>>(`/parks/${id}`)).data;
  },
  async getZones(parkId: number): Promise<ApiResponse<Zone[]>> {
    return (await apiClient.get<ApiResponse<Zone[]>>(`/parks/${parkId}/zones`)).data;
  },
};

export const rideService = {
  async getRides(page = 0, size = 10, filters?: { zoneId?: number; status?: string; search?: string }): Promise<ApiResponse<PageResponse<Ride>>> {
    return (await apiClient.get<ApiResponse<PageResponse<Ride>>>('/rides', { params: { page, size, ...filters } })).data;
  },
  async getRideById(id: number): Promise<ApiResponse<Ride>> {
    return (await apiClient.get<ApiResponse<Ride>>(`/rides/${id}`)).data;
  },
  async createRide(zoneId: number, ride: Partial<Ride>): Promise<ApiResponse<Ride>> {
    return (await apiClient.post<ApiResponse<Ride>>(`/rides/zones/${zoneId}`, ride)).data;
  },
  async updateStatus(id: number, status: string): Promise<ApiResponse<Ride>> {
    return (await apiClient.patch<ApiResponse<Ride>>(`/rides/${id}/status`, null, { params: { status } })).data;
  },
};

export const ticketTypeService = {
  async getTicketTypes(): Promise<ApiResponse<TicketType[]>> {
    return (await apiClient.get<ApiResponse<TicketType[]>>('/ticket-types')).data;
  },
};
