import React, { useEffect, useState } from 'react'
import { Grid, Card, CardContent, Typography, Box, CircularProgress, Alert, Chip } from '@mui/material'
import {
  TrendingUp as TrendingUpIcon,
  Security as SecurityIcon,
  Api as ApiIcon,
  VpnKey as KeyIcon,
  ErrorOutline as ErrorIcon,
  Speed as SpeedIcon,
} from '@mui/icons-material'
import { BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer, PieChart, Pie, Cell } from 'recharts'
import { analyticsAPI } from '../services/api'
import { useAuth } from '../contexts/AuthContext'

// KPI Card component
function KpiCard({ title, value, subtitle, icon, color = 'primary.main' }) {
  return (
    <Card sx={{ height: '100%' }}>
      <CardContent>
        <Box sx={{ display: 'flex', alignItems: 'flex-start', justifyContent: 'space-between' }}>
          <Box>
            <Typography variant="body2" color="text.secondary" gutterBottom>{title}</Typography>
            <Typography variant="h4" fontWeight={700}>{value ?? '—'}</Typography>
            {subtitle && (
              <Typography variant="caption" color="text.secondary">{subtitle}</Typography>
            )}
          </Box>
          <Box sx={{ p: 1.5, bgcolor: color, borderRadius: 2, opacity: 0.9 }}>
            {React.cloneElement(icon, { sx: { color: 'white' } })}
          </Box>
        </Box>
      </CardContent>
    </Card>
  )
}

const COLORS = ['#6366f1', '#06b6d4', '#10b981', '#f59e0b', '#ef4444']

export default function DashboardPage() {
  const { user } = useAuth()
  const [overview, setOverview] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    analyticsAPI.getOverview()
      .then(res => setOverview(res.data))
      .catch(() => setError('Could not load analytics. Backend may not be running.'))
      .finally(() => setLoading(false))
  }, [])

  if (loading) return (
    <Box sx={{ display: 'flex', justifyContent: 'center', mt: 10 }}>
      <CircularProgress />
    </Box>
  )

  return (
    <Box>
      {/* Page header */}
      <Box sx={{ mb: 4 }}>
        <Typography variant="h4" fontWeight={700}>
          Welcome back, {user?.username} 👋
        </Typography>
        <Typography variant="body2" color="text.secondary">
          Here's your platform overview for today
        </Typography>
      </Box>

      {error && <Alert severity="warning" sx={{ mb: 3 }}>{error}</Alert>}

      {/* KPI Cards */}
      <Grid container spacing={3} sx={{ mb: 4 }}>
        <Grid item xs={12} sm={6} md={4}>
          <KpiCard
            title="Requests Today"
            value={overview?.totalRequestsToday?.toLocaleString() ?? 0}
            subtitle="API requests in the last 24h"
            icon={<TrendingUpIcon />}
            color="#6366f1"
          />
        </Grid>
        <Grid item xs={12} sm={6} md={4}>
          <KpiCard
            title="Suspicious Requests"
            value={overview?.suspiciousRequestsToday ?? 0}
            subtitle="Flagged today"
            icon={<SecurityIcon />}
            color="#ef4444"
          />
        </Grid>
        <Grid item xs={12} sm={6} md={4}>
          <KpiCard
            title="Error Rate"
            value={overview ? `${overview.errorRatePercent}%` : '—'}
            subtitle="4xx + 5xx responses today"
            icon={<ErrorIcon />}
            color="#f59e0b"
          />
        </Grid>
        <Grid item xs={12} sm={6} md={4}>
          <KpiCard
            title="Avg Response Time"
            value={overview ? `${Math.round(overview.avgResponseTimeMs)}ms` : '—'}
            subtitle="Last 7 days average"
            icon={<SpeedIcon />}
            color="#06b6d4"
          />
        </Grid>
        <Grid item xs={12} sm={6} md={4}>
          <KpiCard
            title="Registered APIs"
            value={overview?.activeApiCount ?? 0}
            subtitle="Total API definitions"
            icon={<ApiIcon />}
            color="#10b981"
          />
        </Grid>
        <Grid item xs={12} sm={6} md={4}>
          <KpiCard
            title="API Keys"
            value={overview?.activeKeyCount ?? 0}
            subtitle="Total keys issued"
            icon={<KeyIcon />}
            color="#8b5cf6"
          />
        </Grid>
      </Grid>

      {/* Top APIs Chart */}
      {overview?.topApis && overview.topApis.length > 0 && (
        <Grid container spacing={3}>
          <Grid item xs={12} md={7}>
            <Card>
              <CardContent>
                <Typography variant="h6" fontWeight={600} gutterBottom>
                  Top APIs by Traffic (7 days)
                </Typography>
                <ResponsiveContainer width="100%" height={260}>
                  <BarChart data={overview.topApis}>
                    <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.1)" />
                    <XAxis dataKey="apiName" tick={{ fontSize: 12 }} />
                    <YAxis tick={{ fontSize: 12 }} />
                    <Tooltip />
                    <Bar dataKey="requestCount" fill="#6366f1" radius={[6, 6, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </CardContent>
            </Card>
          </Grid>

          <Grid item xs={12} md={5}>
            <Card>
              <CardContent>
                <Typography variant="h6" fontWeight={600} gutterBottom>
                  Traffic Distribution
                </Typography>
                <ResponsiveContainer width="100%" height={260}>
                  <PieChart>
                    <Pie
                      data={overview.topApis}
                      dataKey="requestCount"
                      nameKey="apiName"
                      cx="50%"
                      cy="50%"
                      outerRadius={90}
                      label={({ name, percent }) => `${name} ${(percent * 100).toFixed(0)}%`}
                    >
                      {overview.topApis.map((_, index) => (
                        <Cell key={index} fill={COLORS[index % COLORS.length]} />
                      ))}
                    </Pie>
                    <Tooltip />
                  </PieChart>
                </ResponsiveContainer>
              </CardContent>
            </Card>
          </Grid>
        </Grid>
      )}

      {/* Empty state */}
      {(!overview?.topApis || overview.topApis.length === 0) && !error && (
        <Card>
          <CardContent sx={{ textAlign: 'center', py: 6 }}>
            <ApiIcon sx={{ fontSize: 60, color: 'text.disabled', mb: 2 }} />
            <Typography variant="h6" color="text.secondary" gutterBottom>
              No traffic data yet
            </Typography>
            <Typography variant="body2" color="text.disabled">
              Register APIs and start routing traffic through the gateway to see analytics here.
            </Typography>
          </CardContent>
        </Card>
      )}
    </Box>
  )
}
