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
    const status = err.response?.status
    const payload = err.response?.data
    let message = payload?.msg || payload?.message
    if (!message) {
      if (!err.response) message = '无法连接后端服务，请检查后端是否已启动'
      else if (status === 401) message = '登录已过期，请重新登录'
      else if (status === 403) message = '无权访问该资源'
      else if (status === 404) message = '请求的资源不存在'
      else if (status >= 500) message = '服务器处理失败，请查看后端日志'
      else message = '请求失败'
    }
    ElMessage.error(message)
    if (status === 401) {
      localStorage.clear()
      router.push('/login')
    }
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

export async function downloadAuthenticatedFile(url, fileName = '下载文件') {
  const response = await api.get(url, { responseType: 'blob' })
  const objectUrl = URL.createObjectURL(response.data)
  const link = document.createElement('a')
  link.href = objectUrl
  link.download = fileName
  document.body.appendChild(link)
  link.click()
  link.remove()
  setTimeout(() => URL.revokeObjectURL(objectUrl), 1000)
}

export async function downloadProtectedFile(path, fileName = '下载文件') {
  if (!path) return
  const response = await api.get('/file', {
    params: { path },
    responseType: 'blob'
  })
  const objectUrl = URL.createObjectURL(response.data)
  const link = document.createElement('a')
  link.href = objectUrl
  link.download = fileName
  document.body.appendChild(link)
  link.click()
  link.remove()
  setTimeout(() => URL.revokeObjectURL(objectUrl), 1000)
}

export default api
