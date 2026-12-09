import { nextTick, reactive } from 'vue'

const TAB_ORDER = {
  home: 0,
  library: 1,
  images: 2,
  freehand: 3
}

export const transitionState = reactive({
  activeComicId: null,
  activeActivityId: null,
  flatteningComicId: null
})

export function prefersReducedMotion() {
  return typeof window !== 'undefined' && window.matchMedia('(prefers-reduced-motion: reduce)').matches
}

export function supportsViewTransitions() {
  return typeof document !== 'undefined' && typeof document.startViewTransition === 'function'
}

export function markComicTransition(comicId) {
  transitionState.activeComicId = comicId != null ? String(comicId) : null
  transitionState.flatteningComicId = transitionState.activeComicId
}

export function markActivityTransition(activityId) {
  transitionState.activeActivityId = activityId != null ? String(activityId) : null
}

export function clearSharedTransitions() {
  transitionState.activeComicId = null
  transitionState.activeActivityId = null
  transitionState.flatteningComicId = null
}

export function resolveRouteDirection(fromName, toName) {
  const fromIdx = TAB_ORDER[fromName]
  const toIdx = TAB_ORDER[toName]
  if (fromIdx == null || toIdx == null || fromIdx === toIdx) return 'none'
  return toIdx > fromIdx ? 'forward' : 'backward'
}

export function setRootTransitionClass(name) {
  if (typeof document === 'undefined') return
  const root = document.documentElement
  root.classList.remove('vt-forward', 'vt-backward', 'vt-shared')
  if (name) root.classList.add(name)
}

export function installRouterViewTransitions(router) {
  if (!router) return

  let pendingResolve = null
  let activeTransition = null

  router.beforeResolve((to, from) => {
    if (!from.name || to.fullPath === from.fullPath) return true
    if (!supportsViewTransitions() || prefersReducedMotion()) {
      clearSharedTransitions()
      return true
    }

    // 跨路由共享元素：漫画 3D 书架 <-> 漫画详情
    const comicShared =
      (from.name === 'library' && to.name === 'comic-detail') ||
      (from.name === 'comic-detail' && to.name === 'library')
    if (comicShared) {
      const id = to.params.id || from.params.id
      if (id) markComicTransition(id)
    }

    // 跨路由共享元素：手绘页活动横幅 <-> 活动页/首页
    const activityShared =
      (from.name === 'freehand' && (to.name === 'activity-detail' || to.name === 'activity')) ||
      ((from.name === 'activity-detail' || from.name === 'activity') && to.name === 'freehand')
    if (activityShared) {
      const id = to.params.id || from.params.id || transitionState.activeActivityId
      if (id) markActivityTransition(id)
    }

    const dir = resolveRouteDirection(from.name, to.name)
    if (comicShared || activityShared) {
      setRootTransitionClass('vt-shared')
    } else if (dir !== 'none') {
      setRootTransitionClass(dir === 'forward' ? 'vt-forward' : 'vt-backward')
    } else {
      return true
    }

    if (pendingResolve) {
      const flush = pendingResolve
      pendingResolve = null
      flush()
    }
    if (activeTransition) {
      try {
        activeTransition.skipTransition?.()
      } catch {
        /* 忽略中途打断 */
      }
      activeTransition = null
    }

    return new Promise((resolve) => {
      try {
        const vt = document.startViewTransition(() => new Promise((done) => {
          pendingResolve = done
          resolve(true)
        }))
        activeTransition = vt
        vt.ready?.catch(() => {})
        vt.updateCallbackDone?.catch(() => {})
        vt.finished
          ?.catch(() => {})
          .finally(() => {
            if (activeTransition === vt) activeTransition = null
            setRootTransitionClass('')
            transitionState.flatteningComicId = null
          })
      } catch {
        setRootTransitionClass('')
        clearSharedTransitions()
        resolve(true)
      }
    })
  })

  router.afterEach(() => {
    if (pendingResolve) {
      const done = pendingResolve
      pendingResolve = null
      nextTick(() => done())
    }
  })

  router.onError(() => {
    if (pendingResolve) {
      const done = pendingResolve
      pendingResolve = null
      done()
    }
    setRootTransitionClass('')
    clearSharedTransitions()
  })
}
