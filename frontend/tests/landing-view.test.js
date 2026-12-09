import { readFileSync } from 'node:fs'
import { test } from 'node:test'
import assert from 'node:assert/strict'

const landing = readFileSync(new URL('../src/views/LandingView.vue', import.meta.url), 'utf8')
const router = readFileSync(new URL('../src/router/index.js', import.meta.url), 'utf8')
const header = readFileSync(new URL('../src/components/SiteHeader.vue', import.meta.url), 'utf8')
const indexHtml = readFileSync(new URL('../index.html', import.meta.url), 'utf8')

test('根路径挂载沉浸式动效首页，主首页保留在 /home', () => {
  assert.match(router, /path:\s*'\/'[\s\S]*?name:\s*'landing'[\s\S]*?LandingView\.vue[\s\S]*?immersive:\s*true/)
  assert.match(router, /path:\s*'\/home'[\s\S]*?name:\s*'home'[\s\S]*?HomeView\.vue/)
  assert.match(header, /<RouterLink to="\/home" class="nav-link">首页<\/RouterLink>/)
})

test('动效首页拉取全站图片与手绘资源，并以瀑布流铺底', () => {
  assert.match(landing, /import\s*\{\s*fetchFreehands,\s*fetchImages\s*\}\s*from\s*'\.\.\/api\/media'/)
  assert.match(landing, /fetchImages\(/)
  assert.match(landing, /fetchFreehands\(/)
  assert.match(landing, /class="media-stream"/)
  assert.match(landing, /column-count:\s*5;/)
  assert.match(landing, /buildDiverseStream/)
  assert.match(landing, /shuffleArray/)
})

test('动效首页包含左下至右上光芒扫过、黑幕遮挡与鼠标手电筒', () => {
  assert.match(landing, /lighting-canvas--veil/)
  assert.match(landing, /lighting-canvas--glow/)
  assert.match(landing, /Math\.atan2\(-vh,\s*vw\)/)
  assert.match(landing, /globalCompositeOperation\s*=\s*'destination-out'/)
  assert.match(landing, /pointermove/)
})

test('动效首页包含 Q 版白色手写体 Hey 欢迎来到漫域 与进入主首页入口', () => {
  assert.match(indexHtml, /ZCOOL\+KuaiLe/)
  assert.match(landing, /ZCOOL KuaiLe/)
  assert.match(landing, /aria-label="Hey 欢迎来到漫域"/)
  assert.match(landing, /<RouterLink to="\/home" class="enter-btn"/)
  assert.match(landing, /prefers-reduced-motion:\s*reduce/)
  assert.match(landing, /strokeDasharray\s*=\s*`\$\{len\}\s+\$\{len \+ 12\}`/)
  assert.match(landing, /visibility\s*=\s*'hidden'/)
})
