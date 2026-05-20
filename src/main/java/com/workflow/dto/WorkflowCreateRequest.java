package com.workflow.dto;

import lombok.Data;

@Data
public class WorkflowCreateRequest {
    private String name;
    private String graphJson;
    private String mermaidSource;
}
