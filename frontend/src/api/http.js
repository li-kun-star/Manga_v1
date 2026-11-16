import axios from 'axios'

let unauthorizedHandler = null

export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler
}

function handleUnauthorized(code, config) {
  if (Number(code) === 401 && !config?.skipAuthRedirect) unauthorizedHandler?.()
}

const http = axios.create({
  baseURL: '/api',
  timeout: 20000,
  withCredentials: true
})

export class ApiError extends Error {
  constructor(message, code, status) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.status = status
  }
}

http.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 200) return body.data
      handleUnauthorized(body.code, response.config)
      throw new ApiError(body.message || '请求失败', body.code, response.status)
    }
    return body
  },
  (error) => {
    if (error instanceof ApiError) throw error

    const status = error.response?.status
    const body = error.response?.data
    if (body && body.message) {
      handleUnauthorized(body.code ?? status, error.config)
      throw new ApiError(body.message, body.code ?? status, status)
    }
    handleUnauthorized(status, error.config)
    if (error.code === 'ECONNABORTED') {
      throw new ApiError('请求超时，请稍后重试', 408, status)
    }
    if (!error.response) {
      throw new ApiError('无法连接后端服务，请确认服务已启动', 0, 0)
    }
    throw new ApiError(`请求失败（${status}）`, status, status)
  }
)

export default http
