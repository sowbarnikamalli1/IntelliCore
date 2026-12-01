import axios, { AxiosError } from 'axios'

export function extractErrorMessage(error: unknown, fallback = 'An unexpected error occurred'): string {
  if (axios.isAxiosError(error)) {
    const axiosErr = error as AxiosError<{ message?: string; fieldErrors?: Record<string, string> }>
    const data = axiosErr.response?.data
    if (data?.fieldErrors) {
      const firstError = Object.entries(data.fieldErrors)
        .map(([field, msg]) => `${field}: ${msg}`)
        .join(', ')
      if (firstError) return firstError
    }
    if (data?.message) return data.message
    if (axiosErr.response?.status === 401) return 'Session expired or invalid credentials.'
    if (axiosErr.response?.status === 403) return 'You do not have permission to perform this action.'
    if (axiosErr.response?.status === 404) return 'Requested resource was not found.'
    if (axiosErr.response?.status === 429) return 'Rate limit exceeded. Please wait before retrying.'
    if (axiosErr.message) return axiosErr.message
  }
  if (error instanceof Error) return error.message
  return fallback
}

export function formatDateTime(value?: string | null): string {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return date.toLocaleString()
}

export function formatDate(value?: string | null): string {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return date.toLocaleDateString()
}

export function formatUptime(seconds?: number): string {
  if (seconds === undefined || seconds === null) return '—'
  const hrs = Math.floor(seconds / 3600)
  const mins = Math.floor((seconds % 3600) / 60)
  const secs = seconds % 60
  if (hrs > 0) return `${hrs}h ${mins}m ${secs}s`
  if (mins > 0) return `${mins}m ${secs}s`
  return `${secs}s`
}
