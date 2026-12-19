import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { TOKEN_KEY, USER_KEY, authApi } from '../api'

function loadStoredUser() {
  try {
    const raw = localStorage.getItem(USER_KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem(TOKEN_KEY) || '')
  const user = ref(loadStoredUser())

  const isAuthenticated = computed(() => Boolean(token.value))
  const isAdmin = computed(() => user.value?.role === 'ADMIN')
  const displayName = computed(() => user.value?.fullName || user.value?.username || '用户')

  function setSession(newToken, newUser) {
    token.value = newToken
    user.value = newUser
    localStorage.setItem(TOKEN_KEY, newToken)
    localStorage.setItem(USER_KEY, JSON.stringify(newUser))
  }

  async function login(credentials) {
    const res = await authApi.login(credentials)
    setSession(res.token, res.user)
    return res
  }

  async function register(payload) {
    const res = await authApi.register(payload)
    setSession(res.token, res.user)
    return res
  }

  async function fetchMe() {
    if (!token.value) return null
    const info = await authApi.me()
    user.value = info
    localStorage.setItem(USER_KEY, JSON.stringify(info))
    return info
  }

  function logout() {
    token.value = ''
    user.value = null
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  }

  return {
    token,
    user,
    isAuthenticated,
    isAdmin,
    displayName,
    login,
    register,
    fetchMe,
    logout
  }
})
