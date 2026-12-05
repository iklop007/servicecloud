import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'

const request = axios.create({ baseURL: '/', timeout: 30000 })

request.interceptors.request.use(config => {
  const token = localStorage.getItem('sc_token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  // 平台管理员租户视角切换
  const tenantId = localStorage.getItem('sc_tenant')
  if (tenantId) config.headers['X-Tenant-Id'] = tenantId
  return config
})

request.interceptors.response.use(
  resp => {
    const r = resp.data
    if (r && typeof r.code !== 'undefined' && r.code !== 0) {
      ElMessage.error(r.msg || '请求失败')
      return Promise.reject(new Error(r.msg))
    }
    return r
  },
  err => {
    const status = err.response?.status
    const msg = err.response?.data?.msg
    if (status === 401) {
      localStorage.removeItem('sc_token')
      router.push('/login')
      ElMessage.error(msg || '登录已过期，请重新登录')
    } else {
      ElMessage.error(msg || err.message || '网络异常')
    }
    return Promise.reject(err)
  }
)

export default request
