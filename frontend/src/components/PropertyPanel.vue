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

      <!-- 开始节点：参数定义 -->
      <template v-if="selectedNodeData.type === 'start'">
        <div class="schema-editor">
          <div class="schema-header">
            <label>参数定义</label>
            <div class="schema-mode-toggle">
              <button :class="['btn', 'btn-sm', schemaMode === 'visual' ? 'primary' : '']" @click="schemaMode = 'visual'">可视化</button>
              <button :class="['btn', 'btn-sm', schemaMode === 'json' ? 'primary' : '']" @click="schemaMode = 'json'">JSON</button>
            </div>
          </div>

          <!-- 可视化模式 -->
          <div v-if="schemaMode === 'visual'" class="schema-visual">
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
                <input
                  type="checkbox"
                  :checked="prop.required"
                  @change="updateSchemaField(idx, 'required', $event.target.checked)"
                />
                必填
              </label>
              <button class="remove-condition" @click="removeSchemaField(idx)">×</button>
            </div>
            <button class="add-condition-btn" @click="addSchemaField">+ 添加字段</button>
          </div>

          <!-- JSON 模式 -->
          <div v-if="schemaMode === 'json'" class="schema-json">
            <textarea
              :value="schemaJsonText"
              @input="onSchemaJsonInput($event.target.value)"
              rows="6"
            ></textarea>
          </div>
        </div>
      </template>

      <!-- 结束节点：返回模式配置 -->
      <template v-if="selectedNodeData.type === 'end'">
        <div class="end-node-config">
          <div class="form-group">
            <label>返回模式</label>
            <select
              :value="endNodeReturnMode"
              @change="updateEndNodeReturnMode($event.target.value)"
            >
              <option value="PASS_THROUGH">透传全部上下文</option>
              <option value="SPECIFIC_FIELD">返回指定字段</option>
            </select>
          </div>
          <div v-if="endNodeReturnMode === 'SPECIFIC_FIELD'" class="form-group">
            <label>字段路径</label>
            <input
              type="text"
              :value="endNodeFieldPath"
              placeholder="如: data.result"
              @input="updateEndNodeFieldPath($event.target.value)"
            />
            <span class="field-hint">使用点号分隔访问嵌套字段，如: user.address.city</span>
          </div>
        </div>
      </template>

      <!-- 任务节点：执行类型配置 -->
      <template v-if="selectedNodeData.type === 'task'">
        <div class="task-execution-config">
          <div class="form-group">
            <label>执行类型</label>
            <select
              :value="taskExecutionType"
              @change="updateTaskExecutionType($event.target.value)"
            >
              <option value="">默认（输出配置）</option>
              <option value="BEAN">Bean 方法调用</option>
              <option value="REST">REST 接口调用</option>
              <option value="MQ">MQ 消息发送</option>
            </select>
          </div>

          <!-- BEAN 配置 -->
          <template v-if="taskExecutionType === 'BEAN'">
            <div class="form-group">
              <label>Bean 名称</label>
              <input
                type="text"
                :value="taskConfig.beanName || ''"
                placeholder="如: myService"
                @input="updateTaskConfig('beanName', $event.target.value)"
              />
            </div>
            <div class="form-group">
              <label>方法名</label>
              <input
                type="text"
                :value="taskConfig.methodName || ''"
                placeholder="如: processData"
                @input="updateTaskConfig('methodName', $event.target.value)"
              />
            </div>
          </template>

          <!-- REST 配置 -->
          <template v-if="taskExecutionType === 'REST'">
            <div class="form-group">
              <label>URL</label>
              <input
                type="text"
                :value="taskConfig.url || ''"
                placeholder="http://api.example.com/process"
                @input="updateTaskConfig('url', $event.target.value)"
              />
            </div>
            <div class="form-group">
              <label>HTTP 方法</label>
              <select
                :value="taskConfig.method || 'POST'"
                @change="updateTaskConfig('method', $event.target.value)"
              >
                <option value="GET">GET</option>
                <option value="POST">POST</option>
                <option value="PUT">PUT</option>
                <option value="DELETE">DELETE</option>
              </select>
            </div>
            <div class="form-group">
              <label>请求体模板 (JSON)</label>
              <textarea
                :value="taskConfig.bodyTemplate || ''"
                placeholder='{"data": "${context.input}"}'
                @input="updateTaskConfig('bodyTemplate', $event.target.value)"
                rows="3"
              ></textarea>
            </div>
          </template>

          <!-- MQ 配置 -->
          <template v-if="taskExecutionType === 'MQ'">
            <div class="form-group">
              <label>队列名称</label>
              <input
                type="text"
                :value="taskConfig.queue || ''"
                placeholder="my.queue"
                @input="updateTaskConfig('queue', $event.target.value)"
              />
            </div>
            <div class="form-group">
              <label>交换机</label>
              <input
                type="text"
                :value="taskConfig.exchange || ''"
                placeholder="my.exchange (可选)"
                @input="updateTaskConfig('exchange', $event.target.value)"
              />
            </div>
            <div class="form-group">
              <label>路由键</label>
              <input
                type="text"
                :value="taskConfig.routingKey || ''"
                placeholder="my.key (使用交换机时必填)"
                @input="updateTaskConfig('routingKey', $event.target.value)"
              />
            </div>
          </template>
        </div>
      </template>

      <!-- 子流程节点：显示内部结构 -->
      <template v-if="selectedNodeData.type === 'subflow'">
        <div class="subflow-preview">
          <h4>📦 子流程引用</h4>
          <div class="subflow-ref-info" v-if="selectedNodeData.data.refWorkflowId">
            <div class="form-group">
              <label>引用流程</label>
              <input :value="'#' + selectedNodeData.data.refWorkflowId + ' ' + (selectedNodeData.data.refWorkflowName || '')" disabled />
            </div>
          </div>
          <!-- 入参映射 -->
          <div class="subflow-mapping" v-if="selectedNodeData.data.refWorkflowId">
            <h4>入参映射</h4>
            <div class="mapping-hint">将父上下文字段映射到子流程入参</div>
            <div v-for="(value, key) in subflowInputMapping" :key="key" class="mapping-row">
              <input :value="key" disabled class="mapping-key" />
              <span class="mapping-arrow">←</span>
              <input
                :value="value"
                placeholder="{{context.fieldName}}"
                @input="updateSubflowMapping(key, $event.target.value)"
                class="mapping-value"
              />
              <button class="remove-condition" @click="removeSubflowMapping(key)">×</button>
            </div>
            <button class="add-condition-btn" @click="addSubflowMapping">+ 添加映射</button>
          </div>
          <!-- 出参配置 -->
          <div class="form-group" style="margin-top:12px;">
            <label>输出到上下文的 Key</label>
            <input
              :value="selectedNodeData.data.outputKey || 'subflowResult'"
              @input="updateSubflowOutputKey($event.target.value)"
              placeholder="subflowResult"
            />
            <span class="field-hint">子流程返回结果将写入父上下文的这个字段</span>
          </div>
        </div>
      </template>
    </template>

    <!-- 连线属性 -->
    <template v-if="selectedEdgeData">
      <h3>连线属性</h3>
      <div class="form-group">
        <label>选择连线</label>
        <select @change="store.selectedEdge = $event.target.value">
          <option value="">-- 选择一条连线 --</option>
          <option
            v-for="edge in store.edges"
            :key="edge.id"
            :value="edge.id"
            :selected="edge.id === selectedEdgeData.id"
          >
            {{ edge.source }} → {{ edge.target }} {{ edge.label ? '(' + edge.label + ')' : '' }}
          </option>
        </select>
      </div>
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

      <!-- 快速选择连线 -->
      <div v-if="store.edges.length > 0" class="quick-edge-select">
        <label>快速选择连线：</label>
        <select @change="store.selectedEdge = $event.target.value" class="edge-select-dropdown">
          <option value="">-- 选择一条连线 --</option>
          <option
            v-for="edge in store.edges"
            :key="edge.id"
            :value="edge.id"
          >
            {{ edge.source }} → {{ edge.target }} {{ edge.label ? '(' + edge.label + ')' : '' }}
          </option>
        </select>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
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

// 开始节点参数 Schema 编辑器
const schemaMode = ref('visual')

const schemaFields = computed(() => {
  const schema = parseInputSchema(selectedNodeData.value)
  if (!schema || !schema.properties) return []
  const required = schema.required || []
  return Object.entries(schema.properties).map(([name, def]) => ({
    name,
    type: def.type || 'string',
    description: def.description || '',
    required: required.includes(name)
  }))
})

const schemaJsonText = computed(() => {
  return selectedNodeData.value?.data?.inputSchema || '{\n  "type": "object",\n  "properties": {}\n}'
})

function parseInputSchema(nodeData) {
  const raw = nodeData?.data?.inputSchema
  if (!raw) return null
  try { return JSON.parse(raw) } catch { return null }
}

function addSchemaField() {
  const schema = parseInputSchema(selectedNodeData.value) || { type: 'object', properties: {}, required: [] }
  if (!schema.properties) schema.properties = {}
  const newName = `field_${Object.keys(schema.properties).length + 1}`
  schema.properties[newName] = { type: 'string', description: '' }
  saveSchema(schema)
}

function removeSchemaField(idx) {
  const schema = parseInputSchema(selectedNodeData.value)
  if (!schema || !schema.properties) return
  const keys = Object.keys(schema.properties)
  if (idx < keys.length) {
    const name = keys[idx]
    delete schema.properties[name]
    if (schema.required) {
      schema.required = schema.required.filter(r => r !== name)
    }
    saveSchema(schema)
  }
}

function updateSchemaField(idx, key, value) {
  const schema = parseInputSchema(selectedNodeData.value)
  if (!schema || !schema.properties) return
  const keys = Object.keys(schema.properties)
  if (idx >= keys.length) return

  const oldName = keys[idx]
  if (key === 'name' && value !== oldName) {
    schema.properties[value] = schema.properties[oldName]
    delete schema.properties[oldName]
    if (schema.required) {
      schema.required = schema.required.map(r => r === oldName ? value : r)
    }
  } else if (key === 'type') {
    schema.properties[oldName].type = value
  } else if (key === 'description') {
    schema.properties[oldName].description = value
  } else if (key === 'required') {
    if (!schema.required) schema.required = []
    if (value && !schema.required.includes(oldName)) {
      schema.required.push(oldName)
    } else if (!value) {
      schema.required = schema.required.filter(r => r !== oldName)
    }
  }
  saveSchema(schema)
}

function onSchemaJsonInput(text) {
  try {
    JSON.parse(text)
    if (selectedNodeData.value) {
      store.updateNodeData(selectedNodeData.value.id, { inputSchema: text })
    }
  } catch { /* ignore invalid JSON while typing */ }
}

function saveSchema(schema) {
  if (selectedNodeData.value) {
    store.updateNodeData(selectedNodeData.value.id, { inputSchema: JSON.stringify(schema, null, 2) })
  }
}

// 结束节点配置
const endNodeReturnMode = computed(() => {
  if (!selectedNodeData.value || selectedNodeData.value.type !== 'end') return 'PASS_THROUGH'
  const config = parseNodeConfig(selectedNodeData.value)
  return config?.returnMode || 'PASS_THROUGH'
})

const endNodeFieldPath = computed(() => {
  if (!selectedNodeData.value || selectedNodeData.value.type !== 'end') return ''
  const config = parseNodeConfig(selectedNodeData.value)
  return config?.returnConfig?.fieldPath || ''
})

function parseNodeConfig(nodeData) {
  const raw = nodeData?.data?.config
  if (!raw) return null
  try { return JSON.parse(raw) } catch { return null }
}

function updateEndNodeReturnMode(value) {
  if (!selectedNodeData.value) return
  const config = parseNodeConfig(selectedNodeData.value) || {}
  config.returnMode = value
  if (value === 'PASS_THROUGH') {
    config.returnConfig = null
  } else {
    config.returnConfig = config.returnConfig || { fieldPath: '' }
  }
  store.updateNodeData(selectedNodeData.value.id, { config: JSON.stringify(config, null, 2) })
}

function updateEndNodeFieldPath(value) {
  if (!selectedNodeData.value) return
  const config = parseNodeConfig(selectedNodeData.value) || {}
  config.returnMode = 'SPECIFIC_FIELD'
  config.returnConfig = config.returnConfig || {}
  config.returnConfig.fieldPath = value
  store.updateNodeData(selectedNodeData.value.id, { config: JSON.stringify(config, null, 2) })
}

// 任务节点配置
const taskExecutionType = computed(() => {
  if (!selectedNodeData.value || selectedNodeData.value.type !== 'task') return ''
  const config = parseNodeConfig(selectedNodeData.value)
  return config?.executionType || ''
})

const taskConfig = computed(() => {
  if (!selectedNodeData.value || selectedNodeData.value.type !== 'task') return {}
  const config = parseNodeConfig(selectedNodeData.value)
  return config?.executionConfig || {}
})

function updateTaskExecutionType(value) {
  if (!selectedNodeData.value) return
  const config = parseNodeConfig(selectedNodeData.value) || {}
  config.executionType = value || null
  if (value) {
    config.executionConfig = config.executionConfig || {}
  } else {
    config.executionConfig = null
  }
  store.updateNodeData(selectedNodeData.value.id, { config: JSON.stringify(config, null, 2) })
}

function updateTaskConfig(key, value) {
  if (!selectedNodeData.value) return
  const config = parseNodeConfig(selectedNodeData.value) || {}
  config.executionType = config.executionType || 'BEAN'
  config.executionConfig = config.executionConfig || {}
  config.executionConfig[key] = value
  store.updateNodeData(selectedNodeData.value.id, { config: JSON.stringify(config, null, 2) })
}

// 子流程节点映射
const subflowInputMapping = computed(() => {
  if (!selectedNodeData.value || selectedNodeData.value.type !== 'subflow') return {}
  return selectedNodeData.value.data.inputMapping || {}
})

function updateSubflowMapping(key, value) {
  if (!selectedNodeData.value) return
  const mapping = { ...(selectedNodeData.value.data.inputMapping || {}) }
  mapping[key] = value
  store.updateNodeData(selectedNodeData.value.id, { inputMapping: mapping })
}

function removeSubflowMapping(key) {
  if (!selectedNodeData.value) return
  const mapping = { ...(selectedNodeData.value.data.inputMapping || {}) }
  delete mapping[key]
  store.updateNodeData(selectedNodeData.value.id, { inputMapping: mapping })
}

function addSubflowMapping() {
  if (!selectedNodeData.value) return
  const mapping = { ...(selectedNodeData.value.data.inputMapping || {}) }
  const newKey = `param_${Object.keys(mapping).length + 1}`
  mapping[newKey] = ''
  store.updateNodeData(selectedNodeData.value.id, { inputMapping: mapping })
}

function updateSubflowOutputKey(value) {
  if (!selectedNodeData.value) return
  store.updateNodeData(selectedNodeData.value.id, { outputKey: value })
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

.schema-editor {
  margin-top: 16px;
  border-top: 1px solid #eee;
  padding-top: 12px;
}

.schema-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 10px;
}

.schema-header label {
  font-size: 12px;
  color: #888;
}

.schema-mode-toggle {
  display: flex;
  gap: 4px;
}

.btn-sm {
  padding: 2px 8px;
  font-size: 11px;
}

.schema-field-row {
  display: flex;
  gap: 4px;
  margin-bottom: 6px;
  align-items: center;
}

.schema-field-row input {
  flex: 1;
  padding: 5px 8px;
  border: 1px solid #ddd;
  border-radius: 4px;
  font-size: 12px;
}

.schema-field-row select {
  width: 80px;
  padding: 5px;
  border: 1px solid #ddd;
  border-radius: 4px;
  font-size: 12px;
}

.required-check {
  display: flex;
  align-items: center;
  gap: 2px;
  font-size: 11px;
  white-space: nowrap;
}

.required-check input[type="checkbox"] {
  width: auto;
}

.schema-json textarea {
  width: 100%;
  min-height: 120px;
  padding: 8px;
  border: 1px solid #ddd;
  border-radius: 4px;
  font-family: 'Consolas', monospace;
  font-size: 12px;
  resize: vertical;
}

.end-node-config {
  margin-top: 16px;
  border-top: 1px solid #eee;
  padding-top: 12px;
}

.field-hint {
  display: block;
  font-size: 11px;
  color: #999;
  margin-top: 4px;
}

.task-execution-config {
  margin-top: 16px;
  border-top: 1px solid #eee;
  padding-top: 12px;
}

.task-execution-config textarea {
  min-height: 80px;
  font-family: 'Consolas', monospace;
  font-size: 12px;
}

.quick-edge-select {
  margin-top: 20px;
  padding: 12px;
  background: #f9f9f9;
  border-radius: 6px;
  border: 1px solid #e0e0e0;
}

.quick-edge-select label {
  display: block;
  font-size: 12px;
  color: #666;
  margin-bottom: 8px;
}

.edge-select-dropdown {
  width: 100%;
  padding: 8px;
  border: 1px solid #ddd;
  border-radius: 4px;
  font-size: 12px;
  background: white;
  cursor: pointer;
}

.edge-select-dropdown:hover {
  border-color: #2196f3;
}

.subflow-ref-info {
  margin-bottom: 12px;
}

.subflow-mapping {
  margin-top: 12px;
  border-top: 1px solid #eee;
  padding-top: 12px;
}

.mapping-hint {
  font-size: 11px;
  color: #999;
  margin-bottom: 8px;
}

.mapping-row {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-bottom: 6px;
}

.mapping-key {
  width: 80px !important;
  font-size: 12px;
}

.mapping-arrow {
  color: #999;
  font-size: 14px;
}

.mapping-value {
  flex: 1;
  font-size: 12px;
}
</style>
