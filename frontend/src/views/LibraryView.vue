<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { fetchComics } from '../api/comic'
import ComicCard from '../components/ComicCard.vue'
import { landStyle, scrollListTo } from '../utils/listLanding'

const route = useRoute()
const router = useRouter()

const comics = ref([])
const loading = ref(true)
const error = ref('')
const keyword = ref(String(route.query.q || ''))
const sortBy = ref('default')
const pageNum = ref(1)
const pageSize = 20
const total = ref(0)
const toolbarRef = ref(null)

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / pageSize)))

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
  } catch (err) {
    comics.value = []
    total.value = 0
    if (err.status !== 404) error.value = err.message
  } finally {
    loading.value = false
  }
}

async function submit() {
  const q = keyword.value.trim()
  keyword.value = q
  router.replace({ name: 'library', query: q ? { q } : {} })
  pageNum.value = 1
  await load()
  await nextTick()
  scrollListTo(toolbarRef.value)
}

async function changePage(delta) {
  const next = pageNum.value + delta
  if (next < 1 || next > totalPages.value) return
  pageNum.value = next
  await load()
  await nextTick()
  scrollListTo(toolbarRef.value)
}

function reset() {
  keyword.value = ''
  submit()
}

watch(
  () => route.query.q,
  async (value) => {
    const q = String(value || '')
    if (q === keyword.value) return
    keyword.value = q
    pageNum.value = 1
    await load()
    await nextTick()
    scrollListTo(toolbarRef.value)
  }
)

watch(sortBy, async () => {
  pageNum.value = 1
  await load()
  await nextTick()
  scrollListTo(toolbarRef.value)
})

onMounted(load)
</script>

<template>
  <div class="library container" :aria-busy="loading">
    <header class="library__head">
      <div class="library__title-wrap">
        <h1>漫画库</h1>
        <span class="library__count">{{ loading ? '—' : total }} 部</span>
      </div>
      <p class="library__sub">按名称检索，按话数排序，点开封面进入目录。</p>
    </header>

    <div ref="toolbarRef" class="toolbar">
      <form class="toolbar__search" @submit.prevent="submit">
        <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="2">
          <circle cx="11" cy="11" r="7" />
          <path d="m16.6 16.6 3.4 3.4" stroke-linecap="round" />
        </svg>
        <input v-model="keyword" type="search" placeholder="输入漫画名…" aria-label="按漫画名搜索" />
        <button v-if="keyword" type="button" class="toolbar__clear" aria-label="清空搜索" @click="((keyword = ''), submit())">×</button>
      </form>

      <label class="toolbar__sort">
        <span>排序</span>
        <select v-model="sortBy" class="select">
          <option value="default">默认上架顺序</option>
          <option value="chapters-desc">话数从多到少</option>
          <option value="chapters-asc">话数从少到多</option>
          <option value="title">按名称</option>
        </select>
      </label>
    </div>

    <div v-if="loading" class="grid">
      <div v-for="n in 10" :key="n" class="grid__skeleton">
        <div class="skeleton" style="aspect-ratio: 3/4"></div>
        <div class="grid__skeleton-title skeleton"></div>
        <div class="grid__skeleton-meta skeleton"></div>
      </div>
    </div>

    <div v-else-if="error" class="state">
      <span class="state__mark">!</span>
      <h3>漫画库加载失败</h3>
      <p>{{ error }}</p>
      <button type="button" class="btn btn--ghost btn--sm" @click="load">重新加载</button>
    </div>

    <div v-else-if="comics.length" class="grid">
      <ComicCard
        v-for="(comic, index) in comics"
        :key="comic.id"
        :comic="comic"
        class="list-land-item"
        :style="landStyle(index)"
      />
    </div>

    <div v-else class="state">
      <span class="state__mark">✦</span>
      <h3>{{ keyword.trim() ? '没有匹配的漫画' : '漫画库还没有作品' }}</h3>
      <p v-if="keyword.trim()">换一个关键词试试，或者清空搜索查看全部作品。</p>
      <p v-else>后端列表暂为空。管理员上架漫画后，这里会自动出现。</p>
      <button v-if="keyword.trim()" type="button" class="btn btn--ghost btn--sm" @click="reset">查看全部</button>
      <RouterLink v-else to="/admin" class="btn btn--primary btn--sm">去管理台</RouterLink>
    </div>

    <nav v-if="!loading && !error && totalPages > 1" class="pager" aria-label="分页">
      <button type="button" class="btn btn--ghost btn--sm" :disabled="pageNum <= 1" @click="changePage(-1)">上一页</button>
      <span>{{ pageNum }} / {{ totalPages }}</span>
      <button type="button" class="btn btn--ghost btn--sm" :disabled="pageNum >= totalPages" @click="changePage(1)">下一页</button>
    </nav>
  </div>
</template>

<style scoped>
.library {
  padding-top: 26px;
}

.library__head {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 6px 16px;
  padding-bottom: 14px;
  border-bottom: 2px solid var(--ink);
}

.library__title-wrap {
  display: flex;
  align-items: baseline;
  gap: 12px;
}

.library__head h1 {
  font-family: var(--font-display);
  font-size: 34px;
  font-weight: 900;
  letter-spacing: 0.04em;
}

.library__count {
  padding: 1px 7px;
  border: 1.5px solid var(--ink);
  border-radius: 2px;
  background: var(--violet);
  color: #fff;
  font-size: 11px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}

.library__sub {
  font-size: 12px;
  color: var(--muted);
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin: 20px 0 24px;
}

.toolbar__search {
  position: relative;
  display: flex;
  align-items: center;
  gap: 9px;
  width: min(400px, 100%);
  height: 42px;
  padding: 0 12px;
  border: 2px solid var(--ink);
  border-radius: 4px;
  background: var(--surface);
  color: var(--ink);
}

.toolbar__search:focus-within {
  box-shadow: 3px 3px 0 var(--violet);
}

.toolbar__search input {
  flex: 1;
  min-width: 0;
  border: 0;
  background: transparent;
  font-size: 13px;
  outline: none;
}

.toolbar__clear {
  width: 22px;
  height: 22px;
  border: 1.5px solid var(--ink);
  border-radius: 2px;
  background: var(--paper-2);
  color: var(--ink);
  line-height: 1;
  font-size: 14px;
  font-weight: 800;
}

.toolbar__sort {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  font-weight: 700;
  color: var(--muted);
}

.toolbar__sort .select {
  width: 166px;
  min-height: 40px;
  font-size: 12.5px;
}

.grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(164px, 1fr));
  gap: 26px 20px;
}

.grid__skeleton {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 0;
}

.grid__skeleton-title {
  height: 41px;
  width: 82%;
}

.grid__skeleton-meta {
  height: 19px;
  width: 44%;
  margin-top: -5px;
}

.pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
  margin-top: 26px;
  font-size: 12px;
  color: var(--muted);
  font-variant-numeric: tabular-nums;
}

@media (max-width: 640px) {
  .library__head h1 {
    font-size: 28px;
  }

  .toolbar {
    flex-direction: column;
    align-items: stretch;
  }

  .toolbar__sort {
    justify-content: space-between;
  }

  .toolbar__sort .select {
    flex: 1;
    width: auto;
  }

  .grid {
    grid-template-columns: repeat(auto-fill, minmax(136px, 1fr));
    gap: 20px 12px;
  }
}
</style>
