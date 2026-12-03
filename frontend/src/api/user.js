import request from '@/utils/request'

export function sendCode(phone) {
  return request.post('/user/code', null, { params: { phone } })
}

export function loginByCode(data) {
  return request.post('/user/login', data)
}

export function getCurrentUser(config = {}) {
  return request.get('/user/me', config)
}

export function getUserInfo(id, config = {}) {
  return request.get(`/user/info/${id}`, config)
}
