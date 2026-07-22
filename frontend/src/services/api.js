import axios from 'axios'
import router from '../router'
import { clearSession, getToken } from './auth'

export const http = axios.create({
  baseURL: '/api',
  timeout: 10000
})

http.interceptors.request.use((config) => {
  const token = getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (response) => {
    const result = response.data
    if (result?.code === 200) {
      return result.data
    }
    const message = result?.message || '请求失败'
    if (result?.code === 401) {
      clearSession()
      router.replace('/login')
    }
    return Promise.reject(createApiError(message, result?.code, response.status))
  },
  (error) => {
    const message = error.response?.data?.message || error.message || '网络连接异常'
    const status = error.response?.status
    const code = error.response?.data?.code ?? status
    if (status === 401 || code === 401) {
      clearSession()
      router.replace('/login')
    }
    return Promise.reject(createApiError(message, code, status))
  }
)

function createApiError(message, code, status) {
  const error = new Error(message)
  error.code = code
  error.status = status
  return error
}

export const authApi = {
  login(payload) {
    return http.post('/auth/login', payload)
  },
  register(payload) {
    return http.post('/auth/register', payload)
  },
  me() {
    return http.get('/auth/me')
  }
}

export const roomApi = {
  page(params) {
    return http.get('/rooms', { params })
  },
  buildings() {
    return http.get('/rooms/buildings')
  },
  detail(id) {
    return http.get(`/rooms/${id}`)
  },
  availability(id, date) {
    return http.get(`/rooms/${id}/availability`, { params: { date } })
  }
}

export const bookingApi = {
  create(payload) {
    return http.post('/bookings', payload)
  },
  mine(params) {
    return http.get('/bookings/mine', { params })
  },
  cancel(id) {
    return http.delete(`/bookings/${id}`)
  },
  adminPage(params) {
    return http.get('/admin/bookings', { params })
  },
  adminDetail(id) {
    return http.get(`/admin/bookings/${id}`)
  },
  updateStatus(id, payload) {
    return http.put(`/admin/bookings/${id}/status`, payload)
  }
}

export const dashboardApi = {
  overview() {
    return http.get('/dashboard')
  },
  reports() {
    return http.get('/reports')
  },
  recentLogs(limit = 10) {
    return http.get('/logs/recent', { params: { limit } })
  }
}

export const userApi = {
  changePassword(payload) {
    return http.post('/users/password', payload)
  },
  page(params) {
    return http.get('/users', { params })
  },
  updatePassword(id, payload) {
    return http.put(`/users/${id}/password`, payload)
  },
  resetPassword(id) {
    return http.post(`/users/${id}/password/reset`)
  }
}
