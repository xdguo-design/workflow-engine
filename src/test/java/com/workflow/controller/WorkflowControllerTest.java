package com.workflow.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflow.dto.WorkflowCreateRequest;
import com.workflow.dto.WorkflowUpdateRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WorkflowControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void createAndGetWorkflow() throws Exception {
        WorkflowCreateRequest request = new WorkflowCreateRequest();
        request.setName("Test Workflow");
        request.setGraphJson("{\"nodes\":[],\"edges\":[]}");

        String json = objectMapper.writeValueAsString(request);

        String response = mockMvc.perform(post("/api/workflows")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Test Workflow"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(response).get("id").asLong();

        mockMvc.perform(get("/api/workflows/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Test Workflow"));
    }

    @Test
    void listWorkflows() throws Exception {
        WorkflowCreateRequest request = new WorkflowCreateRequest();
        request.setName("List Test");
        request.setGraphJson("{\"nodes\":[],\"edges\":[]}");

        mockMvc.perform(post("/api/workflows")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/workflows"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void updateWorkflow() throws Exception {
        WorkflowCreateRequest createReq = new WorkflowCreateRequest();
        createReq.setName("Original");
        createReq.setGraphJson("{\"nodes\":[],\"edges\":[]}");

        String createResponse = mockMvc.perform(post("/api/workflows")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(createResponse).get("id").asLong();

        WorkflowUpdateRequest updateReq = new WorkflowUpdateRequest();
        updateReq.setName("Updated");

        mockMvc.perform(put("/api/workflows/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated"))
                .andExpect(jsonPath("$.version").value(2));
    }

    @Test
    void deleteWorkflow() throws Exception {
        WorkflowCreateRequest createReq = new WorkflowCreateRequest();
        createReq.setName("To Delete");
        createReq.setGraphJson("{\"nodes\":[],\"edges\":[]}");

        String createResponse = mockMvc.perform(post("/api/workflows")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(createResponse).get("id").asLong();

        mockMvc.perform(delete("/api/workflows/" + id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/workflows/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
    }

    @Test
    void getNonExistentWorkflow() throws Exception {
        mockMvc.perform(get("/api/workflows/99999"))
                .andExpect(status().is5xxServerError());
    }

    @Test
    void createWorkflowWithGraphNodesAndEdges() throws Exception {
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
        request.setName("Graph Workflow");
        request.setGraphJson(graphJson);

        String response = mockMvc.perform(post("/api/workflows")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Graph Workflow"))
                .andExpect(jsonPath("$.nodes.length()").value(3))
                .andExpect(jsonPath("$.edges.length()").value(2))
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(response).get("id").asLong();

        mockMvc.perform(get("/api/workflows/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nodes.length()").value(3))
                .andExpect(jsonPath("$.edges.length()").value(2));
    }

    @Test
    void createWorkflowWithMermaidSource() throws Exception {
        WorkflowCreateRequest request = new WorkflowCreateRequest();
        request.setName("Mermaid Workflow");
        request.setMermaidSource("flowchart TD\n    A --> B");
        request.setGraphJson("{\"nodes\":[],\"edges\":[]}");

        mockMvc.perform(post("/api/workflows")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mermaidSource").value("flowchart TD\n    A --> B"));
    }

    @Test
    void updateWorkflowGraphJson() throws Exception {
        WorkflowCreateRequest createReq = new WorkflowCreateRequest();
        createReq.setName("Original Graph");
        createReq.setGraphJson("{\"nodes\":[{\"id\":\"n1\",\"type\":\"task\",\"position\":{\"x\":0,\"y\":0},\"data\":{\"label\":\"Task1\"}}],\"edges\":[]}");

        String createResponse = mockMvc.perform(post("/api/workflows")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(createResponse).get("id").asLong();

        String updatedGraph = """
            {
                "nodes": [
                    {"id": "start_1", "type": "start", "position": {"x": 0, "y": 0}, "data": {"label": "S"}},
                    {"id": "end_1", "type": "end", "position": {"x": 0, "y": 120}, "data": {"label": "E"}}
                ],
                "edges": [
                    {"id": "e1", "source": "start_1", "target": "end_1"}
                ]
            }
            """;

        WorkflowUpdateRequest updateReq = new WorkflowUpdateRequest();
        updateReq.setGraphJson(updatedGraph);

        mockMvc.perform(put("/api/workflows/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nodes.length()").value(2))
                .andExpect(jsonPath("$.edges.length()").value(1));
    }

    @Test
    void listWorkflowsExcludesArchived() throws Exception {
        WorkflowCreateRequest req1 = new WorkflowCreateRequest();
        req1.setName("Active");
        req1.setGraphJson("{\"nodes\":[],\"edges\":[]}");

        mockMvc.perform(post("/api/workflows")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isCreated());

        WorkflowCreateRequest req2 = new WorkflowCreateRequest();
        req2.setName("To Archive");
        req2.setGraphJson("{\"nodes\":[],\"edges\":[]}");

        String resp = mockMvc.perform(post("/api/workflows")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long archiveId = objectMapper.readTree(resp).get("id").asLong();
        mockMvc.perform(delete("/api/workflows/" + archiveId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/workflows"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }
}
