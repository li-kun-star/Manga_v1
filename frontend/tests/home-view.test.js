import { readFileSync } from 'node:fs'
import { test } from 'node:test'
import assert from 'node:assert/strict'

const home = readFileSync(new URL('../src/views/HomeView.vue', import.meta.url), 'utf8')
const library = readFileSync(new URL('../src/views/LibraryView.vue', import.meta.url), 'utf8')

test('首页展示当前项目活动排名、领奖台与参赛作品，并支持编号检索与投票', () => {
  assert.match(home, /fetchCurrentActivity/)
  assert.match(home, /fetchActivitySubmissions/)
  assert.match(home, /voteActivityWork/)
  assert.match(home, /领奖台 · 当前前三/)
  assert.match(home, /实时人气榜/)
  assert.match(home, /class="works-grid"/)
  assert.match(home, /if \(!auth\.isLoggedIn\)[\s\S]*?toast\('请先登录', 'error'\)[\s\S]*?name:\s*'login'/)
})

test('漫画页使用 3D 立体书籍展台与平滑滑动切换', () => {
  assert.match(library, /fetchComics/)
  assert.match(library, /class="book3d-viewport"/)
  assert.match(library, /transform-style:\s*preserve-3d/)
  assert.match(library, /book3d-spine/)
  assert.match(library, /book3d-pages-right/)
  assert.match(library, /class="spine-shelf"/)
})
