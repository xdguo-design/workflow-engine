package com.workflow.dto;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class NodeExecutionResponse {
    private Long id;
    private Long executionId;
    private String nodeId;
    private String nodeName;
    private String nodeType;
    private String status;
    private String inputData;
    private String outputData;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
}
