package com.workflow.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflow.dto.*;
import com.workflow.entity.*;
import com.workflow.repository.*;
import com.workflow.service.task.TaskExecutor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class WorkflowEngine {

    private final WorkflowDefinitionRepository workflowRepo;
    private final NodeDefinitionRepository nodeRepo;
    private final EdgeDefinitionRepository edgeRepo;
    private final WorkflowExecutionRepository executionRepo;
    private final NodeExecutionRepository nodeExecutionRepo;
    private final ObjectMapper objectMapper;
    private final List<TaskExecutor> taskExecutors;
    private final RestTemplate restTemplate;

    public WorkflowEngine(
            WorkflowDefinitionRepository workflowRepo,
            NodeDefinitionRepository nodeRepo,
            EdgeDefinitionRepository edgeRepo,
            WorkflowExecutionRepository executionRepo,
            NodeExecutionRepository nodeExecutionRepo,
            ObjectMapper objectMapper,
            List<TaskExecutor> taskExecutors,
            org.springframework.context.ApplicationContext applicationContext) {
        this.workflowRepo = workflowRepo;
        this.nodeRepo = nodeRepo;
        this.edgeRepo = edgeRepo;
        this.executionRepo = executionRepo;
        this.nodeExecutionRepo = nodeExecutionRepo;
        this.objectMapper = objectMapper;
        this.taskExecutors = taskExecutors;
        this.applicationContext = applicationContext;
        this.restTemplate = new RestTemplate();
    }

    @Transactional
    public ExecutionResponse execute(Long workflowId, Map<String, Object> context) {
        WorkflowDefinition workflow = workflowRepo.findById(workflowId)
                .orElseThrow(() -> new RuntimeException("Workflow not found: " + workflowId));

        List<NodeDefinition> nodes = nodeRepo.findByWorkflowId(workflowId);
        List<EdgeDefinition> edges = edgeRepo.findByWorkflowId(workflowId);

        Map<String, NodeDefinition> nodeMap = nodes.stream()
                .collect(Collectors.toMap(NodeDefinition::getNodeId, n -> n));
        Map<String, List<EdgeDefinition>> outgoingEdges = edges.stream()
                .collect(Collectors.groupingBy(EdgeDefinition::getSourceNodeId));

        // 构建边 ID 映射，用于执行路径记录
        Map<String, String> edgeKeyToId = edges.stream()
                .collect(Collectors.toMap(
                        e -> e.getSourceNodeId() + "->" + e.getTargetNodeId(),
                        EdgeDefinition::getEdgeId,
                        (a, b) -> a));

        WorkflowExecution execution = new WorkflowExecution();
        execution.setWorkflowId(workflowId);
        execution.setStatus("RUNNING");
        execution.setStartTime(LocalDateTime.now());
        execution.setContext(toJsonSafe(context != null ? context : new HashMap<>()));
        execution = executionRepo.save(execution);

        Map<String, Object> executionContext = context != null ? new HashMap<>(context) : new HashMap<>();
        List<String> executedEdgeIds = new ArrayList<>();
        List<String> executedNodeIds = new ArrayList<>();
        List<ExecutionStepResponse> steps = new ArrayList<>();
        int stepIndex = 0;

        try {
            NodeDefinition startNode = nodes.stream()
                    .filter(n -> "START".equals(n.getNodeType()))
                    .findFirst()
                    .orElseThrow(() -> new RuntimeException("No START node found"));

            if (startNode.getInputSchema() != null && !startNode.getInputSchema().isBlank()) {
                validateInputSchema(startNode.getInputSchema(), executionContext);
            }

            NodeDefinition currentNode = startNode;

            while (currentNode != null) {
                NodeExecution nodeExecution = new NodeExecution();
                nodeExecution.setExecutionId(execution.getId());
                nodeExecution.setNodeId(currentNode.getNodeId());
                nodeExecution.setNodeName(currentNode.getName());
                nodeExecution.setNodeType(currentNode.getNodeType());
                nodeExecution.setStatus("RUNNING");
                nodeExecution.setStartTime(LocalDateTime.now());
                nodeExecution.setInputData(toJsonSafe(executionContext));
                executedNodeIds.add(currentNode.getNodeId());

                ExecutionStepResponse step = new ExecutionStepResponse();
                step.setStepIndex(stepIndex);
                step.setNodeId(currentNode.getNodeId());
                step.setNodeName(currentNode.getName());
                step.setNodeType(currentNode.getNodeType());
                step.setInputContext(toJsonSafe(executionContext));
                step.setTimestamp(LocalDateTime.now());

                // END 节点：结束流程
                if ("END".equals(currentNode.getNodeType())) {
                    nodeExecution.setStatus("COMPLETED");
                    nodeExecution.setEndTime(LocalDateTime.now());

                    // 处理返回数据
                    Map<String, Object> returnData = processEndNodeReturn(currentNode, executionContext);
                    nodeExecution.setOutputData(toJsonSafe(returnData));
                    nodeExecutionRepo.save(nodeExecution);

                    step.setOutputContext(toJsonSafe(returnData));
                    steps.add(step);
                    stepIndex++;

                    // 更新最终上下文为返回数据
                    executionContext = returnData;
                    break;
                }

                // SUBFLOW 节点：执行引用的子流程
                if ("SUBFLOW".equals(currentNode.getNodeType())) {
                    processSubflowNode(currentNode, executionContext);
                    step.setOutputContext(toJsonSafe(executionContext));
                }

                // TASK 节点：执行任务
                if ("TASK".equals(currentNode.getNodeType())) {
                    processTaskNode(currentNode, executionContext);
                    step.setOutputContext(toJsonSafe(executionContext));
                }

                nodeExecution.setStatus("COMPLETED");
                nodeExecution.setEndTime(LocalDateTime.now());
                nodeExecution.setOutputData(toJsonSafe(executionContext));
                nodeExecutionRepo.save(nodeExecution);

                // 查找下一条边
                List<EdgeDefinition> outEdges = outgoingEdges.getOrDefault(
                        currentNode.getNodeId(), Collections.emptyList());

                if (outEdges.isEmpty()) {
                    break;
                }

                // CONDITION 节点：根据规则判断走哪条边
                EdgeDefinition chosenEdge;
                if ("CONDITION".equals(currentNode.getNodeType())) {
                    chosenEdge = evaluateConditionBranch(outEdges, executionContext, executedEdgeIds, edgeKeyToId);
                    if (chosenEdge != null) {
                        step.setRuleMatched(getRuleDescription(chosenEdge));
                    }
                } else {
                    // 非条件节点：走第一条出边
                    chosenEdge = outEdges.get(0);
                }

                if (chosenEdge != null) {
                    step.setEdgeId(chosenEdge.getEdgeId());
                    step.setOutputContext(toJsonSafe(executionContext));
                    steps.add(step);
                    stepIndex++;
                    executedEdgeIds.add(chosenEdge.getEdgeId());
                    currentNode = nodeMap.get(chosenEdge.getTargetNodeId());
                } else {
                    step.setOutputContext(toJsonSafe(executionContext));
                    steps.add(step);
                    break;
                }
            }

            execution.setStatus("COMPLETED");
            execution.setEndTime(LocalDateTime.now());
            execution.setContext(toJsonSafe(executionContext));
            execution = executionRepo.save(execution);

        } catch (Exception e) {
            log.error("Workflow execution failed", e);
            execution.setStatus("FAILED");
            execution.setErrorMessage(e.getMessage());
            execution.setEndTime(LocalDateTime.now());
            execution = executionRepo.save(execution);
        }

        return toExecutionResponse(execution, executedNodeIds, executedEdgeIds, steps);
    }

    public ExecutionResponse getExecution(Long executionId) {
        WorkflowExecution execution = executionRepo.findById(executionId)
                .orElseThrow(() -> new RuntimeException("Execution not found: " + executionId));
        return toExecutionResponse(execution, null, null, null);
    }

    public List<NodeExecutionResponse> getNodeExecutions(Long executionId) {
        return nodeExecutionRepo.findByExecutionId(executionId).stream()
                .map(this::toNodeExecutionResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public ExecutionResponse cancelExecution(Long executionId) {
        WorkflowExecution execution = executionRepo.findById(executionId)
                .orElseThrow(() -> new RuntimeException("Execution not found: " + executionId));
        if ("RUNNING".equals(execution.getStatus())) {
            execution.setStatus("FAILED");
            execution.setErrorMessage("Cancelled by user");
            execution.setEndTime(LocalDateTime.now());
            execution = executionRepo.save(execution);
        }
        return toExecutionResponse(execution, null, null, null);
    }

    /**
     * 根据规则类型判断走哪条边
     */
    private EdgeDefinition evaluateConditionBranch(List<EdgeDefinition> edges,
                                                     Map<String, Object> context,
                                                     List<String> executedEdgeIds,
                                                     Map<String, String> edgeKeyToId) {
        EdgeDefinition defaultEdge = null;

        log.info("===== 条件分支判断开始 =====");
        log.info("上下文参数: {}", context);

        for (EdgeDefinition edge : edges) {
            log.info("检查边: {} -> {}, label: {}, isDefault: {}",
                edge.getSourceNodeId(), edge.getTargetNodeId(), edge.getLabel(), edge.getIsDefault());

            if (Boolean.TRUE.equals(edge.getIsDefault())) {
                defaultEdge = edge;
                log.info("  -> 标记为默认边");
                continue;
            }

            String ruleType = edge.getRuleType();
            if (ruleType == null) ruleType = "EXPRESSION";

            log.info("  -> ruleType: {}", ruleType);
            log.info("  -> ruleConfig: {}", edge.getRuleConfig());
            log.info("  -> conditionGroup: {}", edge.getConditionGroup());

            boolean matched = switch (ruleType) {
                case "HTTP" -> evaluateHttpRule(edge.getRuleConfig(), context);
                case "METHOD" -> evaluateMethodRule(edge.getRuleConfig(), context);
                case "REGEX" -> evaluateRegexRule(edge.getRuleConfig(), context);
                default -> evaluateExpressionRule(edge.getRuleConfig(), edge.getConditionGroup(), context);
            };

            log.info("  -> 匹配结果: {}", matched);

            if (matched) {
                log.info("  -> ✅ 选择此边");
                return edge;
            }
        }

        if (defaultEdge != null) {
            log.info("没有匹配的边，使用默认边: {} -> {}", defaultEdge.getSourceNodeId(), defaultEdge.getTargetNodeId());
            return defaultEdge;
        }

        throw new RuntimeException("No matching condition and no default edge");
    }

    /**
     * EXPRESSION 规则：兼容原有的 conditionGroup，也支持简单的 ruleConfig 表达式
     */
    private boolean evaluateExpressionRule(String ruleConfig, String conditionGroup, Map<String, Object> context) {
        if (ruleConfig != null && !ruleConfig.isBlank()) {
            return evaluateSimpleExpression(ruleConfig, context);
        }
        if (conditionGroup != null && !conditionGroup.isEmpty()) {
            try {
                ConditionGroupDto group = objectMapper.readValue(conditionGroup, ConditionGroupDto.class);
                if (group.getConditions() == null || group.getConditions().isEmpty()) {
                    return false;
                }
                return evaluateConditionGroup(group, context);
            } catch (JsonProcessingException e) {
                throw new RuntimeException("Invalid condition group", e);
            }
        }
        return false;
    }

    /**
     * 简单表达式求值：支持 "field operator value" 格式
     * 例如：score >= 60, status == active, amount > 1000
     */
    private boolean evaluateSimpleExpression(String expression, Map<String, Object> context) {
        String expr = expression.trim();
        // 支持的操作符（按长度降序，避免 >= 被 > 匹配）
        String[] operators = {">=", "<=", "!=", "==", ">", "<", "=", "contains", "not_contains"};
        for (String op : operators) {
            int idx = expr.indexOf(op);
            if (idx > 0) {
                String field = expr.substring(0, idx).trim();
                String value = expr.substring(idx + op.length()).trim().replaceAll("^['\"]|['\"]$", "");
                Object fieldValue = context.get(field);
                return evaluateOperator(fieldValue, mapOperator(op), value);
            }
        }
        return false;
    }

    private String mapOperator(String op) {
        return switch (op) {
            case "=" -> "EQ";
            case "==" -> "EQ";
            case "!=" -> "NE";
            case ">" -> "GT";
            case ">=" -> "GE";
            case "<" -> "LT";
            case "<=" -> "LE";
            case "contains" -> "CONTAINS";
            case "not_contains" -> "NOT_CONTAINS";
            default -> op;
        };
    }

    /**
     * HTTP 规则：POST 请求到指定 URL，返回 true/false
     * ruleConfig 格式：{"url": "http://...", "timeout": 5000}
     */
    private boolean evaluateHttpRule(String ruleConfig, Map<String, Object> context) {
        if (ruleConfig == null || ruleConfig.isBlank()) return false;
        try {
            Map<String, Object> config = objectMapper.readValue(ruleConfig, new TypeReference<>() {});
            String url = (String) config.get("url");
            if (url == null) return false;

            int timeout = config.get("timeout") != null ? ((Number) config.get("timeout")).intValue() : 5000;

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(context, headers);

            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.POST, request, Map.class);
            if (response.getBody() != null) {
                Object result = response.getBody().get("result");
                if (result instanceof Boolean) return (Boolean) result;
                if (result instanceof String) return Boolean.parseBoolean((String) result);
                // 如果返回的是非空对象，认为匹配
                return true;
            }
            return false;
        } catch (Exception e) {
            log.warn("HTTP rule evaluation failed: {}", e.getMessage());
            return false;
        }
    }

    /**
     * REGEX 规则：根据正则表达式匹配上下文字段值
     * ruleConfig 格式：{"field": "fieldName", "pattern": "regex", "flags": "i|m|s"}
     */
    private boolean evaluateRegexRule(String ruleConfig, Map<String, Object> context) {
        if (ruleConfig == null || ruleConfig.isBlank()) return false;
        try {
            Map<String, Object> config = objectMapper.readValue(ruleConfig, new TypeReference<>() {});
            String field = (String) config.get("field");
            String pattern = (String) config.get("pattern");
            if (field == null || pattern == null) return false;

            Object fieldValue = context.get(field);
            if (fieldValue == null) return false;

            String flags = (String) config.get("flags");
            int regexFlags = 0;
            if (flags != null) {
                if (flags.contains("i")) regexFlags |= java.util.regex.Pattern.CASE_INSENSITIVE;
                if (flags.contains("m")) regexFlags |= java.util.regex.Pattern.MULTILINE;
                if (flags.contains("s")) regexFlags |= java.util.regex.Pattern.DOTALL;
            }

            java.util.regex.Pattern compiled = java.util.regex.Pattern.compile(pattern, regexFlags);
            return compiled.matcher(fieldValue.toString()).find();
        } catch (Exception e) {
            log.warn("REGEX rule evaluation failed: {}", e.getMessage());
            return false;
        }
    }

    /**
     * METHOD 规则：调用 Spring Bean 方法
     * ruleConfig 格式：{"bean": "beanName", "method": "methodName"}
     */
    private boolean evaluateMethodRule(String ruleConfig, Map<String, Object> context) {
        if (ruleConfig == null || ruleConfig.isBlank()) return false;
        try {
            Map<String, Object> config = objectMapper.readValue(ruleConfig, new TypeReference<>() {});
            String beanName = (String) config.get("bean");
            String methodName = (String) config.get("method");
            if (beanName == null || methodName == null) return false;

            // 通过 ApplicationContext 获取 Bean
            Object bean = applicationContext.getBean(beanName);
            // 查找接受 Map 参数的方法
            java.lang.reflect.Method method = Arrays.stream(bean.getClass().getMethods())
                    .filter(m -> m.getName().equals(methodName))
                    .findFirst()
                    .orElseThrow(() -> new RuntimeException("Method not found: " + methodName));

            Object result = method.invoke(bean, context);
            if (result instanceof Boolean) return (Boolean) result;
            return result != null;
        } catch (Exception e) {
            log.warn("METHOD rule evaluation failed: {}", e.getMessage());
            return false;
        }
    }

    private final org.springframework.context.ApplicationContext applicationContext;

    private void validateInputSchema(String schemaJson, Map<String, Object> context) {
        try {
            Map<String, Object> schema = objectMapper.readValue(schemaJson, new TypeReference<>() {});
            String type = (String) schema.get("type");
            if (!"object".equals(type)) return;

            @SuppressWarnings("unchecked")
            Map<String, Object> properties = (Map<String, Object>) schema.get("properties");
            if (properties == null) return;

            @SuppressWarnings("unchecked")
            java.util.List<String> required = (java.util.List<String>) schema.get("required");
            if (required != null) {
                for (String field : required) {
                    if (!context.containsKey(field)) {
                        throw new RuntimeException("缺少必填参数: " + field);
                    }
                }
            }

            for (Map.Entry<String, Object> entry : properties.entrySet()) {
                String fieldName = entry.getKey();
                Object value = context.get(fieldName);
                if (value == null) continue;

                @SuppressWarnings("unchecked")
                Map<String, Object> fieldSchema = (Map<String, Object>) entry.getValue();
                String expectedType = (String) fieldSchema.get("type");
                if (expectedType == null) continue;

                String actualType = getTypeName(value);
                if (!isTypeCompatible(expectedType, actualType)) {
                    throw new RuntimeException("参数 " + fieldName + " 应为 " + expectedType + " 类型，实际为 " + actualType);
                }
            }
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            log.warn("Schema validation skipped: {}", e.getMessage());
        }
    }

    private String getTypeName(Object value) {
        if (value instanceof Integer || value instanceof Long) return "integer";
        if (value instanceof Double || value instanceof Float) return "number";
        if (value instanceof Boolean) return "boolean";
        if (value instanceof String) return "string";
        if (value instanceof java.util.List) return "array";
        if (value instanceof java.util.Map) return "object";
        return "unknown";
    }

    private boolean isTypeCompatible(String expected, String actual) {
        if (expected.equals(actual)) return true;
        return "number".equals(expected) && "integer".equals(actual);
    }

    /**
     * 处理子流程节点：加载并执行引用的流程
     */
    private void processSubflowNode(NodeDefinition node, Map<String, Object> parentContext) {
        try {
            // 解析节点配置
            Map<String, Object> config = objectMapper.readValue(node.getConfig(), new TypeReference<>() {});
            Long refWorkflowId = ((Number) config.get("refWorkflowId")).longValue();
            String outputKey = config.get("outputKey") != null ? (String) config.get("outputKey") : "subflowResult";

            // 加载引用的流程定义
            WorkflowDefinition refWorkflow = workflowRepo.findById(refWorkflowId)
                    .orElseThrow(() -> new RuntimeException("Referenced workflow not found: " + refWorkflowId));

            if (!"PUBLISHED".equals(refWorkflow.getStatus())) {
                throw new RuntimeException("Referenced workflow is not published: " + refWorkflowId);
            }

            // 应用输入映射
            Map<String, Object> subflowContext = new HashMap<>();
            @SuppressWarnings("unchecked")
            Map<String, String> inputMapping = (Map<String, String>) config.get("inputMapping");
            if (inputMapping != null) {
                for (Map.Entry<String, String> entry : inputMapping.entrySet()) {
                    String targetField = entry.getKey();
                    String sourceExpr = entry.getValue();
                    Object value;

                    if (sourceExpr.startsWith("{{context.") && sourceExpr.endsWith("}}")) {
                        // 从父上下文提取字段值
                        String fieldPath = sourceExpr.substring(11, sourceExpr.length() - 2);
                        value = getFieldValueByPath(parentContext, fieldPath);
                    } else {
                        // 使用字面量值
                        value = sourceExpr;
                    }

                    subflowContext.put(targetField, value);
                }
            }

            // 解析引用流程的图定义
            Map<String, Object> graphData = objectMapper.readValue(refWorkflow.getGraphJson(), new TypeReference<>() {});
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> nodesData = (List<Map<String, Object>>) graphData.get("nodes");
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> edgesData = (List<Map<String, Object>>) graphData.get("edges");

            List<NodeDefinition> refNodes = nodesData.stream()
                    .map(n -> {
                        NodeDefinition nd = new NodeDefinition();
                        nd.setNodeId((String) n.get("id"));
                        nd.setName((String) n.get("data"));
                        nd.setNodeType((String) n.get("type"));
                        nd.setConfig(n.get("config") != null ? n.get("config").toString() : null);
                        nd.setInputSchema(n.get("inputSchema") != null ? n.get("inputSchema").toString() : null);
                        return nd;
                    })
                    .collect(Collectors.toList());

            List<EdgeDefinition> refEdges = edgesData.stream()
                    .map(e -> {
                        EdgeDefinition ed = new EdgeDefinition();
                        ed.setEdgeId((String) e.get("id"));
                        ed.setSourceNodeId((String) e.get("source"));
                        ed.setTargetNodeId((String) e.get("target"));
                        ed.setLabel((String) e.get("label"));
                        ed.setRuleType((String) e.get("ruleType"));
                        ed.setRuleConfig(e.get("ruleConfig") != null ? e.get("ruleConfig").toString() : null);
                        ed.setConditionGroup(e.get("conditionGroup") != null ? e.get("conditionGroup").toString() : null);
                        ed.setIsDefault((Boolean) e.get("isDefault"));
                        return ed;
                    })
                    .collect(Collectors.toList());

            // 执行子流程
            Map<String, Object> subflowResult = executeSubflow(refNodes, refEdges, subflowContext);

            // 将结果写回父上下文
            parentContext.put(outputKey, subflowResult);

        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to parse subflow node config", e);
        }
    }

    /**
     * 执行子流程
     */
    private Map<String, Object> executeSubflow(List<NodeDefinition> refNodes, List<EdgeDefinition> refEdges, Map<String, Object> inputContext) {
        Map<String, NodeDefinition> nodeMap = refNodes.stream()
                .collect(Collectors.toMap(NodeDefinition::getNodeId, n -> n));
        Map<String, List<EdgeDefinition>> outgoingEdges = refEdges.stream()
                .collect(Collectors.groupingBy(EdgeDefinition::getSourceNodeId));

        NodeDefinition startNode = refNodes.stream()
                .filter(n -> "START".equals(n.getNodeType()))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("No START node found in subflow"));

        Map<String, Object> executionContext = new HashMap<>(inputContext);
        NodeDefinition currentNode = startNode;

        while (currentNode != null) {
            // END 节点：结束子流程
            if ("END".equals(currentNode.getNodeType())) {
                return processEndNodeReturn(currentNode, executionContext);
            }

            // TASK 节点：执行任务
            if ("TASK".equals(currentNode.getNodeType())) {
                processTaskNode(currentNode, executionContext);
            }

            // SUBFLOW 节点：递归执行
            if ("SUBFLOW".equals(currentNode.getNodeType())) {
                processSubflowNode(currentNode, executionContext);
            }

            // CONDITION 节点：判断分支
            if ("CONDITION".equals(currentNode.getNodeType())) {
                // 查找下一条边
                List<EdgeDefinition> outEdges = outgoingEdges.getOrDefault(
                        currentNode.getNodeId(), Collections.emptyList());

                if (outEdges.isEmpty()) {
                    break;
                }

                EdgeDefinition chosenEdge = evaluateConditionBranch(outEdges, executionContext, new ArrayList<>(), new HashMap<>());
                if (chosenEdge != null) {
                    currentNode = nodeMap.get(chosenEdge.getTargetNodeId());
                    continue;
                } else {
                    break;
                }
            }

            // 非条件节点：走第一条出边
            List<EdgeDefinition> outEdges = outgoingEdges.getOrDefault(
                    currentNode.getNodeId(), Collections.emptyList());

            if (outEdges.isEmpty()) {
                break;
            }

            EdgeDefinition nextEdge = outEdges.get(0);
            currentNode = nodeMap.get(nextEdge.getTargetNodeId());
        }

        return executionContext;
    }

    private void processTaskNode(NodeDefinition node, Map<String, Object> context) {
        // 检查是否有执行类型配置
        if (node.getConfig() != null && !node.getConfig().isEmpty()) {
            try {
                Map<String, Object> config = objectMapper.readValue(node.getConfig(),
                        new TypeReference<>() {});
                String executionType = (String) config.get("executionType");

                if (executionType != null) {
                    // 使用对应的执行器
                    TaskExecutor executor = taskExecutors.stream()
                            .filter(e -> e.getType().equals(executionType))
                            .findFirst()
                            .orElse(null);

                    if (executor != null) {
                        executor.execute(node, context);
                        return;
                    }

                    log.warn("No TaskExecutor found for type: {}", executionType);
                }

                // 兼容旧的 outputs 配置
                if (config.containsKey("outputs")) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> outputs = (Map<String, Object>) config.get("outputs");
                    for (Map.Entry<String, Object> entry : outputs.entrySet()) {
                        context.put(entry.getKey(), entry.getValue());
                    }
                }
            } catch (JsonProcessingException e) {
                log.warn("Failed to parse task node config", e);
            }
        }
    }

    boolean evaluateConditionGroup(ConditionGroupDto group, Map<String, Object> context) {
        if (group.getConditions() == null || group.getConditions().isEmpty()) {
            log.info("  -> 条件组为空，返回 false");
            return false;
        }
        log.info("  -> 逻辑关系: {}, 条件数量: {}", group.getLogic(), group.getConditions().size());

        for (ConditionDto condition : group.getConditions()) {
            Object fieldValue = context.get(condition.getField());
            log.info("  -> 检查条件: field={}, operator={}, value={}, fieldValue={}",
                condition.getField(), condition.getOperator(), condition.getValue(), fieldValue);
            boolean result = evaluateOperator(fieldValue, condition.getOperator(), condition.getValue());
            log.info("  -> 条件结果: {}", result);
            if ("AND".equals(group.getLogic()) && !result) {
                log.info("  -> AND 逻辑，条件不满足，返回 false");
                return false;
            }
            if ("OR".equals(group.getLogic()) && result) {
                log.info("  -> OR 逻辑，条件满足，返回 true");
                return true;
            }
        }
        boolean finalResult = "AND".equals(group.getLogic());
        log.info("  -> 最终结果: {}", finalResult);
        return finalResult;
    }

    boolean evaluateOperator(Object fieldValue, String operator, String expectedValue) {
        if (fieldValue == null) {
            return "IS_EMPTY".equals(operator);
        }
        String strValue = String.valueOf(fieldValue);
        return switch (operator) {
            case "EQ" -> strValue.equals(expectedValue);
            case "NE" -> !strValue.equals(expectedValue);
            case "GT" -> compareNumbers(strValue, expectedValue) > 0;
            case "GE" -> compareNumbers(strValue, expectedValue) >= 0;
            case "LT" -> compareNumbers(strValue, expectedValue) < 0;
            case "LE" -> compareNumbers(strValue, expectedValue) <= 0;
            case "CONTAINS" -> strValue.contains(expectedValue);
            case "NOT_CONTAINS" -> !strValue.contains(expectedValue);
            case "IS_NOT_EMPTY" -> !strValue.isEmpty();
            case "IS_EMPTY" -> strValue.isEmpty();
            default -> false;
        };
    }

    private int compareNumbers(String a, String b) {
        try {
            return Double.compare(Double.parseDouble(a), Double.parseDouble(b));
        } catch (NumberFormatException e) {
            return a.compareTo(b);
        }
    }

    private String toJsonSafe(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }

    private ExecutionResponse toExecutionResponse(WorkflowExecution e, List<String> executedNodeIds, List<String> executedEdgeIds, List<ExecutionStepResponse> steps) {
        ExecutionResponse resp = new ExecutionResponse();
        resp.setId(e.getId());
        resp.setWorkflowId(e.getWorkflowId());
        resp.setStatus(e.getStatus());
        resp.setContext(e.getContext());
        resp.setErrorMessage(e.getErrorMessage());
        resp.setStartTime(e.getStartTime());
        resp.setEndTime(e.getEndTime());
        if (executedNodeIds != null) resp.setExecutedNodeIds(executedNodeIds);
        if (executedEdgeIds != null) resp.setExecutedEdgeIds(executedEdgeIds);
        if (steps != null) resp.setSteps(steps);
        return resp;
    }

    private NodeExecutionResponse toNodeExecutionResponse(NodeExecution ne) {
        NodeExecutionResponse resp = new NodeExecutionResponse();
        resp.setId(ne.getId());
        resp.setExecutionId(ne.getExecutionId());
        resp.setNodeId(ne.getNodeId());
        resp.setNodeName(ne.getNodeName());
        resp.setNodeType(ne.getNodeType());
        resp.setStatus(ne.getStatus());
        resp.setInputData(ne.getInputData());
        resp.setOutputData(ne.getOutputData());
        resp.setStartTime(ne.getStartTime());
        resp.setEndTime(ne.getEndTime());
        return resp;
    }

    private String getRuleDescription(EdgeDefinition edge) {
        if (edge.getLabel() != null && !edge.getLabel().isBlank()) return edge.getLabel();
        String rt = edge.getRuleType();
        if (rt == null) rt = "EXPRESSION";
        return switch (rt) {
            case "REGEX" -> {
                try {
                    Map<String, Object> cfg = objectMapper.readValue(edge.getRuleConfig(), new TypeReference<>() {});
                    yield cfg.get("field") + " ~= /" + cfg.get("pattern") + "/";
                } catch (Exception e) { yield "regex match"; }
            }
            case "HTTP" -> "HTTP: " + edge.getRuleConfig();
            case "METHOD" -> "METHOD: " + edge.getRuleConfig();
            default -> edge.getRuleConfig() != null ? edge.getRuleConfig() : "default";
        };
    }

    /**
     * 处理结束节点的返回数据
     */
    private Map<String, Object> processEndNodeReturn(NodeDefinition endNode, Map<String, Object> context) {
        if (endNode.getConfig() == null || endNode.getConfig().isBlank()) {
            return new HashMap<>(context);
        }

        try {
            Map<String, Object> config = objectMapper.readValue(endNode.getConfig(), new TypeReference<>() {});
            String returnMode = (String) config.get("returnMode");

            if ("SPECIFIC_FIELD".equals(returnMode)) {
                Map<String, Object> returnConfig = (Map<String, Object>) config.get("returnConfig");
                if (returnConfig != null) {
                    String fieldPath = (String) returnConfig.get("fieldPath");
                    if (fieldPath != null && !fieldPath.isBlank()) {
                        Object fieldValue = getFieldValueByPath(context, fieldPath);
                        Map<String, Object> result = new HashMap<>();
                        result.put("result", fieldValue);
                        return result;
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to process end node return config, using pass-through mode", e);
        }

        // 默认透传全部上下文
        return new HashMap<>(context);
    }

    /**
     * 根据路径获取字段值（支持点号分隔的路径）
     */
    private Object getFieldValueByPath(Map<String, Object> data, String path) {
        String[] parts = path.split("\\.");
        Object current = data;

        for (String part : parts) {
            if (current instanceof Map) {
                current = ((Map<String, Object>) current).get(part);
            } else {
                return null;
            }
        }

        return current;
    }
}
