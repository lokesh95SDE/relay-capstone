
ALTER TABLE queue_jobs
ADD COLUMN heartbeat_at TIMESTAMPTZ;

ALTER TABLE queue_jobs
ADD COLUMN lease_generation BIGINT NOT NULL DEFAULT 0;

ALTER TABLE queue_jobs
ADD CONSTRAINT chk_queue_lease_generation
CHECK (lease_generation >= 0);

CREATE INDEX idx_queue_jobs_expired_leases
ON queue_jobs(lease_until)
WHERE status = 'processing';
