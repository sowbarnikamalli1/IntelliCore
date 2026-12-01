
import React, { useEffect, useState } from 'react'
import {
  Box,
  Typography,
  Card,
  CardContent,
  Grid,
  CircularProgress,
  Alert,
  ToggleButtonGroup,
  ToggleButton,
} from '@mui/material'

import {
  LineChart,
  Line,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  ResponsiveContainer,
  BarChart,
  Bar,
} from 'recharts'

import { analyticsAPI } from '../services/api'

// Normalize traffic data from backend.
// Supports arrays, paginated responses and object-based responses.
const normalizeTraffic = (response) => {
  const rawData = response?.data ?? response

  const records = Array.isArray(rawData)
    ? rawData
    : Array.isArray(rawData?.content)
      ? rawData.content
      : Array.isArray(rawData?.data)
        ? rawData.data
        : []

  return records.map((item, index) => {
    const time = Array.isArray(item)
      ? item[0]
      : item.timestamp ??
        item.time ??
        item.hour ??
        item.date ??
        item.bucket

    const count = Array.isArray(item)
      ? item[1]
      : item.requestCount ??
        item.count ??
        item.totalRequests ??
        item.requests ??
        item.value ??
        0

    const parsedDate = time != null ? new Date(time) : null

    return {
      time:
        parsedDate && !Number.isNaN(parsedDate.getTime())
          ? parsedDate.toLocaleString()
          : String(time ?? `Point ${index + 1}`),
      count: Number(count) || 0,
    }
  })
}

export default function AnalyticsPage() {
  const [overview, setOverview] = useState(null)
  const [traffic, setTraffic] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [hours, setHours] = useState(24)

  useEffect(() => {
    let active = true

    const loadAnalytics = async () => {
      setLoading(true)
      setError('')

      try {
        const [ovRes, trRes] = await Promise.all([
          analyticsAPI.getOverview(),
          analyticsAPI.getTraffic(hours),
        ])

        if (!active) return

        setOverview(ovRes.data)
        setTraffic(normalizeTraffic(trRes.data))
      } catch (err) {
        if (!active) return

        console.error('Analytics loading failed:', err)

        setError(
          err.response?.data?.message ||
            'Failed to load analytics data. Please check the backend.'
        )
      } finally {
        if (active) {
          setLoading(false)
        }
      }
    }

    loadAnalytics()

    return () => {
      active = false
    }
  }, [hours])

  if (loading) {
    return (
      <Box
        sx={{
          display: 'flex',
          justifyContent: 'center',
          mt: 10,
        }}
      >
        <CircularProgress />
      </Box>
    )
  }

  return (
    <Box>
      {/* Page heading */}
      <Box sx={{ mb: 3 }}>
        <Typography variant="h5" fontWeight={700}>
          Analytics
        </Typography>

        <Typography variant="body2" color="text.secondary">
          Traffic and performance metrics
        </Typography>
      </Box>

      {/* Error message */}
      {error && (
        <Alert severity="warning" sx={{ mb: 3 }}>
          {error}
        </Alert>
      )}

      {/* Summary cards */}
      <Grid container spacing={2} sx={{ mb: 4 }}>
        {[
          {
            label: 'Total Requests (7d)',
            value:
              overview?.totalRequests7Days?.toLocaleString() ?? '—',
          },
          {
            label: 'Error Rate',
            value: overview
              ? `${overview.errorRatePercent ?? 0}%`
              : '—',
          },
          {
            label: 'Avg Response Time',
            value: overview
              ? `${Math.round(
                  overview.avgResponseTimeMs ?? 0
                )}ms`
              : '—',
          },
          {
            label: 'Suspicious (today)',
            value:
              overview?.suspiciousRequestsToday ?? '—',
          },
        ].map((item) => (
          <Grid item xs={12} sm={6} md={3} key={item.label}>
            <Card>
              <CardContent>
                <Typography
                  variant="body2"
                  color="text.secondary"
                >
                  {item.label}
                </Typography>

                <Typography variant="h5" fontWeight={700}>
                  {item.value}
                </Typography>
              </CardContent>
            </Card>
          </Grid>
        ))}
      </Grid>

      {/* Hourly traffic chart */}
      <Card sx={{ mb: 3 }}>
        <CardContent>
          <Box
            sx={{
              display: 'flex',
              justifyContent: 'space-between',
              alignItems: 'center',
              mb: 2,
              flexWrap: 'wrap',
              gap: 2,
            }}
          >
            <Typography variant="h6" fontWeight={600}>
              Hourly Traffic
            </Typography>

            <ToggleButtonGroup
              size="small"
              value={hours}
              exclusive
              onChange={(_, value) => {
                if (value) setHours(value)
              }}
            >
              <ToggleButton value={6}>6h</ToggleButton>
              <ToggleButton value={24}>24h</ToggleButton>
              <ToggleButton value={72}>3d</ToggleButton>
            </ToggleButtonGroup>
          </Box>

          {traffic.length > 0 ? (
            <ResponsiveContainer width="100%" height={280}>
              <LineChart data={traffic}>
                <CartesianGrid
                  strokeDasharray="3 3"
                  stroke="rgba(255,255,255,0.1)"
                />

                <XAxis
                  dataKey="time"
                  tick={{ fontSize: 11 }}
                />

                <YAxis tick={{ fontSize: 11 }} />

                <Tooltip />

                <Line
                  type="monotone"
                  dataKey="count"
                  stroke="#6366f1"
                  strokeWidth={2}
                  dot={false}
                />
              </LineChart>
            </ResponsiveContainer>
          ) : (
            <Typography
              color="text.secondary"
              textAlign="center"
              py={4}
            >
              No traffic data for selected period
            </Typography>
          )}
        </CardContent>
      </Card>

      {/* Top APIs chart */}
      {overview?.topApis?.length > 0 && (
        <Card>
          <CardContent>
            <Typography
              variant="h6"
              fontWeight={600}
              gutterBottom
            >
              Top APIs by Request Count
            </Typography>

            <ResponsiveContainer width="100%" height={240}>
              <BarChart data={overview.topApis}>
                <CartesianGrid
                  strokeDasharray="3 3"
                  stroke="rgba(255,255,255,0.1)"
                />

                <XAxis
                  dataKey="apiName"
                  tick={{ fontSize: 12 }}
                />

                <YAxis tick={{ fontSize: 12 }} />

                <Tooltip />

                <Bar
                  dataKey="requestCount"
                  fill="#06b6d4"
                  radius={[6, 6, 0, 0]}
                />
              </BarChart>
            </ResponsiveContainer>
          </CardContent>
        </Card>
      )}
    </Box>
  )
}
