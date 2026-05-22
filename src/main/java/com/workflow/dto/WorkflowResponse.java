package com.workflow.dto;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class WorkflowResponse {
    private Long id;
    private String name;
    private Integer version;
    private String graphJson;
    private String mermaidSource;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private LocalDateTime publishTime;
    private List<NodeDefinitionResponse> nodes;
    private List<EdgeDefinitionResponse> edges;

    @Data
    public static class NodeDefinitionResponse {
        private Long id;
        private String nodeId;
        private String nodeType;
        private String name;
        private String description;
        private Double positionX;
        private Double positionY;
        private String config;
        private String inputSchema;
        private String outputSchema;
    }

    @Data
    public static class EdgeDefinitionResponse {
        private Long id;
        private String edgeId;
        private String sourceNodeId;
        private String targetNodeId;
        private String label;
        private String ruleType;
        private String ruleConfig;
        private String conditionGroup;
        private Boolean isDefault;
    }
}
