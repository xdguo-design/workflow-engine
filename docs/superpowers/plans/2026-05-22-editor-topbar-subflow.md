# 编辑器顶栏重构 + 发布机制 + 子流程引用 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 重构编辑器顶栏布局、新增工作流发布机制、实现引用式子流程节点拖拽和执行。

**Architecture:** 后端新增 publish/unpublish API + 引用式子流程执行引擎；前端重构顶栏分组、左侧面板改为加载已发布工作流、子流程节点改为引用模式。

**Tech Stack:** Spring Boot 3.3, Vue 3, Pinia, VueFlow, SQLite

---

### Task 1: 后端 — WorkflowDefinition 新增 publishTime 字段和 PUBLISHED 状态

**Files:**
- Modify: `src/main/java/com/workflow/entity/WorkflowDefinition.java`
- Modify: `src/main/java/com/workflow/repository/WorkflowDefinitionRepository.java`

- [ ] **Step 1: 给 WorkflowDefinition 添加 publishTime 字段**

在 `WorkflowDefinition.java` 的 `updateTime` 字段后面添加：

```java
private LocalDateTime publishTime;
```

- [ ] **Step 2: 在 Repository 添加查询已发布工作流的方法**

在 `WorkflowDefinitionRepository.java` 中添加：

```java
Page<WorkflowDefinition> findByStatus(String status, Pageable pageable);
List<WorkflowDefinition> findByStatus(String status);
```

完整文件变为：

```java
package com.workflow.repository;

import com.workflow.entity.WorkflowDefinition;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WorkflowDefinitionRepository extends JpaRepository<WorkflowDefinition, Long> {
    Page<WorkflowDefinition> findByStatusNot(String status, Pageable pageable);
    Page<WorkflowDefinition> findByStatusNotAndNameContainingIgnoreCase(String status, String name, Pageable pageable);
    Page<WorkflowDefinition> findByStatus(String status, Pageable pageable);
    List<WorkflowDefinition> findByStatus(String status);
}
```

- [ ] **Step 3: 给 WorkflowResponse DTO 添加 publishTime 字段**

在 `WorkflowResponse.java` 的 `updateTime` 后添加：

```java
private LocalDateTime publishTime;
```

- [ ] **Step 4: 更新 WorkflowService.toResponse 方法映射 publishTime**

在 `WorkflowService.java` 的 `toResponse` 方法中，`resp.setUpdateTime(...)` 后添加：

```java
resp.setPublishTime(def.getPublishTime());
```

同样在 `toResponseBrief` 方法中添加：

```java
resp.setPublishTime(def.getPublishTime());
```

- [ ] **Step 5: 验证后端编译通过**

Run: `cd D:/WorkSpace/ws/workflow-engine && mvn compile -q`
Expected: BUILD SUCCESS

- [ ] **Step 6: 提交**

```bash
cd D:/WorkSpace/ws/workflow-engine
git add src/main/java/com/workflow/entity/WorkflowDefinition.java src/main/java/com/workflow/repository/WorkflowDefinitionRepository.java src/main/java/com/workflow/dto/WorkflowResponse.java src/main/java/com/workflow/service/WorkflowService.java
git commit -m "feat: add publishTime field and PUBLISHED status support"
```

---

### Task 2: 后端 — 发布/取消发布 API

**Files:**
- Modify: `src/main/java/com/workflow/service/WorkflowService.java`
- Modify: `src/main/java/com/workflow/controller/WorkflowController.java`

- [ ] **Step 1: 在 WorkflowService 中添加发布和取消发布方法**

在 `WorkflowService.java` 的 `deleteWorkflow` 方法后添加：

```java
@Transactional
public WorkflowResponse publishWorkflow(Long id) {
    WorkflowDefinition def = workflowRepo.findById(id)
            .orElseThrow(() -> new RuntimeException("Workflow not found: " + id));

    if ("PUBLISHED".equals(def.getStatus())) {
        throw new RuntimeException("Workflow is already published");
    }

    // 校验：必须有 START 和 END 节点
    List<NodeDefinition> nodes = nodeRepo.findByWorkflowId(id);
    boolean hasStart = nodes.stream().anyMatch(n -> "START".equals(n.getNodeType()));
    boolean hasEnd = nodes.stream().anyMatch(n -> "END".equals(n.getNodeType()));
    if (!hasStart || !hasEnd) {
        throw new RuntimeException("Workflow must have at least one START and one END node");
    }

    def.setStatus("PUBLISHED");
    def.setPublishTime(LocalDateTime.now());
    def = workflowRepo.save(def);
    return toResponseBrief(def);
}

@Transactional
public WorkflowResponse unpublishWorkflow(Long id) {
    WorkflowDefinition def = workflowRepo.findById(id)
            .orElseThrow(() -> new RuntimeException("Workflow not found: " + id));

    if (!"PUBLISHED".equals(def.getStatus())) {
        throw new RuntimeException("Workflow is not published");
    }

    def.setStatus("DRAFT");
    def.setPublishTime(null);
    def = workflowRepo.save(def);
    return toResponseBrief(def);
}

public List<WorkflowResponse> listPublishedWorkflows() {
    return workflowRepo.findByStatus("PUBLISHED").stream()
            .map(this::toResponseBrief)
            .collect(Collectors.toList());
}
```

- [ ] **Step 2: 更新 updateWorkflow 方法，禁止修改已发布的工作流**

在 `WorkflowService.updateWorkflow` 方法的 `orElseThrow` 之后添加：

```java
if ("PUBLISHED".equals(def.getStatus())) {
    throw new RuntimeException("Cannot modify a published workflow. Unpublish it first.");
}
```

- [ ] **Step 3: 在 WorkflowController 中添加三个端点**

在 `WorkflowController.java` 的 `delete` 方法后添加：

```java
@PostMapping("/{id}/publish")
public ResponseEntity<WorkflowResponse> publish(@PathVariable Long id) {
    return ResponseEntity.ok(workflowService.publishWorkflow(id));
}

@PostMapping("/{id}/unpublish")
public ResponseEntity<WorkflowResponse> unpublish(@PathVariable Long id) {
    return ResponseEntity.ok(workflowService.unpublishWorkflow(id));
}

@GetMapping("/published")
public ResponseEntity<java.util.List<WorkflowResponse>> listPublished() {
    return ResponseEntity.ok(workflowService.listPublishedWorkflows());
}
```

- [ ] **Step 4: 验证编译通过**

Run: `cd D:/WorkSpace/ws/workflow-engine && mvn compile -q`
Expected: BUILD SUCCESS

- [ ] **Step 5: 提交**

```bash
cd D:/WorkSpace/ws/workflow-engine
git add src/main/java/com/workflow/service/WorkflowService.java src/main/java/com/workflow/controller/WorkflowController.java
git commit -m "feat: add publish/unpublish API endpoints"
```

---

### Task 3: 后端 — 子流程节点执行引擎

**Files:**
- Modify: `src/main/java/com/workflow/service/WorkflowEngine.java`

- [ ] **Step 1: 在 WorkflowEngine.execute 的 while 循环中添加 SUBFLOW 节点处理**

在 `WorkflowEngine.java` 的 `// TASK 节点：执行任务` 块（约第 138 行）之前，添加子流程节点处理：

```java
// SUBFLOW 节点：执行引用的子流程
if ("SUBFLOW".equals(currentNode.getNodeType())) {
    processSubflowNode(currentNode, executionContext);
    step.setOutputContext(toJsonSafe(executionContext));
}
```

- [ ] **Step 2: 在 WorkflowEngine 中添加 processSubflowNode 方法**

在 `processTaskNode` 方法之前添加：

```java
private void processSubflowNode(NodeDefinition node, Map<String, Object> context) {
    if (node.getConfig() == null || node.getConfig().isBlank()) {
        log.warn("Subflow node {} has no config, skipping", node.getNodeId());
        return;
    }
    try {
        Map<String, Object> config = objectMapper.readValue(node.getConfig(), new TypeReference<>() {});

        Long refWorkflowId = config.get("refWorkflowId") != null
                ? ((Number) config.get("refWorkflowId")).longValue()
                : null;
        if (refWorkflowId == null) {
            log.warn("Subflow node {} has no refWorkflowId", node.getNodeId());
            return;
        }

        // 加载被引用的已发布工作流
        WorkflowDefinition refWorkflow = workflowRepo.findById(refWorkflowId)
                .orElseThrow(() -> new RuntimeException("Referenced workflow not found: " + refWorkflowId));

        if (!"PUBLISHED".equals(refWorkflow.getStatus())) {
            throw new RuntimeException("Referenced workflow " + refWorkflowId + " is not published");
        }

        // 入参映射
        @SuppressWarnings("unchecked")
        Map<String, Object> inputMapping = (Map<String, Object>) config.get("inputMapping");
        Map<String, Object> subflowContext = new HashMap<>();
        if (inputMapping != null) {
            for (Map.Entry<String, Object> entry : inputMapping.entrySet()) {
                String targetField = entry.getKey();
                Object mappingValue = entry.getValue();
                if (mappingValue instanceof String) {
                    String strVal = (String) mappingValue;
                    // 支持 {{context.fieldName}} 模板语法
                    if (strVal.startsWith("{{context.") && strVal.endsWith("}}")) {
                        String fieldName = strVal.substring(11, strVal.length() - 2);
                        subflowContext.put(targetField, getFieldValueByPath(context, fieldName));
                    } else {
                        subflowContext.put(targetField, strVal);
                    }
                } else {
                    subflowContext.put(targetField, mappingValue);
                }
            }
        } else {
            subflowContext.putAll(context);
        }

        // 解析被引用工作流的 graphJson
        String graphJson = refWorkflow.getGraphJson();
        if (graphJson == null || graphJson.isBlank()) {
            log.warn("Referenced workflow {} has no graphJson", refWorkflowId);
            return;
        }

        JsonNode root = objectMapper.readTree(graphJson);
        JsonNode nodesArray = root.get("nodes");
        JsonNode edgesArray = root.get("edges");

        List<NodeDefinition> refNodes = new ArrayList<>();
        if (nodesArray != null) {
            for (JsonNode nj : nodesArray) {
                NodeDefinition nd = new NodeDefinition();
                nd.setNodeId(nj.get("id").asText());
                String type = nj.has("type") ? nj.get("type").asText() : "task";
                nd.setNodeType(type.toUpperCase());
                JsonNode data = nj.get("data");
                if (data != null) {
                    nd.setName(data.has("label") ? data.get("label").asText() : "");
                    nd.setDescription(data.has("description") ? data.get("description").asText() : "");
                    if (data.has("config")) {
                        nd.setConfig(data.get("config").isTextual() ? data.get("config").asText() : data.get("config").toString());
                    }
                    if (data.has("inputSchema")) {
                        nd.setInputSchema(data.get("inputSchema").isTextual() ? data.get("inputSchema").asText() : data.get("inputSchema").toString());
                    }
                }
                refNodes.add(nd);
            }
        }

        List<EdgeDefinition> refEdges = new ArrayList<>();
        if (edgesArray != null) {
            for (JsonNode ej : edgesArray) {
                EdgeDefinition ed = new EdgeDefinition();
                ed.setSourceNodeId(ej.get("source").asText());
                ed.setTargetNodeId(ej.get("target").asText());
                ed.setLabel(ej.has("label") ? ej.get("label").asText() : "");
                JsonNode edgeData = ej.get("data");
                if (edgeData != null) {
                    if (edgeData.has("ruleType")) ed.setRuleType(edgeData.get("ruleType").asText());
                    if (edgeData.has("ruleConfig")) {
                        ed.setRuleConfig(edgeData.get("ruleConfig").isTextual() ? edgeData.get("ruleConfig").asText() : edgeData.get("ruleConfig").toString());
                    }
                    if (edgeData.has("conditionGroup")) {
                        String cg = edgeData.get("conditionGroup").isTextual()
                                ? edgeData.get("conditionGroup").asText()
                                : edgeData.get("conditionGroup").toString();
                        ed.setConditionGroup(cg);
                    }
                    if (edgeData.has("isDefault")) ed.setIsDefault(edgeData.get("isDefault").asBoolean());
                }
                refEdges.add(ed);
            }
        }

        // 内部执行子流程
        Map<String, Object> subflowResult = executeSubflow(refNodes, refEdges, subflowContext);

        // 出参写回父上下文
        String outputKey = config.get("outputKey") != null ? (String) config.get("outputKey") : "subflowResult";
        context.put(outputKey, subflowResult);

    } catch (RuntimeException e) {
        throw e;
    } catch (Exception e) {
        log.error("Subflow execution failed for node {}", node.getNodeId(), e);
        throw new RuntimeException("Subflow execution failed: " + e.getMessage(), e);
    }
}

private Map<String, Object> executeSubflow(List<NodeDefinition> refNodes, List<EdgeDefinition> refEdges, Map<String, Object> inputContext) {
    Map<String, NodeDefinition> nodeMap = refNodes.stream()
            .collect(Collectors.toMap(NodeDefinition::getNodeId, n -> n));
    Map<String, List<EdgeDefinition>> outgoingEdges = refEdges.stream()
            .collect(Collectors.groupingBy(EdgeDefinition::getSourceNodeId));

    Map<String, Object> executionContext = new HashMap<>(inputContext);

    NodeDefinition startNode = refNodes.stream()
            .filter(n -> "START".equals(n.getNodeType()))
            .findFirst()
            .orElseThrow(() -> new RuntimeException("Subflow has no START node"));

    NodeDefinition currentNode = startNode;

    while (currentNode != null) {
        if ("END".equals(currentNode.getNodeType())) {
            return processEndNodeReturn(currentNode, executionContext);
        }

        if ("TASK".equals(currentNode.getNodeType())) {
            processTaskNode(currentNode, executionContext);
        }

        if ("SUBFLOW".equals(currentNode.getNodeType())) {
            processSubflowNode(currentNode, executionContext);
        }

        List<EdgeDefinition> outEdges = outgoingEdges.getOrDefault(
                currentNode.getNodeId(), Collections.emptyList());
        if (outEdges.isEmpty()) break;

        EdgeDefinition chosenEdge;
        if ("CONDITION".equals(currentNode.getNodeType())) {
            chosenEdge = evaluateConditionBranch(outEdges, executionContext, new ArrayList<>(), new HashMap<>());
        } else {
            chosenEdge = outEdges.get(0);
        }

        if (chosenEdge != null) {
            currentNode = nodeMap.get(chosenEdge.getTargetNodeId());
        } else {
            break;
        }
    }

    return executionContext;
}
```

- [ ] **Step 3: 验证编译通过**

Run: `cd D:/WorkSpace/ws/workflow-engine && mvn compile -q`
Expected: BUILD SUCCESS

- [ ] **Step 4: 提交**

```bash
cd D:/WorkSpace/ws/workflow-engine
git add src/main/java/com/workflow/service/WorkflowEngine.java
git commit -m "feat: add subflow node execution in workflow engine"
```

---

### Task 4: 前端 — API 层新增发布相关接口

**Files:**
- Modify: `frontend/src/api/index.js`

- [ ] **Step 1: 在 api/index.js 中添加三个新接口**

在 `cancelExecution` 后添加：

```javascript
publishWorkflow: (id) => http.post(`/workflows/${id}/publish`),
unpublishWorkflow: (id) => http.post(`/workflows/${id}/unpublish`),
listPublishedWorkflows: () => http.get('/workflows/published'),
```

- [ ] **Step 2: 提交**

```bash
cd D:/WorkSpace/ws/workflow-engine
git add frontend/src/api/index.js
git commit -m "feat: add publish/unpublish/published API endpoints to frontend"
```

---

### Task 5: 前端 — Store 新增发布相关 actions 和状态

**Files:**
- Modify: `frontend/src/stores/workflow.js`

- [ ] **Step 1: 在 store 中新增 publishedWorkflows 状态和 actions**

在 `workflow.js` 的 `loading` ref 后添加：

```javascript
const publishedWorkflows = ref([])
```

在 `clearExecutionResult` 方法后添加：

```javascript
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
```

- [ ] **Step 2: 在 return 对象中导出新增内容**

在 return 对象的 `clearExecutionResult` 后添加：

```javascript
publishedWorkflows, fetchPublishedWorkflows, publishWorkflow, unpublishWorkflow,
```

- [ ] **Step 3: 修改 addSubflowNode 中 workflow 类型为引用模式**

将 `addSubflowNode` 中 `sourceType === 'workflow'` 的分支替换为引用式实现：

```javascript
} else if (sourceType === 'workflow') {
  // 从已发布流程创建（引用式）
  const pubWf = publishedWorkflows.value.find(w => w.id === sourceId)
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
```

- [ ] **Step 4: 提交**

```bash
cd D:/WorkSpace/ws/workflow-engine
git add frontend/src/stores/workflow.js
git commit -m "feat: add publish actions and ref-based subflow to store"
```

---

### Task 6: 前端 — 编辑器顶栏布局重构

**Files:**
- Modify: `frontend/src/App.vue`

- [ ] **Step 1: 重构编辑器顶栏 HTML（top-bar 区域）**

将 `App.vue` 中第 43-71 行的 `<div class="top-bar">` 内容替换为：

```html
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
```

- [ ] **Step 2: 在 script 中添加发布和取消发布方法**

在 `handleSave` 方法后添加：

```javascript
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
```

- [ ] **Step 3: 更新 handleBack 方法中的退出确认**

现有的 `handleBack` 已经有未保存确认，保持不变。

- [ ] **Step 4: 在 App.vue 的 `<style>` 中添加顶栏新样式**

在 App.vue 的 `<style>` 中添加：

```css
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
```

- [ ] **Step 5: 更新列表页 statusLabel 添加 PUBLISHED**

在 `statusLabel` 函数中添加：

```javascript
const map = { DRAFT: '草稿', RUNNING: '运行中', COMPLETED: '已完成', FAILED: '失败', ARCHIVED: '已归档', PUBLISHED: '已发布' }
```

- [ ] **Step 6: 提交**

```bash
cd D:/WorkSpace/ws/workflow-engine
git add frontend/src/App.vue
git commit -m "feat: restructure editor topbar with nav/actions separation and publish button"
```

---

### Task 7: 前端 — 列表页适配发布状态

**Files:**
- Modify: `frontend/src/App.vue`

- [ ] **Step 1: 修改列表页工作流卡片按钮逻辑**

将 App.vue 列表视图中工作流卡片的 `.actions` 区域（约第 32-36 行）替换为：

```html
<div class="actions">
  <button v-if="wf.status === 'PUBLISHED'" class="btn" @click.stop="handleOpen(wf.id)">查看</button>
  <button v-else class="btn primary" @click.stop="handleOpen(wf.id)">编辑</button>
  <button v-if="wf.status !== 'PUBLISHED'" class="btn success" @click.stop="handleQuickExecute(wf.id)">执行</button>
  <button v-if="wf.status === 'PUBLISHED'" class="btn" @click.stop="handleUnpublishFromList(wf.id)">取消发布</button>
  <button v-if="wf.status !== 'PUBLISHED'" class="btn danger" @click.stop="handleDelete(wf.id)">删除</button>
</div>
```

- [ ] **Step 2: 添加列表页取消发布方法**

在 `handleDelete` 方法后添加：

```javascript
async function handleUnpublishFromList(id) {
  if (!confirm('取消发布后该流程将恢复为草稿状态，确定吗？')) return
  try {
    await store.unpublishWorkflow(id)
    await store.fetchWorkflows(searchKeyword.value)
  } catch (e) {
    alert('取消发布失败：' + (e.response?.data?.message || e.message))
  }
}
```

- [ ] **Step 3: 提交**

```bash
cd D:/WorkSpace/ws/workflow-engine
git add frontend/src/App.vue
git commit -m "feat: adapt list view for published workflow status"
```

---

### Task 8: 前端 — NodePanel 改为加载已发布工作流

**Files:**
- Modify: `frontend/src/components/NodePanel.vue`

- [ ] **Step 1: 修改「已有流程」Tab 为加载已发布工作流**

将 NodePanel.vue 中 `activeTab === 'workflows'` 的内容（约第 53-71 行）替换为：

```html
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
```

- [ ] **Step 2: 修改 Tab 标签名称和图标**

将 `tabs` 数组中的 `workflows` 项改为：

```javascript
{ id: 'workflows', icon: '📦', label: '已发布流程' }
```

- [ ] **Step 3: 添加 publishedWorkflows 引用和加载逻辑**

在 `<script setup>` 中修改：

```javascript
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useWorkflowStore } from '../stores/workflow.js'

const store = useWorkflowStore()
const publishedWorkflows = computed(() => store.publishedWorkflows)

onMounted(() => {
  store.fetchPublishedWorkflows()
})
```

注意：原有的 `onMounted` 如果不存在就加上，NodePanel 当前没有 `onMounted`，只需在 script 中添加即可。需要把 `onMounted` 加入 import。

- [ ] **Step 4: 提交**

```bash
cd D:/WorkSpace/ws/workflow-engine
git add frontend/src/components/NodePanel.vue
git commit -m "feat: load published workflows in NodePanel for subflow drag"
```

---

### Task 9: 前端 — SubflowNode 组件适配引用模式

**Files:**
- Modify: `frontend/src/components/SubflowNode.vue`

- [ ] **Step 1: 更新 SubflowNode 模板以支持引用模式**

将 `SubflowNode.vue` 的模板替换为：

```html
<template>
  <div class="subflow-node-box" title="双击查看内部流程">
    <div class="subflow-node-header">
      <span class="subflow-icon">📦</span>
      <span class="subflow-label">{{ data.label }}</span>
    </div>
    <div class="subflow-node-source" v-if="data.refWorkflowId">
      🔗 引用流程 #{{ data.refWorkflowId }}
    </div>
    <div class="subflow-node-source" v-else-if="data.subflowSource === 'workflow'">
      🔗 引用流程 #{{ data.subflowSourceId }}
    </div>
    <div class="subflow-node-count" v-if="data.subflowNodes">
      {{ data.subflowNodes.length }} 节点 · {{ data.subflowEdges?.length || 0 }} 连线
    </div>
    <div class="subflow-node-count" v-else-if="data.refWorkflowId">
      已发布流程引用
    </div>
    <div class="subflow-node-hint">双击查看</div>
    <div class="subflow-node-type">子流程</div>
  </div>
</template>
```

- [ ] **Step 2: 提交**

```bash
cd D:/WorkSpace/ws/workflow-engine
git add frontend/src/components/SubflowNode.vue
git commit -m "feat: adapt SubflowNode to support reference mode"
```

---

### Task 10: 前端 — PropertyPanel 子流程节点属性面板

**Files:**
- Modify: `frontend/src/components/PropertyPanel.vue`

- [ ] **Step 1: 替换子流程节点属性面板**

将 PropertyPanel.vue 中 `selectedNodeData.type === 'subflow'` 的模板块（约第 215-233 行）替换为：

```html
<!-- 子流程节点：引用信息 + 入参映射 -->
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
```

- [ ] **Step 2: 在 PropertyPanel 的 script 中添加子流程映射相关方法**

在 PropertyPanel 的 `<script setup>` 中，`updateTaskConfig` 方法后添加：

```javascript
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
```

- [ ] **Step 3: 在 PropertyPanel 的 `<style scoped>` 中添加映射相关样式**

添加：

```css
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
```

- [ ] **Step 4: 提交**

```bash
cd D:/WorkSpace/ws/workflow-engine
git add frontend/src/components/PropertyPanel.vue
git commit -m "feat: add subflow node property panel with input/output mapping"
```

---

### Task 11: 前端 — SubflowViewer 支持从引用加载

**Files:**
- Modify: `frontend/src/components/SubflowViewer.vue`

- [ ] **Step 1: 修改 SubflowViewer 以支持引用式加载**

在 `SubflowViewer.vue` 的 `<script setup>` 中，将 `innerNodes` 和 `innerEdges` computed 替换为：

```javascript
const innerNodes = computed(() => {
  // 快照模式（模板或旧版 workflow）
  if (props.node?.data?.subflowNodes) {
    return props.node.data.subflowNodes.map(n => ({
      ...n,
      position: n.position || { x: 100, y: 100 }
    }))
  }
  return []
})

const innerEdges = computed(() => {
  if (props.node?.data?.subflowEdges) return props.node.data.subflowEdges
  return []
})

const nodeData = computed(() => props.node?.data)

// 引用模式：需要从后端加载
const loadedNodes = ref([])
const loadedEdges = ref([])

watch(() => props.visible, async (visible) => {
  if (visible && props.node?.data?.refWorkflowId && !props.node?.data?.subflowNodes) {
    try {
      const res = await api.getWorkflow(props.node.data.refWorkflowId)
      if (res.data.graphJson) {
        const graph = JSON.parse(res.data.graphJson)
        loadedNodes.value = (graph.nodes || []).map(n => ({
          ...n,
          position: n.position || { x: 100, y: 100 }
        }))
        loadedEdges.value = graph.edges || []
      }
    } catch (e) {
      console.error('Failed to load subflow workflow:', e)
    }
  }
}, { immediate: true })

const displayNodes = computed(() => innerNodes.value.length > 0 ? innerNodes.value : loadedNodes.value)
const displayEdges = computed(() => innerEdges.value.length > 0 ? innerEdges.value : loadedEdges.value)
```

- [ ] **Step 2: 更新模板引用使用 displayNodes/displayEdges**

将 VueFlow 组件中的 `:nodes="innerNodes"` 改为 `:nodes="displayNodes"`，`:edges="innerEdges"` 改为 `:edges="displayEdges"`。同时更新下面的节点列表和连线列表。

将模板中的 `v-if="innerNodes.length > 0"` 改为 `v-if="displayNodes.length > 0"`。

将节点列表中 `v-for="n in innerNodes"` 改为 `v-for="n in displayNodes"`。

将连线列表中 `v-for="e in innerEdges"` 改为 `v-for="e in displayEdges"`。

- [ ] **Step 3: 在 script 顶部添加 api import**

在 SubflowViewer.vue 的 `<script setup>` 中添加：

```javascript
import api from '../api/index.js'
```

- [ ] **Step 4: 提交**

```bash
cd D:/WorkSpace/ws/workflow-engine
git add frontend/src/components/SubflowViewer.vue
git commit -m "feat: support loading subflow from reference ID in SubflowViewer"
```

---

### Task 12: 前端 — 子流程节点 config 数据持久化

**Files:**
- Modify: `frontend/src/stores/workflow.js`

- [ ] **Step 1: 修改 saveWorkflow 以在子流程节点 config 中写入引用信息**

在 `workflow.js` 的 `saveWorkflow` 方法中，`graphJson` 构建之前添加子流程 config 序列化逻辑：

将 `saveWorkflow` 方法替换为：

```javascript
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
```

- [ ] **Step 2: 修改 loadWorkflow 以从 config 恢复子流程引用信息**

在 `loadWorkflow` 方法中，`nodes.value = graph.nodes || []` 之后添加：

```javascript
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
```

注意这里要移除原来 `nodes.value = graph.nodes || []` 那行，用新代码替代。

- [ ] **Step 3: 提交**

```bash
cd D:/WorkSpace/ws/workflow-engine
git add frontend/src/stores/workflow.js
git commit -m "feat: persist subflow ref config in graphJson on save/load"
```

---

### Task 13: 集成测试与验证

**Files:** None (manual testing)

- [ ] **Step 1: 重启后端服务**

停止当前后端进程，重新运行：

```bash
cd D:/WorkSpace/ws/workflow-engine && mvn spring-boot:run -Dmaven.test.skip=true
```

确认启动成功，无编译错误。

- [ ] **Step 2: 验证顶栏布局**

打开 http://localhost:5173/，进入任意工作流编辑器。确认：
- 顶栏左侧有「← 退出」「流程名称」「+ 新建」
- 中间有竖线分隔
- 右侧有「保存」「📦 发布」等按钮

- [ ] **Step 3: 验证发布流程**

在编辑器中创建一个带 START → END 的简单流程，保存后点击「📦 发布」。确认：
- 发布成功，按钮变为「已发布」标签 + 「取消发布」按钮
- 返回列表页，该流程显示「已发布」状态
- 点击「查看」可进入只读编辑器
- 保存操作应被拦截（后端报错）

- [ ] **Step 4: 验证子流程拖拽**

新建一个流程，在左侧面板切换到「已发布流程」Tab，将已发布的工作流拖拽到画布。确认：
- 子流程节点显示引用流程 ID
- 右侧属性面板可配置入参映射和输出 Key

- [ ] **Step 5: 验证子流程执行**

给子流程节点配置入参映射，点击「▶ 测试」执行。确认子流程节点正常执行并返回结果到父上下文。

- [ ] **Step 6: 最终提交**

确认所有功能正常后，无需额外提交。
