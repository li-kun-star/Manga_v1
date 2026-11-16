import { readFileSync } from 'node:fs'
import { test } from 'node:test'
import assert from 'node:assert/strict'

const source = readFileSync(new URL('../src/components/SiteHeader.vue', import.meta.url), 'utf8')

test('移动端保留登录按钮，只压缩按钮内边距', () => {
  const mobile = source.match(/@media \(max-width: 520px\) \{[\s\S]*?\n\}/)?.[0]
  assert.ok(mobile)
  assert.doesNotMatch(mobile, /\.auth-actions[^{]*\{[^}]*display:\s*none/)
  assert.match(mobile, /\.auth-actions \.btn--sm \{\s*padding: 0 10px;/)
  assert.match(source, /<RouterLink to="\/login" class="btn btn--ghost btn--sm">登录<\/RouterLink>/)
  assert.match(source, /<RouterLink to="\/register" class="btn btn--primary btn--sm">注册<\/RouterLink>/)
})
