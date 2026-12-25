package com.relay.backend.run.service;

import com.relay.backend.run.dto.WorkerLeaseToken;
import com.relay.backend.run.entity.Run;
import com.relay.backend.run.repository.RunRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.sql.Timestamp;
import java.time.Instant;

@Service
public class QueueOwnershipService {

    private final JdbcTemplate jdbcTemplate;
    private final RunRepository runRepository;
    private final RetryPolicy retryPolicy;
    private final ObjectMapper objectMapper; // for serializing error JSON

    public QueueOwnershipService(
            JdbcTemplate jdbcTemplate,
            RunRepository runRepository,
            RetryPolicy retryPolicy,
            ObjectMapper objectMapper
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.runRepository = runRepository;
        this.retryPolicy = retryPolicy;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void completeJob(
            Long jobId,
            String runId,
            String workerId,
            Long generation
    ) {

        Instant now = Instant.now();

        int updated = jdbcTemplate.update("""
            UPDATE queue_jobs
            SET status = 'completed',
                locked_by = NULL,
                lease_until = NULL,
                heartbeat_at = NULL,
                updated_at = ?
            WHERE id = ?
              AND status = 'processing'
              AND locked_by = ?
              AND lease_generation = ?
              AND lease_until > ?
              AND run_id = ?
            """,
                now,
                jobId,
                workerId,
                generation,
                now,
                runId
        );

        if (updated != 1) {
            throw new IllegalStateException(
                    "Job ownership lost. Completion rejected."
            );
        }
        // Lock and update the Run in the same transaction
        Run run = runRepository.findByRunIdForUpdate(runId)
                .orElseThrow();
        run.markSucceeded();
    }

    private void requeueWithBackoff(
            WorkerLeaseToken token,
            Instant nextRetryAt,
            String error,
            Instant now
    ) {
        int updated = jdbcTemplate.update(
                """
                UPDATE queue_jobs
                   SET status = 'pending',
                       available_at = ?,
                       last_error = ?,
                       locked_by = NULL,
                       lease_until = NULL,
                       heartbeat_at = NULL,
                       updated_at = ?
                 WHERE id = ?
                   AND status = 'processing'
                   AND locked_by = ?
                   AND lease_generation = ?
                   AND lease_until > ?
                   AND run_id = ?
                """,
                Timestamp.from(nextRetryAt),
                error,
                Timestamp.from(now),
                token.jobId(),
                token.workerId(),
                token.generation(),
                Timestamp.from(now)
        );

        if (updated != 1) {
            throw new IllegalStateException("Job ownership lost. Retry rejected.");
        }

        Run run = runRepository.findByRunIdForUpdate(token.runId())
                .orElseThrow(() -> new IllegalStateException("Run not found: " + token.runId()));
        run.requeueForRetry();
    }



    private void failPermanently(
            WorkerLeaseToken token,
            String error,
            Instant now
    ) {
        int updated = jdbcTemplate.update(
                """
                UPDATE queue_jobs
                   SET status = 'failed',
                       last_error = ?,
                       locked_by = NULL,
                       lease_until = NULL,
                       heartbeat_at = NULL,
                       updated_at = ?
                 WHERE id = ?
                   AND status = 'processing'
                   AND locked_by = ?
                   AND lease_generation = ?
                   AND lease_until > ?
                """,
                error,
                Timestamp.from(now),
                token.jobId(),
                token.workerId(),
                token.generation(),
                Timestamp.from(now)
        );

        if (updated != 1) {
            throw new IllegalStateException("Job ownership lost. Failure update rejected.");
        }

        Run run = runRepository.findByRunIdForUpdate(token.runId())
                .orElseThrow(() -> new IllegalStateException("Run not found: " + token.runId()));

        ObjectNode errorJson = objectMapper.createObjectNode().put("message", error);
        run.markFailed(errorJson);
    }

    @Transactional
    public void handleFailure(
            WorkerLeaseToken token,
            int attempts,
            int maxAttempts,
            boolean retryable,
            String error
    ) {
        Instant now = Instant.now();

        if (retryable && attempts < maxAttempts) {
            Instant nextRetryAt = retryPolicy.nextRetryTime(attempts);
            requeueWithBackoff(token, nextRetryAt, error, now);
        } else {
            failPermanently(token, error, now);
        }
    }

}