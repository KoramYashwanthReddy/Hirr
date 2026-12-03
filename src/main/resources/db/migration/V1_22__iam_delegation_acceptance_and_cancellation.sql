-- Module 42: approval, recipient acceptance and activation are separate gates.
ALTER TABLE iam_delegations DROP CONSTRAINT IF EXISTS chk_iam_delegation_status;
ALTER TABLE iam_delegations ADD CONSTRAINT chk_iam_delegation_status CHECK
    (status IN ('DRAFT','PENDING_APPROVAL','APPROVED_GATED','ACCEPTED_GATED','ACTIVE','SUSPENDED','CANCELLED','REVOKED','RELINQUISHED','EXPIRED','INVALIDATED'));
