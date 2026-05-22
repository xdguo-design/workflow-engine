package com.workflow.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflow.dto.*;
import com.workflow.entity.*;
import com.workflow.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WorkflowService {

    private final WorkflowDefinitionRepository workflowRepo;
    private final NodeDefinitionRepository nodeRepo;
    private final EdgeDefinitionRepository edgeRepo;
    private final ObjectMapper objectMapper;

    @Transactional
    public WorkflowResponse createWorkflow(WorkflowCreateRequest request) {
        WorkflowDefinition def = new WorkflowDefinition();
        def.setName(request.getName());
        def.setGraphJson(request.getGraphJson());
        def.setMermaidSource(request.getMermaidSource());
        def.setStatus("DRAFT");
        def.setVersion(1);
        def = workflowRepo.save(def);

        if (request.getGraphJson() != null) {
            saveGraphNodes(def.getId(), request.getGraphJson());
        }

        return toResponse(def);
    }

    public Page<WorkflowResponse> listWorkflows(Pageable pageable) {
        return workflowRepo.findByStatusNot("ARCHIVED", pageable)
                .map(this::toResponseBrief);
    }

    public Page<WorkflowResponse> searchWorkflows(String name, Pageable pageable) {
        if (name == null || name.isBlank()) {
            return listWorkflows(pageable);
        }
        return workflowRepo.findByStatusNotAndNameContainingIgnoreCase("ARCHIVED", name.trim(), pageable)
                .map(this::toResponseBrief);
    }

    public WorkflowResponse getWorkflow(Long id) {
        WorkflowDefinition def = workflowRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Workflow not found: " + id));
        return toResponse(def);
    }

    @Transactional
    public WorkflowResponse updateWorkflow(Long id, WorkflowUpdateRequest request) {
        WorkflowDefinition def = workflowRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Workflow not found: " + id));

        if ("PUBLISHED".equals(def.getStatus())) {
            throw new RuntimeException("Cannot modify a published workflow. Unpublish it first.");
        }

        if (request.getName() != null) {
            def.setName(request.getName());
        }
        if (request.getGraphJson() != null) {
            def.setGraphJson(request.getGraphJson());
            nodeRepo.deleteByWorkflowId(id);
            edgeRepo.deleteByWorkflowId(id);
            saveGraphNodes(id, request.getGraphJson());
        }
        if (request.getMermaidSource() != null) {
            def.setMermaidSource(request.getMermaidSource());
        }
        def.setVersion(def.getVersion() + 1);

        def = workflowRepo.save(def);
        return toResponse(def);
    }

    @Transactional
    public void deleteWorkflow(Long id) {
        WorkflowDefinition def = workflowRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Workflow not found: " + id));
        def.setStatus("ARCHIVED");
        workflowRepo.save(def);
    }

    @Transactional
    public WorkflowResponse publishWorkflow(Long id) {
        WorkflowDefinition def = workflowRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Workflow not found: " + id));

        if ("PUBLISHED".equals(def.getStatus())) {
            throw new RuntimeException("Workflow is already published");
        }

        List<NodeDefinition> nodes = nodeRepo.findByWorkflowId(id);
        boolean hasStart = nodes.stream().anyMatch(n -> "START".equals(n.getNodeType()));
        boolean hasEnd = nodes.stream().anyMatch(n -> "END".equals(n.getNodeType()));
        if (!hasStart || !hasEnd) {
            throw new RuntimeException("Workflow must have at least one START and one END node");
        }

        def.setStatus("PUBLISHED");
        def.setPublishTime(java.time.LocalDateTime.now());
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

    private void saveGraphNodes(Long workflowId, String graphJson) {
        try {
            JsonNode root = objectMapper.readTree(graphJson);
            JsonNode nodesArray = root.get("nodes");
            JsonNode edgesArray = root.get("edges");

            if (nodesArray != null) {
                for (JsonNode nodeJson : nodesArray) {
                    NodeDefinition node = new NodeDefinition();
                    node.setWorkflowId(workflowId);
                    node.setNodeId(nodeJson.get("id").asText());
                    JsonNode data = nodeJson.get("data");
                    if (data != null) {
                        node.setName(data.has("label") ? data.get("label").asText() : "");
                        node.setDescription(data.has("description") ? data.get("description").asText() : "");
                        if (data.has("config")) {
                            node.setConfig(data.get("config").toString());
                        }
                        if (data.has("inputSchema")) {
                            node.setInputSchema(data.get("inputSchema").toString());
                        }
                        if (data.has("outputSchema")) {
                            node.setOutputSchema(data.get("outputSchema").toString());
                        }
                    }
                    String type = nodeJson.has("type") ? nodeJson.get("type").asText() : "task";
                    node.setNodeType(type.toUpperCase());
                    JsonNode position = nodeJson.get("position");
                    if (position != null) {
                        node.setPositionX(position.has("x") ? position.get("x").asDouble() : 0);
                        node.setPositionY(position.has("y") ? position.get("y").asDouble() : 0);
                    }
                    nodeRepo.save(node);
                }
            }

            if (edgesArray != null) {
                for (JsonNode edgeJson : edgesArray) {
                    EdgeDefinition edge = new EdgeDefinition();
                    edge.setWorkflowId(workflowId);
                    edge.setEdgeId(edgeJson.get("id").asText());
                    edge.setSourceNodeId(edgeJson.get("source").asText());
                    edge.setTargetNodeId(edgeJson.get("target").asText());
                    String label = edgeJson.has("label") ? edgeJson.get("label").asText() : "";
                    edge.setLabel(label);
                    JsonNode edgeData = edgeJson.get("data");
                    if (edgeData != null) {
                        if (edgeData.has("ruleType")) {
                            edge.setRuleType(edgeData.get("ruleType").asText());
                        }
                        if (edgeData.has("ruleConfig")) {
                            edge.setRuleConfig(edgeData.get("ruleConfig").toString());
                        }
                        // 如果 ruleConfig 为空但 label 有值，将 label 作为 ruleConfig
                        if (!edgeData.has("ruleConfig") && label != null && !label.isEmpty()) {
                            edge.setRuleConfig(label);
                        }
                        if (edgeData.has("conditionGroup")) {
                            edge.setConditionGroup(edgeData.get("conditionGroup").toString());
                        }
                        if (edgeData.has("isDefault")) {
                            edge.setIsDefault(edgeData.get("isDefault").asBoolean());
                        }
                    }
                    edgeRepo.save(edge);
                }
            }
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Invalid graphJson format", e);
        }
    }

    private WorkflowResponse toResponse(WorkflowDefinition def) {
        WorkflowResponse resp = new WorkflowResponse();
        resp.setId(def.getId());
        resp.setName(def.getName());
        resp.setVersion(def.getVersion());
        resp.setGraphJson(def.getGraphJson());
        resp.setMermaidSource(def.getMermaidSource());
        resp.setStatus(def.getStatus());
        resp.setCreateTime(def.getCreateTime());
        resp.setUpdateTime(def.getUpdateTime());
        resp.setPublishTime(def.getPublishTime());

        List<NodeDefinition> nodes = nodeRepo.findByWorkflowId(def.getId());
        resp.setNodes(nodes.stream().map(n -> {
            WorkflowResponse.NodeDefinitionResponse nr = new WorkflowResponse.NodeDefinitionResponse();
            nr.setId(n.getId());
            nr.setNodeId(n.getNodeId());
            nr.setNodeType(n.getNodeType());
            nr.setName(n.getName());
            nr.setDescription(n.getDescription());
            nr.setPositionX(n.getPositionX());
            nr.setPositionY(n.getPositionY());
            nr.setConfig(n.getConfig());
            nr.setInputSchema(n.getInputSchema());
            nr.setOutputSchema(n.getOutputSchema());
            return nr;
        }).collect(Collectors.toList()));

        List<EdgeDefinition> edges = edgeRepo.findByWorkflowId(def.getId());
        resp.setEdges(edges.stream().map(e -> {
            WorkflowResponse.EdgeDefinitionResponse er = new WorkflowResponse.EdgeDefinitionResponse();
            er.setId(e.getId());
            er.setEdgeId(e.getEdgeId());
            er.setSourceNodeId(e.getSourceNodeId());
            er.setTargetNodeId(e.getTargetNodeId());
            er.setLabel(e.getLabel());
            er.setRuleType(e.getRuleType());
            er.setRuleConfig(e.getRuleConfig());
            er.setConditionGroup(e.getConditionGroup());
            er.setIsDefault(e.getIsDefault());
            return er;
        }).collect(Collectors.toList()));

        return resp;
    }

    private WorkflowResponse toResponseBrief(WorkflowDefinition def) {
        WorkflowResponse resp = new WorkflowResponse();
        resp.setId(def.getId());
        resp.setName(def.getName());
        resp.setVersion(def.getVersion());
        resp.setStatus(def.getStatus());
        resp.setCreateTime(def.getCreateTime());
        resp.setUpdateTime(def.getUpdateTime());
        resp.setPublishTime(def.getPublishTime());
        return resp;
    }
}
