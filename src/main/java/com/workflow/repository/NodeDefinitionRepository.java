package com.workflow.repository;

import com.workflow.entity.NodeDefinition;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NodeDefinitionRepository extends JpaRepository<NodeDefinition, Long> {
    List<NodeDefinition> findByWorkflowId(Long workflowId);
    void deleteByWorkflowId(Long workflowId);
}
