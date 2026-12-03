import request from '@/utils/request'

export function seckillVoucher(voucherId) {
  return request.post(`/voucher-order/seckill/${voucherId}`)
}

export function queryOrderById(orderId, config = {}) {
  return request.get(`/voucher-order/${orderId}`, config)
}

export function payVoucherOrder(orderId) {
  return request.post(`/voucher-order/pay/${orderId}`)
}
