import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('Module 21: Support Ticket Service & Unique Ticket Reference Management', () => {

  it('Suite 1: UI DOM Structure and Component Verification', () => {
    const htmlPath = path.resolve('frontend/app/admin/support-tickets/index.html');
    assert.strictEqual(fs.existsSync(htmlPath), true, 'index.html must exist');

    const html = fs.readFileSync(htmlPath, 'utf8');
    assert.strictEqual(html.includes('ticket-container'), true, 'Must include ticket-container');
    assert.strictEqual(html.includes('kpi-total-tickets'), true, 'Must include total tickets KPI');
    assert.strictEqual(html.includes('kpi-open-tickets'), true, 'Must include open tickets KPI');
    assert.strictEqual(html.includes('kpi-resolved-tickets'), true, 'Must include resolved tickets KPI');
    assert.strictEqual(html.includes('kpi-collision-retries'), true, 'Must include collision retries KPI');

    // Verify tabs
    assert.strictEqual(html.includes('data-tab="create"'), true, 'Must include submit ticket tab');
    assert.strictEqual(html.includes('data-tab="my-tickets"'), true, 'Must include my tickets tab');
    assert.strictEqual(html.includes('data-tab="agent-console"'), true, 'Must include agent console tab');
    assert.strictEqual(html.includes('data-tab="audit-ledger"'), true, 'Must include audit ledger tab');

    // Verify forms & tables
    assert.strictEqual(html.includes('id="form-create-ticket"'), true, 'Must include create ticket form');
    assert.strictEqual(html.includes('id="input-ticket-subject"'), true, 'Must include subject input');
    assert.strictEqual(html.includes('id="input-ticket-description"'), true, 'Must include description input');
    assert.strictEqual(html.includes('id="table-my-tickets"'), true, 'Must include requester tickets table');
    assert.strictEqual(html.includes('id="table-agent-tickets"'), true, 'Must include agent tickets table');
    assert.strictEqual(html.includes('id="table-audit-ledger"'), true, 'Must include audit ledger table');
  });

  it('Suite 2: API Client and Catalog Fallback Governance', () => {
    const apiPath = path.resolve('frontend/app/admin/support-tickets/api.js');
    assert.strictEqual(fs.existsSync(apiPath), true, 'api.js must exist');

    const apiCode = fs.readFileSync(apiPath, 'utf8');
    assert.strictEqual(apiCode.includes('fetchTicketSummary'), true, 'Must define fetchTicketSummary');
    assert.strictEqual(apiCode.includes('createTicket'), true, 'Must define createTicket');
    assert.strictEqual(apiCode.includes('fetchTicketByReference'), true, 'Must define fetchTicketByReference');
    assert.strictEqual(apiCode.includes('fetchRequesterTickets'), true, 'Must define fetchRequesterTickets');
    assert.strictEqual(apiCode.includes('fetchAgentTickets'), true, 'Must define fetchAgentTickets');
    assert.strictEqual(apiCode.includes('fetchTicketAudits'), true, 'Must define fetchTicketAudits');
    assert.strictEqual(apiCode.includes('support-ticket-catalog.json'), true, 'Must reference support-ticket-catalog.json');
  });

  it('Suite 3: Machine-Readable Specification and Catalog Verification', () => {
    const jsonPath = path.resolve('src/main/resources/architecture/support-ticket-catalog.json');
    assert.strictEqual(fs.existsSync(jsonPath), true, 'ticket catalog JSON must exist');

    const catalog = JSON.parse(fs.readFileSync(jsonPath, 'utf8'));
    assert.strictEqual(catalog.module, '21', 'Module must be 21');
    assert.strictEqual(catalog.phase.includes('Phase 5'), true, 'Phase must include Phase 5');
    assert.strictEqual(catalog.summary.totalTickets, 5, 'Must declare 5 baseline tickets');
    assert.strictEqual(catalog.summary.openTickets, 4, 'Must declare 4 open tickets');
    assert.strictEqual(catalog.summary.resolvedTickets, 1, 'Must declare 1 resolved ticket');
    assert.strictEqual(Array.isArray(catalog.tickets), true, 'tickets must be an array');
    assert.strictEqual(catalog.tickets.length, 5, 'Must contain 5 tickets');
    assert.strictEqual(Array.isArray(catalog.audits), true, 'audits must be an array');
    assert.strictEqual(catalog.audits.length, 3, 'Must contain 3 audit entries');

    // Verify reference generation policy
    assert.strictEqual(catalog.referenceGenerationPolicy.prefix, 'HIRR-', 'Prefix must be HIRR-');
    assert.strictEqual(catalog.referenceGenerationPolicy.randomPartLength, 8, 'Random part length must be 8');
    assert.strictEqual(catalog.referenceGenerationPolicy.immutability, 'STRICT_IMMUTABLE_ONCE_ASSIGNED', 'Reference must be immutable');

    // Verify security guarantees
    assert.strictEqual(Array.isArray(catalog.securityInvariants), true, 'securityInvariants must be an array');
    assert.strictEqual(catalog.securityInvariants.some(g => g.includes('Server-Derived Requester Identity')), true, 'Must guarantee server-derived identity');
    assert.strictEqual(catalog.securityInvariants.some(g => g.includes('Collision-Resistant Unique References')), true, 'Must guarantee collision resistance');
    assert.strictEqual(catalog.securityInvariants.some(g => g.includes('Anti-IDOR Access Control')), true, 'Must guarantee anti-IDOR');
    assert.strictEqual(catalog.securityInvariants.some(g => g.includes('Tenant Scope Isolation')), true, 'Must guarantee tenant scope isolation');
  });

  it('Suite 4: Database Migration and DDL Verification', () => {
    const migrationPath = path.resolve('src/main/resources/db/manual/V237_1__support_ticket_service_and_unique_ticket_references.sql');
    assert.strictEqual(fs.existsSync(migrationPath), true, 'V237_1 migration must exist');

    const migrationSql = fs.readFileSync(migrationPath, 'utf8');
    assert.strictEqual(migrationSql.includes('CREATE TABLE IF NOT EXISTS support_tickets'), true, 'Must create support_tickets table');
    assert.strictEqual(migrationSql.includes('public_reference VARCHAR(32) NOT NULL'), true, 'Must define public_reference column');
    assert.strictEqual(migrationSql.includes('CREATE UNIQUE INDEX IF NOT EXISTS idx_st_public_ref ON support_tickets (public_reference)'), true, 'Must enforce unique index on public_reference');
    assert.strictEqual(migrationSql.includes('requester_user_id BIGINT NOT NULL'), true, 'Must define requester_user_id column');
    assert.strictEqual(migrationSql.includes('status VARCHAR(32) NOT NULL DEFAULT \'OPEN\''), true, 'Must default status to OPEN');
    assert.strictEqual(migrationSql.includes('CREATE TABLE IF NOT EXISTS support_ticket_audits'), true, 'Must create support_ticket_audits table');

    // Verify schema.sql synchronization
    const schemaPath = path.resolve('src/main/resources/db/schema.sql');
    const schemaSql = fs.readFileSync(schemaPath, 'utf8');
    assert.strictEqual(schemaSql.includes('CREATE TABLE IF NOT EXISTS support_tickets'), true, 'schema.sql must contain support_tickets');
    assert.strictEqual(schemaSql.includes('CREATE UNIQUE INDEX IF NOT EXISTS idx_st_public_ref ON support_tickets (public_reference)'), true, 'schema.sql must enforce idx_st_public_ref');
    assert.strictEqual(schemaSql.includes('CREATE TABLE IF NOT EXISTS support_ticket_audits'), true, 'schema.sql must contain support_ticket_audits');
  });

  it('Suite 5: Admin Navigation and Routing Registration', () => {
    const adminHtmlPath = path.resolve('frontend/app/admin/index.html');
    const adminHtml = fs.readFileSync(adminHtmlPath, 'utf8');
    assert.strictEqual(adminHtml.includes('support-tickets/style.css'), true, 'Must link support-tickets/style.css');
    assert.strictEqual(adminHtml.includes('data-view="support-tickets"'), true, 'Must have nav item for support-tickets');
    assert.strictEqual(adminHtml.includes('id="view-support-tickets"'), true, 'Must define view container for support-tickets');
    assert.strictEqual(adminHtml.includes('ensureSupportTicketsViewLoaded'), true, 'Must hook ensureSupportTicketsViewLoaded in fnMap');

    const adminScriptPath = path.resolve('frontend/app/admin/script.js');
    const adminScript = fs.readFileSync(adminScriptPath, 'utf8');
    assert.strictEqual(adminScript.includes('ensureSupportTicketsViewLoaded'), true, 'Must export ensureSupportTicketsViewLoaded in script.js');
  });

});
