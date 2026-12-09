<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import { useSlidingIndicator } from '../composables/useSlidingIndicator'
import { toast } from '../composables/useToast'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const NAV_ITEMS = [
  { key: 'home', label: '首页', to: '/home' },
  { key: 'comics', label: '漫画', to: '/comics' },
  { key: 'images', label: '图片', to: '/images' },
  { key: 'freehand', label: '手绘', to: '/freehand' }
]

const navCapsuleRef = ref(null)
const menuOpen = ref(false)
const menuRef = ref(null)
const slideoutRef = ref(null)
const actionsRef = ref(null)
const accountTrigger = ref(null)
const primaryLinkRef = ref(null)

// 滑出菜单内条目悬停高亮块（纯 transform 跟随）
const hoverBarStyle = ref({ opacity: 0, transform: 'translate3d(0, 0, 0)', height: '0px' })

// 桌面端悬停：开启延时、关闭延时、安全三角区判定
let openTimer = null
let closeTimer = null
let leaveAnchor = null

const { refresh: refreshNavIndicator } = useSlidingIndicator(navCapsuleRef, {
  tabSelector: '.nav-btn',
  activeSelector: '.nav-btn.is-active'
})

const activeKey = computed(() => {
  const path = route.path
  if (path.startsWith('/comics') || path.startsWith('/comic/')) return 'comics'
  if (path.startsWith('/images')) return 'images'
  if (path.startsWith('/freehand')) return 'freehand'
  if (path.startsWith('/home') || path.startsWith('/activity')) return 'home'
  return ''
})

const avatarInitial = computed(() => {
  const name = auth.user?.nickname || auth.user?.username || '漫'
  return name.slice(0, 1)
})

function clearTimers() {
  if (openTimer) {
    clearTimeout(openTimer)
    openTimer = null
  }
  if (closeTimer) {
    clearTimeout(closeTimer)
    closeTimer = null
  }
}

function pointInTriangle(p, a, b, c) {
  const sign = (p1, p2, p3) => (p1.x - p3.x) * (p2.y - p3.y) - (p2.x - p3.x) * (p1.y - p3.y)
  const d1 = sign(p, a, b)
  const d2 = sign(p, b, c)
  const d3 = sign(p, c, a)
  const hasNeg = d1 < 0 || d2 < 0 || d3 < 0
  const hasPos = d1 > 0 || d2 > 0 || d3 > 0
  return !(hasNeg && hasPos)
}

function isInSafeTriangle(clientX, clientY) {
  if (!leaveAnchor || !slideoutRef.value || !menuOpen.value) return false
  const rect = slideoutRef.value.getBoundingClientRect()
  if (rect.width <= 0 || rect.height <= 0) return false
  const p = { x: clientX, y: clientY }
  // 从头像/滑出条移向下方菜单时，构造当前锚点与面板左右上角的安全三角区
  const topLeft = { x: rect.left - 8, y: rect.top - 4 }
  const topRight = { x: rect.right + 8, y: rect.top - 4 }
  const bottomLeft = { x: rect.left - 8, y: rect.bottom }
  return pointInTriangle(p, leaveAnchor, topLeft, topRight)
    || pointInTriangle(p, leaveAnchor, topLeft, bottomLeft)
}

function onDockEnter() {
  clearTimers()
  leaveAnchor = null
  if (menuOpen.value) return
  openTimer = setTimeout(() => {
    menuOpen.value = true
  }, 55)
}

function onDockLeave(event) {
  clearTimers()
  leaveAnchor = { x: event.clientX, y: event.clientY }
  closeTimer = setTimeout(() => {
    menuOpen.value = false
    leaveAnchor = null
    hideHoverBar()
  }, 170)
}

function onDocumentPointerMove(event) {
  if (!menuOpen.value || !leaveAnchor) return
  if (menuRef.value?.contains(event.target)) {
    clearTimers()
    leaveAnchor = null
    return
  }
  if (isInSafeTriangle(event.clientX, event.clientY)) {
    clearTimers()
    closeTimer = setTimeout(() => {
      menuOpen.value = false
      leaveAnchor = null
      hideHoverBar()
    }, 170)
  }
}

async function toggleMenuClick(event) {
  clearTimers()
  const next = !menuOpen.value
  menuOpen.value = next
  if (!next) {
    hideHoverBar()
    return
  }
  if (event && event.detail === 0) {
    await nextTick()
    primaryLinkRef.value?.$el?.focus?.() || slideoutRef.value?.querySelector('a, button')?.focus?.()
  }
}

function moveHoverBar(event) {
  const host = actionsRef.value
  const item = event.currentTarget
  if (!host || !item) return
  const hostRect = host.getBoundingClientRect()
  const itemRect = item.getBoundingClientRect()
  hoverBarStyle.value = {
    opacity: 1,
    height: `${itemRect.height}px`,
    transform: `translate3d(0, ${itemRect.top - hostRect.top}px, 0)`
  }
}

function hideHoverBar() {
  hoverBarStyle.value = { ...hoverBarStyle.value, opacity: 0 }
}

async function handleLogout() {
  try {
    await auth.logout()
    menuOpen.value = false
    hideHoverBar()
    toast('已退出登录', 'success')
    router.push({ name: 'home' })
  } catch (error) {
    toast(error.message || '退出失败', 'error')
  }
}

function handleOutside(event) {
  if (menuRef.value && !menuRef.value.contains(event.target)) {
    clearTimers()
    menuOpen.value = false
    hideHoverBar()
  }
}

function handleKeydown(event) {
  if (event.key === 'Escape' && menuOpen.value) {
    clearTimers()
    menuOpen.value = false
    hideHoverBar()
    accountTrigger.value?.focus()
  }
}

watch(
  () => route.fullPath,
  () => {
    clearTimers()
    menuOpen.value = false
    hideHoverBar()
  }
)

onMounted(() => {
  document.addEventListener('click', handleOutside)
  document.addEventListener('keydown', handleKeydown)
  document.addEventListener('pointermove', onDocumentPointerMove, { passive: true })
  requestAnimationFrame(() => refreshNavIndicator(false))
  document.fonts?.ready?.then(() => refreshNavIndicator(false)).catch(() => {})
})

onBeforeUnmount(() => {
  clearTimers()
  document.removeEventListener('click', handleOutside)
  document.removeEventListener('keydown', handleKeydown)
  document.removeEventListener('pointermove', onDocumentPointerMove)
})
</script>

<template>
  <header class="site-header">
    <div class="header-inner">
      <RouterLink to="/" class="brand-pill" aria-label="漫域动效首页">
        <span class="brand-pill__mark" aria-hidden="true">
          <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
            <path d="M12 3 4 7.5v9L12 21l8-4.5v-9L12 3z" />
            <path d="M12 12 20 7.5M12 12v9M12 12 4 7.5" />
          </svg>
        </span>
        <span class="brand-pill__name">
          <strong>漫域</strong>
          <small>MANGA HUB</small>
        </span>
      </RouterLink>

      <!-- 单个长胶囊包裹四个主导航按钮（纯 transform 弹性拉伸指示胶囊） -->
      <nav ref="navCapsuleRef" class="nav-capsule" aria-label="主导航">
        <RouterLink
          v-for="item in NAV_ITEMS"
          :key="item.key"
          :to="item.to"
          class="nav-btn"
          :class="{ 'is-active': activeKey === item.key }"
        >
          <svg v-if="item.key === 'home'" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M3 10.5 12 3l9 7.5" />
            <path d="M5 9.5V20h14V9.5" />
          </svg>
          <svg v-else-if="item.key === 'comics'" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M4 19.5v-15A2.5 2.5 0 0 1 6.5 2H20v20H6.5a2.5 2.5 0 0 1 0-5H20" />
          </svg>
          <svg v-else-if="item.key === 'images'" viewBox="0 0 24 24" aria-hidden="true">
            <rect x="3" y="4" width="18" height="16" rx="3" />
            <circle cx="8.5" cy="9.5" r="1.5" />
            <path d="m21 15-4.5-4.5L6 20" />
          </svg>
          <svg v-else viewBox="0 0 24 24" aria-hidden="true">
            <path d="M12 19 19 12l3 3-7 7-3-3z" />
            <path d="m18 13-1.5-7.5L2 2l3.5 14.5L13 18l5-5z" />
            <path d="m2 2 7.586 7.586" />
          </svg>
          <span>{{ item.label }}</span>
        </RouterLink>
      </nav>

      <!-- 最右侧独立登录 / 个人头像与悬停滑出组件 -->
      <div class="auth-dock">
        <div
          v-if="auth.isLoggedIn"
          ref="menuRef"
          class="avatar-dock"
          :class="{ 'is-open': menuOpen }"
          @mouseenter="onDockEnter"
          @mouseleave="onDockLeave"
        >
          <RouterLink to="/me" class="avatar-hover-rail" aria-label="前往个人中心">
            前往个人中心 →
          </RouterLink>

          <button
            ref="accountTrigger"
            class="avatar-trigger"
            type="button"
            :aria-expanded="menuOpen"
            aria-haspopup="menu"
            aria-label="个人账户菜单"
            @click.stop="toggleMenuClick"
          >
            <img v-if="auth.user?.avatar" :src="auth.user.avatar" :alt="auth.user.nickname || auth.user.username" class="avatar-trigger__img" />
            <span v-else class="avatar-trigger__img avatar-trigger__img--text">{{ avatarInitial }}</span>
            <span class="avatar-trigger__dot" aria-hidden="true"></span>
          </button>

          <Transition name="slideout">
            <div v-show="menuOpen" ref="slideoutRef" class="profile-slideout" role="menu">
              <div class="ps-head menu-item-in" :style="{ '--item-index': 0, '--menu-delay': '80ms' }">
                <img v-if="auth.user?.avatar" :src="auth.user.avatar" alt="" class="ps-head__av" />
                <span v-else class="ps-head__av ps-head__av--text">{{ avatarInitial }}</span>
                <div class="ps-head__info">
                  <strong>{{ auth.user?.nickname || auth.user?.username }}</strong>
                  <span>@{{ auth.user?.username }}</span>
                </div>
              </div>

              <RouterLink
                ref="primaryLinkRef"
                to="/me"
                class="ps-primary menu-item-in"
                :style="{ '--item-index': 1, '--menu-delay': '80ms' }"
                role="menuitem"
                @click="menuOpen = false"
              >
                <span>前往个人中心</span>
                <span aria-hidden="true">→</span>
              </RouterLink>

              <div ref="actionsRef" class="ps-actions" @mouseleave="hideHoverBar">
                <span class="ps-highlight" :style="hoverBarStyle" aria-hidden="true"></span>
                <RouterLink
                  v-if="auth.isAdmin"
                  to="/admin"
                  class="ps-link menu-item-in"
                  :style="{ '--item-index': 2, '--menu-delay': '80ms' }"
                  role="menuitem"
                  @mouseenter="moveHoverBar"
                  @focus="moveHoverBar"
                  @click="menuOpen = false"
                >
                  <span>管理台</span>
                  <span aria-hidden="true">↗</span>
                </RouterLink>
                <button
                  type="button"
                  class="ps-link is-danger menu-item-in"
                  :style="{ '--item-index': auth.isAdmin ? 3 : 2, '--menu-delay': '80ms' }"
                  role="menuitem"
                  @mouseenter="moveHoverBar"
                  @focus="moveHoverBar"
                  @click="handleLogout"
                >
                  <span>退出登录</span>
                  <span aria-hidden="true">⎋</span>
                </button>
              </div>
            </div>
          </Transition>
        </div>

        <RouterLink v-else to="/login" class="login-standalone">
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4" />
            <polyline points="10 17 15 12 10 7" />
            <line x1="15" y1="12" x2="3" y2="12" />
          </svg>
          <span>登录</span>
        </RouterLink>
      </div>
    </div>
  </header>
</template>

<style scoped>
.site-header {
  position: fixed;
  inset: 0 0 auto;
  z-index: 90;
  height: var(--header-h);
  display: flex;
  align-items: center;
  padding: 0 28px;
  background: linear-gradient(180deg, rgba(35, 34, 34, 0.94) 0%, rgba(35, 34, 34, 0.72) 70%, rgba(35, 34, 34, 0) 100%);
  pointer-events: none;
}

.header-inner {
  width: min(1440px, 100%);
  margin: 0 auto;
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  align-items: center;
  gap: 16px;
}

.header-inner > * {
  pointer-events: auto;
}

/* 左侧品牌胶囊 */
.brand-pill {
  justify-self: start;
  display: inline-flex;
  align-items: center;
  gap: 10px;
  height: 46px;
  padding: 0 18px 0 12px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.08);
  background: rgba(44, 44, 45, 0.9);
  backdrop-filter: blur(14px);
  -webkit-backdrop-filter: blur(14px);
  box-shadow: var(--shadow-raised);
  transition: border-color 180ms ease;
}

@media (hover: hover) {
  .brand-pill:hover {
    border-color: rgba(216, 191, 140, 0.34);
  }
}

.brand-pill__mark {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: radial-gradient(circle at 32% 28%, #3c3a36, #181819);
  border: 1px solid rgba(216, 191, 140, 0.45);
  display: grid;
  place-items: center;
  color: var(--gold-bright);
  box-shadow: inset 1px 1px 4px #0f0f10;
}

.brand-pill__name {
  display: flex;
  flex-direction: column;
  line-height: 1.05;
}

.brand-pill__name strong {
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.08em;
  color: var(--ink);
}

.brand-pill__name small {
  font-family: var(--font-mono);
  font-size: 9px;
  letter-spacing: 0.14em;
  color: var(--muted);
  margin-top: 2px;
}

/* 居中单长胶囊包裹四个主按钮（由 useSlidingIndicator 驱动纯 transform 胶囊） */
.nav-capsule {
  justify-self: center;
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 5px 6px;
  border-radius: 999px;
  background: rgba(47, 47, 48, 0.92);
  backdrop-filter: blur(18px);
  -webkit-backdrop-filter: blur(18px);
  border: 1px solid rgba(255, 255, 255, 0.09);
  box-shadow: var(--shadow-raised);
  --tab-indicator-bg: var(--well-deep);
  --tab-indicator-border: 1px solid rgba(255, 255, 255, 0.08);
  --tab-indicator-shadow: inset 2px 2px 6px #09090a, inset -1px -1px 4px rgba(92, 91, 92, 0.32);
  --tab-indicator-radius: 999px;
}

.nav-btn {
  position: relative;
  z-index: 1;
  display: inline-flex;
  align-items: center;
  gap: 7px;
  height: 36px;
  padding: 0 20px;
  border-radius: 999px;
  color: var(--ink-2);
  font-size: 14px;
  font-weight: 500;
  letter-spacing: 0.02em;
  white-space: nowrap;
  transition: color 180ms ease;
}

.nav-btn svg {
  width: 15px;
  height: 15px;
  stroke: currentColor;
  fill: none;
  stroke-width: 1.75;
  stroke-linecap: round;
  stroke-linejoin: round;
  opacity: 0.8;
  transition: opacity 180ms ease, color 180ms ease;
}

@media (hover: hover) {
  .nav-btn:hover {
    color: var(--ink);
  }
}

.nav-btn.is-active {
  color: var(--ink);
}

.nav-btn.is-active svg {
  opacity: 1;
  color: var(--gold-bright);
}

/* 最右侧独立登录/头像区 */
.auth-dock {
  justify-self: end;
  position: relative;
  display: flex;
  align-items: center;
}

.login-standalone {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 44px;
  padding: 0 20px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.12);
  background: rgba(44, 44, 45, 0.94);
  backdrop-filter: blur(14px);
  -webkit-backdrop-filter: blur(14px);
  color: var(--ink);
  font-size: 13.5px;
  font-weight: 500;
  box-shadow: var(--shadow-raised);
  transition: border-color 180ms ease, color 180ms ease;
  white-space: nowrap;
}

.login-standalone svg {
  width: 15px;
  height: 15px;
  stroke: currentColor;
  fill: none;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

@media (hover: hover) {
  .login-standalone:hover {
    border-color: rgba(216, 191, 140, 0.56);
    color: var(--gold-bright);
  }
}

.login-standalone:active {
  transform: scale(0.97);
}

.avatar-dock {
  position: relative;
  display: inline-flex;
  align-items: center;
}

.avatar-trigger {
  position: relative;
  z-index: 3;
  width: 46px;
  height: 46px;
  padding: 3px;
  border-radius: 50%;
  border: 1.5px solid rgba(216, 191, 140, 0.62);
  background: var(--surface-card);
  box-shadow: var(--shadow-raised);
  display: grid;
  place-items: center;
  transition: border-color 180ms ease, box-shadow 180ms ease;
}

.avatar-dock.is-open .avatar-trigger {
  border-color: var(--gold-bright);
  box-shadow: 0 0 0 4px rgba(216, 191, 140, 0.12), var(--shadow-raised);
}

.avatar-trigger__img {
  width: 100%;
  height: 100%;
  border-radius: 50%;
  object-fit: cover;
}

.avatar-trigger__img--text {
  display: grid;
  place-items: center;
  background: radial-gradient(circle at 30% 25%, #ecd096, #7a5d4e 55%, #272530);
  color: #ffffff;
  font-size: 16px;
  font-weight: 600;
}

.avatar-trigger__dot {
  position: absolute;
  right: 1px;
  bottom: 1px;
  width: 11px;
  height: 11px;
  border-radius: 50%;
  background: var(--green);
  border: 2px solid var(--ground);
  box-shadow: 0 0 8px rgba(34, 197, 94, 0.6);
}

/* 悬停时向左滑出的“前往个人中心”快捷胶囊 */
.avatar-hover-rail {
  position: absolute;
  right: 36px;
  top: 50%;
  transform: translate3d(18px, -50%, 0);
  opacity: 0;
  pointer-events: none;
  height: 36px;
  padding: 0 22px 0 14px;
  border-radius: 999px 0 0 999px;
  background: #201f20;
  border: 1px solid rgba(216, 191, 140, 0.34);
  border-right: 0;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 500;
  color: var(--gold-bright);
  white-space: nowrap;
  box-shadow: -4px 4px 12px rgba(0, 0, 0, 0.45);
  transition: transform 240ms var(--motion-ease-morph), opacity 180ms ease;
  z-index: 1;
}

.avatar-dock.is-open .avatar-hover-rail {
  transform: translate3d(0, -50%, 0);
  opacity: 1;
  pointer-events: auto;
}

/* 悬停/点击自头像边角展开的不透明个人中心面板 */
.profile-slideout {
  position: absolute;
  top: calc(100% + 12px);
  right: 0;
  width: 244px;
  padding: 15px;
  border-radius: 20px;
  background: #262627;
  border: 1px solid rgba(255, 255, 255, 0.14);
  box-shadow: 0 20px 46px rgba(0, 0, 0, 0.74), var(--shadow-raised);
  transform-origin: top right;
  z-index: 20;
}

.profile-slideout::before {
  content: "";
  position: absolute;
  top: -16px;
  right: 0;
  width: 140px;
  height: 18px;
}

.slideout-enter-active {
  transition: opacity 180ms ease-out, transform 240ms var(--motion-ease-morph);
}

.slideout-leave-active {
  transition: opacity 140ms ease-in, transform 180ms var(--motion-ease-morph);
}

.slideout-enter-from,
.slideout-leave-to {
  opacity: 0;
  transform: translate3d(10px, -10px, 0) scale(0.92);
}

@media (max-width: 760px) {
  .slideout-enter-active {
    transition: opacity 220ms ease-out, transform 360ms var(--motion-ease-morph);
  }
}

.ps-head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-bottom: 12px;
  margin-bottom: 12px;
  border-bottom: 1px dashed var(--line-dashed);
}

.ps-head__av {
  width: 38px;
  height: 38px;
  border-radius: 50%;
  object-fit: cover;
  border: 1.5px solid var(--gold);
  flex: none;
}

.ps-head__av--text {
  display: grid;
  place-items: center;
  background: radial-gradient(circle at 30% 25%, #ecd096, #7a5d4e 55%, #272530);
  color: #ffffff;
  font-size: 14px;
  font-weight: 600;
}

.ps-head__info {
  min-width: 0;
  flex: 1;
}

.ps-head__info strong {
  display: block;
  font-size: 14px;
  font-weight: 600;
  color: var(--ink);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.ps-head__info span {
  display: block;
  font-size: 11px;
  color: var(--muted);
  margin-top: 2px;
}

.ps-primary {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 14px;
  border-radius: 999px;
  border: 1px solid rgba(216, 191, 140, 0.65);
  background: radial-gradient(circle at 50% 55%, rgba(255, 206, 122, 0.16), rgba(46, 40, 30, 0.94));
  color: var(--gold-bright);
  font-size: 12.5px;
  font-weight: 500;
  margin-bottom: 8px;
  transition: filter 160ms ease;
}

.ps-primary:hover {
  filter: brightness(1.12);
}

.ps-actions {
  position: relative;
  display: grid;
  gap: 4px;
}

.ps-highlight {
  position: absolute;
  left: 0;
  right: 0;
  top: 0;
  border-radius: 11px;
  background: rgba(255, 255, 255, 0.075);
  pointer-events: none;
  z-index: 0;
  transition: transform 200ms var(--motion-ease-morph), height 200ms ease, opacity 150ms ease;
}

.ps-link {
  position: relative;
  z-index: 1;
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 11px;
  border: 0;
  border-radius: 11px;
  background: transparent;
  color: var(--ink-2);
  font-size: 12.5px;
  text-align: left;
  transition: color 150ms ease;
}

.ps-link:hover {
  color: var(--ink);
}

.ps-link.is-danger {
  color: var(--pink);
}

@media (max-width: 960px) {
  .site-header {
    padding: 0 16px;
  }

  .brand-pill__name small {
    display: none;
  }

  .nav-btn {
    padding: 0 14px;
    font-size: 13px;
  }

  .avatar-hover-rail {
    display: none;
  }
}

@media (max-width: 680px) {
  .header-inner {
    grid-template-columns: auto 1fr auto;
    gap: 8px;
  }

  .brand-pill {
    height: 40px;
    padding: 0 10px 0 8px;
  }

  .brand-pill__name {
    display: none;
  }

  .nav-capsule {
    padding: 4px;
    gap: 2px;
  }

  .nav-btn {
    height: 32px;
    padding: 0 10px;
    font-size: 12.5px;
  }

  .nav-btn svg {
    display: none;
  }

  .login-standalone {
    height: 40px;
    padding: 0 13px;
    font-size: 12.5px;
  }

  .login-standalone svg {
    display: none;
  }

  .avatar-trigger {
    width: 40px;
    height: 40px;
  }
}
</style>
