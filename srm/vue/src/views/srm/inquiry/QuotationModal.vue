<template>
  <Modal title="代录报价" v-model="visible" width="980px">
    <div v-if="loading" class="loading-box">
      <svg class="w-4 h-4 animate-spin text-[var(--color-primary)]" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
      <span>正在加载报价数据...</span>
    </div>
    <div v-else-if="inquiry" class="quotation-modal">
      <!-- 询价单信息 -->
      <div class="quote-head">
        <div>
          <p class="quote-no">{{ inquiry.inquiryNo || '-' }}</p>
          <p class="quote-sub">
            报价截止时间：{{ inquiry.deadline || '-' }}
            <template v-if="form.quotationNo"> · 报价单号：{{ form.quotationNo }}</template>
          </p>
        </div>
        <span v-if="isExpired" class="expired-tag">报价已截止</span>
        <span v-else class="quoting-tag">报价进行中</span>
      </div>

      <!-- 报价信息 -->
      <section>
        <div class="form-section-title"><span class="bar"></span>报价信息</div>
        <div class="form-grid">
          <div>
            <label class="form-label">供应商 <i>*</i></label>
            <Select v-model="activeSupplierId" :options="supplierOptions" placeholder="选择受邀供应商" searchable search-placeholder="输入名称/编码搜索"/>
          </div>
          <div>
            <label class="form-label">报价来源 <i>*</i></label>
            <Select v-model="form.quoteSource" :options="sourceOptions" placeholder="选择报价来源"/>
            <p v-if="errors.quoteSource" class="form-error">{{ errors.quoteSource }}</p>
          </div>
          <div>
            <label class="form-label">付款条件</label>
            <input v-model="form.paymentTerms" type="text" class="form-input" :disabled="isExpired" placeholder="如：月结30天（选填）"/>
          </div>
          <div>
            <label class="form-label">报价有效期</label>
            <input v-model="form.validUntil" type="date" class="form-input" :disabled="isExpired"/>
          </div>
          <div class="col-span-2">
            <label class="form-label">备注</label>
            <input v-model="form.remark" type="text" class="form-input" :disabled="isExpired" placeholder="报价说明（选填）"/>
          </div>
        </div>
      </section>

      <!-- 报价明细 -->
      <section>
        <div class="form-section-title">
          <span class="bar"></span>报价明细
          <span class="items-count">共 {{ form.items.length }} 项，填写含税单价的明细才会提交</span>
        </div>
        <div class="items-wrap">
          <table class="items-table">
            <thead>
              <tr>
                <th class="col-material">物料</th>
                <th class="cell-center col-qty">数量</th>
                <th class="cell-center col-price">含税单价</th>
                <th class="cell-center col-tax">税率(%)</th>
                <th class="cell-center col-days">交期(天)</th>
                <th class="cell-right col-amount">行金额</th>
                <th class="col-remark">备注</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(row, index) in form.items" :key="row.inquiryItemId">
                <td>
                  <div class="party-cell">
                    <span class="party-name">{{ row.materialName }} <span v-if="row.spec" class="material-spec">/ {{ row.spec }}</span></span>
                    <span class="party-code">{{ row.materialCode }}{{ row.unit ? ' · ' + row.unit : '' }}</span>
                  </div>
                </td>
                <td class="cell-center"><span class="count-chip">{{ formatQuantity(row.quantity) }}</span></td>
                <td class="cell-center">
                  <input v-model="row.price" type="number" min="0" step="0.0001" class="form-input cell-input" :disabled="isExpired" placeholder="0.0000"/>
                </td>
                <td class="cell-center">
                  <input v-model="row.taxRate" type="number" min="0" step="0.01" class="form-input cell-input" :disabled="isExpired" placeholder="13"/>
                </td>
                <td class="cell-center">
                  <input v-model="row.deliveryDays" type="number" min="1" step="1" class="form-input cell-input" :disabled="isExpired" placeholder="15"/>
                </td>
                <td class="cell-right"><span class="amount-text">{{ rowAmount(row) ? '¥ ' + rowAmount(row) : '-' }}</span></td>
                <td>
                  <input v-model="row.remark" type="text" class="form-input cell-input" :disabled="isExpired" placeholder="选填"/>
                </td>
              </tr>
              <tr v-if="!form.items.length">
                <td colspan="7">
                  <div class="empty-tip">该询价单暂无明细，无法录入报价</div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <p v-if="errors.items" class="form-error">{{ errors.items }}</p>
        <div class="total-bar">
          <span class="total-count">报价总额（含税，保存后由后端按数量 × 单价复核）</span>
          <span class="total-amount">¥ {{ totalAmount }}</span>
        </div>
      </section>

      <p v-if="isExpired" class="expired-tip">报价截止时间已过，录入已锁定，仅可查看已保存的报价。</p>
      <p v-else class="invite-tip">报价截止后系统自动锁定录入；报价可覆盖保存，代录来源须如实标注。</p>
    </div>
    <template #footer>
      <button class="btn-ghost" @click="visible = false">取消</button>
      <button class="btn-primary" :disabled="submitting || loading || isExpired || !inquiry" @click="submitSave">
        <svg v-if="submitting" class="w-4 h-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
        {{ submitting ? '保存中' : '保存报价' }}
      </button>
    </template>
  </Modal>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue'
import {saveQuotation, selectQuotationList} from '@/api/srm/quotation'
import {selectInquirySupplierList} from '@/api/srm/inquiry'
import {ElMessage} from '@/utils/toast'

const props = defineProps({
  //弹窗显隐（v-model）
  modelValue: {type: Boolean, default: false},
  //询价单详情（含明细，父页面查询后传入）
  inquiry: {type: Object, default: () => ({})},
  //物料下拉数据源（用于带出默认税率）
  materialRows: {type: Array, default: () => []}
})

const emit = defineEmits(['update:modelValue', 'saved'])

//弹窗显隐双向绑定
const visible = computed({
  get: () => props.modelValue,
  set: (val) => emit('update:modelValue', val)
})

//数据加载与保存状态
const loading = ref(false)
const submitting = ref(false)

//受邀供应商与已有报价
const suppliers = ref([])
const quotations = ref([])

//当前选中的供应商ID
const activeSupplierId = ref(null)

//报价表单
const form = reactive({
  quotationId: null,
  quotationNo: '',
  supplierId: null,
  quoteSource: 'PHONE',
  paymentTerms: '',
  validUntil: '',
  remark: '',
  items: []
})

//校验提示
const errors = reactive({
  quoteSource: '',
  items: ''
})

//报价来源选项（与后端枚举一致）
const sourceOptions = [
  {label: '电话', value: 'PHONE'},
  {label: '邮件', value: 'EMAIL'},
  {label: '现场', value: 'ONSITE'}
]

//供应商下拉选项：名称/编码 + 报价状态
const supplierOptions = computed(() => suppliers.value.map(s => ({
  label: s.supplierName + ' / ' + s.supplierCode + (s.quoted ? '（已报价）' : '（未报价）'),
  value: s.supplierId
})))

//已有报价按供应商ID建立索引
const quotationMap = computed(() => {
  const map = {}
  quotations.value.forEach(q => { map[q.supplierId] = q })
  return map
})

//报价是否已截止（截止时间早于或等于当前时间）
const isExpired = computed(() => {
  if (!props.inquiry || !props.inquiry.deadline) return false
  //后端时间格式 yyyy-MM-dd HH:mm:ss 转标准时间格式
  return new Date(String(props.inquiry.deadline).replace(' ', 'T')).getTime() <= Date.now()
})

//报价总额（前端仅展示，保存后由后端复核）
const totalAmount = computed(() => {
  const sum = form.items.reduce((acc, row) => {
    const price = Number(row.price)
    //未填单价或单价非法的行不计入
    if (row.price === '' || row.price == null || Number.isNaN(price) || price <= 0) return acc
    //行金额 = 数量 × 含税单价
    return acc + Number(row.quantity) * price
  }, 0)
  return sum.toFixed(2)
})

//按物料ID取默认税率，用于报价明细初始值
const defaultTaxRate = (materialId) => {
  const hit = props.materialRows.find(m => m.materialId === materialId)
  if (hit && hit.defaultTaxRate != null) return Number(hit.defaultTaxRate)
  return ''
}

//数量展示：去掉多余的 0
const formatQuantity = (value) => {
  if (value == null || value === '') return '-'
  const num = Number(value)
  return Number.isNaN(num) ? '-' : String(parseFloat(num.toFixed(4)))
}

//行金额展示：数量 × 含税单价，保留2位
const rowAmount = (row) => {
  const price = Number(row.price)
  if (row.price === '' || row.price == null || Number.isNaN(price) || price <= 0) return ''
  return (Number(row.quantity) * price).toFixed(2)
}

//按供应商回填报价表单：已有报价回填，未报价新建空表单
const applySupplier = (supplierId) => {
  //按供应商ID查找已有报价
  const hit = quotationMap.value[supplierId]
  Object.assign(form, {
    quotationId: hit ? hit.quotationId : null,
    quotationNo: hit ? hit.quotationNo : '',
    supplierId,
    quoteSource: hit ? (hit.quoteSource || 'PHONE') : 'PHONE',
    paymentTerms: hit ? (hit.paymentTerms || '') : (props.inquiry.paymentTerms || ''),
    validUntil: hit ? (hit.validUntil || '') : '',
    remark: hit ? (hit.remark || '') : '',
    items: (props.inquiry.items || []).map(item => {
      //按询价明细ID匹配已报价明细
      const quoted = hit && hit.items ? hit.items.find(qi => qi.inquiryItemId === item.itemId) : null
      return {
        inquiryItemId: item.itemId,
        materialName: item.materialName,
        materialCode: item.materialCode,
        spec: item.spec,
        unit: item.unit,
        quantity: Number(item.quantity),
        price: quoted ? Number(quoted.price) : '',
        taxRate: quoted ? Number(quoted.taxRate) : defaultTaxRate(item.materialId),
        deliveryDays: quoted ? quoted.deliveryDays : '',
        remark: quoted ? (quoted.remark || '') : ''
      }
    })
  })
  //切换供应商时清空校验提示
  Object.assign(errors, {quoteSource: '', items: ''})
}

//加载受邀供应商与已有报价
const loadData = () => {
  const inquiryId = props.inquiry && props.inquiry.inquiryId
  if (!inquiryId) return
  loading.value = true
  Promise.all([selectInquirySupplierList(inquiryId), selectQuotationList(inquiryId)]).then(([supplierRes, quotationRes]) => {
    suppliers.value = supplierRes.data || []
    quotations.value = quotationRes.data || []
    //默认选中第一家受邀供应商
    if (suppliers.value.length > 0) {
      activeSupplierId.value = suppliers.value[0].supplierId
      applySupplier(suppliers.value[0].supplierId)
    } else {
      activeSupplierId.value = null
      Object.assign(form, {
        quotationId: null,
        quotationNo: '',
        supplierId: null,
        quoteSource: 'PHONE',
        paymentTerms: '',
        validUntil: '',
        remark: '',
        items: []
      })
    }
  }).catch(() => {}).finally(() => { loading.value = false })
}

//打开弹窗时加载数据
watch(() => props.modelValue, (val) => {
  if (val) {
    Object.assign(errors, {quoteSource: '', items: ''})
    loadData()
  }
})

//切换供应商时回填表单
watch(activeSupplierId, (val) => {
  if (val == null) return
  applySupplier(val)
})

//保存报价：校验通过后提交，仅提交填写了单价的明细
const submitSave = () => {
  //防止重复提交
  if (submitting.value || isExpired.value) return
  //重置校验提示
  Object.assign(errors, {quoteSource: '', items: ''})
  //报价来源必填
  if (!form.quoteSource) {
    errors.quoteSource = '请选择报价来源'
    return
  }
  //没有选中供应商时不允许保存
  if (!form.supplierId) {
    ElMessage.warning('请选择报价供应商')
    return
  }
  //组装提交明细（未填单价的明细视为不报价，不提交）
  const payloadItems = []
  for (let i = 0; i < form.items.length; i++) {
    const row = form.items[i]
    //跳过未填写单价的行
    if (row.price === '' || row.price == null) continue
    //含税单价必须大于 0
    const price = Number(row.price)
    if (Number.isNaN(price) || price <= 0) {
      errors.items = `第 ${i + 1} 行：含税单价必须大于 0`
      return
    }
    //税率必填且不能小于 0
    if (row.taxRate === '' || row.taxRate == null || Number(row.taxRate) < 0) {
      errors.items = `第 ${i + 1} 行：请填写税率（不小于 0）`
      return
    }
    //承诺交期必填且必须大于 0
    if (row.deliveryDays === '' || row.deliveryDays == null || Number(row.deliveryDays) <= 0) {
      errors.items = `第 ${i + 1} 行：请填写承诺交期（大于 0）`
      return
    }
    payloadItems.push({
      inquiryItemId: row.inquiryItemId,
      price,
      taxRate: Number(row.taxRate),
      deliveryDays: Number(row.deliveryDays),
      remark: row.remark ? row.remark.trim() : ''
    })
  }
  //至少填写一条报价明细
  if (payloadItems.length === 0) {
    ElMessage.warning('请至少填写一条报价明细')
    return
  }
  //提交参数
  const payload = {
    inquiryId: props.inquiry.inquiryId,
    supplierId: form.supplierId,
    quoteSource: form.quoteSource,
    paymentTerms: form.paymentTerms ? form.paymentTerms.trim() : '',
    validUntil: form.validUntil || null,
    remark: form.remark ? form.remark.trim() : '',
    items: payloadItems
  }
  submitting.value = true
  saveQuotation(payload).then(() => {
    ElMessage.success('报价保存成功')
    emit('saved')
    visible.value = false
  }).catch(() => {}).finally(() => { submitting.value = false })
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

/* 询价抬头 */
.quote-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 14px;
  margin-bottom: 16px;
  border-bottom: 1px solid #f1f5f9;
}

.quote-no {
  font-size: 16px;
  font-weight: 700;
  color: #0f172a;
}

.quote-sub {
  margin-top: 4px;
  font-size: 12px;
  color: #94a3b8;
}

.expired-tag,
.quoting-tag {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 10px;
  font-size: 12px;
  font-weight: 600;
  border-radius: 999px;
  white-space: nowrap;
}

.expired-tag {
  color: #b91c1c;
  background: #fef2f2;
}

.quoting-tag {
  color: #0f766e;
  background: #e4f4f2;
}

/* 表单 */
.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px 18px;
}

.form-grid .col-span-2 {
  grid-column: span 2;
}

.form-section-title {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 14px;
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

.form-input:disabled {
  background: #f8fafc;
  color: #94a3b8;
  cursor: not-allowed;
}

.form-error {
  margin-top: 5px;
  font-size: 11px;
  color: #dc2626;
}

/* 明细表格 */
.items-wrap {
  border: 1px solid #eef1f5;
  border-radius: 10px;
  overflow: hidden;
}

.items-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.items-table thead th:first-child {
  border-top-left-radius: 10px;
}

.items-table thead th:last-child {
  border-top-right-radius: 10px;
}

.items-table th {
  padding: 10px 12px;
  font-size: 12px;
  font-weight: 600;
  color: #64748b;
  text-align: left;
  background: #f8fafc;
  border-bottom: 1px solid #f1f5f9;
  white-space: nowrap;
}

.items-table td {
  padding: 8px 10px;
  border-bottom: 1px solid #f5f7fa;
  vertical-align: middle;
}

.items-table tbody tr:last-child td {
  border-bottom: none;
}

.items-table th.cell-right,
.items-table td.cell-right {
  text-align: right;
}

.items-table th.cell-center,
.items-table td.cell-center {
  text-align: center;
}

.col-material {
  width: 220px;
}

.col-qty {
  width: 84px;
}

.col-price {
  width: 112px;
}

.col-tax {
  width: 88px;
}

.col-days {
  width: 88px;
}

.col-amount {
  width: 110px;
}

.col-remark {
  width: 150px;
}

.cell-input {
  padding: 7px 9px;
  font-size: 12px;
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

.material-spec {
  font-weight: 400;
  color: #94a3b8;
}

.party-code {
  font-size: 11px;
  color: #94a3b8;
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

.amount-text {
  font-size: 12px;
  font-weight: 600;
  color: #0f172a;
  font-variant-numeric: tabular-nums;
}

.empty-tip {
  padding: 20px 0;
  text-align: center;
  font-size: 12px;
  color: #94a3b8;
}

/* 合计栏 */
.total-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 12px;
  padding: 10px 14px;
  background: #f8fafc;
  border: 1px solid #f1f5f9;
  border-radius: 10px;
}

.total-count {
  font-size: 12px;
  color: #64748b;
}

.total-amount {
  font-size: 15px;
  font-weight: 700;
  color: #0f172a;
  font-variant-numeric: tabular-nums;
}

/* 提示 */
.expired-tip {
  margin-top: 12px;
  font-size: 12px;
  color: #b91c1c;
}

.invite-tip {
  margin-top: 12px;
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
