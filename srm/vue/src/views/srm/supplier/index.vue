<template>
  <div class="app-container">
    <!-- 顶部查询 -->
    <div class="flex flex-wrap items-end gap-3 mb-4">
      <div class="flex items-center gap-2">
        <label class="text-sm text-gray-600 w-[80px]">供应商编码</label>
        <input v-model="query.supplierCode" placeholder="请输入供应商编码" class="h-9 px-3 rounded-lg border border-gray-300 text-sm outline-none focus:border-[var(--color-primary)] focus:ring-2 focus:ring-[var(--color-primary)]/20 w-44" @keyup.enter="handleQuery"/>
      </div>
      <div class="flex items-center gap-2">
        <label class="text-sm text-gray-600 w-[80px]">供应商名称</label>
        <input v-model="query.supplierName" placeholder="请输入供应商名称" class="h-9 px-3 rounded-lg border border-gray-300 text-sm outline-none focus:border-[var(--color-primary)] focus:ring-2 focus:ring-[var(--color-primary)]/20 w-52" @keyup.enter="handleQuery"/>
      </div>
      <div class="flex items-center gap-2">
        <label class="text-sm text-gray-600 w-[50px]">状态</label>
        <div class="w-32">
          <Select v-model="query.supplierStatus" :options="statusFilterOptions"/>
        </div>
      </div>
      <div class="flex items-center gap-2">
        <label class="text-sm text-gray-600 w-[50px]">等级</label>
        <div class="w-32">
          <Select v-model="query.supplierLevel" :options="levelFilterOptions"/>
        </div>
      </div>
      <div class="flex items-center gap-2">
        <label class="text-sm text-gray-600 w-[80px]">负责采购员</label>
        <div class="w-32">
          <Select v-model="query.buyerId" :options="buyerFilterOptions" label-key="userName" value-key="userId"/>
        </div>
      </div>
      <div class="flex gap-2">
        <button @click="handleQuery" :disabled="loading" class="h-9 px-4 rounded-lg text-sm font-medium text-white transition-colors flex items-center gap-1" :class="loading ? 'bg-[var(--color-primary)]/50 cursor-not-allowed' : 'bg-[var(--color-primary)] hover:bg-[var(--color-primary-dark)]'">
          <svg v-if="!loading" class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
          <svg v-else class="w-3.5 h-3.5 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
          {{ loading ? '查询中...' : '搜索' }}
        </button>
        <button @click="resetQuery" :disabled="loading" class="h-9 px-4 rounded-lg text-sm font-medium text-gray-600 border border-gray-300 bg-white hover:bg-gray-50 transition-colors flex items-center gap-1" :class="{ 'opacity-50 cursor-not-allowed': loading }">
          <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>重置
        </button>
      </div>
    </div>

    <!-- 操作按钮 -->
    <div class="flex gap-2 mb-2">
      <button @click="handleInsert" class="h-9 px-4 rounded-lg text-sm font-medium text-[var(--color-primary)] border border-[var(--color-primary)] bg-white hover:bg-[var(--color-primary-bg)] transition-colors flex items-center gap-1">
        <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>新增
      </button>
      <button :disabled="single" @click="handleUpdate()" class="h-9 px-4 rounded-lg text-sm font-medium transition-colors flex items-center gap-1" :class="single ? 'text-gray-400 border border-gray-200 bg-gray-50 cursor-not-allowed' : 'text-green-600 border border-green-500 bg-white hover:bg-green-50'">
        <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>修改
      </button>
      <button :disabled="multple" @click="handleDelete()" class="h-9 px-4 rounded-lg text-sm font-medium transition-colors flex items-center gap-1" :class="multple ? 'text-gray-400 border border-gray-200 bg-gray-50 cursor-not-allowed' : 'text-red-500 border border-red-400 bg-white hover:bg-red-50'">
        <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>删除
      </button>
      <button @click="handleExport" :disabled="exportLoading" class="h-9 px-4 rounded-lg text-sm font-medium text-gray-600 border border-gray-300 bg-white hover:bg-gray-50 transition-colors flex items-center gap-1" :class="{ 'opacity-50 cursor-not-allowed': exportLoading }">
        <svg v-if="!exportLoading" class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
        <svg v-else class="w-3.5 h-3.5 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
        {{ exportLoading ? '导出中...' : '导出' }}
      </button>
    </div>

    <!-- 数据表格 -->
    <div class="overflow-x-auto border border-gray-200 rounded-lg relative">
      <div v-if="loading" class="absolute inset-0 bg-white/60 z-10 flex items-center justify-center rounded-lg">
        <div class="flex flex-col items-center gap-2">
          <svg class="w-8 h-8 animate-spin text-[var(--color-primary)]" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
          <span class="text-sm text-gray-500">加载中...</span>
        </div>
      </div>
      <table class="w-full text-sm">
        <thead class="bg-gray-50">
          <tr>
            <th class="w-[55px] px-3 py-3 text-center">
              <input type="checkbox" :checked="isAllSelected" @change="toggleSelectAll" class="w-4 h-4 rounded"/>
            </th>
            <th class="w-[190px] px-3 py-3 text-center font-medium text-gray-600">供应商编码</th>
            <th class="px-3 py-3 text-center font-medium text-gray-600">供应商名称</th>
            <th class="w-[100px] px-3 py-3 text-center font-medium text-gray-600">等级</th>
            <th class="w-[100px] px-3 py-3 text-center font-medium text-gray-600">状态</th>
            <th class="w-[110px] px-3 py-3 text-center font-medium text-gray-600">主联系人</th>
            <th class="w-[130px] px-3 py-3 text-center font-medium text-gray-600">联系电话</th>
            <th class="w-[110px] px-3 py-3 text-center font-medium text-gray-600">负责采购员</th>
            <th class="w-[170px] px-3 py-3 text-center font-medium text-gray-600">创建时间</th>
            <th class="w-[240px] px-3 py-3 text-center font-medium text-gray-600">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in supplierList" :key="row.supplierId" class="border-t border-gray-100 hover:bg-gray-50/50 transition-colors" :class="{ 'bg-[var(--color-primary-bg)]/30': selectedIds.has(row.supplierId) }">
            <td class="px-3 py-3 text-center">
              <input type="checkbox" :checked="selectedIds.has(row.supplierId)" @change="toggleRow(row.supplierId)" class="w-4 h-4 rounded"/>
            </td>
            <td class="px-3 py-3 text-center text-gray-600 font-mono">{{ row.supplierCode }}</td>
            <td class="px-3 py-3 text-center">{{ row.supplierName }}</td>
            <td class="px-3 py-3 text-center">
              <span class="inline-flex items-center px-2 py-0.5 rounded-full text-xs font-medium" :class="levelClass(row.supplierLevel)">{{ levelText(row.supplierLevel) }}</span>
            </td>
            <td class="px-3 py-3 text-center">
              <span class="inline-flex items-center px-2 py-0.5 rounded-full text-xs font-medium" :class="statusClass(row.supplierStatus)">{{ statusText(row.supplierStatus) }}</span>
            </td>
            <td class="px-3 py-3 text-center">{{ row.contactName || '-' }}</td>
            <td class="px-3 py-3 text-center">{{ row.contactPhone || '-' }}</td>
            <td class="px-3 py-3 text-center">{{ row.buyerName || '-' }}</td>
            <td class="px-3 py-3 text-center text-gray-600">{{ row.createTime || '-' }}</td>
            <td class="px-3 py-3 text-center">
              <button @click="handleView(row)" class="text-gray-600 hover:text-gray-800 text-sm mr-3 font-medium">查看</button>
              <button @click="handleUpdate(row)" class="text-[var(--color-primary)] hover:text-[var(--color-primary-dark)] text-sm mr-3 font-medium">修改</button>
              <button @click="handleAttach(row)" class="text-gray-600 hover:text-gray-800 text-sm mr-3 font-medium">附件</button>
              <button @click="handleDelete(row)" class="text-red-500 hover:text-red-600 text-sm font-medium">删除</button>
            </td>
          </tr>
          <tr v-if="supplierList.length === 0">
            <td colspan="10" class="px-3 py-12 text-center text-gray-400">暂无数据</td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- 分页 -->
    <pagination :total="total" v-model:page="query.pageNum" v-model:limit="query.pageSize" @pagination="getList"/>

    <!-- 新增/修改对话框 -->
    <Modal :title="title" v-model="open" width="680px">
      <form @submit.prevent="submitForm" class="grid grid-cols-2 gap-4">
        <div v-if="form.supplierId != null" class="col-span-2">
          <label class="block mb-1.5 text-sm text-gray-600">供应商编码</label>
          <input :value="form.supplierCode" disabled class="w-full h-9 px-3 rounded-lg border border-gray-200 bg-gray-50 text-sm text-gray-500 outline-none"/>
        </div>
        <div>
          <label class="block mb-1.5 text-sm text-gray-600">供应商名称 <span class="text-red-500">*</span></label>
          <input v-model="form.supplierName" placeholder="请输入供应商名称" class="w-full h-9 px-3 rounded-lg border border-gray-300 text-sm outline-none focus:border-[var(--color-primary)] focus:ring-2 focus:ring-[var(--color-primary)]/20" :class="{ '!border-red-400': errors.supplierName }"/>
          <p v-if="errors.supplierName" class="text-red-500 text-xs mt-1">{{ errors.supplierName }}</p>
        </div>
        <div>
          <label class="block mb-1.5 text-sm text-gray-600">负责采购员 <span class="text-red-500">*</span></label>
          <Select v-model="form.buyerId" :options="buyerOptions" label-key="userName" value-key="userId" placeholder="请选择采购员" :error="!!errors.buyerId"/>
          <p v-if="errors.buyerId" class="text-red-500 text-xs mt-1">{{ errors.buyerId }}</p>
        </div>
        <div>
          <label class="block mb-1.5 text-sm text-gray-600">供应商等级</label>
          <Select v-model="form.supplierLevel" :options="levelOptions" placeholder="请选择等级"/>
        </div>
        <div>
          <label class="block mb-1.5 text-sm text-gray-600">供应商状态</label>
          <Select v-model="form.supplierStatus" :options="statusOptions" placeholder="请选择状态"/>
        </div>
        <div class="col-span-2">
          <label class="block mb-1.5 text-sm text-gray-600">详细地址</label>
          <input v-model="form.address" placeholder="请输入详细地址" class="w-full h-9 px-3 rounded-lg border border-gray-300 text-sm outline-none focus:border-[var(--color-primary)] focus:ring-2 focus:ring-[var(--color-primary)]/20"/>
        </div>
        <div>
          <label class="block mb-1.5 text-sm text-gray-600">主联系人</label>
          <input v-model="form.contactName" placeholder="请输入主联系人" class="w-full h-9 px-3 rounded-lg border border-gray-300 text-sm outline-none focus:border-[var(--color-primary)] focus:ring-2 focus:ring-[var(--color-primary)]/20"/>
        </div>
        <div>
          <label class="block mb-1.5 text-sm text-gray-600">联系电话</label>
          <input v-model="form.contactPhone" placeholder="请输入联系电话" class="w-full h-9 px-3 rounded-lg border border-gray-300 text-sm outline-none focus:border-[var(--color-primary)] focus:ring-2 focus:ring-[var(--color-primary)]/20"/>
        </div>
        <div>
          <label class="block mb-1.5 text-sm text-gray-600">开户行</label>
          <input v-model="form.bankName" placeholder="请输入开户行" class="w-full h-9 px-3 rounded-lg border border-gray-300 text-sm outline-none focus:border-[var(--color-primary)] focus:ring-2 focus:ring-[var(--color-primary)]/20"/>
        </div>
        <div>
          <label class="block mb-1.5 text-sm text-gray-600">银行账号</label>
          <input v-model="form.bankAccount" placeholder="请输入银行账号" class="w-full h-9 px-3 rounded-lg border border-gray-300 text-sm outline-none focus:border-[var(--color-primary)] focus:ring-2 focus:ring-[var(--color-primary)]/20"/>
        </div>
        <div>
          <label class="block mb-1.5 text-sm text-gray-600">账户名称</label>
          <input v-model="form.accountName" placeholder="请输入账户名称" class="w-full h-9 px-3 rounded-lg border border-gray-300 text-sm outline-none focus:border-[var(--color-primary)] focus:ring-2 focus:ring-[var(--color-primary)]/20"/>
        </div>
        <div>
          <label class="block mb-1.5 text-sm text-gray-600">来源</label>
          <Select v-model="form.sourceType" :options="sourceOptions" placeholder="请选择来源"/>
        </div>
        <div class="col-span-2">
          <label class="block mb-1.5 text-sm text-gray-600">标签</label>
          <input v-model="form.tags" placeholder="多个标签用英文逗号分隔，如：本地化,单一来源" class="w-full h-9 px-3 rounded-lg border border-gray-300 text-sm outline-none focus:border-[var(--color-primary)] focus:ring-2 focus:ring-[var(--color-primary)]/20"/>
        </div>
        <div class="col-span-2">
          <label class="block mb-1.5 text-sm text-gray-600">备注</label>
          <textarea v-model="form.remark" rows="3" placeholder="请输入备注" class="w-full px-3 py-2 rounded-lg border border-gray-300 text-sm outline-none resize-none focus:border-[var(--color-primary)] focus:ring-2 focus:ring-[var(--color-primary)]/20"></textarea>
        </div>
      </form>
      <template #footer>
        <button @click="submitForm" class="h-9 px-5 rounded-lg text-sm font-medium text-white bg-[var(--color-primary)] hover:bg-[var(--color-primary-dark)] transition-colors">保存</button>
        <button @click="open = false" class="h-9 px-5 rounded-lg text-sm font-medium text-gray-600 border border-gray-300 bg-white hover:bg-gray-50 transition-colors">取消</button>
      </template>
    </Modal>

    <!-- 查看对话框 -->
    <Modal title="供应商档案详情" v-model="detailOpen" width="760px">
      <!-- 档案头部：身份识别 + 关键状态 -->
      <div class="detail-hero">
        <span class="detail-deco detail-deco-lg"></span>
        <span class="detail-deco detail-deco-sm"></span>
        <div class="relative flex items-start gap-4">
          <div class="detail-avatar">{{ (detail.supplierName || '供').trim().charAt(0) || '供' }}</div>
          <div class="min-w-0 flex-1">
            <div class="flex flex-wrap items-center gap-x-3 gap-y-1.5">
              <h4 class="text-[17px] font-semibold leading-6 text-[var(--color-text-dark)]">{{ detail.supplierName || '-' }}</h4>
              <span class="detail-code">{{ detail.supplierCode || '-' }}</span>
            </div>
            <div class="flex flex-wrap items-center gap-2 mt-2">
              <span class="hero-pill">
                <span class="hero-dot" :style="{ background: levelDotColor(detail.supplierLevel) }"></span>
                {{ detail.supplierLevel ? levelText(detail.supplierLevel) + '供应商' : '未定级' }}
              </span>
              <span class="hero-pill">
                <span class="hero-dot" :style="{ background: statusDotColor(detail.supplierStatus) }"></span>
                {{ statusText(detail.supplierStatus) }}
              </span>
            </div>
            <div class="flex flex-wrap items-center gap-x-5 gap-y-1.5 mt-3 text-[12px] text-[var(--color-text-medium)]">
              <span class="inline-flex items-center gap-1.5">
                <svg class="w-3.5 h-3.5 flex-shrink-0 opacity-70" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                负责采购员<b class="font-medium text-[var(--color-text-dark)]">{{ detail.buyerName || '—' }}</b>
              </span>
              <span class="inline-flex items-center gap-1.5">
                <svg class="w-3.5 h-3.5 flex-shrink-0 opacity-70" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M20.59 13.41l-7.17 7.17a2 2 0 0 1-2.83 0L2 12V2h10l8.59 8.59a2 2 0 0 1 0 2.82z"/><line x1="7" y1="7" x2="7.01" y2="7"/></svg>
                来源<b class="font-medium text-[var(--color-text-dark)]">{{ sourceText(detail.sourceType) }}</b>
              </span>
              <span class="inline-flex items-center gap-1.5">
                <svg class="w-3.5 h-3.5 flex-shrink-0 opacity-70" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                {{ detail.createTime || '—' }}
              </span>
            </div>
          </div>
        </div>
      </div>

      <!-- 联系信息 -->
      <section class="detail-section detail-in">
        <div class="detail-head">
          <span class="detail-bar"></span>
          <h5>联系信息</h5>
        </div>
        <div class="grid grid-cols-2 gap-3">
          <div class="detail-field">
            <span class="detail-label">主联系人</span>
            <span class="detail-value">{{ detail.contactName || '—' }}</span>
          </div>
          <div class="detail-field">
            <span class="detail-label">联系电话</span>
            <span class="detail-value">{{ detail.contactPhone || '—' }}</span>
          </div>
          <div class="detail-field col-span-2">
            <span class="detail-label">详细地址</span>
            <span class="detail-value">{{ detail.address || '—' }}</span>
          </div>
        </div>
      </section>

      <!-- 财务信息 -->
      <section class="detail-section detail-in" style="animation-delay: 60ms">
        <div class="detail-head">
          <span class="detail-bar"></span>
          <h5>财务信息</h5>
        </div>
        <div class="grid grid-cols-2 gap-3">
          <div class="detail-field">
            <span class="detail-label">开户行</span>
            <span class="detail-value">{{ detail.bankName || '—' }}</span>
          </div>
          <div class="detail-field">
            <span class="detail-label">账户名称</span>
            <span class="detail-value">{{ detail.accountName || '—' }}</span>
          </div>
          <div class="detail-field col-span-2">
            <span class="detail-label">银行账号</span>
            <div class="flex items-center justify-between gap-3">
              <span class="detail-value font-mono tracking-wider">{{ showBank ? (detail.bankAccount || '—') : maskBankAccount(detail.bankAccount) }}</span>
              <button v-if="detail.bankAccount" type="button" @click="showBank = !showBank" class="flex items-center gap-1 flex-shrink-0 text-[12px] text-[var(--color-primary)] hover:text-[var(--color-primary-dark)] transition-colors">
                <svg v-if="!showBank" class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                <svg v-else class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94"/><path d="M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19"/><line x1="1" y1="1" x2="23" y2="23"/></svg>
                {{ showBank ? '隐藏' : '显示' }}
              </button>
            </div>
          </div>
        </div>
      </section>

      <!-- 标签 -->
      <section class="detail-section detail-in" style="animation-delay: 120ms">
        <div class="detail-head">
          <span class="detail-bar"></span>
          <h5>标签</h5>
        </div>
        <div class="flex flex-wrap gap-1.5">
          <span v-for="tag in tagList" :key="tag" class="tag-chip">{{ tag }}</span>
          <span v-if="tagList.length === 0" class="text-[13px] text-[var(--color-text-light)]">暂无标签</span>
        </div>
      </section>

      <!-- 备注 -->
      <section class="detail-section detail-in" style="animation-delay: 180ms">
        <div class="detail-head">
          <span class="detail-bar"></span>
          <h5>备注</h5>
        </div>
        <p class="detail-remark">{{ detail.remark || '暂无备注信息' }}</p>
      </section>

      <!-- 附件 -->
      <section class="detail-section detail-in" style="animation-delay: 240ms">
        <div class="detail-head">
          <span class="detail-bar"></span>
          <h5>附件<span v-if="fileList.length" class="ml-1 text-[12px] font-normal text-[var(--color-text-light)]">（{{ fileList.length }}）</span></h5>
        </div>
        <FileUpload v-model="uploadValue" :limit="1"
                    accept=".pdf,.doc,.docx,.xls,.xlsx,.jpg,.jpeg,.png,.zip,.rar"
                    @success="handleFileUploaded"/>
        <div class="mt-3 space-y-2">
          <div v-for="file in fileList" :key="file.fileId"
               class="flex items-center justify-between gap-3 px-3 py-2 rounded-lg border border-gray-200 bg-white">
            <button type="button" class="flex items-center gap-2 flex-1 min-w-0 text-left group" @click="handlePreviewFile(file)">
              <svg class="w-5 h-5 text-gray-400 flex-shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M13 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z"/><polyline points="13 2 13 9 20 9"/></svg>
              <span class="text-sm text-gray-700 truncate group-hover:text-[var(--color-primary)] transition-colors">{{ file.fileName }}</span>
            </button>
            <div class="flex items-center gap-3 flex-shrink-0 text-[12px] text-[var(--color-text-light)]">
              <span>{{ formatFileSize(file.fileSize) }}</span>
              <span>{{ file.createTime || '—' }}</span>
              <button type="button" @click="handleDeleteFile(file)" title="删除附件"
                      class="text-gray-400 hover:text-red-500 transition-colors">
                <svg class="w-4 h-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/><path d="M10 11v6"/><path d="M14 11v6"/><path d="M9 6V4a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2"/></svg>
              </button>
            </div>
          </div>
          <p v-if="!fileLoading && fileList.length === 0" class="text-[13px] text-[var(--color-text-light)]">暂无附件</p>
        </div>
      </section>

      <template #footer>
        <button @click="detailOpen = false" class="h-9 px-5 rounded-lg text-sm font-medium text-gray-600 border border-gray-300 bg-white hover:bg-gray-50 transition-colors">关闭</button>
        <button @click="handleEditFromDetail" class="h-9 px-5 rounded-lg text-sm font-medium text-white bg-[var(--color-primary)] hover:bg-[var(--color-primary-dark)] transition-colors flex items-center gap-1.5">
          <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
          编辑档案
        </button>
      </template>
    </Modal>

    <!-- 附件管理对话框 -->
    <Modal :title="attachTitle" v-model="attachOpen" width="680px">
      <FileUpload v-model="uploadValue" :limit="1"
                  accept=".pdf,.doc,.docx,.xls,.xlsx,.jpg,.jpeg,.png,.zip,.rar"
                  @success="handleFileUploaded"/>
      <div class="mt-4 space-y-2">
        <div v-for="file in fileList" :key="file.fileId"
             class="flex items-center justify-between gap-3 px-3 py-2 rounded-lg border border-gray-200 bg-white">
          <button type="button" class="flex items-center gap-2 flex-1 min-w-0 text-left group" @click="handlePreviewFile(file)">
            <svg class="w-5 h-5 text-gray-400 flex-shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M13 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z"/><polyline points="13 2 13 9 20 9"/></svg>
            <span class="text-sm text-gray-700 truncate group-hover:text-[var(--color-primary)] transition-colors">{{ file.fileName }}</span>
          </button>
          <div class="flex items-center gap-3 flex-shrink-0 text-[12px] text-[var(--color-text-light)]">
            <span>{{ formatFileSize(file.fileSize) }}</span>
            <span>{{ file.createTime || '—' }}</span>
            <button type="button" @click="handleDeleteFile(file)" title="删除附件"
                    class="text-gray-400 hover:text-red-500 transition-colors">
              <svg class="w-4 h-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/><path d="M10 11v6"/><path d="M14 11v6"/><path d="M9 6V4a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2"/></svg>
            </button>
          </div>
        </div>
        <p v-if="!fileLoading && fileList.length === 0" class="text-[13px] text-[var(--color-text-light)] text-center py-6">暂无附件</p>
      </div>
      <template #footer>
        <button @click="attachOpen = false" class="h-9 px-5 rounded-lg text-sm font-medium text-gray-600 border border-gray-300 bg-white hover:bg-gray-50 transition-colors">关闭</button>
      </template>
    </Modal>
  </div>
</template>

<script setup>
import {computed, onMounted, reactive, ref} from 'vue'
import {deleteSupplierByIds, exportSupplier, insertSupplier, selectSupplierById, selectSupplierList, updateSupplier} from '@/api/srm/supplier.js'
import {deleteSupplierFileByIds, insertSupplierFile, selectFileList} from '@/api/srm/supplierFile.js'
import {selectUserList} from '@/api/system/user.js'
import useUserStore from '@/stores/modules/userStore.js'
import {ElMessage, ElMessageBox} from '@/utils/toast.js'

const userStore = useUserStore()

//状态与等级枚举（与后端英文枚举值对应）
const statusMap = {
  QUALIFIED: {text: '合格', cls: 'bg-[#e4f4f2] text-[#26a69a]', dot: '#26a69a'},
  SUSPENDED: {text: '暂停', cls: 'bg-amber-50 text-amber-600', dot: '#f59e0b'},
  ELIMINATED: {text: '淘汰', cls: 'bg-gray-100 text-gray-500', dot: '#9CA3AF'},
  BLACKLIST: {text: '黑名单', cls: 'bg-red-50 text-red-500', dot: '#ef4444'}
}
const levelMap = {
  STRATEGIC: {text: '战略', cls: 'bg-[var(--color-primary-bg)] text-[var(--color-primary)]', dot: '#409EFF'},
  CORE: {text: '核心', cls: 'bg-[#e4f4f2] text-[#26a69a]', dot: '#26a69a'},
  GENERAL: {text: '普通', cls: 'bg-gray-100 text-gray-500', dot: '#9CA3AF'},
  BACKUP: {text: '备选', cls: 'bg-amber-50 text-amber-600', dot: '#f59e0b'}
}
const sourceMap = {DEVELOP: '自主开发', REFER: '推荐', OTHER: '其他'}

const statusOptions = [
  {label: '合格', value: 'QUALIFIED'},
  {label: '暂停', value: 'SUSPENDED'},
  {label: '淘汰', value: 'ELIMINATED'},
  {label: '黑名单', value: 'BLACKLIST'}
]
const levelOptions = [
  {label: '战略', value: 'STRATEGIC'},
  {label: '核心', value: 'CORE'},
  {label: '普通', value: 'GENERAL'},
  {label: '备选', value: 'BACKUP'}
]
const statusFilterOptions = [{label: '全部', value: ''}, ...statusOptions]
const levelFilterOptions = [{label: '全部', value: ''}, ...levelOptions]
const sourceOptions = [
  {label: '未设置', value: ''},
  {label: '自主开发', value: 'DEVELOP'},
  {label: '推荐', value: 'REFER'},
  {label: '其他', value: 'OTHER'}
]

const statusText = (v) => statusMap[v]?.text || v || '-'
const statusClass = (v) => statusMap[v]?.cls || 'bg-gray-100 text-gray-500'
const levelText = (v) => levelMap[v]?.text || v || '-'
const levelClass = (v) => levelMap[v]?.cls || 'bg-gray-100 text-gray-500'
const sourceText = (v) => sourceMap[v] || v || '-'
//档案头部状态点颜色
const statusDotColor = (v) => statusMap[v]?.dot || '#A0AEC0'
const levelDotColor = (v) => levelMap[v]?.dot || '#A0AEC0'

//银行账号脱敏：仅展示后 4 位
const maskBankAccount = (account) => {
  if (!account) return '-'
  if (account.length <= 4) return account
  return '**** **** ' + account.slice(-4)
}

const title = ref('')
const open = ref(false)
const detailOpen = ref(false)
const detail = ref({})
//银行账号明文展示开关（详情默认脱敏）
const showBank = ref(false)
//标签解析：兼容中英文逗号分隔
const tagList = computed(() => (detail.value.tags || '').split(/[,，]/).map(t => t.trim()).filter(Boolean))
//档案附件列表与上传状态
const fileList = ref([])
const fileLoading = ref(false)
const uploadValue = ref('')
//附件管理弹窗
const attachOpen = ref(false)
const attachSupplierName = ref('')
const activeSupplierId = ref(null)
const attachTitle = computed(() => attachSupplierName.value ? '附件管理 - ' + attachSupplierName.value : '附件管理')

const query = ref({
  pageNum: 1,
  pageSize: 10,
  supplierCode: '',
  supplierName: '',
  supplierStatus: '',
  supplierLevel: '',
  buyerId: ''
})

const form = reactive({
  supplierId: null,
  supplierCode: '',
  supplierName: '',
  supplierLevel: 'GENERAL',
  supplierStatus: 'QUALIFIED',
  address: '',
  contactName: '',
  contactPhone: '',
  bankName: '',
  bankAccount: '',
  accountName: '',
  buyerId: null,
  sourceType: '',
  tags: '',
  remark: ''
})

const errors = reactive({supplierName: '', buyerId: ''})

const supplierList = ref([])
const total = ref(0)
const ids = ref([])
const selectedIds = reactive(new Set())
const loading = ref(false)
const exportLoading = ref(false)

const buyerOptions = ref([])
const buyerFilterOptions = computed(() => [{userName: '全部', userId: ''}, ...buyerOptions.value])

const single = computed(() => ids.value.length !== 1)
const multple = computed(() => ids.value.length === 0)
const isAllSelected = computed(() => supplierList.value.length > 0 && selectedIds.size === supplierList.value.length)

const syncSelected = () => {
  ids.value = [...selectedIds]
}
const toggleRow = (supplierId) => {
  if (selectedIds.has(supplierId)) selectedIds.delete(supplierId)
  else selectedIds.add(supplierId)
  syncSelected()
}
const toggleSelectAll = () => {
  if (isAllSelected.value) {
    supplierList.value.forEach(r => selectedIds.delete(r.supplierId))
  } else {
    supplierList.value.forEach(r => selectedIds.add(r.supplierId))
  }
  syncSelected()
}

//构造查询参数，空条件不传，避免后端收到空字符串
const buildQuery = () => {
  const params = {pageNum: query.value.pageNum, pageSize: query.value.pageSize}
  if (query.value.supplierCode) params.supplierCode = query.value.supplierCode
  if (query.value.supplierName) params.supplierName = query.value.supplierName
  if (query.value.supplierStatus) params.supplierStatus = query.value.supplierStatus
  if (query.value.supplierLevel) params.supplierLevel = query.value.supplierLevel
  if (query.value.buyerId) params.buyerId = query.value.buyerId
  return params
}

const getList = () => {
  loading.value = true
  selectSupplierList(buildQuery()).then(res => {
    supplierList.value = res.rows
    total.value = res.total
  }).finally(() => { loading.value = false })
}

const handleQuery = () => { query.value.pageNum = 1; getList() }
const resetQuery = () => {
  query.value.supplierCode = ''
  query.value.supplierName = ''
  query.value.supplierStatus = ''
  query.value.supplierLevel = ''
  query.value.buyerId = ''
  handleQuery()
}

const resetForm = () => {
  Object.assign(form, {
    supplierId: null,
    supplierCode: '',
    supplierName: '',
    supplierLevel: 'GENERAL',
    supplierStatus: 'QUALIFIED',
    address: '',
    contactName: '',
    contactPhone: '',
    bankName: '',
    bankAccount: '',
    accountName: '',
    buyerId: userStore.id,
    sourceType: '',
    tags: '',
    remark: ''
  })
  Object.assign(errors, {supplierName: '', buyerId: ''})
}

const handleInsert = () => {
  resetForm()
  open.value = true
  title.value = '新增供应商'
}

const handleUpdate = (row) => {
  const supplierId = row ? row.supplierId : ids.value[0]
  if (!supplierId) return
  selectSupplierById(supplierId).then(res => {
    const data = res.data || {}
    Object.assign(form, {
      supplierId: data.supplierId,
      supplierCode: data.supplierCode || '',
      supplierName: data.supplierName || '',
      supplierLevel: data.supplierLevel || 'GENERAL',
      supplierStatus: data.supplierStatus || 'QUALIFIED',
      address: data.address || '',
      contactName: data.contactName || '',
      contactPhone: data.contactPhone || '',
      bankName: data.bankName || '',
      bankAccount: data.bankAccount || '',
      accountName: data.accountName || '',
      buyerId: data.buyerId || null,
      sourceType: data.sourceType || '',
      tags: data.tags || '',
      remark: data.remark || ''
    })
    Object.assign(errors, {supplierName: '', buyerId: ''})
    open.value = true
    title.value = '修改供应商'
  })
}

const handleView = (row) => {
  selectSupplierById(row.supplierId).then(res => {
    detail.value = res.data || {}
    showBank.value = false
    activeSupplierId.value = row.supplierId
    fileList.value = []
    loadFiles(row.supplierId)
    detailOpen.value = true
  })
}

//操作栏打开附件管理
const handleAttach = (row) => {
  activeSupplierId.value = row.supplierId
  attachSupplierName.value = row.supplierName || ''
  fileList.value = []
  uploadValue.value = ''
  attachOpen.value = true
  loadFiles(row.supplierId)
}

//详情内直接切换到编辑
const handleEditFromDetail = () => {
  const target = detail.value
  detailOpen.value = false
  if (target?.supplierId) handleUpdate(target)
}

//加载供应商附件
const loadFiles = (supplierId) => {
  if (!supplierId) { fileList.value = []; return }
  fileLoading.value = true
  selectFileList(supplierId).then(res => {
    fileList.value = res.data || []
  }).finally(() => { fileLoading.value = false })
}

//附件大小格式化
const formatFileSize = (size) => {
  if (size == null) return '-'
  if (size < 1024) return size + ' B'
  if (size < 1024 * 1024) return (size / 1024).toFixed(1) + ' KB'
  return (size / 1024 / 1024).toFixed(1) + ' MB'
}

//附件上传成功后写入附件记录
const handleFileUploaded = (res, rawFile) => {
  const payload = res.data.data || {}
  if (!payload.url) return
  insertSupplierFile({
    supplierId: activeSupplierId.value,
    fileName: payload.originalFilename || rawFile.name,
    fileUrl: payload.url,
    fileSize: rawFile.size,
    fileType: (rawFile.name.split('.').pop() || '').toUpperCase()
  }).then(() => {
    uploadValue.value = ''
    loadFiles(activeSupplierId.value)
  })
}

//附件预览（/profile 为后端静态资源，需拼后端地址）
const handlePreviewFile = (file) => {
  const url = file.fileUrl || ''
  window.open(url.startsWith('http') ? url : import.meta.env.VITE_APP_BASE_API + url, '_blank')
}

//删除附件
const handleDeleteFile = (file) => {
  ElMessageBox.confirm(`确定删除附件 ${file.fileName} 吗？`, '系统提示', {
    confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning'
  }).then(() => {
    deleteSupplierFileByIds(file.fileId).then(() => {
      ElMessage.success('删除成功')
      loadFiles(activeSupplierId.value)
    })
  }).catch(() => {})
}

const handleDelete = (row) => {
  const deleteIds = row ? [row.supplierId] : ids.value
  if (!deleteIds || deleteIds.length === 0) return
  ElMessageBox.confirm('删除后不可恢复，是否确认删除选中的供应商?', '系统提示', {
    confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning'
  }).then(() => {
    deleteSupplierByIds(deleteIds.join(',')).then(() => {
      ElMessage.success('删除成功')
      selectedIds.clear()
      syncSelected()
      getList()
    })
  }).catch(() => {})
}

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
  exportSupplier(params).then(blob => {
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
    link.download = '供应商档案_' + formatTimestamp(new Date()) + '.xlsx'
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    window.URL.revokeObjectURL(url)
    ElMessage.success('导出成功')
  }).finally(() => { exportLoading.value = false })
}

const validateForm = () => {
  let valid = true
  errors.supplierName = ''
  errors.buyerId = ''
  if (!form.supplierName || !form.supplierName.trim()) {
    errors.supplierName = '请输入供应商名称'
    valid = false
  }
  if (!form.buyerId) {
    errors.buyerId = '请选择负责采购员'
    valid = false
  }
  return valid
}

const submitForm = () => {
  if (!validateForm()) return
  const payload = {
    supplierId: form.supplierId,
    supplierName: form.supplierName.trim(),
    supplierLevel: form.supplierLevel,
    supplierStatus: form.supplierStatus,
    address: form.address,
    contactName: form.contactName,
    contactPhone: form.contactPhone,
    bankName: form.bankName,
    bankAccount: form.bankAccount,
    accountName: form.accountName,
    buyerId: form.buyerId,
    sourceType: form.sourceType,
    tags: form.tags,
    remark: form.remark
  }
  if (form.supplierId != null) {
    updateSupplier(payload).then(() => {
      ElMessage.success('修改成功')
      open.value = false
      getList()
    })
  } else {
    insertSupplier(payload).then(() => {
      ElMessage.success('新增成功')
      open.value = false
      getList()
    })
  }
}

//加载采购员下拉数据（管理员用于筛选与指派）
const loadBuyers = () => {
  selectUserList({pageNum: 1, pageSize: 100}).then(res => {
    buyerOptions.value = res.rows || []
  })
}

onMounted(() => {
  getList()
  loadBuyers()
})
</script>

<style scoped>
/* 档案详情弹窗 */
.detail-hero {
  position: relative;
  margin: -24px -24px 20px;
  padding: 22px 24px 18px;
  background: #e9f3ff;
  border-bottom: 1px solid rgba(179, 216, 255, 0.55);
  overflow: hidden;
}
.detail-deco {
  position: absolute;
  border-radius: 9999px;
  background: rgba(255, 255, 255, 0.55);
  pointer-events: none;
}
.detail-deco-lg {
  width: 190px;
  height: 190px;
  top: -80px;
  right: -46px;
}
.detail-deco-sm {
  width: 110px;
  height: 110px;
  bottom: -62px;
  right: 96px;
  background: rgba(255, 255, 255, 0.4);
}
.detail-avatar {
  width: 50px;
  height: 50px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  background: #fff;
  color: var(--color-primary);
  font-size: 20px;
  font-weight: 600;
  border: 1px solid rgba(179, 216, 255, 0.85);
  box-shadow: 0 4px 10px rgba(64, 158, 255, 0.16);
}
.detail-code {
  padding: 2px 7px;
  border-radius: 6px;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 11px;
  letter-spacing: 0.3px;
  color: var(--color-text-medium);
  background: rgba(255, 255, 255, 0.9);
  border: 1px solid rgba(255, 255, 255, 0.95);
  box-shadow: 0 1px 1px rgba(45, 55, 72, 0.04);
}
.hero-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 2px 10px;
  border-radius: 9999px;
  font-size: 12px;
  font-weight: 500;
  color: var(--color-text-dark);
  background: rgba(255, 255, 255, 0.92);
  box-shadow: 0 1px 3px rgba(45, 55, 72, 0.08);
}
.hero-dot {
  width: 6px;
  height: 6px;
  border-radius: 9999px;
}
.detail-section + .detail-section {
  margin-top: 18px;
}
.detail-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}
.detail-bar {
  width: 3px;
  height: 14px;
  border-radius: 9999px;
  background: var(--color-primary);
}
.detail-head h5 {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
  color: var(--color-text-dark);
}
.detail-field {
  min-width: 0;
  padding: 9px 13px 10px;
  border-radius: 10px;
  border: 1px solid #eef1f5;
  background: #f9fafb;
  transition: border-color 0.2s ease, background 0.2s ease;
}
.detail-field:hover {
  border-color: var(--color-primary-border);
  background: #fbfdff;
}
.detail-label {
  display: block;
  margin-bottom: 3px;
  font-size: 11.5px;
  color: var(--color-text-light);
}
.detail-value {
  display: block;
  font-size: 13.5px;
  font-weight: 500;
  color: var(--color-text-dark);
  word-break: break-all;
}
.tag-chip {
  display: inline-flex;
  align-items: center;
  padding: 3px 10px;
  border-radius: 7px;
  font-size: 12px;
  font-weight: 500;
  color: var(--color-primary);
  background: var(--color-primary-bg);
  border: 1px solid rgba(179, 216, 255, 0.6);
}
.detail-remark {
  margin: 0;
  min-height: 54px;
  padding: 11px 14px;
  border-radius: 10px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--color-text-medium);
  background: #f9fafb;
  border: 1px solid #eef1f5;
  border-left: 3px solid var(--color-primary-border);
  white-space: pre-wrap;
  word-break: break-word;
}
.detail-in {
  animation: detail-in 0.4s ease-out both;
}
@keyframes detail-in {
  from {
    opacity: 0;
    transform: translateY(8px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}
</style>
