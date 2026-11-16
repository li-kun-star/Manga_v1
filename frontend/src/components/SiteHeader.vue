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
}

watch(
  () => route.fullPath,
  () => {
    menuOpen.value = false
    mobileOpen.value = false
  }
)

onMounted(() => document.addEventListener('click', handleOutside))
onBeforeUnmount(() => document.removeEventListener('click', handleOutside))
</script>

<template>
  <header class="site-header">
    <div class="container header-inner">
      <RouterLink to="/" class="brand" aria-label="漫域首页">
        <span class="brand__mark" aria-hidden="true">
          <svg viewBox="0 0 48 48" role="presentation">
            <rect width="48" height="48" rx="11" fill="url(#catGrad)" />
            <path
              d="M13 21.5 12 10l10.5 5.6h3L36 10l-1 11.5v7.2c0 5.4-4.4 9.3-10 9.3h-2c-5.6 0-10-3.9-10-9.3z"
              fill="#fff"
            />
            <circle cx="19.5" cy="26" r="2.1" fill="#17131f" />
            <circle cx="28.5" cy="26" r="2.1" fill="#17131f" />
            <path d="M22.5 31.4c1 .9 2 .9 3 0" stroke="#17131f" stroke-width="2" stroke-linecap="round" fill="none" />
            <defs>
              <linearGradient id="catGrad" x1="0" y1="0" x2="48" y2="48" gradientUnits="userSpaceOnUse">
                <stop stop-color="#8B5BFF" />
                <stop offset="1" stop-color="#FF6FAE" />
              </linearGradient>
            </defs>
          </svg>
        </span>
        <span class="brand__text">
          <strong>漫域</strong>
          <small>マンガ</small>
        </span>
      </RouterLink>

      <nav class="main-nav" :class="{ 'is-open': mobileOpen }">
        <RouterLink to="/" class="nav-link">首页</RouterLink>
        <RouterLink to="/comics" class="nav-link">漫画库</RouterLink>
        <RouterLink to="/images" class="nav-link">图片库</RouterLink>
        <RouterLink to="/freehand" class="nav-link">手绘图</RouterLink>
        <RouterLink v-if="auth.isAdmin" to="/admin" class="nav-link">管理台</RouterLink>
      </nav>

      <div class="header-tools">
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
          <button class="account__trigger" type="button" :aria-expanded="menuOpen" @click.stop="menuOpen = !menuOpen">
            <img v-if="auth.user.avatar" :src="auth.user.avatar" alt="" class="account__avatar" />
            <span v-else class="account__avatar account__avatar--text">{{ (auth.user.nickname || auth.user.username).slice(0, 1) }}</span>
            <span class="account__name">{{ auth.user.nickname || auth.user.username }}</span>
          </button>
          <Transition name="menu">
            <div v-if="menuOpen" class="account__menu">
              <div class="account__meta">
                <strong>{{ auth.user.nickname || auth.user.username }}</strong>
                <span>@{{ auth.user.username }}</span>
              </div>
              <RouterLink to="/me" class="account__item">个人中心</RouterLink>
              <RouterLink v-if="auth.isAdmin" to="/admin" class="account__item">管理台</RouterLink>
              <button type="button" class="account__item is-danger" @click="handleLogout">退出登录</button>
            </div>
          </Transition>
        </div>

        <div v-else class="auth-actions">
          <RouterLink to="/login" class="btn btn--ghost btn--sm">登录</RouterLink>
          <RouterLink to="/register" class="btn btn--primary btn--sm">注册</RouterLink>
        </div>

        <button class="mobile-toggle" type="button" :aria-expanded="mobileOpen" aria-label="打开导航" @click="mobileOpen = !mobileOpen">
          <span></span><span></span>
        </button>
      </div>
    </div>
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
  overflow: hidden;
}

.brand__mark svg {
  width: 100%;
  height: 100%;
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
  transition: background 0.14s, color 0.14s, border-color 0.14s;
}

.nav-link:hover {
  border-color: var(--ink);
  color: var(--ink);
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
  transition: width 0.22s var(--ease), box-shadow 0.14s;
}

.search__input:focus {
  width: 236px;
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

.search__btn:hover {
  background: var(--violet);
  color: #fff;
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

.account__item:hover {
  background: rgba(106, 75, 255, 0.12);
  color: var(--violet-deep);
}

.account__item.is-danger {
  color: #c02b30;
}

.account__item.is-danger:hover {
  background: rgba(229, 72, 77, 0.1);
}

.menu-enter-active,
.menu-leave-active {
  transition: opacity 0.14s ease, transform 0.14s var(--ease);
}

.menu-enter-from,
.menu-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}

.mobile-toggle {
  display: none;
  width: 34px;
  height: 34px;
  border: 2px solid var(--ink);
  border-radius: 4px;
  background: var(--surface);
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
}

.mobile-toggle span {
  width: 14px;
  height: 2px;
  background: var(--ink);
}

@media (max-width: 1080px) {
  .search__input {
    width: 150px;
  }

  .search__input:focus {
    width: 180px;
  }

  .account__name {
    display: none;
  }
}

@media (max-width: 860px) {
  .main-nav {
    position: absolute;
    top: calc(var(--header-h) + 8px);
    left: 16px;
    right: 16px;
    display: none;
    flex-direction: column;
    align-items: stretch;
    padding: 8px;
    border: 2px solid var(--ink);
    border-radius: 6px;
    background: var(--paper-2);
    box-shadow: 5px 5px 0 var(--ink);
  }

  .main-nav.is-open {
    display: flex;
  }

  .nav-link {
    padding: 10px 13px;
  }

  .mobile-toggle {
    display: flex;
  }

  .search {
    display: none;
  }
}

@media (max-width: 520px) {
  .auth-actions .btn--ghost {
    display: none;
  }

  .brand__text small {
    display: none;
  }

  .header-inner {
    gap: 10px;
  }
}
</style>
