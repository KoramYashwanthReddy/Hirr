-- =============================================================================
-- Module 131 — Enterprise Accessibility Compliance & Inclusive User Experience Verification
-- Phase 27 — Frontend Excellence, User Experience & Inclusive Design
-- Flyway Database Migration: V295_45
-- =============================================================================

-- 1. Accessibility Audit Rules (WCAG 2.2 Level AA Standard)
CREATE TABLE IF NOT EXISTS app_accessibility_audit_rules (
    id BIGSERIAL PRIMARY KEY,
    rule_id VARCHAR(64) UNIQUE NOT NULL,
    wcag_criterion VARCHAR(32) NOT NULL,
    wcag_level VARCHAR(8) NOT NULL DEFAULT 'AA',
    wcag_principle VARCHAR(32) NOT NULL,
    title VARCHAR(255) NOT NULL,
    description VARCHAR(500),
    evaluation_type VARCHAR(32) NOT NULL DEFAULT 'AUTOMATED',
    target_element_selector VARCHAR(255),
    severity VARCHAR(32) NOT NULL DEFAULT 'MAJOR',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_app_a11y_rule_crit ON app_accessibility_audit_rules(wcag_criterion);
CREATE INDEX IF NOT EXISTS idx_app_a11y_rule_principle ON app_accessibility_audit_rules(wcag_principle);
CREATE INDEX IF NOT EXISTS idx_app_a11y_rule_type ON app_accessibility_audit_rules(evaluation_type);

-- 2. Accessibility Evaluations & Audit Runs
CREATE TABLE IF NOT EXISTS app_accessibility_evaluations (
    id BIGSERIAL PRIMARY KEY,
    evaluation_id VARCHAR(64) UNIQUE NOT NULL,
    evaluation_type VARCHAR(32) NOT NULL DEFAULT 'AUTOMATED_SCAN',
    scope_url VARCHAR(255) NOT NULL,
    page_name VARCHAR(128) NOT NULL,
    wcag_conformance_level VARCHAR(8) NOT NULL DEFAULT 'AA',
    status VARCHAR(32) NOT NULL DEFAULT 'COMPLETED',
    total_rules_evaluated INT NOT NULL DEFAULT 0,
    passed_rules_count INT NOT NULL DEFAULT 0,
    failed_rules_count INT NOT NULL DEFAULT 0,
    warning_rules_count INT NOT NULL DEFAULT 0,
    compliance_score_percent NUMERIC(5,2) NOT NULL DEFAULT 100.00,
    evaluator VARCHAR(128) NOT NULL DEFAULT 'system',
    evaluated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    evidence_checksum_sha256 VARCHAR(64) NOT NULL,
    summary_notes VARCHAR(1000)
);

CREATE INDEX IF NOT EXISTS idx_app_a11y_eval_type ON app_accessibility_evaluations(evaluation_type);
CREATE INDEX IF NOT EXISTS idx_app_a11y_eval_status ON app_accessibility_evaluations(status);
CREATE INDEX IF NOT EXISTS idx_app_a11y_eval_page ON app_accessibility_evaluations(page_name);

-- 3. Accessibility Issues Register
CREATE TABLE IF NOT EXISTS app_accessibility_issues (
    id BIGSERIAL PRIMARY KEY,
    issue_id VARCHAR(64) UNIQUE NOT NULL,
    evaluation_id VARCHAR(64),
    rule_id VARCHAR(64) NOT NULL,
    wcag_criterion VARCHAR(32) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'MAJOR',
    component_name VARCHAR(128) NOT NULL,
    page_url VARCHAR(255) NOT NULL,
    dom_selector VARCHAR(255),
    issue_description VARCHAR(1000) NOT NULL,
    remediation_guidance VARCHAR(1000),
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    reported_by VARCHAR(128) NOT NULL,
    assigned_to VARCHAR(128),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_a11y_iss_rule FOREIGN KEY (rule_id) REFERENCES app_accessibility_audit_rules(rule_id) ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_app_a11y_iss_eval ON app_accessibility_issues(evaluation_id);
CREATE INDEX IF NOT EXISTS idx_app_a11y_iss_rule_id ON app_accessibility_issues(rule_id);
CREATE INDEX IF NOT EXISTS idx_app_a11y_iss_status ON app_accessibility_issues(status);
CREATE INDEX IF NOT EXISTS idx_app_a11y_iss_sev ON app_accessibility_issues(severity);

-- 4. Accessibility Remediations & Verifications
CREATE TABLE IF NOT EXISTS app_accessibility_remediations (
    id BIGSERIAL PRIMARY KEY,
    remediation_id VARCHAR(64) UNIQUE NOT NULL,
    issue_id VARCHAR(64) NOT NULL,
    remediation_summary VARCHAR(500) NOT NULL,
    changes_applied_json TEXT,
    verification_method VARCHAR(64) NOT NULL DEFAULT 'AUTOMATED_RETEST',
    remediated_by VARCHAR(128) NOT NULL,
    verified_by VARCHAR(128),
    verified_at TIMESTAMPTZ,
    remediation_status VARCHAR(32) NOT NULL DEFAULT 'APPLIED',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_a11y_rem_iss FOREIGN KEY (issue_id) REFERENCES app_accessibility_issues(issue_id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_a11y_rem_iss_id ON app_accessibility_remediations(issue_id);
CREATE INDEX IF NOT EXISTS idx_app_a11y_rem_status ON app_accessibility_remediations(remediation_status);

-- 5. Accessibility User Preferences
CREATE TABLE IF NOT EXISTS app_accessibility_user_preferences (
    id BIGSERIAL PRIMARY KEY,
    preference_id VARCHAR(64) UNIQUE NOT NULL,
    user_id BIGINT,
    username VARCHAR(128) NOT NULL,
    contrast_mode VARCHAR(32) NOT NULL DEFAULT 'STANDARD',
    reduced_motion_override VARCHAR(32) NOT NULL DEFAULT 'SYSTEM',
    text_scale_percent INT NOT NULL DEFAULT 100,
    font_preference VARCHAR(32) NOT NULL DEFAULT 'DEFAULT',
    screen_reader_hints_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_app_a11y_pref_user UNIQUE (username)
);

CREATE INDEX IF NOT EXISTS idx_app_a11y_pref_user ON app_accessibility_user_preferences(username);

-- 6. Accessibility Cryptographic Audit Ledger
CREATE TABLE IF NOT EXISTS app_accessibility_audit_ledger (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) UNIQUE NOT NULL,
    entity_id VARCHAR(64) NOT NULL,
    action VARCHAR(64) NOT NULL,
    previous_state VARCHAR(64),
    new_state VARCHAR(64),
    actor VARCHAR(128) NOT NULL,
    actor_role VARCHAR(64),
    sha256_checksum VARCHAR(64) NOT NULL,
    metadata_json TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_app_a11y_audit_entity ON app_accessibility_audit_ledger(entity_id);
CREATE INDEX IF NOT EXISTS idx_app_a11y_audit_action ON app_accessibility_audit_ledger(action);

-- Baseline Seed Data: WCAG 2.2 Level AA Rules
INSERT INTO app_accessibility_audit_rules (rule_id, wcag_criterion, wcag_level, wcag_principle, title, description, evaluation_type, target_element_selector, severity)
VALUES
    ('RULE-1.1.1-IMG-ALT', '1.1.1', 'A', 'PERCEIVABLE', 'Informative Images Have Descriptive Alt Text', 'Images must specify non-empty alt text describing purpose; decorative images use alt="" and aria-hidden="true".', 'AUTOMATED', 'img, svg, [role="img"]', 'CRITICAL'),
    ('RULE-1.3.1-LANDMARKS', '1.3.1', 'A', 'PERCEIVABLE', 'Proper Landmark Structure & Heading Hierarchy', 'Views require header, nav, main, footer landmarks and single h1 followed by sequential heading levels.', 'AUTOMATED', 'header, nav, main, footer, h1, h2, h3', 'MAJOR'),
    ('RULE-1.4.3-CONTRAST', '1.4.3', 'AA', 'PERCEIVABLE', 'Sufficient Text Color Contrast (4.5:1 / 3:1)', 'Normal text must have at least 4.5:1 contrast against background; large text must have at least 3:1 contrast.', 'AUTOMATED', 'p, span, h1, h2, h3, h4, h5, h6, a, button', 'CRITICAL'),
    ('RULE-1.4.10-REFLOW', '1.4.10', 'AA', 'PERCEIVABLE', 'Reflow Without Two-Dimensional Scroll at 320px', 'Content reflows gracefully up to 400% zoom (320px equivalent width) without horizontal scrolling.', 'HYBRID', 'body, main, .container', 'MAJOR'),
    ('RULE-1.4.11-NONTEXT-CONTRAST', '1.4.11', 'AA', 'PERCEIVABLE', 'UI Components & Graphic Contrast (3:1)', 'Interactive controls, boundaries, active states, and icons must exhibit ≥ 3:1 contrast against adjacent background.', 'AUTOMATED', 'button, input, select, .badge, .border', 'MAJOR'),
    ('RULE-2.1.1-KEYBOARD-NAV', '2.1.1', 'A', 'OPERABLE', 'Full Keyboard Traversal & Operability', 'Every interactive element is operable via Tab, Enter, Space, Arrows, and Escape without mouse reliance.', 'HYBRID', 'a, button, input, select, textarea, [tabindex]', 'CRITICAL'),
    ('RULE-2.1.2-NO-KEYBOARD-TRAP', '2.1.2', 'A', 'OPERABLE', 'Zero Unintentional Keyboard Traps', 'Keyboard focus is never trapped in any component. Modals trap focus during active open state and release on close.', 'HYBRID', '[role="dialog"], modal, body', 'CRITICAL'),
    ('RULE-2.4.1-SKIP-LINKS', '2.4.1', 'A', 'OPERABLE', 'Skip-to-Content Navigation Link Present', 'A visible-on-focus skip link allows keyboard users to bypass header/navigation landmarks directly to main content.', 'AUTOMATED', '.skip-link, [href="#main-content"]', 'MAJOR'),
    ('RULE-2.4.3-FOCUS-ORDER', '2.4.3', 'A', 'OPERABLE', 'Logical Sequential Focus Order', 'Focus sequence follows natural reading flow and DOM structure preserving user context.', 'MANUAL_ASSISTIVE', 'body, [tabindex]', 'MAJOR'),
    ('RULE-2.4.7-FOCUS-VISIBLE', '2.4.7', 'AA', 'OPERABLE', 'High-Contrast Visible Focus Indicator', 'All focusable controls display a distinct, high-contrast focus indicator (:focus-visible with ≥ 2px outline and ≥ 3:1 contrast).', 'AUTOMATED', ':focus-visible', 'CRITICAL'),
    ('RULE-2.5.8-TARGET-SIZE', '2.5.8', 'AA', 'OPERABLE', 'Pointer Target Minimum Size (24x24 / 44x44)', 'Touch targets must be at least 44x44 CSS pixels for mobile touch and 24x24 CSS pixels for pointer devices.', 'AUTOMATED', 'button, a, input[type="checkbox"], input[type="radio"]', 'MAJOR'),
    ('RULE-3.3.1-ERROR-ID', '3.3.1', 'A', 'UNDERSTANDABLE', 'Explicit Form Error Identification', 'Validation errors clearly identify erroneous fields in text and associate with inputs via aria-describedby.', 'AUTOMATED', 'input[aria-invalid="true"], .error-message', 'CRITICAL'),
    ('RULE-3.3.2-LABELS', '3.3.2', 'A', 'UNDERSTANDABLE', 'Programmatic Labels for All Inputs', 'Every input, select, and textarea element has a programmatically linked <label for="..."> or aria-label.', 'AUTOMATED', 'input, select, textarea', 'CRITICAL'),
    ('RULE-4.1.2-NAME-ROLE-VAL', '4.1.2', 'A', 'ROBUST', 'Component Name, Role, and Value Accessible', 'Custom UI widgets expose proper ARIA roles, accessible names, and state attributes (aria-expanded, aria-selected).', 'AUTOMATED', '[role], button, dialog', 'CRITICAL'),
    ('RULE-4.1.3-STATUS-MESSAGES', '4.1.3', 'AA', 'ROBUST', 'Dynamic Status & Alert Announcements', 'Status messages and dynamic alerts announce via role="status", role="alert", or aria-live regions without stealing focus.', 'HYBRID', '[aria-live], [role="status"], [role="alert"]', 'MAJOR')
ON CONFLICT (rule_id) DO NOTHING;

-- Baseline Seed Data: Initial Audited Evaluations
INSERT INTO app_accessibility_evaluations (evaluation_id, evaluation_type, scope_url, page_name, wcag_conformance_level, status, total_rules_evaluated, passed_rules_count, failed_rules_count, warning_rules_count, compliance_score_percent, evaluator, evaluated_at, evidence_checksum_sha256, summary_notes)
VALUES
    ('EVAL-A11Y-001', 'AUTOMATED_SCAN', '/frontend/app/support-accessibility/index.html', 'Support Accessibility Console', 'AA', 'COMPLETED', 15, 15, 0, 0, 100.00, 'system-a11y-scanner', CURRENT_TIMESTAMP - INTERVAL '1 hour', '5b98f2b3882759e6f332c9431c195561a069f9571e7a5c898141be309a67a501', 'Full automated pass across WCAG 2.2 AA rules. Zero contrast, focus, or landmark defects.'),
    ('EVAL-A11Y-002', 'AUTOMATED_SCAN', '/frontend/app/user/jobs/jobs.html', 'Candidate Job Search & Listings', 'AA', 'COMPLETED', 15, 14, 1, 0, 93.33, 'system-a11y-scanner', CURRENT_TIMESTAMP - INTERVAL '3 hours', '3f2d4889c09c2a8b9821815ad7091217e997ef05c742918451f2a363a033c489', 'Minor target size issue detected on quick-filter tags; remediated with min-height: 44px.'),
    ('EVAL-A11Y-003', 'MANUAL_AUDIT', '/frontend/app/user/applications/application-detail.html', 'Application Timeline & Detail View', 'AA', 'COMPLETED', 15, 13, 2, 0, 86.67, 'accessibility.expert@hyrrapp.io', CURRENT_TIMESTAMP - INTERVAL '1 day', '87c2b6479f64a5113d782163351989508d519b7a44fbc4e8e581e28509cf6e9e', 'Screen reader NVDA evaluation of timeline cards. ARIA-live alerts verified for status updates.'),
    ('EVAL-A11Y-004', 'ASSISTIVE_TECH_VERIFICATION', '/frontend/app/company-owner/tickets/tickets.html', 'Company Owner Support Tickets', 'AA', 'COMPLETED', 15, 15, 0, 0, 100.00, 'screen-reader-evaluator', CURRENT_TIMESTAMP - INTERVAL '2 days', '2b71946028120d53c7a0210e30d1d2c0b02f928e370a273e86c07659556d11b3', 'Verified full keyboard-only traversal, modal focus trapping, and JAWS screen reader navigation.')
ON CONFLICT (evaluation_id) DO NOTHING;

-- Baseline Seed Data: Tracked Accessibility Issues
INSERT INTO app_accessibility_issues (issue_id, evaluation_id, rule_id, wcag_criterion, severity, component_name, page_url, dom_selector, issue_description, remediation_guidance, status, reported_by, assigned_to)
VALUES
    ('ISSUE-A11Y-101', 'EVAL-A11Y-002', 'RULE-2.5.8-TARGET-SIZE', '2.5.8', 'MAJOR', 'JobFilterPill', '/frontend/app/user/jobs/jobs.html', '.filter-pill-btn', 'Filter pill buttons had touch target height of 32px below 44px minimum.', 'Apply padding and min-height: 44px in mobile styles and min-width: 44px.', 'RESOLVED', 'system-a11y-scanner', 'frontend.lead@hyrrapp.io'),
    ('ISSUE-A11Y-102', 'EVAL-A11Y-003', 'RULE-1.1.1-IMG-ALT', '1.1.1', 'A', 'CompanyLogoPlaceholder', '/frontend/app/user/applications/application-detail.html', '.company-avatar img', 'Company avatar img lacked fallback alt text when image fails to load.', 'Add alt="Company Logo" or dynamic company name to alt attribute.', 'VERIFIED', 'accessibility.expert@hyrrapp.io', 'ui.engineer@hyrrapp.io'),
    ('ISSUE-A11Y-103', 'EVAL-A11Y-003', 'RULE-4.1.3-STATUS-MESSAGES', '4.1.3', 'AA', 'ApplicationStatusBadge', '/frontend/app/user/applications/application-detail.html', '.status-badge-container', 'Status change from In Review to Interview Scheduled did not announce to screen readers.', 'Wrap status banner in container with role="status" and aria-live="polite".', 'VERIFIED', 'accessibility.expert@hyrrapp.io', 'ui.engineer@hyrrapp.io')
ON CONFLICT (issue_id) DO NOTHING;

-- Baseline Seed Data: Remediation Records
INSERT INTO app_accessibility_remediations (remediation_id, issue_id, remediation_summary, changes_applied_json, verification_method, remediated_by, verified_by, verified_at, remediation_status)
VALUES
    ('REM-A11Y-001', 'ISSUE-A11Y-101', 'Updated filter pills min-height to 44px and added touch padding', '{"selector":".filter-pill-btn","css":{"minHeight":"44px","minWidth":"44px","padding":"10px 16px"}}', 'AUTOMATED_RETEST', 'frontend.lead@hyrrapp.io', 'qa.lead@hyrrapp.io', CURRENT_TIMESTAMP - INTERVAL '2 hours', 'VERIFIED'),
    ('REM-A11Y-002', 'ISSUE-A11Y-102', 'Added company name fallback in alt attribute of avatar image', '{"element":"img","attribute":"alt","value":"{companyName} Logo"}', 'SCREEN_READER_NVDA', 'ui.engineer@hyrrapp.io', 'accessibility.expert@hyrrapp.io', CURRENT_TIMESTAMP - INTERVAL '12 hours', 'VERIFIED'),
    ('REM-A11Y-003', 'ISSUE-A11Y-103', 'Wrapped application status badge in live region with role="status"', '{"element":"div","attributes":{"role":"status","aria-live":"polite"}}', 'SCREEN_READER_NVDA', 'ui.engineer@hyrrapp.io', 'accessibility.expert@hyrrapp.io', CURRENT_TIMESTAMP - INTERVAL '10 hours', 'VERIFIED')
ON CONFLICT (remediation_id) DO NOTHING;

-- Baseline Seed Data: User Preferences
INSERT INTO app_accessibility_user_preferences (preference_id, user_id, username, contrast_mode, reduced_motion_override, text_scale_percent, font_preference, screen_reader_hints_enabled)
VALUES
    ('PREF-A11Y-SYS', 1, 'system.admin@hyrrapp.io', 'STANDARD', 'SYSTEM', 100, 'DEFAULT', TRUE),
    ('PREF-A11Y-SRE', 2, 'lead.sre@hyrrapp.io', 'HIGH_CONTRAST', 'ENABLED', 125, 'HIGH_LEGIBILITY', TRUE),
    ('PREF-A11Y-AUD', 3, 'chief.auditor@hyrrapp.io', 'STANDARD', 'SYSTEM', 100, 'DEFAULT', TRUE)
ON CONFLICT (username) DO NOTHING;

-- Baseline Seed Data: Audit Ledger
INSERT INTO app_accessibility_audit_ledger (event_id, entity_id, action, previous_state, new_state, actor, actor_role, sha256_checksum, metadata_json)
VALUES
    ('LEDGER-A11Y-001', 'EVAL-A11Y-001', 'SCAN_COMPLETED', 'STARTED', 'COMPLETED', 'system-a11y-scanner', 'SYSTEM', '5b98f2b3882759e6f332c9431c195561a069f9571e7a5c898141be309a67a501', '{"rulesEvaluated":15,"passed":15,"failed":0,"score":100.0}'),
    ('LEDGER-A11Y-002', 'ISSUE-A11Y-101', 'ISSUE_RESOLVED', 'OPEN', 'RESOLVED', 'frontend.lead@hyrrapp.io', 'ROLE_SUPPORT_ADMIN', '7a13d7890f5b9c1d2e3f4a5b6c7d8e9f0123456789abcdef0123456789abcdef', '{"remediationId":"REM-A11Y-001","method":"AUTOMATED_RETEST"}'),
    ('LEDGER-A11Y-003', 'ISSUE-A11Y-102', 'ISSUE_VERIFIED', 'RESOLVED', 'VERIFIED', 'accessibility.expert@hyrrapp.io', 'ROLE_ADMIN', '9b2c3d4e5f6a7b8c9d0e1f2a3b4c5d6e7f8a9b0c1d2e3f4a5b6c7d8e9f012345', '{"remediationId":"REM-A11Y-002","method":"SCREEN_READER_NVDA"}')
ON CONFLICT (event_id) DO NOTHING;

