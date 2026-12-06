import { reactive } from 'vue'

let seed = 0
let paused = false
export const toasts = reactive([])

const timers = new Map()

function startTimer(id, delay) {
  const wait = Math.max(0, delay)
  const handle = window.setTimeout(() => dismiss(id), wait)
  timers.set(id, { handle, remaining: wait, startedAt: Date.now() })
}

export function toast(message, type = 'info', duration = 3200) {
  const id = ++seed
  toasts.push({ id, message, type })
  if (paused) timers.set(id, { handle: null, remaining: duration, startedAt: 0 })
  else startTimer(id, duration)
  return id
}

export function dismiss(id) {
  const timer = timers.get(id)
  if (timer?.handle != null) window.clearTimeout(timer.handle)
  timers.delete(id)
  const index = toasts.findIndex((item) => item.id === id)
  if (index >= 0) toasts.splice(index, 1)
}

export function pauseToasts() {
  if (paused) return
  paused = true
  const now = Date.now()
  timers.forEach((timer) => {
    if (timer.handle == null) return
    window.clearTimeout(timer.handle)
    timer.handle = null
    timer.remaining = Math.max(0, timer.remaining - (now - timer.startedAt))
  })
}

export function resumeToasts() {
  if (!paused) return
  paused = false
  timers.forEach((timer, id) => {
    if (timer.handle != null) return
    const delay = Math.max(600, timer.remaining)
    timer.handle = window.setTimeout(() => dismiss(id), delay)
    timer.startedAt = Date.now()
    timer.remaining = delay
  })
}
