package com.relay.backend.workflow.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.relay.backend.workflow.dto.WorkflowResponse;
import com.relay.backend.workflow.service.WorkflowService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.relay.backend.workflow.dto.WorkflowVersionResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import java.util.List;
import com.relay.backend.workflow.dto.WorkflowDetailResponse;

@RestController
@RequestMapping("/workflows")
public class WorkflowController {

    private final WorkflowService workflowService;

    public WorkflowController(WorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @PostMapping("/{workflowId}/versions/draft")
    public ResponseEntity<WorkflowVersionResponse> createDraftVersion(
            @PathVariable String workflowId
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(workflowService.createDraftVersion(workflowId));
    }

    @PutMapping("/{workflowId}/versions/{versionNumber}")
    public ResponseEntity<WorkflowVersionResponse> updateDraftVersion(
            @PathVariable String workflowId,
            @PathVariable Integer versionNumber,
            @RequestBody JsonNode definition
    ) {
        return ResponseEntity.ok(
                workflowService.updateDraftVersion(
                        workflowId,
                        versionNumber,
                        definition
                )
        );
    }

    @PostMapping
    public ResponseEntity<WorkflowResponse> createWorkflow(
            @RequestBody JsonNode definition
    ) {

        WorkflowResponse response =
                workflowService.createWorkflow(definition);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }


    @GetMapping
    public ResponseEntity<List<WorkflowResponse>> getAllWorkflows() {

        return ResponseEntity.ok(
                workflowService.getAllWorkflows()
        );
    }

    @GetMapping("/{workflowId}")
    public ResponseEntity<WorkflowDetailResponse> getWorkflowById(@PathVariable String workflowId) {
        return ResponseEntity.ok(
                workflowService.getWorkflowById(workflowId)
        );
    }

    @PostMapping("/{workflowId}/publish")
    public ResponseEntity<WorkflowResponse> publishWorkflow(
            @PathVariable String workflowId
    ) {
        return ResponseEntity.ok(
                workflowService.publishWorkflow(workflowId)
        );
    }
}
