package com.workflow.service;

import com.workflow.dto.MermaidParseResponse;
import com.workflow.dto.MermaidParseResponse.*;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class MermaidParser {

    // 节点形状: ()=开始/结束, {}=条件, []=任务
    // 标签内部用 [^->]* 匹配，排除箭头字符，避免越过边界的 --> 匹配
    private static final Pattern NODE_PATTERN = Pattern.compile(
            "(\\w+)\\s*([\\[\\{\\(]+)([^->]*)([\\]\\}\\)]+)"
    );

    private static final Pattern EDGE_WITH_LABEL_PATTERN = Pattern.compile(
            "(\\w+)(?:\\s*[\\[\\{\\(][^->]*[\\]\\}\\))])?\\s*-+->\\s*\\|([^|]*)\\|\\s*(\\w+)(?:\\s*[\\[\\{\\(][^->]*[\\]\\}\\))])?"
    );

    private static final Pattern EDGE_PATTERN = Pattern.compile(
            "(\\w+)(?:\\s*[\\[\\{\\(][^->]*[\\]\\}\\))])?\\s*-+->\\s*(\\w+)(?:\\s*[\\[\\{\\(][^->]*[\\]\\}\\))])?"
    );

    public MermaidParseResponse parse(String mermaidSource) {
        MermaidParseResponse response = new MermaidParseResponse();

        Map<String, NodeInfo> nodeMap = new LinkedHashMap<>();
        List<EdgeInfo> edges = new ArrayList<>();

        String[] lines = mermaidSource.split("\n");

        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("flowchart") || line.startsWith("graph")) {
                continue;
            }

            extractNodesFromLine(line, nodeMap);

            if (!line.contains("-->")) {
                continue;
            }

            Matcher edgeWithLabel = EDGE_WITH_LABEL_PATTERN.matcher(line);
            if (edgeWithLabel.find()) {
                String sourceId = edgeWithLabel.group(1);
                String label = edgeWithLabel.group(2).trim();
                String targetId = edgeWithLabel.group(3);

                ensureNode(nodeMap, sourceId);
                ensureNode(nodeMap, targetId);

                EdgeInfo edge = new EdgeInfo();
                edge.setId("edge_" + sourceId + "_" + targetId);
                edge.setSource(sourceId);
                edge.setTarget(targetId);
                edge.setLabel(label);
                edges.add(edge);
                continue;
            }

            Matcher edgeMatcher = EDGE_PATTERN.matcher(line);
            if (edgeMatcher.find()) {
                String sourceId = edgeMatcher.group(1);
                String targetId = edgeMatcher.group(2);

                ensureNode(nodeMap, sourceId);
                ensureNode(nodeMap, targetId);

                EdgeInfo edge = new EdgeInfo();
                edge.setId("edge_" + sourceId + "_" + targetId);
                edge.setSource(sourceId);
                edge.setTarget(targetId);
                edge.setLabel("");
                edges.add(edge);
            }
        }

        assignStartEndNodes(nodeMap);
        assignPositions(nodeMap);

        response.setNodes(new ArrayList<>(nodeMap.values()));
        response.setEdges(edges);
        return response;
    }

    private void extractNodesFromLine(String line, Map<String, NodeInfo> nodeMap) {
        Matcher nodeMatcher = NODE_PATTERN.matcher(line);
        while (nodeMatcher.find()) {
            String nodeId = nodeMatcher.group(1);
            String shapeStart = nodeMatcher.group(2);
            String label = nodeMatcher.group(3).trim();

            String type = determineNodeType(shapeStart);
            NodeInfo existing = nodeMap.get(nodeId);
            if (existing != null) {
                existing.setType(type);
                existing.setLabel(label);
            } else {
                nodeMap.put(nodeId, createNodeInfo(nodeId, type, label));
            }
        }
    }

    private void ensureNode(Map<String, NodeInfo> nodeMap, String id) {
        if (!nodeMap.containsKey(id)) {
            nodeMap.put(id, createNodeInfo(id, "TASK", id));
        }
    }

    private String determineNodeType(String shapeStart) {
        if (shapeStart.contains("(")) return "START";
        if (shapeStart.contains("{")) return "CONDITION";
        return "TASK";
    }

    private void assignStartEndNodes(Map<String, NodeInfo> nodeMap) {
        List<NodeInfo> circleNodes = nodeMap.values().stream()
                .filter(n -> "START".equals(n.getType()))
                .toList();

        boolean first = true;
        for (NodeInfo node : circleNodes) {
            if (first) {
                node.setType("START");
                first = false;
            } else {
                node.setType("END");
            }
        }

        if (nodeMap.values().stream().noneMatch(n -> "START".equals(n.getType()))) {
            Optional<NodeInfo> firstNode = nodeMap.values().stream().findFirst();
            firstNode.ifPresent(n -> n.setType("START"));
        }
        if (nodeMap.values().stream().noneMatch(n -> "END".equals(n.getType()))) {
            Optional<NodeInfo> lastNode = nodeMap.values().stream().reduce((a, b) -> b);
            lastNode.ifPresent(n -> {
                if (!"START".equals(n.getType())) {
                    n.setType("END");
                }
            });
        }
    }

    private void assignPositions(Map<String, NodeInfo> nodeMap) {
        int index = 0;
        for (NodeInfo node : nodeMap.values()) {
            node.setPositionX(100.0);
            node.setPositionY(index * 120.0);
            index++;
        }
    }

    private NodeInfo createNodeInfo(String id, String type, String label) {
        NodeInfo info = new NodeInfo();
        info.setId(id);
        info.setType(type);
        info.setLabel(label);
        return info;
    }
}
