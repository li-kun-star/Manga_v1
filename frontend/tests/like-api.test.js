import { afterEach, test } from 'node:test'
import assert from 'node:assert/strict'
import http from '../src/api/http.js'
import { toggleLike } from '../src/api/like.js'

const originalAdapter = http.defaults.adapter

afterEach(() => {
  http.defaults.adapter = originalAdapter
})

test('点赞接口提交目标类型与目标 ID', async () => {
  const calls = []
  const result = { liked: true, likeCount: 3 }
  http.defaults.adapter = async (config) => {
    calls.push(config)
    return {
      data: { code: 200, message: 'ok', data: result },
      status: 200,
      statusText: 'OK',
      headers: {},
      config
    }
  }

  const data = await toggleLike('image', 8)

  assert.equal(calls[0].url, '/like/toggle')
  assert.equal(calls[0].method, 'post')
  assert.deepEqual(JSON.parse(calls[0].data), { targetType: 'image', targetId: 8 })
  assert.deepEqual(data, result)
})
