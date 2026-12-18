import requestAgent from '@/utils/requestAgent'
import { getToken } from '@/utils/auth'
import { handleReLogin } from '@/utils/request'

/**
 * AI 智能助手接口
 *
 * 分两类:
 * 1. 普通接口(会话列表/会话消息/删除会话/处理确认卡片): 用 requestAgent, 响应结构和 SpringBoot 一致;
 * 2. 流式对话: fetch + 手写 SSE 解析。
 *    为什么不用 axios: 浏览器端的 axios 拿不到流, 只能等整段回答生成完才一次性给你,
 *    页面上就不会有"一个字一个字往外冒"的效果。
 */

// Agent 服务地址: 开发环境是 '/agent'(vite 代理), 生产环境是 FastAPI 域名或 '/agent'
const AGENT_API = import.meta.env.VITE_APP_AGENT_API

// 会话列表: 最近聊过的排在最上面
export function listSessions() {
  return requestAgent({
    url: '/ai/sessions',
    method: 'get'
  })
}

// 某个会话的全部消息 + 还没处理的确认卡片(刷新页面后重新画卡片用)
export function getMessages(sessionId) {
  return requestAgent({
    url: '/ai/sessions/' + sessionId + '/messages',
    method: 'get'
  })
}

// 删掉整个会话(消息、卡片、会话本体一起删)
export function removeSession(sessionId) {
  return requestAgent({
    url: '/ai/sessions/' + sessionId,
    method: 'delete'
  })
}

// 处理一张确认卡片: approved=true 真正执行, false 只取消
export function confirmAction({ actionId, approved, note }) {
  return requestAgent({
    url: '/ai/chat/confirm',
    method: 'post',
    data: { actionId, approved, note }
  })
}

/**
 * 流式对话(SSE)
 *
 * @param {Object}   payload          { message, sessionId }
 * @param {Function} payload.onEvent  每收到一帧就回调一次, 参数是后端事件对象
 *                                    (session/route/tool_start/tool_end/token/confirm/error/done)
 * @returns {AbortController} 想"停止生成"就调它的 abort()
 */
export function chatStream({ message, sessionId, onEvent }) {
  const controller = new AbortController()

  // 真正干活的异步函数: 发请求 -> 一块一块读流 -> 拆成一帧帧事件
  const run = async () => {
    let response
    try {
      response = await fetch(AGENT_API + '/ai/chat/stream', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': 'Bearer ' + getToken()
        },
        body: JSON.stringify({ message, sessionId: sessionId || null }),
        signal: controller.signal
      })
    } catch (err) {
      if (err.name === 'AbortError') return // 用户主动停止: 不是错误, 悄悄结束
      throw new Error('连不上 AI 服务, 请确认 fastapi 已启动')
    }

    // 非 2xx: 后端会把中文原因放在 msg 里
    if (!response.ok) {
      const body = await response.json().catch(() => ({}))
      if (response.status === 401) {
        handleReLogin() // 和普通接口一致: 弹"登录已过期"的重新登录框
      }
      throw new Error(body.msg || ('AI 服务异常(' + response.status + ')'))
    }

    if (!response.body) {
      throw new Error('当前浏览器不支持流式读取, 请换 Chrome 或 Edge')
    }

    const reader = response.body.getReader()
    const decoder = new TextDecoder('utf-8')
    let buffer = '' // 收了一半的帧先攒着, 等下一块数据拼上
    let finished = false // 有没有收到 done: 没收到说明连接中途断了

    while (true) {
      const { value, done } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })

      // SSE 的帧之间用一个空行隔开; 最后一段可能还没收完, 留回 buffer
      const frames = buffer.split(/\r?\n\r?\n/)
      buffer = frames.pop()

      for (const frame of frames) {
        // 一帧里可能有多行 data, 拼起来才是一条完整 JSON; 以冒号开头的是心跳注释, 直接丢掉
        const text = frame
          .split(/\r?\n/)
          .filter(line => line.startsWith('data:'))
          .map(line => line.slice(5).trimStart())
          .join('\n')
        if (!text) continue
        // 只把"能解析成 JSON"的行当事件; 解析不了的是半截帧或心跳, 直接跳过
        let event
        try {
          event = JSON.parse(text)
        } catch {
          continue
        }
        if (event.type === 'done') finished = true
        onEvent(event) // 交给页面处理(页面里的异常不再被上面的 try 吞掉)
      }
    }

    // 连接断了但没收到 done: 补一对 error + done, 免得页面一直转圈
    if (!finished) {
      onEvent({ type: 'error', msg: 'AI 服务连接中断, 请重新提问' })
      onEvent({ type: 'done' })
    }
  }

  run().catch(err => {
    if (err.name === 'AbortError') return
    // 网络层面的问题: 后端不会有 error/done 事件, 这里自己补上
    onEvent({ type: 'error', msg: err.message || 'AI 服务调用失败' })
    onEvent({ type: 'done' })
  })

  return controller
}
