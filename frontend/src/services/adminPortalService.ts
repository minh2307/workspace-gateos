import apiClient from './apiClient';
import type { ApiResponse, PageResponse } from '../types';

export type AdminResourceKey = 'employees' | 'parks' | 'zones' | 'ticketTypes' | 'payments' |
  'promotions' | 'incidents' | 'maintenance' | 'auditLogs';
export type AdminRecord = { id: string | number; [key: string]: unknown };
export interface AdminListParams { search?: string; status?: string; parkId?: string; branchId?: string; category?: string; result?: string }

const endpoints: Record<Exclude<AdminResourceKey, 'zones'>, string> = {
  employees: '/employees',
  parks: '/parks',
  ticketTypes: '/ticket-types',
  payments: '/payments',
  promotions: '/promotions',
  incidents: '/incidents',
  maintenance: '/maintenance',
  auditLogs: '/audit-logs',
};

function identify(row: Record<string, unknown>, index: number): AdminRecord {
  return { ...row, id: (row.id ?? row.paymentId ?? row.employeeCode ?? row.incidentCode ?? row.maintenanceCode ?? `row-${index}`) as string | number };
}

function filter(rows: AdminRecord[], params: AdminListParams): AdminRecord[] {
  const search = params.search?.trim().toLowerCase();
  return rows.filter(row => {
    if (search && !Object.values(row).map(String).join(' ').toLowerCase().includes(search)) return false;
    if (params.status && row.status !== params.status) return false;
    if (params.parkId && String(row.parkId) !== params.parkId) return false;
    if (params.result && row.result !== params.result) return false;
    return true;
  });
}

async function rows(path: string): Promise<AdminRecord[]> {
  const response = (await apiClient.get<ApiResponse<PageResponse<Record<string, unknown>> | Record<string, unknown>[]>>(path,
    { params: { page: 0, size: 100 } })).data.data;
  const content = Array.isArray(response) ? response : response.content;
  return content.map(identify);
}

function clean(record: Record<string, unknown>) {
  const copy = { ...record };
  delete copy.id;
  delete copy.employeeCode;
  delete copy.parkCode;
  delete copy.parkName;
  delete copy.createdAt;
  delete copy.updatedAt;
  return copy;
}

function zonePayload(record: Record<string, unknown>) {
  const payload = clean(record);
  return {
    name: payload.name,
    code: payload.code,
    description: payload.description || '',
    maxCapacity: Number(payload.maxCapacity || 0),
    status: payload.status || 'ACTIVE',
  };
}

function ticketTypePayload(record: Record<string, unknown>) {
  const payload = clean(record);
  return {
    parkId: Number(payload.parkId),
    name: payload.name,
    description: payload.description || '',
    standardPrice: Number(payload.standardPrice || 0),
    type: payload.type || 'ADULT',
    totalQuantity: Number(payload.totalQuantity || payload.availableQuantity || 0),
    availableQuantity: Number(payload.availableQuantity || payload.totalQuantity || 0),
    status: payload.status || 'ACTIVE',
  };
}

export const adminPortalService = {
  async list(resource: AdminResourceKey, params: AdminListParams = {}): Promise<AdminRecord[]> {
    if (resource === 'zones') {
      if (params.parkId) return filter(await rows(`/parks/${params.parkId}/zones`), params);
      const parks = await rows('/parks');
      const result = await Promise.all(parks.map(park => rows(`/parks/${park.id}/zones`)));
      return filter(result.flat(), params);
    }
    return filter(await rows(endpoints[resource]), params);
  },
  async create(resource: AdminResourceKey, record: Omit<AdminRecord, 'id'>): Promise<AdminRecord> {
    if (resource === 'zones') {
      const parkId = Number(record.parkId);
      if (!parkId) throw new Error('Vui lòng nhập Park ID trước khi tạo khu vực.');
      const response = (await apiClient.post<ApiResponse<Record<string, unknown>>>(`/parks/${parkId}/zones`, zonePayload(record))).data.data;
      return identify(response, 0);
    }
    if (resource === 'ticketTypes') {
      const response = (await apiClient.post<ApiResponse<Record<string, unknown>>>('/ticket-types', ticketTypePayload(record))).data.data;
      return identify(response, 0);
    }
    const supported: Partial<Record<AdminResourceKey, string>> = { employees: '/employees', parks: '/parks', promotions: '/promotions' };
    const path = supported[resource];
    if (!path) throw new Error('Backend không cho phép tạo tài nguyên này qua contract hiện tại.');
    const response = (await apiClient.post<ApiResponse<Record<string, unknown>>>(path, clean(record))).data.data;
    return identify(response, 0);
  },
  async update(resource: AdminResourceKey, id: string | number, patch: Partial<AdminRecord>): Promise<AdminRecord> {
    if (resource === 'parks') {
      const response = (await apiClient.put<ApiResponse<Record<string, unknown>>>(`/parks/${id}`, clean(patch))).data.data;
      return identify(response, 0);
    }
    if (resource === 'employees') {
      const response = (await apiClient.put<ApiResponse<Record<string, unknown>>>(`/employees/${id}`, clean(patch))).data.data;
      return identify(response, 0);
    }
    if (resource === 'zones') {
      const response = (await apiClient.put<ApiResponse<Record<string, unknown>>>(`/parks/zones/${id}`, zonePayload(patch))).data.data;
      return identify(response, 0);
    }
    if (resource === 'ticketTypes') {
      const response = (await apiClient.put<ApiResponse<Record<string, unknown>>>(`/ticket-types/${id}`, ticketTypePayload(patch))).data.data;
      return identify(response, 0);
    }
    throw new Error('Backend không cung cấp thao tác cập nhật này.');
  },
  async uploadParkImage(id: string | number, file: File, altText?: string): Promise<void> {
    const formData = new FormData();
    formData.append('file', file);
    if (altText) formData.append('altText', altText);
    await apiClient.post(`/admin/media/parks/${id}/image`, formData);
  },
  async uploadRideImage(id: string | number, file: File, altText?: string): Promise<void> {
    const formData = new FormData();
    formData.append('file', file);
    if (altText) formData.append('altText', altText);
    await apiClient.post(`/admin/media/rides/${id}/image`, formData);
  },
  async dangerousAction(resource: AdminResourceKey, id: string | number, action: string): Promise<void> {
    if (resource === 'parks' && action === 'disable') { await apiClient.delete(`/parks/${id}`); return; }
    if (resource === 'employees' && action === 'disable') { await apiClient.delete(`/employees/${id}`); return; }
    if (resource === 'zones' && action === 'disable') { await apiClient.delete(`/parks/zones/${id}`); return; }
    if (resource === 'ticketTypes' && action === 'disable') { await apiClient.delete(`/ticket-types/${id}`); return; }
    if (resource === 'incidents' && action === 'close') { await apiClient.patch(`/incidents/${String(id).replace('INC-', '')}/status`, null, { params: { status: 'CLOSED' } }); return; }
    if (resource === 'maintenance' && action === 'cancel') { await apiClient.patch(`/maintenance/${String(id).replace('MNT-', '')}`, { status: 'CANCELLED', reason: 'Cancelled by administrator' }); return; }
    throw new Error('Thao tác không được backend contract cho phép.');
  },
};
