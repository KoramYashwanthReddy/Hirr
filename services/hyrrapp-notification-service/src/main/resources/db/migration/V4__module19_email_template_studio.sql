-- =============================================================================
-- Module 19: Super Admin Email Template Studio, Immutable Version History
--            & Audit Log Schema (V4)
-- =============================================================================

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

