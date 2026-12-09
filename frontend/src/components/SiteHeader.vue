<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import { toast } from '../composables/useToast'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const keyword = ref('')
const menuOpen = ref(false)
const mobileOpen = ref(false)
const menuRef = ref(null)
const accountTrigger = ref(null)
const mobileNavRef = ref(null)
const mobileToggle = ref(null)

function submitSearch() {
  const q = keyword.value.trim()
  router.push({ name: 'library', query: q ? { q } : {} })
  mobileOpen.value = false
}

async function handleLogout() {
  try {
    await auth.logout()
    menuOpen.value = false
    toast('已退出登录', 'success')
    router.push({ name: 'home' })
  } catch (error) {
    toast(error.message || '退出失败', 'error')
  }
}

function handleOutside(event) {
  if (menuRef.value && !menuRef.value.contains(event.target)) {
    menuOpen.value = false
  }
  if (mobileOpen.value
    && !mobileNavRef.value?.contains(event.target)
    && !mobileToggle.value?.contains(event.target)) {
    mobileOpen.value = false
  }
}

function handleKeydown(event) {
  if (event.key !== 'Escape') return
  if (menuOpen.value) {
    menuOpen.value = false
    accountTrigger.value?.focus()
    return
  }
  if (mobileOpen.value) {
    mobileOpen.value = false
    mobileToggle.value?.focus()
  }
}

watch(
  () => route.fullPath,
  () => {
    menuOpen.value = false
    mobileOpen.value = false
  }
)

onMounted(() => {
  document.addEventListener('click', handleOutside)
  document.addEventListener('keydown', handleKeydown)
})
onBeforeUnmount(() => {
  document.removeEventListener('click', handleOutside)
  document.removeEventListener('keydown', handleKeydown)
})
</script>

<template>
  <header class="site-header">
    <div class="container header-inner">
      <RouterLink to="/" class="brand" aria-label="漫域动效首页">
        <img class="brand__mark" src="/brand-mark.png" alt="" aria-hidden="true" />
        <span class="brand__text">
          <strong>漫域</strong>
          <small>マンガ</small>
        </span>
      </RouterLink>

      <nav class="main-nav">
        <RouterLink to="/home" class="nav-link">首页</RouterLink>
        <RouterLink to="/comics" class="nav-link">漫画库</RouterLink>
        <RouterLink to="/images" class="nav-link">图片库</RouterLink>
        <RouterLink to="/freehand" class="nav-link">手绘图</RouterLink>
        <RouterLink v-if="auth.isAdmin" to="/admin" class="nav-link">管理台</RouterLink>
      </nav>

      <div class="header-tools">
        <RouterLink to="/home" class="mobile-home btn btn--ghost btn--sm">首页</RouterLink>

        <form class="search" role="search" @submit.prevent="submitSearch">
          <input v-model="keyword" class="search__input" type="search" placeholder="搜索漫画名…" aria-label="搜索漫画" />
          <button class="search__btn" type="submit" aria-label="搜索">
            <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="2">
              <circle cx="11" cy="11" r="7" />
              <path d="m16.6 16.6 3.4 3.4" stroke-linecap="round" />
            </svg>
          </button>
        </form>

        <div v-if="auth.isLoggedIn" ref="menuRef" class="account">
          <button ref="accountTrigger" class="account__trigger" type="button" :aria-expanded="menuOpen" @click.stop="menuOpen = !menuOpen">
            <img v-if="auth.user.avatar" :src="auth.user.avatar" alt="" class="account__avatar" />
            <span v-else class="account__avatar account__avatar--text">{{ (auth.user.nickname || auth.user.username).slice(0, 1) }}</span>
            <span class="account__name">{{ auth.user.nickname || auth.user.username }}</span>
          </button>
          <Transition name="menu">
            <div v-if="menuOpen" class="account__menu">
              <div class="account__meta menu-item-in" :style="{ '--item-index': 0, '--menu-delay': '140ms' }">
                <strong>{{ auth.user.nickname || auth.user.username }}</strong>
                <span>@{{ auth.user.username }}</span>
              </div>
              <RouterLink to="/me" class="account__item menu-item-in" :style="{ '--item-index': 1, '--menu-delay': '140ms' }">个人中心</RouterLink>
              <RouterLink v-if="auth.isAdmin" to="/admin" class="account__item menu-item-in" :style="{ '--item-index': 2, '--menu-delay': '140ms' }">管理台</RouterLink>
              <button type="button" class="account__item is-danger menu-item-in" :style="{ '--item-index': 3, '--menu-delay': '140ms' }" @click="handleLogout">退出登录</button>
            </div>
          </Transition>
        </div>

        <div v-else class="auth-actions">
          <RouterLink to="/login" class="btn btn--ghost btn--sm">登录</RouterLink>
          <RouterLink to="/register" class="btn btn--primary btn--sm">注册</RouterLink>
        </div>

        <button ref="mobileToggle" class="mobile-toggle" type="button" :aria-expanded="mobileOpen" aria-label="打开导航" @click="mobileOpen = !mobileOpen">
          <span class="mobile-toggle__text">菜单</span>
        </button>
      </div>
    </div>

    <Transition name="mobile-nav">
      <nav v-if="mobileOpen" ref="mobileNavRef" class="main-nav-mobile" aria-label="移动导航">
        <RouterLink to="/home" class="nav-link mobile-nav__item menu-item-in" :style="{ '--item-index': 0, '--menu-delay': '180ms' }" @click="mobileOpen = false">首页</RouterLink>
        <RouterLink to="/comics" class="nav-link mobile-nav__item menu-item-in" :style="{ '--item-index': 1, '--menu-delay': '180ms' }" @click="mobileOpen = false">漫画库</RouterLink>
        <RouterLink to="/images" class="nav-link mobile-nav__item menu-item-in" :style="{ '--item-index': 2, '--menu-delay': '180ms' }" @click="mobileOpen = false">图片库</RouterLink>
        <RouterLink to="/freehand" class="nav-link mobile-nav__item menu-item-in" :style="{ '--item-index': 3, '--menu-delay': '180ms' }" @click="mobileOpen = false">手绘图</RouterLink>
        <RouterLink v-if="auth.isAdmin" to="/admin" class="nav-link mobile-nav__item menu-item-in" :style="{ '--item-index': 4, '--menu-delay': '180ms' }" @click="mobileOpen = false">管理台</RouterLink>
      </nav>
    </Transition>
  </header>
</template>

<style scoped>
.site-header {
  position: fixed;
  inset: 0 0 auto;
  z-index: 80;
  height: var(--header-h);
  display: flex;
  align-items: center;
  background: var(--paper);
  border-bottom: 2px solid var(--ink);
}

.header-inner {
  display: flex;
  align-items: center;
  gap: 22px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 9px;
  flex: none;
}

.brand__mark {
  width: 34px;
  height: 34px;
  display: block;
  border: 2px solid var(--ink);
  border-radius: 6px;
  background: #fff;
  object-fit: cover;
}

.brand__text {
  display: flex;
  flex-direction: column;
  line-height: 1;
}

.brand__text strong {
  font-family: var(--font-display);
  font-size: 21px;
  font-weight: 900;
  letter-spacing: 0.08em;
  color: var(--ink);
}

.brand__text small {
  margin-top: 4px;
  font-family: var(--font-jp);
  font-size: 8px;
  font-weight: 700;
  letter-spacing: 0.3em;
  color: var(--muted);
}

.main-nav {
  display: flex;
  align-items: center;
  gap: 6px;
}

.nav-link {
  padding: 6px 13px;
  border: 2px solid transparent;
  border-radius: 4px;
  color: var(--ink-2);
  font-size: 13px;
  font-weight: 800;
  transition: background-color var(--duration-sm) var(--ease-out), color var(--duration-sm) var(--ease-out), border-color var(--duration-sm) var(--ease-out);
}

@media (hover: hover) {
  .nav-link:hover {
    border-color: var(--ink);
    color: var(--ink);
  }
}

.nav-link.router-link-exact-active {
  background: var(--violet);
  border-color: var(--ink);
  color: #fff;
  box-shadow: 2px 2px 0 var(--ink);
}

.header-tools {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 10px;
}

.search {
  position: relative;
  display: flex;
  align-items: center;
}

.search__input {
  width: 196px;
  height: 34px;
  padding: 0 38px 0 13px;
  border: 2px solid var(--ink);
  border-radius: 4px;
  background: var(--surface);
  font-size: 12.5px;
  transition: box-shadow var(--duration-sm) var(--ease-out);
}

.search__input:focus {
  outline: none;
  box-shadow: 3px 3px 0 var(--violet);
}

.search__btn {
  position: absolute;
  right: 4px;
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  border: 0;
  border-radius: 3px;
  background: transparent;
  color: var(--ink);
}

@media (hover: hover) {
  .search__btn:hover {
    background: var(--violet);
    color: #fff;
  }
}

.auth-actions {
  display: flex;
  align-items: center;
  gap: 7px;
}

.account {
  position: relative;
}

.account__trigger {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 34px;
  padding: 0 10px 0 4px;
  border: 2px solid var(--ink);
  border-radius: 4px;
  background: var(--surface);
  box-shadow: 2px 2px 0 var(--ink);
}

.account__avatar {
  width: 24px;
  height: 24px;
  border-radius: 2px;
  object-fit: cover;
}

.account__avatar--text {
  display: grid;
  place-items: center;
  background: var(--violet);
  color: #fff;
  font-size: 12px;
  font-weight: 800;
}

.account__name {
  max-width: 88px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12.5px;
  font-weight: 800;
}

.account__menu {
  position: absolute;
  top: calc(100% + 8px);
  right: 0;
  width: 184px;
  padding: 6px;
  border: 2px solid var(--ink);
  border-radius: 6px;
  background: var(--paper-2);
  box-shadow: 5px 5px 0 var(--ink);
  transform-origin: top right;
}

.account__meta {
  display: flex;
  flex-direction: column;
  padding: 7px 9px 9px;
  border-bottom: 2px solid var(--ink);
  margin-bottom: 5px;
}

.account__meta strong {
  font-size: 12.5px;
  font-weight: 800;
}

.account__meta span {
  font-size: 11px;
  color: var(--muted);
}

.account__item {
  display: block;
  width: 100%;
  padding: 7px 9px;
  border: 0;
  border-radius: 3px;
  background: transparent;
  text-align: left;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ink-2);
}

@media (hover: hover) {
  .account__item:hover {
    background: rgba(106, 75, 255, 0.12);
    color: var(--violet-deep);
  }
}

.account__item.is-danger {
  color: #c02b30;
}

@media (hover: hover) {
  .account__item.is-danger:hover {
    background: rgba(229, 72, 77, 0.1);
  }
}

.menu-enter-active {
  transition: opacity 170ms var(--ease-out), transform 260ms var(--ease-out-strong);
}

.menu-leave-active {
  transition: opacity 120ms var(--ease-in), transform 140ms var(--ease-in);
}

.menu-enter-from,
.menu-leave-to {
  opacity: 0;
  transform: translateY(-6px) scale(0.96);
}

.mobile-nav-enter-active {
  transition: opacity 170ms var(--ease-out), transform 280ms var(--ease-out-strong);
}

.mobile-nav-leave-active {
  transition: opacity 120ms var(--ease-in), transform 150ms var(--ease-in);
}

.mobile-nav-enter-from,
.mobile-nav-leave-to {
  opacity: 0;
  transform: translateY(-6px) scale(0.96);
}

.main-nav-mobile {
  display: none;
  transform-origin: top right;
}

@media (min-width: 761px) {
  .menu-enter-active {
    transition: opacity 140ms var(--ease-out), transform 200ms var(--ease-out-strong);
  }

  .menu-leave-active {
    transition: opacity 100ms var(--ease-in), transform 120ms var(--ease-in);
  }
}

@media (prefers-reduced-motion: reduce) {
  .menu-enter-active,
  .menu-leave-active,
  .mobile-nav-enter-active,
  .mobile-nav-leave-active {
    transition: opacity 150ms ease !important;
  }

  .menu-enter-from,
  .menu-leave-to,
  .mobile-nav-enter-from,
  .mobile-nav-leave-to {
    opacity: 0;
    transform: none;
  }
}

.mobile-toggle {
  display: none;
  width: 34px;
  height: 34px;
  border: 2px solid var(--ink);
  border-radius: 4px;
  background: var(--surface);
  place-items: center;
}

.mobile-toggle__text {
  font-family: var(--font-display);
  font-size: 11px;
  font-weight: 900;
  line-height: 1;
  letter-spacing: 0.02em;
  color: var(--ink);
}

.mobile-home {
  display: none;
}

@media (max-width: 1080px) {
  .search__input {
    width: 150px;
  }

  .account__name {
    display: none;
  }
}

@media (max-width: 860px) {
  .main-nav {
    display: none;
  }

  .main-nav-mobile {
    position: absolute;
    top: calc(var(--header-h) + 8px);
    left: 16px;
    right: 16px;
    display: flex;
    flex-direction: column;
    align-items: stretch;
    padding: 8px;
    border: 2px solid var(--ink);
    border-radius: 6px;
    background: var(--paper-2);
    box-shadow: 5px 5px 0 var(--ink);
  }

  .mobile-nav__item {
    padding: 10px 13px;
  }

  .mobile-toggle {
    display: grid;
  }

  .mobile-home {
    display: inline-flex;
  }

  .search {
    display: none;
  }
}

@media (max-width: 520px) {
  .header-tools {
    gap: 6px;
  }

  .auth-actions {
    gap: 5px;
  }

  .auth-actions .btn--sm {
    padding: 0 10px;
  }

  .mobile-home.btn--sm {
    padding: 0 8px;
  }

  .brand__text small {
    display: none;
  }

  .header-inner {
    gap: 10px;
  }
}
</style>
