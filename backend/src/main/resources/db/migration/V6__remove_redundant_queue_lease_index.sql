-- V4 already created idx_queue_jobs_lease on (lease_until)
-- for rows where status = 'processing'. V5 added an equivalent index.
-- Keep the V4 index and remove the redundant V5 index.
DROP INDEX IF EXISTS idx_queue_jobs_expired_leases;
