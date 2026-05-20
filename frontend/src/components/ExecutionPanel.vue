<template>
  <div class="execution-panel" v-if="store.executionResult">
    <div class="panel-header">
      <span>
        执行状态:
        <strong :style="{ color: statusColor }">{{ store.executionResult.status }}</strong>
      </span>
      <button class="btn" @click="store.clearExecutionResult()">关闭</button>
    </div>
    <div class="panel-body">
      <div class="exec-summary">
        <span>{{ store.nodeExecutions.length }} 个节点已执行</span>
        <span v-if="store.executedEdgeIds.length > 0">{{ store.executedEdgeIds.length }} 条边</span>
      </div>
      <div v-for="ne in store.nodeExecutions" :key="ne.id" class="exec-node-item">
        <span class="exec-status" :class="ne.status"></span>
        <div class="exec-node-info">
          <span class="exec-node-name">{{ ne.nodeName || ne.nodeId }}</span>
          <span class="exec-node-type">{{ ne.nodeType }}</span>
        </div>
        <button class="btn-link" @click="showNodeDetail(ne)">详情</button>
      </div>
    </div>

    <!-- 节点详情弹窗 -->
    <div v-if="detailNode" class="node-detail-modal" @click.self="detailNode = null">
      <div class="node-detail-content">
        <h4>{{ detailNode.nodeName || detailNode.nodeId }} ({{ detailNode.nodeType }})</h4>
        <div class="detail-section">
          <label>输入数据</label>
          <pre>{{ formatJson(detailNode.inputData) }}</pre>
        </div>
        <div class="detail-section">
          <label>输出数据</label>
          <pre>{{ formatJson(detailNode.outputData) }}</pre>
        </div>
        <div class="detail-section" v-if="detailNode.status === 'FAILED'">
          <label>错误</label>
          <pre style="color:#f44336;">{{ detailNode.errorMessage || '未知错误' }}</pre>
        </div>
        <button class="btn" @click="detailNode = null" style="margin-top:12px;">关闭</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useWorkflowStore } from '../stores/workflow.js'

const store = useWorkflowStore()
const detailNode = ref(null)

const statusColor = computed(() => {
  const s = store.executionResult?.status
  if (s === 'COMPLETED') return '#4caf50'
  if (s === 'RUNNING') return '#ff9800'
  if (s === 'FAILED') return '#f44336'
  return '#999'
})

function formatJson(str) {
  if (!str) return '-'
  try { return JSON.stringify(JSON.parse(str), null, 2) } catch { return str }
}

function showNodeDetail(ne) {
  detailNode.value = ne
}
</script>

<style scoped>
.exec-summary {
  display: flex;
  gap: 12px;
  font-size: 12px;
  color: #888;
  padding: 8px 0;
  border-bottom: 1px solid #f0f0f0;
  margin-bottom: 8px;
}

.exec-node-item {
  display: flex;
  align-items: center;
  padding: 8px 0;
  border-bottom: 1px solid #f5f5f5;
  gap: 8px;
}

.exec-node-info {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.exec-node-name {
  font-size: 13px;
  color: #333;
}

.exec-node-type {
  font-size: 10px;
  color: #aaa;
  text-transform: uppercase;
}

.btn-link {
  background: none;
  border: none;
  color: #1976d2;
  cursor: pointer;
  font-size: 12px;
  padding: 2px 6px;
}

.btn-link:hover {
  text-decoration: underline;
}

.node-detail-modal {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(0, 0, 0, 0.4);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 3000;
}

.node-detail-content {
  width: 480px;
  max-height: 70vh;
  background: white;
  border-radius: 10px;
  padding: 20px;
  overflow-y: auto;
  box-shadow: 0 8px 32px rgba(0, 0, 0, 0.2);
}

.node-detail-content h4 {
  margin: 0 0 16px;
  font-size: 14px;
}

.detail-section {
  margin-bottom: 14px;
}

.detail-section label {
  display: block;
  font-size: 11px;
  color: #888;
  margin-bottom: 4px;
  text-transform: uppercase;
  letter-spacing: 0.5px;
}

.detail-section pre {
  margin: 0;
  padding: 10px;
  background: #f8f9fa;
  border-radius: 6px;
  font-family: 'Consolas', 'Monaco', monospace;
  font-size: 12px;
  white-space: pre-wrap;
  word-break: break-all;
  max-height: 200px;
  overflow-y: auto;
}
</style>
