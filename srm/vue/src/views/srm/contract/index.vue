<template>
  <div class="app-container contract-page">
    <!-- 查询条件 -->
    <section class="panel filter-panel">
      <div class="filter-grid">
        <div class="field">
          <label class="field-label">合同单号</label>
          <input v-model="query.contractNo" type="text" class="form-input" placeholder="输入合同单号搜索" @keyup.enter="handleQuery"/>
        </div>
        <div class="field">
          <label class="field-label">合同名称</label>
          <input v-model="query.contractName" type="text" class="form-input" placeholder="输入合同名称搜索" @keyup.enter="handleQuery"/>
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
          <label class="field-label">到期日期</label>
          <div class="date-range">
            <input v-model="query.expireDateFrom" type="date" class="form-input"/>
            <span class="date-sep">至</span>
            <input v-model="query.expireDateTo" type="date" class="form-input"/>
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

    <!-- 合同列表 -->
    <section class="panel table-panel">
      <div class="table-head">
        <div class="flex items-center gap-2">
          <h2 class="table-title">合同台账</h2>
          <span class="count-pill subtle">{{ total }}</span>
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <span class="table-hint">采购员仅能查看本人负责的合同；草稿可提交审批，审批中不可编辑；已生效合同到期前 30 天与已到期在列表标识</span>
          <button class="btn-primary btn-sm shrink-0" @click="handleInsert">
            <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
            新增合同
          </button>
        </div>
      </div>

      <div class="table-wrap">
        <!-- 加载遮罩 -->
        <div v-if="loading" class="absolute inset-0 bg-white/70 backdrop-blur-[1px] z-10 flex items-center justify-center">
          <div class="flex items-center gap-2.5 px-4 py-2.5 rounded-full bg-white border border-slate-100 shadow-[0_8px_24px_-12px_rgba(15,23,42,0.25)]">
            <svg class="w-4 h-4 animate-spin text-[var(--color-primary)]" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
            <span class="text-xs text-slate-500">正在加载合同...</span>
          </div>
        </div>

        <table class="data-table">
          <thead>
            <tr>
              <th>合同单号</th>
              <th>合同名称</th>
              <th>供应商</th>
              <th class="cell-right">合同金额</th>
              <th>有效期</th>
              <th class="cell-center">状态</th>
              <th>创建时间</th>
              <th class="cell-right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in contractList" :key="row.contractId">
              <!-- 合同单号 + 采购员 -->
              <td>
                <div class="party-cell">
                  <span class="party-name">{{ row.contractNo }}</span>
                  <span class="party-code">采购员：{{ row.buyerName || '-' }}</span>
                </div>
              </td>
              <!-- 合同名称 + 来源询价单 -->
              <td>
                <div class="party-cell">
                  <span class="party-name">{{ row.contractName }}</span>
                  <span class="party-code">{{ row.sourceInquiryNo ? '来源询价：' + row.sourceInquiryNo : '手工创建' }}</span>
                </div>
              </td>
              <!-- 供应商 -->
              <td>
                <div class="party-cell">
                  <span class="party-name">{{ row.supplierName || '-' }}</span>
                  <span class="party-code">{{ row.supplierCode || '-' }}</span>
                </div>
              </td>
              <!-- 合同金额 -->
              <td class="cell-right"><span class="amount-text">¥ {{ formatAmount(row.amount) }}</span></td>
              <!-- 有效期（已生效合同到期前 30 天与已到期附标识） -->
              <td>
                <div class="expire-cell">
                  <span class="time-text">{{ row.effectiveDate || '-' }} 至 {{ row.expireDate || '-' }}</span>
                  <span v-if="expireTag(row)" class="expire-tag" :class="expireTag(row).cls">{{ expireTag(row).text }}</span>
                </div>
              </td>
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
                  <button v-if="canSubmit(row)" class="row-btn submit" @click="handleSubmitApproval(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 2L11 13"/><path d="M22 2l-7 20-4-9-9-4 20-7z"/></svg>
                    提交审批
                  </button>
                  <button v-if="canAudit(row)" class="row-btn approve" @click="openAudit(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                    审批
                  </button>
                  <button v-if="canRegisterSign(row)" class="row-btn sign" @click="openSign(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 17c3-6 5-9 7-9s2 3 4 3 3-2 4-5"/><line x1="3" y1="21" x2="21" y2="21"/></svg>
                    登记签署
                  </button>
                  <button v-if="canTerminate(row)" class="row-btn danger" @click="openReason(row, 'terminate')">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                    终止
                  </button>
                  <button v-if="canCancel(row)" class="row-btn neutral" @click="openReason(row, 'cancel')">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>
                    作废
                  </button>
                  <button v-if="canEdit(row)" class="row-btn edit" @click="handleUpdate(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                    编辑
                  </button>
                  <button v-if="canEdit(row)" class="row-btn danger" @click="handleDelete(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2 2v2"/><line x1="10" y1="11" x2="10" y2="17"/><line x1="14" y1="11" x2="14" y2="17"/></svg>
                    删除
                  </button>
                </div>
              </td>
            </tr>
            <!-- 空数据 -->
            <tr v-if="!loading && contractList.length === 0">
              <td colspan="8">
                <div class="empty-state">
                  <div class="empty-icon">
                    <svg class="w-7 h-7" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                  </div>
                  <p class="text-sm font-medium text-slate-500">暂无合同</p>
                  <p class="text-xs text-slate-400">调整筛选条件，或点击右上角「新增合同」创建</p>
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
    <Modal :title="title" v-model="open" width="760px">
      <form class="form-body" @submit.prevent="submitForm">
        <section>
          <div class="form-section-title"><span class="bar"></span>合同信息</div>
          <div class="grid grid-cols-2 gap-4">
            <div class="col-span-2">
              <label class="form-label">合同名称 <i>*</i></label>
              <input v-model="form.contractName" type="text" class="form-input" :class="{ 'is-error': errors.contractName }" placeholder="如：紧固件年度采购合同"/>
              <p v-if="errors.contractName" class="form-error">{{ errors.contractName }}</p>
            </div>
            <div>
              <label class="form-label">供应商 <i>*</i></label>
              <Select v-model="form.supplierId" :options="qualifiedSupplierOptions" placeholder="请选择合格供应商" :error="!!errors.supplierId" searchable/>
              <p v-if="errors.supplierId" class="form-error">{{ errors.supplierId }}</p>
            </div>
            <div>
              <label class="form-label">合同金额（含税） <i>*</i></label>
              <input v-model="form.amount" type="number" min="0" step="0.01" class="form-input" :class="{ 'is-error': errors.amount }" placeholder="0.00"/>
              <p v-if="errors.amount" class="form-error">{{ errors.amount }}</p>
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
            <div class="col-span-2">
              <label class="form-label">付款条款</label>
              <textarea v-model="form.paymentTerms" rows="2" class="form-input" placeholder="如：月结 30 天（选填）"></textarea>
            </div>
          </div>
        </section>

        <section>
          <div class="form-section-title"><span class="bar"></span>合同文本与备注</div>
          <FileUpload v-model="form.contractFile" :limit="1"/>
          <div class="mt-4">
            <label class="form-label">备注</label>
            <input v-model="form.remark" type="text" class="form-input" placeholder="合同说明等（选填）"/>
          </div>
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
    <Modal title="合同详情" v-model="detailOpen" width="760px">
      <div v-if="detail.contractId" class="detail-body">
        <div class="detail-head">
          <div>
            <p class="detail-no">{{ detail.contractNo }}</p>
            <p class="detail-sub">{{ detail.contractName }}</p>
          </div>
          <span class="status-tag" :class="statusClass(detail)">{{ statusText(detail) }}</span>
        </div>

        <div class="detail-grid">
          <div class="detail-field">
            <label>供应商</label>
            <span>{{ detail.supplierName || '-' }}</span>
          </div>
          <div class="detail-field">
            <label>供应商编码</label>
            <span>{{ detail.supplierCode || '-' }}</span>
          </div>
          <div class="detail-field">
            <label>合同金额（含税）</label>
            <span class="detail-amount">¥ {{ formatAmount(detail.amount) }}</span>
          </div>
          <div class="detail-field">
            <label>负责采购员</label>
            <span>{{ detail.buyerName || '-' }}</span>
          </div>
          <div class="detail-field">
            <label>生效日期</label>
            <span>{{ detail.effectiveDate || '-' }}</span>
          </div>
          <div class="detail-field">
            <label>到期日期</label>
            <span class="detail-expire">
              {{ detail.expireDate || '-' }}
              <span v-if="expireTag(detail)" class="expire-tag" :class="expireTag(detail).cls">{{ expireTag(detail).text }}</span>
            </span>
          </div>
          <div class="detail-field">
            <label>签署日期</label>
            <span>{{ detail.signDate || '-' }}</span>
          </div>
          <div class="detail-field">
            <label>来源询价单</label>
            <span>{{ detail.sourceInquiryNo || '手工创建' }}</span>
          </div>
          <div class="detail-field">
            <label>审批状态</label>
            <span>{{ auditStateText(detail) }}</span>
          </div>
          <div v-if="detail.auditStatus === 1 || detail.auditStatus === 2" class="detail-field">
            <label>审批人</label>
            <span>{{ detail.auditByName || '-' }}</span>
          </div>
          <div v-if="detail.auditStatus === 1 || detail.auditStatus === 2" class="detail-field">
            <label>审批时间</label>
            <span>{{ detail.auditTime || '-' }}</span>
          </div>
          <div class="detail-field">
            <label>创建时间</label>
            <span>{{ detail.createTime || '-' }}</span>
          </div>
          <div v-if="detail.auditStatus === 1 || detail.auditStatus === 2" class="detail-field col-span-2">
            <label>审批意见</label>
            <span>{{ detail.auditRemark || '-' }}</span>
          </div>
          <div class="detail-field col-span-2">
            <label>付款条款</label>
            <span>{{ detail.paymentTerms || '-' }}</span>
          </div>
          <div class="detail-field col-span-2">
            <label>合同文本</label>
            <a v-if="detail.contractFile" :href="fileUrl(detail.contractFile)" target="_blank" class="file-link">
              <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M13 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z"/><polyline points="13 2 13 9 20 9"/></svg>
              查看合同文本
            </a>
            <span v-else>-</span>
          </div>
          <div v-if="detail.terminateReason" class="detail-field col-span-2">
            <label>{{ detail.status === 'TERMINATED' ? '终止原因' : '作废原因' }}</label>
            <span>{{ detail.terminateReason }}</span>
          </div>
          <div class="detail-field col-span-2">
            <label>备注</label>
            <span>{{ detail.remark || '-' }}</span>
          </div>
        </div>
      </div>
    </Modal>

    <!-- 登记签署对话框 -->
    <Modal title="登记签署" v-model="signOpen" width="560px">
      <div class="sign-summary">
        <div class="sign-summary-item"><span>合同单号</span><b>{{ signRow.contractNo || '-' }}</b></div>
        <div class="sign-summary-item"><span>合同名称</span><b>{{ signRow.contractName || '-' }}</b></div>
        <div class="sign-summary-item"><span>供应商</span><b>{{ signRow.supplierName || '-' }}</b></div>
        <div class="sign-summary-item"><span>到期日期</span><b>{{ signRow.expireDate || '-' }}</b></div>
      </div>
      <form class="form-body" @submit.prevent="submitSign">
        <div class="grid grid-cols-2 gap-4">
          <div>
            <label class="form-label">签署日期 <i>*</i></label>
            <input v-model="signForm.signDate" type="date" class="form-input" :class="{ 'is-error': signErrors.signDate }"/>
            <p v-if="signErrors.signDate" class="form-error">{{ signErrors.signDate }}</p>
          </div>
          <div>
            <label class="form-label">生效日期 <i>*</i></label>
            <input v-model="signForm.effectiveDate" type="date" class="form-input" :class="{ 'is-error': signErrors.effectiveDate }"/>
            <p v-if="signErrors.effectiveDate" class="form-error">{{ signErrors.effectiveDate }}</p>
          </div>
        </div>
        <p class="sign-tip">登记后合同状态置为「已生效」，生效日期不得晚于到期日期 {{ signRow.expireDate || '-' }}。</p>
      </form>
      <template #footer>
        <button class="btn-ghost" :disabled="signLoading" @click="signOpen = false">取消</button>
        <button class="btn-primary" :disabled="signLoading" @click="submitSign">
          <svg v-if="signLoading" class="w-4 h-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
          {{ signLoading ? '提交中' : '确认签署' }}
        </button>
      </template>
    </Modal>

    <!-- 终止/作废原因对话框 -->
    <Modal :title="reasonAction === 'terminate' ? '终止合同' : '作废合同'" v-model="reasonOpen" width="520px">
      <div class="sign-summary">
        <div class="sign-summary-item"><span>合同单号</span><b>{{ reasonRow.contractNo || '-' }}</b></div>
        <div class="sign-summary-item"><span>合同名称</span><b>{{ reasonRow.contractName || '-' }}</b></div>
        <div class="sign-summary-item"><span>供应商</span><b>{{ reasonRow.supplierName || '-' }}</b></div>
        <div class="sign-summary-item"><span>当前状态</span><b>{{ statusText(reasonRow) }}</b></div>
      </div>
      <form class="form-body" @submit.prevent="submitReason">
        <div>
          <label class="form-label">{{ reasonAction === 'terminate' ? '终止原因' : '作废原因' }} <i>*</i></label>
          <textarea v-model="reasonText" rows="4" class="form-input reason-textarea" :class="{ 'is-error': reasonError }" :placeholder="reasonAction === 'terminate' ? '如：供应商无法履约，填写终止原因' : '如：需求取消，填写作废原因'"></textarea>
          <p v-if="reasonError" class="form-error">{{ reasonError }}</p>
        </div>
        <p class="sign-tip">{{ reasonAction === 'terminate' ? '终止后合同状态置为「已终止」，不可恢复。' : '作废后合同状态置为「已作废」，不可恢复。' }}</p>
      </form>
      <template #footer>
        <button class="btn-ghost" :disabled="reasonSubmitting" @click="reasonOpen = false">取消</button>
        <button class="btn-primary" :disabled="reasonSubmitting" @click="submitReason">
          {{ reasonSubmitting ? '提交中' : '确定' }}
        </button>
      </template>
    </Modal>

    <!-- 审批对话框（管理员使用） -->
    <ApprovalModal v-model="auditOpen" title="审批合同" :info="auditInfo" :loading="auditLoading" @submit="submitAudit"/>
  </div>
</template>

<script setup>
import {computed, onMounted, reactive, ref} from 'vue'
import {
  auditContract,
  cancelContract,
  deleteContractByIds,
  insertContract,
  registerContractSign,
  selectContractById,
  selectContractList,
  submitContract,
  terminateContract,
  updateContract
} from '@/api/srm/contract'
import {selectSupplierList} from '@/api/srm/supplier'
import useUserStore from '@/stores/modules/userStore'
import {ElMessage, ElMessageBox} from '@/utils/toast'

const userStore = useUserStore()

//附件访问前缀
const baseUrl = import.meta.env.VITE_APP_BASE_API

//查询条件
const query = ref({
  pageNum: 1,
  pageSize: 10,
  contractNo: '',
  contractName: '',
  supplierId: null,
  status: '',
  expireDateFrom: '',
  expireDateTo: ''
})

//合同列表与分页
const contractList = ref([])
const total = ref(0)
const loading = ref(false)
const submitting = ref(false)

//供应商下拉数据源（页面初始化时加载一次）
const supplierRows = ref([])

//查询区供应商选项：全部供应商
const supplierOptions = computed(() => supplierRows.value.map(item => ({
  label: item.supplierName,
  value: item.supplierId
})))

//表单供应商选项：仅合格供应商可签约
const qualifiedSupplierOptions = computed(() => supplierRows.value
  .filter(item => item.supplierStatus === 'QUALIFIED')
  .map(item => ({
    label: item.supplierName + '（' + item.supplierCode + '）',
    value: item.supplierId
  })))

//状态筛选选项
const statusOptions = [
  {label: '全部状态', value: ''},
  {label: '草稿', value: 'DRAFT'},
  {label: '审批中', value: 'PENDING'},
  {label: '待签署', value: 'SIGNING'},
  {label: '已生效', value: 'EFFECTIVE'},
  {label: '已终止', value: 'TERMINATED'},
  {label: '已作废', value: 'CANCELLED'}
]

//状态英文枚举对应的展示文案与标签样式
const STATUS_MAP = {
  DRAFT: {text: '草稿', cls: 'is-draft'},
  PENDING: {text: '审批中', cls: 'is-pending'},
  SIGNING: {text: '待签署', cls: 'is-signing'},
  EFFECTIVE: {text: '已生效', cls: 'is-approved'},
  TERMINATED: {text: '已终止', cls: 'is-terminated'},
  CANCELLED: {text: '已作废', cls: 'is-cancelled'}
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

//登记签署弹窗
const signOpen = ref(false)
const signRow = ref({})
const signLoading = ref(false)

//终止/作废原因弹窗（action: terminate 终止 / cancel 作废）
const reasonOpen = ref(false)
const reasonAction = ref('terminate')
const reasonRow = ref({})
const reasonText = ref('')
const reasonError = ref('')
const reasonSubmitting = ref(false)

//表单
const form = reactive({
  contractId: null,
  supplierId: null,
  contractName: '',
  amount: '',
  effectiveDate: '',
  expireDate: '',
  paymentTerms: '',
  contractFile: '',
  remark: ''
})

//校验提示
const errors = reactive({
  supplierId: '',
  contractName: '',
  amount: '',
  effectiveDate: '',
  expireDate: ''
})

//登记签署表单
const signForm = reactive({
  signDate: '',
  effectiveDate: ''
})

//登记签署校验提示
const signErrors = reactive({
  signDate: '',
  effectiveDate: ''
})

//金额格式化（千分位 + 两位小数）
const formatAmount = (value) => {
  if (value == null || value === '') return '0.00'
  const num = Number(value)
  if (Number.isNaN(num)) return '0.00'
  return num.toFixed(2).replace(/\B(?=(\d{3})+(?!\d))/g, ',')
}

//审批弹窗单据摘要
const auditInfo = computed(() => {
  const row = auditRow.value || {}
  return {
    '合同单号': row.contractNo || '-',
    '合同名称': row.contractName || '-',
    '供应商': row.supplierName || '-',
    '合同金额': '¥ ' + formatAmount(row.amount)
  }
})

//状态文案：草稿且被驳回（auditStatus=2）显示已驳回
const statusText = (row) => {
  if (!row || !row.status) return '-'
  if (row.status === 'DRAFT' && row.auditStatus === 2) return '已驳回'
  return STATUS_MAP[row.status] ? STATUS_MAP[row.status].text : row.status
}

//状态标签样式：驳回退回草稿的单据单独标识
const statusClass = (row) => {
  if (!row || !row.status) return 'is-draft'
  if (row.status === 'DRAFT' && row.auditStatus === 2) return 'is-rejected'
  return STATUS_MAP[row.status] ? STATUS_MAP[row.status].cls : 'is-draft'
}

//审批状态文案（详情展示）
const auditStateText = (row) => {
  if (!row) return '-'
  if (row.status === 'PENDING') return '待审批'
  if (row.auditStatus === 1) return '已通过'
  if (row.auditStatus === 2) return '已驳回'
  return '未提交'
}

//仅草稿且本人（管理员不限）可编辑、删除
const canEdit = (row) => row.status === 'DRAFT' && (isAdmin.value || String(row.buyerId) === String(userStore.id))

//可提交审批：草稿且本人（管理员不限），驳回退回草稿可重新提交
const canSubmit = (row) => canEdit(row)

//可审批：管理员且审批中
const canAudit = (row) => isAdmin.value && row.status === 'PENDING'

//可登记签署：待签署状态且本人（管理员不限）
const canRegisterSign = (row) => row.status === 'SIGNING' && (isAdmin.value || String(row.buyerId) === String(userStore.id))

//状态流转（终止/作废）本人或管理员可操作
const canOperate = (row) => isAdmin.value || String(row.buyerId) === String(userStore.id)

//可终止：已生效状态且本人（管理员不限）
const canTerminate = (row) => row.status === 'EFFECTIVE' && canOperate(row)

//可作废：草稿状态且本人（管理员不限）
const canCancel = (row) => row.status === 'DRAFT' && canOperate(row)

//附件完整访问地址
const fileUrl = (path) => {
  if (!path) return ''
  if (path.startsWith('http')) return path
  return baseUrl + path
}

//构造查询参数，空条件不传，避免后端收到空字符串
const buildQuery = () => {
  const params = {pageNum: query.value.pageNum, pageSize: query.value.pageSize}
  if (query.value.contractNo) params.contractNo = query.value.contractNo.trim()
  if (query.value.contractName) params.contractName = query.value.contractName.trim()
  if (query.value.supplierId) params.supplierId = query.value.supplierId
  if (query.value.status) params.status = query.value.status
  if (query.value.expireDateFrom) params.expireDateFrom = query.value.expireDateFrom
  if (query.value.expireDateTo) params.expireDateTo = query.value.expireDateTo
  return params
}

//加载合同列表
const getList = () => {
  loading.value = true
  selectContractList(buildQuery()).then(res => {
    contractList.value = res.rows || []
    total.value = res.total || 0
  }).finally(() => { loading.value = false })
}

//加载供应商下拉数据
const loadSupplierOptions = () => {
  selectSupplierList({pageNum: 1, pageSize: 200}).then(res => {
    supplierRows.value = res.rows || []
  })
}

const handleQuery = () => { query.value.pageNum = 1; getList() }

const resetQuery = () => {
  query.value.contractNo = ''
  query.value.contractName = ''
  query.value.supplierId = null
  query.value.status = ''
  query.value.expireDateFrom = ''
  query.value.expireDateTo = ''
  handleQuery()
}

//重置表单
const resetForm = () => {
  Object.assign(form, {
    contractId: null,
    supplierId: null,
    contractName: '',
    amount: '',
    effectiveDate: '',
    expireDate: '',
    paymentTerms: '',
    contractFile: '',
    remark: ''
  })
  Object.assign(errors, {supplierId: '', contractName: '', amount: '', effectiveDate: '', expireDate: ''})
}

const handleInsert = () => {
  resetForm()
  title.value = '新增合同'
  open.value = true
}

const handleUpdate = (row) => {
  resetForm()
  Object.assign(form, {
    contractId: row.contractId,
    supplierId: row.supplierId,
    contractName: row.contractName,
    amount: row.amount,
    effectiveDate: row.effectiveDate,
    expireDate: row.expireDate,
    paymentTerms: row.paymentTerms || '',
    contractFile: row.contractFile || '',
    remark: row.remark || ''
  })
  title.value = '编辑合同'
  open.value = true
}

//表单校验
const validateForm = () => {
  Object.assign(errors, {supplierId: '', contractName: '', amount: '', effectiveDate: '', expireDate: ''})
  if (!form.contractName.trim()) errors.contractName = '请输入合同名称'
  if (!form.supplierId) errors.supplierId = '请选择供应商'
  if (form.amount === '' || form.amount === null) {
    errors.amount = '请输入合同金额'
  } else if (Number(form.amount) < 0) {
    errors.amount = '合同金额不能为负数'
  }
  if (!form.effectiveDate) errors.effectiveDate = '请选择生效日期'
  if (!form.expireDate) {
    errors.expireDate = '请选择到期日期'
  } else if (form.effectiveDate && form.expireDate < form.effectiveDate) {
    errors.expireDate = '到期日期不能早于生效日期'
  }
  return !Object.values(errors).some(Boolean)
}

//保存合同
const submitForm = () => {
  if (submitting.value) return
  if (!validateForm()) return
  submitting.value = true
  const payload = {
    contractId: form.contractId,
    supplierId: form.supplierId,
    contractName: form.contractName.trim(),
    amount: form.amount,
    effectiveDate: form.effectiveDate,
    expireDate: form.expireDate,
    paymentTerms: form.paymentTerms,
    contractFile: form.contractFile,
    remark: form.remark
  }
  const action = form.contractId ? updateContract : insertContract
  action(payload).then(res => {
    ElMessage.success(res.msg || '保存成功')
    open.value = false
    getList()
  }).finally(() => { submitting.value = false })
}

//查看详情
const handleDetail = (row) => {
  selectContractById(row.contractId).then(res => {
    detail.value = res.data || {}
    detailOpen.value = true
  })
}

//删除草稿合同
const handleDelete = (row) => {
  ElMessageBox.confirm(
    '删除后合同不可恢复，仅草稿状态可删除，是否继续？',
    '删除合同',
    {confirmButtonText: '确认删除', cancelButtonText: '取消', type: 'warning'}
  ).then(() => {
    deleteContractByIds(row.contractId).then(res => {
      ElMessage.success(res.msg || '删除成功')
      getList()
    })
  }).catch(() => {})
}

//提交审批（二次确认，提交后不可编辑）
const handleSubmitApproval = (row) => {
  ElMessageBox.confirm(`确定提交合同「${row.contractNo}」进入审批吗？提交后不可编辑。`, '系统提示', {
    confirmButtonText: '确定提交', cancelButtonText: '取消', type: 'warning'
  }).then(() => {
    submitContract(row.contractId).then(() => {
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
  auditContract({contractId: auditRow.value.contractId, auditStatus, auditRemark}).then(() => {
    ElMessage.success(auditStatus === 1 ? '已通过审批' : '已驳回合同')
    auditOpen.value = false
    getList()
  }).catch(() => {}).finally(() => { auditLoading.value = false })
}

//本地日期字符串（yyyy-MM-dd）
const todayStr = () => {
  const date = new Date()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}-${month}-${day}`
}

//到期标识：仅已生效合同计算，已过到期日期标「已到期」，30 天内到期标「即将到期」
const expireTag = (row) => {
  //非已生效合同或未填写到期日期时不标识，避免草稿、终止合同的到期日期误报
  if (!row || row.status !== 'EFFECTIVE' || !row.expireDate) return null
  //今天与 30 天预警线均转为本地 yyyy-MM-dd 字符串比较，避免时区误差
  const today = todayStr()
  //到期日期早于今天：已到期
  if (row.expireDate < today) return {text: '已到期', cls: 'is-expired'}
  //计算 30 天后日期作为即将到期预警线
  const warning = new Date()
  warning.setDate(warning.getDate() + 30)
  const warningMonth = String(warning.getMonth() + 1).padStart(2, '0')
  const warningDay = String(warning.getDate()).padStart(2, '0')
  const warningStr = `${warning.getFullYear()}-${warningMonth}-${warningDay}`
  //到期日期在 30 天预警线内：即将到期
  if (row.expireDate <= warningStr) return {text: '即将到期', cls: 'is-expiring'}
  //距离到期超过 30 天：不标识
  return null
}

//打开登记签署弹窗：签署日期默认今天，生效日期默认取合同当前生效日期
const openSign = (row) => {
  signRow.value = row
  signForm.signDate = todayStr()
  signForm.effectiveDate = row.effectiveDate || todayStr()
  Object.assign(signErrors, {signDate: '', effectiveDate: ''})
  signOpen.value = true
}

//提交登记签署（校验通过后合同置为已生效）
const submitSign = () => {
  if (signLoading.value) return
  Object.assign(signErrors, {signDate: '', effectiveDate: ''})
  if (!signForm.signDate) signErrors.signDate = '请选择签署日期'
  if (!signForm.effectiveDate) {
    signErrors.effectiveDate = '请选择生效日期'
  } else if (signRow.value.expireDate && signForm.effectiveDate > signRow.value.expireDate) {
    signErrors.effectiveDate = '生效日期不得晚于到期日期'
  }
  if (signErrors.signDate || signErrors.effectiveDate) return
  signLoading.value = true
  registerContractSign({
    contractId: signRow.value.contractId,
    signDate: signForm.signDate,
    effectiveDate: signForm.effectiveDate
  }).then(res => {
    ElMessage.success(res.msg || '已登记签署')
    signOpen.value = false
    getList()
  }).catch(() => {}).finally(() => { signLoading.value = false })
}

//打开终止/作废原因弹窗（action: terminate 终止 / cancel 作废）
const openReason = (row, action) => {
  reasonAction.value = action
  reasonRow.value = row
  reasonText.value = ''
  reasonError.value = ''
  reasonOpen.value = true
}

//提交终止/作废（原因必填）
const submitReason = () => {
  if (reasonSubmitting.value) return
  reasonError.value = ''
  if (!reasonText.value.trim()) {
    reasonError.value = reasonAction.value === 'terminate' ? '请输入终止原因' : '请输入作废原因'
    return
  }
  reasonSubmitting.value = true
  const payload = {
    contractId: reasonRow.value.contractId,
    terminateReason: reasonText.value.trim()
  }
  const action = reasonAction.value === 'terminate' ? terminateContract : cancelContract
  action(payload).then(res => {
    ElMessage.success(res.msg || '操作成功')
    reasonOpen.value = false
    getList()
  }).catch(() => {}).finally(() => { reasonSubmitting.value = false })
}

onMounted(() => {
  loadSupplierOptions()
  getList()
})
</script>

<style scoped>
.contract-page {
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

.status-tag.is-rejected {
  color: #c2410c;
  background: #fff7ed;
}

.status-tag.is-pending {
  color: #b45309;
  background: #fffbeb;
}

.status-tag.is-signing {
  color: #1d4ed8;
  background: #eff6ff;
}

.status-tag.is-approved {
  color: #047857;
  background: #ecfdf5;
}

.status-tag.is-terminated,
.status-tag.is-cancelled {
  color: #b91c1c;
  background: #fef2f2;
}

/* 到期标识 */
.expire-cell {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.expire-tag {
  display: inline-flex;
  align-items: center;
  width: fit-content;
  height: 18px;
  padding: 0 7px;
  font-size: 11px;
  font-weight: 600;
  border-radius: 999px;
  white-space: nowrap;
}

.expire-tag.is-expired {
  color: #b91c1c;
  background: #fef2f2;
}

.expire-tag.is-expiring {
  color: #c2410c;
  background: #fff7ed;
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

.row-btn.approve {
  color: #047857;
}

.row-btn.approve:hover {
  background: #ecfdf5;
}

.row-btn.sign {
  color: #0369a1;
}

.row-btn.sign:hover {
  background: #f0f9ff;
}

.row-btn.danger {
  color: #dc2626;
}

.row-btn.danger:hover {
  background: #fef2f2;
}

.row-btn.neutral {
  color: #64748b;
}

.row-btn.neutral:hover {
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

.detail-expire {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.file-link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 13px;
  color: var(--color-primary);
  text-decoration: none;
}

.file-link:hover {
  text-decoration: underline;
}

/* 登记签署摘要 */
.sign-summary {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px 16px;
  padding: 12px 14px;
  margin-bottom: 16px;
  background: #f8fafc;
  border: 1px solid #eef1f5;
  border-radius: 10px;
}

.sign-summary-item {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.sign-summary-item span {
  font-size: 11px;
  font-weight: 600;
  color: #94a3b8;
}

.sign-summary-item b {
  font-size: 13px;
  font-weight: 600;
  color: #1e293b;
  word-break: break-all;
}

.sign-tip {
  margin-top: 12px;
  font-size: 12px;
  color: #94a3b8;
}

/* 终止/作废原因输入框 */
.reason-textarea {
  resize: vertical;
  min-height: 96px;
  line-height: 1.6;
}
</style>
