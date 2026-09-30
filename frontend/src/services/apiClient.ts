import axios, { AxiosError, type InternalAxiosRequestConfig } from 'axios';
import { API_BASE_URL, STORAGE_KEYS, MESSAGES } from '../constants';
import type { ApiResponse, AppError, ErrorPayload, TokenResponse } from '../types';

type RetryConfig = InternalAxiosRequestConfig & { _retry?: boolean };

const apiClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: 15_000,
  headers: { 'Content-Type': 'application/json' },
});

function requestId(): string {
  return globalThis.crypto?.randomUUID?.() || `web-${Date.now()}`;
}

function clearSession(): void {
  localStorage.removeItem(STORAGE_KEYS.ACCESS_TOKEN);
  localStorage.removeItem(STORAGE_KEYS.REFRESH_TOKEN);
  localStorage.removeItem(STORAGE_KEYS.USER);
}

apiClient.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const token = localStorage.getItem(STORAGE_KEYS.ACCESS_TOKEN);
  if (token) config.headers.Authorization = `Bearer ${token}`;
  config.headers['X-Request-ID'] = requestId();
  return config;
});

let refreshPromise: Promise<string> | null = null;

async function refreshAccessToken(): Promise<string> {
  const refreshToken = localStorage.getItem(STORAGE_KEYS.REFRESH_TOKEN);
  const deviceId = localStorage.getItem(STORAGE_KEYS.DEVICE_ID);
  if (!refreshToken || !deviceId) throw new Error('No refresh session');
  const response = await axios.post<ApiResponse<TokenResponse>>(`${API_BASE_URL}/auth/refresh-token`,
    { refreshToken, deviceId }, { timeout: 15_000, headers: { 'Content-Type': 'application/json', 'X-Request-ID': requestId() } });
  localStorage.setItem(STORAGE_KEYS.ACCESS_TOKEN, response.data.data.accessToken);
  localStorage.setItem(STORAGE_KEYS.REFRESH_TOKEN, response.data.data.refreshToken);
  return response.data.data.accessToken;
}

apiClient.interceptors.response.use(response => response, async (error: AxiosError) => {
  const config = error.config as RetryConfig | undefined;
  const isAuthEndpoint = config?.url?.includes('/auth/login') || config?.url?.includes('/auth/register') || config?.url?.includes('/auth/refresh-token') || config?.url?.includes('/auth/forgot-password');
  if (error.response?.status === 401 && config && !config._retry && !isAuthEndpoint) {
    config._retry = true;
    try {
      refreshPromise ||= refreshAccessToken().finally(() => { refreshPromise = null; });
      const accessToken = await refreshPromise;
      config.headers.Authorization = `Bearer ${accessToken}`;
      return apiClient(config);
    } catch {
      clearSession();
      window.location.replace('/login?reason=session-expired');
    }
  }
  if (error.response?.status === 403 && window.location.pathname !== '/403') {
    window.location.assign('/403');
  }
  return Promise.reject(normalizeError(error));
});

export function normalizeError(error: unknown): AppError {
  if (axios.isAxiosError(error)) {
    const status = error.response?.status;
    const data = (error.response?.data || {}) as ErrorPayload & { data?: Record<string, string> };
    const fallback: Record<number, string> = {
      400: 'Dữ liệu yêu cầu không hợp lệ.', 401: MESSAGES.ERROR_SESSION_EXPIRED,
      403: MESSAGES.ERROR_FORBIDDEN, 404: 'Không tìm thấy tài nguyên.',
      409: 'Yêu cầu xung đột với trạng thái hiện tại.', 429: 'Bạn thao tác quá nhanh. Vui lòng thử lại sau.',
      500: MESSAGES.ERROR_CONNECTION,
    };
    return {
      status,
      code: data.errorCode || data.code,
      message: data.message || (status ? fallback[status] : undefined) || error.message || MESSAGES.ERROR_CONNECTION,
      fieldErrors: data.errors || data.data,
      retryable: data.retryable,
      provider: data.provider,
    };
  }
  return error instanceof Error ? { message: error.message } : { message: MESSAGES.ERROR_CONNECTION };
}

export function createIdempotencyKey(): string {
  return `checkout-${requestId()}`;
}

export default apiClient;
