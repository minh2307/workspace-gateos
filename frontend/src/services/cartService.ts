import apiClient from './apiClient';
import type { ApiResponse, Cart } from '../types';

export const cartService = {
  async get(): Promise<ApiResponse<Cart>> { return (await apiClient.get<ApiResponse<Cart>>('/cart')).data; },
  async add(ticketTypeId: number, quantity: number): Promise<ApiResponse<Cart>> {
    return (await apiClient.post<ApiResponse<Cart>>('/cart/items', { ticketTypeId, quantity })).data;
  },
  async update(itemId: number, quantity: number): Promise<ApiResponse<Cart>> {
    return (await apiClient.put<ApiResponse<Cart>>(`/cart/items/${itemId}`, { quantity })).data;
  },
  async remove(itemId: number): Promise<ApiResponse<Cart>> {
    return (await apiClient.delete<ApiResponse<Cart>>(`/cart/items/${itemId}`)).data;
  },
  async clear(): Promise<ApiResponse<Cart>> { return (await apiClient.delete<ApiResponse<Cart>>('/cart')).data; },
};
