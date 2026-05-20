<template>
  <div class="property-panel" v-if="store.selectedNode || store.selectedEdge">
    <!-- 节点属性 -->
    <template v-if="selectedNodeData">
      <h3>节点属性</h3>
      <div class="form-group">
        <label>节点 ID</label>
        <input :value="selectedNodeData.id" disabled />
      </div>
      <div class="form-group">
        <label>类型</label>
        <input :value="selectedNodeData.type" disabled />
      </div>
      <div class="form-group">
        <label>名称</label>
        <input
          :value="selectedNodeData.data.label"
          @input="updateLabel($event.target.value)"
        />
      </div>
      <div class="form-group">
        <label>描述</label>
        <textarea
          :value="selectedNodeData.data.description"
          @input="updateDescription($event.target.value)"
        ></textarea>
      </div>

      <!-- 子流程节点：显示内部结构 -->
      <template v-if="selectedNodeData.type === 'subflow'">
        <div class="subflow-preview">
          <h4>📦 子流程结构</h4>
          <div class="subflow-nodes-list">
            <div
              v-for="child in selectedNodeData.data.subflowNodes"
              :key="child.id"
              class="child-node-item"
            >
              <span class="child-node-icon" :class="child.type">{{ typeIcon(child.type) }}</span>
              <span class="child-node-label">{{ child.data.label }}</span>
              <span class="child-node-type">{{ child.type }}</span>
            </div>
          </div>
          <div class="subflow-edges-count">
            共 {{ selectedNodeData.data.subflowNodes.length }} 节点 · {{ selectedNodeData.data.subflowEdges.length }} 连线
          </div>
        </div>
      </template>
    </template>

    <!-- 连线属性 -->
    <template v-if="selectedEdgeData">
      <h3>连线属性</h3>
      <div class="form-group">
        <label>连线 ID</label>
        <input :value="selectedEdgeData.id" disabled />
      </div>
      <div class="form-group">
        <label>标签</label>
        <input
          :value="selectedEdgeData.label"
          @input="store.updateEdgeLabel(selectedEdgeData.id, $event.target.value)"
        />
      </div>
      <div class="form-group">
        <label>
          <input
            type="checkbox"
            :checked="selectedEdgeData.data?.isDefault"
            @change="store.updateEdgeData(selectedEdgeData.id, { isDefault: $event.target.checked })"
          />
          默认出边
        </label>
      </div>
      <div class="form-group">
        <label>规则类型</label>
        <select
          :value="selectedEdgeData.data?.ruleType || 'EXPRESSION'"
          @change="store.updateEdgeData(selectedEdgeData.id, { ruleType: $event.target.value })"
        >
          <option value="EXPRESSION">条件表达式</option>
          <option value="REGEX">正则表达式</option>
          <option value="HTTP">HTTP 调用</option>
          <option value="METHOD">内部方法</option>
        </select>
      </div>
      <!-- 条件表达式编辑器 -->
      <ConditionEditor
        v-if="!['REGEX','HTTP','METHOD'].includes(selectedEdgeData.data?.ruleType)"
        :condition-group="selectedEdgeData.data?.conditionGroup || { logic: 'AND', conditions: [] }"
        @update="store.updateEdgeData(selectedEdgeData.id, { conditionGroup: $event })"
      />
      <!-- REGEX 编辑器 -->
      <div v-if="selectedEdgeData.data?.ruleType === 'REGEX'" class="regex-editor">
        <div class="form-group">
          <label>字段名</label>
          <input
            :value="regexConfig.field"
            placeholder="如：email"
            @input="updateRegexConfig('field', $event.target.value)"
          />
        </div>
        <div class="form-group">
          <label>正则表达式</label>
          <input
            :value="regexConfig.pattern"
            placeholder="如：^[\w]+@[\w]+\.[\w]+$"
            @input="updateRegexConfig('pattern', $event.target.value)"
          />
        </div>
        <div class="form-group">
          <label>标志位</label>
          <div class="regex-flags">
            <label class="flag-option"><input type="checkbox" :checked="regexConfig.flags?.includes('i')" @change="toggleRegexFlag('i')" /> i 忽略大小写</label>
            <label class="flag-option"><input type="checkbox" :checked="regexConfig.flags?.includes('m')" @change="toggleRegexFlag('m')" /> m 多行</label>
            <label class="flag-option"><input type="checkbox" :checked="regexConfig.flags?.includes('s')" @change="toggleRegexFlag('s')" /> s dotall</label>
          </div>
        </div>
      </div>
      <!-- HTTP 配置 -->
      <div v-if="selectedEdgeData.data?.ruleType === 'HTTP'" class="http-editor">
        <div class="form-group">
          <label>URL</label>
          <input
            :value="httpConfig.url"
            placeholder="http://example.com/api/evaluate"
            @input="updateHttpConfig('url', $event.target.value)"
          />
        </div>
        <div class="form-group">
          <label>超时(ms)</label>
          <input
            type="number"
            :value="httpConfig.timeout || 5000"
            @input="updateHttpConfig('timeout', parseInt($event.target.value))"
          />
        </div>
      </div>
      <!-- METHOD 配置 -->
      <div v-if="selectedEdgeData.data?.ruleType === 'METHOD'" class="method-editor">
        <div class="form-group">
          <label>Bean 名称</label>
          <input
            :value="methodConfig.bean"
            placeholder="myRuleService"
            @input="updateMethodConfig('bean', $event.target.value)"
          />
        </div>
        <div class="form-group">
          <label>方法名</label>
          <input
            :value="methodConfig.method"
            placeholder="evaluate"
            @input="updateMethodConfig('method', $event.target.value)"
          />
        </div>
      </div>
    </template>
  </div>

  <!-- 未选中时显示提示 -->
  <div v-else class="property-panel">
    <div class="empty-panel">
      <div class="empty-icon">👈</div>
      <p>点击节点或连线查看属性</p>
      <p class="empty-sub">拖拽左侧面板的节点到画布开始创建流程</p>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useWorkflowStore } from '../stores/workflow.js'
import ConditionEditor from './ConditionEditor.vue'

const store = useWorkflowStore()

const selectedNodeData = computed(() => {
  if (!store.selectedNode) return null
  return store.nodes.find(n => n.id === store.selectedNode)
})

const selectedEdgeData = computed(() => {
  if (!store.selectedEdge) return null
  return store.edges.find(e => e.id === store.selectedEdge)
})

function typeIcon(type) {
  const icons = { start: '●', end: '◉', task: '■', condition: '◆', subflow: '📦' }
  return icons[type] || '□'
}

function updateLabel(value) {
  if (selectedNodeData.value) {
    store.updateNodeData(selectedNodeData.value.id, { label: value })
  }
}

function updateDescription(value) {
  if (selectedNodeData.value) {
    store.updateNodeData(selectedNodeData.value.id, { description: value })
  }
}

// 规则配置解析
const regexConfig = computed(() => {
  const cfg = selectedEdgeData.value?.data?.ruleConfig
  if (!cfg || selectedEdgeData.value?.data?.ruleType !== 'REGEX') return { field: '', pattern: '', flags: '' }
  try { return JSON.parse(cfg) } catch { return { field: '', pattern: '', flags: '' } }
})

const httpConfig = computed(() => {
  const cfg = selectedEdgeData.value?.data?.ruleConfig
  if (!cfg || selectedEdgeData.value?.data?.ruleType !== 'HTTP') return { url: '', timeout: 5000 }
  try { return JSON.parse(cfg) } catch { return { url: '', timeout: 5000 } }
})

const methodConfig = computed(() => {
  const cfg = selectedEdgeData.value?.data?.ruleConfig
  if (!cfg || selectedEdgeData.value?.data?.ruleType !== 'METHOD') return { bean: '', method: '' }
  try { return JSON.parse(cfg) } catch { return { bean: '', method: '' } }
})

function updateRegexConfig(key, value) {
  const current = { ...regexConfig.value, [key]: value }
  store.updateEdgeData(selectedEdgeData.value.id, { ruleConfig: JSON.stringify(current) })
}

function toggleRegexFlag(flag) {
  let flags = regexConfig.value.flags || ''
  if (flags.includes(flag)) {
    flags = flags.replace(flag, '')
  } else {
    flags += flag
  }
  updateRegexConfig('flags', flags)
}

function updateHttpConfig(key, value) {
  const current = { ...httpConfig.value, [key]: value }
  store.updateEdgeData(selectedEdgeData.value.id, { ruleConfig: JSON.stringify(current) })
}

function updateMethodConfig(key, value) {
  const current = { ...methodConfig.value, [key]: value }
  store.updateEdgeData(selectedEdgeData.value.id, { ruleConfig: JSON.stringify(current) })
}
</script>

<style scoped>
.subflow-preview {
  margin-top: 16px;
  border-top: 1px solid #eee;
  padding-top: 12px;
}

.subflow-preview h4 {
  font-size: 13px;
  color: #666;
  margin-bottom: 10px;
}

.subflow-nodes-list {
  border: 1px solid #eee;
  border-radius: 6px;
  max-height: 200px;
  overflow-y: auto;
}

.child-node-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 10px;
  border-bottom: 1px solid #f5f5f5;
  font-size: 12px;
}

.child-node-item:last-child {
  border-bottom: none;
}

.child-node-icon {
  width: 20px;
  height: 20px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  font-size: 10px;
  flex-shrink: 0;
}

.child-node-icon.start { background: #e8f5e9; color: #4caf50; }
.child-node-icon.end { background: #fce4ec; color: #e91e63; }
.child-node-icon.task { background: #e3f2fd; color: #2196f3; }
.child-node-icon.condition { background: #fff3e0; color: #ff9800; }
.child-node-icon.subflow { background: #f3e5f5; color: #9c27b0; }

.child-node-label {
  flex: 1;
  color: #333;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.child-node-type {
  font-size: 10px;
  color: #aaa;
  text-transform: uppercase;
}

.subflow-edges-count {
  margin-top: 8px;
  font-size: 11px;
  color: #aaa;
  text-align: center;
}

.empty-panel {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 100%;
  color: #ccc;
  text-align: center;
  padding: 40px 20px;
}

.empty-icon {
  font-size: 32px;
  margin-bottom: 12px;
}

.empty-panel p {
  font-size: 14px;
  margin-bottom: 4px;
}

.empty-sub {
  font-size: 12px !important;
  color: #ddd;
}
</style>
