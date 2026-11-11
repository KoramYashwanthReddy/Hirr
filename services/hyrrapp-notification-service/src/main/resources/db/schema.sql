CREATE TABLE IF NOT EXISTS notification_events (
    id BIGSERIAL PRIMARY KEY,
    recipient_email VARCHAR(255) NOT NULL,
    user_id BIGINT,
    tenant_id BIGINT,
    title VARCHAR(255) NOT NULL,
    message TEXT NOT NULL,
    channel VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL,
    retry_count INT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    delivered_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_notif_recipient ON notification_events(recipient_email);
CREATE INDEX IF NOT EXISTS idx_notif_tenant ON notification_events(tenant_id);
CREATE INDEX IF NOT EXISTS idx_notif_status ON notification_events(status);

CREATE TABLE IF NOT EXISTS webhook_deliveries (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT,
    destination_url VARCHAR(1024) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(50) NOT NULL,
    attempts INT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_attempt_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_webhook_tenant ON webhook_deliveries(tenant_id);
CREATE INDEX IF NOT EXISTS idx_webhook_status ON webhook_deliveries(status);

-- Module 21: Service-Owned Consumer Inbox for Notification Service
CREATE TABLE IF NOT EXISTS notification_consumer_inbox (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(255) NOT NULL,
    consumer_name VARCHAR(150) NOT NULL,
    tenant_id VARCHAR(128),
    event_type VARCHAR(100),
    event_version INT DEFAULT 1,
    topic VARCHAR(200),
    partition_id INT,
    kafka_offset BIGINT,
    message_key VARCHAR(255),
    aggregate_id VARCHAR(255),
    aggregate_version BIGINT,
    status VARCHAR(30) NOT NULL DEFAULT 'RECEIVED',
    attempt_count INT DEFAULT 1,
    processing_started_at TIMESTAMP WITHOUT TIME ZONE,
    processed_at TIMESTAMP WITHOUT TIME ZONE,
    lease_until TIMESTAMP WITHOUT TIME ZONE,
    last_error TEXT,
    metadata TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_notif_inbox_event_consumer UNIQUE (event_id, consumer_name)
);

CREATE INDEX IF NOT EXISTS idx_notif_inbox_event ON notification_consumer_inbox (event_id);
CREATE INDEX IF NOT EXISTS idx_notif_inbox_consumer_status ON notification_consumer_inbox (consumer_name, status);
CREATE INDEX IF NOT EXISTS idx_notif_inbox_agg_seq ON notification_consumer_inbox (consumer_name, aggregate_id, aggregate_version);

CREATE TABLE IF NOT EXISTS notifications (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT,
    user_id BIGINT NOT NULL,
    user_email VARCHAR(255),
    type VARCHAR(50) NOT NULL,
    channel VARCHAR(50) NOT NULL DEFAULT 'IN_APP',
    lifecycle_status VARCHAR(30) NOT NULL DEFAULT 'ACCEPTED',
    priority VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    policy_key VARCHAR(100),
    policy_version INT,
    title VARCHAR(200) NOT NULL,
    message VARCHAR(2000) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'UNREAD',
    related_resource_type VARCHAR(50),
    related_resource_id BIGINT,
    idempotency_key VARCHAR(255) UNIQUE,
    source_event_id VARCHAR(128),
    correlation_id VARCHAR(64),
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at TIMESTAMP WITHOUT TIME ZONE,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_notifications_user_id ON notifications (user_id);
CREATE INDEX IF NOT EXISTS idx_notifications_tenant_id ON notifications (tenant_id);
CREATE INDEX IF NOT EXISTS idx_notifications_user_created ON notifications (user_id, created_at);
CREATE INDEX IF NOT EXISTS idx_notifications_user_status_created ON notifications (user_id, status, created_at);
CREATE INDEX IF NOT EXISTS idx_notifications_lifecycle ON notifications (lifecycle_status);
CREATE INDEX IF NOT EXISTS idx_notifications_tenant_user_created ON notifications (tenant_id, user_id, created_at);
CREATE INDEX IF NOT EXISTS idx_notifications_lifecycle_expires ON notifications (lifecycle_status, expires_at);
CREATE INDEX IF NOT EXISTS idx_notifications_retention_cleanup ON notifications (lifecycle_status, updated_at);

CREATE TABLE IF NOT EXISTS notification_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    user_email VARCHAR(255),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    application_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    application_status_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    interview_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    interview_reminder_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    general_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    email_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    in_app_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    verification_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    deadline_reminder_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    calendar_event_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    calendar_reminder_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    calendar_reminder_lead_time_minutes INT NOT NULL DEFAULT 15,
    quiet_hours_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    quiet_hours_start VARCHAR(10) DEFAULT '22:00',
    quiet_hours_end VARCHAR(10) DEFAULT '08:00',
    timezone VARCHAR(60) DEFAULT 'UTC',
    digest_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    digest_frequency VARCHAR(20) DEFAULT 'DAILY',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_notification_pref_user_id ON notification_preferences (user_id);

CREATE TABLE IF NOT EXISTS notification_delivery_records (
    id BIGSERIAL PRIMARY KEY,
    notification_id BIGINT,
    tenant_id BIGINT,
    user_id BIGINT,
    recipient_email VARCHAR(255),
    sender_identity VARCHAR(255),
    channel VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL,
    submission_state VARCHAR(40),
    provider_id VARCHAR(60),
    error_code VARCHAR(60),
    template_id VARCHAR(100),
    template_version VARCHAR(30),
    correlation_id VARCHAR(120),
    payload_sha256 VARCHAR(64),
    subject VARCHAR(300),
    email_type VARCHAR(60),
    provider_message_id VARCHAR(100),
    attempt_count INT NOT NULL DEFAULT 1,
    failure_reason VARCHAR(1000),
    idempotency_key VARCHAR(255),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    submitted_at TIMESTAMP WITHOUT TIME ZONE,
    delivered_at TIMESTAMP WITHOUT TIME ZONE,
    failed_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_deliv_rec_user_id ON notification_delivery_records (user_id);
CREATE INDEX IF NOT EXISTS idx_deliv_rec_tenant_id ON notification_delivery_records (tenant_id);
CREATE INDEX IF NOT EXISTS idx_deliv_rec_status ON notification_delivery_records (status);
CREATE INDEX IF NOT EXISTS idx_deliv_rec_sub_state ON notification_delivery_records (submission_state);
CREATE INDEX IF NOT EXISTS idx_deliv_rec_channel ON notification_delivery_records (channel);
CREATE INDEX IF NOT EXISTS idx_deliv_rec_created ON notification_delivery_records (created_at);
CREATE INDEX IF NOT EXISTS idx_deliv_rec_idempotency ON notification_delivery_records (idempotency_key);
CREATE INDEX IF NOT EXISTS idx_deliv_rec_notification_id ON notification_delivery_records (notification_id);


-- Module 17: Notification Policy Service & Version History Tables
CREATE TABLE IF NOT EXISTS notification_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_key VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(200) NOT NULL,
    description VARCHAR(1000),
    scope_type VARCHAR(40) NOT NULL,
    tenant_id BIGINT,
    target_purpose VARCHAR(60),
    target_notification_type VARCHAR(60),
    precedence INT NOT NULL DEFAULT 100,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    active_version_number INT,
    latest_version_number INT NOT NULL DEFAULT 1,
    action_outcome VARCHAR(30) NOT NULL DEFAULT 'ALLOW',
    assigned_priority VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    min_priority VARCHAR(20),
    max_priority VARCHAR(20),
    allowed_channels_csv VARCHAR(200) NOT NULL DEFAULT 'IN_APP,EMAIL,WEBSOCKET',
    eligible_recipient_categories_csv VARCHAR(300) NOT NULL DEFAULT 'ANY',
    effective_from TIMESTAMP WITHOUT TIME ZONE,
    effective_until TIMESTAMP WITHOUT TIME ZONE,
    created_by VARCHAR(120),
    updated_by VARCHAR(120),
    activated_by VARCHAR(120),
    activated_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    lock_version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_notif_policy_status_scope ON notification_policies (status, scope_type);
CREATE INDEX IF NOT EXISTS idx_notif_policy_tenant ON notification_policies (tenant_id, status);
CREATE INDEX IF NOT EXISTS idx_notif_policy_type ON notification_policies (target_notification_type, status);
CREATE INDEX IF NOT EXISTS idx_notif_policy_purpose ON notification_policies (target_purpose, status);

CREATE TABLE IF NOT EXISTS notification_policy_versions (
    id BIGSERIAL PRIMARY KEY,
    policy_id BIGINT NOT NULL,
    policy_key VARCHAR(100) NOT NULL,
    version_number INT NOT NULL,
    status VARCHAR(30) NOT NULL,
    name VARCHAR(200) NOT NULL,
    description VARCHAR(1000),
    scope_type VARCHAR(40) NOT NULL,
    tenant_id BIGINT,
    target_purpose VARCHAR(60),
    target_notification_type VARCHAR(60),
    precedence INT NOT NULL,
    action_outcome VARCHAR(30) NOT NULL,
    assigned_priority VARCHAR(20) NOT NULL,
    min_priority VARCHAR(20),
    max_priority VARCHAR(20),
    allowed_channels_csv VARCHAR(200) NOT NULL,
    eligible_recipient_categories_csv VARCHAR(300) NOT NULL,
    effective_from TIMESTAMP WITHOUT TIME ZONE,
    effective_until TIMESTAMP WITHOUT TIME ZONE,
    change_reason VARCHAR(500),
    restored_from_version INT,
    actor_id VARCHAR(120),
    actor_role VARCHAR(60),
    correlation_id VARCHAR(120),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    activated_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT uk_notif_policy_ver UNIQUE (policy_id, version_number)
);

CREATE INDEX IF NOT EXISTS idx_notif_policy_ver_key ON notification_policy_versions (policy_key, version_number);
CREATE INDEX IF NOT EXISTS idx_notif_policy_ver_status ON notification_policy_versions (policy_id, status);

-- Module 19: Super Admin Email Template Studio, Immutable Version History & Audit Log Tables
CREATE TABLE IF NOT EXISTS email_studio_templates (
    id BIGSERIAL PRIMARY KEY,
    template_key VARCHAR(100) NOT NULL,
    locale VARCHAR(20) NOT NULL DEFAULT 'en',
    name VARCHAR(200) NOT NULL,
    description VARCHAR(1000),
    family VARCHAR(60) NOT NULL,
    default_purpose VARCHAR(60) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PUBLISHED',
    active_version_number INT,
    latest_version_number INT NOT NULL DEFAULT 1,
    draft_version_number INT,
    subject_template VARCHAR(300) NOT NULL,
    title_template VARCHAR(300) NOT NULL,
    preheader_template VARCHAR(300),
    body_message_template TEXT NOT NULL,
    status_badge_label VARCHAR(100),
    status_badge_tone VARCHAR(30),
    primary_cta_label VARCHAR(120),
    primary_cta_url VARCHAR(500),
    secondary_link_label VARCHAR(120),
    secondary_link_url VARCHAR(500),
    security_callout VARCHAR(1000),
    required_variables_csv VARCHAR(500) NOT NULL DEFAULT 'title,message',
    optional_variables_csv VARCHAR(500),
    created_by VARCHAR(120),
    updated_by VARCHAR(120),
    published_by VARCHAR(120),
    published_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    lock_version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_email_studio_tpl_key_locale UNIQUE (template_key, locale)
);

CREATE INDEX IF NOT EXISTS idx_email_studio_tpl_family ON email_studio_templates (family, status);
CREATE INDEX IF NOT EXISTS idx_email_studio_tpl_locale ON email_studio_templates (locale, status);

CREATE TABLE IF NOT EXISTS email_studio_template_versions (
    id BIGSERIAL PRIMARY KEY,
    template_id BIGINT NOT NULL,
    template_key VARCHAR(100) NOT NULL,
    locale VARCHAR(20) NOT NULL,
    version_number INT NOT NULL,
    status VARCHAR(30) NOT NULL,
    subject_template VARCHAR(300) NOT NULL,
    title_template VARCHAR(300) NOT NULL,
    preheader_template VARCHAR(300),
    body_message_template TEXT NOT NULL,
    status_badge_label VARCHAR(100),
    status_badge_tone VARCHAR(30),
    primary_cta_label VARCHAR(120),
    primary_cta_url VARCHAR(500),
    secondary_link_label VARCHAR(120),
    secondary_link_url VARCHAR(500),
    security_callout VARCHAR(1000),
    required_variables_csv VARCHAR(500) NOT NULL,
    optional_variables_csv VARCHAR(500),
    rendered_html_snapshot TEXT,
    rendered_plain_text_snapshot TEXT,
    content_sha256 VARCHAR(64),
    validation_passed BOOLEAN NOT NULL DEFAULT TRUE,
    validation_summary_json TEXT,
    change_reason VARCHAR(500),
    restored_from_version INT,
    actor_id VARCHAR(120),
    actor_role VARCHAR(60),
    correlation_id VARCHAR(120),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT uk_email_studio_tpl_ver UNIQUE (template_id, version_number)
);

CREATE INDEX IF NOT EXISTS idx_email_studio_ver_key_loc ON email_studio_template_versions (template_key, locale, version_number);
CREATE INDEX IF NOT EXISTS idx_email_studio_ver_status ON email_studio_template_versions (template_id, status);

CREATE TABLE IF NOT EXISTS email_studio_audit_events (
    id BIGSERIAL PRIMARY KEY,
    template_key VARCHAR(100) NOT NULL,
    locale VARCHAR(20) NOT NULL,
    version_number INT,
    previous_active_version INT,
    new_active_version INT,
    operation VARCHAR(60) NOT NULL,
    outcome VARCHAR(40) NOT NULL,
    actor_id VARCHAR(120) NOT NULL,
    actor_role VARCHAR(60),
    masked_recipient VARCHAR(120),
    change_reason VARCHAR(500),
    correlation_id VARCHAR(120),
    details VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_email_studio_audit_tpl ON email_studio_audit_events (template_key, locale, created_at);
CREATE INDEX IF NOT EXISTS idx_email_studio_audit_op ON email_studio_audit_events (operation, created_at);

-- Module 22: Multi-Provider Failover, Bounce/Complaint Webhook Events & Recipient Suppression Lists
CREATE INDEX IF NOT EXISTS idx_deliv_rec_prov_msg_id ON notification_delivery_records (provider_message_id);

CREATE TABLE IF NOT EXISTS email_recipient_suppressions (
    id BIGSERIAL PRIMARY KEY,
    recipient_hash VARCHAR(64) NOT NULL,
    masked_recipient VARCHAR(120) NOT NULL,
    scope_type VARCHAR(30) NOT NULL DEFAULT 'GLOBAL',
    tenant_id BIGINT,
    communication_purpose VARCHAR(60),
    reason VARCHAR(60) NOT NULL,
    bounce_category VARCHAR(60),
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    provider_id VARCHAR(60),
    source_event_id VARCHAR(120),
    soft_bounce_count INT NOT NULL DEFAULT 0,
    created_by VARCHAR(120),
    unsuppressed_by VARCHAR(120),
    unsuppressed_reason VARCHAR(500),
    unsuppressed_at TIMESTAMP WITHOUT TIME ZONE,
    correlation_id VARCHAR(120),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    lock_version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_email_supp_hash_status ON email_recipient_suppressions (recipient_hash, status);
CREATE INDEX IF NOT EXISTS idx_email_supp_tenant_status ON email_recipient_suppressions (tenant_id, status);
CREATE INDEX IF NOT EXISTS idx_email_supp_reason ON email_recipient_suppressions (reason, status);

CREATE TABLE IF NOT EXISTS email_delivery_webhook_events (
    id BIGSERIAL PRIMARY KEY,
    provider_id VARCHAR(60) NOT NULL,
    provider_event_id VARCHAR(150) NOT NULL,
    provider_message_id VARCHAR(150),
    delivery_record_id BIGINT,
    tenant_id BIGINT,
    event_type VARCHAR(40) NOT NULL,
    bounce_classification VARCHAR(60),
    processing_outcome VARCHAR(40) NOT NULL,
    diagnostic_summary VARCHAR(500),
    payload_sha256 VARCHAR(64),
    provider_timestamp BIGINT,
    processed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    correlation_id VARCHAR(120),
    CONSTRAINT uk_deliv_webhook_prov_evt UNIQUE (provider_id, provider_event_id)
);

CREATE INDEX IF NOT EXISTS idx_deliv_webhook_msg_id ON email_delivery_webhook_events (provider_message_id);
CREATE INDEX IF NOT EXISTS idx_deliv_webhook_rec_id ON email_delivery_webhook_events (delivery_record_id);

-- Module 23: Notification Inbox, Preferences, Quiet Hours, Timezone & Digest Management
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS quiet_hours_enabled BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS quiet_hours_start VARCHAR(10) DEFAULT '22:00';
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS quiet_hours_end VARCHAR(10) DEFAULT '08:00';
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS timezone VARCHAR(60) DEFAULT 'UTC';
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS digest_enabled BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS digest_frequency VARCHAR(20) DEFAULT 'DAILY';

CREATE INDEX IF NOT EXISTS idx_notifications_user_type_created
    ON notifications (user_id, type, created_at);

CREATE INDEX IF NOT EXISTS idx_notifications_user_status_type
    ON notifications (user_id, status, type, created_at);

CREATE TABLE IF NOT EXISTS notification_digest_batches (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    tenant_id BIGINT,
    recipient_email VARCHAR(255) NOT NULL,
    batch_key VARCHAR(150) NOT NULL UNIQUE,
    frequency VARCHAR(30) NOT NULL DEFAULT 'DAILY',
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    item_count INT NOT NULL DEFAULT 0,
    window_start TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    window_end TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    delivery_record_id BIGINT,
    error_reason VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP WITHOUT TIME ZONE,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_digest_batch_user_created ON notification_digest_batches (user_id, created_at);
CREATE INDEX IF NOT EXISTS idx_digest_batch_status ON notification_digest_batches (status);

CREATE TABLE IF NOT EXISTS notification_digest_items (
    id BIGSERIAL PRIMARY KEY,
    batch_id BIGINT NOT NULL REFERENCES notification_digest_batches(id) ON DELETE CASCADE,
    notification_id BIGINT NOT NULL UNIQUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_digest_items_batch ON notification_digest_items (batch_id);
CREATE INDEX IF NOT EXISTS idx_digest_items_notif ON notification_digest_items (notification_id);

-- Module 24: Background Job and Scheduling Service, Reminders, Cancellation, Escalations & Stale-Job Recovery
CREATE TABLE IF NOT EXISTS scheduled_jobs (
    id BIGSERIAL PRIMARY KEY,
    job_key VARCHAR(64) NOT NULL UNIQUE,
    job_type VARCHAR(64) NOT NULL,
    tenant_id BIGINT,
    recipient_id BIGINT NOT NULL,
    recipient_email VARCHAR(255),
    business_entity_id VARCHAR(128),
    business_entity_type VARCHAR(64),
    scheduled_time TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'SCHEDULED',
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    next_attempt_time TIMESTAMP WITHOUT TIME ZONE,
    lease_owner VARCHAR(128),
    lease_expires_at TIMESTAMP WITHOUT TIME ZONE,
    fencing_token BIGINT NOT NULL DEFAULT 0,
    idempotency_key VARCHAR(150) UNIQUE,
    correlation_id VARCHAR(64),
    payload VARCHAR(2048),
    last_error VARCHAR(1000),
    last_error_category VARCHAR(64),
    escalated BOOLEAN NOT NULL DEFAULT FALSE,
    escalation_level INT NOT NULL DEFAULT 0,
    escalated_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    cancelled_at TIMESTAMP WITHOUT TIME ZONE,
    cancelled_by VARCHAR(128),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sched_jobs_claim ON scheduled_jobs (status, scheduled_time);
CREATE INDEX IF NOT EXISTS idx_sched_jobs_retry_claim ON scheduled_jobs (status, next_attempt_time);
CREATE INDEX IF NOT EXISTS idx_sched_jobs_lease_stale ON scheduled_jobs (status, lease_expires_at);
CREATE INDEX IF NOT EXISTS idx_sched_jobs_tenant_recip ON scheduled_jobs (tenant_id, recipient_id, created_at);
CREATE INDEX IF NOT EXISTS idx_sched_jobs_type ON scheduled_jobs (job_type, status);
CREATE INDEX IF NOT EXISTS idx_sched_jobs_biz_entity ON scheduled_jobs (business_entity_type, business_entity_id);

CREATE TABLE IF NOT EXISTS scheduled_job_executions (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT NOT NULL REFERENCES scheduled_jobs(id) ON DELETE CASCADE,
    attempt_number INT NOT NULL,
    worker_id VARCHAR(128) NOT NULL,
    fencing_token BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL,
    started_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    finished_at TIMESTAMP WITHOUT TIME ZONE,
    error_message VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sched_job_exec_job ON scheduled_job_executions (job_id, attempt_number);

-- Module 25: Real-Time Notification Service, Server-Sent Events, Browser Push & Cross-Device Synchronization
CREATE TABLE IF NOT EXISTS notification_push_subscriptions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    tenant_id BIGINT,
    endpoint VARCHAR(1024) NOT NULL,
    p256dh_key VARCHAR(255) NOT NULL,
    auth_key VARCHAR(255) NOT NULL,
    user_agent VARCHAR(512),
    device_type VARCHAR(64) DEFAULT 'DESKTOP',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    last_delivery_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    last_delivery_status VARCHAR(32),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_push_sub_user_endpoint UNIQUE (user_id, endpoint)
);

CREATE INDEX IF NOT EXISTS idx_push_sub_user_tenant_status ON notification_push_subscriptions(user_id, tenant_id, status);
CREATE INDEX IF NOT EXISTS idx_push_sub_endpoint ON notification_push_subscriptions(endpoint);
CREATE INDEX IF NOT EXISTS idx_push_sub_status ON notification_push_subscriptions(status);

-- Module 28: Notification Entitlement Enforcement, Quota Management & Concurrency-Safe Usage Records
CREATE TABLE IF NOT EXISTS notification_usage_records (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    feature_key VARCHAR(64) NOT NULL,
    period_key VARCHAR(32) NOT NULL,
    quota_limit INT NOT NULL DEFAULT 0,
    consumed_count INT NOT NULL DEFAULT 0,
    reserved_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_notif_usage_tenant_feature_period UNIQUE (tenant_id, feature_key, period_key)
);

CREATE INDEX IF NOT EXISTS idx_notif_usage_tenant_period ON notification_usage_records (tenant_id, period_key);

CREATE TABLE IF NOT EXISTS notification_usage_reservations (
    id BIGSERIAL PRIMARY KEY,
    reservation_id VARCHAR(64) NOT NULL UNIQUE,
    tenant_id BIGINT NOT NULL,
    feature_key VARCHAR(64) NOT NULL,
    idempotency_key VARCHAR(255),
    status VARCHAR(32) NOT NULL,
    units INT NOT NULL DEFAULT 1,
    reserved_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    resolution_reason VARCHAR(255),
    CONSTRAINT uk_notif_usage_res_tenant_idemp UNIQUE (tenant_id, feature_key, idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_notif_usage_res_status_exp ON notification_usage_reservations (status, expires_at);

-- Module 29: Notification-side Subscription-Derived Eligibility Projection
CREATE TABLE IF NOT EXISTS notification_subscription_projections (
    id BIGSERIAL PRIMARY KEY,
    subscription_id BIGINT,
    company_id BIGINT NOT NULL UNIQUE,
    plan_code VARCHAR(64) NOT NULL,
    plan_version INT DEFAULT 1,
    status VARCHAR(32) NOT NULL,
    subscription_active BOOLEAN NOT NULL DEFAULT true,
    current_period_start TIMESTAMP WITHOUT TIME ZONE,
    current_period_end TIMESTAMP WITHOUT TIME ZONE,
    cancel_effective_at TIMESTAMP WITHOUT TIME ZONE,
    entitled_features TEXT,
    last_applied_event_id VARCHAR(255),
    last_applied_event_timestamp TIMESTAMP WITHOUT TIME ZONE,
    last_applied_version BIGINT NOT NULL DEFAULT 1,
    last_reconciled_at TIMESTAMP WITHOUT TIME ZONE,
    reconciliation_status VARCHAR(32) NOT NULL DEFAULT 'IN_SYNC',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_notif_sub_proj_company UNIQUE (company_id)
);

CREATE INDEX IF NOT EXISTS idx_notif_sub_proj_status ON notification_subscription_projections (status);
CREATE INDEX IF NOT EXISTS idx_notif_sub_proj_reconciled ON notification_subscription_projections (last_reconciled_at);

-- Module 32: Notification Policy Explainability, Feedback & Delivery Quality Monitoring
CREATE TABLE IF NOT EXISTS notification_decision_audits (
    id BIGSERIAL PRIMARY KEY,
    decision_id VARCHAR(80) NOT NULL UNIQUE,
    notification_id BIGINT,
    tenant_id BIGINT,
    user_id BIGINT,
    event_type VARCHAR(80),
    outcome VARCHAR(40) NOT NULL,
    effective_priority VARCHAR(20) NOT NULL,
    selected_channels VARCHAR(255),
    suppressed_channels VARCHAR(2000),
    deferred_channels VARCHAR(1000),
    reason_codes VARCHAR(1000),
    primary_reason_code VARCHAR(60),
    explanation VARCHAR(2000),
    matched_policy_key VARCHAR(100),
    matched_policy_version INT,
    correlation_id VARCHAR(120),
    idempotency_key VARCHAR(255),
    fallback_applied BOOLEAN DEFAULT FALSE,
    dry_run BOOLEAN DEFAULT FALSE,
    evaluated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_notif_dec_audit_tenant_outcome ON notification_decision_audits (tenant_id, outcome);
CREATE INDEX IF NOT EXISTS idx_notif_dec_audit_user ON notification_decision_audits (user_id);
CREATE INDEX IF NOT EXISTS idx_notif_dec_audit_notification ON notification_decision_audits (notification_id);
CREATE INDEX IF NOT EXISTS idx_notif_dec_audit_evaluated_at ON notification_decision_audits (evaluated_at);

CREATE TABLE IF NOT EXISTS notification_feedbacks (
    id BIGSERIAL PRIMARY KEY,
    notification_id BIGINT NOT NULL,
    tenant_id BIGINT,
    user_id BIGINT NOT NULL,
    feedback_type VARCHAR(40) NOT NULL,
    comment VARCHAR(500),
    status VARCHAR(40) NOT NULL DEFAULT 'SUBMITTED',
    correlation_id VARCHAR(120),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_notif_feedback_notif_user UNIQUE (notification_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_notif_feedback_tenant_type ON notification_feedbacks (tenant_id, feedback_type);
CREATE INDEX IF NOT EXISTS idx_notif_feedback_user ON notification_feedbacks (user_id);
CREATE INDEX IF NOT EXISTS idx_notif_feedback_notification ON notification_feedbacks (notification_id);

-- Module 33: Notification Automation Engine, Event Triggers, Rule Builder & Scheduled Workflows
CREATE TABLE IF NOT EXISTS notification_automation_rules (
    id BIGSERIAL PRIMARY KEY,
    rule_key VARCHAR(64) NOT NULL UNIQUE,
    rule_name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    tenant_id BIGINT,
    trigger_type VARCHAR(80) NOT NULL,
    trigger_event_type VARCHAR(100),
    conditions_json TEXT NOT NULL,
    actions_json TEXT NOT NULL,
    execution_mode VARCHAR(40) NOT NULL DEFAULT 'SYNCHRONOUS',
    cron_expression VARCHAR(100),
    schedule_delay_seconds INT DEFAULT 0,
    version INT NOT NULL DEFAULT 1,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_notif_auto_rule_tenant_trigger ON notification_automation_rules (tenant_id, trigger_event_type, status);
CREATE INDEX IF NOT EXISTS idx_notif_auto_rule_key ON notification_automation_rules (rule_key);
CREATE INDEX IF NOT EXISTS idx_notif_auto_rule_status ON notification_automation_rules (status);

CREATE TABLE IF NOT EXISTS notification_automation_executions (
    id BIGSERIAL PRIMARY KEY,
    execution_id VARCHAR(80) NOT NULL UNIQUE,
    rule_id BIGINT NOT NULL,
    rule_key VARCHAR(64) NOT NULL,
    rule_version INT NOT NULL,
    tenant_id BIGINT,
    trigger_event_id VARCHAR(128),
    trigger_event_type VARCHAR(100),
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    scheduled_time TIMESTAMP WITHOUT TIME ZONE,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    attempt_count INT NOT NULL DEFAULT 1,
    correlation_id VARCHAR(120),
    idempotency_key VARCHAR(255) UNIQUE,
    failure_reason VARCHAR(1000),
    actions_executed_count INT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_notif_auto_exec_rule_status ON notification_automation_executions (rule_id, status);
CREATE INDEX IF NOT EXISTS idx_notif_auto_exec_tenant_status ON notification_automation_executions (tenant_id, status);
CREATE INDEX IF NOT EXISTS idx_notif_auto_exec_idempotency ON notification_automation_executions (idempotency_key);
CREATE INDEX IF NOT EXISTS idx_notif_auto_exec_created ON notification_automation_executions (created_at);

-- Module 43: Feature Flags, Progressive Delivery, Tenant-Safe Rollouts & Emergency Controls
CREATE TABLE IF NOT EXISTS notification_feature_flags (
    id BIGSERIAL PRIMARY KEY,
    flag_key VARCHAR(120) NOT NULL UNIQUE,
    name VARCHAR(200) NOT NULL,
    description VARCHAR(500),
    category VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    default_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    emergency_disabled BOOLEAN NOT NULL DEFAULT FALSE,
    rollout_percentage INT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    updated_by VARCHAR(100),
    change_reason VARCHAR(500)
);

CREATE INDEX IF NOT EXISTS idx_notif_ff_key ON notification_feature_flags (flag_key);
CREATE INDEX IF NOT EXISTS idx_notif_ff_status ON notification_feature_flags (status);

CREATE TABLE IF NOT EXISTS notification_tenant_flag_overrides (
    id BIGSERIAL PRIMARY KEY,
    flag_key VARCHAR(120) NOT NULL,
    tenant_id BIGINT NOT NULL,
    enabled BOOLEAN NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(100),
    reason VARCHAR(500),
    CONSTRAINT uk_notif_tenant_flag UNIQUE (flag_key, tenant_id)
);

CREATE INDEX IF NOT EXISTS idx_notif_tfo_tenant ON notification_tenant_flag_overrides (tenant_id);
CREATE INDEX IF NOT EXISTS idx_notif_tfo_flag ON notification_tenant_flag_overrides (flag_key);

CREATE TABLE IF NOT EXISTS notification_feature_flag_audits (
    id BIGSERIAL PRIMARY KEY,
    flag_key VARCHAR(120) NOT NULL,
    action VARCHAR(50) NOT NULL,
    actor VARCHAR(100) NOT NULL,
    previous_state_json TEXT,
    new_state_json TEXT,
    reason VARCHAR(500),
    tenant_id BIGINT,
    correlation_id VARCHAR(120),
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_notif_ffa_key ON notification_feature_flag_audits (flag_key);
CREATE INDEX IF NOT EXISTS idx_notif_ffa_tenant ON notification_feature_flag_audits (tenant_id);
CREATE INDEX IF NOT EXISTS idx_notif_ffa_timestamp ON notification_feature_flag_audits (timestamp);










-- =========================================================================
-- Module 45: Tenant-Specific Notification Configuration, Policy Isolation & Safe Customization
-- =========================================================================

CREATE TABLE IF NOT EXISTS notification_tenant_configurations (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT NOT NULL UNIQUE,
    revision BIGINT NOT NULL DEFAULT 1,
    schema_version VARCHAR(20) NOT NULL DEFAULT '1.0',
    default_locale VARCHAR(10),
    reminder_lead_time_minutes INT,
    sender_display_name VARCHAR(100),
    reply_to_email VARCHAR(255),
    logo_url VARCHAR(500),
    primary_brand_color_hex VARCHAR(10),
    email_channel_enabled BOOLEAN,
    in_app_channel_enabled BOOLEAN,
    sms_channel_enabled BOOLEAN,
    webhook_channel_enabled BOOLEAN,
    quiet_hours_enabled BOOLEAN,
    quiet_hours_start VARCHAR(10),
    quiet_hours_end VARCHAR(10),
    timezone VARCHAR(60),
    digest_frequency VARCHAR(20),
    permitted_categories VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(100),
    change_reason VARCHAR(500)
);

CREATE INDEX IF NOT EXISTS idx_notif_tenant_cfg_tenant ON notification_tenant_configurations (tenant_id);

CREATE TABLE IF NOT EXISTS notification_tenant_configuration_audits (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    action VARCHAR(50) NOT NULL,
    actor VARCHAR(100) NOT NULL,
    previous_state_json TEXT,
    new_state_json TEXT,
    reason VARCHAR(500),
    revision BIGINT,
    correlation_id VARCHAR(120),
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_notif_tca_tenant ON notification_tenant_configuration_audits (tenant_id);
CREATE INDEX IF NOT EXISTS idx_notif_tca_timestamp ON notification_tenant_configuration_audits (timestamp);

-- Module 46: Notification Data Portability, Schema Evolution & Migration Coordination
CREATE TABLE IF NOT EXISTS notification_migration_checkpoints (
    id BIGSERIAL PRIMARY KEY,
    migration_version VARCHAR(50) NOT NULL,
    description VARCHAR(255) NOT NULL,
    applied_by VARCHAR(100),
    execution_time_ms BIGINT NOT NULL DEFAULT 0,
    integrity_status VARCHAR(50) NOT NULL DEFAULT 'PASSED',
    checksum VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_notif_mig_chk_version ON notification_migration_checkpoints (migration_version);
CREATE INDEX IF NOT EXISTS idx_notif_mig_chk_created ON notification_migration_checkpoints (created_at);

CREATE TABLE IF NOT EXISTS notification_data_portability_audits (
    id BIGSERIAL PRIMARY KEY,
    package_type VARCHAR(50) NOT NULL,
    action VARCHAR(50) NOT NULL,
    actor VARCHAR(100) NOT NULL,
    tenant_id BIGINT,
    user_id BIGINT,
    record_count INT NOT NULL DEFAULT 0,
    checksum VARCHAR(100),
    format_version VARCHAR(20) NOT NULL DEFAULT '1.0',
    status VARCHAR(50) NOT NULL,
    error_message VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_notif_port_audit_tenant ON notification_data_portability_audits (tenant_id);
CREATE INDEX IF NOT EXISTS idx_notif_port_audit_user ON notification_data_portability_audits (user_id);
CREATE INDEX IF NOT EXISTS idx_notif_port_audit_created ON notification_data_portability_audits (created_at);
