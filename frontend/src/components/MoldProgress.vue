<template>
  <div class="mold-progress">
    <el-progress
      :percentage="safePercentage"
      :stroke-width="8"
      :color="barColor"
      :format="format" />
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  percentage: {
    type: Number,
    default: 0
  }
})

const safePercentage = computed(() => {
  const n = Number(props.percentage) || 0
  return Math.min(100, Math.max(0, n))
})

const barColor = computed(() => {
  if (safePercentage.value >= 100) return '#16a34a'
  if (safePercentage.value >= 50) return '#2563eb'
  if (safePercentage.value > 0) return '#d97706'
  return '#94a3b8'
})

const format = (p) => (p === 100 ? '100%' : `${p}%`)
</script>

<style scoped>
.mold-progress {
  width: 100%;
}
</style>