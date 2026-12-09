<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  addFreehand,
  addImage,
  fetchFreehand,
  fetchFreehandCategories,
  fetchFreehands,
  fetchImage,
  fetchImageCategories,
  fetchImages,
  validateCategory,
  validateImageFile
} from '../api/media'
import { toast } from '../composables/useToast'
import {
  lockMediaScroll,
  unlockMediaScroll,
  useMediaDragDismiss,
  useMediaMorph
} from '../composables/useMediaMorph'
import { useSlidingIndicator } from '../composables/useSlidingIndicator'
import { animateFromTrigger, createFlipTracker } from '../composables/useFlipGroup'
import { landStyle, scrollListTo } from '../utils/listLanding'
import ActivityBanner from '../components/ActivityBanner.vue'
import { toggleLike } from '../api/like'
import { useAuthStore } from '../stores/auth'
import { createRequestGate } from '../utils/requestGate'

const props = defineProps({
  type: { type: String, required: true }
})

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const CONFIG = {
  image: {
    title: '图片库',
    subtitle: '浏览全站图片，按类别发现喜欢的作品。',
    noun: '图片',
    empty: '全站还没有图片',
    fetchList: fetchImages,
    fetchDetail: fetchImage,
    fetchCategories: fetchImageCategories,
    add: addImage
  },
  freehand: {
    title: '手绘图',
    subtitle: '浏览全站手绘图，看见每一份草图与色彩。',
    noun: '手绘图',
    empty: '全站还没有手绘图',
    fetchList: fetchFreehands,
    fetchDetail: fetchFreehand,
    fetchCategories: fetchFreehandCategories,
    add: addFreehand
  }
}

const PAGE_SIZE = 12
const SORT_OPTIONS = [
  { value: 'latest', label: '最新' },
  { value: 'likes', label: '最热' }
]
const config = computed(() => CONFIG[props.type] || CONFIG.image)
const items = ref([])
const total = ref(0)
const pageNum = ref(1)
const sort = ref('latest')
const sortOpen = ref(false)
const sortButton = ref(null)
const sortMenu = ref(null)
const sortHoverStyle = ref({ opacity: 0, transform: 'translate3d(0, 0, 0)', height: '0px' })
const mediaGridRef = ref(null)
const waterfallFlip = createFlipTracker(() => mediaGridRef.value)
let pendingWaterfallFlip = false
const loading = ref(true)
const error = ref('')
const categories = ref([])
const activeCategoryId = ref(null)
const categoryTabs = ref(null)
const broken = reactive({})

useSlidingIndicator(categoryTabs, {
  tabSelector: '.category-tab',
  activeSelector: '.category-tab.is-active'
})

const MAX_UPLOAD_COUNT = 9
const uploadOpen = ref(false)
const uploadClosing = ref(false)
const uploadBackdropRef = ref(null)
const uploadInput = ref(null)
let uploadTriggerEl = null
const uploadItems = ref([])
const uploadCategory = ref('')
const uploadError = ref('')
const uploading = ref(false)
const uploadProgress = reactive({ done: 0, total: 0 })

const categoryKeyword = computed(() => uploadCategory.value.trim().toLowerCase())
const exactCategory = computed(
  () => categories.value.find((category) => category.name.toLowerCase() === categoryKeyword.value) || null
)
const categoryMatches = computed(() => {
  if (!categoryKeyword.value) return categories.value
  return categories.value.filter((category) => category.name.toLowerCase().includes(categoryKeyword.value))
})

const detailOpen = ref(false)
const detailId = ref(null)
const detailItem = ref(null)
const detailSeed = ref(null)
const detailError = ref('')
const detailLoading = ref(false)
const detailBroken = ref(false)
const detailClosing = ref(false)
const likeBusy = ref(false)
const likeError = ref('')
const detailBackdrop = ref(null)
const detailImageWrap = ref(null)
const detailImage = ref(null)

const detailImageUrl = computed(() => detailSeed.value?.url || detailItem.value?.url || '')
const morph = useMediaMorph()
const drag = useMediaDragDismiss({
  getBackdrop: () => detailBackdrop.value,
  getTransform: () => detailDialog.value,
  onDismiss: () => closeDetail()
})

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / PAGE_SIZE)))
const activeSortLabel = computed(() => SORT_OPTIONS.find((option) => option.value === sort.value)?.label || '最新')
const modalOpen = computed(() => uploadOpen.value || detailOpen.value)
const uploadDialog = ref(null)
const detailDialog = ref(null)
const toolbarRef = ref(null)
const pageContent = ref(null)
const listGate = createRequestGate()
const categoryGate = createRequestGate()
const detailGate = createRequestGate()
let previousFocus = null

async function load() {
  const current = config.value
  const isCurrent = listGate.begin()
  const animateFlip = pendingWaterfallFlip && items.value.length > 0
  pendingWaterfallFlip = false
  if (animateFlip) waterfallFlip.capture()
  if (!animateFlip) loading.value = true
  error.value = ''
  try {
    const data = await current.fetchList({
      categoryId: activeCategoryId.value || undefined,
      pageNum: pageNum.value,
      pageSize: PAGE_SIZE,
      sort: sort.value
    })
    if (!isCurrent()) return
    items.value = data.list || []
    total.value = data.total || 0
    if (pageNum.value > 1 && !items.value.length) {
      pageNum.value -= 1
      await load()
    } else if (animateFlip) {
      await nextTick()
      waterfallFlip.play({ grid: true })
    }
  } catch (err) {
    if (!isCurrent()) return
    items.value = []
    total.value = 0
    error.value = err.message
  } finally {
    if (isCurrent()) loading.value = false
  }
}

async function loadCategories() {
  const current = config.value
  const isCurrent = categoryGate.begin()
  try {
    const data = await current.fetchCategories()
    if (isCurrent()) categories.value = data || []
  } catch {
    if (isCurrent()) categories.value = []
  }
}

async function selectCategory(categoryId) {
  const next = categoryId || null
  if (activeCategoryId.value === next) return
  activeCategoryId.value = next
  pageNum.value = 1
  pendingWaterfallFlip = true
  await load()
  await nextTick()
  scrollListTo(toolbarRef.value)
}

function toggleSortMenu() {
  sortOpen.value = !sortOpen.value
  if (!sortOpen.value) hideSortHover()
}

function moveSortHover(event) {
  const host = sortMenu.value
  const item = event.currentTarget
  if (!host || !item) return
  const hostRect = host.getBoundingClientRect()
  const itemRect = item.getBoundingClientRect()
  sortHoverStyle.value = {
    opacity: 1,
    height: `${itemRect.height}px`,
    transform: `translate3d(0, ${itemRect.top - hostRect.top - 6}px, 0)`
  }
}

function hideSortHover() {
  sortHoverStyle.value = { ...sortHoverStyle.value, opacity: 0 }
}

async function selectSort(value) {
  sortOpen.value = false
  hideSortHover()
  if (sort.value === value) return
  sort.value = value
  pageNum.value = 1
  pendingWaterfallFlip = true
  await load()
  await nextTick()
  scrollListTo(toolbarRef.value)
}

function handleDocumentClick(event) {
  if (!sortOpen.value) return
  if (sortMenu.value?.contains(event.target) || sortButton.value?.contains(event.target)) return
  sortOpen.value = false
}

async function changePage(delta) {
  const next = pageNum.value + delta
  if (next < 1 || next > totalPages.value) return
  pageNum.value = next
  await load()
  await nextTick()
  scrollListTo(toolbarRef.value)
}

function mediaKey(item) {
  return `${props.type}:${item.id}`
}

function clearUpload() {
  uploadItems.value.forEach((item) => URL.revokeObjectURL(item.preview))
  uploadItems.value = []
  uploadCategory.value = ''
  uploadError.value = ''
  uploadProgress.done = 0
  uploadProgress.total = 0
  if (uploadInput.value) uploadInput.value.value = ''
}

async function openUpload(event) {
  if (!auth.isLoggedIn) {
    toast('请先登录', 'error')
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  if (uploadOpen.value || uploadClosing.value) return
  previousFocus = event?.currentTarget || document.activeElement
  uploadTriggerEl = previousFocus
  const inputSource = event && event.detail === 0 ? 'keyboard' : 'pointer'
  clearUpload()
  uploadOpen.value = true
  await nextTick()
  await animateFromTrigger(uploadTriggerEl, uploadDialog.value, uploadBackdropRef.value, {
    direction: 'in',
    trigger: inputSource
  })
}

async function closeUpload(inputSource = 'pointer') {
  if (uploading.value || !uploadOpen.value || uploadClosing.value) return
  uploadClosing.value = true
  await animateFromTrigger(uploadTriggerEl, uploadDialog.value, uploadBackdropRef.value, {
    direction: 'out',
    trigger: inputSource
  })
  uploadOpen.value = false
  uploadClosing.value = false
  uploadTriggerEl = null
  clearUpload()
}

function uploadKeyOf(file) {
  return `${file.name}:${file.size}:${file.lastModified}`
}

function handleFiles(event) {
  const picked = Array.from(event.target.files || [])
  event.target.value = ''
  if (!picked.length) return
  uploadError.value = ''
  const remaining = MAX_UPLOAD_COUNT - uploadItems.value.length
  if (remaining <= 0) {
    uploadError.value = `单次最多选择 ${MAX_UPLOAD_COUNT} 张${config.value.noun}`
    return
  }
  const existing = new Set(uploadItems.value.map((item) => uploadKeyOf(item.file)))
  const accepted = []
  const problems = []
  for (const file of picked) {
    const key = uploadKeyOf(file)
    if (existing.has(key)) {
      problems.push(`${file.name}：已选择，跳过`)
      continue
    }
    try {
      validateImageFile(file)
    } catch (err) {
      problems.push(`${file.name}：${err.message}`)
      continue
    }
    existing.add(key)
    accepted.push({ key, file, preview: URL.createObjectURL(file), error: '' })
  }
  const kept = accepted.slice(0, remaining)
  accepted.slice(remaining).forEach((item) => {
    URL.revokeObjectURL(item.preview)
    problems.push(`${item.file.name}：超出单次 ${MAX_UPLOAD_COUNT} 张${config.value.noun}上限`)
  })
  if (kept.length) uploadItems.value.push(...kept)
  if (problems.length) {
    const shown = problems.slice(0, 3).join('；')
    uploadError.value = problems.length > 3 ? `${shown}；等 ${problems.length} 项问题` : shown
  }
}

function removeUploadItem(index) {
  const item = uploadItems.value[index]
  if (!item) return
  URL.revokeObjectURL(item.preview)
  uploadItems.value.splice(index, 1)
  if (!uploadItems.value.length) uploadError.value = ''
}

function positionLeavingUpload(element) {
  const grid = element.parentElement
  if (!grid) return
  const gridRect = grid.getBoundingClientRect()
  const rect = element.getBoundingClientRect()
  element.style.left = `${rect.left - gridRect.left}px`
  element.style.top = `${rect.top - gridRect.top}px`
  element.style.width = `${rect.width}px`
  element.style.height = `${rect.height}px`
}

async function submitUpload() {
  uploadError.value = ''
  if (!uploadItems.value.length) {
    uploadError.value = `请选择要上传的${config.value.noun}`
    return
  }
  let category
  try {
    category = validateCategory(uploadCategory.value)
  } catch (err) {
    uploadError.value = err.message
    return
  }
  const current = config.value
  const type = props.type
  const pending = [...uploadItems.value]
  const failed = []
  let success = 0
  uploading.value = true
  uploadProgress.done = 0
  uploadProgress.total = pending.length
  try {
    for (const item of pending) {
      if (type !== props.type) break
      item.error = ''
      try {
        await current.add(item.file, category)
        success += 1
        URL.revokeObjectURL(item.preview)
      } catch (err) {
        item.error = err.message || '上传失败'
        failed.push(item)
      } finally {
        uploadProgress.done += 1
      }
    }
  } finally {
    uploading.value = false
  }
  if (type !== props.type) return
  if (failed.length) {
    uploadItems.value = failed
    uploadError.value = `成功 ${success} 张，失败 ${failed.length} 张，可点击重试失败项`
  } else {
    toast(`${current.noun}已上传 ${success} 张`, 'success')
    uploadOpen.value = false
    clearUpload()
  }
  if (success > 0) {
    activeCategoryId.value = null
    pageNum.value = 1
    await Promise.all([load(), loadCategories()])
  }
}

async function loadDetail(id) {
  const current = config.value
  const isCurrent = detailGate.begin()
  detailLoading.value = true
  detailError.value = ''
  try {
    const data = await current.fetchDetail(id)
    if (!isCurrent()) return
    detailItem.value = data
  } catch (err) {
    if (isCurrent()) detailError.value = err.message
  } finally {
    if (isCurrent()) detailLoading.value = false
  }
}

async function openDetail(id, event) {
  if (!auth.isLoggedIn) {
    toast('请先登录', 'error')
    await router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  if (detailOpen.value || detailClosing.value) return

  const current = config.value
  const isCurrent = detailGate.begin()
  const trigger = event?.currentTarget || document.activeElement
  const inputSource = event && event.detail === 0 ? 'keyboard' : 'pointer'
  const sourceImage = trigger?.querySelector?.('img') || null
  previousFocus = trigger
  detailSeed.value = { id, url: sourceImage?.currentSrc || sourceImage?.src || '' }
  detailBroken.value = false
  detailId.value = id
  detailItem.value = null
  detailError.value = ''
  likeError.value = ''
  likeBusy.value = false
  detailLoading.value = true
  detailOpen.value = true

  await nextTick()
  const morphing = morph.open({
    sourceImgEl: sourceImage,
    sourceFrameEl: trigger,
    targetImgEl: detailImage.value,
    targetFrameEl: detailDialog.value,
    backdropEl: detailBackdrop.value,
    hideSourceFrame: true,
    contentEls: [detailDialog.value],
    trigger: inputSource
  }).then(() => {
    if (detailOpen.value && !detailClosing.value) drag.attach(detailImageWrap.value)
  })

  try {
    const data = await current.fetchDetail(id)
    if (isCurrent()) detailItem.value = data
  } catch (err) {
    if (isCurrent()) detailError.value = err.message
  } finally {
    if (isCurrent()) detailLoading.value = false
  }
  await morphing
}

function closeDetail(inputSource = 'pointer') {
  return runCloseDetail(inputSource)
}

async function runCloseDetail(inputSource = 'pointer') {
  if (!detailOpen.value || detailClosing.value) return
  detailClosing.value = true
  detailGate.invalidate()
  const source = previousFocus
  const sourceImage = source?.isConnected ? source.querySelector?.('img') : null
  const closing = morph.close({
    sourceImgEl: sourceImage,
    sourceFrameEl: source,
    targetImgEl: detailImage.value,
    targetFrameEl: detailDialog.value,
    backdropEl: detailBackdrop.value,
    hideSourceFrame: true,
    contentEls: [detailDialog.value],
    trigger: inputSource
  })
  drag.reset()
  await closing

  detailOpen.value = false
  detailItem.value = null
  detailSeed.value = null
  detailError.value = ''
  detailLoading.value = false
  detailBroken.value = false
  likeError.value = ''
  likeBusy.value = false
  detailClosing.value = false
}

async function toggleDetailLike() {
  const item = detailItem.value
  if (!item || likeBusy.value) return
  if (!auth.isLoggedIn) {
    toast('请先登录', 'error')
    await router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  likeBusy.value = true
  likeError.value = ''
  const previous = { liked: item.liked, likeCount: item.likeCount || 0 }
  item.liked = !item.liked
  item.likeCount = Math.max(0, previous.likeCount + (item.liked ? 1 : -1))
  try {
    const data = await toggleLike(props.type, item.id)
    item.liked = data.liked
    item.likeCount = data.likeCount
  } catch (err) {
    item.liked = previous.liked
    item.likeCount = previous.likeCount
    likeError.value = err.message
  } finally {
    likeBusy.value = false
  }
}

function setBackgroundInert(inert) {
  const elements = [pageContent.value, document.querySelector('.site-header'), document.querySelector('.site-footer')]
  elements.filter(Boolean).forEach((element) => {
    if (inert) element.setAttribute('inert', '')
    else element.removeAttribute('inert')
  })
}

function getFocusable(dialog) {
  if (!dialog) return []
  const selector = 'button:not([disabled]), input:not([disabled]), a[href], [tabindex]:not([tabindex="-1"])'
  return Array.from(dialog.querySelectorAll(selector)).filter((element) => element.getClientRects().length)
}

function handleKey(event) {
  if (event.key === 'Escape') {
    if (sortOpen.value) {
      sortOpen.value = false
      return
    }
    if (detailOpen.value) closeDetail('keyboard')
    else if (uploadOpen.value) closeUpload('keyboard')
    return
  }
  if (event.key !== 'Tab' || !modalOpen.value) return

  const dialog = detailOpen.value ? detailDialog.value : uploadDialog.value
  const focusable = getFocusable(dialog)
  if (!focusable.length) return
  const first = focusable[0]
  const last = focusable[focusable.length - 1]
  const active = document.activeElement
  if (!dialog?.contains(active)) {
    event.preventDefault()
    const target = event.shiftKey ? last : first
    target.focus()
  } else if (event.shiftKey && active === first) {
    event.preventDefault()
    last.focus()
  } else if (!event.shiftKey && active === last) {
    event.preventDefault()
    first.focus()
  }
}

watch(modalOpen, async (open) => {
  if (open) {
    if (!previousFocus) previousFocus = document.activeElement
    setBackgroundInert(true)
    lockMediaScroll()
    await nextTick()
    const dialog = detailOpen.value ? detailDialog.value : uploadDialog.value
    const target = dialog?.querySelector('[data-autofocus]') || getFocusable(dialog)[0]
    target?.focus()
  } else {
    setBackgroundInert(false)
    unlockMediaScroll()
    if (previousFocus?.isConnected) previousFocus.focus()
    previousFocus = null
  }
}, { flush: 'post' })

watch(
  () => props.type,
  () => {
    listGate.invalidate()
    categoryGate.invalidate()
    detailGate.invalidate()
    morph.cancel()
    drag.detach()
    pageNum.value = 1
    categories.value = []
    activeCategoryId.value = null
    uploadOpen.value = false
    clearUpload()
    detailOpen.value = false
    detailItem.value = null
    load()
    loadCategories()
  }
)

onMounted(() => {
  load()
  loadCategories()
  window.addEventListener('keydown', handleKey)
  document.addEventListener('click', handleDocumentClick)
})

onBeforeUnmount(() => {
  listGate.invalidate()
  categoryGate.invalidate()
  detailGate.invalidate()
  morph.cancel()
  drag.detach()
  unlockMediaScroll()
  setBackgroundInert(false)
  uploadItems.value.forEach((item) => URL.revokeObjectURL(item.preview))
  window.removeEventListener('keydown', handleKey)
  document.removeEventListener('click', handleDocumentClick)
})
</script>

<template>
  <div class="media-page container">
    <div ref="pageContent" class="media-content" :aria-busy="loading">
    <header class="media-head">
      <div>
        <h1>{{ config.title }}</h1>
        <p>{{ config.subtitle }}</p>
      </div>
      <button type="button" class="btn btn--primary" @click="openUpload">上传{{ config.noun }}</button>
    </header>

    <ActivityBanner v-if="props.type === 'freehand'" />

    <div ref="toolbarRef" class="media-toolbar">
      <div ref="categoryTabs" class="category-tabs" role="group" :aria-label="`按${config.noun}类别筛选`">
        <button type="button" class="category-tab" :class="{ 'is-active': !activeCategoryId }" :aria-pressed="!activeCategoryId" @click="selectCategory('')">全部</button>
        <button v-for="category in categories" :key="category.id" type="button" class="category-tab" :class="{ 'is-active': activeCategoryId === category.id }" :aria-pressed="activeCategoryId === category.id" @click="selectCategory(category.id)">{{ category.name }}</button>
      </div>
      <div class="media-toolbar__meta">
        <div class="sort-select">
          <button
            ref="sortButton"
            type="button"
            class="sort-btn"
            :aria-expanded="sortOpen"
            aria-haspopup="listbox"
            aria-label="排序方式"
            @click="toggleSortMenu"
          >
            {{ activeSortLabel }}
            <span class="sort-btn__caret" :class="{ 'is-open': sortOpen }" aria-hidden="true">⌄</span>
          </button>
          <Transition name="sort-menu">
            <div v-if="sortOpen" ref="sortMenu" class="sort-menu" role="listbox" aria-label="排序方式" @mouseleave="hideSortHover">
              <span class="sort-menu__highlight" :style="sortHoverStyle" aria-hidden="true"></span>
              <button
                v-for="(option, index) in SORT_OPTIONS"
                :key="option.value"
                type="button"
                class="sort-menu__item menu-item-in"
                :class="{ 'is-active': sort === option.value }"
                :style="{ '--item-index': index, '--menu-delay': '80ms' }"
                role="option"
                :aria-selected="sort === option.value"
                @mouseenter="moveSortHover"
                @focus="moveSortHover"
                @click="selectSort(option.value)"
              >{{ option.label }}</button>
            </div>
          </Transition>
        </div>
        <span class="media-total">共 {{ total }} 张</span>
      </div>
    </div>

    <div v-if="loading" class="media-grid" aria-label="加载中">
      <div v-for="n in 8" :key="n" class="media-skeleton">
        <div class="skeleton" style="aspect-ratio: 3 / 4"></div>
      </div>
    </div>

    <div v-else-if="error" class="state">
      <span class="state__mark">!</span>
      <h3>{{ config.noun }}列表加载失败</h3>
      <p>{{ error }}</p>
      <button type="button" class="btn btn--ghost btn--sm" @click="load">重新加载</button>
    </div>

    <div v-else-if="items.length" ref="mediaGridRef" class="media-grid">
      <button
        v-for="(item, index) in items"
        :key="mediaKey(item)"
        type="button"
        class="media-card list-land-item"
        :data-flip-key="mediaKey(item)"
        :style="landStyle(index)"
        :aria-label="`${item.category || `${config.noun} ${item.id}`}，查看大图`"
        @click="openDetail(item.id, $event)"
      >
        <span class="media-card__thumb">
          <img
            v-if="!broken[mediaKey(item)]"
            :src="item.url"
            :alt="item.category || `${config.noun} ${item.id}`"
            loading="lazy"
            @error="broken[mediaKey(item)] = true"
          />
          <span v-else class="media-card__fallback">图片暂时无法显示</span>
        </span>
      </button>
    </div>

    <div v-else class="state">
      <span class="state__mark">＋</span>
      <h3>{{ activeCategoryId ? '这个类别下还没有内容' : config.empty }}</h3>
      <p>{{ activeCategoryId ? '看看其他类别，或浏览全部作品。' : `可点击右上角上传第一张${config.noun}。` }}</p>
      <button v-if="activeCategoryId" type="button" class="btn btn--ghost btn--sm" @click="selectCategory('')">查看全部</button>
    </div>

    <nav v-if="!loading && !error && totalPages > 1" class="media-pager" aria-label="分页">
      <button type="button" class="btn btn--ghost btn--sm" :disabled="pageNum <= 1" @click="changePage(-1)">上一页</button>
      <span>{{ pageNum }} / {{ totalPages }}</span>
      <button type="button" class="btn btn--ghost btn--sm" :disabled="pageNum >= totalPages" @click="changePage(1)">下一页</button>
    </nav>
    </div>

    <Transition name="media-modal">
      <div v-if="uploadOpen" ref="uploadBackdropRef" class="media-modal" role="dialog" aria-modal="true" :aria-label="`上传${config.noun}`" @click.self="closeUpload()">
        <div ref="uploadDialog" class="media-modal__card upload-card">
          <header class="media-modal__head">
            <h2>上传{{ config.noun }}</h2>
            <button type="button" class="modal-close" aria-label="关闭" @click="closeUpload()">×</button>
          </header>
          <form class="upload-form" @submit.prevent="submitUpload">
            <button type="button" class="upload-picker" :class="{ 'is-compact': uploadItems.length }" data-autofocus @click="uploadInput?.click()">
              <span>
                <strong>{{ uploadItems.length ? '继续添加图片' : '一次选择多张图片' }}</strong>
                <small>jpg / jpeg / png / webp，单张 10MB 以内，最多 {{ MAX_UPLOAD_COUNT }} 张（已选 {{ uploadItems.length }} 张）</small>
              </span>
            </button>
            <input ref="uploadInput" type="file" class="sr-only" tabindex="-1" multiple accept=".jpg,.jpeg,.png,.webp,image/jpeg,image/png,image/webp" @change="handleFiles" />
            <TransitionGroup
              name="upload-item"
              tag="div"
              class="upload-grid"
              role="list"
              aria-label="待上传图片"
              @before-leave="positionLeavingUpload"
            >
              <div
                v-for="(item, index) in uploadItems"
                :key="item.key"
                class="upload-item"
                role="listitem"
                :style="{ '--upload-delay': `${Math.min(index * 28, 200)}ms` }"
              >
                <img :src="item.preview" :alt="item.file.name" />
                <button type="button" class="upload-item__remove" :aria-label="`移除 ${item.file.name}`" :disabled="uploading" @click="removeUploadItem(index)">×</button>
                <span class="upload-item__name" :title="item.file.name">{{ item.file.name }}</span>
                <small v-if="item.error" class="upload-item__error">{{ item.error }}</small>
              </div>
            </TransitionGroup>
            <label class="field">
              <span>类别</span>
              <input v-model="uploadCategory" class="input" type="text" maxlength="50" placeholder="选择下方类别，或输入新类别" />
            </label>
            <div v-if="categoryMatches.length" class="category-suggest" role="group" aria-label="已有类别">
              <small class="category-suggest__label">{{ categoryKeyword ? '匹配到的类别' : '点击选择已有类别' }}</small>
              <button
                v-for="category in categoryMatches"
                :key="category.id"
                type="button"
                class="category-suggest__item"
                :class="{ 'is-active': uploadCategory.trim() === category.name }"
                @click="uploadCategory = category.name"
              >{{ category.name }}</button>
            </div>
            <p class="hint">
              <template v-if="categoryKeyword">{{ exactCategory ? '已有同名类别，本次将复用' : '提交时同名类别会自动复用，否则新建' }}。</template>
              <template v-else>选中的图片将使用同一类别；可直接选择下方已有类别，或输入新类别名。</template>
              最多 50 个字符，不能包含 /、\ 或 ..。
            </p>
            <p v-if="uploadError" class="error-text" role="alert">{{ uploadError }}</p>
            <div class="modal-actions">
              <button type="button" class="btn btn--ghost" :disabled="uploading" @click="closeUpload()">取消</button>
              <button type="submit" class="btn btn--primary" :disabled="uploading">{{ uploading ? `上传中 ${uploadProgress.done}/${uploadProgress.total}…` : uploadItems.length ? `确认上传（${uploadItems.length} 张）` : '确认上传' }}</button>
            </div>
          </form>
        </div>
      </div>
    </Transition>

    <div v-if="detailOpen" ref="detailBackdrop" class="media-modal" role="dialog" aria-modal="true" :aria-label="`${config.noun}详情`" @click.self="closeDetail">
      <div ref="detailDialog" class="media-modal__card detail-card">
        <header class="media-modal__head">
          <h2>{{ config.noun }}详情</h2>
          <button type="button" class="modal-close" aria-label="关闭" @click="closeDetail">×</button>
        </header>

        <div v-if="detailSeed || detailItem" class="detail-layout">
          <div ref="detailImageWrap" class="detail-image">
            <img
              v-if="detailImageUrl && !detailBroken"
              ref="detailImage"
              :src="detailImageUrl"
              :alt="`${config.noun} ${detailSeed?.id || detailItem?.id}`"
              draggable="false"
              @error="detailBroken = true"
            />
            <span v-else class="detail-image__fallback">图片暂时无法显示</span>
          </div>
          <div class="detail-info" :class="{ 'detail-info--no-uploader': !detailItem?.uploader }">
            <div v-if="detailLoading" class="detail-info__state">
              <div class="skeleton" style="height: 28px; width: 62%"></div>
              <div class="skeleton" style="height: 40px; width: 100%"></div>
              <div class="skeleton" style="height: 36px; width: 72%"></div>
            </div>

            <div v-else-if="detailError && !detailItem" class="detail-info__state">
              <p class="error-text" role="alert">{{ detailError }}</p>
              <button type="button" class="btn btn--ghost btn--sm" @click="loadDetail(detailId)">重新加载</button>
            </div>

            <template v-else-if="detailItem">
              <span class="chip">NO.{{ String(detailItem.id).padStart(4, '0') }}</span>
              <div v-if="detailItem.uploader" class="uploader">
                <img v-if="detailItem.uploader.avatar" :src="detailItem.uploader.avatar" alt="" />
                <span v-else>{{ (detailItem.uploader.nickname || '漫').slice(0, 1) }}</span>
                <div><small>上传者</small><strong>{{ detailItem.uploader.nickname }}</strong></div>
              </div>
              <div v-if="detailItem.category" class="detail-category">
                <small>类别</small>
                <strong>{{ detailItem.category }}</strong>
              </div>
              <div class="detail-like">
                <button
                  type="button"
                  class="like-btn"
                  :class="{ 'is-liked': detailItem.liked }"
                  :aria-pressed="detailItem.liked"
                  :disabled="likeBusy"
                  @click="toggleDetailLike"
                >
                  <span class="like-btn__heart" aria-hidden="true">{{ detailItem.liked ? '♥' : '♡' }}</span>
                  {{ detailItem.liked ? '已点赞' : '点赞' }}
                </button>
                <strong class="detail-like__count">{{ detailItem.likeCount || 0 }}</strong>
              </div>
              <p v-if="likeError" class="error-text" role="alert">{{ likeError }}</p>
              <p v-if="detailError" class="error-text" role="alert">{{ detailError }}</p>
            </template>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.media-page {
  padding-top: 8px;
  padding-bottom: 16px;
}

.media-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 18px 22px;
  margin-bottom: 18px;
  border-radius: 20px;
  background: var(--surface-card);
  border: 1px solid rgba(255, 255, 255, 0.08);
  box-shadow: var(--shadow-raised);
}

.media-head h1 {
  font-size: 22px;
  font-weight: 600;
  letter-spacing: -0.01em;
}

.media-head p {
  margin-top: 4px;
  font-size: 12.5px;
  color: var(--muted);
}

.media-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin: 0 0 20px;
}

.category-tabs {
  position: relative;
  display: inline-flex;
  flex-wrap: wrap;
  gap: 4px;
  padding: 4px;
  border-radius: 999px;
  background: var(--surface-card);
  border: 1px solid rgba(255, 255, 255, 0.08);
  box-shadow: var(--shadow-orb);
  --tab-indicator-bg: rgba(255, 255, 255, 0.14);
  --tab-indicator-border: 1px solid rgba(255, 255, 255, 0.1);
  --tab-indicator-shadow: inset 1px 1px 4px rgba(0, 0, 0, 0.45);
  --tab-indicator-radius: 999px;
}

.category-tab {
  position: relative;
  z-index: 1;
  min-height: 32px;
  padding: 5px 14px;
  border: 1px solid transparent;
  border-radius: 999px;
  background: transparent;
  color: var(--ink-2);
  font-size: 12.5px;
  font-weight: 500;
  transition: color 160ms ease;
}

@media (hover: hover) {
  .category-tab:hover {
    color: var(--ink);
  }
}

.category-tab.is-active {
  background: rgba(255, 255, 255, 0.14);
  color: var(--ink);
  box-shadow: inset 1px 1px 4px rgba(0, 0, 0, 0.45);
}

.category-tabs.has-sliding-tabs .category-tab.is-active {
  border-color: transparent;
  background: transparent;
  box-shadow: none;
}

.media-total {
  flex: none;
  padding: 7px 14px;
  border-radius: 999px;
  background: var(--well);
  box-shadow: var(--shadow-inset-sm);
  font-size: 12px;
  color: var(--ink-2);
  font-variant-numeric: tabular-nums;
}

.media-toolbar__meta {
  display: flex;
  flex: none;
  align-items: center;
  gap: 10px;
}

.sort-select {
  position: relative;
}

.sort-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 36px;
  padding: 5px 14px;
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: 999px;
  background: var(--surface-card);
  color: var(--ink);
  font-size: 12.5px;
  font-weight: 500;
  box-shadow: var(--shadow-orb);
}

.sort-btn:hover {
  border-color: rgba(216, 191, 140, 0.45);
  color: var(--gold-bright);
}

.sort-btn__caret {
  transition: transform var(--duration-fast) var(--ease-out-strong);
}

.sort-btn__caret.is-open {
  transform: rotate(180deg);
}

.sort-menu {
  position: absolute;
  top: calc(100% + 8px);
  right: 0;
  z-index: 20;
  min-width: 112px;
  padding: 6px;
  border: 1px solid rgba(255, 255, 255, 0.12);
  border-radius: 14px;
  background: #262627;
  box-shadow: 0 16px 36px rgba(0, 0, 0, 0.64), var(--shadow-raised);
  transform-origin: top right;
}

.sort-menu-enter-active {
  transition: opacity 170ms var(--ease-out), transform 260ms var(--ease-out-strong);
}

.sort-menu-leave-active {
  transition: opacity 120ms var(--ease-in), transform 140ms var(--ease-in);
}

.sort-menu-enter-from,
.sort-menu-leave-to {
  opacity: 0;
  transform: translateY(-4px) scale(0.94);
}

@media (min-width: 761px) {
  .sort-menu-enter-active {
    transition: opacity 140ms var(--ease-out), transform 200ms var(--ease-out-strong);
  }

  .sort-menu-leave-active {
    transition: opacity 100ms var(--ease-in), transform 120ms var(--ease-in);
  }
}

@media (prefers-reduced-motion: reduce) {
  .sort-menu-enter-active,
  .sort-menu-leave-active {
    transition: opacity 150ms ease !important;
  }

  .sort-menu-enter-from,
  .sort-menu-leave-to {
    opacity: 0;
    transform: none;
  }
}

.sort-menu__highlight {
  position: absolute;
  left: 6px;
  right: 6px;
  top: 6px;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.08);
  pointer-events: none;
  z-index: 0;
  transition: transform 180ms var(--motion-ease-morph), height 180ms ease, opacity 140ms ease;
}

.sort-menu__item {
  position: relative;
  z-index: 1;
  display: block;
  width: 100%;
  padding: 7px 12px;
  border: 0;
  border-radius: 10px;
  background: transparent;
  color: var(--ink-2);
  font-size: 12.5px;
  font-weight: 500;
  text-align: left;
}

@media (hover: hover) {
  .sort-menu__item:hover {
    color: var(--ink);
  }
}

.sort-menu__item.is-active {
  background: rgba(216, 191, 140, 0.16);
  color: var(--gold-bright);
}

.media-grid {
  column-count: 4;
  column-gap: 18px;
}

.media-skeleton {
  margin-bottom: 18px;
  break-inside: avoid;
}

.media-card {
  display: block;
  width: 100%;
  margin: 0 0 18px;
  padding: 0;
  break-inside: avoid;
  border: 1px solid rgba(255, 255, 255, 0.09);
  border-radius: 16px;
  overflow: hidden;
  background: var(--surface-card);
  box-shadow: var(--shadow-raised);
  line-height: 0;
  transition: transform 240ms var(--motion-ease-morph), border-color 180ms ease, box-shadow 240ms ease;
}

.media-card:focus-visible {
  transform: translateY(-4px);
  border-color: rgba(216, 191, 140, 0.5);
  box-shadow: 0 14px 28px rgba(0, 0, 0, 0.48), var(--shadow-raised);
}

@media (hover: hover) {
  .media-card:hover {
    transform: translateY(-4px);
    border-color: rgba(216, 191, 140, 0.44);
    box-shadow: 0 14px 28px rgba(0, 0, 0, 0.48), var(--shadow-raised);
  }

  .media-card:hover .media-card__thumb img {
    transform: scale(1.03);
  }
}

.media-card__thumb {
  display: block;
  width: 100%;
}

.media-card__thumb img {
  display: block;
  width: 100%;
  height: auto;
  transition: transform 340ms var(--motion-ease-morph);
}

.media-card__fallback {
  display: grid;
  place-items: center;
  width: 100%;
  aspect-ratio: 4 / 3;
  background: var(--well);
  color: var(--muted);
  font-size: 12px;
  line-height: 1.5;
}

.media-pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
  margin-top: 28px;
  font-size: 12.5px;
  color: var(--muted);
}

.media-modal {
  position: fixed;
  inset: 0;
  z-index: 200;
  display: grid;
  place-items: center;
  padding: 20px;
  background: rgba(12, 12, 13, 0.8);
  backdrop-filter: blur(12px);
}

.media-modal__card {
  position: relative;
  z-index: 1;
  width: min(560px, 100%);
  max-height: 92vh;
  overflow-y: auto;
  border: 1px solid rgba(255, 255, 255, 0.12);
  border-radius: 22px;
  background: var(--surface-card);
  box-shadow: 0 28px 64px rgba(0, 0, 0, 0.72), var(--shadow-raised);
}

.media-modal__card.detail-card {
  width: min(880px, 100%);
}

.media-modal__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 20px;
  border-bottom: 1px dashed var(--line-dashed);
}

.media-modal__head h2 {
  font-size: 17px;
  font-weight: 600;
}

.modal-close {
  width: 32px;
  height: 32px;
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: 50%;
  background: var(--ground);
  color: var(--ink-2);
  box-shadow: var(--shadow-orb);
  font-size: 17px;
  line-height: 1;
}

.modal-close:hover {
  color: var(--gold-bright);
}

.upload-form {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 20px 24px 24px;
}

.upload-picker {
  display: grid;
  place-items: center;
  width: 100%;
  min-height: 200px;
  padding: 16px;
  border: 1px dashed rgba(255, 255, 255, 0.24);
  border-radius: 16px;
  overflow: hidden;
  background: rgba(27, 27, 28, 0.56);
  transition: min-height 320ms var(--ease), border-color 160ms ease, background-color 160ms ease;
}

@media (hover: hover) {
  .upload-picker:hover {
    border-color: var(--gold);
    background: rgba(216, 191, 140, 0.06);
  }
}

.upload-picker.is-compact {
  min-height: 100px;
}

.upload-grid {
  position: relative;
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(88px, 1fr));
  gap: 10px;
}

.upload-grid:empty {
  display: none;
}

.upload-item-enter-active {
  transition: opacity 220ms var(--ease-out), transform 220ms var(--ease-out-strong);
  transition-delay: var(--upload-delay, 0ms);
}

.upload-grid .upload-item-leave-active {
  position: absolute;
  z-index: 1;
  pointer-events: none;
  transition: opacity 140ms var(--ease-in), transform 140ms var(--ease-in);
}

.upload-item-enter-from {
  opacity: 0;
  transform: scale(0.9) translateY(6px);
}

.upload-item-leave-to {
  opacity: 0;
  transform: scale(0.9);
}

.upload-item-move {
  transition: transform 280ms var(--ease-in-out);
}

@media (prefers-reduced-motion: reduce) {
  .upload-item-enter-active {
    transition: opacity 150ms ease !important;
    transition-delay: 0ms !important;
  }

  .upload-item-leave-active {
    transition: opacity 150ms ease !important;
  }

  .upload-item-enter-from,
  .upload-item-leave-to {
    opacity: 0;
    transform: none;
  }

  .upload-item-move {
    transition: none !important;
  }
}

.upload-item {
  position: relative;
  min-width: 0;
  padding: 6px;
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: 12px;
  background: var(--well);
}

.upload-item img {
  display: block;
  width: 100%;
  aspect-ratio: 1;
  border-radius: 8px;
  object-fit: cover;
}

.upload-item__remove {
  position: absolute;
  top: 4px;
  right: 4px;
  display: grid;
  place-items: center;
  width: 22px;
  height: 22px;
  border: 1px solid rgba(255, 255, 255, 0.2);
  border-radius: 50%;
  background: rgba(20, 20, 22, 0.88);
  color: #ffffff;
  font-size: 13px;
  line-height: 1;
}

.upload-item__name {
  display: block;
  margin-top: 4px;
  overflow: hidden;
  font-size: 10px;
  color: var(--muted);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.upload-item__error {
  display: block;
  font-size: 10px;
  line-height: 1.3;
  color: var(--pink);
}

.upload-picker span {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.upload-picker strong {
  font-size: 14px;
  color: var(--ink);
}

.upload-picker small {
  font-size: 11.5px;
  color: var(--muted);
}

.category-suggest {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.category-suggest__label {
  flex-basis: 100%;
  font-size: 11px;
  color: var(--muted);
}

.category-suggest__item {
  min-height: 28px;
  padding: 4px 12px;
  border: 1px solid rgba(255, 255, 255, 0.12);
  border-radius: 999px;
  background: var(--ground);
  color: var(--ink-2);
  font-size: 12px;
  font-weight: 500;
}

@media (hover: hover) {
  .category-suggest__item:hover {
    border-color: var(--gold);
    color: var(--gold-bright);
  }
}

.category-suggest__item.is-active {
  border-color: var(--gold);
  background: rgba(216, 191, 140, 0.16);
  color: var(--gold-bright);
}

.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  flex-wrap: wrap;
}

.detail-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(240px, 0.6fr);
  gap: 0;
}

.detail-image {
  display: grid;
  place-items: center;
  min-width: 0;
  min-height: 360px;
  padding: 20px;
  background: var(--well-deep);
  touch-action: none;
  user-select: none;
}

.detail-image img {
  width: 100%;
  max-height: 68vh;
  border-radius: 12px;
  object-fit: contain;
  -webkit-user-drag: none;
  user-select: none;
}

.detail-image__fallback {
  padding: 22px;
  color: var(--muted);
  font-size: 12px;
}

.detail-info__state {
  display: flex;
  flex-direction: column;
  gap: 14px;
  width: 100%;
}

.detail-info {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 16px;
  min-width: 0;
  padding: 22px;
  border-left: 1px dashed var(--line-dashed);
}

.detail-category {
  display: flex;
  flex-direction: column;
  gap: 4px;
  width: 100%;
}

.detail-category small {
  font-size: 11px;
  color: var(--muted);
}

.detail-category strong {
  font-size: 16px;
  overflow-wrap: anywhere;
}

.detail-like {
  display: flex;
  align-items: center;
  gap: 12px;
}

.like-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  min-width: 104px;
  min-height: 38px;
  padding: 6px 16px;
  border: 1px solid rgba(255, 255, 255, 0.14);
  border-radius: 999px;
  background: var(--ground);
  color: var(--ink);
  font-size: 13px;
  font-weight: 500;
  box-shadow: var(--shadow-orb);
  transition: all 160ms ease;
}

@media (hover: hover) {
  .like-btn:hover:not(:disabled) {
    border-color: rgba(255, 143, 163, 0.55);
    color: var(--pink);
  }
}

.like-btn:disabled {
  cursor: progress;
  opacity: 0.6;
}

.like-btn.is-liked {
  border-color: rgba(255, 143, 163, 0.6);
  background: rgba(255, 143, 163, 0.16);
  color: var(--pink);
  box-shadow: var(--shadow-inset-sm);
}

.like-btn__heart {
  font-size: 15px;
  line-height: 1;
}

.detail-like__count {
  font-size: 15px;
  font-variant-numeric: tabular-nums;
  color: var(--ink);
}

.uploader {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding-bottom: 14px;
  border-bottom: 1px dashed var(--line-dashed);
}

.uploader > img,
.uploader > span {
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  flex: none;
  border: 1.5px solid rgba(216, 191, 140, 0.6);
  border-radius: 50%;
  object-fit: cover;
  background: var(--well);
  color: var(--gold-bright);
  font-weight: 600;
}

.uploader div {
  display: flex;
  flex-direction: column;
}

.uploader small {
  font-size: 10.5px;
  color: var(--muted);
}

.uploader strong {
  font-size: 13px;
}

.media-modal-enter-active {
  transition: opacity 180ms var(--ease-out);
}

.media-modal-leave-active {
  transition: opacity 140ms var(--ease-in);
}

.media-modal-enter-active .media-modal__card {
  transition: transform 240ms var(--ease-out-strong);
}

.media-modal-leave-active .media-modal__card {
  transition: transform 140ms var(--ease-in);
}

.media-modal-enter-from,
.media-modal-leave-to {
  opacity: 0;
}

.media-modal-enter-from .media-modal__card,
.media-modal-leave-to .media-modal__card {
  transform: translateY(10px) scale(0.98);
}

@media (max-width: 1100px) {
  .media-grid {
    column-count: 3;
  }
}

@media (max-width: 700px) {
  .media-head {
    align-items: flex-start;
    padding: 16px;
  }

  .media-head h1 {
    font-size: 20px;
  }

  .media-toolbar {
    flex-direction: column;
    align-items: stretch;
  }

  .media-total {
    align-self: flex-end;
  }

  .media-toolbar__meta {
    width: 100%;
    justify-content: space-between;
  }

  .media-toolbar__meta .media-total {
    align-self: center;
  }

  .media-grid {
    column-count: 2;
    column-gap: 12px;
  }

  .media-card,
  .media-skeleton {
    margin-bottom: 12px;
  }

  .detail-layout {
    grid-template-columns: 1fr;
  }

  .detail-image {
    min-height: 0;
  }

  .detail-info__state {
    flex: 0 0 100%;
  }

  /* 移动端：上传者与点赞按钮合并到同一行，昵称过长时截断 */
  .detail-info {
    border-left: 0;
    border-top: 1px dashed var(--line-dashed);
    flex-direction: row;
    flex-wrap: wrap;
    align-items: center;
    column-gap: 12px;
    row-gap: 14px;
  }

  .detail-info .chip {
    order: 1;
    flex: 0 0 100%;
  }

  .uploader {
    order: 2;
    flex: 1 1 0;
    width: auto;
    min-width: 0;
    padding-bottom: 0;
    border-bottom: 0;
  }

  .uploader div {
    min-width: 0;
  }

  .uploader strong {
    max-width: 100%;
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
  }

  .detail-like {
    order: 3;
    flex: 0 0 auto;
    margin-left: auto;
  }

  .detail-info--no-uploader .detail-like {
    margin-left: 0;
  }

  .detail-category,
  .detail-info > .error-text {
    order: 4;
    flex: 0 0 100%;
  }
}

@media (max-width: 480px) {
  .media-head {
    flex-direction: column;
  }

  .media-modal {
    padding: 12px;
  }

  .upload-form {
    padding: 16px;
  }
}
</style>
