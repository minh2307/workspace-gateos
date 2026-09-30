import apiClient from './apiClient';
import { STORAGE_KEYS } from '../constants';
import type { ApiResponse, TokenResponse, UserResponse, LoginRequest, RegisterRequest, ChangePasswordRequest } from '../types';

export const authService = {
  async login(data: LoginRequest): Promise<ApiResponse<TokenResponse>> {
    return (await apiClient.post<ApiResponse<TokenResponse>>('/auth/login', data)).data;
  },
  async register(data: RegisterRequest): Promise<ApiResponse<UserResponse>> {
    return (await apiClient.post<ApiResponse<UserResponse>>('/auth/register', data)).data;
  },
  async changePassword(data: ChangePasswordRequest): Promise<ApiResponse<null>> {
    return (await apiClient.post<ApiResponse<null>>('/auth/change-password', data)).data;
  },
  async requestPasswordResetOtp(email: string): Promise<ApiResponse<null>> {
    return (await apiClient.post<ApiResponse<null>>('/auth/forgot-password/request', { email })).data;
  },
  async resendPasswordResetOtp(email: string): Promise<ApiResponse<null>> {
    return (await apiClient.post<ApiResponse<null>>('/auth/forgot-password/resend', { email })).data;
  },
  async verifyPasswordResetOtp(email: string, otp: string): Promise<ApiResponse<{ resetSessionToken: string; expiresInSeconds: number }>> {
    return (await apiClient.post<ApiResponse<{ resetSessionToken: string; expiresInSeconds: number }>>('/auth/forgot-password/verify', { email, otp })).data;
  },
  async resetPassword(resetSessionToken: string, newPassword: string, confirmPassword: string): Promise<ApiResponse<null>> {
    return (await apiClient.post<ApiResponse<null>>('/auth/forgot-password/reset', { resetSessionToken, newPassword, confirmPassword })).data;
  },
  // Compatibility for the retired UI only. It invokes the OTP request endpoint.
  async forgotPassword(email: string): Promise<ApiResponse<null>> {
    return (await apiClient.post<ApiResponse<null>>('/auth/forgot-password/request', { email })).data;
  },
  async getMe(): Promise<ApiResponse<UserResponse>> {
    return (await apiClient.get<ApiResponse<UserResponse>>('/auth/me')).data;
  },
  async logout(): Promise<void> {
    try { await apiClient.post('/auth/logout', null, { headers: { 'Device-Id': localStorage.getItem(STORAGE_KEYS.DEVICE_ID) || '' } }); }
    catch { /* local cleanup must still run */ }
  },
};
