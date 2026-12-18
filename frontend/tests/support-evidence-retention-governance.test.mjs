import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const catalogPath = path.resolve('src/main/resources/architecture/support-evidence-retention-catalog.json');
const migrationPath = path.resolve('src/main/resources/db/manual/V253_1__evidence_history_attachment_integrity_and_retention.sql');
const schemaPath = path.resolve('src/main/resources/db/migration/V1_57__consolidate_manual_modules_baseline.sql');
const agentApiPath = path.resolve('frontend/app/admin/support-tickets/api.js');
const agentHtmlPath = path.resolve('frontend/app/admin/support-tickets/index.html');
const agentScriptPath = path.resolve('frontend/app/admin/support-tickets/script.js');

test('Module 40 Architecture Catalog & Migration Governance', async (t) => {
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

    await t.test('catalog specifies Module 40 and core invariants', () => {
        assert.ok(catalog.module === 'MODULE_40' || catalog.module.includes('40'));
        assert.equal(catalog.invariants.failClosedIntegrity, true);
        assert.equal(catalog.invariants.appendOnlyEvidence, true);
        assert.equal(catalog.invariants.holdOverridesExpiry, true);
        assert.equal(catalog.invariants.deterministicPrecedence, true);
        assert.equal(catalog.invariants.safeExpiryEvaluation, true);
        assert.equal(catalog.invariants.tenantScopeIsolation, true);
    });

    await t.test('catalog defines allowlisted evidence event types', () => {
        const types = catalog.eventTypes || [];
        assert.ok(Array.isArray(types));
        assert.ok(types.includes('ATTACHMENT_UPLOADED'));
        assert.ok(types.includes('INTEGRITY_VERIFIED'));
        assert.ok(types.includes('INTEGRITY_MISMATCH'));
        assert.ok(types.includes('RETENTION_HOLD_APPLIED'));
        assert.ok(types.includes('ATTACHMENT_DOWNLOADED'));
    });

    await t.test('catalog defines seed retention policies', () => {
        assert.ok(Array.isArray(catalog.seedPolicies));
        assert.ok(catalog.seedPolicies.length >= 4);
        assert.ok(catalog.seedPolicies.some(p => p.scope === 'GLOBAL'));
        assert.ok(catalog.seedPolicies.some(p => p.scope === 'CATEGORY'));
        assert.ok(catalog.seedPolicies.some(p => p.scope === 'COMPANY'));
    });

    await t.test('migration V253_1 creates support_retention_policies and support_attachment_evidence tables', () => {
        assert.ok(fs.existsSync(migrationPath), 'Migration V253_1 must exist');
        const ddl = fs.readFileSync(migrationPath, 'utf8');
        assert.match(ddl, /content_version/);
        assert.match(ddl, /integrity_status/);
        assert.match(ddl, /retention_hold/);
        assert.match(ddl, /CREATE TABLE IF NOT EXISTS support_retention_policies/);
        assert.match(ddl, /CREATE TABLE IF NOT EXISTS support_attachment_evidence/);
        assert.match(ddl, /idx_sa_retention_deadline/);
        assert.match(ddl, /idx_sae_attachment_id/);
    });

    await t.test('schema.sql includes support_retention_policies and evidence DDL parity', () => {
        assert.ok(fs.existsSync(schemaPath), 'schema.sql must exist');
        const schema = fs.readFileSync(schemaPath, 'utf8');
        assert.match(schema, /support_retention_policies/);
        assert.match(schema, /support_attachment_evidence/);
        assert.match(schema, /idx_sa_retention_deadline/);
    });
});

test('Module 40 Frontend API Client Exports', async (t) => {
    assert.ok(fs.existsSync(agentApiPath), 'api.js must exist');
    const apiCode = fs.readFileSync(agentApiPath, 'utf8');

    await t.test('exports all Module 40 evidence and retention API functions', () => {
        assert.match(apiCode, /export async function fetchAttachmentEvidence/);
        assert.match(apiCode, /export async function fetchTicketAttachmentsEvidence/);
        assert.match(apiCode, /export async function fetchAttachmentIntegrity/);
        assert.match(apiCode, /export async function verifyAttachmentIntegrityOnDemand/);
        assert.match(apiCode, /export async function fetchAttachmentRetentionDetails/);
        assert.match(apiCode, /export async function applyAttachmentRetentionHold/);
        assert.match(apiCode, /export async function removeAttachmentRetentionHold/);
        assert.match(apiCode, /export async function fetchRetentionPolicies/);
        assert.match(apiCode, /export async function createRetentionPolicy/);
        assert.match(apiCode, /export async function updateRetentionPolicy/);
        assert.match(apiCode, /export async function evaluateRetentionExpiry/);
    });

    await t.test('uses standard REST routes for evidence and retention', () => {
        assert.ok(apiCode.includes('/attachments/'));
        assert.ok(apiCode.includes('/retention-policies'));
        assert.ok(apiCode.includes('/retention/evaluate'));
    });
});

test('Module 40 Agent Workspace HTML UI Elements', async (t) => {
    assert.ok(fs.existsSync(agentHtmlPath), 'index.html must exist');
    const html = fs.readFileSync(agentHtmlPath, 'utf8');

    await t.test('includes retention policies trigger button in ticket drawer attachments panel', () => {
        assert.match(html, /id="btn-open-retention-policies-modal"/);
    });

    await t.test('includes modal-attachment-evidence with integrity & hold elements', () => {
        assert.match(html, /id="modal-attachment-evidence"/);
        assert.match(html, /id="evidence-integrity-badge"/);
        assert.match(html, /id="evidence-expected-checksum"/);
        assert.match(html, /id="btn-verify-integrity-on-demand"/);
        assert.match(html, /id="evidence-hold-badge"/);
        assert.match(html, /id="evidence-retention-policy-name"/);
        assert.match(html, /id="evidence-retention-deadline"/);
        assert.match(html, /id="btn-toggle-apply-hold"/);
        assert.match(html, /id="btn-remove-hold"/);
        assert.match(html, /id="container-evidence-events-timeline"/);
    });

    await t.test('includes modal-retention-policies with policy management & evaluation triggers', () => {
        assert.match(html, /id="modal-retention-policies"/);
        assert.match(html, /id="btn-run-retention-evaluation"/);
        assert.match(html, /id="container-retention-policies-list"/);
        assert.match(html, /id="form-create-retention-policy"/);
    });
});

test('Module 40 Client Logic and Invariant Enforcement', async (t) => {
    assert.ok(fs.existsSync(agentScriptPath), 'script.js must exist');
    const script = fs.readFileSync(agentScriptPath, 'utf8');

    await t.test('imports Module 40 API client methods', () => {
        assert.match(script, /fetchAttachmentEvidence/);
        assert.match(script, /verifyAttachmentIntegrityOnDemand/);
        assert.match(script, /applyAttachmentRetentionHold/);
        assert.match(script, /removeAttachmentRetentionHold/);
        assert.match(script, /evaluateRetentionExpiry/);
    });

    await t.test('registers setupEvidenceRetentionEvents in initialization lifecycle', () => {
        assert.match(script, /setupEvidenceRetentionEvents\(\)/);
    });

    await t.test('wires up evidence modal opening and on-demand verification', () => {
        assert.match(script, /openAttachmentEvidenceModal/);
        assert.match(script, /loadEvidenceTimeline/);
    });
});
