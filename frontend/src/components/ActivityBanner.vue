<script setup>
import { computed, onMounted, ref } from 'vue'
import { fetchCurrentActivity } from '../api/activity'
import { markActivityTransition, transitionState } from '../utils/viewTransition'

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
    :style="transitionState.activeActivityId === String(activity.id) ? { viewTransitionName: 'activity-hero-shared' } : undefined"
    @click="markActivityTransition(activity.id)"
  >
    <span
      class="activity-banner__cover"
      :style="transitionState.activeActivityId === String(activity.id) ? { viewTransitionName: 'activity-cover-shared' } : undefined"
    >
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
      <strong
        class="activity-banner__title"
        :style="transitionState.activeActivityId === String(activity.id) ? { viewTransitionName: 'activity-title-shared' } : undefined"
      >{{ activity.title }}</strong>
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
  padding: 13px 18px;
  border: 1px dashed rgba(216, 191, 140, 0.38);
  border-radius: 18px;
  background:
    radial-gradient(circle at 90% 50%, rgba(216, 191, 140, 0.14), transparent 55%),
    var(--surface-card);
  box-shadow: var(--shadow-raised);
  transition: transform 200ms var(--motion-ease-morph), border-color 180ms ease;
}

@media (hover: hover) {
  .activity-banner:hover {
    transform: translateY(-2px);
    border-color: var(--gold);
  }
}

.activity-banner__cover {
  flex: none;
  display: grid;
  place-items: center;
  width: 52px;
  height: 52px;
  overflow: hidden;
  border: 1px solid rgba(255, 255, 255, 0.14);
  border-radius: 12px;
  background: var(--well);
}

.activity-banner__cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.activity-banner__fallback {
  font-size: 20px;
  font-weight: 600;
  color: var(--gold-bright);
}

.activity-banner__body {
  display: flex;
  flex-direction: column;
  gap: 3px;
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
  font-family: var(--font-mono);
}

.activity-banner__status {
  padding: 2px 9px;
  border: 1px solid rgba(34, 197, 94, 0.36);
  border-radius: 999px;
  background: rgba(34, 197, 94, 0.16);
  color: var(--green-soft);
  font-size: 11px;
  font-style: normal;
  font-weight: 500;
}

.activity-banner.is-ended .activity-banner__status {
  background: rgba(216, 191, 140, 0.16);
  border-color: rgba(216, 191, 140, 0.36);
  color: var(--gold-bright);
}

.activity-banner.is-upcoming .activity-banner__status {
  background: rgba(245, 160, 74, 0.14);
  border-color: rgba(245, 160, 74, 0.34);
  color: var(--amber);
}

.activity-banner__title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 15.5px;
  font-weight: 600;
  color: var(--ink);
}

.activity-banner__theme {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
  color: var(--ink-2);
}

.activity-banner__cta {
  margin-left: auto;
  flex: none;
  padding: 7px 14px;
  border-radius: 999px;
  background: rgba(0, 0, 0, 0.52);
  border: 1px solid rgba(255, 255, 255, 0.22);
  font-size: 12px;
  font-weight: 500;
  color: #ffffff;
}

@media (max-width: 640px) {
  .activity-banner {
    gap: 10px;
    padding: 11px 14px;
  }

  .activity-banner__cover {
    width: 44px;
    height: 44px;
  }

  .activity-banner__title {
    font-size: 14.5px;
  }

  .activity-banner__cta {
    display: none;
  }
}
</style>
