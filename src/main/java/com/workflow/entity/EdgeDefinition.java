package com.workflow.entity;

import jakarta.persistence.*;
import lombok.Data;

@Data
@Entity
@Table(name = "edge_definition")
public class EdgeDefinition {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long workflowId;

    @Column(nullable = false)
    private String edgeId;

    @Column(nullable = false)
    private String sourceNodeId;

    @Column(nullable = false)
    private String targetNodeId;

    private String label;

    /** 规则类型：EXPRESSION / HTTP / METHOD */
    private String ruleType = "EXPRESSION";

    /** 规则配置：表达式内容 / HTTP URL / Spring Bean 方法名 */
    @Column(columnDefinition = "TEXT")
    private String ruleConfig;

    @Deprecated
    @Column(columnDefinition = "TEXT")
    private String conditionGroup;

    private Boolean isDefault = false;
}
