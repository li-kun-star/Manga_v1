<script setup>
import { computed, ref } from 'vue'

const props = defineProps({
  comic: { type: Object, required: true },
  showProgress: { type: Boolean, default: true }
})

const broken = ref(false)
const initial = computed(() => (props.comic.title || '漫').slice(0, 1))
</script>

<template>
  <RouterLink :to="`/comic/${comic.id}`" class="comic-card">
    <div class="comic-card__cover">
      <img v-if="comic.cover && !broken" :src="comic.cover" :alt="`${comic.title} 封面`" loading="lazy" @error="broken = true" />
      <div v-else class="comic-card__fallback">
        <span>{{ initial }}</span>
      </div>
      <span class="comic-card__chip">{{ comic.totalChapters }} 话</span>
    </div>
    <div class="comic-card__body">
      <h3>{{ comic.title }}</h3>
      <p v-if="showProgress">全 {{ comic.totalChapters }} 话</p>
      <p v-else>排序 {{ comic.sort }}</p>
    </div>
  </RouterLink>
</template>

<style scoped>
.comic-card {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 0;
}

.comic-card__cover {
  position: relative;
  aspect-ratio: 3 / 4;
  border: 2px solid var(--ink);
  border-radius: 4px;
  overflow: hidden;
  background: var(--paper-2);
  box-shadow: 4px 4px 0 var(--ink);
  transition: transform var(--duration-sm) var(--ease-out-strong), box-shadow var(--duration-sm) var(--ease-out-strong);
}

@media (hover: hover) {
  .comic-card:hover .comic-card__cover {
    transform: translate(-2px, -2px);
    box-shadow: 6px 6px 0 var(--violet);
  }
}

.comic-card__cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.comic-card__fallback {
  display: grid;
  place-items: center;
  width: 100%;
  height: 100%;
  background:
    radial-gradient(circle, rgba(23, 19, 31, 0.16) 1px, transparent 1px),
    var(--paper-2);
  background-size: 10px 10px;
}

.comic-card__fallback span {
  font-family: var(--font-display);
  font-size: 50px;
  font-weight: 900;
  color: var(--ink);
}

.comic-card__chip {
  position: absolute;
  left: 7px;
  bottom: 7px;
  padding: 2px 7px;
  border: 1.5px solid var(--ink);
  border-radius: 2px;
  background: var(--paper-2);
  color: var(--ink);
  font-size: 10.5px;
  font-weight: 800;
}

.comic-card__body h3 {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  min-height: 2.7em;
  font-family: var(--font-display);
  font-size: 15px;
  font-weight: 800;
  line-height: 1.35;
  color: var(--ink);
}

.comic-card__body p {
  margin-top: 2px;
  font-size: 11px;
  color: var(--muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
