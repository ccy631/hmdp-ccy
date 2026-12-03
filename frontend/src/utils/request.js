import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'
import { clearToken, getToken } from '@/utils/auth'

/**
 * 字符级无损 JSON 解析：
 * 后端未全局开启 Long -> String 时，64 位 Snowflake/RedisIdWorker ID（>=16 位整数）
 * 直接 JSON.parse 会丢失末位精度；此处在解析前将 16 位及以上的裸数字字面量转为 JSON 字符串。
 */
function parseJsonLossless(raw) {
  if (typeof raw !== 'string') return raw
  const trimmed = raw.trim()
  if (!trimmed) return raw

  let out = ''
  let i = 0
  const len = raw.length
  let inString = false

  while (i < len) {
    const ch = raw[i]

    if (inString) {
      out += ch
      if (ch === '\\' && i + 1 < len) {
        out += raw[i + 1]
        i += 2
        continue
      }
      if (ch === '"') {
        inString = false
      }
      i += 1
      continue
    }

    if (ch === '"') {
      inString = true
      out += ch
      i += 1
      continue
    }

    if (ch === '-' || (ch >= '0' && ch <= '9')) {
      let j = i
      if (raw[j] === '-') j += 1
      const digitStart = j
      while (j < len && raw[j] >= '0' && raw[j] <= '9') {
        j += 1
      }
      const isPureInt =
        j > digitStart &&
        raw[j] !== '.' &&
        raw[j] !== 'e' &&
        raw[j] !== 'E'

      const digitCount = j - digitStart
      if (isPureInt && digitCount >= 16) {
        out += `"${raw.slice(i, j)}"`
      } else {
        out += raw.slice(i, j)
      }
      i = j
      continue
    }

    out += ch
    i += 1
  }

  try {
    return JSON.parse(out)
  } catch {
    return raw
  }
}

let lastNetworkToastAt = 0
let lastAuthToastAt = 0

function showNetworkToast() {
  const now = Date.now()
  if (now - lastNetworkToastAt > 4000) {
    lastNetworkToastAt = now
    ElMessage.warning('无法连接后端服务 (127.0.0.1:8081)，请确认后端已启动')
  }
}

function showAuthToast() {
  const now = Date.now()
  if (now - lastAuthToastAt > 2500) {
    lastAuthToastAt = now
    ElMessage.warning('请先登录账号')
  }
}

function handleResultPayload(payload, config) {
  if (payload && typeof payload === 'object' && typeof payload.success === 'boolean') {
    if (!payload.success) {
      const msg = payload.errorMsg || '请求失败'
      if (!config?.silentError) {
        ElMessage.error(msg)
      }
      const err = new Error(msg)
      err.isBusinessError = true
      err.payload = payload
      return Promise.reject(err)
    }
    return payload
  }
  return payload
}

const request = axios.create({
  baseURL: '/api',
  timeout: 10000,
  transformResponse: [parseJsonLossless]
})

request.interceptors.request.use(
  (config) => {
    const token = getToken()
    if (token) {
      config.headers['authorization'] = token
    }
    return config
  },
  (error) => Promise.reject(error)
)

request.interceptors.response.use(
  (response) => handleResultPayload(response.data, response.config),
  (error) => {
    const status = error.response?.status
    const data = error.response?.data

    // 兼容后端 RefreshTokenInterceptor 对未登录白名单请求也写了 401 状态码但仍返回合法 Result JSON 的情况
    if (status === 401) {
      if (data && typeof data === 'object' && typeof data.success === 'boolean') {
        return handleResultPayload(data, error.config)
      }
      clearToken()
      showAuthToast()
      const currentFullPath = router.currentRoute.value.fullPath
      if (router.currentRoute.value.path !== '/login') {
        router.push({
          path: '/login',
          query: { redirect: currentFullPath }
        })
      }
      const authErr = new Error('未登录或登录已过期')
      authErr.isAuthError = true
      return Promise.reject(authErr)
    }

    if (!error.response || status === 502 || status === 503 || status === 504) {
      if (!error.config?.silentNetworkError) {
        showNetworkToast()
      }
      const netErr = new Error('后端服务暂不可用')
      netErr.isNetworkError = true
      return Promise.reject(netErr)
    }

    if (!error.config?.silentError) {
      ElMessage.error('服务器异常，请稍后重试')
    }
    return Promise.reject(error)
  }
)

export default request
