package com.workflow.service;

import com.workflow.dto.MermaidParseResponse;
import com.workflow.dto.MermaidParseResponse.*;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class MermaidParserTest {

    private final MermaidParser parser = new MermaidParser();

    @Test
    void parseSimpleFlowchart() {
        String mermaid = """
            flowchart TD
                A[Task A] --> B{Is OK?}
                B -->|yes| C[Task C]
                B -->|no| D[Task D]
                C --> E((End))
                D --> E
            """;

        MermaidParseResponse result = parser.parse(mermaid);

        assertEquals(5, result.getNodes().size());
        assertEquals(5, result.getEdges().size());

        Map<String, NodeInfo> nodeMap = result.getNodes().stream()
                .collect(Collectors.toMap(NodeInfo::getId, n -> n));

        assertEquals("TASK", nodeMap.get("A").getType());
        assertEquals("Task A", nodeMap.get("A").getLabel());
        assertEquals("CONDITION", nodeMap.get("B").getType());
        assertEquals("START", nodeMap.get("E").getType());
    }

    @Test
    void parseEmptyInput() {
        MermaidParseResponse result = parser.parse("");
        assertTrue(result.getNodes().isEmpty());
        assertTrue(result.getEdges().isEmpty());
    }

    @Test
    void parseOnlyHeader() {
        MermaidParseResponse result = parser.parse("flowchart TD");
        assertTrue(result.getNodes().isEmpty());
    }

    @Test
    void parseNodesWithDifferentShapes() {
        String mermaid = """
            flowchart LR
                A[Rectangle] --> B{Diamond}
                B --> C((Circle))
            """;

        MermaidParseResponse result = parser.parse(mermaid);

        Map<String, NodeInfo> nodeMap = result.getNodes().stream()
                .collect(Collectors.toMap(NodeInfo::getId, n -> n));

        assertEquals("TASK", nodeMap.get("A").getType());
        assertEquals("Rectangle", nodeMap.get("A").getLabel());
        assertEquals("CONDITION", nodeMap.get("B").getType());
        assertEquals("START", nodeMap.get("C").getType());
    }

    @Test
    void parseEdgesWithLabels() {
        String mermaid = """
            flowchart TD
                A -->|score >= 60| B
                A -->|score < 60| C
            """;

        MermaidParseResponse result = parser.parse(mermaid);
        List<EdgeInfo> edges = result.getEdges();

        assertEquals(2, edges.size());
        assertTrue(edges.stream().anyMatch(e -> "score >= 60".equals(e.getLabel())));
        assertTrue(edges.stream().anyMatch(e -> "score < 60".equals(e.getLabel())));
    }

    @Test
    void nodesHavePositions() {
        String mermaid = """
            flowchart TD
                A --> B
            """;

        MermaidParseResponse result = parser.parse(mermaid);

        for (NodeInfo node : result.getNodes()) {
            assertNotNull(node.getPositionX());
            assertNotNull(node.getPositionY());
        }
    }

    @Test
    void parseGraphKeyword() {
        String mermaid = """
            graph TD
                A[Task A] --> B[Task B]
            """;

        MermaidParseResponse result = parser.parse(mermaid);
        assertEquals(2, result.getNodes().size());
        assertEquals(1, result.getEdges().size());
    }

    @Test
    void parseComplexFlowchart() {
        String mermaid = """
            flowchart TD
                A[Start] --> B{Check}
                B -->|yes| C[Task 1]
                B -->|no| D[Task 2]
                C --> E((End))
                D --> E
                F[Orphan] --> C
            """;

        MermaidParseResponse result = parser.parse(mermaid);
        assertEquals(6, result.getNodes().size());
        assertEquals(6, result.getEdges().size());
    }

    @Test
    void parseNodeWithoutEdges() {
        String mermaid = """
            flowchart TD
                A[Standalone]
            """;

        MermaidParseResponse result = parser.parse(mermaid);
        assertEquals(1, result.getNodes().size());
        assertEquals("A", result.getNodes().get(0).getId());
        assertEquals("Standalone", result.getNodes().get(0).getLabel());
    }

    @Test
    void parseEdgeWithoutNodeShapes() {
        String mermaid = """
            flowchart TD
                A --> B
                B --> C
            """;

        MermaidParseResponse result = parser.parse(mermaid);
        assertEquals(3, result.getNodes().size());
        assertEquals(2, result.getEdges().size());

        Map<String, NodeInfo> nodeMap = result.getNodes().stream()
                .collect(Collectors.toMap(NodeInfo::getId, n -> n));
        assertEquals("START", nodeMap.get("A").getType());
        assertEquals("TASK", nodeMap.get("B").getType());
        assertEquals("END", nodeMap.get("C").getType());
    }

    @Test
    void positionsAreSequential() {
        String mermaid = """
            flowchart TD
                A --> B
                B --> C
            """;

        MermaidParseResponse result = parser.parse(mermaid);
        List<NodeInfo> nodes = result.getNodes();

        assertEquals(0.0, nodes.get(0).getPositionY());
        assertEquals(120.0, nodes.get(1).getPositionY());
        assertEquals(240.0, nodes.get(2).getPositionY());
        for (NodeInfo node : nodes) {
            assertEquals(100.0, node.getPositionX());
        }
    }

    @Test
    void parseDirectionLR() {
        String mermaid = """
            flowchart LR
                A[Start] --> B[End]
            """;

        MermaidParseResponse result = parser.parse(mermaid);
        assertEquals(2, result.getNodes().size());
        assertEquals(1, result.getEdges().size());
    }

    @Test
    void singleCircleNodeBecomesStart() {
        String mermaid = """
            flowchart TD
                A((Only))
            """;

        MermaidParseResponse result = parser.parse(mermaid);
        assertEquals(1, result.getNodes().size());
        assertEquals("START", result.getNodes().get(0).getType());
    }

    @Test
    void multipleCircleNodesFirstStartLastEnd() {
        String mermaid = """
            flowchart TD
                A((Circle A)) --> B[Task]
                B --> C((Circle C))
            """;

        MermaidParseResponse result = parser.parse(mermaid);
        Map<String, NodeInfo> nodeMap = result.getNodes().stream()
                .collect(Collectors.toMap(NodeInfo::getId, n -> n));

        assertEquals("START", nodeMap.get("A").getType());
        assertEquals("END", nodeMap.get("C").getType());
    }
}
