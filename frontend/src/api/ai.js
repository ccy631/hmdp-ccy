import request from '@/utils/request'

export function chatWithAssistant(sessionId, message) {
  return request.get('/ai/chat', {
    params: { sessionId, message },
    timeout: 30000
  })
}
