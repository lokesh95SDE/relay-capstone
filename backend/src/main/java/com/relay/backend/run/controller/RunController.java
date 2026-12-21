package com.relay.backend.run.controller;

import com.relay.backend.run.dto.CreateRunRequest;
import com.relay.backend.run.dto.RunResponse;
import com.relay.backend.run.service.RunService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/workflows/{workflowId}/runs")
public class RunController {

    private final RunService runService;

    public RunController(RunService runService) {
        this.runService = runService;
    }

    @PostMapping
    public ResponseEntity<RunResponse> createRun(
            @PathVariable String workflowId,
            @RequestBody(required = false) CreateRunRequest request
    ) {

        RunResponse response =
                runService.createRun(workflowId, request);

        return ResponseEntity
                .status(HttpStatus.ACCEPTED)
                .body(response);
    }
}