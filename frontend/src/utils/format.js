export function formatFenToYuan(fen) {
  if (fen === null || fen === undefined || fen === '') return '0.00'
  const num = Number(fen)
  if (Number.isNaN(num)) return '0.00'
  return (num / 100).toFixed(2).replace(/\.00$/, '')
}

export function formatFenToYuanFixed(fen) {
  if (fen === null || fen === undefined || fen === '') return '0.00'
  const num = Number(fen)
  if (Number.isNaN(num)) return '0.00'
  return (num / 100).toFixed(2)
}

export function calcDiscount(payValue, actualValue) {
  const pay = Number(payValue)
  const actual = Number(actualValue)
  if (!actual || Number.isNaN(pay) || Number.isNaN(actual)) return ''
  return ((pay * 10) / actual).toFixed(1).replace(/\.0$/, '')
}

export function formatScore(score) {
  const num = Number(score)
  if (!num || Number.isNaN(num)) return '4.5'
  return (num / 10).toFixed(1)
}

export function formatDateTime(str) {
  if (!str) return '-'
  const normalized = String(str).replace('T', ' ')
  return normalized.length > 19 ? normalized.slice(0, 19) : normalized
}

export function splitImages(str) {
  if (!str) return []
  return String(str)
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean)
    .map(resolveImageUrl)
}

export function resolveImageUrl(url) {
  if (!url) return ''
  const trimmed = String(url).trim()
  if (/^https?:\/\//i.test(trimmed)) return trimmed
  if (trimmed.startsWith('/types/')) return `/imgs${trimmed}`
  if (trimmed.startsWith('/imgs/')) return trimmed
  if (trimmed.startsWith('imgs/')) return `/${trimmed}`
  return trimmed
}

export function parseLocalDateTime(str) {
  if (!str) return null
  if (str instanceof Date) return str
  const cleaned = String(str).trim().replace(' ', 'T')
  const match = cleaned.match(
    /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})/
  )
  if (match) {
    const [, y, m, d, hh, mm, ss] = match
    return new Date(Number(y), Number(m) - 1, Number(d), Number(hh), Number(mm), Number(ss))
  }
  const parsed = new Date(str)
  return Number.isNaN(parsed.getTime()) ? null : parsed
}

export function calcRemainingSeconds(createTimeStr, timeoutMinutes = 15) {
  const createdAt = parseLocalDateTime(createTimeStr)
  if (!createdAt) return 0
  const deadline = createdAt.getTime() + timeoutMinutes * 60 * 1000
  return Math.max(0, Math.floor((deadline - Date.now()) / 1000))
}

export function formatCountdown(totalSeconds) {
  const sec = Math.max(0, Math.floor(totalSeconds || 0))
  const m = String(Math.floor(sec / 60)).padStart(2, '0')
  const s = String(sec % 60).padStart(2, '0')
  return `${m}:${s}`
}

export function formatVoucherWindow(beginTime, endTime) {
  const b = parseLocalDateTime(beginTime)
  const e = parseLocalDateTime(endTime)
  if (!b || !e) return ''
  const pad = (n) => String(n).padStart(2, '0')
  return `${b.getMonth() + 1}月${b.getDate()}日 ${pad(b.getHours())}:${pad(b.getMinutes())} ~ ${e.getMonth() + 1}月${e.getDate()}日 ${pad(e.getHours())}:${pad(e.getMinutes())}`
}
