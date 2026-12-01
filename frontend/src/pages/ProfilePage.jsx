import React from 'react'
import { Box, Typography, Card, CardContent, Avatar, Grid, Chip, Divider } from '@mui/material'
import { useAuth } from '../contexts/AuthContext'

export default function ProfilePage() {
  const { user } = useAuth()

  return (
    <Box>
      <Typography variant="h5" fontWeight={700} sx={{ mb: 3 }}>Profile</Typography>
      <Card sx={{ maxWidth: 600 }}>
        <CardContent sx={{ p: 4 }}>
          <Box sx={{ display: 'flex', alignItems: 'center', gap: 3, mb: 4 }}>
            <Avatar sx={{ width: 72, height: 72, bgcolor: 'primary.main', fontSize: 28, fontWeight: 700 }}>
              {user?.username?.[0]?.toUpperCase()}
            </Avatar>
            <Box>
              <Typography variant="h5" fontWeight={700}>{user?.username}</Typography>
              <Typography color="text.secondary">{user?.email}</Typography>
              <Box sx={{ mt: 1 }}>
                {user?.roles?.map(role => (
                  <Chip key={role} label={role.replace('ROLE_', '')} size="small" sx={{ mr: 0.5 }}
                    color={role.includes('ADMIN') ? 'error' : role.includes('DEVELOPER') ? 'primary' : 'default'} />
                ))}
              </Box>
            </Box>
          </Box>

          <Divider sx={{ mb: 3 }} />

          <Grid container spacing={2}>
            <Grid item xs={6}><Typography variant="caption" color="text.secondary">Full Name</Typography><Typography fontWeight={500}>{user?.fullName || '—'}</Typography></Grid>
            <Grid item xs={6}><Typography variant="caption" color="text.secondary">Account Status</Typography><Chip label={user?.active ? 'Active' : 'Inactive'} size="small" color={user?.active ? 'success' : 'default'} /></Grid>
            <Grid item xs={12}><Typography variant="caption" color="text.secondary">Member since</Typography><Typography fontWeight={500}>{user?.createdAt ? new Date(user.createdAt).toLocaleDateString('en-US', { year: 'numeric', month: 'long', day: 'numeric' }) : '—'}</Typography></Grid>
          </Grid>
        </CardContent>
      </Card>
    </Box>
  )
}
