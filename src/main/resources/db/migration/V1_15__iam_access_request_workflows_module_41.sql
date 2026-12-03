-- Module 41: access request, approval task and immutable request-digest foundations.
-- Provisioning remains deliberately fail-closed until canonical grant authority is activated.

CREATE TABLE IF NOT EXISTS iam_access_requests (
    id BIGSERIAL NOT NULL,
    tenant_id BIGINT,
    requester_id BIGINT NOT NULL,
    beneficiary_id BIGINT NOT NULL,
    scope_type VARCHAR(20) NOT NULL,
    status VARCHAR(32) NOT NULL,
    justification VARCHAR(4000) NOT NULL,
    request_digest CHAR(64) NOT NULL,
    submitted_at TIMESTAMPTZ,
    decided_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_iam_access_requests PRIMARY KEY (id),
    CONSTRAINT fk_iam_access_requests_requester FOREIGN KEY (requester_id) REFERENCES users (id),
    CONSTRAINT fk_iam_access_requests_beneficiary FOREIGN KEY (beneficiary_id) REFERENCES users (id),
    CONSTRAINT chk_iam_access_request_scope CHECK ((scope_type = 'PLATFORM' AND tenant_id IS NULL) OR (scope_type = 'COMPANY' AND tenant_id IS NOT NULL)),
    CONSTRAINT chk_iam_access_request_status CHECK (status IN ('DRAFT','SUBMITTED','PENDING_APPROVAL','CHANGES_REQUESTED','APPROVED','REJECTED','WITHDRAWN','CANCELLED','EXPIRED','PROVISIONING_BLOCKED','PROVISIONED','PROVISIONING_FAILED'))
);
CREATE INDEX IF NOT EXISTS idx_iam_access_request_requester_created ON iam_access_requests (requester_id, created_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_iam_access_request_tenant_status_created ON iam_access_requests (tenant_id, status, created_at DESC, id DESC);

CREATE TABLE IF NOT EXISTS iam_access_request_items (
    id BIGSERIAL NOT NULL,
    request_id BIGINT NOT NULL,
    item_type VARCHAR(20) NOT NULL,
    canonical_identifier VARCHAR(180) NOT NULL,
    scope_id VARCHAR(120) NOT NULL,
    status VARCHAR(20) NOT NULL,
    CONSTRAINT pk_iam_access_request_items PRIMARY KEY (id),
    CONSTRAINT fk_iam_access_request_items_request FOREIGN KEY (request_id) REFERENCES iam_access_requests (id) ON DELETE CASCADE,
    CONSTRAINT uk_iam_access_request_item UNIQUE (request_id, item_type, canonical_identifier, scope_id),
    CONSTRAINT chk_iam_access_request_item_type CHECK (item_type IN ('ROLE','PERMISSION')),
    CONSTRAINT chk_iam_access_request_item_status CHECK (status IN ('PENDING','APPROVED','REJECTED','PROVISIONED','BLOCKED'))
);
CREATE INDEX IF NOT EXISTS idx_iam_access_request_items_request ON iam_access_request_items (request_id, id);

CREATE TABLE IF NOT EXISTS iam_access_approval_tasks (
    id BIGSERIAL NOT NULL,
    request_id BIGINT NOT NULL,
    approver_id BIGINT NOT NULL,
    status VARCHAR(24) NOT NULL,
    request_digest CHAR(64) NOT NULL,
    due_at TIMESTAMPTZ NOT NULL,
    decision_justification VARCHAR(2000),
    decided_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_iam_access_approval_tasks PRIMARY KEY (id),
    CONSTRAINT fk_iam_access_approval_tasks_request FOREIGN KEY (request_id) REFERENCES iam_access_requests (id) ON DELETE CASCADE,
    CONSTRAINT fk_iam_access_approval_tasks_approver FOREIGN KEY (approver_id) REFERENCES users (id),
    CONSTRAINT uk_iam_access_approval_task UNIQUE (request_id, approver_id),
    CONSTRAINT chk_iam_access_approval_task_status CHECK (status IN ('PENDING','APPROVED','REJECTED','CHANGES_REQUESTED','CANCELLED','EXPIRED'))
);
CREATE INDEX IF NOT EXISTS idx_iam_access_approval_inbox ON iam_access_approval_tasks (approver_id, status, due_at, id);
