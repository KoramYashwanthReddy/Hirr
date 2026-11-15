import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('Module 24: Ticket Lifecycle State Machine & Validated Status Transitions', () => {

  it('Suite 1: UI DOM Structure and Component Verification', () => {
    const htmlPath = path.resolve('frontend/app/admin/support-tickets/index.html');
    assert.strictEqual(fs.existsSync(htmlPath), true, 'index.html must exist');

    const html = fs.readFileSync(htmlPath, 'utf8');
    assert.strictEqual(html.includes('ticket-container'), true, 'Must include ticket-container');
    assert.strictEqual(html.includes('kpi-lifecycle-statuses'), true, 'Must include lifecycle statuses/rules KPI card');

    // Tab navigation
    assert.strictEqual(html.includes('data-tab="lifecycle-machine"'), true, 'Must include lifecycle state machine tab button');
    assert.strictEqual(html.includes('id="tab-lifecycle-machine"'), true, 'Must include tab-lifecycle-machine content pane');

    // Tables
    assert.strictEqual(html.includes('id="table-lifecycle-statuses"'), true, 'Must include lifecycle statuses table');
    assert.strictEqual(html.includes('id="table-lifecycle-transitions"'), true, 'Must include lifecycle allowed transitions table');
    assert.strictEqual(html.includes('id="list-lifecycle-invariants"'), true, 'Must include lifecycle security invariants list');

    // Transition Modal
    assert.strictEqual(html.includes('id="modal-ticket-transition"'), true, 'Must include modal-ticket-transition modal backdrop');
    assert.strictEqual(html.includes('id="form-ticket-transition"'), true, 'Must include form-ticket-transition');
    assert.strictEqual(html.includes('id="transition-modal-conflict-alert"'), true, 'Must include concurrency conflict alert container');
    assert.strictEqual(html.includes('id="group-transition-reason"'), true, 'Must include reason form group');
    assert.strictEqual(html.includes('id="group-transition-resolution"'), true, 'Must include resolution summary form group');
  });

  it('Suite 2: API Client and Catalog Fallback Governance', () => {
    const apiPath = path.resolve('frontend/app/admin/support-tickets/api.js');
    assert.strictEqual(fs.existsSync(apiPath), true, 'api.js must exist');

    const apiCode = fs.readFileSync(apiPath, 'utf8');
    assert.strictEqual(apiCode.includes('fetchLifecycleSummary'), true, 'Must export fetchLifecycleSummary');
    assert.strictEqual(apiCode.includes('fetchStatusDefinitions'), true, 'Must export fetchStatusDefinitions');
    assert.strictEqual(apiCode.includes('fetchAllowedTransitions'), true, 'Must export fetchAllowedTransitions');
    assert.strictEqual(apiCode.includes('fetchAvailableTransitions'), true, 'Must export fetchAvailableTransitions');
    assert.strictEqual(apiCode.includes('transitionTicketStatus'), true, 'Must export transitionTicketStatus');
    assert.strictEqual(apiCode.includes('createStatusDefinitionAdmin'), true, 'Must export createStatusDefinitionAdmin');
    assert.strictEqual(apiCode.includes('createAllowedTransitionAdmin'), true, 'Must export createAllowedTransitionAdmin');
    assert.strictEqual(apiCode.includes('loadLifecycleCatalog'), true, 'Must export loadLifecycleCatalog');
  });

  it('Suite 3: Machine-Readable Specification and Catalog Verification', () => {
    const catalogPath = path.resolve('src/main/resources/architecture/ticket-lifecycle-catalog.json');
    assert.strictEqual(fs.existsSync(catalogPath), true, 'ticket-lifecycle-catalog.json must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.strictEqual(catalog.catalogVersion, '1.0.0');
    assert.strictEqual(catalog.module, '24');
    assert.strictEqual(catalog.summary.totalStatuses, 6, 'Must define exactly 6 canonical statuses');
    assert.strictEqual(catalog.summary.totalTransitions, 14, 'Must define 14 deterministic allowed transitions');
    assert.strictEqual(catalog.summary.terminalStatuses, 1, 'Must have exactly 1 terminal status (CLOSED)');

    // Verify 6 statuses
    const statusCodes = catalog.statuses.map(s => s.code);
    assert.deepStrictEqual(statusCodes, ['OPEN', 'IN_PROGRESS', 'WAITING_FOR_CUSTOMER', 'WAITING_FOR_SUPPORT', 'RESOLVED', 'CLOSED']);

    // Verify CLOSED is terminal
    const closed = catalog.statuses.find(s => s.code === 'CLOSED');
    assert.strictEqual(closed.isTerminal, true);

    // Verify key transitions exist
    const transitionKeys = catalog.transitions.map(t => t.transitionKey);
    assert.strictEqual(transitionKeys.includes('OPEN_TO_IN_PROGRESS'), true);
    assert.strictEqual(transitionKeys.includes('OPEN_TO_WAITING_FOR_CUSTOMER'), true);
    assert.strictEqual(transitionKeys.includes('OPEN_TO_RESOLVED'), true);
    assert.strictEqual(transitionKeys.includes('IN_PROGRESS_TO_RESOLVED'), true);
    assert.strictEqual(transitionKeys.includes('WAITING_FOR_CUSTOMER_TO_IN_PROGRESS'), true);
    assert.strictEqual(transitionKeys.includes('RESOLVED_TO_CLOSED'), true);
    assert.strictEqual(transitionKeys.includes('RESOLVED_TO_IN_PROGRESS'), true);

    // Verify security invariants
    assert.strictEqual(catalog.securityInvariants.length >= 5, true);
    assert.strictEqual(catalog.securityInvariants.some(i => i.includes('Server-Enforced State Machine')), true);
    assert.strictEqual(catalog.securityInvariants.some(i => i.includes('Optimistic Locking')), true);
    assert.strictEqual(catalog.securityInvariants.some(i => i.includes('Terminal Closed State Protection')), true);
  });

  it('Suite 4: SQL Migration DDL and Schema.sql Synchronization', () => {
    const migrationPath = path.resolve('src/main/resources/db/manual/V240_1__ticket_lifecycle_state_machine_and_status_transitions.sql');
    assert.strictEqual(fs.existsSync(migrationPath), true, 'Migration V240_1 must exist');

    const migrationSql = fs.readFileSync(migrationPath, 'utf8');
    assert.strictEqual(migrationSql.includes('support_ticket_status_definitions'), true);
    assert.strictEqual(migrationSql.includes('support_ticket_allowed_transitions'), true);
    assert.strictEqual(migrationSql.includes('resolution_summary TEXT'), true);
    assert.strictEqual(migrationSql.includes('waiting_reason TEXT'), true);
    assert.strictEqual(migrationSql.includes('resolved_at TIMESTAMP'), true);
    assert.strictEqual(migrationSql.includes('closed_at TIMESTAMP'), true);

    const schemaPath = path.resolve('src/main/resources/db/schema.sql');
    const schemaSql = fs.readFileSync(schemaPath, 'utf8');
    assert.strictEqual(schemaSql.includes('support_ticket_status_definitions'), true);
    assert.strictEqual(schemaSql.includes('support_ticket_allowed_transitions'), true);
    assert.strictEqual(schemaSql.includes('MODULE 24: Ticket Lifecycle State Machine'), true);
    assert.strictEqual(schemaSql.includes('idx_st_status_def_code'), true);
    assert.strictEqual(schemaSql.includes('idx_st_trans_key'), true);
  });

  it('Suite 5: Security and Concurrency State Machine Invariants', () => {
    const scriptPath = path.resolve('frontend/app/admin/support-tickets/script.js');
    const scriptCode = fs.readFileSync(scriptPath, 'utf8');

    assert.strictEqual(scriptCode.includes('setupTransitionModal'), true, 'Must wire transition modal');
    assert.strictEqual(scriptCode.includes('openTransitionModal'), true, 'Must provide openTransitionModal');
    assert.strictEqual(scriptCode.includes('loadLifecycleAdmin'), true, 'Must provide loadLifecycleAdmin');
    assert.strictEqual(scriptCode.includes('CONCURRENCY_CONFLICT'), true, 'Must handle concurrency conflict detection');
    assert.strictEqual(scriptCode.includes('kpi-lifecycle-statuses'), true, 'Must update kpi-lifecycle-statuses');
  });
});

