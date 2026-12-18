<template>
  <div class="app-container receipt-page">
    <!-- 查询条件 -->
    <section class="panel filter-panel">
      <div class="filter-grid">
        <div class="field">
          <label class="field-label">收货单号</label>
          <input v-model="query.receiptNo" type="text" class="form-input" placeholder="输入收货单号搜索" @keyup.enter="handleQuery"/>
        </div>
        <div class="field">
          <label class="field-label">订单号</label>
          <input v-model="query.orderNo" type="text" class="form-input" placeholder="输入订单号搜索" @keyup.enter="handleQuery"/>
        </div>
        <div class="field">
          <label class="field-label">供应商</label>
          <input v-model="query.supplierName" type="text" class="form-input" placeholder="输入供应商名称搜索" @keyup.enter="handleQuery"/>
        </div>
        <div class="field field-date">
          <label class="field-label">到货日期</label>
          <div class="date-range">
            <input v-model="query.receiveDateFrom" type="date" class="form-input"/>
            <span class="date-sep">至</span>
            <input v-model="query.receiveDateTo" type="date" class="form-input"/>
          </div>
        </div>
        <!-- 操作按钮 -->
        <div class="filter-actions">
          <button class="btn-primary" :disabled="loading" @click="handleQuery">
            <svg v-if="loading" class="w-4 h-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
            <svg v-else class="w-4 h-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.3" stroke-linecap="round"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
            {{ loading ? '查询中' : '查询' }}
          </button>
          <button class="btn-ghost" :disabled="loading" @click="resetQuery">
            <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.3" stroke-linecap="round"><polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>
            重置
          </button>
        </div>
      </div>
    </section>

    <!-- 收货列表 -->
    <section class="panel table-panel">
      <div class="table-head">
        <div class="flex items-center gap-2">
          <h2 class="table-title">收货台账</h2>
          <span class="count-pill subtle">{{ total }}</span>
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <span class="table-hint">收货保存即生效并回写订单；未审批或已完结订单不可登记</span>
          <button class="btn-primary btn-sm shrink-0" @click="openCreate">
            <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
            到货登记
          </button>
        </div>
      </div>

      <div class="table-wrap">
        <!-- 加载遮罩 -->
        <div v-if="loading" class="absolute inset-0 bg-white/70 backdrop-blur-[1px] z-10 flex items-center justify-center">
          <div class="flex items-center gap-2.5 px-4 py-2.5 rounded-full bg-white border border-slate-100 shadow-[0_8px_24px_-12px_rgba(15,23,42,0.25)]">
            <svg class="w-4 h-4 animate-spin text-[var(--color-primary)]" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
            <span class="text-xs text-slate-500">正在加载收货单...</span>
          </div>
        </div>

        <table class="data-table">
          <thead>
            <tr>
              <th>收货单号</th>
              <th>订单号</th>
              <th>供应商</th>
              <th>到货日期</th>
              <th>送货单号</th>
              <th class="cell-right">收货行数 / 总数量</th>
              <th>创建时间</th>
              <th class="cell-right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in receiptList" :key="row.receiptId">
              <!-- 收货单号 + 采购员 -->
              <td>
                <div class="party-cell">
                  <span class="party-name">{{ row.receiptNo }}</span>
                  <span class="party-code">采购员：{{ row.buyerName || '-' }}</span>
                </div>
              </td>
              <!-- 订单号 -->
              <td><span class="order-no-text">{{ row.orderNo || '-' }}</span></td>
              <!-- 供应商 -->
              <td>
                <div class="party-cell">
                  <span class="party-name">{{ row.supplierName || '-' }}</span>
                  <span class="party-code">{{ row.supplierCode || '-' }}</span>
                </div>
              </td>
              <!-- 到货日期 -->
              <td><span class="time-text">{{ row.receiveDate || '-' }}</span></td>
              <!-- 送货单号 -->
              <td><span class="time-text">{{ row.deliveryNo || '-' }}</span></td>
              <!-- 收货行数与总数量 -->
              <td class="cell-right"><span class="qty-text">{{ row.itemCount || 0 }} 行 / {{ formatQuantity(row.totalQuantity) }}</span></td>
              <!-- 创建时间 -->
              <td><span class="time-text">{{ row.createTime || '-' }}</span></td>
              <!-- 操作 -->
              <td>
                <div class="row-actions">
                  <button class="row-btn view" @click="handleDetail(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                    详情
                  </button>
                </div>
              </td>
            </tr>
            <!-- 空数据 -->
            <tr v-if="!loading && receiptList.length === 0">
              <td colspan="8">
                <div class="empty-state">
                  <div class="empty-icon">
                    <svg class="w-7 h-7" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M6 2L3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4z"/><line x1="3" y1="6" x2="21" y2="6"/><path d="M16 10a4 4 0 0 1-8 0"/></svg>
                  </div>
                  <p class="text-sm font-medium text-slate-500">暂无收货单</p>
                  <p class="text-xs text-slate-400">调整筛选条件，或点击右上角「到货登记」创建</p>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- 分页 -->
      <pagination :total="total" v-model:page="query.pageNum" v-model:limit="query.pageSize" @pagination="getList"/>
    </section>

    <!-- 到货登记对话框 -->
    <Modal title="到货登记" v-model="createOpen" width="1000px">
      <div class="form-body">
        <section>
          <div class="form-section-title"><span class="bar"></span>收货信息</div>
          <div class="grid grid-cols-2 gap-4">
            <div class="col-span-2">
              <label class="form-label">收货订单 <i>*</i></label>
              <Select :model-value="form.orderId" :options="receivableOrderOptions" placeholder="请选择待收货订单" :error="!!errors.orderId" searchable @update:modelValue="handleOrderChange"/>
              <p v-if="errors.orderId" class="form-error">{{ errors.orderId }}</p>
            </div>
            <div>
              <label class="form-label">送货单号</label>
              <input v-model="form.deliveryNo" type="text" class="form-input" placeholder="供应商送货单号（选填）"/>
            </div>
            <div>
              <label class="form-label">到货日期 <i>*</i></label>
              <input v-model="form.receiveDate" type="date" class="form-input"/>
              <p v-if="errors.receiveDate" class="form-error">{{ errors.receiveDate }}</p>
            </div>
            <div class="col-span-2">
              <label class="form-label">备注</label>
              <input v-model="form.remark" type="text" class="form-input" placeholder="到货说明等（选填）"/>
            </div>
          </div>
        </section>

        <section>
          <div class="form-section-title"><span class="bar"></span>收货明细 <i>*</i></div>
          <!-- 未选订单提示 -->
          <div v-if="!sourceOrder.purchaseOrderId" class="source-empty">
            <svg class="w-5 h-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><path d="M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z"/><polyline points="3.27 6.96 12 12.01 20.73 6.96"/><line x1="12" y1="22.08" x2="12" y2="12"/></svg>
            选择收货订单后带出订单明细，按剩余未收数量全部收货
          </div>
          <template v-else>
            <div class="source-bar">
              <span>供应商：<b>{{ sourceOrder.supplierName || '-' }}</b></span>
              <span>订单金额：<b>¥ {{ formatAmount(sourceOrder.amount) }}</b></span>
              <span>订单状态：<b>{{ orderStatusText(sourceOrder.status) }}</b></span>
            </div>
            <div class="item-table-wrap">
              <table class="item-table">
                <thead>
                  <tr>
                    <th>物料</th>
                    <th class="cell-right w-qty">订单数量</th>
                    <th class="cell-right w-qty">已收数量</th>
                    <th class="cell-right w-qty">本次收货</th>
                    <th class="w-input">批次号</th>
                    <th class="cell-right">行金额</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="item in form.items" :key="item.orderItemId">
                    <td>
                      <div class="party-cell">
                        <span class="party-name">{{ item.materialName || '-' }}</span>
                        <span class="party-code">{{ item.materialCode || '-' }}<template v-if="item.spec"> · {{ item.spec }}</template></span>
                      </div>
                    </td>
                    <td class="cell-right">{{ formatQuantity(item.orderQuantity) }}</td>
                    <td class="cell-right">{{ formatQuantity(item.receivedQuantity) }}</td>
                    <td class="cell-right"><span class="available-text">{{ formatQuantity(item.quantity) }}</span></td>
                    <td><input v-model="item.batchNo" type="text" class="form-input" placeholder="选填"/></td>
                    <td class="cell-right"><span class="line-amount">¥ {{ formatAmount(lineAmount(item)) }}</span></td>
                  </tr>
                </tbody>
              </table>
            </div>
            <div class="item-footer">
              <span class="hint-text">按订单剩余未收数量自动全部收货</span>
              <div class="total-box">本次合计：<b>¥ {{ formatAmount(totalAmount) }}</b></div>
            </div>
            <p v-if="errors.items" class="form-error">{{ errors.items }}</p>
          </template>
        </section>
      </div>
      <template #footer>
        <button class="btn-ghost" :disabled="submitting" @click="createOpen = false">取消</button>
        <button class="btn-primary" :disabled="submitting || !sourceOrder.purchaseOrderId" @click="submitForm">
          <svg v-if="submitting" class="w-4 h-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
          {{ submitting ? '保存中' : '确认收货' }}
        </button>
      </template>
    </Modal>

    <!-- 详情对话框 -->
    <Modal title="收货单详情" v-model="detailOpen" width="880px">
      <div v-if="detail.receiptId" class="detail-body">
        <div class="detail-head">
          <div>
            <p class="detail-no">{{ detail.receiptNo }}</p>
            <p class="detail-sub">{{ detail.supplierName || '-' }}</p>
          </div>
          <span class="status-tag is-completed">已收货</span>
        </div>

        <div class="detail-grid">
          <div class="detail-field">
            <label>订单号</label>
            <span>{{ detail.orderNo || '-' }}</span>
          </div>
          <div class="detail-field">
            <label>供应商编码</label>
            <span>{{ detail.supplierCode || '-' }}</span>
          </div>
          <div class="detail-field">
            <label>负责采购员</label>
            <span>{{ detail.buyerName || '-' }}</span>
          </div>
          <div class="detail-field">
            <label>到货日期</label>
            <span>{{ detail.receiveDate || '-' }}</span>
          </div>
          <div class="detail-field">
            <label>送货单号</label>
            <span>{{ detail.deliveryNo || '-' }}</span>
          </div>
          <div class="detail-field">
            <label>创建时间</label>
            <span>{{ detail.createTime || '-' }}</span>
          </div>
          <div class="detail-field col-span-2">
            <label>备注</label>
            <span>{{ detail.remark || '-' }}</span>
          </div>
        </div>

        <div class="detail-items">
          <div class="form-section-title"><span class="bar"></span>收货明细</div>
          <div class="item-table-wrap">
            <table class="item-table readonly">
              <thead>
                <tr>
                  <th>物料</th>
                  <th class="cell-right">实收数量</th>
                  <th class="cell-right">含税单价</th>
                  <th class="cell-right">税率(%)</th>
                  <th class="cell-right">行金额</th>
                  <th>批次号</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="item in detail.items" :key="item.id">
                  <td>
                    <div class="party-cell">
                      <span class="party-name">{{ item.materialName || '-' }}</span>
                      <span class="party-code">{{ item.materialCode || '-' }}<template v-if="item.spec"> · {{ item.spec }}</template></span>
                    </div>
                  </td>
                  <td class="cell-right">{{ formatQuantity(item.quantity) }}</td>
                  <td class="cell-right">¥ {{ formatAmount(item.price) }}</td>
                  <td class="cell-right">{{ formatTax(item.taxRate) }}</td>
                  <td class="cell-right"><span class="amount-text">¥ {{ formatAmount(item.amount) }}</span></td>
                  <td><span class="time-text">{{ item.batchNo || '-' }}</span></td>
                </tr>
                <tr v-if="!detail.items || detail.items.length === 0">
                  <td colspan="6" class="cell-center empty-tip">暂无明细</td>
                </tr>
              </tbody>
            </table>
          </div>
          <div class="detail-total">本次合计：<b>¥ {{ formatAmount(detailTotalAmount) }}</b></div>
        </div>
      </div>
    </Modal>
  </div>
</template>

<script setup>
import {computed, onMounted, reactive, ref} from 'vue'
import {insertReceipt, selectReceiptById, selectReceiptList, selectReceivableOrderList, selectReceiptSourceOrder} from '@/api/srm/receipt'
import {ElMessage} from '@/utils/toast'

//查询条件
const query = ref({
  pageNum: 1,
  pageSize: 10,
  receiptNo: '',
  orderNo: '',
  supplierName: '',
  receiveDateFrom: '',
  receiveDateTo: ''
})

//收货单列表与分页
const receiptList = ref([])
const total = ref(0)
const loading = ref(false)
const submitting = ref(false)

//到货登记弹窗
const createOpen = ref(false)
const receivableOrders = ref([])
const sourceOrder = ref({})

//详情弹窗
const detailOpen = ref(false)
const detail = ref({})

//表单
const form = reactive({
  orderId: null,
  deliveryNo: '',
  receiveDate: '',
  remark: '',
  items: []
})

//校验提示
const errors = reactive({
  orderId: '',
  receiveDate: '',
  items: ''
})

//可收订单下拉选项
const receivableOrderOptions = computed(() => receivableOrders.value.map(item => ({
  label: item.orderNo + '（' + (item.supplierName || '-') + '）',
  value: item.purchaseOrderId
})))

//订单状态文案（可收货订单仅这两种状态）
const ORDER_STATUS = {APPROVED: '待发货', PARTIAL: '部分到货'}

//订单状态文案
const orderStatusText = (status) => ORDER_STATUS[status] || '-'

//金额格式化（千分位 + 两位小数）
const formatAmount = (value) => {
  if (value == null || value === '') return '0.00'
  const num = Number(value)
  if (Number.isNaN(num)) return '0.00'
  return num.toFixed(2).replace(/\B(?=(\d{3})+(?!\d))/g, ',')
}

//数量格式化（最多4位小数，去掉多余的0）
const formatQuantity = (value) => {
  if (value == null || value === '') return '0'
  const num = Number(value)
  if (Number.isNaN(num)) return '0'
  return String(Number(num.toFixed(4)))
}

//税率格式化（最多2位小数）
const formatTax = (value) => {
  if (value == null || value === '') return '0'
  const num = Number(value)
  if (Number.isNaN(num)) return '0'
  return String(Number(num.toFixed(2)))
}

//本地当天日期（yyyy-MM-dd）
const today = () => {
  const now = new Date()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return now.getFullYear() + '-' + month + '-' + day
}

//构造查询参数，空条件不传，避免后端收到空字符串
const buildQuery = () => {
  const params = {pageNum: query.value.pageNum, pageSize: query.value.pageSize}
  if (query.value.receiptNo) params.receiptNo = query.value.receiptNo.trim()
  if (query.value.orderNo) params.orderNo = query.value.orderNo.trim()
  if (query.value.supplierName) params.supplierName = query.value.supplierName.trim()
  if (query.value.receiveDateFrom) params.receiveDateFrom = query.value.receiveDateFrom
  if (query.value.receiveDateTo) params.receiveDateTo = query.value.receiveDateTo
  return params
}

//加载收货单列表
const getList = () => {
  loading.value = true
  selectReceiptList(buildQuery()).then(res => {
    receiptList.value = res.rows || []
    total.value = res.total || 0
  }).finally(() => { loading.value = false })
}

//加载可收货订单下拉数据
const loadReceivableOrders = () => {
  selectReceivableOrderList().then(res => {
    receivableOrders.value = res.data || []
  })
}

const handleQuery = () => { query.value.pageNum = 1; getList() }

const resetQuery = () => {
  query.value.receiptNo = ''
  query.value.orderNo = ''
  query.value.supplierName = ''
  query.value.receiveDateFrom = ''
  query.value.receiveDateTo = ''
  handleQuery()
}

//打开到货登记弹窗
const openCreate = () => {
  form.orderId = null
  form.deliveryNo = ''
  form.receiveDate = today()
  form.remark = ''
  form.items = []
  sourceOrder.value = {}
  Object.assign(errors, {orderId: '', receiveDate: '', items: ''})
  loadReceivableOrders()
  createOpen.value = true
}

//选择订单：带出订单头与明细，本次收货取剩余未收数量
const handleOrderChange = (orderId) => {
  form.orderId = orderId
  form.items = []
  sourceOrder.value = {}
  errors.items = ''
  if (!orderId) return
  selectReceiptSourceOrder(orderId).then(res => {
    const data = res.data || {}
    sourceOrder.value = data
    form.items = (data.items || []).map(item => {
      //本次收货数量 = 订单数量 - 累计收货数量（整单剩余全部收货）
      const remaining = Number(item.quantity || 0) - Number(item.receivedQuantity || 0)
      return {
        orderItemId: item.id,
        materialName: item.materialName,
        materialCode: item.materialCode,
        spec: item.spec,
        unit: item.unit,
        price: item.price,
        orderQuantity: Number(item.quantity || 0),
        receivedQuantity: Number(item.receivedQuantity || 0),
        quantity: remaining,
        batchNo: ''
      }
    })
  })
}

//单行金额：本次收货 × 含税单价，四舍五入保留2位
const lineAmount = (item) => {
  const quantity = Number(item.quantity)
  const price = Number(item.price)
  if (!quantity || Number.isNaN(quantity) || Number.isNaN(price) || price < 0) return 0
  return Number((quantity * price).toFixed(2))
}

//本次收货合计金额
const totalAmount = computed(() => form.items.reduce((sum, item) => sum + lineAmount(item), 0))

//详情合计金额
const detailTotalAmount = computed(() => (detail.value.items || [])
  .reduce((sum, item) => sum + Number(item.amount || 0), 0))

//表单校验
const validateForm = () => {
  Object.assign(errors, {orderId: '', receiveDate: '', items: ''})
  if (!form.orderId) errors.orderId = '请选择收货订单'
  if (!form.receiveDate) errors.receiveDate = '请选择到货日期'
  if (!form.items.length) errors.items = '所选订单没有可收货明细，请重新选择'
  return !errors.orderId && !errors.receiveDate && !errors.items
}

//提交收货（按剩余未收数量全部收货，保存即生效）
const submitForm = () => {
  if (submitting.value) return
  if (!validateForm()) return
  submitting.value = true
  const items = form.items
    .filter(item => Number(item.quantity) > 0)
    .map(item => ({
      orderItemId: item.orderItemId,
      batchNo: item.batchNo
    }))
  insertReceipt({
    orderId: form.orderId,
    deliveryNo: form.deliveryNo,
    receiveDate: form.receiveDate,
    remark: form.remark,
    items: items
  }).then(res => {
    ElMessage.success(res.msg || '收货成功')
    createOpen.value = false
    getList()
  }).finally(() => { submitting.value = false })
}

//查看详情
const handleDetail = (row) => {
  selectReceiptById(row.receiptId).then(res => {
    detail.value = res.data || {}
    detailOpen.value = true
  })
}

onMounted(() => {
  getList()
})
</script>

<style scoped>
.receipt-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.panel {
  background: #fff;
  border: 1px solid #eef1f5;
  border-radius: 14px;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.03);
}

/* 查询区 */
.filter-panel {
  padding: 18px 20px;
}

.filter-grid {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: 14px 18px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 190px;
}

.field-date {
  min-width: 320px;
}

.field-label {
  font-size: 12px;
  font-weight: 600;
  color: #64748b;
}

.date-range {
  display: flex;
  align-items: center;
  gap: 8px;
}

.date-range .form-input {
  width: 142px;
}

.date-sep {
  font-size: 12px;
  color: #94a3b8;
}

.filter-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-left: auto;
}

/* 按钮 */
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

.btn-sm {
  height: 32px;
  padding: 0 12px;
  font-size: 12px;
  border-radius: 8px;
}

/* 列表区 */
.table-panel {
  overflow: hidden;
}

.table-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding: 16px 20px;
  border-bottom: 1px solid #f1f5f9;
}

.table-title {
  font-size: 15px;
  font-weight: 700;
  color: #1e293b;
}

.count-pill {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 8px;
  font-size: 11px;
  font-weight: 600;
  border-radius: 999px;
}

.count-pill.subtle {
  color: #64748b;
  background: #f1f5f9;
}

.table-hint {
  font-size: 12px;
  color: #94a3b8;
}

.table-wrap {
  position: relative;
  overflow-x: auto;
}

.data-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.data-table th {
  padding: 11px 16px;
  font-size: 12px;
  font-weight: 600;
  color: #64748b;
  text-align: left;
  background: #f8fafc;
  border-bottom: 1px solid #f1f5f9;
  white-space: nowrap;
}

.data-table td {
  padding: 12px 16px;
  border-bottom: 1px solid #f5f7fa;
  vertical-align: middle;
}

.data-table tbody tr:hover {
  background: #fafcff;
}

.data-table th.cell-right,
.data-table td.cell-right {
  text-align: right;
}

.data-table th.cell-center,
.data-table td.cell-center {
  text-align: center;
}

.party-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
  max-width: 260px;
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

.order-no-text {
  font-size: 12px;
  font-weight: 600;
  color: #475569;
  font-variant-numeric: tabular-nums;
}

.qty-text {
  font-size: 12px;
  font-weight: 600;
  color: #0f172a;
  font-variant-numeric: tabular-nums;
}

.amount-text {
  font-weight: 700;
  color: #0f172a;
  font-variant-numeric: tabular-nums;
}

.available-text {
  font-weight: 700;
  color: #047857;
  font-variant-numeric: tabular-nums;
}

.time-text {
  font-size: 12px;
  color: #475569;
  font-variant-numeric: tabular-nums;
}

/* 状态标签 */
.status-tag {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 72px;
  height: 22px;
  padding: 0 9px;
  font-size: 12px;
  font-weight: 600;
  border-radius: 999px;
  white-space: nowrap;
}

.status-tag.is-completed {
  color: #047857;
  background: #ecfdf5;
}

/* 行操作 */
.row-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 6px;
}

.row-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 28px;
  padding: 0 10px;
  font-size: 12px;
  font-weight: 600;
  border-radius: 7px;
  border: 1px solid transparent;
  background: transparent;
  cursor: pointer;
  transition: all 0.15s ease;
}

.row-btn.view {
  color: #475569;
}

.row-btn.view:hover {
  background: #f1f5f9;
}

/* 空状态 */
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 42px 0;
}

.empty-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 52px;
  height: 52px;
  margin-bottom: 4px;
  border-radius: 14px;
  color: var(--color-primary);
  background: var(--color-primary-bg, #f0f7ff);
}

/* 表单 */
.form-body section + section {
  margin-top: 20px;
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

.form-section-title i {
  font-style: normal;
  color: #ef4444;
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

.form-error {
  margin-top: 5px;
  font-size: 11px;
  color: #dc2626;
}

/* 收货来源提示 */
.source-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 34px 0;
  font-size: 12px;
  color: #94a3b8;
  background: #fafcff;
  border: 1px dashed #e2e8f0;
  border-radius: 10px;
}

.source-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 18px;
  padding: 10px 14px;
  margin-bottom: 12px;
  font-size: 12px;
  color: #64748b;
  background: #f8fafc;
  border: 1px solid #eef1f5;
  border-radius: 10px;
}

.source-bar b {
  font-weight: 700;
  color: #1e293b;
}

/* 明细编辑表格 */
.item-table-wrap {
  border: 1px solid #eef1f5;
  border-radius: 10px;
  overflow-x: auto;
}

.item-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.item-table th {
  padding: 9px 10px;
  font-size: 12px;
  font-weight: 600;
  color: #64748b;
  text-align: left;
  background: #f8fafc;
  border-bottom: 1px solid #f1f5f9;
  white-space: nowrap;
}

.item-table td {
  padding: 8px 10px;
  border-bottom: 1px solid #f5f7fa;
  vertical-align: middle;
}

.item-table tbody tr:last-child td {
  border-bottom: none;
}

.item-table th.cell-right,
.item-table td.cell-right {
  text-align: right;
}

.item-table th.cell-center,
.item-table td.cell-center {
  text-align: center;
}

.item-table .w-qty {
  width: 100px;
}

.item-table .w-input {
  width: 130px;
}

.item-table .form-input {
  padding: 6px 9px;
}

.line-amount {
  font-weight: 600;
  color: #0f172a;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.item-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 12px;
}

.hint-text {
  font-size: 11px;
  color: #94a3b8;
}

.total-box {
  font-size: 13px;
  color: #475569;
}

.total-box b {
  margin-left: 4px;
  font-size: 16px;
  color: #b45309;
  font-variant-numeric: tabular-nums;
}

/* 详情 */
.detail-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 14px;
  margin-bottom: 16px;
  border-bottom: 1px solid #f1f5f9;
}

.detail-no {
  font-size: 16px;
  font-weight: 700;
  color: #0f172a;
}

.detail-sub {
  margin-top: 4px;
  font-size: 12px;
  color: #94a3b8;
}

.detail-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px 18px;
}

.detail-field {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.detail-field.col-span-2 {
  grid-column: span 2;
}

.detail-field label {
  font-size: 12px;
  font-weight: 600;
  color: #64748b;
}

.detail-field span {
  font-size: 13px;
  color: #1e293b;
  word-break: break-all;
}

.detail-items {
  margin-top: 18px;
}

.detail-total {
  margin-top: 10px;
  text-align: right;
  font-size: 13px;
  color: #475569;
}

.detail-total b {
  margin-left: 4px;
  font-size: 16px;
  color: #0f172a;
  font-variant-numeric: tabular-nums;
}

.empty-tip {
  padding: 24px 0 !important;
  color: #94a3b8;
  font-size: 12px;
}

.item-table.readonly .party-cell {
  max-width: 240px;
}
</style>
