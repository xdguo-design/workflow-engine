package com.workflow.dto;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ExecutionStepResponse {
    private int stepIndex;
    private String nodeId;
    private String nodeName;
    private String nodeType;
    private String edgeId;
    private String inputContext;
    private String outputContext;
    private String ruleMatched;
    private LocalDateTime timestamp;
}
