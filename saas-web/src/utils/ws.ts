// 实时推送: 与 Go 网关的 WebSocket 通道约定一致(tenant:{tid} 广播 / 个人定向)
import { ElNotification } from 'element-plus'

let ws: WebSocket | null = null
let retryTimer: number | null = null

export function connectWS(onEvent?: (type: string, data: any) => void) {
  const token = localStorage.getItem('sc_token')
  if (!token) return
  const proto = location.protocol === 'https:' ? 'wss' : 'ws'
  ws = new WebSocket(`${proto}://${location.host}/ws?token=${token}`)
  ws.onmessage = e => {
    try {
      const msg = JSON.parse(e.data)
      const data = JSON.parse(msg.data || '{}')
      ElNotification({
        title: '实时提醒',
        message: data.message || msg.type,
        type: 'info',
        duration: 5000
      })
      if (onEvent) onEvent(msg.type, data)
    } catch {
      /* 忽略无法解析的消息 */
    }
  }
  ws.onclose = () => {
    // 断线重连(网关重启时前端自动恢复订阅)
    if (retryTimer === null) {
      retryTimer = window.setTimeout(() => {
        retryTimer = null
        connectWS(onEvent)
      }, 5000)
    }
  }
}

export function closeWS() {
  if (retryTimer !== null) {
    clearTimeout(retryTimer)
    retryTimer = null
  }
  ws?.close()
  ws = null
}
