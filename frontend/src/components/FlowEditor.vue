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
          :class="{ executed: highlightedEdgeIds.includes(edge.id) }"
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
import { ref, computed, watch } from 'vue'
import { VueFlow, useVueFlow, MarkerType } from '@vue-flow/core'
import { Background } from '@vue-flow/background'
import { Controls } from '@vue-flow/controls'
import { MiniMap } from '@vue-flow/minimap'
import '@vue-flow/core/dist/style.css'
import '@vue-flow/core/dist/theme-default.css'
import '@vue-flow/controls/dist/style.css'
import '@vue-flow/minimap/dist/style.css'
import { useWorkflowStore } from '../stores/workflow.js'
import SimpleNode from './SimpleNode.vue'
import SubflowNode from './SubflowNode.vue'
import SubflowViewer from './SubflowViewer.vue'

const store = useWorkflowStore()
const { screenToFlowPosition, updateNode, updateEdge } = useVueFlow()

const nodeTypes = {
  start: SimpleNode,
  end: SimpleNode,
  task: SimpleNode,
  condition: SimpleNode,
  subflow: SubflowNode
}

// 子流程查看器
const subflowViewerVisible = ref(false)
const subflowViewerNode = ref(null)

// 是否有执行结果（用于高亮）
const hasExecutionResult = computed(() => store.executedNodeIds.length > 0)

// 步进回放高亮
const highlightedNodeIds = computed(() => {
  if (store.playbackStep < 0) return store.executedNodeIds
  const steps = store.executionSteps
  if (steps.length === 0) return []
  return steps.slice(0, store.playbackStep + 1).map(s => s.nodeId)
})

const highlightedEdgeIds = computed(() => {
  if (store.playbackStep < 0) return store.executedEdgeIds
  const steps = store.executionSteps
  if (steps.length === 0) return []
  return steps.slice(1, store.playbackStep + 1).map(s => s.edgeId).filter(Boolean)
})

watch(() => store.playbackStep, () => {
  const steps = store.executionSteps
  store.nodes.forEach(node => {
    const isHighlighted = highlightedNodeIds.value.includes(node.id)
    const isCurrent = store.playbackStep >= 0 && steps[store.playbackStep]?.nodeId === node.id
    updateNode(node.id, {
      classList: isHighlighted ? (isCurrent ? ['executed', 'current-step'] : ['executed']) : (store.executedNodeIds.length > 0 ? ['not-executed'] : [])
    })
  })
})

// 默认边选项
const defaultEdgeOptions = {
  type: 'smoothstep',
  animated: false,
  markerEnd: MarkerType.ArrowClosed
}

// 节点颜色映射
function getNodeColor(type) {
  switch (type) {
    case 'start': return { bg: '#e8f5e9', border: '#43a047', text: '#1b5e20' }
    case 'end': return { bg: '#ffebee', border: '#e53935', text: '#b71c1c' }
    case 'task': return { bg: '#e3f2fd', border: '#1e88e5', text: '#0d47a1' }
    case 'condition': return { bg: '#fff3e0', border: '#fb8c00', text: '#e65100' }
    case 'subflow': return { bg: '#f3e5f5', border: '#9c27b0', text: '#6a1b9a' }
    default: return { bg: '#fff', border: '#ddd', text: '#333' }
  }
}

// 边颜色（根据规则类型和执行状态）
function getEdgeStyle(edge) {
  const executed = highlightedEdgeIds.value.includes(edge.id)
  if (executed) {
    return {
      stroke: '#00bcd4',
      strokeWidth: 3,
      animated: true,
      labelStyle: { fill: '#00bcd4', fontWeight: 600 },
      class: 'executed'
    }
  }

  const colorClass = getEdgeColorClass(edge)
  const colorMap = {
    'edge-yes': '#43a047',
    'edge-no': '#e53935',
    'edge-normal': '#9e9e9e'
  }
  const color = colorMap[colorClass] || '#9e9e9e'

  return {
    stroke: color,
    strokeWidth: 2,
    animated: false,
    labelStyle: { fill: color },
    class: colorClass
  }
}

function getEdgeColorClass(edge) {
  const label = (edge.label || '').toLowerCase()
  const noKeywords = ['否', '拒绝', '失败', 'reject', 'no', 'false', '不']
  const yesKeywords = ['是', '通过', '成功', 'yes', 'ok', 'true', '合格', '优秀']
  if (noKeywords.some(k => label.includes(k))) return 'edge-no'
  if (yesKeywords.some(k => label.includes(k))) return 'edge-yes'

  const sourceNode = store.nodes.find(n => n.id === edge.source)
  if (sourceNode?.type === 'condition') {
    const isDefault = edge.data?.isDefault === true
    return isDefault ? 'edge-no' : 'edge-yes'
  }

  return 'edge-normal'
}

// 实时更新边的样式和 class
watch(
  () => [store.edges, store.executedNodeIds, store.executedEdgeIds, store.playbackStep, store.executionSteps],
  () => {
    store.edges.forEach(edge => {
      const executed = highlightedEdgeIds.value.includes(edge.id)
      let style, cls

      if (executed) {
        style = { stroke: '#00bcd4', strokeWidth: 3 }
        cls = 'executed'
      } else {
        const colorClass = getEdgeColorClass(edge)
        const colorMap = {
          'edge-yes': '#43a047',
          'edge-no': '#e53935',
          'edge-normal': '#9e9e9e'
        }
        style = { stroke: colorMap[colorClass] || '#9e9e9e', strokeWidth: 2 }
        cls = colorClass
      }

      updateEdge(edge.id, { style, class: cls })
    })
  },
  { deep: true, immediate: true }
)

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
