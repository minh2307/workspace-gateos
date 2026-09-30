import apiClient from './apiClient';
import { API_BASE_URL, STORAGE_KEYS } from '../constants';
import type {
  ApiResponse, ChatHistoryMessage, ChatMode, ChatSession, DashboardSummary,
  ForecastResult, ForecastType, Incident, PageResponse, UserResponse, Zone,
  MaintenanceRecord,
} from '../types';

export const chatService = {
  async sendMessage(question: string, mode: ChatMode, sessionCode?: string): Promise<unknown> {
    return (await apiClient.post<unknown>('/chat', { question, mode, sessionCode }, { timeout: 250_000 })).data;
  },
  async history(): Promise<ApiResponse<{ sessions: ChatSession[] }>> {
    return (await apiClient.get<ApiResponse<{ sessions: ChatSession[] }>>('/chat/history')).data;
  },
  async clearHistory(): Promise<ApiResponse<number>> {
    return (await apiClient.delete<ApiResponse<number>>('/chat/history')).data;
  },
  async sendPublicMessage(question: string): Promise<unknown> {
    return (await apiClient.post<unknown>('/public/chat', { question }, { timeout: 250_000 })).data;
  },
  async streamMessage(input: { question: string; mode: ChatMode; sessionCode?: string; guest?: boolean }, callbacks: {
    onStage(stage: string, message: string): void;
    onToken(token: string): void;
    onComplete(response: unknown): void;
    onError(error: { code?: string; message?: string; retryable?: boolean }): void;
  }, signal: AbortSignal): Promise<void> {
    const token = localStorage.getItem(STORAGE_KEYS.ACCESS_TOKEN);
    const url = `${API_BASE_URL}${input.guest ? '/public/chat/stream' : '/chat/stream'}`;
    const response = await fetch(url, {
      method: 'POST', signal,
      headers: {
        'Content-Type': 'application/json', Accept: 'text/event-stream',
        ...(token && !input.guest ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: JSON.stringify(input.guest
        ? { question: input.question }
        : { question: input.question, mode: input.mode, sessionCode: input.sessionCode }),
    });
    if (!response.ok || !response.body) {
      const failure = await response.json().catch(() => ({})) as { message?: string; errorCode?: string };
      throw { status: response.status, code: failure.errorCode, message: failure.message || 'Không thể mở luồng trả lời.' };
    }
    const reader = response.body.getReader();
    const decoder = new TextDecoder();
    let buffer = '';
    const dispatch = (block: string) => {
      let event = 'message';
      const data: string[] = [];
      for (const line of block.split(/\r?\n/)) {
        if (line.startsWith('event:')) event = line.slice(6).trim();
        if (line.startsWith('data:')) data.push(line.slice(5).trimStart());
      }
      if (!data.length) return;
      const parsed = JSON.parse(data.join('\n')) as Record<string, unknown>;
      if (event === 'stage') callbacks.onStage(String(parsed.stage || ''), String(parsed.message || ''));
      else if (event === 'token') callbacks.onToken(String(parsed.content || ''));
      else if (event === 'complete') callbacks.onComplete(parsed);
      else if (event === 'error') callbacks.onError(parsed as { code?: string; message?: string; retryable?: boolean });
    };
    while (true) {
      const { value, done } = await reader.read();
      buffer += decoder.decode(value, { stream: !done });
      const blocks = buffer.split(/\r?\n\r?\n/);
      buffer = blocks.pop() || '';
      blocks.forEach(dispatch);
      if (done) break;
    }
    if (buffer.trim()) dispatch(buffer);
  },
};

export const forecastService = {
  async create(input: { parkId:number; forecastType:ForecastType; forecastFrom:string; forecastTo:string; historyDays:number }): Promise<ApiResponse<ForecastResult>> {
    return (await apiClient.post<ApiResponse<ForecastResult>>('/admin/forecasts', input)).data;
  },
  async get(code: string): Promise<ApiResponse<ForecastResult>> {
    return (await apiClient.get<ApiResponse<ForecastResult>>(`/admin/forecasts/${encodeURIComponent(code)}`)).data;
  },
  async list(page = 0, size = 20): Promise<ApiResponse<PageResponse<ForecastResult>>> {
    return (await apiClient.get<ApiResponse<PageResponse<ForecastResult>>>('/admin/forecasts', { params: { page, size } })).data;
  },
};

export const dashboardService = {
  async getSummary(): Promise<ApiResponse<DashboardSummary & Record<string, unknown>>> {
    return (await apiClient.get<ApiResponse<DashboardSummary & Record<string, unknown>>>('/dashboard/metrics')).data;
  },
};

export const incidentService = {
  async getIncidents(page = 0, size = 50): Promise<ApiResponse<PageResponse<Incident>>> {
    return (await apiClient.get<ApiResponse<PageResponse<Incident>>>('/incidents', { params: { page, size } })).data;
  },
  async createIncident(data: { zoneId:number; description:string; severity:string }): Promise<ApiResponse<Incident>> {
    return (await apiClient.post<ApiResponse<Incident>>('/incidents', data)).data;
  },
};

export const employeeService = {
  async getAssignedZones(): Promise<ApiResponse<Zone[]>> {
    return (await apiClient.get<ApiResponse<Zone[]>>('/employee/zones')).data;
  },
};

export const maintenanceService = {
  async list(page=0,size=50):Promise<ApiResponse<PageResponse<MaintenanceRecord>>>{
    return (await apiClient.get<ApiResponse<PageResponse<MaintenanceRecord>>>('/maintenance',{params:{page,size}})).data;
  },
};

export const userService = {
  async getUsers(page = 0, size = 10): Promise<ApiResponse<PageResponse<UserResponse>>> {
    return (await apiClient.get<ApiResponse<PageResponse<UserResponse>>>('/users', { params: { page, size } })).data;
  },
  async updateUserStatus(id: number, status: string): Promise<ApiResponse<UserResponse>> {
    return (await apiClient.put<ApiResponse<UserResponse>>(`/users/${id}/status`, null, { params: { status } })).data;
  },
};

export const couponService = {
  async validate(code: string, orderTotal: number): Promise<ApiResponse<number>> {
    return (await apiClient.get<ApiResponse<number>>('/promotions/validate', { params: { code, orderTotal } })).data;
  },
};

export type { ChatHistoryMessage };
