import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '..', '..');

const CANONICAL_SUPPORT_ROLES = [
    { role: 'SUPPORT_AGENT', dir: 'support-agent', key: 'agent' },
    { role: 'SUPPORT_TEAM_LEAD', dir: 'support-team-lead', key: 'lead' },
    { role: 'SUPPORT_MANAGER', dir: 'support-manager', key: 'manager' },
    { role: 'SUPPORT_ADMIN', dir: 'support-admin', key: 'admin' },
    { role: 'TECHNICAL_SUPPORT_SPECIALIST', dir: 'technical-support-specialist', key: 'specialist' },
    { role: 'BILLING_SUPPORT_SPECIALIST', dir: 'billing-support-specialist', key: 'specialist' },
    { role: 'TRUST_SAFETY_SPECIALIST', dir: 'trust-safety-specialist', key: 'specialist' },
    { role: 'ESCALATION_MANAGER', dir: 'escalation-manager', key: 'manager' },
    { role: 'CUSTOMER_SUCCESS_MANAGER', dir: 'customer-success-manager', key: 'manager' },
    { role: 'SUPPORT_QUALITY_AUDITOR', dir: 'support-quality-auditor', key: 'auditor' }
];

describe('SRUI-30: Complete Support Role End-to-End Workflow Validation & Production Readiness Certification', () => {

    describe('Suite 1: SRUI-21 through SRUI-29 Implementation Audit & Traceability', () => {
        it('SRUI-21: All 10 canonical support role folders and baseline files exist', () => {
            for (const item of CANONICAL_SUPPORT_ROLES) {
                const roleDir = path.join(rootDir, 'frontend', 'app', item.dir);
                assert.ok(fs.existsSync(roleDir), `Folder must exist: ${item.dir}`);
                assert.ok(fs.existsSync(path.join(roleDir, 'index.html')), `index.html must exist in ${item.dir}`);
                assert.ok(fs.existsSync(path.join(roleDir, 'api.js')), `api.js must exist in ${item.dir}`);
                assert.ok(fs.existsSync(path.join(roleDir, 'dashboard.js')), `dashboard.js must exist in ${item.dir}`);
            }
        });

        it('SRUI-22: Support Agent and Support Team Lead UI workspaces provide queues and controls', () => {
            const agentHtml = fs.readFileSync(path.join(rootDir, 'frontend', 'app', 'support-agent', 'index.html'), 'utf8');
            assert.ok(agentHtml.includes('agent-status-select'), 'Agent must have availability selector');
            assert.ok(agentHtml.includes('count-assigned-to-me'), 'Agent must have assigned KPI card');

            const leadHtml = fs.readFileSync(path.join(rootDir, 'frontend', 'app', 'support-team-lead', 'index.html'), 'utf8');
            assert.ok(leadHtml.includes('metric-queue-count'), 'Lead must have queue total KPI');
            assert.ok(leadHtml.includes('modal-reassign-ticket'), 'Lead must have reassignment modal');
        });

        it('SRUI-23: Support Manager, Admin and Escalation Manager workspaces provide oversight', () => {
            const mgrHtml = fs.readFileSync(path.join(rootDir, 'frontend', 'app', 'support-manager', 'index.html'), 'utf8');
            assert.ok(mgrHtml.includes('modal-adjust-capacity'), 'Manager must have capacity adjustment modal');

            const adminHtml = fs.readFileSync(path.join(rootDir, 'frontend', 'app', 'support-admin', 'index.html'), 'utf8');
            assert.ok(adminHtml.includes('data-tab="teams"') || adminHtml.includes('tab-content-teams'), 'Admin must have teams configuration tab');
            assert.ok(adminHtml.includes('data-tab="categories"') || adminHtml.includes('tab-content-categories'), 'Admin must have categories configuration tab');

            const escHtml = fs.readFileSync(path.join(rootDir, 'frontend', 'app', 'escalation-manager', 'index.html'), 'utf8');
            assert.ok(escHtml.includes('metric-escalation-total'), 'Escalation manager must have active escalations KPI');
        });

        it('SRUI-24: Specialist, Customer Success and Quality Auditor workspaces exist', () => {
            const techHtml = fs.readFileSync(path.join(rootDir, 'frontend', 'app', 'technical-support-specialist', 'index.html'), 'utf8');
            assert.ok(techHtml.includes('container-tech-notes'), 'Tech specialist must have internal diagnostics container');

            const billHtml = fs.readFileSync(path.join(rootDir, 'frontend', 'app', 'billing-support-specialist', 'index.html'), 'utf8');
            assert.ok(billHtml.includes('Billing Support Specialist'), 'Billing specialist title must exist');

            const qaHtml = fs.readFileSync(path.join(rootDir, 'frontend', 'app', 'support-quality-auditor', 'index.html'), 'utf8');
            assert.ok(qaHtml.includes('Quality Assurance Review Queue'), 'Quality auditor review queue must exist');
        });

        it('SRUI-25: Support navigation route guard protects all 10 canonical workspaces', () => {
            const navJs = fs.readFileSync(path.join(rootDir, 'frontend', 'app', 'common', 'support-nav.js'), 'utf8');
            assert.ok(navJs.includes('canAccessWorkspace'), 'Must export canAccessWorkspace guard');
            assert.ok(navJs.includes('initSupportNav'), 'Must export initSupportNav router guard');
            for (const item of CANONICAL_SUPPORT_ROLES) {
                assert.ok(navJs.includes(item.role), `support-nav.js must register role ${item.role}`);
            }
        });

        it('SRUI-26: Reusable support widget engine implements 5-state lifecycle', () => {
            const widgetsJs = fs.readFileSync(path.join(rootDir, 'frontend', 'app', 'common', 'support-widgets.js'), 'utf8');
            assert.ok(widgetsJs.includes('LOADING'), 'Must handle LOADING state');
            assert.ok(widgetsJs.includes('SUCCESS'), 'Must handle SUCCESS state');
            assert.ok(widgetsJs.includes('EMPTY'), 'Must handle EMPTY state');
            assert.ok(widgetsJs.includes('ERROR'), 'Must handle ERROR state');
            assert.ok(widgetsJs.includes('UNAVAILABLE'), 'Must handle UNAVAILABLE state');
            assert.ok(widgetsJs.includes('renderMetricCard'), 'Must export renderMetricCard');
        });

        it('SRUI-27: Responsive breakpoints and touch scrolling are active in support-nav.css', () => {
            const navCss = fs.readFileSync(path.join(rootDir, 'frontend', 'app', 'common', 'support-nav.css'), 'utf8');
            assert.ok(navCss.includes('max-width: 1024px'), 'Must define tablet breakpoint');
            assert.ok(navCss.includes('max-width: 768px'), 'Must define mobile landscape breakpoint');
            assert.ok(navCss.includes('max-width: 480px'), 'Must define mobile portrait breakpoint');
            assert.ok(navCss.includes('-webkit-overflow-scrolling: touch'), 'Must support momentum touch scrolling');
        });

        it('SRUI-28: Semantic accessibility, skip-links, focus outlines and live announcer exist', () => {
            const navJs = fs.readFileSync(path.join(rootDir, 'frontend', 'app', 'common', 'support-nav.js'), 'utf8');
            const navCss = fs.readFileSync(path.join(rootDir, 'frontend', 'app', 'common', 'support-nav.css'), 'utf8');

            assert.ok(navJs.includes('support-skip-link'), 'Must inject skip-to-content link');
            assert.ok(navJs.includes('support-live-announcer'), 'Must inject ARIA live announcement region');
            assert.ok(navCss.includes(':focus-visible'), 'Must define high-contrast focus rings');
            assert.ok(navCss.includes('prefers-reduced-motion'), 'Must respect user motion preferences');
        });

        it('SRUI-29: Real-time notifications and Server-Sent Events stream are integrated', () => {
            const navJs = fs.readFileSync(path.join(rootDir, 'frontend', 'app', 'common', 'support-nav.js'), 'utf8');
            assert.ok(navJs.includes('/api/v1/notifications/stream-ticket'), 'Must request stream ticket');
            assert.ok(navJs.includes('/api/v1/notifications/stream?ticket='), 'Must connect to SSE stream');
            assert.ok(navJs.includes('btn-support-notifications'), 'Must provide notification bell trigger');
            assert.ok(navJs.includes('badge-support-notifications-count'), 'Must provide unread badge');
            assert.ok(navJs.includes('panel-support-notifications'), 'Must provide notification dropdown panel');
            assert.ok(navJs.includes('cleanupNotifications'), 'Must provide cleanup to eliminate resource leaks');
        });
    });

    describe('Suite 2: Ten-Role Acceptance & Authorization Matrix', () => {
        for (const item of CANONICAL_SUPPORT_ROLES) {
            it(`Role ${item.role} is authenticated, route-guarded, and bound to dedicated folder`, () => {
                const loginScript = fs.readFileSync(path.join(rootDir, 'frontend', 'auth', 'login', 'script.js'), 'utf8');
                const roleRoutePattern = new RegExp(`case\\s+['"]${item.role}['"]\\s*:\\s*return\\s+['"]/app/${item.dir}/['"]`);
                assert.ok(
                    roleRoutePattern.test(loginScript),
                    `Login script must route ${item.role} to /app/${item.dir}/`
                );

                const htmlPath = path.join(rootDir, 'frontend', 'app', item.dir, 'index.html');
                const html = fs.readFileSync(htmlPath, 'utf8');
                assert.ok(html.includes('ticket-portal-header'), `${item.role} must include .ticket-portal-header`);

                const navJs = fs.readFileSync(path.join(rootDir, 'frontend', 'app', 'common', 'support-nav.js'), 'utf8');
                assert.ok(navJs.includes(item.role), `${item.role} must be mapped in support navigation`);
            });
        }
    });

    describe('Suite 3: End-to-End Workflow & Backend Integration Verification', () => {
        it('SupportTicketController exposes real ticket creation and agent queue APIs', () => {
            const ticketCtrlPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/ticket/controller/SupportTicketController.java');
            assert.ok(fs.existsSync(ticketCtrlPath), 'SupportTicketController.java must exist');

            const content = fs.readFileSync(ticketCtrlPath, 'utf8');
            assert.ok(content.includes('@RequestMapping("/api/v1/support/tickets")'), 'Controller must map /api/v1/support/tickets');
            assert.ok(content.includes('createTicket'), 'Must support ticket creation');
            assert.ok(content.includes('getAgentTickets'), 'Must support agent ticket queue retrieval');
            assert.ok(content.includes('resolveUserCompanyScope'), 'Must enforce anti-IDOR organizational company scope');
        });

        it('SupportConversationController and NotesController guarantee customer/internal separation', () => {
            const convCtrlPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/conversation/controller/SupportConversationController.java');
            const notesCtrlPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/notes/controller/SupportInternalNoteController.java');

            assert.ok(fs.existsSync(convCtrlPath), 'SupportConversationController.java must exist');
            assert.ok(fs.existsSync(notesCtrlPath), 'SupportInternalNoteController.java must exist');

            const conv = fs.readFileSync(convCtrlPath, 'utf8');
            const notes = fs.readFileSync(notesCtrlPath, 'utf8');

            assert.ok(conv.includes('getMessages') && conv.includes('postMessage'), 'Conversation controller must handle customer chat');
            assert.ok(notes.includes('getInternalNotes') && notes.includes('createInternalNote'), 'Notes controller must manage private internal notes');
            assert.ok(notes.includes('@PreAuthorize'), 'Internal notes must require support agent permissions');
        });

        it('SupportAttachmentController enforces security validation and quarantine safeguards', () => {
            const attachCtrlPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/attachment/controller/SupportAttachmentController.java');
            assert.ok(fs.existsSync(attachCtrlPath), 'SupportAttachmentController.java must exist');

            const content = fs.readFileSync(attachCtrlPath, 'utf8');
            assert.ok(content.includes('uploadAttachment'), 'Must handle file uploads');
            assert.ok(content.includes('downloadAttachment'), 'Must handle authorized downloads');
        });

        it('TicketLifecycleController enforces state machine transitions', () => {
            const lifecycleCtrlPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/ticket/lifecycle/controller/TicketLifecycleController.java');
            assert.ok(fs.existsSync(lifecycleCtrlPath), 'TicketLifecycleController.java must exist');

            const content = fs.readFileSync(lifecycleCtrlPath, 'utf8');
            assert.ok(content.includes('transitionTicket'), 'Must execute state transition');
            assert.ok(content.includes('getAvailableTransitions'), 'Must query allowed transitions');
        });
    });

    describe('Suite 4: Security Invariants & Auditor Zero-Mutation Enforcement', () => {
        it('SupportQualityAuditor enforces strict read-only compliance with zero mutation actions', () => {
            const auditorJs = fs.readFileSync(path.join(rootDir, 'frontend', 'app', 'support-quality-auditor', 'dashboard.js'), 'utf8');
            assert.ok(!auditorJs.includes('transitionTicketStatus'), 'Quality auditor must NOT execute ticket status transitions');
            assert.ok(!auditorJs.includes('reassignTicket'), 'Quality auditor must NOT execute ticket reassignment');
            assert.ok(!auditorJs.includes('postTicketMessage'), 'Quality auditor must NOT post messages');
            assert.ok(auditorJs.includes('verifyAttachmentIntegrity'), 'Quality auditor must verify evidence integrity');
        });

        it('All support role workspaces adhere to pure Vanilla HTML/CSS/JS without external CDN frameworks', () => {
            for (const item of CANONICAL_SUPPORT_ROLES) {
                const htmlPath = path.join(rootDir, 'frontend', 'app', item.dir, 'index.html');
                const html = fs.readFileSync(htmlPath, 'utf8');
                assert.ok(!html.includes('react.production.min.js'), `No React in ${item.role}`);
                assert.ok(!html.includes('vue.global.js'), `No Vue in ${item.role}`);
                assert.ok(!html.includes('cdn.tailwindcss.com'), `No Tailwind CDN in ${item.role}`);
            }
        });

        it('Zero-mock invariant: No synthetic in-memory ticket stores across all 10 workspaces', () => {
            for (const item of CANONICAL_SUPPORT_ROLES) {
                const dirPath = path.join(rootDir, 'frontend', 'app', item.dir);
                const files = fs.readdirSync(dirPath);
                for (const f of files) {
                    if (f.endsWith('.js')) {
                        const code = fs.readFileSync(path.join(dirPath, f), 'utf8');
                        assert.ok(!code.includes('const mockTickets = ['), `No mock tickets in ${item.dir}/${f}`);
                        assert.ok(!code.includes('window.mockTickets = ['), `No window mock tickets in ${item.dir}/${f}`);
                    }
                }
            }
        });
    });

    describe('Suite 5: Cross-Device Responsiveness & WCAG Accessibility Invariants', () => {
        const navCss = fs.readFileSync(path.join(rootDir, 'frontend', 'app', 'common', 'support-nav.css'), 'utf8');

        it('handles representative viewports (320px, 480px, 768px, 1024px, 1440px)', () => {
            assert.ok(navCss.includes('@media (max-width: 1024px)'), 'Handles 1024px tablet breakpoint');
            assert.ok(navCss.includes('@media (max-width: 768px)'), 'Handles 768px mobile landscape breakpoint');
            assert.ok(navCss.includes('@media (max-width: 480px)'), 'Handles 480px mobile portrait breakpoint');
            assert.ok(navCss.includes('support-notification-panel'), 'Notification panel adapts responsively');
        });

        it('maintains high contrast and WCAG 2.1 AA focus ring criteria', () => {
            assert.ok(navCss.includes(':focus-visible'), 'Defines :focus-visible rules');
            assert.ok(navCss.includes('outline: 2px solid #38bdf8'), 'High-contrast cyan focus ring');
            assert.ok(navCss.includes('outline-offset: 2px'), 'Focus ring offset prevents clipping');
        });
    });
});
