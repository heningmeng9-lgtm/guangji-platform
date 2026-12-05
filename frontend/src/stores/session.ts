import { defineStore } from 'pinia'

type User = { id: number; nickname: string; role: 'USER' | 'ADMIN' }
export const useSessionStore = defineStore('session', {
  state: () => ({ token: sessionStorage.getItem('guangji_token') || '', user: null as User | null }),
  getters: { isAuthenticated: state => Boolean(state.token) },
  actions: {
    setSession(token: string, user: User) { this.token = token; this.user = user; sessionStorage.setItem('guangji_token', token) },
    clear() { this.token = ''; this.user = null; sessionStorage.removeItem('guangji_token') }
  }
})
