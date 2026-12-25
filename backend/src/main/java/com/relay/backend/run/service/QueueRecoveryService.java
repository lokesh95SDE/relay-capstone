package com.relay.backend.run.service;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.relay.backend.run.entity.QueueJob;
import com.relay.backend.run.entity.Run;
import com.relay.backend.run.entity.RunStatus;
import com.relay.backend.run.repository.QueueJobRepository;
import com.relay.backend.run.repository.RunRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class QueueRecoveryService {

    private final QueueJobRepository queueJobRepository;
    private final RunRepository runRepository;
    private final RetryPolicy retryPolicy;

    @Value("${relay.queue.recovery-batch-size:100}")
    private int recoveryBatchSize;

    public QueueRecoveryService(
            QueueJobRepository queueJobRepository,
            RunRepository runRepository,
            RetryPolicy retryPolicy
    ) {
        this.queueJobRepository = queueJobRepository;
        this.runRepository = runRepository;
        this.retryPolicy = retryPolicy;
    }

    @Transactional
    public int recoverExpiredJobs() {
        if (recoveryBatchSize <= 0) {
            throw new IllegalStateException("Recovery batch size must be positive");
        }

        Instant now = Instant.now();

        List<QueueJob> expiredJobs =
                queueJobRepository.findExpiredJobsForUpdate(now, recoveryBatchSize);

        int recovered = 0;

        for (QueueJob job : expiredJobs) {
            Run run = runRepository.findByRunIdForUpdate(job.getRunId())
                    .orElseThrow(() -> new IllegalStateException(
                            "Run not found for expired job: " + job.getRunId()
                    ));

            if (run.getStatus() != RunStatus.RUNNING) {
                // Fail fast and roll back the batch: this is an invariant violation
                // requiring investigation, not a condition to silently hide.
                throw new IllegalStateException(
                        "Expired processing job has non-RUNNING Run: " + job.getRunId()
                );
            }

            String error = "Worker lease expired";

            if (job.getAttempts() >= job.getMaxAttempts()) {
                job.fail(error + "; retry limit exhausted");
                run.markFailed(
                        JsonNodeFactory.instance.objectNode()
                                .put("message", error + "; retry limit exhausted")
                );
            } else {
                Instant nextRetryAt = retryPolicy.nextRetryTime(job.getAttempts());
                job.requeueAfterLeaseExpiry(nextRetryAt, error);
                run.requeueForRetry();
            }

            recovered++;
        }

        return recovered;
    }
}
