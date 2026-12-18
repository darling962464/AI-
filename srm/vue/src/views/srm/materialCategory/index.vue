<template>
  <div class="app-container">
    <!-- 查询与操作 -->
    <div class="bg-white rounded-xl border border-gray-100 px-4 py-3 mb-4 shadow-[0_1px_2px_rgba(16,24,40,0.04)] flex flex-wrap items-center gap-3">
      <!-- 分类名称搜索 -->
      <div class="relative">
        <svg class="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-gray-300 pointer-events-none" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
        <input v-model="query.categoryName" placeholder="搜索分类名称" class="h-9 w-56 pl-9 pr-3 rounded-lg border border-gray-200 bg-gray-50/50 text-sm text-gray-700 placeholder:text-gray-300 outline-none transition-all focus:bg-white focus:border-[var(--color-primary)] focus:ring-2 focus:ring-[var(--color-primary)]/15" @keyup.enter="handleQuery"/>
      </div>
      <!-- 状态筛选 -->
      <div class="w-32">
        <Select v-model="query.status" :options="statusFilterOptions"/>
      </div>
      <!-- 搜索 -->
      <button @click="handleQuery" :disabled="loading" class="h-9 px-4 rounded-lg text-sm font-medium text-white transition-all flex items-center gap-1.5 shadow-[0_2px_6px_rgba(64,158,255,0.25)]" :class="loading ? 'bg-[var(--color-primary)]/50 cursor-not-allowed' : 'bg-[var(--color-primary)] hover:bg-[var(--color-primary-dark)] active:scale-[0.98]'">
        <svg v-if="!loading" class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
        <svg v-else class="w-3.5 h-3.5 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
        {{ loading ? '查询中...' : '搜索' }}
      </button>
      <!-- 重置 -->
      <button @click="resetQuery" :disabled="loading" class="h-9 px-3.5 rounded-lg text-sm text-gray-500 hover:text-gray-700 hover:bg-gray-100 transition-colors flex items-center gap-1" :class="{ 'opacity-50 cursor-not-allowed': loading }">
        <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"><polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>重置
      </button>
      <!-- 新增分类 -->
      <button @click="handleInsert" class="ml-auto h-9 px-4 rounded-lg text-sm font-medium text-white bg-[var(--color-primary)] hover:bg-[var(--color-primary-dark)] shadow-[0_2px_6px_rgba(64,158,255,0.25)] active:scale-[0.98] transition-all flex items-center gap-1.5">
        <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>新增分类
      </button>
    </div>

    <!-- 分类树形表格 -->
    <div class="bg-white rounded-xl border border-gray-100 shadow-[0_1px_2px_rgba(16,24,40,0.04)] overflow-hidden">
      <!-- 卡片头：标题 + 展开收起 -->
      <div class="flex flex-wrap items-center justify-between gap-2 px-5 py-3 border-b border-gray-100">
        <div class="flex items-center gap-2">
          <h2 class="text-sm font-semibold text-gray-800">分类结构</h2>
          <span class="h-5 min-w-[20px] px-1.5 rounded-md bg-gray-100 text-[11px] font-medium text-gray-500 inline-flex items-center justify-center tabular-nums">{{ stats.total }}</span>
          <span v-if="!isFiltering" class="text-xs text-gray-400">支持拖拽排序 / 调整上级</span>
        </div>
        <!-- 筛选结果为平铺展示，展开收起无意义 -->
        <div v-if="!isFiltering" class="flex items-center gap-1">
          <button @click="expandAll" class="h-7 px-2 rounded-md text-xs text-gray-400 hover:text-gray-600 hover:bg-gray-100 transition-colors flex items-center gap-1">
            <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M8 3H5a2 2 0 0 0-2 2v3"/><path d="M21 8V5a2 2 0 0 0-2-2h-3"/><path d="M3 16v3a2 2 0 0 0 2 2h3"/><path d="M16 21h3a2 2 0 0 0 2-2v-3"/></svg>全部展开
          </button>
          <button @click="collapseAll" class="h-7 px-2 rounded-md text-xs text-gray-400 hover:text-gray-600 hover:bg-gray-100 transition-colors flex items-center gap-1">
            <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M8 3v3a2 2 0 0 1-2 2H3"/><path d="M21 8h-3a2 2 0 0 1-2-2V3"/><path d="M3 16h3a2 2 0 0 1 2 2v3"/><path d="M16 21v-3a2 2 0 0 1 2-2h3"/></svg>全部折叠
          </button>
        </div>
      </div>

      <!-- 筛选提示 -->
      <div v-if="isFiltering" class="flex items-center gap-2 px-5 py-2 bg-[#f8fbff] border-b border-[#eef5ff] text-xs text-[#3a8ee6]">
        <svg class="w-3.5 h-3.5 flex-shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>
        当前为筛选结果，已平铺展示全部命中的分类
      </div>

      <div class="overflow-x-auto relative">
        <!-- 加载遮罩 -->
        <div v-if="loading" class="absolute inset-0 bg-white/70 backdrop-blur-[1px] z-10 flex items-center justify-center">
          <div class="flex items-center gap-2.5 px-4 py-2.5 rounded-full bg-white border border-gray-100 shadow-[0_4px_16px_rgba(16,24,40,0.08)]">
            <svg class="w-4 h-4 animate-spin text-[var(--color-primary)]" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" stroke-dasharray="32" stroke-linecap="round" class="opacity-25"/><path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>
            <span class="text-xs text-gray-500">加载中...</span>
          </div>
        </div>
        <table class="w-full min-w-[860px] text-sm">
          <thead>
            <tr class="bg-gray-50/70">
              <th class="px-4 py-2.5 text-left text-xs font-medium text-gray-400 tracking-wide">分类名称</th>
              <th class="w-[92px] px-3 py-2.5 text-center text-xs font-medium text-gray-400 tracking-wide">层级</th>
              <th class="w-[84px] px-3 py-2.5 text-center text-xs font-medium text-gray-400 tracking-wide">排序</th>
              <th class="w-[104px] px-3 py-2.5 text-center text-xs font-medium text-gray-400 tracking-wide">状态</th>
              <th class="w-[280px] px-3 py-2.5 text-center text-xs font-medium text-gray-400 tracking-wide">操作</th>
            </tr>
          </thead>
          <tbody ref="tbodyRef">
            <tr v-for="row in flatRows" :key="row.materialCategoryId"
                :data-row-id="row.materialCategoryId"
                :draggable="!isFiltering"
                @dragstart="onDragStart(row, $event)"
                @dragover="onDragOver(row, $event)"
                @dragleave="onDragLeave(row, $event)"
                @drop="onDrop(row, $event)"
                @dragend="onDragEnd"
                class="border-t border-gray-50 hover:bg-[#f8fbfe] transition-colors"
                :class="{ 'opacity-40': dragId === row.materialCategoryId }"
                :style="dropTarget && dropTarget.id === row.materialCategoryId && dropTarget.mode === 'into' ? { backgroundColor: '#ecf5ff' } : null">
              <!-- 分类名称（带层级缩进） -->
              <td class="relative px-4 py-2.5" :style="{ paddingLeft: (row.depth * 28 + 16) + 'px' }">
                <!-- 拖拽插入位置指示线（插入到行前/行后） -->
                <div v-if="dropTarget && dropTarget.id === row.materialCategoryId && dropTarget.mode !== 'into'"
                     class="mc-drop-line absolute right-3 h-[2px] bg-[var(--color-primary)] pointer-events-none z-[1]"
                     :class="dropTarget.mode === 'before' ? 'top-0' : 'bottom-0'"
                     :style="{ left: (row.depth * 28 + 16) + 'px' }">
                  <span class="mc-drop-dot absolute -left-[3px] top-1/2 -translate-y-1/2 w-2 h-2 rounded-full bg-[var(--color-primary)]"></span>
                </div>
                <div class="flex items-center gap-2 min-w-0">
                  <!-- 拖拽把手 -->
                  <span v-if="!isFiltering" class="w-4 h-6 flex-shrink-0 flex items-center justify-center text-gray-300 cursor-grab active:cursor-grabbing" title="拖拽调整顺序或上级">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="currentColor"><circle cx="9" cy="6" r="1.6"/><circle cx="15" cy="6" r="1.6"/><circle cx="9" cy="12" r="1.6"/><circle cx="15" cy="12" r="1.6"/><circle cx="9" cy="18" r="1.6"/><circle cx="15" cy="18" r="1.6"/></svg>
                  </span>
                  <!-- 展开/折叠箭头 -->
                  <button v-if="row.children && row.children.length > 0" @click="toggleExpand(row)" class="w-5 h-5 flex-shrink-0 rounded-md flex items-center justify-center text-gray-300 hover:text-gray-500 hover:bg-gray-100 transition-colors">
                    <svg class="w-3 h-3 transition-transform duration-200" :class="{ 'rotate-90': !collapsedIds.has(row.materialCategoryId) }" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><polyline points="9 18 15 12 9 6"/></svg>
                  </button>
                  <span v-else class="w-5 flex-shrink-0"></span>
                  <!-- 层级图标（一级蓝 / 二级青 / 三级橙） -->
                  <span class="w-7 h-7 flex-shrink-0 rounded-lg flex items-center justify-center" :class="levelStyles[row.categoryLevel]?.icon || 'bg-gray-100 text-gray-400'">
                    <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z"/></svg>
                  </span>
                  <span class="truncate" :class="row.status === 'DISABLE' ? 'text-gray-400' : (row.depth === 0 ? 'font-medium text-gray-800' : 'text-gray-700')">{{ row.categoryName }}</span>
                </div>
              </td>
              <!-- 层级徽章 -->
              <td class="px-3 py-2.5 text-center">
                <span class="inline-flex items-center h-5 px-2 rounded-md text-[11px] font-medium" :class="levelStyles[row.categoryLevel]?.tag || 'bg-gray-100 text-gray-500'">{{ row.categoryLevel }} 级</span>
              </td>
              <!-- 排序 -->
              <td class="px-3 py-2.5 text-center">
                <span class="tabular-nums text-gray-500">{{ row.sort }}</span>
              </td>
              <!-- 状态 -->
              <td class="px-3 py-2.5 text-center">
                <span class="inline-flex items-center gap-1.5 h-6 px-2 rounded-full text-xs" :class="row.status === 'ENABLE' ? 'bg-[#e9f7f5] text-[#1f8d82]' : 'bg-gray-100 text-gray-400'">
                  <span class="w-1.5 h-1.5 rounded-full" :class="row.status === 'ENABLE' ? 'bg-[#26a69a]' : 'bg-gray-400'"></span>
                  {{ row.status === 'ENABLE' ? '启用' : '停用' }}
                </span>
              </td>
              <!-- 操作 -->
              <td class="px-3 py-2.5">
                <div class="flex items-center justify-center gap-1">
                  <button v-if="row.categoryLevel < 3" @click="handleAddChild(row)" class="h-7 px-2 rounded-md text-xs font-medium text-[#3a8ee6] hover:bg-[#ecf5ff] transition-colors">新增下级</button>
                  <button @click="handleUpdate(row)" class="h-7 px-2 rounded-md text-xs font-medium text-gray-500 hover:text-gray-700 hover:bg-gray-100 transition-colors">修改</button>
                  <button @click="handleToggleStatus(row)" class="h-7 px-2 rounded-md text-xs font-medium transition-colors" :class="row.status === 'ENABLE' ? 'text-[#d97706] hover:bg-[#fff7e6]' : 'text-[#26a69a] hover:bg-[#e9f7f5]'">{{ row.status === 'ENABLE' ? '停用' : '启用' }}</button>
                  <button @click="handleDelete(row)" class="h-7 px-2 rounded-md text-xs font-medium text-red-400 hover:text-red-500 hover:bg-red-50 transition-colors">删除</button>
                </div>
              </td>
            </tr>
            <!-- 空状态 -->
            <tr v-if="flatRows.length === 0 && !loading">
              <td colspan="5" class="px-4 py-16">
                <div class="flex flex-col items-center gap-3">
                  <span class="w-14 h-14 rounded-2xl bg-gray-50 flex items-center justify-center text-gray-300">
                    <svg class="w-7 h-7" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><path d="M6 14l1.5-2.9A2 2 0 0 1 9.24 10H20a2 2 0 0 1 1.94 2.5l-1.54 6a2 2 0 0 1-1.95 1.5H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h3.9a2 2 0 0 1 1.69.9l.81 1.2a2 2 0 0 0 1.67.9H18a2 2 0 0 1 2 2v2"/></svg>
                  </span>
                  <div class="text-center">
                    <p class="text-sm text-gray-500">暂无分类数据</p>
                    <p class="text-xs text-gray-400 mt-1">点击右上角「新增分类」创建第一个物料分类</p>
                  </div>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <!-- 新增/修改对话框 -->
    <Modal :title="title" v-model="open" width="560px">
      <form @submit.prevent="submitForm" class="space-y-5">
        <!-- 基本信息 -->
        <div>
          <div class="flex items-center gap-2 mb-3">
            <span class="w-6 h-6 rounded-md bg-[#ecf5ff] text-[#3a8ee6] flex items-center justify-center">
              <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z"/><line x1="12" y1="11" x2="12" y2="17"/><line x1="9" y1="14" x2="15" y2="14"/></svg>
            </span>
            <span class="text-sm font-medium text-gray-700">基本信息</span>
          </div>
          <div class="space-y-4">
            <div>
              <label class="block mb-1.5 text-[13px] text-gray-600">上级分类</label>
              <Select v-model="form.parentId" :options="parentOptions" placeholder="请选择上级分类"/>
            </div>
            <div>
              <label class="block mb-1.5 text-[13px] text-gray-600">分类名称 <span class="text-red-500">*</span></label>
              <input v-model="form.categoryName" placeholder="请输入分类名称" class="w-full h-9 px-3 rounded-lg border border-gray-200 bg-gray-50/50 text-sm text-gray-700 placeholder:text-gray-300 outline-none transition-all focus:bg-white focus:border-[var(--color-primary)] focus:ring-2 focus:ring-[var(--color-primary)]/15" :class="{ '!border-red-400': errors.categoryName }"/>
              <p v-if="errors.categoryName" class="text-red-500 text-xs mt-1">{{ errors.categoryName }}</p>
            </div>
            <div class="grid grid-cols-2 gap-4">
              <div>
                <label class="block mb-1.5 text-[13px] text-gray-600">排序</label>
                <input v-model.number="form.sort" type="number" min="0" placeholder="数字越小越靠前" class="w-full h-9 px-3 rounded-lg border border-gray-200 bg-gray-50/50 text-sm text-gray-700 placeholder:text-gray-300 outline-none transition-all focus:bg-white focus:border-[var(--color-primary)] focus:ring-2 focus:ring-[var(--color-primary)]/15"/>
              </div>
              <div>
                <label class="block mb-1.5 text-[13px] text-gray-600">状态</label>
                <Select v-model="form.status" :options="statusOptions" placeholder="请选择状态"/>
              </div>
            </div>
          </div>
        </div>
        <!-- 规则说明 -->
        <div class="flex gap-2.5 p-3 rounded-lg bg-[#f8fbff] border border-[#eaf3ff]">
          <svg class="w-4 h-4 text-[#3a8ee6] flex-shrink-0 mt-0.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>
          <p class="text-xs leading-relaxed text-gray-500">分类最多支持 3 级；停用分类下不允许新增下级，停用父分类会一并停用全部下级。</p>
        </div>
      </form>
      <template #footer>
        <button @click="open = false" class="h-9 px-4 rounded-lg text-sm text-gray-600 border border-gray-200 bg-white hover:bg-gray-50 transition-colors">取消</button>
        <button @click="submitForm" class="h-9 px-5 rounded-lg text-sm font-medium text-white bg-[var(--color-primary)] hover:bg-[var(--color-primary-dark)] shadow-[0_2px_6px_rgba(64,158,255,0.25)] active:scale-[0.98] transition-all">保存</button>
      </template>
    </Modal>
  </div>
</template>

<script setup>
import {computed, nextTick, onMounted, reactive, ref} from 'vue'
import {
  deleteMaterialCategoryById,
  insertMaterialCategory,
  selectMaterialCategoryById,
  selectMaterialCategoryList,
  updateMaterialCategory,
  updateMaterialCategorySort
} from '@/api/srm/materialCategory.js'
import {ElMessage, ElMessageBox} from '@/utils/toast.js'

//筛选下拉：全部 / 启用 / 停用
const statusFilterOptions = [
  {label: '全部', value: ''},
  {label: '启用', value: 'ENABLE'},
  {label: '停用', value: 'DISABLE'}
]

//表单状态下拉
const statusOptions = [
  {label: '启用', value: 'ENABLE'},
  {label: '停用', value: 'DISABLE'}
]

//层级视觉样式：图标底色 / 层级徽章配色（一级蓝、二级青、三级橙）
const levelStyles = {
  1: {icon: 'bg-[#ecf5ff] text-[#3a8ee6]', tag: 'bg-[#ecf5ff] text-[#3a8ee6]'},
  2: {icon: 'bg-[#e4f4f2] text-[#1f8d82]', tag: 'bg-[#e4f4f2] text-[#1f8d82]'},
  3: {icon: 'bg-[#fff4e5] text-[#d97706]', tag: 'bg-[#fff4e5] text-[#d97706]'}
}

const query = ref({categoryName: '', status: ''})
const tableList = ref([])
//折叠节点ID集合（默认全部展开）
const collapsedIds = ref(new Set())
//全量平铺数据（用于构建完整分类树与上级下拉，不受筛选影响）
const fullList = ref([])
const loading = ref(false)
//本次查询结果是否为筛选平铺模式
const flatMode = ref(false)

const open = ref(false)
const title = ref('')
const form = reactive({
  materialCategoryId: null,
  parentId: 0,
  categoryName: '',
  sort: 0,
  status: 'ENABLE'
})
const errors = reactive({categoryName: ''})

//平铺列表构建树
const buildTree = (data, parentId) => {
  const result = []
  for (const item of data) {
    if (item.parentId === parentId) {
      const children = buildTree(data, item.materialCategoryId)
      if (children.length > 0) item.children = children
      result.push(item)
    }
  }
  return result
}

//获取分类自身及全部子孙ID（编辑时上级下拉排除，避免形成环）
const getDescendantIds = (id) => {
  const ids = new Set([id])
  let changed = true
  while (changed) {
    changed = false
    for (const item of fullList.value) {
      if (!ids.has(item.materialCategoryId) && ids.has(item.parentId)) {
        ids.add(item.materialCategoryId)
        changed = true
      }
    }
  }
  return ids
}

//上级分类下拉：顶级 + 整棵树（按层级缩进），编辑时排除自身及子孙
const parentOptions = computed(() => {
  const options = [{label: '顶级分类', value: 0}]
  const exclude = form.materialCategoryId != null ? getDescendantIds(form.materialCategoryId) : new Set()
  const walk = (nodes) => {
    for (const node of nodes) {
      if (!exclude.has(node.materialCategoryId)) {
        options.push({label: '　'.repeat(node.categoryLevel - 1) + node.categoryName, value: node.materialCategoryId})
        if (node.children) walk(node.children)
      }
    }
  }
  walk(buildTree(fullList.value.map(item => ({...item})), 0))
  return options
})

const loadFullList = () => selectMaterialCategoryList({}).then(res => {
  fullList.value = res.data || []
})

//折叠/展开节点
const toggleExpand = (row) => {
  const id = row.materialCategoryId
  if (collapsedIds.value.has(id)) collapsedIds.value.delete(id)
  else collapsedIds.value.add(id)
}

//把树按展开状态拍平为带缩进深度的行数组（不再需要递归组件）
const flatRows = computed(() => {
  const rows = []
  const walk = (nodes, depth) => {
    for (const node of nodes) {
      rows.push({...node, depth})
      if (node.children && node.children.length > 0 && !collapsedIds.value.has(node.materialCategoryId)) {
        walk(node.children, depth + 1)
      }
    }
  }
  walk(tableList.value, 0)
  return rows
})

//分类总数（按当前查询结果拍平统计）
const stats = computed(() => {
  let total = 0
  const walk = (nodes) => {
    for (const node of nodes) {
      total++
      if (node.children) walk(node.children)
    }
  }
  walk(tableList.value)
  return {total}
})

//当前列表是否为筛选平铺结果（筛选结果为平铺展示，无层级折叠）
const isFiltering = computed(() => flatMode.value)

/* ---------------- 拖拽排序 / 调整上级 ---------------- */

//被拖拽节点ID（用于行半透明样式）
const dragId = ref(null)
//被拖拽节点的原上级ID
let dragParentId = 0
//被拖拽节点自身及全部子孙ID（禁止拖入自身子树）
let dragDescendantIds = new Set()
//被拖拽节点的子树深度（层级校验）
let dragSubtreeDepth = 1
//当前悬停的落点 {id, mode: 'before' | 'after' | 'into'}
const dropTarget = ref(null)
//表格主体引用（用于读取行位置与播放落位动画）
const tbodyRef = ref(null)

//记录当前各行位置，供拖放后计算位移动画
const captureRowRects = () => {
  const rects = new Map()
  tbodyRef.value?.querySelectorAll('tr[data-row-id]').forEach(tr => {
    rects.set(tr.dataset.rowId, tr.getBoundingClientRect())
  })
  return rects
}

//拖放后播行动画：已有行从旧位置滑到新位置、新出现行淡入、被拖行落位高亮
const playDropAnimation = (prevRects, movedId) => {
  nextTick(() => {
    //等待 DOM 更新后逐行对比新旧位置
    tbodyRef.value?.querySelectorAll('tr[data-row-id]').forEach(tr => {
      const prev = prevRects.get(tr.dataset.rowId)
      //新出现的行（如拖入折叠节点后展开的子级）淡入滑落
      if (!prev) {
        tr.animate(
            [{opacity: 0, transform: 'translateY(-6px)'}, {opacity: 1, transform: 'translateY(0)'}],
            {duration: 240, easing: 'cubic-bezier(0.2, 0, 0, 1)'}
        )
        return
      }
      //已有行：从旧位置平滑滑到新位置（FLIP）
      const deltaY = prev.top - tr.getBoundingClientRect().top
      if (Math.abs(deltaY) >= 1) {
        tr.animate(
            [{transform: `translateY(${deltaY}px)`}, {transform: 'translateY(0)'}],
            {duration: 280, easing: 'cubic-bezier(0.2, 0, 0, 1)'}
        )
      }
    })
    //被拖行落位后短暂高亮脉冲
    const movedRow = tbodyRef.value?.querySelector(`tr[data-row-id="${movedId}"]`)
    if (movedRow) {
      movedRow.animate(
          [{backgroundColor: 'rgba(64, 158, 255, 0.16)'}, {backgroundColor: 'rgba(64, 158, 255, 0)'}],
          {duration: 700, easing: 'ease-out'}
      )
    }
  })
}

//按ID递归查找树节点
const findNodeById = (nodes, id) => {
  for (const node of nodes) {
    if (node.materialCategoryId === id) return node
    if (node.children) {
      const found = findNodeById(node.children, id)
      if (found) return found
    }
  }
  return null
}

//收集节点自身及全部子孙ID
const collectSubtreeIds = (node, ids) => {
  ids.add(node.materialCategoryId)
  if (node.children) {
    for (const child of node.children) collectSubtreeIds(child, ids)
  }
}

//计算子树深度（节点自身算 1 层）
const getSubtreeDepth = (node) => {
  if (!node.children || node.children.length === 0) return 1
  return 1 + Math.max(...node.children.map(child => getSubtreeDepth(child)))
}

//判断落点是否允许放置（与后端校验规则保持一致）
const canDrop = (row, mode) => {
  //不能拖到自身及其子孙上
  if (dragDescendantIds.has(row.materialCategoryId)) return false
  //落点决定的上级与层级：行前/行后为同级，拖入行内为下一级
  const newParentId = mode === 'into' ? row.materialCategoryId : row.parentId
  const newLevel = mode === 'into' ? row.categoryLevel + 1 : row.categoryLevel
  //平移后整棵子树不能超过 3 级
  if (newLevel + dragSubtreeDepth - 1 > 3) return false
  //同一上级下的纯排序不受父分类状态与重名限制
  if (newParentId === dragParentId) return true
  const parentNode = newParentId === 0 ? null : findNodeById(tableList.value, newParentId)
  //不允许调整到停用分类下
  if (parentNode && parentNode.status !== 'ENABLE') return false
  //新上级下不允许同名
  const dragNode = findNodeById(tableList.value, dragId.value)
  const siblings = parentNode ? (parentNode.children || []) : tableList.value
  return !siblings.some(item => item.materialCategoryId !== dragId.value && item.categoryName === dragNode.categoryName)
}

//拖拽开始：记录被拖节点信息
const onDragStart = (row, e) => {
  //加载中、操作按钮上按下不触发拖拽
  if (loading.value || e.target.closest('button')) {
    e.preventDefault()
    return
  }
  const node = findNodeById(tableList.value, row.materialCategoryId)
  if (!node) return
  dragId.value = node.materialCategoryId
  dragParentId = node.parentId
  dragDescendantIds = new Set()
  collectSubtreeIds(node, dragDescendantIds)
  dragSubtreeDepth = getSubtreeDepth(node)
  e.dataTransfer.effectAllowed = 'move'
  e.dataTransfer.setData('text/plain', String(node.materialCategoryId))
  //自定义拖拽快照：白底小卡片 + 轻微倾斜
  const ghost = document.createElement('div')
  ghost.className = 'mc-drag-ghost'
  const dot = document.createElement('span')
  dot.className = 'mc-drag-ghost-dot'
  ghost.appendChild(dot)
  ghost.appendChild(document.createTextNode(node.categoryName))
  document.body.appendChild(ghost)
  e.dataTransfer.setDragImage(ghost, ghost.offsetWidth / 2, ghost.offsetHeight / 2)
  //浏览器拍完快照后移除临时节点
  setTimeout(() => ghost.remove(), 0)
}

//拖拽悬停：按行的上/中/下区域判定落点
const onDragOver = (row, e) => {
  if (!dragId.value) return
  const rect = e.currentTarget.getBoundingClientRect()
  const offsetY = e.clientY - rect.top
  //上 25% 插入到行前，下 25% 插入到行后，中间 50% 成为其子级
  let mode
  if (offsetY < rect.height * 0.25) mode = 'before'
  else if (offsetY > rect.height * 0.75) mode = 'after'
  else mode = 'into'
  //非法落点：不显示指示也不允许放置
  if (!canDrop(row, mode)) {
    dropTarget.value = null
    e.dataTransfer.dropEffect = 'none'
    return
  }
  e.preventDefault()
  e.dataTransfer.dropEffect = 'move'
  dropTarget.value = {id: row.materialCategoryId, mode}
}

//拖拽离开行：清空该行落点（仍在行内元素间移动时忽略）
const onDragLeave = (row, e) => {
  if (e.relatedTarget && e.currentTarget.contains(e.relatedTarget)) return
  if (dropTarget.value && dropTarget.value.id === row.materialCategoryId) {
    dropTarget.value = null
  }
}

//拖拽结束：重置全部拖拽状态
const onDragEnd = () => {
  dragId.value = null
  dragParentId = 0
  dragDescendantIds = new Set()
  dragSubtreeDepth = 1
  dropTarget.value = null
}

//拖放：把被拖节点移入落点位置，重排受影响分组的排序值后提交
const onDrop = (row, e) => {
  e.preventDefault()
  const target = dropTarget.value
  const movedId = dragId.value
  //丢弃过期或无效的落点
  if (!target || target.id !== row.materialCategoryId || movedId == null) return
  const movedNode = findNodeById(tableList.value, movedId)
  if (!movedNode) return
  //先记录各行旧位置，用于落放后的位移动画
  const prevRects = captureRowRects()
  const oldParentId = movedNode.parentId
  const newParentId = target.mode === 'into' ? row.materialCategoryId : row.parentId
  //从旧父级的子节点数组移除（根分类直接维护在 tableList 上）
  const oldSiblings = oldParentId === 0 ? tableList.value : (findNodeById(tableList.value, oldParentId)?.children || [])
  const oldIndex = oldSiblings.findIndex(node => node.materialCategoryId === movedId)
  if (oldIndex > -1) oldSiblings.splice(oldIndex, 1)
  //新父级若还没有子节点数组则补上，保证后续插入能落到树上
  const newParentNode = newParentId === 0 ? null : findNodeById(tableList.value, newParentId)
  if (newParentNode && !newParentNode.children) newParentNode.children = []
  const newSiblings = newParentNode ? newParentNode.children : tableList.value
  if (target.mode === 'into') {
    //拖入：追加到末尾，并自动展开目标节点便于看到结果
    newSiblings.push(movedNode)
    collapsedIds.value.delete(newParentId)
  } else {
    //行前/行后插入：以落点行的位置定位（自身已移除，不影响同组内排序）
    let insertIndex = newSiblings.findIndex(node => node.materialCategoryId === row.materialCategoryId)
    if (target.mode === 'after') insertIndex += 1
    newSiblings.splice(insertIndex, 0, movedNode)
  }
  //更新上级
  movedNode.parentId = newParentId
  //重排受影响同级分组的排序值（1..n）并组装提交数据
  const payload = []
  const parentIds = newParentId === oldParentId ? [newParentId] : [oldParentId, newParentId]
  for (const parentId of parentIds) {
    const siblings = parentId === 0 ? tableList.value : (findNodeById(tableList.value, parentId)?.children || [])
    siblings.forEach((node, index) => {
      payload.push({materialCategoryId: node.materialCategoryId, parentId, sort: index + 1})
    })
  }
  //提交后统一刷新：成功等落位动画播完再静默同步，失败立即带遮罩刷新回滚（错误由请求拦截器提示）
  updateMaterialCategorySort(payload).then(() => {
    ElMessage.success('排序保存成功')
    //等行位移动画结束后再拉取列表，避免加载遮罩打断动画
    setTimeout(() => getList(true), 300)
  }).catch(() => {
    getList()
  })
  //播放落位动画：行平滑滑入新位置 + 被拖行高亮
  playDropAnimation(prevRects, movedId)
}

//全部展开：清空折叠集合
const expandAll = () => {
  collapsedIds.value = new Set()
}

//全部折叠：收集所有含子节点的分类ID
const collapseAll = () => {
  const ids = new Set()
  const walk = (nodes) => {
    for (const node of nodes) {
      if (node.children && node.children.length > 0) {
        ids.add(node.materialCategoryId)
        walk(node.children)
      }
    }
  }
  walk(tableList.value)
  collapsedIds.value = ids
}

//查询列表；silent 为 true 时不显示加载遮罩（拖拽落位后的静默同步）
const getList = (silent = false) => {
  if (!silent) loading.value = true
  const params = {}
  if (query.value.categoryName) params.categoryName = query.value.categoryName
  if (query.value.status) params.status = query.value.status
  selectMaterialCategoryList(params).then(res => {
    const data = res.data || []
    flatMode.value = !!(params.categoryName || params.status)
    if (flatMode.value) {
      //筛选时平铺展示，不构建树
      tableList.value = data.map(item => ({...item}))
    } else {
      tableList.value = buildTree(data, 0)
    }
  }).finally(() => { if (!silent) loading.value = false })
}

const handleQuery = () => getList()
const resetQuery = () => {
  query.value.categoryName = ''
  query.value.status = ''
  getList()
}

const resetForm = () => {
  Object.assign(form, {materialCategoryId: null, parentId: 0, categoryName: '', sort: 0, status: 'ENABLE'})
  errors.categoryName = ''
}

const handleInsert = () => {
  loadFullList().then(() => {
    resetForm()
    open.value = true
    title.value = '新增物料分类'
  })
}

//行内新增下级：预选上级
const handleAddChild = (row) => {
  loadFullList().then(() => {
    resetForm()
    form.parentId = row.materialCategoryId
    open.value = true
    title.value = '新增下级分类'
  })
}

const handleUpdate = (row) => {
  Promise.all([selectMaterialCategoryById(row.materialCategoryId), loadFullList()]).then(([res]) => {
    const data = res.data || {}
    Object.assign(form, {
      materialCategoryId: data.materialCategoryId,
      parentId: data.parentId,
      categoryName: data.categoryName || '',
      sort: data.sort ?? 0,
      status: data.status || 'ENABLE'
    })
    errors.categoryName = ''
    open.value = true
    title.value = '修改物料分类'
  })
}

//行内启用/停用
const handleToggleStatus = (row) => {
  const next = row.status === 'ENABLE' ? 'DISABLE' : 'ENABLE'
  const tip = next === 'DISABLE'
      ? `停用「${row.categoryName}」后，其下所有下级分类将一并停用，是否继续？`
      : `是否确认启用「${row.categoryName}」？`
  ElMessageBox.confirm(tip, '系统提示', {
    confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning'
  }).then(() => {
    updateMaterialCategory({
      materialCategoryId: row.materialCategoryId,
      parentId: row.parentId,
      categoryName: row.categoryName,
      sort: row.sort,
      status: next
    }).then(() => {
      ElMessage.success(next === 'DISABLE' ? '停用成功' : '启用成功')
      getList()
    })
  }).catch(() => {})
}

const handleDelete = (row) => {
  ElMessageBox.confirm(`是否确认删除分类「${row.categoryName}」？`, '系统提示', {
    confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning'
  }).then(() => {
    deleteMaterialCategoryById(row.materialCategoryId).then(() => {
      ElMessage.success('删除成功')
      getList()
    })
  }).catch(() => {})
}

const validateForm = () => {
  errors.categoryName = ''
  if (!form.categoryName || !form.categoryName.trim()) {
    errors.categoryName = '请输入分类名称'
    return false
  }
  return true
}

const submitForm = () => {
  if (!validateForm()) return
  const payload = {
    materialCategoryId: form.materialCategoryId,
    parentId: form.parentId,
    categoryName: form.categoryName.trim(),
    sort: form.sort === '' || form.sort == null ? 0 : form.sort,
    status: form.status
  }
  const isUpdate = form.materialCategoryId != null
  const action = isUpdate ? updateMaterialCategory : insertMaterialCategory
  action(payload).then(() => {
    ElMessage.success(isUpdate ? '修改成功' : '新增成功')
    open.value = false
    getList()
  })
}

onMounted(() => getList())
</script>

<style>
/* 拖拽插入指示线：出现时自左向右轻微滑入 */
.mc-drop-line {
  animation: mc-drop-line-in 160ms cubic-bezier(0.2, 0, 0, 1);
}

@keyframes mc-drop-line-in {
  from {
    opacity: 0;
    translate: -8px 0;
  }
  to {
    opacity: 1;
    translate: 0 0;
  }
}

/* 指示线左端圆点：弹性放大出现 */
.mc-drop-dot {
  animation: mc-drop-dot-in 200ms cubic-bezier(0.34, 1.56, 0.64, 1);
}

@keyframes mc-drop-dot-in {
  from {
    scale: 0;
  }
  to {
    scale: 1;
  }
}

/* 自定义拖拽快照：白底小卡片 + 轻微倾斜（动态挂到 body，需非 scoped 样式） */
.mc-drag-ghost {
  position: fixed;
  top: -200px;
  left: -200px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  max-width: 260px;
  padding: 8px 14px;
  border-radius: 10px;
  border: 1px solid rgba(64, 158, 255, 0.35);
  background: #fff;
  box-shadow: 0 12px 28px rgba(16, 24, 40, 0.18), 0 2px 6px rgba(16, 24, 40, 0.08);
  font-size: 13px;
  color: #1f2d3d;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  transform: rotate(2deg);
  pointer-events: none;
}

.mc-drag-ghost-dot {
  width: 6px;
  height: 6px;
  flex-shrink: 0;
  border-radius: 9999px;
  background: var(--color-primary, #409eff);
}
</style>
