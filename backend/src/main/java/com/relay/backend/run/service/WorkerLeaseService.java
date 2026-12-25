package com.relay.backend.run.service;

import com.relay.backend.run.dto.WorkerLeaseToken;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;

@Service
public class WorkerLeaseService {

    private final JdbcTemplate jdbcTemplate;

    @Value("${relay.queue.lease-duration-ms:60000}")
    private long leaseDurationMs;

    public WorkerLeaseService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public boolean renewLease(WorkerLeaseToken token) {
        if (token == null) {
            throw new IllegalArgumentException("Lease token is required");
        }
        if (leaseDurationMs <= 0) {
            throw new IllegalStateException("Queue lease duration must be positive");
        }

        Instant now = Instant.now();
        Instant newLeaseUntil = now.plusMillis(leaseDurationMs);

        int updated = jdbcTemplate.update("""
            UPDATE queue_jobs
               SET heartbeat_at = ?,
                   lease_until = ?,
                   updated_at = ?
             WHERE id = ?
               AND run_id = ?
               AND status = 'processing'
               AND locked_by = ?
               AND lease_generation = ?
               AND lease_until > ?
            """,
                Timestamp.from(now),
                Timestamp.from(newLeaseUntil),
                Timestamp.from(now),
                token.jobId(),
                token.runId(),
                token.workerId(),
                token.generation(),
                Timestamp.from(now)
        );

        // false means ownership is lost; the worker must stop processing.
        return updated == 1;
    }
}
