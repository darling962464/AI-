<template>
  <Teleport to="body">
    <div v-if="modelValue" class="print-root">
      <!-- 遮罩 -->
      <div class="print-mask" @click="close"></div>

      <!-- 预览弹窗 -->
      <div class="print-dialog">
        <!-- 工具栏（打印时隐藏） -->
        <div class="print-toolbar">
          <div class="toolbar-info">
            <span class="toolbar-title">打印预览</span>
            <span class="toolbar-hint">建议使用 A4 纸张、纵向打印</span>
          </div>
          <div class="toolbar-actions">
            <button type="button" class="toolbar-btn ghost" @click="close">关闭</button>
            <button type="button" class="toolbar-btn primary" @click="handlePrint">
              <svg class="btn-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <polyline points="6 9 6 2 18 2 18 9"/>
                <path d="M6 18H4a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2h-2"/>
                <rect x="6" y="14" width="12" height="8"/>
              </svg>
              打印
            </button>
          </div>
        </div>

        <!-- 预览区 -->
        <div class="print-body">
          <div class="print-sheet">
            <!-- 抬头 -->
            <header class="sheet-head">
              <h1 class="sheet-title">采购申请单</h1>
              <div class="sheet-meta">
                <span>单据编号：{{ detail.requirementNo || '-' }}</span>
                <span>状态：{{ statusText }}</span>
              </div>
            </header>

            <!-- 基本信息 -->
            <section class="sheet-info">
              <div class="info-item">
                <span class="info-label">申请部门</span>
                <span class="info-value">{{ detail.applyDept || '-' }}</span>
              </div>
              <div class="info-item">
                <span class="info-label">采购员</span>
                <span class="info-value">{{ detail.buyerName || '-' }}</span>
              </div>
              <div class="info-item">
                <span class="info-label">申请日期</span>
                <span class="info-value">{{ detail.createTime || '-' }}</span>
              </div>
              <div class="info-item">
                <span class="info-label">打印时间</span>
                <span class="info-value">{{ printTime }}</span>
              </div>
            </section>

            <!-- 明细 -->
            <table class="sheet-table">
              <colgroup>
                <col style="width: 36px"/>
                <col style="width: 96px"/>
                <col/>
                <col style="width: 46px"/>
                <col style="width: 84px"/>
                <col style="width: 60px"/>
                <col style="width: 78px"/>
                <col style="width: 86px"/>
                <col style="width: 88px"/>
              </colgroup>
              <thead>
                <tr>
                  <th class="cell-center">序号</th>
                  <th>物料编码</th>
                  <th>物料名称</th>
                  <th class="cell-center">单位</th>
                  <th class="cell-center">需求日期</th>
                  <th class="cell-right">数量</th>
                  <th class="cell-right">预估单价(元)</th>
                  <th class="cell-right">行金额(元)</th>
                  <th>备注</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="(item, index) in items" :key="item.itemId || index">
                  <td class="cell-center">{{ index + 1 }}</td>
                  <td class="code-cell">{{ item.materialCode || '-' }}</td>
                  <td>
                    <div class="material-name">{{ item.materialName || '-' }}</div>
                    <div v-if="item.spec" class="material-spec">规格：{{ item.spec }}</div>
                  </td>
                  <td class="cell-center">{{ item.unit || '-' }}</td>
                  <td class="cell-center">{{ item.demandDate || '-' }}</td>
                  <td class="cell-right">{{ formatQuantity(item.quantity) }}</td>
                  <td class="cell-right">{{ formatAmount(item.estPrice) }}</td>
                  <td class="cell-right">{{ formatAmount(item.amount) }}</td>
                  <td class="remark-cell">{{ item.remark || '-' }}</td>
                </tr>
                <tr v-if="items.length === 0">
                  <td colspan="9" class="cell-center empty-cell">暂无明细</td>
                </tr>
              </tbody>
              <tfoot>
                <tr>
                  <td colspan="7" class="total-label">合计（共 {{ items.length }} 项明细）</td>
                  <td class="cell-right total-amount">¥ {{ formatAmount(detail.totalAmount) }}</td>
                  <td></td>
                </tr>
              </tfoot>
            </table>

            <!-- 备注 -->
            <section class="sheet-block">
              <div class="block-title">备注</div>
              <p class="block-text">{{ detail.remark || '无' }}</p>
            </section>

            <!-- 审批信息（已通过/已驳回时展示） -->
            <section v-if="hasAudit" class="sheet-block">
              <div class="block-title">审批信息</div>
              <div class="audit-grid">
                <p><span class="audit-label">审批人</span>{{ detail.auditByName || '-' }}</p>
                <p><span class="audit-label">审批时间</span>{{ detail.auditTime || '-' }}</p>
                <p class="full"><span class="audit-label">审批意见</span>{{ detail.auditRemark || '-' }}</p>
              </div>
            </section>

            <!-- 签字栏 -->
            <section class="sheet-sign">
              <div class="sign-item"><span>申请人（采购员）：</span><i></i></div>
              <div class="sign-item"><span>审批人：</span><i></i></div>
              <div class="sign-item"><span>日期：</span><i></i></div>
            </section>
          </div>
        </div>
      </div>
    </div>
  </Teleport>
</template>

<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  detail: { type: Object, default: () => ({}) }
})

const emit = defineEmits(['update:modelValue'])

//明细列表（后端详情按主键升序返回）
const items = computed(() => props.detail?.items || [])

//状态英文枚举（与列表页保持一致，草稿且被驳回显示已驳回）
const STATUS_MAP = {
  DRAFT: '草稿',
  PENDING: '待审批',
  APPROVED: '已通过',
  CONVERTED: '已转询价'
}

const statusText = computed(() => {
  const row = props.detail || {}
  if (!row.status) return '-'
  if (row.status === 'DRAFT' && row.auditStatus === 2) return '已驳回'
  return STATUS_MAP[row.status] || row.status
})

//已产生审批结果（通过或驳回）时展示审批信息
const hasAudit = computed(() => props.detail?.auditStatus === 1 || props.detail?.auditStatus === 2)

//打印时间：打开预览时生成
const printTime = ref('')

const pad = (num) => String(num).padStart(2, '0')

const formatDateTime = (date) =>
    `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`

watch(() => props.modelValue, (open) => {
  if (open) printTime.value = formatDateTime(new Date())
  //标记打印预览中：打印样式仅此时隐藏后台布局
  document.body.classList.toggle('print-preview-open', open)
}, { immediate: true })

//组件卸载时清除标记，避免影响其他页面打印
onBeforeUnmount(() => document.body.classList.remove('print-preview-open'))

//金额展示：保留 2 位小数
const formatAmount = (value) => {
  if (value == null || value === '') return '0.00'
  const num = Number(value)
  return Number.isNaN(num) ? '0.00' : num.toFixed(2)
}

//数量展示：去掉多余的 0
const formatQuantity = (value) => {
  if (value == null || value === '') return '-'
  const num = Number(value)
  return Number.isNaN(num) ? '-' : String(parseFloat(num.toFixed(4)))
}

const close = () => {
  emit('update:modelValue', false)
}

//调用浏览器打印，打印样式仅输出单据内容
const handlePrint = () => {
  window.print()
}
</script>

<style scoped>
/* 屏幕态：遮罩 + 预览弹窗 */
.print-root {
  position: fixed;
  inset: 0;
  z-index: 10000;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
}

.print-mask {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.55);
  backdrop-filter: blur(2px);
}

.print-dialog {
  position: relative;
  display: flex;
  flex-direction: column;
  width: 880px;
  max-width: 100%;
  max-height: calc(100vh - 40px);
  overflow: hidden;
  background: #eef2f7;
  border-radius: 14px;
  box-shadow: 0 24px 60px -20px rgba(15, 23, 42, 0.45);
}

.print-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 18px;
  background: #fff;
  border-bottom: 1px solid #e2e8f0;
}

.toolbar-info {
  display: flex;
  align-items: baseline;
  gap: 10px;
  flex-wrap: wrap;
}

.toolbar-title {
  font-size: 15px;
  font-weight: 700;
  color: #1e293b;
}

.toolbar-hint {
  font-size: 12px;
  color: #94a3b8;
}

.toolbar-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.toolbar-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  height: 34px;
  padding: 0 14px;
  font-size: 13px;
  font-weight: 600;
  border-radius: 8px;
  border: 1px solid transparent;
  cursor: pointer;
  transition: all 0.18s ease;
}

.toolbar-btn.ghost {
  background: #fff;
  border-color: #e2e8f0;
  color: #475569;
}

.toolbar-btn.ghost:hover {
  border-color: #cbd5e1;
  background: #f8fafc;
}

.toolbar-btn.primary {
  background: var(--color-primary);
  color: #fff;
}

.toolbar-btn.primary:hover {
  filter: brightness(1.06);
}

.btn-icon {
  width: 15px;
  height: 15px;
}

.print-body {
  flex: 1;
  min-height: 0;
  display: flex;
  justify-content: center;
  overflow: auto;
  padding: 20px;
}

/* A4 纸张（96dpi 约 794 × 1123px） */
.print-sheet {
  width: 794px;
  max-width: 100%;
  min-height: 1123px;
  padding: 56px 48px 48px;
  background: #fff;
  box-shadow: 0 14px 36px -18px rgba(15, 23, 42, 0.35);
  color: #1e293b;
  font-family: 'Inter', 'PingFang SC', 'Microsoft YaHei', sans-serif;
}

/* 抬头 */
.sheet-head {
  text-align: center;
  margin-bottom: 22px;
}

.sheet-title {
  font-size: 24px;
  font-weight: 700;
  letter-spacing: 6px;
  color: #0f172a;
}

.sheet-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 14px;
  padding-bottom: 10px;
  border-bottom: 2px solid #334155;
  font-size: 12px;
  color: #475569;
}

/* 基本信息 */
.sheet-info {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px 28px;
  padding-bottom: 14px;
  margin-bottom: 16px;
  border-bottom: 1px solid #cbd5e1;
}

.info-item {
  display: flex;
  align-items: baseline;
  font-size: 12px;
}

.info-label {
  width: 70px;
  flex-shrink: 0;
  color: #64748b;
}

.info-value {
  color: #1e293b;
  word-break: break-all;
}

/* 明细表 */
.sheet-table {
  width: 100%;
  border-collapse: collapse;
  table-layout: fixed;
  font-size: 11.5px;
}

.sheet-table th {
  padding: 7px 6px;
  font-size: 11.5px;
  font-weight: 600;
  color: #334155;
  text-align: left;
  background: #f1f5f9;
  border: 1px solid #94a3b8;
  white-space: nowrap;
}

.sheet-table td {
  padding: 7px 6px;
  color: #1e293b;
  border: 1px solid #94a3b8;
  vertical-align: top;
  word-break: break-all;
}

.sheet-table .cell-center {
  text-align: center;
}

.sheet-table .cell-right {
  text-align: right;
  font-variant-numeric: tabular-nums;
}

.code-cell {
  font-variant-numeric: tabular-nums;
}

.material-name {
  font-weight: 600;
  color: #0f172a;
}

.material-spec {
  margin-top: 2px;
  font-size: 10.5px;
  color: #64748b;
}

.remark-cell {
  color: #475569;
}

.empty-cell {
  padding: 26px 0;
  color: #94a3b8;
}

.sheet-table tfoot td {
  background: #f8fafc;
  font-weight: 600;
}

.total-label {
  text-align: right;
  color: #334155;
}

.total-amount {
  color: #0f172a;
  font-variant-numeric: tabular-nums;
}

/* 备注与审批 */
.sheet-block {
  margin-top: 16px;
}

.block-title {
  margin-bottom: 6px;
  font-size: 12px;
  font-weight: 700;
  color: #334155;
}

.block-text {
  padding: 8px 10px;
  min-height: 38px;
  font-size: 12px;
  color: #1e293b;
  border: 1px solid #cbd5e1;
  border-radius: 4px;
  white-space: pre-wrap;
  word-break: break-all;
}

.audit-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 6px 28px;
  padding: 8px 10px;
  border: 1px solid #cbd5e1;
  border-radius: 4px;
  font-size: 12px;
}

.audit-grid p {
  display: flex;
  align-items: baseline;
  gap: 6px;
  word-break: break-all;
}

.audit-grid .full {
  grid-column: span 2;
}

.audit-label {
  flex-shrink: 0;
  color: #64748b;
}

/* 签字栏 */
.sheet-sign {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px;
  margin-top: 46px;
  font-size: 12px;
  color: #334155;
}

.sign-item {
  display: flex;
  align-items: flex-end;
  flex: 1;
}

.sign-item i {
  flex: 1;
  height: 18px;
  border-bottom: 1px solid #94a3b8;
}

/* 页脚 */
.sheet-foot {
  margin-top: 28px;
  padding-top: 8px;
  border-top: 1px dashed #cbd5e1;
  text-align: right;
  font-size: 10.5px;
  color: #94a3b8;
}

/* 打印态：隐藏遮罩与工具栏，仅输出纸张内容 */
@media print {
  .print-root {
    position: static;
    display: block;
    padding: 0;
    z-index: auto;
  }

  .print-mask,
  .print-toolbar {
    display: none !important;
  }

  .print-dialog {
    width: auto;
    max-height: none;
    overflow: visible;
    background: #fff;
    border-radius: 0;
    box-shadow: none;
  }

  .print-body {
    display: block;
    overflow: visible;
    padding: 0;
  }

  .print-sheet {
    width: auto;
    min-height: 0;
    padding: 0;
    margin: 0;
    box-shadow: none;
  }

  .sheet-table thead {
    display: table-header-group;
  }

  .sheet-table tr {
    page-break-inside: avoid;
    break-inside: avoid;
  }

  .sheet-sign,
  .sheet-block {
    page-break-inside: avoid;
    break-inside: avoid;
  }
}
</style>

<style>
/* 全局打印规则：仅在打印预览打开时隐藏后台布局 */
@media print {
  @page {
    size: A4;
    margin: 14mm 12mm;
  }

  body.print-preview-open {
    height: auto !important;
    margin: 0 !important;
    padding: 0 !important;
    background: #fff !important;
    overflow: visible !important;
    -webkit-print-color-adjust: exact;
    print-color-adjust: exact;
  }

  body.print-preview-open > *:not(.print-root) {
    display: none !important;
  }
}
</style>
