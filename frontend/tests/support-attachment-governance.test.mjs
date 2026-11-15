import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const catalogPath = path.resolve('src/main/resources/architecture/support-attachment-governance-catalog.json');
const customerApiPath = path.resolve('frontend/app/user/help/customer-support-portal.api.js');
const customerHtmlPath = path.resolve('frontend/app/user/help/help.html');
const customerScriptPath = path.resolve('frontend/app/user/help/help.js');
const agentApiPath = path.resolve('frontend/app/admin/support-tickets/api.js');
const agentHtmlPath = path.resolve('frontend/app/admin/support-tickets/index.html');
const agentScriptPath = path.resolve('frontend/app/admin/support-tickets/script.js');
const migrationPath = path.resolve('src/main/resources/db/manual/V250_1__support_attachment_service_and_storage.sql');

test('Module 37 Architecture Catalog & Migration Governance', async (t) => {
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

    await t.test('catalog specifies Module 37 principles and constraints', () => {
        assert.ok(catalog.module.includes('Module 37'));
        assert.ok(catalog.principles.allowedMediaTypes.length >= 8);
        assert.equal(catalog.principles.maxFileSizeBytes, 10485760);
        assert.ok(catalog.principles.strictVisibilityPartitioning);
    });

    await t.test('catalog includes seed attachments with public and internal visibility', () => {
        assert.ok(Array.isArray(catalog.seedAttachments));
        assert.ok(catalog.seedAttachments.length >= 3);
        const hasPublic = catalog.seedAttachments.some(a => a.visibility === 'PUBLIC');
        const hasInternal = catalog.seedAttachments.some(a => a.visibility === 'INTERNAL');
        assert.ok(hasPublic, 'Must include public attachments');
        assert.ok(hasInternal, 'Must include internal attachments');
    });

    await t.test('migration V250_1 creates support_attachments table and indexes', () => {
        assert.ok(fs.existsSync(migrationPath), 'Migration V250_1 must exist');
        const ddl = fs.readFileSync(migrationPath, 'utf8');
        assert.match(ddl, /CREATE TABLE IF NOT EXISTS support_attachments/);
        assert.match(ddl, /attachment_id VARCHAR\(64\) NOT NULL UNIQUE/);
        assert.match(ddl, /ticket_reference VARCHAR\(32\) NOT NULL/);
        assert.match(ddl, /visibility VARCHAR\(32\) NOT NULL DEFAULT 'PUBLIC'/);
        assert.match(ddl, /status VARCHAR\(32\) NOT NULL DEFAULT 'AVAILABLE'/);
        assert.match(ddl, /idx_sa_ticket_ref/);
    });
});

test('Module 37 Customer Portal API & UI Integration', async (t) => {
    assert.ok(fs.existsSync(customerApiPath), 'Customer API client must exist');
    const apiCode = fs.readFileSync(customerApiPath, 'utf8');

    await t.test('customer API client exports attachment methods', () => {
        assert.match(apiCode, /export async function fetchTicketAttachments\(/);
        assert.match(apiCode, /export async function uploadTicketAttachment\(/);
        assert.match(apiCode, /export async function downloadAttachmentBlob\(/);
    });

    assert.ok(fs.existsSync(customerHtmlPath), 'help.html must exist');
    const htmlCode = fs.readFileSync(customerHtmlPath, 'utf8');

    await t.test('help.html contains attachment upload controls and attachment list', () => {
        assert.match(htmlCode, /id="input-customer-message-file"/);
        assert.match(htmlCode, /id="btn-customer-attach-file"/);
        assert.match(htmlCode, /id="customer-file-selected-chip"/);
        assert.match(htmlCode, /id="hlp-attachments-section"/);
        assert.match(htmlCode, /id="hlp-attachments-list"/);
        assert.match(htmlCode, /id="hlp-attachments-badge"/);
    });

    assert.ok(fs.existsSync(customerScriptPath), 'help.js must exist');
    const scriptCode = fs.readFileSync(customerScriptPath, 'utf8');

    await t.test('help.js handles customer attachment loading, download, and upload validation', () => {
        assert.match(scriptCode, /async function loadCustomerTicketAttachments\(/);
        assert.match(scriptCode, /function setupCustomerAttachmentControls\(/);
        assert.match(scriptCode, /10 \* 1024 \* 1024/); // 10MB client check
        assert.match(scriptCode, /escapeHtml\(att\.originalFilename\)/); // safe rendering
    });
});

test('Module 37 Agent Workspace API & UI Integration', async (t) => {
    assert.ok(fs.existsSync(agentApiPath), 'Agent API client must exist');
    const apiCode = fs.readFileSync(agentApiPath, 'utf8');

    await t.test('agent API client exports attachment operations', () => {
        assert.match(apiCode, /export async function fetchTicketAttachments\(/);
        assert.match(apiCode, /export async function fetchTicketAttachmentSummary\(/);
        assert.match(apiCode, /export async function uploadTicketAttachment\(/);
        assert.match(apiCode, /export async function downloadAttachmentBlob\(/);
        assert.match(apiCode, /export async function deleteTicketAttachment\(/);
    });

    assert.ok(fs.existsSync(agentHtmlPath), 'Agent index.html must exist');
    const htmlCode = fs.readFileSync(agentHtmlPath, 'utf8');

    await t.test('agent workspace drawer provides dedicated case attachments panel', () => {
        assert.match(htmlCode, /id="panel-ticket-attachments"/);
        assert.match(htmlCode, /id="badge-agent-attachment-count"/);
        assert.match(htmlCode, /id="agent-attachments-list"/);
        assert.match(htmlCode, /id="input-agent-attachment-file"/);
        assert.match(htmlCode, /id="select-agent-attachment-visibility"/);
        assert.match(htmlCode, /id="btn-agent-upload-attachment"/);
    });

    assert.ok(fs.existsSync(agentScriptPath), 'Agent script.js must exist');
    const scriptCode = fs.readFileSync(agentScriptPath, 'utf8');

    await t.test('agent script.js distinguishes PUBLIC vs INTERNAL attachment badges', () => {
        assert.match(scriptCode, /export async function loadAttachmentsInDrawer\(/);
        assert.match(scriptCode, /export function setupAttachmentEvents\(/);
        assert.match(scriptCode, /INTERNAL ONLY/);
        assert.match(scriptCode, /PUBLIC — CUSTOMER VISIBLE/);
    });
});

