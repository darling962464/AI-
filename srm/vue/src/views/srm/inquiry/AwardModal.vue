<template>
  <Modal title="询价定标" v-model="visible" width="900px">
    <div v-if="loading" class="loading-box">
      <svg class="w-4 h-4 animate-spin text-[var(--color-primary)]" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
      <span>正在加载报价数据...</span>
    </div>
    <div v-else-if="hasQuotes" class="award-modal">
      <!-- 询价抬头 -->
      <div class="award-head">
        <div>
          <p class="award-no">{{ inquiry.inquiryNo || '-' }}</p>
          <p class="award-sub">{{ inquiry.title || '-' }} · 报价截止时间：{{ inquiry.deadline || '-' }}</p>
        </div>
        <span class="award-tag">整单定标</span>
      </div>

      <!-- 供应商选择 -->
      <section>
        <div class="form-section-title">
          <span class="bar"></span>选择中标供应商
          <span class="items-count">一家询价单仅产生一个中标结果</span>
        </div>
        <div class="table-wrap">
          <table class="award-table">
            <thead>
              <tr>
                <th class="cell-center col-radio">选择</th>
                <th class="cell-center col-rank">排名</th>
                <th>供应商</th>
                <th class="cell-right">报价总额</th>
                <th class="cell-center">报价覆盖</th>
                <th class="cell-center">综合得分</th>
                <th>付款条件</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="s in suppliers" :key="s.supplierId" :class="{ 'is-selected': selectedId === s.supplierId, 'is-disabled': !isFullQuote(s) }">
                <td class="cell-center">
                  <input v-model="selectedId" type="radio" name="awardSupplier" :value="s.supplierId" :disabled="!isFullQuote(s)" class="award-radio"/>
                </td>
                <td class="cell-center">
                  <span class="rank-badge">{{ s.rank }}</span>
                </td>
                <td>
                  <div class="party-cell">
                    <span class="party-name">{{ s.supplierName || '-' }}</span>
                    <span class="party-code">{{ s.supplierCode || '-' }}</span>
                  </div>
                </td>
                <td class="cell-right"><span class="amount-text">¥ {{ formatAmount(s.totalAmount) }}</span></td>
                <td class="cell-center">
                  <span class="count-chip" :class="{ 'is-incomplete': !isFullQuote(s) }">{{ s.quotedRows }}/{{ s.totalRows }} 项</span>
                </td>
                <td class="cell-center"><span class="score-text">{{ formatScore(s.totalScore) }}</span></td>
                <td><span class="muted-text">{{ s.paymentTerms || '-' }}</span></td>
              </tr>
            </tbody>
          </table>
        </div>
        <p class="award-hint">仅完成全部物料报价的供应商可选；未全覆盖的供应商不能定标。</p>
      </section>

      <!-- 定标信息 -->
      <section>
        <div class="form-section-title"><span class="bar"></span>定标信息</div>
        <div class="form-grid">
          <div>
            <label class="form-label">中标供应商</label>
            <p class="award-value">{{ selectedSupplier ? selectedSupplier.supplierName : '-' }}</p>
          </div>
          <div>
            <label class="form-label">中标金额（含税）</label>
            <p class="award-amount">¥ {{ formatAmount(selectedSupplier && selectedSupplier.totalAmount) }}</p>
          </div>
          <div class="col-span-2">
            <label class="form-label">定标理由 <i>*</i></label>
            <textarea v-model="reason" rows="4" class="form-input award-textarea" :class="{ 'is-error': reasonError }" placeholder="如：综合得分最高且报价总额最低，交期满足需求；定标理由将随单保存，便于审计复盘"></textarea>
            <p v-if="reasonError" class="form-error">{{ reasonError }}</p>
          </div>
        </div>
      </section>

      <p class="award-tip">定标后询价单状态置为「已定标」，不可撤销；定标后可在询价列表点击「生成合同」创建合同草稿。</p>
    </div>
    <div v-else class="empty-box">
      <svg class="w-8 h-8" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
      <p>该询价单暂无报价，请先代录报价后再定标</p>
    </div>
    <template #footer>
      <button class="btn-ghost" @click="visible = false">取消</button>
      <button class="btn-primary" :disabled="submitting || loading || !hasQuotes" @click="submitAward">
        <svg v-if="submitting" class="w-4 h-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
        {{ submitting ? '提交中' : '确认定标' }}
      </button>
    </template>
  </Modal>
</template>

<script setup>
import {computed, ref, watch} from 'vue'
import {selectComparison} from '@/api/srm/quotation'
import {awardInquiry} from '@/api/srm/inquiry'
import {ElMessage, ElMessageBox} from '@/utils/toast'

const props = defineProps({
  //弹窗显隐（v-model）
  modelValue: {type: Boolean, default: false},
  //询价单（列表行即可，弹窗内按 inquiryId 自行加载比价数据）
  inquiry: {type: Object, default: () => ({})}
})

const emit = defineEmits(['update:modelValue', 'saved'])

//弹窗显隐双向绑定
const visible = computed({
  get: () => props.modelValue,
  set: (val) => emit('update:modelValue', val)
})

//数据加载状态
const loading = ref(false)
//提交状态
const submitting = ref(false)
//比价结果（复用比价接口的供应商汇总）
const data = ref({})
//选中的中标供应商ID
const selectedId = ref(null)
//定标理由与校验提示
const reason = ref('')
const reasonError = ref('')

//供应商汇总列表
const suppliers = computed(() => data.value.suppliers || [])
//是否存在报价（无报价时展示空态）
const hasQuotes = computed(() => suppliers.value.length > 0)
//当前选中的供应商
const selectedSupplier = computed(() => suppliers.value.find(s => s.supplierId === selectedId.value) || null)

//整单定标要求供应商完成全部询价明细的报价
const isFullQuote = (row) => (row.totalRows || 0) > 0 && row.quotedRows === row.totalRows

//加载比价数据，默认选中排名最前的全额报价供应商
const loadData = () => {
  const inquiryId = props.inquiry && props.inquiry.inquiryId
  if (!inquiryId) return
  loading.value = true
  selectComparison(inquiryId).then(res => {
    data.value = res.data || {}
    const first = (data.value.suppliers || []).find(s => isFullQuote(s))
    selectedId.value = first ? first.supplierId : null
  }).catch(() => {}).finally(() => { loading.value = false })
}

//打开弹窗时重置并加载数据
watch(() => props.modelValue, (val) => {
  if (val) {
    data.value = {}
    selectedId.value = null
    reason.value = ''
    reasonError.value = ''
    loadData()
  }
})

//金额展示：保留 2 位
const formatAmount = (value) => {
  if (value == null || value === '') return '0.00'
  const num = Number(value)
  return Number.isNaN(num) ? '0.00' : num.toFixed(2)
}

//分值展示：保留 1 位
const formatScore = (value) => {
  if (value == null || value === '') return '-'
  const num = Number(value)
  return Number.isNaN(num) ? '-' : num.toFixed(1)
}

//提交定标
const submitAward = () => {
  //防止重复提交
  if (submitting.value) return
  //重置校验提示
  reasonError.value = ''
  //中标供应商必选
  if (!selectedSupplier.value) {
    ElMessage.warning('请选择中标供应商')
    return
  }
  //未完成全部物料报价的供应商不能定标（与后端规则一致）
  if (!isFullQuote(selectedSupplier.value)) {
    ElMessage.warning('该供应商未完成全部物料报价，不能定标')
    return
  }
  //定标理由必填
  if (!reason.value.trim()) {
    reasonError.value = '请填写定标理由'
    return
  }
  const supplier = selectedSupplier.value
  ElMessageBox.confirm(
    `确定选定「${supplier.supplierName}」为中标供应商吗？中标金额 ¥ ${formatAmount(supplier.totalAmount)}，定标后不可撤销。`,
    '定标确认',
    {confirmButtonText: '确定定标', cancelButtonText: '取消', type: 'warning'}
  ).then(() => {
    submitting.value = true
    awardInquiry({
      inquiryId: props.inquiry.inquiryId,
      awardSupplierId: supplier.supplierId,
      awardReason: reason.value.trim()
    }).then(() => {
      ElMessage.success('定标成功')
      visible.value = false
      emit('saved')
    }).catch(() => {}).finally(() => { submitting.value = false })
  }).catch(() => {})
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
.award-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 14px;
  margin-bottom: 16px;
  border-bottom: 1px solid #f1f5f9;
}

.award-no {
  font-size: 16px;
  font-weight: 700;
  color: #0f172a;
}

.award-sub {
  margin-top: 4px;
  font-size: 12px;
  color: #94a3b8;
}

.award-tag {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 10px;
  font-size: 12px;
  font-weight: 600;
  color: #b45309;
  background: #fef3c7;
  border-radius: 999px;
  white-space: nowrap;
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

.award-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.award-table th {
  padding: 10px 12px;
  font-size: 12px;
  font-weight: 600;
  color: #64748b;
  text-align: left;
  background: #f8fafc;
  border-bottom: 1px solid #f1f5f9;
  white-space: nowrap;
}

.award-table td {
  padding: 9px 12px;
  border-bottom: 1px solid #f5f7fa;
  vertical-align: middle;
}

.award-table tbody tr:last-child td {
  border-bottom: none;
}

.award-table th.cell-right,
.award-table td.cell-right {
  text-align: right;
}

.award-table th.cell-center,
.award-table td.cell-center {
  text-align: center;
}

/* 选中行高亮，未全覆盖行置灰 */
.award-table tbody tr.is-selected td {
  background: #f0fdf9;
}

.award-table tbody tr.is-disabled td {
  background: #fbfcfd;
}

.col-radio {
  width: 56px;
}

.col-rank {
  width: 56px;
}

.award-radio {
  width: 15px;
  height: 15px;
  accent-color: var(--color-primary);
  cursor: pointer;
}

.award-radio:disabled {
  cursor: not-allowed;
}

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
  border-radius: 50%;
}

.party-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
  max-width: 220px;
}

.party-name {
  font-weight: 600;
  color: #1e293b;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.party-code {
  font-size: 11px;
  color: #94a3b8;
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
}

.count-chip.is-incomplete {
  color: #b45309;
  background: #fef3c7;
}

.score-text {
  font-size: 12px;
  font-weight: 600;
  color: #0f172a;
  font-variant-numeric: tabular-nums;
}

.muted-text {
  font-size: 12px;
  color: #64748b;
}

/* 定标信息 */
.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.form-grid .col-span-2 {
  grid-column: span 2;
}

.form-label {
  display: block;
  margin-bottom: 6px;
  font-size: 12px;
  font-weight: 600;
  color: #475569;
}

.form-label i {
  font-style: normal;
  color: #ef4444;
}

.award-value {
  font-size: 13px;
  font-weight: 600;
  color: #1e293b;
}

.award-amount {
  font-size: 15px;
  font-weight: 700;
  color: #0f172a;
  font-variant-numeric: tabular-nums;
}

.form-input {
  width: 100%;
  padding: 8px 11px;
  font-size: 13px;
  color: #1e293b;
  background: #fff;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  outline: none;
  transition: border-color 0.15s ease;
}

.form-input:focus {
  border-color: var(--color-primary);
}

.form-input.is-error {
  border-color: #ef4444;
}

.award-textarea {
  resize: vertical;
  min-height: 88px;
  line-height: 1.6;
}

.form-error {
  margin-top: 5px;
  font-size: 11px;
  color: #dc2626;
}

.award-hint {
  margin-top: 8px;
  font-size: 12px;
  color: #94a3b8;
}

.award-tip {
  margin-top: 14px;
  font-size: 12px;
  color: #94a3b8;
}

/* 底部按钮 */
.btn-primary,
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
  border: 1px solid transparent;
  cursor: pointer;
  transition: all 0.18s ease;
  white-space: nowrap;
}

.btn-primary {
  background: var(--color-primary);
  color: #fff;
}

.btn-primary:hover:not(:disabled) {
  filter: brightness(1.06);
}

.btn-ghost {
  background: #fff;
  border-color: #e2e8f0;
  color: #475569;
}

.btn-ghost:hover:not(:disabled) {
  border-color: #cbd5e1;
  background: #f8fafc;
}

.btn-primary:disabled,
.btn-ghost:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
</style>
