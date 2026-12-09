import { onBeforeUnmount, watch } from 'vue'

const MOBILE_QUERY = '(max-width: 760px)'
const REDUCED_QUERY = '(prefers-reduced-motion: reduce)'
const DEFAULT_EASING = 'cubic-bezier(0.32, 0.72, 0, 1)'

function isMobile() {
  return typeof window !== 'undefined' && window.matchMedia(MOBILE_QUERY).matches
}

function prefersReducedMotion() {
  return typeof window !== 'undefined' && window.matchMedia(REDUCED_QUERY).matches
}

function defaultDuration() {
  if (typeof window === 'undefined') return 420
  const value = getComputedStyle(document.documentElement).getPropertyValue('--motion-tab').trim()
  return Number.parseFloat(value) || 420
}

export function useSlidingIndicator(containerRef, options = {}) {
  const {
    tabSelector,
    activeSelector,
    easing = DEFAULT_EASING
  } = options
  const duration = options.duration ?? defaultDuration()

  let container = null
  let indicator = null
  let mutation = null
  let resize = null
  let frame = 0
  let animation = null
  let lastActive = null
  let lastRect = null
  let resizePending = false
  let lastInputWasKeyboard = false

  function onKeydown() {
    lastInputWasKeyboard = true
  }

  function onPointerdown() {
    lastInputWasKeyboard = false
  }

  function metrics() {
    const style = getComputedStyle(container)
    return {
      borderLeft: Number.parseFloat(style.borderLeftWidth) || 0,
      borderTop: Number.parseFloat(style.borderTopWidth) || 0
    }
  }

  function measure(button) {
    const containerRect = container.getBoundingClientRect()
    const buttonRect = button.getBoundingClientRect()
    const { borderLeft, borderTop } = metrics()
    return {
      left: buttonRect.left - containerRect.left - borderLeft + container.scrollLeft,
      top: buttonRect.top - containerRect.top - borderTop + container.scrollTop,
      width: buttonRect.width,
      height: buttonRect.height
    }
  }

  function currentRect() {
    if (!indicator || !container) return null
    const containerRect = container.getBoundingClientRect()
    const rect = indicator.getBoundingClientRect()
    const { borderLeft, borderTop } = metrics()
    return {
      left: rect.left - containerRect.left - borderLeft + container.scrollLeft,
      top: rect.top - containerRect.top - borderTop + container.scrollTop,
      width: rect.width,
      height: rect.height
    }
  }

  function place(rect) {
    indicator.style.left = `${rect.left}px`
    indicator.style.top = `${rect.top}px`
    indicator.style.width = `${rect.width}px`
    indicator.style.height = `${rect.height}px`
    indicator.style.transform = ''
  }

  function stop() {
    if (!animation) return
    const rect = currentRect()
    try {
      animation.cancel()
    } catch {
      /* 忽略已结束动画 */
    }
    animation = null
    if (rect) place(rect)
  }

  function observeTabs() {
    if (!resize || !container) return
    resize.disconnect()
    resize.observe(container)
    container.querySelectorAll(tabSelector).forEach((tab) => {
      tab.style.position = 'relative'
      tab.style.zIndex = '1'
      resize.observe(tab)
    })
  }

  function schedule() {
    if (frame) return
    frame = requestAnimationFrame(() => {
      frame = 0
      refresh(true)
    })
  }

  function refresh(animated = true) {
    if (!container || !indicator) return
    const active = container.querySelector(activeSelector)
    if (!active) {
      indicator.style.opacity = '0'
      lastActive = null
      lastRect = null
      stop()
      return
    }
    indicator.style.opacity = '1'
    const target = measure(active)
    if (target.width <= 0 || target.height <= 0) return

    if (!lastRect || !lastActive) {
      stop()
      place(target)
      lastActive = active
      lastRect = target
      return
    }

    if (!animated || prefersReducedMotion()) {
      stop()
      place(target)
      if (animated && prefersReducedMotion()) {
        indicator.animate([{ opacity: 0 }, { opacity: 1 }], { duration: 150, easing: 'ease-out' })
      }
      lastActive = active
      lastRect = target
      return
    }

    const rowChanged = Math.abs(lastRect.top - target.top) > 1
    const unchanged = Math.abs(lastRect.left - target.left) < 0.5
      && Math.abs(lastRect.top - target.top) < 0.5
      && Math.abs(lastRect.width - target.width) < 0.5
      && Math.abs(lastRect.height - target.height) < 0.5
    if (rowChanged || unchanged) {
      stop()
      place(target)
      if (rowChanged) {
        indicator.animate([{ opacity: 0 }, { opacity: 1 }], { duration: 150, easing: 'ease-out' })
      }
      lastActive = active
      lastRect = target
      return
    }

    // 读取当前帧实时矩形（支持快速连点中途接管）
    const from = currentRect() || lastRect
    stop()
    place(target)

    // 纯 transform FLIP：前缘先走、后缘跟进，途中拉伸且高度压缩约 15%
    const startDx = from.left - target.left
    const startSx = from.width / target.width
    const midLeft = Math.min(from.left, target.left)
    const midRight = Math.max(from.left + from.width, target.left + target.width)
    const midDx = midLeft - target.left
    const midSx = (midRight - midLeft) / target.width

    const baseMs = isMobile() ? duration : Math.round((duration * 2) / 3)
    const ms = lastInputWasKeyboard ? Math.round(baseMs * 0.68) : baseMs

    const next = indicator.animate(
      [
        { transform: `translate3d(${startDx}px, 0, 0) scale(${startSx}, 1)` },
        { transform: `translate3d(${midDx}px, 0, 0) scale(${midSx}, 0.85)`, offset: 0.45 },
        { transform: 'translate3d(0, 0, 0) scale(1, 1)' }
      ],
      { duration: ms, easing, fill: 'forwards' }
    )
    animation = next
    lastActive = active
    lastRect = target
    next.finished.finally(() => {
      if (animation !== next) return
      try {
        next.cancel()
      } catch {
        /* 忽略已结束动画 */
      }
      animation = null
      place(target)
      if (resizePending) {
        resizePending = false
        refresh(false)
      }
    })
  }

  function attach(element) {
    detach()
    if (!element) return
    container = element
    container.classList.add('has-sliding-tabs')
    container.addEventListener('keydown', onKeydown)
    container.addEventListener('pointerdown', onPointerdown)

    indicator = document.createElement('span')
    indicator.className = 'tab-indicator'
    indicator.style.transformOrigin = 'left center'
    indicator.setAttribute('aria-hidden', 'true')
    container.appendChild(indicator)

    mutation = new MutationObserver((records) => {
      if (records.some((record) => record.type === 'childList')) observeTabs()
      schedule()
    })
    mutation.observe(container, {
      attributes: true,
      attributeFilter: ['class', 'aria-pressed', 'aria-selected', 'disabled'],
      subtree: true,
      childList: true
    })

    resize = new ResizeObserver(() => {
      if (animation) {
        resizePending = true
        return
      }
      if (frame) return
      refresh(false)
    })
    observeTabs()
    refresh(false)
  }

  function detach() {
    if (frame) {
      cancelAnimationFrame(frame)
      frame = 0
    }
    stop()
    if (container) {
      container.removeEventListener('keydown', onKeydown)
      container.removeEventListener('pointerdown', onPointerdown)
    }
    mutation?.disconnect()
    resize?.disconnect()
    indicator?.remove()
    container?.classList.remove('has-sliding-tabs')
    container = null
    indicator = null
    mutation = null
    resize = null
    lastActive = null
    lastRect = null
    resizePending = false
  }

  watch(containerRef, (element) => attach(element), { immediate: true, flush: 'post' })
  onBeforeUnmount(detach)

  return { refresh }
}
