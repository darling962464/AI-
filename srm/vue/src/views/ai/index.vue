<template>
  <div class="flex h-[calc(100vh-100px)]">
    <!-- ==================== 左侧: 会话列表 ==================== -->
    <aside class="w-[264px] flex-shrink-0 flex flex-col border-r border-gray-100 bg-gray-50/40">
      <div class="px-3 py-3.5">
        <button
            @click="handleNewChat"
            class="w-full h-10 rounded-xl text-sm font-medium text-[var(--color-primary)] border border-[var(--color-primary)]/40 bg-white hover:bg-[var(--color-primary-bg)] transition-colors flex items-center justify-center gap-1.5"
        >
          <svg class="w-4 h-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2">
            <line x1="12" y1="5" x2="12" y2="19"/>
            <line x1="5" y1="12" x2="19" y2="12"/>
          </svg>
          新建对话
        </button>
      </div>

      <div class="px-4 pb-2 text-[11px] font-medium tracking-wide text-gray-400">最近会话</div>

      <div class="flex-1 overflow-y-auto px-2 pb-3">
        <div v-if="sessions.length === 0" class="px-3 py-10 text-center text-xs text-gray-400">
          还没有对话记录<br/>点上面「新建对话」开始
        </div>

        <div
            v-for="item in sessions"
            :key="item.sessionId"
            @click="selectSession(item.sessionId)"
            class="group relative mx-1 mb-1 rounded-xl px-3 py-2.5 cursor-pointer transition-colors"
            :class="item.sessionId === currentSessionId
              ? 'bg-[var(--color-primary-bg)]'
              : 'hover:bg-white'"
        >
          <div class="pr-7">
            <p class="text-sm truncate" :class="item.sessionId === currentSessionId ? 'text-[var(--color-primary)] font-semibold' : 'text-gray-700'">
              {{ item.title || '未命名对话' }}
            </p>
            <p class="mt-0.5 text-xs text-gray-400 truncate">{{ item.lastMessage || '暂无消息' }}</p>
            <p class="mt-1 text-[11px] text-gray-300">{{ formatTime(item.updateTime) }}</p>
          </div>

          <button
              @click.stop="handleRemoveSession(item)"
              title="删除会话"
              class="absolute right-1.5 top-2 p-1.5 rounded-md text-gray-300 opacity-0 group-hover:opacity-100 hover:text-red-500 hover:bg-white transition-all"
          >
            <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <polyline points="3 6 5 6 21 6"/>
              <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/>
            </svg>
          </button>
        </div>
      </div>

      <div class="px-4 py-3 border-t border-gray-100 text-[11px] text-gray-400">
        会话保存在服务端, 刷新不丢
      </div>
    </aside>

    <!-- ==================== 右侧: 对话区 ==================== -->
    <section class="flex-1 min-w-0 flex flex-col bg-white">
      <!-- 标题栏 -->
      <header class="h-14 flex-shrink-0 flex items-center justify-between px-5 border-b border-gray-100">
        <div class="flex items-center gap-2.5 min-w-0">
          <div class="w-8 h-8 rounded-lg bg-[var(--color-primary-bg)] flex items-center justify-center flex-shrink-0">
            <svg-icon icon-class="AI助手" class="w-4 h-4"/>
          </div>
          <div class="min-w-0">
            <p class="text-[15px] font-semibold text-gray-800 truncate">{{ currentTitle }}</p>
            <p class="text-[11px] text-gray-400 leading-tight">SRM 采购协同 · AI 智能助手</p>
          </div>
        </div>
        <span class="hidden sm:flex items-center gap-1.5 text-[11px] text-gray-400">
          <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>
          </svg>
          写操作需人工确认
        </span>
      </header>

      <!-- 消息滚动区 -->
      <div ref="scrollRef" class="flex-1 overflow-y-auto">
        <!-- 空状态: 引导 + 推荐问题 -->
        <div v-if="isEmpty" class="h-full flex flex-col items-center justify-center px-6 text-center">
          <div class="w-14 h-14 rounded-2xl bg-[var(--color-primary-bg)] flex items-center justify-center">
            <svg-icon icon-class="AI助手" class="w-7 h-7"/>
          </div>
          <h2 class="mt-4 text-lg font-semibold text-gray-800">你好, 我是 SRM 智能助手</h2>
          <p class="mt-1.5 text-sm text-gray-400 max-w-[520px] leading-relaxed">
            找采购申请、查询价与报价、看供应商资质、统计订单金额, 都可以直接问我; 提交、发布、定标这类写操作会先生成卡片, 你点确认才真正执行。
          </p>

          <div class="mt-6 grid grid-cols-1 sm:grid-cols-2 gap-2.5 w-full max-w-[560px]">
            <button
                v-for="question in QUICK_ASKS"
                :key="question"
                @click="handleQuickAsk(question)"
                class="group text-left px-4 py-3 rounded-xl border border-gray-200 bg-white hover:border-[var(--color-primary)] hover:bg-[var(--color-primary-bg)]/40 transition-colors"
            >
              <span class="text-sm text-gray-600 group-hover:text-[var(--color-primary)] leading-relaxed">{{ question }}</span>
            </button>
          </div>
        </div>

        <!-- 消息列表 -->
        <div v-else class="max-w-[900px] mx-auto px-5 py-5 space-y-5">
          <div v-for="msg in messages" :key="msg.localId">
            <!-- 用户消息: 右侧主色气泡 -->
            <div v-if="msg.role === 'user'" class="flex justify-end">
              <div class="max-w-[78%] px-4 py-2.5 rounded-2xl rounded-br-md bg-[var(--color-primary)] text-white text-sm leading-relaxed whitespace-pre-wrap break-words">
                {{ msg.content }}
              </div>
            </div>

            <!-- 助手消息: 左侧头像 + 调度时间线 + Markdown 正文 -->
            <div v-else class="flex gap-3">
              <div class="w-8 h-8 flex-shrink-0 rounded-lg bg-[var(--color-primary-bg)] flex items-center justify-center">
                <svg-icon icon-class="AI助手" class="w-4 h-4"/>
              </div>

              <div class="flex-1 min-w-0">
                <!-- 调度与工具调用时间线(可折叠) -->
                <div v-if="msg.trace && msg.trace.length" class="mb-2">
                  <button
                      @click="toggleTrace(msg)"
                      class="w-full flex items-center gap-2 px-3 py-2 rounded-lg bg-gray-50 border border-gray-200/80 text-xs text-gray-500 hover:bg-gray-100 transition-colors"
                  >
                    <svg class="w-3.5 h-3.5 text-[var(--color-primary)]" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                      <circle cx="18" cy="5" r="3"/>
                      <circle cx="6" cy="12" r="3"/>
                      <circle cx="18" cy="19" r="3"/>
                      <line x1="8.59" y1="13.51" x2="15.42" y2="17.49"/>
                      <line x1="15.41" y1="6.51" x2="8.59" y2="10.49"/>
                    </svg>
                    <span class="font-medium text-gray-600 flex-shrink-0">本轮调度</span>
                    <span class="text-gray-400 truncate min-w-0" :title="traceSummary(msg.trace)">{{ traceSummary(msg.trace) }}</span>
                    <svg class="ml-auto w-3 h-3 transition-transform duration-200" :class="{ 'rotate-180': isTraceOpen(msg) }" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
                      <polyline points="6 9 12 15 18 9"/>
                    </svg>
                  </button>

                  <div v-if="isTraceOpen(msg)" class="mt-2 pl-3 border-l-2 border-[var(--color-primary-border)] space-y-3">
                    <div v-for="(node, index) in buildTraceNodes(msg.trace)" :key="index">
                      <!-- 选路: 派给了哪位专家、为什么(理由整段展示, 不截断) -->
                      <div v-if="node.kind === 'route'" class="text-[13px]">
                        <div class="flex items-center gap-1.5 flex-wrap">
                          <svg class="w-3.5 h-3.5 flex-shrink-0 text-[var(--color-primary)]" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                            <line x1="5" y1="12" x2="19" y2="12"/>
                            <polyline points="12 5 19 12 12 19"/>
                          </svg>
                          <span class="text-gray-400">调度至</span>
                          <span class="inline-flex items-center px-1.5 py-0.5 rounded-md bg-[var(--color-primary-bg)] text-[var(--color-primary)] font-medium">
                            {{ node.label }}
                          </span>
                        </div>
                        <p v-if="node.reason" class="mt-1 ml-5 text-gray-500 leading-relaxed">{{ node.reason }}</p>
                      </div>

                      <!-- 工具调用: 参数与结果全文展示 -->
                      <div v-else class="text-[13px]">
                        <div class="flex items-center gap-1.5 flex-wrap">
                          <span
                              class="w-1.5 h-1.5 rounded-full flex-shrink-0"
                              :class="node.ok === null
                                ? (msg.streaming ? 'bg-[var(--color-primary)] animate-pulse' : 'bg-gray-300')
                                : (node.ok ? 'bg-green-500' : 'bg-red-500')"
                          ></span>
                          <span class="text-gray-700 font-medium">{{ node.label }}</span>
                          <span class="text-gray-300">{{ node.name }}</span>
                        </div>

                        <div class="mt-1 ml-3.5 space-y-1">
                          <p v-if="formatArgs(node.args)" class="text-gray-500 leading-relaxed break-all">
                            <span class="text-gray-400">参数: </span>{{ formatArgs(node.args) }}
                          </p>
                          <p v-if="node.summary" class="leading-relaxed break-all" :class="node.ok === false ? 'text-red-500' : 'text-gray-500'">
                            <span class="text-gray-400">{{ node.ok === false ? '报错: ' : '结果: ' }}</span>{{ node.summary }}
                          </p>
                          <p v-else-if="node.ok === null" class="text-gray-400">{{ msg.streaming ? '执行中…' : '未返回结果' }}</p>
                        </div>
                      </div>
                    </div>
                  </div>
                </div>

                <!-- 助手正文(Markdown) -->
                <div v-if="msg.content" class="md-body" v-html="renderMarkdown(msg.content)"></div>

                <!-- 正在查询: 还没吐字时的提示 -->
                <div v-if="msg.streaming && !msg.content" class="flex items-center gap-2 text-sm text-gray-400">
                  <span>{{ currentLabel || 'AI 助手' }}正在查询…</span>
                  <span class="flex items-center gap-1">
                    <i class="w-1.5 h-1.5 rounded-full bg-[var(--color-primary)]/60 animate-bounce"></i>
                    <i class="w-1.5 h-1.5 rounded-full bg-[var(--color-primary)]/60 animate-bounce" style="animation-delay: 150ms"></i>
                    <i class="w-1.5 h-1.5 rounded-full bg-[var(--color-primary)]/60 animate-bounce" style="animation-delay: 300ms"></i>
                  </span>
                </div>

                <!-- 打字光标 -->
                <span v-if="msg.streaming && msg.content" class="inline-block w-1.5 h-4 align-[-2px] rounded-sm bg-[var(--color-primary)] animate-pulse"></span>

                <!-- 停止生成的标记 -->
                <p v-if="msg.stopped && !msg.streaming" class="mt-1 text-xs text-gray-400">已停止生成</p>
              </div>
            </div>
          </div>

          <!-- 待确认卡片: 用户点确认才真正调 SpringBoot -->
          <div v-for="card in cards" :key="card.actionId" class="flex gap-3">
            <div class="w-8 h-8 flex-shrink-0 rounded-lg bg-amber-50 text-amber-500 flex items-center justify-center">
              <svg class="w-4 h-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M12 9v4"/>
                <path d="M12 17h.01"/>
                <path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/>
              </svg>
            </div>

            <div class="flex-1 min-w-0 rounded-xl border border-amber-200 bg-amber-50/50 overflow-hidden">
              <div class="px-4 py-3 border-b border-amber-100 flex items-center gap-2 flex-wrap">
                <span class="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-medium bg-amber-100 text-amber-700">
                  {{ ACTION_LABELS[card.actionCode] || '待确认操作' }}
                </span>
                <span class="text-[15px] font-semibold text-gray-800">{{ card.title }}</span>
              </div>

              <p class="px-4 pt-3 text-sm text-gray-600 leading-relaxed">{{ card.summary }}</p>

              <table v-if="paramRows(card.params).length" class="w-full text-sm mt-3">
                <tbody>
                  <tr v-for="row in paramRows(card.params)" :key="row.key" class="border-t border-amber-100/70">
                    <td class="w-[140px] px-4 py-1.5 text-gray-400 align-top">{{ row.label }}</td>
                    <td class="px-4 py-1.5 text-gray-700 break-all">{{ row.value }}</td>
                  </tr>
                </tbody>
              </table>

              <div class="px-4 py-3 mt-1 flex items-center justify-end gap-2">
                <button
                    @click="handleConfirm(card, false)"
                    :disabled="card.loading || streaming"
                    class="h-9 px-4 rounded-lg text-sm font-medium text-gray-600 border border-gray-300 bg-white hover:bg-gray-50 transition-colors"
                    :class="{ 'opacity-50 cursor-not-allowed': card.loading || streaming }"
                >
                  取消
                </button>
                <button
                    @click="handleConfirm(card, true)"
                    :disabled="card.loading || streaming"
                    class="h-9 px-4 rounded-lg text-sm font-medium text-white transition-colors flex items-center gap-1"
                    :class="(card.loading || streaming) ? 'bg-[var(--color-primary)]/50 cursor-not-allowed' : 'bg-[var(--color-primary)] hover:bg-[var(--color-primary-dark)]'"
                >
                  <svg v-if="card.loading" class="w-3.5 h-3.5 animate-spin" viewBox="0 0 24 24" fill="none">
                    <circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/>
                    <path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/>
                  </svg>
                  {{ card.loading ? '执行中...' : '确认执行' }}
                </button>
              </div>
            </div>
          </div>

          <!-- 出错提示 -->
          <div v-if="errorText" class="flex gap-3">
            <div class="w-8 h-8 flex-shrink-0 rounded-lg bg-red-50 text-red-500 flex items-center justify-center">
              <svg class="w-4 h-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <circle cx="12" cy="12" r="10"/>
                <line x1="12" y1="8" x2="12" y2="12"/>
                <line x1="12" y1="16" x2="12.01" y2="16"/>
              </svg>
            </div>
            <div class="flex-1 min-w-0 rounded-xl border border-red-100 bg-red-50/60 px-4 py-3 text-sm text-red-600 leading-relaxed">
              {{ errorText }}
            </div>
          </div>
        </div>
      </div>

      <!-- 输入区 -->
      <div class="flex-shrink-0 border-t border-gray-100 px-5 py-3">
        <div class="max-w-[900px] mx-auto">
          <div class="rounded-2xl border border-gray-200 bg-white focus-within:border-[var(--color-primary)] focus-within:ring-2 focus-within:ring-[var(--color-primary)]/15 transition-all">
            <textarea
                ref="inputRef"
                v-model="input"
                rows="1"
                :disabled="inputLocked"
                @input="resizeInput"
                @keydown.enter.exact="handleEnterKey"
                placeholder="输入你想问的, 例如: 有哪些报价中的询价单?"
                class="w-full max-h-[132px] resize-none bg-transparent px-4 pt-3 pb-1 text-sm text-gray-700 leading-relaxed outline-none placeholder:text-gray-400 disabled:cursor-not-allowed"
            ></textarea>

            <div class="flex items-center justify-between px-3 pb-2.5 pt-1">
              <span class="text-[11px] text-gray-400">Enter 发送 / Shift + Enter 换行</span>

              <div class="flex items-center gap-2">
                <button
                    v-if="streaming"
                    @click="handleStop"
                    class="h-8 px-3 rounded-lg text-sm font-medium text-gray-600 border border-gray-300 bg-white hover:bg-gray-50 transition-colors flex items-center gap-1"
                >
                  <svg class="w-3 h-3" viewBox="0 0 24 24" fill="currentColor">
                    <rect x="6" y="6" width="12" height="12" rx="2"/>
                  </svg>
                  停止生成
                </button>
                <button
                    v-else
                    @click="handleSend"
                    :disabled="!canSend"
                    class="h-8 px-4 rounded-lg text-sm font-medium text-white transition-colors flex items-center gap-1"
                    :class="canSend ? 'bg-[var(--color-primary)] hover:bg-[var(--color-primary-dark)]' : 'bg-[var(--color-primary)]/40 cursor-not-allowed'"
                >
                  <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2">
                    <line x1="12" y1="19" x2="12" y2="5"/>
                    <polyline points="5 12 12 5 19 12"/>
                  </svg>
                  发送
                </button>
              </div>
            </div>
          </div>

          <p v-if="inputLocked" class="mt-2 text-xs text-amber-600">
            请先处理对话里的待确认操作(确认执行或取消), 处理后才能继续提问
          </p>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, onUnmounted, reactive, ref } from 'vue'
import MarkdownIt from 'markdown-it'
import { ElMessage, ElMessageBox } from '@/utils/toast'
import { chatStream, confirmAction, getMessages, listSessions, removeSession } from '@/api/ai'

// Markdown 渲染器: 页面加载时建一次, 不要每条消息都 new
// html:false 表示模型输出里的 HTML 标签按纯文本显示, 防止脚本注入; breaks:true 让换行生效
const md = new MarkdownIt({ html: false, linkify: true, breaks: true })

// 先存一份默认的代码块渲染, 下面只拦 chart, 其它语言照旧走默认
const defaultFence = md.renderer.rules.fence

// chart 代码块不按代码显示, 换成"隐藏的 JSON + 一块空画布", 等这一轮结束再画图
// JSON 用 escapeHtml 转义后放进 pre, 不会被当成 HTML 执行
md.renderer.rules.fence = (tokens, idx, options, env, self) => {
  const token = tokens[idx]
  const lang = (token.info || '').trim().split(/\s+/)[0].toLowerCase()
  if (lang !== 'chart') {
    return defaultFence
        ? defaultFence(tokens, idx, options, env, self)
        : '<pre><code>' + md.utils.escapeHtml(token.content) + '</code></pre>'
  }
  return [
    '<div class="ai-chart" style="margin:10px 0">',
    '<pre class="ai-chart-src" style="display:none">' + md.utils.escapeHtml(token.content) + '</pre>',
    '<div class="ai-chart-canvas" style="width:100%;height:280px;display:flex;align-items:center;justify-content:center;border:1px dashed #e5e7eb;border-radius:10px;color:#9ca3af;font-size:12px">图表生成中…</div>',
    '</div>'
  ].join('')
}

// 6 个写动作的中文名: 卡片左上角那枚小标签显示的就是它
const ACTION_LABELS = {
  submit_purchase_requirement: '提交采购申请',
  convert_requirement_to_inquiry: '申请转询价',
  publish_inquiry: '发布询价',
  award_inquiry: '询价定标',
  convert_inquiry_to_order: '询价转订单',
  submit_purchase_order: '提交采购订单'
}

// 参数键 -> 中文名: 确认卡片的参数表和工具调用里的参数都用它翻译
const PARAM_LABELS = {
  requirementId: '采购申请ID',
  purchaseOrderId: '采购订单ID',
  inquiryId: '询价单ID',
  supplierId: '供应商ID',
  title: '询价标题',
  deadline: '报价截止时间',
  reason: '定标理由'
}

// 空状态推荐的四个问题: 覆盖查询、统计、写操作三类场景
const QUICK_ASKS = [
  '有哪些报价中的询价单?',
  '帮我看看供应商的资质文件和价目',
  '统计各供应商今年订单金额前三',
  '把采购申请转成询价单'
]

// 左侧会话列表
const sessions = ref([])
// 当前会话ID, 空串表示还没建会话(新对话)
const currentSessionId = ref('')
// 当前会话的消息
const messages = ref([])
// 还没处理的确认卡片
const cards = ref([])
// 是否正在生成回答
const streaming = ref(false)
// 流式请求的控制器: 点"停止生成"就靠它掐断
let controller = null
// 正在生成的那条助手消息: 收尾时要改它的状态
let liveMessage = null
// 总控当前派给谁(中文名), 加载提示里显示"某某正在查询…"
const currentLabel = ref('')
// 本轮出错提示
const errorText = ref('')
// 输入框内容
const input = ref('')
// 消息滚动区 / 输入框的 DOM
const scrollRef = ref(null)
const inputRef = ref(null)
// 本地消息自增序号: 还没存库的消息靠它当 v-for 的 key
let localSeq = 0

// 没有消息也没有卡片时显示欢迎页
const isEmpty = computed(() => messages.value.length === 0 && cards.value.length === 0 && !streaming.value)

// 顶部标题: 取当前会话在列表里的名字, 新对话就叫"新对话"
const currentTitle = computed(() => {
  const hit = sessions.value.find(item => item.sessionId === currentSessionId.value)
  return hit ? (hit.title || '未命名对话') : '新对话'
})

// 有卡片没处理时锁输入: 先把卡片处理掉, 免得聊着聊着忘了点
const inputLocked = computed(() => cards.value.length > 0)

// 能不能点发送: 不在生成、没有待办卡片、输入框有内容
const canSend = computed(() => !streaming.value && !inputLocked.value && input.value.trim().length > 0)

// 会话列表里的时间只保留"月-日 时:分"
function formatTime(value) {
  if (!value) return ''
  const text = String(value)
  return text.length >= 16 ? text.slice(5, 16) : text
}

// 把 Markdown 文本渲染成 HTML
function renderMarkdown(content) {
  return md.render(content || '')
}

// ==================== 图表: 模型给 chart 代码块, 这里用 ECharts 画出来 ====================

// ECharts 按需加载: 只注册柱状图/折线图/饼图, 整包不进首屏
let echartsPromise = null
function loadECharts() {
  if (!echartsPromise) {
    echartsPromise = (async () => {
      const core = await import('echarts/core')
      const charts = await import('echarts/charts')
      const components = await import('echarts/components')
      const renderers = await import('echarts/renderers')
      core.use([
        charts.BarChart,
        charts.LineChart,
        charts.PieChart,
        components.GridComponent,
        components.TooltipComponent,
        components.LegendComponent,
        components.TitleComponent,
        renderers.CanvasRenderer
      ])
      return core
    })()
  }
  return echartsPromise
}

// 已经画出来的图表实例: 重画前先销毁, 免得旧画布一直占内存
let chartInstances = []
// 重画序号: 两次重画交叉时, 先来的那次直接放弃
let chartRenderSeq = 0

function disposeCharts() {
  chartInstances.forEach(chart => chart.dispose())
  chartInstances = []
}

// 模型给的简化描述 -> ECharts 配置(柱状图/折线图/饼图三种)
function buildChartOption(spec) {
  const series = Array.isArray(spec.series) ? spec.series : []
  const color = ['#409EFF', '#22c55e', '#f59e0b', '#ef4444', '#14b8a6', '#a855f7']
  const title = spec.title
      ? { text: spec.title, left: 'center', top: 6, textStyle: { fontSize: 13, fontWeight: 600, color: '#374151' } }
      : undefined

  // 饼图: 没有坐标轴, 只取第一组数据
  if (spec.type === 'pie') {
    const first = series[0] || {}
    return {
      color,
      title,
      tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
      legend: { bottom: 0, itemWidth: 10, itemHeight: 10, textStyle: { fontSize: 12, color: '#6b7280' } },
      series: [{
        type: 'pie',
        name: first.name || '',
        radius: ['42%', '66%'],
        center: ['50%', '50%'],
        avoidLabelOverlap: true,
        label: { formatter: '{b}\n{c}' },
        data: Array.isArray(first.data) ? first.data : []
      }]
    }
  }

  const type = spec.type === 'line' ? 'line' : 'bar'
  return {
    color,
    title,
    tooltip: { trigger: 'axis' },
    legend: series.length > 1
        ? { top: spec.title ? 30 : 6, right: 12, itemWidth: 10, itemHeight: 10, textStyle: { fontSize: 12, color: '#6b7280' } }
        : undefined,
    grid: { left: 12, right: 18, top: spec.title ? 58 : 32, bottom: 8, containLabel: true },
    xAxis: {
      type: 'category',
      data: Array.isArray(spec.xAxis) ? spec.xAxis : [],
      axisTick: { show: false },
      axisLabel: { fontSize: 11, color: '#6b7280', interval: 0 }
    },
    yAxis: {
      type: 'value',
      name: spec.unit || '',
      nameTextStyle: { fontSize: 11, color: '#9ca3af' },
      axisLabel: { fontSize: 11, color: '#6b7280' },
      splitLine: { lineStyle: { color: '#f3f4f6' } }
    },
    series: series.map(item => ({
      name: item.name || '',
      type,
      smooth: type === 'line',
      barMaxWidth: 36,
      data: Array.isArray(item.data) ? item.data : []
    }))
  }
}

// 把消息里所有 chart 代码块画成图: 流式期间不画, 等这一轮收尾后再调
async function renderCharts() {
  const seq = ++chartRenderSeq
  await nextTick()
  if (seq !== chartRenderSeq) return
  disposeCharts()

  const boxes = scrollRef.value ? scrollRef.value.querySelectorAll('.ai-chart') : []
  if (boxes.length === 0) return

  let echarts
  try {
    echarts = await loadECharts()
  } catch (err) {
    boxes.forEach(box => {
      const canvas = box.querySelector('.ai-chart-canvas')
      if (canvas) canvas.textContent = '图表组件加载失败'
    })
    return
  }
  if (seq !== chartRenderSeq) return

  boxes.forEach(box => {
    if (!box.isConnected) return // 切换会话后旧画布已经从页面上摘掉, 跳过
    const canvas = box.querySelector('.ai-chart-canvas')
    const src = box.querySelector('.ai-chart-src')
    if (!canvas || !src) return

    let spec
    try {
      spec = JSON.parse(src.textContent || '')
    } catch {
      canvas.textContent = '图表数据格式不正确'
      return
    }
    if (!spec || typeof spec !== 'object' || Array.isArray(spec)) {
      canvas.textContent = '图表数据格式不正确'
      return
    }

    // 先清掉"图表生成中…"的占位文字, 再交给 ECharts 接管这块画布
    canvas.textContent = ''
    canvas.style.display = 'block'
    canvas.style.border = 'none'
    const chart = echarts.init(canvas)
    chart.setOption(buildChartOption(spec))
    chartInstances.push(chart)
  })

  // 图表画出来以后内容变高了, 顺手贴回底部
  scrollToBottom()
}

// 窗口大小变了, 让图表跟着重新计算尺寸
function resizeCharts() {
  chartInstances.forEach(chart => chart.resize())
}

// 参数值转成一行文字: 对象/数组转 JSON, 空值显示 -
function formatValue(value) {
  if (value === null || value === undefined || value === '') return '-'
  return typeof value === 'object' ? JSON.stringify(value) : String(value)
}

// 确认卡片上的参数表: 键翻成中文名
function paramRows(params) {
  return Object.entries(params || {}).map(([key, value]) => ({
    key,
    label: PARAM_LABELS[key] || key,
    value: formatValue(value)
  }))
}

// 工具调用参数压成一行: "采购申请ID=7, 询价标题=办公用品"
function formatArgs(args) {
  return Object.entries(args || {})
      .map(([key, value]) => (PARAM_LABELS[key] || key) + '=' + formatValue(value))
      .join(', ')
}

// 时间线标题右侧的摘要: 派过哪些专家、调度几次、用了几个工具
// 答复汇总不算专家, 只统计真正干活的五位
function traceSummary(events) {
  const experts = []
  let routeCount = 0
  let toolCount = 0
  for (const event of events || []) {
    if (event.type === 'route') {
      routeCount++
      if (event.agent !== 'respond' && event.label && !experts.includes(event.label)) {
        experts.push(event.label)
      }
    }
    if (event.type === 'tool_start') toolCount++
  }
  const parts = []
  if (experts.length) parts.push(experts.join('、'))
  parts.push(routeCount + ' 次调度')
  parts.push(toolCount + ' 个工具')
  return parts.join(' · ')
}

// 把 route / tool_start / tool_end 整理成时间线节点:
// 工具开始和同名工具结束配成一条, 其余原样列出
function buildTraceNodes(events) {
  const nodes = []
  for (const event of events || []) {
    if (event.type === 'route') {
      nodes.push({ kind: 'route', label: event.label || event.agent || '专家', reason: event.reason || '' })
    } else if (event.type === 'tool_start') {
      nodes.push({
        kind: 'tool',
        name: event.name,
        label: event.label || event.name,
        args: event.args || {},
        ok: null,
        summary: ''
      })
    } else if (event.type === 'tool_end') {
      // 从后往前找同名、还没配结果的工具, 把结果挂上去
      for (let i = nodes.length - 1; i >= 0; i--) {
        if (nodes[i].kind === 'tool' && nodes[i].name === event.name && nodes[i].ok === null) {
          nodes[i].ok = event.ok !== false
          nodes[i].summary = event.summary || ''
          break
        }
      }
    }
  }
  return nodes
}

// 时间线是否展开: 默认全部展开, 只有用户主动点过收起的才记在这里
const collapsedTraceKeys = ref(new Set())

function isTraceOpen(msg) {
  return !collapsedTraceKeys.value.has(msg.localId)
}

function toggleTrace(msg) {
  const next = new Set(collapsedTraceKeys.value)
  next.has(msg.localId) ? next.delete(msg.localId) : next.add(msg.localId)
  collapsedTraceKeys.value = next
}

// 后端消息 -> 页面消息: trace 存的是 {events:[...]}, 这里只取事件数组
function normalizeMessage(raw) {
  return {
    localId: raw.messageId ? 'm-' + raw.messageId : 'local-' + (++localSeq),
    role: raw.role,
    content: raw.content || '',
    trace: raw.trace && Array.isArray(raw.trace.events) ? raw.trace.events : [],
    streaming: false,
    stopped: false
  }
}

// 待确认动作 -> 卡片: 查库拿到的是 actionCode, SSE 事件里字段叫 action, 统一成 actionCode
function normalizeCard(raw) {
  return reactive({
    actionId: raw.actionId,
    actionCode: raw.actionCode || raw.action || '',
    title: raw.title || '待确认操作',
    summary: raw.summary || '',
    params: raw.params || {},
    loading: false
  })
}

// 拉会话列表
async function loadSessions() {
  try {
    const res = await listSessions()
    sessions.value = res.data || []
  } catch (err) {
    // 请求拦截器已经弹过错误提示, 这里不用再弹
  }
}

// 拉某个会话的消息 + 还没处理的卡片
async function loadMessages(sessionId) {
  try {
    const res = await getMessages(sessionId)
    messages.value = (res.data?.messages || []).map(normalizeMessage)
    cards.value = (res.data?.pendingActions || []).map(normalizeCard)
    renderCharts()
  } catch (err) {
    // 同上, 错误提示交给拦截器
  }
}

// 滚到底部: 只有本来就在底部附近才自动滚, 用户翻历史时不打扰
function scrollToBottom(force = false) {
  nextTick(() => {
    const el = scrollRef.value
    if (!el) return
    const nearBottom = el.scrollHeight - el.scrollTop - el.clientHeight < 120
    if (force || nearBottom) el.scrollTop = el.scrollHeight
  })
}

// 输入框跟着内容长高, 最高约 6 行
function resizeInput() {
  const el = inputRef.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = Math.min(el.scrollHeight, 132) + 'px'
}

// 新建对话: 清空当前会话, 等用户问第一句时后端再建会话
function handleNewChat() {
  if (streaming.value) handleStop()
  currentSessionId.value = ''
  messages.value = []
  cards.value = []
  currentLabel.value = ''
  errorText.value = ''
  input.value = ''
  liveMessage = null
  disposeCharts()
  nextTick(resizeInput)
}

// 切换会话
async function selectSession(sessionId) {
  if (sessionId === currentSessionId.value) return
  if (streaming.value) handleStop()
  currentSessionId.value = sessionId
  messages.value = []
  cards.value = []
  currentLabel.value = ''
  errorText.value = ''
  liveMessage = null
  disposeCharts()
  await loadMessages(sessionId)
  scrollToBottom(true)
}

// 删除会话(先问一遍, 删掉就找不回来了)
function handleRemoveSession(item) {
  ElMessageBox.confirm(
      '确定删除会话「' + (item.title || '未命名对话') + '」吗? 删除后消息无法恢复',
      '系统提示',
      { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' }
  ).then(async () => {
    try {
      await removeSession(item.sessionId)
    } catch (err) {
      return // 拦截器已经提示过失败原因
    }
    ElMessage.success('会话已删除')
    if (item.sessionId === currentSessionId.value) handleNewChat()
    await loadSessions()
    // 删的是当前会话时, 自动接上最近的那个, 免得停在一片空白
    if (!currentSessionId.value && sessions.value.length > 0) {
      selectSession(sessions.value[0].sessionId)
    }
  }).catch(() => {
    // 点了取消, 什么也不做
  })
}

// 回车发送: 中文输入法按回车是"选词", 这时候不能当成发送
function handleEnterKey(event) {
  if (event.isComposing) return
  event.preventDefault()
  handleSend()
}

// 发送提问
function handleSend() {
  if (!canSend.value) return
  const text = input.value.trim()
  input.value = ''
  errorText.value = ''
  currentLabel.value = ''
  nextTick(resizeInput)

  // 用户这一句先上屏
  messages.value.push({
    localId: 'local-' + (++localSeq),
    role: 'user',
    content: text,
    trace: [],
    streaming: false,
    stopped: false
  })

  // 助手这条先占位: 后面 token 一个个往里拼, 时间线也往它身上挂
  const live = reactive({
    localId: 'local-' + (++localSeq),
    role: 'assistant',
    content: '',
    trace: [],
    streaming: true,
    stopped: false
  })
  messages.value.push(live)
  liveMessage = live
  streaming.value = true
  scrollToBottom(true)

  controller = chatStream({
    message: text,
    sessionId: currentSessionId.value,
    onEvent: (event) => handleEvent(event, live)
  })
}

// 处理流式事件
function handleEvent(event, live) {
  if (event.type === 'session') {
    // 新会话建好了: 记住ID, 顺手刷新左侧列表(标题、最后一句)
    currentSessionId.value = event.sessionId
    loadSessions()
  } else if (event.type === 'route') {
    // 总控派了某位专家: 记下中文名, 查询提示里要显示
    // respond 是"开始汇总答复", 不算专家, 别把提示改成"答复汇总正在查询…"
    if (event.agent !== 'respond') currentLabel.value = event.label || ''
    live.trace.push(event)
    scrollToBottom()
  } else if (event.type === 'tool_start' || event.type === 'tool_end') {
    // 工具开始/结束: 时间线上各加一条
    live.trace.push(event)
    scrollToBottom()
  } else if (event.type === 'token') {
    // 正文一个片段, 做打字机效果
    live.content += event.content || ''
    scrollToBottom()
  } else if (event.type === 'confirm') {
    // 写操作: 弹一张待确认卡片, 不直接执行
    const exists = cards.value.some(card => card.actionId === event.actionId)
    if (!exists) cards.value.push(normalizeCard(event))
    scrollToBottom()
  } else if (event.type === 'error') {
    errorText.value = event.msg || 'AI 服务出错了, 请稍后再试'
  } else if (event.type === 'done') {
    finishTurn()
  }
}

// 一轮结束: 收尾、刷新会话列表
function finishTurn() {
  if (!streaming.value) return
  streaming.value = false
  controller = null
  currentLabel.value = ''

  const live = liveMessage
  if (live) {
    live.streaming = false
    // 一个字都没收到(比如后端一上来就报错): 删掉这条空气泡, 只留红色提示
    if (!live.content && live.trace.length === 0) {
      const index = messages.value.indexOf(live)
      if (index > -1) messages.value.splice(index, 1)
    }
  }
  liveMessage = null
  loadSessions()
  scrollToBottom()
  renderCharts()
}

// 停止生成: 掐断流, 已经吐出来的字留在页面上
function handleStop() {
  if (controller) controller.abort()
  controller = null
  streaming.value = false
  currentLabel.value = ''

  const live = liveMessage
  if (live) {
    live.streaming = false
    live.stopped = true
    if (!live.content) {
      const index = messages.value.indexOf(live)
      if (index > -1) messages.value.splice(index, 1)
    }
  }
  liveMessage = null
  loadSessions()
  renderCharts()
}

// 处理确认卡片: approved=true 真正执行, false 只取消
async function handleConfirm(card, approved) {
  // 正在生成回答时先别动卡片: 接口会同时写消息, 等这一轮收尾再处理更稳
  if (card.loading || streaming.value) return
  card.loading = true
  try {
    const res = await confirmAction({ actionId: card.actionId, approved })
    const result = res.data || {}
    // 后端无论成败都会写一条助手消息, 直接追加到对话里
    if (result.message) messages.value.push(normalizeMessage(result.message))
    cards.value = cards.value.filter(item => item.actionId !== card.actionId)
    if (result.status === 1) {
      ElMessage.success('操作执行成功')
    } else if (result.status === 2) {
      ElMessage.info('已取消该操作')
    } else {
      ElMessage.error(result.message?.content || '操作执行失败')
    }
    await loadSessions()
    scrollToBottom()
  } catch (err) {
    // 失败(比如卡片已被处理过): 重新拉一遍会话, 让消息和卡片与后端保持一致
    if (currentSessionId.value) await loadMessages(currentSessionId.value)
  } finally {
    card.loading = false
  }
}

// 点推荐问题: 填进输入框并直接发送
function handleQuickAsk(question) {
  if (streaming.value || inputLocked.value) return
  input.value = question
  handleSend()
}

onMounted(async () => {
  window.addEventListener('resize', resizeCharts)
  await loadSessions()
  if (sessions.value.length > 0) {
    currentSessionId.value = sessions.value[0].sessionId
    await loadMessages(currentSessionId.value)
    scrollToBottom(true)
  }
})

onUnmounted(() => {
  // 离开页面时把还开着的流掐掉, 免得后台一直跑
  if (controller) controller.abort()
  // 图表实例和窗口监听也要一起清掉
  window.removeEventListener('resize', resizeCharts)
  disposeCharts()
})
</script>

<style scoped>
/* Markdown 正文: 模型输出里常见的标题、列表、表格、代码块都补上样式 */
.md-body {
  font-size: 14px;
  line-height: 1.75;
  color: #374151;
  word-break: break-word;
}

.md-body :deep(p) {
  margin: 0 0 8px;
}

.md-body :deep(p:last-child) {
  margin-bottom: 0;
}

.md-body :deep(h1),
.md-body :deep(h2),
.md-body :deep(h3),
.md-body :deep(h4) {
  margin: 14px 0 6px;
  font-weight: 600;
  color: #1f2937;
}

.md-body :deep(h1) { font-size: 17px; }
.md-body :deep(h2) { font-size: 16px; }
.md-body :deep(h3) { font-size: 15px; }

.md-body :deep(ul),
.md-body :deep(ol) {
  margin: 4px 0 8px;
  padding-left: 20px;
}

.md-body :deep(li) {
  margin: 2px 0;
  list-style: disc;
}

.md-body :deep(ol li) {
  list-style: decimal;
}

.md-body :deep(table) {
  width: 100%;
  margin: 8px 0;
  border-collapse: collapse;
  font-size: 13px;
}

.md-body :deep(th),
.md-body :deep(td) {
  border: 1px solid #e5e7eb;
  padding: 6px 10px;
  text-align: left;
  vertical-align: top;
}

.md-body :deep(th) {
  background: #f9fafb;
  font-weight: 600;
  color: #374151;
}

.md-body :deep(code) {
  background: #f3f4f6;
  padding: 1px 5px;
  border-radius: 4px;
  font-size: 12.5px;
}

.md-body :deep(pre) {
  margin: 8px 0;
  padding: 10px 12px;
  background: #f8fafc;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  overflow-x: auto;
}

.md-body :deep(pre code) {
  background: transparent;
  padding: 0;
}

.md-body :deep(blockquote) {
  margin: 8px 0;
  padding-left: 10px;
  border-left: 3px solid var(--color-primary-border);
  color: #6b7280;
}

.md-body :deep(a) {
  color: var(--color-primary);
}

.md-body :deep(strong) {
  font-weight: 600;
  color: #111827;
}

.md-body :deep(hr) {
  margin: 12px 0;
  border: none;
  border-top: 1px solid #e5e7eb;
}
</style>
