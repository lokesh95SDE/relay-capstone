
package com.relay.backend.run.service;

import com.relay.backend.run.dto.QueueClaimResponse;
import com.relay.backend.run.entity.QueueJob;
import com.relay.backend.run.entity.Run;
import com.relay.backend.run.repository.QueueJobRepository;
import com.relay.backend.run.repository.RunRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;

@Service
public class QueueWorkerService {

    private static final Duration LEASE_DURATION =
            Duration.ofSeconds(60);

    private final QueueJobRepository queueJobRepository;
    private final RunRepository runRepository;

    public QueueWorkerService(
            QueueJobRepository queueJobRepository,
            RunRepository runRepository
    ) {
        this.queueJobRepository = queueJobRepository;
        this.runRepository = runRepository;
    }
//Within one transaction:
//1. The worker locks a pending job.
//2. It locks the associated Run.
//3. It marks the job PROCESSING.
//4. It marks the Run RUNNING.
//5. The transaction commits.
//If any operation fails, both status changes roll back.
//
//We are using the database as the coordination mechanism between workers.
    @Transactional
    public QueueClaimResponse claimNextJob(String workerId) {

        if (workerId == null || workerId.isBlank()) {
            throw new IllegalArgumentException(
                    "Worker ID cannot be blank"
            );
        }

        // 1. Find and lock the next available queue job.
        Instant now = Instant.now();

        QueueJob job = queueJobRepository
                .findNextAvailableJobForUpdate(now)
                .orElse(null);

        if (job == null) {
            return null;
        }

        // 2. Lock the corresponding Run.
        Run run = runRepository
                .findByRunIdForUpdate(job.getRunId())
                .orElseThrow(() -> new IllegalStateException(
                        "Run not found for queue job: " + job.getRunId()
                ));

        // 3. Validate the Run state.
        if (run.getStatus() !=
                com.relay.backend.run.entity.RunStatus.QUEUED) {
            throw new IllegalStateException(
                    "Queue job exists but Run is not QUEUED: "
                            + run.getRunId()
            );
        }

        // 4. Claim the queue job.
        Instant leaseUntil = now.plus(LEASE_DURATION);

        job.claim(workerId, leaseUntil);

        // 5. Transition the Run to RUNNING.
        run.markRunning();

        // Both entities are managed by the same transaction.
        // Changes are persisted together.

        return new QueueClaimResponse(
                job.getId(),
                job.getRunId(),
                workerId,
                job.getLeaseGeneration(),
                job.getLeaseUntil()
        );
    }
}
