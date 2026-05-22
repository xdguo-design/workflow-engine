<template>
  <div class="subflow-node-box" title="双击查看内部流程">
    <Handle type="target" :position="Position.Top" />
    <div class="subflow-node-header">
      <span class="subflow-icon">📦</span>
      <span class="subflow-label">{{ data.label }}</span>
    </div>
    <div class="subflow-node-source" v-if="data.refWorkflowId">
      🔗 引用流程 #{{ data.refWorkflowId }}
    </div>
    <div class="subflow-node-source" v-else-if="data.subflowSource === 'workflow'">
      🔗 引用流程 #{{ data.subflowSourceId }}
    </div>
    <div class="subflow-node-count" v-if="data.subflowNodes">
      {{ data.subflowNodes.length }} 节点 {{ data.subflowEdges?.length || 0 }} 连线
    </div>
    <div class="subflow-node-count" v-else-if="data.refWorkflowId">
      已发布流程引用
    </div>
    <div class="subflow-node-hint">双击查看</div>
    <div class="subflow-node-type">子流程</div>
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
.subflow-node-box {
  padding: 10px 14px;
  min-width: 150px;
  text-align: center;
  cursor: pointer;
}

.subflow-node-box:hover {
  box-shadow: 0 0 0 2px rgba(156, 39, 176, 0.3);
}

.subflow-node-header {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin-bottom: 4px;
}

.subflow-icon {
  font-size: 18px;
}

.subflow-label {
  font-size: 13px;
  font-weight: 600;
  color: #6a1b9a;
}

.subflow-node-source {
  font-size: 10px;
  color: #9575cd;
  margin-bottom: 2px;
}

.subflow-node-count {
  font-size: 11px;
  color: #9575cd;
  margin-bottom: 2px;
}

.subflow-node-hint {
  font-size: 9px;
  color: #ce93d8;
  margin-bottom: 2px;
}

.subflow-node-type {
  font-size: 10px;
  color: #ce93d8;
  text-transform: uppercase;
  letter-spacing: 0.5px;
}
</style>
