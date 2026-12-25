
package com.relay.backend.run.repository;

import com.relay.backend.run.entity.QueueJob;
import com.relay.backend.run.entity.QueueJobStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface QueueJobRepository
        extends JpaRepository<QueueJob, Long> {

    Optional<QueueJob> findByRunId(String runId);

    List<QueueJob> findByStatusOrderByAvailableAtAsc(
            QueueJobStatus status
    );
//What each clause does
//LIMIT 1: Each claimNextJob() call only needs one job to work on at a time, keeping the lock footprint minimal.
//
//FOR UPDATE: Places a row-level write lock on the selected queue_jobs row until the surrounding @Transactional method commits or rolls back, preventing another worker from reading and claiming that same row.
//
//SKIP LOCKED: Tells PostgreSQL "if another worker already locked a row, don't wait—skip it and grab the next unlocked one."
    @Query(value = """
        SELECT *
        FROM queue_jobs
        WHERE status = 'pending'
          AND available_at <= :currentTime
        ORDER BY available_at ASC, created_at ASC
        LIMIT 1
        FOR UPDATE SKIP LOCKED
        """, nativeQuery = true)
    Optional<QueueJob> findNextAvailableJobForUpdate(
            @Param("currentTime") Instant currentTime
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
    SELECT q
    FROM QueueJob q
    WHERE q.status = :status
      AND q.leaseUntil <= :now
    ORDER BY q.leaseUntil ASC
    """)
    List<QueueJob> findExpiredJobsForUpdate(
            @Param("status") QueueJobStatus status,
            @Param("now") Instant now
    );
}
