package com.relay.backend.run.service;

import com.relay.backend.run.dto.WorkerLeaseToken;
import com.relay.backend.run.entity.QueueJob;
import com.relay.backend.run.repository.QueueJobRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "relay.queue.recovery-interval-ms=3600000"
})
class QueueFencingIntegrationTest {

    @Autowired
    private QueueOwnershipService ownershipService;

    @Autowired
    private QueueJobRepository queueJobRepository;

    @Test
    void staleWorkerMustNotCompleteJob() {

        Long jobId = 10L;

        String runId =
                "run_33ac8a38-4f80-4297-9c45-13a5c158c7ee";

        // Verify Worker B currently owns generation 2.
        QueueJob before = queueJobRepository.findById(jobId)
                .orElseThrow();

        assertEquals("worker-B", before.getLockedBy());
        assertEquals(2L, before.getLeaseGeneration());
        assertTrue(before.getLeaseUntil().isAfter(Instant.now()));

        WorkerLeaseToken staleToken =
                new WorkerLeaseToken(
                        jobId,
                        runId,
                        "worker-A",
                        1L
                );

        // Worker A must be rejected.
        assertThrows(
                IllegalStateException.class,
                () -> ownershipService.completeJob(staleToken)
        );

        // Verify Worker B still owns the job.
        QueueJob after = queueJobRepository.findById(jobId)
                .orElseThrow();

        assertEquals("worker-B", after.getLockedBy());
        assertEquals(2L, after.getLeaseGeneration());
        assertEquals(before.getStatus(), after.getStatus());

        assertNotNull(after.getLeaseUntil());
        assertTrue(after.getLeaseUntil().isAfter(Instant.now()));
    }
}