<template>
  <div class="canvas-container" @dragover.prevent @drop="onDrop">
    <VueFlow
      v-model:nodes="store.nodes"
      v-model:edges="store.edges"
      :default-edge-options="defaultEdgeOptions"
      :node-types="nodeTypes"
      :connection-mode="'loose'"
      fit-view-on-init
      @node-click="onNodeClick"
      @node-double-click="onNodeDoubleClick"
      @edge-click="onEdgeClick"
      @pane-click="onPaneClick"
      @connect="onConnect"
      @key-down="onKeyDown"
    >
      <Background />
      <Controls />
      <MiniMap />

      <!-- 自定义边标签：显示条件摘要 -->
      <template #edge-label="{ edge }">
        <div
          v-if="getEdgeConditionSummary(edge)"
          class="edge-condition-badge"
          :class="{ executed: store.wasEdgeExecuted(edge.id) }"
          @click.stop="onEdgeClick({ edge })"
        >
          ⚙ {{ getEdgeConditionSummary(edge) }}
        </div>
      </template>
    </VueFlow>

    <!-- 子流程查看器 -->
    <SubflowViewer
      :visible="subflowViewerVisible"
      :node="subflowViewerNode"
      @close="subflowViewerVisible = false"
    />
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { VueFlow, useVueFlow, MarkerType } from '@vue-flow/core'
import { Background } from '@vue-flow/background'
import { Controls } from '@vue-flow/controls'
import { MiniMap } from '@vue-flow/minimap'
import '@vue-flow/core/dist/style.css'
import '@vue-flow/core/dist/theme-default.css'
import '@vue-flow/controls/dist/style.css'
import '@vue-flow/minimap/dist/style.css'
import { useWorkflowStore } from '../stores/workflow.js'
import SubflowNode from './SubflowNode.vue'
import SubflowViewer from './SubflowViewer.vue'

const store = useWorkflowStore()
const { screenToFlowPosition, updateNode, updateEdge } = useVueFlow()

const nodeTypes = { subflow: SubflowNode }

// 子流程查看器
const subflowViewerVisible = ref(false)
const subflowViewerNode = ref(null)

// 是否有执行结果（用于高亮）
const hasExecutionResult = computed(() => store.executedNodeIds.length > 0)

// 默认边选项
const defaultEdgeOptions = computed(() => ({
  type: 'smoothstep',
  animated: false,
  markerEnd: MarkerType.ArrowClosed,
  style: { stroke: '#aaa', strokeWidth: 2 }
}))

// 节点颜色映射
function getNodeColor(type) {
  switch (type) {
    case 'start': return { bg: '#e3f2fd', border: '#1976d2', text: '#0d47a1' }
    case 'end': return { bg: '#f5f5f5', border: '#9e9e9e', text: '#616161' }
    case 'task': return { bg: '#e8f5e9', border: '#4caf50', text: '#1b5e20' }
    case 'condition': return { bg: '#fff3e0', border: '#ff9800', text: '#e65100' }
    case 'subflow': return { bg: '#f3e5f5', border: '#9c27b0', text: '#6a1b9a' }
    default: return { bg: '#fff', border: '#ddd', text: '#333' }
  }
}

// 边颜色（根据规则类型和执行状态）
function getEdgeStyle(edge) {
  const executed = store.wasEdgeExecuted(edge.id)
  const ruleType = edge.data?.ruleType || 'EXPRESSION'

  // 执行后高亮
  if (executed) {
    return {
      stroke: '#4caf50',
      strokeWidth: 3,
      animated: true,
      labelStyle: { fill: '#4caf50', fontWeight: 600 }
    }
  }

  // 未执行：根据规则类型着色
  const color = {
    EXPRESSION: '#888',
    HTTP: '#2196f3',
    METHOD: '#9c27b0'
  }[ruleType] || '#888'

  return {
    stroke: color,
    strokeWidth: 2,
    animated: false,
    labelStyle: { fill: color }
  }
}

function onNodeClick(event) {
  store.selectedNode = event.node.id
  store.selectedEdge = null
}

function onNodeDoubleClick(event) {
  if (event.node.type === 'subflow') {
    subflowViewerNode.value = event.node
    subflowViewerVisible.value = true
  }
}

function onEdgeClick(event) {
  store.selectedEdge = event.edge.id
  store.selectedNode = null
}

function onPaneClick() {
  store.selectedNode = null
  store.selectedEdge = null
}

function onConnect(params) {
  store.addEdge(params)
}

function onDrop(event) {
  const type = event.dataTransfer.getData('application/vueflow')
  if (!type) return

  const position = screenToFlowPosition({ x: event.clientX, y: event.clientY })

  if (type.startsWith('__subflow__')) {
    const payload = type.replace('__subflow__', '')
    const [sourceType, sourceId] = payload.split(':')
    store.addSubflowNode(sourceType, sourceId, position)
  } else {
    store.addNode(type, position)
  }
}

const operatorLabels = {
  EQ: '=', NE: '≠', GT: '>', GE: '≥', LT: '<', LE: '≤',
  CONTAINS: '包含', NOT_CONTAINS: '不包含', IS_EMPTY: '为空', IS_NOT_EMPTY: '不为空'
}

function getEdgeConditionSummary(edge) {
  if (edge.data?.ruleConfig) {
    const cfg = edge.data.ruleConfig.trim()
    if (cfg) return cfg
  }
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
  return ''
}

function onKeyDown(event) {
  if (event.event.key === 'Delete' || event.event.key === 'Backspace') {
    if (store.selectedNode) {
      store.removeNode(store.selectedNode)
    } else if (store.selectedEdge) {
      store.removeEdge(store.selectedEdge)
    }
  }
}
</script>
