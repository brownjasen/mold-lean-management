import axios from 'axios'
import {
  authMock,
  moldMock,
  processMock,
  blueprintMock,
  materialMock,
  trialMock,
  resetMockData as resetDemoData
} from '../mock'

export const TOKEN_KEY = 'mold_lean_token'
export const USER_KEY = 'mold_lean_user'

export const isMockMode = import.meta.env.VITE_USE_MOCK === 'true'

const baseURL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api'

const request = axios.create({
  baseURL,
  timeout: 10000
})

request.interceptors.request.use(
  config => {
    const token = localStorage.getItem(TOKEN_KEY)
    if (token) {
      config.headers = config.headers || {}
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  error => Promise.reject(error)
)

request.interceptors.response.use(
  response => {
    const res = response.data
    if (res && res.code === 200) {
      return res.data
    }
    return Promise.reject(new Error(res?.message || '请求失败'))
  },
  error => {
    const status = error?.response?.status
    if (status === 401) {
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
      const base = (import.meta.env.BASE_URL || '/').replace(/\/$/, '')
      if (!window.location.pathname.endsWith('/login')) {
        window.location.href = `${base}/login`
      }
    }
    const msg = error?.response?.data?.message || error?.message || '网络请求失败'
    console.error('请求错误:', msg)
    return Promise.reject(new Error(msg))
  }
)

function adminMock(mock) {
  const user = authMock.me(localStorage.getItem(TOKEN_KEY))
  if (user.role !== 'ADMIN') throw new Error('权限不足')
  return mock
}

export function resetMockData() {
  const reset = adminMock(resetDemoData)
  return reset()
}

// ==================== 认证 API ====================
export const authApi = {
  async login(data) {
    if (isMockMode) return authMock.login(data)
    return request.post('/auth/login', data)
  },
  async register(data) {
    if (isMockMode) return authMock.register(data)
    return request.post('/auth/register', data)
  },
  async me() {
    if (isMockMode) return authMock.me(localStorage.getItem(TOKEN_KEY))
    return request.get('/auth/me')
  }
}

// ==================== 模具 API ====================
export const moldApi = {
  async getList() {
    if (isMockMode) return moldMock.getList()
    return request.get('/molds')
  },
  async getById(id) {
    if (isMockMode) return moldMock.getById(id)
    return request.get(`/molds/${id}`)
  },
  async getStatistics() {
    if (isMockMode) return moldMock.getStatistics()
    return request.get('/molds/statistics')
  },
  async create(data) {
    if (isMockMode) return adminMock(moldMock).create(data)
    return request.post('/molds', data)
  },
  async update(id, data) {
    if (isMockMode) return adminMock(moldMock).update(id, data)
    return request.put(`/molds/${id}`, data)
  },
  async delete(id) {
    if (isMockMode) return adminMock(moldMock).delete(id)
    return request.delete(`/molds/${id}`)
  },
  async start(id) {
    if (isMockMode) return adminMock(moldMock).start(id)
    return request.post(`/molds/${id}/start`)
  },
  async complete(id) {
    if (isMockMode) return adminMock(moldMock).complete(id)
    return request.post(`/molds/${id}/complete`)
  },
  async updateProgress(id, progress) {
    if (isMockMode) return adminMock(moldMock).updateProgress(id, progress)
    return request.put(`/molds/${id}/progress`, null, { params: { progress } })
  }
}

// ==================== 工序 API ====================
export const processApi = {
  async applySchedule(changes, startAt, moldId) {
    if (isMockMode) return adminMock(processMock).applySchedule(changes, startAt, moldId)
    return request.put('/processes/schedule', { changes })
  },
  async getSchedule() {
    if (isMockMode) return processMock.getSchedule()
    return request.get('/processes/schedule')
  },
  async getByMoldId(moldId) {
    if (isMockMode) return processMock.getByMoldId(moldId)
    return request.get(`/processes/mold/${moldId}`)
  },
  async getByMoldIdAndModule(moldId, moduleType) {
    if (isMockMode) return processMock.getByMoldIdAndModule(moldId, moduleType)
    return request.get(`/processes/mold/${moldId}/module/${moduleType}`)
  },
  async getById(id) {
    if (isMockMode) return processMock.getById(id)
    return request.get(`/processes/${id}`)
  },
  async create(data) {
    if (isMockMode) return adminMock(processMock).create(data)
    return request.post('/processes', data)
  },
  async update(id, data) {
    if (isMockMode) return adminMock(processMock).update(id, data)
    return request.put(`/processes/${id}`, data)
  },
  async delete(id) {
    if (isMockMode) return adminMock(processMock).delete(id)
    return request.delete(`/processes/${id}`)
  },
  async start(id) {
    if (isMockMode) return processMock.start(id)
    return request.post(`/processes/${id}/start`)
  },
  async pause(id, reason) {
    if (isMockMode) return processMock.pause(id, reason)
    return request.post(`/processes/${id}/pause`, { reason })
  },
  async resume(id) {
    if (isMockMode) return processMock.resume(id)
    return request.post(`/processes/${id}/resume`)
  },
  async complete(id) {
    if (isMockMode) return processMock.complete(id)
    return request.post(`/processes/${id}/complete`)
  }
}

// ==================== 图纸 API ====================
export const blueprintApi = {
  async getByMoldId(moldId) {
    if (isMockMode) return blueprintMock.getByMoldId(moldId)
    return request.get(`/blueprints/mold/${moldId}`)
  },
  async getById(id) {
    if (isMockMode) return blueprintMock.getById(id)
    return request.get(`/blueprints/${id}`)
  },
  async create(data) {
    if (isMockMode) return adminMock(blueprintMock).create(data)
    return request.post('/blueprints', data)
  },
  async update(id, data) {
    if (isMockMode) return adminMock(blueprintMock).update(id, data)
    return request.put(`/blueprints/${id}`, data)
  },
  async delete(id) {
    if (isMockMode) return adminMock(blueprintMock).delete(id)
    return request.delete(`/blueprints/${id}`)
  }
}

// ==================== 物料 API ====================
export const materialApi = {
  async getList() {
    if (isMockMode) return materialMock.getList()
    return request.get('/materials')
  },
  async getById(id) {
    if (isMockMode) return materialMock.getById(id)
    return request.get(`/materials/${id}`)
  },
  async getStatistics() {
    if (isMockMode) return materialMock.getStatistics()
    return request.get('/materials/statistics')
  },
  async search(keyword) {
    if (isMockMode) return materialMock.search(keyword)
    return request.get('/materials/search', { params: { keyword } })
  },
  async create(data) {
    if (isMockMode) return adminMock(materialMock).create(data)
    return request.post('/materials', data)
  },
  async update(id, data) {
    if (isMockMode) return adminMock(materialMock).update(id, data)
    return request.put(`/materials/${id}`, data)
  },
  async delete(id) {
    if (isMockMode) return adminMock(materialMock).delete(id)
    return request.delete(`/materials/${id}`)
  },
  async inStock(id, data) {
    if (isMockMode) return materialMock.inStock(id, data)
    return request.post(`/materials/${id}/in`, data)
  },
  async outStock(id, data) {
    if (isMockMode) return materialMock.outStock(id, data)
    return request.post(`/materials/${id}/out`, data)
  },
  async getTransactions(id) {
    if (isMockMode) return materialMock.getTransactions(id)
    return request.get(`/materials/${id}/transactions`)
  },
  async getRecentTransactions() {
    if (isMockMode) return materialMock.getRecentTransactions()
    return request.get('/materials/transactions')
  },
  async getMoldCost(moldId) {
    if (isMockMode) return materialMock.getMoldCost(moldId)
    return request.get(`/materials/mold/${moldId}/cost`)
  }
}

// ==================== 试模与修模闭环 API ====================
export const trialApi = {
  async getByMoldId(moldId) {
    if (isMockMode) return trialMock.getByMoldId(moldId)
    return request.get(`/trials/mold/${moldId}`)
  },
  async create(data) {
    if (isMockMode) {
      const user = authMock.me(localStorage.getItem(TOKEN_KEY))
      return trialMock.create(user.role === 'ADMIN' ? data : { ...data, issueStatus: null })
    }
    return request.post('/trials', data)
  },
  async update(id, data) {
    if (isMockMode) return adminMock(trialMock).update(id, data)
    return request.put(`/trials/${id}`, data)
  },
  async updateStatus(id, issueStatus) {
    if (isMockMode) return adminMock(trialMock).updateStatus(id, issueStatus)
    return request.patch(`/trials/${id}/status`, { issueStatus })
  },
  async delete(id) {
    if (isMockMode) return adminMock(trialMock).delete(id)
    return request.delete(`/trials/${id}`)
  }
}

export default request
