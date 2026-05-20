package com.workflow.controller;

import com.workflow.dto.ExecuteRequest;
import com.workflow.dto.ExecutionResponse;
import com.workflow.dto.NodeExecutionResponse;
import com.workflow.service.WorkflowEngine;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ExecutionController {

    private final WorkflowEngine engine;

    @PostMapping("/workflows/{id}/execute")
    public ResponseEntity<ExecutionResponse> execute(@PathVariable Long id,
                                                      @RequestBody(required = false) ExecuteRequest request) {
        return ResponseEntity.ok(engine.execute(id, request != null ? request.getContext() : null));
    }

    @GetMapping("/executions/{id}")
    public ResponseEntity<ExecutionResponse> getExecution(@PathVariable Long id) {
        return ResponseEntity.ok(engine.getExecution(id));
    }

    @GetMapping("/executions/{id}/nodes")
    public ResponseEntity<List<NodeExecutionResponse>> getNodeExecutions(@PathVariable Long id) {
        return ResponseEntity.ok(engine.getNodeExecutions(id));
    }

    @PostMapping("/executions/{id}/cancel")
    public ResponseEntity<ExecutionResponse> cancel(@PathVariable Long id) {
        return ResponseEntity.ok(engine.cancelExecution(id));
    }
}
