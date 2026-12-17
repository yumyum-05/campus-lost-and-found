import { defineStore } from 'pinia'
import { loginApi, getMeApi } from '@/api/auth'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('campus_token') || '',
    user: JSON.parse(localStorage.getItem('campus_user') || 'null')
  }),
  getters: {
    isLoggedIn: (s) => !!s.token,
    isAdmin: (s) => s.user?.role === 'ADMIN'
  },
  actions: {
    async login(form) {
      const res = await loginApi(form)
      this.token = res.token
      this.user = res.user
      localStorage.setItem('campus_token', res.token)
      localStorage.setItem('campus_user', JSON.stringify(res.user))
    },
    async refreshMe() {
      if (!this.token) return
      this.user = await getMeApi()
      localStorage.setItem('campus_user', JSON.stringify(this.user))
    },
    logout() {
      this.token = ''
      this.user = null
      localStorage.removeItem('campus_token')
      localStorage.removeItem('campus_user')
    }
  }
})
