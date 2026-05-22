import { defineStore } from 'pinia'
import { ref } from 'vue'
import api from '../api/index.js'

// ======== 内置流程模板 ========
const workflowTemplates = [
  {
    id: 'simple-branch',
    name: '简单分支',
    description: '最基础的判断流程：条件为是则执行任务A，否则执行任务B',
    nodes: [
      { id: 'node_1', type: 'start', position: { x: 250, y: 0 }, data: { label: '开始', description: '', inputSchema: '{\n  "type": "object",\n  "properties": {\n    "result": { "type": "string", "description": "判断结果" }\n  },\n  "required": ["result"]\n}' } },
      { id: 'node_2', type: 'condition', position: { x: 250, y: 120 }, data: { label: '条件判断', description: '是/否分支' } },
      { id: 'node_3', type: 'task', position: { x: 100, y: 260 }, data: { label: '任务A', description: '条件为是时执行' } },
      { id: 'node_4', type: 'task', position: { x: 400, y: 260 }, data: { label: '任务B', description: '条件为否时执行' } },
      { id: 'node_5', type: 'end', position: { x: 250, y: 400 }, data: { label: '结束', description: '' } }
    ],
    edges: [
      { id: 'edge_1', source: 'node_1', target: 'node_2', label: '', data: { conditionGroup: { logic: 'AND', conditions: [] }, isDefault: false } },
      { id: 'edge_2', source: 'node_2', target: 'node_3', label: '是', data: { conditionGroup: { logic: 'AND', conditions: [{ field: 'result', operator: 'EQ', value: 'yes' }] }, isDefault: false } },
      { id: 'edge_3', source: 'node_2', target: 'node_4', label: '否', data: { conditionGroup: { logic: 'AND', conditions: [] }, isDefault: true } },
      { id: 'edge_4', source: 'node_3', target: 'node_5', label: '', data: { conditionGroup: { logic: 'AND', conditions: [] }, isDefault: false } },
      { id: 'edge_5', source: 'node_4', target: 'node_5', label: '', data: { conditionGroup: { logic: 'AND', conditions: [] }, isDefault: false } }
    ]
  },
  {
    id: 'score-model',
    name: '评分模型',
    description: '根据分数判断等级：优秀(≥80)、合格(≥60)、不合格(<60)',
    nodes: [
      { id: 'node_1', type: 'start', position: { x: 250, y: 0 }, data: { label: '开始', description: '', inputSchema: '{\n  "type": "object",\n  "properties": {\n    "score": { "type": "integer", "description": "考试分数" }\n  },\n  "required": ["score"]\n}' } },
      { id: 'node_2', type: 'condition', position: { x: 250, y: 120 }, data: { label: '分数≥80?', description: '判断是否优秀' } },
      { id: 'node_3', type: 'condition', position: { x: 100, y: 260 }, data: { label: '分数≥60?', description: '判断是否合格' } },
      { id: 'node_4', type: 'task', position: { x: 0, y: 400 }, data: { label: '优秀', description: '分数≥80' } },
      { id: 'node_5', type: 'task', position: { x: 250, y: 400 }, data: { label: '合格', description: '60≤分数<80' } },
      { id: 'node_6', type: 'task', position: { x: 500, y: 400 }, data: { label: '不合格', description: '分数<60' } },
      { id: 'node_7', type: 'end', position: { x: 250, y: 540 }, data: { label: '结束', description: '' } }
    ],
    edges: [
      { id: 'edge_1', source: 'node_1', target: 'node_2', label: '', data: { conditionGroup: { logic: 'AND', conditions: [] }, isDefault: false } },
      { id: 'edge_2', source: 'node_2', target: 'node_4', label: '是', data: { conditionGroup: { logic: 'AND', conditions: [{ field: 'score', operator: 'GE', value: '80' }] }, isDefault: false } },
      { id: 'edge_3', source: 'node_2', target: 'node_3', label: '否', data: { conditionGroup: { logic: 'AND', conditions: [{ field: 'score', operator: 'GE', value: '80' }] }, isDefault: false } },
      { id: 'edge_4', source: 'node_3', target: 'node_5', label: '是', data: { conditionGroup: { logic: 'AND', conditions: [{ field: 'score', operator: 'GE', value: '60' }] }, isDefault: false } },
      { id: 'edge_5', source: 'node_3', target: 'node_6', label: '否', data: { conditionGroup: { logic: 'AND', conditions: [] }, isDefault: true } },
      { id: 'edge_6', source: 'node_4', target: 'node_7', label: '', data: { conditionGroup: { logic: 'AND', conditions: [] }, isDefault: false } },
      { id: 'edge_7', source: 'node_5', target: 'node_7', label: '', data: { conditionGroup: { logic: 'AND', conditions: [] }, isDefault: false } },
      { id: 'edge_8', source: 'node_6', target: 'node_7', label: '', data: { conditionGroup: { logic: 'AND', conditions: [] }, isDefault: false } }
    ]
  },
  {
    id: 'approval-flow',
    name: '审批流程',
    description: '审批流程：通过则执行，拒绝则驳回',
    nodes: [
      { id: 'node_1', type: 'start', position: { x: 250, y: 0 }, data: { label: '开始', description: '', inputSchema: '{\n  "type": "object",\n  "properties": {\n    "approved": { "type": "boolean", "description": "是否通过" }\n  },\n  "required": ["approved"]\n}' } },
      { id: 'node_2', type: 'task', position: { x: 250, y: 120 }, data: { label: '提交申请', description: '填写申请信息' } },
      { id: 'node_3', type: 'condition', position: { x: 250, y: 260 }, data: { label: '审批通过?', description: '审批人审核' } },
      { id: 'node_4', type: 'task', position: { x: 100, y: 400 }, data: { label: '执行', description: '审批通过，执行后续操作' } },
      { id: 'node_5', type: 'task', position: { x: 400, y: 400 }, data: { label: '驳回', description: '审批拒绝，退回申请' } },
      { id: 'node_6', type: 'end', position: { x: 250, y: 540 }, data: { label: '结束', description: '' } }
    ],
    edges: [
      { id: 'edge_1', source: 'node_1', target: 'node_2', label: '', data: { conditionGroup: { logic: 'AND', conditions: [] }, isDefault: false } },
      { id: 'edge_2', source: 'node_2', target: 'node_3', label: '', data: { conditionGroup: { logic: 'AND', conditions: [] }, isDefault: false } },
      { id: 'edge_3', source: 'node_3', target: 'node_4', label: '通过', data: { conditionGroup: { logic: 'AND', conditions: [{ field: 'approved', operator: 'EQ', value: 'true' }] }, isDefault: false } },
      { id: 'edge_4', source: 'node_3', target: 'node_5', label: '拒绝', data: { conditionGroup: { logic: 'AND', conditions: [] }, isDefault: true } },
      { id: 'edge_5', source: 'node_4', target: 'node_6', label: '', data: { conditionGroup: { logic: 'AND', conditions: [] }, isDefault: false } },
      { id: 'edge_6', source: 'node_5', target: 'node_6', label: '', data: { conditionGroup: { logic: 'AND', conditions: [] }, isDefault: false } }
    ]
  }
]

export const useWorkflowStore = defineStore('workflow', () => {
  const workflows = ref([])
  const currentWorkflow = ref(null)
  const nodes = ref([])
  const edges = ref([])
  const selectedNode = ref(null)
  const selectedEdge = ref(null)
  const executionResult = ref(null)
  const nodeExecutions = ref([])
  const loading = ref(false)
  const publishedWorkflows = ref([])

  let nodeIdCounter = 0
  let edgeIdCounter = 0

  function nextNodeId() {
    nodeIdCounter++
    return `node_${nodeIdCounter}`
  }

  function nextEdgeId() {
    edgeIdCounter++
    return `edge_${edgeIdCounter}`
  }

  function recalcCounters() {
    let maxNode = 0
    let maxEdge = 0
    nodes.value.forEach(n => {
      const num = parseInt(n.id.replace('node_', ''))
      if (num > maxNode) maxNode = num
    })
    edges.value.forEach(e => {
      const num = parseInt(e.id.replace('edge_', ''))
      if (num > maxEdge) maxEdge = num
    })
    nodeIdCounter = maxNode
    edgeIdCounter = maxEdge
  }

  // 未保存检测：记录上次保存时的 graphJson
  const lastSavedGraphJson = ref(null)

  function markSaved() {
    lastSavedGraphJson.value = JSON.stringify({ nodes: nodes.value, edges: edges.value })
  }

  function hasUnsavedChanges() {
    if (!lastSavedGraphJson.value) {
      return nodes.value.length > 0 || edges.value.length > 0
    }
    return lastSavedGraphJson.value !== JSON.stringify({ nodes: nodes.value, edges: edges.value })
  }

  async function fetchWorkflows(searchName) {
    loading.value = true
    try {
      const params = searchName ? { name: searchName } : {}
      const res = await api.listWorkflows(params)
      workflows.value = res.data.content || res.data
    } finally {
      loading.value = false
    }
  }

  async function createWorkflow(name, templateNodes = null, templateEdges = null) {
    const initialNodes = templateNodes || []
    const initialEdges = templateEdges || []
    const res = await api.createWorkflow({
      name,
      graphJson: JSON.stringify({ nodes: initialNodes, edges: initialEdges })
    })
    currentWorkflow.value = res.data
    nodes.value = initialNodes
    edges.value = initialEdges
    nodeIdCounter = 0
    edgeIdCounter = 0
    if (templateNodes) recalcCounters()
    markSaved()
    return res.data
  }

  async function loadWorkflow(id) {
    const res = await api.getWorkflow(id)
    currentWorkflow.value = res.data
    if (res.data.graphJson) {
      const graph = JSON.parse(res.data.graphJson)
      // 恢复子流程节点的引用信息
      nodes.value = (graph.nodes || []).map(n => {
        if (n.type === 'subflow' && n.data?.config) {
          try {
            const config = typeof n.data.config === 'string' ? JSON.parse(n.data.config) : n.data.config
            if (config.refWorkflowId) {
              return {
                ...n,
                data: {
                  ...n.data,
                  refWorkflowId: config.refWorkflowId,
                  inputMapping: config.inputMapping || {},
                  outputKey: config.outputKey || 'subflowResult'
                }
              }
            }
          } catch { /* ignore */ }
        }
        return n
      })
      edges.value = graph.edges || []
      recalcCounters()
    }
    markSaved()
  }

  async function saveWorkflow() {
    if (!currentWorkflow.value) return
    // 为子流程节点构建 config
    const nodesToSave = nodes.value.map(n => {
      if (n.type === 'subflow' && n.data.refWorkflowId) {
        return {
          ...n,
          data: {
            ...n.data,
            config: JSON.stringify({
              refWorkflowId: n.data.refWorkflowId,
              inputMapping: n.data.inputMapping || {},
              outputKey: n.data.outputKey || 'subflowResult'
            })
          }
        }
      }
      return n
    })
    const graphJson = JSON.stringify({ nodes: nodesToSave, edges: edges.value })
    const res = await api.updateWorkflow(currentWorkflow.value.id, {
      name: currentWorkflow.value.name,
      graphJson
    })
    currentWorkflow.value = res.data
    markSaved()
    return res.data
  }

  function addNode(type, position) {
    const id = nextNodeId()
    const node = {
      id,
      type,
      position,
      data: { label: getDefaultLabel(type), description: '' }
    }
    nodes.value = [...nodes.value, node]
    return node
  }

  async function addSubflowNode(sourceType, sourceId, position) {
    const id = nextNodeId()

    if (sourceType === 'template') {
      // 从内置模板创建
      const tmpl = workflowTemplates.find(t => t.id === sourceId)
      if (!tmpl) return null
      const node = {
        id,
        type: 'subflow',
        position,
        data: {
          label: tmpl.name,
          description: tmpl.description,
          subflowSource: 'template',
          subflowSourceId: sourceId,
          subflowNodes: tmpl.nodes,
          subflowEdges: tmpl.edges
        }
      }
      nodes.value = [...nodes.value, node]
      return node
    } else if (sourceType === 'workflow') {
      // 从已发布流程创建（引用式）
      const pubWf = publishedWorkflows.value.find(w => String(w.id) === String(sourceId))
      if (!pubWf) return null
      const node = {
        id,
        type: 'subflow',
        position,
        data: {
          label: pubWf.name,
          description: `引用已发布流程 #${pubWf.id}`,
          refWorkflowId: pubWf.id,
          refWorkflowName: pubWf.name,
          inputMapping: {},
          outputKey: 'subflowResult'
        }
      }
      nodes.value = [...nodes.value, node]
      return node
    }
    return null
  }

  function getDefaultLabel(type) {
    const labels = { start: '开始', end: '结束', task: '任务', condition: '条件', subflow: '子流程' }
    return labels[type] || '节点'
  }

  function updateNodeData(nodeId, data) {
    nodes.value = nodes.value.map(n =>
      n.id === nodeId ? { ...n, data: { ...n.data, ...data } } : n
    )
  }

  function removeNode(nodeId) {
    nodes.value = nodes.value.filter(n => n.id !== nodeId)
    edges.value = edges.value.filter(e => e.source !== nodeId && e.target !== nodeId)
    if (selectedNode.value === nodeId) selectedNode.value = null
  }

  function addEdge(connection) {
    const exists = edges.value.some(
      e => e.source === connection.source && e.target === connection.target
    )
    if (exists) return null

    const id = nextEdgeId()
    const edge = {
      id,
      source: connection.source,
      target: connection.target,
      label: '',
      data: {
        conditionGroup: { logic: 'AND', conditions: [] },
        isDefault: false
      }
    }
    edges.value = [...edges.value, edge]
    return edge
  }

  function updateEdgeData(edgeId, data) {
    edges.value = edges.value.map(e =>
      e.id === edgeId ? { ...e, data: { ...e.data, ...data } } : e
    )
  }

  function updateEdgeLabel(edgeId, label) {
    edges.value = edges.value.map(e =>
      e.id === edgeId ? { ...e, label } : e
    )
  }

  function removeEdge(edgeId) {
    edges.value = edges.value.filter(e => e.id !== edgeId)
    if (selectedEdge.value === edgeId) selectedEdge.value = null
  }

  // 执行路径（高亮用）
  const executedNodeIds = ref([])
  const executedEdgeIds = ref([])
  const executionSteps = ref([])
  const playbackStep = ref(-1)

  async function executeWorkflow(context = {}) {
    if (!currentWorkflow.value) return
    const res = await api.executeWorkflow(currentWorkflow.value.id, { context })
    executionResult.value = res.data
    // 保存执行路径
    executedNodeIds.value = res.data.executedNodeIds || []
    executedEdgeIds.value = res.data.executedEdgeIds || []
    executionSteps.value = res.data.steps || []
    if (res.data.id) {
      const nodesRes = await api.getNodeExecutions(res.data.id)
      nodeExecutions.value = nodesRes.data
    }
    return res.data
  }

  function clearExecutionResult() {
    executionResult.value = null
    nodeExecutions.value = []
    executedNodeIds.value = []
    executedEdgeIds.value = []
    executionSteps.value = []
  }

  async function fetchPublishedWorkflows() {
    try {
      const res = await api.listPublishedWorkflows()
      publishedWorkflows.value = res.data
    } catch (e) {
      console.error('Failed to fetch published workflows:', e)
      publishedWorkflows.value = []
    }
  }

  async function publishWorkflow(id) {
    const res = await api.publishWorkflow(id)
    return res.data
  }

  async function unpublishWorkflow(id) {
    const res = await api.unpublishWorkflow(id)
    return res.data
  }

  function wasNodeExecuted(nodeId) {
    return executedNodeIds.value.includes(nodeId)
  }

  function wasEdgeExecuted(edgeId) {
    return executedEdgeIds.value.includes(edgeId)
  }

  async function executeWorkflowOn(workflowId, context = {}) {
    const res = await api.executeWorkflow(workflowId, { context })
    executionResult.value = res.data
    if (res.data.id) {
      const nodesRes = await api.getNodeExecutions(res.data.id)
      nodeExecutions.value = nodesRes.data
    }
    return res.data
  }

  function loadMermaidGraph(parsed) {
    if (!parsed) return
    nodes.value = (parsed.nodes || []).map(n => ({
      id: n.id,
      type: (n.type || 'task').toLowerCase(),
      position: { x: n.positionX || 0, y: n.positionY || 0 },
      data: { label: n.label || n.id, description: '' }
    }))
    edges.value = (parsed.edges || []).map(e => ({
      id: e.id || `edge_${e.source}_${e.target}`,
      source: e.source,
      target: e.target,
      label: e.label || '',
      data: {
        conditionGroup: { logic: 'AND', conditions: [] },
        isDefault: false
      }
    }))
    recalcCounters()
  }

  function getTemplates() {
    return workflowTemplates
  }

  function getTemplateById(id) {
    return workflowTemplates.find(t => t.id === id)
  }

  return {
    workflows, currentWorkflow, nodes, edges,
    selectedNode, selectedEdge, executionResult,
    nodeExecutions, loading,
    executedNodeIds, executedEdgeIds, executionSteps, playbackStep,
    fetchWorkflows, createWorkflow, loadWorkflow,
    saveWorkflow, addNode, addSubflowNode, updateNodeData, removeNode,
    addEdge, updateEdgeData, updateEdgeLabel, removeEdge,
    executeWorkflow, executeWorkflowOn, loadMermaidGraph,
    hasUnsavedChanges, getTemplates, getTemplateById,
    clearExecutionResult, wasNodeExecuted, wasEdgeExecuted,
    publishedWorkflows, fetchPublishedWorkflows, publishWorkflow, unpublishWorkflow
  }
})
