# Multi-Worker Concurrency & Lease Fencing

## 1. Concurrency Model
In distributed enterprise SaaS architectures running multiple application instances (e.g. Kubernetes pods or autoscaling EC2 instances), background jobs must never execute duplicate side-effects concurrently.

Module 39 implements **Optimistic Lease Claiming with Fencing Tokens**:

1. **Short Claim Transaction (`Propagation.REQUIRES_NEW`):**
   - The worker queries eligible jobs (`findEligibleJobsForClaim`).
   - For each job, the worker generates a unique `claim_token` (UUID) and sets:
     - `owner_worker_id = worker-{uuid}`
     - `claim_until = now + 60s`
     - `status = RUNNING`
     - `execution_version = execution_version + 1` (the Fencing Token)
   - The transaction commits immediately.

2. **Out-of-Transaction Worker Execution:**
   - The worker runs the registered `JobHandler` without holding database locks, protecting PostgreSQL connections.

3. **Fenced Outcome Persistence (`Propagation.REQUIRES_NEW`):**
   - When recording the outcome, the worker verifies both `execution_version == claimed.fencingToken` and `claim_token == claimed.claimToken`.
   - If a lease expired and another worker stole/recovered the job, the stale worker's commit is **rejected**, preventing phantom or stale state updates.
