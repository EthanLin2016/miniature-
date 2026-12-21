// 统一请求封装：对齐后端 R<T> 结构 { code, message, data }
const BASE = import.meta.env.VITE_API_BASE || '/api/v1'

export class ApiError extends Error {
  constructor(message, code, status) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.status = status
  }
}

function qs(params) {
  if (!params) return ''
  const u = new URLSearchParams()
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') u.append(k, String(v))
  })
  const s = u.toString()
  return s ? '?' + s : ''
}

/**
 * @param {string} path  相对 /api/v1 的路径，如 '/tasks'
 * @param {object} opt   { method, params, body, headers, raw }
 */
export async function request(path, opt = {}) {
  const { method = 'GET', params, body, headers = {}, raw = false } = opt
  const init = { method, headers: { ...headers } }
  if (body !== undefined) {
    if (body instanceof FormData || body instanceof Blob) {
      init.body = body
    } else {
      init.headers['Content-Type'] = 'application/json'
      init.body = JSON.stringify(body)
    }
  }
  let resp
  try {
    resp = await fetch(BASE + path + qs(params), init)
  } catch (e) {
    throw new ApiError('后端不可达，请确认 ems-backend 已启动', 'NETWORK_ERROR', 0)
  }
  if (raw) {
    if (!resp.ok) throw new ApiError('请求失败：HTTP ' + resp.status, 'HTTP_' + resp.status, resp.status)
    return resp
  }
  let json
  try {
    json = await resp.json()
  } catch (e) {
    throw new ApiError('响应不是合法 JSON：HTTP ' + resp.status, 'PARSE_ERROR', resp.status)
  }
  if (!resp.ok || (json.code !== undefined && json.code !== 0 && json.code !== 200)) {
    throw new ApiError(json.message || '请求失败：HTTP ' + resp.status, json.code ?? resp.status, resp.status)
  }
  return json.data
}

export const get = (path, params, opt = {}) => request(path, { ...opt, method: 'GET', params })
export const post = (path, body, opt = {}) => request(path, { ...opt, method: 'POST', body })
export const put = (path, body, opt = {}) => request(path, { ...opt, method: 'PUT', body })
