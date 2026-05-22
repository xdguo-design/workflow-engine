<template>
  <div class="simple-node">
    <Handle type="target" :position="Position.Top" />
    {{ data.label }}
    <Handle type="source" :position="Position.Bottom" />
  </div>
</template>

<script setup>
import { Handle, Position } from '@vue-flow/core'

defineProps({
  data: { type: Object, required: true }
})
</script>

<style scoped>
.simple-node {
  padding: 8px 16px;
  font-size: 13px;
  font-weight: 500;
}
</style>
