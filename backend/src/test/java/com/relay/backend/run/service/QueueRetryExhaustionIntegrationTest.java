package com.relay.backend.run.service;

import com.relay.backend.run.dto.QueueClaimResponse;
import com.relay.backend.run.dto.RunResponse;
import com.relay.backend.run.dto.WorkerLeaseToken;
import com.relay.backend.run.entity.QueueJob;
import com.relay.backend.run.entity.QueueJobStatus;
import com.relay.backend.run.entity.Run;
import com.relay.backend.run.entity.RunStatus;
import com.relay.backend.run.repository.QueueJobRepository;
import com.relay.backend.run.repository.RunRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "relay.queue.recovery-interval-ms=3600000"
})
class QueueRetryExhaustionIntegrationTest {

    @Autowired
    private RunService runService;

    @Autowired
    private QueueWorkerService queueWorkerService;

    @Autowired
    private QueueOwnershipService ownershipService;

    @Autowired
    private QueueJobRepository queueJobRepository;

    @Autowired
    private RunRepository runRepository;

    @Test
    void temporaryFailuresUseExponentialBackoffAndExhaustToFailed() throws InterruptedException {
        RunResponse created = runService.createRun("wf_test_manual", null);
        String runId = created.runId();

        // Attempt 1 -> Temporary failure -> PENDING / QUEUED
        QueueClaimResponse claim1 = queueWorkerService.claimNextJob("worker-A");
        assertNotNull(claim1);
        assertEquals(runId, claim1.runId());
        assertEquals(1L, claim1.leaseGeneration());

        Instant beforeFail1 = Instant.now();
        ownershipService.handleFailure(
                new WorkerLeaseToken(claim1.jobId(), runId, claim1.workerId(), claim1.leaseGeneration()),
                true,
                "Temporary failure 1"
        );

        QueueJob after1 = queueJobRepository.findById(claim1.jobId()).orElseThrow();
        Run runAfter1 = runRepository.findById(runId).orElseThrow();
        assertEquals(QueueJobStatus.PENDING, after1.getStatus());
        assertEquals(RunStatus.QUEUED, runAfter1.getStatus());
        assertEquals(1, after1.getAttempts());
        assertNull(after1.getLockedBy());
        assertNull(after1.getLeaseUntil());
        assertNull(after1.getHeartbeatAt());
        assertEquals("Temporary failure 1", after1.getLastError());

        Duration delay1 = Duration.between(beforeFail1, after1.getAvailableAt());
        assertTrue(delay1.toMillis() >= 1500 && delay1.toMillis() <= 3500,
                "Expected attempt 1 backoff around 2-3s, got " + delay1);

        // Wait for attempt 1 backoff to elapse
        Thread.sleep(Math.max(100, Duration.between(Instant.now(), after1.getAvailableAt()).toMillis() + 150));

        // Attempt 2 -> Temporary failure -> PENDING / QUEUED with longer backoff
        QueueClaimResponse claim2 = queueWorkerService.claimNextJob("worker-B");
        assertNotNull(claim2);
        assertEquals(runId, claim2.runId());
        assertEquals(2L, claim2.leaseGeneration());

        Instant beforeFail2 = Instant.now();
        ownershipService.handleFailure(
                new WorkerLeaseToken(claim2.jobId(), runId, claim2.workerId(), claim2.leaseGeneration()),
                true,
                "Temporary failure 2"
        );

        QueueJob after2 = queueJobRepository.findById(claim2.jobId()).orElseThrow();
        Run runAfter2 = runRepository.findById(runId).orElseThrow();
        assertEquals(QueueJobStatus.PENDING, after2.getStatus());
        assertEquals(RunStatus.QUEUED, runAfter2.getStatus());
        assertEquals(2, after2.getAttempts());
        assertNull(after2.getLockedBy());
        assertNull(after2.getLeaseUntil());
        assertNull(after2.getHeartbeatAt());
        assertEquals("Temporary failure 2", after2.getLastError());

        Duration delay2 = Duration.between(beforeFail2, after2.getAvailableAt());
        assertTrue(delay2.toMillis() >= 3500 && delay2.toMillis() <= 5500,
                "Expected attempt 2 backoff around 4-5s, got " + delay2);
        assertTrue(delay2.compareTo(delay1) > 0,
                "Expected exponential backoff delay2 (" + delay2 + ") > delay1 (" + delay1 + ")");

        // Wait for attempt 2 backoff to elapse
        Thread.sleep(Math.max(100, Duration.between(Instant.now(), after2.getAvailableAt()).toMillis() + 150));

        // Attempt 3 -> Temporary failure -> retries exhausted -> FAILED / FAILED
        QueueClaimResponse claim3 = queueWorkerService.claimNextJob("worker-A");
        assertNotNull(claim3);
        assertEquals(runId, claim3.runId());
        assertEquals(3L, claim3.leaseGeneration());

        ownershipService.handleFailure(
                new WorkerLeaseToken(claim3.jobId(), runId, claim3.workerId(), claim3.leaseGeneration()),
                true,
                "Temporary failure 3"
        );

        QueueJob after3 = queueJobRepository.findById(claim3.jobId()).orElseThrow();
        Run runAfter3 = runRepository.findById(runId).orElseThrow();
        assertEquals(QueueJobStatus.FAILED, after3.getStatus());
        assertEquals(RunStatus.FAILED, runAfter3.getStatus());
        assertEquals(3, after3.getAttempts());
        assertNull(after3.getLockedBy());
        assertNull(after3.getLeaseUntil());
        assertNull(after3.getHeartbeatAt());
        assertEquals("Temporary failure 3", after3.getLastError());
        assertNotNull(runAfter3.getFinishedAt());
        assertNotNull(runAfter3.getError());
        assertEquals("Temporary failure 3", runAfter3.getError().path("message").asText());

        // No further claim possible
        assertNull(queueWorkerService.claimNextJob("worker-B"));
    }
}
