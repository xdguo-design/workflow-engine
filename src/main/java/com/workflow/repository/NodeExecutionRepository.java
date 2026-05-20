package com.workflow.repository;

import com.workflow.entity.NodeExecution;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NodeExecutionRepository extends JpaRepository<NodeExecution, Long> {
    List<NodeExecution> findByExecutionId(Long executionId);
}
