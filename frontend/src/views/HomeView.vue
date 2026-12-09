<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  fetchActivity,
  fetchActivityHistory,
  fetchActivitySubmissions,
  fetchCurrentActivity,
  submitActivityWork,
  voteActivityWork
} from '../api/activity'
import { fetchComics } from '../api/comic'
import { fetchFreehands, fetchImages, validateImageFile } from '../api/media'
import { toast } from '../composables/useToast'
import {
  lockMediaScroll,
  unlockMediaScroll,
  useMediaDragDismiss,
  useMediaMorph
} from '../composables/useMediaMorph'
import { useSlidingIndicator } from '../composables/useSlidingIndicator'
import { animateFromTrigger, createFlipTracker } from '../composables/useFlipGroup'
import { useAuthStore } from '../stores/auth'
import { createRequestGate } from '../utils/requestGate'
import { landStyle, scrollListTo } from '../utils/listLanding'
import { transitionState } from '../utils/viewTransition'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const PAGE_SIZE = 12
const SORT_OPTIONS = [
  { value: 'votes', label: '按票数排行' },
  { value: 'latest', label: '最新投稿' }
]
const STATUS_LABEL = {
  active: '投票中',
  upcoming: '即将开始',
  ended: '已结束'
}

const activity = ref(null)
const loading = ref(true)
const error = ref('')
const history = ref([])
const coverBroken = ref(false)
const now = ref(Date.now())
let ticker = null

const submissions = ref([])
const total = ref(0)
const pageNum = ref(1)
const sort = ref('votes')
const sortGroupRef = ref(null)
const worksTopRef = ref(null)
const podiumGridRef = ref(null)
const worksGridRef = ref(null)
const rankRowsRef = ref(null)

useSlidingIndicator(sortGroupRef, {
  tabSelector: '.seg-btn',
  activeSelector: '.seg-btn.is-active'
})

const podiumFlip = createFlipTracker(() => podiumGridRef.value)
const worksFlip = createFlipTracker(() => worksGridRef.value)
const rankFlip = createFlipTracker(() => rankRowsRef.value)
const listLoading = ref(true)
const listError = ref('')
const rankingTop = ref([])
const broken = reactive({})
const voteBusyId = ref(null)
const voteError = ref('')
const keyword = ref('')
const activeKeyword = ref('')
const searchError = ref('')

// 当无活动时的站点精选作品兜底数据
const spotlightComics = ref([])
const spotlightMedia = ref([])

// Lightbox 状态
const lightboxItem = ref(null)
const lightboxList = ref([])
const lightboxRef = ref(null)
const lightboxClose = ref(null)
const lightboxStage = ref(null)
const lightboxFrame = ref(null)
const lightboxImage = ref(null)
const homeContent = ref(null)
const lightboxClosing = ref(false)
const lightboxOpening = ref(false)
let previousFocus = null
let lightboxSourceContainer = null

const morph = useMediaMorph()
const drag = useMediaDragDismiss({
  getBackdrop: () => lightboxRef.value,
  getTransform: () => lightboxStage.value,
  onDismiss: () => closeLightbox()
})

// 投稿弹窗状态
const submitOpen = ref(false)
const submitClosing = ref(false)
const submitBackdropRef = ref(null)
const submitDialogRef = ref(null)
const submitInput = ref(null)
const submitFile = ref(null)
const submitPreview = ref('')
const submitError = ref('')
const submitting = ref(false)
let submitTriggerEl = null

const activityGate = createRequestGate()
const listGate = createRequestGate()
const rankGate = createRequestGate()

const routeActivityId = computed(() => (route.params.id ? Number(route.params.id) : null))
const status = computed(() => activity.value?.status || '')
const isActive = computed(() => status.value === 'active')
const isUpcoming = computed(() => status.value === 'upcoming')
const isEnded = computed(() => status.value === 'ended')
const statusLabel = computed(() => STATUS_LABEL[status.value] || '活动')
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / PAGE_SIZE)))
const searching = computed(() => Boolean(activeKeyword.value))

const historyItems = computed(() =>
  history.value.filter((item) => item.id !== activity.value?.id).slice(0, 5)
)

const countdownTarget = computed(() => {
  if (!activity.value) return null
  return isUpcoming.value ? activity.value.startTime : activity.value.endTime
})

const countdownText = computed(() => {
  if (!countdownTarget.value) return ''
  const diff = new Date(countdownTarget.value).getTime() - now.value
  if (diff <= 0) return isUpcoming.value ? '即将开始' : '已定格'
  const seconds = Math.floor(diff / 1000)
  const days = Math.floor(seconds / 86400)
  const hours = Math.floor((seconds % 86400) / 3600)
  const minutes = Math.floor((seconds % 3600) / 60)
  const rest = seconds % 60
  if (days > 0) return `${days} 天 ${pad(hours)}:${pad(minutes)}:${pad(rest)}`
  return `${pad(hours)}:${pad(minutes)}:${pad(rest)}`
})

const countdownLabel = computed(() => (isUpcoming.value ? '距开始' : '距截止'))

const podiumItems = computed(() => {
  const top = rankingTop.value.filter((item) => (item.voteCount || 0) > 0).slice(0, 3)
  if (top.length < 3) return top.map((item, index) => ({ ...item, rank: index + 1 }))
  return [
    { ...top[1], rank: 2 },
    { ...top[0], rank: 1 },
    { ...top[2], rank: 3 }
  ]
})

const myVoteStatusShort = computed(() => {
  if (!auth.isLoggedIn) return '待登录'
  if (!activity.value) return '—'
  return activity.value.myVoteSubmissionId ? '已投' : '1 票'
})

function pad(value) {
  return String(value).padStart(2, '0')
}

function formatDate(value) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '—'
  return `${date.getMonth() + 1} 月 ${pad(date.getDate())} 日 ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

function workNo(id) {
  return String(id).padStart(4, '0')
}

function avatarColor(seed) {
  const palette = ['#8c6d46', '#4a6984', '#7a4d62', '#4c735e', '#64588a', '#9c6348']
  const n = Number(seed) || 0
  return palette[Math.abs(n) % palette.length]
}

async function loadActivity() {
  const isCurrent = activityGate.begin()
  loading.value = true
  error.value = ''
  coverBroken.value = false
  try {
    const data = routeActivityId.value
      ? await fetchActivity(routeActivityId.value)
      : await fetchCurrentActivity()
    if (!isCurrent()) return
    activity.value = data
    if (data) {
      pageNum.value = 1
      await Promise.all([loadSubmissions(), loadRanking()])
    } else {
      await loadFallbackSpotlight()
    }
  } catch (err) {
    if (!isCurrent()) return
    activity.value = null
    error.value = err.message
  } finally {
    if (isCurrent()) loading.value = false
  }
}

async function refreshActivity() {
  try {
    const data = routeActivityId.value
      ? await fetchActivity(routeActivityId.value)
      : await fetchCurrentActivity()
    if (data) activity.value = data
  } catch {
    // 保留旧数据
  }
}

async function loadSubmissions(animateFlip = false) {
  if (!activity.value) return
  const isCurrent = listGate.begin()
  if (animateFlip) worksFlip.capture()
  if (!animateFlip) listLoading.value = true
  listError.value = ''
  try {
    const data = await fetchActivitySubmissions(activity.value.id, {
      pageNum: pageNum.value,
      pageSize: PAGE_SIZE,
      sort: sort.value,
      keyword: activeKeyword.value || undefined
    })
    if (!isCurrent()) return
    submissions.value = data.list || []
    total.value = data.total || 0
    if (pageNum.value > 1 && !submissions.value.length) {
      pageNum.value -= 1
      await loadSubmissions(animateFlip)
    } else if (animateFlip) {
      await nextTick()
      worksFlip.play({ grid: true })
    }
  } catch (err) {
    if (!isCurrent()) return
    submissions.value = []
    total.value = 0
    listError.value = err.message
  } finally {
    if (isCurrent()) listLoading.value = false
  }
}

async function loadRanking(animateFlip = false) {
  if (!activity.value) return
  const isCurrent = rankGate.begin()
  if (animateFlip) {
    podiumFlip.capture()
    rankFlip.capture()
  }
  try {
    const data = await fetchActivitySubmissions(activity.value.id, {
      pageNum: 1,
      pageSize: 6,
      sort: 'votes'
    })
    if (isCurrent()) {
      rankingTop.value = data.list || []
      if (animateFlip) {
        await nextTick()
        podiumFlip.play({ grid: true })
        rankFlip.play()
      }
    }
  } catch {
    if (isCurrent()) rankingTop.value = []
  }
}

async function loadHistory() {
  try {
    history.value = (await fetchActivityHistory()) || []
  } catch {
    history.value = []
  }
}

async function loadFallbackSpotlight() {
  try {
    const [comicData, imgData, fhData] = await Promise.allSettled([
      fetchComics({ pageNum: 1, pageSize: 6 }),
      fetchImages({ pageNum: 1, pageSize: 4 }),
      fetchFreehands({ pageNum: 1, pageSize: 4 })
    ])
    spotlightComics.value = comicData.status === 'fulfilled' ? (comicData.value.list || []) : []
    const imgs = imgData.status === 'fulfilled' ? (imgData.value.list || []).map((x) => ({ ...x, _kind: '图片', _to: '/images' })) : []
    const fhs = fhData.status === 'fulfilled' ? (fhData.value.list || []).map((x) => ({ ...x, _kind: '手绘', _to: '/freehand' })) : []
    spotlightMedia.value = [...fhs, ...imgs]
  } catch {
    spotlightComics.value = []
    spotlightMedia.value = []
  }
}

async function selectSort(value) {
  if (sort.value === value) return
  sort.value = value
  pageNum.value = 1
  await loadSubmissions(true)
  await nextTick()
  scrollListTo(worksTopRef.value)
}

async function applySearch() {
  searchError.value = ''
  const raw = keyword.value.trim()
  if (!raw) {
    clearSearch()
    return
  }
  const digits = raw.replace(/\D/g, '')
  if (!digits) {
    searchError.value = '作品编号需为数字'
    return
  }
  keyword.value = digits
  activeKeyword.value = digits
  pageNum.value = 1
  closeLightbox()
  await loadSubmissions(true)
  await nextTick()
  scrollListTo(worksTopRef.value)
}

async function clearSearch() {
  keyword.value = ''
  activeKeyword.value = ''
  searchError.value = ''
  pageNum.value = 1
  closeLightbox()
  await loadSubmissions(true)
}

async function changePage(delta) {
  const next = pageNum.value + delta
  if (next < 1 || next > totalPages.value) return
  pageNum.value = next
  await loadSubmissions()
  await nextTick()
  scrollListTo(worksTopRef.value)
}

async function vote(item) {
  if (!auth.isLoggedIn) {
    toast('请先登录', 'error')
    await router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  if (!isActive.value || item.mine || voteBusyId.value) return

  const currentVote = activity.value?.myVoteSubmissionId
  if (currentVote && currentVote !== item.id) {
    if (!window.confirm('改投会取消你原来那一票，确定投给这件作品吗？')) return
  }

  voteBusyId.value = item.id
  voteError.value = ''
  try {
    await voteActivityWork(activity.value.id, item.id)
    await Promise.all([refreshActivity(), loadSubmissions(true), loadRanking(true)])
    syncLightbox()
  } catch (err) {
    voteError.value = err.message
    toast(err.message || '投票失败', 'error')
  } finally {
    voteBusyId.value = null
  }
}

async function openLightbox(item, list = submissions.value, event) {
  if (lightboxItem.value || lightboxClosing.value) return
  lightboxOpening.value = true
  const trigger = event?.currentTarget || document.activeElement
  const inputSource = event && event.detail === 0 ? 'keyboard' : 'pointer'
  previousFocus = trigger
  lightboxSourceContainer = trigger?.closest?.('.podium-grid, .works-grid, .rank-rows') || null
  lightboxList.value = list || []
  lightboxItem.value = item
  lockMediaScroll()
  setBackgroundInert(true)
  await nextTick()
  lightboxClose.value?.focus()

  const sourceImage = trigger?.querySelector?.('img') || null
  const sourceFrame = trigger?.closest?.('.work-card, .podium-card, .rank-row') || trigger
  try {
    await morph.open({
      sourceImgEl: sourceImage,
      sourceFrameEl: sourceFrame,
      targetImgEl: lightboxImage.value,
      targetFrameEl: lightboxStage.value,
      backdropEl: lightboxRef.value,
      hideSourceFrame: true,
      contentEls: [lightboxStage.value],
      trigger: inputSource
    })
  } finally {
    lightboxOpening.value = false
  }
  if (lightboxItem.value && !lightboxClosing.value) drag.attach(lightboxFrame.value)
}

async function closeLightbox(inputSource = 'pointer') {
  if (!lightboxItem.value || lightboxClosing.value) return
  lightboxClosing.value = true
  lightboxOpening.value = false
  const item = lightboxItem.value
  const source = lightboxSourceContainer?.querySelector(`[data-work-id="${CSS.escape(String(item.id))}"]`)
    || previousFocus
  const sourceImage = source?.querySelector?.('img') || null
  const closing = morph.close({
    sourceImgEl: sourceImage,
    sourceFrameEl: source,
    targetImgEl: lightboxImage.value,
    targetFrameEl: lightboxStage.value,
    backdropEl: lightboxRef.value,
    hideSourceFrame: true,
    contentEls: [lightboxStage.value],
    trigger: inputSource
  })
  drag.reset()
  await closing

  lightboxItem.value = null
  lightboxList.value = []
  lightboxSourceContainer = null
  lightboxOpening.value = false
  lightboxClosing.value = false
  unlockMediaScroll()
  setBackgroundInert(false)
  nextTick(() => {
    if (previousFocus?.isConnected) previousFocus.focus()
    previousFocus = null
  })
}

function stepLightbox(delta) {
  if (!lightboxItem.value || lightboxOpening.value || lightboxClosing.value) return
  const list = lightboxList.value
  const index = list.findIndex((item) => item.id === lightboxItem.value.id)
  const next = index + delta
  if (index === -1 || next < 0 || next >= list.length) return
  lightboxItem.value = list[next]
}

function canStep(delta) {
  if (!lightboxItem.value || lightboxOpening.value || lightboxClosing.value) return false
  const index = lightboxList.value.findIndex((item) => item.id === lightboxItem.value.id)
  return index !== -1 && index + delta >= 0 && index + delta < lightboxList.value.length
}

function syncLightbox() {
  if (!lightboxItem.value) return
  const found = rankingTop.value.find((item) => item.id === lightboxItem.value.id)
    || submissions.value.find((item) => item.id === lightboxItem.value.id)
  if (found) lightboxItem.value = found
}

async function openSubmit(event) {
  if (!auth.isLoggedIn) {
    toast('请先登录', 'error')
    await router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  if (!isActive.value || activity.value?.mySubmissionId || submitOpen.value) return
  submitTriggerEl = event?.currentTarget || document.activeElement
  const inputSource = event && event.detail === 0 ? 'keyboard' : 'pointer'
  clearSubmit()
  submitOpen.value = true
  lockMediaScroll()
  setBackgroundInert(true)
  await nextTick()
  submitDialogRef.value?.querySelector('button')?.focus()
  await animateFromTrigger(submitTriggerEl, submitDialogRef.value, submitBackdropRef.value, {
    direction: 'in',
    trigger: inputSource
  })
}

async function closeSubmit(inputSource = 'pointer') {
  if (submitting.value || !submitOpen.value || submitClosing.value) return
  submitClosing.value = true
  await animateFromTrigger(submitTriggerEl, submitDialogRef.value, submitBackdropRef.value, {
    direction: 'out',
    trigger: inputSource
  })
  submitOpen.value = false
  submitClosing.value = false
  clearSubmit()
  unlockMediaScroll()
  setBackgroundInert(false)
  nextTick(() => {
    if (submitTriggerEl?.isConnected) submitTriggerEl.focus()
    submitTriggerEl = null
  })
}

function clearSubmit() {
  if (submitPreview.value) URL.revokeObjectURL(submitPreview.value)
  submitFile.value = null
  submitPreview.value = ''
  submitError.value = ''
  if (submitInput.value) submitInput.value.value = ''
}

function handleFile(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  try {
    validateImageFile(file)
  } catch (err) {
    submitError.value = err.message
    return
  }
  if (submitPreview.value) URL.revokeObjectURL(submitPreview.value)
  submitFile.value = file
  submitPreview.value = URL.createObjectURL(file)
  submitError.value = ''
}

async function submitWork() {
  submitError.value = ''
  if (!submitFile.value) {
    submitError.value = '请选择一张手绘图'
    return
  }
  submitting.value = true
  try {
    await submitActivityWork(activity.value.id, submitFile.value)
    submitOpen.value = false
    clearSubmit()
    toast('投稿成功，已加入活动投票池', 'success')
    await Promise.all([refreshActivity(), loadSubmissions(), loadRanking()])
  } catch (err) {
    submitError.value = err.message
  } finally {
    submitting.value = false
  }
}

function setBackgroundInert(inert) {
  const elements = [homeContent.value, document.querySelector('.site-header'), document.querySelector('.site-footer')]
  elements.filter(Boolean).forEach((element) => {
    if (inert) element.setAttribute('inert', '')
    else element.removeAttribute('inert')
  })
}

function handleKey(event) {
  if (event.key === 'Escape') {
    if (lightboxItem.value) closeLightbox('keyboard')
    else if (submitOpen.value) closeSubmit('keyboard')
    return
  }
  if (lightboxItem.value && event.key === 'ArrowLeft') stepLightbox(-1)
  if (lightboxItem.value && event.key === 'ArrowRight') stepLightbox(1)
}

watch(
  () => route.params.id,
  () => {
    activity.value = null
    submissions.value = []
    rankingTop.value = []
    keyword.value = ''
    activeKeyword.value = ''
    searchError.value = ''
    loadActivity()
  }
)

onMounted(() => {
  loadActivity()
  loadHistory()
  ticker = setInterval(() => {
    now.value = Date.now()
  }, 1000)
  window.addEventListener('keydown', handleKey)
})

onBeforeUnmount(() => {
  activityGate.invalidate()
  listGate.invalidate()
  rankGate.invalidate()
  morph.cancel()
  drag.detach()
  unlockMediaScroll()
  setBackgroundInert(false)
  if (ticker) clearInterval(ticker)
  if (submitPreview.value) URL.revokeObjectURL(submitPreview.value)
  window.removeEventListener('keydown', handleKey)
})
</script>

<template>
  <div ref="homeContent" class="home-hub">
    <div class="container">
      <!-- 加载中 -->
      <div v-if="loading" class="home-grid" aria-busy="true">
        <aside class="home-col-left">
          <div class="neu-panel side-card"><div class="skeleton" style="height: 210px"></div></div>
          <div class="neu-panel side-card"><div class="skeleton" style="height: 170px"></div></div>
        </aside>
        <div class="home-col-center">
          <div class="skeleton" style="height: 210px; border-radius: 22px"></div>
          <div class="neu-panel podium-panel"><div class="skeleton" style="height: 240px"></div></div>
        </div>
        <aside class="home-col-right">
          <div class="neu-panel side-card"><div class="skeleton" style="height: 170px"></div></div>
          <div class="neu-panel side-card"><div class="skeleton" style="height: 280px"></div></div>
        </aside>
      </div>

      <!-- 加载失败 -->
      <div v-else-if="error" class="state" role="alert">
        <span class="state__mark">!</span>
        <h3>活动数据加载失败</h3>
        <p>{{ error }}</p>
        <button type="button" class="btn btn--ghost btn--sm" @click="loadActivity">重新加载</button>
      </div>

      <!-- 有活动：三栏暗黑拟态活动排名与作品中心 -->
      <div v-else-if="activity" class="home-grid">
        <!-- 左侧栏：赛程 + 往期活动 + 规则 -->
        <aside class="home-col-left">
          <section class="neu-panel side-card">
            <div class="side-card__head">
              <h3 class="side-card__title">活动赛程</h3>
              <span class="live-badge" :class="`is-${status}`"><i></i>{{ statusLabel }}</span>
            </div>
            <ul class="schedule-list">
              <li class="schedule-item" :class="{ 'is-on': !isUpcoming }">
                <span class="schedule-dot"></span>
                <div>
                  <strong>开启投稿</strong>
                  <small>{{ formatDate(activity.startTime) }}</small>
                </div>
              </li>
              <li class="schedule-item" :class="{ 'is-on': isActive }">
                <span class="schedule-dot"></span>
                <div>
                  <strong>投稿投票同步</strong>
                  <small>边投边比 · 实时计票</small>
                </div>
              </li>
              <li class="schedule-item" :class="{ 'is-on': isEnded }">
                <span class="schedule-dot"></span>
                <div>
                  <strong>榜单定格公示</strong>
                  <small>{{ formatDate(activity.endTime) }}</small>
                </div>
              </li>
            </ul>
          </section>

          <section class="neu-panel side-card">
            <div class="side-card__head">
              <h3 class="side-card__title">往期活动</h3>
              <span class="side-card__sub">{{ historyItems.length }} 期</span>
            </div>
            <div v-if="historyItems.length" class="history-items">
              <RouterLink
                v-for="item in historyItems"
                :key="item.id"
                :to="`/activity/${item.id}`"
                class="history-row"
              >
                <span class="history-row__thumb">
                  <img v-if="item.coverUrl" :src="item.coverUrl" alt="" loading="lazy" />
                  <span v-else class="history-row__fallback">祭</span>
                </span>
                <span class="history-row__meta">
                  <strong>{{ item.title }}</strong>
                  <small>{{ formatDate(item.endTime) }} 截止</small>
                </span>
              </RouterLink>
            </div>
            <p v-else class="side-empty">暂无更多往期活动</p>
          </section>

          <section class="neu-panel side-card">
            <div class="side-card__head">
              <h3 class="side-card__title">参赛规则</h3>
            </div>
            <div class="rule-box">
              {{ activity.ruleText || '每人全活动拥有 1 票，不能给自己的作品投票；每个账号每个活动限投稿 1 张原创手绘；截止后榜单定格。' }}
            </div>
          </section>
        </aside>

        <!-- 中央主栏：活动主视觉 + 领奖台 TOP 3 + 参赛作品流 -->
        <div class="home-col-center">
          <section
            class="activity-hero"
            :style="transitionState.activeActivityId === String(activity.id) ? { viewTransitionName: 'activity-hero-shared' } : undefined"
          >
            <img
              v-if="activity.coverUrl && !coverBroken"
              :src="activity.coverUrl"
              :alt="activity.title"
              class="activity-hero__bg"
              :style="transitionState.activeActivityId === String(activity.id) ? { viewTransitionName: 'activity-cover-shared' } : undefined"
              @error="coverBroken = true"
            />
            <div class="activity-hero__veil"></div>

            <div class="activity-hero__top">
              <div class="hero-tags">
                <span class="tag-pill" :class="isActive ? 'tag-pill--green' : isEnded ? 'tag-pill--gold' : 'tag-pill--amber'">
                  ● {{ statusLabel }}
                </span>
                <span v-if="activity.category" class="tag-pill tag-pill--gold">{{ activity.category }}</span>
              </div>
              <div v-if="!isEnded" class="countdown-pill">
                <span>{{ countdownLabel }}</span>
                <strong>{{ countdownText }}</strong>
              </div>
            </div>

            <div class="activity-hero__title-wrap">
              <h1
                class="activity-hero__title"
                :style="transitionState.activeActivityId === String(activity.id) ? { viewTransitionName: 'activity-title-shared' } : undefined"
              >{{ activity.title }}</h1>
              <p v-if="activity.theme" class="activity-hero__theme">{{ activity.theme }}</p>
            </div>

            <div class="activity-hero__bot">
              <div class="hero-counts tabular">
                <span><strong>{{ activity.submissionCount || 0 }}</strong> 件参赛作品</span>
                <span><strong>{{ activity.voteCount || 0 }}</strong> 人已投票</span>
              </div>
              <div class="activity-hero__actions">
                <button
                  type="button"
                  class="gold-pill"
                  :disabled="!isActive || Boolean(activity.mySubmissionId)"
                  @click="openSubmit"
                >
                  <template v-if="activity.mySubmissionId">已投稿 1 / 1</template>
                  <template v-else-if="isEnded">活动已结束</template>
                  <template v-else-if="isUpcoming">活动未开始</template>
                  <template v-else>+ 我要投稿</template>
                </button>
                <a class="frost-pill" href="#home-works">浏览作品 ↓</a>
              </div>
            </div>
          </section>

          <!-- 领奖台 · TOP 3 -->
          <section class="neu-panel podium-panel">
            <div class="section-head-row">
              <h2>
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#ecd096" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="M6 9H4.5a2.5 2.5 0 0 1 0-5H6" />
                  <path d="M18 9h1.5a2.5 2.5 0 0 0 0-5H18" />
                  <path d="M4 22h16" />
                  <path d="M10 14.66V17c0 .55-.47.98-.97 1.21C7.85 18.75 7 20.24 7 22" />
                  <path d="M14 14.66V17c0 .55.47.98.97 1.21C16.15 18.75 17 20.24 17 22" />
                  <path d="M18 2H6v7a6 6 0 0 0 12 0V2Z" />
                </svg>
                领奖台 · 当前前三
              </h2>
              <span class="section-head-row__hint">同票按投稿时间先后排序 · 点击可查看大图与投票</span>
            </div>

            <div v-if="podiumItems.length" ref="podiumGridRef" class="podium-grid" :class="`podium-grid--${podiumItems.length}`">
              <article
                v-for="entry in podiumItems"
                :key="entry.id"
                class="podium-card"
                :class="{ 'is-first': entry.rank === 1 }"
                :data-work-id="entry.id"
                :data-flip-key="entry.id"
              >
                <span class="podium-rank">{{ entry.rank === 1 ? '♛ NO.1' : `NO.${entry.rank}` }}</span>
                <button
                  type="button"
                  class="podium-thumb"
                  :disabled="Boolean(broken[`p${entry.id}`])"
                  :aria-label="`查看第 ${entry.rank} 名作品大图`"
                  @click="openLightbox(entry, rankingTop, $event)"
                >
                  <img
                    v-if="!broken[`p${entry.id}`]"
                    :src="entry.url"
                    :alt="`第 ${entry.rank} 名`"
                    loading="lazy"
                    @error="broken[`p${entry.id}`] = true"
                  />
                  <span v-else class="work-fallback">图片暂时无法显示</span>
                </button>
                <div class="podium-foot">
                  <div class="podium-author">
                    <img v-if="entry.avatar" :src="entry.avatar" alt="" class="mini-av-img" />
                    <span v-else class="mini-av" :style="{ background: avatarColor(entry.id) }">
                      {{ (entry.nickname || '漫').slice(0, 1) }}
                    </span>
                    <span>{{ entry.nickname }}</span>
                  </div>
                  <span class="podium-votes tabular">{{ entry.voteCount || 0 }} 票</span>
                </div>
              </article>
            </div>
            <p v-else class="panel-empty">还没有作品得票，投票开始后领奖台会亮起来。</p>
          </section>

          <!-- 全部参赛作品 -->
          <section id="home-works" ref="worksTopRef" class="works-section">
            <div class="works-toolbar">
              <div ref="sortGroupRef" class="seg-group" role="group" aria-label="作品排序">
                <button
                  v-for="option in SORT_OPTIONS"
                  :key="option.value"
                  type="button"
                  class="seg-btn"
                  :class="{ 'is-active': sort === option.value }"
                  :aria-pressed="sort === option.value"
                  @click="selectSort(option.value)"
                >
                  {{ option.label }}
                </button>
              </div>

              <form class="works-search-row" @submit.prevent="applySearch">
                <div class="search-well">
                  <input
                    v-model="keyword"
                    type="search"
                    inputmode="numeric"
                    placeholder="按编号搜索，如 0003..."
                    aria-label="按作品编号精确搜索"
                  />
                </div>
                <button type="submit" class="neu-orb" aria-label="搜索">
                  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
                    <circle cx="11" cy="11" r="7" />
                    <path d="m20 20-3.5-3.5" />
                  </svg>
                </button>
                <button v-if="searching" type="button" class="neu-orb" aria-label="清空搜索" @click="clearSearch">×</button>
              </form>
            </div>

            <p v-if="searchError" class="error-text" role="alert">{{ searchError }}</p>
            <p v-else-if="searching" class="search-hint">正在查看编号 NO.{{ workNo(activeKeyword) }} 的搜索结果</p>
            <p v-if="voteError" class="error-text" role="alert">{{ voteError }}</p>

            <div v-if="listLoading" class="works-grid" aria-label="加载中">
              <div v-for="n in 4" :key="n" class="work-card">
                <div class="skeleton" style="aspect-ratio: 4 / 3"></div>
                <div class="skeleton" style="height: 22px; width: 62%"></div>
              </div>
            </div>

            <div v-else-if="listError" class="state">
              <span class="state__mark">!</span>
              <h3>作品加载失败</h3>
              <p>{{ listError }}</p>
              <button type="button" class="btn btn--ghost btn--sm" @click="loadSubmissions">重新加载</button>
            </div>

            <div v-else-if="submissions.length" ref="worksGridRef" class="works-grid">
              <article
                v-for="(item, index) in submissions"
                :key="item.id"
                class="work-card list-land-item"
                :style="landStyle(index)"
                :data-work-id="item.id"
                :data-flip-key="item.id"
              >
                <div class="work-card__head">
                  <div class="work-card__author">
                    <img v-if="item.avatar" :src="item.avatar" alt="" class="mini-av-img is-md" />
                    <span v-else class="mini-av is-md" :style="{ background: avatarColor(item.id) }">
                      {{ (item.nickname || '漫').slice(0, 1) }}
                    </span>
                    <div class="work-card__author-text">
                      <strong>{{ item.nickname }}</strong>
                      <small>NO.{{ workNo(item.id) }} · {{ item.category || '手绘' }}</small>
                    </div>
                  </div>
                  <span class="tag-pill" :class="item.votedByMe ? 'tag-pill--gold' : 'tag-pill--blue'">
                    {{ item.votedByMe ? '已支持' : (item.category || '参赛') }}
                  </span>
                </div>

                <button
                  type="button"
                  class="work-card__media"
                  :disabled="Boolean(broken[item.id])"
                  :aria-label="`查看 NO.${workNo(item.id)} 大图`"
                  @click="openLightbox(item, submissions, $event)"
                >
                  <span class="work-card__no">NO.{{ workNo(item.id) }}</span>
                  <img
                    v-if="!broken[item.id]"
                    :src="item.url"
                    :alt="`${item.nickname} 的作品`"
                    loading="lazy"
                    @error="broken[item.id] = true"
                  />
                  <span v-else class="work-fallback">图片无法显示</span>
                </button>

                <div class="work-card__dock">
                  <span class="vote-inset tabular">票数 <strong>{{ item.voteCount || 0 }}</strong></span>
                  <button
                    type="button"
                    class="vote-action"
                    :class="{ 'is-voted': item.votedByMe }"
                    :aria-pressed="Boolean(item.votedByMe)"
                    :disabled="!isActive || item.mine || voteBusyId === item.id"
                    @click="vote(item)"
                  >
                    <template v-if="item.mine">我的作品</template>
                    <template v-else-if="!isActive">已结束</template>
                    <template v-else-if="item.votedByMe">✓ 已投 · 取消</template>
                    <template v-else-if="voteBusyId === item.id">处理中…</template>
                    <template v-else>★ 投票</template>
                  </button>
                </div>
              </article>
            </div>

            <div v-else class="state">
              <span class="state__mark">{{ searching ? '?' : '＋' }}</span>
              <h3>{{ searching ? `没有找到 NO.${workNo(activeKeyword)}` : '还没有参赛作品' }}</h3>
              <p v-if="searching">请核对编号后重试，或清除搜索查看全部作品。</p>
              <p v-else>{{ isActive ? '来投出第一张手绘作品，开启本期活动榜单。' : '这一期暂未收集到参赛作品。' }}</p>
              <button v-if="searching" type="button" class="btn btn--ghost btn--sm" @click="clearSearch">清除搜索</button>
            </div>

            <nav v-if="totalPages > 1 && !searching" class="pager" aria-label="作品分页">
              <button type="button" class="btn btn--ghost btn--sm" :disabled="pageNum <= 1" @click="changePage(-1)">上一页</button>
              <span class="tabular">{{ pageNum }} / {{ totalPages }}</span>
              <button type="button" class="btn btn--ghost btn--sm" :disabled="pageNum >= totalPages" @click="changePage(1)">下一页</button>
            </nav>
          </section>
        </div>

        <!-- 右侧栏：活动实时数据 + 实时人气榜 + 3D 漫画直达 -->
        <aside class="home-col-right">
          <section class="neu-panel side-card">
            <div class="side-card__head">
              <h3 class="side-card__title">活动今日</h3>
              <span class="live-badge"><i></i>实时</span>
            </div>
            <div class="neu-well telemetry-hero">
              <div>
                <div class="telemetry-hero__lbl">累计有效投票</div>
                <div class="telemetry-hero__num tabular">{{ (activity.voteCount || 0).toLocaleString() }}</div>
              </div>
              <span class="telemetry-delta">{{ statusLabel }}</span>
            </div>
            <div class="telemetry-grid3">
              <div class="neu-well telemetry-tile">
                <b class="tabular">{{ activity.submissionCount || 0 }}</b>
                <span>参赛作品</span>
              </div>
              <div class="neu-well telemetry-tile">
                <b class="tabular">{{ activity.mySubmissionId ? '已投' : '0/1' }}</b>
                <span>我的投稿</span>
              </div>
              <div class="neu-well telemetry-tile">
                <b class="tabular">{{ myVoteStatusShort }}</b>
                <span>我的余票</span>
              </div>
            </div>
          </section>

          <section class="neu-panel side-card">
            <div class="side-card__head">
              <h3 class="side-card__title">实时人气榜</h3>
              <span class="side-card__sub">TOP 6</span>
            </div>
            <div v-if="rankingTop.length" ref="rankRowsRef" class="rank-rows">
              <div
                v-for="(item, index) in rankingTop"
                :key="item.id"
                class="rank-row"
                :data-work-id="item.id"
                :data-flip-key="item.id"
              >
                <div class="rank-row__l" role="button" tabindex="0" @click="openLightbox(item, rankingTop, $event)">
                  <span class="rank-no" :class="index < 3 ? `is-${index + 1}` : ''">{{ index + 1 }}</span>
                  <span class="rank-thumb">
                    <img v-if="!broken[`r${item.id}`]" :src="item.url" alt="" loading="lazy" @error="broken[`r${item.id}`] = true" />
                  </span>
                  <div class="rank-meta">
                    <strong>NO.{{ workNo(item.id) }} · {{ item.nickname }}</strong>
                    <small class="tabular">{{ item.voteCount || 0 }} 票</small>
                  </div>
                </div>
                <button
                  type="button"
                  class="rank-vote-mini"
                  :class="{ 'is-voted': item.votedByMe }"
                  :disabled="!isActive || item.mine || voteBusyId === item.id"
                  @click.stop="vote(item)"
                >
                  {{ item.mine ? '我的' : item.votedByMe ? '已投' : '投票' }}
                </button>
              </div>
            </div>
            <p v-else class="side-empty">榜单等待首张作品上榜</p>
          </section>

          <section class="neu-panel quick-manga-card">
            <h3>3D 站内漫画书架</h3>
            <p>全新立体精装单行本展台已上线，支持 3D 翻看书脊与平滑滑动切换。</p>
            <RouterLink to="/comics" class="gold-pill" style="width: 100%">前往漫画展台 →</RouterLink>
          </section>
        </aside>
      </div>

      <!-- 无活动兜底：保留往期活动入口 + 站内最新漫画/图片/手绘精选 -->
      <div v-else class="fallback-hub">
        <section class="neu-panel fallback-hero">
          <span class="tag-pill tag-pill--gold">活动预告</span>
          <h1>当前暂无进行中的手绘活动</h1>
          <p>新一期手绘创作赏上线后，实时榜单与投票通道会第一时间出现在这里。你也可以先探索 3D 漫画书架或往期活动归档。</p>
          <div class="fallback-hero__acts">
            <RouterLink to="/comics" class="gold-pill">浏览 3D 漫画书架 →</RouterLink>
            <RouterLink to="/freehand" class="frost-pill">去看手绘图</RouterLink>
            <RouterLink to="/images" class="frost-pill">去看图片库</RouterLink>
          </div>
        </section>

        <section v-if="historyItems.length" class="neu-panel side-card">
          <div class="section-head-row">
            <h2>往期活动回顾</h2>
            <span class="section-head-row__hint">点击进入往期榜单与作品归档</span>
          </div>
          <div class="history-grid">
            <RouterLink v-for="item in historyItems" :key="item.id" :to="`/activity/${item.id}`" class="history-row">
              <span class="history-row__thumb">
                <img v-if="item.coverUrl" :src="item.coverUrl" alt="" loading="lazy" />
                <span v-else class="history-row__fallback">祭</span>
              </span>
              <span class="history-row__meta">
                <strong>{{ item.title }}</strong>
                <small>{{ formatDate(item.endTime) }} 截止</small>
              </span>
            </RouterLink>
          </div>
        </section>

        <section v-if="spotlightComics.length" class="neu-panel side-card">
          <div class="section-head-row">
            <h2>站内漫画精选</h2>
            <RouterLink to="/comics" class="section-link">进入 3D 书架 →</RouterLink>
          </div>
          <div class="spotlight-comics">
            <RouterLink v-for="comic in spotlightComics" :key="comic.id" :to="`/comic/${comic.id}`" class="spot-comic">
              <img v-if="comic.cover" :src="comic.cover" :alt="comic.title" loading="lazy" />
              <span v-else class="spot-comic__empty">{{ (comic.title || '漫').slice(0, 1) }}</span>
              <strong>{{ comic.title }}</strong>
              <small>{{ comic.totalChapters || 0 }} 话</small>
            </RouterLink>
          </div>
        </section>

        <section v-if="spotlightMedia.length" class="neu-panel side-card">
          <div class="section-head-row">
            <h2>站内画廊最新作品</h2>
            <RouterLink to="/images" class="section-link">查看全部 →</RouterLink>
          </div>
          <div class="spotlight-media">
            <RouterLink v-for="item in spotlightMedia" :key="`${item._kind}-${item.id}`" :to="item._to" class="spot-media">
              <img :src="item.url" :alt="item.category || item._kind" loading="lazy" />
              <span class="spot-media__tag">{{ item._kind }}</span>
            </RouterLink>
          </div>
        </section>
      </div>
    </div>

    <!-- 作品详情大图 Lightbox -->
    <Teleport to="body">
      <div
        v-if="lightboxItem"
        ref="lightboxRef"
        class="lightbox"
        role="dialog"
        aria-modal="true"
        :aria-label="`作品 NO.${workNo(lightboxItem.id)} 大图`"
        @click.self="closeLightbox"
      >
        <div ref="lightboxStage" class="lightbox__card">
          <header class="lightbox__head">
            <h3>活动参赛作品 · NO.{{ workNo(lightboxItem.id) }}</h3>
            <button ref="lightboxClose" type="button" class="neu-orb" aria-label="关闭大图" @click="closeLightbox">×</button>
          </header>

          <div class="lightbox__grid">
            <div ref="lightboxFrame" class="lightbox__media">
              <button
                type="button"
                class="lightbox__nav"
                :disabled="!canStep(-1)"
                aria-label="上一张"
                @click="stepLightbox(-1)"
              >‹</button>
              <img
                ref="lightboxImage"
                :src="lightboxItem.url"
                :alt="`${lightboxItem.nickname} 的作品`"
                draggable="false"
              />
              <button
                type="button"
                class="lightbox__nav"
                :disabled="!canStep(1)"
                aria-label="下一张"
                @click="stepLightbox(1)"
              >›</button>
            </div>

            <div class="lightbox__info">
              <span class="tag-pill tag-pill--gold" style="align-self: flex-start">{{ lightboxItem.category || '手绘' }}</span>
              <h4>NO.{{ workNo(lightboxItem.id) }}</h4>

              <div class="lightbox__author">
                <img v-if="lightboxItem.avatar" :src="lightboxItem.avatar" alt="" class="mini-av-img is-md" />
                <span v-else class="mini-av is-md" :style="{ background: avatarColor(lightboxItem.id) }">
                  {{ (lightboxItem.nickname || '漫').slice(0, 1) }}
                </span>
                <div>
                  <strong>{{ lightboxItem.nickname }}</strong>
                  <small>参赛作者</small>
                </div>
              </div>

              <div class="neu-well lightbox__votes">
                <span>当前实时票数</span>
                <strong class="tabular">{{ lightboxItem.voteCount || 0 }} 票</strong>
              </div>

              <button
                type="button"
                class="vote-action lightbox__vote-btn"
                :class="{ 'is-voted': lightboxItem.votedByMe }"
                :aria-pressed="Boolean(lightboxItem.votedByMe)"
                :disabled="!isActive || lightboxItem.mine || voteBusyId === lightboxItem.id"
                @click="vote(lightboxItem)"
              >
                <template v-if="lightboxItem.mine">我的作品</template>
                <template v-else-if="!isActive">活动已结束</template>
                <template v-else-if="lightboxItem.votedByMe">✓ 已投 · 点击取消</template>
                <template v-else-if="voteBusyId === lightboxItem.id">处理中…</template>
                <template v-else>★ 投给这件作品</template>
              </button>
            </div>
          </div>
        </div>
      </div>

      <!-- 投稿弹窗 -->
      <div v-if="submitOpen" ref="submitBackdropRef" class="submit-modal" role="dialog" aria-modal="true" aria-label="活动投稿" @click.self="closeSubmit()">
        <div ref="submitDialogRef" class="neu-panel submit-card">
          <header class="submit-card__head">
            <h2>投稿参赛 · {{ activity?.title }}</h2>
            <button type="button" class="neu-orb" aria-label="关闭" @click="closeSubmit()">×</button>
          </header>

          <form class="submit-form" @submit.prevent="submitWork">
            <button type="button" class="submit-picker" @click="submitInput?.click()">
              <span v-if="submitPreview" class="submit-picker__preview">
                <img :src="submitPreview" alt="待投稿作品预览" />
              </span>
              <span v-else>
                <strong>点击选择一张手绘图</strong>
                <small>jpg / jpeg / png / webp，单张 10MB 以内</small>
              </span>
            </button>
            <input
              ref="submitInput"
              type="file"
              class="sr-only"
              tabindex="-1"
              accept=".jpg,.jpeg,.png,.webp,image/jpeg,image/png,image/webp"
              @change="handleFile"
            />

            <div class="neu-well submit-category">
              <span>本期活动类别</span>
              <strong>{{ activity?.category || '手绘' }}</strong>
            </div>

            <p class="hint">每个账号每个活动限投稿 1 张，投稿后作品会同步展示于手绘区与活动投票池。</p>
            <p v-if="submitError" class="error-text" role="alert">{{ submitError }}</p>

            <div class="submit-actions">
              <button type="button" class="btn btn--ghost btn--sm" :disabled="submitting" @click="closeSubmit()">取消</button>
              <button type="submit" class="gold-pill" :disabled="submitting">
                {{ submitting ? '投稿中…' : '+ 确认投稿 +' }}
              </button>
            </div>
          </form>
        </div>
      </div>
    </Teleport>
  </div>
</template>

<style scoped>
.home-hub {
  padding-bottom: 16px;
}

.home-grid {
  display: grid;
  grid-template-columns: 248px minmax(0, 1fr) 312px;
  gap: 22px;
  align-items: start;
}

.home-col-left,
.home-col-right {
  position: sticky;
  top: calc(var(--header-h) + 12px);
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.home-col-center {
  display: flex;
  flex-direction: column;
  gap: 20px;
  min-width: 0;
}

/* 通用侧边卡片 */
.side-card {
  padding: 16px 18px;
}

.side-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}

.side-card__title {
  font-size: 14px;
  font-weight: 600;
  color: var(--ink);
}

.side-card__sub {
  font-size: 11px;
  color: var(--muted);
}

.side-empty {
  font-size: 12px;
  color: var(--muted);
  text-align: center;
  padding: 12px 0;
}

/* 实时绿点徽章 */
.live-badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 11.5px;
  font-weight: 500;
  color: var(--green-soft);
}

.live-badge i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--green);
  box-shadow: 0 0 8px rgba(34, 197, 94, 0.72);
  animation: liveBlink 1.1s alternate infinite ease-in-out;
}

.live-badge.is-ended {
  color: var(--gold-bright);
}

.live-badge.is-ended i {
  background: var(--gold);
  box-shadow: none;
  animation: none;
}

@keyframes liveBlink {
  0% { opacity: 1; }
  100% { opacity: 0.3; }
}

/* 赛程列表 */
.schedule-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: grid;
  gap: 10px;
}

.schedule-item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 9px 11px;
  border-radius: 13px;
  background: rgba(255, 255, 255, 0.025);
  border: 1px solid rgba(255, 255, 255, 0.05);
}

.schedule-item.is-on {
  background: var(--well);
  border-color: rgba(216, 191, 140, 0.28);
  box-shadow: var(--shadow-inset-sm);
}

.schedule-dot {
  width: 8px;
  height: 8px;
  margin-top: 6px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.24);
  flex: none;
}

.schedule-item.is-on .schedule-dot {
  background: var(--gold-bright);
  box-shadow: 0 0 8px rgba(216, 191, 140, 0.7);
}

.schedule-item strong {
  display: block;
  font-size: 12.5px;
  font-weight: 600;
}

.schedule-item small {
  display: block;
  font-size: 11px;
  color: var(--muted);
  margin-top: 2px;
  font-variant-numeric: tabular-nums;
}

/* 往期活动 */
.history-items {
  display: grid;
  gap: 9px;
}

.history-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 12px;
}

.history-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  border-radius: 13px;
  border: 1px solid rgba(255, 255, 255, 0.06);
  background: rgba(255, 255, 255, 0.025);
  transition: background-color 160ms ease, border-color 160ms ease;
}

.history-row:hover {
  background: rgba(255, 255, 255, 0.06);
  border-color: rgba(216, 191, 140, 0.3);
}

.history-row__thumb {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  overflow: hidden;
  flex: none;
  border: 1px solid rgba(255, 255, 255, 0.14);
  background: var(--well);
  display: grid;
  place-items: center;
}

.history-row__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.history-row__fallback {
  font-size: 15px;
  font-weight: 600;
  color: var(--gold-bright);
}

.history-row__meta {
  min-width: 0;
  flex: 1;
}

.history-row__meta strong {
  display: block;
  font-size: 12.5px;
  font-weight: 500;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.history-row__meta small {
  display: block;
  font-size: 10.8px;
  color: var(--muted);
  margin-top: 2px;
}

.rule-box {
  padding: 12px 13px;
  border-radius: 14px;
  border: 1px dashed var(--line-dashed);
  background: rgba(27, 27, 28, 0.45);
  font-size: 12px;
  line-height: 1.65;
  color: var(--ink-2);
}

/* 活动主视觉 Banner */
.activity-hero {
  position: relative;
  border-radius: 22px;
  overflow: hidden;
  min-height: 206px;
  border: 1px solid rgba(255, 255, 255, 0.14);
  box-shadow: var(--shadow-raised);
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 20px 24px;
  background:
    radial-gradient(circle at 82% 24%, rgba(236, 208, 150, 0.2), transparent 54%),
    linear-gradient(135deg, #272530, #1f2026 60%, #3a3028);
}

.activity-hero__bg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  z-index: 0;
  filter: brightness(0.72) saturate(1.06);
}

.activity-hero__veil {
  position: absolute;
  inset: 0;
  z-index: 1;
  background:
    radial-gradient(circle at 82% 24%, rgba(236, 208, 150, 0.18), transparent 52%),
    linear-gradient(90deg, rgba(20, 19, 20, 0.9) 0%, rgba(20, 19, 20, 0.62) 58%, rgba(20, 19, 20, 0.34) 100%);
}

.activity-hero__top,
.activity-hero__bot {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.hero-tags {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.activity-hero__title-wrap {
  position: relative;
  z-index: 2;
  margin: 14px 0;
}

.activity-hero__title {
  font-size: 25px;
  line-height: 1.25;
  font-weight: 600;
  color: #ffffff;
  text-shadow: 0 2px 14px rgba(0, 0, 0, 0.45);
}

.activity-hero__theme {
  margin-top: 6px;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.82);
}

.countdown-pill {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 5px 13px;
  border-radius: 999px;
  background: rgba(0, 0, 0, 0.56);
  backdrop-filter: blur(14px);
  border: 1px solid rgba(255, 255, 255, 0.2);
  font-size: 12px;
  color: var(--ink-2);
  font-variant-numeric: tabular-nums;
}

.countdown-pill strong {
  color: var(--gold-bright);
  font-family: var(--font-mono);
  font-weight: 500;
}

.hero-counts {
  display: flex;
  gap: 14px;
  font-size: 12.5px;
  color: rgba(255, 255, 255, 0.82);
}

.hero-counts strong {
  color: #ffffff;
}

.activity-hero__actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

/* 语义胶囊与香槟金按钮 */
.tag-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 10px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 500;
  border: 1px solid transparent;
  white-space: nowrap;
}

.tag-pill--green { color: var(--green-soft); background: rgba(34, 197, 94, 0.16); border-color: rgba(34, 197, 94, 0.34); }
.tag-pill--amber { color: var(--amber); background: rgba(245, 160, 74, 0.14); border-color: rgba(245, 160, 74, 0.32); }
.tag-pill--gold { color: var(--gold-bright); background: rgba(216, 191, 140, 0.14); border-color: rgba(216, 191, 140, 0.36); }
.tag-pill--blue { color: var(--blue); background: rgba(127, 179, 255, 0.14); border-color: rgba(127, 179, 255, 0.3); }

.gold-pill {
  position: relative;
  overflow: hidden;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 8px 16px;
  border-radius: 999px;
  border: 1px solid var(--gold);
  background: radial-gradient(circle at 50% 55%, rgba(255, 206, 122, 0.16), rgba(46, 40, 30, 0.94));
  color: var(--gold-bright);
  font-size: 12.5px;
  font-weight: 500;
  white-space: nowrap;
  transition: border-color 180ms ease, transform 140ms ease, filter 160ms ease;
}

.gold-pill:hover:not(:disabled) {
  border-color: #f4ddb0;
  filter: brightness(1.08);
}

.gold-pill:disabled {
  opacity: 0.48;
  cursor: not-allowed;
}

.frost-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 16px;
  border-radius: 999px;
  background: rgba(0, 0, 0, 0.56);
  backdrop-filter: blur(14px);
  border: 1px solid rgba(255, 255, 255, 0.28);
  color: #ffffff;
  font-size: 12.5px;
  font-weight: 500;
  white-space: nowrap;
  transition: background-color 160ms ease, border-color 160ms ease;
}

.frost-pill:hover {
  background: rgba(255, 255, 255, 0.15);
  border-color: rgba(255, 255, 255, 0.6);
}

/* 领奖台 TOP 3 */
.podium-panel {
  padding: 18px 20px 20px;
}

.section-head-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.section-head-row h2 {
  font-size: 16px;
  font-weight: 600;
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.section-head-row__hint {
  font-size: 11.5px;
  color: var(--muted);
}

.podium-grid {
  display: grid;
  grid-template-columns: 1fr 1.16fr 1fr;
  gap: 16px;
  align-items: end;
}

.podium-grid--1 {
  grid-template-columns: minmax(0, 320px);
  justify-content: center;
}

.podium-grid--2 {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.podium-card {
  position: relative;
  border-radius: 18px;
  padding: 12px;
  background: var(--ground);
  border: 1px solid rgba(255, 255, 255, 0.08);
  box-shadow: var(--shadow-raised);
  transition: transform 220ms var(--motion-ease-morph), border-color 180ms ease;
}

.podium-card:hover {
  transform: translateY(-4px);
  border-color: rgba(255, 255, 255, 0.2);
}

.podium-card.is-first {
  background:
    radial-gradient(circle at 50% 0%, rgba(216, 191, 140, 0.14), transparent 62%),
    var(--ground);
  border-color: rgba(216, 191, 140, 0.45);
  box-shadow: 0 12px 28px rgba(0, 0, 0, 0.36), var(--shadow-raised);
}

.podium-rank {
  position: absolute;
  top: 18px;
  left: 18px;
  z-index: 2;
  padding: 3px 10px;
  border-radius: 999px;
  background: rgba(0, 0, 0, 0.66);
  backdrop-filter: blur(12px);
  border: 1px solid rgba(255, 255, 255, 0.22);
  font-size: 11.5px;
  font-weight: 700;
  color: var(--ink);
}

.podium-card.is-first .podium-rank {
  border-color: var(--gold);
  color: var(--gold-bright);
}

.podium-thumb {
  display: block;
  width: 100%;
  padding: 0;
  border-radius: 13px;
  overflow: hidden;
  aspect-ratio: 4 / 3;
  background: var(--well);
  border: 1px solid rgba(255, 255, 255, 0.1);
}

.podium-card.is-first .podium-thumb {
  aspect-ratio: 16 / 13;
}

.podium-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 340ms var(--motion-ease-morph);
}

.podium-card:hover .podium-thumb img {
  transform: scale(1.04);
}

.podium-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: 10px;
}

.podium-author {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
}

.podium-author span:last-child {
  font-size: 12.5px;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.podium-votes {
  font-size: 12.5px;
  font-weight: 700;
  color: var(--gold-bright);
  white-space: nowrap;
}

.panel-empty {
  text-align: center;
  padding: 20px 0 8px;
  font-size: 13px;
  color: var(--muted);
}

.mini-av,
.mini-av-img {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  flex: none;
  border: 1.5px solid rgba(255, 255, 255, 0.45);
  object-fit: cover;
}

.mini-av {
  display: grid;
  place-items: center;
  font-size: 10.5px;
  font-weight: 700;
  color: #ffffff;
}

.mini-av.is-md,
.mini-av-img.is-md {
  width: 32px;
  height: 32px;
  font-size: 12px;
}

/* 作品筛选与虚线卡片区 */
.works-section {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.works-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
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
  padding: 7px 14px;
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

.works-search-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 1;
  max-width: 320px;
  min-width: 180px;
}

.search-well {
  flex: 1;
  display: flex;
  align-items: center;
  height: 38px;
  padding: 0 14px;
  border-radius: 999px;
  background: var(--well);
  border: 1px solid rgba(255, 255, 255, 0.06);
  box-shadow: var(--shadow-inset);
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

.search-hint {
  font-size: 12px;
  color: var(--gold-bright);
}

.works-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.work-card {
  background: var(--ground);
  border: 1px dashed var(--line-dashed);
  border-radius: 20px;
  padding: 14px;
  box-shadow: var(--shadow-raised);
  display: flex;
  flex-direction: column;
  gap: 11px;
  transition: border-color 180ms ease, transform 220ms var(--motion-ease-morph);
}

.work-card:hover {
  border-color: rgba(216, 191, 140, 0.42);
  transform: translateY(-2px);
}

.work-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.work-card__author {
  display: flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
}

.work-card__author-text {
  min-width: 0;
}

.work-card__author-text strong {
  display: block;
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.work-card__author-text small {
  display: block;
  font-size: 11px;
  color: var(--muted);
  font-family: var(--font-mono);
}

.work-card__media {
  position: relative;
  display: block;
  width: 100%;
  padding: 0;
  border: 1px solid rgba(255, 255, 255, 0.14);
  border-radius: 14px;
  overflow: hidden;
  aspect-ratio: 4 / 3;
  background: var(--well);
  box-shadow: 0 8px 18px rgba(0, 0, 0, 0.36);
}

.work-card__media img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 340ms var(--motion-ease-morph);
}

.work-card:hover .work-card__media img {
  transform: scale(1.03);
}

.work-card__no {
  position: absolute;
  top: 10px;
  left: 10px;
  padding: 3px 9px;
  border-radius: 999px;
  background: rgba(0, 0, 0, 0.62);
  backdrop-filter: blur(12px);
  border: 1px solid rgba(255, 255, 255, 0.22);
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: #ffffff;
}

.work-fallback {
  display: grid;
  place-items: center;
  width: 100%;
  height: 100%;
  font-size: 12px;
  color: var(--muted);
}

.work-card__dock {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: auto;
}

.vote-inset {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 5px 12px;
  border-radius: 999px;
  background: var(--well);
  box-shadow: var(--shadow-inset-sm);
  font-size: 12px;
  color: var(--ink-2);
}

.vote-inset strong {
  color: var(--gold-bright);
  font-weight: 600;
}

.vote-action {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  padding: 7px 14px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.12);
  background: var(--surface-card);
  color: var(--ink);
  font-size: 12px;
  font-weight: 500;
  box-shadow: var(--shadow-orb);
  transition: all 160ms ease;
}

.vote-action:hover:not(:disabled) {
  border-color: rgba(216, 191, 140, 0.56);
  color: var(--gold-bright);
}

.vote-action.is-voted {
  border-color: var(--gold);
  background: radial-gradient(circle at 50% 55%, rgba(255, 206, 122, 0.18), rgba(46, 40, 30, 0.94));
  color: var(--gold-bright);
  box-shadow: var(--shadow-inset-sm);
}

.vote-action:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
  margin-top: 8px;
  font-size: 12.5px;
  color: var(--muted);
}

/* 右侧统计与人气榜 */
.telemetry-hero {
  padding: 13px 15px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.telemetry-hero__lbl {
  font-size: 11px;
  color: var(--muted);
}

.telemetry-hero__num {
  font-size: 26px;
  font-weight: 700;
  line-height: 1.15;
}

.telemetry-delta {
  font-size: 11px;
  font-weight: 500;
  color: var(--green-soft);
  background: rgba(34, 197, 94, 0.12);
  padding: 4px 9px;
  border-radius: 999px;
  border: 1px solid rgba(34, 197, 94, 0.25);
}

.telemetry-grid3 {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
}

.telemetry-tile {
  padding: 10px;
  border-radius: 12px;
}

.telemetry-tile b {
  display: block;
  font-size: 14px;
  font-weight: 600;
}

.telemetry-tile span {
  font-size: 10.5px;
  color: var(--muted);
}

.rank-rows {
  display: grid;
  gap: 9px;
}

.rank-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 8px 10px;
  border-radius: 13px;
  background: rgba(255, 255, 255, 0.028);
  border: 1px solid rgba(255, 255, 255, 0.06);
  transition: background-color 160ms ease, border-color 160ms ease;
}

.rank-row:hover {
  background: rgba(255, 255, 255, 0.055);
  border-color: rgba(216, 191, 140, 0.28);
}

.rank-row__l {
  display: flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
  flex: 1;
  cursor: pointer;
}

.rank-no {
  width: 16px;
  text-align: center;
  font-size: 13px;
  font-weight: 700;
  color: var(--muted);
  flex: none;
}

.rank-no.is-1 { color: var(--gold-bright); }
.rank-no.is-2 { color: #d4dce6; }
.rank-no.is-3 { color: #d79a72; }

.rank-thumb {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  overflow: hidden;
  flex: none;
  border: 1px solid rgba(255, 255, 255, 0.16);
  background: var(--well);
}

.rank-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.rank-meta {
  min-width: 0;
}

.rank-meta strong {
  display: block;
  font-size: 12.5px;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.rank-meta small {
  display: block;
  font-size: 10.8px;
  color: var(--muted);
}

.rank-vote-mini {
  padding: 5px 10px;
  border-radius: 999px;
  border: 1px solid rgba(216, 191, 140, 0.55);
  background: rgba(46, 40, 30, 0.88);
  color: var(--gold-bright);
  font-size: 11px;
  font-weight: 500;
  white-space: nowrap;
  flex: none;
}

.rank-vote-mini.is-voted {
  background: var(--gold);
  color: #191715;
  font-weight: 600;
}

.rank-vote-mini:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.quick-manga-card {
  padding: 16px 18px;
  background:
    radial-gradient(circle at 86% 20%, rgba(216, 191, 140, 0.16), transparent 58%),
    var(--surface-card);
}

.quick-manga-card h3 {
  font-size: 14.5px;
  margin-bottom: 6px;
}

.quick-manga-card p {
  font-size: 12px;
  color: var(--ink-2);
  margin-bottom: 14px;
}

/* 无活动兜底视图 */
.fallback-hub {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.fallback-hero {
  padding: 28px 30px;
  background:
    radial-gradient(circle at 85% 20%, rgba(216, 191, 140, 0.15), transparent 55%),
    var(--surface-card);
}

.fallback-hero h1 {
  margin-top: 12px;
  font-size: 24px;
}

.fallback-hero p {
  margin-top: 8px;
  font-size: 13.5px;
  color: var(--ink-2);
  max-width: 62ch;
}

.fallback-hero__acts {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 18px;
}

.spotlight-comics {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
  gap: 16px;
}

.spot-comic {
  display: flex;
  flex-direction: column;
  gap: 7px;
  padding: 10px;
  border-radius: 16px;
  background: var(--ground);
  border: 1px solid rgba(255, 255, 255, 0.08);
  transition: transform 200ms var(--motion-ease-morph), border-color 160ms ease;
}

.spot-comic:hover {
  transform: translateY(-3px);
  border-color: rgba(216, 191, 140, 0.42);
}

.spot-comic img,
.spot-comic__empty {
  width: 100%;
  aspect-ratio: 3 / 4;
  border-radius: 10px;
  object-fit: cover;
  background: var(--well);
}

.spot-comic__empty {
  display: grid;
  place-items: center;
  font-size: 32px;
  color: var(--gold-bright);
}

.spot-comic strong {
  font-size: 13px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.spot-comic small {
  font-size: 11px;
  color: var(--muted);
}

.spotlight-media {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(180px, 1fr));
  gap: 14px;
}

.spot-media {
  position: relative;
  border-radius: 14px;
  overflow: hidden;
  aspect-ratio: 4 / 3;
  border: 1px solid rgba(255, 255, 255, 0.08);
  background: var(--well);
}

.spot-media img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.spot-media__tag {
  position: absolute;
  top: 8px;
  left: 8px;
  padding: 3px 9px;
  border-radius: 999px;
  background: rgba(0, 0, 0, 0.62);
  font-size: 11px;
  color: #ffffff;
}

/* Lightbox 与投稿弹窗 */
.lightbox,
.submit-modal {
  position: fixed;
  inset: 0;
  z-index: 200;
  display: grid;
  place-items: center;
  padding: 24px;
  background: rgba(12, 12, 13, 0.8);
  backdrop-filter: blur(12px);
}

.lightbox__card {
  width: min(920px, 100%);
  max-height: calc(100vh - 48px);
  border-radius: 22px;
  overflow: hidden;
  background: var(--surface-card);
  border: 1px solid rgba(255, 255, 255, 0.12);
  box-shadow: 0 28px 64px rgba(0, 0, 0, 0.72), var(--shadow-raised);
}

.lightbox__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 15px 20px;
  border-bottom: 1px dashed var(--line-dashed);
}

.lightbox__head h3 {
  font-size: 15.5px;
}

.lightbox__grid {
  display: grid;
  grid-template-columns: minmax(0, 1.45fr) 280px;
  max-height: calc(100vh - 114px);
}

.lightbox__media {
  position: relative;
  background: var(--well-deep);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
  min-height: 380px;
  touch-action: none;
}

.lightbox__media img {
  max-width: 100%;
  max-height: calc(100vh - 160px);
  border-radius: 12px;
  object-fit: contain;
}

.lightbox__nav {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  width: 38px;
  height: 38px;
  border-radius: 50%;
  border: 1px solid rgba(255, 255, 255, 0.16);
  background: rgba(30, 30, 32, 0.85);
  color: #ffffff;
  font-size: 22px;
  display: grid;
  place-items: center;
}

.lightbox__nav:first-of-type { left: 12px; }
.lightbox__nav:last-of-type { right: 12px; }

.lightbox__nav:disabled {
  opacity: 0.25;
  cursor: not-allowed;
}

.lightbox__info {
  padding: 22px;
  display: flex;
  flex-direction: column;
  gap: 14px;
  border-left: 1px dashed var(--line-dashed);
  overflow-y: auto;
}

.lightbox__info h4 {
  font-size: 18px;
  font-family: var(--font-mono);
}

.lightbox__author {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 0;
  border-top: 1px dashed var(--line-dashed);
  border-bottom: 1px dashed var(--line-dashed);
}

.lightbox__author strong {
  display: block;
  font-size: 13.5px;
}

.lightbox__author small {
  font-size: 11px;
  color: var(--muted);
}

.lightbox__votes {
  padding: 12px 14px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 12px;
  color: var(--ink-2);
}

.lightbox__votes strong {
  font-size: 20px;
  color: var(--gold-bright);
}

.lightbox__vote-btn {
  width: 100%;
  padding: 11px 16px;
}

.submit-card {
  width: min(500px, 100%);
  padding: 22px 24px;
}

.submit-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}

.submit-card__head h2 {
  font-size: 17px;
}

.submit-form {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.submit-picker {
  border: 1px dashed rgba(255, 255, 255, 0.24);
  border-radius: 16px;
  padding: 24px 16px;
  background: rgba(27, 27, 28, 0.56);
  text-align: center;
  color: var(--ink-2);
}

.submit-picker strong {
  display: block;
  color: var(--ink);
  font-size: 14px;
}

.submit-picker small {
  display: block;
  margin-top: 4px;
  font-size: 11.5px;
  color: var(--muted);
}

.submit-picker__preview img {
  max-height: 220px;
  margin: 0 auto;
  border-radius: 10px;
}

.submit-category {
  padding: 11px 14px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 12.5px;
  color: var(--ink-2);
}

.submit-category strong {
  color: var(--gold-bright);
}

.submit-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

@media (max-width: 1220px) {
  .home-grid {
    grid-template-columns: minmax(0, 1fr) 300px;
  }

  .home-col-left {
    display: none;
  }
}

@media (max-width: 880px) {
  .home-grid {
    grid-template-columns: 1fr;
  }

  .home-col-right {
    position: static;
  }

  .podium-grid {
    grid-template-columns: 1fr;
  }

  .works-grid {
    grid-template-columns: 1fr;
  }

  .lightbox__grid {
    grid-template-columns: 1fr;
  }

  .lightbox__info {
    border-left: 0;
    border-top: 1px dashed var(--line-dashed);
  }
}
</style>
