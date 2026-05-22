package com.workflow.controller;

import com.workflow.dto.WorkflowCreateRequest;
import com.workflow.dto.WorkflowResponse;
import com.workflow.dto.WorkflowUpdateRequest;
import com.workflow.service.WorkflowService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/workflows")
@RequiredArgsConstructor
public class WorkflowController {

    private final WorkflowService workflowService;

    @PostMapping
    public ResponseEntity<WorkflowResponse> create(@RequestBody WorkflowCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(workflowService.createWorkflow(request));
    }

    @GetMapping
    public ResponseEntity<Page<WorkflowResponse>> list(Pageable pageable,
                                                        @RequestParam(required = false) String name) {
        if (name != null && !name.isBlank()) {
            return ResponseEntity.ok(workflowService.searchWorkflows(name, pageable));
        }
        return ResponseEntity.ok(workflowService.listWorkflows(pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<WorkflowResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(workflowService.getWorkflow(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<WorkflowResponse> update(@PathVariable Long id,
                                                    @RequestBody WorkflowUpdateRequest request) {
        return ResponseEntity.ok(workflowService.updateWorkflow(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        workflowService.deleteWorkflow(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/publish")
    public ResponseEntity<WorkflowResponse> publish(@PathVariable Long id) {
        return ResponseEntity.ok(workflowService.publishWorkflow(id));
    }

    @PostMapping("/{id}/unpublish")
    public ResponseEntity<WorkflowResponse> unpublish(@PathVariable Long id) {
        return ResponseEntity.ok(workflowService.unpublishWorkflow(id));
    }

    @GetMapping("/published")
    public ResponseEntity<java.util.List<WorkflowResponse>> listPublished() {
        return ResponseEntity.ok(workflowService.listPublishedWorkflows());
    }
}
