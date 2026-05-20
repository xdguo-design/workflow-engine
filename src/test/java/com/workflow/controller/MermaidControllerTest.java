package com.workflow.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflow.dto.MermaidParseRequest;
import com.workflow.dto.WorkflowCreateRequest;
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
class MermaidControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void parseMermaid() throws Exception {
        MermaidParseRequest request = new MermaidParseRequest();
        request.setMermaidSource("""
            flowchart TD
                A[Task A] --> B{Is OK?}
                B -->|yes| C[Task C]
            """);

        mockMvc.perform(post("/api/mermaid/parse")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nodes").isArray())
                .andExpect(jsonPath("$.edges").isArray())
                .andExpect(jsonPath("$.nodes.length()").value(3))
                .andExpect(jsonPath("$.edges.length()").value(2));
    }

    @Test
    void parseEmptyMermaid() throws Exception {
        MermaidParseRequest request = new MermaidParseRequest();
        request.setMermaidSource("");

        mockMvc.perform(post("/api/mermaid/parse")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nodes").isEmpty())
                .andExpect(jsonPath("$.edges").isEmpty());
    }

    @Test
    void importMermaidToWorkflow() throws Exception {
        WorkflowCreateRequest createReq = new WorkflowCreateRequest();
        createReq.setName("Mermaid Import Target");
        createReq.setGraphJson("{\"nodes\":[],\"edges\":[]}");

        String createResp = mockMvc.perform(post("/api/workflows")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long workflowId = objectMapper.readTree(createResp).get("id").asLong();

        MermaidParseRequest importReq = new MermaidParseRequest();
        importReq.setMermaidSource("""
            flowchart TD
                A[Start] --> B{Check}
                B -->|pass| C[Done]
            """);

        mockMvc.perform(post("/api/workflows/" + workflowId + "/import/mermaid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(importReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mermaidSource").isNotEmpty())
                .andExpect(jsonPath("$.nodes.length()").value(3))
                .andExpect(jsonPath("$.edges.length()").value(2))
                .andExpect(jsonPath("$.version").value(2));

        mockMvc.perform(get("/api/workflows/" + workflowId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mermaidSource").isNotEmpty());
    }

    @Test
    void importMermaidToNonExistentWorkflow() throws Exception {
        MermaidParseRequest importReq = new MermaidParseRequest();
        importReq.setMermaidSource("flowchart TD\n    A --> B");

        mockMvc.perform(post("/api/workflows/99999/import/mermaid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(importReq)))
                .andExpect(status().is5xxServerError());
    }
}
