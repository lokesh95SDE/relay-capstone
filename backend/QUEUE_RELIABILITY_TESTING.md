# Queue Reliability & Fencing Testing Guide

This README documents the exact steps, commands, SQL queries, and integration test used to verify:
1. Worker claiming
2. Lease expiry recovery (`QueueRecoveryScheduler`)
3. Worker B reclaim (generation increment)
4. Stale worker rejection (`QueueFencingIntegrationTest`)
5. Fresh Run + Worker A claim for heartbeat renewal testing

---

## Prerequisites

- PostgreSQL running on `localhost:5432` (Docker container `relay-postgres`, database `relay_db`, user `relay_user`).
- `backend/src/main/resources/application.properties` configured with:
  ```properties
  relay.queue.lease-duration-ms=60000
  relay.queue.heartbeat-interval-ms=15000
  relay.queue.recovery-interval-ms=5000
  relay.queue.recovery-batch-size=100
  relay.queue.max-attempts=3
  ```

---

## Part 1: Crash Recovery & Stale Worker Fencing Scenario

### 1. Start the Spring Boot Application
```powershell
.\mvnw.cmd spring-boot:run
```
Verify health:
```powershell
Invoke-RestMethod -Uri "http://localhost:8080/actuator/health" -Method Get
```

### 2. Clear Any Stale Pending Jobs (Optional Clean Slate)
```powershell
docker exec relay-postgres psql -U relay_user -d relay_db -c "UPDATE queue_jobs SET status = 'failed', locked_by = NULL, last_error = 'Cleared previous test job' WHERE status = 'pending';"
```

### 3. Create a Fresh Run & Claim with Worker A
```powershell
$body = '{"input":{"customer_id":"CUST-101","order_id":"ORD-5001","amount":2500}}'
$resp1 = Invoke-WebRequest -Uri "http://localhost:8080/workflows/wf_test_manual/runs" -Method Post -ContentType "application/json" -Body $body
$runId = ($resp1.Content | ConvertFrom-Json).runId

$resp2 = Invoke-WebRequest -Uri "http://localhost:8080/internal/workers/worker-A/claim" -Method Post
$claimA = $resp2.Content | ConvertFrom-Json
$jobId = $claimA.jobId
```
Expected:
- Create Run: `202 Accepted`
- Worker A Claim: `200 OK` with `workerId: "worker-A"`, `leaseGeneration: 1`

### 4. Verify Worker A Ownership in PostgreSQL
```sql
SELECT
    r.run_id,
    r.status AS run_status,
    q.id AS job_id,
    q.status AS queue_status,
    q.attempts,
    q.locked_by,
    q.lease_generation,
    q.heartbeat_at,
    q.lease_until
FROM runs r
JOIN queue_jobs q ON r.run_id = q.run_id
WHERE r.run_id = '<RUN_ID>';
```
Expected: `run_status = running`, `queue_status = processing`, `attempts = 1`, `locked_by = worker-A`, `lease_generation = 1`.

### 5. Simulate Worker A Crash (Expire Lease)
```sql
UPDATE queue_jobs
SET lease_until = CURRENT_TIMESTAMP - INTERVAL '1 second'
WHERE run_id = '<RUN_ID>'
  AND status = 'processing'
  AND locked_by = 'worker-A'
  AND lease_generation = 1;
```
Wait ~5–7 seconds. `QueueRecoveryScheduler` logs:
```text
Recovered 1 expired queue jobs
```

Verify recovery in PostgreSQL:
```sql
SELECT
    r.status AS run_status,
    q.status AS queue_status,
    q.attempts,
    q.locked_by,
    q.lease_generation,
    q.available_at,
    CURRENT_TIMESTAMP AS current_time
FROM runs r
JOIN queue_jobs q ON r.run_id = q.run_id
WHERE r.run_id = '<RUN_ID>';
```
Expected: `run_status = queued`, `queue_status = pending`, `attempts = 1`, `locked_by = NULL`, `lease_generation = 1`.

### 6. Claim with Worker B & Run `QueueFencingIntegrationTest`
Wait until `available_at <= current_time`, update `jobId` and `runId` in `src/test/java/com/relay/backend/run/service/QueueFencingIntegrationTest.java`, then run Worker B claim and the JUnit test back-to-back (so `worker-B`'s 60s lease does not expire during Maven/Spring Boot startup):

```powershell
Invoke-WebRequest -Uri "http://localhost:8080/internal/workers/worker-B/claim" -Method Post
.\mvnw.cmd -Dtest=QueueFencingIntegrationTest test
```
Expected:
- Worker B Claim: `200 OK` with `workerId: "worker-B"`, `leaseGeneration: 2`
- `QueueFencingIntegrationTest`: `Tests run: 1, Failures: 0, Errors: 0`, `BUILD SUCCESS`

### 7. Final PostgreSQL Verification
```sql
SELECT
    r.run_id,
    r.status AS run_status,
    q.status AS queue_status,
    q.attempts,
    q.locked_by,
    q.lease_generation,
    q.heartbeat_at,
    q.lease_until
FROM runs r
JOIN queue_jobs q ON r.run_id = q.run_id
WHERE r.run_id = '<RUN_ID>';
```
Expected: `run_status = running`, `queue_status = processing`, `attempts = 2`, `locked_by = worker-B`, `lease_generation = 2`.

---

## Part 2: Heartbeat Renewal Setup

A fresh Run was created and claimed by `worker-A` (`jobId: 11`, `runId: run_4355e200-5baf-4172-bfaa-ef4bf94ec842`, `leaseGeneration: 1`) for the upcoming heartbeat renewal test using `WorkerLeaseService.renewLease(WorkerLeaseToken)`.
