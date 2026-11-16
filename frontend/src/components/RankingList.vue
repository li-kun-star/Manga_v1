<script setup>
defineProps({
  items: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false }
})
</script>

<template>
  <aside class="rank">
    <div class="rank__head">
      <h2>人气榜</h2>
      <span>按话数</span>
    </div>

    <div v-if="loading" class="rank__list">
      <div v-for="n in 3" :key="n" class="rank__row">
        <div class="skeleton" style="width: 38px; height: 52px"></div>
        <div style="flex: 1">
          <div class="skeleton" style="height: 11px; width: 70%"></div>
          <div class="skeleton" style="height: 9px; width: 40%; margin-top: 7px"></div>
        </div>
      </div>
    </div>

    <ol v-else class="rank__list">
      <li v-for="(item, index) in items.slice(0, 5)" :key="item.id">
        <RouterLink :to="`/comic/${item.id}`" class="rank__row">
          <span class="rank__no">{{ String(index + 1).padStart(2, '0') }}</span>
          <img v-if="item.cover" :src="item.cover" alt="" class="rank__cover" loading="lazy" />
          <span v-else class="rank__cover rank__cover--empty">{{ (item.title || '漫').slice(0, 1) }}</span>
          <span class="rank__info">
            <strong>{{ item.title }}</strong>
            <small>{{ item.totalChapters }} 话</small>
          </span>
        </RouterLink>
      </li>
    </ol>

    <p v-if="!loading && items.length === 0" class="rank__empty">暂无上榜作品</p>
  </aside>
</template>

<style scoped>
.rank {
  align-self: start;
  border: 2px solid var(--ink);
  border-radius: 6px;
  background: var(--paper-2);
  box-shadow: 5px 5px 0 var(--ink);
}

.rank__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding: 12px 14px;
  border-bottom: 2px solid var(--ink);
  background: var(--ink);
  color: #fff;
}

.rank__head h2 {
  font-family: var(--font-display);
  font-size: 17px;
  font-weight: 900;
  letter-spacing: 0.04em;
}

.rank__head span {
  font-size: 10.5px;
  color: rgba(255, 255, 255, 0.68);
}

.rank__list {
  display: flex;
  flex-direction: column;
  margin: 0;
  padding: 6px;
  list-style: none;
}

.rank__row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 7px;
  border-radius: 3px;
  transition: background 0.14s;
}

.rank__row:hover {
  background: rgba(106, 75, 255, 0.12);
}

.rank__no {
  width: 22px;
  flex: none;
  font-family: var(--font-display);
  font-size: 15px;
  font-weight: 900;
  font-style: italic;
  color: var(--ink);
  line-height: 1;
}

.rank__row:first-child .rank__no {
  color: var(--violet);
}

.rank__cover {
  width: 36px;
  height: 50px;
  border: 1.5px solid var(--ink);
  border-radius: 2px;
  object-fit: cover;
  flex: none;
  background: var(--paper-2);
}

.rank__cover--empty {
  display: grid;
  place-items: center;
  font-family: var(--font-display);
  font-weight: 900;
  color: var(--ink);
}

.rank__info {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.rank__info strong {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12.5px;
  font-weight: 800;
}

.rank__info small {
  margin-top: 2px;
  font-size: 10.5px;
  color: var(--muted);
}

.rank__empty {
  padding: 18px 14px 20px;
  text-align: center;
  font-size: 12px;
  color: var(--muted);
}
</style>
