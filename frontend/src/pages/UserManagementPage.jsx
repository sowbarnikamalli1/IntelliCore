import React, { useEffect, useState } from 'react'
import { Box, Typography, Card, CardContent, Table, TableBody, TableCell, TableContainer, TableHead, TableRow, Chip, CircularProgress, Alert } from '@mui/material'
import { userAPI } from '../services/api'

export default function UserManagementPage() {
  const [users, setUsers] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    userAPI.getAllUsers()
      .then(res => setUsers(res.data))
      .catch(err => setError(err.response?.data?.message || 'Failed to load users'))
      .finally(() => setLoading(false))
  }, [])

  return (
    <Box>
      <Box sx={{ mb: 3 }}>
        <Typography variant="h5" fontWeight={700}>User Management</Typography>
        <Typography variant="body2" color="text.secondary">All registered platform users (Admin only)</Typography>
      </Box>
      {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}
      <Card>
        {loading ? (
          <CardContent sx={{ textAlign: 'center', py: 6 }}><CircularProgress /></CardContent>
        ) : (
          <TableContainer>
            <Table>
              <TableHead>
                <TableRow>
                  <TableCell><strong>Username</strong></TableCell>
                  <TableCell><strong>Email</strong></TableCell>
                  <TableCell><strong>Full Name</strong></TableCell>
                  <TableCell><strong>Roles</strong></TableCell>
                  <TableCell><strong>Status</strong></TableCell>
                  <TableCell><strong>Registered</strong></TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {users.map(user => (
                  <TableRow key={user.id} hover>
                    <TableCell><Typography fontWeight={600}>{user.username}</Typography></TableCell>
                    <TableCell>{user.email}</TableCell>
                    <TableCell>{user.fullName || '—'}</TableCell>
                    <TableCell>{user.roles?.map(r => <Chip key={r} label={r.replace('ROLE_', '')} size="small" sx={{ mr: 0.5 }} color={r.includes('ADMIN') ? 'error' : 'primary'} />)}</TableCell>
                    <TableCell><Chip label={user.active ? 'Active' : 'Inactive'} size="small" color={user.active ? 'success' : 'default'} /></TableCell>
                    <TableCell>{user.createdAt ? new Date(user.createdAt).toLocaleDateString() : '—'}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        )}
      </Card>
    </Box>
  )
}
