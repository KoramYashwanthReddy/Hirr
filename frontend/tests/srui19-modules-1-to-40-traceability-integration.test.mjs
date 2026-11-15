import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

test('SRUI-19 Layer 1 & 2: Identity, Role Initialization & Permission Mapping Verification', () => {
    // 1. Role.java & SupportRole.java parity
    const roleJava = fs.readFileSync(path.join(projectRoot, 'src', 'main', 'java', 'com', 'hyrrapp', 'modules', 'auth', 'entity', 'Role.java'), 'utf8');
    const supportRoleJava = fs.readFileSync(path.join(projectRoot, 'src', 'main', 'java', 'com', 'hyrrapp', 'modules', 'support', 'identity', 'entity', 'SupportRole.java'), 'utf8');

    const expectedRoles = [
        'SUPPORT_AGENT',
        'SUPPORT_SPECIALIST',
        'SUPPORT_LEAD',
        'SUPPORT_MANAGER',
        'SUPPORT_ADMIN',
        'SUPPORT_AUDITOR'
    ];

    for (const r of expectedRoles) {
        assert.ok(roleJava.includes(r), `Role.java must define ${r}`);
        assert.ok(supportRoleJava.includes(r), `SupportRole.java must define ${r}`);
    }

    // 2. Permission Registry tier validation
    const registryJava = fs.readFileSync(path.join(projectRoot, 'src', 'main', 'java', 'com', 'hyrrapp', 'modules', 'support', 'authorization', 'entity', 'SupportRolePermissionRegistry.java'), 'utf8');
    assert.ok(registryJava.includes('SUPPORT_AGENT'), 'Registry must register SUPPORT_AGENT');
    assert.ok(registryJava.includes('SUPPORT_SPECIALIST'), 'Registry must register SUPPORT_SPECIALIST');
    assert.ok(registryJava.includes('SUPPORT_LEAD'), 'Registry must register SUPPORT_LEAD');
    assert.ok(registryJava.includes('SUPPORT_MANAGER'), 'Registry must register SUPPORT_MANAGER');
    assert.ok(registryJava.includes('SUPPORT_ADMIN'), 'Registry must register SUPPORT_ADMIN');
    assert.ok(registryJava.includes('SUPPORT_AUDITOR'), 'Registry must register SUPPORT_AUDITOR');

    // 3. Auditor zero-mutation guard verification in SupportSecurityEvaluator
    const evaluatorJava = fs.readFileSync(path.join(projectRoot, 'src', 'main', 'java', 'com', 'hyrrapp', 'modules', 'support', 'authorization', 'security', 'SupportSecurityEvaluator.java'), 'utf8');
    assert.ok(evaluatorJava.includes('Auditor zero-mutation guard') || evaluatorJava.includes('isAuditorOnly'), 'SupportSecurityEvaluator must enforce zero-mutation guard for auditor');
});

test('SRUI-19 Layer 3 & 4: Database Migrations, Ticket APIs & Reference Integrity', () => {
    // 1. Verify existence and ordering of Support DB migrations (V228 through V254)
    const manualDbPath = path.join(projectRoot, 'src', 'main', 'resources', 'db', 'manual');
    assert.ok(fs.existsSync(manualDbPath), 'db/manual directory must exist');

    const keyMigrations = [
        'V228_1__support_system_audit_baseline.sql',
        'V232_1__support_identity_integration_and_role_lifecycle.sql',
        'V233_1__support_authorization_and_permission_policies.sql',
        'V237_1__support_ticket_service_and_unique_ticket_references.sql',
        'V240_1__ticket_lifecycle_state_machine_and_status_transitions.sql',
        'V244_1__support_agent_workspace_and_unified_ticket_inbox.sql',
        'V247_1__support_internal_notes_and_collaboration.sql',
        'V250_1__support_attachment_service_and_storage.sql',
        'V252_1__support_saved_replies_and_templates.sql',
        'V253_1__evidence_history_attachment_integrity_and_retention.sql'
    ];

    for (const m of keyMigrations) {
        assert.ok(fs.existsSync(path.join(manualDbPath, m)), `Migration ${m} must exist`);
    }

    // 2. Ticket Controller mapping
    const ticketControllerJava = fs.readFileSync(path.join(projectRoot, 'src', 'main', 'java', 'com', 'hyrrapp', 'modules', 'support', 'ticket', 'controller', 'SupportTicketController.java'), 'utf8');
    assert.ok(ticketControllerJava.includes('@RequestMapping("/api/v1/support/tickets")'), 'Controller must map to /api/v1/support/tickets');
    assert.ok(ticketControllerJava.includes('@PreAuthorize("@supportSecurity.canAccessTicket(#reference)")'), 'Ticket read must enforce canAccessTicket');
    assert.ok(ticketControllerJava.includes('@PreAuthorize("@supportSecurity.canModifyTicket(#reference)")'), 'Ticket mutation must enforce canModifyTicket');
});

test('SRUI-19 Layer 5, 6 & 7: Customer, Agent, Notes & Secure Evidence UI Endpoints', () => {
    // 1. Customer User Help Center
    const helpHtml = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'user', 'help', 'help.html'), 'utf8');
    assert.ok(helpHtml.includes('Help & Support Center'), 'Customer help must render title');

    // 2. Company Owner Tickets 4-File Rule
    const companyTicketsDir = path.join(projectRoot, 'frontend', 'app', 'company-owner', 'tickets');
    const files = fs.readdirSync(companyTicketsDir);
    assert.deepStrictEqual(files.sort(), ['tickets.api.js', 'tickets.css', 'tickets.html', 'tickets.js'].sort());

    // 3. Support Agent Workspace Dual-Channel Separation
    const agentHtml = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'support-agent', 'index.html'), 'utf8');
    assert.ok(agentHtml.includes('id="drawer-conversation-messages"'), 'Agent UI must have customer conversation container');
    assert.ok(agentHtml.includes('id="container-internal-notes-list"'), 'Agent UI must have internal notes container');
    assert.ok(agentHtml.includes('🔒 Internal Support Notes'), 'Agent UI must visually mark internal notes as locked/private');

    // 4. Evidence verification section
    assert.ok(agentHtml.includes('id="drawer-evidence-section"'), 'Agent UI must have diagnostic evidence section');
});

test('SRUI-19 Layer 8, 9 & 10: Management, Specialist Triage & Escalation Workflows', () => {
    // 1. Lead Console & Specialized Escalations
    const leadHtml = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'support-lead', 'index.html'), 'utf8');
    assert.ok(leadHtml.includes('id="table-lead-escalations"'), 'Lead UI must render specialized escalation table');
    assert.ok(leadHtml.includes('id="form-lead-transfer"'), 'Lead UI must render handoff transfer form');

    // 2. Manager Workload Roster
    const managerHtml = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'support-manager', 'index.html'), 'utf8');
    assert.ok(managerHtml.includes('id="tbody-mgr-workloads"'), 'Manager UI must render workloads roster');

    // 3. Admin Governance Directory
    const adminHtml = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'support-admin', 'index.html'), 'utf8');
    assert.ok(adminHtml.includes('id="tbody-admin-support-teams"'), 'Admin UI must render support teams directory');

    // 4. Auditor Read-Only Compliance Portal
    const auditorHtml = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'support-auditor', 'index.html'), 'utf8');
    assert.ok(auditorHtml.includes('Zero-Mutation') || auditorHtml.includes('zero-mutation'), 'Auditor UI must state zero-mutation invariant');
    assert.ok(auditorHtml.includes('id="form-verify-integrity"'), 'Auditor UI must provide SHA-256 verification form');
});

test('SRUI-19 Layer 11, 12, 13, 14 & 15: Navigation, Tenant Isolation & Modules 1–40 Traceability', async () => {
    // 1. Permission-aware navigation utility
    const navModule = await import('file:///' + path.join(projectRoot, 'frontend', 'app', 'common', 'support-nav.js').replace(/\\/g, '/'));
    assert.strictEqual(typeof navModule.initSupportNav, 'function', 'initSupportNav must be exported');
    assert.strictEqual(typeof navModule.canAccessWorkspace, 'function', 'canAccessWorkspace must be exported');

    // 2. Tenant isolation in backend evaluator
    const evaluatorJava = fs.readFileSync(path.join(projectRoot, 'src', 'main', 'java', 'com', 'hyrrapp', 'modules', 'support', 'authorization', 'security', 'SupportSecurityEvaluator.java'), 'utf8');
    assert.ok(evaluatorJava.includes('checkCompanyScopeMatch') || evaluatorJava.includes('resolveUserCompanyScope'), 'Security evaluator must enforce tenant isolation checks');

    // 3. Modules 1-40 Architecture Catalogs verification
    const archDir = path.join(projectRoot, 'src', 'main', 'resources', 'architecture');
    assert.ok(fs.existsSync(path.join(archDir, 'ticket-classification-catalog.json')), 'Module 22 catalog must exist');
    assert.ok(fs.existsSync(path.join(archDir, 'ticket-priority-severity-impact-catalog.json')), 'Module 23 catalog must exist');
    assert.ok(fs.existsSync(path.join(archDir, 'ticket-lifecycle-catalog.json')), 'Module 24 catalog must exist');
    assert.ok(fs.existsSync(path.join(archDir, 'ticket-lifecycle-mutation-catalog.json')), 'Module 29 catalog must exist');
    assert.ok(fs.existsSync(path.join(archDir, 'support-conversation-message-lifecycle-catalog.json')), 'Module 36 catalog must exist');
});
