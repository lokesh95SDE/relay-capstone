
package com.relay.backend.run.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Service
public class WorkerLeaseService {

    private static final Duration LEASE_DURATION =
            Duration.ofSeconds(60);

    private final JdbcTemplate jdbcTemplate;

    public WorkerLeaseService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public boolean renewLease(
            Long jobId,
            String workerId,
            Long generation
    ) {

        Instant now = Instant.now();
        Instant newLeaseUntil = now.plus(LEASE_DURATION);

        int updated = jdbcTemplate.update("""
            UPDATE queue_jobs
            SET heartbeat_at = ?,
                lease_until = ?,
                updated_at = ?
            WHERE id = ?
              AND status = 'processing'
              AND locked_by = ?
              AND lease_generation = ?
              AND lease_until > ?
              AND run_id = ?
            """,
                now,
                newLeaseUntil,
                now,
                jobId,
                workerId,
                generation,
                now
        );

        return updated == 1; //1 (true): Ownership is still valid and the lease was extended
    }
}
