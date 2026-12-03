import { createRouter, createWebHistory } from 'vue-router'
import { getToken } from '@/utils/auth'

const routes = [
  {
    path: '/',
    name: 'Home',
    component: () => import('@/views/HomeView.vue'),
    meta: { showTabBar: true }
  },
  {
    path: '/shops',
    name: 'ShopList',
    component: () => import('@/views/ShopListView.vue'),
    meta: { showTabBar: true }
  },
  {
    path: '/shop/:id',
    name: 'ShopDetail',
    component: () => import('@/views/ShopDetailView.vue'),
    meta: { showTabBar: false }
  },
  {
    path: '/orders',
    name: 'OrderCenter',
    component: () => import('@/views/OrderCenterView.vue'),
    meta: { showTabBar: true }
  },
  {
    path: '/blog/publish',
    name: 'BlogPublish',
    component: () => import('@/views/BlogPublishView.vue'),
    meta: { showTabBar: false, requiresAuth: true }
  },
  {
    path: '/ai',
    name: 'AiAssistant',
    component: () => import('@/views/AiAssistantView.vue'),
    meta: { showTabBar: true }
  },
  {
    path: '/profile',
    name: 'Profile',
    component: () => import('@/views/ProfileView.vue'),
    meta: { showTabBar: true }
  },
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/LoginView.vue'),
    meta: { showTabBar: false }
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior() {
    return { top: 0 }
  }
})

router.beforeEach((to) => {
  if (to.meta.requiresAuth && !getToken()) {
    return {
      path: '/login',
      query: { redirect: to.fullPath }
    }
  }
  return true
})

export default router
