import { nextTick } from 'vue'

const EASE_FALLBACK = 'cubic-bezier(0.32, 0.72, 0, 1)'
const MOBILE_QUERY = '(max-width: 760px)'
const REDUCED_QUERY = '(prefers-reduced-motion: reduce)'

let scrollLockCount = 0
let scrollLockSaved = null

function cssVar(name, fallback) {
  if (typeof window === 'undefined') return fallback
  const value = getComputedStyle(document.documentElement).getPropertyValue(name).trim()
  return value || fallback
}

function isMobile() {
  return typeof window !== 'undefined' && window.matchMedia(MOBILE_QUERY).matches
}

export function prefersReducedMotion() {
  return typeof window !== 'undefined' && window.matchMedia(REDUCED_QUERY).matches
}

function scaledDuration(value, trigger = 'pointer') {
  const base = isMobile() ? value : Math.round((value * 2) / 3)
  return trigger === 'keyboard' ? Math.round(base * 0.68) : base
}

function openDuration(trigger = 'pointer') {
  return scaledDuration(Number.parseFloat(cssVar('--motion-media-open', '500ms')) || 500, trigger)
}

function closeDuration(trigger = 'pointer') {
  return scaledDuration(Number.parseFloat(cssVar('--motion-media-close', '450ms')) || 450, trigger)
}

function morphEase() {
  return cssVar('--motion-ease-morph', EASE_FALLBACK)
}

export function lockMediaScroll() {
  if (typeof document === 'undefined') return
  if (scrollLockCount === 0) {
    const scrollbar = window.innerWidth - document.documentElement.clientWidth
    scrollLockSaved = {
      overflow: document.body.style.overflow,
      paddingRight: document.body.style.paddingRight
    }
    document.body.style.overflow = 'hidden'
    if (scrollbar > 0) {
      const current = Number.parseFloat(getComputedStyle(document.body).paddingRight) || 0
      document.body.style.paddingRight = `${current + scrollbar}px`
    }
  }
  scrollLockCount += 1
}

export function unlockMediaScroll() {
  if (typeof document === 'undefined') return
  if (scrollLockCount === 0) return
  scrollLockCount -= 1
  if (scrollLockCount === 0 && scrollLockSaved) {
    document.body.style.overflow = scrollLockSaved.overflow
    document.body.style.paddingRight = scrollLockSaved.paddingRight
    scrollLockSaved = null
  }
}

function rectOf(element) {
  const rect = element.getBoundingClientRect()
  return { left: rect.left, top: rect.top, width: rect.width, height: rect.height }
}

function contentBoxOf(element) {
  const rect = element.getBoundingClientRect()
  const style = getComputedStyle(element)
  const left = (Number.parseFloat(style.borderLeftWidth) || 0) + (Number.parseFloat(style.paddingLeft) || 0)
  const top = (Number.parseFloat(style.borderTopWidth) || 0) + (Number.parseFloat(style.paddingTop) || 0)
  const right = (Number.parseFloat(style.borderRightWidth) || 0) + (Number.parseFloat(style.paddingRight) || 0)
  const bottom = (Number.parseFloat(style.borderBottomWidth) || 0) + (Number.parseFloat(style.paddingBottom) || 0)
  return {
    left: rect.left + left,
    top: rect.top + top,
    width: Math.max(0, rect.width - left - right),
    height: Math.max(0, rect.height - top - bottom)
  }
}

function paintedImageRect(image) {
  const box = contentBoxOf(image)
  if (getComputedStyle(image).objectFit !== 'contain') return box
  const naturalWidth = image.naturalWidth
  const naturalHeight = image.naturalHeight
  if (!naturalWidth || !naturalHeight || !box.width || !box.height) return box
  const scale = Math.min(box.width / naturalWidth, box.height / naturalHeight)
  const width = naturalWidth * scale
  const height = naturalHeight * scale
  return {
    left: box.left + (box.width - width) / 2,
    top: box.top + (box.height - height) / 2,
    width,
    height
  }
}

function canMorph(sourceImage, targetImage) {
  if (!sourceImage || !targetImage) return false
  if (!sourceImage.isConnected || !targetImage.isConnected) return false
  if (!sourceImage.complete || !sourceImage.naturalWidth) return false
  if (!targetImage.complete || !targetImage.naturalWidth) return false
  const sourceRect = sourceImage.getBoundingClientRect()
  const targetRect = targetImage.getBoundingClientRect()
  if (sourceRect.width < 8 || sourceRect.height < 8) return false
  if (targetRect.width < 8 || targetRect.height < 8) return false
  return true
}

function validRects(...rects) {
  return rects.every((rect) => rect && rect.width > 0 && rect.height > 0)
}

function normalizeShadow(value) {
  return !value || value === 'none' ? '0 0 0 rgba(0, 0, 0, 0)' : value
}

function snapshotSurface(element) {
  const cs = getComputedStyle(element)
  return {
    radius: cs.borderRadius || '16px',
    background: cs.backgroundColor && cs.backgroundColor !== 'rgba(0, 0, 0, 0)' ? cs.backgroundColor : '#282828',
    borderWidth: cs.borderTopWidth || '1px',
    borderStyle: cs.borderTopStyle && cs.borderTopStyle !== 'none' ? cs.borderTopStyle : 'solid',
    borderColor: cs.borderTopColor || 'rgba(255, 255, 255, 0.12)',
    shadow: normalizeShadow(cs.boxShadow)
  }
}

function frameStyles(sourceElement, targetElement) {
  return {
    from: snapshotSurface(sourceElement),
    to: snapshotSurface(targetElement)
  }
}

function backdropColor(element) {
  const value = getComputedStyle(element).backgroundColor
  if (!value || value === 'transparent' || value === 'rgba(0, 0, 0, 0)') {
    return 'rgba(12, 12, 13, 0.8)'
  }
  return value
}

function withAlpha(color, alpha) {
  const match = color.match(/rgba?\(([^)]+)\)/)
  if (!match) return color
  const [r, g, b] = match[1].split(',').map((part) => Number.parseFloat(part))
  return `rgba(${r}, ${g}, ${b}, ${alpha})`
}

function alphaOf(color) {
  const match = color.match(/rgba?\(([^)]+)\)/)
  if (!match) return 1
  const parts = match[1].split(',')
  return parts.length > 3 ? Number.parseFloat(parts[3]) : 1
}

function transparentColor(color) {
  return withAlpha(color, 0)
}

/* 使用固定终点矩形 + 纯 transform 反向缩放/平移（FLIP），杜绝 left/top/width/height 触发布局重排 */
function createFrameGhost(host, targetRect, style) {
  const ghost = document.createElement('div')
  ghost.setAttribute('aria-hidden', 'true')
  Object.assign(ghost.style, {
    position: 'fixed',
    left: `${targetRect.left}px`,
    top: `${targetRect.top}px`,
    width: `${targetRect.width}px`,
    height: `${targetRect.height}px`,
    boxSizing: 'border-box',
    transformOrigin: 'top left',
    zIndex: '1',
    pointerEvents: 'none',
    overflow: 'hidden',
    borderWidth: style.to.borderWidth,
    borderStyle: style.to.borderStyle,
    borderColor: style.to.borderColor,
    borderRadius: style.to.radius,
    backgroundColor: style.to.background,
    boxShadow: style.to.shadow,
    willChange: 'transform, border-radius'
  })
  host.appendChild(ghost)
  return ghost
}

function createImageGhost(host, targetRect, src, radius, objectFit = 'cover') {
  const ghost = document.createElement('div')
  ghost.setAttribute('aria-hidden', 'true')
  Object.assign(ghost.style, {
    position: 'fixed',
    left: `${targetRect.left}px`,
    top: `${targetRect.top}px`,
    width: `${targetRect.width}px`,
    height: `${targetRect.height}px`,
    boxSizing: 'border-box',
    transformOrigin: 'top left',
    zIndex: '2',
    pointerEvents: 'none',
    overflow: 'hidden',
    borderRadius: radius,
    backgroundColor: '#141415',
    willChange: 'transform, border-radius'
  })
  const image = document.createElement('img')
  image.src = src
  image.alt = ''
  image.draggable = false
  Object.assign(image.style, {
    display: 'block',
    width: '100%',
    height: '100%',
    objectFit,
    pointerEvents: 'none',
    userSelect: 'none',
    WebkitUserDrag: 'none'
  })
  ghost.appendChild(image)
  host.appendChild(ghost)
  return ghost
}

function animateFlipTransform(ghost, from, to, fromExtra, toExtra, duration) {
  const dx = from.left - to.left
  const dy = from.top - to.top
  const sx = from.width / to.width
  const sy = from.height / to.height
  return ghost.animate(
    [
      {
        transform: `translate3d(${dx}px, ${dy}px, 0) scale(${sx}, ${sy})`,
        ...fromExtra
      },
      {
        transform: 'translate3d(0, 0, 0) scale(1, 1)',
        ...toExtra
      }
    ],
    { duration, easing: morphEase(), fill: 'forwards' }
  )
}

function animateBackdrop(element, direction, duration, fromColor) {
  const target = backdropColor(element)
  const start = direction === 'in'
    ? transparentColor(target)
    : fromColor || getComputedStyle(element).backgroundColor || target
  const end = direction === 'in' ? target : transparentColor(start)
  return element.animate(
    [{ backgroundColor: start }, { backgroundColor: end }],
    {
      duration: direction === 'in' ? duration * 0.35 : duration,
      easing: direction === 'in' ? 'ease-out' : 'ease-in',
      fill: 'forwards'
    }
  )
}

export function useMediaMorph() {
  let runId = 0
  let state = null

  function cleanupState() {
    if (!state) return
    state.animations.forEach((animation) => {
      try {
        animation.cancel()
      } catch {
        /* 动画可能已经结束 */
      }
    })
    state.frameGhost?.remove()
    state.imageGhost?.remove()
    if (state.hiddenSource) state.hiddenSource.style.visibility = ''
    if (state.hiddenFrame) state.hiddenFrame.style.visibility = ''
    state.contentEls.forEach((element) => {
      if (element) element.style.opacity = ''
    })
    state = null
  }

  function cancel() {
    runId += 1
    cleanupState()
  }

  async function fadeTransition({ backdropEl, contentEls, direction, id, fromColor, duration }) {
    const elements = contentEls.filter(Boolean)
    const starts = elements.map((element) => {
      if (direction === 'in') return 0
      return Number.parseFloat(getComputedStyle(element).opacity) || 0
    })
    elements.forEach((element) => {
      element.style.opacity = direction === 'in' ? '0' : ''
    })
    const animations = [animateBackdrop(backdropEl, direction, duration, fromColor)]
    elements.forEach((element, index) => {
      animations.push(
        element.animate(
          [{ opacity: starts[index] }, { opacity: direction === 'in' ? 1 : 0 }],
          { duration, easing: direction === 'in' ? 'ease-out' : 'ease-in', fill: 'forwards' }
        )
      )
    })
    state = { animations, contentEls: elements, frameGhost: null, imageGhost: null, hiddenSource: null, hiddenFrame: null }
    await Promise.all(animations.map((animation) => animation.finished.catch(() => {})))
    if (id !== runId) return
    elements.forEach((element) => {
      element.style.opacity = direction === 'in' ? '' : '0'
    })
    animations.forEach((animation) => {
      try {
        animation.cancel()
      } catch {
        /* 忽略已结束动画 */
      }
    })
    state = null
  }

  async function open(options) {
    const id = ++runId
    cleanupState()

    const {
      sourceImgEl,
      sourceFrameEl,
      targetImgEl,
      targetFrameEl,
      backdropEl,
      hostEl,
      hideSourceFrame = false,
      contentEls = [],
      trigger = 'pointer'
    } = options
    if (!backdropEl) return

    const host = hostEl || backdropEl
    const frameSource = sourceFrameEl || sourceImgEl
    const frameTarget = targetFrameEl || targetImgEl
    const elements = contentEls.filter(Boolean)
    elements.forEach((element) => {
      element.style.opacity = '0'
    })

    const reduced = prefersReducedMotion()
    if (reduced || !sourceImgEl || !targetImgEl || !frameSource || !frameTarget) {
      await fadeTransition({
        backdropEl,
        contentEls: elements,
        direction: 'in',
        id,
        duration: reduced ? 150 : 190
      })
      return
    }

    await nextTick()
    if (id !== runId) return
    await Promise.race([
      targetImgEl.decode?.().catch(() => {}) || Promise.resolve(),
      new Promise((resolve) => window.setTimeout(resolve, 800))
    ])
    if (id !== runId) return

    if (!canMorph(sourceImgEl, targetImgEl)) {
      await fadeTransition({
        backdropEl,
        contentEls: elements,
        direction: 'in',
        id,
        duration: prefersReducedMotion() ? 150 : 190
      })
      return
    }

    const fromFrame = rectOf(frameSource)
    const toFrame = rectOf(frameTarget)
    const fromImage = paintedImageRect(sourceImgEl)
    const toImage = paintedImageRect(targetImgEl)
    if (!validRects(fromFrame, toFrame, fromImage, toImage)) {
      await fadeTransition({
        backdropEl,
        contentEls: elements,
        direction: 'in',
        id,
        duration: prefersReducedMotion() ? 150 : 190
      })
      return
    }

    const duration = openDuration(trigger)
    const style = frameStyles(frameSource, frameTarget)
    const sourceRadius = getComputedStyle(sourceImgEl).borderRadius || style.from.radius
    const targetRadius = getComputedStyle(targetImgEl).borderRadius || '12px'
    const src = targetImgEl.currentSrc || targetImgEl.src || sourceImgEl.currentSrc || sourceImgEl.src

    const frameGhost = createFrameGhost(host, toFrame, style)
    const imageGhost = createImageGhost(host, toImage, src, targetRadius, 'cover')
    sourceImgEl.style.visibility = 'hidden'
    if (hideSourceFrame && frameSource !== sourceImgEl) frameSource.style.visibility = 'hidden'

    const animations = [
      animateFlipTransform(
        frameGhost,
        fromFrame,
        toFrame,
        {
          borderRadius: style.from.radius,
          backgroundColor: style.from.background,
          borderColor: style.from.borderColor,
          boxShadow: style.from.shadow
        },
        {
          borderRadius: style.to.radius,
          backgroundColor: style.to.background,
          borderColor: style.to.borderColor,
          boxShadow: style.to.shadow
        },
        duration
      ),
      animateFlipTransform(
        imageGhost,
        fromImage,
        toImage,
        { borderRadius: sourceRadius },
        { borderRadius: targetRadius },
        duration
      ),
      animateBackdrop(backdropEl, 'in', duration)
    ]

    // 仅在终点存在的内容于位移完成 50% 后淡入
    elements.forEach((element) => {
      animations.push(
        element.animate(
          [{ opacity: 0 }, { opacity: 1 }],
          { duration: duration * 0.45, delay: duration * 0.5, easing: 'ease-out', fill: 'forwards' }
        )
      )
    })

    state = {
      animations,
      contentEls: elements,
      frameGhost,
      imageGhost,
      hiddenSource: sourceImgEl,
      hiddenFrame: hideSourceFrame && frameSource !== sourceImgEl ? frameSource : null
    }
    await Promise.all(animations.map((animation) => animation.finished.catch(() => {})))
    if (id !== runId) return

    elements.forEach((element) => {
      element.style.opacity = ''
    })
    animations.forEach((animation) => {
      try {
        animation.cancel()
      } catch {
        /* 忽略已结束动画 */
      }
    })
    sourceImgEl.style.visibility = ''
    if (hideSourceFrame && frameSource !== sourceImgEl) frameSource.style.visibility = ''
    frameGhost.remove()
    imageGhost.remove()
    state = null
  }

  async function close(options) {
    const id = ++runId
    const previous = state
    const previousFrameRect = previous?.frameGhost ? rectOf(previous.frameGhost) : null
    const previousImageRect = previous?.imageGhost ? rectOf(previous.imageGhost) : null
    const previousFrameStyle = previous?.frameGhost ? snapshotSurface(previous.frameGhost) : null
    const previousImageRadius = previous?.imageGhost
      ? getComputedStyle(previous.imageGhost).borderRadius
      : null
    const currentBackdrop = getComputedStyle(options.backdropEl).backgroundColor
      || backdropColor(options.backdropEl)
    const elements = (options.contentEls || []).filter(Boolean)
    const starts = elements.map((element) => Number.parseFloat(getComputedStyle(element).opacity) || 0)

    if (previous) {
      previous.animations.forEach((animation) => {
        try {
          animation.cancel()
        } catch {
          /* 忽略已结束动画 */
        }
      })
      previous.frameGhost?.remove()
      previous.imageGhost?.remove()
      if (previous.hiddenSource) previous.hiddenSource.style.visibility = ''
      if (previous.hiddenFrame) previous.hiddenFrame.style.visibility = ''
      state = null
    }
    elements.forEach((element) => {
      element.style.opacity = ''
    })
    if (id !== runId) return

    const {
      sourceImgEl,
      sourceFrameEl,
      targetImgEl,
      targetFrameEl,
      backdropEl,
      hostEl,
      hideSourceFrame = false,
      trigger = 'pointer'
    } = options
    if (!backdropEl) return
    const host = hostEl || backdropEl
    const frameSource = sourceFrameEl || sourceImgEl
    const frameTarget = targetFrameEl || targetImgEl
    const reduced = prefersReducedMotion()

    if (reduced || !canMorph(sourceImgEl, targetImgEl) || !frameSource?.isConnected || !frameTarget) {
      await fadeTransition({
        backdropEl,
        contentEls: elements,
        direction: 'out',
        id,
        fromColor: currentBackdrop,
        duration: reduced ? 150 : 190
      })
      return
    }

    const fromFrame = previousFrameRect || rectOf(frameTarget)
    const fromImage = previousImageRect || paintedImageRect(targetImgEl)
    const toFrame = rectOf(frameSource)
    const toImage = paintedImageRect(sourceImgEl)
    if (!validRects(fromFrame, toFrame, fromImage, toImage)) {
      await fadeTransition({
        backdropEl,
        contentEls: elements,
        direction: 'out',
        id,
        fromColor: currentBackdrop,
        duration: reduced ? 150 : 190
      })
      return
    }

    const duration = closeDuration(trigger)
    const style = frameStyles(frameTarget, frameSource)
    if (previousFrameStyle) style.from = previousFrameStyle
    const fromRadius = previousImageRadius || getComputedStyle(targetImgEl).borderRadius || '12px'
    const toRadius = getComputedStyle(sourceImgEl).borderRadius || style.to.radius
    const src = targetImgEl.currentSrc || targetImgEl.src || sourceImgEl.currentSrc || sourceImgEl.src

    const frameGhost = createFrameGhost(host, toFrame, style)
    const imageGhost = createImageGhost(host, toImage, src, toRadius, 'cover')
    sourceImgEl.style.visibility = 'hidden'
    if (hideSourceFrame && frameSource !== sourceImgEl) frameSource.style.visibility = 'hidden'

    const animations = [
      animateFlipTransform(
        frameGhost,
        fromFrame,
        toFrame,
        {
          borderRadius: style.from.radius,
          backgroundColor: style.from.background,
          borderColor: style.from.borderColor,
          boxShadow: style.from.shadow
        },
        {
          borderRadius: style.to.radius,
          backgroundColor: style.to.background,
          borderColor: style.to.borderColor,
          boxShadow: style.to.shadow
        },
        duration
      ),
      animateFlipTransform(
        imageGhost,
        fromImage,
        toImage,
        { borderRadius: fromRadius },
        { borderRadius: toRadius },
        duration
      ),
      animateBackdrop(backdropEl, 'out', duration, currentBackdrop)
    ]

    // 仅在弹窗内存在的内容在前 30% 进度内淡出
    elements.forEach((element, index) => {
      animations.push(
        element.animate(
          [{ opacity: starts[index] ?? 1 }, { opacity: 0 }],
          { duration: duration * 0.3, easing: 'ease-in', fill: 'forwards' }
        )
      )
    })

    state = {
      animations,
      contentEls: elements,
      frameGhost,
      imageGhost,
      hiddenSource: sourceImgEl,
      hiddenFrame: hideSourceFrame && frameSource !== sourceImgEl ? frameSource : null
    }
    await Promise.all(animations.map((animation) => animation.finished.catch(() => {})))
    if (id !== runId) return

    elements.forEach((element) => {
      element.style.opacity = '0'
    })
    animations.forEach((animation) => {
      try {
        animation.cancel()
      } catch {
        /* 忽略已结束动画 */
      }
    })
    sourceImgEl.style.visibility = ''
    if (hideSourceFrame && frameSource !== sourceImgEl) frameSource.style.visibility = ''
    frameGhost.remove()
    imageGhost.remove()
    state = null
  }

  return { open, close, cancel }
}

function colorWithAlpha(color, alpha) {
  return withAlpha(color, alpha)
}

export function useMediaDragDismiss({ getBackdrop, getTransform, onDismiss }) {
  let handle = null
  let active = null
  let spring = null
  let springBackdrop = null
  let resetTarget = null

  function cleanupAnimation() {
    try {
      spring?.cancel()
    } catch {
      /* 忽略已结束动画 */
    }
    try {
      springBackdrop?.cancel()
    } catch {
      /* 忽略已结束动画 */
    }
    spring = null
    springBackdrop = null
  }

  function reset() {
    cleanupAnimation()
    const target = resetTarget
    resetTarget = null
    active = null
    if (target) {
      target.transformEl.style.transform = ''
      target.transformEl.style.transition = ''
      target.transformEl.style.willChange = ''
      target.backdropEl.style.backgroundColor = ''
    }
  }

  function onPointerDown(event) {
    if (active) return
    if (event.pointerType === 'mouse' && event.button !== 0) return
    if (event.target.closest('button, a, input, select, textarea')) return
    const transformEl = getTransform()
    const backdropEl = getBackdrop()
    if (!transformEl || !backdropEl) return
    reset()
    const baseColor = getComputedStyle(backdropEl).backgroundColor
    active = {
      pointerId: event.pointerId,
      startX: event.clientX,
      startY: event.clientY,
      lastY: event.clientY,
      lastT: performance.now(),
      prevY: event.clientY,
      prevT: performance.now(),
      dragging: false,
      distance: 0,
      transformEl,
      backdropEl,
      baseColor,
      baseAlpha: alphaOf(baseColor)
    }
    resetTarget = { transformEl, backdropEl }
    try {
      handle.setPointerCapture(event.pointerId)
    } catch {
      /* 合成指针可能无法捕获 */
    }
  }

  function onPointerMove(event) {
    if (!active || event.pointerId !== active.pointerId) return
    const dy = event.clientY - active.startY
    const dx = event.clientX - active.startX
    if (!active.dragging) {
      if (dy < 6 || Math.abs(dx) > Math.abs(dy)) return
      active.dragging = true
      active.transformEl.style.transition = 'none'
      active.transformEl.style.willChange = 'transform'
    }
    event.preventDefault()
    const distance = Math.max(0, dy)
    const progress = Math.min(distance / 420, 1)
    active.distance = distance
    active.prevY = active.lastY
    active.prevT = active.lastT
    active.lastY = event.clientY
    active.lastT = performance.now()
    active.transformEl.style.transform = `translate3d(0, ${distance}px, 0) scale(${1 - progress * 0.18})`
    active.backdropEl.style.backgroundColor = colorWithAlpha(active.baseColor, active.baseAlpha * (1 - progress * 0.8))
  }

  function finish(event) {
    if (!active || event.pointerId !== active.pointerId) return
    const state = active
    active = null
    const elapsed = Math.max(1, state.lastT - state.prevT)
    const velocity = performance.now() - state.lastT > 80 ? 0 : (state.lastY - state.prevY) / elapsed
    const shouldDismiss = state.distance > 120 || velocity > 0.5
    try {
      handle?.releasePointerCapture(event.pointerId)
    } catch {
      /* 忽略释放失败的指针 */
    }
    if (!state.dragging) {
      resetTarget = null
      return
    }
    if (shouldDismiss) {
      onDismiss()
      return
    }
    const currentTransform = state.transformEl.style.transform
    const currentColor = state.backdropEl.style.backgroundColor || state.baseColor
    spring = state.transformEl.animate(
      [{ transform: currentTransform }, { transform: 'none' }],
      { duration: 240, easing: EASE_FALLBACK, fill: 'forwards' }
    )
    springBackdrop = state.backdropEl.animate(
      [{ backgroundColor: currentColor }, { backgroundColor: state.baseColor }],
      { duration: 240, easing: 'ease-out', fill: 'forwards' }
    )
    spring.finished.finally(() => reset())
  }

  function onPointerCancel(event) {
    if (!active || event.pointerId !== active.pointerId) return
    const wasDragging = active.dragging
    active = null
    if (wasDragging) reset()
  }

  function attach(element) {
    detach()
    if (!element || prefersReducedMotion()) return
    handle = element
    element.style.touchAction = 'none'
    element.addEventListener('pointerdown', onPointerDown)
    element.addEventListener('pointermove', onPointerMove, { passive: false })
    element.addEventListener('pointerup', finish)
    element.addEventListener('pointercancel', onPointerCancel)
  }

  function detach() {
    if (!handle) return
    handle.removeEventListener('pointerdown', onPointerDown)
    handle.removeEventListener('pointermove', onPointerMove)
    handle.removeEventListener('pointerup', finish)
    handle.removeEventListener('pointercancel', onPointerCancel)
    handle.style.touchAction = ''
    reset()
    handle = null
  }

  return { attach, detach, reset }
}
