<template>
  <div class="relative" ref="rootRef">
    <!-- 选择框 -->
    <div @click="toggle"
         class="h-9 px-3 rounded-lg border text-sm flex items-center justify-between cursor-pointer bg-white transition-colors"
         :class="error ? 'border-red-400' : 'border-gray-300 hover:border-gray-400'">
      <span class="truncate" :class="selectedNode ? 'text-gray-700' : 'text-gray-400'">
        {{ selectedNode ? selectedNode.path : placeholder }}
      </span>
      <span class="flex items-center gap-1 flex-shrink-0 ml-2">
        <!-- 清除 -->
        <button v-if="clearable && selectedNode" @click.stop="clear" title="清除"
                class="w-4 h-4 flex items-center justify-center rounded-full text-gray-300 hover:text-gray-500 hover:bg-gray-100 transition-colors">
          <svg class="w-3 h-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round">
            <line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/>
          </svg>
        </button>
        <!-- 展开箭头 -->
        <svg class="w-3.5 h-3.5 text-gray-400 transition-transform duration-200" :class="{ 'rotate-180': open }" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
          <polyline points="6 9 12 15 18 9"/>
        </svg>
      </span>
    </div>

    <!-- 下拉面板 -->
    <div v-if="open" class="absolute top-full left-0 mt-1 w-full min-w-[240px] bg-white border border-gray-200 rounded-lg shadow-lg z-50 overflow-hidden">
      <!-- 搜索 -->
      <div class="p-2 border-b border-gray-100">
        <input v-model="keyword" placeholder="搜索分类名称"
               class="w-full h-8 px-2.5 rounded-md border border-gray-200 bg-gray-50/50 text-sm text-gray-700 placeholder:text-gray-300 outline-none transition-all focus:bg-white focus:border-[var(--color-primary)]"/>
      </div>
      <!-- 分类列表 -->
      <div class="max-h-[240px] overflow-y-auto py-1">
        <div v-if="visibleNodes.length === 0" class="px-3 py-6 text-center text-xs text-gray-400">无匹配分类</div>
        <div v-for="node in visibleNodes" :key="node.id" @click="select(node)"
             class="px-3 py-1.5 text-sm cursor-pointer flex items-center gap-2 transition-colors"
             :class="[node.id === modelValue ? 'text-[var(--color-primary)] bg-[var(--color-primary-bg)]' : 'text-gray-700 hover:bg-gray-50', node.disabled ? 'opacity-40 pointer-events-none' : '']"
             :style="{ paddingLeft: (node.depth * 16 + 12) + 'px' }">
          <span class="truncate">{{ node.label }}</span>
          <!-- 搜索时补充全路径，便于区分同名分类 -->
          <span v-if="isSearching" class="ml-auto text-[11px] text-gray-300 truncate max-w-[45%]">{{ node.path }}</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import {computed, onBeforeUnmount, onMounted, ref} from 'vue'

const props = defineProps({
  modelValue: {type: [Number, String], default: null},
  //平铺分类列表（含 materialCategoryId、parentId、categoryName、sort）
  categories: {type: Array, default: () => []},
  placeholder: {type: String, default: '请选择分类'},
  error: {type: Boolean, default: false},
  //禁用的分类ID集合
  disabledIds: {type: Array, default: () => []},
  clearable: {type: Boolean, default: true}
})

const emit = defineEmits(['update:modelValue'])

const rootRef = ref(null)
const open = ref(false)
const keyword = ref('')

//是否处于搜索状态
const isSearching = computed(() => keyword.value.trim().length > 0)

//由平铺列表构建分类树（同级按 sort 升序）
const tree = computed(() => {
  const map = new Map()
  props.categories.forEach(category => {
    map.set(category.materialCategoryId, {
      id: category.materialCategoryId,
      label: category.categoryName,
      parentId: category.parentId || 0,
      sort: category.sort || 0,
      disabled: props.disabledIds.includes(category.materialCategoryId),
      children: []
    })
  })
  const roots = []
  map.forEach(node => {
    const parent = map.get(node.parentId)
    //父级存在则挂到父级下，否则作为根节点
    if (parent && parent.id !== node.id) {
      parent.children.push(node)
    } else {
      roots.push(node)
    }
  })
  //递归排序同级节点
  const sortNodes = (nodes) => {
    nodes.sort((a, b) => a.sort - b.sort || a.id - b.id)
    nodes.forEach(node => sortNodes(node.children))
  }
  sortNodes(roots)
  return roots
})

//展平为带层级与全路径的列表，供下拉渲染与搜索
const flatNodes = computed(() => {
  const list = []
  const walk = (nodes, depth, parentPath) => {
    nodes.forEach(node => {
      const path = parentPath ? parentPath + ' / ' + node.label : node.label
      list.push({...node, depth, path})
      walk(node.children, depth + 1, path)
    })
  }
  walk(tree.value, 0, '')
  return list
})

//id -> 节点 映射
const nodeMap = computed(() => {
  const map = new Map()
  flatNodes.value.forEach(node => map.set(node.id, node))
  return map
})

//当前选中的节点（显示全路径）
const selectedNode = computed(() => nodeMap.value.get(props.modelValue) || null)

//搜索过滤（搜索时取消层级缩进，改由全路径区分同名分类）
const visibleNodes = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) return flatNodes.value
  return flatNodes.value
      .filter(node => node.label.toLowerCase().includes(kw))
      .map(node => ({...node, depth: 0}))
})

//展开/收起下拉
const toggle = () => {
  open.value = !open.value
  if (open.value) keyword.value = ''
}

//选中分类
const select = (node) => {
  if (node.disabled) return
  emit('update:modelValue', node.id)
  open.value = false
}

//清空选择
const clear = () => {
  emit('update:modelValue', null)
}

//点击组件外部关闭
const onClickOutside = (e) => {
  if (rootRef.value && !rootRef.value.contains(e.target)) {
    open.value = false
  }
}

//Esc 关闭
const onKeydown = (e) => {
  if (e.key === 'Escape') open.value = false
}

onMounted(() => {
  document.addEventListener('click', onClickOutside)
  document.addEventListener('keydown', onKeydown)
})

onBeforeUnmount(() => {
  document.removeEventListener('click', onClickOutside)
  document.removeEventListener('keydown', onKeydown)
})
</script>
