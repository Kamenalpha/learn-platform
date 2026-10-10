import { defineStore } from 'pinia'

// 路由与 store 共用缓存入口，损坏/不完整的登录缓存按未登录处理。
export function readStoredAuth() {
  try {
    const token = localStorage.getItem('token') || ''
    const userInfo = JSON.parse(localStorage.getItem('userInfo') || 'null')
    if (!token && !userInfo) return { token: '', userInfo: null }
    if (token && userInfo && typeof userInfo === 'object' && !Array.isArray(userInfo)
      && Number.isInteger(userInfo.userId) && userInfo.userId > 0
      && [0, 1].includes(userInfo.role)) return { token, userInfo }
  } catch { /* 无效 JSON 或浏览器禁止访问存储 */ }
  try { localStorage.removeItem('token'); localStorage.removeItem('userInfo') } catch { /* 存储不可用 */ }
  return { token: '', userInfo: null }
}

export const useUserStore = defineStore('user', {
  state: readStoredAuth,
  getters: {
    isLoggedIn: (state) => !!state.token,
    isAdmin: (state) => state.userInfo?.role === 1
  },
  actions: {
    setLogin(token, userInfo) {
      this.token = token
      this.userInfo = userInfo
      try {
        localStorage.setItem('token', token)
        localStorage.setItem('userInfo', JSON.stringify(userInfo))
      } catch { /* 会话仍可在当前页面使用 */ }
    },
    logout() {
      this.token = ''
      this.userInfo = null
      try { localStorage.removeItem('token'); localStorage.removeItem('userInfo') } catch { /* 存储不可用 */ }
    }
  }
})
