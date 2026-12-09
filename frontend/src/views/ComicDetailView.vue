<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { fetchComic, fetchEpisodes } from '../api/comic'
import { chapterLabel } from '../utils/comicAssets'
import { toast } from '../composables/useToast'
import { useSlidingIndicator } from '../composables/useSlidingIndicator'
import { markComicTransition, transitionState } from '../utils/viewTransition'

const props = defineProps({
  id: { type: String, required: true }
})

const comic = ref(null)
const episodes = ref([])
const loading = ref(true)
const error = ref('')
const sortDesc = ref(true)
const activeGroup = ref(0)
const groupTabs = ref(null)
const jumpValue = ref('')
const progress = ref(null)
const coverBroken = ref(false)

const GROUP_SIZE = 50

const sortedEpisodes = computed(() => (sortDesc.value ? [...episodes.value].reverse() : episodes.value))
const groups = computed(() => {
  const chunks = []
  for (let index = 0; index < sortedEpisodes.value.length; index += GROUP_SIZE) {
    const list = sortedEpisodes.value.slice(index, index + GROUP_SIZE)
    const first = list[0]?.epNo
    const last = list[list.length - 1]?.epNo
    const label = list.length > 1 ? `${Math.min(first, last)}–${Math.max(first, last)} 话` : `${first} 话`
    chunks.push({ label, list })
  }
  return chunks
})
const currentGroup = computed(() => groups.value[activeGroup.value]?.list || [])
const latestEpisode = computed(() => episodes.value.at(-1) || null)

useSlidingIndicator(groupTabs, {
  tabSelector: '.group-tab',
  activeSelector: '.group-tab.is-active'
})

const continueTarget = computed(() => {
  if (!comic.value) return null
  if (progress.value?.epNo) {
    return {
      path: `/read/${comic.value.id}/${progress.value.epNo}`,
      label: `继续阅读 ${chapterLabel(progress.value.epNo)}`
    }
  }
  const first = episodes.value[0]
  if (!first) return null
  return { path: `/read/${comic.value.id}/${first.epNo}`, label: '从第 1 话开始' }
})

function readProgress() {
  try {
    progress.value = JSON.parse(localStorage.getItem(`manga:progress:${props.id}`) || 'null')
  } catch {
    progress.value = null
  }
}

async function load() {
  loading.value = true
  error.value = ''
  activeGroup.value = 0
  coverBroken.value = false
  readProgress()

  try {
    comic.value = await fetchComic(props.id)
  } catch (err) {
    comic.value = null
    error.value = err.message
    loading.value = false
    return
  }

  try {
    episodes.value = await fetchEpisodes(props.id)
  } catch (err) {
    episodes.value = []
    if (err.status !== 404) error.value = err.message
  } finally {
    loading.value = false
  }
}

function jump() {
  const target = Number(jumpValue.value)
  if (!target) return
  const exists = episodes.value.some((ep) => ep.epNo === target)
  if (!exists) {
    toast('没有这一话，检查一下话号', 'error')
    return
  }
  const index = sortedEpisodes.value.findIndex((ep) => ep.epNo === target)
  if (index >= 0) activeGroup.value = Math.floor(index / GROUP_SIZE)
  jumpValue.value = ''
}

watch(
  () => props.id,
  () => load()
)

onMounted(load)
</script>

<template>
  <div class="detail container">
    <div v-if="loading" class="detail-loading">
      <div class="skeleton" style="width: 210px; height: 280px"></div>
      <div class="detail-loading__info">
        <div class="skeleton" style="height: 34px; width: 55%"></div>
        <div class="skeleton" style="height: 12px; width: 38%; margin-top: 14px"></div>
        <div class="skeleton" style="height: 12px; width: 70%; margin-top: 9px"></div>
      </div>
    </div>

    <div v-else-if="error && !comic" class="state">
      <span class="state__mark">!</span>
      <h3>没有找到这部漫画</h3>
      <p>{{ error }}</p>
      <div style="display: flex; gap: 10px">
        <button type="button" class="btn btn--ghost btn--sm" @click="load">重新加载</button>
        <RouterLink to="/comics" class="btn btn--primary btn--sm">返回漫画库</RouterLink>
      </div>
    </div>

    <template v-else-if="comic">
      <nav class="crumb" aria-label="面包屑">
        <RouterLink to="/comics" @click="markComicTransition(comic.id)">漫画库</RouterLink>
        <span>/</span>
        <span>NO.{{ String(comic.id).padStart(3, '0') }}</span>
      </nav>

      <section class="detail-hero">
        <div
          class="detail-cover"
          :style="transitionState.activeComicId === String(comic.id) ? { viewTransitionName: 'comic-cover-shared' } : undefined"
        >
          <img v-if="comic.cover && !coverBroken" :src="comic.cover" :alt="`${comic.title} 封面`" @error="coverBroken = true" />
          <div v-else class="detail-cover__fallback">{{ comic.title.slice(0, 1) }}</div>
        </div>

        <div class="detail-info">
          <h1
            class="detail-title"
            :style="transitionState.activeComicId === String(comic.id) ? { viewTransitionName: 'comic-title-shared' } : undefined"
          >{{ comic.title }}</h1>

          <div class="detail-chips">
            <span class="chip">全 {{ comic.totalChapters }} 话</span>
            <span class="chip chip--pink">连载中</span>
          </div>

          <p class="detail-desc">
            共收录 {{ episodes.length }} 话{{ latestEpisode ? `，最近更新至${chapterLabel(latestEpisode.epNo)}（${latestEpisode.totalPage} 页）` : '' }}。
          </p>

          <div class="detail-actions">
            <RouterLink v-if="continueTarget" :to="continueTarget.path" class="btn btn--primary">
              {{ continueTarget.label }}
            </RouterLink>
            <a href="#chapters" class="btn btn--ghost">章节目录</a>
          </div>

          <p v-if="progress" class="detail-progress">
            上次读到{{ chapterLabel(progress.epNo) }} · 第 {{ progress.page }} 页
          </p>
        </div>

        <span class="detail-stamp" aria-hidden="true">連載中</span>
      </section>

      <div class="detail-body">
        <section id="chapters" class="chapters">
          <header class="chapters__head">
            <h2 class="section-title">章节目录</h2>
            <div class="chapters__tools">
              <form class="jump" @submit.prevent="jump">
                <input v-model="jumpValue" class="input" type="number" min="1" placeholder="跳转话号" aria-label="跳转到指定话号" />
                <button type="submit" class="btn btn--ghost btn--sm">跳转</button>
              </form>
              <button type="button" class="btn btn--ghost btn--sm" @click="sortDesc = !sortDesc">
                {{ sortDesc ? '最新优先' : '最早优先' }}
              </button>
            </div>
          </header>

          <div v-if="groups.length" ref="groupTabs" class="group-tabs" role="tablist" aria-label="话数分组">
            <button
              v-for="(group, index) in groups"
              :key="group.label"
              type="button"
              class="group-tab"
              :class="{ 'is-active': index === activeGroup }"
              role="tab"
              :aria-selected="index === activeGroup"
              @click="activeGroup = index"
            >
              {{ group.label }}
            </button>
          </div>

          <div v-if="currentGroup.length" class="chapter-grid">
            <RouterLink
              v-for="ep in currentGroup"
              :key="ep.epNo"
              :to="`/read/${comic.id}/${ep.epNo}`"
              class="chapter"
              :class="{ 'is-read': progress?.epNo === ep.epNo }"
            >
              <span class="chapter__no">{{ String(ep.epNo).padStart(2, '0') }}</span>
              <span class="chapter__body">
                <strong>{{ chapterLabel(ep.epNo) }}</strong>
                <small>{{ ep.totalPage }} 页</small>
              </span>
              <span class="chapter__go" aria-hidden="true">→</span>
            </RouterLink>
          </div>

          <div v-else class="state">
            <span class="state__mark">✦</span>
            <h3>还没有章节目录</h3>
            <p>章节信息会随漫画资源一起写入。当前接口没有返回任何一话。</p>
          </div>
        </section>

        <aside class="detail-side">
          <div class="side-card">
            <p class="side-card__label">阅读记录</p>
            <template v-if="progress">
              <h3>{{ chapterLabel(progress.epNo) }}</h3>
              <p>第 {{ progress.page }} 页 · 保存在本机浏览器</p>
              <RouterLink :to="`/read/${comic.id}/${progress.epNo}`" class="btn btn--ghost btn--sm">继续阅读</RouterLink>
            </template>
            <template v-else>
              <h3>还没有开始</h3>
              <p>打开任意一话后，这里会记住你的阅读位置。</p>
              <RouterLink v-if="continueTarget" :to="continueTarget.path" class="btn btn--ghost btn--sm">现在开始</RouterLink>
            </template>
          </div>
        </aside>
      </div>
    </template>
  </div>
</template>

<style scoped>
.detail {
  padding-top: 24px;
  padding-bottom: 10px;
}

.detail-loading {
  display: flex;
  gap: 30px;
  padding-top: 20px;
}

.detail-loading__info {
  flex: 1;
  padding-top: 18px;
}

.crumb {
  display: flex;
  gap: 7px;
  margin-bottom: 12px;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.05em;
  color: var(--muted);
}

.crumb a:hover {
  color: var(--violet-deep);
  text-decoration: underline;
  text-underline-offset: 3px;
}

.detail-hero {
  position: relative;
  display: flex;
  align-items: flex-start;
  gap: 30px;
  padding: 24px;
  border: 1px solid rgba(255, 255, 255, 0.09);
  border-radius: 22px;
  background: var(--surface-card);
  box-shadow: var(--shadow-raised);
  overflow: hidden;
}

.detail-hero::before {
  display: none;
}

.detail-cover {
  position: relative;
  z-index: 1;
  width: 204px;
  aspect-ratio: 3 / 4;
  flex: none;
  border: 1px solid rgba(255, 255, 255, 0.14);
  border-radius: 14px;
  overflow: hidden;
  background: var(--well);
  box-shadow: 0 18px 34px rgba(0, 0, 0, 0.55);
}

.detail-cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.detail-cover__fallback {
  display: grid;
  place-items: center;
  width: 100%;
  height: 100%;
  font-family: var(--font-display);
  font-size: 64px;
  font-weight: 900;
}

.detail-info {
  position: relative;
  z-index: 1;
  flex: 1;
  min-width: 0;
  padding-top: 4px;
}

.detail-title {
  font-family: var(--font-display);
  font-size: clamp(28px, 3.4vw, 42px);
  font-weight: 900;
  line-height: 1.22;
  letter-spacing: 0.01em;
}

.detail-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 14px;
}

.detail-desc {
  max-width: 58ch;
  margin-top: 12px;
  font-size: 12.5px;
  line-height: 1.8;
  color: var(--muted);
}

.detail-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 20px;
}

.detail-progress {
  display: inline-block;
  margin-top: 16px;
  padding: 4px 12px;
  border: 1px dashed var(--line-dashed);
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 500;
  color: var(--gold-bright);
}

.detail-stamp {
  position: absolute;
  z-index: 1;
  right: 18px;
  top: 18px;
  padding: 3px 8px;
  border: 2px solid var(--pink);
  color: var(--pink);
  font-family: var(--font-jp);
  font-size: 11px;
  font-weight: 900;
  letter-spacing: 0.12em;
  transform: rotate(6deg);
}

.detail-body {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 250px;
  gap: 30px;
  padding-top: 32px;
}

.chapters {
  min-width: 0;
}

.chapters__head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
  margin-bottom: 14px;
  padding-bottom: 10px;
  border-bottom: 1px dashed var(--line-dashed);
}

.chapters__tools {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.jump {
  display: flex;
  align-items: center;
  gap: 6px;
}

.jump .input {
  width: 118px;
  min-height: 34px;
  padding: 4px 10px;
  font-size: 12px;
}

.group-tabs {
  position: relative;
  display: flex;
  gap: 6px;
  overflow-x: auto;
  padding-bottom: 4px;
  margin-bottom: 12px;
  scrollbar-width: none;
  --tab-indicator-bg: rgba(216, 191, 140, 0.18);
  --tab-indicator-border: 1px solid rgba(216, 191, 140, 0.45);
  --tab-indicator-shadow: none;
  --tab-indicator-radius: 999px;
}

.group-tabs::-webkit-scrollbar {
  display: none;
}

.group-tab {
  position: relative;
  z-index: 1;
  flex: none;
  padding: 5px 12px;
  border: 1px solid rgba(255, 255, 255, 0.12);
  border-radius: 999px;
  background: var(--surface-card);
  color: var(--ink-2);
  font-size: 11.5px;
  font-weight: 500;
  transition: color 0.14s;
}

.group-tab:hover {
  color: var(--ink);
}

.group-tab.is-active {
  background: rgba(216, 191, 140, 0.18);
  border-color: var(--gold);
  color: var(--gold-bright);
}

.group-tabs.has-sliding-tabs .group-tab.is-active {
  background: transparent;
  border-color: transparent;
  box-shadow: none;
}

.chapter-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(148px, 1fr));
  gap: 10px;
}

.chapter {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 10px 12px;
  border: 1px solid rgba(255, 255, 255, 0.09);
  border-radius: 13px;
  background: var(--surface-card);
  box-shadow: var(--shadow-orb);
  transition: border-color 0.16s, transform 0.16s;
}

.chapter:hover {
  border-color: rgba(216, 191, 140, 0.5);
  transform: translateY(-2px);
}

.chapter.is-read {
  background: rgba(216, 191, 140, 0.1);
  border-color: rgba(216, 191, 140, 0.34);
}

.chapter__no {
  width: 24px;
  flex: none;
  font-family: var(--font-display);
  font-size: 13px;
  font-style: italic;
  font-weight: 900;
  color: var(--violet);
}

.chapter__body {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.chapter__body strong {
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.chapter__body small {
  font-size: 10px;
  color: var(--muted);
}

.chapter__go {
  margin-left: auto;
  font-size: 11px;
  font-weight: 800;
}

.detail-side {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.side-card {
  padding: 16px;
  border: 1px solid rgba(255, 255, 255, 0.09);
  border-radius: 18px;
  background: var(--surface-card);
  box-shadow: var(--shadow-raised);
}

.side-card__label {
  font-size: 10px;
  letter-spacing: 0.2em;
  font-weight: 900;
  color: var(--violet);
}

.side-card h3 {
  margin-top: 6px;
  font-family: var(--font-display);
  font-size: 18px;
  font-weight: 900;
}

.side-card p {
  margin-top: 4px;
  font-size: 11.5px;
  color: var(--muted);
}

.side-card .btn {
  margin-top: 12px;
}

@media (max-width: 900px) {
  .detail-body {
    grid-template-columns: 1fr;
  }

  .detail-side {
    flex-direction: row;
  }

  .side-card {
    flex: 1;
  }
}

@media (max-width: 680px) {
  .detail-hero {
    flex-direction: column;
    gap: 18px;
    padding: 18px;
  }

  .detail-cover {
    width: 142px;
  }

  .detail-stamp {
    display: none;
  }

  .chapter-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .detail-side {
    flex-direction: column;
  }
}
</style>
