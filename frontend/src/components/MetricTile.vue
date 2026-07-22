<template>
  <section class="metric-tile">
    <div class="metric-icon metric-tile-icon">
      <el-icon><component :is="icon" /></el-icon>
    </div>
    <div class="metric-tile-copy">
      <p>{{ label }}</p>
      <strong>{{ value }}</strong>
      <span v-if="hint">{{ hint }}</span>
    </div>
  </section>
</template>

<script setup>
defineProps({
  label: {
    type: String,
    required: true
  },
  value: {
    type: [String, Number],
    required: true
  },
  hint: {
    type: String,
    default: ''
  },
  icon: {
    type: Object,
    required: true
  }
})
</script>
