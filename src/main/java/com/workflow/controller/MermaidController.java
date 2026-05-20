package com.workflow.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflow.dto.MermaidParseRequest;
import com.workflow.dto.MermaidParseResponse;
import com.workflow.dto.WorkflowResponse;
import com.workflow.dto.WorkflowUpdateRequest;
import com.workflow.service.MermaidParser;
import com.workflow.service.WorkflowService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MermaidController {

    private final MermaidParser mermaidParser;
    private final WorkflowService workflowService;
    private final ObjectMapper objectMapper;

    @PostMapping("/mermaid/parse")
    public ResponseEntity<MermaidParseResponse> parse(@RequestBody MermaidParseRequest request) {
        return ResponseEntity.ok(mermaidParser.parse(request.getMermaidSource()));
    }

    @PostMapping("/workflows/{id}/import/mermaid")
    public ResponseEntity<WorkflowResponse> importMermaid(@PathVariable Long id,
                                                          @RequestBody MermaidParseRequest request) {
        MermaidParseResponse parsed = mermaidParser.parse(request.getMermaidSource());
        String graphJson = buildGraphJson(parsed);

        WorkflowUpdateRequest updateReq = new WorkflowUpdateRequest();
        updateReq.setGraphJson(graphJson);
        updateReq.setMermaidSource(request.getMermaidSource());
        return ResponseEntity.ok(workflowService.updateWorkflow(id, updateReq));
    }

    private String buildGraphJson(MermaidParseResponse parsed) {
        try {
            com.fasterxml.jackson.databind.node.ObjectNode root = objectMapper.createObjectNode();
            com.fasterxml.jackson.databind.node.ArrayNode nodesArray = objectMapper.createArrayNode();
            com.fasterxml.jackson.databind.node.ArrayNode edgesArray = objectMapper.createArrayNode();

            for (MermaidParseResponse.NodeInfo node : parsed.getNodes()) {
                com.fasterxml.jackson.databind.node.ObjectNode nodeObj = nodesArray.addObject();
                nodeObj.put("id", node.getId());
                nodeObj.put("type", node.getType().toLowerCase());
                com.fasterxml.jackson.databind.node.ObjectNode pos = nodeObj.putObject("position");
                pos.put("x", node.getPositionX());
                pos.put("y", node.getPositionY());
                com.fasterxml.jackson.databind.node.ObjectNode data = nodeObj.putObject("data");
                data.put("label", node.getLabel());
            }

            for (MermaidParseResponse.EdgeInfo edge : parsed.getEdges()) {
                com.fasterxml.jackson.databind.node.ObjectNode edgeObj = edgesArray.addObject();
                edgeObj.put("id", edge.getId());
                edgeObj.put("source", edge.getSource());
                edgeObj.put("target", edge.getTarget());
                edgeObj.put("label", edge.getLabel() != null ? edge.getLabel() : "");
                com.fasterxml.jackson.databind.node.ObjectNode data = edgeObj.putObject("data");
                data.put("ruleType", "EXPRESSION");
                data.put("ruleConfig", "");
                data.put("conditionGroup", "{\"logic\":\"AND\",\"conditions\":[]}");
                data.put("isDefault", false);
            }

            root.set("nodes", nodesArray);
            root.set("edges", edgesArray);
            return objectMapper.writeValueAsString(root);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to build graph JSON", e);
        }
    }
}
