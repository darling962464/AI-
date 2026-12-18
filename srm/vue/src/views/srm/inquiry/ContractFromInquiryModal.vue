<template>
  <Modal title="生成合同草稿" v-model="visible" width="760px">
    <div v-if="loading" class="loading-box">
      <svg class="w-4 h-4 animate-spin text-[var(--color-primary)]" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
      <span>正在加载定标结果...</span>
    </div>
    <div v-else class="contract-modal">
      <!-- 询价抬头 -->
      <div class="contract-head">
        <div>
          <p class="contract-no">{{ inquiry.inquiryNo || '-' }}</p>
          <p class="contract-sub">{{ inquiry.title || '-' }}</p>
        </div>
        <span class="contract-tag">已定标</span>
      </div>

      <!-- 中标信息（只读） -->
      <section>
        <div class="form-section-title"><span class="bar"></span>中标信息</div>
        <div class="form-grid">
          <div>
            <label class="form-label">中标供应商</label>
            <p class="readonly-value">{{ inquiry.awardSupplierName || '-' }}</p>
          </div>
          <div>
            <label class="form-label">中标编码</label>
            <p class="readonly-value">{{ inquiry.awardSupplierCode || '-' }}</p>
          </div>
          <div>
            <label class="form-label">中标金额（含税）</label>
            <p class="readonly-amount">¥ {{ formatAmount(inquiry.awardTotalAmount) }}</p>
          </div>
          <div>
            <label class="form-label">定标时间</label>
            <p class="readonly-value">{{ inquiry.awardTime || '-' }}</p>
          </div>
          <div class="col-span-2">
            <label class="form-label">定标理由</label>
            <p class="readonly-value">{{ inquiry.awardReason || '-' }}</p>
          </div>
        </div>
      </section>

      <!-- 合同信息 -->
      <section>
        <div class="form-section-title"><span class="bar"></span>合同信息</div>
        <div class="form-grid">
          <div class="col-span-2">
            <label class="form-label">合同名称 <i>*</i></label>
            <input v-model="form.contractName" type="text" class="form-input" :class="{ 'is-error': errors.contractName }" placeholder="请输入合同名称"/>
            <p v-if="errors.contractName" class="form-error">{{ errors.contractName }}</p>
          </div>
          <div>
            <label class="form-label">合同金额（含税） <i>*</i></label>
            <input v-model="form.amount" type="number" min="0" step="0.01" class="form-input" :class="{ 'is-error': errors.amount }" placeholder="0.00"/>
            <p v-if="errors.amount" class="form-error">{{ errors.amount }}</p>
          </div>
          <div>
            <label class="form-label">付款条款</label>
            <input v-model="form.paymentTerms" type="text" class="form-input" placeholder="如：月结 30 天（选填）"/>
          </div>
          <div>
            <label class="form-label">生效日期 <i>*</i></label>
            <input v-model="form.effectiveDate" type="date" class="form-input" :class="{ 'is-error': errors.effectiveDate }"/>
            <p v-if="errors.effectiveDate" class="form-error">{{ errors.effectiveDate }}</p>
          </div>
          <div>
            <label class="form-label">到期日期 <i>*</i></label>
            <input v-model="form.expireDate" type="date" class="form-input" :class="{ 'is-error': errors.expireDate }"/>
            <p v-if="errors.expireDate" class="form-error">{{ errors.expireDate }}</p>
          </div>
        </div>
      </section>

      <!-- 合同文本与备注 -->
      <section>
        <div class="form-section-title"><span class="bar"></span>合同文本与备注</div>
        <FileUpload v-model="form.contractFile" :limit="1"/>
        <div class="mt-4">
          <label class="form-label">备注</label>
          <input v-model="form.remark" type="text" class="form-input" placeholder="合同说明等（选填）"/>
        </div>
      </section>

      <p class="contract-tip">生成后为草稿状态，可在「合同台账」中继续编辑；同一询价单仅允许生成一份合同。</p>
    </div>
    <template #footer>
      <button class="btn-ghost" :disabled="submitting" @click="visible = false">取消</button>
      <button class="btn-primary" :disabled="submitting || loading" @click="submitContract">
        <svg v-if="submitting" class="w-4 h-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
        {{ submitting ? '生成中' : '生成合同草稿' }}
      </button>
    </template>
  </Modal>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue'
import {selectInquiryById} from '@/api/srm/inquiry'
import {convertContract} from '@/api/srm/contract'
import {ElMessage} from '@/utils/toast'

const props = defineProps({
  //弹窗显隐（v-model）
  modelValue: {type: Boolean, default: false},
  //询价单（列表行即可，弹窗内按 inquiryId 加载最新定标结果）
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
//询价单详情（含中标结果）
const inquiry = ref({})

//合同表单
const form = reactive({
  contractName: '',
  amount: '',
  paymentTerms: '',
  effectiveDate: '',
  expireDate: '',
  contractFile: '',
  remark: ''
})

//校验提示
const errors = reactive({
  contractName: '',
  amount: '',
  effectiveDate: '',
  expireDate: ''
})

//金额展示：保留 2 位
const formatAmount = (value) => {
  if (value == null || value === '') return '0.00'
  const num = Number(value)
  return Number.isNaN(num) ? '0.00' : num.toFixed(2)
}

//日期格式化为 yyyy-MM-dd
const toDateText = (date) => {
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return date.getFullYear() + '-' + month + '-' + day
}

//今天（合同默认生效日期）
const todayText = () => toDateText(new Date())

//一年后（合同默认到期日期）
const oneYearLaterText = () => {
  const date = new Date()
  date.setFullYear(date.getFullYear() + 1)
  return toDateText(date)
}

//重置表单：按定标结果回填默认值
const resetForm = (data) => {
  form.contractName = (data.title || '') + '采购合同'
  form.amount = data.awardTotalAmount != null ? data.awardTotalAmount : ''
  form.paymentTerms = data.paymentTerms || ''
  form.effectiveDate = todayText()
  form.expireDate = oneYearLaterText()
  form.contractFile = ''
  form.remark = ''
  Object.assign(errors, {contractName: '', amount: '', effectiveDate: '', expireDate: ''})
}

//加载询价单详情（取最新定标结果）
const loadInquiry = () => {
  const inquiryId = props.inquiry && props.inquiry.inquiryId
  if (!inquiryId) return
  loading.value = true
  selectInquiryById(inquiryId).then(res => {
    inquiry.value = res.data || {}
    resetForm(inquiry.value)
  }).catch(() => {}).finally(() => { loading.value = false })
}

//打开弹窗时重新加载，避免使用列表中的旧数据
watch(() => props.modelValue, (val) => {
  if (val) {
    inquiry.value = {}
    resetForm(props.inquiry || {})
    loadInquiry()
  }
})

//表单校验
const validateForm = () => {
  Object.assign(errors, {contractName: '', amount: '', effectiveDate: '', expireDate: ''})
  if (!form.contractName.trim()) errors.contractName = '请输入合同名称'
  if (form.amount === '' || form.amount === null) {
    errors.amount = '请输入合同金额'
  } else if (Number(form.amount) < 0) {
    errors.amount = '合同金额不能为负数'
  }
  if (!form.effectiveDate) errors.effectiveDate = '请选择生效日期'
  if (!form.expireDate) {
    errors.expireDate = '请选择到期日期'
  } else if (form.effectiveDate && form.expireDate < form.effectiveDate) {``````````````````````````````````````````````````````````````````
    errors.expireDate = '到期日期不能早于生效日期'
  }
  return !Object.values(errors).some(Boolean)
}

//提交生成合同草稿
const submitContract = () => {
  if (submitting.value) return
  if (!validateForm()) return
  const inquiryId = inquiry.value.inquiryId || (props.inquiry && props.inquiry.inquiryId)
  if (!inquiryId) {
    ElMessage.warning('询价单信息缺失，请刷新后重试')
    return
  }
  submitting.value = true
  convertContract({
    inquiryId,
    contractName: form.contractName.trim(),
    amount: form.amount,
    paymentTerms: form.paymentTerms,
    effectiveDate: form.effectiveDate,
    expireDate: form.expireDate,
    contractFile: form.contractFile,
    remark: form.remark
  }).then(res => {
    const contractNo = res.data && res.data.contractNo ? res.data.contractNo : ''
    ElMessage.success(contractNo ? '合同草稿已生成：' + contractNo : '合同草稿已生成')
    visible.value = false
    emit('saved')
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

/* 抬头 */
.contract-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 14px;
  margin-bottom: 16px;
  border-bottom: 1px solid #f1f5f9;
}

.contract-no {
  font-size: 16px;
  font-weight: 700;
  color: #0f172a;
}

.contract-sub {
  margin-top: 4px;
  font-size: 12px;
  color: #94a3b8;
}

.contract-tag {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 10px;
  font-size: 12px;
  font-weight: 600;
  color: #047857;
  background: #ecfdf5;
  border-radius: 999px;
  white-space: nowrap;
}

/* 区块标题 */
.form-section-title {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 16px;
  margin-bottom: 12px;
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

/* 表单栅格 */
.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px 18px;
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
  box-sizing: border-box;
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

/* 只读展示 */
.readonly-value {
  font-size: 13px;
  color: #1e293b;
  word-break: break-all;
}

.readonly-amount {
  font-size: 15px;
  font-weight: 700;
  color: #b45309;
  font-variant-numeric: tabular-nums;
}

/* 底部提示 */
.contract-tip {
  margin-top: 14px;
  padding: 10px 12px;
  font-size: 12px;
  line-height: 1.6;
  color: #b45309;
  background: #fffbeb;
  border: 1px solid #fef3c7;
  border-radius: 8px;
}

/* 按钮 */
.btn-primary,
.btn-ghost {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  height: 36px;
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

.btn-ghost {
  background: #fff;
  border-color: #e2e8f0;
  color: #475569;
}

.btn-primary:disabled,
.btn-ghost:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
</style>
