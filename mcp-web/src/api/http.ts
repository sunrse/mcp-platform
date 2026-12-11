import axios, { type AxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'

export const TOKEN_KEY = 'mcp_web_token'
export const USER_KEY = 'mcp_web_user'

const client = axios.create({
  baseURL: '/api',
  timeout: 30000
})

client.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

function handleUnauthorized() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
  if (!location.pathname.startsWith('/login')) {
    location.href = '/login'
  }
}

client.interceptors.response.use(
  (response) => {
    if (response.config.responseType === 'blob') {
      return response
    }
    const body = response.data
    if (body && typeof body.code === 'number') {
      if (body.code === 200) {
        return body.data
      }
      if (body.code === 401) {
        handleUnauthorized()
      }
      if (!(response.config as any).silent) {
        ElMessage.error(body.message || '请求失败')
      }
      return Promise.reject(new Error(body.message || '请求失败'))
    }
    return body
  },
  (error) => {
    const status = error?.response?.status
    const body = error?.response?.data
    if (status === 401) {
      handleUnauthorized()
    }
    if (!(error?.config as any)?.silent) {
      ElMessage.error(body?.message || error?.message || '网络异常，请稍后重试')
    }
    return Promise.reject(error)
  }
)

export type HttpConfig = AxiosRequestConfig & { silent?: boolean }

export function get<T>(url: string, params?: any, config?: HttpConfig): Promise<T> {
  return client.get(url, { params, ...config }) as unknown as Promise<T>
}

export function post<T>(url: string, data?: any, config?: HttpConfig): Promise<T> {
  return client.post(url, data, config) as unknown as Promise<T>
}

export function put<T>(url: string, data?: any, config?: HttpConfig): Promise<T> {
  return client.put(url, data, config) as unknown as Promise<T>
}

export function del<T>(url: string): Promise<T> {
  return client.delete(url) as unknown as Promise<T>
}

/** 上传单个文件（multipart，字段名 file）；不要手动设置 Content-Type，交给浏览器补 boundary */
export function upload<T>(url: string, file: File): Promise<T> {
  const form = new FormData()
  form.append('file', file)
  return client.post(url, form, { timeout: 60000 }) as unknown as Promise<T>
}

/** 下载二进制文件（CSV 等），自动触发浏览器保存；业务失败时后端可能返回 JSON，需要识别并提示 */
export async function downloadBlob(url: string, params: any, filename: string): Promise<void> {
  const response: any = await client.get(url, { params, responseType: 'blob', timeout: 120000 })
  const contentType = String(response.headers?.['content-type'] || '')
  if (contentType.includes('application/json')) {
    let message = '导出失败'
    try {
      const parsed = JSON.parse(await response.data.text())
      message = parsed?.message || message
    } catch {
      // 保留默认提示
    }
    ElMessage.error(message)
    throw new Error(message)
  }
  const blob = new Blob([response.data], { type: contentType || 'text/csv;charset=utf-8' })
  const link = document.createElement('a')
  const objectUrl = URL.createObjectURL(blob)
  link.href = objectUrl
  link.download = filename
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(objectUrl)
}
