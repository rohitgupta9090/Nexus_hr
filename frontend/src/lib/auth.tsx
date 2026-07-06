import { createContext, useContext, useState, type ReactNode } from 'react'
import { api } from './api'

export interface User {
  id: number
  employeeCode: string
  fullName: string
  email: string
  role: 'ADMIN' | 'HR' | 'MANAGER' | 'EMPLOYEE'
  designation?: string
  department?: string
}

interface AuthContextValue {
  user: User | null
  login: (email: string, password: string) => Promise<void>
  logout: () => void
}

const AuthContext = createContext<AuthContextValue | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(() => {
    const raw = localStorage.getItem('user')
    return raw ? (JSON.parse(raw) as User) : null
  })

  async function login(email: string, password: string) {
    const { data } = await api.post('/api/auth/login', { email, password })
    localStorage.setItem('accessToken', data.accessToken)
    localStorage.setItem('refreshToken', data.refreshToken)
    localStorage.setItem('user', JSON.stringify(data.user))
    setUser(data.user)
  }

  function logout() {
    api.post('/api/auth/logout').catch(() => {})
    localStorage.removeItem('accessToken')
    localStorage.removeItem('refreshToken')
    localStorage.removeItem('user')
    setUser(null)
  }

  return <AuthContext.Provider value={{ user, login, logout }}>{children}</AuthContext.Provider>
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used within AuthProvider')
  return ctx
}

export const isManagerial = (role?: string) => role === 'ADMIN' || role === 'HR' || role === 'MANAGER'
export const isHr = (role?: string) => role === 'ADMIN' || role === 'HR'
