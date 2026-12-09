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
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: 14px;
  overflow: hidden;
  background: var(--surface-card);
  box-shadow: var(--shadow-raised);
  transition: transform 220ms var(--motion-ease-morph), border-color 180ms ease;
}

@media (hover: hover) {
  .comic-card:hover .comic-card__cover {
    transform: translateY(-4px);
    border-color: rgba(216, 191, 140, 0.45);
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
  background: var(--well);
}

.comic-card__fallback span {
  font-size: 44px;
  font-weight: 600;
  color: var(--gold-bright);
}

.comic-card__chip {
  position: absolute;
  left: 8px;
  bottom: 8px;
  padding: 3px 9px;
  border: 1px solid rgba(255, 255, 255, 0.22);
  border-radius: 999px;
  background: rgba(0, 0, 0, 0.62);
  backdrop-filter: blur(10px);
  color: #ffffff;
  font-size: 10.5px;
  font-weight: 500;
}

.comic-card__body h3 {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  min-height: 2.7em;
  font-size: 14.5px;
  font-weight: 600;
  line-height: 1.35;
  color: var(--ink);
}

.comic-card__body p {
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
