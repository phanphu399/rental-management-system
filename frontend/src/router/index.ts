import { createRouter, createWebHistory } from 'vue-router'
import HealthView from '@/features/health/HealthView.vue'
import LoginView from '@/features/auth/LoginView.vue'
import MeView from '@/features/auth/MeView.vue'
import { useAuthStore } from '@/features/auth/authStore'
import type { Role } from '@/features/auth/types'

declare module 'vue-router' {
  interface RouteMeta {
    requiresAuth?: boolean
    roles?: Role[]
  }
}

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', name: 'health', component: HealthView },
    { path: '/login', name: 'login', component: LoginView },
    { path: '/me', name: 'me', component: MeView, meta: { requiresAuth: true } }
  ]
})

router.beforeEach((to) => {
  const auth = useAuthStore()

  if (to.meta.requiresAuth && !auth.isAuthenticated) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  if (to.meta.roles && auth.user && !to.meta.roles.includes(auth.user.role)) {
    return { name: 'me' }
  }

  if (to.name === 'login' && auth.isAuthenticated) {
    return { name: 'me' }
  }

  return true
})

export default router
