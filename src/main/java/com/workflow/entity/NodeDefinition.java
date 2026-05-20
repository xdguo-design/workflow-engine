package com.workflow.entity;

import jakarta.persistence.*;
import lombok.Data;

@Data
@Entity
@Table(name = "node_definition")
public class NodeDefinition {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long workflowId;

    @Column(nullable = false)
    private String nodeId;

    @Column(nullable = false)
    private String nodeType;

    private String name;

    private String description;

    private Double positionX;

    private Double positionY;

    @Column(columnDefinition = "TEXT")
    private String config;

    /** 入参 Schema（START 节点）：JSON Schema 格式 */
    @Column(columnDefinition = "TEXT")
    private String inputSchema;

    /** 出参 Schema（END 节点）：JSON Schema 格式 */
    @Column(columnDefinition = "TEXT")
    private String outputSchema;
}
