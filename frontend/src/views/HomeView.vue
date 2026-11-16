<script setup>
import { nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { fetchComics } from '../api/comic'
import { toggleLike } from '../api/like'
import { fetchFreehand, fetchFreehands, fetchImage, fetchImages } from '../api/media'
import ActivityBanner from '../components/ActivityBanner.vue'
import ComicCard from '../components/ComicCard.vue'
import MediaCard from '../components/MediaCard.vue'
import { toast } from '../composables/useToast'
import { useAuthStore } from '../stores/auth'
import { createRequestGate } from '../utils/requestGate'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const HOME_PAGE_SIZE = 24
const MEDIA_PAGE_SIZE = 12
const MEDIA_TYPES = ['image', 'freehand']
const MEDIA_CONFIG = {
  image: {
    title: '图片资源',
    noun: '图片',
    to: '/images',
    empty: '全站还没有图片资源',
    fetchList: fetchImages,
    fetchDetail: fetchImage
  },
  freehand: {
    title: '手绘',
    noun: '手绘图',
    to: '/freehand',
    empty: '全站还没有手绘作品',
    fetchList: fetchFreehands,
    fetchDetail: fetchFreehand
  }
}

const comics = ref([])
const loading = ref(true)
const error = ref('')
const media = reactive({
  image: { items: [], loading: true, error: '' },
  freehand: { items: [], loading: true, error: '' }
})
const preview = reactive({
  open: false,
  type: 'image',
  id: null,
  item: null,
  loading: false,
  error: '',
  broken: false
})
const previewClose = ref(null)
const previewGate = createRequestGate()
const likeBusy = ref(false)
const likeError = ref('')
let previousFocus = null

async function loadComics() {
  loading.value = true
  error.value = ''
  try {
    const data = await fetchComics({ pageNum: 1, pageSize: HOME_PAGE_SIZE })
    comics.value = data.list || []
  } catch (err) {
    comics.value = []
    error.value = err.message
  } finally {
    loading.value = false
  }
}

async function loadMedia(type) {
  const state = media[type]
  state.loading = true
  state.error = ''
  try {
    const data = await MEDIA_CONFIG[type].fetchList({ pageNum: 1, pageSize: MEDIA_PAGE_SIZE })
    state.items = data.list || []
  } catch (err) {
    state.items = []
    state.error = err.message
  } finally {
    state.loading = false
  }
}

async function openMedia(type, id, event) {
  if (!auth.isLoggedIn) {
    toast('请先登录', 'error')
    await router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }

  if (!preview.open) previousFocus = event?.currentTarget || document.activeElement
  const isCurrent = previewGate.begin()
  preview.type = type
  preview.id = id
  preview.item = null
  preview.loading = true
  preview.error = ''
  preview.broken = false
  preview.open = true
  likeError.value = ''
  likeBusy.value = false
  await nextTick()
  previewClose.value?.focus()

  try {
    const data = await MEDIA_CONFIG[type].fetchDetail(id)
    if (isCurrent()) preview.item = data
  } catch (err) {
    if (isCurrent()) preview.error = err.message
  } finally {
    if (isCurrent()) preview.loading = false
  }
}

function closePreview() {
  previewGate.invalidate()
  preview.open = false
  preview.item = null
  likeError.value = ''
  likeBusy.value = false
  nextTick(() => {
    if (previousFocus?.isConnected) previousFocus.focus()
    previousFocus = null
  })
}

async function togglePreviewLike() {
  const item = preview.item
  if (!item || likeBusy.value) return
  if (!auth.isLoggedIn) {
    toast('请先登录', 'error')
    await router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  likeBusy.value = true
  likeError.value = ''
  try {
    const data = await toggleLike(preview.type, item.id)
    item.liked = data.liked
    item.likeCount = data.likeCount
  } catch (err) {
    likeError.value = err.message
  } finally {
    likeBusy.value = false
  }
}

function handleKey(event) {
  if (event.key === 'Escape' && preview.open) closePreview()
}

onMounted(() => {
  loadComics()
  loadMedia('image')
  loadMedia('freehand')
  window.addEventListener('keydown', handleKey)
})

onBeforeUnmount(() => {
  previewGate.invalidate()
  window.removeEventListener('keydown', handleKey)
})
</script>

<template>
  <div class="home">
    <div class="container">
      <ActivityBanner class="home-activity" />

      <section class="section">
        <div class="section-head">
          <h2 class="section-title">书架</h2>
          <RouterLink to="/comics" class="section-link">全部漫画 →</RouterLink>
        </div>

        <div v-if="loading" class="shelf">
          <div v-for="n in 4" :key="n" class="shelf__skeleton">
            <div class="skeleton" style="aspect-ratio: 3/4"></div>
            <div class="skeleton" style="height: 12px; width: 70%; margin-top: 8px"></div>
          </div>
        </div>

        <div v-else-if="error" class="state" role="alert">
          <span class="state__mark">!</span>
          <h3>没能连上漫画库</h3>
          <p>{{ error }}</p>
          <button class="btn btn--ghost btn--sm" type="button" @click="loadComics">重新加载</button>
        </div>

        <div v-else-if="comics.length" class="shelf">
          <ComicCard v-for="comic in comics" :key="comic.id" :comic="comic" />
        </div>

        <div v-else class="state">
          <span class="state__mark">✦</span>
          <h3>书架还是空的</h3>
          <p>漫画上架后，封面和阅读入口会自动出现在这里。</p>
        </div>
      </section>

      <section v-for="type in MEDIA_TYPES" :key="type" class="section">
        <div class="section-head">
          <h2 class="section-title">{{ MEDIA_CONFIG[type].title }}</h2>
          <RouterLink :to="MEDIA_CONFIG[type].to" class="section-link">全部{{ MEDIA_CONFIG[type].noun }} →</RouterLink>
        </div>

        <div v-if="media[type].loading" class="media-stream">
          <div v-for="n in 4" :key="n" class="media-stream__skeleton">
            <div class="skeleton" style="aspect-ratio: 3 / 4"></div>
          </div>
        </div>

        <div v-else-if="media[type].error" class="state" role="alert">
          <span class="state__mark">!</span>
          <h3>{{ MEDIA_CONFIG[type].title }}加载失败</h3>
          <p>{{ media[type].error }}</p>
          <button class="btn btn--ghost btn--sm" type="button" @click="loadMedia(type)">重新加载</button>
        </div>

        <div v-else-if="media[type].items.length" class="media-stream">
          <MediaCard
            v-for="item in media[type].items"
            :key="`${type}:${item.id}`"
            :item="item"
            :noun="MEDIA_CONFIG[type].noun"
            @select="openMedia(type, item.id, $event)"
          />
        </div>

        <div v-else class="state">
          <span class="state__mark">✦</span>
          <h3>{{ MEDIA_CONFIG[type].empty }}</h3>
          <p>上传作品后，这里会自动展示全站最新内容。</p>
        </div>
      </section>
    </div>

    <Teleport to="body">
      <div v-if="preview.open" class="preview" @click.self="closePreview">
        <article class="preview__dialog" role="dialog" aria-modal="true" aria-labelledby="media-preview-title">
          <button ref="previewClose" type="button" class="preview__close" aria-label="关闭详情" @click="closePreview">×</button>

          <div v-if="preview.loading" class="state preview__state">
            <span class="state__mark">…</span>
            <h3>正在加载详情</h3>
          </div>

          <div v-else-if="preview.error" class="state preview__state" role="alert">
            <span class="state__mark">!</span>
            <h3>详情加载失败</h3>
            <p>{{ preview.error }}</p>
            <button type="button" class="btn btn--ghost btn--sm" @click="openMedia(preview.type, preview.id)">重新加载</button>
          </div>

          <template v-else-if="preview.item">
            <div class="preview__image">
              <img v-if="!preview.broken" :src="preview.item.url" :alt="preview.item.category || MEDIA_CONFIG[preview.type].noun" @error="preview.broken = true" />
              <span v-else>图片暂时无法显示</span>
            </div>
            <div class="preview__body" :class="{ 'preview__body--no-uploader': !preview.item.uploader }">
              <span class="preview__tag">{{ MEDIA_CONFIG[preview.type].noun }}</span>
              <h2 id="media-preview-title">{{ preview.item.category || `${MEDIA_CONFIG[preview.type].noun} ${preview.item.id}` }}</h2>
              <div v-if="preview.item.uploader" class="uploader">
                <img v-if="preview.item.uploader.avatar" :src="preview.item.uploader.avatar" alt="" />
                <span v-else>{{ (preview.item.uploader.nickname || '漫').slice(0, 1) }}</span>
                <div><small>上传者</small><strong>{{ preview.item.uploader.nickname }}</strong></div>
              </div>
              <div class="preview__like">
                <button
                  type="button"
                  class="like-btn"
                  :class="{ 'is-liked': preview.item.liked }"
                  :aria-pressed="preview.item.liked"
                  :disabled="likeBusy"
                  @click="togglePreviewLike"
                >
                  <span aria-hidden="true">{{ preview.item.liked ? '♥' : '♡' }}</span>
                  {{ preview.item.liked ? '已点赞' : '点赞' }}
                </button>
                <strong>{{ preview.item.likeCount || 0 }}</strong>
              </div>
              <p v-if="likeError" class="error-text" role="alert">{{ likeError }}</p>
              <small>NO.{{ String(preview.item.id).padStart(4, '0') }}</small>
            </div>
          </template>
        </article>
      </div>
    </Teleport>
  </div>
</template>

<style scoped>
.home {
  padding-bottom: 8px;
}

.home > .container > .section:first-child {
  margin-top: 28px;
}

.home > .container > .home-activity {
  margin-top: 24px;
  margin-bottom: 0;
}

.shelf {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(158px, 190px));
  gap: 22px 18px;
}

.shelf__skeleton {
  display: flex;
  flex-direction: column;
}

.media-stream {
  column-count: 4;
  column-gap: 18px;
}

.media-stream__skeleton {
  margin-bottom: 18px;
  break-inside: avoid;
}

.preview {
  position: fixed;
  z-index: 100;
  inset: 0;
  display: grid;
  place-items: center;
  padding: 24px;
  background: rgba(23, 19, 31, 0.68);
}

.preview__dialog {
  position: relative;
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(220px, 0.6fr);
  width: min(900px, 100%);
  max-height: calc(100vh - 48px);
  border: 2px solid var(--ink);
  border-radius: 8px;
  overflow: hidden;
  background: var(--paper);
  box-shadow: 8px 8px 0 var(--ink);
}

.preview__close {
  position: absolute;
  z-index: 2;
  top: 12px;
  right: 12px;
  width: 34px;
  height: 34px;
  border: 2px solid var(--ink);
  border-radius: 50%;
  background: var(--paper-2);
  font-size: 22px;
  line-height: 1;
  box-shadow: 2px 2px 0 var(--ink);
}

.preview__image {
  display: grid;
  place-items: center;
  min-height: 420px;
  background: var(--paper-2);
  color: var(--muted);
}

.preview__image img {
  width: 100%;
  height: 100%;
  max-height: calc(100vh - 52px);
  object-fit: contain;
}

.preview__body {
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 12px;
  padding: 48px 28px 28px;
  border-left: 2px solid var(--ink);
}

.preview__like {
  display: flex;
  align-items: center;
  gap: 10px;
}

.uploader {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding-bottom: 14px;
  border-bottom: 1.5px dashed rgba(23, 19, 31, 0.28);
}

.uploader > img,
.uploader > span {
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  flex: none;
  border: 2px solid var(--ink);
  border-radius: 4px;
  object-fit: cover;
  background: var(--violet);
  color: #fff;
  font-weight: 800;
}

.uploader div {
  display: flex;
  flex-direction: column;
}

.uploader small {
  font-size: 10px;
  color: var(--muted);
}

.uploader strong {
  font-size: 12.5px;
}

.like-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 38px;
  padding: 6px 14px;
  border: 2px solid var(--ink);
  border-radius: 4px;
  background: var(--paper-2);
  color: var(--ink);
  font-size: 13px;
  font-weight: 800;
  box-shadow: 3px 3px 0 var(--ink);
  transition: transform 0.12s var(--ease), box-shadow 0.12s var(--ease);
}

.like-btn:hover:not(:disabled) {
  transform: translate(-1px, -1px);
  box-shadow: 4px 4px 0 var(--ink);
}

.like-btn:disabled {
  cursor: progress;
  opacity: 0.6;
}

.like-btn.is-liked {
  background: var(--violet);
  color: #fff;
}

.preview__body h2 {
  overflow-wrap: anywhere;
  font-family: var(--font-display);
  font-size: 28px;
}

.preview__body p,
.preview__body small {
  color: var(--muted);
}

.preview__tag {
  align-self: flex-start;
  padding: 3px 8px;
  border: 1.5px solid var(--ink);
  background: var(--violet);
  color: #fff;
  font-size: 11px;
  font-weight: 800;
}

.preview__state {
  grid-column: 1 / -1;
  min-height: 360px;
  border: 0;
}

@media (max-width: 900px) {
  .media-stream {
    column-count: 3;
  }
}

@media (max-width: 700px) {
  .shelf {
    grid-template-columns: repeat(auto-fill, minmax(140px, 1fr));
    gap: 18px 14px;
  }

  .media-stream {
    column-count: 2;
    column-gap: 14px;
  }

  .media-stream__skeleton {
    margin-bottom: 14px;
  }

  .preview {
    padding: 14px;
  }

  .preview__dialog {
    grid-template-columns: 1fr;
    overflow-y: auto;
  }

  .preview__image {
    min-height: 0;
    max-height: 62vh;
  }

  .preview__image img {
    max-height: 62vh;
  }

  .preview__body {
    padding: 22px;
    border-top: 2px solid var(--ink);
    border-left: 0;
    flex-direction: row;
    flex-wrap: wrap;
    align-items: center;
    justify-content: flex-start;
    column-gap: 12px;
    row-gap: 12px;
  }

  .preview__tag {
    order: 1;
  }

  .preview__body h2 {
    order: 2;
    flex: 0 0 100%;
  }

  /* 移动端：上传者与点赞按钮合并到同一行，昵称过长时截断 */
  .uploader {
    order: 3;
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

  .preview__like {
    order: 4;
    flex: 0 0 auto;
    margin-left: auto;
  }

  .preview__body--no-uploader .preview__like {
    margin-left: 0;
  }

  .preview__body .error-text {
    order: 5;
    flex: 0 0 100%;
  }

  .preview__body > small {
    order: 6;
    flex: 0 0 100%;
  }
}
</style>
