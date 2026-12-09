const MOBILE_QUERY = '(max-width: 760px)'
const REDUCED_QUERY = '(prefers-reduced-motion: reduce)'
const MORPH_EASE = 'cubic-bezier(0.32, 0.72, 0, 1)'

function isMobile() {
  return typeof window !== 'undefined' && window.matchMedia(MOBILE_QUERY).matches
}

function prefersReducedMotion() {
  return typeof window !== 'undefined' && window.matchMedia(REDUCED_QUERY).matches
}

/**
 * 轻量 FLIP 列表/网格重排追踪器：
 * - 同行/纵向单列：纯 transform 从旧坐标平滑移向新坐标（ease-in-out）
 * - 多列跨行项：从原行水平淡出、从新行行首滑入，禁止斜穿网格
 * - 中途打断：自动取消旧动画，从当前帧无缝接管
 */
export function createFlipTracker(getContainer, selector = '[data-flip-key]') {
  let prevRects = new Map()
  const running = new WeakMap()

  function stopEl(el) {
    const anim = running.get(el)
    if (!anim) return
    try {
      anim.cancel()
    } catch {
      /* 忽略已结束动画 */
    }
    running.delete(el)
  }

  function capture() {
    prevRects = new Map()
    const host = getContainer?.()
    if (!host || prefersReducedMotion()) return
    host.querySelectorAll(selector).forEach((el) => {
      const key = el.dataset.flipKey
      if (!key) return
      const rect = el.getBoundingClientRect()
      if (rect.width > 0 && rect.height > 0) {
        prevRects.set(key, { left: rect.left, top: rect.top, width: rect.width, height: rect.height })
      }
    })
  }

  function play(options = {}) {
    const host = getContainer?.()
    if (!host || !prevRects.size) {
      prevRects = new Map()
      return
    }
    if (prefersReducedMotion()) {
      prevRects = new Map()
      return
    }

    const baseMs = options.duration ?? (isMobile() ? 380 : 260)
    const easing = options.easing || 'ease-in-out'
    const allowRowShift = Boolean(options.grid)

    host.querySelectorAll(selector).forEach((el) => {
      const key = el.dataset.flipKey
      if (!key) return
      const next = el.getBoundingClientRect()
      if (next.width <= 0 || next.height <= 0) return

      const prev = prevRects.get(key)
      stopEl(el)

      if (!prev) {
        const anim = el.animate(
          [
            { opacity: 0, transform: 'translate3d(0, 8px, 0) scale(0.97)' },
            { opacity: 1, transform: 'none' }
          ],
          { duration: Math.round(baseMs * 0.8), delay: Math.round(baseMs * 0.25), easing: 'ease-out', fill: 'backwards' }
        )
        running.set(el, anim)
        anim.finished.finally(() => {
          if (running.get(el) === anim) running.delete(el)
        })
        return
      }

      const dx = prev.left - next.left
      const dy = prev.top - next.top
      if (Math.abs(dx) < 1 && Math.abs(dy) < 1) return

      let keyframes
      // 网格跨行换位：沿行尾退出、从新行首进入，不斜穿网格
      if (allowRowShift && Math.abs(dx) > 40 && Math.abs(dy) > 40) {
        const dir = dy > 0 ? 1 : -1
        keyframes = [
          { transform: `translate3d(${dx}px, ${dy}px, 0)`, opacity: 1, offset: 0 },
          { transform: `translate3d(${dx + dir * 24}px, ${dy}px, 0)`, opacity: 0, offset: 0.34 },
          { transform: `translate3d(${-dir * 24}px, 0, 0)`, opacity: 0, offset: 0.52 },
          { transform: 'translate3d(0, 0, 0)', opacity: 1, offset: 1 }
        ]
      } else {
        keyframes = [
          { transform: `translate3d(${dx}px, ${dy}px, 0)` },
          { transform: 'translate3d(0, 0, 0)' }
        ]
      }

      const anim = el.animate(keyframes, { duration: baseMs, easing })
      running.set(el, anim)
      anim.finished.finally(() => {
        if (running.get(el) === anim) running.delete(el)
      })
    })

    prevRects = new Map()
  }

  return { capture, play }
}

/**
 * 控件按钮原地生长展开为弹窗（纯 transform FLIP），关闭时缩回按钮原位
 */
export async function animateFromTrigger(triggerEl, dialogEl, backdropEl, options = {}) {
  const { direction = 'in', trigger = 'pointer' } = options
  if (!dialogEl) return

  const reduced = prefersReducedMotion()
  const baseMs = isMobile() ? 420 : 280
  const duration = reduced ? 150 : (trigger === 'keyboard' ? Math.round(baseMs * 0.72) : baseMs)

  if (reduced || !triggerEl?.isConnected) {
    const anims = []
    if (backdropEl) {
      anims.push(
        backdropEl.animate(
          direction === 'in' ? [{ opacity: 0 }, { opacity: 1 }] : [{ opacity: 1 }, { opacity: 0 }],
          { duration, easing: 'ease-out', fill: 'forwards' }
        )
      )
    }
    anims.push(
      dialogEl.animate(
        direction === 'in' ? [{ opacity: 0 }, { opacity: 1 }] : [{ opacity: 1 }, { opacity: 0 }],
        { duration, easing: 'ease-out', fill: 'forwards' }
      )
    )
    await Promise.all(anims.map((a) => a.finished.catch(() => {})))
    anims.forEach((a) => {
      try { a.cancel() } catch {}
    })
    return
  }

  const from = triggerEl.getBoundingClientRect()
  const to = dialogEl.getBoundingClientRect()
  if (from.width <= 0 || to.width <= 0) return

  const fromCx = from.left + from.width / 2
  const fromCy = from.top + from.height / 2
  const toCx = to.left + to.width / 2
  const toCy = to.top + to.height / 2
  const dx = fromCx - toCx
  const dy = fromCy - toCy
  const sx = Math.max(0.18, from.width / to.width)
  const sy = Math.max(0.14, from.height / to.height)

  const anims = []
  if (backdropEl) {
    anims.push(
      backdropEl.animate(
        direction === 'in' ? [{ opacity: 0 }, { opacity: 1 }] : [{ opacity: 1 }, { opacity: 0 }],
        { duration: direction === 'in' ? Math.round(duration * 0.55) : duration, easing: 'ease-out', fill: 'forwards' }
      )
    )
  }

  const collapsed = `translate3d(${dx}px, ${dy}px, 0) scale(${sx}, ${sy})`
  anims.push(
    dialogEl.animate(
      direction === 'in'
        ? [
            { transform: collapsed, opacity: 0.72 },
            { transform: 'translate3d(0, 0, 0) scale(1, 1)', opacity: 1 }
          ]
        : [
            { transform: 'translate3d(0, 0, 0) scale(1, 1)', opacity: 1 },
            { transform: collapsed, opacity: 0 }
          ],
      { duration, easing: MORPH_EASE, fill: 'forwards' }
    )
  )

  await Promise.all(anims.map((a) => a.finished.catch(() => {})))
  anims.forEach((a) => {
    try { a.cancel() } catch {}
  })
}
