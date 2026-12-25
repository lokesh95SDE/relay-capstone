package com.relay.backend.run.repository;

import com.relay.backend.run.entity.QueueJob;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.List;

public interface QueueJobRepository extends JpaRepository<QueueJob, Long> {

    Optional<QueueJob> findByRunId(String runId);

    @Query(value = """
        SELECT *
        FROM queue_jobs
        WHERE status = 'pending'
          AND available_at <= :currentTime
          AND attempts < max_attempts
        ORDER BY available_at ASC, created_at ASC
        LIMIT 1
        FOR UPDATE SKIP LOCKED
        """, nativeQuery = true)
    Optional<QueueJob> findNextAvailableJobForUpdate(
            @Param("currentTime") Instant currentTime
    );

    @Query(value = """
        SELECT *
        FROM queue_jobs
        WHERE status = 'processing'
          AND lease_until <= :now
        ORDER BY lease_until ASC
        LIMIT :batchSize
        FOR UPDATE SKIP LOCKED
        """, nativeQuery = true)
    List<QueueJob> findExpiredJobsForUpdate(
            @Param("now") Instant now,
            @Param("batchSize") int batchSize
    );

    @Query(value = """
        SELECT *
        FROM queue_jobs
        WHERE id = :jobId
        FOR UPDATE
        """, nativeQuery = true)
    Optional<QueueJob> findByIdForUpdate(@Param("jobId") Long jobId);
}
