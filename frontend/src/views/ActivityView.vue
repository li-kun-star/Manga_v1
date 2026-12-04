<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  fetchActivity,
  fetchActivityHistory,
  fetchActivitySubmissions,
  fetchCurrentActivity,
  submitActivityWork,
  voteActivityWork
} from '../api/activity'
import { validateImageFile } from '../api/media'
import { toast } from '../composables/useToast'
import {
  lockMediaScroll,
  unlockMediaScroll,
  useMediaDragDismiss,
  useMediaMorph
} from '../composables/useMediaMorph'
import { useSlidingIndicator } from '../composables/useSlidingIndicator'
import { landStyle, scrollListTo } from '../utils/listLanding'
import { useAuthStore } from '../stores/auth'
import { createRequestGate } from '../utils/requestGate'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const PAGE_SIZE = 12
const SORT_OPTIONS = [
  { value: 'votes', label: '按票数' },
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
const sortTabs = ref(null)
const worksTopRef = ref(null)
const listLoading = ref(true)
const listError = ref('')
const podium = ref([])
const broken = ref({})
const voteBusyId = ref(null)
const voteError = ref('')
const keyword = ref('')
const activeKeyword = ref('')
const searchError = ref('')
const lightboxItem = ref(null)
const lightboxList = ref([])
const lightboxRef = ref(null)
const lightboxClose = ref(null)
const lightboxStage = ref(null)
const lightboxFrame = ref(null)
const lightboxImage = ref(null)
const pageBody = ref(null)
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

useSlidingIndicator(sortTabs, {
  tabSelector: '.sort-tab',
  activeSelector: '.sort-tab.is-active'
})

const submitOpen = ref(false)
const submitInput = ref(null)
const submitFile = ref(null)
const submitPreview = ref('')
const submitError = ref('')
const submitting = ref(false)

const activityGate = createRequestGate()
const listGate = createRequestGate()
const podiumGate = createRequestGate()

const routeId = computed(() => (route.params.id ? Number(route.params.id) : null))
const status = computed(() => activity.value?.status || '')
const isActive = computed(() => status.value === 'active')
const isUpcoming = computed(() => status.value === 'upcoming')
const isEnded = computed(() => status.value === 'ended')
const statusLabel = computed(() => STATUS_LABEL[status.value] || '活动')
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / PAGE_SIZE)))
const searching = computed(() => Boolean(activeKeyword.value))
const historyItems = computed(() =>
  history.value.filter((item) => item.id !== activity.value?.id).slice(0, 4)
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
  if (days > 0) return `${days} 天 ${hours} 时 ${minutes} 分`
  return `${pad(hours)}:${pad(minutes)}:${pad(rest)}`
})

const countdownLabel = computed(() => (isUpcoming.value ? '距开始' : '距截止'))

const podiumItems = computed(() => {
  const top = podium.value.filter((item) => (item.voteCount || 0) > 0).slice(0, 3)
  if (top.length < 3) return top.map((item, index) => ({ ...item, rank: index + 1 }))
  return [
    { ...top[1], rank: 2 },
    { ...top[0], rank: 1 },
    { ...top[2], rank: 3 }
  ]
})

const myStatusText = computed(() => {
  if (!auth.isLoggedIn) return '登录后可投稿与投票。'
  const item = activity.value
  if (!item) return ''
  const submitState = item.mySubmissionId ? '已投稿 1 / 1' : '还未投稿（限 1 张）'
  const voteState = item.myVoteSubmissionId ? '已投票（可改投）' : '还有 1 票可用'
  return `${submitState}；${voteState}`
})

function pad(value) {
  return String(value).padStart(2, '0')
}

function formatDate(value) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '—'
  return `${date.getMonth() + 1} 月 ${date.getDate()} 日 ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

function workNo(id) {
  return String(id).padStart(4, '0')
}

async function loadActivity() {
  const isCurrent = activityGate.begin()
  loading.value = true
  error.value = ''
  coverBroken.value = false
  try {
    const data = routeId.value ? await fetchActivity(routeId.value) : await fetchCurrentActivity()
    if (!isCurrent()) return
    activity.value = data
    if (data) {
      pageNum.value = 1
      await Promise.all([loadSubmissions(), loadPodium()])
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
    const data = routeId.value ? await fetchActivity(routeId.value) : await fetchCurrentActivity()
    if (data) activity.value = data
  } catch {
    // 刷新失败保留旧数据，页面上的列表仍在
  }
}

async function loadSubmissions() {
  if (!activity.value) return
  const isCurrent = listGate.begin()
  listLoading.value = true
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
      await loadSubmissions()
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

async function loadPodium() {
  if (!activity.value) return
  const isCurrent = podiumGate.begin()
  try {
    const data = await fetchActivitySubmissions(activity.value.id, {
      pageNum: 1,
      pageSize: 3,
      sort: 'votes'
    })
    if (isCurrent()) podium.value = data.list || []
  } catch {
    if (isCurrent()) podium.value = []
  }
}

async function loadHistory() {
  try {
    history.value = (await fetchActivityHistory()) || []
  } catch {
    history.value = []
  }
}

async function selectSort(value) {
  if (sort.value === value) return
  sort.value = value
  pageNum.value = 1
  await loadSubmissions()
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
  await loadSubmissions()
  await nextTick()
  scrollListTo(worksTopRef.value)
}

async function clearSearch() {
  keyword.value = ''
  activeKeyword.value = ''
  searchError.value = ''
  pageNum.value = 1
  closeLightbox()
  await loadSubmissions()
  await nextTick()
  scrollListTo(worksTopRef.value)
}

async function openLightbox(item, list = submissions.value, event) {
  if (lightboxItem.value || lightboxClosing.value) return
  lightboxOpening.value = true
  const trigger = event?.currentTarget || document.activeElement
  previousFocus = trigger
  lightboxSourceContainer = trigger?.closest?.('.podium, .works-grid') || null
  lightboxList.value = list || []
  lightboxItem.value = item
  lockMediaScroll()
  setBackgroundInert(true)
  await nextTick()
  lightboxClose.value?.focus()

  const sourceImage = trigger?.querySelector?.('img') || null
  const sourceFrame = trigger?.closest?.('.work-card, .podium__item') || trigger
  try {
    await morph.open({
      sourceImgEl: sourceImage,
      sourceFrameEl: sourceFrame,
      targetImgEl: lightboxImage.value,
      targetFrameEl: lightboxImage.value,
      backdropEl: lightboxRef.value,
      contentEls: [lightboxStage.value, lightboxClose.value]
    })
  } finally {
    lightboxOpening.value = false
  }
  if (lightboxItem.value && !lightboxClosing.value) drag.attach(lightboxFrame.value)
}

async function closeLightbox() {
  if (!lightboxItem.value || lightboxClosing.value) return
  lightboxClosing.value = true
  const item = lightboxItem.value
  const source = lightboxSourceContainer?.querySelector(`[data-work-id="${CSS.escape(String(item.id))}"]`)
    || previousFocus
  const sourceImage = source?.querySelector?.('img') || null
  const closing = morph.close({
    sourceImgEl: sourceImage,
    sourceFrameEl: source,
    targetImgEl: lightboxImage.value,
    targetFrameEl: lightboxImage.value,
    backdropEl: lightboxRef.value,
    contentEls: [lightboxStage.value, lightboxClose.value]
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
    const target = source?.querySelector?.('.work-card__image-btn, .podium__thumb') || previousFocus
    if (target?.isConnected) target.focus()
    previousFocus = null
  })
}

function stepLightbox(delta) {
  if (!lightboxItem.value || lightboxOpening.value || lightboxClosing.value) return
  const list = lightboxList.value
  const index = list.findIndex((item) => item.id === lightboxItem.value.id)
  const next = index + delta
  if (index === -1 || next < 0 || next >= list.length) return
  const current = lightboxImage.value
  const offset = delta > 0 ? 24 : -24
  if (current) {
    current.style.opacity = '0'
    current.style.transform = `translateX(${offset}px)`
  }
  lightboxItem.value = list[next]
  nextTick(() => {
    const image = lightboxImage.value
    if (!image) return
    const animation = image.animate(
      [
        { opacity: 0, transform: `translateX(${offset}px)` },
        { opacity: 1, transform: 'none' }
      ],
      { duration: 160, easing: 'ease-out', fill: 'forwards' }
    )
    animation.finished.finally(() => {
      image.style.opacity = ''
      image.style.transform = ''
      try {
        animation.cancel()
      } catch {
        /* 忽略已结束动画 */
      }
    })
  })
}

function canStep(delta) {
  if (!lightboxItem.value || lightboxOpening.value || lightboxClosing.value) return false
  const index = lightboxList.value.findIndex((item) => item.id === lightboxItem.value.id)
  return index !== -1 && index + delta >= 0 && index + delta < lightboxList.value.length
}

function syncLightbox() {
  if (!lightboxItem.value) return
  const found = podium.value.find((item) => item.id === lightboxItem.value.id)
    || submissions.value.find((item) => item.id === lightboxItem.value.id)
  if (found) lightboxItem.value = found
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

  const currentVote = activity.value.myVoteSubmissionId
  if (currentVote && currentVote !== item.id) {
    if (!window.confirm('改投会取消你原来那一票，确定投给这件作品吗？')) return
  }

  voteBusyId.value = item.id
  voteError.value = ''
  try {
    await voteActivityWork(activity.value.id, item.id)
    await Promise.all([refreshActivity(), loadSubmissions(), loadPodium()])
    syncLightbox()
  } catch (err) {
    voteError.value = err.message
  } finally {
    voteBusyId.value = null
  }
}

async function openSubmit() {
  if (!auth.isLoggedIn) {
    toast('请先登录', 'error')
    await router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  if (!isActive.value || activity.value.mySubmissionId) return
  clearSubmit()
  submitOpen.value = true
}

function closeSubmit() {
  if (submitting.value) return
  submitOpen.value = false
  clearSubmit()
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
    await Promise.all([refreshActivity(), loadSubmissions(), loadPodium()])
  } catch (err) {
    submitError.value = err.message
  } finally {
    submitting.value = false
  }
}

function setBackgroundInert(inert) {
  const elements = [pageBody.value, document.querySelector('.site-header'), document.querySelector('.site-footer')]
  elements.filter(Boolean).forEach((element) => {
    if (inert) element.setAttribute('inert', '')
    else element.removeAttribute('inert')
  })
}

function getFocusable(container) {
  if (!container) return []
  const selector = 'button:not([disabled]), input:not([disabled]), a[href], [tabindex]:not([tabindex="-1"])'
  return Array.from(container.querySelectorAll(selector)).filter((element) => element.getClientRects().length)
}

function handleKey(event) {
  if (event.key === 'Escape') {
    if (lightboxItem.value) closeLightbox()
    else if (submitOpen.value) closeSubmit()
    return
  }
  if (lightboxItem.value && event.key === 'ArrowLeft') stepLightbox(-1)
  if (lightboxItem.value && event.key === 'ArrowRight') stepLightbox(1)
  if (event.key !== 'Tab' || !lightboxItem.value) return

  const focusable = getFocusable(lightboxRef.value)
  if (!focusable.length) return
  const first = focusable[0]
  const last = focusable[focusable.length - 1]
  const active = document.activeElement
  if (!lightboxRef.value?.contains(active)) {
    event.preventDefault()
    ;(event.shiftKey ? last : first).focus()
  } else if (event.shiftKey && active === first) {
    event.preventDefault()
    last.focus()
  } else if (!event.shiftKey && active === last) {
    event.preventDefault()
    first.focus()
  }
}

watch(
  () => route.params.id,
  () => {
    activity.value = null
    submissions.value = []
    podium.value = []
    votesReset()
    loadActivity()
  }
)

function votesReset() {
  voteBusyId.value = null
  voteError.value = ''
  submitOpen.value = false
  keyword.value = ''
  activeKeyword.value = ''
  searchError.value = ''
  lightboxItem.value = null
  lightboxList.value = []
  lightboxSourceContainer = null
  lightboxOpening.value = false
  lightboxClosing.value = false
  morph.cancel()
  drag.detach()
  unlockMediaScroll()
  setBackgroundInert(false)
  clearSubmit()
}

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
  podiumGate.invalidate()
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
  <div class="activity-page container">
    <div v-if="loading" class="state">
      <span class="state__mark">…</span>
      <h3>正在加载活动</h3>
      <p>马上就好。</p>
    </div>

    <div v-else-if="error" class="state" role="alert">
      <span class="state__mark">!</span>
      <h3>活动加载失败</h3>
      <p>{{ error }}</p>
      <button type="button" class="btn btn--ghost btn--sm" @click="loadActivity">重新加载</button>
    </div>

    <div v-else-if="!activity" class="state">
      <span class="state__mark">✦</span>
      <h3>暂时没有进行中的活动</h3>
      <p>新一期手绘活动上线后，入口会出现在首页手绘区。</p>
      <RouterLink to="/freehand" class="btn btn--ghost btn--sm">先去看手绘图</RouterLink>
    </div>

    <template v-else>
      <div ref="pageBody" class="activity-body">
      <section class="hero">
        <div class="hero__cover">
          <img
            v-if="activity.coverUrl && !coverBroken"
            :src="activity.coverUrl"
            :alt="activity.title"
            @error="coverBroken = true"
          />
          <span v-else class="hero__placeholder">手绘<br />活动</span>
        </div>

        <div class="hero__body">
          <div class="hero__meta">
            <span class="hero__status" :class="`is-${status}`">{{ statusLabel }}</span>
            <small>{{ formatDate(activity.startTime) }} - {{ formatDate(activity.endTime) }}</small>
          </div>
          <h1>{{ activity.title }}</h1>
          <p v-if="activity.theme" class="hero__theme">{{ activity.theme }}</p>

          <div v-if="!isEnded" class="hero__countdown">
            <small>{{ countdownLabel }}</small>
            <strong>{{ countdownText }}</strong>
          </div>

          <div class="hero__stats">
            <span><strong>{{ activity.submissionCount }}</strong> 件参赛</span>
            <span><strong>{{ activity.voteCount }}</strong> 人已投</span>
            <span>每人全活动 1 票</span>
          </div>

          <div class="hero__actions">
            <button
              type="button"
              class="btn btn--primary"
              :disabled="!isActive || Boolean(activity.mySubmissionId)"
              @click="openSubmit"
            >
              <template v-if="activity.mySubmissionId">已投稿 1 / 1</template>
              <template v-else-if="isEnded">活动已结束</template>
              <template v-else-if="isUpcoming">活动未开始</template>
              <template v-else>我要投稿</template>
            </button>
            <a class="btn btn--ghost" href="#works">看作品</a>
          </div>
        </div>
      </section>

      <div class="activity-layout">
        <main class="activity-main">
          <section class="panel">
            <div class="panel__head">
              <h2>领奖台</h2>
              <span class="panel__note">票数相同按投稿时间先后排序</span>
            </div>

            <div v-if="podiumItems.length" class="podium" :class="`podium--${podiumItems.length}`">
              <article
                v-for="entry in podiumItems"
                :key="entry.id"
                class="podium__item"
                :class="{ 'is-first': entry.rank === 1 }"
                :data-work-id="entry.id"
              >
                <span class="podium__rank">{{ entry.rank }}</span>
                <button
                  type="button"
                  class="podium__thumb"
                  :disabled="Boolean(broken[`p${entry.id}`])"
                  :aria-label="`查看第 ${entry.rank} 名作品大图`"
                  @click="openLightbox(entry, podium, $event)"
                >
                  <img
                    v-if="!broken[`p${entry.id}`]"
                    :src="entry.url"
                    :alt="`第 ${entry.rank} 名`"
                    loading="lazy"
                    @error="broken[`p${entry.id}`] = true"
                  />
                  <span v-else>图片无法显示</span>
                </button>
                <strong class="podium__votes">{{ entry.voteCount || 0 }} 票</strong>
                <small class="podium__author">{{ entry.nickname }}</small>
              </article>
            </div>

            <p v-else class="panel__empty">还没有作品得票，投票开始后这里会亮起来。</p>
          </section>

          <section id="works" ref="worksTopRef" class="panel">
            <div class="panel__head">
              <h2>全部作品</h2>
              <div class="panel__tools">
                <form class="work-search" @submit.prevent="applySearch">
                  <input
                    v-model="keyword"
                    class="work-search__input"
                    type="search"
                    inputmode="numeric"
                    placeholder="编号搜索"
                    aria-label="按作品编号精确搜索"
                  />
                  <button type="submit" class="sort-tab">搜索</button>
                  <button v-if="searching" type="button" class="sort-tab" @click="clearSearch">清除</button>
                </form>
                <div ref="sortTabs" class="sort-tabs" role="group" aria-label="作品排序">
                  <button
                    v-for="option in SORT_OPTIONS"
                    :key="option.value"
                    type="button"
                    class="sort-tab"
                    :class="{ 'is-active': sort === option.value }"
                    :aria-pressed="sort === option.value"
                    @click="selectSort(option.value)"
                  >{{ option.label }}</button>
                </div>
              </div>
            </div>

            <p v-if="searchError" class="error-text" role="alert">{{ searchError }}</p>
            <p v-else-if="searching" class="search-hint">
              正在查看编号 NO.{{ workNo(activeKeyword) }} 的搜索结果
            </p>

            <p v-if="voteError" class="error-text" role="alert">{{ voteError }}</p>

            <div v-if="listLoading" class="works-grid" aria-label="加载中">
              <div v-for="n in 6" :key="n" class="work-skeleton">
                <div class="skeleton" style="aspect-ratio: 4 / 3"></div>
              </div>
            </div>

            <div v-else-if="listError" class="state">
              <span class="state__mark">!</span>
              <h3>作品加载失败</h3>
              <p>{{ listError }}</p>
              <button type="button" class="btn btn--ghost btn--sm" @click="loadSubmissions">重新加载</button>
            </div>

            <div v-else-if="submissions.length" class="works-grid">
              <article
                v-for="(item, index) in submissions"
                :key="item.id"
                class="work-card list-land-item"
                :style="landStyle(index)"
                :data-work-id="item.id"
              >
                <button
                  type="button"
                  class="work-card__image-btn"
                  :disabled="Boolean(broken[item.id])"
                  :aria-label="`查看 NO.${workNo(item.id)} 大图`"
                  @click="openLightbox(item, submissions, $event)"
                >
                  <img
                    v-if="!broken[item.id]"
                    :src="item.url"
                    :alt="`${item.nickname} 的作品`"
                    loading="lazy"
                    @error="broken[item.id] = true"
                  />
                  <span v-else class="work-card__fallback">图片无法显示</span>
                </button>
                <div class="work-card__body">
                  <div class="work-card__meta">
                    <small>NO.{{ workNo(item.id) }}</small>
                    <strong class="work-card__votes">{{ item.voteCount || 0 }} 票</strong>
                  </div>
                  <div class="work-card__author">
                    <img v-if="item.avatar" :src="item.avatar" alt="" />
                    <span v-else class="work-card__avatar">{{ (item.nickname || '漫').slice(0, 1) }}</span>
                    <strong>{{ item.nickname }}</strong>
                    <small>{{ item.category }}</small>
                  </div>
                  <button
                    type="button"
                    class="vote-btn"
                    :class="{ 'is-voted': item.votedByMe }"
                    :aria-pressed="Boolean(item.votedByMe)"
                    :disabled="!isActive || item.mine || voteBusyId === item.id"
                    @click="vote(item)"
                  >
                    <template v-if="item.mine">我的作品</template>
                    <template v-else-if="!isActive">已结束</template>
                    <template v-else-if="item.votedByMe">已投 · 取消</template>
                    <template v-else-if="voteBusyId === item.id">处理中…</template>
                    <template v-else>投票</template>
                  </button>
                </div>
              </article>
            </div>

            <div v-else class="state">
              <span class="state__mark">{{ searching ? '?' : '＋' }}</span>
              <h3>{{ searching ? `没有找到 NO.${workNo(activeKeyword)}` : '还没有参赛作品' }}</h3>
              <p v-if="searching">请核对编号后重试，或清除搜索查看全部作品。</p>
              <p v-else>{{ isActive ? '来投第一张，或者把这条活动分享给会画的朋友。' : '这一期没有收集到作品。' }}</p>
              <button v-if="searching" type="button" class="btn btn--ghost btn--sm" @click="clearSearch">清除搜索</button>
            </div>

            <nav v-if="totalPages > 1 && !searching" class="pager" aria-label="作品分页">
              <button type="button" class="btn btn--ghost btn--sm" :disabled="pageNum <= 1" @click="changePage(-1)">上一页</button>
              <span>{{ pageNum }} / {{ totalPages }}</span>
              <button type="button" class="btn btn--ghost btn--sm" :disabled="pageNum >= totalPages" @click="changePage(1)">下一页</button>
            </nav>
          </section>
        </main>

        <aside class="activity-side">
          <section class="side-card">
            <h3>赛程</h3>
            <ul class="timeline">
              <li :class="{ 'is-on': !isUpcoming }">
                <span class="timeline__dot"></span>
                <div><strong>开始投稿</strong><small>{{ formatDate(activity.startTime) }}</small></div>
              </li>
              <li :class="{ 'is-on': isActive }">
                <span class="timeline__dot"></span>
                <div><strong>投稿投票同步</strong><small>边投边比</small></div>
              </li>
              <li :class="{ 'is-on': isEnded }">
                <span class="timeline__dot"></span>
                <div><strong>截止定格</strong><small>{{ formatDate(activity.endTime) }}</small></div>
              </li>
            </ul>
          </section>

          <section class="side-card">
            <h3>我的状态</h3>
            <p class="side-note">{{ myStatusText }}</p>
            <p v-if="activity.myVoteSubmissionId" class="side-vote">
              票已投给作品 NO.{{ workNo(activity.myVoteSubmissionId) }}，点其他作品可直接改投。
            </p>
          </section>

          <section class="side-card">
            <h3>规则</h3>
            <p class="side-note">
              {{ activity.ruleText || '每人全活动 1 票；不能给自己的作品投票；每个账号每个活动限投稿 1 张；截止后榜单定格。' }}
            </p>
          </section>

          <section class="side-card">
            <h3>往期活动</h3>
            <ul v-if="historyItems.length" class="history-list">
              <li v-for="item in historyItems" :key="item.id">
                <RouterLink :to="`/activity/${item.id}`">{{ item.title }}</RouterLink>
                <small>{{ formatDate(item.endTime) }} 截止</small>
              </li>
            </ul>
            <p v-else class="side-note">还没有往期活动。</p>
          </section>
        </aside>
      </div>
      </div>

      <div
        v-if="lightboxItem"
        ref="lightboxRef"
        class="lightbox"
        role="dialog"
        aria-modal="true"
        :aria-label="`作品 NO.${workNo(lightboxItem.id)} 大图`"
        @click.self="closeLightbox"
      >
        <button ref="lightboxClose" type="button" class="lightbox__close" aria-label="关闭大图" @click="closeLightbox">×</button>
        <div ref="lightboxStage" class="lightbox__stage">
          <div ref="lightboxFrame" class="lightbox__frame">
            <button type="button" class="lightbox__nav" :disabled="!canStep(-1)" aria-label="上一张" @click="stepLightbox(-1)">‹</button>
            <img
              ref="lightboxImage"
              :src="lightboxItem.url"
              :alt="`${lightboxItem.nickname} 的作品`"
              draggable="false"
            />
            <button type="button" class="lightbox__nav" :disabled="!canStep(1)" aria-label="下一张" @click="stepLightbox(1)">›</button>
          </div>
          <div class="lightbox__bar">
            <div class="lightbox__info">
              <strong>NO.{{ workNo(lightboxItem.id) }}</strong>
              <small>{{ lightboxItem.category }} · {{ lightboxItem.nickname }} · {{ lightboxItem.voteCount || 0 }} 票</small>
            </div>
            <button
              type="button"
              class="vote-btn"
              :class="{ 'is-voted': lightboxItem.votedByMe }"
              :aria-pressed="Boolean(lightboxItem.votedByMe)"
              :disabled="!isActive || lightboxItem.mine || voteBusyId === lightboxItem.id"
              @click="vote(lightboxItem)"
            >
              <template v-if="lightboxItem.mine">我的作品</template>
              <template v-else-if="!isActive">已结束</template>
              <template v-else-if="lightboxItem.votedByMe">已投 · 取消</template>
              <template v-else-if="voteBusyId === lightboxItem.id">处理中…</template>
              <template v-else>投票</template>
            </button>
          </div>
        </div>
      </div>

      <Transition name="submit-modal">
        <div v-if="submitOpen" class="submit-modal" role="dialog" aria-modal="true" aria-label="活动投稿" @click.self="closeSubmit">
          <div class="submit-card">
            <header class="submit-card__head">
              <h2>投稿参赛</h2>
              <button type="button" class="submit-card__close" aria-label="关闭" @click="closeSubmit">×</button>
            </header>

            <form class="submit-form" @submit.prevent="submitWork">
              <button type="button" class="submit-picker" @click="submitInput?.click()">
                <span v-if="submitPreview" class="submit-picker__preview">
                  <img :src="submitPreview" alt="待投稿作品预览" />
                </span>
                <span v-else>
                  <strong>选择一张手绘图</strong>
                  <small>jpg / jpeg / png / webp，10MB 以内</small>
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

              <div class="submit-category">
                <span>本期类别</span>
                <strong>{{ activity.category || '手绘' }}</strong>
                <small>由活动管理员统一指定，投稿时无需填写</small>
              </div>

              <p class="hint">每个活动只能投稿一张，投稿后作品会同时出现在手绘区和活动投票池。</p>
              <p v-if="submitError" class="error-text" role="alert">{{ submitError }}</p>

              <div class="submit-actions">
                <button type="button" class="btn btn--ghost" :disabled="submitting" @click="closeSubmit">取消</button>
                <button type="submit" class="btn btn--primary" :disabled="submitting">
                  {{ submitting ? '投稿中…' : '确认投稿' }}
                </button>
              </div>
            </form>
          </div>
        </div>
      </Transition>
    </template>
  </div>
</template>

<style scoped>
.activity-page {
  padding: 28px 0 20px;
}

.activity-body {
  display: contents;
}

.hero {
  display: grid;
  grid-template-columns: minmax(0, 0.9fr) minmax(0, 1.1fr);
  gap: 22px;
  padding: 18px;
  border: 2px solid var(--ink);
  border-radius: var(--radius-lg);
  background: var(--paper-2);
  box-shadow: var(--shadow-float);
}

.hero__cover {
  position: relative;
  display: grid;
  place-items: center;
  overflow: hidden;
  min-height: 250px;
  border: 2px solid var(--ink);
  border-radius: var(--radius-sm);
  background:
    radial-gradient(circle, rgba(23, 19, 31, 0.14) 1px, transparent 1px),
    var(--paper);
  background-size: 12px 12px;
}

.hero__cover img {
  width: 100%;
  height: 100%;
  max-height: 340px;
  object-fit: cover;
}

.hero__placeholder {
  font-family: var(--font-display);
  font-size: 40px;
  font-weight: 900;
  line-height: 1.1;
  text-align: center;
  letter-spacing: 0.1em;
}

.hero__body {
  display: flex;
  flex-direction: column;
  gap: 10px;
  align-items: flex-start;
}

.hero__meta {
  display: flex;
  align-items: center;
  gap: 10px;
}

.hero__meta small {
  font-size: 11.5px;
  color: var(--muted);
}

.hero__status {
  padding: 1px 8px;
  border: 1.5px solid var(--ink);
  border-radius: 3px;
  background: var(--violet);
  color: #fff;
  font-size: 11px;
  font-weight: 800;
}

.hero__status.is-ended {
  background: var(--gold);
  color: var(--ink);
}

.hero__status.is-upcoming {
  background: var(--paper);
  color: var(--ink);
}

.hero h1 {
  font-family: var(--font-display);
  font-size: clamp(26px, 3vw, 38px);
  font-weight: 900;
  line-height: 1.15;
  letter-spacing: 0.02em;
}

.hero__theme {
  font-size: 13.5px;
  color: var(--ink-2);
}

.hero__countdown {
  display: flex;
  align-items: baseline;
  gap: 9px;
  padding: 7px 12px;
  border: 2px solid var(--ink);
  border-radius: var(--radius-xs);
  background: var(--paper);
  box-shadow: 3px 3px 0 var(--ink);
}

.hero__countdown small {
  font-size: 11px;
  font-weight: 800;
  color: var(--muted);
}

.hero__countdown strong {
  font-family: var(--font-display);
  font-size: 20px;
  font-weight: 900;
  letter-spacing: 0.04em;
}

.hero__stats {
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  font-size: 12px;
  color: var(--muted);
}

.hero__stats strong {
  color: var(--ink);
  font-size: 14px;
  font-weight: 900;
}

.hero__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 4px;
}

.activity-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 268px;
  gap: 22px;
  align-items: start;
  margin-top: 26px;
}

.activity-main {
  display: flex;
  flex-direction: column;
  gap: 22px;
  min-width: 0;
}

.panel {
  padding: 18px;
  border: 2px solid var(--ink);
  border-radius: var(--radius-lg);
  background: var(--surface);
  box-shadow: var(--shadow-card);
}

.panel__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding-bottom: 10px;
  border-bottom: 2px solid var(--ink);
}

.panel__head h2 {
  font-family: var(--font-display);
  font-size: 21px;
  font-weight: 900;
  letter-spacing: 0.02em;
}

.panel__tools {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 10px;
}

.work-search {
  display: flex;
  align-items: center;
  gap: 5px;
}

.work-search__input {
  width: 118px;
  height: 30px;
  padding: 0 9px;
  border: 1.5px solid rgba(23, 19, 31, 0.32);
  border-radius: 4px;
  background: var(--paper);
  font-family: inherit;
  font-size: 11.5px;
  color: var(--ink);
}

.work-search__input:focus {
  outline: none;
  border: 2px solid var(--ink);
  box-shadow: 2px 2px 0 var(--violet);
}

.search-hint {
  margin-top: 10px;
  font-size: 11.5px;
  font-weight: 700;
  color: var(--violet-deep);
}

.panel__note {
  font-size: 11px;
  color: var(--muted);
}

.panel__empty {
  padding: 26px 6px;
  text-align: center;
  font-size: 12.5px;
  color: var(--muted);
}

.podium {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  align-items: end;
  padding-top: 18px;
}

.podium--1 {
  grid-template-columns: minmax(0, 260px);
  justify-content: center;
}

.podium--2 {
  grid-template-columns: repeat(2, minmax(0, 1fr));
  max-width: 520px;
  margin-inline: auto;
}

.podium__item {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 10px;
  border: 2px solid var(--ink);
  border-radius: var(--radius-sm);
  background: var(--paper-2);
  box-shadow: 3px 3px 0 var(--ink);
}

.podium__item.is-first {
  border-width: 3px;
  box-shadow: 5px 5px 0 var(--violet);
  transform: translateY(-10px);
}

.podium__rank {
  position: absolute;
  top: -11px;
  left: -8px;
  z-index: 1;
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  border: 2px solid var(--ink);
  border-radius: 50%;
  background: var(--paper);
  font-family: var(--font-display);
  font-size: 14px;
  font-weight: 900;
}

.podium__item.is-first .podium__rank {
  background: var(--gold);
}

.podium__thumb {
  display: grid;
  place-items: center;
  overflow: hidden;
  aspect-ratio: 4 / 3;
  padding: 0;
  border: 1.5px dashed rgba(23, 19, 31, 0.35);
  border-radius: 4px;
  background: var(--paper);
  font-size: 11px;
  color: var(--muted);
  cursor: zoom-in;
}

.podium__thumb:disabled {
  cursor: default;
}

.podium__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.podium__votes {
  font-family: var(--font-display);
  font-size: 18px;
  font-weight: 900;
  color: var(--violet-deep);
}

.podium__author {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 11.5px;
  color: var(--muted);
}

.sort-tabs {
  position: relative;
  display: flex;
  gap: 6px;
  --tab-indicator-bg: var(--violet);
  --tab-indicator-border: 2px solid var(--ink);
  --tab-indicator-shadow: 2px 2px 0 var(--ink);
  --tab-indicator-radius: 4px;
}

.sort-tab {
  min-height: 30px;
  padding: 3px 11px;
  border: 1.5px solid rgba(23, 19, 31, 0.32);
  border-radius: 4px;
  background: transparent;
  font-size: 11.5px;
  font-weight: 700;
  color: var(--ink-2);
}

.sort-tab:hover {
  border-color: var(--ink);
  background: var(--paper-2);
}

.sort-tab.is-active {
  border: 2px solid var(--ink);
  background: var(--violet);
  color: #fff;
  box-shadow: 2px 2px 0 var(--ink);
}

.sort-tabs.has-sliding-tabs .sort-tab.is-active {
  border-width: 1.5px;
  border-color: transparent;
  background: transparent;
  box-shadow: none;
}

.works-grid {
  column-count: 3;
  column-gap: 16px;
  margin-top: 16px;
}

.work-skeleton {
  break-inside: avoid;
  margin-bottom: 16px;
  overflow: hidden;
  border-radius: 6px;
}

.work-card {
  display: block;
  width: 100%;
  break-inside: avoid;
  margin-bottom: 16px;
  overflow: hidden;
  border: 2px solid var(--ink);
  border-radius: 6px;
  background: var(--paper-2);
  box-shadow: 3px 3px 0 var(--ink);
  transition: transform 0.16s var(--ease), box-shadow 0.16s var(--ease);
}

.work-card:hover {
  transform: translate(-2px, -2px);
  box-shadow: 5px 5px 0 var(--ink);
}

.work-card__image-btn {
  display: block;
  width: 100%;
  padding: 0;
  border: 0;
  border-bottom: 2px solid var(--ink);
  background: var(--paper);
  cursor: zoom-in;
}

.work-card__image-btn:disabled {
  cursor: default;
}

.work-card__image-btn img {
  display: block;
  width: 100%;
  height: auto;
}

.work-card__fallback {
  display: grid;
  place-items: center;
  min-height: 130px;
  font-size: 11px;
  color: var(--muted);
}

.work-card__meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.work-card__meta small {
  font-size: 10px;
  font-weight: 700;
  color: var(--muted);
}

.work-card__votes {
  padding: 1px 7px;
  border: 1.5px solid var(--ink);
  border-radius: 3px;
  background: var(--gold);
  font-size: 11px;
  font-weight: 800;
}

.work-card__body {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 9px 10px 10px;
}

.work-card__author {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.work-card__author img,
.work-card__avatar {
  flex: none;
  display: grid;
  place-items: center;
  width: 20px;
  height: 20px;
  border: 1.5px solid var(--ink);
  border-radius: 3px;
  background: var(--violet);
  color: #fff;
  font-size: 10px;
  font-weight: 800;
  object-fit: cover;
}

.work-card__author strong {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
  font-weight: 800;
}

.work-card__author small {
  margin-left: auto;
  flex: none;
  font-size: 10px;
  color: var(--muted);
}

.vote-btn {
  min-height: 32px;
  padding: 3px 10px;
  border: 2px solid var(--ink);
  border-radius: 4px;
  background: var(--paper);
  font-size: 12px;
  font-weight: 800;
  box-shadow: 2px 2px 0 var(--ink);
  transition: transform 0.14s var(--ease), box-shadow 0.14s var(--ease), background 0.14s;
}

.vote-btn:hover:not(:disabled) {
  background: var(--violet);
  color: #fff;
}

.vote-btn.is-voted {
  background: var(--violet);
  color: #fff;
}

.vote-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
  box-shadow: none;
}

.pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
  margin-top: 20px;
  font-size: 12px;
  color: var(--muted);
}

.activity-side {
  position: sticky;
  top: calc(var(--header-h) + 16px);
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.side-card {
  padding: 14px;
  border: 2px solid var(--ink);
  border-radius: var(--radius-sm);
  background: var(--paper-2);
  box-shadow: 3px 3px 0 var(--ink);
}

.side-card h3 {
  margin-bottom: 9px;
  padding-bottom: 6px;
  border-bottom: 1.5px solid var(--line);
  font-family: var(--font-display);
  font-size: 14px;
  font-weight: 900;
  letter-spacing: 0.04em;
}

.side-note {
  font-size: 11.5px;
  line-height: 1.65;
  color: var(--ink-2);
}

.side-vote {
  margin-top: 8px;
  padding: 7px 9px;
  border: 1.5px dashed rgba(23, 19, 31, 0.32);
  border-radius: 4px;
  background: var(--paper);
  font-size: 11px;
  color: var(--ink-2);
}

.timeline {
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 9px;
  margin: 0;
  padding: 0;
}

.timeline li {
  display: flex;
  gap: 9px;
  align-items: flex-start;
}

.timeline__dot {
  flex: none;
  width: 9px;
  height: 9px;
  margin-top: 5px;
  border: 1.5px solid var(--ink);
  border-radius: 50%;
  background: var(--paper);
}

.timeline li.is-on .timeline__dot {
  background: var(--violet);
}

.timeline li div {
  display: flex;
  flex-direction: column;
  line-height: 1.35;
}

.timeline li strong {
  font-size: 11.5px;
  font-weight: 800;
}

.timeline li small {
  font-size: 10.5px;
  color: var(--muted);
}

.history-list {
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin: 0;
  padding: 0;
}

.history-list li {
  display: flex;
  flex-direction: column;
  padding-bottom: 7px;
  border-bottom: 1px dashed var(--line);
}

.history-list li:last-child {
  padding-bottom: 0;
  border-bottom: 0;
}

.history-list a {
  font-size: 11.5px;
  font-weight: 800;
}

.history-list a:hover {
  color: var(--violet-deep);
}

.history-list small {
  font-size: 10.5px;
  color: var(--muted);
}

.lightbox {
  position: fixed;
  inset: 0;
  z-index: 140;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 14px;
  padding: 52px 18px 20px;
  background: rgba(23, 19, 31, 0.92);
}

.lightbox__close {
  position: absolute;
  z-index: 3;
  top: 14px;
  right: 16px;
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border: 2px solid var(--paper);
  border-radius: 4px;
  background: transparent;
  color: var(--paper);
  font-size: 22px;
  line-height: 1;
}

.lightbox__stage {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
  min-height: 0;
  max-width: 100%;
}

.lightbox__frame {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 0;
  max-width: 100%;
  touch-action: none;
  user-select: none;
}

.lightbox__frame img {
  display: block;
  max-width: min(100%, 1040px);
  max-height: calc(100vh - 170px);
  border: 2px solid var(--ink);
  background: var(--paper-2);
  object-fit: contain;
  -webkit-user-drag: none;
  user-select: none;
}

.lightbox__nav {
  flex: none;
  display: grid;
  place-items: center;
  width: 36px;
  height: 56px;
  border: 2px solid var(--paper);
  border-radius: 4px;
  background: rgba(255, 255, 255, 0.08);
  color: var(--paper);
  font-size: 26px;
  line-height: 1;
}

.lightbox__nav:disabled {
  opacity: 0.25;
  cursor: not-allowed;
}

.lightbox__bar {
  display: flex;
  align-items: center;
  gap: 16px;
  max-width: 100%;
  padding: 8px 12px;
  border: 2px solid var(--ink);
  border-radius: 6px;
  background: var(--paper-2);
  color: var(--ink);
  box-shadow: 4px 4px 0 var(--violet);
}

.lightbox__info {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
}

.lightbox__info strong {
  font-family: var(--font-display);
  font-size: 14px;
  font-weight: 900;
}

.lightbox__info small {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 11px;
  color: var(--muted);
}

.submit-modal {
  position: fixed;
  inset: 0;
  z-index: 120;
  display: grid;
  place-items: center;
  padding: 20px;
  background: rgba(23, 19, 31, 0.55);
  overflow-y: auto;
}

.submit-card {
  width: min(520px, 100%);
  border: 2px solid var(--ink);
  border-radius: var(--radius-md);
  background: var(--paper-2);
  box-shadow: var(--shadow-float);
}

.submit-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px;
  border-bottom: 2px solid var(--ink);
}

.submit-card__head h2 {
  font-family: var(--font-display);
  font-size: 18px;
  font-weight: 900;
}

.submit-card__close {
  width: 30px;
  height: 30px;
  border: 2px solid var(--ink);
  border-radius: 4px;
  background: var(--paper);
  font-size: 18px;
  line-height: 1;
}

.submit-card__close:hover {
  background: var(--violet);
  color: #fff;
}

.submit-form {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 16px;
}

.submit-picker {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 96px;
  padding: 12px;
  border: 2px dashed var(--ink);
  border-radius: var(--radius-sm);
  background: var(--paper);
  text-align: center;
}

.submit-picker:hover {
  background: #fff;
}

.submit-picker strong {
  display: block;
  font-size: 13px;
  font-weight: 800;
}

.submit-picker small {
  display: block;
  margin-top: 3px;
  font-size: 11px;
  color: var(--muted);
}

.submit-picker__preview {
  display: block;
  width: 100%;
}

.submit-picker__preview img {
  max-height: 200px;
  margin-inline: auto;
  border: 2px solid var(--ink);
  border-radius: 4px;
  object-fit: contain;
}

.submit-category {
  display: flex;
  align-items: baseline;
  gap: 9px;
  padding: 9px 11px;
  border: 1.5px dashed rgba(23, 19, 31, 0.32);
  border-radius: 4px;
  background: var(--paper);
}

.submit-category span {
  font-size: 11px;
  font-weight: 700;
  color: var(--muted);
}

.submit-category strong {
  font-family: var(--font-display);
  font-size: 14px;
  font-weight: 900;
}

.submit-category small {
  margin-left: auto;
  font-size: 10.5px;
  color: var(--muted);
}

.submit-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  padding-top: 4px;
}

.submit-modal-enter-active,
.submit-modal-leave-active {
  transition: opacity 0.16s ease;
}

.submit-modal-enter-from,
.submit-modal-leave-to {
  opacity: 0;
}

@media (max-width: 980px) {
  .activity-layout {
    grid-template-columns: 1fr;
  }

  .activity-side {
    position: static;
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 720px) {
  .hero {
    grid-template-columns: 1fr;
    gap: 14px;
    padding: 12px;
  }

  .hero__cover {
    min-height: 180px;
  }

  .activity-side {
    grid-template-columns: 1fr;
  }

  .panel {
    padding: 13px;
  }

  .panel__head {
    flex-wrap: wrap;
  }

  .panel__tools {
    width: 100%;
    justify-content: space-between;
  }

  .work-search__input {
    width: 96px;
  }

  .works-grid {
    column-count: 2;
    column-gap: 12px;
  }

  .work-card {
    margin-bottom: 12px;
  }

  .lightbox {
    padding: 48px 10px 14px;
  }

  .lightbox__frame {
    gap: 5px;
  }

  .lightbox__frame img {
    max-height: calc(100vh - 190px);
  }

  .lightbox__nav {
    width: 28px;
    height: 44px;
    font-size: 20px;
  }

  .lightbox__bar {
    gap: 10px;
    padding: 6px 9px;
  }

  .podium {
    gap: 8px;
  }

  .podium__item.is-first {
    transform: none;
  }
}
</style>
