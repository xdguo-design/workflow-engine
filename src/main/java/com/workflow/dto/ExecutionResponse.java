package com.workflow.dto;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class ExecutionResponse {
    private Long id;
    private Long workflowId;
    private String status;
    private String context;
    private String errorMessage;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private List<String> executedNodeIds;
    private List<String> executedEdgeIds;
    private List<ExecutionStepResponse> steps;
}
