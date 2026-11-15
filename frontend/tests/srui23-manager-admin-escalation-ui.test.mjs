// SRUI-23: Support Manager, Support Administrator & Escalation Manager UI Verification
import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const projectRoot = path.resolve(__dirname, '..', '..');

describe('SRUI-23: Support Manager, Support Administrator & Escalation Manager UI Integration', () => {

    // -------------------------------------------------------------
    // 1. SUPPORT_MANAGER Verification
    // -------------------------------------------------------------
    describe('1. SUPPORT_MANAGER Role UI & API Client', () => {
        const dir = path.join(projectRoot, 'frontend', 'app', 'support-manager');

        it('should maintain canonical 4-file structure plus api/script wrappers', () => {
            const files = ['index.html', 'dashboard.html', 'dashboard.css', 'dashboard.js', 'dashboard.api.js', 'api.js', 'script.js'];
            files.forEach(f => {
                assert.ok(fs.existsSync(path.join(dir, f)), `File ${f} must exist in support-manager`);
            });
        });

        it('should have zero-mock real Spring Boot backend API integration', () => {
            const apiCode = fs.readFileSync(path.join(dir, 'dashboard.api.js'), 'utf8');
            assert.ok(!apiCode.includes('fallback') && !apiCode.includes('simulate') && !apiCode.includes('mock'),
                'dashboard.api.js must not contain mock or fallback simulations');
            assert.ok(apiCode.includes('/api/v1/support/manager/workload'), 'Must call manager workload endpoint');
            assert.ok(apiCode.includes('/api/v1/support/manager/agents/availability'), 'Must call agent availability endpoint');
            assert.ok(apiCode.includes('/api/v1/support/tickets'), 'Must call tickets endpoint');
            assert.ok(apiCode.includes('/api/v1/support/lifecycle/tickets/'), 'Must call lifecycle transitions endpoint');
            assert.ok(apiCode.includes('fetchTeamWorkload'), 'Must export fetchTeamWorkload');
            assert.ok(apiCode.includes('updateAgentAvailability'), 'Must export updateAgentAvailability');
            assert.ok(apiCode.includes('updateAgentCapacity'), 'Must export updateAgentCapacity');
            assert.ok(apiCode.includes('reassignTicket'), 'Must export reassignTicket');
            assert.ok(apiCode.includes('closeTicket'), 'Must export closeTicket');
        });

        it('should render workload roster, backlog oversight table, and control modals', () => {
            const html = fs.readFileSync(path.join(dir, 'dashboard.html'), 'utf8');
            assert.ok(html.includes('id="tbody-mgr-workloads"'), 'Must have workloads tbody');
            assert.ok(html.includes('id="tbody-mgr-backlog"'), 'Must have backlog tbody');
            assert.ok(html.includes('id="modal-adjust-capacity"'), 'Must have adjust capacity modal');
            assert.ok(html.includes('id="modal-mgr-reassign"'), 'Must have reassign modal');
            assert.ok(html.includes('id="drawer-manager-inspect"'), 'Must have manager inspect drawer');
            assert.ok(html.includes('mgr-badge'), 'Must feature manager badge styling');
            assert.ok(html.includes('SUPPORT_MANAGER'), 'Must display canonical role title');
        });

        it('should guard routes using initSupportNav with proper managerial roles', () => {
            const scriptCode = fs.readFileSync(path.join(dir, 'script.js'), 'utf8');
            assert.ok(scriptCode.includes("initSupportNav(['SUPPORT_MANAGER'"), 'Must guard route with initSupportNav');
            assert.ok(scriptCode.includes('if (!isAuthorized) return;'), 'Must return if not authorized');
        });
    });

    // -------------------------------------------------------------
    // 2. SUPPORT_ADMIN Verification
    // -------------------------------------------------------------
    describe('2. SUPPORT_ADMIN Role UI & API Client', () => {
        const dir = path.join(projectRoot, 'frontend', 'app', 'support-admin');

        it('should maintain canonical 4-file structure plus api/script wrappers', () => {
            const files = ['index.html', 'dashboard.html', 'dashboard.css', 'dashboard.js', 'dashboard.api.js', 'api.js', 'script.js'];
            files.forEach(f => {
                assert.ok(fs.existsSync(path.join(dir, f)), `File ${f} must exist in support-admin`);
            });
        });

        it('should have zero-mock real Spring Boot backend API integration', () => {
            const apiCode = fs.readFileSync(path.join(dir, 'dashboard.api.js'), 'utf8');
            assert.ok(!apiCode.includes('fallback') && !apiCode.includes('simulate') && !apiCode.includes('mock'),
                'dashboard.api.js must not contain mock or fallback simulations');
            assert.ok(apiCode.includes('/api/v1/support/teams/summary'), 'Must call teams summary endpoint');
            assert.ok(apiCode.includes('/api/v1/support/teams'), 'Must call teams endpoint');
            assert.ok(apiCode.includes('/api/v1/support/classification'), 'Must call classification endpoint');
            assert.ok(apiCode.includes('/api/v1/support/priority-classification'), 'Must call priority classification endpoint');
            assert.ok(apiCode.includes('/api/v1/support/lifecycle'), 'Must call lifecycle endpoint');
            assert.ok(apiCode.includes('fetchSupportTeamsSummary'), 'Must export fetchSupportTeamsSummary');
            assert.ok(apiCode.includes('fetchSupportTeams'), 'Must export fetchSupportTeams');
            assert.ok(apiCode.includes('createSupportTeam'), 'Must export createSupportTeam');
            assert.ok(apiCode.includes('updateSupportTeamStatus'), 'Must export updateSupportTeamStatus');
            assert.ok(apiCode.includes('createCategory'), 'Must export createCategory');
            assert.ok(apiCode.includes('updateCategoryStatus'), 'Must export updateCategoryStatus');
            assert.ok(apiCode.includes('createPriority'), 'Must export createPriority');
        });

        it('should render administration navigation tabs, teams, categories, and priority tables', () => {
            const html = fs.readFileSync(path.join(dir, 'dashboard.html'), 'utf8');
            assert.ok(html.includes('id="tbody-admin-support-teams"'), 'Must have support teams tbody');
            assert.ok(html.includes('id="tbody-admin-categories"'), 'Must have categories tbody');
            assert.ok(html.includes('id="tbody-admin-priorities"'), 'Must have priorities tbody');
            assert.ok(html.includes('id="tbody-admin-lifecycle"'), 'Must have lifecycle tbody');
            assert.ok(html.includes('id="modal-create-team"'), 'Must have create team modal');
            assert.ok(html.includes('id="modal-create-category"'), 'Must have create category modal');
            assert.ok(html.includes('id="modal-create-priority"'), 'Must have create priority modal');
            assert.ok(html.includes('admin-badge'), 'Must feature admin badge styling');
            assert.ok(html.includes('SUPPORT_ADMIN'), 'Must display canonical role title');
        });

        it('should guard routes using initSupportNav with proper admin roles', () => {
            const scriptCode = fs.readFileSync(path.join(dir, 'script.js'), 'utf8');
            assert.ok(scriptCode.includes("initSupportNav(['SUPPORT_ADMIN'"), 'Must guard route with initSupportNav');
            assert.ok(scriptCode.includes('if (!isAuthorized) return;'), 'Must return if not authorized');
        });
    });

    // -------------------------------------------------------------
    // 3. ESCALATION_MANAGER Verification
    // -------------------------------------------------------------
    describe('3. ESCALATION_MANAGER Role UI & API Client', () => {
        const dir = path.join(projectRoot, 'frontend', 'app', 'escalation-manager');

        it('should maintain canonical 4-file structure plus api/script wrappers', () => {
            const files = ['index.html', 'dashboard.html', 'dashboard.css', 'dashboard.js', 'dashboard.api.js', 'api.js', 'script.js'];
            files.forEach(f => {
                assert.ok(fs.existsSync(path.join(dir, f)), `File ${f} must exist in escalation-manager`);
            });
        });

        it('should have zero-mock real Spring Boot backend API integration', () => {
            const apiCode = fs.readFileSync(path.join(dir, 'dashboard.api.js'), 'utf8');
            assert.ok(!apiCode.includes('fallback') && !apiCode.includes('simulate') && !apiCode.includes('mock'),
                'dashboard.api.js must not contain mock or fallback simulations');
            assert.ok(!apiCode.includes('if (!res.ok) return { success: true'),
                'Must have removed fake success fallback on resolveEscalation');
            assert.ok(apiCode.includes('/api/v1/support/tickets/agent'), 'Must call agent queue endpoint');
            assert.ok(apiCode.includes('/api/v1/support/tickets/'), 'Must call tickets endpoints');
            assert.ok(apiCode.includes('/api/v1/support/priority-classification/tickets/'), 'Must call priority classification endpoint');
            assert.ok(apiCode.includes('/api/v1/support/lifecycle/tickets/'), 'Must call lifecycle transitions endpoint');
            assert.ok(apiCode.includes('/api/v1/support/tickets/') && apiCode.includes('/ownership-history'), 'Must call ownership history endpoint');
            assert.ok(apiCode.includes('getEscalatedTickets'), 'Must export getEscalatedTickets');
            assert.ok(apiCode.includes('reassignEscalation'), 'Must export reassignEscalation');
            assert.ok(apiCode.includes('updateEscalationSeverity'), 'Must export updateEscalationSeverity');
            assert.ok(apiCode.includes('resolveEscalation'), 'Must export resolveEscalation');
            assert.ok(apiCode.includes('getEscalationHistory'), 'Must export getEscalationHistory');
            assert.ok(apiCode.includes('getTeamAvailability'), 'Must export getTeamAvailability');
        });

        it('should render escalation matrix, KPI cards, handover/triage modals, and drawer', () => {
            const html = fs.readFileSync(path.join(dir, 'dashboard.html'), 'utf8');
            assert.ok(html.includes('id="table-escalation-tickets-body"'), 'Must have escalation tickets tbody');
            assert.ok(html.includes('id="metric-escalation-total"'), 'Must have total escalation metric');
            assert.ok(html.includes('id="metric-escalation-critical"'), 'Must have critical escalation metric');
            assert.ok(html.includes('id="modal-escalation-reassign"'), 'Must have reassign handover modal');
            assert.ok(html.includes('id="modal-escalation-severity"'), 'Must have severity triage modal');
            assert.ok(html.includes('id="modal-escalation-resolve"'), 'Must have resolve modal');
            assert.ok(html.includes('id="drawer-escalation-inspect"'), 'Must have inspection drawer');
            assert.ok(html.includes('escalation-badge'), 'Must feature escalation badge styling');
            assert.ok(html.includes('ESCALATION_MANAGER'), 'Must display canonical role title');
        });

        it('should guard routes using initSupportNav with proper escalation roles', () => {
            const jsCode = fs.readFileSync(path.join(dir, 'dashboard.js'), 'utf8');
            assert.ok(jsCode.includes("initSupportNav(['ESCALATION_MANAGER'"), 'Must guard route with initSupportNav');
            assert.ok(jsCode.includes('if (!authorized) return;'), 'Must return if not authorized');
        });
    });

    // -------------------------------------------------------------
    // 4. Vanilla Monolith Architecture & Security Constraints
    // -------------------------------------------------------------
    describe('4. Architecture & Security Invariants', () => {
        const dirs = [
            path.join(projectRoot, 'frontend', 'app', 'support-manager'),
            path.join(projectRoot, 'frontend', 'app', 'support-admin'),
            path.join(projectRoot, 'frontend', 'app', 'escalation-manager')
        ];

        it('should adhere strictly to pure Vanilla HTML5/CSS3/ES6 stack without framework CDNs', () => {
            dirs.forEach(d => {
                const html = fs.readFileSync(path.join(d, 'dashboard.html'), 'utf8');
                assert.ok(!html.includes('react.production.min.js'), 'No React CDN');
                assert.ok(!html.includes('vue.global.prod.js'), 'No Vue CDN');
                assert.ok(!html.includes('cdn.tailwindcss.com'), 'No Tailwind CDN');
            });
        });

        it('should correctly escape HTML outputs in table rendering to prevent XSS', () => {
            dirs.forEach(d => {
                const scriptText = (fs.existsSync(path.join(d, 'script.js')) ? fs.readFileSync(path.join(d, 'script.js'), 'utf8') : '') +
                                   (fs.existsSync(path.join(d, 'dashboard.js')) ? fs.readFileSync(path.join(d, 'dashboard.js'), 'utf8') : '');
                assert.ok(scriptText.includes('escapeHtml') || scriptText.includes('replace('),
                    `Role script in ${path.basename(d)} must use HTML escaping helper`);
            });
        });
    });
});
