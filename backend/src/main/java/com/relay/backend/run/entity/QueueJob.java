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
        if (runId == null || runId.isBlank()) {
            throw new IllegalArgumentException("Run ID cannot be blank");
        }

        this.runId = runId;
        this.status = QueueJobStatus.PENDING;
        this.attempts = 0;
        this.maxAttempts = 3;
        this.availableAt = Instant.now();
        this.leaseGeneration = 0L;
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
            throw new IllegalStateException("Only pending jobs can be claimed");
        }
        if (workerId == null || workerId.isBlank() || workerId.length() > 100) {
            throw new IllegalArgumentException("Worker ID must contain 1-100 characters");
        }
        if (leaseExpiration == null || !leaseExpiration.isAfter(Instant.now())) {
            throw new IllegalArgumentException("Lease expiration must be in the future");
        }
        if (attempts >= maxAttempts) {
            throw new IllegalStateException("Maximum attempts already exhausted");
        }

        this.status = QueueJobStatus.PROCESSING;
        this.attempts++;
        this.leaseGeneration++;
        this.lockedBy = workerId;
        this.leaseUntil = leaseExpiration;
        this.heartbeatAt = Instant.now();
    }

    public void complete() {
        requireProcessing();
        this.status = QueueJobStatus.COMPLETED;
        clearLease();
    }

    public void retry(Instant nextAvailableAt, String error) {
        requireProcessing();

        if (attempts >= maxAttempts) {
            fail(error);
            return;
        }
        if (nextAvailableAt == null) {
            throw new IllegalArgumentException("Next retry time cannot be null");
        }

        this.status = QueueJobStatus.PENDING;
        this.availableAt = nextAvailableAt;
        this.lastError = error;
        clearLease();
    }

    public void requeueAfterLeaseExpiry(Instant nextAvailableAt, String error) {
        requireProcessing();

        if (attempts >= maxAttempts) {
            fail(error);
            return;
        }
        if (nextAvailableAt == null) {
            throw new IllegalArgumentException("Next retry time cannot be null");
        }

        this.status = QueueJobStatus.PENDING;
        this.availableAt = nextAvailableAt;
        this.lastError = error;
        clearLease();
    }

    public void fail(String error) {
        requireProcessing();
        this.status = QueueJobStatus.FAILED;
        this.lastError = error;
        clearLease();
    }

    public void cancel() {
        if (status == QueueJobStatus.PENDING || status == QueueJobStatus.PROCESSING) {
            this.status = QueueJobStatus.FAILED;
            this.lastError = "Run cancelled";
            clearLease();
        }
    }

    private void requireProcessing() {
        if (status != QueueJobStatus.PROCESSING) {
            throw new IllegalStateException("Only processing jobs can perform this transition");
        }
    }

    private void clearLease() {
        this.lockedBy = null;
        this.leaseUntil = null;
        this.heartbeatAt = null;
        // Do not reset leaseGeneration: it is a fencing token.
    }

    public Long getId() { return id; }
    public String getRunId() { return runId; }
    public QueueJobStatus getStatus() { return status; }
    public Integer getAttempts() { return attempts; }
    public Integer getMaxAttempts() { return maxAttempts; }
    public Instant getAvailableAt() { return availableAt; }
    public String getLockedBy() { return lockedBy; }
    public Instant getLeaseUntil() { return leaseUntil; }
    public String getLastError() { return lastError; }
    public Instant getHeartbeatAt() { return heartbeatAt; }
    public Long getLeaseGeneration() { return leaseGeneration; }
}
