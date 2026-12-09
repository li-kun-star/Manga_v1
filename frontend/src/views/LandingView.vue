<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { fetchFreehands, fetchImages } from '../api/media'

const router = useRouter()

const FETCH_PAGE_SIZE = 30
const MIN_CANVAS_CARDS = 28
const MAX_CANVAS_CARDS = 30

const SWEEP_MOVE_MS = 6400
const SWEEP_REST_MS = 900
const SWEEP_CYCLE_MS = SWEEP_MOVE_MS + SWEEP_REST_MS

const rawItems = ref([])
const brokenKeys = reactive({})
const entering = ref(false)
const columnCount = ref(5)

const veilCanvasRef = ref(null)
const glowCanvasRef = ref(null)
const handwritingWrapRef = ref(null)
const handwritingSvgRef = ref(null)
const penGlintRef = ref(null)

function getColumnCount(width) {
  if (width <= 600) return 2
  if (width <= 960) return 3
  if (width <= 1360) return 4
  return 5
}

function shuffleArray(list) {
  const arr = [...list]
  for (let i = arr.length - 1; i > 0; i -= 1) {
    const j = Math.floor(Math.random() * (i + 1))
    ;[arr[i], arr[j]] = [arr[j], arr[i]]
  }
  return arr
}

function buildDiverseStream(valid, targetCount, cols) {
  if (!valid.length) return []
  if (valid.length >= targetCount) {
    return valid.slice(0, MAX_CANVAS_CARDS)
  }

  const colH = Math.max(2, Math.round(targetCount / Math.max(1, cols)))
  const counts = new Map(valid.map((item) => [item.key, 0]))
  const result = []

  for (let i = 0; i < targetCount; i += 1) {
    const prevKey = i > 0 ? result[i - 1].key : null
    const leftKey = i >= colH ? result[i - colH].key : null
    const leftUpKey = i >= colH + 1 ? result[i - colH - 1].key : null
    const leftDownKey = i >= colH - 1 && colH > 1 ? result[i - colH + 1].key : null

    const levels = [
      new Set([prevKey, leftKey, leftUpKey, leftDownKey].filter(Boolean)),
      new Set([prevKey, leftKey].filter(Boolean)),
      new Set([prevKey].filter(Boolean))
    ]

    const candidates = shuffleArray(valid).sort(
      (a, b) => (counts.get(a.key) || 0) - (counts.get(b.key) || 0)
    )

    let chosen = null
    for (const forbidden of levels) {
      chosen = candidates.find((item) => !forbidden.has(item.key)) || null
      if (chosen) break
    }
    if (!chosen) chosen = candidates[0]

    counts.set(chosen.key, (counts.get(chosen.key) || 0) + 1)
    result.push({
      ...chosen,
      renderKey: `${chosen.key}:slot:${i}`
    })
  }

  return result
}

const displayItems = computed(() => {
  const valid = rawItems.value.filter((item) => item?.url && !brokenKeys[item.key])
  return buildDiverseStream(valid, MIN_CANVAS_CARDS, columnCount.value)
})

let rafId = 0
let enterTimer = null
let reducedMotion = false
let motionQuery = null
let vw = 0
let vh = 0
let dpr = 1
let startEpoch = null
let bloomFactor = 0
let blooming = false

const pointer = {
  tx: 0,
  ty: 0,
  x: 0,
  y: 0,
  active: false,
  alpha: 0
}

let heyMainPaths = []
let heySoftPaths = []
let safeRects = []
let cnWraps = []
let timeline = []
let charFinishTimes = []
let writeEndMs = 0
let holdEndMs = 0
let fadeEndMs = 0
let loopTotalMs = 1

function easeInOutSine(t) {
  return -(Math.cos(Math.PI * t) - 1) / 2
}

function easeOutQuad(t) {
  return 1 - (1 - t) * (1 - t)
}

function interleaveMedia(images, freehands) {
  const mixed = []
  const maxLen = Math.max(images.length, freehands.length)
  for (let i = 0; i < maxLen; i += 1) {
    if (images[i]?.url) {
      mixed.push({
        key: `image:${images[i].id}`,
        renderKey: `image:${images[i].id}`,
        url: images[i].url,
        alt: images[i].category || ''
      })
    }
    if (freehands[i]?.url) {
      mixed.push({
        key: `freehand:${freehands[i].id}`,
        renderKey: `freehand:${freehands[i].id}`,
        url: freehands[i].url,
        alt: freehands[i].category || ''
      })
    }
  }
  return mixed
}

async function loadShowcaseMedia() {
  const [imgRes, fhRes] = await Promise.allSettled([
    fetchImages({ pageNum: 1, pageSize: FETCH_PAGE_SIZE, sort: 'latest' }),
    fetchFreehands({ pageNum: 1, pageSize: FETCH_PAGE_SIZE, sort: 'latest' })
  ])
  const images = imgRes.status === 'fulfilled' ? imgRes.value?.list || [] : []
  const freehands = fhRes.status === 'fulfilled' ? fhRes.value?.list || [] : []
  rawItems.value = interleaveMedia(shuffleArray(images), shuffleArray(freehands))
}

function markBroken(key) {
  brokenKeys[key] = true
}

function resizeCanvases() {
  const veil = veilCanvasRef.value
  const glow = glowCanvasRef.value
  if (!veil || !glow) return
  vw = window.innerWidth
  vh = window.innerHeight
  columnCount.value = getColumnCount(vw)
  dpr = Math.min(window.devicePixelRatio || 1, 2)
  veil.width = Math.round(vw * dpr)
  veil.height = Math.round(vh * dpr)
  glow.width = Math.round(vw * dpr)
  glow.height = Math.round(vh * dpr)
}

function handlePointerMove(event) {
  pointer.tx = event.clientX
  pointer.ty = event.clientY
  if (!pointer.active) {
    pointer.x = event.clientX
    pointer.y = event.clientY
    pointer.active = true
  }
}

function handlePointerLeave() {
  pointer.active = false
}

function handleMotionChange(event) {
  reducedMotion = event.matches
}

function initHandwritingTimeline() {
  const svg = handwritingSvgRef.value
  if (!svg) return

  heyMainPaths = Array.from(svg.querySelectorAll('.hey-stroke'))
  heySoftPaths = Array.from(svg.querySelectorAll('.hey-stroke--soft'))
  const maskPathsByChar = Array.from({ length: 6 }, (_, idx) =>
    Array.from(svg.querySelectorAll(`.mask-stroke[data-char="${idx}"]`))
  )
  safeRects = Array.from({ length: 6 }, (_, idx) =>
    svg.querySelector(`.mask-fill-safe[data-char="${idx}"]`)
  )
  cnWraps = Array.from({ length: 6 }, (_, idx) => {
    const el = svg.querySelector(`.cn-char-wrap[data-char="${idx}"]`)
    return {
      el,
      cx: Number(el?.dataset.cx || 0),
      cy: Number(el?.dataset.cy || 0),
      rot: Number(el?.dataset.rot || 0)
    }
  })

  timeline = []
  charFinishTimes = []
  let cursorMs = 120

  const heyWeights = [180, 175, 130, 310, 420]
  heyMainPaths.forEach((path, idx) => {
    const len = path.getTotalLength()
    const soft = heySoftPaths[idx]
    ;[path, soft].forEach((el) => {
      if (!el) return
      el.style.strokeDasharray = `${len} ${len + 12}`
      el.style.strokeDashoffset = `${len + 2}`
      el.style.visibility = 'hidden'
    })
    const dur = heyWeights[idx] || 220
    timeline.push({
      el: path,
      soft,
      len,
      start: cursorMs,
      end: cursorMs + dur
    })
    cursorMs += dur + (idx === 2 ? 30 : 12)
  })

  cursorMs += 110

  const charDurations = [480, 500, 470, 520, 540, 560]
  maskPathsByChar.forEach((strokes, charIdx) => {
    const lens = strokes.map((p) => p.getTotalLength())
    const totalLen = lens.reduce((acc, v) => acc + v, 0) || 1
    const charDur = charDurations[charIdx]
    let localStart = cursorMs

    strokes.forEach((p, sIdx) => {
      const len = lens[sIdx]
      p.style.strokeDasharray = `${len} ${len + 12}`
      p.style.strokeDashoffset = `${len + 2}`
      p.style.visibility = 'hidden'
      const segDur = Math.max(46, (len / totalLen) * charDur)
      timeline.push({
        el: p,
        soft: null,
        len,
        start: localStart,
        end: localStart + segDur
      })
      localStart += segDur * 0.92
    })

    charFinishTimes[charIdx] = localStart
    cursorMs = localStart + 28
  })

  writeEndMs = cursorMs + 160
  holdEndMs = writeEndMs + 2650
  fadeEndMs = holdEndMs + 880
  loopTotalMs = fadeEndMs + 420
}

function renderLighting(now) {
  const veil = veilCanvasRef.value
  const glow = glowCanvasRef.value
  if (!veil || !glow || !vw || !vh) return
  const veilCtx = veil.getContext('2d')
  const glowCtx = glow.getContext('2d')
  if (!veilCtx || !glowCtx) return

  veilCtx.setTransform(dpr, 0, 0, dpr, 0, 0)
  glowCtx.setTransform(dpr, 0, 0, dpr, 0, 0)

  pointer.x += (pointer.tx - pointer.x) * 0.16
  pointer.y += (pointer.ty - pointer.y) * 0.16
  const targetAlpha = pointer.active ? 1 : 0
  pointer.alpha += (targetAlpha - pointer.alpha) * (pointer.active ? 0.14 : 0.06)

  const targetBloom = blooming ? 1 : 0
  bloomFactor += (targetBloom - bloomFactor) * 0.12

  // 1. 纯黑遮挡层
  veilCtx.globalCompositeOperation = 'source-over'
  veilCtx.clearRect(0, 0, vw, vh)
  const baseDarkness = Math.max(0, 0.996 * (1 - bloomFactor * 0.96))
  veilCtx.fillStyle = `rgba(3, 3, 6, ${baseDarkness})`
  veilCtx.fillRect(0, 0, vw, vh)

  glowCtx.clearRect(0, 0, vw, vh)

  // 2. 左下 → 右上 光芒扫过
  const diag = Math.hypot(vw, vh)
  const angle = Math.atan2(-vh, vw)
  const headHalf = Math.max(150, diag * 0.14)
  const tailHalf = Math.max(300, diag * 0.28)

  let sweepPos = 0
  let sweepVisibility = 1

  if (reducedMotion) {
    sweepPos = 0
    sweepVisibility = 0.72
  } else {
    const phaseMs = now % SWEEP_CYCLE_MS
    if (phaseMs <= SWEEP_MOVE_MS) {
      const u = easeInOutSine(phaseMs / SWEEP_MOVE_MS)
      const startX = -diag * 0.5 - headHalf * 1.15
      const endX = diag * 0.5 + tailHalf * 1.15
      sweepPos = startX + (endX - startX) * u
      sweepVisibility = 1
    } else {
      sweepVisibility = 0
    }
  }

  if (sweepVisibility > 0.001) {
    veilCtx.save()
    veilCtx.translate(vw * 0.5, vh * 0.5)
    veilCtx.rotate(angle)
    veilCtx.globalCompositeOperation = 'destination-out'

    const x0 = sweepPos - tailHalf
    const x1 = sweepPos + headHalf
    const cutGrad = veilCtx.createLinearGradient(x0, 0, x1, 0)
    cutGrad.addColorStop(0.0, 'rgba(0,0,0,0)')
    cutGrad.addColorStop(0.28, `rgba(0,0,0,${0.38 * sweepVisibility})`)
    cutGrad.addColorStop(0.58, `rgba(0,0,0,${0.92 * sweepVisibility})`)
    cutGrad.addColorStop(0.76, `rgba(0,0,0,${1.0 * sweepVisibility})`)
    cutGrad.addColorStop(0.9, `rgba(0,0,0,${0.48 * sweepVisibility})`)
    cutGrad.addColorStop(1.0, 'rgba(0,0,0,0)')

    veilCtx.fillStyle = cutGrad
    veilCtx.fillRect(x0, -diag, x1 - x0, diag * 2)
    veilCtx.restore()

    glowCtx.save()
    glowCtx.translate(vw * 0.5, vh * 0.5)
    glowCtx.rotate(angle)

    const gx0 = sweepPos - tailHalf * 0.35
    const gx1 = sweepPos + headHalf * 0.9
    const sheen = glowCtx.createLinearGradient(gx0, 0, gx1, 0)
    sheen.addColorStop(0.0, 'rgba(255, 255, 255, 0)')
    sheen.addColorStop(0.42, `rgba(255, 253, 248, ${0.07 * sweepVisibility})`)
    sheen.addColorStop(0.68, `rgba(255, 255, 255, ${0.19 * sweepVisibility})`)
    sheen.addColorStop(0.76, `rgba(255, 255, 255, ${0.24 * sweepVisibility})`)
    sheen.addColorStop(0.87, `rgba(255, 252, 245, ${0.06 * sweepVisibility})`)
    sheen.addColorStop(1.0, 'rgba(255, 255, 255, 0)')

    glowCtx.fillStyle = sheen
    glowCtx.fillRect(gx0, -diag, gx1 - gx0, diag * 2)
    glowCtx.restore()
  }

  // 3. 鼠标手电筒
  if (pointer.alpha > 0.008) {
    const radius = Math.min(245, Math.max(155, Math.min(vw, vh) * 0.27))

    veilCtx.save()
    veilCtx.globalCompositeOperation = 'destination-out'
    const torchCut = veilCtx.createRadialGradient(
      pointer.x,
      pointer.y,
      radius * 0.05,
      pointer.x,
      pointer.y,
      radius
    )
    torchCut.addColorStop(0.0, `rgba(0,0,0,${1.0 * pointer.alpha})`)
    torchCut.addColorStop(0.34, `rgba(0,0,0,${0.95 * pointer.alpha})`)
    torchCut.addColorStop(0.64, `rgba(0,0,0,${0.48 * pointer.alpha})`)
    torchCut.addColorStop(0.86, `rgba(0,0,0,${0.12 * pointer.alpha})`)
    torchCut.addColorStop(1.0, 'rgba(0,0,0,0)')

    veilCtx.fillStyle = torchCut
    veilCtx.beginPath()
    veilCtx.arc(pointer.x, pointer.y, radius, 0, Math.PI * 2)
    veilCtx.fill()
    veilCtx.restore()

    glowCtx.save()
    const torchHalo = glowCtx.createRadialGradient(
      pointer.x,
      pointer.y,
      radius * 0.04,
      pointer.x,
      pointer.y,
      radius * 0.92
    )
    torchHalo.addColorStop(0.0, `rgba(255, 252, 244, ${0.09 * pointer.alpha})`)
    torchHalo.addColorStop(0.48, `rgba(255, 252, 244, ${0.035 * pointer.alpha})`)
    torchHalo.addColorStop(1.0, 'rgba(255, 255, 255, 0)')

    glowCtx.fillStyle = torchHalo
    glowCtx.beginPath()
    glowCtx.arc(pointer.x, pointer.y, radius * 0.92, 0, Math.PI * 2)
    glowCtx.fill()
    glowCtx.restore()
  }
}

function renderHandwriting(now) {
  const hwWrap = handwritingWrapRef.value
  const penGlint = penGlintRef.value
  if (!hwWrap || !penGlint) return

  if (reducedMotion) {
    heyMainPaths.forEach((p, idx) => {
      p.style.visibility = 'visible'
      p.style.strokeDashoffset = '0'
      if (heySoftPaths[idx]) {
        heySoftPaths[idx].style.visibility = 'visible'
        heySoftPaths[idx].style.strokeDashoffset = '0'
      }
    })
    safeRects.forEach((rect) => {
      if (rect) rect.style.opacity = '1'
    })
    cnWraps.forEach(({ el, cx, cy, rot }) => {
      el?.setAttribute('transform', `rotate(${rot} ${cx} ${cy})`)
    })
    penGlint.style.opacity = '0'
    hwWrap.style.opacity = '1'
    return
  }

  const t = now % loopTotalMs
  let activeGlint = null

  for (let i = 0; i < timeline.length; i += 1) {
    const seg = timeline[i]
    if (t <= seg.start) {
      seg.el.style.visibility = 'hidden'
      seg.el.style.strokeDashoffset = `${seg.len + 2}`
      if (seg.soft) {
        seg.soft.style.visibility = 'hidden'
        seg.soft.style.strokeDashoffset = `${seg.len + 2}`
      }
    } else if (t >= seg.end) {
      seg.el.style.visibility = 'visible'
      seg.el.style.strokeDashoffset = '0'
      if (seg.soft) {
        seg.soft.style.visibility = 'visible'
        seg.soft.style.strokeDashoffset = '0'
      }
    } else {
      const p = easeOutQuad((t - seg.start) / (seg.end - seg.start))
      const offset = seg.len * (1 - p)
      seg.el.style.visibility = 'visible'
      seg.el.style.strokeDashoffset = `${offset}`
      if (seg.soft) {
        seg.soft.style.visibility = 'visible'
        seg.soft.style.strokeDashoffset = `${offset}`
      }
      const pt = seg.el.getPointAtLength(seg.len * p)
      activeGlint = { x: pt.x, y: pt.y, alpha: Math.sin(p * Math.PI) }
    }
  }

  safeRects.forEach((rect, idx) => {
    if (!rect) return
    const endAt = charFinishTimes[idx]
    if (t < endAt - 60) {
      rect.style.opacity = '0'
    } else if (t >= endAt + 150) {
      rect.style.opacity = '1'
    } else {
      rect.style.opacity = `${(t - (endAt - 60)) / 210}`
    }

    const wrap = cnWraps[idx]
    if (!wrap?.el) return
    let scale = 1
    let dy = 0
    const bounceElapsed = t - (endAt - 40)
    if (bounceElapsed > 0 && bounceElapsed < 280) {
      const u = bounceElapsed / 280
      const pop = Math.sin(u * Math.PI) * (1 - u * 0.35)
      scale = 1 + pop * 0.095
      dy = -pop * 3.5
    }
    wrap.el.setAttribute(
      'transform',
      `translate(${wrap.cx} ${(wrap.cy + dy).toFixed(2)}) rotate(${wrap.rot}) scale(${scale.toFixed(4)}) translate(${-wrap.cx} ${-wrap.cy})`
    )
  })

  if (activeGlint && t < writeEndMs) {
    penGlint.setAttribute('cx', activeGlint.x.toFixed(1))
    penGlint.setAttribute('cy', activeGlint.y.toFixed(1))
    penGlint.style.opacity = `${(0.35 + activeGlint.alpha * 0.65).toFixed(2)}`
  } else {
    penGlint.style.opacity = '0'
  }

  if (t <= holdEndMs) {
    hwWrap.style.opacity = '1'
    hwWrap.style.transform = 'translate3d(0, 0, 0)'
  } else if (t <= fadeEndMs) {
    const f = easeInOutSine((t - holdEndMs) / (fadeEndMs - holdEndMs))
    hwWrap.style.opacity = `${(1 - f).toFixed(3)}`
    hwWrap.style.transform = `translate3d(0, ${(-6 * f).toFixed(2)}px, 0)`
  } else {
    hwWrap.style.opacity = '0'
    hwWrap.style.transform = 'translate3d(0, 0, 0)'
  }
}

function tick(now) {
  if (startEpoch === null) startEpoch = now
  const elapsed = now - startEpoch
  renderLighting(elapsed + 650)
  renderHandwriting(elapsed)
  rafId = window.requestAnimationFrame(tick)
}

function handleEnter(event) {
  if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey || event.button !== 0) {
    return
  }
  event.preventDefault()
  if (entering.value) return
  if (reducedMotion) {
    router.push({ name: 'home' })
    return
  }
  entering.value = true
  blooming = true
  enterTimer = window.setTimeout(() => {
    router.push({ name: 'home' })
  }, 320)
}

onMounted(() => {
  motionQuery = window.matchMedia('(prefers-reduced-motion: reduce)')
  reducedMotion = motionQuery.matches
  motionQuery.addEventListener?.('change', handleMotionChange)

  pointer.x = pointer.tx = window.innerWidth * 0.5
  pointer.y = pointer.ty = window.innerHeight * 0.5

  resizeCanvases()
  initHandwritingTimeline()
  loadShowcaseMedia()

  window.addEventListener('resize', resizeCanvases)
  window.addEventListener('pointermove', handlePointerMove, { passive: true })
  window.addEventListener('pointerdown', handlePointerMove, { passive: true })
  document.addEventListener('mouseleave', handlePointerLeave)
  window.addEventListener('blur', handlePointerLeave)

  rafId = window.requestAnimationFrame(tick)
})

onBeforeUnmount(() => {
  window.cancelAnimationFrame(rafId)
  window.clearTimeout(enterTimer)
  motionQuery?.removeEventListener?.('change', handleMotionChange)
  window.removeEventListener('resize', resizeCanvases)
  window.removeEventListener('pointermove', handlePointerMove)
  window.removeEventListener('pointerdown', handlePointerMove)
  document.removeEventListener('mouseleave', handlePointerLeave)
  window.removeEventListener('blur', handlePointerLeave)
})
</script>

<template>
  <div class="landing" :class="{ 'is-entering': entering }">
    <!-- 最底层画布：网站图片资源 + 手绘资源瀑布流 -->
    <div class="waterfall-stage" aria-hidden="true">
      <div v-if="displayItems.length" class="media-stream">
        <div v-for="item in displayItems" :key="item.renderKey" class="media-card">
          <img
            :src="item.url"
            :alt="item.alt"
            decoding="async"
            @error="markBroken(item.key)"
          />
        </div>
      </div>
    </div>

    <!-- 遮罩与光影层：黑色遮挡 + 左下至右上光芒扫过 + 鼠标手电筒 -->
    <canvas ref="veilCanvasRef" class="lighting-canvas lighting-canvas--veil" aria-hidden="true"></canvas>
    <canvas ref="glowCanvasRef" class="lighting-canvas lighting-canvas--glow" aria-hidden="true"></canvas>

    <!-- 中央主视觉：白色 Q 版手写体循环动画 + 进入首页入口 -->
    <section class="hero-overlay">
      <div class="hero-core">
        <div
          ref="handwritingWrapRef"
          class="handwriting-wrap"
          role="heading"
          aria-level="1"
          aria-label="Hey 欢迎来到漫域"
        >
          <svg
            ref="handwritingSvgRef"
            class="handwriting-svg"
            viewBox="0 0 888 176"
            xmlns="http://www.w3.org/2000/svg"
            aria-hidden="true"
          >
            <defs>
              <radialGradient id="landing-glint-grad">
                <stop offset="0%" stop-color="#ffffff" stop-opacity="1" />
                <stop offset="40%" stop-color="#ffffff" stop-opacity="0.72" />
                <stop offset="100%" stop-color="#ffffff" stop-opacity="0" />
              </radialGradient>

              <mask id="landing-mask-huan" maskUnits="userSpaceOnUse" x="240" y="20" width="120" height="136">
                <rect x="240" y="20" width="120" height="136" fill="#000" />
                <rect class="mask-fill-safe" data-char="0" x="240" y="20" width="120" height="136" />
                <path class="mask-stroke" data-char="0" d="M 262 66 L 288 64 L 262 114" />
                <path class="mask-stroke" data-char="0" d="M 268 84 L 290 106" />
                <path class="mask-stroke" data-char="0" d="M 308 44 L 294 84" />
                <path class="mask-stroke" data-char="0" d="M 302 64 L 338 62 L 326 84" />
                <path class="mask-stroke" data-char="0" d="M 312 78 Q 306 112 282 132" />
                <path class="mask-stroke" data-char="0" d="M 310 92 Q 324 114 344 132" />
              </mask>

              <mask id="landing-mask-ying" maskUnits="userSpaceOnUse" x="342" y="20" width="120" height="136">
                <rect x="342" y="20" width="120" height="136" fill="#000" />
                <rect class="mask-fill-safe" data-char="1" x="342" y="20" width="120" height="136" />
                <path class="mask-stroke" data-char="1" d="M 412 48 L 390 60 L 390 108 L 412 94" />
                <path class="mask-stroke" data-char="1" d="M 416 62 L 438 60 L 436 102" />
                <path class="mask-stroke" data-char="1" d="M 418 62 L 418 118" />
                <path class="mask-stroke" data-char="1" d="M 366 52 L 380 66" />
                <path class="mask-stroke" data-char="1" d="M 360 80 L 376 80 L 366 108" />
                <path class="mask-stroke" data-char="1" d="M 356 118 Q 396 116 448 128" />
              </mask>

              <mask id="landing-mask-lai" maskUnits="userSpaceOnUse" x="444" y="20" width="120" height="136">
                <rect x="444" y="20" width="120" height="136" fill="#000" />
                <rect class="mask-fill-safe" data-char="2" x="444" y="20" width="120" height="136" />
                <path class="mask-stroke" data-char="2" d="M 474 62 L 534 60" />
                <path class="mask-stroke" data-char="2" d="M 476 76 L 490 88" />
                <path class="mask-stroke" data-char="2" d="M 532 74 L 518 88" />
                <path class="mask-stroke" data-char="2" d="M 460 92 L 548 90" />
                <path class="mask-stroke" data-char="2" d="M 504 42 L 504 136" />
                <path class="mask-stroke" data-char="2" d="M 502 92 Q 484 114 460 128" />
                <path class="mask-stroke" data-char="2" d="M 506 92 Q 524 114 548 128" />
              </mask>

              <mask id="landing-mask-dao" maskUnits="userSpaceOnUse" x="546" y="20" width="120" height="136">
                <rect x="546" y="20" width="120" height="136" fill="#000" />
                <rect class="mask-fill-safe" data-char="3" x="546" y="20" width="120" height="136" />
                <path class="mask-stroke" data-char="3" d="M 564 56 L 616 54" />
                <path class="mask-stroke" data-char="3" d="M 592 56 L 568 82 L 612 78" />
                <path class="mask-stroke" data-char="3" d="M 606 70 L 618 86" />
                <path class="mask-stroke" data-char="3" d="M 570 98 L 612 96" />
                <path class="mask-stroke" data-char="3" d="M 590 82 L 590 116" />
                <path class="mask-stroke" data-char="3" d="M 564 122 L 618 110" />
                <path class="mask-stroke" data-char="3" d="M 626 66 L 626 106" />
                <path class="mask-stroke" data-char="3" d="M 642 44 L 642 132 L 628 124" />
              </mask>

              <mask id="landing-mask-man" maskUnits="userSpaceOnUse" x="648" y="20" width="120" height="136">
                <rect x="648" y="20" width="120" height="136" fill="#000" />
                <rect class="mask-fill-safe" data-char="4" x="648" y="20" width="120" height="136" />
                <path class="mask-stroke" data-char="4" d="M 668 54 L 680 62" />
                <path class="mask-stroke" data-char="4" d="M 664 78 L 678 86" />
                <path class="mask-stroke" data-char="4" d="M 666 126 L 680 98" />
                <path class="mask-stroke" data-char="4" d="M 692 50 L 742 48 L 740 72 L 694 72 Z" />
                <path class="mask-stroke" data-char="4" d="M 688 82 L 748 80 L 744 98 L 692 98 Z" />
                <path class="mask-stroke" data-char="4" d="M 692 108 L 738 106 L 690 132" />
                <path class="mask-stroke" data-char="4" d="M 698 110 Q 722 124 752 134" />
              </mask>

              <mask id="landing-mask-yu" maskUnits="userSpaceOnUse" x="750" y="20" width="120" height="136">
                <rect x="750" y="20" width="120" height="136" fill="#000" />
                <rect class="mask-fill-safe" data-char="5" x="750" y="20" width="120" height="136" />
                <path class="mask-stroke" data-char="5" d="M 766 78 L 794 76" />
                <path class="mask-stroke" data-char="5" d="M 780 50 L 780 112" />
                <path class="mask-stroke" data-char="5" d="M 764 120 L 796 106" />
                <path class="mask-stroke" data-char="5" d="M 796 66 L 852 64" />
                <path class="mask-stroke" data-char="5" d="M 800 82 L 822 82 L 820 100 L 800 100 Z" />
                <path class="mask-stroke" data-char="5" d="M 796 116 L 824 108" />
                <path class="mask-stroke" data-char="5" d="M 824 44 Q 834 98 854 130 L 858 114" />
                <path class="mask-stroke" data-char="5" d="M 848 84 Q 834 112 816 128" />
                <path class="mask-stroke" data-char="5" d="M 838 48 L 850 58" />
              </mask>
            </defs>

            <g>
              <path class="hey-stroke--soft" d="M 60 40 C 53 66, 45 92, 38 118" />
              <path class="hey-stroke--soft" d="M 108 36 C 101 64, 94 92, 88 118" />
              <path class="hey-stroke--soft" d="M 41 79 C 64 74, 88 70, 116 72" />
              <path class="hey-stroke--soft" d="M 114 93 C 128 90, 147 80, 146 70 C 145 61, 134 59, 123 68 C 111 78, 109 101, 121 112 C 132 121, 149 114, 161 95" />
              <path class="hey-stroke--soft" d="M 167 70 C 162 88, 159 108, 169 114 C 179 119, 192 98, 201 68 C 195 96, 187 130, 177 149 C 170 160, 158 158, 159 146 C 160 133, 177 121, 212 103" />

              <path class="hey-stroke" d="M 60 40 C 53 66, 45 92, 38 118" />
              <path class="hey-stroke" d="M 108 36 C 101 64, 94 92, 88 118" />
              <path class="hey-stroke" d="M 41 79 C 64 74, 88 70, 116 72" />
              <path class="hey-stroke" d="M 114 93 C 128 90, 147 80, 146 70 C 145 61, 134 59, 123 68 C 111 78, 109 101, 121 112 C 132 121, 149 114, 161 95" />
              <path class="hey-stroke" d="M 167 70 C 162 88, 159 108, 169 114 C 179 119, 192 98, 201 68 C 195 96, 187 130, 177 149 C 170 160, 158 158, 159 146 C 160 133, 177 121, 212 103" />
            </g>

            <g>
              <g class="cn-char-wrap" data-char="0" data-cx="300" data-cy="91" data-rot="-3.2">
                <text class="cn-char" x="300" y="91" mask="url(#landing-mask-huan)">欢</text>
              </g>
              <g class="cn-char-wrap" data-char="1" data-cx="402" data-cy="88" data-rot="2.5">
                <text class="cn-char" x="402" y="88" mask="url(#landing-mask-ying)">迎</text>
              </g>
              <g class="cn-char-wrap" data-char="2" data-cx="504" data-cy="92" data-rot="-2.2">
                <text class="cn-char" x="504" y="92" mask="url(#landing-mask-lai)">来</text>
              </g>
              <g class="cn-char-wrap" data-char="3" data-cx="606" data-cy="88" data-rot="2.8">
                <text class="cn-char" x="606" y="88" mask="url(#landing-mask-dao)">到</text>
              </g>
              <g class="cn-char-wrap" data-char="4" data-cx="708" data-cy="92" data-rot="-2.5">
                <text class="cn-char" x="708" y="92" mask="url(#landing-mask-man)">漫</text>
              </g>
              <g class="cn-char-wrap" data-char="5" data-cx="810" data-cy="89" data-rot="2.2">
                <text class="cn-char" x="810" y="89" mask="url(#landing-mask-yu)">域</text>
              </g>
            </g>

            <circle ref="penGlintRef" class="pen-glint" cx="0" cy="0" r="14" fill="url(#landing-glint-grad)" />
          </svg>
        </div>

        <div class="enter-action">
          <RouterLink to="/home" class="enter-btn" @click="handleEnter">
            <span>进入漫域</span>
            <span class="enter-btn__icon" aria-hidden="true">
              <svg
                width="18"
                height="18"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                stroke-width="1.5"
                stroke-linecap="round"
                stroke-linejoin="round"
              >
                <path d="M5 12h14" />
                <path d="m13 6 6 6-6 6" />
              </svg>
            </span>
          </RouterLink>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.landing {
  position: fixed;
  inset: 0;
  z-index: 1;
  overflow: hidden;
  background: #050508;
  color: #ffffff;
  user-select: none;
  --font-hand: "ZCOOL KuaiLe", "YouYuan", "STYuanti", "Yuanti SC", "Hiragino Maru Gothic ProN", var(--font-ui);
}

.waterfall-stage {
  position: fixed;
  inset: 0;
  z-index: 1;
  overflow: hidden;
  padding: 16px;
  background: #08080d;
}

.media-stream {
  column-count: 5;
  column-gap: 16px;
  width: 100%;
}

.media-card {
  display: block;
  width: 100%;
  margin: 0 0 16px;
  break-inside: avoid;
  border-radius: 6px;
  overflow: hidden;
  background: #14131c;
  border: 1.5px solid rgba(255, 255, 255, 0.08);
  line-height: 0;
}

.media-card img {
  display: block;
  width: 100%;
  height: auto;
  object-fit: cover;
  pointer-events: none;
}

.lighting-canvas {
  position: fixed;
  inset: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
}

.lighting-canvas--veil {
  z-index: 2;
}

.lighting-canvas--glow {
  z-index: 3;
  mix-blend-mode: screen;
}

.hero-overlay {
  position: fixed;
  inset: 0;
  z-index: 10;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 24px;
  pointer-events: none;
  transition: opacity 280ms var(--motion-ease-morph), transform 280ms var(--motion-ease-morph);
}

.landing.is-entering .hero-overlay {
  opacity: 0;
  transform: scale(0.98);
}

.hero-core {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: min(920px, 94vw);
}

.hero-core::before {
  content: "";
  position: absolute;
  inset: -48px -72px;
  z-index: -1;
  background: radial-gradient(
    ellipse 56% 58% at 50% 48%,
    rgba(4, 4, 8, 0.52) 0%,
    rgba(4, 4, 8, 0.24) 48%,
    rgba(4, 4, 8, 0) 78%
  );
  pointer-events: none;
}

.handwriting-wrap {
  width: 100%;
  max-width: 880px;
  filter: drop-shadow(0 4px 24px rgba(0, 0, 0, 0.65))
          drop-shadow(0 0 18px rgba(255, 255, 255, 0.24));
  will-change: opacity, transform;
}

.handwriting-svg {
  display: block;
  width: 100%;
  height: auto;
  overflow: visible;
}

.cn-char {
  font-family: var(--font-hand);
  font-size: 76px;
  font-weight: 400;
  fill: #ffffff;
  stroke: #ffffff;
  stroke-width: 1.4;
  stroke-linejoin: round;
  paint-order: stroke fill;
  text-anchor: middle;
  dominant-baseline: central;
}

.hey-stroke {
  fill: none;
  stroke: #ffffff;
  stroke-width: 8.2;
  stroke-linecap: round;
  stroke-linejoin: round;
  visibility: hidden;
}

.hey-stroke--soft {
  fill: none;
  stroke: rgba(255, 255, 255, 0.34);
  stroke-width: 13;
  stroke-linecap: round;
  stroke-linejoin: round;
  filter: blur(2.6px);
  visibility: hidden;
}

.mask-stroke {
  fill: none;
  stroke: #ffffff;
  stroke-width: 28;
  stroke-linecap: round;
  stroke-linejoin: round;
  visibility: hidden;
}

.mask-fill-safe {
  fill: #ffffff;
  opacity: 0;
}

.pen-glint {
  pointer-events: none;
  opacity: 0;
}

.enter-action {
  margin-top: 36px;
  pointer-events: auto;
}

.enter-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  height: 48px;
  padding: 0 28px 0 32px;
  border-radius: 999px;
  border: 1.5px solid rgba(255, 255, 255, 0.48);
  background: rgba(8, 8, 12, 0.56);
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
  color: #ffffff;
  font-size: 16px;
  font-weight: 500;
  letter-spacing: 0.08em;
  text-decoration: none;
  transition:
    background-color 280ms var(--motion-ease-morph),
    border-color 280ms var(--motion-ease-morph),
    color 280ms var(--motion-ease-morph),
    transform 280ms var(--motion-ease-morph);
}

.enter-btn__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  transition: transform 280ms var(--motion-ease-morph);
}

@media (hover: hover) {
  .enter-btn:hover {
    background: #ffffff;
    border-color: #ffffff;
    color: var(--ink);
    transform: translateY(-1px);
  }

  .enter-btn:hover .enter-btn__icon {
    transform: translateX(4px);
  }
}

.enter-btn:active {
  transform: scale(0.97);
}

.enter-btn:focus-visible {
  outline: 2px solid var(--violet);
  outline-offset: 4px;
}

@media (max-width: 1360px) {
  .media-stream {
    column-count: 4;
  }
}

@media (max-width: 960px) {
  .media-stream {
    column-count: 3;
    column-gap: 14px;
  }

  .media-card {
    margin-bottom: 14px;
  }
}

@media (max-width: 600px) {
  .waterfall-stage {
    padding: 12px;
  }

  .media-stream {
    column-count: 2;
    column-gap: 12px;
  }

  .media-card {
    margin-bottom: 12px;
  }

  .enter-action {
    margin-top: 28px;
  }

  .enter-btn {
    height: 44px;
    padding: 0 22px 0 26px;
    font-size: 15px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .hero-overlay,
  .enter-btn,
  .enter-btn__icon {
    transition-duration: 150ms !important;
  }

  .landing.is-entering .hero-overlay {
    transform: none;
  }
}
</style>
