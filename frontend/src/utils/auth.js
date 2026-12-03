const TOKEN_KEY = 'hmdp_token'
const ORDER_REFS_KEY = 'hmdp_recent_order_ids'
const MAX_SAVED_ORDERS = 20

export function getToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function setToken(token) {
  if (token) {
    localStorage.setItem(TOKEN_KEY, token)
  }
}

export function clearToken() {
  localStorage.removeItem(TOKEN_KEY)
}

/**
 * 仅在本地记录本次抢购产生的订单号与关联券摘要，
 * 订单状态绝不本地缓存，始终以 GET /api/voucher-order/{id} 实时查询为准。
 */
export function getSavedOrderRefs() {
  try {
    const raw = localStorage.getItem(ORDER_REFS_KEY)
    const parsed = raw ? JSON.parse(raw) : []
    return Array.isArray(parsed) ? parsed : []
  } catch {
    return []
  }
}

export function saveOrderRef({ orderId, voucherTitle, payValue, actualValue, shopId, shopName }) {
  if (!orderId) return
  const idStr = String(orderId)
  const list = getSavedOrderRefs().filter((item) => String(item.orderId) !== idStr)
  list.unshift({
    orderId: idStr,
    voucherTitle: voucherTitle || '限时秒杀代金券',
    payValue: payValue ?? null,
    actualValue: actualValue ?? null,
    shopId: shopId ?? null,
    shopName: shopName || '',
    savedAt: Date.now()
  })
  localStorage.setItem(ORDER_REFS_KEY, JSON.stringify(list.slice(0, MAX_SAVED_ORDERS)))
}

export function removeOrderRef(orderId) {
  const idStr = String(orderId)
  const list = getSavedOrderRefs().filter((item) => String(item.orderId) !== idStr)
  localStorage.setItem(ORDER_REFS_KEY, JSON.stringify(list))
}
