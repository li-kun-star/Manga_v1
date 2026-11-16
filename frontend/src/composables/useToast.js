import { reactive } from 'vue'

let seed = 0
export const toasts = reactive([])

export function toast(message, type = 'info', duration = 2800) {
  const id = ++seed
  toasts.push({ id, message, type })
  window.setTimeout(() => dismiss(id), duration)
  return id
}

export function dismiss(id) {
  const index = toasts.findIndex((item) => item.id === id)
  if (index >= 0) toasts.splice(index, 1)
}
