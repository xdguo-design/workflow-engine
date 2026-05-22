# 编辑器顶栏重构 + 发布机制 + 子流程引用 设计文档

日期：2026-05-22

## 概述

三个紧密关联的功能改进：
1. 编辑器顶栏布局重构，将"退出/新建"与功能按钮分组
2. 工作流发布机制，发布后可被其他工作流引用
3. 子流程引用节点，拖拽已发布工作流到画布作为子流程使用

---

## 1. 编辑器顶栏布局重构

### 现状
所有按钮混在一行：名称、图形/代码切换、返回、新建、保存、Mermaid、测试。

### 目标
分组顶栏，左侧为导航（退出、名称、新建），右侧为功能（保存、发布、测试等），中间用分隔线隔开。

### 布局
```
[← 退出] [流程名称 ✏] [● 未保存标记] [+ 新建] | [图形/代码] [保存] [发布] [Mermaid] [▶ 测试]
```

### 交互细节
- **退出**：点击返回列表页。如有未保存修改，弹出确认对话框（"有未保存的修改，确定退出吗？"）
- **新建**：点击弹出新建对话框（选择空白/模板），创建后直接进入编辑器
- **分隔线**：1px 竖线，视觉分隔两组按钮

---

## 2. 工作流发布机制

### 状态流转

```
DRAFT（草稿）→ PUBLISHED（已发布）
                     ↓ 取消发布
                  DRAFT（草稿）
```

- **DRAFT**：可编辑、可删除、可测试执行
- **PUBLISHED**：不可编辑（进入编辑器为只读模式）、可被引用为子流程、可取消发布回到 DRAFT

### 数据库变更

`WorkflowDefinition` 实体：
- `status` 字段新增 `PUBLISHED` 值（现有：DRAFT, RUNNING, COMPLETED, FAILED, ARCHIVED）
- 新增 `publishTime` 字段（LocalDateTime，发布时间）

### API 变更

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/workflows/{id}/publish` | 发布工作流（DRAFT → PUBLISHED） |
| POST | `/api/workflows/{id}/unpublish` | 取消发布（PUBLISHED → DRAFT） |
| GET | `/api/workflows/published` | 获取所有已发布的工作流列表（供子流程选择用） |

### 前端变更

**编辑器顶栏**：
- 新增 `📦 发布` 按钮（仅 DRAFT 状态显示）
- PUBLISHED 状态显示 `已发布` 标签 + `取消发布` 按钮

**列表页**：
- 状态 badge 新增 PUBLISHED（绿色）
- PUBLISHED 工作流的"编辑"按钮改为"查看"（只读）
- PUBLISHED 工作流不显示"删除"按钮，改为"取消发布"

**发布校验**：
- 工作流必须有至少一个 START 节点和一个 END 节点才能发布
- 图中不能有孤立节点（所有节点必须有边连接）

---

## 3. 子流程引用节点

### 核心机制：引用式

子流程节点只存储 `workflowId`（引用），执行时实时加载已发布工作流的图进行执行。发布后不可修改的约束保证了引用的稳定性。

### 前端交互

**左侧面板「已发布流程」Tab**：
- NodePanel 的 "已有工作流" Tab 改为只显示已发布的工作流
- 每个工作流显示为可拖拽卡片：名称 + 节点/边数量
- 拖拽到画布自动创建 SubflowNode

**子流程节点（SubflowNode）**：
- 外观：紫色虚线边框，显示被引用工作流的名称 + 节点/边数量
- 输入/输出端口：根据被引用工作流 START 节点的 inputSchema 和 END 节点的 outputSchema 自动生成
- 双击：打开 SubflowViewer 查看内部结构（只读）

**属性面板（选中子流程节点时）**：
- 显示被引用工作流的名称、状态、版本
- 显示入参映射表（将父上下文字段映射到子流程入参）
- 显示出参映射（子流程返回结果如何写入父上下文）
- 「查看内部结构」按钮打开 SubflowViewer

### 数据模型

子流程节点在 graphJson 中的结构：
```json
{
  "id": "node_5",
  "type": "subflow",
  "position": { "x": 300, "y": 200 },
  "data": {
    "name": "评分模型",
    "refWorkflowId": 42,
    "refWorkflowName": "评分模型",
    "inputMapping": {
      "score": "{{context.score}}",
      "name": "{{context.userName}}"
    },
    "outputKey": "subflowResult"
  }
}
```

- `refWorkflowId`：引用的已发布工作流 ID
- `inputMapping`：父上下文字段到子流程入参的映射
- `outputKey`：子流程返回结果写入父上下文的 key

### 后端执行逻辑

`WorkflowEngine` 执行到子流程节点时：

1. 根据 `refWorkflowId` 加载已发布工作流的 graphJson
2. 解析出 nodes 和 edges
3. 将 `inputMapping` 映射后的数据作为子流程的执行上下文
4. 递归调用执行引擎运行子流程（START → ... → END）
5. 取子流程 END 节点的输出，按 `outputKey` 写回父上下文
6. 继续执行父工作流的下一个节点

### 防循环引用

- 发布时校验：不允许发布存在循环引用的工作流
- 例如：A 引用 B，B 引用 C，C 引用 A → 禁止发布
- 后端 `publish` 接口需要做引用链深度检查

---

## 影响范围

### 前端文件
| 文件 | 变更 |
|------|------|
| `App.vue` | 顶栏布局重构、发布/取消发布按钮、未保存确认弹窗 |
| `stores/workflow.js` | 新增 publish/unpublish action、已发布列表加载 |
| `api/index.js` | 新增 publish/unpublish/getPublished API |
| `NodePanel.vue` | "已有工作流" Tab 改为加载已发布工作流、支持拖拽 |
| `SubflowNode.vue` | 引用式渲染，显示被引用工作流信息、输入/输出端口 |
| `SubflowViewer.vue` | 支持从引用 ID 加载工作流（只读） |
| `PropertyPanel.vue` | 子流程节点属性面板：入参映射、出参配置 |

### 后端文件
| 文件 | 变更 |
|------|------|
| `WorkflowDefinition.java` | 新增 PUBLISHED 状态、publishTime 字段 |
| `WorkflowController.java` | 新增 publish/unpublish/getPublished 端点 |
| `WorkflowService.java` | 发布逻辑、引用链校验、已发布列表查询 |
| `WorkflowEngine.java` | 子流程节点执行：递归调用、入参映射、出参写回 |
