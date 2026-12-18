<template>
  <Modal :title="title" :model-value="modelValue" width="560px" @update:model-value="handleVisibleChange">
    <div class="approval-body">
      <!-- 单据摘要：按传入顺序展示，空值自动过滤 -->
      <div v-if="infoRows.length" class="approval-summary">
        <div v-for="row in infoRows" :key="row.label" class="summary-row">
          <span class="summary-label">{{ row.label }}</span>
          <span class="summary-value">{{ row.value }}</span>
        </div>
      </div>

      <!-- 审批结果 -->
      <div class="approval-block">
        <label class="approval-label">审批结果 <i class="required">*</i></label>
        <div class="result-options">
          <button type="button" class="result-btn pass" :class="{active: auditStatus === 1}" @click="auditStatus = 1">通过</button>
          <button type="button" class="result-btn reject" :class="{active: auditStatus === 2}" @click="auditStatus = 2">驳回</button>
        </div>
      </div>

      <!-- 审批意见 -->
      <div class="approval-block">
        <label class="approval-label">审批意见 <i v-if="auditStatus === 2" class="required">*</i></label>
        <textarea v-model="auditRemark" class="approval-textarea" rows="4"
                  :placeholder="auditStatus === 2 ? '请填写驳回原因（必填）' : '选填，可填写审批说明'"></textarea>
        <p v-if="remarkError" class="approval-error">{{ remarkError }}</p>
      </div>
    </div>
    <template #footer>
      <button class="approval-btn ghost" :disabled="loading" @click="close">取消</button>
      <button class="approval-btn primary" :disabled="loading" @click="handleSubmit">
        <svg v-if="loading" class="w-4 h-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
        {{ loading ? '提交中' : (auditStatus === 2 ? '确认驳回' : '确认通过') }}
      </button>
    </template>
  </Modal>
</template>

<script setup>
import { computed, ref, watch } from 'vue'

const props = defineProps({
  //弹窗显隐
  modelValue: { type: Boolean, default: false },
  //弹窗标题
  title: { type: String, default: '审批' },
  //单据摘要（如：{'申请单号': 'PR202611290001', '预估金额': '¥ 1,320.00'}）
  info: { type: Object, default: () => ({}) },
  //提交中状态，由父组件控制
  loading: { type: Boolean, default: false }
})

const emit = defineEmits(['update:modelValue', 'submit'])

//审批结果：1 通过 / 2 驳回
const auditStatus = ref(1)

//审批意见
const auditRemark = ref('')

//意见校验提示
const remarkError = ref('')

//摘要行：过滤空值并保留传入顺序
const infoRows = computed(() => Object.entries(props.info || {})
  .filter(([, value]) => value != null && value !== '')
  .map(([label, value]) => ({label, value})))

//每次打开弹窗重置表单，避免残留上次输入
watch(() => props.modelValue, (visible) => {
  if (visible) {
    auditStatus.value = 1
    auditRemark.value = ''
    remarkError.value = ''
  }
})

//关闭弹窗
const close = () => {
  emit('update:modelValue', false)
}

//弹窗显隐交给父组件管理（支持点击遮罩关闭）
const handleVisibleChange = (visible) => {
  emit('update:modelValue', visible)
}

//提交审批：驳回时意见必填，其余校验交给调用方
const handleSubmit = () => {
  if (props.loading) return
  remarkError.value = ''
  if (auditStatus.value === 2 && !auditRemark.value.trim()) {
    remarkError.value = '驳回时必须填写审批意见'
    return
  }
  emit('submit', {auditStatus: auditStatus.value, auditRemark: auditRemark.value.trim()})
}
</script>

<style scoped>
.approval-body {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

/* 单据摘要卡片 */
.approval-summary {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 12px 16px;
  background: #f8fafc;
  border: 1px solid #eef1f5;
  border-radius: 10px;
}

.summary-row {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  font-size: 13px;
}

.summary-label {
  color: #94a3b8;
  flex-shrink: 0;
}

.summary-value {
  color: #1e293b;
  font-weight: 500;
  text-align: right;
  word-break: break-all;
}

.approval-block {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.approval-label {
  font-size: 13px;
  font-weight: 500;
  color: #334155;
}

.required {
  color: #e8746b;
  font-style: normal;
  margin-left: 2px;
}

/* 通过 / 驳回选项 */
.result-options {
  display: flex;
  gap: 10px;
}

.result-btn {
  flex: 1;
  padding: 9px 0;
  border-radius: 9px;
  border: 1px solid #e2e8f0;
  background: #fff;
  font-size: 13px;
  color: #64748b;
  cursor: pointer;
  transition: all 0.15s;
}

.result-btn.pass.active {
  border-color: #26a69a;
  color: #0f766e;
  background: #e4f4f2;
  box-shadow: 0 0 0 3px rgba(38, 166, 154, 0.12);
}

.result-btn.reject.active {
  border-color: #e8746b;
  color: #b91c1c;
  background: #fdf0ef;
  box-shadow: 0 0 0 3px rgba(232, 116, 107, 0.12);
}

.approval-textarea {
  width: 100%;
  border: 1px solid #e2e8f0;
  border-radius: 9px;
  padding: 10px 12px;
  font-size: 13px;
  color: #1e293b;
  resize: vertical;
  outline: none;
  transition: border-color 0.15s;
  box-sizing: border-box;
}

.approval-textarea:focus {
  border-color: var(--color-primary);
}

.approval-error {
  font-size: 12px;
  color: #e8746b;
}

.approval-btn {
  padding: 8px 18px;
  border-radius: 9px;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.15s;
}

.approval-btn.ghost {
  border: 1px solid #e2e8f0;
  background: #fff;
  color: #475569;
}

.approval-btn.primary {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border: 1px solid transparent;
  background: var(--color-primary);
  color: #fff;
}

.approval-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
</style>
