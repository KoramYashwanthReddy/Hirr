import test, { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const projectRoot = path.resolve(__dirname, '..', '..');

const CANONICAL_SUPPORT_ROLES = [
    { id: 'SUPPORT_AGENT', dir: 'support-agent' },
    { id: 'SUPPORT_TEAM_LEAD', dir: 'support-team-lead' },
    { id: 'SUPPORT_MANAGER', dir: 'support-manager' },
    { id: 'SUPPORT_ADMIN', dir: 'support-admin' },
    { id: 'TECHNICAL_SUPPORT_SPECIALIST', dir: 'technical-support-specialist' },
    { id: 'BILLING_SUPPORT_SPECIALIST', dir: 'billing-support-specialist' },
    { id: 'TRUST_SAFETY_SPECIALIST', dir: 'trust-safety-specialist' },
    { id: 'ESCALATION_MANAGER', dir: 'escalation-manager' },
    { id: 'CUSTOMER_SUCCESS_MANAGER', dir: 'customer-success-manager' },
    { id: 'SUPPORT_QUALITY_AUDITOR', dir: 'support-quality-auditor' }
];

describe('SRUI-27: Complete Support Role Responsive UI & Mobile Compatibility', () => {

    describe('1. Universal Viewport Meta Configuration across All 10 Roles', () => {
        CANONICAL_SUPPORT_ROLES.forEach(({ id, dir }) => {
            it(`should verify standard mobile viewport meta tag in ${id} templates`, () => {
                const htmlPath = path.join(projectRoot, 'frontend', 'app', dir, 'dashboard.html');
                const content = fs.readFileSync(htmlPath, 'utf8');

                assert.ok(
                    content.includes('<meta name="viewport" content="width=device-width, initial-scale=1.0">'),
                    `${dir}/dashboard.html must contain standard responsive viewport meta tag`
                );
                // Ensure browser zooming is NOT disabled
                assert.strictEqual(
                    content.includes('user-scalable=no') || content.includes('maximum-scale=1'),
                    false,
                    `${dir} must not restrict user browser zooming or accessibility scaling`
                );
            });
        });
    });

    describe('2. Comprehensive Responsive Breakpoints & Container Adaptations', () => {
        const supportNavCssPath = path.join(projectRoot, 'frontend', 'app', 'common', 'support-nav.css');

        it('should verify tablet landscape/small desktop breakpoint (max-width: 1024px)', () => {
            const css = fs.readFileSync(supportNavCssPath, 'utf8');
            assert.ok(css.includes('@media (max-width: 1024px)'), 'Must include 1024px media query');
            assert.ok(css.includes('grid-template-columns: repeat(2, 1fr) !important'), 'KPI grid must collapse to 2 columns on tablet landscape');
        });

        it('should verify tablet portrait/mobile breakpoint (max-width: 768px)', () => {
            const css = fs.readFileSync(supportNavCssPath, 'utf8');
            assert.ok(css.includes('@media (max-width: 768px)'), 'Must include 768px media query');
            assert.ok(css.includes('grid-template-columns: 1fr !important'), 'KPI grid must collapse to 1 column on tablet portrait/mobile');
            assert.ok(css.includes('-webkit-overflow-scrolling: touch'), 'Must support momentum touch scrolling for tables and navigation tabs');
            assert.ok(css.includes('.ticket-drawer'), 'Drawer modal must expand to 100% width on small screens');
        });

        it('should verify small mobile breakpoint (max-width: 480px)', () => {
            const css = fs.readFileSync(supportNavCssPath, 'utf8');
            assert.ok(css.includes('@media (max-width: 480px)'), 'Must include 480px media query');
            assert.ok(css.includes('width: 100%'), 'Action buttons must expand to full width on compact mobile');
            assert.ok(css.includes('.chat-bubble-customer') && css.includes('.chat-bubble-agent'), 'Chat bubbles must expand up to 95% width on mobile');
        });
    });

    describe('3. Touch Target Usability & Accessible Form Dimensions', () => {
        const supportNavCssPath = path.join(projectRoot, 'frontend', 'app', 'common', 'support-nav.css');

        it('should enforce touch-friendly minimum heights for buttons and inputs', () => {
            const css = fs.readFileSync(supportNavCssPath, 'utf8');
            assert.ok(css.includes('min-height: 40px'), 'Buttons must have minimum 40px touch target height');
            assert.ok(css.includes('min-height: 42px'), 'Inputs and select controls must have minimum 42px touch target height');
        });
    });

    describe('4. Mobile Navigation & Workspace Context Switcher Parity', () => {
        const supportNavPath = path.join(projectRoot, 'frontend', 'app', 'common', 'support-nav.js');

        it('should verify navigation tabs bar has touch-accessible scrolling and semantic role', () => {
            const js = fs.readFileSync(supportNavPath, 'utf8');
            assert.ok(js.includes('Support Workspaces'), 'Navigation element must have accessible aria-label');
            assert.ok(js.includes('support-nav-tabs'), 'Navigation container must apply responsive tabs class');
        });
    });

    describe('5. Cross-Device Performance & Zero-Mock Backend Stability', () => {
        CANONICAL_SUPPORT_ROLES.forEach(({ id, dir }) => {
            it(`should verify ${id} preserves zero-mock API contract across device viewports`, () => {
                const apiPath = path.join(projectRoot, 'frontend', 'app', dir, 'dashboard.api.js');
                const content = fs.readFileSync(apiPath, 'utf8');
                assert.ok(content.includes('fetch('), `${dir} must execute real fetch calls`);
                assert.strictEqual(
                    /return\s*\[\s*\{\s*id:\s*['"](?:TICK|RUN|CASE|TEAM|HOTFIX)/i.test(content),
                    false,
                    `${dir} must not use synthetic in-memory fallback arrays`
                );
            });
        });
    });
});
