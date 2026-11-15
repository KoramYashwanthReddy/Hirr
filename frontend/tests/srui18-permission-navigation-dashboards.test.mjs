import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

test('SRUI-18 Suite 1: Permission-Aware Navigation & Route Availability Matrix', async () => {
    // 1. Verify support navigation module exists and exports expected functions
    const navModulePath = path.join(projectRoot, 'frontend', 'app', 'common', 'support-nav.js');
    assert.ok(fs.existsSync(navModulePath), 'frontend/app/common/support-nav.js must exist');
    const navCode = fs.readFileSync(navModulePath, 'utf8');

    assert.ok(navCode.includes('function canAccessWorkspace'), 'support-nav.js must export canAccessWorkspace');
    assert.ok(navCode.includes('function initSupportNav'), 'support-nav.js must export initSupportNav');
    assert.ok(navCode.includes('SUPPORT_NAV_ROUTES'), 'support-nav.js must define SUPPORT_NAV_ROUTES');

    // 2. Dynamically import support-nav functions in Node
    const nav = await import('file:///' + navModulePath.replace(/\\/g, '/'));

    // 3. Test permission matrix for each workspace key
    // Agent workspace: accessible to all support roles
    assert.strictEqual(nav.canAccessWorkspace('agent', 'SUPPORT_AGENT'), true);
    assert.strictEqual(nav.canAccessWorkspace('agent', 'SUPPORT_LEAD'), true);
    assert.strictEqual(nav.canAccessWorkspace('agent', 'SUPPORT_MANAGER'), true);
    assert.strictEqual(nav.canAccessWorkspace('agent', 'SUPPORT_ADMIN'), true);
    assert.strictEqual(nav.canAccessWorkspace('agent', 'SUPPORT_AUDITOR'), true);
    assert.strictEqual(nav.canAccessWorkspace('agent', 'USER'), false);

    // Lead workspace: restricted to Lead, Specialist, Manager, Admin
    assert.strictEqual(nav.canAccessWorkspace('lead', 'SUPPORT_AGENT'), false);
    assert.strictEqual(nav.canAccessWorkspace('lead', 'SUPPORT_LEAD'), true);
    assert.strictEqual(nav.canAccessWorkspace('lead', 'SUPPORT_SPECIALIST'), true);
    assert.strictEqual(nav.canAccessWorkspace('lead', 'SUPPORT_MANAGER'), true);
    assert.strictEqual(nav.canAccessWorkspace('lead', 'SUPPORT_ADMIN'), true);

    // Manager workspace: restricted to Manager, Admin
    assert.strictEqual(nav.canAccessWorkspace('manager', 'SUPPORT_AGENT'), false);
    assert.strictEqual(nav.canAccessWorkspace('manager', 'SUPPORT_LEAD'), false);
    assert.strictEqual(nav.canAccessWorkspace('manager', 'SUPPORT_MANAGER'), true);
    assert.strictEqual(nav.canAccessWorkspace('manager', 'SUPPORT_ADMIN'), true);

    // Admin workspace: restricted to Admin, SuperAdmin, SupportAdmin
    assert.strictEqual(nav.canAccessWorkspace('admin', 'SUPPORT_AGENT'), false);
    assert.strictEqual(nav.canAccessWorkspace('admin', 'SUPPORT_LEAD'), false);
    assert.strictEqual(nav.canAccessWorkspace('admin', 'SUPPORT_MANAGER'), false);
    assert.strictEqual(nav.canAccessWorkspace('admin', 'SUPPORT_ADMIN'), true);
    assert.strictEqual(nav.canAccessWorkspace('admin', 'ADMIN'), true);

    // Auditor workspace: restricted to Auditor, SupportAdmin, Admin
    assert.strictEqual(nav.canAccessWorkspace('auditor', 'SUPPORT_AGENT'), false);
    assert.strictEqual(nav.canAccessWorkspace('auditor', 'SUPPORT_LEAD'), false);
    assert.strictEqual(nav.canAccessWorkspace('auditor', 'SUPPORT_AUDITOR'), true);
    assert.strictEqual(nav.canAccessWorkspace('auditor', 'SUPPORT_ADMIN'), true);

    // 4. Verify all routes lead to existing directories with index.html
    const routes = [
        { key: 'agent', dir: 'support-agent' },
        { key: 'lead', dir: 'support-lead' },
        { key: 'manager', dir: 'support-manager' },
        { key: 'admin', dir: 'support-admin' },
        { key: 'auditor', dir: 'support-auditor' }
    ];

    for (const r of routes) {
        const indexPath = path.join(projectRoot, 'frontend', 'app', r.dir, 'index.html');
        assert.ok(fs.existsSync(indexPath), `Destination route /app/${r.dir}/index.html must exist on disk`);
    }
});

test('SRUI-18 Suite 2: Direct-Route Guarding & Unauthorized Access Defenses', () => {
    // Verify that every support workspace script executes initSupportNav on DOMContentLoaded
    const supportWorkspaces = [
        { dir: 'support-agent', key: 'agent' },
        { dir: 'support-lead', key: 'lead' },
        { dir: 'support-manager', key: 'manager' },
        { dir: 'support-admin', key: 'admin' },
        { dir: 'support-auditor', key: 'auditor' }
    ];

    for (const ws of supportWorkspaces) {
        const scriptPath = path.join(projectRoot, 'frontend', 'app', ws.dir, 'script.js');
        const scriptContent = fs.readFileSync(scriptPath, 'utf8');

        assert.ok(scriptContent.includes('initSupportNav'), `${ws.dir}/script.js must import and call initSupportNav`);
        assert.ok(scriptContent.includes('if (!isAuthorized) return;'), `${ws.dir}/script.js must halt execution when unauthorized`);
    }

    // Verify support-nav.js implements 403 access restriction view
    const navPath = path.join(projectRoot, 'frontend', 'app', 'common', 'support-nav.js');
    const navContent = fs.readFileSync(navPath, 'utf8');
    assert.ok(navContent.includes('403 &mdash; Access Restricted'), 'support-nav.js must render 403 Access Restricted message');
    assert.ok(navContent.includes('Return to Authorized Workspace'), 'support-nav.js must provide return button');
});

test('SRUI-18 Suite 3: Cross-Feature Dashboard Integration & Real API Contracts', () => {
    // 1. Support Agent Workspace: consumes real agent inbox and ticket endpoints
    const agentApiPath = path.join(projectRoot, 'frontend', 'app', 'support-agent', 'api.js');
    const agentApi = fs.readFileSync(agentApiPath, 'utf8');
    assert.ok(agentApi.includes('fetchAgentInbox'), 'Agent API must export fetchAgentInbox');
    assert.ok(agentApi.includes('updateTicketClassification'), 'Agent API must export updateTicketClassification');
    assert.ok(agentApi.includes('manualRerouteTicket'), 'Agent API must export manualRerouteTicket');

    // 2. Support Lead Console: consumes queues, transfer, and routing history
    const leadApiPath = path.join(projectRoot, 'frontend', 'app', 'support-lead', 'api.js');
    const leadApi = fs.readFileSync(leadApiPath, 'utf8');
    assert.ok(leadApi.includes('fetchQueues'), 'Lead API must export fetchQueues');
    assert.ok(leadApi.includes('transferTicketAgent'), 'Lead API must export transferTicketAgent');
    assert.ok(leadApi.includes('fetchAgentInbox'), 'Lead API must export fetchAgentInbox');

    // 3. Support Manager Console: consumes team workload roster and agent capacity
    const managerApiPath = path.join(projectRoot, 'frontend', 'app', 'support-manager', 'api.js');
    const managerApi = fs.readFileSync(managerApiPath, 'utf8');
    assert.ok(managerApi.includes('fetchTeamWorkload'), 'Manager API must export fetchTeamWorkload');
    assert.ok(managerApi.includes('updateAgentAvailability'), 'Manager API must export updateAgentAvailability');

    // 4. Support Admin Portal: consumes support teams summary, directory, and retention policies
    const adminApiPath = path.join(projectRoot, 'frontend', 'app', 'support-admin', 'api.js');
    const adminApi = fs.readFileSync(adminApiPath, 'utf8');
    assert.ok(adminApi.includes('fetchSupportTeamsSummary'), 'Admin API must export fetchSupportTeamsSummary');
    assert.ok(adminApi.includes('fetchSupportTeams'), 'Admin API must export fetchSupportTeams');

    // 5. Support Auditor Portal: consumes audit runs and cryptographic evidence integrity verification
    const auditorApiPath = path.join(projectRoot, 'frontend', 'app', 'support-auditor', 'api.js');
    const auditorApi = fs.readFileSync(auditorApiPath, 'utf8');
    assert.ok(auditorApi.includes('fetchAuditRuns'), 'Auditor API must export fetchAuditRuns');
    assert.ok(auditorApi.includes('verifyAttachmentIntegrity'), 'Auditor API must export verifyAttachmentIntegrity');

    // 6. Verify global navbar correctly routes support roles
    const navbarPath = path.join(projectRoot, 'frontend', 'js', 'components', 'navbar.js');
    const navbarCode = fs.readFileSync(navbarPath, 'utf8');
    assert.ok(navbarCode.includes("case 'SUPPORT_AGENT':      return '/app/support-agent/';"), 'navbar.js must route SUPPORT_AGENT');
    assert.ok(navbarCode.includes("case 'SUPPORT_LEAD':       return '/app/support-lead/';"), 'navbar.js must route SUPPORT_LEAD');
    assert.ok(navbarCode.includes("case 'SUPPORT_MANAGER':    return '/app/support-manager/';"), 'navbar.js must route SUPPORT_MANAGER');
    assert.ok(navbarCode.includes("case 'SUPPORT_ADMIN':      return '/app/support-admin/';"), 'navbar.js must route SUPPORT_ADMIN');
    assert.ok(navbarCode.includes("case 'SUPPORT_AUDITOR':    return '/app/support-auditor/';"), 'navbar.js must route SUPPORT_AUDITOR');
});

test('SRUI-18 Suite 4: Context Changes, Scope Isolation & Tenant Boundaries', () => {
    // 1. Verify Company Owner four-file rule preservation
    const companyOwnerTicketsDir = path.join(projectRoot, 'frontend', 'app', 'company-owner', 'tickets');
    assert.ok(fs.existsSync(companyOwnerTicketsDir), 'Company owner tickets directory must exist');
    const files = fs.readdirSync(companyOwnerTicketsDir);
    const expected = ['tickets.api.js', 'tickets.css', 'tickets.html', 'tickets.js'].sort();
    assert.deepStrictEqual(files.sort(), expected, 'Company Owner tickets folder must strictly contain exactly 4 files');

    // 2. Verify storage utility provides active company retrieval and clearing
    const storagePath = path.join(projectRoot, 'frontend', 'js', 'core', 'storage.js');
    const storageCode = fs.readFileSync(storagePath, 'utf8');
    assert.ok(storageCode.includes('getActiveCompanyId()'), 'storage.js must provide getActiveCompanyId()');
    assert.ok(storageCode.includes('clearActiveCompany()'), 'storage.js must provide clearActiveCompany()');

    // 3. Verify User Support Help Center exists in frontend/app/user/help/
    const userHelpPath = path.join(projectRoot, 'frontend', 'app', 'user', 'help', 'help.html');
    assert.ok(fs.existsSync(userHelpPath), 'frontend/app/user/help/help.html must exist');
});

test('SRUI-18 Suite 5: Vanilla Stack Preservation & Zero Unauthorized Frameworks', () => {
    const roleDirs = ['support-agent', 'support-lead', 'support-manager', 'support-admin', 'support-auditor'];

    for (const dir of roleDirs) {
        const indexPath = path.join(projectRoot, 'frontend', 'app', dir, 'index.html');
        const content = fs.readFileSync(indexPath, 'utf8');

        assert.strictEqual(/react(\.production)?\.min\.js/i.test(content), false, `${dir} must not import React`);
        assert.strictEqual(/vue(\.runtime)?\.global/i.test(content), false, `${dir} must not import Vue`);
        assert.strictEqual(/cdn\.tailwindcss\.com/i.test(content), false, `${dir} must not import Tailwind`);
    }
});

