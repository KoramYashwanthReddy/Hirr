// SRUI-22: Support Agent & Support Team Lead UI Verification Test Suite
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

test('SRUI-22 Suite 1: Support Agent UI & Dedicated Workspace Verification', () => {
    const agentFolder = path.join(projectRoot, 'frontend', 'app', 'support-agent');
    assert.ok(fs.existsSync(agentFolder), 'support-agent folder must exist');

    const indexHtml = fs.readFileSync(path.join(agentFolder, 'index.html'), 'utf8');
    const dashHtml = fs.readFileSync(path.join(agentFolder, 'dashboard.html'), 'utf8');
    const dashJs = fs.readFileSync(path.join(agentFolder, 'dashboard.js'), 'utf8');
    const dashApi = fs.readFileSync(path.join(agentFolder, 'dashboard.api.js'), 'utf8');
    const dashCss = fs.readFileSync(path.join(agentFolder, 'dashboard.css'), 'utf8');

    // 1. Role branding & Navigation
    assert.ok(indexHtml.includes('SUPPORT_AGENT'), 'index.html must display SUPPORT_AGENT role');
    assert.ok(dashHtml.includes('SUPPORT_AGENT'), 'dashboard.html must display SUPPORT_AGENT role');
    assert.ok(dashHtml.includes('id="support-nav-container"'), 'dashboard.html must include support navigation mount point');

    // 2. Dual-channel communication (Public Customer vs Private Staff Notes)
    assert.ok(dashHtml.includes('id="section-conversation"'), 'dashboard.html must include Customer Conversation tab');
    assert.ok(dashHtml.includes('id="section-notes"'), 'dashboard.html must include Internal Notes tab');
    assert.ok(dashHtml.includes('🔒') || dashHtml.includes('Strict Staff Privacy'), 'dashboard.html must visually enforce staff-only privacy for internal notes');

    // 3. Attachments & Diagnostic Evidence
    assert.ok(dashHtml.includes('id="section-attachments"'), 'dashboard.html must include Attachments tab');
    assert.ok(dashHtml.includes('id="form-upload-attachment"'), 'dashboard.html must include Attachment upload form');

    // 4. Lifecycle Actions & Availability Controls
    assert.ok(dashHtml.includes('btn-lifecycle-action'), 'dashboard.html must include lifecycle action triggers');
    assert.ok(dashHtml.includes('id="agent-status-select"'), 'dashboard.html must include agent availability dropdown');

    // 5. API client methods verification
    assert.ok(dashApi.includes('getAgentInbox'), 'dashboard.api.js must export getAgentInbox');
    assert.ok(dashApi.includes('postConversationMessage'), 'dashboard.api.js must export postConversationMessage');
    assert.ok(dashApi.includes('postInternalNote'), 'dashboard.api.js must export postInternalNote');
    assert.ok(dashApi.includes('uploadAttachment'), 'dashboard.api.js must export uploadAttachment');
    assert.ok(dashApi.includes('transitionTicketStatus'), 'dashboard.api.js must export transitionTicketStatus');
    assert.ok(dashApi.includes('/api/v1/support/tickets/agent'), 'dashboard.api.js must connect to real agent endpoint');
});

test('SRUI-22 Suite 2: Support Team Lead UI & Supervision Hub Verification', () => {
    const leadFolder = path.join(projectRoot, 'frontend', 'app', 'support-team-lead');
    assert.ok(fs.existsSync(leadFolder), 'support-team-lead folder must exist');

    const indexHtml = fs.readFileSync(path.join(leadFolder, 'index.html'), 'utf8');
    const dashHtml = fs.readFileSync(path.join(leadFolder, 'dashboard.html'), 'utf8');
    const dashJs = fs.readFileSync(path.join(leadFolder, 'dashboard.js'), 'utf8');
    const dashApi = fs.readFileSync(path.join(leadFolder, 'dashboard.api.js'), 'utf8');
    const dashCss = fs.readFileSync(path.join(leadFolder, 'dashboard.css'), 'utf8');

    // 1. Role branding & Navigation
    assert.ok(indexHtml.includes('SUPPORT_TEAM_LEAD'), 'index.html must display SUPPORT_TEAM_LEAD role');
    assert.ok(dashHtml.includes('SUPPORT_TEAM_LEAD'), 'dashboard.html must display SUPPORT_TEAM_LEAD role');
    assert.ok(dashHtml.includes('id="support-nav-container"'), 'dashboard.html must include support navigation mount point');

    // 2. Team Workload & Agent Availability Roster
    assert.ok(dashHtml.includes('id="container-team-roster"'), 'dashboard.html must include team roster container');
    assert.ok(dashHtml.includes('metric-agents-online'), 'dashboard.html must include team agents online KPI');

    // 3. Ticket Reassignment Modal
    assert.ok(dashHtml.includes('id="modal-reassign-ticket"'), 'dashboard.html must include ticket reassignment modal');
    assert.ok(dashHtml.includes('id="select-reassign-agent"'), 'dashboard.html must include target agent select dropdown');
    assert.ok(dashHtml.includes('id="input-reassign-reason"'), 'dashboard.html must include reassignment reason input');

    // 4. Ticket Oversight & Inspection Drawer
    assert.ok(dashHtml.includes('id="drawer-lead-inspect"'), 'dashboard.html must include oversight drawer');
    assert.ok(dashHtml.includes('id="input-supervisor-note"'), 'dashboard.html must include supervisor note composer');

    // 5. Zero Mock Fallback Enforcement & Real API Contracts
    assert.strictEqual(dashApi.includes('return [') && dashApi.includes('Q-TIER1'), false, 'dashboard.api.js must NOT have mock queue fallbacks');
    assert.strictEqual(dashApi.includes('return { success: true'), false, 'dashboard.api.js must NOT have mock reassignment fallbacks');
    assert.ok(dashApi.includes('/api/v1/support/queues'), 'dashboard.api.js must call real /api/v1/support/queues');
    assert.ok(dashApi.includes('/api/v1/support/tickets/${encodeURIComponent(ticketReference)}/assignment'), 'dashboard.api.js must call real PUT assignment endpoint');
    assert.ok(dashApi.includes('/api/v1/support/manager/agents/availability'), 'dashboard.api.js must call real team availability endpoint');
});

test('SRUI-22 Suite 3: Pure Vanilla Stack Compliance (No React, Vue, Tailwind CDN)', () => {
    const roles = ['support-agent', 'support-team-lead'];
    for (const role of roles) {
        const folder = path.join(projectRoot, 'frontend', 'app', role);
        const indexHtml = fs.readFileSync(path.join(folder, 'index.html'), 'utf8');
        const dashHtml = fs.readFileSync(path.join(folder, 'dashboard.html'), 'utf8');

        for (const [name, content] of [['index.html', indexHtml], ['dashboard.html', dashHtml]]) {
            assert.strictEqual(/react(\.production)?\.min\.js/i.test(content), false, `${role}/${name} must not import React`);
            assert.strictEqual(/vue(\.runtime)?\.global/i.test(content), false, `${role}/${name} must not import Vue`);
            assert.strictEqual(/cdn\.tailwindcss\.com/i.test(content), false, `${role}/${name} must not import Tailwind CDN`);
        }
    }
});

test('SRUI-22 Suite 4: Role-Based Route Guarding & Channel Separation Enforcement', () => {
    const agentJs = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'support-agent', 'dashboard.js'), 'utf8');
    const leadJs = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'support-team-lead', 'dashboard.js'), 'utf8');

    assert.ok(agentJs.includes("'SUPPORT_AGENT'"), 'Agent dashboard must check SUPPORT_AGENT role in initSupportNav');
    assert.ok(leadJs.includes("'SUPPORT_TEAM_LEAD'"), 'Team Lead dashboard must check SUPPORT_TEAM_LEAD role in initSupportNav');

    // Customer vs internal note separation in Agent API
    const agentApi = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'support-agent', 'dashboard.api.js'), 'utf8');
    assert.ok(agentApi.includes('/conversation/messages'), 'Agent API must have dedicated endpoint for conversation messages');
    assert.ok(agentApi.includes('/internal-notes'), 'Agent API must have dedicated endpoint for internal notes');
});
