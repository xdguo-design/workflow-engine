<template>
  <div v-if="!store.currentWorkflow" class="workflow-list">
    <h2>Workflow Engine</h2>
    <div class="list-tabs">
      <button :class="['tab-btn', statusFilter === 'all' ? 'active' : '']" @click="statusFilter = 'all'">全部</button>
      <button :class="['tab-btn', statusFilter === 'DRAFT' ? 'active' : '']" @click="statusFilter = 'DRAFT'">草稿</button>
      <button :class="['tab-btn', statusFilter === 'PUBLISHED' ? 'active' : '']" @click="statusFilter = 'PUBLISHED'">已发布</button>
    </div>
    <div class="list-toolbar">
      <div class="search-box">
        <input v-model="searchKeyword" placeholder="搜索流程名称..." @input="onSearchInput" />
        <span v-if="searchKeyword" class="clear-search" @click="clearSearch">×</span>
      </div>
      <button class="btn primary" @click="handleCreate">+ 新建空白流程</button>
      <div class="template-dropdown">
        <button class="btn" @click="showTemplates = !showTemplates">📋 从模板创建 ▾</button>
        <div v-if="showTemplates" class="template-menu">
          <div v-for="tmpl in store.getTemplates()" :key="tmpl.id" class="template-item" @click="handleCreateFromTemplate(tmpl.id)">
            <strong>{{ tmpl.name }}</strong>
            <span>{{ tmpl.description }}</span>
          </div>
        </div>
      </div>
    </div>
    <div v-if="store.loading">加载中...</div>
    <div v-else-if="filteredWorkflows.length === 0" class="empty-tip">
      {{ searchKeyword ? '未找到匹配的流程' : (statusFilter === 'PUBLISHED' ? '暂无已发布的流程' : statusFilter === 'DRAFT' ? '暂无草稿流程' : '暂无流程，点击「新建流程」开始创建') }}
    </div>
    <div v-for="wf in filteredWorkflows" :key="wf.id" class="workflow-card">
      <div class="info" @click.stop="handleOpen(wf.id)">
        <h4>{{ wf.name }}</h4>
        <span class="meta">
          <span class="status-badge" :class="wf.status">{{ statusLabel(wf.status) }}</span>
          v{{ wf.version }} · 更新于 {{ formatTime(wf.updateTime) }}
        </span>
      </div>
      <div class="actions">
        <button v-if="wf.status === 'PUBLISHED'" class="btn" @click.stop="handleOpen(wf.id)">查看</button>
        <button v-else class="btn primary" @click.stop="handleOpen(wf.id)">编辑</button>
        <button v-if="wf.status !== 'PUBLISHED'" class="btn success" @click.stop="handleQuickExecute(wf.id)">执行</button>
        <button v-if="wf.status === 'PUBLISHED'" class="btn" @click.stop="handleUnpublishFromList(wf.id)">取消发布</button>
        <button v-if="wf.status !== 'PUBLISHED'" class="btn danger" @click.stop="handleDelete(wf.id)">删除</button>
      </div>
    </div>
  </div>

  <div v-else class="app-layout">
    <NodePanel />
    <div class="canvas-area">
      <div class="top-bar">
        <!-- 左侧导航区 -->
        <div class="top-bar-nav">
          <button class="btn" @click="handleBack">← 退出</button>
          <span
            v-if="!editingName"
            class="workflow-name workflow-name-editable"
            @click="startRename"
            title="点击重命名"
          >{{ store.currentWorkflow.name }} <span class="rename-hint">✏</span></span>
          <input
            v-else
            ref="nameInput"
            class="workflow-name-input"
            v-model="tempName"
            @blur="confirmRename"
            @keyup.enter="confirmRename"
            @keyup.escape="cancelRename"
          />
          <span v-if="store.hasUnsavedChanges()" class="unsaved-dot" title="有未保存的修改">●</span>
          <button class="btn" @click="handleNewFromEditor">+ 新建</button>
        </div>
        <!-- 分隔线 -->
        <div class="top-bar-divider"></div>
        <!-- 右侧功能区 -->
        <div class="top-bar-actions">
          <div class="view-toggle">
            <button :class="['btn', 'btn-sm', viewMode === 'graph' ? 'primary' : '']" @click="viewMode = 'graph'">图形</button>
            <button :class="['btn', 'btn-sm', viewMode === 'code' ? 'primary' : '']" @click="viewMode = 'code'">代码</button>
          </div>
          <button class="btn primary" @click="handleSave">保存</button>
          <button v-if="store.currentWorkflow.status === 'DRAFT'" class="btn publish-btn" @click="handlePublish">📦 发布</button>
          <span v-else-if="store.currentWorkflow.status === 'PUBLISHED'" class="published-badge">已发布</span>
          <button v-if="store.currentWorkflow.status === 'PUBLISHED'" class="btn" @click="handleUnpublish">取消发布</button>
          <button class="btn" @click="showMermaid = true">Mermaid 导入</button>
          <button class="btn success" @click="showTestPanel = true">▶ 测试</button>
          <button class="btn danger" @click="handleClearExecution" v-if="store.executionResult">清除执行</button>
        </div>
      </div>
      <FlowEditor v-if="viewMode === 'graph'" />
      <div v-if="viewMode === 'code'" class="code-editor-area">
        <textarea
          class="code-editor"
          :value="graphCode"
          @input="onCodeInput($event.target.value)"
          spellcheck="false"
        ></textarea>
        <div v-if="codeError" class="code-error">{{ codeError }}</div>
      </div>
    </div>

    <!-- 右侧面板：属性编辑 或 测试执行 -->
    <PropertyPanel v-if="!showTestPanel" />
    <div v-else class="test-right-panel">
      <div class="panel-header">
        <span>▶ 测试执行</span>
        <div style="display:flex;gap:4px;">
          <button class="btn btn-sm danger" @click="handleClearExecution" v-if="store.executionResult">清除</button>
          <button class="btn btn-sm" @click="showTestPanel = false">关闭</button>
        </div>
      </div>
      <div class="panel-body">
        <div class="form-group">
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <label>入参</label>
            <div v-if="startNodeSchema" class="input-mode-toggle">
              <button :class="['btn', 'btn-sm', testInputMode === 'form' ? 'primary' : '']" @click="testInputMode = 'form'">表单</button>
              <button :class="['btn', 'btn-sm', testInputMode === 'json' ? 'primary' : '']" @click="testInputMode = 'json'">JSON</button>
            </div>
          </div>
          <div v-if="testInputMode === 'form' && startNodeSchema" class="test-form-inputs">
            <div v-for="(prop, name) in startNodeSchema.properties" :key="name" class="test-form-field">
              <label>{{ name }} <span v-if="startNodeSchema.required?.includes(name)" style="color:#e53935;">*</span></label>
              <input v-if="prop.type === 'boolean'" type="checkbox" :checked="formInputs[name] || false" @change="updateFormInput(name, $event.target.checked)" />
              <input v-else-if="prop.type === 'integer' || prop.type === 'number'" type="number" :value="formInputs[name]" :placeholder="prop.description || name" @input="updateFormInput(name, prop.type === 'integer' ? parseInt($event.target.value) : parseFloat($event.target.value))" />
              <input v-else type="text" :value="formInputs[name]" :placeholder="prop.description || name" @input="updateFormInput(name, $event.target.value)" />
            </div>
          </div>
          <JsonEditor
            v-else
            v-model="testInputJson"
            :schema="startNodeSchema"
            :style="{ height: '150px' }"
          />
        </div>
        <button class="btn success" @click="handleTestExecute" :disabled="testExecuting" style="width:100%;">
          {{ testExecuting ? '执行中...' : '执行' }}
        </button>

        <!-- 执行结果 -->
        <div v-if="store.executionResult" class="test-result">
          <div class="test-result-header">
            <span>状态: <strong :style="{ color: resultColor }">{{ store.executionResult.status }}</strong></span>
            <span style="font-size:12px;color:#888;">{{ store.nodeExecutions.length }} 个节点已执行</span>
          </div>
          <div class="test-result-body">
            <div v-for="ne in store.nodeExecutions" :key="ne.id">
              <div class="exec-node-item" @click="toggleNodeDetail(ne.id)" style="cursor:pointer;">
                <span class="exec-status" :class="ne.status"></span>
                <div class="exec-node-info">
                  <span class="exec-node-name">{{ ne.nodeName || ne.nodeId }}</span>
                  <span class="exec-node-type">{{ ne.nodeType }}</span>
                </div>
                <span style="font-size:10px;color:#999;">{{ expandedNodes.has(ne.id) ? '▼' : '▶' }}</span>
              </div>
              <div v-if="expandedNodes.has(ne.id)" class="node-detail-inline">
                <div class="detail-section">
                  <label>输入</label>
                  <pre>{{ formatJson(ne.inputData) }}</pre>
                </div>
                <div class="detail-section">
                  <label>输出</label>
                  <pre>{{ formatJson(ne.outputData) }}</pre>
                </div>
                <div class="detail-section" v-if="ne.status === 'FAILED'">
                  <label>错误</label>
                  <pre style="color:#f44336;">{{ ne.errorMessage || '未知错误' }}</pre>
                </div>
              </div>
            </div>
            <div v-if="store.executionResult.context" style="margin-top:12px;">
              <div style="font-size:12px;color:#888;margin-bottom:4px;">最终上下文：</div>
              <pre>{{ formatJson(store.executionResult.context) }}</pre>
            </div>
            <div v-if="store.executionResult.errorMessage" style="margin-top:12px;color:#f44336;">
              <strong>错误：</strong>{{ store.executionResult.errorMessage }}
            </div>
          </div>
        </div>
      </div>
    </div>

    <ExecutionPlayer @step-change="onPlayerStepChange" />
    <MermaidImporter v-if="showMermaid" @close="showMermaid = false" />
  </div>
</template>

<script setup>
import { ref, onMounted, computed, watch, nextTick } from 'vue'
import { useWorkflowStore } from './stores/workflow.js'
import api from './api/index.js'
import NodePanel from './components/NodePanel.vue'
import FlowEditor from './components/FlowEditor.vue'
import PropertyPanel from './components/PropertyPanel.vue'
import MermaidImporter from './components/MermaidImporter.vue'
import ExecutionPlayer from './components/ExecutionPlayer.vue'
import JsonEditor from './components/JsonEditor.vue'

const store = useWorkflowStore()
const showMermaid = ref(false)
const showTemplates = ref(false)
const showTestPanel = ref(false)
const searchKeyword = ref('')
const statusFilter = ref('all')
const testInputJson = ref('{\n  "score": 85,\n  "status": "active"\n}')
const testExecuting = ref(false)
const testInputMode = ref('form')
const formInputs = ref({})
const editingName = ref(false)
const tempName = ref('')
const nameInput = ref(null)
const viewMode = ref('graph')
const codeError = ref('')
const expandedNodes = ref(new Set())

const filteredWorkflows = computed(() => {
  if (statusFilter.value === 'all') return store.workflows
  return store.workflows.filter(wf => wf.status === statusFilter.value)
})

const startNodeSchema = computed(() => {
  const startNode = store.nodes.find(n => n.type === 'start')
  if (!startNode?.data?.inputSchema) return null
  try { return JSON.parse(startNode.data.inputSchema) } catch { return null }
})

function updateFormInput(name, value) {
  formInputs.value = { ...formInputs.value, [name]: value }
}

watch(formInputs, (inputs) => {
  testInputJson.value = JSON.stringify(inputs, null, 2)
}, { deep: true })

watch(startNodeSchema, (schema) => {
  if (schema?.properties) {
    const inputs = {}
    for (const [name, def] of Object.entries(schema.properties)) {
      if (def.type === 'boolean') inputs[name] = false
      else if (def.type === 'integer') inputs[name] = 0
      else if (def.type === 'number') inputs[name] = 0
      else inputs[name] = ''
    }
    formInputs.value = inputs
    testInputMode.value = 'form'
  } else {
    testInputMode.value = 'json'
  }
}, { immediate: true })

watch(showTestPanel, (visible) => {
  if (visible) {
    const schema = startNodeSchema.value
    if (schema?.properties) {
      const inputs = {}
      for (const [name, def] of Object.entries(schema.properties)) {
        if (def.type === 'boolean') inputs[name] = false
        else if (def.type === 'integer') inputs[name] = 0
        else if (def.type === 'number') inputs[name] = 0
        else inputs[name] = ''
      }
      formInputs.value = inputs
      testInputMode.value = 'form'
    } else {
      testInputMode.value = 'json'
    }
  }
})

let searchTimer = null

document.addEventListener('click', (e) => {
  if (!e.target.closest('.template-dropdown')) showTemplates.value = false
})

onMounted(() => store.fetchWorkflows())

const resultColor = computed(() => {
  const s = store.executionResult?.status
  if (s === 'COMPLETED') return '#4caf50'
  if (s === 'RUNNING') return '#ff9800'
  if (s === 'FAILED') return '#f44336'
  return '#999'
})

function onSearchInput() {
  clearTimeout(searchTimer)
  searchTimer = setTimeout(() => store.fetchWorkflows(searchKeyword.value), 300)
}
function clearSearch() { searchKeyword.value = ''; store.fetchWorkflows() }

function statusLabel(status) {
  const map = { DRAFT: '草稿', RUNNING: '运行中', COMPLETED: '已完成', FAILED: '失败', ARCHIVED: '已归档', PUBLISHED: '已发布' }
  return map[status] || status
}

function formatTime(timeStr) {
  if (!timeStr) return '-'
  const d = new Date(timeStr)
  return `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')} ${String(d.getHours()).padStart(2,'0')}:${String(d.getMinutes()).padStart(2,'0')}`
}

function formatJson(str) {
  try { return JSON.stringify(JSON.parse(str), null, 2) } catch { return str }
}

async function handleCreate() {
  const name = prompt('请输入流程名称：', '新流程')
  if (name) { await store.createWorkflow(name); await store.fetchWorkflows(searchKeyword.value) }
}

async function handleCreateFromTemplate(templateId) {
  const tmpl = store.getTemplateById(templateId)
  if (!tmpl) return
  showTemplates.value = false
  const name = prompt('请输入流程名称：', tmpl.name)
  if (name) { await store.createWorkflow(name, tmpl.nodes, tmpl.edges); await store.fetchWorkflows(searchKeyword.value) }
}

async function handleOpen(id) {
  if (store.hasUnsavedChanges() && !confirm('当前流程有未保存的修改，确定要切换吗？')) return
  await store.loadWorkflow(id)
}

function handleBack() {
  if (store.hasUnsavedChanges() && !confirm('当前流程有未保存的修改，确定要返回吗？修改将丢失。')) return
  store.currentWorkflow = null
  store.nodes = []
  store.edges = []
  store.selectedNode = null
  store.selectedEdge = null
  store.clearExecutionResult()
  store.fetchWorkflows(searchKeyword.value)
}

async function handleNewFromEditor() {
  if (store.hasUnsavedChanges() && !confirm('当前流程有未保存的修改，确定要新建吗？修改将丢失。')) return
  const name = prompt('请输入新流程名称：', '新流程')
  if (!name) return
  store.selectedNode = null
  store.selectedEdge = null
  store.clearExecutionResult()
  await store.createWorkflow(name)
  await store.fetchWorkflows(searchKeyword.value)
}

async function handleSave() { await store.saveWorkflow(); alert('保存成功') }

async function handlePublish() {
  if (store.hasUnsavedChanges()) {
    alert('请先保存再发布')
    return
  }
  if (!confirm('发布后该流程将不可修改，确定发布吗？')) return
  try {
    await store.publishWorkflow(store.currentWorkflow.id)
    store.currentWorkflow.status = 'PUBLISHED'
    alert('发布成功！该流程现在可以被其他流程引用为子流程。')
  } catch (e) {
    alert('发布失败：' + (e.response?.data?.message || e.message))
  }
}

async function handleUnpublish() {
  if (!confirm('取消发布后该流程将恢复为草稿状态，确定吗？')) return
  try {
    await store.unpublishWorkflow(store.currentWorkflow.id)
    store.currentWorkflow.status = 'DRAFT'
    alert('已取消发布，流程恢复为草稿状态。')
  } catch (e) {
    alert('取消发布失败：' + (e.response?.data?.message || e.message))
  }
}

async function startRename() {
  tempName.value = store.currentWorkflow.name
  editingName.value = true
  await nextTick()
  nameInput.value?.focus()
}

async function confirmRename() {
  const newName = tempName.value.trim()
  editingName.value = false
  if (!newName || newName === store.currentWorkflow.name) return
  store.currentWorkflow.name = newName
  await store.saveWorkflow()
}

function cancelRename() {
  editingName.value = false
}

async function handleTestExecute() {
  try {
    const context = JSON.parse(testInputJson.value)
    testExecuting.value = true
    await store.executeWorkflow(context)
  } catch (e) {
    if (e instanceof SyntaxError) {
      alert('JSON 格式错误，请检查输入参数')
    }
  } finally {
    testExecuting.value = false
  }
}

function handleClearExecution() {
  store.clearExecutionResult()
  expandedNodes.value = new Set()
}

function toggleNodeDetail(id) {
  const newSet = new Set(expandedNodes.value)
  if (newSet.has(id)) {
    newSet.delete(id)
  } else {
    newSet.add(id)
  }
  expandedNodes.value = newSet
}

function onPlayerStepChange(stepIndex) {
  store.playbackStep = stepIndex
}

// ========== 图形/代码切换 ==========
const graphCode = computed(() => {
  return JSON.stringify({ nodes: store.nodes, edges: store.edges }, null, 2)
})

let codeSyncTimer = null

function onCodeInput(text) {
  clearTimeout(codeSyncTimer)
  codeSyncTimer = setTimeout(() => {
    try {
      const parsed = JSON.parse(text)
      if (parsed.nodes && Array.isArray(parsed.nodes)) {
        store.nodes = parsed.nodes
      }
      if (parsed.edges && Array.isArray(parsed.edges)) {
        store.edges = parsed.edges
      }
      codeError.value = ''
    } catch (e) {
      codeError.value = 'JSON 格式错误: ' + e.message
    }
  }, 400)
}

async function handleQuickExecute(id) {
  const input = prompt('请输入执行参数（JSON 格式）：', '{"score": 85}')
  if (input) {
    try {
      const context = JSON.parse(input)
      await store.executeWorkflowOn(id, context)
    } catch {
      alert('JSON 格式错误')
    }
  }
}

async function handleDelete(id) {
  if (confirm('确认删除该流程？')) { await api.deleteWorkflow(id); await store.fetchWorkflows(searchKeyword.value) }
}

async function handleUnpublishFromList(id) {
  if (!confirm('取消发布后该流程将恢复为草稿状态，确定吗？')) return
  try {
    await store.unpublishWorkflow(id)
    await store.fetchWorkflows(searchKeyword.value)
  } catch (e) {
    alert('取消发布失败：' + (e.response?.data?.message || e.message))
  }
}
</script>

<style>
.top-bar-nav {
  display: flex;
  align-items: center;
  gap: 6px;
}

.top-bar-divider {
  width: 1px;
  height: 24px;
  background: #ccc;
  margin: 0 8px;
  flex-shrink: 0;
}

.top-bar-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex: 1;
}

.publish-btn {
  background: #ff9800 !important;
  color: white !important;
  border-color: #ff9800 !important;
}

.published-badge {
  padding: 4px 10px;
  background: #e8f5e9;
  color: #43a047;
  border-radius: 4px;
  font-size: 12px;
  font-weight: 500;
}
</style>
