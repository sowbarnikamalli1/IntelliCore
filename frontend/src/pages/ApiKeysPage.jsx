import React, { useEffect, useState } from 'react'
import {
  Box, Typography, Button, Card, CardContent, Table, TableBody,
  TableCell, TableContainer, TableHead, TableRow, Chip, IconButton,
  Dialog, DialogTitle, DialogContent, DialogActions, TextField,
  Alert, CircularProgress, Tooltip
} from '@mui/material'
import { Add as AddIcon, Delete as DeleteIcon, ContentCopy as CopyIcon, Refresh as RefreshIcon } from '@mui/icons-material'
import { apiKeyAPI } from '../services/api'
import { useSnackbar } from 'notistack'
import { format } from 'date-fns'

export default function ApiKeysPage() {
  const { enqueueSnackbar } = useSnackbar()
  const [keys, setKeys] = useState([])
  const [loading, setLoading] = useState(true)
  const [dialogOpen, setDialogOpen] = useState(false)
  const [form, setForm] = useState({ label: '', expiresAt: '' })
  const [creating, setCreating] = useState(false)
  const [error, setError] = useState('')
  const [newKey, setNewKey] = useState(null) // The raw key shown once

  const loadKeys = () => {
    setLoading(true)
    apiKeyAPI.getAll()
      .then(res => setKeys(res.data))
      .catch(() => enqueueSnackbar('Failed to load keys', { variant: 'error' }))
      .finally(() => setLoading(false))
  }

  useEffect(loadKeys, [])

  const handleCreate = async () => {
    setError('')
    setCreating(true)
    try {
      const payload = { label: form.label }
      if (form.expiresAt) payload.expiresAt = form.expiresAt
      const res = await apiKeyAPI.create(payload)
      setNewKey(res.data)
      setDialogOpen(false)
      setForm({ label: '', expiresAt: '' })
      loadKeys()
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to create key')
    } finally {
      setCreating(false)
    }
  }

  const handleRevoke = async (id, label) => {
    if (!window.confirm(`Revoke key "${label}"? All requests using it will fail.`)) return
    try {
      await apiKeyAPI.revoke(id)
      enqueueSnackbar('Key revoked', { variant: 'success' })
      loadKeys()
    } catch (err) {
      enqueueSnackbar(err.response?.data?.message || 'Failed to revoke key', { variant: 'error' })
    }
  }

  const copyToClipboard = (text) => {
    navigator.clipboard.writeText(text)
    enqueueSnackbar('Copied to clipboard!', { variant: 'info' })
  }

  return (
    <Box>
      <Box sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', mb: 3 }}>
        <Box>
          <Typography variant="h5" fontWeight={700}>API Keys</Typography>
          <Typography variant="body2" color="text.secondary">Manage authentication keys for API access</Typography>
        </Box>
        <Box sx={{ display: 'flex', gap: 1 }}>
          <Tooltip title="Refresh"><IconButton onClick={loadKeys}><RefreshIcon /></IconButton></Tooltip>
          <Button variant="contained" startIcon={<AddIcon />} onClick={() => { setError(''); setDialogOpen(true) }}>Generate Key</Button>
        </Box>
      </Box>

      {/* New Key Display — shown ONCE */}
      {newKey && (
        <Alert
          severity="success"
          sx={{ mb: 3 }}
          onClose={() => setNewKey(null)}
          action={
            <IconButton size="small" onClick={() => copyToClipboard(newKey.rawKey)}><CopyIcon fontSize="small" /></IconButton>
          }
        >
          <strong>⚠️ Save this key now — it will NEVER be shown again!</strong><br />
          <Typography component="span" sx={{ fontFamily: 'monospace', fontSize: 13, wordBreak: 'break-all' }}>
            {newKey.rawKey}
          </Typography>
        </Alert>
      )}

      <Card>
        {loading ? (
          <CardContent sx={{ textAlign: 'center', py: 6 }}><CircularProgress /></CardContent>
        ) : keys.length === 0 ? (
          <CardContent sx={{ textAlign: 'center', py: 6 }}>
            <Typography color="text.secondary">No API keys yet. Generate one to authenticate API requests.</Typography>
          </CardContent>
        ) : (
          <TableContainer>
            <Table>
              <TableHead>
                <TableRow>
                  <TableCell><strong>Label</strong></TableCell>
                  <TableCell><strong>Key Prefix</strong></TableCell>
                  <TableCell><strong>Status</strong></TableCell>
                  <TableCell><strong>Expires</strong></TableCell>
                  <TableCell><strong>Last Used</strong></TableCell>
                  <TableCell><strong>Created</strong></TableCell>
                  <TableCell align="right"><strong>Actions</strong></TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {keys.map(key => (
                  <TableRow key={key.id} hover>
                    <TableCell><Typography fontWeight={600}>{key.label}</Typography></TableCell>
                    <TableCell><Typography sx={{ fontFamily: 'monospace', fontSize: 13 }}>{key.keyPrefix}...</Typography></TableCell>
                    <TableCell><Chip label={key.active ? 'Active' : 'Revoked'} color={key.active ? 'success' : 'default'} size="small" /></TableCell>
                    <TableCell>{key.expiresAt ? new Date(key.expiresAt).toLocaleDateString() : 'Never'}</TableCell>
                    <TableCell>{key.lastUsedAt ? new Date(key.lastUsedAt).toLocaleString() : 'Never'}</TableCell>
                    <TableCell>{key.createdAt ? new Date(key.createdAt).toLocaleDateString() : '—'}</TableCell>
                    <TableCell align="right">
                      {key.active && (
                        <Tooltip title="Revoke key">
                          <IconButton size="small" color="error" onClick={() => handleRevoke(key.id, key.label)}>
                            <DeleteIcon fontSize="small" />
                          </IconButton>
                        </Tooltip>
                      )}
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        )}
      </Card>

      <Dialog open={dialogOpen} onClose={() => setDialogOpen(false)} maxWidth="xs" fullWidth>
        <DialogTitle>Generate New API Key</DialogTitle>
        <DialogContent sx={{ display: 'flex', flexDirection: 'column', gap: 2, pt: 2 }}>
          {error && <Alert severity="error">{error}</Alert>}
          <TextField label="Label" value={form.label} onChange={e => setForm({ ...form, label: e.target.value })} required placeholder="e.g. Production Key" />
          <TextField label="Expiry Date (optional)" type="datetime-local" value={form.expiresAt} onChange={e => setForm({ ...form, expiresAt: e.target.value })} InputLabelProps={{ shrink: true }} />
        </DialogContent>
        <DialogActions sx={{ p: 3 }}>
          <Button onClick={() => setDialogOpen(false)}>Cancel</Button>
          <Button variant="contained" onClick={handleCreate} disabled={creating || !form.label}>
            {creating ? <CircularProgress size={20} color="inherit" /> : 'Generate Key'}
          </Button>
        </DialogActions>
      </Dialog>
    </Box>
  )
}
