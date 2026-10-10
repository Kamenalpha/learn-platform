import request, { expireSession } from '../utils/request'
import { useUserStore } from '../store/user'

export const chatApi = {
  // 问答
  ask: (data) => request.post('/chat/ask', data),
  // 流式问答(SSE):onEvent(type, data) 回调 refs/delta/done/error 事件;
  // 返回失败类型，只有明确不支持流接口时允许同步回退；断流不能推断后端是否已落库。
  askStream: (data, onEvent, signal) => {
    const state = { completed: false, fallbackAllowed: false, error: null }
    const fire = (type, payload) => {
      try {
        onEvent && onEvent(type, payload)
      } catch (e) {
        // 回调异常不中断流
      }
    }
    const handleLine = (line) => {
      const t = line.trim()
      if (!t.startsWith('data:')) return
      const payload = t.slice(5).trim()
      if (!payload) return
      try {
        const evt = JSON.parse(payload)
        if (state.completed || state.error) return
        if (evt.type === 'done') {
          const done = typeof evt.data === 'string' ? JSON.parse(evt.data) : evt.data
          if (!done || !Number.isFinite(done.recordId)) return
          state.completed = true
        }
        if (evt.type === 'error' && !state.completed) state.error = { message: String(evt.data || '回答生成失败') }
        fire(evt.type, evt.data)
      } catch (e) {
        // 无法解析的帧忽略
      }
    }
    return (async () => {
      try {
        const resp = await fetch('/api/chat/ask/stream', {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            Authorization: 'Bearer ' + useUserStore().token
          },
          body: JSON.stringify(data), signal
        })
        if (!resp.ok) {
          if (resp.status === 401) expireSession()
          state.fallbackAllowed = [404, 405, 501].includes(resp.status)
          throw Object.assign(new Error('请求失败（HTTP ' + resp.status + '）'), { code: resp.status })
        }
        if (!resp.headers.get('content-type')?.includes('text/event-stream')) {
          const res = await resp.json()
          if (res.code === 401) expireSession()
          throw Object.assign(new Error(res.message || '未收到有效回答流'), { code: res.code })
        }
        if (!resp.body) throw new Error('未收到有效回答流')
        const reader = resp.body.getReader()
        const decoder = new TextDecoder('utf-8')
        let buf = ''
        try {
          for (;;) {
            const { done, value } = await reader.read()
            if (done) break
            buf += decoder.decode(value, { stream: true })
            const lines = buf.split('\n')
            buf = lines.pop() // 末尾半行留到下一轮
            lines.forEach(handleLine)
          }
          buf += decoder.decode()
          if (buf) handleLine(buf)
        } finally { reader.releaseLock() }
        if (!state.completed && !state.error) throw new Error('回答流已中断，请重试')
      } catch (e) {
        if (!state.completed) {
          state.error = { message: e.message || '网络异常', code: e.code, aborted: e.name === 'AbortError' }
          fire('error', state.error)
        }
      }
      return state
    })()
  },
  sessions: () => request.get('/chat/sessions'),
  records: () => request.get('/chat/records'),
  history: (sessionId) => request.get('/chat/history', { params: { sessionId } }),
  favorites: () => request.get('/chat/favorites'),
  toggleFavorite: (recordId) => request.post(`/chat/${recordId}/favorite`),
}
