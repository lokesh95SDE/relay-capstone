package com.relay.backend.run.dto;

public record WorkerLeaseToken(
        Long jobId,
        String runId,
        String workerId,
        Long generation
) {}

//In your project structure, QueueClaimResponse lives under run/dto, and WorkerLeaseToken
// is the same kind of immutable data carrier passed between services during job execution, heartbeats, retries, and completion.
//Once created, you can pass WorkerLeaseToken token into methods like WorkerLeaseService.renewLease(token)
// and QueueOwnershipService.completeJob(token) instead of repeating the four separate
// parameters (jobId, runId, workerId, generation) every time.