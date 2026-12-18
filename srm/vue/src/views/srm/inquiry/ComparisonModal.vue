<template>
  <Modal title="询价比价" v-model="visible" width="1080px">
    <div v-if="loading" class="loading-box">
      <svg class="w-4 h-4 animate-spin text-[var(--color-primary)]" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
      <span>正在加载比价数据...</span>
    </div>
    <div v-else-if="hasQuotes" class="comparison-modal">
      <!-- 询价抬头 -->
      <div class="cmp-head">
        <div>
          <p class="cmp-no">{{ data.inquiryNo || '-' }}</p>
          <p class="cmp-sub">{{ data.title || '-' }} · 报价截止时间：{{ data.deadline || '-' }}</p>
        </div>
        <span class="status-tag" :class="statusClass">{{ statusText }}</span>
      </div>

      <!-- 供应商报价总览 -->
      <section>
        <div class="form-section-title">
          <span class="bar"></span>供应商报价总览
          <span class="items-count">按综合得分排序，第 1 名高亮</span>
        </div>
        <div class="table-wrap">
          <table class="cmp-table">
            <thead>
              <tr>
                <th class="cell-center col-rank">排名</th>
                <th>供应商</th>
                <th>报价单号</th>
                <th class="cell-right">报价总额</th>
                <th class="cell-center">报价覆盖</th>
                <th class="cell-center">平均交期</th>
                <th class="cell-center">价格分</th>
                <th class="cell-center">交期分</th>
                <th class="cell-center">综合得分</th>
                <th>付款条件</th>
                <th class="cell-center">有效期</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="s in data.suppliers" :key="s.supplierId" :class="{ 'is-first': s.rank === 1 }">
                <td class="cell-center">
                  <span class="rank-badge" :class="{ 'is-first': s.rank === 1 }">{{ s.rank }}</span>
                </td>
                <td>
                  <div class="party-cell">
                    <span class="party-name">{{ s.supplierName || '-' }}</span>
                    <span class="party-code">{{ s.supplierCode || '-' }}</span>
                  </div>
                </td>
                <td><span class="mono-text">{{ s.quotationNo || '-' }}</span></td>
                <td class="cell-right"><span class="amount-text">¥ {{ formatAmount(s.totalAmount) }}</span></td>
                <td class="cell-center"><span class="count-chip">{{ s.quotedRows }}/{{ s.totalRows }} 项</span></td>
                <td class="cell-center"><span class="days-text">{{ formatDays(s.avgDeliveryDays) }}</span></td>
                <td class="cell-center"><span class="score-text">{{ formatScore(s.priceScore) }}</span></td>
                <td class="cell-center"><span class="score-text">{{ formatScore(s.deliveryScore) }}</span></td>
                <td class="cell-center">
                  <span class="score-text total" :class="{ 'is-first': s.rank === 1 }">{{ formatScore(s.totalScore) }}</span>
                </td>
                <td><span class="muted-text">{{ s.paymentTerms || '-' }}</span></td>
                <td class="cell-center"><span class="muted-text">{{ s.validUntil || '-' }}</span></td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>

      <!-- 物料比价明细 -->
      <section>
        <div class="form-section-title">
          <span class="bar"></span>物料比价明细
          <span class="items-count">绿色「最低」= 本行最低价，蓝色「最快」= 本行最快交期</span>
        </div>
        <div class="table-wrap">
          <table class="cmp-table matrix-table">
            <thead>
              <tr>
                <th class="col-material">物料</th>
                <th class="cell-center col-qty">数量</th>
                <th v-for="s in data.suppliers" :key="s.supplierId" class="cell-center">{{ s.supplierName }}</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in matrixRows" :key="row.itemId">
                <td>
                  <div class="party-cell">
                    <span class="party-name">{{ row.materialName }} <span v-if="row.spec" class="material-spec">/ {{ row.spec }}</span></span>
                    <span class="party-code">{{ row.materialCode }}{{ row.unit ? ' · ' + row.unit : '' }}</span>
                  </div>
                </td>
                <td class="cell-center"><span class="count-chip">{{ formatQuantity(row.quantity) }}</span></td>
                <td v-for="(cell, idx) in row.cells" :key="idx" class="cell-center quote-cell">
                  <div v-if="cell" class="quote-box" :class="{ 'is-lowest': cell.lowest, 'is-fastest': cell.fastest }">
                    <span class="quote-price">¥ {{ formatPrice(cell.price) }}</span>
                    <span class="quote-meta">税率 {{ formatTax(cell.taxRate) }}% · {{ cell.deliveryDays }} 天</span>
                    <span v-if="cell.lowest || cell.fastest" class="badge-row">
                      <em v-if="cell.lowest" class="badge lowest">最低</em>
                      <em v-if="cell.fastest" class="badge fastest">最快</em>
                    </span>
                  </div>
                  <span v-else class="no-quote">未报价</span>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <div class="weight-tip">
          综合得分 = 价格分 × {{ formatWeight(data.priceWeight) }}% + 交期分 × {{ formatWeight(data.deliveryWeight) }}%；
          价格分 = 本单最低报价总额 ÷ 该供应商报价总额 × 100；交期分 = 本单最短平均交期 ÷ 该供应商平均交期 × 100。
        </div>
      </section>
    </div>
    <div v-else class="empty-box">
      <svg class="w-8 h-8" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><line x1="12" y1="20" x2="12" y2="10"/><line x1="18" y1="20" x2="18" y2="4"/><line x1="6" y1="20" x2="6" y2="16"/></svg>
      <p>该询价单暂无报价，请先代录报价后再比价</p>
    </div>
    <template #footer>
      <button class="btn-ghost" @click="visible = false">关闭</button>
    </template>
  </Modal>
</template>

<script setup>
import {computed, ref, watch} from 'vue'
import {selectComparison} from '@/api/srm/quotation'

const props = defineProps({
  //弹窗显隐（v-model）
  modelValue: {type: Boolean, default: false},
  //询价单（列表行即可，弹窗内按 inquiryId 自行加载比价数据）
  inquiry: {type: Object, default: () => ({})}
})

const emit = defineEmits(['update:modelValue'])

//弹窗显隐双向绑定
const visible = computed({
  get: () => props.modelValue,
  set: (val) => emit('update:modelValue', val)
})

//数据加载状态
const loading = ref(false)

//比价结果
const data = ref({})

//状态枚举对应的展示文案与标签样式
const STATUS_MAP = {
  DRAFT: {text: '草稿', cls: 'is-draft'},
  QUOTING: {text: '报价中', cls: 'is-quoting'},
  CLOSED_QUOTE: {text: '已截止', cls: 'is-closed'},
  AWARDED: {text: '已定标', cls: 'is-awarded'},
  FAILED: {text: '已流标', cls: 'is-failed'},
  CANCELLED: {text: '已关闭', cls: 'is-cancelled'}
}

//状态展示文案
const statusText = computed(() => (STATUS_MAP[data.value.status] || {}).text || data.value.status || '-')

//状态标签样式
const statusClass = computed(() => (STATUS_MAP[data.value.status] || {}).cls || 'is-draft')

//是否存在报价（无报价时展示空态）
const hasQuotes = computed(() => (data.value.suppliers || []).length > 0)

//物料比价矩阵行：按供应商列顺序对齐报价单元格，未报价的列为 null
const matrixRows = computed(() => {
  const suppliers = data.value.suppliers || []
  return (data.value.items || []).map(item => ({
    ...item,
    cells: suppliers.map(s => (item.quotes || []).find(q => q.supplierId === s.supplierId) || null)
  }))
})

//加载比价数据
const loadData = () => {
  const inquiryId = props.inquiry && props.inquiry.inquiryId
  if (!inquiryId) return
  loading.value = true
  selectComparison(inquiryId).then(res => {
    data.value = res.data || {}
  }).catch(() => {}).finally(() => { loading.value = false })
}

//打开弹窗时加载数据
watch(() => props.modelValue, (val) => {
  if (val) {
    data.value = {}
    loadData()
  }
})

//金额展示：保留 2 位
const formatAmount = (value) => {
  if (value == null || value === '') return '0.00'
  const num = Number(value)
  return Number.isNaN(num) ? '0.00' : num.toFixed(2)
}

//单价展示：最多 4 位小数，去掉多余的 0
const formatPrice = (value) => {
  if (value == null || value === '') return '-'
  const num = Number(value)
  return Number.isNaN(num) ? '-' : String(parseFloat(num.toFixed(4)))
}

//数量展示：去掉多余的 0
const formatQuantity = (value) => {
  if (value == null || value === '') return '-'
  const num = Number(value)
  return Number.isNaN(num) ? '-' : String(parseFloat(num.toFixed(4)))
}

//税率展示：去掉多余的 0
const formatTax = (value) => {
  if (value == null || value === '') return '-'
  const num = Number(value)
  return Number.isNaN(num) ? '-' : String(parseFloat(num.toFixed(2)))
}

//分值展示：保留 1 位
const formatScore = (value) => {
  if (value == null || value === '') return '-'
  const num = Number(value)
  return Number.isNaN(num) ? '-' : num.toFixed(1)
}

//平均交期展示：保留 1 位并带单位
const formatDays = (value) => {
  if (value == null || value === '') return '-'
  const num = Number(value)
  return Number.isNaN(num) ? '-' : num.toFixed(1) + ' 天'
}

//权重展示：去掉多余的 0
const formatWeight = (value) => {
  if (value == null || value === '') return '-'
  const num = Number(value)
  return Number.isNaN(num) ? '-' : String(parseFloat(num.toFixed(2)))
}
</script>

<style scoped>
/* 加载态 */
.loading-box {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  padding: 48px 0;
  font-size: 13px;
  color: #64748b;
}

/* 空态 */
.empty-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 48px 0;
  color: #94a3b8;
  font-size: 13px;
}

/* 询价抬头 */
.cmp-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 14px;
  margin-bottom: 16px;
  border-bottom: 1px solid #f1f5f9;
}

.cmp-no {
  font-size: 16px;
  font-weight: 700;
  color: #0f172a;
}

.cmp-sub {
  margin-top: 4px;
  font-size: 12px;
  color: #94a3b8;
}

/* 状态标签 */
.status-tag {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 10px;
  font-size: 12px;
  font-weight: 600;
  border-radius: 999px;
  white-space: nowrap;
}

.status-tag.is-draft {
  color: #475569;
  background: #f1f5f9;
}

.status-tag.is-quoting {
  color: #0f766e;
  background: #e4f4f2;
}

.status-tag.is-closed {
  color: #b45309;
  background: #fef3c7;
}

.status-tag.is-awarded {
  color: #047857;
  background: #ecfdf5;
}

.status-tag.is-failed {
  color: #b91c1c;
  background: #fef2f2;
}

.status-tag.is-cancelled {
  color: #64748b;
  background: #f8fafc;
}

/* 区块标题 */
.form-section-title {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
  margin-top: 16px;
  font-size: 13px;
  font-weight: 700;
  color: #1e293b;
}

.form-section-title .bar {
  width: 3px;
  height: 14px;
  border-radius: 2px;
  background: var(--color-primary);
}

.items-count {
  margin-left: 2px;
  font-size: 12px;
  font-weight: 500;
  color: #94a3b8;
}

/* 表格 */
.table-wrap {
  border: 1px solid #eef1f5;
  border-radius: 10px;
  overflow-x: auto;
}

.cmp-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.cmp-table th {
  padding: 10px 12px;
  font-size: 12px;
  font-weight: 600;
  color: #64748b;
  text-align: left;
  background: #f8fafc;
  border-bottom: 1px solid #f1f5f9;
  white-space: nowrap;
}

.cmp-table td {
  padding: 9px 12px;
  border-bottom: 1px solid #f5f7fa;
  vertical-align: middle;
}

.cmp-table tbody tr:last-child td {
  border-bottom: none;
}

.cmp-table th.cell-right,
.cmp-table td.cell-right {
  text-align: right;
}

.cmp-table th.cell-center,
.cmp-table td.cell-center {
  text-align: center;
}

/* 总览表第一名高亮 */
.cmp-table tbody tr.is-first td {
  background: #fbfefd;
}

.col-rank {
  width: 56px;
}

/* 排名徽章 */
.rank-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  font-size: 12px;
  font-weight: 700;
  color: #475569;
  background: #f1f5f9;
  border-radius: 999px;
}

.rank-badge.is-first {
  color: #b45309;
  background: #fef3c7;
}

/* 供应商单元格 */
.party-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
  max-width: 200px;
}

.party-name {
  font-weight: 600;
  color: #1e293b;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.material-spec {
  font-weight: 400;
  color: #94a3b8;
}

.party-code {
  font-size: 11px;
  color: #94a3b8;
}

.mono-text {
  font-size: 12px;
  color: #475569;
  font-variant-numeric: tabular-nums;
}

.amount-text {
  font-size: 12px;
  font-weight: 600;
  color: #0f172a;
  font-variant-numeric: tabular-nums;
}

.count-chip {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  font-size: 12px;
  font-weight: 600;
  color: #475569;
  background: #f1f5f9;
  border-radius: 6px;
  white-space: nowrap;
}

.days-text {
  font-size: 12px;
  color: #475569;
  font-variant-numeric: tabular-nums;
}

.score-text {
  font-size: 12px;
  font-weight: 600;
  color: #334155;
  font-variant-numeric: tabular-nums;
}

.score-text.total {
  color: #0f766e;
}

.score-text.total.is-first {
  color: #047857;
  font-size: 13px;
}

.muted-text {
  font-size: 12px;
  color: #64748b;
}

/* 比价矩阵 */
.col-material {
  width: 230px;
}

.col-qty {
  width: 84px;
}

.quote-cell {
  min-width: 132px;
}

.quote-box {
  display: inline-flex;
  flex-direction: column;
  gap: 3px;
  padding: 7px 10px;
  text-align: left;
  border: 1px solid transparent;
  border-radius: 8px;
}

.quote-box.is-lowest {
  background: #ecfdf5;
  border-color: #a7f3d0;
}

.quote-box.is-fastest {
  background: #eff6ff;
  border-color: #bfdbfe;
}

.quote-box.is-lowest.is-fastest {
  background: #f0fdfa;
  border-color: #99f6e4;
}

.quote-price {
  font-size: 12px;
  font-weight: 700;
  color: #0f172a;
  font-variant-numeric: tabular-nums;
}

.quote-meta {
  font-size: 11px;
  color: #64748b;
  white-space: nowrap;
}

.badge-row {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.badge {
  display: inline-flex;
  align-items: center;
  height: 18px;
  padding: 0 6px;
  font-size: 10px;
  font-style: normal;
  font-weight: 600;
  border-radius: 4px;
}

.badge.lowest {
  color: #047857;
  background: #d1fae5;
}

.badge.fastest {
  color: #1d4ed8;
  background: #dbeafe;
}

.no-quote {
  font-size: 12px;
  color: #cbd5e1;
}

/* 权重说明 */
.weight-tip {
  margin-top: 10px;
  padding: 9px 12px;
  font-size: 12px;
  line-height: 1.7;
  color: #64748b;
  background: #f8fafc;
  border: 1px solid #f1f5f9;
  border-radius: 10px;
}

/* 底部按钮 */
.btn-ghost {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  height: 38px;
  padding: 0 16px;
  font-size: 13px;
  font-weight: 600;
  border-radius: 9px;
  border: 1px solid #e2e8f0;
  background: #fff;
  color: #475569;
  cursor: pointer;
  transition: all 0.18s ease;
  white-space: nowrap;
}

.btn-ghost:hover {
  border-color: #cbd5e1;
  background: #f8fafc;
}
</style>
