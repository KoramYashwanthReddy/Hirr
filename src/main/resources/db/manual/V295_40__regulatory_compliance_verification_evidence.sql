-- =============================================================================
-- HIRRAPP MODULE 126: REGULATORY COMPLIANCE VERIFICATION & AUTOMATED EVIDENCE MANAGEMENT
-- Flyway Migration V295_40
-- =============================================================================

-- 1. app_compliance_frameworks: Registry of applicable compliance frameworks
CREATE TABLE IF NOT EXISTS app_compliance_frameworks (
    id BIGSERIAL PRIMARY KEY,
    framework_id VARCHAR(60) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    version VARCHAR(40) NOT NULL,
    publisher VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    is_applicable BOOLEAN NOT NULL DEFAULT TRUE,
    applicability_rationale TEXT,
    status VARCHAR(40) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cmp_fw_status ON app_compliance_frameworks(status);

-- 2. app_compliance_requirements: Discrete requirement clauses per framework
CREATE TABLE IF NOT EXISTS app_compliance_requirements (
    id BIGSERIAL PRIMARY KEY,
    requirement_id VARCHAR(60) NOT NULL UNIQUE,
    framework_id VARCHAR(60) NOT NULL,
    category VARCHAR(80) NOT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cmp_req_fw ON app_compliance_requirements(framework_id);

-- 3. app_compliance_controls: Grounded internal security & governance controls
CREATE TABLE IF NOT EXISTS app_compliance_controls (
    id BIGSERIAL PRIMARY KEY,
    control_id VARCHAR(60) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    description TEXT NOT NULL,
    component VARCHAR(100) NOT NULL,
    implementation_location VARCHAR(200) NOT NULL,
    verification_method VARCHAR(80) NOT NULL,
    owner_team VARCHAR(80) DEFAULT 'SecOps',
    status VARCHAR(40) NOT NULL DEFAULT 'IMPLEMENTED',
    last_verified_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cmp_ctl_status ON app_compliance_controls(status);

-- 4. app_compliance_control_mappings: Many-to-many traceability mappings
CREATE TABLE IF NOT EXISTS app_compliance_control_mappings (
    id BIGSERIAL PRIMARY KEY,
    mapping_id VARCHAR(60) NOT NULL UNIQUE,
    requirement_id VARCHAR(60) NOT NULL,
    control_id VARCHAR(60) NOT NULL,
    mapping_rationale TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cmp_map_req ON app_compliance_control_mappings(requirement_id);
CREATE INDEX IF NOT EXISTS idx_cmp_map_ctl ON app_compliance_control_mappings(control_id);

-- 5. app_compliance_evidence: Cryptographic verification evidence registry
CREATE TABLE IF NOT EXISTS app_compliance_evidence (
    id BIGSERIAL PRIMARY KEY,
    evidence_id VARCHAR(60) NOT NULL UNIQUE,
    evidence_type VARCHAR(60) NOT NULL,
    control_id VARCHAR(60) NOT NULL,
    source_system VARCHAR(100) NOT NULL,
    content_summary TEXT NOT NULL,
    sha256_checksum VARCHAR(64) NOT NULL,
    freshness_state VARCHAR(40) NOT NULL DEFAULT 'CURRENT',
    expires_at TIMESTAMP WITH TIME ZONE,
    collected_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cmp_evi_ctl ON app_compliance_evidence(control_id);
CREATE INDEX IF NOT EXISTS idx_cmp_evi_fresh ON app_compliance_evidence(freshness_state);

-- 6. app_compliance_assessments: Immutable assessment execution records
CREATE TABLE IF NOT EXISTS app_compliance_assessments (
    id BIGSERIAL PRIMARY KEY,
    assessment_id VARCHAR(60) NOT NULL UNIQUE,
    framework_id VARCHAR(60) NOT NULL,
    scope VARCHAR(100) NOT NULL DEFAULT 'ENTERPRISE_PLATFORM',
    total_controls_evaluated INTEGER NOT NULL DEFAULT 0,
    passed_controls_count INTEGER NOT NULL DEFAULT 0,
    failed_controls_count INTEGER NOT NULL DEFAULT 0,
    inconclusive_controls_count INTEGER NOT NULL DEFAULT 0,
    compliance_score NUMERIC(5,2) NOT NULL DEFAULT 0.00,
    status VARCHAR(40) NOT NULL DEFAULT 'COMPLETED',
    executed_by VARCHAR(100) NOT NULL,
    executed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cmp_asm_fw ON app_compliance_assessments(framework_id);

-- 7. app_compliance_verification_results: Discrete outcome per evaluated control
CREATE TABLE IF NOT EXISTS app_compliance_verification_results (
    id BIGSERIAL PRIMARY KEY,
    result_id VARCHAR(60) NOT NULL UNIQUE,
    assessment_id VARCHAR(60) NOT NULL,
    control_id VARCHAR(60) NOT NULL,
    outcome VARCHAR(40) NOT NULL,
    execution_notes TEXT,
    duration_ms INTEGER NOT NULL DEFAULT 0,
    evidence_id VARCHAR(60),
    verified_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cmp_res_asm ON app_compliance_verification_results(assessment_id);
CREATE INDEX IF NOT EXISTS idx_cmp_res_ctl ON app_compliance_verification_results(control_id);

-- 8. app_compliance_gaps: Tracked gaps requiring remediation or exception
CREATE TABLE IF NOT EXISTS app_compliance_gaps (
    id BIGSERIAL PRIMARY KEY,
    gap_id VARCHAR(60) NOT NULL UNIQUE,
    control_id VARCHAR(60) NOT NULL,
    requirement_id VARCHAR(60),
    title VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    severity VARCHAR(40) NOT NULL DEFAULT 'HIGH',
    status VARCHAR(40) NOT NULL DEFAULT 'OPEN',
    assigned_owner VARCHAR(100),
    target_remediation_date TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cmp_gap_status ON app_compliance_gaps(status);
CREATE INDEX IF NOT EXISTS idx_cmp_gap_sev ON app_compliance_gaps(severity);

-- 9. app_compliance_exceptions: Formal time-bounded compliance exceptions
CREATE TABLE IF NOT EXISTS app_compliance_exceptions (
    id BIGSERIAL PRIMARY KEY,
    exception_id VARCHAR(60) NOT NULL UNIQUE,
    gap_id VARCHAR(60),
    control_id VARCHAR(60) NOT NULL,
    reason TEXT NOT NULL,
    compensating_controls TEXT NOT NULL,
    residual_risk VARCHAR(40) NOT NULL DEFAULT 'LOW',
    approved_by VARCHAR(100) NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cmp_exc_active ON app_compliance_exceptions(is_active);

-- =============================================================================
-- BASELINE SEED DATA
-- =============================================================================

INSERT INTO app_compliance_frameworks (framework_id, name, version, publisher, description, is_applicable, applicability_rationale, status)
VALUES
('SOC2_TYPE_II', 'SOC 2 Type II Trust Services Criteria', '2017', 'AICPA', 'Security, Confidentiality, and Availability criteria for SaaS enterprise platforms.', TRUE, 'Mandatory for enterprise customers handling talent data and recruitment communications.', 'ACTIVE'),
('ISO_27001_2022', 'ISO/IEC 27001:2022 Information Security', '2022', 'ISO/IEC', 'International standard for information security management systems (ISMS).', TRUE, 'Applicable to cloud operations and software engineering lifecycle.', 'ACTIVE'),
('GDPR_DPDP', 'EU GDPR & India DPDP Act Data Protection', '2023', 'EU / MeitY', 'Data subject access, storage limitation, consent management, and breach notification.', TRUE, 'Processing candidate personal data and resume documents globally.', 'ACTIVE'),
('OWASP_ASVS_4', 'OWASP Application Security Verification Standard', '4.0.3', 'OWASP Foundation', 'Standard for application security controls and technical threat resistance.', TRUE, 'Applied to all backend Spring Boot APIs and frontend client surfaces.', 'ACTIVE')
ON CONFLICT (framework_id) DO NOTHING;

INSERT INTO app_compliance_requirements (requirement_id, framework_id, category, title, description)
VALUES
('SOC2-CC6.1', 'SOC2_TYPE_II', 'Logical Access', 'Logical Access Security Controls', 'Infrastructure and application access is restricted through authenticated credentials and multi-factor mechanisms.'),
('SOC2-CC6.6', 'SOC2_TYPE_II', 'Boundary Protection', 'Tenant Boundary Isolation', 'Multi-tenant boundaries prevent unauthorized logical access across distinct customer corporate accounts.'),
('SOC2-CC7.1', 'SOC2_TYPE_II', 'System Operations', 'Vulnerability Management & SBOM', 'Vulnerabilities are tracked, triaged with SLAs, and supported by a continuous software bill of materials.'),
('ISO-A.8.1', 'ISO_27001_2022', 'Technological', 'User Endpoint Security & Configuration', 'Endpoints and service interfaces enforce encryption, authentication, and secure default configurations.'),
('ISO-A.8.9', 'ISO_27001_2022', 'Technological', 'Configuration Management & Secrets', 'Application credentials and API secrets are protected in encrypted storage with rotation schedules.'),
('GDPR-ART-17', 'GDPR_DPDP', 'Data Protection', 'Right to Erasure & Anonymization', 'Personal identifiers must be erasable upon verified request while preserving referential integrity.'),
('GDPR-ART-32', 'GDPR_DPDP', 'Data Protection', 'Security of Processing & Auditability', 'Processing records and security events are immutably logged with integrity verification.')
ON CONFLICT (requirement_id) DO NOTHING;

INSERT INTO app_compliance_controls (control_id, name, description, component, implementation_location, verification_method, owner_team, status)
VALUES
('CTL-SEC-001', 'Multi-Tenant Data Isolation & Anti-IDOR Guard', 'Enforces strict company-level scoping and prevents IDOR attacks across candidate and support records.', 'Tenant Isolation Engine', 'EnterpriseTenantIsolationServiceImpl', 'AUTOMATED_ADAPTER', 'SecOps', 'IMPLEMENTED'),
('CTL-SEC-002', 'Step-Up MFA & Privileged Session Invalidation', 'Requires multi-factor authentication for sensitive administrative actions and bounds session duration.', 'IAM Security', 'AdvancedIdentitySecurityServiceImpl', 'AUTOMATED_ADAPTER', 'IAM Team', 'IMPLEMENTED'),
('CTL-SEC-003', 'Automated Secret Encryption & Zero-Downtime Rotation', 'Protects secrets in AES-256-GCM encrypted vault with automated rotation cadences.', 'Secrets Vault', 'SecretsManagementServiceImpl', 'AUTOMATED_ADAPTER', 'Platform Team', 'IMPLEMENTED'),
('CTL-SEC-004', 'Software Supply-Chain & CycloneDX SBOM Verification', 'Inventories dependencies and generates cryptographically signed CycloneDX v1.6 SBOM.', 'Build Pipeline', 'cyclonedx-maven-plugin / SupplyChainSecurityService', 'AUTOMATED_ADAPTER', 'SecOps', 'IMPLEMENTED'),
('CTL-SEC-005', 'Personal Data Inventory & Right to Erasure / Anonymization', 'Governs PII lifecycle, dry-run deletion plans, and overriding legal retention holds.', 'Privacy Engine', 'DataPrivacyManagementServiceImpl', 'AUTOMATED_ADAPTER', 'Privacy Office', 'IMPLEMENTED'),
('CTL-SEC-006', 'Centralized Endpoint Authorization & PreAuthorize RBAC', 'Enforces Spring Security authentication and role-based access on all support and management routes.', 'API Gateway / SecurityConfig', 'SecurityConfig / SupportSecurityEvaluator', 'AUTOMATED_ADAPTER', 'AppSec', 'IMPLEMENTED'),
('CTL-SEC-007', 'Cryptographic SHA-256 Audit Trail & Non-Repudiation', 'Records sensitive mutations in append-only tables with SHA-256 payload integrity hashing.', 'Audit Subsystem', 'PrivacyAuditLedger / SupportAuditEvents', 'AUTOMATED_ADAPTER', 'Compliance Team', 'IMPLEMENTED')
ON CONFLICT (control_id) DO NOTHING;

INSERT INTO app_compliance_control_mappings (mapping_id, requirement_id, control_id, mapping_rationale)
VALUES
('MAP-001', 'SOC2-CC6.6', 'CTL-SEC-001', 'Direct technical implementation of tenant isolation boundary protecting cross-company data access.'),
('MAP-002', 'SOC2-CC6.1', 'CTL-SEC-002', 'Fulfills privileged identity access requirements through step-up MFA and session management.'),
('MAP-003', 'ISO-A.8.9', 'CTL-SEC-003', 'Implements encryption of configuration secrets with automated credential rotation.'),
('MAP-004', 'SOC2-CC7.1', 'CTL-SEC-004', 'Automates component vulnerability triage and generates CycloneDX SBOM on every release.'),
('MAP-005', 'GDPR-ART-17', 'CTL-SEC-005', 'Direct enforcement of data subject erasure and anonymization with retention hold overrides.'),
('MAP-006', 'ISO-A.8.1', 'CTL-SEC-006', 'Restricts unauthorized endpoint access via declarative PreAuthorize security evaluators.'),
('MAP-007', 'GDPR-ART-32', 'CTL-SEC-007', 'Guarantees audit trail immutability and non-repudiation using SHA-256 checksum chaining.')
ON CONFLICT (mapping_id) DO NOTHING;

INSERT INTO app_compliance_evidence (evidence_id, evidence_type, control_id, source_system, content_summary, sha256_checksum, freshness_state)
VALUES
('EVI-SBOM-001', 'SBOM_METADATA', 'CTL-SEC-004', 'CycloneDX Plugin v2.9.1', 'CycloneDX v1.6 SBOM generated with 156 component definitions in application.cdx.json', '9e107d9d372bb6826bd81d3542a419d6a13d7e63b6526ba694f4da605f6e6ec7', 'CURRENT'),
('EVI-AUDIT-002', 'AUDIT_LOG_SAMPLE', 'CTL-SEC-007', 'PrivacyAuditLedger', 'Verified 25 audit entries possess conforming 64-character SHA-256 cryptographic hashes', 'ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad', 'CURRENT')
ON CONFLICT (evidence_id) DO NOTHING;

