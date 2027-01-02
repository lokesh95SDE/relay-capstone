package com.relay.backend.run.controller;

import com.relay.backend.run.dto.CreateRunRequest;
import com.relay.backend.run.dto.RunResponse;
import com.relay.backend.run.dto.RunTraceResponse;
import com.relay.backend.run.service.RunService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class RunController {

    private final RunService runService;

    public RunController(RunService runService) {
        this.runService = runService;
    }

    @PostMapping({"/workflows/{workflowId}/runs", "/workflows/{workflowId}/trigger"})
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

    @GetMapping("/runs/{runId}")
    public ResponseEntity<RunTraceResponse> getRunTrace(
            @PathVariable String runId
    ) {
        return ResponseEntity.ok(runService.getRunTrace(runId));
    }

    @GetMapping("/runs")
    public ResponseEntity<List<RunResponse>> listRuns(
            @RequestParam(required = false) String workflowId
    ) {
        return ResponseEntity.ok(runService.listRuns(workflowId));
    }

    @PostMapping("/runs/{runId}/cancel")
    public ResponseEntity<RunResponse> cancelRun(
            @PathVariable String runId
    ) {
        return ResponseEntity.ok(runService.cancelRun(runId));
    }
}