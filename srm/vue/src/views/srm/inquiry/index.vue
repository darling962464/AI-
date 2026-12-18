<template>
  <div class="app-container inquiry-page">
    <!-- 查询条件 -->
    <section class="panel filter-panel">
      <div class="filter-grid">
        <div class="field">
          <label class="field-label">询价单号</label>
          <input v-model="query.inquiryNo" type="text" class="form-input" placeholder="输入询价单号搜索" @keyup.enter="handleQuery"/>
        </div>
        <div class="field">
          <label class="field-label">询价标题</label>
          <input v-model="query.title" type="text" class="form-input" placeholder="输入标题关键字搜索" @keyup.enter="handleQuery"/>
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

    <!-- 询价单列表 -->
    <section class="panel table-panel">
      <div class="table-head">
        <div class="flex items-center gap-2">
          <h2 class="table-title">询价单</h2>
          <span class="count-pill subtle">{{ total }}</span>
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <span class="table-hint">采购员仅能查看本人负责的询价单；草稿可编辑与删除，发布后可代录报价，截止后锁定录入</span>
          <button class="btn-primary btn-sm shrink-0" @click="handleInsert">
            <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
            新增询价单
          </button>
        </div>
      </div>

      <div class="table-wrap">
        <!-- 加载遮罩 -->
        <div v-if="loading" class="absolute inset-0 bg-white/70 backdrop-blur-[1px] z-10 flex items-center justify-center">
          <div class="flex items-center gap-2.5 px-4 py-2.5 rounded-full bg-white border border-slate-100 shadow-[0_8px_24px_-12px_rgba(15,23,42,0.25)]">
            <svg class="w-4 h-4 animate-spin text-[var(--color-primary)]" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
            <span class="text-xs text-slate-500">正在加载询价单...</span>
          </div>
        </div>

        <table class="data-table">
          <thead>
            <tr>
              <th>询价单号</th>
              <th>询价标题</th>
              <th class="cell-center">明细数</th>
              <th>报价截止时间</th>
              <th class="cell-center">状态</th>
              <th>创建时间</th>
              <th class="cell-right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in inquiryList" :key="row.inquiryId">
              <!-- 询价单号 + 采购员 -->
              <td>
                <div class="party-cell">
                  <span class="party-name">{{ row.inquiryNo }}</span>
                  <span class="party-code">采购员：{{ row.buyerName || '-' }}</span>
                </div>
              </td>
              <!-- 询价标题 -->
              <td><span class="title-text">{{ row.title || '-' }}</span></td>
              <!-- 明细数 -->
              <td class="cell-center"><span class="count-chip">{{ row.itemCount || 0 }} 项</span></td>
              <!-- 报价截止时间 -->
              <td><span class="time-text">{{ row.deadline || '-' }}</span></td>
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
                  <button v-if="canEdit(row)" class="row-btn invite" @click="handleInvite(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/><line x1="20" y1="8" x2="20" y2="14"/><line x1="23" y1="11" x2="17" y2="11"/></svg>
                    邀请
                  </button>
                  <button v-if="canEdit(row) && !row.requirementId" class="row-btn edit" @click="handleUpdate(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                    编辑
                  </button>
                  <button v-if="canOperate(row) && row.status === 'QUOTING'" class="row-btn invite" @click="handleQuote(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="8" y1="13" x2="16" y2="13"/><line x1="8" y1="17" x2="13" y2="17"/></svg>
                    报价
                  </button>
                  <button v-if="canOperate(row) && ['QUOTING', 'CLOSED_QUOTE', 'AWARDED'].includes(row.status)" class="row-btn invite" @click="handleCompare(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><line x1="12" y1="20" x2="12" y2="10"/><line x1="18" y1="20" x2="18" y2="4"/><line x1="6" y1="20" x2="6" y2="16"/></svg>
                    比价
                  </button>
                  <button v-if="canOperate(row) && row.status === 'DRAFT'" class="row-btn publish" @click="handlePublish(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 2L11 13"/><path d="M22 2l-7 20-4-9-9-4 20-7z"/></svg>
                    发布
                  </button>
                  <button v-if="canOperate(row) && row.status === 'QUOTING'" class="row-btn invite" @click="handleCloseQuote(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                    截止
                  </button>
                  <button v-if="canOperate(row) && row.status === 'CLOSED_QUOTE'" class="row-btn publish" @click="handleAward(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                    定标
                  </button>
                  <button v-if="canOperate(row) && row.status === 'AWARDED'" class="row-btn convert" @click="handleGenerateContract(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><path d="M9 15l2 2 4-4"/></svg>
                    生成合同
                  </button>
                  <button v-if="canOperate(row) && row.status === 'AWARDED'" class="row-btn convert" @click="handleGenerateOrder(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M6 2L3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4z"/><line x1="3" y1="6" x2="21" y2="6"/><path d="M16 10a4 4 0 0 1-8 0"/></svg>
                    生成订单
                  </button>
                  <button v-if="canOperate(row) && row.status === 'CLOSED_QUOTE'" class="row-btn danger" @click="openReason(row, 'fail')">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                    流标
                  </button>
                  <button v-if="canOperate(row) && (row.status === 'DRAFT' || row.status === 'QUOTING')" class="row-btn neutral" @click="openReason(row, 'cancel')">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>
                    关闭
                  </button>
                  <button v-if="canEdit(row) && !row.requirementId" class="row-btn danger" @click="handleDelete(row)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/><line x1="10" y1="11" x2="10" y2="17"/><line x1="14" y1="11" x2="14" y2="17"/></svg>
                    删除
                  </button>
                </div>
              </td>
            </tr>
            <!-- 空数据 -->
            <tr v-if="!loading && inquiryList.length === 0">
              <td colspan="7">
                <div class="empty-state">
                  <div class="empty-icon">
                    <svg class="w-7 h-7" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                  </div>
                  <p class="text-sm font-medium text-slate-500">暂无询价单</p>
                  <p class="text-xs text-slate-400">调整筛选条件，或点击右上角「新增询价单」创建</p>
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
          <div class="form-section-title"><span class="bar"></span>询价信息</div>
          <div class="grid grid-cols-2 gap-4">
            <div>
              <label class="form-label">询价标题 <i>*</i></label>
              <input v-model="form.title" type="text" class="form-input" :class="{ 'is-error': errors.title }" placeholder="如：常用紧固件询价"/>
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
              <input v-model="form.remark" type="text" class="form-input" placeholder="询价说明、用途等（选填）"/>
            </div>
          </div>
        </section>

        <section>
          <div class="form-section-title">
            <span class="bar"></span>询价明细
            <span class="items-count">共 {{ form.items.length }} 项</span>
          </div>
          <div class="items-wrap">
            <table class="items-table">
              <thead>
                <tr>
                  <th class="col-material">物料</th>
                  <th class="cell-center col-qty">数量</th>
                  <th class="cell-center col-date">需求日期</th>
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
            <span class="total-count">共 {{ form.items.length }} 项明细，物料、数量与需求日期为必填</span>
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
    <Modal title="询价单详情" v-model="detailOpen" width="880px">
      <div class="detail-head">
        <div>
          <p class="detail-no">{{ detail.inquiryNo || '-' }}</p>
          <p class="detail-sub">采购员：{{ detail.buyerName || '-' }} · 创建时间：{{ detail.createTime || '-' }}</p>
        </div>
        <span class="status-tag" :class="statusClass(detail)">{{ statusText(detail) }}</span>
      </div>
      <div class="detail-grid">
        <div class="detail-field"><label>询价标题</label><span>{{ detail.title || '-' }}</span></div>
        <div class="detail-field"><label>明细条数</label><span>{{ (detail.items || []).length }} 项</span></div>
        <div class="detail-field"><label>报价截止时间</label><span>{{ detail.deadline || '-' }}</span></div>
        <div class="detail-field"><label>来源采购申请</label><span>{{ detail.requirementNo || '手工创建' }}</span></div>
        <div class="detail-field"><label>付款条件</label><span>{{ detail.paymentTerms || '-' }}</span></div>
        <div class="detail-field"><label>交货要求</label><span>{{ detail.deliveryTerms || '-' }}</span></div>
        <div class="detail-field col-span-2"><label>备注</label><span>{{ detail.remark || '-' }}</span></div>
        <div v-if="detail.failReason" class="detail-field col-span-2"><label>流标原因</label><span>{{ detail.failReason }}</span></div>
        <div v-if="detail.cancelReason" class="detail-field col-span-2"><label>关闭原因</label><span>{{ detail.cancelReason }}</span></div>
      </div>
      <!-- 定标结果（已定标时展示） -->
      <template v-if="detail.status === 'AWARDED'">
        <div class="detail-section-title">定标结果</div>
        <div class="detail-grid">
          <div class="detail-field"><label>中标供应商</label><span>{{ detail.awardSupplierName || '-' }}</span></div>
          <div class="detail-field"><label>供应商编码</label><span>{{ detail.awardSupplierCode || '-' }}</span></div>
          <div class="detail-field"><label>中标金额（含税）</label><span>¥ {{ formatAmount(detail.awardTotalAmount) }}</span></div>
          <div class="detail-field"><label>定标时间</label><span>{{ detail.awardTime || '-' }}</span></div>
          <div class="detail-field col-span-2"><label>定标理由</label><span>{{ detail.awardReason || '-' }}</span></div>
        </div>
      </template>
      <div class="detail-section-title">询价明细</div>
      <table class="items-table readonly">
        <thead>
          <tr>
            <th>物料</th>
            <th class="cell-center">数量</th>
            <th class="cell-center">需求日期</th>
            <th>备注</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="item in (detail.items || [])" :key="item.itemId">
            <td>
              <div class="party-cell">
                <span class="party-name">{{ item.materialName }} <span v-if="item.spec" class="material-spec">/ {{ item.spec }}</span></span>
                <span class="party-code">{{ item.materialCode }}{{ item.unit ? ' · ' + item.unit : '' }}</span>
              </div>
            </td>
            <td class="cell-center"><span class="count-chip">{{ formatQuantity(item.quantity) }}</span></td>
            <td class="cell-center"><span class="time-text">{{ item.demandDate || '-' }}</span></td>
            <td><span class="remark-text">{{ item.remark || '-' }}</span></td>
          </tr>
          <tr v-if="!(detail.items || []).length">
            <td colspan="4">
              <div class="empty-state small">
                <p class="text-xs text-slate-400">暂无询价明细</p>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
      <div class="detail-section-title">受邀供应商</div>
      <table class="items-table readonly">
        <thead>
          <tr>
            <th>供应商</th>
            <th class="cell-center">等级</th>
            <th class="cell-center">状态</th>
            <th class="cell-center">报价情况</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="s in detailSuppliers" :key="s.supplierId">
            <td>
              <div class="party-cell">
                <span class="party-name">{{ s.supplierName }}</span>
                <span class="party-code">{{ s.supplierCode }}</span>
              </div>
            </td>
            <td class="cell-center"><span class="remark-text">{{ supplierLevelText(s.supplierLevel) }}</span></td>
            <td class="cell-center"><span class="status-tag" :class="supplierStatusClass(s.supplierStatus)">{{ supplierStatusText(s.supplierStatus) }}</span></td>
            <td class="cell-center"><span class="count-chip">{{ s.quoted ? '已报价' : '未报价' }}</span></td>
          </tr>
          <tr v-if="!detailSuppliers.length">
            <td colspan="4">
              <div class="empty-state small">
                <p class="text-xs text-slate-400">暂无受邀供应商</p>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
      <p v-if="detail.inviteRemark" class="invite-tip">邀请不足 2 家原因：{{ detail.inviteRemark }}</p>
    </Modal>

    <!-- 邀请供应商对话框 -->
    <Modal title="邀请供应商" v-model="inviteOpen" width="900px">
      <div class="invite-toolbar">
        <div class="field">
          <label class="field-label">添加合格供应商</label>
          <Select v-model="invitePickId" :options="inviteCandidateOptions" placeholder="选择供应商加入邀请名单" searchable search-placeholder="输入名称/编码搜索"/>
        </div>
      </div>
      <table class="items-table readonly">
        <thead>
          <tr>
            <th>供应商</th>
            <th class="cell-center">等级</th>
            <th class="cell-center">状态</th>
            <th class="cell-center">报价情况</th>
            <th class="cell-center">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="s in inviteList" :key="s.supplierId">
            <td>
              <div class="party-cell">
                <span class="party-name">{{ s.supplierName }}</span>
                <span class="party-code">{{ s.supplierCode }}</span>
              </div>
            </td>
            <td class="cell-center"><span class="remark-text">{{ supplierLevelText(s.supplierLevel) }}</span></td>
            <td class="cell-center"><span class="status-tag" :class="supplierStatusClass(s.supplierStatus)">{{ supplierStatusText(s.supplierStatus) }}</span></td>
            <td class="cell-center"><span class="count-chip">{{ s.quoted ? '已报价' : '未报价' }}</span></td>
            <td class="cell-center">
              <button type="button" class="row-btn danger" @click="removeInvite(s.supplierId)">
                <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                移除
              </button>
            </td>
          </tr>
          <tr v-if="!inviteList.length">
            <td colspan="5">
              <div class="empty-state small">
                <p class="text-xs text-slate-400">尚未邀请供应商，请从上方选择加入</p>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
      <div v-if="inviteList.length < 2" class="invite-remark">
        <label class="form-label">邀请不足 2 家原因 <i>*</i></label>
        <input v-model="inviteRemark" type="text" class="form-input" :class="{ 'is-error': inviteErrors.remark }" placeholder="邀请供应商不足 2 家，请填写原因"/>
        <p v-if="inviteErrors.remark" class="form-error">{{ inviteErrors.remark }}</p>
      </div>
      <p class="invite-tip">只有状态为「合格」的供应商可被邀请；邀请满 2 家后原因可不填。</p>
      <template #footer>
        <button class="btn-ghost" @click="inviteOpen = false">取消</button>
        <button class="btn-primary" :disabled="inviteSubmitting" @click="submitInvite">
          <svg v-if="inviteSubmitting" class="w-4 h-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
          {{ inviteSubmitting ? '保存中' : '保存邀请' }}
        </button>
      </template>
    </Modal>

    <!-- 流标/关闭原因对话框 -->
    <Modal :title="reasonAction === 'fail' ? '流标询价单' : '关闭询价单'" v-model="reasonOpen" width="520px">
      <form class="form-body" @submit.prevent="submitReason">
        <div class="reason-section">
          <p class="reason-sub">询价单号：{{ reasonNo }}</p>
          <label class="form-label">{{ reasonAction === 'fail' ? '流标原因' : '关闭原因' }} <i>*</i></label>
          <textarea v-model="reasonText" rows="4" class="form-input reason-textarea" :class="{ 'is-error': reasonError }" :placeholder="reasonAction === 'fail' ? '如：无有效报价，填写流标原因' : '如：需求取消，填写关闭原因'"></textarea>
          <p v-if="reasonError" class="form-error">{{ reasonError }}</p>
        </div>
      </form>
      <template #footer>
        <button class="btn-ghost" @click="reasonOpen = false">取消</button>
        <button class="btn-primary" :disabled="reasonSubmitting" @click="submitReason">
          {{ reasonSubmitting ? '提交中' : '确定' }}
        </button>
      </template>
    </Modal>

    <!-- 代录报价对话框 -->
    <QuotationModal v-model="quotationOpen" :inquiry="quotationInquiry" :material-rows="materialRows" @saved="handleQuotationSaved"/>

    <!-- 比价对话框 -->
    <ComparisonModal v-model="comparisonOpen" :inquiry="comparisonInquiry"/>

    <!-- 定标对话框 -->
    <AwardModal v-model="awardOpen" :inquiry="awardTarget" @saved="handleAwardSaved"/>

    <!-- 生成合同草稿对话框 -->
    <ContractFromInquiryModal v-model="contractOpen" :inquiry="contractTarget" @saved="handleContractSaved"/>

    <!-- 生成订单草稿对话框 -->
    <OrderFromInquiryModal v-model="orderOpen" :inquiry="orderTarget" @saved="handleOrderSaved"/>
  </div>
</template>

<script setup>
import {computed, onMounted, reactive, ref, watch} from 'vue'
import {
  cancelInquiry,
  closeQuote,
  deleteInquiryByIds,
  failInquiry,
  insertInquiry,
  publishInquiry,
  saveInquirySuppliers,
  selectInquiryById,
  selectInquiryList,
  selectInquirySupplierList,
  updateInquiry
} from '@/api/srm/inquiry'
import {selectMaterialList} from '@/api/srm/material'
import {selectSupplierList} from '@/api/srm/supplier'
import QuotationModal from './QuotationModal.vue'
import ComparisonModal from './ComparisonModal.vue'
import AwardModal from './AwardModal.vue'
import ContractFromInquiryModal from './ContractFromInquiryModal.vue'
import OrderFromInquiryModal from '@/views/srm/order/OrderFromInquiryModal.vue'
import useUserStore from '@/stores/modules/userStore'
import {ElMessage, ElMessageBox} from '@/utils/toast'

const userStore = useUserStore()

//查询条件
const query = ref({
  pageNum: 1,
  pageSize: 10,
  inquiryNo: '',
  title: '',
  status: '',
  createTimeFrom: '',
  createTimeTo: ''
})

//询价单列表与分页
const inquiryList = ref([])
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

//状态筛选选项
const statusOptions = [
  {label: '全部状态', value: ''},
  {label: '草稿', value: 'DRAFT'},
  {label: '报价中', value: 'QUOTING'},
  {label: '已截止', value: 'CLOSED_QUOTE'},
  {label: '已定标', value: 'AWARDED'},
  {label: '已流标', value: 'FAILED'},
  {label: '已关闭', value: 'CANCELLED'}
]

//状态英文枚举对应的展示文案与标签样式
const STATUS_MAP = {
  DRAFT: {text: '草稿', cls: 'is-draft'},
  QUOTING: {text: '报价中', cls: 'is-quoting'},
  CLOSED_QUOTE: {text: '已截止', cls: 'is-closed'},
  AWARDED: {text: '已定标', cls: 'is-awarded'},
  FAILED: {text: '已流标', cls: 'is-failed'},
  CANCELLED: {text: '已关闭', cls: 'is-cancelled'}
}

//供应商分级展示文案
const SUPPLIER_LEVEL_MAP = {
  STRATEGIC: '战略',
  CORE: '核心',
  GENERAL: '普通',
  BACKUP: '备选'
}

//供应商状态展示文案与标签样式
const SUPPLIER_STATUS_MAP = {
  QUALIFIED: {text: '合格', cls: 'is-awarded'},
  SUSPENDED: {text: '暂停', cls: 'is-closed'},
  ELIMINATED: {text: '淘汰', cls: 'is-cancelled'},
  BLACKLIST: {text: '黑名单', cls: 'is-failed'}
}

//当前登录用户是否管理员
const isAdmin = computed(() => userStore.roleName === 'admin')

//新增/编辑弹窗
const open = ref(false)
const title = ref('')

//详情弹窗
const detailOpen = ref(false)
const detail = ref({})

//详情弹窗内的受邀供应商列表
const detailSuppliers = ref([])

//表单：主信息 + 明细
const form = reactive({
  inquiryId: null,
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

//邀请供应商弹窗
const inviteOpen = ref(false)
const inviteSubmitting = ref(false)
//当前正在邀请的询价单ID
const inviteInquiryId = ref(null)
//供应商下拉选中值（选中后加入名单并清空）
const invitePickId = ref(null)
//邀请名单与不足2家原因
const inviteList = ref([])
const inviteRemark = ref('')

//邀请弹窗校验提示
const inviteErrors = reactive({
  remark: ''
})

//流标/关闭原因弹窗（action: fail 流标 / cancel 关闭）
const reasonOpen = ref(false)
const reasonAction = ref('fail')
const reasonInquiryId = ref(null)
const reasonNo = ref('')
const reasonText = ref('')
const reasonError = ref('')
const reasonSubmitting = ref(false)

//代录报价弹窗
const quotationOpen = ref(false)
//当前要代录报价的询价单详情（含明细）
const quotationInquiry = ref({})

//比价弹窗
const comparisonOpen = ref(false)
//当前要比价的询价单（列表行，弹窗内按 inquiryId 加载）
const comparisonInquiry = ref({})

//定标弹窗
const awardOpen = ref(false)
//当前要定标的询价单（列表行，弹窗内按 inquiryId 加载）
const awardTarget = ref({})

//生成合同草稿弹窗
const contractOpen = ref(false)
//当前要生成合同的询价单（列表行，弹窗内按 inquiryId 加载）
const contractTarget = ref({})

//生成订单草稿弹窗
const orderOpen = ref(false)
//当前要生成订单的询价单（列表行，弹窗内按 inquiryId 加载）
const orderTarget = ref({})

//合格供应商下拉数据源（页面初始化时加载一次）
const supplierRows = ref([])

//邀请候选：合格且不在当前邀请名单内的供应商
const inviteCandidateOptions = computed(() => supplierRows.value
  .filter(s => s.supplierStatus === 'QUALIFIED'
    && !inviteList.value.some(item => item.supplierId === s.supplierId))
  .map(s => ({
    label: s.supplierName + ' / ' + s.supplierCode,
    value: s.supplierId
  })))

//创建一条空明细
const createEmptyItem = () => ({
  materialId: null,
  quantity: '',
  demandDate: '',
  remark: ''
})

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

//供应商分级文案
const supplierLevelText = (level) => SUPPLIER_LEVEL_MAP[level] || level || '-'

//供应商状态文案
const supplierStatusText = (status) => {
  if (!status) return '-'
  return SUPPLIER_STATUS_MAP[status] ? SUPPLIER_STATUS_MAP[status].text : status
}

//供应商状态标签样式
const supplierStatusClass = (status) => {
  if (!status) return 'is-cancelled'
  return SUPPLIER_STATUS_MAP[status] ? SUPPLIER_STATUS_MAP[status].cls : 'is-cancelled'
}

//仅草稿且本人（管理员不限）可编辑、删除
const canEdit = (row) => row.status === 'DRAFT' && (isAdmin.value || String(row.buyerId) === String(userStore.id))

//状态流转（发布/截止/流标/关闭）本人或管理员可操作
const canOperate = (row) => isAdmin.value || String(row.buyerId) === String(userStore.id)

//后端时间格式（yyyy-MM-dd HH:mm:ss）转 datetime-local 输入值（yyyy-MM-ddTHH:mm）
const toDatetimeLocal = (value) => {
  if (!value) return ''
  return String(value).replace(' ', 'T').slice(0, 16)
}

//datetime-local 输入值（yyyy-MM-ddTHH:mm）转后端时间格式（yyyy-MM-dd HH:mm:ss）
const toBackendDatetime = (value) => {
  if (!value) return ''
  const normalized = value.replace(' ', 'T').replace('T', ' ')
  return normalized.length === 16 ? normalized + ':00' : normalized
}

//数量展示：去掉多余的 0
const formatQuantity = (value) => {
  if (value == null || value === '') return '-'
  const num = Number(value)
  return Number.isNaN(num) ? '-' : String(parseFloat(num.toFixed(4)))
}

//金额展示：保留 2 位
const formatAmount = (value) => {
  if (value == null || value === '') return '0.00'
  const num = Number(value)
  return Number.isNaN(num) ? '0.00' : num.toFixed(2)
}

//物料辅助信息：编码 · 单位
const materialMeta = (materialId) => {
  const hit = materialRows.value.find(item => item.materialId === materialId)
  if (!hit) return ''
  return hit.materialCode + (hit.unit ? ' · ' + hit.unit : '')
}

//构造查询参数，空条件不传，避免后端收到空字符串
const buildQuery = () => {
  const params = {pageNum: query.value.pageNum, pageSize: query.value.pageSize}
  if (query.value.inquiryNo) params.inquiryNo = query.value.inquiryNo.trim()
  if (query.value.title) params.title = query.value.title.trim()
  if (query.value.status) params.status = query.value.status
  if (query.value.createTimeFrom) params.createTimeFrom = query.value.createTimeFrom
  if (query.value.createTimeTo) params.createTimeTo = query.value.createTimeTo
  return params
}

//加载询价单列表
const getList = () => {
  loading.value = true
  selectInquiryList(buildQuery()).then(res => {
    inquiryList.value = res.rows || []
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
  query.value.inquiryNo = ''
  query.value.title = ''
  query.value.status = ''
  query.value.createTimeFrom = ''
  query.value.createTimeTo = ''
  handleQuery()
}

//重置表单
const resetForm = () => {
  Object.assign(form, {
    inquiryId: null,
    title: '',
    deadline: '',
    paymentTerms: '',
    deliveryTerms: '',
    remark: '',
    items: [createEmptyItem()]
  })
  Object.assign(errors, {title: '', deadline: '', items: ''})
}

const handleInsert = () => {
  resetForm()
  title.value = '新增询价单'
  open.value = true
}

//编辑：先查详情再回填
const handleUpdate = (row) => {
  selectInquiryById(row.inquiryId).then(res => {
    const data = res.data || {}
    Object.assign(form, {
      inquiryId: data.inquiryId,
      title: data.title || '',
      deadline: toDatetimeLocal(data.deadline),
      paymentTerms: data.paymentTerms || '',
      deliveryTerms: data.deliveryTerms || '',
      remark: data.remark || '',
      items: (data.items || []).map(item => ({
        materialId: item.materialId != null ? item.materialId : null,
        quantity: item.quantity != null ? Number(item.quantity) : '',
        demandDate: item.demandDate || '',
        remark: item.remark || ''
      }))
    })
    Object.assign(errors, {title: '', deadline: '', items: ''})
    title.value = '修改询价单'
    open.value = true
  })
}

//查看详情
const handleDetail = (row) => {
  selectInquiryById(row.inquiryId).then(res => {
    detail.value = res.data || {}
    detailOpen.value = true
  })
  //单独加载受邀供应商，失败时置空避免展示上一条询价单的数据
  selectInquirySupplierList(row.inquiryId).then(res => {
    detailSuppliers.value = res.data || []
  }).catch(() => { detailSuppliers.value = [] })
}

//加载合格供应商下拉数据（仅邀请弹窗使用，初始化加载一次）
const loadSupplierOptions = () => {
  selectSupplierList({pageNum: 1, pageSize: 1000, supplierStatus: 'QUALIFIED'}).then(res => {
    supplierRows.value = res.rows || []
  })
}

//打开邀请供应商弹窗，回填已邀请名单与原因
const handleInvite = (row) => {
  inviteInquiryId.value = row.inquiryId
  invitePickId.value = null
  inviteRemark.value = row.inviteRemark || ''
  Object.assign(inviteErrors, {remark: ''})
  inviteList.value = []
  inviteOpen.value = true
  selectInquirySupplierList(row.inquiryId).then(res => {
    inviteList.value = res.data || []
  })
}

//选中供应商后加入邀请名单（自动去重，加载中不重复加入）
watch(invitePickId, (val) => {
  if (val == null) return
  //按ID查找供应商下拉数据源
  const hit = supplierRows.value.find(s => s.supplierId === val)
  //供应商存在且不在名单内时加入
  if (hit && !inviteList.value.some(item => item.supplierId === hit.supplierId)) {
    inviteList.value.push({
      supplierId: hit.supplierId,
      supplierCode: hit.supplierCode,
      supplierName: hit.supplierName,
      supplierLevel: hit.supplierLevel,
      supplierStatus: hit.supplierStatus,
      quoted: 0
    })
  }
  //清空选中值，便于继续添加
  invitePickId.value = null
})

//从邀请名单移除供应商
const removeInvite = (supplierId) => {
  inviteList.value = inviteList.value.filter(item => item.supplierId !== supplierId)
}

//保存邀请名单（草稿整单覆盖保存）
const submitInvite = () => {
  //防止重复提交
  if (inviteSubmitting.value) return
  //重置校验提示
  Object.assign(inviteErrors, {remark: ''})
  //至少邀请一家供应商
  if (inviteList.value.length === 0) {
    ElMessage.warning('请至少邀请一家供应商')
    return
  }
  //不足两家时必须填写原因（与后端规则一致）
  if (inviteList.value.length < 2 && !inviteRemark.value.trim()) {
    inviteErrors.remark = '邀请供应商不足 2 家，请填写原因'
    return
  }
  //提交参数：询价单ID + 原因 + 供应商ID列表
  const payload = {
    inquiryId: inviteInquiryId.value,
    inviteRemark: inviteRemark.value.trim(),
    suppliers: inviteList.value.map(item => ({supplierId: item.supplierId}))
  }
  inviteSubmitting.value = true
  saveInquirySuppliers(payload).then(() => {
    ElMessage.success('邀请保存成功')
    inviteOpen.value = false
    getList()
  }).catch(() => {}).finally(() => { inviteSubmitting.value = false })
}

const addItem = () => {
  form.items.push(createEmptyItem())
}

const removeItem = (index) => {
  form.items.splice(index, 1)
}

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
    errors.items = '请至少添加一条询价明细'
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
      errors.items = `第 ${i + 1} 行：询价数量必须大于 0`
      valid = false
      break
    }
    if (!item.demandDate) {
      errors.items = `第 ${i + 1} 行：请选择需求日期`
      valid = false
      break
    }
  }
  return valid
}

const submitForm = () => {
  if (!validateForm() || submitting.value) return
  const isEdit = form.inquiryId != null
  const payload = {
    inquiryId: form.inquiryId,
    title: form.title.trim(),
    deadline: toBackendDatetime(form.deadline),
    paymentTerms: form.paymentTerms ? form.paymentTerms.trim() : '',
    deliveryTerms: form.deliveryTerms ? form.deliveryTerms.trim() : '',
    remark: form.remark ? form.remark.trim() : '',
    items: form.items.map(item => ({
      materialId: item.materialId,
      quantity: Number(item.quantity),
      demandDate: item.demandDate,
      remark: item.remark ? item.remark.trim() : ''
    }))
  }
  submitting.value = true
  const request = isEdit ? updateInquiry(payload) : insertInquiry(payload)
  request.then(() => {
    ElMessage.success(isEdit ? '修改成功' : '新增成功')
    open.value = false
    getList()
  }).catch(() => {}).finally(() => { submitting.value = false })
}

//删除（物理删除，删除后不可恢复）
const handleDelete = (row) => {
  ElMessageBox.confirm(`确定删除询价单「${row.inquiryNo}」吗？删除后不可恢复。`, '系统提示', {
    confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning'
  }).then(() => {
    deleteInquiryByIds(row.inquiryId).then(() => {
      ElMessage.success('删除成功')
      //删除当前页最后一条时回到上一页
      if (inquiryList.value.length === 1 && query.value.pageNum > 1) {
        query.value.pageNum--
      }
      getList()
    })
  }).catch(() => {})
}

//发布：草稿 → 报价中（二次确认）
const handlePublish = (row) => {
  ElMessageBox.confirm(`确定发布询价单「${row.inquiryNo}」吗？发布后进入报价中，不可再编辑明细。`, '系统提示', {
    confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning'
  }).then(() => {
    publishInquiry(row.inquiryId).then(() => {
      ElMessage.success('发布成功')
      getList()
    })
  }).catch(() => {})
}

//截止报价：报价中 → 已截止（二次确认）
const handleCloseQuote = (row) => {
  ElMessageBox.confirm(`确定截止询价单「${row.inquiryNo}」的报价吗？截止后不可再录入报价。`, '系统提示', {
    confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning'
  }).then(() => {
    closeQuote(row.inquiryId).then(() => {
      ElMessage.success('已截止报价')
      getList()
    })
  }).catch(() => {})
}

//打开流标/关闭原因弹窗（action: fail 流标 / cancel 关闭）
const openReason = (row, action) => {
  reasonAction.value = action
  reasonInquiryId.value = row.inquiryId
  reasonNo.value = row.inquiryNo
  reasonText.value = ''
  reasonError.value = ''
  reasonOpen.value = true
}

//打开代录报价弹窗：先查询价单详情（含明细），再交给弹窗组件加载报价
const handleQuote = (row) => {
  selectInquiryById(row.inquiryId).then(res => {
    quotationInquiry.value = res.data || {}
    quotationOpen.value = true
  })
}

//报价保存成功：刷新列表（受邀供应商的已报价标记由后端回写）
const handleQuotationSaved = () => {
  getList()
}

//打开比价弹窗：把当前行传入，由弹窗自行加载比价数据
const handleCompare = (row) => {
  comparisonInquiry.value = row
  comparisonOpen.value = true
}

//打开定标弹窗：把当前行传入，由弹窗自行加载比价数据
const handleAward = (row) => {
  awardTarget.value = row
  awardOpen.value = true
}

//定标成功：刷新列表
const handleAwardSaved = () => {
  getList()
}

//打开发起合同草稿弹窗
const handleGenerateContract = (row) => {
  contractTarget.value = row
  contractOpen.value = true
}

//合同草稿生成成功：刷新列表
const handleContractSaved = () => {
  getList()
}

//打开发起订单草稿弹窗
const handleGenerateOrder = (row) => {
  orderTarget.value = row
  orderOpen.value = true
}

//订单草稿生成成功：刷新列表
const handleOrderSaved = () => {
  getList()
}

//提交流标/关闭原因
const submitReason = () => {
  //防止重复提交
  if (reasonSubmitting.value) return
  //原因必填
  if (!reasonText.value.trim()) {
    reasonError.value = reasonAction.value === 'fail' ? '请填写流标原因' : '请填写关闭原因'
    return
  }
  reasonSubmitting.value = true
  //流标与关闭分别调用对应接口
  const request = reasonAction.value === 'fail'
    ? failInquiry({inquiryId: reasonInquiryId.value, failReason: reasonText.value.trim()})
    : cancelInquiry({inquiryId: reasonInquiryId.value, cancelReason: reasonText.value.trim()})
  request.then(() => {
    ElMessage.success(reasonAction.value === 'fail' ? '已流标' : '已关闭')
    reasonOpen.value = false
    getList()
  }).catch(() => {}).finally(() => { reasonSubmitting.value = false })
}

onMounted(() => {
  getList()
  loadMaterialOptions()
  loadSupplierOptions()
})
</script>

<style scoped>
.inquiry-page {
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

.title-text {
  display: inline-block;
  max-width: 260px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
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

/* 状态标签（本期只有草稿，其余状态样式为后续流转预留） */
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

.status-tag.is-quoting {
  color: #0f766e;
  background: #e4f4f2;
}

.status-tag.is-closed {
  color: #b45309;
  background: #fffbeb;
}

.status-tag.is-awarded {
  color: #047857;
  background: #ecfdf5;
}

.status-tag.is-failed {
  color: #b91c1c;
  background: #fef2f2;
}

.status-tag.is-cancelled {
  color: #64748b;
  background: #e2e8f0;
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

.row-btn.danger {
  color: #dc2626;
}

.row-btn.danger:hover {
  background: #fef2f2;
}

.row-btn.invite {
  color: #0f766e;
}

.row-btn.invite:hover {
  background: #e4f4f2;
}

.row-btn.publish {
  color: #047857;
}

.row-btn.publish:hover {
  background: #ecfdf5;
}

.row-btn.convert {
  color: #0f766e;
}

.row-btn.convert:hover {
  background: #e4f4f2;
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

/* 流标/关闭原因弹窗 */
.reason-section {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.reason-sub {
  font-size: 12px;
  color: #64748b;
}

.reason-textarea {
  resize: vertical;
  min-height: 96px;
  line-height: 1.6;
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
  width: 260px;
}

.col-qty {
  width: 110px;
}

.col-date {
  width: 150px;
}

.col-remark {
  width: 200px;
}

.col-actions {
  width: 90px;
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

/* 受邀供应商区块标题与上方明细表格的间距 */
.items-table.readonly + .detail-section-title {
  margin-top: 16px;
}

/* 邀请供应商弹窗 */
.invite-toolbar {
  margin-bottom: 12px;
}

.invite-toolbar .field {
  min-width: 0;
}

.invite-remark {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-top: 14px;
}

.invite-tip {
  margin-top: 10px;
  font-size: 12px;
  color: #94a3b8;
}
</style>
