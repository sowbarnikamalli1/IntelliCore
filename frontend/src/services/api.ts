import axios, { Method } from 'axios'
import apiClient from '../api/client'
import type {
  AnalyticsOverview,
  ApiDefinition,
  ApiKey,
  ApiRequestLog,
  AuditLog,
  AuthResponse,
  AuthType,
  PageResponse,
  SecurityEvent,
  SecurityEventStatus,
  SecurityEventType,
  SecurityOverview,
  SecuritySeverity,
  SystemHealth,
  TrafficPoint,
  User,
} from '../types'

export const authAPI = {
  register: (data: { username: string; email: string; password: string; fullName?: string }) =>
    apiClient.post<AuthResponse>('/auth/register', data),
  login: (data: { usernameOrEmail: string; password: string }) =>
    apiClient.post<AuthResponse>('/auth/login', data),
  refresh: (refreshToken: string) =>
    apiClient.post<AuthResponse>('/auth/refresh', { refreshToken }),
  logout: () => apiClient.post<{ message: string }>('/auth/logout'),
  changePassword: (data: { currentPassword: string; newPassword: string }) =>
    apiClient.post<{ message: string }>('/auth/change-password', data),
  forgotPasswordStatus: () =>
    apiClient.get<{ configured: boolean; message: string }>('/auth/forgot-password/status'),
}

export const userAPI = {
  getMe: () => apiClient.get<User>('/users/me'),
  updateMe: (data: { fullName?: string; email?: string }) =>
    apiClient.put<User>('/users/me', data),
  getUsers: (params?: { search?: string; role?: string; active?: boolean | ''; page?: number; size?: number }) =>
    apiClient.get<PageResponse<User>>('/users', {
      params: {
        ...(params?.search ? { search: params.search } : {}),
        ...(params?.role ? { role: params.role } : {}),
        ...(params?.active !== '' && params?.active !== undefined ? { active: params.active } : {}),
        page: params?.page ?? 0,
        size: params?.size ?? 10,
      },
    }),
  getUserById: (id: number | string) => apiClient.get<User>(`/users/${id}`),
  createUser: (data: {
    username: string
    email: string
    password: string
    fullName?: string
    active: boolean
    roles: string[]
  }) => apiClient.post<User>('/users', data),
  updateUser: (
    id: number | string,
    data: { email?: string; fullName?: string; active?: boolean; roles?: string[]; newPassword?: string }
  ) => apiClient.put<User>(`/users/${id}`, data),
  updateStatus: (id: number | string, active: boolean) =>
    apiClient.patch<User>(`/users/${id}/status`, { active }),
  updateRoles: (id: number | string, roles: string[]) =>
    apiClient.put<User>(`/users/${id}/roles`, { roles }),
  deleteUser: (id: number | string) => apiClient.delete<{ message: string }>(`/users/${id}`),
}

export interface ApiDefinitionPayload {
  name: string
  description?: string
  baseUrl: string
  targetUrl?: string
  version: string
  allowedMethods: string
  authType: AuthType
  endpointConfig?: string
  timeoutMs: number
  active: boolean
  rateLimitingEnabled: boolean
  rateLimitRpm: number
}

export const apiDefinitionAPI = {
  list: (params?: { search?: string; active?: boolean | ''; version?: string; method?: string; page?: number; size?: number }) =>
    apiClient.get<PageResponse<ApiDefinition>>('/apis', {
      params: {
        ...(params?.search ? { search: params.search } : {}),
        ...(params?.active !== '' && params?.active !== undefined ? { active: params.active } : {}),
        ...(params?.version ? { version: params.version } : {}),
        ...(params?.method ? { method: params.method } : {}),
        page: params?.page ?? 0,
        size: params?.size ?? 10,
      },
    }),
  getAll: () => apiClient.get<ApiDefinition[]>('/apis/all'),
  getById: (id: number | string) => apiClient.get<ApiDefinition>(`/apis/${id}`),
  create: (data: ApiDefinitionPayload) => apiClient.post<ApiDefinition>('/apis', data),
  update: (id: number | string, data: ApiDefinitionPayload) => apiClient.put<ApiDefinition>(`/apis/${id}`, data),
  delete: (id: number | string) => apiClient.delete<{ message: string }>(`/apis/${id}`),
}

export const apiKeyAPI = {
  create: (data: { label: string; apiDefinitionId?: number | null; rateLimitRpm?: number | null; expiresAt?: string | null }) =>
    apiClient.post<ApiKey>('/keys', data),
  getAll: (all = false) => apiClient.get<ApiKey[]>('/keys', { params: { all } }),
  rotate: (id: number) => apiClient.post<ApiKey>(`/keys/${id}/rotate`),
  revoke: (id: number) => apiClient.delete<{ message: string }>(`/keys/${id}`),
}

export const gatewayAPI = {
  invoke: (params: {
    apiName: string
    path: string
    method: Method
    apiKey?: string
    useJwt?: boolean
    body?: string
  }) => {
    const cleanPath = params.path.startsWith('/') ? params.path : `/${params.path}`
    const headers: Record<string, string> = { 'Content-Type': 'application/json' }
    if (params.apiKey) {
      headers['X-API-Key'] = params.apiKey
    }
    if (params.useJwt) {
      const token = localStorage.getItem('accessToken')
      if (token) headers['Authorization'] = `Bearer ${token}`
    }
    return axios.request({
      url: `/gateway/${params.apiName}${cleanPath}`,
      method: params.method,
      headers,
      data: params.body && !['GET', 'HEAD'].includes(params.method.toUpperCase()) ? params.body : undefined,
      validateStatus: () => true,
      timeout: 15000,
    })
  },
}

export const analyticsAPI = {
  getOverview: () => apiClient.get<AnalyticsOverview>('/analytics/overview'),
  getTraffic: (hours = 24) => apiClient.get<TrafficPoint[]>(`/analytics/traffic`, { params: { hours } }),
  getTopApis: (days = 7) => apiClient.get(`/analytics/top-apis`, { params: { days } }),
}

export const requestLogAPI = {
  getLogs: (params?: {
    apiId?: number | ''
    method?: string
    statusGroup?: string
    suspicious?: boolean | ''
    search?: string
    startDate?: string
    endDate?: string
    page?: number
    size?: number
  }) =>
    apiClient.get<PageResponse<ApiRequestLog>>('/request-logs', {
      params: {
        ...(params?.apiId ? { apiId: params.apiId } : {}),
        ...(params?.method ? { method: params.method } : {}),
        ...(params?.statusGroup ? { statusGroup: params.statusGroup } : {}),
        ...(params?.suspicious !== '' && params?.suspicious !== undefined ? { suspicious: params.suspicious } : {}),
        ...(params?.search ? { search: params.search } : {}),
        ...(params?.startDate ? { startDate: params.startDate } : {}),
        ...(params?.endDate ? { endDate: params.endDate } : {}),
        page: params?.page ?? 0,
        size: params?.size ?? 20,
      },
    }),
}

export const securityAPI = {
  getOverview: () => apiClient.get<SecurityOverview>('/security/overview'),
  getEvents: (params?: {
    type?: SecurityEventType | ''
    severity?: SecuritySeverity | ''
    status?: SecurityEventStatus | ''
    search?: string
    page?: number
    size?: number
  }) =>
    apiClient.get<PageResponse<SecurityEvent>>('/security/events', {
      params: {
        ...(params?.type ? { type: params.type } : {}),
        ...(params?.severity ? { severity: params.severity } : {}),
        ...(params?.status ? { status: params.status } : {}),
        ...(params?.search ? { search: params.search } : {}),
        page: params?.page ?? 0,
        size: params?.size ?? 20,
      },
    }),
  updateStatus: (id: number, data: { status: SecurityEventStatus; notes?: string }) =>
    apiClient.patch<SecurityEvent>(`/security/events/${id}/status`, data),
}

export const auditAPI = {
  getLogs: (params?: { search?: string; action?: string; success?: boolean | ''; page?: number; size?: number }) =>
    apiClient.get<PageResponse<AuditLog>>('/audit-logs', {
      params: {
        ...(params?.search ? { search: params.search } : {}),
        ...(params?.action ? { action: params.action } : {}),
        ...(params?.success !== '' && params?.success !== undefined ? { success: params.success } : {}),
        page: params?.page ?? 0,
        size: params?.size ?? 20,
      },
    }),
}

export const systemAPI = {
  getHealth: () => apiClient.get<SystemHealth>('/system/health'),
}
