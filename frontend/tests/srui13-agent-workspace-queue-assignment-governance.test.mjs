import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('SRUI-13 Existing Agent Workspace, Ticket Queues, Assignment & Collaboration UI Integration Governance', () => {

    it('Suite 1: Support Agent Workspace & Unified Inbox Integration (Module 31)', () => {
        const apiFile = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/api.js'), 'utf8');
        const scriptFile = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/script.js'), 'utf8');
        const htmlFile = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/index.html'), 'utf8');

        // 1. API Client Real Endpoints & Auth Headers
        assert.strictEqual(apiFile.includes("getAuthHeaders"), true, 'api.js must implement and use getAuthHeaders');
        assert.strictEqual(apiFile.includes("/api/v1/support/agent"), true, 'api.js must target agent workspace base URL');
        assert.strictEqual(apiFile.includes("fetchAgentInbox"), true, 'api.js must export fetchAgentInbox');
        assert.strictEqual(apiFile.includes("fetchAgentInboxCounts"), true, 'api.js must export fetchAgentInboxCounts');
        assert.strictEqual(apiFile.includes("fetchAgentTicketDetail"), true, 'api.js must export fetchAgentTicketDetail');
        assert.strictEqual(apiFile.includes("fetchAgentTicketHistory"), true, 'api.js must export fetchAgentTicketHistory');

        // 2. Query Parameter Mapping
        assert.strictEqual(apiFile.includes("sortField"), true, 'fetchAgentInbox must map sorting to sortField');
        assert.strictEqual(apiFile.includes("dateFrom"), true, 'fetchAgentInbox must support dateFrom parameter');
        assert.strictEqual(apiFile.includes("dateTo"), true, 'fetchAgentInbox must support dateTo parameter');

        // 3. HTML DOM Elements for Workspace & Unified Inbox
        assert.strictEqual(htmlFile.includes('id="agent-inbox-view-tabs"'), true, 'index.html must have agent inbox view tabs');
        assert.strictEqual(htmlFile.includes('id="table-agent-tickets"'), true, 'index.html must define table-agent-tickets');
        assert.strictEqual(htmlFile.includes('id="tbody-agent-tickets"'), true, 'index.html must define tbody-agent-tickets');
        assert.strictEqual(htmlFile.includes('id="btn-agent-filter"'), true, 'index.html must define search button');
        assert.strictEqual(htmlFile.includes('id="btn-agent-reset"'), true, 'index.html must define reset button');
        assert.strictEqual(htmlFile.includes('id="btn-agent-prev-page"'), true, 'index.html must define previous page button');
        assert.strictEqual(htmlFile.includes('id="btn-agent-next-page"'), true, 'index.html must define next page button');
        assert.strictEqual(htmlFile.includes('id="agent-page-indicator"'), true, 'index.html must define page indicator');
        assert.strictEqual(htmlFile.includes('id="agent-pagination-total"'), true, 'index.html must define total count span');
        assert.strictEqual(htmlFile.includes('id="drawer-agent-ticket-detail"'), true, 'index.html must define ticket inspector drawer');

        // 4. Script dynamic inbox loader
        assert.strictEqual(scriptFile.includes("loadAgentInboxTickets"), true, 'script.js must define loadAgentInboxTickets');
        assert.strictEqual(scriptFile.includes("openAgentTicketDetail"), true, 'script.js must define openAgentTicketDetail');
    });

    it('Suite 2: Support Queues & Routing Management (Module 32)', () => {
        const apiFile = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/api.js'), 'utf8');
        const scriptFile = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/script.js'), 'utf8');
        const htmlFile = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/index.html'), 'utf8');

        // 1. API Client Routing Endpoints
        assert.strictEqual(apiFile.includes("/api/v1/support/queues"), true, 'api.js must target support queues endpoint');
        assert.strictEqual(apiFile.includes("/api/v1/support/routing-rules"), true, 'api.js must target routing rules endpoint');
        assert.strictEqual(apiFile.includes("reroute"), true, 'api.js must target ticket reroute endpoint');
        assert.strictEqual(apiFile.includes("manualRerouteTicket"), true, 'api.js must export manualRerouteTicket');

        // 2. HTML DOM Queue & Routing Elements
        assert.strictEqual(htmlFile.includes('id="tbody-support-queues"'), true, 'index.html must define tbody-support-queues');
        assert.strictEqual(htmlFile.includes('id="modal-ticket-reroute"'), true, 'index.html must define reroute modal');
        assert.strictEqual(htmlFile.includes('id="form-ticket-reroute"'), true, 'index.html must define reroute form');
        assert.strictEqual(htmlFile.includes('id="select-target-queue"'), true, 'index.html must define target queue dropdown');
        assert.strictEqual(htmlFile.includes('id="input-reroute-reason"'), true, 'index.html must define reroute reason input');

        // 3. Double-Submit Prevention & Safe Submissions
        assert.strictEqual(scriptFile.includes("btnSubmit.disabled = true"), true, 'script.js must prevent double submission on modals');
        assert.strictEqual(scriptFile.includes("manualRerouteTicket"), true, 'script.js must invoke manualRerouteTicket');
        assert.strictEqual(scriptFile.includes("loadSupportQueuesTab"), true, 'script.js must define loadSupportQueuesTab');
    });

    it('Suite 3: Ticket Assignment, Reassignment & Handoff Transfer (Module 33)', () => {
        const apiFile = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/api.js'), 'utf8');
        const scriptFile = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/script.js'), 'utf8');
        const htmlFile = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/index.html'), 'utf8');

        // 1. API Client Assignment & Transfer Endpoints
        assert.strictEqual(apiFile.includes("/assignment"), true, 'api.js must call /assignment endpoint');
        assert.strictEqual(apiFile.includes("/transfer"), true, 'api.js must call /transfer endpoint');
        assert.strictEqual(apiFile.includes("/ownership-history"), true, 'api.js must call /ownership-history endpoint');
        assert.strictEqual(apiFile.includes("fetchEligibleAgents"), true, 'api.js must export fetchEligibleAgents');
        assert.strictEqual(apiFile.includes("assignTicketAgent"), true, 'api.js must export assignTicketAgent');
        assert.strictEqual(apiFile.includes("unassignTicketAgent"), true, 'api.js must export unassignTicketAgent');
        assert.strictEqual(apiFile.includes("transferTicketAgent"), true, 'api.js must export transferTicketAgent');

        // 2. HTML Modals
        assert.strictEqual(htmlFile.includes('id="modal-ticket-assign"'), true, 'index.html must define assign modal');
        assert.strictEqual(htmlFile.includes('id="form-ticket-assign"'), true, 'index.html must define assign form');
        assert.strictEqual(htmlFile.includes('id="select-assign-agent"'), true, 'index.html must define assign agent select');
        assert.strictEqual(htmlFile.includes('id="btn-submit-unassign"'), true, 'index.html must define unassign button');
        assert.strictEqual(htmlFile.includes('id="modal-ticket-transfer"'), true, 'index.html must define transfer modal');
        assert.strictEqual(htmlFile.includes('id="form-ticket-transfer"'), true, 'index.html must define transfer form');
        assert.strictEqual(htmlFile.includes('id="select-transfer-agent"'), true, 'index.html must define transfer agent select');
        assert.strictEqual(htmlFile.includes('id="input-transfer-handoff"'), true, 'index.html must define handoff notes textarea');

        // 3. Array Response Parsing & Display Name Support
        assert.strictEqual(scriptFile.includes("Array.isArray(data)"), true, 'loadAgentsIntoSelect must handle array responses from EligibleAgents API');
        assert.strictEqual(scriptFile.includes("a.displayName"), true, 'loadAgentsIntoSelect must render agent displayName');
        assert.strictEqual(scriptFile.includes("setupAssignmentAndTransferEvents"), true, 'script.js must wire assignment and transfer event listeners');
    });

    it('Suite 4: Agent Availability & Workload Indicators (Module 35)', () => {
        const apiFile = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/api.js'), 'utf8');
        const scriptFile = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/script.js'), 'utf8');
        const htmlFile = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/index.html'), 'utf8');

        // 1. API Availability & Workload Endpoints
        assert.strictEqual(apiFile.includes("/agent/me/availability"), true, 'api.js must call /agent/me/availability');
        assert.strictEqual(apiFile.includes("/manager/agents/availability"), true, 'api.js must call team availability endpoint');
        assert.strictEqual(apiFile.includes("/agent/me/workload"), true, 'api.js must call /agent/me/workload');
        assert.strictEqual(apiFile.includes("/manager/workload"), true, 'api.js must call /manager/workload');
        assert.strictEqual(apiFile.includes("/assignment-recommendations"), true, 'api.js must call assignment recommendations endpoint');

        // 2. HTML Status & Workload Controls
        assert.strictEqual(htmlFile.includes('id="agent-status-select"'), true, 'index.html must define agent status dropdown');
        assert.strictEqual(htmlFile.includes('id="agent-status-indicator"'), true, 'index.html must define agent status dot indicator');
        assert.strictEqual(htmlFile.includes('id="agent-capacity-pill"'), true, 'index.html must define agent capacity pill');
        assert.strictEqual(htmlFile.includes('id="tbody-agent-workloads"'), true, 'index.html must define tbody-agent-workloads');
        assert.strictEqual(htmlFile.includes('id="btn-refresh-workloads"'), true, 'index.html must define refresh workloads button');

        // 3. JS Synchronization
        assert.strictEqual(scriptFile.includes("setupWorkloadAndAvailability"), true, 'script.js must define setupWorkloadAndAvailability');
        assert.strictEqual(scriptFile.includes("updateMyAvailability"), true, 'script.js must call updateMyAvailability on status change');
        assert.strictEqual(scriptFile.includes("loadTeamWorkloadAndSkills"), true, 'script.js must define loadTeamWorkloadAndSkills');
    });

    it('Suite 5: Admin Portal Navigation, Layout & Integration Wiring', () => {
        const adminHtml = fs.readFileSync(path.resolve('frontend/app/admin/index.html'), 'utf8');
        const adminScript = fs.readFileSync(path.resolve('frontend/app/admin/script.js'), 'utf8');

        // 1. View Mount in Admin Portal
        assert.strictEqual(adminHtml.includes('id="view-support-tickets"'), true, 'admin/index.html must have view-support-tickets container');
        assert.strictEqual(adminHtml.includes('support-tickets/style.css'), true, 'admin/index.html must link support-tickets stylesheet');

        // 2. Navigation Sidebar Link
        assert.strictEqual(adminHtml.includes('id="nav-support-tickets"'), true, 'admin/index.html must have nav-support-tickets item');
        assert.strictEqual(adminHtml.includes('data-view="support-tickets"'), true, 'nav-support-tickets must have data-view="support-tickets"');

        // 3. View Switcher Wiring
        assert.strictEqual(adminHtml.includes("'support-tickets': function()"), true, 'admin/index.html fnMap must register support-tickets');
        assert.strictEqual(adminScript.includes("ensureSupportTicketsViewLoaded"), true, 'admin/script.js must export ensureSupportTicketsViewLoaded');
        assert.strictEqual(adminScript.includes("window.ensureSupportTicketsViewLoaded"), true, 'admin/script.js must expose ensureSupportTicketsViewLoaded on window');

        // 4. Architecture Invariants: Pure Modular Monolith (Vanilla JS, CSS, HTML)
        assert.strictEqual(adminHtml.includes("react.production.min.js"), false, 'Must not introduce React');
        assert.strictEqual(adminHtml.includes("vue.global.js"), false, 'Must not introduce Vue');
        assert.strictEqual(adminHtml.includes("tailwindcss"), false, 'Must not introduce Tailwind');
    });

});

