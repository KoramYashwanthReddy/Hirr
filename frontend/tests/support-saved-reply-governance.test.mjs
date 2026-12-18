import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const catalogPath = path.resolve('src/main/resources/architecture/support-saved-replies-catalog.json');
const migrationPath = path.resolve('src/main/resources/db/manual/V252_1__support_saved_replies_and_templates.sql');
const schemaPath = path.resolve('src/main/resources/db/migration/V1_57__consolidate_manual_modules_baseline.sql');
const agentApiPath = path.resolve('frontend/app/admin/support-tickets/api.js');
const agentHtmlPath = path.resolve('frontend/app/admin/support-tickets/index.html');
const agentScriptPath = path.resolve('frontend/app/admin/support-tickets/script.js');

test('Module 39 Architecture Catalog & Migration Governance', async (t) => {
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

    await t.test('catalog specifies Module 39 and core invariants', () => {
        assert.ok(catalog.module === 'MODULE_39' || catalog.module.includes('39'));
        assert.equal(catalog.invariants.draftOnly, true);
        assert.equal(catalog.invariants.neverAutoSend, true);
        assert.equal(catalog.invariants.strictScopeIsolation, true);
        assert.equal(catalog.invariants.communicationContextEnforcement, true);
    });

    await t.test('catalog specifies allowlisted contextual placeholders', () => {
        const placeholders = catalog.allowlistedPlaceholders.map(p => typeof p === 'string' ? p : p.token);
        assert.ok(Array.isArray(placeholders));
        assert.ok(placeholders.includes('{{ticket.reference}}'));
        assert.ok(placeholders.includes('{{ticket.subject}}'));
        assert.ok(placeholders.includes('{{requester.name}}'));
        assert.ok(placeholders.includes('{{requester.firstName}}'));
        assert.ok(placeholders.includes('{{agent.firstName}}'));
        assert.ok(placeholders.includes('{{company.name}}'));
    });

    await t.test('catalog defines visibility scopes and communication contexts', () => {
        assert.deepEqual(catalog.visibilityScopes, ['PERSONAL', 'TEAM', 'COMPANY', 'GLOBAL']);
        assert.deepEqual(catalog.communicationContexts, ['CUSTOMER_REPLY', 'INTERNAL_NOTE', 'BOTH']);
    });

    await t.test('catalog defines seed templates', () => {
        assert.ok(Array.isArray(catalog.seedTemplates));
        assert.ok(catalog.seedTemplates.length >= 5);
        const hasCustomer = catalog.seedTemplates.some(t => t.communicationContext === 'CUSTOMER_REPLY');
        const hasInternal = catalog.seedTemplates.some(t => t.communicationContext === 'INTERNAL_NOTE');
        assert.ok(hasCustomer, 'Should have customer replies');
        assert.ok(hasInternal, 'Should have internal note templates');
    });

    await t.test('migration V252_1 creates support_saved_replies table and indexes', () => {
        assert.ok(fs.existsSync(migrationPath), 'Migration V252_1 must exist');
        const ddl = fs.readFileSync(migrationPath, 'utf8');
        assert.match(ddl, /CREATE TABLE IF NOT EXISTS support_saved_replies/);
        assert.match(ddl, /template_id VARCHAR\(64\) NOT NULL UNIQUE/);
        assert.match(ddl, /communication_context VARCHAR\(32\) NOT NULL DEFAULT 'CUSTOMER_REPLY'/);
        assert.match(ddl, /visibility_scope VARCHAR\(32\) NOT NULL DEFAULT 'COMPANY'/);
        assert.match(ddl, /usage_count (INT|BIGINT) NOT NULL DEFAULT 0/);
        assert.match(ddl, /CREATE TABLE IF NOT EXISTS support_saved_reply_favorites/);
        assert.match(ddl, /idx_ssr_template_id/);
        assert.match(ddl, /idx_ssr_visibility_scope/);
    });

    await t.test('schema.sql includes support_saved_replies DDL parity', () => {
        assert.ok(fs.existsSync(schemaPath), 'schema.sql must exist');
        const schema = fs.readFileSync(schemaPath, 'utf8');
        assert.match(schema, /support_saved_replies/);
        assert.match(schema, /support_saved_reply_favorites/);
    });
});

test('Module 39 Frontend API Client Exports', async (t) => {
    assert.ok(fs.existsSync(agentApiPath), 'api.js must exist');
    const apiCode = fs.readFileSync(agentApiPath, 'utf8');

    await t.test('exports all Module 39 saved reply API functions', () => {
        assert.match(apiCode, /export async function fetchSavedReplies/);
        assert.match(apiCode, /export async function fetchSavedReplyById/);
        assert.match(apiCode, /export async function createSavedReply/);
        assert.match(apiCode, /export async function updateSavedReply/);
        assert.match(apiCode, /export async function archiveSavedReply/);
        assert.match(apiCode, /export async function restoreSavedReply/);
        assert.match(apiCode, /export async function previewSavedReply/);
        assert.match(apiCode, /export async function toggleSavedReplyFavorite/);
        assert.match(apiCode, /export async function recordSavedReplyUsage/);
    });

    await t.test('uses standard REST route /api/v1/support/saved-replies', () => {
        assert.match(apiCode, /\/api\/v1\/support\/saved-replies/);
    });
});

test('Module 39 Agent Workspace HTML UI Elements', async (t) => {
    assert.ok(fs.existsSync(agentHtmlPath), 'index.html must exist');
    const html = fs.readFileSync(agentHtmlPath, 'utf8');

    await t.test('includes saved-replies navigation tab button', () => {
        assert.match(html, /data-tab="saved-replies"/);
        assert.match(html, /Saved Replies & Response Templates/);
    });

    await t.test('includes customer reply composer trigger button', () => {
        assert.match(html, /id="btn-open-saved-reply-picker-customer"/);
        assert.match(html, /Insert Saved Reply/);
        assert.match(html, /Draft only — never auto-sent/);
    });

    await t.test('includes internal note composer trigger button', () => {
        assert.match(html, /id="btn-open-saved-reply-picker-note"/);
        assert.match(html, /Insert Note Template/);
    });

    await t.test('includes tab-saved-replies content section and management table', () => {
        assert.match(html, /id="tab-saved-replies"/);
        assert.match(html, /id="btn-open-create-reply-modal"/);
        assert.match(html, /id="table-saved-replies"/);
        assert.match(html, /id="tbody-saved-replies"/);
    });

    await t.test('includes template editor modal with placeholder injection chips', () => {
        assert.match(html, /id="modal-saved-reply-editor"/);
        assert.match(html, /id="form-saved-reply-editor"/);
        assert.match(html, /id="input-reply-name"/);
        assert.match(html, /id="input-reply-category"/);
        assert.match(html, /id="input-reply-scope"/);
        assert.match(html, /id="input-reply-context"/);
        assert.match(html, /id="input-reply-body"/);
        assert.match(html, /class="btn-token-insert"/);
    });

    await t.test('includes template picker modal with live preview and draft insertion', () => {
        assert.match(html, /id="modal-saved-replies-picker"/);
        assert.match(html, /id="picker-target-badge"/);
        assert.match(html, /id="picker-templates-list"/);
        assert.match(html, /id="picker-preview-text"/);
        assert.match(html, /id="btn-confirm-insert-reply"/);
        assert.match(html, /Draft-only guarantee: Insertion does not send messages/);
    });
});

test('Module 39 Client Logic and Invariant Enforcement', async (t) => {
    assert.ok(fs.existsSync(agentScriptPath), 'script.js must exist');
    const script = fs.readFileSync(agentScriptPath, 'utf8');

    await t.test('imports Module 39 API client methods', () => {
        assert.match(script, /fetchSavedReplies/);
        assert.match(script, /createSavedReply/);
        assert.match(script, /updateSavedReply/);
        assert.match(script, /previewSavedReply/);
        assert.match(script, /toggleSavedReplyFavorite/);
        assert.match(script, /recordSavedReplyUsage/);
    });

    await t.test('registers setupSavedRepliesEvents in initialization lifecycle', () => {
        assert.match(script, /setupSavedRepliesEvents\(\)/);
    });

    await t.test('wires up tab switching to loadSavedRepliesTable', () => {
        assert.match(script, /if \(btn\.dataset\.tab === 'saved-replies'\) loadSavedRepliesTable\(\);/);
    });

    await t.test('enforces draft-only insertion into composers without auto-submitting', () => {
        assert.match(script, /pickerResolvedPreviewText/);
        assert.match(script, /input-agent-reply-content/);
        assert.match(script, /input-internal-note-content/);
        assert.match(script, /Template inserted as draft! Review and edit before sending/);
    });
});
