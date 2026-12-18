<template>
  <div class="relative" ref="selectRef">
    <div @click="toggle" class="rounded-lg border border-gray-300 text-sm flex items-center justify-between cursor-pointer bg-white hover:border-gray-400 transition-colors" :class="[dense ? 'h-8 px-2 rounded' : 'h-9 px-3', { 'border-red-400': error }]">
      <span :class="selectedLabel != null ? 'text-gray-700' : 'text-gray-400'">{{ selectedLabel != null ? selectedLabel + suffix : placeholder }}</span>
      <svg class="w-3.5 h-3.5 text-gray-400 transition-transform duration-200" :class="{ 'rotate-180': open }" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="6 9 12 15 18 9"/></svg>
    </div>
    <div v-if="open" class="absolute left-0 w-full bg-white border border-gray-200 rounded-lg shadow-lg z-50 max-h-[240px] overflow-y-auto py-1" :class="dropUp ? 'bottom-full mb-1' : 'top-full mt-1'">
      <!-- 搜索框（searchable 开启时显示） -->
      <div v-if="searchable" class="sticky top-0 bg-white px-2 py-1.5">
        <input ref="searchInput" v-model="keyword" type="text" class="w-full h-8 px-2.5 text-sm rounded border border-gray-200 outline-none focus:border-[var(--color-primary)]" :placeholder="searchPlaceholder" @click.stop @keydown.stop @keydown.enter.prevent/>
      </div>
      <div v-for="opt in filteredOptions" :key="opt[valueKey]" @click="select(opt)" class="px-3 py-1.5 text-sm hover:bg-gray-50 cursor-pointer" :class="opt[valueKey] === modelValue ? 'text-[var(--color-primary)] bg-[var(--color-primary-bg)]' : 'text-gray-700'">
        {{ opt[labelKey] }}{{ suffix }}
      </div>
      <div v-if="filteredOptions.length === 0" class="px-3 py-2 text-xs text-gray-400">无匹配选项</div>
    </div>
  </div>
</template>

<script setup>
import {computed, nextTick, onMounted, onBeforeUnmount, ref} from 'vue'

const props = defineProps({
  modelValue: { type: [String, Number], default: null },
  options: { type: Array, required: true },
  labelKey: { type: String, default: 'label' },
  valueKey: { type: String, default: 'value' },
  placeholder: { type: String, default: '请选择' },
  suffix: { type: String, default: '' },
  dense: { type: Boolean, default: false },
  //向上展开（用于页面底部的分页条，避免下拉面板被容器裁切）
  dropUp: { type: Boolean, default: false },
  error: { type: Boolean, default: false },
  //是否开启选项搜索（选项较多时使用，默认为滚动选择）
  searchable: { type: Boolean, default: false },
  searchPlaceholder: { type: String, default: '输入关键字搜索' }
})

const emit = defineEmits(['update:modelValue'])

const open = ref(false)
const selectRef = ref(null)
//搜索关键字与搜索框引用
const keyword = ref('')
const searchInput = ref(null)

const selectedLabel = computed(() => {
  const hit = props.options.find(o => o[props.valueKey] === props.modelValue)
  return hit ? hit[props.labelKey] : null
})

//按选项显示文本模糊过滤（不区分大小写），未输入时展示全部
const filteredOptions = computed(() => {
  if (!props.searchable || !keyword.value.trim()) return props.options
  const kw = keyword.value.trim().toLowerCase()
  return props.options.filter(o => String(o[props.labelKey] ?? '').toLowerCase().includes(kw))
})

//打开/收起面板；打开时清空关键字并聚焦搜索框
const toggle = () => {
  open.value = !open.value
  if (open.value && props.searchable) {
    keyword.value = ''
    nextTick(() => searchInput.value?.focus())
  }
}

const select = (opt) => {
  emit('update:modelValue', opt[props.valueKey])
  open.value = false
  keyword.value = ''
}

const onClickOutside = (e) => {
  if (selectRef.value && !selectRef.value.contains(e.target)) {
    open.value = false
    keyword.value = ''
  }
}

onMounted(() => document.addEventListener('click', onClickOutside))
onBeforeUnmount(() => document.removeEventListener('click', onClickOutside))
</script>
