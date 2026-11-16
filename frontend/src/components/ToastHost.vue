<script setup>
import { toasts } from '../composables/useToast'
</script>

<template>
  <TransitionGroup name="toast" tag="div" class="toast-host">
    <div v-for="item in toasts" :key="item.id" class="toast" :class="`is-${item.type}`" role="status" aria-live="polite">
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

.toast-enter-active,
.toast-leave-active {
  transition: opacity 0.22s ease, transform 0.22s ease;
}

.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateY(8px);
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
