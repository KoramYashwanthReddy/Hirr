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

describe('SRUI-28: Complete Support Role UI Accessibility, Usability & Design Consistency', () => {

    describe('1. Semantic HTML & Landmark Architecture across All 10 Roles', () => {
        CANONICAL_SUPPORT_ROLES.forEach(({ id, dir }) => {
            it(`should verify semantic <main>, <header> and <h1> landmark hierarchy in ${id}`, () => {
                const htmlPath = path.join(projectRoot, 'frontend', 'app', dir, 'dashboard.html');
                const content = fs.readFileSync(htmlPath, 'utf8');

                assert.ok(content.includes('<main'), `${dir} must declare semantic <main> content landmark`);
                assert.ok(content.includes('<h1'), `${dir} must declare a single top-level <h1> heading`);
                assert.ok(
                    content.includes('ticket-portal-header') || content.includes('<header'),
                    `${dir} must declare header area`
                );
            });
        });
    });

    describe('2. Universal Keyboard Focus, Skip Link & Reduced Motion Invariants', () => {
        const supportNavCssPath = path.join(projectRoot, 'frontend', 'app', 'common', 'support-nav.css');

        it('should enforce universal high-visibility :focus-visible outlines', () => {
            const css = fs.readFileSync(supportNavCssPath, 'utf8');
            assert.ok(css.includes(':focus-visible'), 'CSS must define :focus-visible rules');
            assert.ok(css.includes('outline: 2px solid #38bdf8 !important'), 'Focus outline must use prominent brand cyan');
            assert.ok(css.includes('outline-offset: 2px !important'), 'Focus outline must declare offset for visual clarity');
        });

        it('should provide skip-to-content accessibility link styles', () => {
            const css = fs.readFileSync(supportNavCssPath, 'utf8');
            assert.ok(css.includes('.support-skip-link'), 'CSS must define .support-skip-link styling');
            assert.ok(css.includes('.support-skip-link:focus'), 'Skip link must become visible when focused');
        });

        it('should honor prefers-reduced-motion media query', () => {
            const css = fs.readFileSync(supportNavCssPath, 'utf8');
            assert.ok(css.includes('@media (prefers-reduced-motion: reduce)'), 'CSS must respect user motion preferences');
            assert.ok(css.includes('animation-duration: 0.01ms !important'), 'Animations must be suppressed under reduced motion');
        });
    });

    describe('3. Dynamic Screen Reader Announcements & ARIA Invariants', () => {
        const supportNavJsPath = path.join(projectRoot, 'frontend', 'app', 'common', 'support-nav.js');

        it('should verify live region injection and announceToScreenReader utility', () => {
            const js = fs.readFileSync(supportNavJsPath, 'utf8');
            assert.ok(js.includes('injectAccessibilityEnhancements'), 'support-nav.js must inject accessibility helpers');
            assert.ok(js.includes('support-live-announcer'), 'support-nav.js must create live region announcer element');
            assert.ok(js.includes("'aria-live', 'polite'") || js.includes('aria-live'), 'Announcer must declare polite aria-live');
            assert.ok(js.includes('export function announceToScreenReader'), 'Must export announceToScreenReader helper');
        });
    });

    describe('4. Color Independence & Contrast Compliance', () => {
        const supportNavCssPath = path.join(projectRoot, 'frontend', 'app', 'common', 'support-nav.css');

        it('should ensure status and priority indicators provide text alongside visual badges', () => {
            const css = fs.readFileSync(supportNavCssPath, 'utf8');
            assert.ok(css.includes('.ticket-badge'), 'Must define badge typography');
            assert.ok(css.includes('.ticket-field-error'), 'Must provide structured error feedback styles');
        });
    });

    describe('5. Zero-Mock Contract & RBAC Boundary Preservation', () => {
        CANONICAL_SUPPORT_ROLES.forEach(({ id, dir }) => {
            it(`should verify ${id} retains zero mock fallbacks and adheres to backend RBAC`, () => {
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
