<template>
  <div v-if="!store.currentWorkflow" class="workflow-list">
    <h2>Workflow Engine</h2>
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
    <div v-else-if="store.workflows.length === 0" class="empty-tip">
      {{ searchKeyword ? '未找到匹配的流程' : '暂无流程，点击「新建流程」开始创建' }}
    </div>
    <div v-for="wf in store.workflows" :key="wf.id" class="workflow-card">
      <div class="info" @click.stop="handleOpen(wf.id)">
        <h4>{{ wf.name }}</h4>
        <span class="meta">
          <span class="status-badge" :class="wf.status">{{ statusLabel(wf.status) }}</span>
          v{{ wf.version }} · 更新于 {{ formatTime(wf.updateTime) }}
        </span>
      </div>
      <div class="actions">
        <button class="btn primary" @click.stop="handleOpen(wf.id)">编辑</button>
        <button class="btn success" @click.stop="handleQuickExecute(wf.id)">执行</button>
        <button class="btn danger" @click.stop="handleDelete(wf.id)">删除</button>
      </div>
    </div>
  </div>

  <div v-else class="app-layout">
    <NodePanel />
    <div class="canvas-area">
      <div class="top-bar">
        <span class="workflow-name">{{ store.currentWorkflow.name }}</span>
        <span v-if="store.hasUnsavedChanges()" class="unsaved-dot" title="有未保存的修改">●</span>
        <div class="top-bar-spacer"></div>
        <button class="btn" @click="handleBack">← 返回</button>
        <button class="btn primary" @click="handleSave">保存</button>
        <button class="btn" @click="showMermaid = true">Mermaid 导入</button>
        <button class="btn success" @click="showTestPanel = true">▶ 测试</button>
        <button class="btn danger" @click="handleClearExecution" v-if="store.executionResult">清除执行</button>
      </div>
      <FlowEditor />
    </div>
    <PropertyPanel />
    <ExecutionPanel />
    <ExecutionPlayer @step-change="onPlayerStepChange" />
    <MermaidImporter v-if="showMermaid" @close="showMermaid = false" />

    <!-- 测试面板 -->
    <div v-if="showTestPanel" class="test-panel-overlay" @click.self="showTestPanel = false">
      <div class="test-panel">
        <div class="test-panel-header">
          <h3>▶ 测试执行</h3>
          <button class="btn" @click="showTestPanel = false">关闭</button>
        </div>
        <div class="test-panel-body">
          <div class="form-group">
            <label>入参（JSON 格式）</label>
            <textarea v-model="testInputJson" placeholder='{"score": 85, "status": "active"}'></textarea>
          </div>
          <button class="btn success" @click="handleTestExecute" :disabled="testExecuting" style="width:100%;">
            {{ testExecuting ? '执行中...' : '执行' }}
          </button>

          <!-- 执行结果 -->
          <div v-if="store.executionResult" class="test-result">
            <div class="test-result-header">
              <span>
                状态: <strong :style="{ color: resultColor }">{{ store.executionResult.status }}</strong>
              </span>
              <span style="font-size:12px;color:#888;">{{ store.nodeExecutions.length }} 个节点已执行</span>
            </div>
            <div class="test-result-body">
              <!-- 执行路径 -->
              <div v-for="(ne, idx) in store.nodeExecutions" :key="ne.id" class="exec-path-item">
                <span class="exec-path-node">{{ ne.nodeName || ne.nodeId }}</span>
                <span class="exec-path-arrow">→</span>
                <span style="color:#888;font-size:11px;">{{ ne.nodeType }}</span>
                <span :class="['exec-status', ne.status]" style="margin-left:auto;"></span>
              </div>
              <!-- 最终上下文 -->
              <div v-if="store.executionResult.context" style="margin-top:12px;">
                <div style="font-size:12px;color:#888;margin-bottom:4px;">最终上下文：</div>
                <pre>{{ formatJson(store.executionResult.context) }}</pre>
              </div>
              <!-- 错误信息 -->
              <div v-if="store.executionResult.errorMessage" style="margin-top:12px;color:#f44336;">
                <strong>错误：</strong>{{ store.executionResult.errorMessage }}
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { useWorkflowStore } from './stores/workflow.js'
import api from './api/index.js'
import NodePanel from './components/NodePanel.vue'
import FlowEditor from './components/FlowEditor.vue'
import PropertyPanel from './components/PropertyPanel.vue'
import ExecutionPanel from './components/ExecutionPanel.vue'
import MermaidImporter from './components/MermaidImporter.vue'
import ExecutionPlayer from './components/ExecutionPlayer.vue'

const store = useWorkflowStore()
const showMermaid = ref(false)
const showTemplates = ref(false)
const showTestPanel = ref(false)
const searchKeyword = ref('')
const testInputJson = ref('{\n  "score": 85,\n  "status": "active"\n}')
const testExecuting = ref(false)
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
  const map = { DRAFT: '草稿', RUNNING: '运行中', COMPLETED: '已完成', FAILED: '失败', ARCHIVED: '已归档' }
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

async function handleSave() { await store.saveWorkflow(); alert('保存成功') }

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
}

function onPlayerStepChange(stepIndex) {
  store.playbackStep = stepIndex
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
</script>
