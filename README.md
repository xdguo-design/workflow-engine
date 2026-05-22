# Workflow Engine

基于 Spring Boot + Vue 3 的可视化工作流引擎，支持拖拽式流程编排、条件分支、子流程引用和流程执行。

## 功能特性

- **可视化流程编辑** — 拖拽节点到画布，拖拽连接点画线，实时预览流程
- **多种节点类型** — 开始、结束、任务、条件判断、子流程
- **条件分支** — 支持 AND/OR 逻辑组合的多条件规则配置
- **子流程** — 引用内置模板或已发布流程作为子流程节点，双击查看内部结构
- **流程执行** — 输入参数、执行流程、查看每个节点的输入输出
- **执行回放** — 步进式回放执行路径，高亮经过的节点和连线
- **Mermaid 导入** — 通过 Mermaid 语法快速生成流程图
- **图形/代码切换** — 在可视化编辑和 JSON 编辑之间自由切换
- **流程发布** — 发布后的流程不可修改，可被其他流程引用为子流程

## 技术栈

| 层级 | 技术 |
|------|------|
| 后端 | Spring Boot 3.3, Spring Data JPA, SQLite |
| 前端 | Vue 3, Pinia, Vite |
| 画布 | Vue Flow (d3-zoom/d3-drag) |
| 编辑器 | CodeMirror 6 |

## 快速开始

### 环境要求

- Java 17+
- Maven 3.6+
- Node.js 18+

### 启动

**方式一：一键启动（Windows）**

```bash
start.bat
```

**方式二：分别启动**

```bash
# 后端（端口 8080）
mvn spring-boot:run -Dmaven.test.skip=true

# 前端（端口 5173）
cd frontend
npm install
npm run dev
```

访问 http://localhost:5173

### 数据库

默认使用 SQLite（无需额外配置），数据文件位于 `data/workflow.db`。

如需切换数据库，修改 `src/main/resources/application.yml` 中的 profile：

```yaml
spring:
  profiles:
    active: sqlite    # sqlite | mysql | postgresql
```

对应的数据库配置文件为 `application-sqlite.yml`、`application-mysql.yml`、`application-postgresql.yml`。

## 项目结构

```
workflow-engine/
├── src/main/java/com/workflow/
│   ├── controller/          # REST API
│   ├── service/             # 业务逻辑 & 流程引擎
│   ├── entity/              # JPA 实体
│   ├── repository/          # 数据访问
│   └── dto/                 # 请求/响应对象
├── frontend/
│   ├── src/
│   │   ├── components/      # Vue 组件
│   │   │   ├── FlowEditor.vue      # 流程画布
│   │   │   ├── NodePanel.vue       # 节点面板
│   │   │   ├── PropertyPanel.vue   # 属性编辑
│   │   │   ├── SimpleNode.vue      # 基础节点
│   │   │   ├── SubflowNode.vue     # 子流程节点
│   │   │   └── SubflowViewer.vue   # 子流程查看器
│   │   ├── stores/          # Pinia 状态管理
│   │   └── api/             # Axios API 封装
│   └── package.json
├── start.bat                # Windows 一键启动
└── pom.xml
```

## API 概览

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/workflows` | 流程列表 |
| POST | `/api/workflows` | 创建流程 |
| GET | `/api/workflows/{id}` | 获取流程详情 |
| PUT | `/api/workflows/{id}` | 更新流程 |
| DELETE | `/api/workflows/{id}` | 删除流程 |
| POST | `/api/workflows/{id}/publish` | 发布流程 |
| POST | `/api/workflows/{id}/unpublish` | 取消发布 |
| POST | `/api/workflows/{id}/execute` | 执行流程 |
| GET | `/api/workflows/published` | 已发布流程列表 |
| POST | `/api/mermaid/parse` | 解析 Mermaid 语法 |

## License

MIT
