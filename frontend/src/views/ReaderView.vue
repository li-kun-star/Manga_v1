<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { fetchComic, fetchEpisodes } from '../api/comic'
import { buildPageUrls, chapterLabel } from '../utils/comicAssets'
import { useSlidingIndicator } from '../composables/useSlidingIndicator'

const props = defineProps({
  comicId: { type: String, required: true },
  epNo: { type: String, required: true }
})

const route = useRoute()
const router = useRouter()

const MODE_KEY = 'manga:reader-mode'
const MODES = [
  { value: 'rtl', label: '右开翻页' },
  { value: 'ltr', label: '左开翻页' },
  { value: 'scroll', label: '连续滚动' }
]
const MODE_HINT = {
  rtl: '右开本：向右轻扫看下一页 · 点中间唤出工具栏',
  ltr: '左开本：向左轻扫看下一页 · 点中间唤出工具栏',
  scroll: '连续滚动：上下滑动阅读 · 点中间唤出工具栏'
}

function readMode() {
  const saved = localStorage.getItem(MODE_KEY)
  if (saved === 'scroll' || saved === 'ltr' || saved === 'rtl') return saved
  return 'rtl'
}

const comic = ref(null)
const episodes = ref([])
const loading = ref(true)
const error = ref('')
const mode = ref(readMode())
const modeSwitch = ref(null)
const currentPage = ref(1)
const chrome = ref(true)
const notice = ref('')
const drag = ref(0)
const dragging = ref(false)

const retries = reactive({})
const failed = reactive({})

const stageEl = ref(null)
const scrollEl = ref(null)

let observer = null
let chromeTimer = null
let noticeTimer = null
let gesture = null
let dragValue = 0
let chromeShownAt = 0
let previousBodyOverflow = ''

const epNumber = computed(() => Number(props.epNo))
const episode = computed(() => episodes.value.find((item) => item.epNo === epNumber.value) || null)
const pages = computed(() => (episode.value ? buildPageUrls(props.comicId, epNumber.value, episode.value.totalPage) : []))
const total = computed(() => pages.value.length)
const chapterIndex = computed(() => episodes.value.findIndex((item) => item.epNo === epNumber.value))
const prevEpisode = computed(() => (chapterIndex.value > 0 ? episodes.value[chapterIndex.value - 1] : null))
const nextEpisode = computed(() =>
  chapterIndex.value >= 0 && chapterIndex.value < episodes.value.length - 1 ? episodes.value[chapterIndex.value + 1] : null
)
const visiblePages = computed(() => pages.value.filter((page) => Math.abs(page.page - currentPage.value) <= 1))
const seekFill = computed(() => {
  if (total.value <= 1) return '0%'
  return `${((currentPage.value - 1) / (total.value - 1)) * 100}%`
})

useSlidingIndicator(modeSwitch, {
  tabSelector: 'button',
  activeSelector: 'button[aria-pressed="true"]'
})

function pad(value) {
  return String(value).padStart(2, '0')
}

function srcFor(src, page) {
  const token = retries[page]
  return token ? `${src}?retry=${token}` : src
}

function retryPage(page) {
  failed[page] = false
  retries[page] = (retries[page] || 0) + 1
}

function slideStyle(page) {
  const offset = mode.value === 'rtl' ? currentPage.value - page.page : page.page - currentPage.value
  return {
    transform: `translate3d(calc(${offset * 100}% + ${drag.value}px), 0, 0)`,
    transition: dragging.value ? 'none' : undefined
  }
}

function saveProgress() {
  if (!comic.value || !total.value) return
  const payload = { comicId: comic.value.id, epNo: epNumber.value, page: currentPage.value, title: comic.value.title, at: Date.now() }
  try {
    localStorage.setItem(`manga:progress:${comic.value.id}`, JSON.stringify(payload))
    localStorage.setItem('manga:last', JSON.stringify(payload))
  } catch {
    /* 存储不可用时静默失败 */
  }
}

function say(text) {
  notice.value = text
  clearTimeout(noticeTimer)
  noticeTimer = setTimeout(() => {
    notice.value = ''
  }, 2200)
}

function scheduleChromeHide() {
  clearTimeout(chromeTimer)
  if (!chrome.value) return
  chromeTimer = setTimeout(() => {
    chrome.value = false
  }, 5000)
}

function toggleChrome() {
  // 鼠标移动可能刚刚唤出工具栏，此时的中部点击应保持显示而不是立刻收起
  if (chrome.value && Date.now() - chromeShownAt < 320) {
    scheduleChromeHide()
    return
  }
  chrome.value = !chrome.value
  if (chrome.value) scheduleChromeHide()
  else clearTimeout(chromeTimer)
}

function scrollToPage(page, behavior = 'auto') {
  const target = scrollEl.value?.querySelector(`[data-page="${page}"]`)
  target?.scrollIntoView({ behavior, block: 'start' })
}

function goPage(page) {
  if (!total.value) return
  const target = Math.min(Math.max(1, Math.round(page)), total.value)
  currentPage.value = target
  if (mode.value === 'scroll') scrollToPage(target, 'smooth')
}

function go(delta) {
  if (!total.value) return
  const target = currentPage.value + delta
  if (target < 1) {
    if (prevEpisode.value) goChapter(-1)
    else say('已经是第一话')
    return
  }
  if (target > total.value) {
    if (nextEpisode.value) goChapter(1)
    else say('已经是最后一话')
    return
  }
  currentPage.value = target
}

function goChapter(direction) {
  const target = direction < 0 ? prevEpisode.value : nextEpisode.value
  if (!target) {
    say(direction < 0 ? '已经是第一话' : '已经是最后一话')
    return
  }
  if (direction < 0) {
    router.push({ path: `/read/${props.comicId}/${target.epNo}`, query: { last: '1' } })
  } else {
    router.push(`/read/${props.comicId}/${target.epNo}`)
  }
}

function changeChapter(epNo) {
  router.push(`/read/${props.comicId}/${epNo}`)
}

function changeMode(next) {
  if (next === mode.value) return
  mode.value = next
  localStorage.setItem(MODE_KEY, next)
  chrome.value = true
}

function handleTap(clientX) {
  const rect = stageEl.value?.getBoundingClientRect()
  if (!rect) return
  const ratio = (clientX - rect.left) / rect.width
  // 画面中部只负责唤出 / 隐藏工具栏，不翻页
  if (ratio > 0.32 && ratio < 0.68) {
    toggleChrome()
    return
  }
  const forward = mode.value === 'rtl' ? ratio < 0.32 : ratio > 0.68
  go(forward ? 1 : -1)
}

function stageWidth() {
  return stageEl.value?.clientWidth || window.innerWidth
}

function onPointerDown(event) {
  if (mode.value === 'scroll') return
  if (event.pointerType === 'mouse' && event.button !== 0) return
  try {
    event.currentTarget.setPointerCapture(event.pointerId)
  } catch {
    /* 合成指针可能无法捕获，忽略 */
  }
  gesture = { x: event.clientX, y: event.clientY, t: Date.now(), axis: null }
}

function onPointerMove(event) {
  if (!gesture || mode.value === 'scroll') return
  const dx = event.clientX - gesture.x
  const dy = event.clientY - gesture.y
  if (!gesture.axis && (Math.abs(dx) > 8 || Math.abs(dy) > 8)) {
    gesture.axis = Math.abs(dx) > Math.abs(dy) ? 'x' : 'y'
  }
  if (gesture.axis !== 'x') return
  const limit = stageWidth() * 0.62
  dragValue = Math.max(-limit, Math.min(limit, dx))
  dragging.value = true
  drag.value = dragValue
}

function onPointerUp(event) {
  if (!gesture) return
  const start = gesture
  gesture = null
  const dx = dragValue
  const elapsed = Date.now() - start.t
  dragValue = 0
  dragging.value = false
  drag.value = 0
  if (!total.value) return
  if (Math.abs(dx) < 10) {
    if (start.axis === null) handleTap(event.clientX)
    return
  }
  const threshold = stageWidth() * 0.16
  const forward = mode.value === 'rtl' ? dx > 0 : dx < 0
  if (Math.abs(dx) > threshold || (elapsed < 300 && Math.abs(dx) > 46)) {
    go(forward ? 1 : -1)
  }
}

function onPointerCancel() {
  gesture = null
  dragValue = 0
  dragging.value = false
  drag.value = 0
}

function onScrollClick(event) {
  const rect = event.currentTarget.getBoundingClientRect()
  const ratio = (event.clientX - rect.left) / rect.width
  if (ratio > 0.32 && ratio < 0.68) toggleChrome()
}

function observePages() {
  observer?.disconnect()
  observer = null
  if (mode.value !== 'scroll') return
  const root = scrollEl.value
  if (!root) return
  observer = new IntersectionObserver(
    (entries) => {
      let candidate = null
      entries.forEach((entry) => {
        if (!entry.isIntersecting) return
        const page = Number(entry.target.dataset.page)
        if (!Number.isFinite(page)) return
        if (!candidate || entry.intersectionRatio > candidate.ratio) candidate = { page, ratio: entry.intersectionRatio }
      })
      if (candidate) currentPage.value = candidate.page
    },
    { root, rootMargin: '-46% 0px -46% 0px', threshold: [0, 0.25, 0.6] }
  )
  root.querySelectorAll('[data-page]').forEach((el) => observer.observe(el))
}

function handleKey(event) {
  if (event.target instanceof HTMLInputElement || event.target instanceof HTMLSelectElement) return
  if (event.key === 'Escape') {
    router.push(`/comic/${props.comicId}`)
    return
  }
  if (!comic.value || mode.value === 'scroll') return
  if (event.key === 'ArrowLeft') {
    event.preventDefault()
    go(mode.value === 'rtl' ? 1 : -1)
  } else if (event.key === 'ArrowRight') {
    event.preventDefault()
    go(mode.value === 'rtl' ? -1 : 1)
  } else if (event.key === ' ') {
    event.preventDefault()
    go(1)
  }
}

function revealChrome(event) {
  if (event.pointerType !== 'mouse') return
  if (!chrome.value) {
    chrome.value = true
    scheduleChromeHide()
  }
}

async function load() {
  loading.value = true
  error.value = ''
  notice.value = ''
  chrome.value = true
  episodes.value = []
  gesture = null
  dragValue = 0
  dragging.value = false
  drag.value = 0
  Object.keys(retries).forEach((key) => delete retries[key])
  Object.keys(failed).forEach((key) => delete failed[key])

  try {
    comic.value = await fetchComic(props.comicId)
  } catch (err) {
    error.value = err.message
    loading.value = false
    return
  }

  try {
    episodes.value = await fetchEpisodes(props.comicId)
  } catch (err) {
    episodes.value = []
    if (err.status !== 404) error.value = err.message
    loading.value = false
    return
  }

  if (!episode.value) {
    error.value = `没有找到第 ${epNumber.value} 话，可能尚未上架。`
    loading.value = false
    return
  }

  let initial = 1
  if (route.query.last === '1') {
    initial = episode.value.totalPage
  } else {
    try {
      const saved = JSON.parse(localStorage.getItem(`manga:progress:${props.comicId}`) || 'null')
      if (saved && saved.epNo === epNumber.value) initial = saved.page
    } catch {
      /* ignore */
    }
  }
  currentPage.value = Math.min(Math.max(1, Number(initial) || 1), episode.value.totalPage)
  saveProgress()

  loading.value = false
  await nextTick()
  scheduleChromeHide()
  if (mode.value === 'scroll') {
    scrollToPage(currentPage.value)
    observePages()
  }
}

watch(
  () => [props.comicId, props.epNo],
  () => load()
)

watch(mode, async () => {
  await nextTick()
  observer?.disconnect()
  observer = null
  if (mode.value === 'scroll') {
    scrollToPage(currentPage.value)
    observePages()
  }
})

watch(chrome, (visible) => {
  if (visible) chromeShownAt = Date.now()
})

watch([chrome, currentPage, mode], () => {
  if (chrome.value) scheduleChromeHide()
})

watch(currentPage, saveProgress)

onMounted(() => {
  previousBodyOverflow = document.body.style.overflow
  document.body.style.overflow = 'hidden'
  load()
  window.addEventListener('keydown', handleKey)
  window.addEventListener('pointermove', revealChrome)
})

onBeforeUnmount(() => {
  observer?.disconnect()
  document.body.style.overflow = previousBodyOverflow
  clearTimeout(chromeTimer)
  clearTimeout(noticeTimer)
  window.removeEventListener('keydown', handleKey)
  window.removeEventListener('pointermove', revealChrome)
})
</script>

<template>
  <div
    class="reader"
    :class="{ 'is-ghost': !chrome }"
    @contextmenu.prevent
    @dragstart.prevent
    @gesturestart.prevent
  >
    <div v-if="loading" class="reader__state">
      <span class="reader__spinner"></span>
      <p>正在取回这一话…</p>
    </div>

    <div v-else-if="error" class="reader__state reader__state--error">
      <span class="reader__error-mark">!</span>
      <h2>这一话暂时打不开</h2>
      <p>{{ error }}</p>
      <div class="reader__state-actions">
        <button type="button" class="reader__chip" @click="load">重试</button>
        <RouterLink :to="`/comic/${comicId}`" class="reader__chip reader__chip--solid">返回目录</RouterLink>
      </div>
    </div>

    <template v-else>
      <div v-if="mode === 'scroll'" ref="scrollEl" class="scroll-stage" @click="onScrollClick">
        <div class="scroll-column">
          <figure v-for="page in pages" :key="page.page" class="scroll-page" :data-page="page.page">
            <img
              :src="srcFor(page.src, page.page)"
              :alt="`${comic?.title} ${chapterLabel(epNumber)} 第 ${page.page} 页`"
              :loading="page.page < 4 ? 'eager' : 'lazy'"
              draggable="false"
              @error="failed[page.page] = true"
            />
            <div v-if="failed[page.page]" class="page__broken" @pointerdown.stop @pointerup.stop>
              <p>第 {{ page.page }} 页加载失败</p>
              <button type="button" class="reader__chip reader__chip--solid" @click.stop="retryPage(page.page)">重新加载</button>
            </div>
          </figure>
        </div>
      </div>

      <div
        v-else
        ref="stageEl"
        class="paged-stage"
        @pointerdown="onPointerDown"
        @pointermove="onPointerMove"
        @pointerup="onPointerUp"
        @pointercancel="onPointerCancel"
      >
        <div v-for="page in visiblePages" :key="page.page" class="page-slide" :style="slideStyle(page)">
          <img
            :src="srcFor(page.src, page.page)"
            :alt="`${comic?.title} ${chapterLabel(epNumber)} 第 ${page.page} 页`"
            draggable="false"
            @error="failed[page.page] = true"
          />
          <div v-if="failed[page.page]" class="page__broken" @pointerdown.stop @pointerup.stop>
            <p>第 {{ page.page }} 页加载失败</p>
            <button type="button" class="reader__chip reader__chip--solid" @click.stop="retryPage(page.page)">重新加载</button>
          </div>
        </div>
      </div>

      <div v-if="total && currentPage === total" class="end-card">
        <p>本话结束</p>
        <RouterLink v-if="nextEpisode" :to="`/read/${comicId}/${nextEpisode.epNo}`">下一话 · {{ chapterLabel(nextEpisode.epNo) }}</RouterLink>
        <span v-else>已读完最后一话</span>
      </div>

      <header class="reader__top">
        <RouterLink :to="`/comic/${comicId}`" class="reader__back" aria-label="回到章节目录">
          <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2.4">
            <path d="M15 5l-7 7 7 7" stroke-linecap="round" stroke-linejoin="round" />
          </svg>
          <span>目录</span>
        </RouterLink>
        <div class="reader__title">
          <b>{{ chapterLabel(epNumber) }}</b>
          <span>{{ comic?.title }}</span>
        </div>
        <select
          class="reader__select"
          :value="epNumber"
          aria-label="选择章节"
          @change="changeChapter($event.target.value)"
        >
          <option v-for="ep in episodes" :key="ep.epNo" :value="ep.epNo">{{ chapterLabel(ep.epNo) }}（{{ ep.totalPage }} 页）</option>
        </select>
        <span class="reader__chapter-index">{{ chapterIndex + 1 }} / {{ episodes.length }}</span>
      </header>

      <footer class="reader__bottom">
        <div class="reader__progress">
          <input
            class="seek"
            type="range"
            min="1"
            :max="Math.max(total, 1)"
            :value="currentPage"
            :style="{ '--filled': seekFill }"
            aria-label="阅读进度"
            @input="goPage(Number($event.target.value))"
          />
          <div class="reader__meta">
            <span>{{ chapterLabel(epNumber) }} · {{ total }} 页</span>
            <span class="reader__count"><b>{{ pad(currentPage) }}</b> / {{ pad(total) }}</span>
          </div>
        </div>
        <div class="reader__controls">
          <button type="button" :disabled="!prevEpisode" @click="goChapter(-1)">上一话</button>
          <div ref="modeSwitch" class="mode-switch" role="group" aria-label="阅读模式">
            <button
              v-for="item in MODES"
              :key="item.value"
              type="button"
              :aria-pressed="mode === item.value"
              @click="changeMode(item.value)"
            >
              {{ item.label }}
            </button>
          </div>
          <button type="button" :disabled="!nextEpisode" @click="goChapter(1)">下一话</button>
        </div>
        <p class="reader__hint">{{ MODE_HINT[mode] }}</p>
      </footer>

      <Transition name="notice">
        <div v-if="notice" class="reader__notice">{{ notice }}</div>
      </Transition>
    </template>
  </div>
</template>

<style scoped>
.reader {
  position: fixed;
  inset: 0;
  z-index: 60;
  overflow: hidden;
  background: #0b0813;
  color: #f2eefc;
  -webkit-user-select: none;
  user-select: none;
  -webkit-touch-callout: none;
}

.reader img {
  pointer-events: none;
  -webkit-user-select: none;
  user-select: none;
  -webkit-user-drag: none;
}

.reader__state {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 24px;
  text-align: center;
}

.reader__state p {
  color: rgba(255, 255, 255, 0.5);
  font-size: 13px;
}

.reader__state h2 {
  font-family: var(--font-display);
  font-size: 22px;
  font-weight: 900;
}

.reader__spinner {
  width: 34px;
  height: 34px;
  border: 2px solid rgba(255, 255, 255, 0.12);
  border-top-color: var(--pink);
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.reader__error-mark {
  display: grid;
  place-items: center;
  width: 46px;
  height: 46px;
  border: 2px solid #f2eefc;
  border-radius: var(--radius-xs);
  background: var(--pink);
  color: #fff;
  font-family: var(--font-display);
  font-size: 22px;
  font-weight: 900;
}

.reader__state-actions {
  display: flex;
  gap: 10px;
  margin-top: 6px;
}

.reader__chip {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 34px;
  padding: 0 14px;
  border: 1px solid rgba(255, 255, 255, 0.28);
  border-radius: var(--radius-xs);
  background: transparent;
  color: #f2eefc;
  font-size: 12.5px;
  font-weight: 700;
  transition: background 0.15s ease, color 0.15s ease;
}

.reader__chip:hover {
  background: #f2eefc;
  color: var(--ink);
}

.reader__chip--solid {
  border-color: var(--pink);
  background: var(--pink);
  color: #fff;
}

.reader__chip--solid:hover {
  background: #ff2f75;
  color: #fff;
}

.reader__top {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  z-index: 12;
  display: flex;
  align-items: center;
  gap: 14px;
  padding: calc(11px + env(safe-area-inset-top)) clamp(14px, 3vw, 28px) 11px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.13);
  background: rgba(12, 8, 24, 0.9);
  backdrop-filter: blur(14px);
  transition: transform 0.25s ease, opacity 0.25s ease;
}

.reader__back {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 6px 11px;
  flex: none;
  border: 1px solid rgba(255, 255, 255, 0.26);
  border-radius: var(--radius-xs);
  color: #f2eefc;
  font-size: 12.5px;
  font-weight: 700;
  white-space: nowrap;
  transition: background 0.15s ease, color 0.15s ease;
}

.reader__back:hover {
  background: #f2eefc;
  color: var(--ink);
}

.reader__title {
  display: flex;
  align-items: baseline;
  gap: 10px;
  min-width: 0;
}

.reader__title b {
  font-family: var(--font-display);
  font-size: 15px;
  font-weight: 900;
  white-space: nowrap;
}

.reader__title span {
  overflow: hidden;
  color: rgba(255, 255, 255, 0.5);
  font-size: 11.5px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.reader__select {
  min-height: 30px;
  max-width: 190px;
  margin-left: auto;
  padding: 3px 26px 3px 10px;
  border: 1px solid rgba(255, 255, 255, 0.2);
  border-radius: var(--radius-xs);
  background: rgba(255, 255, 255, 0.06);
  color: #eae4ff;
  font-size: 12px;
  cursor: pointer;
}

.reader__select option {
  color: var(--ink);
}

.reader__chapter-index {
  flex: none;
  color: rgba(255, 255, 255, 0.48);
  font-size: 12px;
  letter-spacing: 0.06em;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.reader__bottom {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 12;
  padding: 12px clamp(14px, 3vw, 28px) calc(10px + env(safe-area-inset-bottom));
  border-top: 1px solid rgba(255, 255, 255, 0.13);
  background: rgba(12, 8, 24, 0.92);
  backdrop-filter: blur(14px);
  transition: transform 0.25s ease, opacity 0.25s ease;
}

.is-ghost .reader__top {
  opacity: 0;
  transform: translateY(-101%);
  pointer-events: none;
}

.is-ghost .reader__bottom {
  opacity: 0;
  transform: translateY(101%);
  pointer-events: none;
}

.reader__progress {
  max-width: 920px;
  margin: 0 auto;
}

.seek {
  display: block;
  width: 100%;
  height: 18px;
  padding: 0;
  background: transparent;
  appearance: none;
  cursor: pointer;
}

.seek::-webkit-slider-runnable-track {
  height: 2px;
  background: linear-gradient(to right, var(--pink) var(--filled), rgba(255, 255, 255, 0.26) var(--filled));
}

.seek::-webkit-slider-thumb {
  width: 12px;
  height: 12px;
  margin-top: -5px;
  border: 2px solid var(--pink);
  border-radius: 2px;
  background: #f2eefc;
  appearance: none;
}

.seek::-moz-range-track {
  height: 2px;
  background: rgba(255, 255, 255, 0.26);
}

.seek::-moz-range-progress {
  height: 2px;
  background: var(--pink);
}

.seek::-moz-range-thumb {
  width: 10px;
  height: 10px;
  border: 2px solid var(--pink);
  border-radius: 2px;
  background: #f2eefc;
}

.reader__meta {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
  color: rgba(255, 255, 255, 0.5);
  font-size: 11.5px;
}

.reader__count {
  color: #f2eefc;
  font-size: 13px;
  letter-spacing: 0.06em;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.reader__count b {
  font-family: var(--font-display);
  font-size: 20px;
  font-weight: 900;
}

.reader__controls {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: 10px;
  margin-top: 7px;
}

.reader__controls > button {
  padding: 6px 12px;
  border: 1px solid rgba(255, 255, 255, 0.26);
  border-radius: var(--radius-xs);
  background: transparent;
  color: #e9eae6;
  font-size: 12px;
  transition: background 0.15s ease, color 0.15s ease;
}

.reader__controls > button:hover:not(:disabled) {
  background: #f2eefc;
  color: var(--ink);
}

.reader__controls > button:disabled {
  opacity: 0.3;
  cursor: default;
}

.mode-switch {
  position: relative;
  display: flex;
  border: 1px solid rgba(255, 255, 255, 0.26);
  border-radius: var(--radius-xs);
  overflow: hidden;
  --tab-indicator-bg: var(--paper);
  --tab-indicator-border: 0;
  --tab-indicator-shadow: none;
  --tab-indicator-radius: 0;
}

.mode-switch button {
  padding: 6px 11px;
  border: 0;
  background: transparent;
  color: rgba(255, 255, 255, 0.62);
  font-size: 12px;
  transition: color 0.15s ease;
}

.mode-switch button + button {
  border-left: 1px solid rgba(255, 255, 255, 0.16);
}

.mode-switch button:hover {
  color: #f2eefc;
}

.mode-switch button[aria-pressed='true'] {
  background: var(--paper);
  color: var(--ink);
  font-weight: 700;
}

.mode-switch.has-sliding-tabs button[aria-pressed='true'] {
  background: transparent;
}

.reader__hint {
  margin-top: 7px;
  color: rgba(255, 255, 255, 0.38);
  font-size: 11px;
  letter-spacing: 0.03em;
  text-align: center;
}

.paged-stage {
  position: absolute;
  inset: 0;
  overflow: hidden;
  touch-action: none;
  cursor: grab;
}

.paged-stage:active {
  cursor: grabbing;
}

.page-slide {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: transform 0.26s cubic-bezier(0.22, 0.61, 0.36, 1);
  will-change: transform;
}

.page-slide img {
  width: auto;
  height: auto;
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
}

.scroll-stage {
  position: absolute;
  inset: 0;
  overflow-y: auto;
  overscroll-behavior: contain;
  padding: 0 max(0px, calc((100vw - 940px) / 2));
  background: #0b0813;
  touch-action: pan-y;
}

.scroll-stage::-webkit-scrollbar {
  width: 8px;
}

.scroll-stage::-webkit-scrollbar-track {
  background: transparent;
}

.scroll-stage::-webkit-scrollbar-thumb {
  border: 2px solid #0b0813;
  background: rgba(255, 255, 255, 0.22);
}

.scroll-column {
  padding: 18px 0 140px;
}

.scroll-page {
  position: relative;
  min-height: 140px;
  margin: 0 auto 8px;
  background: rgba(255, 255, 255, 0.03);
}

.scroll-page img {
  display: block;
  width: 100%;
  height: auto;
  margin: 0 auto;
}

.page__broken {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  padding: 16px;
  background: rgba(11, 8, 19, 0.72);
  color: rgba(255, 255, 255, 0.66);
  font-size: 13px;
}

.end-card {
  position: absolute;
  right: clamp(14px, 3vw, 28px);
  bottom: calc(170px + env(safe-area-inset-bottom));
  z-index: 11;
  max-width: 250px;
  padding: 12px 16px;
  border: 2px solid var(--ink);
  border-radius: var(--radius-xs);
  background: var(--paper-2);
  color: var(--ink);
  box-shadow: 5px 5px 0 var(--pink);
}

.end-card p {
  margin-bottom: 7px;
  color: var(--muted);
  font-size: 10.5px;
  letter-spacing: 0.14em;
}

.end-card a {
  display: block;
  padding-bottom: 2px;
  border-bottom: 2px solid var(--ink);
  font-family: var(--font-display);
  font-size: 14px;
  font-weight: 900;
  transition: color 0.15s ease, border-color 0.15s ease;
}

.end-card a:hover {
  border-color: var(--pink);
  color: var(--pink);
}

.end-card span {
  font-family: var(--font-display);
  font-size: 13px;
  font-weight: 700;
}

.reader__notice {
  position: absolute;
  left: 50%;
  bottom: calc(168px + env(safe-area-inset-bottom));
  z-index: 14;
  padding: 8px 16px;
  border: 2px solid var(--ink);
  border-radius: var(--radius-xs);
  background: var(--paper-2);
  color: var(--ink);
  font-size: 12.5px;
  font-weight: 700;
  white-space: nowrap;
  transform: translateX(-50%);
  box-shadow: 3px 3px 0 var(--pink);
}

.notice-enter-active,
.notice-leave-active {
  transition: opacity 0.2s ease, transform 0.2s ease;
}

.notice-enter-from,
.notice-leave-to {
  opacity: 0;
  transform: translate(-50%, 8px);
}

@media (max-width: 720px) {
  .reader__top {
    gap: 10px;
  }

  .reader__title span,
  .reader__select {
    display: none;
  }

  .reader__chapter-index {
    margin-left: auto;
  }

  .reader__controls {
    gap: 8px;
  }

  .reader__controls > button {
    padding: 5px 9px;
    font-size: 11px;
  }

  .mode-switch button {
    padding: 5px 8px;
    font-size: 11px;
  }

  .reader__hint {
    font-size: 10.5px;
  }

  .end-card {
    bottom: calc(180px + env(safe-area-inset-bottom));
    max-width: 200px;
  }
}
</style>
