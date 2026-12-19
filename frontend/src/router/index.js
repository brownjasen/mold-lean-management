import { createRouter, createWebHistory } from 'vue-router'
import Dashboard from '../views/Dashboard.vue'
import { TOKEN_KEY } from '../api'

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/Login.vue'),
    meta: { public: true }
  },
  {
    path: '/',
    name: 'dashboard',
    component: Dashboard,
    meta: { requiresAuth: true }
  },
  {
    path: '/mold/:id',
    name: 'moldDetail',
    component: () => import('../views/MoldDetail.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/schedule',
    name: 'scheduleGantt',
    component: () => import('../views/ScheduleGantt.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/scan/:moldId?',
    name: 'shopFloorReport',
    component: () => import('../views/ShopFloorReport.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/material',
    name: 'materialManagement',
    component: () => import('../views/MaterialManagement.vue'),
    meta: { requiresAuth: true }
  }
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes
})

router.beforeEach((to) => {
  const hasToken = Boolean(localStorage.getItem(TOKEN_KEY))
  if (to.meta.requiresAuth && !hasToken) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.name === 'login' && hasToken) {
    return { name: 'dashboard' }
  }
  return true
})

export default router