package com.workflow.dto;

import lombok.Data;
import java.util.List;

@Data
public class MermaidParseResponse {
    private List<NodeInfo> nodes;
    private List<EdgeInfo> edges;

    @Data
    public static class NodeInfo {
        private String id;
        private String type;
        private String label;
        private Double positionX;
        private Double positionY;
    }

    @Data
    public static class EdgeInfo {
        private String id;
        private String source;
        private String target;
        private String label;
    }
}
