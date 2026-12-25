package com.relay.backend.run.service;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.relay.backend.run.entity.QueueJob;
import com.relay.backend.run.entity.QueueJobStatus;
import com.relay.backend.run.entity.Run;
import com.relay.backend.run.entity.RunStatus;
import com.relay.backend.run.repository.QueueJobRepository;
import com.relay.backend.run.repository.RunRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class QueueRecoveryService {

    private final QueueJobRepository queueJobRepository;
    private final RunRepository runRepository;
    private final RetryPolicy retryPolicy;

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

        Instant now = Instant.now();

        List<QueueJob> expiredJobs =
                queueJobRepository.findExpiredJobsForUpdate(
                        QueueJobStatus.PROCESSING,
                        now
                );

        int recovered = 0;

        for (QueueJob job : expiredJobs) {

            Run run = runRepository
                    .findByRunIdForUpdate(job.getRunId())
                    .orElseThrow(() -> new IllegalStateException(
                            "Run not found: " + job.getRunId()
                    ));

            if (job.getAttempts() >= job.getMaxAttempts()) {

                String error = "Worker lease expired; retry limit exhausted";
                job.fail(error);

                if (run.getStatus() == RunStatus.RUNNING) {
                    run.markFailed(
                            JsonNodeFactory.instance.objectNode()
                                    .put("message", error)
                    );
                }

            } else {

                Instant nextRetryAt = retryPolicy.nextRetryTime(job.getAttempts());
                job.requeueAfterLeaseExpiry(nextRetryAt, "Worker lease expired");

                if (run.getStatus() == RunStatus.RUNNING) {
                    run.requeueForRetry();
                }
            }

            recovered++;
        }

        return recovered;
    }
}