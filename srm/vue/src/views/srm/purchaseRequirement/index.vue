<template>
  <div class="app-container requirement-page">
    <!-- 查询条件 -->
    <section class="panel filter-panel">
      <div class="filter-grid">
        <div class="field">
          <label class="field-label">申请单号</label>
          <input v-model="query.requirementNo" type="text" class="form-input" placeholder="输入申请单号搜索" @keyup.enter="handleQuery"/>
        </div>
        <div class="field">
          <label class="field-label">申请部门</label>
          <input v-model="query.applyDept" type="text" class="form-input" placeholder="输入申请部门搜索" @keyup.enter="handleQuery"/>
        </div>
        <div class="field field-status">
          <label class="field-label">状态</label>
          <Select v-model="query.status" :options="statusOptions" placeholder="全部状态"/>
        </div>
        <div class="field field-date">
          <label class="field-label">创建时间</label>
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

    <!-- 采购申请列表 -->
    <section class="panel table-panel">
      <div class="table-head">
        <div class="flex items-center gap-2">
          <h2 class="table-title">采购申请</h2>
          <span class="count-pill subtle">{{ total }}</span>
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <span class="table-hint">采购员仅能查看本人负责的申请；草稿可编辑、删除与提交审批，审批由管理员执行</span>
          <button class="btn-primary btn-sm shrink-0" @click="handleInsert">
            <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
            新增申请
          </button>
        </div>
      </div>

      <div class="table-wrap">
        <!-- 加载遮罩 -->
        <div v-if="loading" class="absolute inset-0 bg-white/70 backdrop-blur-[1px] z-10 flex items-center justify-center">
          <div class="flex items-center gap-2.5 px-4 py-2.5 rounded-full bg-white border border-slate-100 shadow-[0_8px_24px_-12px_rgba(15,23,42,0.25)]">
            <svg class="w-4 h-4 animate-spin text-[var(--color-primary)]" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
            <span class="text-xs text-slate-500">正在加载采购申请...</span>
          </div>
        </div>

        <table class="data-table">
          <thead>
            <tr>
              <th>申请单号</th>
              <th>申请部门</th>
              <th class="cell-center">明细数</th>
              <th class="cell-right">预估总金额</th>
              <th class="cell-center">状态</th>
              <th>创建时间</th>
              <th class="cell-right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in requirementList" :key="row.requirementId">
              <!-- 申请单号 + 采购员 -->
              <td>
                <div class="party-cell">
                  <span class="party-name">{{ row.requirementNo }}</span>
                  <span class="party-code">采购员：{{ row.buyerName || '-' }}</span>
                </div>
              </td>
              <!-- 申请部门 -->
              <td><span class="dept-text">{{ row.applyDept || '-' }}</span></td>
              <!-- 明细数 -->
              <td class="cell-center"><span class="count-chip">{{ row.itemCount || 0 }} 项</span></td>
              <!-- 预估总金额 -->
              <td class="cell-right"><span class="amount-text">¥ {{ formatAmount(row.totalAmount) }}</span></td>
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
                  <button v-if="canPrint(row)" class="row-btn print" :disabled="printing" @click="handlePrint(row)">
                    <svg v-if="printing" class="w-3.5 h-3.5 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
                    <svg v-else class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="6 9 6 2 18 2 18 9"/><path d="M6 18H4a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2h-2"/><rect x="6" y="14" width="12" height="8"/></svg>
                    打印
                  </button>
                  <button v-if="canSubmit(row)" class="row-btn submit" @click="handleSubmitApproval(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 2L11 13"/><path d="M22 2l-7 20-4-9-9-4 20-7z"/></svg>
                    提交
                  </button>
                  <button v-if="canAudit(row)" class="row-btn approve" @click="handleAudit(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                    审批
                  </button>
                  <button v-if="canConvert(row)" class="row-btn convert" @click="handleConvert(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/><line x1="9" y1="9" x2="15" y2="9"/><line x1="9" y1="13" x2="13" y2="13"/></svg>
                    转询价
                  </button>
                  <button v-if="canEdit(row)" class="row-btn edit" @click="handleUpdate(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                    编辑
                  </button>
                  <button v-if="canEdit(row)" class="row-btn danger" @click="handleDelete(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/><line x1="10" y1="11" x2="10" y2="17"/><line x1="14" y1="11" x2="14" y2="17"/></svg>
                    删除
                  </button>
                </div>
              </td>
            </tr>
            <!-- 空数据 -->
            <tr v-if="!loading && requirementList.length === 0">
              <td colspan="7">
                <div class="empty-state">
                  <div class="empty-icon">
                    <svg class="w-7 h-7" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                  </div>
                  <p class="text-sm font-medium text-slate-500">暂无采购申请</p>
                  <p class="text-xs text-slate-400">调整筛选条件，或点击右上角「新增申请」创建</p>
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
    <Modal :title="title" v-model="open" width="1000px">
      <form class="form-body" @submit.prevent="submitForm">
        <section>
          <div class="form-section-title"><span class="bar"></span>申请信息</div>
          <div class="grid grid-cols-3 gap-4">
            <div>
              <label class="form-label">申请部门 <i>*</i></label>
              <input v-model="form.applyDept" type="text" class="form-input" :class="{ 'is-error': errors.applyDept }" placeholder="如：生产部"/>
              <p v-if="errors.applyDept" class="form-error">{{ errors.applyDept }}</p>
            </div>
            <div class="col-span-2">
              <label class="form-label">备注</label>
              <input v-model="form.remark" type="text" class="form-input" placeholder="申请说明、用途等（选填）"/>
            </div>
          </div>
        </section>

        <section>
          <div class="form-section-title">
            <span class="bar"></span>申请明细
            <span class="items-count">共 {{ form.items.length }} 项</span>
          </div>
          <div class="items-wrap">
            <table class="items-table">
              <thead>
                <tr>
                  <th class="col-material">物料</th>
                  <th class="cell-center col-qty">数量</th>
                  <th class="cell-center col-date">需求日期</th>
                  <th class="cell-right col-price">预估单价</th>
                  <th class="cell-right col-amount">行金额</th>
                  <th class="col-remark">备注</th>
                  <th class="cell-center col-actions">操作</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="(item, index) in form.items" :key="index">
                  <td>
                    <Select v-model="item.materialId" :options="materialOptions" placeholder="选择物料" searchable search-placeholder="输入名称/规格搜索"/>
                    <p v-if="materialMeta(item.materialId)" class="material-meta">{{ materialMeta(item.materialId) }}</p>
                  </td>
                  <td>
                    <input v-model="item.quantity" type="number" min="0" step="0.0001" class="form-input cell-input" placeholder="0"/>
                  </td>
                  <td>
                    <input v-model="item.demandDate" type="date" class="form-input cell-input"/>
                  </td>
                  <td>
                    <input v-model="item.estPrice" type="number" min="0" step="0.0001" class="form-input cell-input" placeholder="0.0000"/>
                  </td>
                  <td class="cell-right"><span class="amount-text">¥ {{ formatAmount(rowAmount(item)) }}</span></td>
                  <td>
                    <input v-model="item.remark" type="text" class="form-input cell-input" placeholder="选填"/>
                  </td>
                  <td class="cell-center">
                    <button type="button" class="row-btn danger" @click="removeItem(index)">
                      <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                      删除
                    </button>
                  </td>
                </tr>
              </tbody>
            </table>
            <button type="button" class="add-item-btn" @click="addItem">
              <svg class="w-4 h-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
              添加明细
            </button>
          </div>
          <p v-if="errors.items" class="form-error">{{ errors.items }}</p>
          <div class="total-bar">
            <span class="total-count">共 {{ form.items.length }} 项明细，金额由系统按数量 × 预估单价计算</span>
            <span class="total-amount">预估总金额 <b>¥ {{ formatAmount(formTotalAmount) }}</b></span>
          </div>
        </section>
      </form>
      <template #footer>
        <button class="btn-ghost" @click="open = false">取消</button>
        <button class="btn-primary" :disabled="submitting" @click="submitForm">
          <svg v-if="submitting" class="w-4 h-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
          {{ submitting ? '保存中' : '保存' }}
        </button>
      </template>
    </Modal>

    <!-- 详情对话框 -->
    <Modal title="采购申请详情" v-model="detailOpen" width="880px">
      <div class="detail-head">
        <div>
          <p class="detail-no">{{ detail.requirementNo || '-' }}</p>
          <p class="detail-sub">采购员：{{ detail.buyerName || '-' }} · 创建时间：{{ detail.createTime || '-' }}</p>
        </div>
        <span class="status-tag" :class="statusClass(detail)">{{ statusText(detail) }}</span>
      </div>
      <div class="detail-grid">
        <div class="detail-field"><label>申请部门</label><span>{{ detail.applyDept || '-' }}</span></div>
        <div class="detail-field"><label>明细条数</label><span>{{ (detail.items || []).length }} 项</span></div>
        <div class="detail-field"><label>预估总金额</label><span class="amount-text">¥ {{ formatAmount(detail.totalAmount) }}</span></div>
        <div class="detail-field"><label>审批状态</label><span>{{ auditStateText(detail) }}</span></div>
        <div v-if="detail.auditStatus === 1 || detail.auditStatus === 2" class="detail-field"><label>审批人</label><span>{{ detail.auditByName || '-' }}</span></div>
        <div v-if="detail.auditStatus === 1 || detail.auditStatus === 2" class="detail-field"><label>审批时间</label><span>{{ detail.auditTime || '-' }}</span></div>
        <div v-if="detail.auditStatus === 1 || detail.auditStatus === 2" class="detail-field col-span-2"><label>审批意见</label><span>{{ detail.auditRemark || '-' }}</span></div>
        <div class="detail-field col-span-2"><label>备注</label><span>{{ detail.remark || '-' }}</span></div>
      </div>
      <div class="detail-section-title">申请明细</div>
      <table class="items-table readonly">
        <thead>
          <tr>
            <th>物料</th>
            <th class="cell-center">数量</th>
            <th class="cell-center">需求日期</th>
            <th class="cell-right">预估单价</th>
            <th class="cell-right">行金额</th>
            <th>备注</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="item in detail.items" :key="item.itemId">
            <td>
              <div class="party-cell">
                <span class="party-name">{{ item.materialName || '-' }}<span v-if="item.spec" class="material-spec"> / {{ item.spec }}</span></span>
                <span class="party-code">{{ item.materialCode || '-' }}<template v-if="item.unit"> · {{ item.unit }}</template></span>
              </div>
            </td>
            <td class="cell-center">{{ formatQuantity(item.quantity) }}</td>
            <td class="cell-center"><span class="time-text">{{ item.demandDate || '-' }}</span></td>
            <td class="cell-right"><span class="price-text">¥ {{ formatAmount(item.estPrice) }}</span></td>
            <td class="cell-right"><span class="amount-text">¥ {{ formatAmount(item.amount) }}</span></td>
            <td><span class="remark-text" :title="item.remark">{{ item.remark || '-' }}</span></td>
          </tr>
          <tr v-if="!(detail.items && detail.items.length)">
            <td colspan="6">
              <div class="empty-state small">
                <p class="text-xs text-slate-400">暂无明细</p>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
      <template #footer>
        <button v-if="canPrint(detail)" class="btn-ghost" :disabled="printing" @click="handlePrint(detail)">
          <svg v-if="printing" class="w-3.5 h-3.5 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
          <svg v-else class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="6 9 6 2 18 2 18 9"/><path d="M6 18H4a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2h-2"/><rect x="6" y="14" width="12" height="8"/></svg>
          {{ printing ? '加载中' : '打印' }}
        </button>
        <button class="btn-ghost" @click="detailOpen = false">关闭</button>
      </template>
    </Modal>

    <!-- 审批对话框（管理员使用） -->
    <ApprovalModal v-model="auditOpen" title="审批采购申请" :info="auditInfo" :loading="auditLoading" @submit="submitAudit"/>

    <!-- 转询价对话框 -->
    <ConvertInquiryModal v-model="convertOpen" :requirement-id="convertRequirementId" @converted="getList"/>

    <!-- 打印预览（弹窗预览后调用浏览器打印） -->
    <PrintPreview v-model="printOpen" :detail="printDetail"/>
  </div>
</template>

<script setup>
import {computed, onMounted, reactive, ref} from 'vue'
import {
  auditRequirement,
  deleteRequirementByIds,
  insertRequirement,
  selectRequirementById,
  selectRequirementList,
  submitRequirement,
  updateRequirement
} from '@/api/srm/purchaseRequirement'
import {selectMaterialList} from '@/api/srm/material'
import useUserStore from '@/stores/modules/userStore'
import {ElMessage, ElMessageBox} from '@/utils/toast'
import PrintPreview from './PrintPreview.vue'
import ConvertInquiryModal from './ConvertInquiryModal.vue'

const userStore = useUserStore()

//查询条件
const query = ref({
  pageNum: 1,
  pageSize: 10,
  requirementNo: '',
  applyDept: '',
  status: '',
  createTimeFrom: '',
  createTimeTo: ''
})

//采购申请列表与分页
const requirementList = ref([])
const total = ref(0)
const loading = ref(false)
const submitting = ref(false)

//物料下拉数据源（保存完整行数据，用于展示编码与单位）
const materialRows = ref([])

//物料下拉选项
const materialOptions = computed(() => materialRows.value.map(item => ({
  label: item.materialName + (item.spec ? ' / ' + item.spec : ''),
  value: item.materialId
})))

//状态筛选选项（PENDING/APPROVED/CONVERTED 为后续审批与转询价预留）
const statusOptions = [
  {label: '全部状态', value: ''},
  {label: '草稿', value: 'DRAFT'},
  {label: '待审批', value: 'PENDING'},
  {label: '已通过', value: 'APPROVED'},
  {label: '已转询价', value: 'CONVERTED'}
]

//状态英文枚举对应的展示文案与标签样式
const STATUS_MAP = {
  DRAFT: {text: '草稿', cls: 'is-draft'},
  PENDING: {text: '待审批', cls: 'is-pending'},
  APPROVED: {text: '已通过', cls: 'is-approved'},
  CONVERTED: {text: '已转询价', cls: 'is-converted'}
}

//当前登录用户是否管理员
const isAdmin = computed(() => userStore.roleName === 'admin')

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

//打印预览弹窗
const printOpen = ref(false)
const printDetail = ref({})
const printing = ref(false)

//转询价弹窗
const convertOpen = ref(false)
const convertRequirementId = ref(null)

//表单：主信息 + 明细
const form = reactive({
  requirementId: null,
  applyDept: '',
  remark: '',
  items: []
})

//校验提示
const errors = reactive({
  applyDept: '',
  items: ''
})

//创建一条空明细
const createEmptyItem = () => ({
  materialId: null,
  quantity: '',
  demandDate: '',
  estPrice: '',
  remark: ''
})

//状态文案：草稿且被驳回（auditStatus=2）显示已驳回
const statusText = (row) => {
  if (!row || !row.status) return '-'
  if (row.status === 'DRAFT' && row.auditStatus === 2) return '已驳回'
  return STATUS_MAP[row.status] ? STATUS_MAP[row.status].text : row.status
}

//状态标签样式
const statusClass = (row) => {
  if (!row || !row.status) return 'is-draft'
  if (row.status === 'DRAFT' && row.auditStatus === 2) return 'is-rejected'
  return STATUS_MAP[row.status] ? STATUS_MAP[row.status].cls : 'is-draft'
}

//仅草稿且本人（管理员不限）可编辑、删除
const canEdit = (row) => row.status === 'DRAFT' && (isAdmin.value || String(row.buyerId) === String(userStore.id))

//可提交审批：草稿且本人（管理员不限）
const canSubmit = (row) => canEdit(row)

//可打印：仅草稿与待审批（含被驳回退回草稿的单据）
const canPrint = (row) => !!row && (row.status === 'DRAFT' || row.status === 'PENDING')

//可审批：管理员且待审批
const canAudit = (row) => isAdmin.value && row.status === 'PENDING'

//可转询价：审批通过且本人（管理员不限）
const canConvert = (row) => !!row && row.status === 'APPROVED' && (isAdmin.value || String(row.buyerId) === String(userStore.id))

//审批状态文案（详情展示）
const auditStateText = (row) => {
  if (!row) return '-'
  if (row.status === 'PENDING') return '待审批'
  if (row.auditStatus === 1) return '已通过'
  if (row.auditStatus === 2) return '已驳回'
  return '未提交'
}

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

//行金额：数量 × 预估单价（仅前端预览，以后端计算结果为准）
const rowAmount = (item) => {
  const quantity = Number(item.quantity)
  const price = Number(item.estPrice)
  if (Number.isNaN(quantity) || Number.isNaN(price)) return 0
  return quantity * price
}

//表单预估总金额
const formTotalAmount = computed(() => form.items.reduce((sum, item) => sum + rowAmount(item), 0))

//审批弹窗单据摘要
const auditInfo = computed(() => {
  const row = auditRow.value || {}
  return {
    '申请单号': row.requirementNo || '-',
    '申请部门': row.applyDept || '-',
    '采购员': row.buyerName || '-',
    '预估总金额': '¥ ' + formatAmount(row.totalAmount)
  }
})

//物料辅助信息：编码 · 单位
const materialMeta = (materialId) => {
  const hit = materialRows.value.find(item => item.materialId === materialId)
  if (!hit) return ''
  return hit.materialCode + (hit.unit ? ' · ' + hit.unit : '')
}

//构造查询参数，空条件不传，避免后端收到空字符串
const buildQuery = () => {
  const params = {pageNum: query.value.pageNum, pageSize: query.value.pageSize}
  if (query.value.requirementNo) params.requirementNo = query.value.requirementNo.trim()
  if (query.value.applyDept) params.applyDept = query.value.applyDept.trim()
  if (query.value.status) params.status = query.value.status
  if (query.value.createTimeFrom) params.createTimeFrom = query.value.createTimeFrom
  if (query.value.createTimeTo) params.createTimeTo = query.value.createTimeTo
  return params
}

//加载采购申请列表
const getList = () => {
  loading.value = true
  selectRequirementList(buildQuery()).then(res => {
    requirementList.value = res.rows || []
    total.value = res.total || 0
  }).finally(() => { loading.value = false })
}

//加载物料下拉数据
const loadMaterialOptions = () => {
  selectMaterialList({pageNum: 1, pageSize: 1000}).then(res => {
    materialRows.value = res.rows || []
  })
}

const handleQuery = () => { query.value.pageNum = 1; getList() }

const resetQuery = () => {
  query.value.requirementNo = ''
  query.value.applyDept = ''
  query.value.status = ''
  query.value.createTimeFrom = ''
  query.value.createTimeTo = ''
  handleQuery()
}

//重置表单
const resetForm = () => {
  Object.assign(form, {
    requirementId: null,
    applyDept: '',
    remark: '',
    items: [createEmptyItem()]
  })
  Object.assign(errors, {applyDept: '', items: ''})
}

const handleInsert = () => {
  resetForm()
  title.value = '新增采购申请'
  open.value = true
}

//编辑：先查详情再回填
const handleUpdate = (row) => {
  selectRequirementById(row.requirementId).then(res => {
    const data = res.data || {}
    Object.assign(form, {
      requirementId: data.requirementId,
      applyDept: data.applyDept || '',
      remark: data.remark || '',
      items: (data.items || []).map(item => ({
        materialId: item.materialId != null ? item.materialId : null,
        quantity: item.quantity != null ? Number(item.quantity) : '',
        demandDate: item.demandDate || '',
        estPrice: item.estPrice != null ? Number(item.estPrice) : '',
        remark: item.remark || ''
      }))
    })
    Object.assign(errors, {applyDept: '', items: ''})
    title.value = '修改采购申请'
    open.value = true
  })
}

//查看详情
const handleDetail = (row) => {
  selectRequirementById(row.requirementId).then(res => {
    detail.value = res.data || {}
    detailOpen.value = true
  })
}

//打开打印预览：先拉取最新详情（含明细），再展示 A4 预览
const handlePrint = (row) => {
  if (printing.value || !canPrint(row) || !row.requirementId) return
  printing.value = true
  selectRequirementById(row.requirementId).then(res => {
    printDetail.value = res.data || {}
    printOpen.value = true
  }).catch(() => {}).finally(() => { printing.value = false })
}

const addItem = () => {
  form.items.push(createEmptyItem())
}

const removeItem = (index) => {
  form.items.splice(index, 1)
}

//表单校验（与后端规则保持一致）
const validateForm = () => {
  Object.assign(errors, {applyDept: '', items: ''})
  let valid = true
  if (!form.applyDept.trim()) {
    errors.applyDept = '请输入申请部门'
    valid = false
  }
  if (form.items.length === 0) {
    errors.items = '请至少添加一条申请明细'
    return false
  }
  for (let i = 0; i < form.items.length; i++) {
    const item = form.items[i]
    if (!item.materialId) {
      errors.items = `第 ${i + 1} 行：请选择物料`
      valid = false
      break
    }
    if (item.quantity === '' || item.quantity == null || Number(item.quantity) <= 0) {
      errors.items = `第 ${i + 1} 行：申请数量必须大于 0`
      valid = false
      break
    }
    if (!item.demandDate) {
      errors.items = `第 ${i + 1} 行：请选择需求日期`
      valid = false
      break
    }
    if (item.estPrice === '' || item.estPrice == null || Number(item.estPrice) < 0) {
      errors.items = `第 ${i + 1} 行：请输入不小于 0 的预估单价`
      valid = false
      break
    }
  }
  return valid
}

const submitForm = () => {
  if (!validateForm() || submitting.value) return
  const isEdit = form.requirementId != null
  const payload = {
    requirementId: form.requirementId,
    applyDept: form.applyDept.trim(),
    remark: form.remark ? form.remark.trim() : '',
    items: form.items.map(item => ({
      materialId: item.materialId,
      quantity: Number(item.quantity),
      demandDate: item.demandDate,
      estPrice: Number(item.estPrice),
      remark: item.remark ? item.remark.trim() : ''
    }))
  }
  submitting.value = true
  const request = isEdit ? updateRequirement(payload) : insertRequirement(payload)
  request.then(() => {
    ElMessage.success(isEdit ? '修改成功' : '新增成功')
    open.value = false
    getList()
  }).catch(() => {}).finally(() => { submitting.value = false })
}

//删除（物理删除，删除后不可恢复）
const handleDelete = (row) => {
  ElMessageBox.confirm(`确定删除采购申请「${row.requirementNo}」吗？删除后不可恢复。`, '系统提示', {
    confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning'
  }).then(() => {
    deleteRequirementByIds(row.requirementId).then(() => {
      ElMessage.success('删除成功')
      //删除当前页最后一条时回到上一页
      if (requirementList.value.length === 1 && query.value.pageNum > 1) {
        query.value.pageNum--
      }
      getList()
    })
  }).catch(() => {})
}

//提交审批（二次确认，提交后不可编辑）
const handleSubmitApproval = (row) => {
  ElMessageBox.confirm(`确定提交采购申请「${row.requirementNo}」进入审批吗？提交后不可编辑。`, '系统提示', {
    confirmButtonText: '确定提交', cancelButtonText: '取消', type: 'warning'
  }).then(() => {
    submitRequirement(row.requirementId).then(() => {
      ElMessage.success('已提交审批')
      getList()
    })
  }).catch(() => {})
}

//打开审批弹窗
const handleAudit = (row) => {
  auditRow.value = row
  auditOpen.value = true
}

//打开转询价弹窗
const handleConvert = (row) => {
  convertRequirementId.value = row.requirementId
  convertOpen.value = true
}

//提交审批结果（1 通过 / 2 驳回）
const submitAudit = ({auditStatus, auditRemark}) => {
  if (auditLoading.value) return
  auditLoading.value = true
  auditRequirement({requirementId: auditRow.value.requirementId, auditStatus, auditRemark}).then(() => {
    ElMessage.success(auditStatus === 1 ? '已通过审批' : '已驳回申请')
    auditOpen.value = false
    getList()
  }).catch(() => {}).finally(() => { auditLoading.value = false })
}

onMounted(() => {
  getList()
  loadMaterialOptions()
})
</script>

<style scoped>
.requirement-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

/* 卡片 */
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

/* 列对齐：组件内类名避免被 Tailwind 分层影响 */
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

.material-spec {
  font-weight: 400;
  color: #94a3b8;
}

.party-code {
  font-size: 11px;
  color: #94a3b8;
}

.dept-text {
  font-size: 13px;
  color: #334155;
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
  font-weight: 700;
  color: #0f172a;
  font-variant-numeric: tabular-nums;
}

.price-text {
  font-weight: 600;
  color: #334155;
  font-variant-numeric: tabular-nums;
}

.time-text {
  font-size: 12px;
  color: #475569;
  font-variant-numeric: tabular-nums;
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
  color: #047857;
  background: #ecfdf5;
}

.status-tag.is-converted {
  color: #1d4ed8;
  background: #eff6ff;
}

.status-tag.is-rejected {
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

.row-btn.edit {
  color: var(--color-primary);
}

.row-btn.edit:hover {
  background: var(--color-primary-bg, #f0f7ff);
}

.row-btn.submit {
  color: #b45309;
}

.row-btn.submit:hover {
  background: #fffbeb;
}

.row-btn.print {
  color: #1d4ed8;
}

.row-btn.print:hover:not(:disabled) {
  background: #eff6ff;
}

.row-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.row-btn.approve {
  color: #047857;
}

.row-btn.approve:hover {
  background: #ecfdf5;
}

.row-btn.convert {
  color: #0f766e;
}

.row-btn.convert:hover {
  background: #f0fdfa;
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

.empty-state.small {
  padding: 20px 0;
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

/* 明细编辑 */
.items-wrap {
  border: 1px solid #eef1f5;
  border-radius: 10px;
}

.items-table thead th:first-child {
  border-top-left-radius: 10px;
}

.items-table thead th:last-child {
  border-top-right-radius: 10px;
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
  vertical-align: top;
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
  width: 240px;
}

.col-qty {
  width: 98px;
}

.col-date {
  width: 138px;
}

.col-price {
  width: 108px;
}

.col-amount {
  width: 100px;
}

.col-actions {
  width: 82px;
}

.cell-input {
  padding: 7px 9px;
  font-size: 12px;
}

.material-meta {
  margin-top: 4px;
  font-size: 11px;
  color: #94a3b8;
}

.add-item-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: 100%;
  height: 42px;
  border: none;
  border-top: 1px dashed #e2e8f0;
  background: #fff;
  color: var(--color-primary);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: background 0.15s ease;
}

.add-item-btn:hover {
  background: var(--color-primary-bg, #f0f7ff);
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
  margin-left: 6px;
  font-size: 16px;
  color: #0f172a;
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
  gap: 12px 18px;
  margin-bottom: 20px;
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
}

.detail-section-title {
  margin-bottom: 10px;
  font-size: 13px;
  font-weight: 700;
  color: #1e293b;
}

.items-table.readonly td {
  padding: 10px 12px;
}
</style>
