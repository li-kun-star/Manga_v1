<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { addComic, fetchComics, uploadCover } from '../api/comic'
import {
  addActivity,
  deleteFreehandAsAdmin,
  deleteImageAsAdmin,
  deleteUser,
  listActivities,
  listUsers,
  updateActivity,
  uploadActivityCover,
  updateFreehandAsAdmin,
  updateImageAsAdmin,
  updateUser
} from '../api/admin'
import { fetchFreehands, fetchImages } from '../api/media'
import { useAuthStore } from '../stores/auth'
import { toast } from '../composables/useToast'
import { useSlidingIndicator } from '../composables/useSlidingIndicator'
import { landStyle, scrollListTo } from '../utils/listLanding'

const auth = useAuthStore()

const activeTab = ref('comics')
const adminTabs = ref(null)
const adminPanel = ref(null)

useSlidingIndicator(adminTabs, {
  tabSelector: '.admin-tab',
  activeSelector: '.admin-tab.is-active'
})

const comics = ref([])
const comicsLoading = ref(true)
const comicsError = ref('')
const lastCreated = ref(null)
const comicPageNum = ref(1)
const comicPageSize = 10
const comicTotal = ref(0)

const modalOpen = ref(false)
const form = ref({ title: '', cover: '', totalChapters: 1, sort: 0 })
const formError = ref('')
const adding = ref(false)
const coverUploading = ref(false)
const coverInput = ref(null)

const users = ref([])
const usersLoading = ref(false)
const usersError = ref('')
const keyword = ref('')
const pageNum = ref(1)
const pageSize = 10
const total = ref(0)
const savingId = ref(null)
const deletingId = ref(null)

const mediaItems = ref([])
const mediaLoading = ref(false)
const mediaError = ref('')
const mediaPageNum = ref(1)
const mediaPageSize = 10
const mediaTotal = ref(0)
const mediaDeletingId = ref(null)
const mediaSavingId = ref(null)
const mediaDrafts = ref({})

const activities = ref([])
const activitiesLoading = ref(false)
const activitiesError = ref('')
const activityModalOpen = ref(false)
const activityEditingId = ref(null)
const activityForm = ref(emptyActivityForm())
const activityError = ref('')
const activitySaving = ref(false)
const activityCoverUploading = ref(false)
const activityCoverInput = ref(null)

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / pageSize)))
const comicTotalPages = computed(() => Math.max(1, Math.ceil(comicTotal.value / comicPageSize)))
const mediaTotalPages = computed(() => Math.max(1, Math.ceil(mediaTotal.value / mediaPageSize)))
const isMediaTab = computed(() => activeTab.value === 'images' || activeTab.value === 'freehands')
const mediaLabel = computed(() => (activeTab.value === 'freehands' ? '手绘' : '图片'))

async function loadComics() {
  comicsLoading.value = true
  comicsError.value = ''
  try {
    const data = await fetchComics({ pageNum: comicPageNum.value, pageSize: comicPageSize })
    comics.value = data.list || []
    comicTotal.value = data.total || 0
  } catch (err) {
    comics.value = []
    comicTotal.value = 0
    if (err.status !== 404) comicsError.value = err.message
  } finally {
    comicsLoading.value = false
  }
}

async function loadUsers() {
  usersLoading.value = true
  usersError.value = ''
  try {
    const data = await listUsers({ keyword: keyword.value.trim() || undefined, pageNum: pageNum.value, pageSize })
    users.value = data.list || []
    total.value = data.total || 0
  } catch (err) {
    users.value = []
    total.value = 0
    usersError.value = err.message
  } finally {
    usersLoading.value = false
  }
}

async function loadMedia() {
  if (!isMediaTab.value) return
  const tab = activeTab.value
  mediaLoading.value = true
  mediaError.value = ''
  try {
    const fetcher = tab === 'freehands' ? fetchFreehands : fetchImages
    const data = await fetcher({ pageNum: mediaPageNum.value, pageSize: mediaPageSize })
    if (activeTab.value !== tab) return
    mediaItems.value = data.list || []
    mediaTotal.value = data.total || 0
    const drafts = {}
    for (const item of mediaItems.value) drafts[item.id] = item.category || ''
    mediaDrafts.value = drafts
  } catch (err) {
    if (activeTab.value !== tab) return
    mediaItems.value = []
    mediaTotal.value = 0
    mediaError.value = err.message
  } finally {
    if (activeTab.value === tab) mediaLoading.value = false
  }
}

async function saveMediaCategory(item) {
  const category = String(mediaDrafts.value[item.id] || '').trim()
  if (!category) {
    toast('类别不能为空', 'error')
    return
  }
  if (category === item.category) {
    toast('类别未发生变化', 'info')
    return
  }
  const isFreehand = activeTab.value === 'freehands'
  mediaSavingId.value = item.id
  try {
    if (isFreehand) await updateFreehandAsAdmin(item.id, category)
    else await updateImageAsAdmin(item.id, category)
    item.category = category
    mediaDrafts.value[item.id] = category
    toast('类别已更新', 'success')
  } catch (err) {
    toast(err.message, 'error')
  } finally {
    mediaSavingId.value = null
  }
}

async function removeMedia(item) {
  if (!window.confirm(`确定删除该${mediaLabel.value}（ID ${item.id}）？该操作不可撤销。`)) return
  const isFreehand = activeTab.value === 'freehands'
  mediaDeletingId.value = item.id
  try {
    if (isFreehand) await deleteFreehandAsAdmin(item.id)
    else await deleteImageAsAdmin(item.id)
    toast(`${mediaLabel.value}已删除`, 'success')
    if (mediaItems.value.length === 1 && mediaPageNum.value > 1) mediaPageNum.value -= 1
    await loadMedia()
  } catch (err) {
    toast(err.message, 'error')
  } finally {
    mediaDeletingId.value = null
  }
}

async function changeMediaPage(delta) {
  const next = mediaPageNum.value + delta
  if (next < 1 || next > mediaTotalPages.value) return
  mediaPageNum.value = next
  await loadMedia()
  await nextTick()
  scrollListTo(adminPanel.value)
}

function switchTab(tab) {
  if (tab === activeTab.value) return
  activeTab.value = tab
  if (tab === 'users' && !users.value.length && !usersError.value) loadUsers()
  if (tab === 'activities' && !activities.value.length && !activitiesError.value) loadActivities()
  if (isMediaTab.value) {
    mediaPageNum.value = 1
    mediaItems.value = []
    mediaError.value = ''
    loadMedia()
  }
}

function openModal() {
  form.value = { title: '', cover: '', totalChapters: 1, sort: 0 }
  formError.value = ''
  modalOpen.value = true
}

function emptyActivityForm() {
  return {
    title: '',
    theme: '',
    category: '手绘',
    coverUrl: '',
    ruleText: '',
    startTime: '',
    endTime: '',
    published: true
  }
}

async function loadActivities() {
  activitiesLoading.value = true
  activitiesError.value = ''
  try {
    activities.value = (await listActivities()) || []
  } catch (err) {
    activities.value = []
    activitiesError.value = err.message
  } finally {
    activitiesLoading.value = false
  }
}

function openActivityModal(activity) {
  activityError.value = ''
  activityEditingId.value = activity?.id || null
  activityForm.value = activity
    ? {
        title: activity.title || '',
        theme: activity.theme || '',
        category: activity.category || '手绘',
        coverUrl: activity.coverUrl || '',
        ruleText: activity.ruleText || '',
        startTime: toInputTime(activity.startTime),
        endTime: toInputTime(activity.endTime),
        published: activity.published === 1
      }
    : emptyActivityForm()
  activityModalOpen.value = true
}

function closeActivityModal() {
  if (activitySaving.value) return
  activityModalOpen.value = false
}

function toInputTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 16).replace(' ', 'T') : ''
}

async function handleActivityCover(event) {
  const file = event.target.files?.[0]
  if (!file) return
  if (!/^image\/(jpeg|png|webp)$/.test(file.type)) {
    activityError.value = '只支持 jpg / png / webp 图片'
    return
  }
  activityCoverUploading.value = true
  activityError.value = ''
  try {
    activityForm.value.coverUrl = await uploadActivityCover(file)
    toast('活动封面已上传', 'success')
  } catch (err) {
    activityError.value = err.message
  } finally {
    activityCoverUploading.value = false
    event.target.value = ''
  }
}

async function submitActivityForm() {
  activityError.value = ''
  const current = activityForm.value
  if (!current.title.trim()) {
    activityError.value = '请填写活动标题'
    return
  }
  if (!current.category.trim()) {
    activityError.value = '请填写本期投稿类别'
    return
  }
  if (!current.startTime || !current.endTime) {
    activityError.value = '请选择开始与截止时间'
    return
  }
  if (new Date(current.endTime) <= new Date(current.startTime)) {
    activityError.value = '截止时间必须晚于开始时间'
    return
  }

  const payload = {
    title: current.title.trim(),
    theme: current.theme.trim(),
    category: current.category.trim(),
    coverUrl: current.coverUrl,
    ruleText: current.ruleText,
    startTime: current.startTime,
    endTime: current.endTime,
    published: current.published
  }

  activitySaving.value = true
  try {
    if (activityEditingId.value) {
      await updateActivity(activityEditingId.value, payload)
      toast('活动已更新', 'success')
    } else {
      await addActivity(payload)
      toast('活动已创建', 'success')
    }
    activityModalOpen.value = false
    await loadActivities()
  } catch (err) {
    activityError.value = err.message
  } finally {
    activitySaving.value = false
  }
}

function activityStatus(activity) {
  if (activity.published !== 1) return '草稿'
  return {
    active: '投票中',
    upcoming: '即将开始',
    ended: '已结束'
  }[activity.status] || '—'
}

function closeModal() {
  if (adding.value) return
  modalOpen.value = false
}

async function handleCover(event) {
  const file = event.target.files?.[0]
  if (!file) return
  if (!/^image\/(jpeg|png|webp)$/.test(file.type)) {
    formError.value = '只支持 jpg / png / webp 图片'
    return
  }
  coverUploading.value = true
  formError.value = ''
  try {
    form.value.cover = await uploadCover(file)
    toast('封面已上传', 'success')
  } catch (err) {
    formError.value = err.message
  } finally {
    coverUploading.value = false
    event.target.value = ''
  }
}

async function submitComic() {
  formError.value = ''
  if (!form.value.title.trim()) {
    formError.value = '请填写漫画名'
    return
  }
  if (Number(form.value.totalChapters) < 0) {
    formError.value = '总话数不能为负数'
    return
  }
  adding.value = true
  try {
    const created = await addComic({
      title: form.value.title.trim(),
      cover: form.value.cover,
      totalChapters: Number(form.value.totalChapters) || 0,
      sort: Number(form.value.sort) || 0
    })
    await loadComics()
    lastCreated.value = created
    modalOpen.value = false
    toast(`《${created.title}》已上架，ID ${created.id}`, 'success')
  } catch (err) {
    formError.value = err.message
  } finally {
    adding.value = false
  }
}

async function saveUser(user) {
  savingId.value = user.id
  try {
    await updateUser(user.id, { role: Number(user.role), status: Number(user.status) })
    toast(`已更新 @${user.username}`, 'success')
  } catch (err) {
    toast(err.message, 'error')
    await loadUsers()
  } finally {
    savingId.value = null
  }
}

async function removeUser(user) {
  if (!window.confirm(`确定删除用户 @${user.username}？该操作不可撤销。`)) return
  deletingId.value = user.id
  try {
    await deleteUser(user.id)
    toast('用户已删除', 'success')
    if (users.value.length === 1 && pageNum.value > 1) pageNum.value -= 1
    await loadUsers()
  } catch (err) {
    toast(err.message, 'error')
  } finally {
    deletingId.value = null
  }
}

async function searchUsers() {
  pageNum.value = 1
  await loadUsers()
  await nextTick()
  scrollListTo(adminPanel.value)
}

async function changePage(delta) {
  const next = pageNum.value + delta
  if (next < 1 || next > totalPages.value) return
  pageNum.value = next
  await loadUsers()
  await nextTick()
  scrollListTo(adminPanel.value)
}

async function changeComicPage(delta) {
  const next = comicPageNum.value + delta
  if (next < 1 || next > comicTotalPages.value) return
  comicPageNum.value = next
  await loadComics()
  await nextTick()
  scrollListTo(adminPanel.value)
}

function formatDate(value) {
  return value ? String(value).replace('T', ' ').slice(0, 16) : '—'
}

function handleKey(event) {
  if (event.key === 'Escape') {
    if (activityModalOpen.value) closeActivityModal()
    else closeModal()
  }
}

onMounted(() => {
  if (auth.isAdmin) {
    loadComics()
    loadUsers()
  }
  window.addEventListener('keydown', handleKey)
})

onBeforeUnmount(() => window.removeEventListener('keydown', handleKey))
</script>

<template>
  <div class="admin container">
    <div v-if="!auth.isAdmin" class="admin-gate">
      <div class="admin-gate__card">
        <span class="admin-gate__mark">✦</span>
        <p class="admin-gate__eyebrow">ADMIN ONLY</p>
        <h1>这里需要管理员权限</h1>
        <p>
          当前账号是普通读者（role={{ auth.user?.role ?? '—' }}）。管理台用于上架漫画与维护用户，
          管理员账号的 role 为 2。
        </p>
        <div class="admin-gate__actions">
          <RouterLink to="/home" class="btn btn--ghost">返回首页</RouterLink>
          <RouterLink to="/me" class="btn btn--primary">查看我的账号</RouterLink>
        </div>
      </div>
    </div>

    <template v-else>
      <header class="admin__head">
        <div>
          <h1>管理台</h1>
          <p>上架漫画、维护图片 / 手绘与读者账号。</p>
        </div>
      </header>

      <div ref="adminTabs" class="admin-tabs" role="tablist">
        <button type="button" class="admin-tab" :class="{ 'is-active': activeTab === 'comics' }" @click="switchTab('comics')">
          漫画管理
        </button>
        <button type="button" class="admin-tab" :class="{ 'is-active': activeTab === 'images' }" @click="switchTab('images')">
          图片管理
        </button>
        <button type="button" class="admin-tab" :class="{ 'is-active': activeTab === 'freehands' }" @click="switchTab('freehands')">
          手绘管理
        </button>
        <button type="button" class="admin-tab" :class="{ 'is-active': activeTab === 'users' }" @click="switchTab('users')">
          用户管理
        </button>
        <button type="button" class="admin-tab" :class="{ 'is-active': activeTab === 'activities' }" @click="switchTab('activities')">
          活动管理
        </button>
        <span class="admin-tabs__spacer"></span>
        <button v-if="activeTab === 'comics'" type="button" class="btn btn--primary btn--sm" @click="openModal">上架新漫画</button>
        <button v-else-if="activeTab === 'activities'" type="button" class="btn btn--primary btn--sm" @click="openActivityModal()">新建活动</button>
      </div>

      <section v-if="activeTab === 'comics'" ref="adminPanel" class="admin-panel">
        <div v-if="lastCreated" class="notice">
          <span class="notice__mark">✓</span>
          <div>
            <strong>《{{ lastCreated.title }}》已上架，ID = {{ lastCreated.id }}</strong>
            <p>资源按 <code>comic/{{ lastCreated.id }}/话数/页码.webp</code> 写入即可。</p>
          </div>
          <RouterLink :to="`/comic/${lastCreated.id}`" class="btn btn--ghost btn--sm">查看详情</RouterLink>
        </div>

        <div v-if="comicsLoading" class="admin-loading">
          <div v-for="n in 4" :key="n" class="skeleton" style="height: 62px; border-radius: 12px"></div>
        </div>

        <div v-else-if="comicsError" class="state">
          <span class="state__mark">!</span>
          <h3>漫画列表加载失败</h3>
          <p>{{ comicsError }}</p>
          <button type="button" class="btn btn--ghost btn--sm" @click="loadComics">重试</button>
        </div>

        <div v-else-if="!comics.length" class="state">
          <span class="state__mark">✦</span>
          <h3>还没有漫画</h3>
          <p>先上架一部漫画，拿到 ID 后再写入章节资源。</p>
          <button type="button" class="btn btn--primary btn--sm" @click="openModal">上架新漫画</button>
        </div>

        <div v-else class="table">
          <div class="table__head">
            <span>ID</span><span>封面</span><span>漫画名</span><span>总话数</span><span>排序</span><span>操作</span>
          </div>
          <div v-for="(comic, index) in comics" :key="comic.id" class="table__row list-land-item" :style="landStyle(index)">
            <span class="table__id">NO.{{ String(comic.id).padStart(3, '0') }}</span>
            <span class="table__cover">
              <img v-if="comic.cover" :src="comic.cover" alt="" loading="lazy" />
              <i v-else>{{ comic.title.slice(0, 1) }}</i>
            </span>
            <span class="table__title">{{ comic.title }}</span>
            <span>{{ comic.totalChapters }} 话</span>
            <span class="muted">{{ comic.sort }}</span>
            <span class="table__actions">
              <RouterLink :to="`/comic/${comic.id}`" class="btn btn--ghost btn--sm">详情</RouterLink>
              <RouterLink :to="`/read/${comic.id}/1`" class="btn btn--ghost btn--sm">第 1 话</RouterLink>
            </span>
          </div>

          <nav v-if="comicTotalPages > 1" class="pager" aria-label="漫画分页">
            <button type="button" class="btn btn--ghost btn--sm" :disabled="comicPageNum <= 1" @click="changeComicPage(-1)">上一页</button>
            <span>{{ comicPageNum }} / {{ comicTotalPages }}</span>
            <button type="button" class="btn btn--ghost btn--sm" :disabled="comicPageNum >= comicTotalPages" @click="changeComicPage(1)">下一页</button>
          </nav>
        </div>
      </section>

      <section v-else-if="isMediaTab" ref="adminPanel" class="admin-panel">
        <div class="media-tools">
          <p class="media-tools__hint">共 {{ mediaTotal }} 条{{ mediaLabel }}，可修改类别或删除。</p>
          <button type="button" class="btn btn--ghost btn--sm" @click="loadMedia">刷新</button>
        </div>

        <div v-if="mediaLoading" class="admin-loading">
          <div v-for="n in 5" :key="n" class="skeleton" style="height: 58px; border-radius: 12px"></div>
        </div>

        <div v-else-if="mediaError" class="state">
          <span class="state__mark">!</span>
          <h3>{{ mediaLabel }}列表加载失败</h3>
          <p>{{ mediaError }}</p>
          <button type="button" class="btn btn--ghost btn--sm" @click="loadMedia">重试</button>
        </div>

        <div v-else-if="!mediaItems.length" class="state">
          <span class="state__mark">✦</span>
          <h3>还没有{{ mediaLabel }}</h3>
          <p>读者上传后会出现在这里。</p>
        </div>

        <template v-else>
          <div class="table table--media">
            <div class="table__head">
              <span>ID</span><span>缩略图</span><span>类别</span><span>作者 ID</span><span>点赞</span><span>操作</span>
            </div>
            <div v-for="(item, index) in mediaItems" :key="item.id" class="table__row list-land-item" :style="landStyle(index)">
              <span class="table__id">NO.{{ String(item.id).padStart(3, '0') }}</span>
              <span class="media-thumb">
                <a :href="item.url" target="_blank" rel="noreferrer">
                  <img :src="item.url" alt="" loading="lazy" />
                </a>
              </span>
              <span class="media-category">
                <input
                  v-model="mediaDrafts[item.id]"
                  class="input input--mini"
                  type="text"
                  maxlength="50"
                  :aria-label="`修改${mediaLabel}类别`"
                  :disabled="mediaSavingId === item.id"
                />
              </span>
              <span class="muted">@{{ item.userId }}</span>
              <span>{{ item.likeCount ?? 0 }}</span>
              <span class="table__actions">
                <button
                  type="button"
                  class="btn btn--ghost btn--sm"
                  :disabled="mediaSavingId === item.id || mediaDeletingId === item.id"
                  @click="saveMediaCategory(item)"
                >
                  {{ mediaSavingId === item.id ? '保存中…' : '保存类别' }}
                </button>
                <button
                  type="button"
                  class="btn btn--danger btn--sm"
                  :disabled="mediaDeletingId === item.id || mediaSavingId === item.id"
                  @click="removeMedia(item)"
                >
                  {{ mediaDeletingId === item.id ? '删除中…' : '删除' }}
                </button>
              </span>
            </div>
          </div>

          <div class="pager">
            <button type="button" class="btn btn--ghost btn--sm" :disabled="mediaPageNum <= 1" @click="changeMediaPage(-1)">上一页</button>
            <span>{{ mediaPageNum }} / {{ mediaTotalPages }}</span>
            <button type="button" class="btn btn--ghost btn--sm" :disabled="mediaPageNum >= mediaTotalPages" @click="changeMediaPage(1)">下一页</button>
          </div>
        </template>
      </section>

      <section v-else-if="activeTab === 'activities'" ref="adminPanel" class="admin-panel">
        <div class="media-tools">
          <p class="media-tools__hint">共 {{ activities.length }} 个活动；关闭“发布”时保存为草稿，把截止时间改到过去即可提前结束。</p>
          <button type="button" class="btn btn--ghost btn--sm" @click="loadActivities">刷新</button>
        </div>

        <div v-if="activitiesLoading" class="admin-loading">
          <div v-for="n in 4" :key="n" class="skeleton" style="height: 58px; border-radius: 8px"></div>
        </div>

        <div v-else-if="activitiesError" class="state">
          <span class="state__mark">!</span>
          <h3>活动列表加载失败</h3>
          <p>{{ activitiesError }}</p>
          <button type="button" class="btn btn--ghost btn--sm" @click="loadActivities">重试</button>
        </div>

        <div v-else-if="!activities.length" class="state">
          <span class="state__mark">✦</span>
          <h3>还没有活动</h3>
          <p>新建一个活动并发布后，首页和手绘页会出现入口横幅。</p>
          <button type="button" class="btn btn--primary btn--sm" @click="openActivityModal()">新建活动</button>
        </div>

        <div v-else class="table table--activity">
          <div class="table__head">
            <span>ID</span><span>封面</span><span>活动</span><span>起止时间</span><span>状态</span><span>操作</span>
          </div>
          <div v-for="(item, index) in activities" :key="item.id" class="table__row list-land-item" :style="landStyle(index)">
            <span class="table__id">NO.{{ String(item.id).padStart(3, '0') }}</span>
            <span class="table__cover">
              <img v-if="item.coverUrl" :src="item.coverUrl" alt="" loading="lazy" />
              <i v-else>{{ item.title.slice(0, 1) }}</i>
            </span>
            <span class="table__title">
              {{ item.title }}
              <small class="activity-sub">{{ item.theme || '—' }}</small>
            </span>
            <span class="activity-time">{{ formatDate(item.startTime) }}<br />{{ formatDate(item.endTime) }}</span>
            <span><em class="chip" :class="{ 'chip--gold': item.published === 1 && item.status === 'ended' }">{{ activityStatus(item) }}</em></span>
            <span class="table__actions">
              <RouterLink v-if="item.published === 1" :to="`/activity/${item.id}`" class="btn btn--ghost btn--sm">查看</RouterLink>
              <button type="button" class="btn btn--ghost btn--sm" @click="openActivityModal(item)">编辑</button>
            </span>
          </div>
        </div>
      </section>

      <section v-else-if="activeTab === 'users'" ref="adminPanel" class="admin-panel">
        <div class="user-tools">
          <form class="user-search" @submit.prevent="searchUsers">
            <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="2">
              <circle cx="11" cy="11" r="7" />
              <path d="m16.6 16.6 3.4 3.4" stroke-linecap="round" />
            </svg>
            <input v-model="keyword" type="search" placeholder="搜索用户名或昵称" aria-label="搜索用户" />
            <button type="submit" class="btn btn--ghost btn--sm">搜索</button>
          </form>
          <span class="user-tools__total">共 {{ total }} 位读者</span>
        </div>

        <div v-if="usersLoading" class="admin-loading">
          <div v-for="n in 5" :key="n" class="skeleton" style="height: 56px; border-radius: 12px"></div>
        </div>

        <div v-else-if="usersError" class="state">
          <span class="state__mark">!</span>
          <h3>用户列表加载失败</h3>
          <p>{{ usersError }}</p>
          <button type="button" class="btn btn--ghost btn--sm" @click="loadUsers">重试</button>
        </div>

        <div v-else-if="!users.length" class="state">
          <span class="state__mark">✦</span>
          <h3>没有匹配的用户</h3>
          <p>用户通过注册页创建账号后，会出现在这里。</p>
        </div>

        <template v-else>
          <div class="table table--users">
            <div class="table__head">
              <span>用户</span><span>用户名</span><span>邮箱</span><span>角色</span><span>状态</span><span>注册时间</span><span>操作</span>
            </div>
            <div v-for="(user, index) in users" :key="user.id" class="table__row list-land-item" :style="landStyle(index)">
              <span class="user-cell">
                <img v-if="user.avatar" :src="user.avatar" alt="" class="user-cell__avatar" />
                <i v-else class="user-cell__avatar user-cell__avatar--text">{{ (user.nickname || user.username).slice(0, 1) }}</i>
                <strong>{{ user.nickname || '未设置' }}</strong>
              </span>
              <span>@{{ user.username }}</span>
              <span class="user-email">{{ user.email || '—' }}</span>
              <span>
                <select v-model.number="user.role" class="select select--mini" :disabled="user.id === auth.user?.id">
                  <option :value="1">读者</option>
                  <option :value="2">管理员</option>
                </select>
              </span>
              <span>
                <select v-model.number="user.status" class="select select--mini" :disabled="user.id === auth.user?.id">
                  <option :value="1">正常</option>
                  <option :value="0">禁用</option>
                </select>
              </span>
              <span class="muted">{{ formatDate(user.createTime) }}</span>
              <span class="table__actions">
                <button type="button" class="btn btn--ghost btn--sm" :disabled="savingId === user.id || user.id === auth.user?.id" @click="saveUser(user)">
                  {{ savingId === user.id ? '保存中…' : '保存' }}
                </button>
                <button type="button" class="btn btn--danger btn--sm" :disabled="deletingId === user.id || user.id === auth.user?.id" @click="removeUser(user)">
                  {{ deletingId === user.id ? '删除中…' : '删除' }}
                </button>
              </span>
            </div>
          </div>

          <div class="pager">
            <button type="button" class="btn btn--ghost btn--sm" :disabled="pageNum <= 1" @click="changePage(-1)">上一页</button>
            <span>{{ pageNum }} / {{ totalPages }}</span>
            <button type="button" class="btn btn--ghost btn--sm" :disabled="pageNum >= totalPages" @click="changePage(1)">下一页</button>
          </div>
        </template>
      </section>

    </template>

    <Transition name="modal">
      <div v-if="modalOpen" class="modal" role="dialog" aria-modal="true" aria-label="上架新漫画" @click.self="closeModal">
        <div class="modal__card">
          <header class="modal__head">
            <div>
              <p class="modal__eyebrow">NEW COMIC</p>
              <h2>上架新漫画</h2>
            </div>
            <button type="button" class="modal__close" aria-label="关闭" @click="closeModal">×</button>
          </header>

          <form class="modal__body" @submit.prevent="submitComic">
            <div class="cover-picker">
              <div class="cover-picker__preview">
                <img v-if="form.cover" :src="form.cover" alt="封面预览" />
                <span v-else>{{ (form.title || '封').slice(0, 1) }}</span>
              </div>
              <div class="cover-picker__body">
                <strong>封面</strong>
                <p>jpg / png / webp，10MB 以内。上传后返回可访问 URL。</p>
                <button type="button" class="btn btn--ghost btn--sm" :disabled="coverUploading" @click="coverInput?.click()">
                  {{ coverUploading ? '上传中…' : form.cover ? '重新上传' : '上传封面' }}
                </button>
                <input ref="coverInput" type="file" accept="image/jpeg,image/png,image/webp" class="sr-only" @change="handleCover" />
              </div>
            </div>

            <label class="field">
              <span>漫画名</span>
              <input v-model="form.title" class="input" type="text" maxlength="255" placeholder="例如：擅长做弄的（原）高木同学" />
            </label>

            <div class="modal__grid">
              <label class="field">
                <span>总话数</span>
                <input v-model.number="form.totalChapters" class="input" type="number" min="0" />
              </label>
              <label class="field">
                <span>排序值</span>
                <input v-model.number="form.sort" class="input" type="number" min="0" />
              </label>
            </div>

            <p v-if="formError" class="error-text">{{ formError }}</p>

            <div class="modal__actions">
              <button type="button" class="btn btn--ghost" @click="closeModal">取消</button>
              <button type="submit" class="btn btn--primary" :disabled="adding">{{ adding ? '上架中…' : '确认上架' }}</button>
            </div>
          </form>
        </div>
      </div>
    </Transition>

    <Transition name="modal">
      <div v-if="activityModalOpen" class="modal" role="dialog" aria-modal="true" aria-label="活动配置" @click.self="closeActivityModal">
        <div class="modal__card">
          <header class="modal__head">
            <div>
              <p class="modal__eyebrow">ACTIVITY</p>
              <h2>{{ activityEditingId ? '编辑活动' : '新建活动' }}</h2>
            </div>
            <button type="button" class="modal__close" aria-label="关闭" @click="closeActivityModal">×</button>
          </header>

          <form class="modal__body" @submit.prevent="submitActivityForm">
            <div class="cover-picker">
              <div class="cover-picker__preview">
                <img v-if="activityForm.coverUrl" :src="activityForm.coverUrl" alt="活动封面预览" />
                <span v-else>{{ (activityForm.title || '活').slice(0, 1) }}</span>
              </div>
              <div class="cover-picker__body">
                <strong>活动封面</strong>
                <p>jpg / png / webp，10MB 以内。上传后返回可访问 URL，前端直连展示。</p>
                <button type="button" class="btn btn--ghost btn--sm" :disabled="activityCoverUploading" @click="activityCoverInput?.click()">
                  {{ activityCoverUploading ? '上传中…' : activityForm.coverUrl ? '重新上传' : '上传封面' }}
                </button>
                <input ref="activityCoverInput" type="file" accept="image/jpeg,image/png,image/webp" class="sr-only" @change="handleActivityCover" />
              </div>
            </div>

            <label class="field">
              <span>活动标题</span>
              <input v-model="activityForm.title" class="input" type="text" maxlength="60" placeholder="例如：夏日祭手绘大赛" />
            </label>

            <label class="field">
              <span>一句话主题</span>
              <input v-model="activityForm.theme" class="input" type="text" maxlength="120" placeholder="例如：画出你心里的夏天" />
            </label>

            <label class="field">
              <span>本期投稿类别</span>
              <input v-model="activityForm.category" class="input" type="text" maxlength="50" placeholder="例如：手绘、水墨、板绘；用户投稿时无需填写" />
            </label>

            <div class="modal__grid">
              <label class="field">
                <span>开始时间</span>
                <input v-model="activityForm.startTime" class="input" type="datetime-local" />
              </label>
              <label class="field">
                <span>截止时间</span>
                <input v-model="activityForm.endTime" class="input" type="datetime-local" />
              </label>
            </div>

            <label class="field">
              <span>规则文案</span>
              <textarea
                v-model="activityForm.ruleText"
                class="textarea"
                rows="4"
                placeholder="留空则展示默认规则：每人全活动 1 票；不能给自己的作品投票；每个账号每个活动限投稿 1 张。"
              ></textarea>
            </label>

            <label class="activity-publish">
              <input v-model="activityForm.published" type="checkbox" />
              <span>发布（关闭时保存为草稿，不对外展示）</span>
            </label>

            <p v-if="activityError" class="error-text" role="alert">{{ activityError }}</p>

            <div class="modal__actions">
              <button type="button" class="btn btn--ghost" :disabled="activitySaving" @click="closeActivityModal">取消</button>
              <button type="submit" class="btn btn--primary" :disabled="activitySaving">
                {{ activitySaving ? '保存中…' : '保存活动' }}
              </button>
            </div>
          </form>
        </div>
      </div>
    </Transition>
  </div>
</template>

<style scoped>
.admin {
  padding-top: 30px;
}

.admin-gate {
  display: grid;
  place-items: center;
  min-height: 62vh;
}

.admin-gate__card {
  width: min(520px, 100%);
  padding: 38px 34px;
  border: 2px solid var(--ink);
  border-radius: 8px;
  background: var(--paper-2);
  box-shadow: 7px 7px 0 var(--ink);
  text-align: center;
}

.admin-gate__mark {
  display: inline-grid;
  place-items: center;
  width: 50px;
  height: 50px;
  border: 2px solid var(--ink);
  border-radius: 4px;
  background: var(--gold);
  color: var(--ink);
  font-size: 20px;
}

.admin-gate__eyebrow {
  margin-top: 14px;
  font-size: 9.5px;
  letter-spacing: 0.26em;
  color: var(--violet);
  font-weight: 900;
}

.admin-gate h1 {
  margin-top: 6px;
  font-family: var(--font-display);
  font-size: 28px;
  font-weight: 900;
  color: var(--ink);
}

.admin-gate p {
  margin-top: 10px;
  font-size: 13px;
  color: var(--muted);
  line-height: 1.8;
}

.admin-gate__actions {
  display: flex;
  justify-content: center;
  gap: 10px;
  margin-top: 24px;
}

.admin__head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 30px;
  padding-bottom: 14px;
  border-bottom: 2px solid var(--ink);
}

.admin__head h1 {
  font-family: var(--font-display);
  font-size: 34px;
  font-weight: 900;
  letter-spacing: 0.03em;
  color: var(--ink);
}

.admin__head p:last-child {
  margin-top: 4px;
  font-size: 12px;
  color: var(--muted);
}

.admin-tabs {
  position: relative;
  display: flex;
  align-items: center;
  gap: 7px;
  margin-top: 18px;
  --tab-indicator-bg: var(--ink);
  --tab-indicator-border: 2px solid var(--ink);
  --tab-indicator-shadow: none;
  --tab-indicator-radius: 4px;
}

.admin-tab {
  padding: 7px 15px;
  border: 2px solid var(--ink);
  border-radius: 4px;
  background: var(--paper-2);
  color: var(--ink-2);
  font-size: 12.5px;
  font-weight: 800;
  transition: color 0.14s;
}

.admin-tab.is-active {
  background: var(--ink);
  color: #fff;
}

.admin-tabs.has-sliding-tabs .admin-tab.is-active {
  background: transparent;
  border-color: transparent;
  box-shadow: none;
}

.admin-tabs__spacer {
  flex: 1;
}

.admin-panel {
  margin-top: 14px;
  padding: 16px;
  border: 2px solid var(--ink);
  border-radius: 6px;
  background: var(--paper-2);
  box-shadow: 4px 4px 0 var(--ink);
}

.notice {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 11px 13px;
  margin-bottom: 14px;
  border: 2px solid var(--ink);
  border-radius: 4px;
  background: rgba(106, 75, 255, 0.1);
}

.notice__mark {
  display: grid;
  place-items: center;
  width: 24px;
  height: 24px;
  flex: none;
  border: 1.5px solid var(--ink);
  border-radius: 2px;
  background: var(--violet);
  color: #fff;
  font-size: 12px;
  font-weight: 800;
}

.notice strong {
  font-size: 12.5px;
}

.notice p {
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--muted);
}

.notice code {
  padding: 0 4px;
  border: 1px solid rgba(23, 19, 31, 0.25);
  border-radius: 2px;
  background: var(--paper-2);
  color: var(--ink);
  font-size: 10.5px;
}

.notice .btn {
  margin-left: auto;
  flex: none;
}

.admin-loading {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.table {
  display: flex;
  flex-direction: column;
}

.table__head,
.table__row {
  display: grid;
  grid-template-columns: 86px 58px minmax(140px, 1fr) 76px 56px 150px;
  align-items: center;
  gap: 12px;
  padding: 10px 12px;
}

.table__head {
  font-size: 10.5px;
  letter-spacing: 0.08em;
  font-weight: 800;
  color: #fff;
  background: var(--ink);
}

.table__row {
  border-bottom: 1.5px dashed rgba(23, 19, 31, 0.26);
  font-size: 12.5px;
  transition: background 0.14s;
}

.table__row:hover {
  background: rgba(106, 75, 255, 0.08);
}

.table__id {
  font-family: var(--font-display);
  font-style: italic;
  color: var(--violet-deep);
}

.table__cover img,
.table__cover i {
  display: grid;
  place-items: center;
  width: 40px;
  height: 54px;
  border-radius: 7px;
  object-fit: cover;
  background: linear-gradient(150deg, #b99bff, #ff9bc8);
  color: #fff;
  font-style: normal;
  font-family: var(--font-display);
  font-weight: 700;
}

.table__title {
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.table__actions {
  display: flex;
  gap: 6px;
  justify-content: flex-end;
}

.table--users .table__head,
.table--users .table__row {
  grid-template-columns: minmax(150px, 1.1fr) 110px minmax(150px, 1fr) 86px 80px 110px 150px;
}

.media-tools {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
}

.media-tools__hint {
  font-size: 12px;
  color: var(--muted);
}

.table--media .table__head,
.table--media .table__row {
  grid-template-columns: 86px 64px minmax(140px, 1fr) 90px 60px 200px;
}

.table--activity .table__head,
.table--activity .table__row {
  grid-template-columns: 86px 58px minmax(160px, 1fr) 150px 80px 150px;
}

.activity-sub {
  display: block;
  margin-top: 2px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 10.5px;
  font-weight: 400;
  color: var(--muted);
}

.activity-time {
  font-size: 11px;
  line-height: 1.55;
  color: var(--muted);
}

.table--activity .chip {
  font-style: normal;
}

.activity-publish {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  font-weight: 600;
  color: var(--ink-2);
}

.activity-publish input {
  width: 16px;
  height: 16px;
  accent-color: var(--violet);
}

.media-thumb a {
  display: block;
  width: 46px;
  height: 46px;
  border: 1.5px solid var(--ink);
  border-radius: 4px;
  overflow: hidden;
  background: var(--paper);
}

.media-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.media-category .input--mini {
  min-height: 32px;
  padding: 3px 8px;
  font-size: 12px;
}

.user-cell {
  display: flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
}

.user-cell__avatar {
  width: 32px;
  height: 32px;
  flex: none;
  border-radius: 50%;
  object-fit: cover;
}

.user-cell__avatar--text {
  display: grid;
  place-items: center;
  background: linear-gradient(140deg, var(--violet), var(--pink));
  color: #fff;
  font-style: normal;
  font-size: 12px;
  font-weight: 700;
}

.user-cell strong {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12.5px;
  font-weight: 600;
}

.user-email {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--ink-2);
}

.select--mini {
  width: 100%;
  min-height: 32px;
  padding: 3px 8px;
  border-radius: 8px;
  font-size: 12px;
}

.user-tools {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
}

.user-search {
  display: flex;
  align-items: center;
  gap: 9px;
  width: min(420px, 100%);
  height: 40px;
  padding: 0 7px 0 12px;
  border: 2px solid var(--ink);
  border-radius: 4px;
  background: var(--surface);
  color: var(--ink);
}

.user-search input {
  flex: 1;
  min-width: 0;
  border: 0;
  outline: none;
  background: transparent;
  font-size: 13px;
}

.user-tools__total {
  font-size: 12px;
  color: var(--muted);
}

.pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
  margin-top: 18px;
  font-size: 12px;
  color: var(--muted);
}

.modal {
  position: fixed;
  inset: 0;
  z-index: 100;
  display: grid;
  place-items: center;
  padding: 20px;
  background: rgba(23, 19, 31, 0.55);
}

.modal__card {
  width: min(520px, 100%);
  max-height: 90vh;
  overflow-y: auto;
  border: 2px solid var(--ink);
  border-radius: 8px;
  background: var(--paper-2);
  box-shadow: 8px 8px 0 var(--ink);
}

.modal__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  padding: 18px 20px 12px;
  border-bottom: 2px solid var(--ink);
}

.modal__eyebrow {
  font-size: 9px;
  letter-spacing: 0.26em;
  font-weight: 900;
  color: var(--violet);
}

.modal__head h2 {
  margin-top: 3px;
  font-family: var(--font-display);
  font-size: 22px;
  font-weight: 900;
  color: var(--ink);
}

.modal__close {
  width: 28px;
  height: 28px;
  border: 2px solid var(--ink);
  border-radius: 3px;
  background: var(--paper-2);
  color: var(--ink);
  font-size: 16px;
  font-weight: 800;
  line-height: 1;
}

.modal__body {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 20px 24px 24px;
}

.cover-picker {
  display: flex;
  gap: 16px;
  padding: 12px;
  border: 1px solid var(--line);
  border-radius: 14px;
  background: rgba(247, 242, 255, 0.5);
}

.cover-picker__preview {
  width: 84px;
  aspect-ratio: 3 / 4;
  flex: none;
  border-radius: 10px;
  overflow: hidden;
  background: linear-gradient(150deg, #b99bff, #ff9bc8);
}

.cover-picker__preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.cover-picker__preview span {
  display: grid;
  place-items: center;
  width: 100%;
  height: 100%;
  font-family: var(--font-display);
  font-size: 30px;
  font-weight: 800;
  color: rgba(255, 255, 255, 0.9);
}

.cover-picker__body {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 4px;
}

.cover-picker__body strong {
  font-size: 12.5px;
}

.cover-picker__body p {
  font-size: 11px;
  color: var(--muted);
}

.cover-picker__body .btn {
  margin-top: 4px;
}

.modal__grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.modal__actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  padding-top: 4px;
}

.modal-enter-active,
.modal-leave-active {
  transition: opacity 0.2s ease;
}

.modal-enter-active .modal__card,
.modal-leave-active .modal__card {
  transition: transform 0.24s var(--ease);
}

.modal-enter-from,
.modal-leave-to {
  opacity: 0;
}

.modal-enter-from .modal__card,
.modal-leave-to .modal__card {
  transform: translateY(10px) scale(0.98);
}

@media (max-width: 1080px) {
  .table,
  .table--users,
  .table--media {
    overflow-x: auto;
  }

  .table__head,
  .table__row,
  .table--users .table__head,
  .table--users .table__row,
  .table--media .table__head,
  .table--media .table__row {
    min-width: 760px;
  }
}

@media (max-width: 760px) {
  .admin__head {
    flex-direction: column;
    align-items: flex-start;
  }

  .admin__stats {
    width: 100%;
    justify-content: space-between;
  }

  .admin__stats div {
    text-align: left;
  }

  .admin-tabs {
    flex-wrap: wrap;
  }

  .admin-tabs__spacer {
    display: none;
  }

  .admin-tabs .btn {
    margin-left: auto;
  }

  .user-tools {
    flex-direction: column;
    align-items: stretch;
  }

  .notice {
    flex-wrap: wrap;
  }

  .notice .btn {
    margin-left: 0;
  }
}
</style>
