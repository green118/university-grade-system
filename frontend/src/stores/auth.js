import { reactive } from 'vue'

const STORAGE_KEY = 'campus-grade-auth'

function readStored() {
  try {
    const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) || 'null')
    if (saved && saved.token && saved.user && saved.user.role) {
      return { token: saved.token, user: saved.user }
    }
  } catch (error) {
    // 忽略损坏的本地缓存
  }
  return { token: null, user: null }
}

export const authState = reactive(readStored())

export function setAuth(payload) {
  authState.token = payload.token
  authState.user = payload.user
  localStorage.setItem(STORAGE_KEY, JSON.stringify({ token: payload.token, user: payload.user }))
}

export function clearAuth() {
  authState.token = null
  authState.user = null
  localStorage.removeItem(STORAGE_KEY)
}

export function isAuthenticated() {
  return Boolean(authState.token && authState.user && authState.user.role)
}

export function homeForRole(role) {
  if (role === 'ADMIN') return '/admin/dashboard'
  if (role === 'TEACHER') return '/teacher/dashboard'
  if (role === 'STUDENT') return '/student/dashboard'
  return '/login'
}
