<script setup>
import { computed, ref } from 'vue'

const props = defineProps({
  item: { type: Object, required: true },
  noun: { type: String, required: true }
})

const emit = defineEmits(['select'])
const broken = ref(false)
const label = computed(() => props.item.category || `${props.noun} ${props.item.id}`)
</script>

<template>
  <button type="button" class="media-card" :data-media-id="item.id" :aria-label="`${label}，查看大图`" @click="emit('select', $event)">
    <img v-if="item.url && !broken" :src="item.url" :alt="label" loading="lazy" @error="broken = true" />
    <span v-else class="media-card__fallback">{{ noun.slice(0, 1) }}</span>
  </button>
</template>

<style scoped>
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
}

@media (hover: hover) {
  .media-card:hover {
    transform: translateY(-4px);
    border-color: rgba(216, 191, 140, 0.44);
    box-shadow: 0 14px 28px rgba(0, 0, 0, 0.48), var(--shadow-raised);
  }
}

.media-card img {
  display: block;
  width: 100%;
  height: auto;
}

.media-card__fallback {
  display: grid;
  place-items: center;
  width: 100%;
  aspect-ratio: 4 / 3;
  background: var(--well);
  font-size: 42px;
  font-weight: 600;
  line-height: 1;
  color: var(--gold-bright);
}

@media (max-width: 760px) {
  .media-card {
    margin-bottom: 14px;
  }
}
</style>
