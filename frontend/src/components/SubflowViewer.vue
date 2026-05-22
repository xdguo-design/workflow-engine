<template>
  <div v-if="visible" class="subflow-overlay" @click.self="close">
    <div class="subflow-dialog">
      <div class="dialog-header">
        <h3>📦 {{ nodeData?.label || '子流程' }}</h3>
        <div class="dialog-actions">
          <button class="btn" @click="close">关闭</button>
        </div>
      </div>
      <div class="dialog-body">
        <div class="subflow-canvas" ref="canvasRef">
          <VueFlow
            id="subflow-viewer"
            v-if="displayNodes.length > 0"
            :nodes="displayNodes"
            :edges="displayEdges"
            :node-types="nodeTypes"
            fit-view-on-init
            :nodes-draggable="false"
            :nodes-connectable="false"
            :elements-selectable="false"
          >
            <Background />
            <Controls />
            <MiniMap />
            <template #edge-label="{ edge }">
              <div v-if="getEdgeConditionSummary(edge)" class="edge-condition-badge">
                ⚙ {{ getEdgeConditionSummary(edge) }}
              </div>
            </template>
          </VueFlow>
          <div v-else class="empty-subflow">
            <p>此子流程暂无节点</p>
          </div>
        </div>
        <div class="subflow-info-panel">
          <h4>节点列表</h4>
          <div class="info-nodes-list">
            <div v-for="n in displayNodes" :key="n.id" class="info-node-item">
              <span class="info-node-icon" :class="n.type">{{ typeIcon(n.type) }}</span>
              <span class="info-node-label">{{ n.data?.label || n.id }}</span>
              <span class="info-node-type">{{ n.type }}</span>
            </div>
          </div>
          <h4>连线列表</h4>
          <div class="info-edges-list">
            <div v-for="e in displayEdges" :key="e.id" class="info-edge-item">
              <span class="info-edge-source">{{ e.source }}</span>
              <span class="info-edge-arrow">→</span>
              <span class="info-edge-target">{{ e.target }}</span>
              <span v-if="e.label" class="info-edge-label">{{ e.label }}</span>
              <span v-if="e.data?.ruleType" class="info-edge-rule">{{ e.data.ruleType }}</span>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted } from 'vue'
import { VueFlow, MarkerType } from '@vue-flow/core'
import { Background } from '@vue-flow/background'
import { Controls } from '@vue-flow/controls'
import { MiniMap } from '@vue-flow/minimap'
import '@vue-flow/core/dist/style.css'
import '@vue-flow/core/dist/theme-default.css'
import '@vue-flow/controls/dist/style.css'
import '@vue-flow/minimap/dist/style.css'
import SubflowNode from './SubflowNode.vue'
import api from '../api/index.js'

const props = defineProps({
  visible: Boolean,
  node: Object
})

const emit = defineEmits(['close'])

const nodeTypes = { subflow: SubflowNode }

const innerNodes = computed(() => {
  if (props.node?.data?.subflowNodes) {
    return props.node.data.subflowNodes.map(n => ({
      ...n,
      position: n.position || { x: 100, y: 100 }
    }))
  }
  return []
})

const innerEdges = computed(() => {
  if (props.node?.data?.subflowEdges) return props.node.data.subflowEdges
  return []
})

const nodeData = computed(() => props.node?.data)

// Reference mode: load from API
const loadedNodes = ref([])
const loadedEdges = ref([])

watch(() => props.visible, async (visible) => {
  if (visible && props.node?.data?.refWorkflowId && !props.node?.data?.subflowNodes) {
    try {
      const res = await api.getWorkflow(props.node.data.refWorkflowId)
      if (res.data.graphJson) {
        const graph = JSON.parse(res.data.graphJson)
        loadedNodes.value = (graph.nodes || []).map(n => ({
          ...n,
          position: n.position || { x: 100, y: 100 }
        }))
        loadedEdges.value = graph.edges || []
      }
    } catch (e) {
      console.error('Failed to load subflow workflow:', e)
    }
  }
}, { immediate: true })

const displayNodes = computed(() => innerNodes.value.length > 0 ? innerNodes.value : loadedNodes.value)
const displayEdges = computed(() => innerEdges.value.length > 0 ? innerEdges.value : loadedEdges.value)

function typeIcon(type) {
  const icons = { start: '●', end: '◉', task: '■', condition: '◆', subflow: '📦' }
  return icons[type] || '□'
}

const operatorLabels = {
  EQ: '=', NE: '≠', GT: '>', GE: '≥', LT: '<', LE: '≤',
  CONTAINS: '包含', NOT_CONTAINS: '不包含', IS_EMPTY: '为空', IS_NOT_EMPTY: '不为空'
}

function getEdgeConditionSummary(edge) {
  const cg = edge.data?.conditionGroup
  if (cg?.conditions?.length > 0) {
    const parts = cg.conditions
      .filter(c => c.field)
      .map(c => {
        if (c.operator === 'IS_EMPTY') return `${c.field} 为空`
        if (c.operator === 'IS_NOT_EMPTY') return `${c.field} 不为空`
        return `${c.field} ${operatorLabels[c.operator] || c.operator} ${c.value}`
      })
    if (parts.length > 0) return parts.join(cg.logic === 'OR' ? ' 或 ' : ' 且 ')
  }
  if (edge.data?.ruleConfig) {
    return edge.data.ruleConfig
  }
  return ''
}

function close() {
  emit('close')
}
</script>

<style scoped>
.subflow-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(0, 0, 0, 0.5);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 2000;
}

.subflow-dialog {
  width: 80vw;
  height: 80vh;
  background: white;
  border-radius: 12px;
  display: flex;
  flex-direction: column;
  box-shadow: 0 16px 64px rgba(0, 0, 0, 0.3);
}

.dialog-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 16px 20px;
  border-bottom: 1px solid #eee;
}

.dialog-header h3 {
  margin: 0;
  font-size: 16px;
}

.dialog-body {
  flex: 1;
  display: flex;
  overflow: hidden;
}

.subflow-canvas {
  flex: 1;
  position: relative;
}

.empty-subflow {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 100%;
  color: #999;
}

.subflow-info-panel {
  width: 280px;
  border-left: 1px solid #eee;
  padding: 16px;
  overflow-y: auto;
}

.subflow-info-panel h4 {
  font-size: 12px;
  color: #999;
  text-transform: uppercase;
  letter-spacing: 0.5px;
  margin: 0 0 8px;
}

.subflow-info-panel h4:not(:first-child) {
  margin-top: 16px;
}

.info-nodes-list,
.info-edges-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.info-node-item,
.info-edge-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 4px 8px;
  border-radius: 4px;
  font-size: 12px;
  background: #f8f9fa;
}

.info-node-icon {
  width: 18px;
  height: 18px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  font-size: 9px;
  flex-shrink: 0;
}

.info-node-icon.start { background: #e3f2fd; color: #1976d2; }
.info-node-icon.end { background: #f5f5f5; color: #999; }
.info-node-icon.task { background: #e8f5e9; color: #4caf50; }
.info-node-icon.condition { background: #fff3e0; color: #ff9800; }
.info-node-icon.subflow { background: #f3e5f5; color: #9c27b0; }

.info-node-label {
  flex: 1;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  color: #333;
}

.info-node-type {
  font-size: 10px;
  color: #aaa;
  text-transform: uppercase;
}

.info-edge-source,
.info-edge-target {
  color: #1976d2;
  font-weight: 500;
}

.info-edge-arrow {
  color: #ccc;
}

.info-edge-label {
  color: #ff9800;
  font-size: 11px;
}

.info-edge-rule {
  margin-left: auto;
  font-size: 10px;
  color: #999;
  background: #eee;
  padding: 1px 4px;
  border-radius: 3px;
}
</style>
