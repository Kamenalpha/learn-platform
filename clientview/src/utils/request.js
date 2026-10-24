import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'
import { useUserStore } from '../store/user'

export const expireSession = () => {
  useUserStore().logout()
  const route = router.currentRoute.value
  if (route.path !== '/login') router.replace({ path: '/login', query: { returnTo: route.fullPath } })
}

const request = axios.create({
  baseURL: '/api',
  timeout: 120000 // 问答/生成类接口耗时较长
})

request.interceptors.request.use((config) => {
  const token = useUserStore().token
  if (token) {
    config.headers.Authorization = 'Bearer ' + token
  }
  return config
})

request.interceptors.response.use(
  (response) => {
    // 文件流直接返回
    if (response.config.responseType === 'blob') {
      return response
    }
    const res = response.data
    if (res.code !== 0) {
      if (res.code === 401) {
        expireSession()
      }
      ElMessage.error(res.message || '请求失败')
      return Promise.reject(Object.assign(new Error(res.message || '请求失败'), { code: res.code }))
    }
    return res.data
  },
  (error) => {
    if (error.response?.status === 401) expireSession()
    ElMessage.error(error.message || '网络异常')
    return Promise.reject(error)
  }
)

export default request
