<template>
  <div class="app-container material-page">
    <!-- 查询条件 -->
    <section class="panel filter-panel">
      <div class="filter-grid">
        <!-- 物料编码 -->
        <div class="field">
          <label class="field-label">物料编码</label>
          <div class="input-wrap">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
            <input v-model="query.materialCode" class="field-input has-icon" placeholder="输入编码搜索" @keyup.enter="handleQuery"/>
          </div>
        </div>
        <!-- 物料名称 -->
        <div class="field">
          <label class="field-label">物料名称</label>
          <div class="input-wrap">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M20.59 13.41l-7.17 7.17a2 2 0 0 1-2.83 0L2 12V2h10l8.59 8.59a2 2 0 0 1 0 2.82z"/><line x1="7" y1="7" x2="7.01" y2="7"/></svg>
            <input v-model="query.materialName" class="field-input has-icon" placeholder="输入名称搜索" @keyup.enter="handleQuery"/>
          </div>
        </div>
        <!-- 所属分类 -->
        <div class="field">
          <label class="field-label">所属分类</label>
          <TreeSelect v-model="query.categoryId" :categories="enabledCategories" placeholder="全部分类"/>
        </div>
        <!-- 关键件 -->
        <div class="field">
          <label class="field-label">关键件</label>
          <Select v-model="query.isKeyMaterial" :options="keyFilterOptions"/>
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

    <!-- 物料列表 -->
    <section class="panel table-panel">
      <!-- 列表头 -->
      <div class="table-head">
        <div class="flex items-center gap-2">
          <h2 class="table-title">物料列表</h2>
          <span class="count-pill subtle">{{ total }}</span>
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <!-- 已选分类 -->
          <span v-if="query.categoryId" class="filter-chip max-w-[300px]">
            <svg class="w-3 h-3 flex-shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z"/></svg>
            <span class="truncate">{{ selectedCategoryPath || '已选分类' }}</span>
            <button aria-label="清除分类筛选" title="清除分类筛选" @click="clearCategory">
              <svg class="w-3 h-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
            </button>
          </span>
          <!-- 已选关键件 -->
          <span v-if="query.isKeyMaterial !== ''" class="filter-chip">
            {{ query.isKeyMaterial === 1 ? '关键件' : '普通件' }}
            <button aria-label="清除关键件筛选" title="清除关键件筛选" @click="clearKeyFilter">
              <svg class="w-3 h-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
            </button>
          </span>
          <span v-if="!query.categoryId && query.isKeyMaterial === ''" class="table-hint">支持按编码、名称、分类与关键件组合筛选</span>
          <button class="btn-ghost btn-sm shrink-0" @click="handleImportOpen">
            <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="17 8 12 3 7 8"/><line x1="12" y1="3" x2="12" y2="15"/></svg>
            导入
          </button>
          <button class="btn-ghost btn-sm shrink-0" :disabled="exportLoading" @click="handleExport">
            <svg v-if="!exportLoading" class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
            <svg v-else class="w-3.5 h-3.5 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
            {{ exportLoading ? '导出中...' : '导出' }}
          </button>
          <button class="btn-primary btn-sm shrink-0" @click="handleInsert">
            <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
            新增物料
          </button>
        </div>
      </div>

      <div class="table-wrap">
        <!-- 加载遮罩 -->
        <div v-if="loading" class="absolute inset-0 bg-white/70 backdrop-blur-[1px] z-10 flex items-center justify-center">
          <div class="flex items-center gap-2.5 px-4 py-2.5 rounded-full bg-white border border-slate-100 shadow-[0_8px_24px_-12px_rgba(15,23,42,0.25)]">
            <svg class="w-4 h-4 animate-spin text-[var(--color-primary)]" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
            <span class="text-xs text-slate-500">正在加载物料...</span>
          </div>
        </div>

        <table class="material-table">
          <thead>
            <tr>
              <th>物料编码</th>
              <th>物料信息</th>
              <th>单位</th>
              <th>所属分类</th>
              <th class="text-center">关键件</th>
              <th class="text-center">默认税率</th>
              <th>创建时间</th>
              <th class="text-right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in materialList" :key="row.materialId">
              <!-- 编码 + 复制 -->
              <td>
                <div class="code-cell">
                  <button class="code-link" title="查看物料详情" @click="handleView(row)">{{ row.materialCode }}</button>
                  <button class="copy-btn" title="复制物料编码" aria-label="复制物料编码" @click="copyCode(row.materialCode)">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="9" y="9" width="13" height="13" rx="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>
                  </button>
                </div>
              </td>
              <!-- 名称 + 规格 -->
              <td>
                <div class="name-cell">
                  <span class="name-text" :title="row.materialName">{{ row.materialName }}</span>
                  <span v-if="row.spec" class="spec-text" :title="row.spec">{{ row.spec }}</span>
                </div>
              </td>
              <!-- 单位 -->
              <td><span class="unit-text">{{ row.unit || '-' }}</span></td>
              <!-- 分类 -->
              <td>
                <div class="category-cell" :title="row.categoryPath">
                  <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z"/></svg>
                  <span>{{ row.categoryPath || '-' }}</span>
                </div>
              </td>
              <!-- 关键件 -->
              <td class="text-center">
                <span v-if="row.isKeyMaterial === 1" class="key-badge on"><i class="dot"></i>关键件</span>
                <span v-else class="key-badge off">普通件</span>
              </td>
              <!-- 税率 -->
              <td class="text-center"><span class="tax-chip">{{ formatTaxRate(row.defaultTaxRate) }}</span></td>
              <!-- 创建时间 -->
              <td><span class="time-text">{{ row.createTime || '-' }}</span></td>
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
            <tr v-if="!loading && materialList.length === 0">
              <td colspan="8">
                <div class="empty-state">
                  <div class="empty-icon">
                    <svg class="w-7 h-7" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z"/><polyline points="3.27 6.96 12 12.01 20.73 6.96"/><line x1="12" y1="22.08" x2="12" y2="12"/></svg>
                  </div>
                  <p class="text-sm font-medium text-slate-500">暂无物料数据</p>
                  <p class="text-xs text-slate-400">调整筛选条件，或点击右上角「新增物料」开始维护</p>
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
    <Modal :title="title" v-model="open" width="680px">
      <form class="form-body" @submit.prevent="submitForm">
        <!-- 基础信息 -->
        <section>
          <div class="form-section-title"><span class="bar"></span>基础信息</div>
          <!-- 新增时提示编码由系统生成 -->
          <p v-if="form.materialId == null" class="form-tip">
            <svg class="w-3.5 h-3.5 flex-shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>
            物料编码将在保存后由系统自动生成（MAT + 8 位 UUID）
          </p>
          <div class="grid grid-cols-2 gap-4">
            <div v-if="form.materialId != null" class="col-span-2">
              <label class="form-label">物料编码</label>
              <input :value="form.materialCode" disabled class="form-input"/>
            </div>
            <div>
              <label class="form-label">物料名称 <i>*</i></label>
              <input v-model="form.materialName" class="form-input" :class="{ 'is-error': errors.materialName }" placeholder="请输入物料名称"/>
              <p v-if="errors.materialName" class="form-error">{{ errors.materialName }}</p>
            </div>
            <div>
              <label class="form-label">计量单位 <i>*</i></label>
              <input v-model="form.unit" class="form-input" :class="{ 'is-error': errors.unit }" placeholder="如：个、件、kg"/>
              <p v-if="errors.unit" class="form-error">{{ errors.unit }}</p>
            </div>
            <div class="col-span-2">
              <label class="form-label">规格型号</label>
              <input v-model="form.spec" class="form-input" placeholder="请输入规格型号，如 M6×20 304不锈钢"/>
            </div>
          </div>
        </section>

        <!-- 分类与质量 -->
        <section>
          <div class="form-section-title"><span class="bar"></span>分类与质量</div>
          <div class="grid grid-cols-2 gap-4">
            <div class="col-span-2">
              <label class="form-label">物料分类 <i>*</i></label>
              <TreeSelect v-model="form.categoryId" :categories="allCategories" :disabled-ids="disabledCategoryIds" placeholder="请选择物料分类" :error="!!errors.categoryId"/>
              <p v-if="errors.categoryId" class="form-error">{{ errors.categoryId }}</p>
            </div>
            <div>
              <label class="form-label">物料类型</label>
              <div class="switch-box">
                <span class="switch-label">{{ form.isKeyMaterial === 1 ? '关键件' : '普通件' }}</span>
                <button type="button" role="switch" :aria-checked="form.isKeyMaterial === 1" class="switch" :class="{ 'is-on': form.isKeyMaterial === 1 }" @click="toggleKeyMaterial">
                  <span class="knob"></span>
                </button>
              </div>
            </div>
            <div>
              <label class="form-label">默认税率</label>
              <div class="tax-wrap">
                <input v-model="form.defaultTaxRate" type="number" min="0" max="100" step="0.01" placeholder="13" class="form-input" :class="{ 'is-error': errors.defaultTaxRate }"/>
                <span class="tax-suffix">%</span>
              </div>
              <p v-if="errors.defaultTaxRate" class="form-error">{{ errors.defaultTaxRate }}</p>
            </div>
            <div v-if="form.isKeyMaterial === 1" class="col-span-2">
              <label class="form-label">检验要求 <i>*</i></label>
              <textarea v-model="form.inspectRequirement" rows="3" class="form-input" :class="{ 'is-error': errors.inspectRequirement }" placeholder="请输入抽检比例、检验项目、判定标准等"></textarea>
              <p v-if="errors.inspectRequirement" class="form-error">{{ errors.inspectRequirement }}</p>
            </div>
          </div>
        </section>

        <!-- 补充信息 -->
        <section>
          <div class="form-section-title"><span class="bar"></span>补充信息</div>
          <label class="form-label">备注</label>
          <textarea v-model="form.remark" rows="2" class="form-input" placeholder="填写其他需要说明的信息（选填）"></textarea>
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

    <!-- 物料详情弹窗 -->
    <Modal title="物料详情" v-model="detailOpen" width="640px">
      <!-- 详情头部 -->
      <div class="detail-hero">
        <div class="detail-avatar">{{ (detail.materialName || '物').trim().charAt(0) }}</div>
        <div class="min-w-0 flex-1">
          <div class="flex flex-wrap items-center gap-2">
            <h4 class="detail-name">{{ detail.materialName || '-' }}</h4>
            <span v-if="detail.isKeyMaterial === 1" class="key-badge on"><i class="dot"></i>关键件</span>
            <span v-else class="key-badge off">普通件</span>
          </div>
          <div class="flex flex-wrap items-center gap-2 mt-1.5">
            <span class="detail-code">{{ detail.materialCode || '-' }}</span>
            <span class="tax-chip">{{ formatTaxRate(detail.defaultTaxRate) }}</span>
          </div>
          <div class="detail-meta">
            <span>分类：{{ detail.categoryPath || '-' }}</span>
            <span>创建：{{ detail.createTime || '-' }}</span>
          </div>
        </div>
      </div>

      <!-- 基本信息 -->
      <section class="detail-section">
        <div class="detail-head"><span class="bar"></span><h5>基本信息</h5></div>
        <div class="detail-grid">
          <div class="detail-field">
            <span class="detail-label">物料名称</span>
            <span class="detail-value">{{ detail.materialName || '-' }}</span>
          </div>
          <div class="detail-field">
            <span class="detail-label">计量单位</span>
            <span class="detail-value">{{ detail.unit || '-' }}</span>
          </div>
          <div class="detail-field col-span-2">
            <span class="detail-label">规格型号</span>
            <span class="detail-value">{{ detail.spec || '-' }}</span>
          </div>
          <div class="detail-field col-span-2">
            <span class="detail-label">所属分类</span>
            <span class="detail-value">{{ detail.categoryPath || '-' }}</span>
          </div>
        </div>
      </section>

      <!-- 质量与税率 -->
      <section class="detail-section">
        <div class="detail-head"><span class="bar"></span><h5>质量与税率</h5></div>
        <div class="detail-grid">
          <div class="detail-field">
            <span class="detail-label">物料类型</span>
            <span class="detail-value">{{ detail.isKeyMaterial === 1 ? '关键件' : '普通件' }}</span>
          </div>
          <div class="detail-field">
            <span class="detail-label">默认税率</span>
            <span class="detail-value">{{ formatTaxRate(detail.defaultTaxRate) }}</span>
          </div>
          <div v-if="detail.isKeyMaterial === 1" class="detail-field col-span-2">
            <span class="detail-label">检验要求</span>
            <span class="detail-value whitespace-pre-line">{{ detail.inspectRequirement || '-' }}</span>
          </div>
        </div>
      </section>

      <!-- 补充信息 -->
      <section class="detail-section">
        <div class="detail-head"><span class="bar"></span><h5>补充信息</h5></div>
        <div class="detail-grid">
          <div class="detail-field col-span-2">
            <span class="detail-label">备注</span>
            <span class="detail-value whitespace-pre-line">{{ detail.remark || '-' }}</span>
          </div>
          <div class="detail-field col-span-2">
            <span class="detail-label">创建时间</span>
            <span class="detail-value">{{ detail.createTime || '-' }}</span>
          </div>
        </div>
      </section>

      <template #footer>
        <button class="btn-ghost" @click="detailOpen = false">关闭</button>
        <button class="btn-primary" @click="handleEditFromDetail">编辑物料</button>
      </template>
    </Modal>

    <!-- 导入物料弹窗 -->
    <Modal title="导入物料" v-model="importOpen" width="680px" :close-on-overlay="!importing">
      <div class="import-body">
        <!-- 提示 -->
        <div class="import-tip">
          <svg class="w-4 h-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>
          <span>请使用导入模板填写后上传，单次最多 2000 行；名称、规格、单位、分类均相同的物料会被跳过。</span>
        </div>

        <!-- 第一步：下载模板 -->
        <div class="import-step">
          <div class="step-head">
            <span class="step-index">1</span>
            <span class="step-title">下载导入模板</span>
          </div>
          <button class="btn-ghost btn-sm" :disabled="templateLoading" @click="handleDownloadTemplate">
            <svg v-if="templateLoading" class="w-3.5 h-3.5 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
            <svg v-else class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
            {{ templateLoading ? '下载中...' : '下载模板' }}
          </button>
        </div>

        <!-- 第二步：选择文件 -->
        <div class="import-step">
          <div class="step-head">
            <span class="step-index">2</span>
            <span class="step-title">选择填写好的 Excel</span>
          </div>
          <div
            v-if="!importFile"
            class="drop-zone"
            :class="{ 'is-active': dragActive }"
            @click="triggerImportSelect"
            @dragover.prevent="dragActive = true"
            @dragleave.prevent="dragActive = false"
            @drop.prevent="handleImportDrop"
          >
            <svg class="w-7 h-7" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="17 8 12 3 7 8"/><line x1="12" y1="3" x2="12" y2="15"/></svg>
            <p class="text-sm">点击或拖拽文件到此处</p>
            <p class="text-xs">支持 .xlsx / .xls，单个文件不超过 10MB</p>
          </div>
          <div v-else class="file-chip">
            <svg class="w-5 h-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M13 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z"/><polyline points="13 2 13 9 20 9"/></svg>
            <div class="min-w-0 flex-1">
              <p class="file-name" :title="importFile.name">{{ importFile.name }}</p>
              <p class="file-size">{{ formatFileSize(importFile.size) }}</p>
            </div>
            <button v-if="!importing" class="file-remove" title="移除文件" @click="removeImportFile">
              <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
            </button>
          </div>
          <input ref="importInput" type="file" accept=".xlsx,.xls" class="hidden" @change="handleImportFileChange"/>
        </div>

        <!-- 导入结果 -->
        <div v-if="importResult" class="import-result">
          <div class="result-summary">
            <span class="result-badge success">成功 {{ importResult.successCount }} 条</span>
            <span v-if="importResult.failCount > 0" class="result-badge danger">失败 {{ importResult.failCount }} 条</span>
            <span v-else class="result-badge neutral">全部导入成功</span>
          </div>
          <div v-if="importResult.failCount > 0" class="fail-table-wrap">
            <table class="fail-table">
              <thead>
                <tr><th>行号</th><th>物料名称</th><th>失败原因</th></tr>
              </thead>
              <tbody>
                <tr v-for="(item, index) in importResult.failList" :key="index">
                  <td class="fail-row-num">第 {{ item.rowNum }} 行</td>
                  <td>{{ item.materialName || '-' }}</td>
                  <td class="fail-reason">{{ item.reason }}</td>
                </tr>
              </tbody>
            </table>
          </div>
          <p class="result-hint">失败行未入库，可修正后仅把失败行放入新文件重新导入。</p>
        </div>
      </div>

      <template #footer>
        <template v-if="!importResult">
          <button class="btn-ghost" :disabled="importing" @click="importOpen = false">取消</button>
          <button class="btn-primary" :disabled="!importFile || importing" @click="submitImport">
            <svg v-if="importing" class="w-4 h-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
            {{ importing ? '导入中...' : '开始导入' }}
          </button>
        </template>
        <template v-else>
          <button class="btn-ghost" @click="importOpen = false">关闭</button>
          <button class="btn-primary" @click="resetImport">重新导入</button>
        </template>
      </template>
    </Modal>
  </div>
</template>

<script setup>
import {computed, onMounted, reactive, ref} from 'vue'
import {
  deleteMaterialByIds,
  downloadMaterialTemplate,
  exportMaterial,
  importMaterial,
  insertMaterial,
  selectMaterialById,
  selectMaterialList,
  updateMaterial
} from '@/api/srm/material'
import {selectMaterialCategoryList} from '@/api/srm/materialCategory'
import {ElMessage, ElMessageBox} from '@/utils/toast'

//查询条件
const query = ref({
  pageNum: 1,
  pageSize: 10,
  materialCode: '',
  materialName: '',
  categoryId: null,
  isKeyMaterial: ''
})

//物料列表与分页
const materialList = ref([])
const total = ref(0)
const loading = ref(false)
const submitting = ref(false)
//导出中状态（防重复点击）
const exportLoading = ref(false)

//导入弹窗开关
const importOpen = ref(false)
//待导入的 Excel 文件
const importFile = ref(null)
//导入中状态
const importing = ref(false)
//模板下载中状态
const templateLoading = ref(false)
//拖拽高亮
const dragActive = ref(false)
//导入结果（成功数、失败数、失败明细）
const importResult = ref(null)
//文件选择框
const importInput = ref(null)

//全部分类（表单可回显已选中的停用分类）与启用分类（查询与选择使用）
const allCategories = ref([])
const enabledCategories = computed(() => allCategories.value.filter(item => item.status === 'ENABLE'))
const disabledCategoryIds = computed(() => allCategories.value.filter(item => item.status !== 'ENABLE').map(item => item.materialCategoryId))

//关键件筛选枚举
const keyFilterOptions = [{label: '全部', value: ''}, {label: '关键件', value: 1}, {label: '普通件', value: 0}]

//弹窗
const open = ref(false)
const title = ref('')

//详情弹窗
const detailOpen = ref(false)
const detail = ref({})

//表单
const form = reactive({
  materialId: null,
  materialCode: '',
  materialName: '',
  spec: '',
  unit: '',
  categoryId: null,
  isKeyMaterial: 0,
  defaultTaxRate: 13,
  inspectRequirement: '',
  remark: ''
})

//校验提示
const errors = reactive({
  materialName: '',
  unit: '',
  categoryId: '',
  defaultTaxRate: '',
  inspectRequirement: ''
})

//当前筛选分类的完整路径
const selectedCategoryPath = computed(() => {
  if (!query.value.categoryId) return ''
  const map = new Map(allCategories.value.map(item => [item.materialCategoryId, item]))
  let node = map.get(query.value.categoryId)
  const names = []
  let guard = 0
  while (node && guard++ < 10) {
    names.unshift(node.categoryName)
    node = map.get(node.parentId)
  }
  return names.join(' / ')
})

//税率展示：13 → 13%，13.5 → 13.5%
const formatTaxRate = (rate) => {
  if (rate == null || rate === '') return '-'
  const num = parseFloat(rate)
  return Number.isNaN(num) ? '-' : num + '%'
}

//复制物料编码
const copyCode = (code) => {
  if (!code || !navigator.clipboard) return
  navigator.clipboard.writeText(code)
      .then(() => ElMessage.success('已复制物料编码'))
      .catch(() => {})
}

//构造查询参数，空条件不传，避免后端收到空字符串
const buildQuery = () => {
  const params = {pageNum: query.value.pageNum, pageSize: query.value.pageSize}
  if (query.value.materialCode.trim()) params.materialCode = query.value.materialCode.trim()
  if (query.value.materialName.trim()) params.materialName = query.value.materialName.trim()
  if (query.value.categoryId) params.categoryId = query.value.categoryId
  if (query.value.isKeyMaterial !== '') params.isKeyMaterial = query.value.isKeyMaterial
  return params
}

//加载物料列表
const getList = () => {
  loading.value = true
  selectMaterialList(buildQuery()).then(res => {
    materialList.value = res.rows || []
    total.value = res.total || 0
  }).finally(() => { loading.value = false })
}

//加载全部分类（查询与表单选择时再按状态区分）
const loadCategories = () => {
  selectMaterialCategoryList({}).then(res => {
    allCategories.value = res.data || []
  })
}

const handleQuery = () => { query.value.pageNum = 1; getList() }

const resetQuery = () => {
  query.value.materialCode = ''
  query.value.materialName = ''
  query.value.categoryId = null
  query.value.isKeyMaterial = ''
  handleQuery()
}

//清除分类筛选
const clearCategory = () => { query.value.categoryId = null; handleQuery() }

//清除关键件筛选
const clearKeyFilter = () => { query.value.isKeyMaterial = ''; handleQuery() }

//导出文件名时间戳：yyyyMMddHHmmss
const formatTimestamp = (date) => {
  const pad = (n) => String(n).padStart(2, '0')
  return '' + date.getFullYear() + pad(date.getMonth() + 1) + pad(date.getDate())
      + pad(date.getHours()) + pad(date.getMinutes()) + pad(date.getSeconds())
}

//导出（按当前筛选条件导出全部，忽略分页）
const handleExport = () => {
  if (exportLoading.value) return
  exportLoading.value = true
  const params = buildQuery()
  delete params.pageNum
  delete params.pageSize
  exportMaterial(params).then(blob => {
    //后端返回 JSON 说明导出被拒绝（如数据量超限），读取提示信息
    if (blob && blob.type && blob.type.includes('application/json')) {
      const reader = new FileReader()
      reader.onload = () => {
        let msg = '导出失败'
        try { msg = JSON.parse(reader.result).msg || msg } catch (e) { /* 解析失败使用默认提示 */ }
        ElMessage.error(msg)
      }
      reader.readAsText(blob)
      return
    }
    const url = window.URL.createObjectURL(new Blob([blob]))
    const link = document.createElement('a')
    link.href = url
    link.download = '物料档案_' + formatTimestamp(new Date()) + '.xlsx'
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    window.URL.revokeObjectURL(url)
    ElMessage.success('导出成功')
  }).finally(() => { exportLoading.value = false })
}

//打开导入弹窗：每次进入都清空上次的文件与结果
const handleImportOpen = () => {
  resetImport()
  importOpen.value = true
}

//重置导入状态（保留弹窗开关）
const resetImport = () => {
  importFile.value = null
  importResult.value = null
  dragActive.value = false
  if (importInput.value) importInput.value.value = ''
}

//触发文件选择
const triggerImportSelect = () => importInput.value?.click()

//文件大小展示：KB / MB
const formatFileSize = (size) => {
  if (!size) return '0 KB'
  if (size < 1024 * 1024) return (size / 1024).toFixed(1) + ' KB'
  return (size / 1024 / 1024).toFixed(1) + ' MB'
}

//校验并记录选择的文件（单文件、Excel、不超过 10MB）
const useImportFile = (file) => {
  if (!file) return
  const name = (file.name || '').toLowerCase()
  if (!name.endsWith('.xlsx') && !name.endsWith('.xls')) {
    ElMessage.error('仅支持 .xlsx 或 .xls 格式的 Excel 文件')
    return
  }
  if (file.size / 1024 / 1024 > 10) {
    ElMessage.error('文件大小不能超过 10MB')
    return
  }
  importFile.value = file
  importResult.value = null
}

//选择文件
const handleImportFileChange = (e) => {
  useImportFile(e.target.files && e.target.files[0])
  //清空选择框，保证再次选择同一个文件也能触发 change
  e.target.value = ''
}

//拖拽放入文件
const handleImportDrop = (e) => {
  dragActive.value = false
  useImportFile(e.dataTransfer?.files && e.dataTransfer.files[0])
}

//移除已选文件
const removeImportFile = () => {
  importFile.value = null
  importResult.value = null
  if (importInput.value) importInput.value.value = ''
}

//下载导入模板
const handleDownloadTemplate = () => {
  if (templateLoading.value) return
  templateLoading.value = true
  downloadMaterialTemplate().then(blob => {
    //后端返回 JSON 说明下载被拒绝，读取提示信息
    if (blob && blob.type && blob.type.includes('application/json')) {
      const reader = new FileReader()
      reader.onload = () => {
        let msg = '模板下载失败'
        try { msg = JSON.parse(reader.result).msg || msg } catch (e) { /* 解析失败使用默认提示 */ }
        ElMessage.error(msg)
      }
      reader.readAsText(blob)
      return
    }
    const url = window.URL.createObjectURL(new Blob([blob]))
    const link = document.createElement('a')
    link.href = url
    link.download = '物料档案导入模板_' + formatTimestamp(new Date()) + '.xlsx'
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    window.URL.revokeObjectURL(url)
    ElMessage.success('模板下载成功')
  }).finally(() => { templateLoading.value = false })
}

//提交导入
const submitImport = () => {
  if (!importFile.value || importing.value) return
  //组装上传表单（后端参数名为 file）
  const formData = new FormData()
  formData.append('file', importFile.value)
  importing.value = true
  importMaterial(formData).then(res => {
    importResult.value = {
      successCount: res.successCount || 0,
      failCount: res.failCount || 0,
      failList: res.failList || []
    }
    if (importResult.value.successCount > 0) {
      ElMessage.success(`成功导入 ${importResult.value.successCount} 条物料`)
      //回到第一页刷新列表，新物料按主键倒序排在最前
      handleQuery()
    } else {
      ElMessage.warning('没有可导入的有效数据，请根据失败原因调整')
    }
  }).catch(() => {}).finally(() => { importing.value = false })
}

//切换关键件开关
const toggleKeyMaterial = () => {
  form.isKeyMaterial = form.isKeyMaterial === 1 ? 0 : 1
  if (form.isKeyMaterial === 0) {
    form.inspectRequirement = ''
    errors.inspectRequirement = ''
  }
}

//重置表单
const resetForm = () => {
  Object.assign(form, {
    materialId: null,
    materialCode: '',
    materialName: '',
    spec: '',
    unit: '',
    categoryId: null,
    isKeyMaterial: 0,
    defaultTaxRate: 13,
    inspectRequirement: '',
    remark: ''
  })
  Object.assign(errors, {materialName: '', unit: '', categoryId: '', defaultTaxRate: '', inspectRequirement: ''})
}

const handleInsert = () => {
  resetForm()
  title.value = '新增物料'
  open.value = true
}

//编辑：先查详情再回填
const handleUpdate = (row) => {
  selectMaterialById(row.materialId).then(res => {
    const data = res.data || {}
    Object.assign(form, {
      materialId: data.materialId,
      materialCode: data.materialCode || '',
      materialName: data.materialName || '',
      spec: data.spec || '',
      unit: data.unit || '',
      categoryId: data.categoryId || null,
      isKeyMaterial: data.isKeyMaterial === 1 ? 1 : 0,
      defaultTaxRate: data.defaultTaxRate != null ? Number(data.defaultTaxRate) : 13,
      inspectRequirement: data.inspectRequirement || '',
      remark: data.remark || ''
    })
    Object.assign(errors, {materialName: '', unit: '', categoryId: '', defaultTaxRate: '', inspectRequirement: ''})
    title.value = '修改物料'
    open.value = true
  })
}

//查看详情
const handleView = (row) => {
  selectMaterialById(row.materialId).then(res => {
    detail.value = res.data || {}
    detailOpen.value = true
  })
}

//详情内直接转编辑
const handleEditFromDetail = () => {
  const target = detail.value
  detailOpen.value = false
  if (target?.materialId) handleUpdate(target)
}

//表单校验（与后端规则保持一致）
const validateForm = () => {
  let valid = true
  Object.assign(errors, {materialName: '', unit: '', categoryId: '', defaultTaxRate: '', inspectRequirement: ''})
  if (!form.materialName.trim()) {
    errors.materialName = '请输入物料名称'
    valid = false
  }
  if (!form.unit.trim()) {
    errors.unit = '请输入计量单位'
    valid = false
  }
  if (!form.categoryId) {
    errors.categoryId = '请选择物料分类'
    valid = false
  }
  if (form.defaultTaxRate !== '' && form.defaultTaxRate != null) {
    const rate = Number(form.defaultTaxRate)
    if (Number.isNaN(rate) || rate < 0 || rate > 100) {
      errors.defaultTaxRate = '税率需在 0~100 之间'
      valid = false
    }
  }
  if (form.isKeyMaterial === 1 && !form.inspectRequirement.trim()) {
    errors.inspectRequirement = '关键件物料必须填写检验要求'
    valid = false
  }
  return valid
}

const submitForm = () => {
  if (!validateForm() || submitting.value) return
  const isEdit = form.materialId != null
  const payload = {
    materialId: form.materialId,
    materialName: form.materialName.trim(),
    spec: form.spec ? form.spec.trim() : '',
    unit: form.unit.trim(),
    categoryId: form.categoryId,
    isKeyMaterial: form.isKeyMaterial,
    defaultTaxRate: form.defaultTaxRate === '' || form.defaultTaxRate == null ? null : Number(form.defaultTaxRate),
    inspectRequirement: form.isKeyMaterial === 1 ? form.inspectRequirement.trim() : '',
    remark: form.remark ? form.remark.trim() : ''
  }
  submitting.value = true
  const request = isEdit ? updateMaterial(payload) : insertMaterial(payload)
  request.then(() => {
    ElMessage.success(isEdit ? '修改成功' : '新增成功')
    open.value = false
    getList()
  }).catch(() => {}).finally(() => { submitting.value = false })
}

//删除（物理删除，删除后不可恢复）
const handleDelete = (row) => {
  ElMessageBox.confirm(`确定删除物料「${row.materialName}」（${row.materialCode}）吗？删除后不可恢复。`, '系统提示', {
    confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning'
  }).then(() => {
    deleteMaterialByIds(row.materialId).then(() => {
      ElMessage.success('删除成功')
      //删除当前页最后一条时回到上一页
      if (materialList.value.length === 1 && query.value.pageNum > 1) {
        query.value.pageNum--
      }
      getList()
    })
  }).catch(() => {})
}

onMounted(() => {
  getList()
  loadCategories()
})
</script>

<style scoped>
.material-page {
  padding-bottom: 28px;
}

/* 页头已移除，页面直接从筛选卡片开始 */
.count-pill {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 8px;
  border-radius: 999px;
  background: #eff6ff;
  color: #3b82f6;
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}
.count-pill.subtle {
  background: #f1f5f9;
  color: #64748b;
}

/* 卡片 */
.panel {
  background: #fff;
  border: 1px solid #eef2f7;
  border-radius: 16px;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.04), 0 12px 32px -28px rgba(15, 23, 42, 0.28);
}
.filter-panel {
  position: relative;
  z-index: 20;
  padding: 18px 20px;
  margin-bottom: 16px;
  animation: rise 0.35s ease-out both;
}
.table-panel {
  position: relative;
  z-index: 10;
  overflow: hidden;
  animation: rise 0.35s ease-out 0.06s both;
}

/* 筛选区 */
.filter-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr) minmax(0, 1.1fr) minmax(0, 0.8fr) auto;
  gap: 14px 16px;
  align-items: end;
}
.field-label {
  display: block;
  margin-bottom: 6px;
  font-size: 12px;
  font-weight: 500;
  color: #64748b;
  letter-spacing: 0.02em;
}
.input-wrap {
  position: relative;
}
.input-wrap svg {
  position: absolute;
  left: 12px;
  top: 50%;
  transform: translateY(-50%);
  width: 15px;
  height: 15px;
  color: #cbd5e1;
  pointer-events: none;
}
.field-input {
  width: 100%;
  height: 36px;
  border-radius: 10px;
  border: 1px solid #e5eaf1;
  background: #f8fafc;
  padding: 0 12px;
  font-size: 13px;
  color: #334155;
  outline: none;
  transition: border-color 0.18s, background 0.18s, box-shadow 0.18s;
}
.field-input.has-icon {
  padding-left: 36px;
}
.field-input::placeholder {
  color: #cbd5e1;
}
.field-input:focus {
  background: #fff;
  border-color: var(--color-primary);
  box-shadow: 0 0 0 3px rgba(64, 158, 255, 0.12);
}
.filter-actions {
  display: flex;
  gap: 8px;
}

/* 按钮 */
.btn-primary {
  height: 36px;
  padding: 0 16px;
  border: none;
  border-radius: 10px;
  background: var(--color-primary);
  color: #fff;
  font-size: 13px;
  font-weight: 600;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  transition: transform 0.15s, background 0.15s, box-shadow 0.15s;
  box-shadow: 0 8px 18px -10px rgba(64, 158, 255, 0.7);
}
.btn-primary:hover {
  background: var(--color-primary-dark);
  transform: translateY(-1px);
  box-shadow: 0 12px 22px -10px rgba(64, 158, 255, 0.75);
}
.btn-primary.btn-sm {
  height: 32px;
  padding: 0 12px;
  border-radius: 9px;
  font-size: 12px;
}
.btn-primary:active {
  transform: translateY(0) scale(0.98);
}
.btn-primary:disabled {
  opacity: 0.55;
  cursor: not-allowed;
  transform: none;
  box-shadow: none;
}
.btn-ghost {
  height: 36px;
  padding: 0 14px;
  border: 1px solid #e5eaf1;
  border-radius: 10px;
  background: #fff;
  color: #64748b;
  font-size: 13px;
  font-weight: 500;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  transition: background 0.15s, border-color 0.15s, color 0.15s;
}
.btn-ghost:hover {
  background: #f8fafc;
  border-color: #cbd5e1;
  color: #334155;
}
.btn-ghost:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}
.btn-ghost.btn-sm {
  height: 32px;
  padding: 0 12px;
  border-radius: 9px;
  font-size: 12px;
}

/* 列表头 */
.table-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 16px 20px;
  border-bottom: 1px solid #f1f5f9;
}
.table-title {
  font-size: 14px;
  font-weight: 600;
  color: #1e293b;
}
.table-hint {
  font-size: 12px;
  color: #94a3b8;
}
.filter-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 24px;
  padding: 0 6px 0 10px;
  border-radius: 999px;
  background: #f0f7ff;
  color: #3b82f6;
  font-size: 11px;
  font-weight: 500;
}
.filter-chip button {
  width: 18px;
  height: 18px;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: #93c5fd;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  transition: background 0.15s, color 0.15s;
}
.filter-chip button:hover {
  background: #dbeafe;
  color: #2563eb;
}

/* 表格 */
.table-wrap {
  position: relative;
  overflow-x: auto;
}
.material-table {
  width: 100%;
  min-width: 1040px;
  border-collapse: separate;
  border-spacing: 0;
}
.material-table thead th {
  padding: 11px 16px;
  background: #f8fafc;
  border-bottom: 1px solid #eef2f7;
  font-size: 11px;
  font-weight: 600;
  color: #94a3b8;
  letter-spacing: 0.06em;
  text-align: left;
  white-space: nowrap;
}
.material-table thead th.text-center {
  text-align: center;
}
.material-table thead th.text-right {
  text-align: right;
}
.material-table tbody td {
  padding: 13px 16px;
  border-bottom: 1px solid #f4f7fa;
  font-size: 13px;
  color: #475569;
  vertical-align: middle;
}
.material-table tbody tr {
  transition: background 0.15s;
}
.material-table tbody tr:hover {
  background: #f8fbff;
}
.material-table tbody tr:last-child td {
  border-bottom: none;
}
.code-cell {
  display: flex;
  align-items: center;
  gap: 4px;
}
.code-link {
  padding: 0;
  border: none;
  background: transparent;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12.5px;
  font-weight: 500;
  color: #334155;
  letter-spacing: -0.01em;
  transition: color 0.15s;
}
.code-link:hover {
  color: var(--color-primary);
  text-decoration: underline;
  text-underline-offset: 3px;
}
.copy-btn {
  width: 22px;
  height: 22px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: #cbd5e1;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  opacity: 0;
  transition: opacity 0.15s, background 0.15s, color 0.15s;
}
tr:hover .copy-btn {
  opacity: 1;
}
.copy-btn:hover {
  background: #eef6ff;
  color: var(--color-primary);
}
.name-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}
.name-text {
  max-width: 240px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-weight: 600;
  color: #1e293b;
}
.spec-text {
  max-width: 240px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
  color: #94a3b8;
}
.unit-text {
  color: #64748b;
  font-size: 12.5px;
}
.category-cell {
  display: flex;
  align-items: center;
  gap: 6px;
  max-width: 240px;
  color: #64748b;
}
.category-cell svg {
  flex-shrink: 0;
  color: #cbd5e1;
}
.category-cell span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12.5px;
}
.key-badge {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 22px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 500;
  border: 1px solid transparent;
}
.key-badge.on {
  background: #fff7ed;
  border-color: #fed7aa;
  color: #c2410c;
}
.key-badge.off {
  background: #f8fafc;
  border-color: #eef2f7;
  color: #94a3b8;
}
.key-badge .dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #f97316;
}
.tax-chip {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 44px;
  height: 22px;
  padding: 0 8px;
  border-radius: 6px;
  background: #f1f5f9;
  color: #475569;
  font-size: 11.5px;
  font-weight: 500;
  font-variant-numeric: tabular-nums;
}
.time-text {
  font-size: 12px;
  color: #94a3b8;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}
.row-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 4px;
}
.row-btn {
  height: 28px;
  padding: 0 10px;
  border: none;
  border-radius: 8px;
  background: transparent;
  font-size: 12px;
  font-weight: 500;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  white-space: nowrap;
  transition: background 0.15s, color 0.15s;
}
.row-btn.edit {
  color: #3b82f6;
}
.row-btn.edit:hover {
  background: #eff6ff;
}
.row-btn.danger {
  color: #ef4444;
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
  padding: 64px 16px;
}
.empty-icon {
  width: 56px;
  height: 56px;
  border-radius: 18px;
  background: #f8fafc;
  color: #cbd5e1;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 4px;
}

/* 导入弹窗 */
.import-body {
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.import-tip {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 10px;
  background: #f0f7ff;
  color: #3b82f6;
  font-size: 12px;
  line-height: 1.6;
}
.import-tip svg {
  flex-shrink: 0;
  margin-top: 2px;
}
.import-step {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.step-head {
  display: flex;
  align-items: center;
  gap: 8px;
}
.step-index {
  width: 18px;
  height: 18px;
  border-radius: 50%;
  background: #eff6ff;
  color: #3b82f6;
  font-size: 11px;
  font-weight: 600;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}
.step-title {
  font-size: 13px;
  font-weight: 600;
  color: #334155;
}
.import-step .btn-ghost {
  align-self: flex-start;
}
.drop-zone {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 26px 16px;
  border: 1.5px dashed #dbe3ec;
  border-radius: 12px;
  background: #fafcff;
  color: #94a3b8;
  cursor: pointer;
  transition: border-color 0.18s, background 0.18s, color 0.18s;
}
.drop-zone:hover,
.drop-zone.is-active {
  border-color: var(--color-primary);
  background: #f0f7ff;
  color: var(--color-primary);
}
.file-chip {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border: 1px solid #e5eaf1;
  border-radius: 10px;
  background: #fff;
}
.file-chip > svg {
  flex-shrink: 0;
  color: #3b82f6;
}
.file-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  font-weight: 500;
  color: #334155;
}
.file-size {
  margin-top: 2px;
  font-size: 11.5px;
  color: #94a3b8;
}
.file-remove {
  width: 24px;
  height: 24px;
  flex-shrink: 0;
  border: none;
  border-radius: 50%;
  background: #f8fafc;
  color: #94a3b8;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  transition: background 0.15s, color 0.15s;
}
.file-remove:hover {
  background: #fef2f2;
  color: #ef4444;
}
.import-result {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding-top: 16px;
  border-top: 1px dashed #e5eaf1;
}
.result-summary {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}
.result-badge {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
}
.result-badge.success {
  background: #ecfdf5;
  color: #059669;
}
.result-badge.danger {
  background: #fef2f2;
  color: #dc2626;
}
.result-badge.neutral {
  background: #f1f5f9;
  color: #64748b;
}
.fail-table-wrap {
  max-height: 240px;
  overflow: auto;
  border: 1px solid #eef2f7;
  border-radius: 10px;
}
.fail-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 12px;
}
.fail-table thead th {
  position: sticky;
  top: 0;
  z-index: 1;
  padding: 8px 12px;
  background: #f8fafc;
  color: #94a3b8;
  font-weight: 600;
  text-align: left;
  white-space: nowrap;
}
.fail-table tbody td {
  padding: 8px 12px;
  border-top: 1px solid #f4f7fa;
  color: #475569;
  vertical-align: top;
}
.fail-row-num {
  white-space: nowrap;
  color: #94a3b8;
}
.fail-reason {
  color: #dc2626;
}
.result-hint {
  font-size: 11.5px;
  color: #94a3b8;
}

/* 表单 */
.form-body {
  display: flex;
  flex-direction: column;
  gap: 24px;
}
.form-section-title {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 14px;
  font-size: 13px;
  font-weight: 600;
  color: #334155;
}
.form-section-title .bar {
  width: 3px;
  height: 14px;
  border-radius: 999px;
  background: var(--color-primary);
}
.form-label {
  display: block;
  margin-bottom: 6px;
  font-size: 12.5px;
  font-weight: 500;
  color: #64748b;
}
.form-label i {
  color: #ef4444;
  font-style: normal;
}
.form-input {
  width: 100%;
  height: 36px;
  border: 1px solid #e5eaf1;
  border-radius: 10px;
  background: #fff;
  padding: 0 12px;
  font-size: 13px;
  color: #334155;
  outline: none;
  transition: border-color 0.18s, box-shadow 0.18s;
}
.form-input::placeholder {
  color: #cbd5e1;
}
.form-input:focus {
  border-color: var(--color-primary);
  box-shadow: 0 0 0 3px rgba(64, 158, 255, 0.12);
}
.form-input:disabled {
  background: #f8fafc;
  color: #94a3b8;
}
.form-input.is-error {
  border-color: #fca5a5;
}
textarea.form-input {
  height: auto;
  padding: 10px 12px;
  line-height: 1.6;
  resize: none;
}
.form-error {
  margin-top: 5px;
  font-size: 11.5px;
  color: #ef4444;
}
.form-tip {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 14px;
  padding: 8px 10px;
  border-radius: 8px;
  background: #f0f7ff;
  color: #3b82f6;
  font-size: 12px;
}
.tax-wrap input[type='number']::-webkit-inner-spin-button,
.tax-wrap input[type='number']::-webkit-outer-spin-button {
  -webkit-appearance: none;
  margin: 0;
}
.tax-wrap {
  position: relative;
}
.tax-wrap .form-input {
  padding-right: 34px;
}
.tax-suffix {
  position: absolute;
  right: 12px;
  top: 50%;
  transform: translateY(-50%);
  font-size: 12px;
  color: #94a3b8;
}
.switch-box {
  height: 36px;
  padding: 0 12px;
  border: 1px solid #e5eaf1;
  border-radius: 10px;
  background: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.switch-label {
  font-size: 13px;
  color: #475569;
}
.switch {
  position: relative;
  width: 38px;
  height: 22px;
  flex-shrink: 0;
  border: none;
  border-radius: 999px;
  background: #e2e8f0;
  transition: background 0.2s;
}
.switch .knob {
  position: absolute;
  top: 2px;
  left: 2px;
  width: 18px;
  height: 18px;
  border-radius: 50%;
  background: #fff;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.2);
  transition: transform 0.2s;
}
.switch.is-on {
  background: var(--color-primary);
}
.switch.is-on .knob {
  transform: translateX(16px);
}

/* 详情弹窗 */
.detail-hero {
  display: flex;
  gap: 14px;
  padding: 16px;
  border: 1px solid #eef2f7;
  border-radius: 14px;
  background: #f8fbff;
}
.detail-avatar {
  width: 46px;
  height: 46px;
  flex-shrink: 0;
  border-radius: 12px;
  border: 1px solid #e5eaf1;
  background: #fff;
  color: var(--color-primary);
  font-size: 18px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}
.detail-name {
  font-size: 16px;
  font-weight: 600;
  color: #1e293b;
}
.detail-code {
  padding: 2px 6px;
  border: 1px solid #e5eaf1;
  border-radius: 6px;
  background: #fff;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 11.5px;
  color: #64748b;
}
.detail-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 16px;
  margin-top: 10px;
  font-size: 12px;
  color: #94a3b8;
}
.detail-section {
  margin-top: 20px;
}
.detail-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}
.detail-head .bar {
  width: 3px;
  height: 13px;
  border-radius: 999px;
  background: var(--color-primary);
}
.detail-head h5 {
  font-size: 13px;
  font-weight: 600;
  color: #334155;
}
.detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}
.detail-field {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
  padding: 10px 12px;
  border-radius: 10px;
  background: #f8fafc;
}
.detail-label {
  font-size: 11px;
  color: #94a3b8;
}
.detail-value {
  font-size: 13px;
  color: #334155;
  word-break: break-word;
}

/* 入场动画 */
@keyframes rise {
  from {
    opacity: 0;
    transform: translateY(10px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

/* 响应式 */
@media (max-width: 1180px) {
  .filter-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .filter-actions {
    grid-column: span 2;
    justify-content: flex-end;
  }
}
@media (max-width: 640px) {
  .filter-grid {
    grid-template-columns: 1fr;
  }
  .filter-actions {
    grid-column: auto;
  }
  .filter-actions .btn-primary,
  .filter-actions .btn-ghost {
    flex: 1;
  }
}
</style>
