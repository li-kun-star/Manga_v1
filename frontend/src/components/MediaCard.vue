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
  border: 2px solid var(--ink);
  border-radius: 6px;
  overflow: hidden;
  background: var(--paper-2);
  box-shadow: 4px 4px 0 var(--ink);
  line-height: 0;
  transition: transform var(--duration-sm) var(--ease-out-strong), box-shadow var(--duration-sm) var(--ease-out-strong);
}

.media-card:focus-visible {
  transform: translate(-2px, -2px);
  box-shadow: 6px 6px 0 var(--violet);
}

@media (hover: hover) {
  .media-card:hover {
    transform: translate(-2px, -2px);
    box-shadow: 6px 6px 0 var(--violet);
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
  background:
    radial-gradient(circle, rgba(23, 19, 31, 0.16) 1px, transparent 1px),
    var(--paper-2);
  background-size: 10px 10px;
  font-family: var(--font-display);
  font-size: 50px;
  font-weight: 900;
  line-height: 1;
  color: var(--ink);
}

@media (max-width: 760px) {
  .media-card {
    margin-bottom: 14px;
  }
}
</style>
