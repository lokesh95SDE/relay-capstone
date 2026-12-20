package com.relay.backend.workflow.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.relay.backend.workflow.dto.WorkflowResponse;
import com.relay.backend.workflow.service.WorkflowService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/workflows")
public class WorkflowController {

    private final WorkflowService workflowService;

    public WorkflowController(WorkflowService workflowService) {
        this.workflowService = workflowService;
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
}