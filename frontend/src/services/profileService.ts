import apiClient from './apiClient';
import type { ApiResponse, CustomerProfile } from '../types';

export const profileService = {
  async get(): Promise<ApiResponse<CustomerProfile>> {
    return (await apiClient.get<ApiResponse<CustomerProfile>>('/customers/me')).data;
  },
  async update(profile: CustomerProfile): Promise<ApiResponse<CustomerProfile>> {
    return (await apiClient.put<ApiResponse<CustomerProfile>>('/customers/me', profile)).data;
  },
};
