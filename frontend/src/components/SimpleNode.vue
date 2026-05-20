<template>
  <div class="simple-node">{{ data.label }}</div>
</template>

<script setup>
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
