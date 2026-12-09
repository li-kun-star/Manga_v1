<script setup>
import { ref, watch } from 'vue'
import { pauseToasts, resumeToasts, toasts } from '../composables/useToast'

const announcement = ref('')
const announced = new Set()

watch(
  () => toasts.length,
  () => {
    let next = ''
    toasts.forEach((item) => {
      if (announced.has(item.id)) return
      announced.add(item.id)
      next = item.message
    })
    if (next) announcement.value = next
  }
)
</script>

<template>
  <div class="sr-only" role="status" aria-live="polite">{{ announcement }}</div>
  <TransitionGroup
    name="toast"
    tag="div"
    class="toast-host"
    aria-hidden="true"
    @mouseenter="pauseToasts"
    @mouseleave="resumeToasts"
  >
    <div v-for="item in toasts" :key="item.id" class="toast" :class="`is-${item.type}`">
      <span class="toast__mark" aria-hidden="true"></span>
      <span>{{ item.message }}</span>
    </div>
  </TransitionGroup>
</template>

<style scoped>
.toast-host {
  position: fixed;
  z-index: 260;
  right: 24px;
  bottom: 28px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  pointer-events: none;
}

.toast {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 200px;
  max-width: 360px;
  padding: 11px 18px;
  border-radius: 999px;
  background: rgba(28, 28, 30, 0.96);
  border: 1px solid rgba(216, 191, 140, 0.36);
  color: var(--ink);
  font-size: 13px;
  box-shadow: 0 16px 36px rgba(0, 0, 0, 0.6), var(--shadow-orb);
  backdrop-filter: blur(12px);
  pointer-events: auto;
}

.toast__mark {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--gold-bright);
  box-shadow: 0 0 0 4px rgba(216, 191, 140, 0.22);
  flex: none;
}

.toast.is-success .toast__mark {
  background: var(--green-soft);
  box-shadow: 0 0 0 4px rgba(34, 197, 94, 0.22);
}

.toast.is-error .toast__mark {
  background: var(--pink);
  box-shadow: 0 0 0 4px rgba(255, 143, 163, 0.22);
}

.toast-enter-active {
  transition: opacity 170ms var(--ease-out), transform 220ms var(--ease-out-strong);
}

.toast-leave-active {
  transition: opacity 120ms var(--ease-in), transform 120ms var(--ease-in);
}

.toast-enter-from {
  opacity: 0;
  transform: translateY(12px) scale(0.96);
}

.toast-leave-to {
  opacity: 0;
  transform: translateY(6px) scale(0.98);
}

.toast-move {
  transition: transform 220ms var(--ease-out-strong);
}

@media (max-width: 640px) {
  .toast-host {
    left: 16px;
    right: 16px;
    bottom: 18px;
    align-items: stretch;
  }
}
</style>
