
package com.relay.backend.run.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
        name = "queue_jobs",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_queue_job_run",
                        columnNames = "run_id"
                )
        }
)
public class QueueJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false, length = 100)
    private String runId;

    @Convert(converter = QueueJobStatusConverter.class)
    @Column(nullable = false, length = 30)
    private QueueJobStatus status;

    @Column(nullable = false)
    private Integer attempts;

    @Column(name = "max_attempts", nullable = false)
    private Integer maxAttempts;

    @Column(name = "available_at", nullable = false)
    private Instant availableAt;

    @Column(name = "locked_by", length = 100)
    private String lockedBy;

    @Column(name = "lease_until")
    private Instant leaseUntil;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "heartbeat_at")
    private Instant heartbeatAt;

    @Column(name = "lease_generation", nullable = false)
    private Long leaseGeneration = 0L;

    protected QueueJob() {
    }

    public QueueJob(String runId) {
        this.runId = runId;
        this.status = QueueJobStatus.PENDING;
        this.attempts = 0;
        this.maxAttempts = 3;
        this.availableAt = Instant.now();
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public void claim(String workerId, Instant leaseExpiration) {

        if (status != QueueJobStatus.PENDING) {
            throw new IllegalStateException(
                    "Only pending jobs can be claimed"
            );
        }

        this.status = QueueJobStatus.PROCESSING;
        this.attempts++;

        // Increment fencing token on every claim.
        this.leaseGeneration++;

        this.lockedBy = workerId;
        this.leaseUntil = leaseExpiration;
        this.heartbeatAt = Instant.now();
    }

    public void complete() {
        if (status != QueueJobStatus.PROCESSING) {
            throw new IllegalStateException(
                    "Only processing jobs can be completed"
            );
        }

        this.status = QueueJobStatus.COMPLETED;
        clearLease();
    }

    public void retry(Instant nextAvailableAt, String error) {
        if (status != QueueJobStatus.PROCESSING) {
            throw new IllegalStateException(
                    "Only processing jobs can be retried"
            );
        }

        if (attempts >= maxAttempts) {
            fail(error);
            return;
        }

        this.status = QueueJobStatus.PENDING;
        this.availableAt = nextAvailableAt;
        this.lastError = error;
        clearLease();
    }

    public void fail(String error) {
        this.status = QueueJobStatus.FAILED;
        this.lastError = error;
        clearLease();
    }

    private void clearLease() {
        this.lockedBy = null;
        this.leaseUntil = null;
        this.heartbeatAt = null;
    }

    public void retry(Instant nextAvailableAt, String error) {

        if (status != QueueJobStatus.PROCESSING) {
            throw new IllegalStateException(
                    "Only processing jobs can be retried"
            );
        }

        this.lastError = error;

        if (attempts >= maxAttempts) {
            fail(error);
            return;
        }

        this.status = QueueJobStatus.PENDING;
        this.availableAt = nextAvailableAt;

        clearLease();
    }

    public void requeueAfterLeaseExpiry(
            Instant availableAt,
            String error
    ) {
        if (status != QueueJobStatus.PROCESSING) {
            throw new IllegalStateException(
                    "Only processing jobs can be recovered"
            );
        }

        if (attempts >= maxAttempts) {
            fail(error);
            return;
        }

        this.status = QueueJobStatus.PENDING;
        this.availableAt = availableAt;
        this.lastError = error;

        clearLease();
    }

    public Long getId() {
        return id;
    }

    public String getRunId() {
        return runId;
    }

    public QueueJobStatus getStatus() {
        return status;
    }

    public Integer getAttempts() {
        return attempts;
    }

    public Integer getMaxAttempts() {
        return maxAttempts;
    }

    public Instant getAvailableAt() {
        return availableAt;
    }

    public String getLockedBy() {
        return lockedBy;
    }

    public Instant getLeaseUntil() {
        return leaseUntil;
    }

    public String getLastError() {
        return lastError;
    }
    public Instant getHeartbeatAt() {
        return heartbeatAt;
    }

    public Long getLeaseGeneration() {
        return leaseGeneration;
    }
}
