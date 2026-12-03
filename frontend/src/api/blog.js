import request from '@/utils/request'

export function getHotBlogs(current = 1, config = {}) {
  return request.get('/blog/hot', {
    params: { current },
    ...config
  })
}

export function getMyBlogs(current = 1, config = {}) {
  return request.get('/blog/of/me', {
    params: { current },
    ...config
  })
}

export function likeBlog(id) {
  return request.put(`/blog/like/${id}`)
}

export function createBlog(data) {
  return request.post('/blog', data)
}
