
import React, { useEffect, useState } from 'react'
import {
  Box,
  Typography,
  Button,
  Card,
  CardContent,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Chip,
  IconButton,
  Dialog,
  DialogTitle,
  DialogContent,
  DialogActions,
  TextField,
  Alert,
  CircularProgress,
  Tooltip,
  Switch,
  FormControlLabel
} from '@mui/material'

import {
  Add as AddIcon,
  Edit as EditIcon,
  Delete as DeleteIcon,
  Refresh as RefreshIcon
} from '@mui/icons-material'

import { apiDefinitionAPI } from '../services/api'
import { useSnackbar } from 'notistack'
import { useAuth } from '../contexts/AuthContext'

const EMPTY_FORM = {
  name: '',
  description: '',
  baseUrl: '',
  version: 'v1',
  active: true,
  rateLimitingEnabled: true,
  rateLimitRpm: 60
}

export default function ApiManagementPage() {
  const { isDeveloper, isAdmin } = useAuth()
  const { enqueueSnackbar } = useSnackbar()

  const [apis, setApis] = useState([])
  const [loading, setLoading] = useState(true)
  const [dialogOpen, setDialogOpen] = useState(false)
  const [editingApi, setEditingApi] = useState(null)
  const [form, setForm] = useState(EMPTY_FORM)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')

  // Load APIs from backend
  const loadApis = () => {
    setLoading(true)

    apiDefinitionAPI.getAll()
      .then(res => {
        const data = res.data

        // Support both array and paginated API responses
        const apiList = Array.isArray(data)
          ? data
          : Array.isArray(data?.content)
            ? data.content
            : []

        setApis(apiList)
      })
      .catch(err => {
        console.error('Failed to load APIs:', err)
        enqueueSnackbar(
          err.response?.data?.message || 'Failed to load APIs',
          { variant: 'error' }
        )
        setApis([])
      })
      .finally(() => {
        setLoading(false)
      })
  }

  useEffect(() => {
    loadApis()
  }, [])

  // Open create dialog
  const openCreate = () => {
    setEditingApi(null)
    setForm({ ...EMPTY_FORM })
    setError('')
    setDialogOpen(true)
  }

  // Open edit dialog
  const openEdit = (api) => {
    setEditingApi(api)

    setForm({
      name: api.name || '',
      description: api.description || '',
      baseUrl: api.baseUrl || '',
      version: api.version || 'v1',
      active: api.active ?? true,
      rateLimitingEnabled: api.rateLimitingEnabled ?? true,
      rateLimitRpm: api.rateLimitRpm ?? 60
    })

    setError('')
    setDialogOpen(true)
  }

  // Create or update API
  const handleSave = async () => {
    setError('')

    if (!form.name.trim() || !form.baseUrl.trim()) {
      setError('API Name and Base URL are required.')
      return
    }

    if (!Number.isInteger(Number(form.rateLimitRpm)) ||
        Number(form.rateLimitRpm) < 1) {
      setError('Rate limit must be a positive whole number.')
      return
    }

    setSaving(true)

    try {
      const payload = {
        ...form,
        name: form.name.trim(),
        baseUrl: form.baseUrl.trim(),
        rateLimitRpm: Number(form.rateLimitRpm)
      }

      if (editingApi) {
        await apiDefinitionAPI.update(editingApi.id, payload)
        enqueueSnackbar('API updated successfully', {
          variant: 'success'
        })
      } else {
        await apiDefinitionAPI.create(payload)
        enqueueSnackbar('API created successfully', {
          variant: 'success'
        })
      }

      setDialogOpen(false)
      loadApis()

    } catch (err) {
      console.error('Failed to save API:', err)

      setError(
        err.response?.data?.message || 'Save failed. Please try again.'
      )
    } finally {
      setSaving(false)
    }
  }

  // Delete API
  const handleDelete = async (api) => {
    if (!window.confirm(
      `Delete API "${api.name}"? This cannot be undone.`
    )) {
      return
    }

    try {
      await apiDefinitionAPI.delete(api.id)

      enqueueSnackbar('API deleted successfully', {
        variant: 'success'
      })

      loadApis()

    } catch (err) {
      console.error('Failed to delete API:', err)

      enqueueSnackbar(
        err.response?.data?.message || 'Delete failed',
        { variant: 'error' }
      )
    }
  }

  return (
    <Box>
      {/* Page Header */}
      <Box
        sx={{
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          mb: 3
        }}
      >
        <Box>
          <Typography variant="h5" fontWeight={700}>
            API Management
          </Typography>

          <Typography variant="body2" color="text.secondary">
            Register and manage your APIs
          </Typography>
        </Box>

        <Box sx={{ display: 'flex', gap: 1 }}>
          <Tooltip title="Refresh">
            <IconButton
              onClick={loadApis}
              disabled={loading}
            >
              <RefreshIcon />
            </IconButton>
          </Tooltip>

          {isDeveloper() && (
            <Button
              variant="contained"
              startIcon={<AddIcon />}
              onClick={openCreate}
            >
              Register API
            </Button>
          )}
        </Box>
      </Box>

      {/* API Table */}
      <Card>
        {loading ? (
          <CardContent sx={{ textAlign: 'center', py: 6 }}>
            <CircularProgress />
            <Typography
              variant="body2"
              color="text.secondary"
              sx={{ mt: 2 }}
            >
              Loading APIs...
            </Typography>
          </CardContent>
        ) : apis.length === 0 ? (
          <CardContent sx={{ textAlign: 'center', py: 6 }}>
            <Typography
              variant="h6"
              gutterBottom
            >
              No APIs registered yet
            </Typography>

            <Typography color="text.secondary">
              Click "Register API" to get started.
            </Typography>

            {isDeveloper() && (
              <Button
                variant="contained"
                startIcon={<AddIcon />}
                onClick={openCreate}
                sx={{ mt: 2 }}
              >
                Register Your First API
              </Button>
            )}
          </CardContent>
        ) : (
          <TableContainer>
            <Table>
              <TableHead>
                <TableRow>
                  <TableCell><strong>Name</strong></TableCell>
                  <TableCell><strong>Base URL</strong></TableCell>
                  <TableCell><strong>Version</strong></TableCell>
                  <TableCell><strong>Rate Limit</strong></TableCell>
                  <TableCell><strong>Status</strong></TableCell>
                  <TableCell><strong>Created By</strong></TableCell>
                  <TableCell align="right">
                    <strong>Actions</strong>
                  </TableCell>
                </TableRow>
              </TableHead>

              <TableBody>
                {apis.map(api => (
                  <TableRow key={api.id} hover>
                    <TableCell>
                      <Typography fontWeight={600}>
                        {api.name}
                      </Typography>

                      <Typography
                        variant="caption"
                        color="text.secondary"
                      >
                        {api.description}
                      </Typography>
                    </TableCell>

                    <TableCell>
                      <Typography
                        variant="body2"
                        sx={{
                          fontFamily: 'monospace',
                          fontSize: 12
                        }}
                      >
                        {api.baseUrl}
                      </Typography>
                    </TableCell>

                    <TableCell>
                      <Chip
                        label={api.version}
                        size="small"
                      />
                    </TableCell>

                    <TableCell>
                      {api.rateLimitingEnabled
                        ? `${api.rateLimitRpm} rpm`
                        : 'Disabled'}
                    </TableCell>

                    <TableCell>
                      <Chip
                        label={api.active ? 'Active' : 'Inactive'}
                        color={api.active ? 'success' : 'default'}
                        size="small"
                      />
                    </TableCell>

                    <TableCell>
                      {api.createdByUsername || '—'}
                    </TableCell>

                    <TableCell align="right">
                      {isDeveloper() && (
                        <Tooltip title="Edit">
                          <IconButton
                            size="small"
                            onClick={() => openEdit(api)}
                          >
                            <EditIcon fontSize="small" />
                          </IconButton>
                        </Tooltip>
                      )}

                      {isAdmin() && (
                        <Tooltip title="Delete">
                          <IconButton
                            size="small"
                            color="error"
                            onClick={() => handleDelete(api)}
                          >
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

      {/* Create / Edit Dialog */}
      <Dialog
        open={dialogOpen}
        onClose={() => !saving && setDialogOpen(false)}
        maxWidth="sm"
        fullWidth
      >
        <DialogTitle>
          {editingApi ? 'Edit API' : 'Register New API'}
        </DialogTitle>

        <DialogContent
          sx={{
            display: 'flex',
            flexDirection: 'column',
            gap: 2,
            pt: 2
          }}
        >
          {error && (
            <Alert severity="error">
              {error}
            </Alert>
          )}

          <TextField
            label="API Name"
            value={form.name}
            onChange={e =>
              setForm({ ...form, name: e.target.value })
            }
            required
            fullWidth
            helperText="Lowercase letters, numbers, hyphens only"
          />

          <TextField
            label="Description"
            value={form.description}
            onChange={e =>
              setForm({ ...form, description: e.target.value })
            }
            multiline
            rows={2}
            fullWidth
          />

          <TextField
            label="Base URL"
            value={form.baseUrl}
            onChange={e =>
              setForm({ ...form, baseUrl: e.target.value })
            }
            required
            fullWidth
            placeholder="https://api.example.com"
          />

          <TextField
            label="Version"
            value={form.version}
            onChange={e =>
              setForm({ ...form, version: e.target.value })
            }
            fullWidth
          />

          <TextField
            label="Rate Limit (requests/min)"
            type="number"
            value={form.rateLimitRpm}
            onChange={e =>
              setForm({
                ...form,
                rateLimitRpm: e.target.value
              })
            }
            fullWidth
          />

          <FormControlLabel
            control={
              <Switch
                checked={form.active}
                onChange={e =>
                  setForm({
                    ...form,
                    active: e.target.checked
                  })
                }
              />
            }
            label="Active"
          />

          <FormControlLabel
            control={
              <Switch
                checked={form.rateLimitingEnabled}
                onChange={e =>
                  setForm({
                    ...form,
                    rateLimitingEnabled: e.target.checked
                  })
                }
              />
            }
            label="Enable Rate Limiting"
          />
        </DialogContent>

        <DialogActions sx={{ p: 3 }}>
          <Button
            onClick={() => setDialogOpen(false)}
            disabled={saving}
          >
            Cancel
          </Button>

          <Button
            variant="contained"
            onClick={handleSave}
            disabled={saving}
          >
            {saving ? (
              <CircularProgress size={20} color="inherit" />
            ) : (
              editingApi ? 'Save Changes' : 'Register API'
            )}
          </Button>
        </DialogActions>
      </Dialog>
    </Box>
  )
}
