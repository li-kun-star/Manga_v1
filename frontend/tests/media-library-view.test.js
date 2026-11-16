import { readFile } from 'node:fs/promises'
import test from 'node:test'
import assert from 'node:assert/strict'

const [view, router] = await Promise.all([
  readFile(new URL('../src/views/MediaLibraryView.vue', import.meta.url), 'utf8'),
  readFile(new URL('../src/router/index.js', import.meta.url), 'utf8')
])

test('图片库和手绘图以全站资源展示而非个人资源管理', () => {
  assert.match(view, /title: '图片库'/)
  assert.match(view, /title: '手绘图'/)
  assert.match(view, /浏览全站图片/)
  assert.match(view, /浏览全站手绘图/)
  assert.doesNotMatch(view, /我的图片库|我的手绘图|还没有上传图片|还没有上传手绘图/)
})

test('已有类别通过标签展示并可筛选全站资源', () => {
  assert.match(view, /fetchImageCategories/)
  assert.match(view, /fetchFreehandCategories/)
  assert.match(view, /v-for="category in categories"/)
  assert.match(view, /selectCategory\(''\)/)
  assert.doesNotMatch(view, /categoryInput|category-search/)
})

test('图片详情只展示资源信息，不提供编辑和删除', () => {
  assert.doesNotMatch(view, /saveCategory|removeItem|detailCategory|updateImage|deleteImage|updateFreehand|deleteFreehand/)
  assert.match(view, /class="detail-category"/)
  assert.match(view, /上传者/)
})

test('支持一次选择多张图片并限制单次数量', () => {
  assert.match(view, /const MAX_UPLOAD_COUNT = 9/)
  assert.match(view, /ref="uploadInput"[^>]*multiple/)
  assert.match(view, /function handleFiles\(event\)/)
  assert.match(view, /validateImageFile\(file\)/)
  assert.match(view, /URL\.revokeObjectURL\(item\.preview\)/)
})

test('多张图片按顺序上传，失败项保留并可重试', () => {
  const submit = view.match(/async function submitUpload[\s\S]*?(?=\n(?:async )?function |\n<\/script>)/)?.[0]
  assert.ok(submit)
  assert.match(submit, /for \(const item of pending\)/)
  assert.match(submit, /await current\.add\(item\.file, category\)/)
  assert.match(submit, /failed\.push\(item\)/)
  assert.match(submit, /uploadItems\.value = failed/)
  assert.match(submit, /成功 \$\{success\} 张，失败 \$\{failed\.length\} 张/)
})

test('待上传列表支持逐张移除并释放预览地址', () => {
  const remove = view.match(/function removeUploadItem[\s\S]*?(?=\n(?:async )?function |\n<\/script>)/)?.[0]
  assert.ok(remove)
  assert.match(remove, /URL\.revokeObjectURL\(item\.preview\)/)
  assert.match(remove, /uploadItems\.value\.splice\(index, 1\)/)
})

test('游客点击具体资源时先提示登录并保留回跳地址', () => {
  const openDetail = view.match(/async function openDetail[\s\S]*?(?=\nfunction closeDetail)/)?.[0]
  assert.ok(openDetail)
  assert.match(openDetail, /if \(!auth\.isLoggedIn\)/)
  assert.match(openDetail, /toast\('请先登录', 'error'\)/)
  assert.match(openDetail, /router\.push\(\{ name: 'login', query: \{ redirect: route\.fullPath \} \}\)/)
  assert.ok(openDetail.indexOf('if (!auth.isLoggedIn)') < openDetail.indexOf('current.fetchDetail'))
})

test('详情支持点赞并实时展示点赞数', () => {
  assert.match(view, /import \{ toggleLike \} from '\.\.\/api\/like'/)
  assert.match(view, /toggleLike\(props\.type, item\.id\)/)
  assert.match(view, /:aria-pressed="detailItem\.liked"/)
  assert.match(view, /detailItem\.likeCount \|\| 0/)
})

test('移动端点赞按钮与上传者同一行，无上传者时回到左侧', () => {
  assert.match(view, /detail-info--no-uploader/)
  assert.match(view, /@media \(max-width: 700px\)/)
  assert.match(view, /\.detail-like \{\s*order: 3;[\s\S]*?margin-left: auto;/)
  assert.match(view, /\.detail-info--no-uploader \.detail-like \{\s*margin-left: 0;/)
  assert.match(view, /\.uploader strong \{[\s\S]*?text-overflow: ellipsis;/)
})

test('支持按最新和最热排序并重置页码', () => {
  assert.match(view, /const SORT_OPTIONS = \[/)
  assert.match(view, /value: 'latest', label: '最新'/)
  assert.match(view, /value: 'likes', label: '最热'/)
  assert.match(view, /sort: sort\.value/)
  const selectSort = view.match(/function selectSort[\s\S]*?\n}/)?.[0]
  assert.ok(selectSort)
  assert.match(selectSort, /pageNum\.value = 1/)
  assert.match(selectSort, /load\(\)/)
  assert.match(view, /aria-haspopup="listbox"/)
  assert.match(view, /role="option"/)
})

test('排序仅保留本地状态，不写入 URL', () => {
  assert.doesNotMatch(view, /query\.sort|route\.query\.sort|router\.(push|replace)\([^)]*sort/)
})

test('列表卡片只展示图片，类别和编号留到大图查看', () => {
  const card = view.split('v-else-if="items.length"')[1]?.split('</button>')[0]
  assert.ok(card)
  assert.doesNotMatch(card, /media-card__body|NO\.|media-card__chip|<strong|<small/)
  assert.match(card, /:src="item\.url"/)
  assert.doesNotMatch(view, /media-card__body/)
})

test('图片网格使用瀑布流列布局并在手机端保持两列', () => {
  assert.match(view, /column-count:\s*4/)
  assert.match(view, /break-inside:\s*avoid/)
  assert.match(view, /column-count:\s*2/)
})

test('列表路由允许匿名访问且上传入口保留登录守卫', () => {
  const imagesRoute = router.match(/path: '\/images'[\s\S]*?(?=\n  \},)/)?.[0]
  const freehandRoute = router.match(/path: '\/freehand'[\s\S]*?(?=\n  \},)/)?.[0]
  assert.ok(imagesRoute)
  assert.ok(freehandRoute)
  assert.doesNotMatch(imagesRoute, /requiresAuth/)
  assert.doesNotMatch(freehandRoute, /requiresAuth/)
  assert.match(imagesRoute, /title: '图片库 · 漫域'/)
  assert.match(freehandRoute, /title: '手绘图 · 漫域'/)
  assert.match(view, /if \(!auth\.isLoggedIn\)/)
})
