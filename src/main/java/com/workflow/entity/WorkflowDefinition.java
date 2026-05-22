package com.workflow.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "workflow_definition")
public class WorkflowDefinition {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    private Integer version = 1;

    @Column(columnDefinition = "TEXT")
    private String graphJson;

    @Column(columnDefinition = "TEXT")
    private String mermaidSource;

    @Column(nullable = false)
    private String status = "DRAFT";

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private LocalDateTime publishTime;

    @PrePersist
    protected void onCreate() {
        createTime = LocalDateTime.now();
        updateTime = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updateTime = LocalDateTime.now();
    }
}
