<template>
  <div class="search-box" ref="rootRef">
    <span class="search-icon">🔍</span>
    <input
      v-model="keyword"
      type="text"
      class="search-input"
      :placeholder="placeholder"
      @input="onInput"
      @focus="onFocus"
      @keyup.enter="submit"
      @keyup.esc="closeSuggest"
      @blur="onBlur"
    />
    <button class="search-submit" @click="submit">搜索</button>
    <ul v-if="showSuggest && suggestions.length" class="suggest-list">
      <li v-for="item in suggestions" :key="item" @mousedown.prevent="pick(item)">
        <span class="suggest-icon">🔍</span>{{ item }}
      </li>
    </ul>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { searchSuggest } from '../api/social'
import { debounce } from '../utils'

const props = defineProps({
  modelValue: { type: String, default: '' },
  placeholder: { type: String, default: '搜索文章、视频、标签...' }
})
const emit = defineEmits(['update:modelValue', 'search'])

const keyword = ref(props.modelValue)
const suggestions = ref([])
const showSuggest = ref(false)
const rootRef = ref(null)
// 提交/Esc/失焦后抑制联想重开，直到用户再次输入（v2.5.0 修下拉遮挡）
const suggestSuppressed = ref(false)
let suggestSeq = 0

const fetchSuggest = debounce(async (q) => {
  const seq = ++suggestSeq
  if (!q.trim() || suggestSuppressed.value) {
    suggestions.value = []
    showSuggest.value = false
    return
  }
  try {
    const res = await searchSuggest(q.trim())
    // 请求期间已提交/Esc 关闭或输入已变化：丢弃过期结果，不重开下拉
    if (seq !== suggestSeq || suggestSuppressed.value || keyword.value.trim() !== q.trim()) return
    if (res.success && Array.isArray(res.data)) {
      suggestions.value = res.data
      showSuggest.value = suggestions.value.length > 0
    }
  } catch {
    if (seq !== suggestSeq) return
    suggestions.value = []
    showSuggest.value = false
  }
}, 300)

const closeSuggest = () => {
  suggestSuppressed.value = true
  suggestSeq++
  showSuggest.value = false
}

const onBlur = () => {
  // 延迟关闭，给联想项 mousedown 留出触发时间
  window.setTimeout(() => {
    showSuggest.value = false
  }, 120)
}

const onInput = () => {
  suggestSuppressed.value = false
  emit('update:modelValue', keyword.value)
  fetchSuggest(keyword.value)
}

const onFocus = () => {
  if (suggestSuppressed.value) return
  if (suggestions.value.length) showSuggest.value = true
  else if (keyword.value.trim()) fetchSuggest(keyword.value)
}

const submit = () => {
  closeSuggest()
  emit('update:modelValue', keyword.value)
  emit('search', keyword.value.trim())
}

const pick = (item) => {
  keyword.value = item
  submit()
}

const onDocClick = (e) => {
  if (rootRef.value && !rootRef.value.contains(e.target)) showSuggest.value = false
}

onMounted(() => document.addEventListener('click', onDocClick))
onUnmounted(() => document.removeEventListener('click', onDocClick))

// 父组件外部修改关键词时同步（例如点击热门搜索）
import { watch } from 'vue'
watch(() => props.modelValue, (v) => {
  if (v !== keyword.value) keyword.value = v
})
</script>

<style scoped>
.search-box {
  position: relative;
  display: flex;
  align-items: center;
  gap: 6px;
  min-height: 56px;
  background: var(--md-surface-container-lowest);
  border: 1px solid var(--md-outline-variant);
  border-radius: var(--md-radius-full);
  padding: 4px 4px 4px 20px;
  box-shadow: var(--md-shadow-1);
  transition: border-color var(--md-motion-fast), box-shadow var(--md-motion-fast);
}
.search-box:hover { border-color: var(--md-outline); }
.search-box:focus-within {
  border-color: var(--md-primary);
  box-shadow: var(--md-focus-ring), var(--md-shadow-2);
}
.search-icon {
  flex: none;
  font-size: 15px;
}
.search-input {
  flex: 1;
  min-width: 0;
  border: none;
  outline: none;
  background: transparent;
  font-size: 15px;
  color: var(--md-on-surface);
  min-height: var(--md-touch);
  padding: 8px 4px;
  font-family: inherit;
}
.search-input::placeholder {
  color: var(--md-on-surface-variant);
}
.search-submit {
  flex: none;
  border: none;
  background: var(--md-primary);
  color: var(--md-on-primary);
  font-size: 14px;
  font-weight: 600;
  min-height: var(--md-touch);
  padding: 10px 26px;
  border-radius: var(--md-radius-full);
  cursor: pointer;
  transition: box-shadow var(--md-motion-fast), transform var(--md-motion-fast);
}
.search-submit:hover { box-shadow: var(--md-shadow-glow); }
.search-submit:active { transform: scale(0.96); }
.suggest-list {
  position: absolute;
  top: calc(100% + 8px);
  left: 0;
  right: 0;
  list-style: none;
  background: var(--md-surface-container-lowest);
  border: 1px solid var(--md-outline-variant);
  border-radius: var(--md-radius-xl);
  box-shadow: var(--md-shadow-3);
  animation: card-in var(--md-motion) var(--md-ease-out) both;
  overflow: hidden;
  z-index: 60;
  padding: 6px;
}
.suggest-list li {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: var(--md-touch);
  padding: 10px 14px;
  border-radius: var(--md-radius-md);
  cursor: pointer;
  font-size: 14px;
  color: var(--md-on-surface);
}
.suggest-list li:hover {
  background: var(--md-state-hover-neutral);
}
.suggest-list li:active { background: var(--md-state-press); }
.suggest-icon {
  font-size: 12px;
  opacity: 0.6;
}
</style>
