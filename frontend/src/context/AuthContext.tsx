import React, { createContext, useCallback, useContext, useEffect, useState } from 'react'
import { authAPI, userAPI } from '../services/api'
import type { User } from '../types'

interface AuthContextValue {
  user: User | null
  loading: boolean
  login: (usernameOrEmail: string, password: string) => Promise<User>
  register: (username: string, email: string, password: string, fullName?: string) => Promise<User>
  logout: () => Promise<void>
  refreshUser: () => Promise<void>
  isAdmin: () => boolean
  isDeveloper: () => boolean
  hasAnyRole: (roles: string[]) => boolean
}

const AuthContext = createContext<AuthContextValue | null>(null)

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<User | null>(null)
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    const token = localStorage.getItem('accessToken')
    const storedUser = localStorage.getItem('user')
    if (token && storedUser) {
      try {
        setUser(JSON.parse(storedUser) as User)
      } catch {
        localStorage.removeItem('user')
      }
      userAPI
        .getMe()
        .then((res) => {
          setUser(res.data)
          localStorage.setItem('user', JSON.stringify(res.data))
        })
        .catch(() => {
          // Interceptor handles refresh or logout if token is dead
        })
        .finally(() => setLoading(false))
    } else {
      setLoading(false)
    }
  }, [])

  const login = async (usernameOrEmail: string, password: string) => {
    const response = await authAPI.login({ usernameOrEmail, password })
    const { accessToken, refreshToken, user: userData } = response.data
    localStorage.setItem('accessToken', accessToken)
    localStorage.setItem('refreshToken', refreshToken)
    localStorage.setItem('user', JSON.stringify(userData))
    setUser(userData)
    return userData
  }

  const register = async (username: string, email: string, password: string, fullName?: string) => {
    const response = await authAPI.register({ username, email, password, fullName })
    const { accessToken, refreshToken, user: userData } = response.data
    localStorage.setItem('accessToken', accessToken)
    localStorage.setItem('refreshToken', refreshToken)
    localStorage.setItem('user', JSON.stringify(userData))
    setUser(userData)
    return userData
  }

  const logout = async () => {
    try {
      await authAPI.logout()
    } catch {
      // Always clear local session even if server revoke fails
    } finally {
      localStorage.removeItem('accessToken')
      localStorage.removeItem('refreshToken')
      localStorage.removeItem('user')
      setUser(null)
    }
  }

  const refreshUser = useCallback(async () => {
    const res = await userAPI.getMe()
    setUser(res.data)
    localStorage.setItem('user', JSON.stringify(res.data))
  }, [])

  const isAdmin = useCallback(() => Boolean(user?.roles?.includes('ROLE_ADMIN')), [user])
  const isDeveloper = useCallback(
    () => Boolean(user?.roles?.includes('ROLE_DEVELOPER') || user?.roles?.includes('ROLE_ADMIN')),
    [user]
  )
  const hasAnyRole = useCallback(
    (roles: string[]) => Boolean(user?.roles?.some((r) => roles.includes(r))),
    [user]
  )

  return (
    <AuthContext.Provider
      value={{ user, loading, login, register, logout, refreshUser, isAdmin, isDeveloper, hasAnyRole }}
    >
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider')
  return ctx
}
