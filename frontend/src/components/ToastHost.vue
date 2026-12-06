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
  z-index: 120;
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
  padding: 12px 18px;
  border-radius: 14px;
  background: rgba(36, 26, 63, 0.94);
  color: #fff;
  font-size: 13px;
  box-shadow: 0 18px 38px -20px rgba(30, 12, 68, 0.8);
  backdrop-filter: blur(8px);
  pointer-events: auto;
}

.toast__mark {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--pink);
  box-shadow: 0 0 0 4px rgba(255, 111, 174, 0.24);
}

.toast.is-success .toast__mark {
  background: #6ee7b7;
  box-shadow: 0 0 0 4px rgba(110, 231, 183, 0.2);
}

.toast.is-error .toast__mark {
  background: #ff7b72;
  box-shadow: 0 0 0 4px rgba(255, 123, 114, 0.2);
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
