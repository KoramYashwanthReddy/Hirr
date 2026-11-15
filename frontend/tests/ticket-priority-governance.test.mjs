import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('Module 23: Ticket Priority, Severity, Urgency & Customer Impact Classification', () => {

  it('Suite 1: UI DOM Structure and Component Verification', () => {
    const htmlPath = path.resolve('frontend/app/admin/support-tickets/index.html');
    assert.strictEqual(fs.existsSync(htmlPath), true, 'index.html must exist');

    const html = fs.readFileSync(htmlPath, 'utf8');
    assert.strictEqual(html.includes('ticket-container'), true, 'Must include ticket-container');
    assert.strictEqual(html.includes('kpi-priorities-severities'), true, 'Must include priorities/severities KPI');
    assert.strictEqual(html.includes('kpi-urgencies-impacts'), true, 'Must include urgencies/impacts KPI');

    // Customer creation form elements
    assert.strictEqual(html.includes('id="input-customer-urgency"'), true, 'Must include customer requested urgency selector');
    assert.strictEqual(html.includes('id="input-customer-impact"'), true, 'Must include customer self-reported impact selector');

    // Agent triage and classification drawer
    assert.strictEqual(html.includes('id="drawer-agent-classification"'), true, 'Must include agent classification drawer');
    assert.strictEqual(html.includes('id="input-agent-priority"'), true, 'Must include agent priority selector');
    assert.strictEqual(html.includes('id="input-agent-severity"'), true, 'Must include agent severity selector');
    assert.strictEqual(html.includes('id="input-agent-urgency"'), true, 'Must include agent urgency selector');
    assert.strictEqual(html.includes('id="input-agent-impact"'), true, 'Must include agent impact selector');
    assert.strictEqual(html.includes('id="badge-recommended-priority"'), true, 'Must include recommendation badge');
    assert.strictEqual(html.includes('id="btn-save-classification"'), true, 'Must include save classification button');

    // Priority & Impact Policy Center Tab & Tables
    assert.strictEqual(html.includes('data-tab="priority-policy"'), true, 'Must include priority policy tab');
    assert.strictEqual(html.includes('id="table-priorities-admin"'), true, 'Must include priorities admin table');
    assert.strictEqual(html.includes('id="table-severities-admin"'), true, 'Must include severities admin table');
    assert.strictEqual(html.includes('id="table-urgencies-admin"'), true, 'Must include urgencies admin table');
    assert.strictEqual(html.includes('id="table-impacts-admin"'), true, 'Must include impacts admin table');
    assert.strictEqual(html.includes('id="table-matrix-rules-admin"'), true, 'Must include matrix rules admin table');
  });

  it('Suite 2: API Client and Catalog Fallback Governance', () => {
    const apiPath = path.resolve('frontend/app/admin/support-tickets/api.js');
    assert.strictEqual(fs.existsSync(apiPath), true, 'api.js must exist');

    const apiCode = fs.readFileSync(apiPath, 'utf8');
    assert.strictEqual(apiCode.includes('fetchPrioritySummary'), true, 'Must define fetchPrioritySummary');
    assert.strictEqual(apiCode.includes('fetchClassificationOptions'), true, 'Must define fetchClassificationOptions');
    assert.strictEqual(apiCode.includes('fetchPriorities'), true, 'Must define fetchPriorities');
    assert.strictEqual(apiCode.includes('fetchSeverities'), true, 'Must define fetchSeverities');
    assert.strictEqual(apiCode.includes('fetchUrgencies'), true, 'Must define fetchUrgencies');
    assert.strictEqual(apiCode.includes('fetchImpacts'), true, 'Must define fetchImpacts');
    assert.strictEqual(apiCode.includes('recommendPriority'), true, 'Must define recommendPriority');
    assert.strictEqual(apiCode.includes('updateTicketClassification'), true, 'Must define updateTicketClassification');
    assert.strictEqual(apiCode.includes('toggleDimensionStatus'), true, 'Must define toggleDimensionStatus');
  });

  it('Suite 3: Machine-Readable Specification and Catalog Verification', () => {
    const catalogPath = path.resolve('src/main/resources/architecture/ticket-priority-severity-impact-catalog.json');
    assert.strictEqual(fs.existsSync(catalogPath), true, 'ticket-priority-severity-impact-catalog.json must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.strictEqual(catalog.catalogVersion, '1.0.0');
    assert.strictEqual(catalog.module, '23');
    assert.strictEqual(Array.isArray(catalog.priorities), true);
    assert.strictEqual(catalog.priorities.length, 5);
    assert.strictEqual(Array.isArray(catalog.severities), true);
    assert.strictEqual(catalog.severities.length, 4);
    assert.strictEqual(Array.isArray(catalog.urgencies), true);
    assert.strictEqual(catalog.urgencies.length, 4);
    assert.strictEqual(Array.isArray(catalog.impacts), true);
    assert.strictEqual(catalog.impacts.length, 5);
    assert.strictEqual(Array.isArray(catalog.matrixRules), true);
    assert.strictEqual(catalog.matrixRules.length, 16);
    assert.strictEqual(Array.isArray(catalog.securityInvariants), true);
    assert.strictEqual(catalog.securityInvariants.length >= 5, true);
  });

  it('Suite 4: Database Migration and DDL Verification', () => {
    const migrationPath = path.resolve('src/main/resources/db/manual/V239_1__ticket_priority_severity_urgency_and_impact_classification.sql');
    assert.strictEqual(fs.existsSync(migrationPath), true, 'V239.1 migration must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.strictEqual(sql.includes('support_ticket_priorities'), true);
    assert.strictEqual(sql.includes('support_ticket_severities'), true);
    assert.strictEqual(sql.includes('support_ticket_urgencies'), true);
    assert.strictEqual(sql.includes('support_ticket_impacts'), true);
    assert.strictEqual(sql.includes('support_priority_matrix_rules'), true);
    assert.strictEqual(sql.includes('ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS severity'), true);
    assert.strictEqual(sql.includes('ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS urgency'), true);
    assert.strictEqual(sql.includes('ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS customer_impact'), true);
    assert.strictEqual(sql.includes('ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS recommended_priority'), true);

    const schemaPath = path.resolve('src/main/resources/db/schema.sql');
    const schemaSql = fs.readFileSync(schemaPath, 'utf8');
    assert.strictEqual(schemaSql.includes('support_ticket_priorities'), true);
    assert.strictEqual(schemaSql.includes('support_ticket_severities'), true);
    assert.strictEqual(schemaSql.includes('support_ticket_urgencies'), true);
    assert.strictEqual(schemaSql.includes('support_ticket_impacts'), true);
    assert.strictEqual(schemaSql.includes('support_priority_matrix_rules'), true);
  });

  it('Suite 5: Admin Navigation and Security Registration', () => {
    const secConfigPath = path.resolve('src/main/java/com/hyrrapp/config/SecurityConfig.java');
    const secConfig = fs.readFileSync(secConfigPath, 'utf8');
    assert.strictEqual(secConfig.includes('/api/v1/support/priority-classification/admin/**'), true);
    assert.strictEqual(secConfig.includes('/api/v1/support/priority-classification/**'), true);

    const scriptPath = path.resolve('frontend/app/admin/support-tickets/script.js');
    const script = fs.readFileSync(scriptPath, 'utf8');
    assert.strictEqual(script.includes('recommendPriority'), true);
    assert.strictEqual(script.includes('updateTicketClassification'), true);
    assert.strictEqual(script.includes('setupPriorityClassification'), true);
  });
});

