package com.workflow.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflow.dto.WorkflowCreateRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ExecutionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Long createWorkflowWithGraph() throws Exception {
        String graphJson = """
            {
                "nodes": [
                    {"id": "start_1", "type": "start", "position": {"x": 100, "y": 0}, "data": {"label": "Start"}},
                    {"id": "task_1", "type": "task", "position": {"x": 100, "y": 120}, "data": {"label": "Do Work"}},
                    {"id": "end_1", "type": "end", "position": {"x": 100, "y": 240}, "data": {"label": "End"}}
                ],
                "edges": [
                    {"id": "e1", "source": "start_1", "target": "task_1"},
                    {"id": "e2", "source": "task_1", "target": "end_1"}
                ]
            }
            """;

        WorkflowCreateRequest request = new WorkflowCreateRequest();
        request.setName("Execution Test");
        request.setGraphJson(graphJson);

        String response = mockMvc.perform(post("/api/workflows")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return objectMapper.readTree(response).get("id").asLong();
    }

    @Test
    void executeWorkflow() throws Exception {
        Long workflowId = createWorkflowWithGraph();

        String execResponse = mockMvc.perform(post("/api/workflows/" + workflowId + "/execute")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andReturn().getResponse().getContentAsString();

        Long execId = objectMapper.readTree(execResponse).get("id").asLong();

        mockMvc.perform(get("/api/executions/" + execId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(get("/api/executions/" + execId + "/nodes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void executeWorkflowWithContext() throws Exception {
        Long workflowId = createWorkflowWithGraph();

        String contextJson = objectMapper.writeValueAsString(Map.of("initialData", "test"));

        mockMvc.perform(post("/api/workflows/" + workflowId + "/execute")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"context\":" + contextJson + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void executeWorkflowWithConditionBranch() throws Exception {
        com.fasterxml.jackson.databind.node.ObjectNode root = objectMapper.createObjectNode();
        com.fasterxml.jackson.databind.node.ArrayNode nodesArray = objectMapper.createArrayNode();
        com.fasterxml.jackson.databind.node.ArrayNode edgesArray = objectMapper.createArrayNode();

        String[][] nodesData = {
                {"start_1", "start", "Start", "100", "0"},
                {"cond_1", "condition", "Check", "100", "120"},
                {"task_pass", "task", "Pass", "0", "240"},
                {"task_fail", "task", "Fail", "200", "240"},
                {"end_1", "end", "End", "100", "360"}
        };
        for (String[] nd : nodesData) {
            com.fasterxml.jackson.databind.node.ObjectNode nodeObj = nodesArray.addObject();
            nodeObj.put("id", nd[0]);
            nodeObj.put("type", nd[1]);
            com.fasterxml.jackson.databind.node.ObjectNode pos = nodeObj.putObject("position");
            pos.put("x", Double.parseDouble(nd[3]));
            pos.put("y", Double.parseDouble(nd[4]));
            com.fasterxml.jackson.databind.node.ObjectNode data = nodeObj.putObject("data");
            data.put("label", nd[2]);
        }

        com.fasterxml.jackson.databind.node.ObjectNode e2Data = objectMapper.createObjectNode();
        e2Data.put("isDefault", true);
        addEdge(edgesArray, "e2", "cond_1", "task_pass", "default", false, e2Data);
        addEdge(edgesArray, "e1", "start_1", "cond_1", null, false);
        addEdge(edgesArray, "e3", "cond_1", "task_fail", "other", false);
        addEdge(edgesArray, "e4", "task_pass", "end_1", null, false);
        addEdge(edgesArray, "e5", "task_fail", "end_1", null, false);

        root.set("nodes", nodesArray);
        root.set("edges", edgesArray);

        String graphJson = objectMapper.writeValueAsString(root);

        WorkflowCreateRequest request = new WorkflowCreateRequest();
        request.setName("Condition Branch Workflow");
        request.setGraphJson(graphJson);

        String wfResp = mockMvc.perform(post("/api/workflows")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long workflowId = objectMapper.readTree(wfResp).get("id").asLong();

        mockMvc.perform(post("/api/workflows/" + workflowId + "/execute")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"context\":{\"score\":\"80\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    private void addEdge(com.fasterxml.jackson.databind.node.ArrayNode edgesArray,
                         String id, String source, String target, String label, boolean isDefault) {
        addEdge(edgesArray, id, source, target, label, isDefault, null);
    }

    private void addEdge(com.fasterxml.jackson.databind.node.ArrayNode edgesArray,
                         String id, String source, String target, String label, boolean isDefault,
                         com.fasterxml.jackson.databind.node.ObjectNode extraData) {
        com.fasterxml.jackson.databind.node.ObjectNode edgeObj = edgesArray.addObject();
        edgeObj.put("id", id);
        edgeObj.put("source", source);
        edgeObj.put("target", target);
        if (label != null) edgeObj.put("label", label);
        if (extraData != null) edgeObj.set("data", extraData);
    }

    @Test
    void cancelExecution() throws Exception {
        Long workflowId = createWorkflowWithGraph();

        String execResp = mockMvc.perform(post("/api/workflows/" + workflowId + "/execute")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andReturn().getResponse().getContentAsString();

        Long execId = objectMapper.readTree(execResp).get("id").asLong();

        mockMvc.perform(post("/api/executions/" + execId + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void getNonExistentExecution() throws Exception {
        mockMvc.perform(get("/api/executions/99999"))
                .andExpect(status().is5xxServerError());
    }

    @Test
    void getNodeExecutionsDetail() throws Exception {
        Long workflowId = createWorkflowWithGraph();

        String execResp = mockMvc.perform(post("/api/workflows/" + workflowId + "/execute")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        Long execId = objectMapper.readTree(execResp).get("id").asLong();

        mockMvc.perform(get("/api/executions/" + execId + "/nodes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].status").value("COMPLETED"));
    }

    @Test
    void executeNonExistentWorkflow() throws Exception {
        mockMvc.perform(post("/api/workflows/99999/execute")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().is5xxServerError());
    }

    @Test
    void executeWorkflowWithNullContext() throws Exception {
        Long workflowId = createWorkflowWithGraph();

        mockMvc.perform(post("/api/workflows/" + workflowId + "/execute")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }
}
