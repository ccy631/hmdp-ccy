import request from '@/utils/request'

export function getShopTypes(config = {}) {
  return request.get('/shop-type/list', config)
}

export function getShopsByType(typeId, current = 1, config = {}) {
  return request.get('/shop/of/type', {
    params: { typeId, current },
    ...config
  })
}

export function getShopsByName(name = '', current = 1, config = {}) {
  return request.get('/shop/of/name', {
    params: { name, current },
    ...config
  })
}

export function getShopById(id, config = {}) {
  return request.get(`/shop/${id}`, config)
}

export function getVouchersOfShop(shopId, config = {}) {
  return request.get(`/voucher/list/${shopId}`, config)
}
