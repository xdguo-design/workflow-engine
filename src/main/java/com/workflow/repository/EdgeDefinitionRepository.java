package com.workflow.repository;

import com.workflow.entity.EdgeDefinition;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface EdgeDefinitionRepository extends JpaRepository<EdgeDefinition, Long> {
    List<EdgeDefinition> findByWorkflowId(Long workflowId);
    void deleteByWorkflowId(Long workflowId);
}
