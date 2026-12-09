import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import { toast } from '../composables/useToast'
import { installRouterViewTransitions } from '../utils/viewTransition'

const routes = [
  {
    path: '/',
    name: 'landing',
    component: () => import('../views/LandingView.vue'),
    meta: { immersive: true, title: '漫域 · 二次元聚集地' }
  },
  {
    path: '/home',
    name: 'home',
    component: () => import('../views/HomeView.vue'),
    meta: { title: '首页 · 漫域' }
  },
  {
    path: '/comics',
    name: 'library',
    component: () => import('../views/LibraryView.vue'),
    meta: { title: '漫画库 · 漫域' }
  },
  {
    path: '/images',
    name: 'images',
    component: () => import('../views/MediaLibraryView.vue'),
    props: { type: 'image' },
    meta: { title: '图片库 · 漫域' }
  },
  {
    path: '/freehand',
    name: 'freehand',
    component: () => import('../views/MediaLibraryView.vue'),
    props: { type: 'freehand' },
    meta: { title: '手绘图 · 漫域' }
  },
  {
    path: '/activity',
    name: 'activity',
    component: () => import('../views/ActivityView.vue'),
    meta: { title: '手绘活动 · 漫域' }
  },
  {
    path: '/activity/:id',
    name: 'activity-detail',
    component: () => import('../views/ActivityView.vue'),
    meta: { title: '手绘活动 · 漫域' }
  },
  {
    path: '/comic/:id',
    name: 'comic-detail',
    component: () => import('../views/ComicDetailView.vue'),
    props: true,
    meta: { requiresAuth: true, title: '漫画详情 · 漫域' }
  },
  {
    path: '/read/:comicId/:epNo',
    name: 'reader',
    component: () => import('../views/ReaderView.vue'),
    props: true,
    meta: { requiresAuth: true, immersive: true, title: '阅读 · 漫域' }
  },
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/LoginView.vue'),
    meta: { title: '登录 · 漫域' }
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('../views/RegisterView.vue'),
    meta: { title: '注册 · 漫域' }
  },
  {
    path: '/me',
    name: 'profile',
    component: () => import('../views/ProfileView.vue'),
    meta: { requiresAuth: true, title: '个人中心 · 漫域' }
  },
  {
    path: '/admin',
    name: 'admin',
    component: () => import('../views/AdminView.vue'),
    meta: { requiresAuth: true, title: '管理台 · 漫域' }
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('../views/NotFoundView.vue'),
    meta: { title: '页面不存在 · 漫域' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) return savedPosition
    return { top: 0 }
  }
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  try {
    await auth.ensure()
  } catch (error) {
    toast(error.message || '登录状态获取失败，请稍后重试', 'error')
    if (to.meta.requiresAuth) return { name: 'home' }
  }

  if (to.meta.requiresAuth && !auth.isLoggedIn) {
    toast('请先登录', 'error')
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title || '漫域'
})

installRouterViewTransitions(router)

export default router
