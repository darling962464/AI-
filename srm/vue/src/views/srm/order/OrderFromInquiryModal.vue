<template>
  <Modal title="生成订单草稿" v-model="visible" width="720px">
    <div v-if="loading" class="loading-box">
      <svg class="w-4 h-4 animate-spin text-[var(--color-primary)]" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
      <span>正在加载定标结果...</span>
    </div>
    <div v-else class="order-modal">
      <!-- 询价抬头 -->
      <div class="order-head">
        <div>
          <p class="order-no">{{ inquiry.inquiryNo || '-' }}</p>
          <p class="order-sub">{{ inquiry.title || '-' }}</p>
        </div>
        <span class="order-tag">已定标</span>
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

      <!-- 订单信息 -->
      <section>
        <div class="form-section-title"><span class="bar"></span>订单信息</div>
        <div class="form-grid">
          <div>
            <label class="form-label">交货地址</label>
            <input v-model="form.deliveryAddress" type="text" class="form-input" placeholder="如：一号仓库（选填）"/>
          </div>
          <div>
            <label class="form-label">付款条件</label>
            <input v-model="form.paymentTerms" type="text" class="form-input" placeholder="默认沿用询价付款条件"/>
          </div>
          <div class="col-span-2">
            <label class="form-label">备注</label>
            <input v-model="form.remark" type="text" class="form-input" placeholder="订单说明等（选填）"/>
          </div>
        </div>
      </section>

      <p class="order-tip">订单明细将按中标报价的物料、单价、税率与询价数量带入；生成后为草稿状态，可在「订单台账」中继续编辑；同一询价单仅允许生成一份订单。</p>
    </div>
    <template #footer>
      <button class="btn-ghost" :disabled="submitting" @click="visible = false">取消</button>
      <button class="btn-primary" :disabled="submitting || loading" @click="submitOrder">
        <svg v-if="submitting" class="w-4 h-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
        {{ submitting ? '生成中' : '生成订单草稿' }}
      </button>
    </template>
  </Modal>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue'
import {selectInquiryById} from '@/api/srm/inquiry'
import {convertOrder} from '@/api/srm/order'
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

//订单表单
const form = reactive({
  deliveryAddress: '',
  paymentTerms: '',
  remark: ''
})

//金额展示：保留 2 位
const formatAmount = (value) => {
  if (value == null || value === '') return '0.00'
  const num = Number(value)
  return Number.isNaN(num) ? '0.00' : num.toFixed(2)
}

//重置表单：付款条件默认沿用询价单
const resetForm = (data) => {
  form.deliveryAddress = ''
  form.paymentTerms = (data && data.paymentTerms) || ''
  form.remark = ''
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

//提交生成订单草稿
const submitOrder = () => {
  if (submitting.value) return
  const inquiryId = inquiry.value.inquiryId || (props.inquiry && props.inquiry.inquiryId)
  if (!inquiryId) {
    ElMessage.warning('询价单信息缺失，请刷新后重试')
    return
  }
  submitting.value = true
  convertOrder({
    sourceInquiryId: inquiryId,
    deliveryAddress: form.deliveryAddress,
    paymentTerms: form.paymentTerms,
    remark: form.remark
  }).then(res => {
    const orderNo = res.data && res.data.orderNo ? res.data.orderNo : ''
    ElMessage.success(orderNo ? '订单草稿已生成：' + orderNo : '订单草稿已生成')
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
.order-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 14px;
  margin-bottom: 16px;
  border-bottom: 1px solid #f1f5f9;
}

.order-no {
  font-size: 16px;
  font-weight: 700;
  color: #0f172a;
}

.order-sub {
  margin-top: 4px;
  font-size: 12px;
  color: #94a3b8;
}

.order-tag {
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
.order-tip {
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
