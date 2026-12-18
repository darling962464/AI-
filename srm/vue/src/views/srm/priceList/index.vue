<template>
  <div class="app-container price-page">
    <!-- 查询条件 -->
    <section class="panel filter-panel">
      <div class="filter-grid">
        <!-- 供应商 -->
        <div class="field">
          <label class="field-label">供应商</label>
          <Select v-model="query.supplierId" :options="supplierOptions" placeholder="全部供应商" searchable/>
        </div>
        <!-- 物料 -->
        <div class="field">
          <label class="field-label">物料</label>
          <Select v-model="query.materialId" :options="materialOptions" placeholder="全部物料" searchable/>
        </div>
        <!-- 有效期状态 -->
        <div class="field">
          <label class="field-label">有效期状态</label>
          <Select v-model="query.statusType" :options="statusOptions" placeholder="全部状态"/>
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

    <!-- 价目列表 -->
    <section class="panel table-panel">
      <div class="table-head">
        <div class="flex items-center gap-2">
          <h2 class="table-title">价目列表</h2>
          <span class="count-pill subtle">{{ total }}</span>
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <span class="table-hint">同一供应商同一物料的价目有效期不允许重叠，到期前 30 天在列表标识</span>
          <button class="btn-primary btn-sm shrink-0" @click="handleInsert">
            <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
            新增价目
          </button>
        </div>
      </div>

      <div class="table-wrap">
        <!-- 加载遮罩 -->
        <div v-if="loading" class="absolute inset-0 bg-white/70 backdrop-blur-[1px] z-10 flex items-center justify-center">
          <div class="flex items-center gap-2.5 px-4 py-2.5 rounded-full bg-white border border-slate-100 shadow-[0_8px_24px_-12px_rgba(15,23,42,0.25)]">
            <svg class="w-4 h-4 animate-spin text-[var(--color-primary)]" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
            <span class="text-xs text-slate-500">正在加载价目...</span>
          </div>
        </div>

        <table class="price-table">
          <thead>
            <tr>
              <th>供应商</th>
              <th>物料</th>
              <th class="cell-right">含税单价</th>
              <th class="cell-center">税率</th>
              <th>生效日期</th>
              <th>失效日期</th>
              <th class="cell-center">状态</th>
              <th>备注</th>
              <th class="cell-right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in priceList" :key="row.priceId">
              <!-- 供应商 -->
              <td>
                <div class="party-cell">
                  <span class="party-name" :title="row.supplierName">{{ row.supplierName || '-' }}</span>
                  <span class="party-code">{{ row.supplierCode || '-' }}</span>
                </div>
              </td>
              <!-- 物料 -->
              <td>
                <div class="party-cell">
                  <span class="party-name" :title="row.materialName">{{ row.materialName || '-' }}<span v-if="row.materialSpec" class="material-spec"> / {{ row.materialSpec }}</span></span>
                  <span class="party-code">{{ row.materialCode || '-' }}<template v-if="row.unit"> · {{ row.unit }}</template></span>
                </div>
              </td>
              <!-- 含税单价 -->
              <td class="cell-right"><span class="price-text">¥ {{ formatPrice(row.price) }}</span></td>
              <!-- 税率 -->
              <td class="cell-center"><span class="tax-chip">{{ formatTaxRate(row.taxRate) }}</span></td>
              <!-- 生效日期 -->
              <td><span class="time-text">{{ row.startDate || '-' }}</span></td>
              <!-- 失效日期 -->
              <td><span class="time-text">{{ row.endDate || '-' }}</span></td>
              <!-- 状态 -->
              <td class="cell-center">
                <span class="status-tag" :class="STATUS_CLASS[row.expireStatus] || ''">{{ row.expireStatus || '-' }}</span>
              </td>
              <!-- 备注 -->
              <td><span class="remark-text" :title="row.remark">{{ row.remark || '-' }}</span></td>
              <!-- 操作 -->
              <td>
                <div class="row-actions">
                  <button class="row-btn edit" @click="handleUpdate(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                    编辑
                  </button>
                  <button class="row-btn danger" @click="handleDelete(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/><line x1="10" y1="11" x2="10" y2="17"/><line x1="14" y1="11" x2="14" y2="17"/></svg>
                    删除
                  </button>
                </div>
              </td>
            </tr>
            <!-- 空数据 -->
            <tr v-if="!loading && priceList.length === 0">
              <td colspan="9">
                <div class="empty-state">
                  <div class="empty-icon">
                    <svg class="w-7 h-7" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><line x1="12" y1="1" x2="12" y2="23"/><path d="M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6"/></svg>
                  </div>
                  <p class="text-sm font-medium text-slate-500">暂无价目数据</p>
                  <p class="text-xs text-slate-400">调整筛选条件，或点击右上角「新增价目」维护协议价</p>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- 分页 -->
      <pagination :total="total" v-model:page="query.pageNum" v-model:limit="query.pageSize" @pagination="getList"/>
    </section>

    <!-- 新增/修改对话框 -->
    <Modal :title="title" v-model="open" width="640px">
      <form class="form-body" @submit.prevent="submitForm">
        <section>
          <div class="form-section-title"><span class="bar"></span>价目信息</div>
          <div class="grid grid-cols-2 gap-4">
            <div class="col-span-2">
              <label class="form-label">供应商 <i v-if="form.priceId == null">*</i></label>
              <template v-if="form.priceId == null">
                <Select v-model="form.supplierId" :options="supplierOptions" placeholder="请选择供应商（仅合格状态）" :error="!!errors.supplierId" searchable search-placeholder="输入名称搜索供应商"/>
                <p v-if="errors.supplierId" class="form-error">{{ errors.supplierId }}</p>
              </template>
              <div v-else class="readonly-box">{{ selectedSupplierLabel }}</div>
            </div>
            <div class="col-span-2">
              <label class="form-label">物料 <i v-if="form.priceId == null">*</i></label>
              <template v-if="form.priceId == null">
                <Select v-model="form.materialId" :options="materialOptions" placeholder="请选择物料" :error="!!errors.materialId" searchable search-placeholder="输入名称/规格搜索物料"/>
                <p v-if="errors.materialId" class="form-error">{{ errors.materialId }}</p>
              </template>
              <div v-else class="readonly-box">{{ selectedMaterialLabel }}</div>
            </div>
            <div>
              <label class="form-label">含税单价 <i>*</i></label>
              <div class="tax-wrap">
                <input v-model="form.price" type="number" min="0" step="0.0001" placeholder="0.0000" class="form-input" :class="{ 'is-error': errors.price }"/>
                <span class="tax-suffix">元</span>
              </div>
              <p v-if="errors.price" class="form-error">{{ errors.price }}</p>
            </div>
            <div>
              <label class="form-label">税率</label>
              <div class="tax-wrap">
                <input v-model="form.taxRate" type="number" min="0" max="100" step="0.01" placeholder="默认取物料税率" class="form-input" :class="{ 'is-error': errors.taxRate }"/>
                <span class="tax-suffix">%</span>
              </div>
              <p v-if="errors.taxRate" class="form-error">{{ errors.taxRate }}</p>
            </div>
            <div>
              <label class="form-label">生效日期 <i>*</i></label>
              <input v-model="form.startDate" type="date" class="form-input" :class="{ 'is-error': errors.startDate }"/>
              <p v-if="errors.startDate" class="form-error">{{ errors.startDate }}</p>
            </div>
            <div>
              <label class="form-label">失效日期 <i>*</i></label>
              <input v-model="form.endDate" type="date" class="form-input" :class="{ 'is-error': errors.endDate }"/>
              <p v-if="errors.endDate" class="form-error">{{ errors.endDate }}</p>
            </div>
            <div class="col-span-2">
              <label class="form-label">备注</label>
              <textarea v-model="form.remark" rows="2" class="form-input" placeholder="填写调价原因、来源说明等（选填）"></textarea>
            </div>
          </div>
          <p class="form-tip">
            <svg class="w-3.5 h-3.5 flex-shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>
            新增时税率默认带出物料档案的默认税率，可按协议约定修改；编辑时供应商与物料不可更换，如需更换请删除后重新新增；同供应商同物料的价目有效期不允许重叠。
          </p>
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
  </div>
</template>

<script setup>
import {computed, onMounted, reactive, ref, watch} from 'vue'
import {
  deletePriceListByIds,
  insertPriceList,
  selectPriceListById,
  selectPriceListList,
  updatePriceList
} from '@/api/srm/priceList'
import {selectSupplierList} from '@/api/srm/supplier'
import {selectMaterialList} from '@/api/srm/material'
import {ElMessage, ElMessageBox} from '@/utils/toast'

//查询条件
const query = ref({
  pageNum: 1,
  pageSize: 10,
  supplierId: '',
  materialId: '',
  statusType: ''
})

//价目列表与分页
const priceList = ref([])
const total = ref(0)
const loading = ref(false)
const submitting = ref(false)

//下拉数据源（保存完整行数据，用于带出物料默认税率）
const supplierRows = ref([])
const materialRows = ref([])

//供应商下拉选项（仅合格供应商；首项为“全部”，供查询清空）
const supplierOptions = computed(() => [
  {label: '全部供应商', value: ''},
  ...supplierRows.value.map(item => ({label: item.supplierName, value: item.supplierId}))
])

//物料下拉选项（首项为“全部”，供查询清空）
const materialOptions = computed(() => [
  {label: '全部物料', value: ''},
  ...materialRows.value.map(item => ({
    label: item.materialName + (item.spec ? ' / ' + item.spec : ''),
    value: item.materialId
  }))
])

//有效期状态枚举（接口直接返回中文状态，筛选也传中文值）
const statusOptions = [
  {label: '全部状态', value: ''},
  {label: '未生效', value: '未生效'},
  {label: '生效中', value: '生效中'},
  {label: '即将到期', value: '即将到期'},
  {label: '已到期', value: '已到期'}
]

//中文状态对应的标签样式类
const STATUS_CLASS = {'未生效': 'is-not_start', '生效中': 'is-active', '即将到期': 'is-expiring', '已到期': 'is-expired'}

//弹窗
const open = ref(false)
const title = ref('')

//表单
const form = reactive({
  priceId: null,
  supplierId: null,
  materialId: null,
  price: '',
  taxRate: '',
  startDate: '',
  endDate: '',
  remark: ''
})

//校验提示
const errors = reactive({
  supplierId: '',
  materialId: '',
  price: '',
  taxRate: '',
  startDate: '',
  endDate: ''
})

//新增模式下切换物料时带出物料默认税率（编辑模式不覆盖已保存的协议税率）
//编辑时归属只读展示：从下拉数据源查找供应商/物料名称
const selectedSupplierLabel = computed(() => {
  const hit = supplierRows.value.find(item => item.supplierId === form.supplierId)
  return hit ? hit.supplierName + '（' + hit.supplierCode + '）' : '-'
})
const selectedMaterialLabel = computed(() => {
  const hit = materialRows.value.find(item => item.materialId === form.materialId)
  return hit ? hit.materialName + (hit.spec ? ' / ' + hit.spec : '') + '（' + hit.materialCode + '）' : '-'
})

watch(() => form.materialId, (materialId) => {
  if (materialId == null || form.priceId != null) return
  const material = materialRows.value.find(item => item.materialId === materialId)
  if (material && material.defaultTaxRate != null) {
    form.taxRate = Number(material.defaultTaxRate)
  }
})

//单价展示：保留 4 位小数
const formatPrice = (value) => {
  if (value == null || value === '') return '-'
  const num = Number(value)
  return Number.isNaN(num) ? '-' : num.toFixed(4)
}

//税率展示：13 → 13%，13.5 → 13.5%
const formatTaxRate = (rate) => {
  if (rate == null || rate === '') return '-'
  const num = parseFloat(rate)
  return Number.isNaN(num) ? '-' : num + '%'
}

//构造查询参数，空条件不传，避免后端收到空字符串
const buildQuery = () => {
  const params = {pageNum: query.value.pageNum, pageSize: query.value.pageSize}
  if (query.value.supplierId) params.supplierId = query.value.supplierId
  if (query.value.materialId) params.materialId = query.value.materialId
  if (query.value.statusType) params.statusType = query.value.statusType
  return params
}

//加载价目列表
const getList = () => {
  loading.value = true
  selectPriceListList(buildQuery()).then(res => {
    priceList.value = res.rows || []
    total.value = res.total || 0
  }).finally(() => { loading.value = false })
}

//加载供应商（仅合格）与物料下拉数据
const loadOptions = () => {
  selectSupplierList({pageNum: 1, pageSize: 1000, supplierStatus: 'QUALIFIED'}).then(res => {
    supplierRows.value = res.rows || []
  })
  selectMaterialList({pageNum: 1, pageSize: 1000}).then(res => {
    materialRows.value = res.rows || []
  })
}

const handleQuery = () => { query.value.pageNum = 1; getList() }

const resetQuery = () => {
  query.value.supplierId = ''
  query.value.materialId = ''
  query.value.statusType = ''
  handleQuery()
}

//重置表单
const resetForm = () => {
  Object.assign(form, {
    priceId: null,
    supplierId: null,
    materialId: null,
    price: '',
    taxRate: '',
    startDate: '',
    endDate: '',
    remark: ''
  })
  Object.assign(errors, {supplierId: '', materialId: '', price: '', taxRate: '', startDate: '', endDate: ''})
}

const handleInsert = () => {
  resetForm()
  title.value = '新增价目'
  open.value = true
}

//编辑：先查详情再回填
const handleUpdate = (row) => {
  selectPriceListById(row.priceId).then(res => {
    const data = res.data || {}
    Object.assign(form, {
      priceId: data.priceId,
      supplierId: data.supplierId != null ? data.supplierId : null,
      materialId: data.materialId != null ? data.materialId : null,
      price: data.price != null ? Number(data.price) : '',
      taxRate: data.taxRate != null ? Number(data.taxRate) : '',
      startDate: data.startDate || '',
      endDate: data.endDate || '',
      remark: data.remark || ''
    })
    Object.assign(errors, {supplierId: '', materialId: '', price: '', taxRate: '', startDate: '', endDate: ''})
    title.value = '修改价目'
    open.value = true
  })
}

//表单校验（与后端规则保持一致）
const validateForm = () => {
  let valid = true
  Object.assign(errors, {supplierId: '', materialId: '', price: '', taxRate: '', startDate: '', endDate: ''})
  //新增时供应商与物料必选；编辑时归属不可修改（以后端库中记录为准）
  if (form.priceId == null && !form.supplierId) {
    errors.supplierId = '请选择供应商'
    valid = false
  }
  if (form.priceId == null && !form.materialId) {
    errors.materialId = '请选择物料'
    valid = false
  }
  if (form.price === '' || form.price == null) {
    errors.price = '请输入含税单价'
    valid = false
  } else {
    const price = Number(form.price)
    if (Number.isNaN(price) || price <= 0) {
      errors.price = '含税单价必须大于 0'
      valid = false
    }
  }
  if (form.taxRate !== '' && form.taxRate != null) {
    const rate = Number(form.taxRate)
    if (Number.isNaN(rate) || rate < 0 || rate > 100) {
      errors.taxRate = '税率需在 0~100 之间'
      valid = false
    }
  }
  if (!form.startDate) {
    errors.startDate = '请选择生效日期'
    valid = false
  }
  if (!form.endDate) {
    errors.endDate = '请选择失效日期'
    valid = false
  }
  if (form.startDate && form.endDate && form.startDate > form.endDate) {
    errors.endDate = '失效日期不能早于生效日期'
    valid = false
  }
  return valid
}

const submitForm = () => {
  if (!validateForm() || submitting.value) return
  const isEdit = form.priceId != null
  const payload = {
    priceId: form.priceId,
    supplierId: form.supplierId,
    materialId: form.materialId,
    price: Number(form.price),
    taxRate: form.taxRate === '' || form.taxRate == null ? null : Number(form.taxRate),
    startDate: form.startDate,
    endDate: form.endDate,
    remark: form.remark ? form.remark.trim() : ''
  }
  submitting.value = true
  const request = isEdit ? updatePriceList(payload) : insertPriceList(payload)
  request.then(() => {
    ElMessage.success(isEdit ? '修改成功' : '新增成功')
    open.value = false
    getList()
  }).catch(() => {}).finally(() => { submitting.value = false })
}

//删除（物理删除，删除后不可恢复）
const handleDelete = (row) => {
  ElMessageBox.confirm(`确定删除「${row.supplierName}」的物料「${row.materialName}」价目吗？删除后不可恢复。`, '系统提示', {
    confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning'
  }).then(() => {
    deletePriceListByIds(row.priceId).then(() => {
      ElMessage.success('删除成功')
      //删除当前页最后一条时回到上一页
      if (priceList.value.length === 1 && query.value.pageNum > 1) {
        query.value.pageNum--
      }
      getList()
    })
  }).catch(() => {})
}

onMounted(() => {
  getList()
  loadOptions()
})
</script>

<style scoped>
.price-page {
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
  min-width: 200px;
}

.field-label {
  font-size: 12px;
  font-weight: 600;
  color: #64748b;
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

.price-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.price-table th {
  padding: 11px 16px;
  font-size: 12px;
  font-weight: 600;
  color: #64748b;
  text-align: left;
  background: #f8fafc;
  border-bottom: 1px solid #f1f5f9;
  white-space: nowrap;
}

.price-table td {
  padding: 12px 16px;
  border-bottom: 1px solid #f5f7fa;
  vertical-align: middle;
}

.price-table tbody tr:hover {
  background: #fafcff;
}

/* 列对齐：用组件内类名，避免被 Tailwind 工具类所在分层的优先级影响 */
.price-table th.cell-right,
.price-table td.cell-right {
  text-align: right;
}

.price-table th.cell-center,
.price-table td.cell-center {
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
  letter-spacing: 0.2px;
}

.price-text {
  font-weight: 700;
  color: #0f172a;
  font-variant-numeric: tabular-nums;
}

.tax-chip {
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

/* 状态标签（等宽居中，保证同一列上下对齐） */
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

.status-tag.is-active {
  color: #047857;
  background: #ecfdf5;
}

.status-tag.is-expiring {
  color: #b45309;
  background: #fffbeb;
}

.status-tag.is-expired {
  color: #b91c1c;
  background: #fef2f2;
}

.status-tag.is-not_start {
  color: #64748b;
  background: #f1f5f9;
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
  margin-top: 18px;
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

.form-input:disabled {
  color: #94a3b8;
  background: #f8fafc;
}

textarea.form-input {
  resize: vertical;
}

.readonly-box {
  padding: 8px 11px;
  font-size: 13px;
  color: #475569;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
}

.form-error {
  margin-top: 5px;
  font-size: 11px;
  color: #dc2626;
}

.form-tip {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  margin-top: 14px;
  padding: 9px 11px;
  font-size: 12px;
  line-height: 1.6;
  color: #64748b;
  background: #f8fafc;
  border: 1px solid #f1f5f9;
  border-radius: 8px;
}

.tax-wrap {
  position: relative;
}

.tax-wrap .form-input {
  padding-right: 34px;
}

.tax-suffix {
  position: absolute;
  right: 11px;
  top: 50%;
  transform: translateY(-50%);
  font-size: 12px;
  color: #94a3b8;
  pointer-events: none;
}
</style>
