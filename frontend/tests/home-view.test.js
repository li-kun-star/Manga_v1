import { readFileSync } from 'node:fs'
import { test } from 'node:test'
import assert from 'node:assert/strict'

const source = readFileSync(new URL('../src/views/HomeView.vue', import.meta.url), 'utf8')
const mediaCard = readFileSync(new URL('../src/components/MediaCard.vue', import.meta.url), 'utf8')

test('首页只保留书架、图片资源和手绘三个内容区块', () => {
  assert.match(source, /<h2 class="section-title">书架<\/h2>/)
  assert.match(source, /title:\s*'图片资源'/)
  assert.match(source, /title:\s*'手绘'/)
  assert.doesNotMatch(source, /RankingList|hero-grid|最近更新|latestUpdates/)
})

test('首页媒体卡片只展示图片，信息留在大图查看', () => {
  assert.doesNotMatch(mediaCard, /media-card__body|media-card__chip|NO\./)
  assert.match(mediaCard, /:src="item\.url"/)
  assert.match(mediaCard, /aria-label/)
  assert.match(source, /class="media-stream"/)
})

test('首页加载全站媒体列表并在点击详情时校验登录', () => {
  assert.match(source, /loadMedia\('image'\)/)
  assert.match(source, /loadMedia\('freehand'\)/)
  assert.match(source, /if \(!auth\.isLoggedIn\)[\s\S]*?toast\('请先登录', 'error'\)[\s\S]*?name:\s*'login'/)
  assert.match(source, /fetchDetail:\s*fetchImage/)
  assert.match(source, /fetchDetail:\s*fetchFreehand/)
})

test('首页预览与资源库详情一致：上传者卡片 + 移动端同排点赞', () => {
  assert.match(source, /<div v-if="preview\.item\.uploader" class="uploader">/)
  assert.match(source, /preview__body--no-uploader/)
  assert.match(source, /@media \(max-width: 700px\)/)
  assert.match(source, /\.preview__like \{\s*order: 4;[\s\S]*?margin-left: auto;/)
  assert.match(source, /\.preview__body--no-uploader \.preview__like \{\s*margin-left: 0;/)
  assert.doesNotMatch(source, /@media \(max-width: 760px\)/)
})
