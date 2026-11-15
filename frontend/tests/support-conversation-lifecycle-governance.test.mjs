import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const catalogPath = path.resolve('src/main/resources/architecture/support-conversation-message-lifecycle-catalog.json');
const customerApiPath = path.resolve('frontend/app/user/help/customer-support-portal.api.js');
const customerHtmlPath = path.resolve('frontend/app/user/help/help.html');
const customerScriptPath = path.resolve('frontend/app/user/help/help.js');
const agentApiPath = path.resolve('frontend/app/admin/support-tickets/api.js');
const agentHtmlPath = path.resolve('frontend/app/admin/support-tickets/index.html');
const agentScriptPath = path.resolve('frontend/app/admin/support-tickets/script.js');

test('Module 36 Architecture Catalog Governance', async (t) => {
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

    await t.test('catalog specifies Module 36 metadata and invariants', () => {
        assert.equal(catalog.module, 'MODULE_36');
        assert.equal(catalog.phase, 'PHASE_8_CONVERSATION_ATTACHMENT_SERVICES');
        assert.ok(Array.isArray(catalog.securityInvariants), 'Must have security invariants');
        assert.ok(catalog.securityInvariants.length >= 5, 'Must have at least 5 security invariants');
    });

    await t.test('strict public visibility and zero internal-note leakage policy defined', () => {
        assert.equal(catalog.summary.visibility, 'PUBLIC');
        assert.equal(catalog.summary.allowInternalNotesInConversation, false);
        assert.ok(catalog.summary.supportedSenderTypes.includes('CUSTOMER'));
        assert.ok(catalog.summary.supportedSenderTypes.includes('AGENT'));
        assert.ok(catalog.summary.supportedConversationStates.includes('ACTIVE'));
    });

    await t.test('seed conversations contain threaded public messages', () => {
        assert.ok(Array.isArray(catalog.seedConversations), 'Must have seed conversations');
        assert.ok(catalog.seedConversations.length >= 2, 'Must have at least 2 seed conversations');
        const first = catalog.seedConversations[0];
        assert.ok(first.messages.length >= 2, 'Conversation must have messages');
        assert.equal(first.messages[0].visibility, 'PUBLIC');
    });
});

test('Module 36 Customer Frontend API & UI Governance', async (t) => {
    assert.ok(fs.existsSync(customerApiPath), 'Customer API client must exist');
    const apiCode = fs.readFileSync(customerApiPath, 'utf8');

    await t.test('exports customer conversation and messaging APIs', () => {
        assert.match(apiCode, /export async function fetchTicketConversation\(/);
        assert.match(apiCode, /export async function fetchTicketMessages\(/);
        assert.match(apiCode, /export async function postTicketMessage\(/);
        assert.match(apiCode, /export async function editTicketMessage\(/);
    });

    assert.ok(fs.existsSync(customerHtmlPath), 'Customer help.html must exist');
    const htmlCode = fs.readFileSync(customerHtmlPath, 'utf8');

    await t.test('help.html contains conversation thread and composer DOM elements', () => {
        assert.match(htmlCode, /id="hlp-conversation-section"/);
        assert.match(htmlCode, /id="hlp-conversation-messages"/);
        assert.match(htmlCode, /id="form-customer-post-message"/);
        assert.match(htmlCode, /id="input-customer-message-text"/);
        assert.match(htmlCode, /id="btn-customer-send-message"/);
    });

    assert.ok(fs.existsSync(customerScriptPath), 'Customer help.js must exist');
    const scriptCode = fs.readFileSync(customerScriptPath, 'utf8');

    await t.test('help.js implements conversation loading and message composer wiring', () => {
        assert.match(scriptCode, /loadCustomerConversationMessages/);
        assert.match(scriptCode, /setupCustomerConversationComposer/);
    });
});

test('Module 36 Agent Workspace Frontend API & UI Governance', async (t) => {
    assert.ok(fs.existsSync(agentApiPath), 'Agent API client must exist');
    const apiCode = fs.readFileSync(agentApiPath, 'utf8');

    await t.test('exports agent conversation and messaging APIs', () => {
        assert.match(apiCode, /export async function fetchTicketConversation\(/);
        assert.match(apiCode, /export async function fetchTicketMessages\(/);
        assert.match(apiCode, /export async function postTicketMessage\(/);
        assert.match(apiCode, /export async function editTicketMessage\(/);
    });

    assert.ok(fs.existsSync(agentHtmlPath), 'Agent workspace index.html must exist');
    const htmlCode = fs.readFileSync(agentHtmlPath, 'utf8');

    await t.test('index.html contains customer-visible conversation panel in detail drawer', () => {
        assert.match(htmlCode, /id="panel-customer-conversation"/);
        assert.match(htmlCode, /id="drawer-conversation-messages"/);
        assert.match(htmlCode, /id="form-agent-reply-customer"/);
        assert.match(htmlCode, /id="input-agent-reply-content"/);
        assert.match(htmlCode, /id="btn-submit-agent-reply"/);
    });

    await t.test('index.html visibly distinguishes public customer replies from confidential internal notes', () => {
        assert.match(htmlCode, /PUBLIC — VISIBLE TO CUSTOMER/);
        assert.match(htmlCode, /INTERNAL ONLY — HIDDEN FROM CUSTOMER/);
    });

    assert.ok(fs.existsSync(agentScriptPath), 'Agent workspace script.js must exist');
    const scriptCode = fs.readFileSync(agentScriptPath, 'utf8');

    await t.test('script.js implements conversation loading and agent reply handler', () => {
        assert.match(scriptCode, /loadConversationInDrawer/);
        assert.match(scriptCode, /setupConversationEvents/);
    });
});

