# Workflow Engine 增强功能设计文档

**日期:** 2026-05-21
**状态:** 已批准

---

## 概述

本文档描述 Workflow Engine 的三个增强功能：
1. 测试执行 JSON 自动补全
2. 统一任务节点执行类型（Bean/MQ/REST）
3. 结束节点返回模式配置

---

## 1. 测试执行 JSON 自动补全

### 功能描述
在测试执行面板的 JSON 编辑器中，提供基于开始节点 `inputSchema` 的实时智能提示。

### 技术方案
- 使用 CodeMirror 6 的 autocomplete 功能
- 解析 inputSchema 生成提示规则

### 实现要点
- 前端：集成 `@codemirror/autocomplete` 插件
- 根据 inputSchema.properties 生成字段提示
- 支持字段名补全和值类型提示（string/integer/number/boolean）

### 用户交互
- 用户在 JSON 编辑器中输入时，按 `Ctrl+Space` 触发自动补全
- 显示字段名、类型和描述信息

---

## 2. 统一任务节点执行类型

### 功能描述
TASK 节点支持三种执行方式：Bean 方法调用、MQ 消息发送、REST 接口调用。

### 配置结构

```json
{
  "executionType": "BEAN | MQ | REST",
  "executionConfig": {
    // BEAN 配置
    "beanName": "myService",
    "methodName": "processData",

    // MQ 配置
    "queue": "my.queue",
    "exchange": "my.exchange",
    "routingKey": "my.key",

    // REST 配置
    "url": "http://api.example.com/process",
    "method": "POST",
    "headers": {"Content-Type": "application/json"},
    "bodyTemplate": {"data": "${context.input}"}
  }
}
```

### 后端实现
- `WorkflowEngine.processTaskNode()` 根据 `executionType` 分发
- 新增执行器接口 `TaskExecutor`
- 实现类：`BeanTaskExecutor`、`MqTaskExecutor`、`RestTaskExecutor`

### 前端实现
- PropertyPanel 中为 TASK 节点添加执行类型配置表单
- 根据选择的类型显示对应的配置项

---

## 3. 结束节点返回模式

### 功能描述
结束节点支持两种返回模式：
- `PASS_THROUGH`: 透传全部上下文数据
- `SPECIFIC_FIELD`: 返回指定字段的数据

### 配置结构

```json
{
  "returnMode": "PASS_THROUGH | SPECIFIC_FIELD",
  "returnConfig": {
    "fieldPath": "data.result"
  }
}
```

### 后端实现
- `WorkflowEngine` 中处理 END 节点时根据 `returnMode` 处理返回数据
- `PASS_THROUGH`: 直接返回当前 context
- `SPECIFIC_FIELD`: 使用 JSON Path 提取指定字段

### 前端实现
- PropertyPanel 中为 END 节点添加返回模式配置
- SPECIFIC_FIELD 模式下显示字段路径输入框

---

## 数据库变更

### NodeDefinition 表
无需变更，使用现有的 `config` 字段存储配置。

---

## API 变更

无需新增 API，现有 API 保持兼容。

---

## 测试计划

1. JSON 自动补全：测试各种 inputSchema 的补全提示
2. 任务执行类型：测试三种执行方式的配置和执行
3. 结束节点返回：测试两种返回模式的数据输出

---

## 依赖更新

### 前端
```json
{
  "@codemirror/lang-json": "^6.0.0",
  "@codemirror/autocomplete": "^6.0.0",
  "@codemirror/state": "^6.0.0",
  "@codemirror/view": "^6.0.0"
}
```

### 后端
如需 MQ 支持，添加：
```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-amqp</artifactId>
</dependency>
```

---

## 实施顺序

1. 问题3：结束节点返回模式（最简单，独立）
2. 问题1：JSON 自动补全（前端独立）
3. 问题2：任务节点执行类型（最复杂，需要前后端配合）
