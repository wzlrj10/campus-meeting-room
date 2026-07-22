<template>
  <div v-if="loading" class="async-state async-state--loading" aria-live="polite" aria-busy="true">
    <el-skeleton animated :rows="loadingRows" />
  </div>
  <el-result
    v-else-if="error"
    class="async-state async-state--error"
    icon="error"
    title="加载失败"
    :sub-title="errorMessage"
  >
    <template #extra>
      <el-button type="primary" @click="$emit('retry')">重新加载</el-button>
    </template>
  </el-result>
  <el-empty
    v-else-if="empty"
    class="async-state async-state--empty"
    :description="emptyDescription"
  />
  <slot v-else />
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  loading: Boolean,
  error: {
    type: [Error, String, Object],
    default: null
  },
  empty: Boolean,
  emptyDescription: {
    type: String,
    default: '暂无数据'
  },
  loadingRows: {
    type: Number,
    default: 5
  }
})

defineEmits(['retry'])

const errorMessage = computed(() => {
  if (typeof props.error === 'string') return props.error
  return props.error?.message || '请求未能完成，请稍后重试'
})
</script>
