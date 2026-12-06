<script setup>
import { computed, onMounted, ref } from 'vue'
import { fetchCurrentActivity } from '../api/activity'

const activity = ref(null)
const broken = ref(false)

const STATUS_LABEL = {
  active: '投票中',
  upcoming: '即将开始',
  ended: '结果公布'
}

const RESULT_VISIBLE_MS = 7 * 24 * 60 * 60 * 1000

const statusLabel = computed(() => STATUS_LABEL[activity.value?.status] || '活动')
const visible = computed(() => {
  const item = activity.value
  if (!item) return false
  if (item.status !== 'ended') return true
  const endTime = new Date(item.endTime).getTime()
  if (!Number.isFinite(endTime)) return true
  return Date.now() - endTime <= RESULT_VISIBLE_MS
})
const rangeText = computed(() => {
  const item = activity.value
  if (!item) return ''
  return `${shortDate(item.startTime)} - ${shortDate(item.endTime)}`
})

function shortDate(value) {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  return `${date.getMonth() + 1}.${String(date.getDate()).padStart(2, '0')}`
}

onMounted(async () => {
  try {
    activity.value = await fetchCurrentActivity()
  } catch {
    activity.value = null
  }
})
</script>

<template>
  <RouterLink
    v-if="activity && visible"
    :to="`/activity/${activity.id}`"
    class="activity-banner"
    :class="`is-${activity.status}`"
  >
    <span class="activity-banner__cover">
      <img
        v-if="activity.coverUrl && !broken"
        :src="activity.coverUrl"
        alt=""
        loading="lazy"
        @error="broken = true"
      />
      <span v-else class="activity-banner__fallback">祭</span>
    </span>
    <span class="activity-banner__body">
      <span class="activity-banner__meta">
        <em class="activity-banner__status">{{ statusLabel }}</em>
        <small>{{ rangeText }}</small>
      </span>
      <strong class="activity-banner__title">{{ activity.title }}</strong>
      <small v-if="activity.theme" class="activity-banner__theme">{{ activity.theme }}</small>
    </span>
    <span class="activity-banner__cta">进入活动 →</span>
  </RouterLink>
</template>

<style scoped>
.activity-banner {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 18px;
  padding: 12px 16px;
  border: 2px solid var(--ink);
  border-radius: 6px;
  background: var(--paper-2);
  box-shadow: 4px 4px 0 var(--ink);
  transition: transform var(--duration-sm) var(--ease-out-strong), box-shadow var(--duration-sm) var(--ease-out-strong);
}

@media (hover: hover) {
  .activity-banner:hover {
    transform: translate(-2px, -2px);
    box-shadow: 6px 6px 0 var(--violet);
  }
}

.activity-banner__cover {
  flex: none;
  display: grid;
  place-items: center;
  width: 56px;
  height: 56px;
  overflow: hidden;
  border: 2px solid var(--ink);
  border-radius: 4px;
  background: var(--paper);
}

.activity-banner__cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.activity-banner__fallback {
  font-family: var(--font-display);
  font-size: 22px;
  font-weight: 900;
  color: var(--ink);
}

.activity-banner__body {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.activity-banner__meta {
  display: flex;
  align-items: center;
  gap: 8px;
}

.activity-banner__meta small {
  font-size: 11px;
  color: var(--muted);
}

.activity-banner__status {
  padding: 0 6px;
  border: 1.5px solid var(--ink);
  border-radius: 3px;
  background: var(--violet);
  color: #fff;
  font-size: 10.5px;
  font-style: normal;
  font-weight: 800;
}

.activity-banner.is-ended .activity-banner__status {
  background: var(--gold);
  color: var(--ink);
}

.activity-banner.is-upcoming .activity-banner__status {
  background: var(--paper);
  color: var(--ink);
}

.activity-banner__title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-family: var(--font-display);
  font-size: 18px;
  font-weight: 900;
  letter-spacing: 0.02em;
}

.activity-banner__theme {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 11.5px;
  color: var(--muted);
}

.activity-banner__cta {
  margin-left: auto;
  flex: none;
  font-size: 12px;
  font-weight: 800;
  color: var(--violet-deep);
}

@media (max-width: 640px) {
  .activity-banner {
    gap: 10px;
    padding: 10px 12px;
  }

  .activity-banner__cover {
    width: 44px;
    height: 44px;
  }

  .activity-banner__title {
    font-size: 15px;
  }

  .activity-banner__cta {
    display: none;
  }
}
</style>
