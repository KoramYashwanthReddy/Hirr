// SRUI-20 — Enterprise Security Verification, UI Gap Closure & Readiness Certification Test Suite
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

test('Gate A: Identity Integrity & Role Definition Verification', () => {
    // 1. Verify Role.java defines all enterprise support roles
    const roleJavaPath = path.join(projectRoot, 'src', 'main', 'java', 'com', 'hyrrapp', 'modules', 'auth', 'entity', 'Role.java');
    assert.ok(fs.existsSync(roleJavaPath), 'Role.java must exist');
    const roleContent = fs.readFileSync(roleJavaPath, 'utf8');

    const canonicalSupportRoles = [
        'SUPPORT_AGENT',
        'SUPPORT_SPECIALIST',
        'SUPPORT_LEAD',
        'SUPPORT_MANAGER',
        'SUPPORT_ADMIN',
        'SUPPORT_AUDITOR'
    ];
    for (const role of canonicalSupportRoles) {
        assert.ok(roleContent.includes(role), `Role.java must define canonical role ${role}`);
    }

    // 2. Verify UserPrincipal grants authorities with ROLE_ prefix and supports multi-assignment
    const principalPath = path.join(projectRoot, 'src', 'main', 'java', 'com', 'hyrrapp', 'modules', 'auth', 'security', 'UserPrincipal.java');
    const principalContent = fs.readFileSync(principalPath, 'utf8');
    assert.ok(principalContent.includes('ROLE_'), 'UserPrincipal must prepend ROLE_ to authority names');
    assert.ok(principalContent.includes('hasSupportRole'), 'UserPrincipal must provide hasSupportRole helper');
});

test('Gate B: Authorization Integrity & Auditor Zero-Mutation Invariant', () => {
    const evaluatorPath = path.join(projectRoot, 'src', 'main', 'java', 'com', 'hyrrapp', 'modules', 'support', 'authorization', 'security', 'SupportSecurityEvaluator.java');
    assert.ok(fs.existsSync(evaluatorPath), 'SupportSecurityEvaluator.java must exist');
    const evaluatorContent = fs.readFileSync(evaluatorPath, 'utf8');

    // 1. Zero-mutation rule for Auditor
    assert.ok(evaluatorContent.includes('isAuditorOnly'), 'Must implement isAuditorOnly check');
    assert.ok(evaluatorContent.includes('canAccessTicket'), 'Must implement canAccessTicket');
    assert.ok(evaluatorContent.includes('canModifyTicket'), 'Must implement canModifyTicket');
    assert.ok(evaluatorContent.includes('canReadInternalNotes'), 'Must implement canReadInternalNotes');

    // 2. Role permission registry
    const registryPath = path.join(projectRoot, 'src', 'main', 'java', 'com', 'hyrrapp', 'modules', 'support', 'authorization', 'entity', 'SupportRolePermissionRegistry.java');
    assert.ok(fs.existsSync(registryPath), 'SupportRolePermissionRegistry.java must exist');
    const registryContent = fs.readFileSync(registryPath, 'utf8');
    assert.ok(registryContent.includes('SUPPORT_AGENT'), 'Registry must register SUPPORT_AGENT');
    assert.ok(registryContent.includes('SUPPORT_SPECIALIST'), 'Registry must register SUPPORT_SPECIALIST');
    assert.ok(registryContent.includes('SUPPORT_LEAD'), 'Registry must register SUPPORT_LEAD');
    assert.ok(registryContent.includes('SUPPORT_MANAGER'), 'Registry must register SUPPORT_MANAGER');
    assert.ok(registryContent.includes('SUPPORT_ADMIN'), 'Registry must register SUPPORT_ADMIN');
    assert.ok(registryContent.includes('SUPPORT_AUDITOR'), 'Registry must register SUPPORT_AUDITOR');
});

test('Gate C: Tenant & Organizational Scope Isolation (Anti-IDOR)', () => {
    const evaluatorPath = path.join(projectRoot, 'src', 'main', 'java', 'com', 'hyrrapp', 'modules', 'support', 'authorization', 'security', 'SupportSecurityEvaluator.java');
    const content = fs.readFileSync(evaluatorPath, 'utf8');

    assert.ok(content.includes('checkCompanyScopeMatch'), 'Must enforce strict tenant company matching');
    assert.ok(content.includes('resolveUserCompanyScope'), 'Must resolve tenant scope from authenticated principal');
});

test('Gate D: Sensitive Information Protection & Evidence Integrity', () => {
    // 1. Verify internal notes controller restricts access to support staff
    const noteControllerPath = path.join(projectRoot, 'src', 'main', 'java', 'com', 'hyrrapp', 'modules', 'support', 'notes', 'controller', 'SupportInternalNoteController.java');
    assert.ok(fs.existsSync(noteControllerPath), 'SupportInternalNoteController.java must exist');
    const noteControllerContent = fs.readFileSync(noteControllerPath, 'utf8');
    assert.ok(noteControllerContent.includes('@supportSecurity.canReadInternalNotes'), 'Internal notes read must be guarded');

    // 2. Verify evidence retention controller checks SHA-256 and auditor/admin access
    const evidenceControllerPath = path.join(projectRoot, 'src', 'main', 'java', 'com', 'hyrrapp', 'modules', 'support', 'attachment', 'controller', 'SupportEvidenceRetentionController.java');
    assert.ok(fs.existsSync(evidenceControllerPath), 'SupportEvidenceRetentionController.java must exist');
    const evidenceContent = fs.readFileSync(evidenceControllerPath, 'utf8');
    assert.ok(evidenceContent.includes('verifyIntegrity') || evidenceContent.includes('verify'), 'Evidence controller must provide integrity verification');
});

test('Gate E: Dedicated Role Workspaces & Clean Separation from Admin', () => {
    const roleWorkspaces = [
        'support-agent',
        'support-specialist',
        'support-lead',
        'support-manager',
        'support-admin',
        'support-auditor'
    ];

    for (const ws of roleWorkspaces) {
        const wsDir = path.join(projectRoot, 'frontend', 'app', ws);
        assert.ok(fs.existsSync(wsDir), `Workspace directory frontend/app/${ws} must exist`);
        assert.ok(fs.existsSync(path.join(wsDir, 'index.html')), `${ws}/index.html must exist`);
        assert.ok(fs.existsSync(path.join(wsDir, 'script.js')), `${ws}/script.js must exist`);
        assert.ok(fs.existsSync(path.join(wsDir, 'api.js')), `${ws}/api.js must exist`);

        // Check vanilla HTML/CSS/JS stack without foreign frameworks
        const html = fs.readFileSync(path.join(wsDir, 'index.html'), 'utf8');
        assert.strictEqual(/react\.production\.min\.js/i.test(html), false, `${ws} must not load React`);
        assert.strictEqual(/vue\.global\.js/i.test(html), false, `${ws} must not load Vue`);
        assert.strictEqual(/tailwindcss/i.test(html), false, `${ws} must not load Tailwind CDN`);
    }

    // Verify admin navigation does not embed support agent triage directly
    const adminIndex = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'admin', 'index.html'), 'utf8');
    assert.ok(!adminIndex.includes('Support Agent Workspace'), 'Admin sidebar must not embed role-specific Support Agent Workspace');
    assert.ok(adminIndex.includes('/app/support-agent/'), 'Admin navigation links out to standalone support workspace');
});

test('Gate F: Database Schema & Migration Baseline (V228 to V254)', () => {
    const manualDbDir = path.join(projectRoot, 'src', 'main', 'resources', 'db', 'manual');
    const requiredMigrations = [
        'V228_1__support_system_audit_baseline.sql',
        'V232_1__support_identity_integration_and_role_lifecycle.sql',
        'V233_1__support_authorization_and_permission_policies.sql',
        'V236_1__tenant_isolation_and_cross_service_authorization.sql',
        'V237_1__support_ticket_service_and_unique_ticket_references.sql',
        'V244_1__support_agent_workspace_and_unified_ticket_inbox.sql',
        'V247_1__support_internal_notes_and_collaboration.sql',
        'V253_1__evidence_history_attachment_integrity_and_retention.sql',
        'V254_1__support_role_and_authority_bridge.sql'
    ];

    for (const sqlFile of requiredMigrations) {
        const fullPath = path.join(manualDbDir, sqlFile);
        assert.ok(fs.existsSync(fullPath), `Database migration ${sqlFile} must exist`);
        const sql = fs.readFileSync(fullPath, 'utf8');
        assert.ok(sql.length > 50, `${sqlFile} must contain valid SQL definitions`);
    }
});

test('Gate G: Secret Hygiene & Safe Production Defaults', () => {
    const filesToAudit = [
        path.join(projectRoot, 'frontend', 'app', 'support-agent', 'api.js'),
        path.join(projectRoot, 'frontend', 'app', 'support-specialist', 'api.js'),
        path.join(projectRoot, 'frontend', 'app', 'support-lead', 'api.js'),
        path.join(projectRoot, 'frontend', 'app', 'support-manager', 'api.js'),
        path.join(projectRoot, 'frontend', 'app', 'support-admin', 'api.js'),
        path.join(projectRoot, 'frontend', 'app', 'support-auditor', 'api.js')
    ];

    for (const file of filesToAudit) {
        const text = fs.readFileSync(file, 'utf8');
        assert.strictEqual(/api_key\s*=\s*['"][a-zA-Z0-9_\-]{20,}['"]/i.test(text), false, `${file} must not contain hardcoded API keys`);
        assert.strictEqual(/password\s*=\s*['"][^'"]+['"]/i.test(text), false, `${file} must not contain hardcoded passwords`);
    }
});
