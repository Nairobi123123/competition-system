import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'

const api = axios.create({ baseURL: '/api', timeout: 15000 })

api.interceptors.request.use(config => {
  const token = localStorage.getItem('token')
  if (token) config.headers.Authorization = 'Bearer ' + token
  return config
})

api.interceptors.response.use(
  res => {
    if (res.config.responseType === 'blob') return res
    const d = res.data
    if (d.code !== 200) {
      ElMessage.error(d.msg || '请求失败')
      if (d.code === 401) {
        localStorage.clear()
        router.push('/login')
      }
      return Promise.reject(d)
    }
    return d
  },
  err => {
    ElMessage.error('网络错误')
    return Promise.reject(err)
  }
)

export async function openProtectedFile(path) {
  if (!path) return
  const tab = window.open('', '_blank')
  try {
    const response = await api.get('/file', {
      params: { path },
      responseType: 'blob'
    })
    const url = URL.createObjectURL(response.data)
    if (tab) tab.location.href = url
    setTimeout(() => URL.revokeObjectURL(url), 60000)
  } catch (e) {
    if (tab) tab.close()
  }
}

export default api
