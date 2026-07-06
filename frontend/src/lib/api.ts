import axios from 'axios'

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || '',
})

let refreshPromise: Promise<string> | null = null

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('accessToken')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

api.interceptors.response.use(
  (res) => res,
  async (error) => {
    const original = error.config
    const refreshToken = localStorage.getItem('refreshToken')
    // On 401, try one refresh-token rotation then replay the request
    if (error.response?.status === 401 && refreshToken && !original._retried) {
      original._retried = true
      try {
        refreshPromise ??= api
          .post('/api/auth/refresh', { refreshToken })
          .then((r) => {
            localStorage.setItem('accessToken', r.data.accessToken)
            localStorage.setItem('refreshToken', r.data.refreshToken)
            return r.data.accessToken as string
          })
          .finally(() => {
            refreshPromise = null
          })
        const token = await refreshPromise
        original.headers.Authorization = `Bearer ${token}`
        return api(original)
      } catch {
        localStorage.removeItem('accessToken')
        localStorage.removeItem('refreshToken')
        localStorage.removeItem('user')
        window.location.href = '/login'
      }
    }
    return Promise.reject(error)
  },
)

export function errorMessage(err: unknown): string {
  if (axios.isAxiosError(err)) {
    const data = err.response?.data as { message?: string; fieldErrors?: Record<string, string> } | undefined
    if (data?.fieldErrors) return Object.values(data.fieldErrors).join(', ')
    if (data?.message) return data.message
  }
  return 'Something went wrong. Please try again.'
}
