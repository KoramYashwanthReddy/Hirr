import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

test('SRUI-17 Suite 1: Technical Support UI & Diagnostic Fields Integration', () => {
    // 1. Verify backend classification catalog contains Technical Issues category and subcategories
    const catalogPath = path.join(projectRoot, 'src', 'main', 'resources', 'architecture', 'ticket-classification-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Classification catalog JSON must exist');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

    const techCat = catalog.categories.find(c => c.code === 'TECHNICAL_ISSUES');
    assert.ok(techCat, 'TECHNICAL_ISSUES category must exist in catalog');

    const techSubs = catalog.subcategories.filter(s => s.categoryId === techCat.id);
    assert.ok(techSubs.some(s => s.code === 'WEBHOOK_TIMEOUT'), 'WEBHOOK_TIMEOUT subcategory must exist');
    assert.ok(techSubs.some(s => s.code === 'API_RATE_LIMIT'), 'API_RATE_LIMIT subcategory must exist');

    // 2. Verify custom fields include technical diagnostic fields
    const customFields = catalog.customFields || [];
    assert.ok(customFields.some(f => f.label === 'Error Code'), 'Error Code custom field must exist');
    assert.ok(customFields.some(f => f.label === 'Affected Environment'), 'Affected Environment custom field must exist');

    // 3. Verify Support Agent script renders technical diagnostic metadata
    const agentScriptPath = path.join(projectRoot, 'frontend', 'app', 'support-agent', 'script.js');
    const script = fs.readFileSync(agentScriptPath, 'utf8');
    assert.ok(script.includes("catCode === 'TECHNICAL_ISSUES'"), 'Agent script must handle TECHNICAL_ISSUES styling');
    assert.ok(script.includes('renderSpecializedContext'), 'Agent script must implement renderSpecializedContext');
    assert.ok(script.includes('escapeHtml'), 'Diagnostic content must be HTML-escaped for XSS security');
});

test('SRUI-17 Suite 2: Billing Support UI & Financial Safeguards Integration', () => {
    // 1. Verify backend classification catalog contains Payments & Subscriptions category
    const catalogPath = path.join(projectRoot, 'src', 'main', 'resources', 'architecture', 'ticket-classification-catalog.json');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

    const billingCat = catalog.categories.find(c => c.code === 'PAYMENTS_SUBSCRIPTIONS');
    assert.ok(billingCat, 'PAYMENTS_SUBSCRIPTIONS category must exist');

    const billingSubs = catalog.subcategories.filter(s => s.categoryId === billingCat.id);
    assert.ok(billingSubs.some(s => s.code === 'PAYMENT_FAILURE'), 'PAYMENT_FAILURE subcategory must exist');
    assert.ok(billingSubs.some(s => s.code === 'INVOICE_REQUEST'), 'INVOICE_REQUEST subcategory must exist');
    assert.ok(billingSubs.some(s => s.code === 'SUBSCRIPTION_UPGRADE'), 'SUBSCRIPTION_UPGRADE subcategory must exist');

    // 2. Verify billing custom fields
    const customFields = catalog.customFields || [];
    assert.ok(customFields.some(f => f.label === 'Invoice Number'), 'Invoice Number custom field must exist');
    assert.ok(customFields.some(f => f.label === 'Disputed Amount (USD)'), 'Disputed Amount custom field must exist');

    // 3. Verify Support Agent script styles billing category
    const agentScriptPath = path.join(projectRoot, 'frontend', 'app', 'support-agent', 'script.js');
    const script = fs.readFileSync(agentScriptPath, 'utf8');
    assert.ok(script.includes("catCode === 'PAYMENTS_SUBSCRIPTIONS'"), 'Agent script must handle PAYMENTS_SUBSCRIPTIONS styling');
});

test('SRUI-17 Suite 3: Trust & Safety UI & Restricted Evidence Integration', () => {
    // 1. Verify Trust & Safety category and subcategories
    const catalogPath = path.join(projectRoot, 'src', 'main', 'resources', 'architecture', 'ticket-classification-catalog.json');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

    const safetyCat = catalog.categories.find(c => c.code === 'TRUST_SAFETY');
    assert.ok(safetyCat, 'TRUST_SAFETY category must exist');

    const safetySubs = catalog.subcategories.filter(s => s.categoryId === safetyCat.id);
    assert.ok(safetySubs.some(s => s.code === 'GDPR_EXPORT'), 'GDPR_EXPORT subcategory must exist');
    assert.ok(safetySubs.some(s => s.code === 'DISPUTE_INVESTIGATION'), 'DISPUTE_INVESTIGATION subcategory must exist');

    // 2. Verify Immediate Service Risk alert in Support Agent UI
    const agentHtmlPath = path.join(projectRoot, 'frontend', 'app', 'support-agent', 'index.html');
    const html = fs.readFileSync(agentHtmlPath, 'utf8');
    assert.ok(html.includes('id="drawer-risk-alert"'), 'Agent UI must include drawer-risk-alert banner');
    assert.ok(html.includes('Immediate Service Risk'), 'Agent UI must display Immediate Service Risk text');

    // 3. Verify Evidence inspection section
    assert.ok(html.includes('id="drawer-evidence-section"'), 'Agent UI must include diagnostic evidence section');
    assert.ok(html.includes('id="container-evidence-list"'), 'Agent UI must include evidence list container');

    // 4. Verify evidence loading in script with cryptographic SHA-256 hash display
    const agentScriptPath = path.join(projectRoot, 'frontend', 'app', 'support-agent', 'script.js');
    const script = fs.readFileSync(agentScriptPath, 'utf8');
    assert.ok(script.includes('fetchTicketAttachmentsEvidence'), 'Script must call fetchTicketAttachmentsEvidence');
    assert.ok(script.includes('SHA-256'), 'Script must display SHA-256 hash preview');
});

test('SRUI-17 Suite 4: Escalation Workflow & State-Transition Integrity', () => {
    // 1. Verify Escalation controls exist in Support Agent Workspace
    const agentHtmlPath = path.join(projectRoot, 'frontend', 'app', 'support-agent', 'index.html');
    const html = fs.readFileSync(agentHtmlPath, 'utf8');
    assert.ok(html.includes('id="btn-toggle-escalation-panel"'), 'Agent UI must have toggle escalation panel button');
    assert.ok(html.includes('id="select-escalation-queue"'), 'Agent UI must have escalation queue selector');
    assert.ok(html.includes('id="select-escalation-severity"'), 'Agent UI must have escalation severity selector');
    assert.ok(html.includes('id="input-escalation-reason"'), 'Agent UI must require escalation reason');

    // 2. Verify script connects to real backend APIs: updateTicketClassification & manualRerouteTicket
    const agentScriptPath = path.join(projectRoot, 'frontend', 'app', 'support-agent', 'script.js');
    const script = fs.readFileSync(agentScriptPath, 'utf8');
    assert.ok(script.includes('updateTicketClassification'), 'Script must invoke updateTicketClassification API');
    assert.ok(script.includes('manualRerouteTicket'), 'Script must invoke manualRerouteTicket API');
    assert.ok(script.includes('fetchTicketRoutingHistory'), 'Script must fetch routing history from backend');

    // 3. Verify Support Lead console has Specialized Escalation & Triage Queue
    const leadHtmlPath = path.join(projectRoot, 'frontend', 'app', 'support-lead', 'index.html');
    const leadHtml = fs.readFileSync(leadHtmlPath, 'utf8');
    assert.ok(leadHtml.includes('id="table-lead-escalations"'), 'Lead console must include escalation table');
    assert.ok(leadHtml.includes('id="select-lead-category-filter"'), 'Lead console must include category filter');

    const leadScriptPath = path.join(projectRoot, 'frontend', 'app', 'support-lead', 'script.js');
    const leadScript = fs.readFileSync(leadScriptPath, 'utf8');
    assert.ok(leadScript.includes('loadEscalationCases'), 'Lead script must load escalation cases');
});

test('SRUI-17 Suite 5: Scope Boundaries, Sensitive State Cleanup & Architectural Invariants', () => {
    // 1. Check four-file rule preservation for Company Owner
    const companyOwnerTicketsDir = path.join(projectRoot, 'frontend', 'app', 'company-owner', 'tickets');
    if (fs.existsSync(companyOwnerTicketsDir)) {
        const files = fs.readdirSync(companyOwnerTicketsDir);
        const expectedFiles = ['tickets.html', 'tickets.css', 'tickets.js', 'tickets.api.js'];
        assert.deepStrictEqual(files.sort(), expectedFiles.sort(), 'Company owner tickets directory must strictly maintain 4-file rule');
    }

    // 2. Verify no external UI frameworks were introduced
    const roleDirs = ['support-agent', 'support-lead', 'support-manager', 'support-admin', 'support-auditor'];
    for (const dir of roleDirs) {
        const indexPath = path.join(projectRoot, 'frontend', 'app', dir, 'index.html');
        const content = fs.readFileSync(indexPath, 'utf8');
        assert.strictEqual(/react(\.production)?\.min\.js/i.test(content), false, `${dir} must not import React`);
        assert.strictEqual(/vue(\.runtime)?\.global/i.test(content), false, `${dir} must not import Vue`);
        assert.strictEqual(/cdn\.tailwindcss\.com/i.test(content), false, `${dir} must not import Tailwind`);
    }
});
