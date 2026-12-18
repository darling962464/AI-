<template>
  <Modal title="采购申请转询价" v-model="visible" width="920px">
    <div v-if="loading" class="loading-box">
      <svg class="w-4 h-4 animate-spin text-[var(--color-primary)]" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
      <span>正在加载采购申请...</span>
    </div>
    <div v-else-if="requirement" class="convert-modal">
      <!-- 申请信息 -->
      <div class="convert-head">
        <div>
          <p class="convert-no">{{ requirement.requirementNo || '-' }}</p>
          <p class="convert-sub">申请部门：{{ requirement.applyDept || '-' }} · 采购员：{{ requirement.buyerName || '-' }} · 预估总金额：¥ {{ formatAmount(requirement.totalAmount) }}</p>
        </div>
        <span class="convert-tag">整单转入</span>
      </div>

      <!-- 询价信息 -->
      <section>
        <div class="form-section-title"><span class="bar"></span>询价信息</div>
        <div class="grid grid-cols-2 gap-4">
          <div>
            <label class="form-label">询价标题 <i>*</i></label>
            <input v-model="form.title" type="text" class="form-input" :class="{ 'is-error': errors.title }" placeholder="请输入询价标题"/>
            <p v-if="errors.title" class="form-error">{{ errors.title }}</p>
          </div>
          <div>
            <label class="form-label">报价截止时间 <i>*</i></label>
            <input v-model="form.deadline" type="datetime-local" class="form-input" :class="{ 'is-error': errors.deadline }"/>
            <p v-if="errors.deadline" class="form-error">{{ errors.deadline }}</p>
          </div>
          <div>
            <label class="form-label">付款条件</label>
            <input v-model="form.paymentTerms" type="text" class="form-input" placeholder="如：月结30天（选填）"/>
          </div>
          <div>
            <label class="form-label">交货要求</label>
            <input v-model="form.deliveryTerms" type="text" class="form-input" placeholder="如：送货至工厂仓库（选填）"/>
          </div>
          <div class="col-span-2">
            <label class="form-label">备注</label>
            <input v-model="form.remark" type="text" class="form-input" placeholder="询价说明（选填）"/>
          </div>
        </div>
      </section>

      <!-- 询价明细（整单带入，只读） -->
      <section>
        <div class="form-section-title">
          <span class="bar"></span>询价明细
          <span class="items-count">按申请明细全额转入，物料与数量不可修改</span>
        </div>
        <div class="items-wrap">
          <table class="items-table">
            <thead>
              <tr>
                <th class="col-material">物料</th>
                <th class="cell-center col-qty">数量</th>
                <th class="cell-center col-date">需求日期</th>
                <th class="col-remark">备注</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in form.items" :key="row.itemId">
                <td>
                  <div class="party-cell">
                    <span class="party-name">{{ row.materialName || '-' }}<span v-if="row.spec" class="material-spec"> / {{ row.spec }}</span></span>
                    <span class="party-code">{{ row.materialCode || '-' }}{{ row.unit ? ' · ' + row.unit : '' }}</span>
                  </div>
                </td>
                <td class="cell-center"><span class="count-chip">{{ formatQuantity(row.quantity) }}</span></td>
                <td class="cell-center"><span class="time-text">{{ row.demandDate || '-' }}</span></td>
                <td><span class="remark-text" :title="row.remark">{{ row.remark || '-' }}</span></td>
              </tr>
              <tr v-if="form.items.length === 0">
                <td colspan="4">
                  <div class="empty-tip">该采购申请暂无明细，无法转询价</div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <p v-if="errors.items" class="form-error">{{ errors.items }}</p>
        <div class="total-bar">
          <span class="total-count">生成后为询价草稿，可到「询价管理」维护邀请供应商后发布</span>
          <span class="total-amount">共 <b>{{ form.items.length }}</b> 项明细</span>
        </div>
      </section>

      <p class="convert-tip">整单全额转入询价；一张采购申请仅可转一次，转换后申请状态变为「已转询价」。</p>
    </div>
    <template #footer>
      <button class="btn-ghost" @click="visible = false">取消</button>
      <button class="btn-primary" :disabled="submitting || loading || !requirement" @click="submitForm">
        <svg v-if="submitting" class="w-4 h-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
        {{ submitting ? '生成中' : '生成询价草稿' }}
      </button>
    </template>
  </Modal>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue'
import {selectRequirementById} from '@/api/srm/purchaseRequirement'
import {convertInquiry} from '@/api/srm/inquiry'
import {ElMessage} from '@/utils/toast'

const props = defineProps({
  //弹窗显隐（v-model）
  modelValue: {type: Boolean, default: false},
  //来源采购申请ID
  requirementId: {type: [Number, String], default: null}
})

const emit = defineEmits(['update:modelValue', 'converted'])

//弹窗显隐双向绑定
const visible = computed({
  get: () => props.modelValue,
  set: (val) => emit('update:modelValue', val)
})

//数据加载与提交状态
const loading = ref(false)
const submitting = ref(false)

//来源采购申请详情（含明细）
const requirement = ref(null)

//询价表单：头信息 + 只读明细
const form = reactive({
  title: '',
  deadline: '',
  paymentTerms: '',
  deliveryTerms: '',
  remark: '',
  items: []
})

//校验提示
const errors = reactive({
  title: '',
  deadline: '',
  items: ''
})

//金额展示：保留2位小数
const formatAmount = (value) => {
  if (value == null || value === '') return '0.00'
  const num = Number(value)
  return Number.isNaN(num) ? '0.00' : num.toFixed(2)
}

//数量展示：去掉多余的0
const formatQuantity = (value) => {
  if (value == null || value === '') return '-'
  const num = Number(value)
  return Number.isNaN(num) ? '-' : String(parseFloat(num.toFixed(4)))
}

//datetime-local 输入值（yyyy-MM-ddTHH:mm）转后端时间格式（yyyy-MM-dd HH:mm:ss）
const toBackendDatetime = (value) => {
  if (!value) return ''
  const normalized = value.replace(' ', 'T').replace('T', ' ')
  return normalized.length === 16 ? normalized + ':00' : normalized
}

//默认报价截止时间：次日 18:00
const defaultDeadline = () => {
  const date = new Date()
  date.setDate(date.getDate() + 1)
  const pad = (num) => String(num).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T18:00`
}

//加载采购申请详情并整单带入明细
const load = () => {
  loading.value = true
  requirement.value = null
  Object.assign(errors, {title: '', deadline: '', items: ''})
  selectRequirementById(props.requirementId).then(res => {
    const data = res.data || {}
    requirement.value = data
    //询价头信息默认值
    form.title = data.requirementNo ? data.requirementNo + ' 询价' : ''
    form.deadline = defaultDeadline()
    form.paymentTerms = ''
    form.deliveryTerms = ''
    form.remark = ''
    //明细整单只读展示，数量与日期完全取申请明细
    form.items = (data.items || []).map(item => ({
      itemId: item.itemId,
      materialCode: item.materialCode || '',
      materialName: item.materialName || '',
      spec: item.spec || '',
      unit: item.unit || '',
      quantity: item.quantity,
      demandDate: item.demandDate || '',
      remark: item.remark || ''
    }))
  }).catch(() => {}).finally(() => {
    loading.value = false
  })
}

//打开弹窗时加载数据
watch(() => props.modelValue, (open) => {
  if (open && props.requirementId != null) {
    load()
  }
})

//弹窗已打开时切换来源申请重新加载
watch(() => props.requirementId, (id) => {
  if (props.modelValue && id != null) {
    load()
  }
})

//表单校验（与后端规则保持一致）
const validateForm = () => {
  Object.assign(errors, {title: '', deadline: '', items: ''})
  let valid = true
  if (!form.title.trim()) {
    errors.title = '请输入询价标题'
    valid = false
  }
  if (!form.deadline) {
    errors.deadline = '请选择报价截止时间'
    valid = false
  } else if (new Date(form.deadline).getTime() <= Date.now()) {
    errors.deadline = '报价截止时间必须晚于当前时间'
    valid = false
  }
  if (form.items.length === 0) {
    errors.items = '该采购申请暂无明细，无法转询价'
    valid = false
  }
  return valid
}

//提交：整单生成询价草稿
const submitForm = () => {
  if (!validateForm() || submitting.value) return
  const payload = {
    requirementId: requirement.value.requirementId,
    title: form.title.trim(),
    deadline: toBackendDatetime(form.deadline),
    paymentTerms: form.paymentTerms ? form.paymentTerms.trim() : '',
    deliveryTerms: form.deliveryTerms ? form.deliveryTerms.trim() : '',
    remark: form.remark ? form.remark.trim() : ''
  }
  submitting.value = true
  convertInquiry(payload).then(res => {
    ElMessage.success(`已生成询价单草稿${res.inquiryNo ? ' ' + res.inquiryNo : ''}，请到询价管理维护邀请供应商`)
    visible.value = false
    emit('converted')
  }).catch(() => {}).finally(() => {
    submitting.value = false
  })
}
</script>

<style scoped>
.loading-box {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 40px 0;
  font-size: 13px;
  color: #64748b;
}

.convert-modal {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.convert-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 16px;
  background: #f8fafc;
  border: 1px solid #f1f5f9;
  border-radius: 10px;
}

.convert-no {
  font-size: 15px;
  font-weight: 700;
  color: #0f172a;
}

.convert-sub {
  margin-top: 4px;
  font-size: 12px;
  color: #94a3b8;
}

.convert-tag {
  flex-shrink: 0;
  padding: 4px 10px;
  font-size: 12px;
  font-weight: 600;
  color: var(--color-primary);
  background: var(--color-primary-bg, #f0f7ff);
  border-radius: 999px;
}

.form-section-title {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 12px;
  font-size: 13px;
  font-weight: 700;
  color: #334155;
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

.form-input.is-error {
  border-color: #f87171;
}

.form-error {
  margin-top: 5px;
  font-size: 11px;
  color: #dc2626;
}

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

.items-table th.cell-center,
.items-table td.cell-center {
  text-align: center;
}

.col-material {
  width: 260px;
}

.col-qty {
  width: 110px;
}

.col-date {
  width: 118px;
}

.party-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.party-name {
  font-weight: 600;
  color: #1e293b;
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
  display: inline-block;
  padding: 2px 8px;
  font-size: 12px;
  color: #475569;
  background: #f1f5f9;
  border-radius: 999px;
}

.time-text {
  font-size: 12px;
  color: #64748b;
}

.remark-text {
  display: inline-block;
  max-width: 180px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
  color: #94a3b8;
}

.empty-tip {
  padding: 24px 0;
  font-size: 12px;
  color: #94a3b8;
  text-align: center;
}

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
  font-size: 13px;
  color: #475569;
}

.total-amount b {
  margin-left: 4px;
  font-size: 16px;
  color: #0f172a;
  font-variant-numeric: tabular-nums;
}

.convert-tip {
  font-size: 12px;
  color: #94a3b8;
}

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
  color: #475569;
  border-color: #e2e8f0;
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
