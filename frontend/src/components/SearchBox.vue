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
      @keyup.esc="showSuggest = false"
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

const fetchSuggest = debounce(async (q) => {
  if (!q.trim()) {
    suggestions.value = []
    showSuggest.value = false
    return
  }
  try {
    const res = await searchSuggest(q.trim())
    if (res.success && Array.isArray(res.data)) {
      suggestions.value = res.data
      showSuggest.value = suggestions.value.length > 0
    }
  } catch {
    suggestions.value = []
    showSuggest.value = false
  }
}, 300)

const onInput = () => {
  emit('update:modelValue', keyword.value)
  fetchSuggest(keyword.value)
}

const onFocus = () => {
  if (suggestions.value.length) showSuggest.value = true
  else if (keyword.value.trim()) fetchSuggest(keyword.value)
}

const submit = () => {
  showSuggest.value = false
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
  background: var(--md-surface-container-lowest);
  border: 1px solid var(--md-outline-variant);
  border-radius: 999px;
  padding: 5px 5px 5px 18px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.06);
  transition: border-color 0.2s, box-shadow 0.2s;
}
.search-box:focus-within {
  border-color: var(--md-primary);
  box-shadow: 0 4px 20px rgba(103, 80, 164, 0.18);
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
  padding: 10px 24px;
  border-radius: 999px;
  cursor: pointer;
  transition: opacity 0.2s;
}
.search-submit:hover {
  opacity: 0.88;
}
.suggest-list {
  position: absolute;
  top: calc(100% + 8px);
  left: 0;
  right: 0;
  list-style: none;
  background: var(--md-surface-container-lowest);
  border: 1px solid var(--md-outline-variant);
  border-radius: var(--md-radius-lg);
  box-shadow: 0 12px 32px rgba(0, 0, 0, 0.16);
  overflow: hidden;
  z-index: 60;
  padding: 6px;
}
.suggest-list li {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 14px;
  border-radius: var(--md-radius-md);
  cursor: pointer;
  font-size: 14px;
  color: var(--md-on-surface);
}
.suggest-list li:hover {
  background: var(--md-surface-container);
}
.suggest-icon {
  font-size: 12px;
  opacity: 0.6;
}
</style>
