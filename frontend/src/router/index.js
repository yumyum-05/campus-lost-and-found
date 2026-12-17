import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'

const routes = [
  { path: '/', name: 'plaza', component: () => import('@/views/plaza/PlazaView.vue') },
  { path: '/map', name: 'map', component: () => import('@/views/map/CampusMapView.vue') },
  { path: '/match', name: 'match', component: () => import('@/views/match/MatchView.vue'), meta: { auth: true } },
  { path: '/profile', name: 'profile', component: () => import('@/views/profile/ProfileView.vue'), meta: { auth: true } },
  { path: '/admin', name: 'admin', component: () => import('@/views/admin/AdminView.vue'), meta: { auth: true, admin: true } },
  { path: '/login', name: 'login', component: () => import('@/views/auth/LoginView.vue') }
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes
})

router.beforeEach((to) => {
  const store = useUserStore()
  if (to.meta.auth && !store.isLoggedIn) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.meta.admin && !store.isAdmin) {
    return { name: 'plaza' }
  }
})

export default router
