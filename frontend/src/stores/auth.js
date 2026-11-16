import { defineStore } from 'pinia'
import { fetchMe, login as loginApi, logout as logoutApi } from '../api/user.js'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    user: null,
    ready: false
  }),
  getters: {
    isLoggedIn: (state) => Boolean(state.user),
    isAdmin: (state) => state.user?.role === 2
  },
  actions: {
    async ensure() {
      if (this.ready) return this.user
      try {
        this.user = await fetchMe()
      } catch (error) {
        this.user = null
        if (error.code !== 401) throw error
      } finally {
        this.ready = true
      }
      return this.user
    },
    async login(payload) {
      this.user = await loginApi(payload)
      this.ready = true
      return this.user
    },
    async refresh() {
      try {
        this.user = await fetchMe()
      } catch {
        this.user = null
      }
      return this.user
    },
    async logout() {
      try {
        await logoutApi()
      } finally {
        this.user = null
      }
    },
    clear() {
      this.user = null
      this.ready = true
    },
    patchUser(partial) {
      if (this.user) this.user = { ...this.user, ...partial }
    }
  }
})
