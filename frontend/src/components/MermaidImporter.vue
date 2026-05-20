<template>
  <div class="mermaid-modal-overlay" @click.self="emit('close')">
    <div class="mermaid-modal">
      <div class="modal-header">
        <h3>Mermaid 导入</h3>
        <button class="btn-close" @click="emit('close')">×</button>
      </div>

      <!-- 示例选择 -->
      <div class="example-section">
        <div class="example-tabs">
          <button
            :class="['tab-btn', { active: activeTab === 'examples' }]"
            @click="activeTab = 'examples'"
          >
            常用示例
          </button>
          <button
            :class="['tab-btn', { active: activeTab === 'templates' }]"
            @click="activeTab = 'templates'"
          >
            从模板加载
          </button>
        </div>

        <!-- 常用示例列表 -->
        <div v-if="activeTab === 'examples'" class="example-list">
          <div
            v-for="example in mermaidExamples"
            :key="example.id"
            class="example-card"
            @click="loadExample(example)"
          >
            <div class="example-name">{{ example.name }}</div>
            <div class="example-desc">{{ example.description }}</div>
          </div>
        </div>

        <!-- 模板列表 -->
        <div v-if="activeTab === 'templates'" class="example-list">
          <div
            v-for="tmpl in store.getTemplates()"
            :key="tmpl.id"
            class="example-card"
            @click="loadTemplateAsMermaid(tmpl)"
          >
            <div class="example-name">📋 {{ tmpl.name }}</div>
            <div class="example-desc">{{ tmpl.description }}</div>
          </div>
          <div v-if="!store.getTemplates().length" class="empty-tip">暂无可用模板</div>
        </div>
      </div>

      <div class="divider">
        <span>或手动输入</span>
      </div>

      <!-- 手动输入区 -->
      <textarea
        v-model="mermaidSource"
        placeholder="输入 Mermaid 语法..."
        rows="8"
      ></textarea>

      <div class="actions">
        <button class="btn" @click="emit('close')">取消</button>
        <button
          class="btn primary"
          @click="parseAndImport"
          :disabled="!mermaidSource.trim()"
        >
          导入
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useWorkflowStore } from '../stores/workflow.js'
import api from '../api/index.js'

const store = useWorkflowStore()
const emit = defineEmits(['close'])

const mermaidSource = ref('')
const activeTab = ref('examples')

// 常用 Mermaid 示例
const mermaidExamples = [
  {
    id: 'simple-yes-no',
    name: '简单是/否分支',
    description: '最基础的判断：条件为是走一条路，为否走另一条路',
    code: `flowchart TD
    A([开始]) --> B{条件判断}
    B -->|是| C[执行任务A]
    B -->|否| D[执行任务B]
    C --> E([结束])
    D --> E`
  },
  {
    id: 'score-grade',
    name: '成绩评级',
    description: '根据分数判断等级：优秀(≥80)、良好(≥60)、不及格(<60)',
    code: `flowchart TD
    A([开始]) --> B{分数 ≥ 80?}
    B -->|是| C[优秀]
    B -->|否| D{分数 ≥ 60?}
    D -->|是| E[良好]
    D -->|否| F[不及格]
    C --> G([结束])
    E --> G
    F --> G`
  },
  {
    id: 'approval-flow',
    name: '审批流程',
    description: '提交申请后审批，通过则执行，拒绝则驳回',
    code: `flowchart TD
    A([开始]) --> B[提交申请]
    B --> C{审批通过?}
    C -->|通过| D[执行操作]
    C -->|拒绝| E[驳回申请]
    D --> F([结束])
    E --> F`
  },
  {
    id: 'multi-condition',
    name: '多条件组合',
    description: '多个条件分支，处理不同业务场景',
    code: `flowchart TD
    A([开始]) --> B{用户类型}
    B -->|VIP| C[VIP专属服务]
    B -->|普通| D{消费金额>1000?}
    D -->|是| E[赠送优惠券]
    D -->|否| F[标准服务]
    C --> G([结束])
    E --> G
    F --> G`
  },
  {
    id: 'order-process',
    name: '订单处理流程',
    description: '电商订单：检查库存→支付→发货',
    code: `flowchart TD
    A([开始]) --> B{库存充足?}
    B -->|否| C[缺货通知]
    B -->|是| D[发起支付]
    D --> E{支付成功?}
    E -->|否| F[支付失败提醒]
    E -->|是| G[安排发货]
    G --> H([结束])
    C --> H
    F --> H`
  },
  {
    id: 'login-auth',
    name: '登录认证',
    description: '用户登录：验证账号→验证密码→登录成功',
    code: `flowchart TD
    A([开始]) --> B[输入账号密码]
    B --> C{账号存在?}
    C -->|否| D[账号不存在]
    C -->|是| E{密码正确?}
    E -->|否| F[密码错误]
    E -->|是| G[登录成功]
    G --> H([结束])
    D --> H
    F --> H`
  },
  {
    id: 'parallel-merge',
    name: '并行任务合并',
    description: '多个任务并行执行，全部完成后汇总',
    code: `flowchart TD
    A([开始]) --> B[任务分发]
    B --> C[任务A]
    B --> D[任务B]
    B --> E[任务C]
    C --> F{全部完成?}
    D --> F
    E --> F
    F -->|是| G[汇总结果]
    G --> H([结束])`
  },
  {
    id: 'retry-mechanism',
    name: '重试机制',
    description: '执行失败时自动重试，最多3次',
    code: `flowchart TD
    A([开始]) --> B[执行任务]
    B --> C{执行成功?}
    C -->|是| D[返回结果]
    C -->|否| E{重试次数<3?}
    E -->|是| B
    E -->|否| F[标记失败]
    D --> G([结束])
    F --> G`
  },
  {
    id: 'age-check',
    name: '年龄分段',
    description: '根据年龄返回不同内容：儿童/青少年/成人/老年',
    code: `flowchart TD
    A([开始]) --> B{年龄 < 12?}
    B -->|是| C[儿童内容]
    B -->|否| D{年龄 < 18?}
    D -->|是| E[青少年内容]
    D -->|否| F{年龄 < 60?}
    F -->|是| G[成人内容]
    F -->|否| H[老年内容]
    C --> I([结束])
    E --> I
    G --> I
    H --> I`
  },
  {
    id: 'http-status',
    name: 'HTTP 状态码处理',
    description: '根据返回状态码执行不同处理逻辑',
    code: `flowchart TD
    A([开始]) --> B[发送请求]
    B --> C{状态码}
    C -->|200| D[处理响应数据]
    C -->|401| E[重新登录]
    C -->|404| F[资源不存在]
    C -->|500| G[服务器错误]
    D --> H([结束])
    E --> H
    F --> H
    G --> H`
  },
  {
    id: 'data-pipeline',
    name: '数据处理管道',
    description: '数据采集→清洗→转换→存储',
    code: `flowchart TD
    A([开始]) --> B[数据采集]
    B --> C{数据有效?}
    C -->|否| D[丢弃数据]
    C -->|是| E[数据清洗]
    E --> F[数据转换]
    F --> G[数据存储]
    G --> H([结束])
    D --> H`
  },
  {
    id: 'nested-condition',
    name: '嵌套条件判断',
    description: '多层嵌套条件，模拟复杂业务规则',
    code: `flowchart TD
    A([开始]) --> B{是否登录?}
    B -->|否| C[跳转登录]
    B -->|是| D{是否有权限?}
    D -->|否| E[无权限提示]
    D -->|是| F{数据是否存在?}
    F -->|否| G[创建新数据]
    F -->|是| H[编辑数据]
    G --> I([结束])
    H --> I
    C --> I
    E --> I`
  }
]

function loadExample(example) {
  mermaidSource.value = example.code
}

function loadTemplateAsMermaid(tmpl) {
  // 将模板的 nodes/edges 转换为 Mermaid 语法
  const lines = ['flowchart TD']

  // 先收集所有边，按 source 分组
  const outgoingMap = {}
  tmpl.edges.forEach(e => {
    if (!outgoingMap[e.source]) outgoingMap[e.source] = []
    outgoingMap[e.source].push(e)
  })

  // 生成节点定义和边定义
  const nodeDefLines = []
  const edgeLines = []

  tmpl.nodes.forEach(node => {
    const label = node.data.label || node.id
    let def
    switch (node.type) {
      case 'start':
        def = `${node.id}([${label}])`
        break
      case 'end':
        def = `${node.id}([${label}])`
        break
      case 'condition':
        def = `${node.id}{${label}}`
        break
      default:
        def = `${node.id}[${label}]`
    }
    nodeDefLines.push(`    ${def}`)

    // 出边
    const outEdges = outgoingMap[node.id] || []
    outEdges.forEach(edge => {
      const targetNode = tmpl.nodes.find(n => n.id === edge.target)
      const targetLabel = targetNode ? (targetNode.data.label || targetNode.id) : edge.target
      const targetDef = getNodeRef(targetNode, targetLabel)
      if (edge.label) {
        edgeLines.push(`    ${node.id} -->|${edge.label}| ${targetDef}`)
      } else {
        edgeLines.push(`    ${node.id} --> ${targetDef}`)
      }
    })
  })

  lines.push(...nodeDefLines)
  lines.push(...edgeLines)

  mermaidSource.value = lines.join('\n')
}

function getNodeRef(node, label) {
  if (!node) return label
  switch (node.type) {
    case 'start':
    case 'end':
      return `${node.id}([${label}])`
    case 'condition':
      return `${node.id}{${label}}`
    default:
      return `${node.id}[${label}]`
  }
}

async function parseAndImport() {
  try {
    const res = await api.parseMermaid(mermaidSource.value)
    store.loadMermaidGraph(res.data)
    emit('close')
  } catch (err) {
    alert('Mermaid 解析失败: ' + (err.response?.data?.message || err.message))
  }
}
</script>

<style scoped>
.modal-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
}

.modal-header h3 {
  margin: 0;
}

.btn-close {
  background: none;
  border: none;
  font-size: 22px;
  cursor: pointer;
  color: #999;
  padding: 0 4px;
  line-height: 1;
}

.btn-close:hover {
  color: #333;
}

.example-section {
  margin-bottom: 16px;
}

.example-tabs {
  display: flex;
  gap: 4px;
  margin-bottom: 12px;
}

.tab-btn {
  padding: 6px 14px;
  border: 1px solid #ddd;
  border-radius: 4px;
  background: white;
  cursor: pointer;
  font-size: 13px;
  transition: all 0.15s;
}

.tab-btn:hover {
  background: #f5f5f5;
}

.tab-btn.active {
  background: #1976d2;
  color: white;
  border-color: #1976d2;
}

.example-list {
  max-height: 200px;
  overflow-y: auto;
  border: 1px solid #eee;
  border-radius: 6px;
}

.example-card {
  padding: 10px 12px;
  border-bottom: 1px solid #f0f0f0;
  cursor: pointer;
  transition: background 0.1s;
}

.example-card:last-child {
  border-bottom: none;
}

.example-card:hover {
  background: #f5f5f5;
}

.example-name {
  font-size: 13px;
  font-weight: 600;
  color: #333;
  margin-bottom: 2px;
}

.example-desc {
  font-size: 12px;
  color: #888;
}

.divider {
  display: flex;
  align-items: center;
  margin: 16px 0;
  color: #ccc;
  font-size: 12px;
}

.divider::before,
.divider::after {
  content: '';
  flex: 1;
  height: 1px;
  background: #eee;
}

.divider span {
  padding: 0 12px;
}

.empty-tip {
  padding: 20px;
  text-align: center;
  color: #999;
  font-size: 13px;
}
</style>
