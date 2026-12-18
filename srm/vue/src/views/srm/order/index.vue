<template>
  <div class="app-container order-page">
    <!-- 查询条件 -->
    <section class="panel filter-panel">
      <div class="filter-grid">
        <div class="field">
          <label class="field-label">订单号</label>
          <input v-model="query.orderNo" type="text" class="form-input" placeholder="输入订单号搜索" @keyup.enter="handleQuery"/>
        </div>
        <div class="field">
          <label class="field-label">供应商</label>
          <Select v-model="query.supplierId" :options="supplierOptions" placeholder="全部供应商" searchable/>
        </div>
        <div class="field field-status">
          <label class="field-label">状态</label>
          <Select v-model="query.status" :options="statusOptions" placeholder="全部状态"/>
        </div>
        <div class="field field-date">
          <label class="field-label">创建日期</label>
          <div class="date-range">
            <input v-model="query.createTimeFrom" type="date" class="form-input"/>
            <span class="date-sep">至</span>
            <input v-model="query.createTimeTo" type="date" class="form-input"/>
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

    <!-- 订单列表 -->
    <section class="panel table-panel">
      <div class="table-head">
        <div class="flex items-center gap-2">
          <h2 class="table-title">订单台账</h2>
          <span class="count-pill subtle">{{ total }}</span>
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <span class="table-hint">采购员仅能查看本人负责的订单；草稿可编辑，关联合同须为已生效</span>
          <button class="btn-primary btn-sm shrink-0" @click="handleInsert">
            <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
            新增订单
          </button>
        </div>
      </div>

      <div class="table-wrap">
        <!-- 加载遮罩 -->
        <div v-if="loading" class="absolute inset-0 bg-white/70 backdrop-blur-[1px] z-10 flex items-center justify-center">
          <div class="flex items-center gap-2.5 px-4 py-2.5 rounded-full bg-white border border-slate-100 shadow-[0_8px_24px_-12px_rgba(15,23,42,0.25)]">
            <svg class="w-4 h-4 animate-spin text-[var(--color-primary)]" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
            <span class="text-xs text-slate-500">正在加载订单...</span>
          </div>
        </div>

        <table class="data-table">
          <thead>
            <tr>
              <th>订单号</th>
              <th>供应商</th>
              <th>关联单据</th>
              <th class="cell-right">订单金额</th>
              <th class="cell-center">状态</th>
              <th>创建时间</th>
              <th class="cell-right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in orderList" :key="row.purchaseOrderId">
              <!-- 订单号 + 采购员 -->
              <td>
                <div class="party-cell">
                  <span class="party-name">{{ row.orderNo }}</span>
                  <span class="party-code">采购员：{{ row.buyerName || '-' }}</span>
                </div>
              </td>
              <!-- 供应商 -->
              <td>
                <div class="party-cell">
                  <span class="party-name">{{ row.supplierName || '-' }}</span>
                  <span class="party-code">{{ row.supplierCode || '-' }}</span>
                </div>
              </td>
              <!-- 关联合同与来源询价 -->
              <td>
                <div class="party-cell">
                  <span class="party-name">{{ row.contractNo ? '合同：' + row.contractNo : '未关联合同' }}</span>
                  <span class="party-code">{{ row.sourceInquiryNo ? '来源询价：' + row.sourceInquiryNo : '手工创建' }}</span>
                </div>
              </td>
              <!-- 订单金额 -->
              <td class="cell-right"><span class="amount-text">¥ {{ formatAmount(row.amount) }}</span></td>
              <!-- 状态 -->
              <td class="cell-center">
                <span class="status-tag" :class="statusClass(row)">{{ statusText(row) }}</span>
              </td>
              <!-- 创建时间 -->
              <td><span class="time-text">{{ row.createTime || '-' }}</span></td>
              <!-- 操作 -->
              <td>
                <div class="row-actions">
                  <button class="row-btn view" @click="handleDetail(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                    详情
                  </button>
                  <!-- 提交审批：草稿且本人（管理员不限） -->
                  <button v-if="canSubmit(row)" class="row-btn submit" @click="handleSubmitApproval(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 2L11 13"/><path d="M22 2l-7 20-4-9-9-4 20-7z"/></svg>
                    提交审批
                  </button>
                  <!-- 审批：仅管理员且待审批 -->
                  <button v-if="canAudit(row)" class="row-btn approve" @click="openAudit(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                    审批
                  </button>
                  <button v-if="canEdit(row)" class="row-btn edit" @click="handleUpdate(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                    编辑
                  </button>
                  <button v-if="canEdit(row)" class="row-btn danger" @click="handleDelete(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2 2v2"/><line x1="10" y1="11" x2="10" y2="17"/><line x1="14" y1="11" x2="14" y2="17"/></svg>
                    删除
                  </button>
                  <!-- 取消订单：未审批且本人（管理员不限） -->
                  <button v-if="canCancel(row)" class="row-btn danger" @click="handleCancel(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                    取消订单
                  </button>
                  <!-- 关闭剩余：已审批未收齐且本人（管理员不限） -->
                  <button v-if="canClose(row)" class="row-btn danger" @click="openClose(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="8" y1="12" x2="16" y2="12"/></svg>
                    关闭剩余
                  </button>
                </div>
              </td>
            </tr>
            <!-- 空数据 -->
            <tr v-if="!loading && orderList.length === 0">
              <td colspan="7">
                <div class="empty-state">
                  <div class="empty-icon">
                    <svg class="w-7 h-7" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M6 2L3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4z"/><line x1="3" y1="6" x2="21" y2="6"/><path d="M16 10a4 4 0 0 1-8 0"/></svg>
                  </div>
                  <p class="text-sm font-medium text-slate-500">暂无订单</p>
                  <p class="text-xs text-slate-400">调整筛选条件，或点击右上角「新增订单」创建</p>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- 分页 -->
      <pagination :total="total" v-model:page="query.pageNum" v-model:limit="query.pageSize" @pagination="getList"/>
    </section>

    <!-- 新增/编辑对话框 -->
    <Modal :title="title" v-model="open" width="980px">
      <form class="form-body" @submit.prevent="submitForm">
        <section>
          <div class="form-section-title"><span class="bar"></span>订单信息</div>
          <div class="grid grid-cols-2 gap-4">
            <div>
              <label class="form-label">供应商 <i>*</i></label>
              <Select :model-value="form.supplierId" :options="qualifiedSupplierOptions" placeholder="请选择合格供应商" :error="!!errors.supplierId" searchable @update:modelValue="handleSupplierChange"/>
              <p v-if="errors.supplierId" class="form-error">{{ errors.supplierId }}</p>
            </div>
            <div>
              <label class="form-label">关联合同</label>
              <Select v-model="form.contractId" :options="contractOptions" placeholder="不关联合同" searchable/>
            </div>
            <div>
              <label class="form-label">交货地址</label>
              <input v-model="form.deliveryAddress" type="text" class="form-input" placeholder="如：一号仓库（选填）"/>
            </div>
            <div>
              <label class="form-label">付款条件</label>
              <input v-model="form.paymentTerms" type="text" class="form-input" placeholder="如：月结 30 天（选填）"/>
            </div>
            <div class="col-span-2">
              <label class="form-label">备注</label>
              <input v-model="form.remark" type="text" class="form-input" placeholder="订单说明等（选填）"/>
            </div>
          </div>
        </section>

        <section>
          <div class="form-section-title"><span class="bar"></span>订单明细 <i>*</i></div>
          <div class="item-table-wrap">
            <table class="item-table">
              <thead>
                <tr>
                  <th>物料</th>
                  <th class="w-qty">数量</th>
                  <th class="w-price">含税单价</th>
                  <th class="w-tax">税率(%)</th>
                  <th class="w-date">需求交期</th>
                  <th class="cell-right">行金额</th>
                  <th class="w-op"></th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="(item, index) in form.items" :key="index">
                  <td>
                    <Select :model-value="item.materialId" :options="materialOptions" placeholder="选择物料" searchable @update:modelValue="(val) => handleMaterialChange(item, val)"/>
                  </td>
                  <td><input v-model="item.quantity" type="number" min="0.0001" step="0.0001" class="form-input" placeholder="0"/></td>
                  <td><input v-model="item.price" type="number" min="0" step="0.0001" class="form-input" placeholder="0.0000"/></td>
                  <td><input v-model="item.taxRate" type="number" min="0" max="100" step="0.01" class="form-input" placeholder="0"/></td>
                  <td><input v-model="item.deliveryDate" type="date" class="form-input"/></td>
                  <td class="cell-right"><span class="line-amount">¥ {{ formatAmount(lineAmount(item)) }}</span></td>
                  <td class="cell-center">
                    <button type="button" class="item-remove" @click="removeItem(index)" title="删除该行">
                      <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
                    </button>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
          <div class="item-footer">
            <button type="button" class="btn-ghost btn-sm" @click="addItem">
              <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
              添加明细
            </button>
            <div class="total-box">合计：<b>¥ {{ formatAmount(totalAmount) }}</b></div>
          </div>
          <p v-if="errors.items" class="form-error">{{ errors.items }}</p>
        </section>
      </form>
      <template #footer>
        <button class="btn-ghost" :disabled="submitting" @click="open = false">取消</button>
        <button class="btn-primary" :disabled="submitting" @click="submitForm">
          <svg v-if="submitting" class="w-4 h-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
          {{ submitting ? '保存中' : '保存' }}
        </button>
      </template>
    </Modal>

    <!-- 详情对话框 -->
    <Modal title="订单详情" v-model="detailOpen" width="880px">
      <div v-if="detail.purchaseOrderId" class="detail-body">
        <div class="detail-head">
          <div>
            <p class="detail-no">{{ detail.orderNo }}</p>
            <p class="detail-sub">{{ detail.supplierName || '-' }}</p>
          </div>
          <span class="status-tag" :class="statusClass(detail)">{{ statusText(detail) }}</span>
        </div>

        <div class="detail-grid">
          <div class="detail-field">
            <label>供应商编码</label>
            <span>{{ detail.supplierCode || '-' }}</span>
          </div>
          <div class="detail-field">
            <label>负责采购员</label>
            <span>{{ detail.buyerName || '-' }}</span>
          </div>
          <div class="detail-field">
            <label>关联合同</label>
            <span>{{ detail.contractNo || '未关联合同' }}</span>
          </div>
          <div class="detail-field">
            <label>来源询价单</label>
            <span>{{ detail.sourceInquiryNo || '手工创建' }}</span>
          </div>
          <div class="detail-field">
            <label>订单金额（含税）</label>
            <span class="detail-amount">¥ {{ formatAmount(detail.amount) }}</span>
          </div>
          <div class="detail-field">
            <label>审批状态</label>
            <span>{{ auditStateText(detail) }}</span>
          </div>
          <template v-if="detail.auditStatus === 1 || detail.auditStatus === 2 || detail.status === 'PENDING_AUDIT'">
            <div class="detail-field">
              <label>审批人</label>
              <span>{{ detail.auditByName || '-' }}</span>
            </div>
            <div class="detail-field">
              <label>审批时间</label>
              <span>{{ detail.auditTime || '-' }}</span>
            </div>
          </template>
          <div class="detail-field">
            <label>交货地址</label>
            <span>{{ detail.deliveryAddress || '-' }}</span>
          </div>
          <div class="detail-field">
            <label>创建时间</label>
            <span>{{ detail.createTime || '-' }}</span>
          </div>
          <div class="detail-field col-span-2">
            <label>付款条件</label>
            <span>{{ detail.paymentTerms || '-' }}</span>
          </div>
          <div v-if="detail.auditStatus === 1 || detail.auditStatus === 2" class="detail-field col-span-2">
            <label>审批意见</label>
            <span>{{ detail.auditRemark || '-' }}</span>
          </div>
          <div v-if="detail.closeReason" class="detail-field col-span-2">
            <label>关闭原因</label>
            <span>{{ detail.closeReason }}</span>
          </div>
          <div class="detail-field col-span-2">
            <label>备注</label>
            <span>{{ detail.remark || '-' }}</span>
          </div>
        </div>

        <div class="detail-items">
          <div class="form-section-title"><span class="bar"></span>订单明细</div>
          <div class="item-table-wrap">
            <table class="item-table readonly">
              <thead>
                <tr>
                  <th>物料</th>
                  <th class="cell-right">数量</th>
                  <th class="cell-right">含税单价</th>
                  <th class="cell-right">税率(%)</th>
                  <th>需求交期</th>
                  <th class="cell-right">行金额</th>
                  <th class="cell-right">累计收货</th>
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
                  <td><span class="time-text">{{ item.deliveryDate || '-' }}</span></td>
                  <td class="cell-right"><span class="amount-text">¥ {{ formatAmount(item.amount) }}</span></td>
                  <td class="cell-right"><span class="time-text">{{ formatQuantity(item.receivedQuantity) }}</span></td>
                </tr>
                <tr v-if="!detail.items || detail.items.length === 0">
                  <td colspan="7" class="cell-center empty-tip">暂无明细</td>
                </tr>
              </tbody>
            </table>
          </div>
          <div class="detail-total">合计：<b>¥ {{ formatAmount(detail.amount) }}</b></div>
        </div>
      </div>
    </Modal>

    <!-- 关闭剩余数量对话框 -->
    <Modal title="关闭订单剩余数量" v-model="closeOpen" width="520px">
      <div class="close-summary">
        <div class="close-summary-item"><span>订单号</span><b>{{ closeRow.orderNo || '-' }}</b></div>
        <div class="close-summary-item"><span>供应商</span><b>{{ closeRow.supplierName || '-' }}</b></div>
        <div class="close-summary-item"><span>订单金额</span><b>¥ {{ formatAmount(closeRow.amount) }}</b></div>
        <div class="close-summary-item"><span>当前状态</span><b>{{ statusText(closeRow) }}</b></div>
      </div>
      <form class="form-body" @submit.prevent="submitClose">
        <div>
          <label class="form-label">关闭原因 <i>*</i></label>
          <textarea v-model="closeText" rows="4" class="form-input reason-textarea" :class="{ 'is-error': closeError }" placeholder="如：剩余数量不再需求，填写关闭原因"></textarea>
          <p v-if="closeError" class="form-error">{{ closeError }}</p>
        </div>
        <p class="close-tip">关闭后未收数量不再收货，订单状态置为「已关闭」，不可恢复。</p>
      </form>
      <template #footer>
        <button class="btn-ghost" :disabled="closeSubmitting" @click="closeOpen = false">取消</button>
        <button class="btn-primary" :disabled="closeSubmitting" @click="submitClose">
          {{ closeSubmitting ? '提交中' : '确定' }}
        </button>
      </template>
    </Modal>

    <!-- 审批对话框（管理员使用） -->
    <ApprovalModal v-model="auditOpen" title="审批订单" :info="auditInfo" :loading="auditLoading" @submit="submitAudit"/>
  </div>
</template>

<script setup>
import {computed, onMounted, reactive, ref} from 'vue'
import {auditOrder, cancelOrder, closeOrder, deleteOrderByIds, insertOrder, selectOrderById, selectOrderList, submitOrder, updateOrder} from '@/api/srm/order'
import {selectSupplierList} from '@/api/srm/supplier'
import {selectMaterialList} from '@/api/srm/material'
import {selectContractList} from '@/api/srm/contract'
import useUserStore from '@/stores/modules/userStore'
import {ElMessage, ElMessageBox} from '@/utils/toast'

const userStore = useUserStore()

//查询条件
const query = ref({
  pageNum: 1,
  pageSize: 10,
  orderNo: '',
  supplierId: null,
  status: '',
  createTimeFrom: '',
  createTimeTo: ''
})

//订单列表与分页
const orderList = ref([])
const total = ref(0)
const loading = ref(false)
const submitting = ref(false)

//下拉数据源
const supplierRows = ref([])
const materialRows = ref([])
const contractRows = ref([])

//新增/编辑弹窗
const open = ref(false)
const title = ref('')

//详情弹窗
const detailOpen = ref(false)
const detail = ref({})

//审批弹窗
const auditOpen = ref(false)
const auditRow = ref({})
const auditLoading = ref(false)

//关闭剩余数量弹窗
const closeOpen = ref(false)
const closeRow = ref({})
const closeText = ref('')
const closeError = ref('')
const closeSubmitting = ref(false)

//表单
const form = reactive({
  purchaseOrderId: null,
  supplierId: null,
  contractId: null,
  deliveryAddress: '',
  paymentTerms: '',
  remark: '',
  items: []
})

//校验提示
const errors = reactive({
  supplierId: '',
  items: ''
})

//状态筛选选项
const statusOptions = [
  {label: '全部状态', value: ''},
  {label: '草稿', value: 'DRAFT'},
  {label: '待审批', value: 'PENDING_AUDIT'},
  {label: '待发货', value: 'APPROVED'},
  {label: '部分到货', value: 'PARTIAL'},
  {label: '已完成', value: 'COMPLETED'},
  {label: '已关闭', value: 'CLOSED'},
  {label: '已取消', value: 'CANCELLED'}
]

//状态英文枚举对应的展示文案与标签样式
const STATUS_MAP = {
  DRAFT: {text: '草稿', cls: 'is-draft'},
  PENDING_AUDIT: {text: '待审批', cls: 'is-pending'},
  APPROVED: {text: '待发货', cls: 'is-approved'},
  PARTIAL: {text: '部分到货', cls: 'is-partial'},
  COMPLETED: {text: '已完成', cls: 'is-completed'},
  CLOSED: {text: '已关闭', cls: 'is-closed'},
  CANCELLED: {text: '已取消', cls: 'is-cancelled'}
}

//当前登录用户是否管理员
const isAdmin = computed(() => userStore.roleName === 'admin')

//查询区供应商选项：全部供应商
const supplierOptions = computed(() => supplierRows.value.map(item => ({
  label: item.supplierName,
  value: item.supplierId
})))

//表单供应商选项：仅合格供应商可下单
const qualifiedSupplierOptions = computed(() => supplierRows.value
  .filter(item => item.supplierStatus === 'QUALIFIED')
  .map(item => ({
    label: item.supplierName + '（' + item.supplierCode + '）',
    value: item.supplierId
  })))

//物料选项：编码 + 名称 + 规格
const materialOptions = computed(() => materialRows.value.map(item => ({
  label: item.materialName + '（' + item.materialCode + '）' + (item.spec ? ' · ' + item.spec : ''),
  value: item.materialId
})))

//合同选项：仅已生效合同，按当前所选供应商过滤
const contractOptions = computed(() => {
  const list = contractRows.value
    .filter(item => item.status === 'EFFECTIVE')
    .filter(item => !form.supplierId || String(item.supplierId) === String(form.supplierId))
  return [{label: '不关联合同', value: null}, ...list.map(item => ({
    label: item.contractNo + '（' + item.contractName + '）',
    value: item.contractId
  }))]
})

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

//行金额：数量 × 含税单价，四舍五入保留2位
const lineAmount = (item) => {
  const quantity = Number(item.quantity)
  const price = Number(item.price)
  if (!quantity || Number.isNaN(quantity) || Number.isNaN(price) || price < 0) return 0
  return Number((quantity * price).toFixed(2))
}

//订单合计金额
const totalAmount = computed(() => form.items.reduce((sum, item) => sum + lineAmount(item), 0))

//状态文案
const statusText = (row) => {
  if (!row || !row.status) return '-'
  return STATUS_MAP[row.status] ? STATUS_MAP[row.status].text : row.status
}

//状态标签样式
const statusClass = (row) => {
  if (!row || !row.status) return 'is-draft'
  return STATUS_MAP[row.status] ? STATUS_MAP[row.status].cls : 'is-draft'
}

//审批状态文案
const auditStateText = (row) => {
  if (!row) return '-'
  if (row.auditStatus === 1) return '已通过'
  if (row.auditStatus === 2) return '已驳回'
  return '未提交'
}

//仅草稿且本人（管理员不限）可编辑、删除
const canEdit = (row) => row.status === 'DRAFT' && (isAdmin.value || String(row.buyerId) === String(userStore.id))

//可提交审批：草稿且本人（管理员不限），驳回退回草稿可重新提交
const canSubmit = (row) => canEdit(row)

//可审批：管理员且待审批
const canAudit = (row) => isAdmin.value && row.status === 'PENDING_AUDIT'

//可取消：未审批（草稿/待审批）且本人（管理员不限）
const canCancel = (row) => (row.status === 'DRAFT' || row.status === 'PENDING_AUDIT')
  && (isAdmin.value || String(row.buyerId) === String(userStore.id))

//可关闭剩余：待发货/部分到货且本人（管理员不限）
const canClose = (row) => (row.status === 'APPROVED' || row.status === 'PARTIAL')
  && (isAdmin.value || String(row.buyerId) === String(userStore.id))

//审批弹窗单据摘要
const auditInfo = computed(() => {
  const row = auditRow.value || {}
  return {
    '订单号': row.orderNo || '-',
    '供应商': row.supplierName || '-',
    '订单金额': '¥ ' + formatAmount(row.amount),
    '负责采购员': row.buyerName || '-'
  }
})

//构造查询参数，空条件不传，避免后端收到空字符串
const buildQuery = () => {
  const params = {pageNum: query.value.pageNum, pageSize: query.value.pageSize}
  if (query.value.orderNo) params.orderNo = query.value.orderNo.trim()
  if (query.value.supplierId) params.supplierId = query.value.supplierId
  if (query.value.status) params.status = query.value.status
  if (query.value.createTimeFrom) params.createTimeFrom = query.value.createTimeFrom
  if (query.value.createTimeTo) params.createTimeTo = query.value.createTimeTo
  return params
}

//加载订单列表
const getList = () => {
  loading.value = true
  selectOrderList(buildQuery()).then(res => {
    orderList.value = res.rows || []
    total.value = res.total || 0
  }).finally(() => { loading.value = false })
}

//加载供应商下拉数据
const loadSupplierOptions = () => {
  selectSupplierList({pageNum: 1, pageSize: 200}).then(res => {
    supplierRows.value = res.rows || []
  })
}

//加载物料下拉数据
const loadMaterialOptions = () => {
  selectMaterialList({pageNum: 1, pageSize: 500}).then(res => {
    materialRows.value = res.rows || []
  })
}

//加载合同下拉数据（全部合同，选项内再按状态与供应商过滤）
const loadContractOptions = () => {
  selectContractList({pageNum: 1, pageSize: 200}).then(res => {
    contractRows.value = res.rows || []
  })
}

const handleQuery = () => { query.value.pageNum = 1; getList() }

const resetQuery = () => {
  query.value.orderNo = ''
  query.value.supplierId = null
  query.value.status = ''
  query.value.createTimeFrom = ''
  query.value.createTimeTo = ''
  handleQuery()
}

//重置表单
const resetForm = () => {
  Object.assign(form, {
    purchaseOrderId: null,
    supplierId: null,
    contractId: null,
    deliveryAddress: '',
    paymentTerms: '',
    remark: '',
    items: []
  })
  Object.assign(errors, {supplierId: '', items: ''})
}

//新增明细行
const addItem = () => {
  form.items.push({
    materialId: null,
    quantity: '',
    price: '',
    taxRate: 13,
    deliveryDate: ''
  })
}

//删除明细行
const removeItem = (index) => {
  form.items.splice(index, 1)
}

//选择供应商：切换后清空不匹配的合同
const handleSupplierChange = (val) => {
  form.supplierId = val
  const hit = contractRows.value.find(item => String(item.contractId) === String(form.contractId))
  if (hit && String(hit.supplierId) !== String(val)) {
    form.contractId = null
  }
}

//选择物料：带出物料默认税率
const handleMaterialChange = (item, val) => {
  item.materialId = val
  const material = materialRows.value.find(row => String(row.materialId) === String(val))
  if (material && material.defaultTaxRate != null) {
    item.taxRate = material.defaultTaxRate
  }
}

//打开新增弹窗
const handleInsert = () => {
  resetForm()
  addItem()
  title.value = '新增订单'
  open.value = true
}

//打开编辑弹窗：按ID加载明细后回填
const handleUpdate = (row) => {
  selectOrderById(row.purchaseOrderId).then(res => {
    const data = res.data || {}
    resetForm()
    Object.assign(form, {
      purchaseOrderId: data.purchaseOrderId,
      supplierId: data.supplierId,
      contractId: data.contractId || null,
      deliveryAddress: data.deliveryAddress || '',
      paymentTerms: data.paymentTerms || '',
      remark: data.remark || '',
      items: (data.items || []).map(item => ({
        materialId: item.materialId,
        quantity: item.quantity,
        price: item.price,
        taxRate: item.taxRate,
        deliveryDate: item.deliveryDate
      }))
    })
    title.value = '编辑订单'
    open.value = true
  })
}

//表单校验
const validateForm = () => {
  Object.assign(errors, {supplierId: '', items: ''})
  if (!form.supplierId) errors.supplierId = '请选择供应商'
  if (form.items.length === 0) {
    errors.items = '请至少添加一行订单明细'
  }
  for (let i = 0; i < form.items.length; i++) {
    const item = form.items[i]
    const lineNo = i + 1
    if (!item.materialId) {
      errors.items = '第 ' + lineNo + ' 行请选择物料'
      break
    }
    if (!item.quantity || Number(item.quantity) <= 0) {
      errors.items = '第 ' + lineNo + ' 行数量必须大于0'
      break
    }
    if (item.price === '' || item.price === null || Number(item.price) < 0) {
      errors.items = '第 ' + lineNo + ' 行含税单价不能为空且不能为负数'
      break
    }
    if (item.taxRate === '' || item.taxRate === null || Number(item.taxRate) < 0 || Number(item.taxRate) > 100) {
      errors.items = '第 ' + lineNo + ' 行税率必须在0到100之间'
      break
    }
    if (!item.deliveryDate) {
      errors.items = '第 ' + lineNo + ' 行请选择需求交期'
      break
    }
  }
  return !errors.supplierId && !errors.items
}

//保存订单
const submitForm = () => {
  if (submitting.value) return
  if (!validateForm()) return
  submitting.value = true
  const payload = {
    purchaseOrderId: form.purchaseOrderId,
    supplierId: form.supplierId,
    contractId: form.contractId,
    deliveryAddress: form.deliveryAddress,
    paymentTerms: form.paymentTerms,
    remark: form.remark,
    items: form.items.map(item => ({
      materialId: item.materialId,
      quantity: item.quantity,
      price: item.price,
      taxRate: item.taxRate,
      deliveryDate: item.deliveryDate
    }))
  }
  const action = form.purchaseOrderId ? updateOrder : insertOrder
  action(payload).then(res => {
    ElMessage.success(res.msg || '保存成功')
    open.value = false
    getList()
  }).finally(() => { submitting.value = false })
}

//查看详情
const handleDetail = (row) => {
  selectOrderById(row.purchaseOrderId).then(res => {
    detail.value = res.data || {}
    detailOpen.value = true
  })
}

//删除草稿订单
const handleDelete = (row) => {
  ElMessageBox.confirm(
    '删除后订单不可恢复，仅草稿状态可删除，是否继续？',
    '删除订单',
    {confirmButtonText: '确认删除', cancelButtonText: '取消', type: 'warning'}
  ).then(() => {
    deleteOrderByIds(row.purchaseOrderId).then(res => {
      ElMessage.success(res.msg || '删除成功')
      getList()
    })
  }).catch(() => {})
}

//提交订单审批（提交后不可编辑）
const handleSubmitApproval = (row) => {
  ElMessageBox.confirm(
    `确定提交订单「${row.orderNo}」进入审批吗？提交后不可编辑。`,
    '提交审批',
    {confirmButtonText: '确定提交', cancelButtonText: '取消', type: 'warning'}
  ).then(() => {
    submitOrder(row.purchaseOrderId).then(() => {
      ElMessage.success('已提交审批')
      getList()
    })
  }).catch(() => {})
}

//打开审批弹窗
const openAudit = (row) => {
  auditRow.value = row
  auditOpen.value = true
}

//提交审批结果（1 通过 / 2 驳回）
const submitAudit = ({auditStatus, auditRemark}) => {
  if (auditLoading.value) return
  auditLoading.value = true
  auditOrder({purchaseOrderId: auditRow.value.purchaseOrderId, auditStatus, auditRemark}).then(() => {
    ElMessage.success(auditStatus === 1 ? '已通过审批' : '已驳回订单')
    auditOpen.value = false
    getList()
  }).catch(() => {}).finally(() => { auditLoading.value = false })
}

//取消订单（草稿/待审批，取消后不可恢复）
const handleCancel = (row) => {
  ElMessageBox.confirm(
    `确定取消订单「${row.orderNo}」吗？取消后不可恢复。`,
    '取消订单',
    {confirmButtonText: '确认取消', cancelButtonText: '再想想', type: 'warning'}
  ).then(() => {
    cancelOrder({purchaseOrderId: row.purchaseOrderId}).then(res => {
      ElMessage.success(res.msg || '订单已取消')
      getList()
    })
  }).catch(() => {})
}

//打开关闭剩余数量弹窗
const openClose = (row) => {
  closeRow.value = row
  closeText.value = ''
  closeError.value = ''
  closeOpen.value = true
}

//提交关闭剩余数量（原因必填）
const submitClose = () => {
  if (closeSubmitting.value) return
  if (!closeText.value.trim()) {
    closeError.value = '请填写关闭原因'
    return
  }
  closeSubmitting.value = true
  closeOrder({purchaseOrderId: closeRow.value.purchaseOrderId, closeReason: closeText.value.trim()}).then(res => {
    ElMessage.success(res.msg || '订单已关闭')
    closeOpen.value = false
    getList()
  }).catch(() => {}).finally(() => { closeSubmitting.value = false })
}

onMounted(() => {
  loadSupplierOptions()
  loadMaterialOptions()
  loadContractOptions()
  getList()
})
</script>

<style scoped>
.order-page {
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

.field-status {
  min-width: 150px;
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

.amount-text {
  font-weight: 700;
  color: #0f172a;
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

.status-tag.is-draft {
  color: #64748b;
  background: #f1f5f9;
}

.status-tag.is-pending {
  color: #b45309;
  background: #fffbeb;
}

.status-tag.is-approved {
  color: #1d4ed8;
  background: #eff6ff;
}

.status-tag.is-partial {
  color: #0369a1;
  background: #f0f9ff;
}

.status-tag.is-completed {
  color: #047857;
  background: #ecfdf5;
}

.status-tag.is-closed,
.status-tag.is-cancelled {
  color: #b91c1c;
  background: #fef2f2;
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

.row-btn.submit {
  color: #b45309;
}

.row-btn.submit:hover {
  background: #fffbeb;
}

.row-btn.approve {
  color: #047857;
}

.row-btn.approve:hover {
  background: #ecfdf5;
}

.row-btn.edit {
  color: var(--color-primary);
}

.row-btn.edit:hover {
  background: var(--color-primary-bg, #f0f7ff);
}

.row-btn.danger {
  color: #dc2626;
}

.row-btn.danger:hover {
  background: #fef2f2;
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

.form-input.is-error {
  border-color: #f87171;
}

.form-error {
  margin-top: 5px;
  font-size: 11px;
  color: #dc2626;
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
  width: 110px;
}

.item-table .w-price {
  width: 120px;
}

.item-table .w-tax {
  width: 90px;
}

.item-table .w-date {
  width: 150px;
}

.item-table .w-op {
  width: 46px;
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

.item-remove {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border: none;
  border-radius: 7px;
  color: #dc2626;
  background: transparent;
  cursor: pointer;
  transition: background 0.15s ease;
}

.item-remove:hover {
  background: #fef2f2;
}

.item-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 12px;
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

.detail-amount {
  font-weight: 700;
  color: #0f172a !important;
  font-variant-numeric: tabular-nums;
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

/* 关闭剩余数量弹窗 */
.close-summary {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px 16px;
  padding: 12px 14px;
  margin-bottom: 16px;
  background: #f8fafc;
  border: 1px solid #eef1f5;
  border-radius: 10px;
}

.close-summary-item {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.close-summary-item span {
  font-size: 11px;
  font-weight: 600;
  color: #94a3b8;
}

.close-summary-item b {
  font-size: 13px;
  font-weight: 600;
  color: #1e293b;
  word-break: break-all;
}

.close-tip {
  margin-top: 12px;
  font-size: 12px;
  color: #94a3b8;
}

/* 关闭原因输入框 */
.reason-textarea {
  resize: vertical;
  min-height: 96px;
  line-height: 1.6;
}
</style>
