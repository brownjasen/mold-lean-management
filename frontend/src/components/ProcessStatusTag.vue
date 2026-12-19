<template>
  <el-tag :type="meta.type" size="small" effect="light">{{ meta.text }}</el-tag>
</template>

<script setup>
import { computed } from 'vue'
import { getProcessStatusMeta } from '../utils/format'

const props = defineProps({
  status: {
    type: String,
    required: true
  }
})

const meta = computed(() => getProcessStatusMeta(props.status))
</script>