export type RoleName = 'ROLE_ADMIN' | 'ROLE_DEVELOPER' | 'ROLE_VIEWER'

export interface User {
  id: number
  username: string
  email: string
  fullName?: string
  active: boolean
  roles: string[]
  createdAt?: string
}

export interface AuthResponse {
  accessToken: string
  refreshToken: string
  tokenType: string
  expiresIn: number
  user: User
}

export type AuthType = 'BOTH' | 'JWT' | 'API_KEY' | 'NONE'

export interface ApiDefinition {
  id: number
  name: string
  description?: string
  baseUrl: string
  targetUrl?: string
  gatewayUrl: string
  version: string
  allowedMethods: string
  authType: AuthType
  endpointConfig?: string
  timeoutMs: number
  active: boolean
  rateLimitingEnabled: boolean
  rateLimitRpm: number
  createdByUsername?: string
  createdAt?: string
  updatedAt?: string
}

export interface ApiKey {
  id: number
  label: string
  keyPrefix: string
  rawKey?: string | null
  active: boolean
  expired: boolean
  ownerUsername?: string
  apiDefinitionId?: number | null
  apiDefinitionName?: string | null
  rateLimitRpm?: number | null
  expiresAt?: string | null
  lastUsedAt?: string | null
  createdAt?: string
}

export interface ApiRequestLog {
  id: number
  apiId?: number | null
  apiName?: string | null
  userId?: number | null
  username?: string | null
  apiKeyId?: number | null
  authMethod?: string | null
  method: string
  path: string
  statusCode?: number | null
  durationMs?: number | null
  clientIp?: string | null
  userAgent?: string | null
  suspicious: boolean
  suspiciousReason?: string | null
  createdAt: string
}

export interface AuditLog {
  id: number
  userId?: number | null
  username?: string | null
  action: string
  entityType?: string | null
  entityId?: number | null
  description?: string | null
  clientIp?: string | null
  success: boolean
  createdAt: string
}

export type SecurityEventType =
  | 'AUTH_FAILURE'
  | 'REPEATED_AUTH_FAILURE'
  | 'UNAUTHORIZED_ACCESS'
  | 'INVALID_API_KEY'
  | 'RATE_LIMIT_VIOLATION'
  | 'SUSPICIOUS_REQUEST'
  | 'SSRF_ATTEMPT'
  | 'ACCOUNT_DISABLED_LOGIN'

export type SecuritySeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL'
export type SecurityEventStatus = 'OPEN' | 'INVESTIGATING' | 'RESOLVED' | 'DISMISSED'

export interface SecurityEvent {
  id: number
  eventType: SecurityEventType
  severity: SecuritySeverity
  status: SecurityEventStatus
  sourceIp?: string | null
  username?: string | null
  apiName?: string | null
  requestPath?: string | null
  httpMethod?: string | null
  description: string
  details?: string | null
  resolvedBy?: string | null
  resolvedAt?: string | null
  createdAt: string
}

export interface SecurityOverview {
  totalEvents: number
  openEvents: number
  investigatingEvents: number
  resolvedEvents: number
  criticalAndHighOpen: number
  eventsLast24Hours: number
  eventsByType: Record<string, number>
  eventsBySeverity: Record<string, number>
  recentEvents: SecurityEvent[]
}

export interface ApiTrafficItem {
  apiName: string
  requestCount: number
  errorCount: number
  avgLatencyMs: number
}

export interface MethodBreakdownItem {
  method: string
  count: number
}

export interface UserUsageItem {
  username: string
  requestCount: number
  errorCount: number
}

export interface AnalyticsOverview {
  totalRequests: number
  successfulRequests: number
  failedRequests: number
  totalRequestsToday: number
  successfulRequestsToday: number
  totalRequests7Days: number
  suspiciousRequestsToday: number
  errorCountToday: number
  errorRatePercent: number
  avgResponseTimeMs: number
  activeApiCount: number
  totalApiCount: number
  activeKeyCount: number
  openSecurityEvents: number
  topApis: ApiTrafficItem[]
  methodBreakdown: MethodBreakdownItem[]
  usageByUser: UserUsageItem[]
  recentActivity: ApiRequestLog[]
}

export interface TrafficPoint {
  timestamp: string
  totalRequests: number
  successCount: number
  errorCount: number
  avgLatencyMs: number
}

export interface SystemHealth {
  status: 'UP' | 'DEGRADED' | 'DOWN'
  applicationStatus: string
  databaseStatus: string
  redisStatus: string
  rateLimiterMode: string
  uptimeSeconds: number
  usedMemoryMb: number
  maxMemoryMb: number
  activeThreads: number
  components: Record<string, unknown>
  checkedAt: string
}

export interface PageResponse<T> {
  content: T[]
  totalElements: number
  totalPages: number
  number: number
  size: number
  first: boolean
  last: boolean
}
