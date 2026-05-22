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

    <!-- 开始节点参数格式编辑器 -->
    <div v-if="schemaModalVisible" class="schema-modal-overlay" @click.self="schemaModalVisible = false">
      <div class="schema-modal">
        <div class="schema-modal-header">
          <h3>参数格式定义</h3>
          <button class="btn" @click="schemaModalVisible = false">关闭</button>
        </div>
        <div class="schema-modal-body">
          <div class="schema-mode-toggle">
            <button :class="['btn', 'btn-sm', schemaMode === 'visual' ? 'primary' : '']" @click="schemaMode = 'visual'">可视化</button>
            <button :class="['btn', 'btn-sm', schemaMode === 'json' ? 'primary' : '']" @click="schemaMode = 'json'">JSON</button>
          </div>

          <!-- 可视化模式 -->
          <div v-if="schemaMode === 'visual'" class="schema-visual" style="margin-top:12px;">
            <div v-for="(prop, idx) in schemaFields" :key="idx" class="schema-field-row">
              <input
                :value="prop.name"
                placeholder="字段名"
                @input="updateSchemaField(idx, 'name', $event.target.value)"
              />
              <select :value="prop.type" @change="updateSchemaField(idx, 'type', $event.target.value)">
                <option value="string">string</option>
                <option value="integer">integer</option>
                <option value="number">number</option>
                <option value="boolean">boolean</option>
              </select>
              <input
                :value="prop.description"
                placeholder="描述"
                @input="updateSchemaField(idx, 'description', $event.target.value)"
              />
              <label class="required-check">
                <input type="checkbox" :checked="prop.required" @change="updateSchemaField(idx, 'required', $event.target.checked)" />
                必填
              </label>
              <button class="remove-condition" @click="removeSchemaField(idx)">×</button>
            </div>
            <button class="add-condition-btn" @click="addSchemaField" style="margin-top:8px;">+ 添加字段</button>
          </div>

          <!-- JSON 模式 -->
          <div v-if="schemaMode === 'json'" style="margin-top:12px;">
            <textarea
              :value="schemaJsonText"
              @input="onSchemaJsonInput($event.target.value)"
              rows="10"
              style="width:100%;font-family:'Consolas',monospace;font-size:12px;padding:10px;border:1px solid #ddd;border-radius:6px;resize:vertical;"
            ></textarea>
          </div>
        </div>
      </div>
    </div>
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
const { screenToFlowCoordinate, updateNode, updateEdge } = useVueFlow()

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
const schemaModalVisible = ref(false)
const schemaEditingNodeId = ref(null)
const schemaMode = ref('visual')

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

watch(
  () => [store.executedNodeIds, store.playbackStep, store.executionSteps],
  () => {
    const steps = store.executionSteps
    store.nodes.forEach(node => {
      const isHighlighted = highlightedNodeIds.value.includes(node.id)
      const isCurrent = store.playbackStep >= 0 && steps[store.playbackStep]?.nodeId === node.id
      updateNode(node.id, {
        classList: isHighlighted ? (isCurrent ? ['executed', 'current-step'] : ['executed']) : (store.executedNodeIds.length > 0 ? ['not-executed'] : [])
      })
    })
  },
  { deep: true }
)

// 默认边选项
const defaultEdgeOptions = {
  type: 'smoothstep',
  animated: true,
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
  } else if (event.node.type === 'start') {
    schemaEditingNodeId.value = event.node.id
    schemaModalVisible.value = true
    schemaMode.value = 'visual'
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

  const position = screenToFlowCoordinate({ x: event.clientX, y: event.clientY })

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

// ========== 开始节点参数格式编辑 ==========

const schemaEditingNode = computed(() => {
  if (!schemaEditingNodeId.value) return null
  return store.nodes.find(n => n.id === schemaEditingNodeId.value)
})

const schemaFields = computed(() => {
  const schema = parseSchema(schemaEditingNode.value)
  if (!schema?.properties) return []
  const required = schema.required || []
  return Object.entries(schema.properties).map(([name, def]) => ({
    name,
    type: def.type || 'string',
    description: def.description || '',
    required: required.includes(name)
  }))
})

const schemaJsonText = computed(() => {
  return schemaEditingNode.value?.data?.inputSchema || '{\n  "type": "object",\n  "properties": {}\n}'
})

function parseSchema(node) {
  const raw = node?.data?.inputSchema
  if (!raw) return null
  try { return JSON.parse(raw) } catch { return null }
}

function addSchemaField() {
  const schema = parseSchema(schemaEditingNode.value) || { type: 'object', properties: {}, required: [] }
  if (!schema.properties) schema.properties = {}
  const newName = `field_${Object.keys(schema.properties).length + 1}`
  schema.properties[newName] = { type: 'string', description: '' }
  store.updateNodeData(schemaEditingNodeId.value, { inputSchema: JSON.stringify(schema, null, 2) })
}

function removeSchemaField(idx) {
  const schema = parseSchema(schemaEditingNode.value)
  if (!schema?.properties) return
  const keys = Object.keys(schema.properties)
  if (idx < keys.length) {
    const name = keys[idx]
    delete schema.properties[name]
    if (schema.required) schema.required = schema.required.filter(r => r !== name)
    store.updateNodeData(schemaEditingNodeId.value, { inputSchema: JSON.stringify(schema, null, 2) })
  }
}

function updateSchemaField(idx, key, value) {
  const schema = parseSchema(schemaEditingNode.value)
  if (!schema?.properties) return
  const keys = Object.keys(schema.properties)
  if (idx >= keys.length) return
  const oldName = keys[idx]
  if (key === 'name' && value !== oldName) {
    schema.properties[value] = schema.properties[oldName]
    delete schema.properties[oldName]
    if (schema.required) schema.required = schema.required.map(r => r === oldName ? value : r)
  } else if (key === 'type') {
    schema.properties[oldName].type = value
  } else if (key === 'description') {
    schema.properties[oldName].description = value
  } else if (key === 'required') {
    if (!schema.required) schema.required = []
    if (value && !schema.required.includes(oldName)) schema.required.push(oldName)
    else if (!value) schema.required = schema.required.filter(r => r !== oldName)
  }
  store.updateNodeData(schemaEditingNodeId.value, { inputSchema: JSON.stringify(schema, null, 2) })
}

function onSchemaJsonInput(text) {
  try {
    JSON.parse(text)
    store.updateNodeData(schemaEditingNodeId.value, { inputSchema: text })
  } catch { /* ignore while typing */ }
}
</script>
