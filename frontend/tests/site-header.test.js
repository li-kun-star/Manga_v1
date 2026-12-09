import { readFileSync } from 'node:fs'
import { test } from 'node:test'
import assert from 'node:assert/strict'

const source = readFileSync(new URL('../src/components/SiteHeader.vue', import.meta.url), 'utf8')

test('顶栏长胶囊包裹首页、漫画、图片、手绘四个导航按钮', () => {
  assert.match(source, /class="nav-capsule"/)
  assert.match(source, /label:\s*'首页'/)
  assert.match(source, /label:\s*'漫画'/)
  assert.match(source, /label:\s*'图片'/)
  assert.match(source, /label:\s*'手绘'/)
})

test('最右侧独立登录组件：未登录展示登录按钮，登录后展示头像并悬停滑出个人中心', () => {
  assert.match(source, /<RouterLink v-else to="\/login" class="login-standalone">[\s\S]*?<span>登录<\/span>/)
  assert.match(source, /class="avatar-dock"/)
  assert.match(source, /class="avatar-hover-rail"/)
  assert.match(source, /前往个人中心/)
  assert.match(source, /class="profile-slideout"/)
})
