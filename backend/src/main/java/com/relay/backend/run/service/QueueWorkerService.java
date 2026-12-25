package com.relay.backend.run.service;

import com.relay.backend.run.dto.QueueClaimResponse;
import com.relay.backend.run.entity.QueueJob;
import com.relay.backend.run.entity.Run;
import com.relay.backend.run.entity.RunStatus;
import com.relay.backend.run.repository.QueueJobRepository;
import com.relay.backend.run.repository.RunRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class QueueWorkerService {

    private final QueueJobRepository queueJobRepository;
    private final RunRepository runRepository;

    @Value("${relay.queue.lease-duration-ms:60000}")
    private long leaseDurationMs;

    public QueueWorkerService(
            QueueJobRepository queueJobRepository,
            RunRepository runRepository
    ) {
        this.queueJobRepository = queueJobRepository;
        this.runRepository = runRepository;
    }

    @Transactional
    public QueueClaimResponse claimNextJob(String workerId) {
        if (workerId == null || workerId.isBlank() || workerId.length() > 100) {
            throw new IllegalArgumentException("Worker ID must contain 1-100 characters");
        }
        if (leaseDurationMs <= 0) {
            throw new IllegalStateException("Queue lease duration must be positive");
        }

        Instant now = Instant.now();

        QueueJob job = queueJobRepository
                .findNextAvailableJobForUpdate(now)
                .orElse(null);

        if (job == null) {
            return null;
        }

        Run run = runRepository.findByRunIdForUpdate(job.getRunId())
                .orElseThrow(() -> new IllegalStateException(
                        "Run not found for queue job: " + job.getRunId()
                ));

        if (run.getStatus() != RunStatus.QUEUED) {
            throw new IllegalStateException(
                    "Queue job exists but Run is not QUEUED: " + run.getRunId()
            );
        }

        Instant leaseUntil = now.plusMillis(leaseDurationMs);
        job.claim(workerId, leaseUntil);
        run.markRunning();

        return new QueueClaimResponse(
                job.getId(),
                job.getRunId(),
                workerId,
                job.getLeaseGeneration(),
                job.getLeaseUntil()
        );
    }
}
