import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('Module 25: Ticket History, Resolution Records & Auditable Activity Timeline Governance', () => {

  it('Suite 1: UI DOM Structure and Component Verification', () => {
    const htmlPath = path.resolve('frontend/app/admin/support-tickets/index.html');
    assert.strictEqual(fs.existsSync(htmlPath), true, 'index.html must exist');

    const html = fs.readFileSync(htmlPath, 'utf8');
    assert.strictEqual(html.includes('ticket-container'), true, 'Must include ticket-container');
    assert.strictEqual(html.includes('kpi-history-resolutions'), true, 'Must include history & resolutions KPI card');

    // Tab navigation
    assert.strictEqual(html.includes('data-tab="activity-timeline"'), true, 'Must include activity timeline tab button');
    assert.strictEqual(html.includes('id="tab-activity-timeline"'), true, 'Must include tab-activity-timeline content pane');

    // Timeline Controls & Resolution Card
    assert.strictEqual(html.includes('id="timeline-ticket-ref-input"'), true, 'Must include timeline ticket reference input');
    assert.strictEqual(html.includes('id="select-timeline-activity-type"'), true, 'Must include activity type filter select');
    assert.strictEqual(html.includes('id="btn-load-timeline"'), true, 'Must include load timeline button');
    assert.strictEqual(html.includes('id="card-ticket-resolution-info"'), true, 'Must include ticket resolution summary card');
    assert.strictEqual(html.includes('id="badge-resolution-version"'), true, 'Must include resolution version badge');
    assert.strictEqual(html.includes('id="btn-open-resolution-modal"'), true, 'Must include open resolution modal button');
    assert.strictEqual(html.includes('id="timeline-events-container"'), true, 'Must include timeline events container');
    assert.strictEqual(html.includes('id="list-history-invariants"'), true, 'Must include history security invariants list');

    // Resolution Modal
    assert.strictEqual(html.includes('id="modal-ticket-resolution"'), true, 'Must include modal-ticket-resolution backdrop');
    assert.strictEqual(html.includes('id="form-ticket-resolution"'), true, 'Must include form-ticket-resolution');
    assert.strictEqual(html.includes('id="select-resolution-category"'), true, 'Must include resolution category select');
    assert.strictEqual(html.includes('id="select-resolution-method"'), true, 'Must include resolution method select');
    assert.strictEqual(html.includes('id="input-resolution-summary"'), true, 'Must include resolution summary input');
    assert.strictEqual(html.includes('id="input-supporting-evidence-url"'), true, 'Must include supporting evidence URL input');
  });

  it('Suite 2: API Client and Catalog Fallback Governance', () => {
    const apiPath = path.resolve('frontend/app/admin/support-tickets/api.js');
    assert.strictEqual(fs.existsSync(apiPath), true, 'api.js must exist');

    const apiCode = fs.readFileSync(apiPath, 'utf8');
    assert.strictEqual(apiCode.includes('fetchHistorySummary'), true, 'Must export fetchHistorySummary');
    assert.strictEqual(apiCode.includes('fetchTicketHistory'), true, 'Must export fetchTicketHistory');
    assert.strictEqual(apiCode.includes('fetchTicketResolution'), true, 'Must export fetchTicketResolution');
    assert.strictEqual(apiCode.includes('fetchTicketResolutionHistory'), true, 'Must export fetchTicketResolutionHistory');
    assert.strictEqual(apiCode.includes('submitTicketResolution'), true, 'Must export submitTicketResolution');
    assert.strictEqual(apiCode.includes('loadHistoryResolutionCatalog'), true, 'Must export loadHistoryResolutionCatalog');
  });

  it('Suite 3: Machine-Readable Specification and Catalog Verification', () => {
    const catalogPath = path.resolve('src/main/resources/architecture/ticket-history-resolution-catalog.json');
    assert.strictEqual(fs.existsSync(catalogPath), true, 'ticket-history-resolution-catalog.json must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.strictEqual(catalog.catalogVersion, '1.0.0');
    assert.strictEqual(catalog.module, '25');
    assert.strictEqual(catalog.summary.totalActivityTypes, 12, 'Must define exactly 12 canonical activity types');
    assert.strictEqual(catalog.summary.totalResolutionCategories, 6, 'Must define 6 resolution categories');
    assert.strictEqual(catalog.summary.totalResolutionMethods, 4, 'Must define 4 resolution methods');

    // Verify key activity types exist
    const activityCodes = catalog.activityTypes.map(a => a.code);
    assert.strictEqual(activityCodes.includes('TICKET_CREATED'), true);
    assert.strictEqual(activityCodes.includes('STATUS_TRANSITION') || activityCodes.includes('STATUS_CHANGED'), true);
    assert.strictEqual(activityCodes.includes('PRIORITY_CHANGED'), true);
    assert.strictEqual(activityCodes.includes('SEVERITY_CHANGED'), true);
    assert.strictEqual(activityCodes.includes('URGENCY_CHANGED'), true);
    assert.strictEqual(activityCodes.includes('CUSTOMER_IMPACT_CHANGED') || activityCodes.includes('IMPACT_CHANGED'), true);
    assert.strictEqual(activityCodes.includes('TICKET_RESOLVED') || activityCodes.includes('RESOLUTION_RECORDED'), true);

    // Verify resolution categories exist
    assert.strictEqual(catalog.resolutionCategories.length, 6);
    const catCodes = catalog.resolutionCategories.map(c => typeof c === 'string' ? c : c.code);
    assert.strictEqual(catCodes.includes('WORKAROUND_PROVIDED'), true);
    assert.strictEqual(catCodes.includes('CONFIGURATION_CORRECTED'), true);

    // Verify resolution methods exist
    assert.strictEqual(catalog.resolutionMethods.length, 4);

    // Verify security invariants
    assert.strictEqual(catalog.securityInvariants.length >= 5, true);
    assert.strictEqual(catalog.securityInvariants.some(i => i.includes('Append-Only Immutability')), true);
    assert.strictEqual(catalog.securityInvariants.some(i => i.includes('Server-Enforced')), true);
    assert.strictEqual(catalog.securityInvariants.some(i => i.includes('Anti-IDOR')), true);
  });

  it('Suite 4: SQL Migration DDL and Schema.sql Synchronization', () => {
    const migrationPath = path.resolve('src/main/resources/db/manual/V241_1__ticket_history_resolution_records_and_auditable_activity_timeline.sql');
    assert.strictEqual(fs.existsSync(migrationPath), true, 'Migration V241_1 must exist');

    const migrationSql = fs.readFileSync(migrationPath, 'utf8');
    assert.strictEqual(migrationSql.includes('support_ticket_history'), true, 'Must create support_ticket_history table');
    assert.strictEqual(migrationSql.includes('support_ticket_resolutions'), true, 'Must create support_ticket_resolutions table');
    assert.strictEqual(migrationSql.includes('activity_type VARCHAR(64) NOT NULL'), true);
    assert.strictEqual(migrationSql.includes('visibility VARCHAR(32) NOT NULL'), true);
    assert.strictEqual(migrationSql.includes('correlation_id VARCHAR(64)'), true);
    assert.strictEqual(migrationSql.includes('resolution_version INT NOT NULL DEFAULT 1'), true);

    const schemaPath = path.resolve('src/main/resources/db/schema.sql');
    const schemaSql = fs.readFileSync(schemaPath, 'utf8');
    assert.strictEqual(schemaSql.includes('support_ticket_history'), true);
    assert.strictEqual(schemaSql.includes('support_ticket_resolutions'), true);
    assert.strictEqual(schemaSql.toUpperCase().includes('MODULE 25: TICKET HISTORY, RESOLUTION RECORDS & AUDITABLE ACTIVITY TIMELINE'), true);
  });

  it('Suite 5: Frontend Script Security and Timeline Rendering', () => {
    const scriptPath = path.resolve('frontend/app/admin/support-tickets/script.js');
    assert.strictEqual(fs.existsSync(scriptPath), true, 'script.js must exist');

    const scriptCode = fs.readFileSync(scriptPath, 'utf8');
    assert.strictEqual(scriptCode.includes('loadTimelineForCurrentRef'), true, 'Must implement loadTimelineForCurrentRef');
    assert.strictEqual(scriptCode.includes('renderTimelineEvents'), true, 'Must implement renderTimelineEvents');
    assert.strictEqual(scriptCode.includes('renderResolutionCard'), true, 'Must implement renderResolutionCard');
    assert.strictEqual(scriptCode.includes('setupResolutionModal'), true, 'Must implement setupResolutionModal');
    assert.strictEqual(scriptCode.includes('openResolutionModal'), true, 'Must implement openResolutionModal');
    assert.strictEqual(scriptCode.includes('btn-view-timeline'), true, 'Must wire timeline view buttons');
    assert.strictEqual(scriptCode.includes('btn-open-resolve'), true, 'Must wire resolution modal buttons');
  });

});
