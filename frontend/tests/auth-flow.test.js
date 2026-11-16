import { afterEach, test } from 'node:test'
import assert from 'node:assert/strict'
import { AxiosError } from 'axios'
import { createPinia, setActivePinia } from 'pinia'
import http, { setUnauthorizedHandler } from '../src/api/http.js'
import { fetchMe, login, logout } from '../src/api/user.js'
import { useAuthStore } from '../src/stores/auth.js'
import { createUnauthorizedHandler } from '../src/utils/authRedirect.js'

const originalAdapter = http.defaults.adapter

afterEach(() => {
  http.defaults.adapter = originalAdapter
  setUnauthorizedHandler(null)
})

function unauthorized(config) {
  const response = {
    data: { code: 401, message: '用户未登录', data: null },
    status: 401,
    statusText: 'Unauthorized',
    headers: {},
    config
  }
  return new AxiosError('Request failed', 'ERR_BAD_REQUEST', config, null, response)
}

test('401 响应触发统一处理并保留原始业务错误', async () => {
  let calls = 0
  setUnauthorizedHandler(() => {
    calls += 1
  })
  http.defaults.adapter = async (config) => {
    throw unauthorized(config)
  }

  await assert.rejects(http.get('/comic/Episode'), (error) => {
    assert.equal(error.code, 401)
    assert.equal(error.message, '用户未登录')
    return true
  })
  assert.equal(calls, 1)
})

test('标记 skipAuthRedirect 的请求不触发统一跳转', async () => {
  let calls = 0
  setUnauthorizedHandler(() => {
    calls += 1
  })
  http.defaults.adapter = async (config) => {
    throw unauthorized(config)
  }

  await assert.rejects(http.get('/user/me', { skipAuthRedirect: true }))
  assert.equal(calls, 0)
})

test('统一处理清除登录态、提示请先登录并携带回跳地址', async () => {
  const auth = {
    user: { id: 1 },
    clear() {
      this.user = null
    }
  }
  const router = {
    currentRoute: { value: { name: 'reader', fullPath: '/read/1/2' } },
    async replace(target) {
      this.target = target
    }
  }
  const notices = []
  const handler = createUnauthorizedHandler({ auth, router, notify: (...args) => notices.push(args) })

  await handler()

  assert.equal(auth.user, null)
  assert.deepEqual(notices, [['请先登录', 'error']])
  assert.deepEqual(router.target, { name: 'login', query: { redirect: '/read/1/2' } })
})

test('并发 401 只提示和跳转一次', async () => {
  let release
  const router = {
    currentRoute: { value: { name: 'images', fullPath: '/images' } },
    replace() {
      return new Promise((resolve) => {
        release = resolve
      })
    }
  }
  const notices = []
  const handler = createUnauthorizedHandler({
    auth: { clear() {} },
    router,
    notify: (...args) => notices.push(args)
  })

  const first = handler()
  const second = handler()
  release()
  await Promise.all([first, second])

  assert.equal(notices.length, 1)
})

test('已经位于登录页时不重复提示或跳转', async () => {
  let replaced = false
  const notices = []
  const handler = createUnauthorizedHandler({
    auth: { clear() {} },
    router: {
      currentRoute: { value: { name: 'login', fullPath: '/login' } },
      async replace() {
        replaced = true
      }
    },
    notify: (...args) => notices.push(args)
  })

  await handler()

  assert.equal(replaced, false)
  assert.equal(notices.length, 0)
})

test('登录态检查只把 401 当作匿名，403 保留真实错误', async () => {
  setActivePinia(createPinia())
  const auth = useAuthStore()
  http.defaults.adapter = async (config) => {
    const error = unauthorized(config)
    error.response.status = 403
    error.response.data = { code: 403, message: '账号已被禁用', data: null }
    throw error
  }

  await assert.rejects(auth.ensure(), /账号已被禁用/)
  assert.equal(auth.user, null)
  assert.equal(auth.ready, true)
})

test('登录、退出和登录态检查都不会触发全局 401 跳转', async () => {
  let calls = 0
  setUnauthorizedHandler(() => {
    calls += 1
  })
  http.defaults.adapter = async (config) => {
    throw unauthorized(config)
  }

  await assert.rejects(login({ username: 'test', password: 'test' }))
  await assert.rejects(logout())
  await assert.rejects(fetchMe())
  assert.equal(calls, 0)
})

test('HTTP 200 包装的业务 401 同样触发统一处理', async () => {
  let calls = 0
  setUnauthorizedHandler(() => {
    calls += 1
  })
  http.defaults.adapter = async (config) => ({
    data: { code: 401, message: '登录状态已失效', data: null },
    status: 200,
    statusText: 'OK',
    headers: {},
    config
  })

  await assert.rejects(http.get('/image/list'), /登录状态已失效/)
  assert.equal(calls, 1)
})
