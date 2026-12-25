package com.relay.backend.run.controller;

import com.relay.backend.run.dto.QueueClaimResponse;
import com.relay.backend.run.service.QueueWorkerService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal/workers")
public class QueueWorkerController {

    private final QueueWorkerService queueWorkerService;

    public QueueWorkerController(
            QueueWorkerService queueWorkerService
    ) {
        this.queueWorkerService = queueWorkerService;
    }

    @PostMapping("/{workerId}/claim")
    public ResponseEntity<QueueClaimResponse> claimNextJob(
            @PathVariable String workerId
    ) {
        QueueClaimResponse response =
                queueWorkerService.claimNextJob(workerId);

        if (response == null) {
            return ResponseEntity.noContent().build();
        }

        return ResponseEntity.ok(response);
    }
}