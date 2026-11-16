import { test } from 'node:test'
import assert from 'node:assert/strict'
import { createRequestGate } from '../src/utils/requestGate.js'

test('请求门只允许最后一次请求写入状态', () => {
  const gate = createRequestGate()
  const isFirstCurrent = gate.begin()
  const isSecondCurrent = gate.begin()

  assert.equal(isFirstCurrent(), false)
  assert.equal(isSecondCurrent(), true)
})

test('关闭或切换页面后，未完成的请求立即失效', () => {
  const gate = createRequestGate()
  const isCurrent = gate.begin()

  gate.invalidate()

  assert.equal(isCurrent(), false)
})
