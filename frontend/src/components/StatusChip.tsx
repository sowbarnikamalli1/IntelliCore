import { Chip } from '@mui/material'
import type { SecurityEventStatus, SecuritySeverity } from '../types'

export function MethodChip({ method }: { method: string }) {
  const m = method.toUpperCase()
  const colorMap: Record<string, 'primary' | 'success' | 'warning' | 'error' | 'info' | 'default'> = {
    GET: 'info',
    POST: 'success',
    PUT: 'warning',
    PATCH: 'secondary' as 'info',
    DELETE: 'error',
    HEAD: 'default',
  }
  return <Chip label={m} size="small" color={colorMap[m] ?? 'default'} variant="outlined" />
}

export function HttpStatusChip({ status }: { status?: number | null }) {
  if (!status) return <Chip label="—" size="small" />
  const color = status >= 500 ? 'error' : status >= 400 ? 'warning' : status >= 200 ? 'success' : 'default'
  return <Chip label={String(status)} size="small" color={color} />
}

export function SeverityChip({ severity }: { severity: SecuritySeverity }) {
  const colorMap: Record<SecuritySeverity, 'default' | 'info' | 'warning' | 'error'> = {
    LOW: 'info',
    MEDIUM: 'warning',
    HIGH: 'error',
    CRITICAL: 'error',
  }
  return (
    <Chip
      label={severity}
      size="small"
      color={colorMap[severity]}
      variant={severity === 'CRITICAL' ? 'filled' : 'outlined'}
    />
  )
}

export function SecurityStatusChip({ status }: { status: SecurityEventStatus }) {
  const colorMap: Record<SecurityEventStatus, 'error' | 'warning' | 'success' | 'default'> = {
    OPEN: 'error',
    INVESTIGATING: 'warning',
    RESOLVED: 'success',
    DISMISSED: 'default',
  }
  return <Chip label={status} size="small" color={colorMap[status]} />
}
