package com.workflow.repository;

import com.workflow.entity.WorkflowDefinition;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkflowDefinitionRepository extends JpaRepository<WorkflowDefinition, Long> {
    Page<WorkflowDefinition> findByStatusNot(String status, Pageable pageable);
    Page<WorkflowDefinition> findByStatusNotAndNameContainingIgnoreCase(String status, String name, Pageable pageable);
}
