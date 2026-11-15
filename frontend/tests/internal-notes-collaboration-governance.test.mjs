import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const catalogPath = path.resolve('src/main/resources/architecture/support-internal-notes-catalog.json');
const apiPath = path.resolve('frontend/app/admin/support-tickets/api.js');
const htmlPath = path.resolve('frontend/app/admin/support-tickets/index.html');
const scriptPath = path.resolve('frontend/app/admin/support-tickets/script.js');

test('Module 34 Architecture Catalog Governance', async (t) => {
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

    await t.test('catalog specifies Module 34 metadata and invariants', () => {
        assert.equal(catalog.module, 'MODULE_34');
        assert.equal(catalog.phase, 'PHASE_7_AGENT_WORKSPACE_QUEUE_MANAGEMENT');
        assert.ok(Array.isArray(catalog.securityInvariants), 'Must have security invariants');
        assert.ok(catalog.securityInvariants.length >= 5, 'Must have at least 5 security invariants');
    });

    await t.test('supported operations configured for notes and discussions', () => {
        const ops = catalog.summary?.supportedOperations || [];
        assert.ok(Array.isArray(ops), 'Must define supportedOperations array');
        assert.ok(ops.includes('CREATE_NOTE'));
        assert.ok(ops.includes('REPLY_NOTE'));
        assert.ok(ops.includes('LIST_NOTES'));
        assert.ok(ops.includes('GET_NOTE'));
    });

    await t.test('strict customer isolation and visibility policies configured', () => {
        assert.equal(catalog.summary.visibilityLevel, 'INTERNAL_ONLY');
        assert.equal(catalog.summary.allowCustomerAccess, false);
        assert.ok(catalog.summary.allowedRoles.includes('ROLE_SUPPORT_AGENT'));
        assert.ok(catalog.summary.allowedRoles.includes('ROLE_SUPPORT_SPECIALIST'));
    });

    await t.test('seed notes contain threaded discussion structure', () => {
        assert.ok(Array.isArray(catalog.seedNotes), 'Must have seedNotes array');
        assert.ok(catalog.seedNotes.length >= 2, 'Must have at least 2 seed notes');
        const threaded = catalog.seedNotes.find(n => n.replies && n.replies.length > 0);
        assert.ok(threaded, 'Must have at least one note with threaded replies');
        assert.equal(threaded.replies[0].noteType, 'DISCUSSION_REPLY');
    });
});

test('Module 34 Frontend API Client Governance', async (t) => {
    assert.ok(fs.existsSync(apiPath), 'API client file must exist');
    const apiCode = fs.readFileSync(apiPath, 'utf8');

    await t.test('exports internal notes and discussion reply API functions', () => {
        assert.match(apiCode, /export async function fetchInternalNotes\(/);
        assert.match(apiCode, /export async function fetchInternalNotesSummary\(/);
        assert.match(apiCode, /export async function createInternalNote\(/);
        assert.match(apiCode, /export async function replyToInternalNote\(/);
    });

    await t.test('targets canonical REST endpoints for internal collaboration', () => {
        assert.match(apiCode, /const INTERNAL_NOTES_BASE_URL = '\/api\/v1\/support\/tickets';/);
        assert.match(apiCode, /\/internal-notes/);
        assert.match(apiCode, /\/internal-notes\/summary/);
        assert.match(apiCode, /\/replies/);
    });
});

test('Module 34 Frontend DOM and UI View Governance', async (t) => {
    assert.ok(fs.existsSync(htmlPath), 'Index HTML file must exist');
    const htmlCode = fs.readFileSync(htmlPath, 'utf8');

    await t.test('includes Internal Notes & Private Collaboration panel in ticket inspection drawer', () => {
        assert.match(htmlCode, /id="panel-internal-notes"/);
        assert.match(htmlCode, /INTERNAL ONLY — HIDDEN FROM CUSTOMER/);
        assert.match(htmlCode, /id="container-internal-notes-list"/);
    });

    await t.test('includes Add Internal Note form with textarea and char counter', () => {
        assert.match(htmlCode, /id="form-add-internal-note"/);
        assert.match(htmlCode, /id="input-internal-note-content"/);
        assert.match(htmlCode, /id="btn-submit-internal-note"/);
        assert.match(htmlCode, /id="internal-note-char-counter"/);
    });
});

test('Module 34 Frontend Script Logic Integration Governance', async (t) => {
    assert.ok(fs.existsSync(scriptPath), 'Script file must exist');
    const scriptCode = fs.readFileSync(scriptPath, 'utf8');

    await t.test('imports Module 34 API functions', () => {
        assert.match(scriptCode, /fetchInternalNotes/);
        assert.match(scriptCode, /createInternalNote/);
        assert.match(scriptCode, /replyToInternalNote/);
    });

    await t.test('initializes and wires setupInternalNotesEvents and loadInternalNotesInDrawer', () => {
        assert.match(scriptCode, /setupInternalNotesEvents\(\)/);
        assert.match(scriptCode, /function setupInternalNotesEvents\(\)/);
        assert.match(scriptCode, /loadInternalNotesInDrawer\(reference\)/);
        assert.match(scriptCode, /async function loadInternalNotesInDrawer\(/);
    });

    await t.test('safely renders notes and handles threaded reply actions', () => {
        assert.match(scriptCode, /btn-toggle-reply/);
        assert.match(scriptCode, /btn-submit-reply/);
        assert.match(scriptCode, /escapeHtml\(note\.content\)/);
    });
});

