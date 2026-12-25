package com.relay.backend.run.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.relay.backend.run.dto.WorkerLeaseToken;
import com.relay.backend.run.entity.QueueJob;
import com.relay.backend.run.entity.Run;
import com.relay.backend.run.entity.RunStatus;
import com.relay.backend.run.repository.QueueJobRepository;
import com.relay.backend.run.repository.RunRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class QueueOwnershipService {

    private final QueueJobRepository queueJobRepository;
    private final RunRepository runRepository;
    private final RetryPolicy retryPolicy;
    private final ObjectMapper objectMapper;

    public QueueOwnershipService(
            QueueJobRepository queueJobRepository,
            RunRepository runRepository,
            RetryPolicy retryPolicy,
            ObjectMapper objectMapper
    ) {
        this.queueJobRepository = queueJobRepository;
        this.runRepository = runRepository;
        this.retryPolicy = retryPolicy;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void completeJob(WorkerLeaseToken token) {
        Instant now = Instant.now();
        QueueJob job = loadAndValidateOwnership(token, now);

        Run run = runRepository.findByRunIdForUpdate(token.runId())
                .orElseThrow(() -> new IllegalStateException("Run not found: " + token.runId()));

        requireRunRunning(run, token.runId());

        job.complete();
        run.markSucceeded();
    }

    @Transactional
    public void handleFailure(
            WorkerLeaseToken token,
            boolean retryable,
            String error
    ) {
        Instant now = Instant.now();
        QueueJob job = loadAndValidateOwnership(token, now);

        Run run = runRepository.findByRunIdForUpdate(token.runId())
                .orElseThrow(() -> new IllegalStateException("Run not found: " + token.runId()));

        requireRunRunning(run, token.runId());

        String safeError = (error == null || error.isBlank())
                ? "Unspecified worker failure"
                : error;

        if (retryable && job.getAttempts() < job.getMaxAttempts()) {
            Instant nextRetryAt = retryPolicy.nextRetryTime(job.getAttempts());
            job.retry(nextRetryAt, safeError);
            run.requeueForRetry();
            return;
        }

        job.fail(safeError);
        ObjectNode errorJson = objectMapper.createObjectNode()
                .put("message", safeError);
        run.markFailed(errorJson);
    }

    private QueueJob loadAndValidateOwnership(
            WorkerLeaseToken token,
            Instant now
    ) {
        if (token == null) {
            throw new IllegalArgumentException("Worker lease token is required");
        }

        QueueJob job = queueJobRepository.findByIdForUpdate(token.jobId())
                .orElseThrow(() -> new IllegalStateException(
                        "Queue job not found: " + token.jobId()
                ));

        boolean ownsJob =
                job.getRunId().equals(token.runId())
                && job.getStatus().name().equals("PROCESSING")
                && token.workerId().equals(job.getLockedBy())
                && token.generation().equals(job.getLeaseGeneration())
                && job.getLeaseUntil() != null
                && job.getLeaseUntil().isAfter(now);

        if (!ownsJob) {
            throw new IllegalStateException(
                    "Job ownership lost. Stale worker operation rejected."
            );
        }

        return job;
    }

    private void requireRunRunning(Run run, String runId) {
        if (run.getStatus() != RunStatus.RUNNING) {
            throw new IllegalStateException(
                    "Run is not RUNNING; refusing queue transition: " + runId
            );
        }
    }
}
