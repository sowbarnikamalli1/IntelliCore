import React, { useEffect, useState } from 'react'
import {
  Box, Typography, Card, TableContainer, Table, TableHead, TableRow,
  TableCell, TableBody, Chip, CircularProgress, Alert, Pagination,
  TextField, InputAdornment
} from '@mui/material'
import { Search as SearchIcon } from '@mui/icons-material'
import { auditAPI } from '../services/api'

export default function AuditLogsPage() {
  const [logs, setLogs] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [search, setSearch] = useState('')

  const load = (p = 0) => {
    setLoading(true)
    auditAPI.getLogs(p, 20)
      .then(res => {
        setLogs(res.data.content || [])
        setTotalPages(res.data.totalPages || 0)
      })
      .catch(() => setError('Failed to load audit logs'))
      .finally(() => setLoading(false))
  }

  useEffect(() => { load(page) }, [page])

  const filtered = search
    ? logs.filter(l => l.action?.toLowerCase().includes(search.toLowerCase()) || l.description?.toLowerCase().includes(search.toLowerCase()))
    : logs

  const actionColor = (action) => {
    if (action?.includes('DELETE') || action?.includes('REVOKE')) return 'error'
    if (action?.includes('CREATED') || action?.includes('REGISTER')) return 'success'
    if (action?.includes('LOGIN')) return 'info'
    return 'default'
  }

  return (
    <Box>
      <Box sx={{ mb: 3 }}>
        <Typography variant="h5" fontWeight={700}>Audit Logs</Typography>
        <Typography variant="body2" color="text.secondary">Complete security and compliance trail</Typography>
      </Box>

      <TextField
        placeholder="Search by action or description..."
        value={search}
        onChange={e => setSearch(e.target.value)}
        fullWidth
        sx={{ mb: 2 }}
        InputProps={{ startAdornment: <InputAdornment position="start"><SearchIcon /></InputAdornment> }}
      />

      {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

      <Card>
        {loading ? (
          <Box sx={{ textAlign: 'center', py: 6 }}><CircularProgress /></Box>
        ) : (
          <>
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell><strong>Timestamp</strong></TableCell>
                    <TableCell><strong>Action</strong></TableCell>
                    <TableCell><strong>User</strong></TableCell>
                    <TableCell><strong>Entity</strong></TableCell>
                    <TableCell><strong>Description</strong></TableCell>
                    <TableCell><strong>Status</strong></TableCell>
                    <TableCell><strong>IP</strong></TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {filtered.length === 0 ? (
                    <TableRow>
                      <TableCell colSpan={7} align="center" sx={{ py: 4, color: 'text.secondary' }}>No audit logs found</TableCell>
                    </TableRow>
                  ) : filtered.map(log => (
                    <TableRow key={log.id} hover>
                      <TableCell sx={{ fontSize: 12 }}>{log.createdAt ? new Date(log.createdAt).toLocaleString() : '—'}</TableCell>
                      <TableCell><Chip label={log.action} size="small" color={actionColor(log.action)} /></TableCell>
                      <TableCell>{log.user?.username || '—'}</TableCell>
                      <TableCell sx={{ fontSize: 12 }}>{log.entityType}{log.entityId ? ` #${log.entityId}` : ''}</TableCell>
                      <TableCell sx={{ maxWidth: 300, fontSize: 12 }}>{log.description}</TableCell>
                      <TableCell><Chip label={log.success ? 'Success' : 'Failed'} size="small" color={log.success ? 'success' : 'error'} /></TableCell>
                      <TableCell sx={{ fontSize: 12 }}>{log.clientIp || '—'}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>

            {totalPages > 1 && (
              <Box sx={{ p: 2, display: 'flex', justifyContent: 'center' }}>
                <Pagination count={totalPages} page={page + 1} onChange={(_, p) => setPage(p - 1)} color="primary" />
              </Box>
            )}
          </>
        )}
      </Card>
    </Box>
  )
}
