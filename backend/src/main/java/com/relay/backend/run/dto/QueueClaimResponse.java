package com.relay.backend.run.dto;

import java.time.Instant;

public record QueueClaimResponse(
        Long jobId,
        String runId,
        String workerId,
        Long leaseGeneration,
        Instant leaseUntil
) {}