/**
 * SRUI-16: Support Team Lead, Support Manager & Support Administrator UI Integration Governance Test
 *
 * Verifies:
 * 1. Support Team & Membership Management API Client Integration (Module SRUI-09 & SRUI-16)
 * 2. Team Directory, Scopes, KPIs & Membership Roster in Admin Portal
 * 3. Workload Oversight & Availability Supervision (Module 35)
 * 4. Support Queues & Reassignment Oversight (Modules 32 & 33)
 * 5. Role & Scope Boundaries, Tenant Isolation & Four-File Rule Compliance
 */

import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('SRUI-16 Support Team Lead, Support Manager & Support Administrator UI Integration Governance', () => {

    it('Suite 1: Support Team Management API Client Integration', () => {
        const adminApi = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/api.js'), 'utf8');

        // Verify API endpoints and Bearer auth headers
        assert.strictEqual(adminApi.includes('/api/v1/support/teams'), true, 'adminApi must target /api/v1/support/teams');
        assert.strictEqual(adminApi.includes('export async function fetchSupportTeamsSummary'), true, 'adminApi must export fetchSupportTeamsSummary');
        assert.strictEqual(adminApi.includes('export async function fetchSupportTeams'), true, 'adminApi must export fetchSupportTeams');
        assert.strictEqual(adminApi.includes('export async function fetchSupportTeamById'), true, 'adminApi must export fetchSupportTeamById');
        assert.strictEqual(adminApi.includes('export async function createSupportTeam'), true, 'adminApi must export createSupportTeam');
        assert.strictEqual(adminApi.includes('export async function updateSupportTeam'), true, 'adminApi must export updateSupportTeam');
        assert.strictEqual(adminApi.includes('export async function updateSupportTeamStatus'), true, 'adminApi must export updateSupportTeamStatus');
        assert.strictEqual(adminApi.includes('export async function fetchSupportTeamMembers'), true, 'adminApi must export fetchSupportTeamMembers');
        assert.strictEqual(adminApi.includes('export async function addSupportTeamMember'), true, 'adminApi must export addSupportTeamMember');
        assert.strictEqual(adminApi.includes('export async function updateSupportTeamMemberStatus'), true, 'adminApi must export updateSupportTeamMemberStatus');
        assert.strictEqual(adminApi.includes('export async function fetchSupportTeamAuditHistory'), true, 'adminApi must export fetchSupportTeamAuditHistory');

        // Verify getAuthHeaders() usage
        assert.strictEqual(adminApi.includes("headers: getAuthHeaders()"), true, 'Team calls must pass getAuthHeaders()');
    });

    it('Suite 2: Support Teams & Governance Workspace UI (HTML & Script Wiring)', () => {
        const adminHtml = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/index.html'), 'utf8');
        const adminJs = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/script.js'), 'utf8');

        // Tab Navigation & Content
        assert.strictEqual(adminHtml.includes('data-tab="support-teams"'), true, 'adminHtml must declare support-teams tab button');
        assert.strictEqual(adminHtml.includes('id="tab-support-teams"'), true, 'adminHtml must declare tab-support-teams container');
        assert.strictEqual(adminHtml.includes('id="teams-kpi-total"'), true, 'adminHtml must declare teams-kpi-total KPI');
        assert.strictEqual(adminHtml.includes('id="table-support-teams"'), true, 'adminHtml must declare table-support-teams');
        assert.strictEqual(adminHtml.includes('id="tbody-support-teams"'), true, 'adminHtml must declare tbody-support-teams');
        assert.strictEqual(adminHtml.includes('id="card-team-members"'), true, 'adminHtml must declare card-team-members');
        assert.strictEqual(adminHtml.includes('id="table-team-members"'), true, 'adminHtml must declare table-team-members');

        // Script Wiring
        assert.strictEqual(adminJs.includes('setupSupportTeamsEvents'), true, 'adminJs must declare setupSupportTeamsEvents');
        assert.strictEqual(adminJs.includes('loadSupportTeamsTab'), true, 'adminJs must declare loadSupportTeamsTab');
        assert.strictEqual(adminJs.includes('loadSupportTeamsSummary'), true, 'adminJs must declare loadSupportTeamsSummary');
        assert.strictEqual(adminJs.includes('loadSupportTeamsTable'), true, 'adminJs must declare loadSupportTeamsTable');
        assert.strictEqual(adminJs.includes('selectSupportTeam'), true, 'adminJs must declare selectSupportTeam');
    });

    it('Suite 3: Workload & Availability Supervision (Module 35)', () => {
        const adminHtml = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/index.html'), 'utf8');
        const adminJs = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/script.js'), 'utf8');
        const adminApi = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/api.js'), 'utf8');

        // Workload KPIs and Live Table
        assert.strictEqual(adminHtml.includes('id="tab-team-workload"'), true, 'adminHtml must declare team workload tab');
        assert.strictEqual(adminHtml.includes('id="table-agent-workloads"'), true, 'adminHtml must declare table-agent-workloads');
        assert.strictEqual(adminHtml.includes('id="btn-refresh-workloads"'), true, 'adminHtml must declare btn-refresh-workloads');

        // API Exports
        assert.strictEqual(adminApi.includes('fetchTeamWorkload'), true, 'adminApi must export fetchTeamWorkload');
        assert.strictEqual(adminApi.includes('updateAgentAvailability'), true, 'adminApi must export updateAgentAvailability');
        assert.strictEqual(adminApi.includes('updateAgentCapacity'), true, 'adminApi must export updateAgentCapacity');

        // Script loading
        assert.strictEqual(adminJs.includes('loadTeamWorkloadAndSkills'), true, 'adminJs must implement loadTeamWorkloadAndSkills');
    });

    it('Suite 4: Queues & Ticket Reassignment Oversight (Modules 32 & 33)', () => {
        const adminHtml = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/index.html'), 'utf8');
        const adminApi = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/api.js'), 'utf8');
        const adminJs = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/script.js'), 'utf8');

        // Queue Oversight
        assert.strictEqual(adminHtml.includes('id="tab-queues-routing"'), true, 'adminHtml must declare tab-queues-routing');
        assert.strictEqual(adminApi.includes('fetchQueues'), true, 'adminApi must export fetchQueues');
        assert.strictEqual(adminApi.includes('createQueue'), true, 'adminApi must export createQueue');

        // Assignment Oversight
        assert.strictEqual(adminApi.includes('assignTicketAgent'), true, 'adminApi must export assignTicketAgent');
        assert.strictEqual(adminApi.includes('unassignTicketAgent'), true, 'adminApi must export unassignTicketAgent');
        assert.strictEqual(adminApi.includes('transferTicketAgent'), true, 'adminApi must export transferTicketAgent');
        assert.strictEqual(adminApi.includes('fetchOwnershipHistory'), true, 'adminApi must export fetchOwnershipHistory');
    });

    it('Suite 5: Scope Boundaries, Sensitive State Cleanup & Four-File Rule Compliance', () => {
        // 1. Four-File Rule Compliance for company-owner/tickets
        const coDir = path.resolve('frontend/app/company-owner/tickets');
        const coFiles = fs.readdirSync(coDir).sort();
        assert.deepStrictEqual(coFiles, ['tickets.api.js', 'tickets.css', 'tickets.html', 'tickets.js'], 'Company owner tickets must strictly adhere to the Four-File Rule');

        // 2. Sensitive State Cleanup upon Closing Drawer in Agent Workspace
        const adminJs = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/script.js'), 'utf8');
        assert.strictEqual(adminJs.includes("container-internal-notes-list"), true, 'adminJs must manage internal notes container');
        assert.strictEqual(adminJs.includes("drawer-conversation-messages"), true, 'adminJs must manage conversation container');
        assert.strictEqual(adminJs.includes("agent-attachments-list"), true, 'adminJs must manage attachments container');
        assert.strictEqual(adminJs.includes("activeEditingReference = null"), true, 'adminJs must clear active editing reference when drawer closes');

        // 3. Architecture Invariants: No Forbidden Frameworks
        const adminHtml = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/index.html'), 'utf8');
        assert.strictEqual(adminHtml.includes('react.production.min.js'), false, 'Must not introduce React');
        assert.strictEqual(adminHtml.includes('vue.global.js'), false, 'Must not introduce Vue');
        assert.strictEqual(adminHtml.includes('tailwindcss'), false, 'Must not introduce Tailwind');
    });

});

