package com.relay.backend.run.service;

import com.relay.backend.run.dto.QueueClaimResponse;
import com.relay.backend.run.dto.RunResponse;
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
class WorkerLeaseHeartbeatIntegrationTest {

    @Autowired
    private RunService runService;

    @Autowired
    private QueueWorkerService queueWorkerService;

    @Autowired
    private WorkerLeaseService workerLeaseService;

    @Autowired
    private QueueJobRepository queueJobRepository;

    @Test
    void heartbeatRenewsTimestampsWithoutChangingGenerationAndBlocksOtherWorkers() throws InterruptedException {
        // 1. Create a fresh Run and claim it with Worker A.
        RunResponse run = runService.createRun("wf_test_manual", null);
        QueueClaimResponse claimA = queueWorkerService.claimNextJob("worker-A");
        assertNotNull(claimA);
        assertEquals(run.runId(), claimA.runId());
        assertEquals("worker-A", claimA.workerId());
        assertEquals(1L, claimA.leaseGeneration());

        // 2. Record initial heartbeat_at (T1) and lease_until (L1).
        QueueJob before = queueJobRepository.findById(claimA.jobId()).orElseThrow();
        Instant t1 = before.getHeartbeatAt();
        Instant l1 = before.getLeaseUntil();
        assertNotNull(t1);
        assertNotNull(l1);
        assertEquals("PROCESSING", before.getStatus().name());
        assertEquals("worker-A", before.getLockedBy());
        assertEquals(1L, before.getLeaseGeneration());

        // Ensure Instant.now() advances strictly past T1.
        Thread.sleep(50);

        // 3. Worker A sends a heartbeat using WorkerLeaseToken.
        WorkerLeaseToken token = new WorkerLeaseToken(
                claimA.jobId(),
                claimA.runId(),
                claimA.workerId(),
                claimA.leaseGeneration()
        );
        boolean renewed = workerLeaseService.renewLease(token);
        assertTrue(renewed, "Expected heartbeat renewal to succeed while lease is valid");

        // 4 & 5. Verify T2 > T1, L2 > L1, status = PROCESSING, locked_by = worker-A, generation = 1.
        QueueJob after = queueJobRepository.findById(claimA.jobId()).orElseThrow();
        Instant t2 = after.getHeartbeatAt();
        Instant l2 = after.getLeaseUntil();

        assertEquals("PROCESSING", after.getStatus().name());
        assertEquals("worker-A", after.getLockedBy());
        assertEquals(1L, after.getLeaseGeneration());
        assertTrue(t2.isAfter(t1), "Expected heartbeat_at T2 (" + t2 + ") to be after T1 (" + t1 + ")");
        assertTrue(l2.isAfter(l1), "Expected lease_until L2 (" + l2 + ") to be after L1 (" + l1 + ")");

        // 6. Verify Worker B cannot claim the job while Worker A's lease remains valid.
        QueueClaimResponse claimB = queueWorkerService.claimNextJob("worker-B");
        assertNull(claimB, "Worker B must not claim a job while Worker A holds a valid lease");
    }
}
