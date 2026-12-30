import { authState, clearAuth } from '../stores/auth'

const API_BASE = (import.meta.env.VITE_API_BASE || '/api').replace(/\/$/, '')

function buildQuery(params) {
  if (!params) return ''
  const search = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      search.append(key, value)
    }
  })
  const text = search.toString()
  return text ? `?${text}` : ''
}

async function request(path, options = {}) {
  const { method = 'GET', body, params, skipAuthRedirect = false } = options
  const headers = { Accept: 'application/json' }
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  if (authState.token && path !== '/auth/login') headers.Authorization = `Bearer ${authState.token}`

  let response
  try {
    response = await fetch(`${API_BASE}${path}${buildQuery(params)}`, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    })
  } catch (error) {
    throw new Error('无法连接服务器，请检查网络或稍后重试')
  }

  if (response.status === 204) return null

  const text = await response.text()
  let data = null
  if (text) {
    try {
      data = JSON.parse(text)
    } catch (error) {
      data = text
    }
  }

  if (!response.ok) {
    if (response.status === 401 && !skipAuthRedirect) {
      clearAuth()
      if (!window.location.pathname.startsWith('/login')) {
        window.location.assign('/login?expired=1')
      }
    }
    const message = data && typeof data === 'object' && data.message
      ? data.message
      : `请求失败（${response.status}）`
    throw new Error(message)
  }
  return data
}

export const http = {
  get(path, params, options = {}) {
    return request(path, { ...options, params })
  },
  post(path, body, options = {}) {
    return request(path, { ...options, method: 'POST', body })
  },
  put(path, body, options = {}) {
    return request(path, { ...options, method: 'PUT', body })
  },
  delete(path) {
    return request(path, { method: 'DELETE' })
  },
}
