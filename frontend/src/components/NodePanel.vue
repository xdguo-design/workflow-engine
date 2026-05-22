<template>
  <div class="node-panel" :style="{ width: panelWidth + 'px' }">
    <!-- Tab 栏 -->
    <div class="panel-tabs">
      <button
        v-for="tab in tabs"
        :key="tab.id"
        :class="['tab-btn', { active: activeTab === tab.id }]"
        @click="activeTab = tab.id"
        :title="tab.label"
      >
        <span class="tab-icon">{{ tab.icon }}</span>
        <span class="tab-label">{{ tab.label }}</span>
      </button>
    </div>

    <!-- Tab 内容 -->
    <div class="panel-content">
      <!-- 基础节点 Tab -->
      <div v-show="activeTab === 'basic'" class="tab-content">
        <div class="content-hint">拖拽到画布添加节点</div>
        <div
          v-for="item in basicNodeTypes"
          :key="item.type"
          class="node-item"
          draggable="true"
          @dragstart="onDragStart($event, item.type)"
        >
          <span class="node-icon" :class="item.type">{{ item.icon }}</span>
          <span>{{ item.label }}</span>
        </div>
      </div>

      <!-- 内置模板 Tab -->
      <div v-show="activeTab === 'templates'" class="tab-content">
        <div class="content-hint">拖拽模板作为子流程节点</div>
        <div
          v-for="tmpl in store.getTemplates()"
          :key="tmpl.id"
          class="node-item node-subflow"
          draggable="true"
          @dragstart="onDragStartSubflow($event, 'template', tmpl.id)"
        >
          <span class="node-icon subflow">📦</span>
          <div class="subflow-info">
            <span class="subflow-name">{{ tmpl.name }}</span>
            <span class="subflow-meta">{{ tmpl.nodes.length }} 节点 · {{ tmpl.edges.length }} 连线</span>
          </div>
        </div>
      </div>

      <!-- 已发布流程 Tab -->
      <div v-show="activeTab === 'workflows'" class="tab-content">
        <div class="content-hint">拖拽已发布流程作为子流程</div>
        <div v-if="publishedWorkflows.length === 0" class="empty-tab">
          暂无已发布的流程<br>
          <span style="font-size:10px;color:#ccc;">请先发布一个流程</span>
        </div>
        <div
          v-for="wf in publishedWorkflows"
          :key="wf.id"
          class="node-item node-subflow"
          draggable="true"
          @dragstart="onDragStartSubflow($event, 'workflow', wf.id)"
        >
          <span class="node-icon subflow">📦</span>
          <div class="subflow-info">
            <span class="subflow-name">{{ wf.name }}</span>
            <span class="subflow-meta">v{{ wf.version }} · 已发布</span>
          </div>
        </div>
      </div>
    </div>

    <!-- 拖拽调整宽度的手柄 -->
    <div class="resize-handle" @mousedown="startResize"></div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useWorkflowStore } from '../stores/workflow.js'

const store = useWorkflowStore()

const publishedWorkflows = computed(() => store.publishedWorkflows)

const tabs = [
  { id: 'basic', icon: '🔷', label: '基础节点' },
  { id: 'templates', icon: '📦', label: '内置模板' },
  { id: 'workflows', icon: '📦', label: '已发布流程' }
]

const activeTab = ref('basic')
const panelWidth = ref(220)
const isResizing = ref(false)
const startX = ref(0)
const startWidth = ref(220)

const basicNodeTypes = [
  { type: 'start', icon: '●', label: '开始节点' },
  { type: 'end', icon: '◉', label: '结束节点' },
  { type: 'task', icon: '■', label: '任务节点' },
  { type: 'condition', icon: '◆', label: '条件节点' }
]

function onDragStart(event, type) {
  event.dataTransfer.setData('application/vueflow', type)
  event.dataTransfer.effectAllowed = 'move'
}

function onDragStartSubflow(event, sourceType, id) {
  event.dataTransfer.setData('application/vueflow', `__subflow__${sourceType}:${id}`)
  event.dataTransfer.effectAllowed = 'move'
}

// 拖拽调整面板宽度
function startResize(e) {
  isResizing.value = true
  startX.value = e.clientX
  startWidth.value = panelWidth.value
  document.addEventListener('mousemove', onResize)
  document.addEventListener('mouseup', stopResize)
  document.body.style.cursor = 'col-resize'
  document.body.style.userSelect = 'none'
}

function onResize(e) {
  if (!isResizing.value) return
  const delta = e.clientX - startX.value
  const newWidth = Math.max(160, Math.min(400, startWidth.value + delta))
  panelWidth.value = newWidth
}

function stopResize() {
  isResizing.value = false
  document.removeEventListener('mousemove', onResize)
  document.removeEventListener('mouseup', stopResize)
  document.body.style.cursor = ''
  document.body.style.userSelect = ''
}

onMounted(() => {
  store.fetchPublishedWorkflows()
})

onUnmounted(() => {
  document.removeEventListener('mousemove', onResize)
  document.removeEventListener('mouseup', stopResize)
})
</script>

<style scoped>
.node-panel {
  position: relative;
  background: #f8f9fa;
  border-right: 1px solid #ddd;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

/* Tab 栏 */
.panel-tabs {
  display: flex;
  border-bottom: 1px solid #ddd;
  background: #fff;
}

.tab-btn {
  flex: 1;
  padding: 8px 4px;
  border: none;
  background: none;
  cursor: pointer;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  font-size: 11px;
  color: #888;
  transition: all 0.15s;
  border-bottom: 2px solid transparent;
}

.tab-btn:hover {
  background: #f5f5f5;
  color: #333;
}

.tab-btn.active {
  color: #1976d2;
  border-bottom-color: #1976d2;
  background: #f0f7ff;
}

.tab-icon {
  font-size: 16px;
}

.tab-label {
  font-size: 10px;
}

/* 内容区 */
.panel-content {
  flex: 1;
  overflow-y: auto;
  padding: 10px;
}

.tab-content {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.content-hint {
  font-size: 10px;
  color: #aaa;
  padding: 4px 0 8px;
  line-height: 1.4;
}

.empty-tab {
  padding: 20px;
  text-align: center;
  color: #ccc;
  font-size: 12px;
}

/* 节点项 */
.node-item {
  padding: 10px 12px;
  background: white;
  border: 1px solid #ddd;
  border-radius: 6px;
  cursor: grab;
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  user-select: none;
  transition: all 0.1s;
}

.node-item:hover {
  border-color: #1976d2;
  box-shadow: 0 2px 8px rgba(25, 118, 210, 0.15);
}

.node-item:active {
  cursor: grabbing;
}

.node-icon {
  width: 28px;
  height: 28px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  flex-shrink: 0;
  font-size: 12px;
}

.node-icon.start { background: #e3f2fd; color: #1976d2; }
.node-icon.end { background: #f5f5f5; color: #9e9e9e; }
.node-icon.task { background: #e8f5e9; color: #4caf50; }
.node-icon.condition { background: #fff3e0; color: #ff9800; }
.node-icon.subflow { background: #f3e5f5; color: #9c27b0; }

.node-subflow {
  flex-direction: column;
  align-items: flex-start;
  gap: 4px;
  padding: 8px 10px;
}

.subflow-info {
  display: flex;
  flex-direction: column;
  gap: 1px;
  flex: 1;
  min-width: 0;
}

.subflow-name {
  font-size: 12px;
  font-weight: 500;
  color: #333;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.subflow-meta {
  font-size: 10px;
  color: #aaa;
}

/* 拖拽手柄 */
.resize-handle {
  position: absolute;
  right: 0;
  top: 0;
  bottom: 0;
  width: 4px;
  cursor: col-resize;
  background: transparent;
  transition: background 0.15s;
  z-index: 10;
}

.resize-handle:hover {
  background: rgba(25, 118, 210, 0.3);
}
</style>
