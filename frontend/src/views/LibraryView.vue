<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { fetchComics } from '../api/comic'
import { useSlidingIndicator } from '../composables/useSlidingIndicator'
import { markComicTransition, transitionState } from '../utils/viewTransition'

const route = useRoute()
const router = useRouter()

const SORT_OPTIONS = [
  { value: 'default', label: '默认' },
  { value: 'chapters-desc', label: '话数最多' },
  { value: 'title', label: '按名称' }
]

const EDITION_THEMES = [
  { spineBg: '#3e3a2d', spineInk: '#f4d38a', aura: 'rgba(216, 191, 140, 0.20)' },
  { spineBg: '#6d2d30', spineInk: '#f5e6d8', aura: 'rgba(196, 86, 82, 0.18)' },
  { spineBg: '#273046', spineInk: '#a8c8f8', aura: 'rgba(127, 179, 255, 0.17)' },
  { spineBg: '#2b4752', spineInk: '#e8d8b4', aura: 'rgba(104, 178, 196, 0.17)' },
  { spineBg: '#6c4932', spineInk: '#fce2b6', aura: 'rgba(245, 160, 74, 0.18)' },
  { spineBg: '#5e3f4e', spineInk: '#fce0ea', aura: 'rgba(255, 143, 163, 0.16)' },
  { spineBg: '#363b36', spineInk: '#d7e3d5', aura: 'rgba(76, 195, 138, 0.15)' }
]

const comics = ref([])
const loading = ref(true)
const error = ref('')
const keyword = ref(String(route.query.q || ''))
const sortBy = ref('default')
const sortGroupRef = ref(null)
const pageNum = ref(1)

useSlidingIndicator(sortGroupRef, {
  tabSelector: '.seg-btn',
  activeSelector: '.seg-btn.is-active'
})
const pageSize = 20
const total = ref(0)
const activeIndex = ref(0)
const broken = reactive({})

// 拖拽与 3D 指针倾斜交互状态
const viewportRef = ref(null)
const isDragging = ref(false)
const dragOffsetPx = ref(0)
const tiltMap = reactive({})
let pointerStartX = 0
let wasDragging = false

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / pageSize)))

const safeIndex = computed(() => {
  const len = comics.value.length
  if (!len) return 0
  return ((activeIndex.value % len) + len) % len
})

const activeComic = computed(() => comics.value[safeIndex.value] || null)

const activeTheme = computed(() => {
  const comic = activeComic.value
  if (!comic) return EDITION_THEMES[0]
  return themeFor(comic, safeIndex.value)
})

const titleSlots = computed(() => {
  const list = comics.value
  const len = list.length
  if (!len) return []
  if (len === 1) return [{ comic: list[0], index: 0, isActive: true }]
  if (len === 2) {
    return list.map((comic, index) => ({ comic, index, isActive: index === safeIndex.value }))
  }
  return [-1, 0, 1].map((offset) => {
    const idx = (safeIndex.value + offset + len) % len
    return { comic: list[idx], index: idx, isActive: offset === 0 }
  })
})

function themeFor(comic, index) {
  const seed = Number(comic?.id) || index
  return EDITION_THEMES[Math.abs(seed) % EDITION_THEMES.length]
}

function volTag(index) {
  return `VOL.${String(index + 1).padStart(2, '0')}`
}

function relativeDistance(index) {
  const len = comics.value.length
  if (len <= 1) return 0
  let rel = index - safeIndex.value
  if (len >= 3) {
    if (rel > len / 2) rel -= len
    if (rel < -len / 2) rel += len
  }
  return rel + dragOffsetPx.value / 250
}

function bookSlotStyle(index) {
  const comic = comics.value[index]
  const isFlattening = comic && transitionState.flatteningComicId === String(comic.id)
  const d = relativeDistance(index)
  const absD = Math.abs(d)
  const tx = d * 256
  const tz = -absD * 140
  const rotY = isFlattening ? 0 : (absD < 0.15 ? 24 : (d < 0 ? 40 : -34))
  const rotX = isFlattening ? 0 : (absD < 0.15 ? 4 : 2)
  const scale = isFlattening ? 1 : Math.max(0.7, 1.04 - absD * 0.13)
  const dim = absD < 0.2 ? 0 : Math.min(0.62, 0.18 + absD * 0.2)
  const zIndex = Math.round(30 - absD * 6)
  const theme = themeFor(comic, index)

  return {
    '--book-spine-bg': theme.spineBg,
    '--book-spine-ink': theme.spineInk,
    '--book-dim': dim.toFixed(2),
    zIndex,
    visibility: absD > 2.6 ? 'hidden' : 'visible',
    pointerEvents: absD > 2.4 ? 'none' : 'auto',
    transform: `translate3d(${tx.toFixed(1)}px, ${(absD * 12).toFixed(1)}px, ${tz.toFixed(1)}px) rotateY(${rotY.toFixed(1)}deg) rotateX(${rotX}deg) scale(${scale.toFixed(3)})`
  }
}

function spineStyle(index) {
  const dist = Math.abs(index - safeIndex.value)
  const height = Math.max(76, 134 - dist * 15)
  const theme = themeFor(comics.value[index], index)
  return {
    '--sp-bg': theme.spineBg,
    '--sp-ink': theme.spineInk,
    height: `${height}px`
  }
}

function selectBook(index) {
  const len = comics.value.length
  if (!len) return
  activeIndex.value = ((index % len) + len) % len
}

function stepBook(delta) {
  selectBook(safeIndex.value + delta)
}

function openComicDetail(comic) {
  if (!comic) return
  markComicTransition(comic.id)
  router.push(`/comic/${comic.id}`)
}

function onBookClick(index) {
  if (wasDragging) return
  if (index === safeIndex.value) {
    openComicDetail(comics.value[index])
  } else {
    selectBook(index)
  }
}

function onBookMove(index, event) {
  if (index !== safeIndex.value || isDragging.value) return
  const rect = event.currentTarget.getBoundingClientRect()
  const nx = (event.clientX - rect.left) / rect.width - 0.5
  const ny = (event.clientY - rect.top) / rect.height - 0.5
  tiltMap[index] = `rotateY(${(nx * 34).toFixed(1)}deg) rotateX(${(-ny * 14).toFixed(1)}deg) translateY(-6px)`
}

function onBookLeave(index) {
  tiltMap[index] = ''
}

function onPointerDown(event) {
  if (comics.value.length <= 1 || event.target.closest('button')) return
  isDragging.value = true
  wasDragging = false
  pointerStartX = event.clientX
  dragOffsetPx.value = 0
  viewportRef.value?.setPointerCapture?.(event.pointerId)
}

function onPointerMove(event) {
  if (!isDragging.value) return
  const dx = event.clientX - pointerStartX
  if (Math.abs(dx) > 6) wasDragging = true
  dragOffsetPx.value = dx
}

function onPointerUp() {
  if (!isDragging.value) return
  isDragging.value = false
  if (dragOffsetPx.value < -55) stepBook(1)
  else if (dragOffsetPx.value > 55) stepBook(-1)
  dragOffsetPx.value = 0
  setTimeout(() => {
    wasDragging = false
  }, 60)
}

function handleKeydown(event) {
  if (event.target?.tagName === 'INPUT' || event.target?.tagName === 'TEXTAREA') return
  if (comics.value.length <= 1) return
  if (event.key === 'ArrowLeft') stepBook(-1)
  else if (event.key === 'ArrowRight') stepBook(1)
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const data = await fetchComics({
      keyword: keyword.value.trim() || undefined,
      sortBy: sortBy.value,
      pageNum: pageNum.value,
      pageSize
    })
    comics.value = data.list || []
    total.value = data.total || 0
    activeIndex.value = comics.value.length >= 3 ? Math.min(1, comics.value.length - 1) : 0
    if (transitionState.activeComicId) {
      const matched = comics.value.findIndex((item) => String(item.id) === transitionState.activeComicId)
      if (matched >= 0) activeIndex.value = matched
    }
  } catch (err) {
    comics.value = []
    total.value = 0
    if (err.status !== 404) error.value = err.message
  } finally {
    loading.value = false
  }
}

async function submitSearch() {
  const q = keyword.value.trim()
  keyword.value = q
  router.replace({ name: 'library', query: q ? { q } : {} })
  pageNum.value = 1
  await load()
}

function resetSearch() {
  keyword.value = ''
  submitSearch()
}

async function changePage(delta) {
  const next = pageNum.value + delta
  if (next < 1 || next > totalPages.value) return
  pageNum.value = next
  await load()
}

watch(
  () => route.query.q,
  async (value) => {
    const q = String(value || '')
    if (q === keyword.value) return
    keyword.value = q
    pageNum.value = 1
    await load()
  }
)

watch(sortBy, async () => {
  pageNum.value = 1
  await load()
})

onMounted(() => {
  load()
  window.addEventListener('keydown', handleKeydown)
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleKeydown)
})
</script>

<template>
  <div class="manga-page container" :aria-busy="loading">
    <!-- 3D 精装漫画展台 -->
    <section class="manga-stage-wrap" :style="{ '--manga-aura': activeTheme.aura }">
      <div class="manga-topstrip">
        <span class="manga-index-tag">
          [ 站内漫画书架 ·
          <template v-if="comics.length">
            {{ String(safeIndex + 1).padStart(2, '0') }} / {{ String(comics.length).padStart(2, '0') }} VOLUMES
          </template>
          <template v-else>
            {{ loading ? 'LOADING' : `${total} VOLUMES` }}
          </template>
          · 3D 交互展台 ]
        </span>

        <div class="manga-controls">
          <form class="search-well manga-search" @submit.prevent="submitSearch">
            <input v-model="keyword" type="search" placeholder="检索漫画名..." aria-label="按漫画名搜索" />
            <button v-if="keyword" type="button" class="search-clear" aria-label="清空搜索" @click="resetSearch">×</button>
          </form>

          <div ref="sortGroupRef" class="seg-group" role="group" aria-label="漫画排序">
            <button
              v-for="option in SORT_OPTIONS"
              :key="option.value"
              type="button"
              class="seg-btn"
              :class="{ 'is-active': sortBy === option.value }"
              @click="sortBy = option.value"
            >
              {{ option.label }}
            </button>
          </div>
        </div>
      </div>

      <!-- 加载骨架 -->
      <div v-if="loading" class="manga-loading">
        <div class="skeleton" style="width: 220px; height: 308px; border-radius: 10px"></div>
      </div>

      <!-- 加载失败 -->
      <div v-else-if="error" class="state" style="margin: 24px 0">
        <span class="state__mark">!</span>
        <h3>漫画库加载失败</h3>
        <p>{{ error }}</p>
        <button type="button" class="btn btn--ghost btn--sm" @click="load">重新加载</button>
      </div>

      <!-- 空态 -->
      <div v-else-if="!comics.length" class="state" style="margin: 24px 0">
        <span class="state__mark">✦</span>
        <h3>{{ keyword.trim() ? '没有匹配的漫画' : '漫画库还没有作品' }}</h3>
        <p v-if="keyword.trim()">换一个关键词试试，或者清空搜索查看全部作品。</p>
        <p v-else>管理员上架漫画后，立体 3D 单行本会自动出现在这里。</p>
        <button v-if="keyword.trim()" type="button" class="btn btn--ghost btn--sm" @click="resetSearch">查看全部</button>
        <RouterLink v-else to="/admin" class="btn btn--primary btn--sm">去管理台</RouterLink>
      </div>

      <!-- 3D 漫画展台主体 -->
      <template v-else>
        <!-- Stripe Press 衬线书名轮播轨道 -->
        <div class="manga-title-track" role="tablist" aria-label="漫画切换">
          <button
            v-for="slot in titleSlots"
            :key="`${slot.comic.id}-${slot.index}`"
            type="button"
            class="manga-title-btn"
            :class="{ 'is-active': slot.isActive }"
            :style="slot.isActive && transitionState.activeComicId === String(slot.comic.id) ? { viewTransitionName: 'comic-title-shared' } : undefined"
            :aria-selected="slot.isActive"
            @click="selectBook(slot.index)"
          >
            {{ slot.comic.title }}<sup>({{ slot.comic.totalChapters || 0 }}话)</sup>
          </button>
        </div>

        <!-- 真 CSS 3D 精装漫画舞台 -->
        <div
          ref="viewportRef"
          class="book3d-viewport"
          :class="{ 'is-dragging': isDragging }"
          aria-label="3D 漫画书籍展台，支持左右拖拽或点击切换"
          @pointerdown="onPointerDown"
          @pointermove="onPointerMove"
          @pointerup="onPointerUp"
          @pointercancel="onPointerUp"
        >
          <div class="book3d-floor" aria-hidden="true"></div>

          <button
            v-if="comics.length > 1"
            type="button"
            class="book3d-nav-arrow book3d-nav-arrow--prev"
            aria-label="上一本漫画"
            @click="stepBook(-1)"
          >
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
              <path d="m15 18-6-6 6-6" />
            </svg>
          </button>

          <div class="book3d-track">
            <div
              v-for="(comic, index) in comics"
              :key="comic.id"
              class="book3d-slot"
              :class="{ 'is-no-transition': isDragging }"
              :style="bookSlotStyle(index)"
              @click="onBookClick(index)"
              @mousemove="onBookMove(index, $event)"
              @mouseleave="onBookLeave(index)"
            >
              <div class="book3d-rig" :style="tiltMap[index] ? { transform: tiltMap[index] } : undefined">
                <!-- 封面 -->
                <div
                  class="book3d-face book3d-front"
                  :style="index === safeIndex && transitionState.activeComicId === String(comic.id) ? { viewTransitionName: 'comic-cover-shared' } : undefined"
                >
                  <img
                    v-if="comic.cover && !broken[comic.id]"
                    :src="comic.cover"
                    :alt="comic.title"
                    draggable="false"
                    @error="broken[comic.id] = true"
                  />
                  <div v-else class="book3d-cover-fallback">
                    <span class="book3d-cover-fallback__vol">{{ volTag(index) }}</span>
                    <strong>{{ comic.title }}</strong>
                    <small>{{ comic.totalChapters || 0 }} 话</small>
                  </div>
                  <div class="book3d-sheen"></div>
                  <div class="book3d-dim"></div>
                </div>

                <!-- 封底 -->
                <div class="book3d-face book3d-back"></div>

                <!-- 左侧 3D 书脊 -->
                <div class="book3d-face book3d-spine">
                  <span class="book3d-spine__vol">{{ volTag(index) }}</span>
                  <span class="book3d-spine__title">{{ comic.title }}</span>
                  <span class="book3d-spine__mark">漫</span>
                </div>

                <!-- 右/顶/底 纸张切口厚度 -->
                <div class="book3d-face book3d-pages-right"></div>
                <div class="book3d-face book3d-pages-top"></div>
                <div class="book3d-face book3d-pages-bottom"></div>
                <div class="book3d-shadow"></div>
              </div>
            </div>
          </div>

          <button
            v-if="comics.length > 1"
            type="button"
            class="book3d-nav-arrow book3d-nav-arrow--next"
            aria-label="下一本漫画"
            @click="stepBook(1)"
          >
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
              <path d="m9 18 6-6-6-6" />
            </svg>
          </button>
        </div>

        <!-- 联动阶梯书脊金字塔 (Stripe Press Signature) -->
        <div v-if="comics.length > 1" class="spine-pyramid-bar">
          <div class="spine-shelf" aria-label="阶梯书脊索引">
            <button
              v-for="(comic, index) in comics.slice(0, 11)"
              :key="`sp-${comic.id}`"
              type="button"
              class="mini-spine"
              :class="{ 'is-active': index === safeIndex }"
              :style="spineStyle(index)"
              :title="comic.title"
              @click="selectBook(index)"
            >
              <span class="mini-spine__v">{{ String(index + 1).padStart(2, '0') }}</span>
              <span class="mini-spine__t">{{ comic.title }}</span>
            </button>
          </div>
        </div>

        <!-- 底部编目操作条 -->
        <div v-if="activeComic" class="manga-footbar">
          <div class="manga-footbar__info">
            <span class="manga-footbar__current">
              [▸] {{ activeComic.title }} · {{ volTag(safeIndex) }} · {{ activeComic.totalChapters || 0 }} 话
            </span>
            <span v-if="activeComic.description" class="manga-footbar__desc">{{ activeComic.description }}</span>
          </div>
          <div class="manga-footbar__acts">
            <RouterLink :to="`/comic/${activeComic.id}`" class="gold-pill" @click="markComicTransition(activeComic.id)">进入目录与阅读 [+]</RouterLink>
          </div>
        </div>
      </template>
    </section>

    <!-- 全部书目编目索引表 -->
    <section v-if="!loading && !error && comics.length" class="neu-panel manga-index-card">
      <div class="index-head">
        <h2>全部书目索引</h2>
        <span>点击书目平滑滑动 3D 展台 · 再次点击居中书本进入目录 · 支持键盘 ← / →</span>
      </div>

      <div class="catalog-list">
        <button
          v-for="(comic, index) in comics"
          :key="`cat-${comic.id}`"
          type="button"
          class="catalog-row"
          :class="{ 'is-active': index === safeIndex }"
          @click="selectBook(index)"
        >
          <span class="catalog-row__l">
            <span>[▸] {{ String(index + 1).padStart(2, '0') }}</span>
            <strong>{{ comic.title }}</strong>
          </span>
          <span class="catalog-row__r tabular">{{ comic.totalChapters || 0 }} 话</span>
        </button>
      </div>

      <nav v-if="totalPages > 1" class="pager" aria-label="漫画分页">
        <button type="button" class="btn btn--ghost btn--sm" :disabled="pageNum <= 1" @click="changePage(-1)">上一页</button>
        <span class="tabular">{{ pageNum }} / {{ totalPages }}</span>
        <button type="button" class="btn btn--ghost btn--sm" :disabled="pageNum >= totalPages" @click="changePage(1)">下一页</button>
      </nav>
    </section>
  </div>
</template>

<style scoped>
.manga-page {
  padding-bottom: 16px;
}

.manga-stage-wrap {
  position: relative;
  border-radius: 26px;
  padding: 22px 28px 24px;
  background:
    radial-gradient(ellipse 64% 58% at 50% 42%, var(--manga-aura, rgba(216, 191, 140, 0.16)), transparent 74%),
    #201f20;
  border: 1px solid rgba(255, 255, 255, 0.09);
  box-shadow: var(--shadow-raised);
  overflow: hidden;
  transition: background 520ms ease-out;
}

.manga-topstrip {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding-bottom: 14px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.12);
  flex-wrap: wrap;
}

.manga-index-tag {
  font-family: var(--font-mono);
  font-size: 11.5px;
  letter-spacing: 0.04em;
  text-transform: uppercase;
  color: var(--gold-bright);
}

.manga-controls {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.search-well {
  display: flex;
  align-items: center;
  gap: 6px;
  height: 36px;
  padding: 0 13px;
  border-radius: 999px;
  background: var(--well);
  border: 1px solid rgba(255, 255, 255, 0.06);
  box-shadow: var(--shadow-inset);
}

.manga-search {
  width: 210px;
}

.search-well input {
  flex: 1;
  min-width: 0;
  background: transparent;
  border: 0;
  outline: none;
  color: var(--ink);
  font-size: 13px;
}

.search-well input::placeholder {
  color: rgba(255, 255, 255, 0.36);
}

.search-clear {
  border: 0;
  background: transparent;
  color: var(--muted);
  font-size: 15px;
  padding: 0 2px;
}

.seg-group {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 2px;
  padding: 4px;
  border-radius: 999px;
  background: var(--surface-card);
  border: 1px solid rgba(255, 255, 255, 0.08);
  box-shadow: var(--shadow-orb);
  --tab-indicator-bg: rgba(255, 255, 255, 0.14);
  --tab-indicator-border: 1px solid rgba(255, 255, 255, 0.1);
  --tab-indicator-shadow: inset 1px 1px 3px rgba(0, 0, 0, 0.45);
  --tab-indicator-radius: 999px;
}

.seg-btn {
  position: relative;
  z-index: 1;
  border: 0;
  background: transparent;
  color: var(--ink-2);
  font-size: 12.5px;
  font-weight: 500;
  padding: 6px 13px;
  border-radius: 999px;
  white-space: nowrap;
  transition: color 160ms ease, background-color 160ms ease;
}

.seg-btn:hover {
  color: var(--ink);
}

.seg-btn.is-active {
  background: rgba(255, 255, 255, 0.14);
  color: var(--ink);
  box-shadow: inset 1px 1px 3px rgba(0, 0, 0, 0.45);
}

.seg-group.has-sliding-tabs .seg-btn.is-active {
  background: transparent;
  box-shadow: none;
}

.manga-loading {
  height: 416px;
  display: grid;
  place-items: center;
}

/* 衬线书名轨道 */
.manga-title-track {
  display: flex;
  align-items: baseline;
  justify-content: center;
  gap: 42px;
  padding: 20px 10px 6px;
  overflow: hidden;
  white-space: nowrap;
  user-select: none;
}

.manga-title-btn {
  all: unset;
  cursor: pointer;
  font-family: var(--font-serif);
  font-size: 36px;
  line-height: 1.18;
  letter-spacing: -0.02em;
  color: rgba(255, 255, 255, 0.34);
  font-style: italic;
  transition: color 360ms ease, transform 360ms var(--ease-book);
}

.manga-title-btn:hover {
  color: rgba(255, 255, 255, 0.74);
}

.manga-title-btn.is-active {
  color: var(--ink);
  font-style: normal;
  font-weight: 600;
  transform: scale(1.04);
}

.manga-title-btn sup {
  font-family: var(--font-mono);
  font-style: normal;
  font-size: 10.5px;
  color: var(--gold);
  margin-left: 5px;
  vertical-align: super;
}

/* 3D 精装书籍展台 */
.book3d-viewport {
  position: relative;
  height: 416px;
  display: flex;
  align-items: center;
  justify-content: center;
  perspective: 1400px;
  perspective-origin: 50% 48%;
  overflow: hidden;
  cursor: grab;
  user-select: none;
  touch-action: pan-y;
}

.book3d-viewport.is-dragging {
  cursor: grabbing;
}

.book3d-track {
  position: relative;
  width: 100%;
  height: 100%;
  transform-style: preserve-3d;
}

.book3d-floor {
  position: absolute;
  left: 50%;
  bottom: 22px;
  width: 74%;
  height: 46px;
  transform: translateX(-50%);
  background: radial-gradient(ellipse at center, rgba(0, 0, 0, 0.72) 0%, rgba(0, 0, 0, 0.28) 48%, transparent 76%);
  filter: blur(8px);
  pointer-events: none;
}

.book3d-nav-arrow {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  z-index: 60;
  width: 44px;
  height: 44px;
  border-radius: 50%;
  border: 1px solid rgba(255, 255, 255, 0.14);
  background: rgba(40, 40, 41, 0.9);
  backdrop-filter: blur(12px);
  color: var(--ink);
  display: grid;
  place-items: center;
  box-shadow: var(--shadow-raised);
  transition: transform 180ms ease, border-color 180ms ease, color 180ms ease;
}

.book3d-nav-arrow:hover {
  border-color: var(--gold);
  color: var(--gold-bright);
  transform: translateY(-50%) scale(1.06);
}

.book3d-nav-arrow--prev { left: 10px; }
.book3d-nav-arrow--next { right: 10px; }

.book3d-slot {
  position: absolute;
  left: 50%;
  top: 50%;
  width: 220px;
  height: 308px;
  margin-left: -110px;
  margin-top: -158px;
  transform-style: preserve-3d;
  transition: transform 560ms var(--ease-book);
  cursor: pointer;
}

.book3d-slot.is-no-transition {
  transition: none !important;
}

.book3d-rig {
  position: relative;
  width: 100%;
  height: 100%;
  transform-style: preserve-3d;
  transition: transform 300ms var(--motion-ease-morph);
}

.book3d-face {
  position: absolute;
  backface-visibility: hidden;
}

.book3d-front {
  inset: 0;
  transform: translateZ(22px);
  border-radius: 2px 7px 7px 2px;
  overflow: hidden;
  background: #1a191b;
  box-shadow:
    inset 3px 0 6px rgba(255, 255, 255, 0.24),
    inset -2px 0 8px rgba(0, 0, 0, 0.45);
}

.book3d-front img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  pointer-events: none;
}

.book3d-front::before {
  content: "";
  position: absolute;
  top: 0;
  bottom: 0;
  left: 11px;
  width: 3px;
  background: linear-gradient(90deg, rgba(0, 0, 0, 0.42), rgba(255, 255, 255, 0.26), transparent);
  z-index: 3;
  pointer-events: none;
}

.book3d-cover-fallback {
  width: 100%;
  height: 100%;
  padding: 24px 20px 24px 26px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  background:
    radial-gradient(circle at 72% 24%, rgba(236, 208, 150, 0.2), transparent 56%),
    var(--book-spine-bg, #2e2c32);
  color: var(--book-spine-ink, #f4ead6);
}

.book3d-cover-fallback__vol {
  font-family: var(--font-mono);
  font-size: 11px;
  opacity: 0.85;
}

.book3d-cover-fallback strong {
  font-family: var(--font-serif);
  font-size: 24px;
  line-height: 1.3;
  color: #ffffff;
}

.book3d-cover-fallback small {
  font-family: var(--font-mono);
  font-size: 11px;
  opacity: 0.8;
}

.book3d-sheen {
  position: absolute;
  inset: 0;
  background: linear-gradient(125deg, rgba(255, 255, 255, 0.24) 0%, rgba(255, 255, 255, 0.04) 36%, transparent 62%);
  opacity: 0.55;
  pointer-events: none;
  z-index: 4;
}

.book3d-dim {
  position: absolute;
  inset: 0;
  background: #121213;
  opacity: var(--book-dim, 0);
  pointer-events: none;
  z-index: 5;
  transition: opacity 420ms ease;
}

.book3d-back {
  inset: 0;
  transform: rotateY(180deg) translateZ(22px);
  border-radius: 7px 2px 2px 7px;
  background: var(--book-spine-bg, #2a282c);
}

.book3d-spine {
  top: 0;
  left: 88px;
  width: 44px;
  height: 308px;
  transform: rotateY(-90deg) translateZ(110px);
  background:
    linear-gradient(90deg, rgba(255, 255, 255, 0.24) 0%, rgba(255, 255, 255, 0.06) 18%, rgba(0, 0, 0, 0.12) 78%, rgba(0, 0, 0, 0.44) 100%),
    var(--book-spine-bg, #3a3734);
  color: var(--book-spine-ink, #f4ead6);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: space-between;
  padding: 18px 4px;
  border-radius: 2px 0 0 2px;
  box-shadow: inset 1px 0 2px rgba(255, 255, 255, 0.22);
}

.book3d-spine__vol {
  font-family: var(--font-mono);
  font-size: 9px;
  letter-spacing: 0.05em;
  opacity: 0.88;
}

.book3d-spine__title {
  writing-mode: vertical-rl;
  text-orientation: mixed;
  font-family: var(--font-serif);
  font-size: 13.5px;
  font-weight: 600;
  letter-spacing: 0.14em;
  white-space: nowrap;
  overflow: hidden;
  max-height: 62%;
}

.book3d-spine__mark {
  font-family: var(--font-mono);
  font-size: 8.5px;
  border: 1px solid currentColor;
  padding: 2px 4px;
  border-radius: 2px;
  opacity: 0.82;
}

.book3d-pages-right {
  top: 4px;
  left: 90px;
  width: 40px;
  height: 300px;
  transform: rotateY(90deg) translateZ(107px);
  background: repeating-linear-gradient(90deg, #eae4d8 0px, #d3cbbd 1px, #f0eae0 2px, #c6beb0 3px);
  box-shadow: inset 0 0 14px rgba(0, 0, 0, 0.3);
}

.book3d-pages-top {
  top: 134px;
  left: 3px;
  width: 214px;
  height: 40px;
  transform: rotateX(90deg) translateZ(151px);
  background: repeating-linear-gradient(0deg, #eae4d8 0px, #d0c8b9 1px, #efe9de 2px, #c4bcad 3px);
  box-shadow: inset 0 0 12px rgba(0, 0, 0, 0.24);
}

.book3d-pages-bottom {
  top: 134px;
  left: 3px;
  width: 214px;
  height: 40px;
  transform: rotateX(-90deg) translateZ(151px);
  background: #bbb3a3;
}

.book3d-shadow {
  position: absolute;
  left: 10px;
  right: 10px;
  bottom: -24px;
  height: 36px;
  transform: rotateX(90deg) translateZ(-12px);
  background: radial-gradient(ellipse at center, rgba(0, 0, 0, 0.72), transparent 72%);
  filter: blur(8px);
  pointer-events: none;
}

/* 阶梯书脊阵列 */
.spine-pyramid-bar {
  margin-top: 6px;
  padding: 18px 10px 16px;
  border-top: 1px dotted rgba(255, 255, 255, 0.16);
  display: flex;
  justify-content: center;
}

.spine-shelf {
  display: flex;
  align-items: flex-end;
  justify-content: center;
  gap: 12px;
  height: 146px;
}

.mini-spine {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  align-items: center;
  padding: 10px 3px 8px;
  width: 34px;
  border: 0;
  border-radius: 2px 3px 2px 2px;
  color: var(--sp-ink);
  background:
    linear-gradient(90deg, rgba(255, 255, 255, 0.24) 0%, rgba(255, 255, 255, 0.05) 16%, rgba(0, 0, 0, 0) 46%, rgba(0, 0, 0, 0.28) 100%),
    var(--sp-bg);
  box-shadow: -2px 0 7px rgba(0, 0, 0, 0.36), 0 10px 18px -6px rgba(0, 0, 0, 0.65);
  transition: height 480ms var(--ease-book), transform 360ms var(--ease-book), filter 200ms ease, box-shadow 260ms ease;
}

.mini-spine::before {
  content: "";
  position: absolute;
  left: 2px;
  right: 2px;
  top: -5px;
  height: 5px;
  background: linear-gradient(180deg, #dcd8ce, #b5afa2);
  transform: skewX(-28deg);
  border-radius: 1px 1px 0 0;
}

.mini-spine:hover {
  transform: translateY(-6px);
  filter: brightness(1.1);
}

.mini-spine.is-active {
  transform: translateY(-10px);
  box-shadow: 0 0 0 1.5px var(--gold), 0 16px 26px -6px rgba(0, 0, 0, 0.78);
}

.mini-spine__t {
  writing-mode: vertical-rl;
  font-family: var(--font-serif);
  font-size: 9.5px;
  letter-spacing: 0.06em;
  white-space: nowrap;
  overflow: hidden;
  max-height: 70%;
}

.mini-spine__v {
  font-family: var(--font-mono);
  font-size: 8px;
  opacity: 0.85;
}

/* 底部编目操作条 */
.manga-footbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding-top: 14px;
  border-top: 1px dotted rgba(255, 255, 255, 0.22);
  flex-wrap: wrap;
}

.manga-footbar__info {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
}

.manga-footbar__current {
  font-family: var(--font-mono);
  font-size: 12px;
  color: var(--gold-bright);
}

.manga-footbar__desc {
  font-size: 13px;
  color: var(--ink-2);
  max-width: 520px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.gold-pill {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 8px 18px;
  border-radius: 999px;
  border: 1px solid var(--gold);
  background: radial-gradient(circle at 50% 55%, rgba(255, 206, 122, 0.16), rgba(46, 40, 30, 0.94));
  color: var(--gold-bright);
  font-size: 12.5px;
  font-weight: 500;
  white-space: nowrap;
  transition: border-color 180ms ease, filter 160ms ease;
}

.gold-pill:hover {
  border-color: #f4ddb0;
  filter: brightness(1.08);
}

/* 编目索引卡片 */
.manga-index-card {
  margin-top: 20px;
  padding: 18px 22px;
}

.index-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
  flex-wrap: wrap;
}

.index-head h2 {
  font-size: 16px;
}

.index-head span {
  font-size: 11.5px;
  color: var(--muted);
}

.catalog-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 28px;
  border-top: 1px dotted rgba(255, 255, 255, 0.18);
}

.catalog-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 11px 8px;
  border: 0;
  border-bottom: 1px dotted rgba(255, 255, 255, 0.14);
  background: transparent;
  text-align: left;
  color: var(--ink-2);
  transition: color 150ms ease, background-color 150ms ease;
}

.catalog-row:hover {
  background: rgba(255, 255, 255, 0.03);
  color: var(--ink);
}

.catalog-row.is-active {
  color: var(--gold-bright);
}

.catalog-row__l {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.catalog-row__l span {
  font-family: var(--font-mono);
  font-size: 11px;
  opacity: 0.65;
}

.catalog-row__l strong {
  font-size: 13.5px;
  font-weight: 500;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.catalog-row__r {
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--muted);
  white-space: nowrap;
}

.pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
  margin-top: 20px;
  font-size: 12.5px;
  color: var(--muted);
}

@media (max-width: 820px) {
  .manga-stage-wrap {
    padding: 18px 16px 20px;
  }

  .manga-title-btn {
    font-size: clamp(18px, 5vw, 24px);
    max-width: 100%;
    overflow: hidden;
    text-overflow: ellipsis;
  }

  .book3d-viewport {
    height: 360px;
  }

  .catalog-list {
    grid-template-columns: 1fr;
  }

  .manga-search {
    width: 100%;
  }
}
</style>
