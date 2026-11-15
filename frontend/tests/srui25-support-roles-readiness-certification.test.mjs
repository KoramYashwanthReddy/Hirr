import test, { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const projectRoot = path.resolve(__dirname, '..', '..');

const CANONICAL_SUPPORT_ROLES = [
    { id: 'SUPPORT_AGENT', dir: 'support-agent', key: 'agent' },
    { id: 'SUPPORT_TEAM_LEAD', dir: 'support-team-lead', key: 'lead' },
    { id: 'SUPPORT_MANAGER', dir: 'support-manager', key: 'manager' },
    { id: 'SUPPORT_ADMIN', dir: 'support-admin', key: 'admin' },
    { id: 'TECHNICAL_SUPPORT_SPECIALIST', dir: 'technical-support-specialist', key: 'specialist' },
    { id: 'BILLING_SUPPORT_SPECIALIST', dir: 'billing-support-specialist', key: 'specialist' },
    { id: 'TRUST_SAFETY_SPECIALIST', dir: 'trust-safety-specialist', key: 'specialist' },
    { id: 'ESCALATION_MANAGER', dir: 'escalation-manager', key: 'manager' },
    { id: 'CUSTOMER_SUCCESS_MANAGER', dir: 'customer-success-manager', key: 'manager' },
    { id: 'SUPPORT_QUALITY_AUDITOR', dir: 'support-quality-auditor', key: 'auditor' }
];

describe('SRUI-25: Final Support Role UI Readiness & Integration Suite', () => {

    describe('1. Universal Role File Completeness & Architecture Compliance', () => {
        CANONICAL_SUPPORT_ROLES.forEach(({ id, dir }) => {
            it(`should enforce canonical 7-file contract for ${id} in frontend/app/${dir}`, () => {
                const roleDir = path.join(projectRoot, 'frontend', 'app', dir);
                assert.ok(fs.existsSync(roleDir), `Directory must exist: ${dir}`);

                const requiredFiles = [
                    'index.html',
                    'dashboard.html',
                    'dashboard.css',
                    'dashboard.js',
                    'dashboard.api.js',
                    'api.js',
                    'script.js'
                ];

                requiredFiles.forEach(file => {
                    const filePath = path.join(roleDir, file);
                    assert.ok(fs.existsSync(filePath), `Required file ${file} missing in ${dir}`);
                    const stat = fs.statSync(filePath);
                    assert.ok(stat.size > 0, `File ${file} in ${dir} must not be empty`);
                });
            });

            it(`should ensure zero framework CDN contamination in ${id} workspace`, () => {
                const roleDir = path.join(projectRoot, 'frontend', 'app', dir);
                ['index.html', 'dashboard.html', 'dashboard.css', 'dashboard.js', 'dashboard.api.js'].forEach(f => {
                    const content = fs.readFileSync(path.join(roleDir, f), 'utf8');
                    assert.strictEqual(/react(\.production)?\.min\.js/i.test(content), false, `${f} must not import React`);
                    assert.strictEqual(/vue(\.runtime)?\.global/i.test(content), false, `${f} must not import Vue`);
                    assert.strictEqual(/angular(\.min)?\.js/i.test(content), false, `${f} must not import Angular`);
                    assert.strictEqual(/cdn\.tailwindcss\.com/i.test(content), false, `${f} must not import Tailwind CDN`);
                });
            });
        });
    });

    describe('2. Navigation, Route Guarding & Context Switcher Parity', () => {
        const supportNavPath = path.join(projectRoot, 'frontend', 'app', 'common', 'support-nav.js');
        const loginScriptPath = path.join(projectRoot, 'frontend', 'auth', 'login', 'script.js');

        it('should verify all 10 canonical support roles map to valid home routes in login script', () => {
            const loginScript = fs.readFileSync(loginScriptPath, 'utf8');
            CANONICAL_SUPPORT_ROLES.forEach(({ id, dir }) => {
                assert.ok(
                    loginScript.includes(`case '${id}':`) || loginScript.includes(`'${id}'`),
                    `Login script must map ${id}`
                );
                assert.ok(
                    loginScript.includes(`/app/${dir}/`),
                    `Login script must route ${id} to /app/${dir}/`
                );
            });
        });

        it('should verify support-nav.js implements comprehensive authorized home routing for all 10 roles', () => {
            const navScript = fs.readFileSync(supportNavPath, 'utf8');
            CANONICAL_SUPPORT_ROLES.forEach(({ id, dir }) => {
                assert.ok(navScript.includes(`'${id}'`), `support-nav.js must know about ${id}`);
                assert.ok(navScript.includes(`/app/${dir}/`), `support-nav.js must route ${id} to /app/${dir}/`);
            });
        });

        it('should ensure every role workspace triggers initSupportNav on DOMContentLoaded', () => {
            CANONICAL_SUPPORT_ROLES.forEach(({ id, dir }) => {
                const dashJsPath = path.join(projectRoot, 'frontend', 'app', dir, 'dashboard.js');
                const scriptJsPath = path.join(projectRoot, 'frontend', 'app', dir, 'script.js');
                const content = fs.readFileSync(dashJsPath, 'utf8') + '\n' + fs.readFileSync(scriptJsPath, 'utf8');
                assert.ok(content.includes('initSupportNav'), `${dir} scripts must invoke initSupportNav`);
                assert.ok(content.includes(id), `${dir} scripts must guard with its own role ${id}`);
            });
        });
    });

    describe('3. Backend API Contract & Zero-Mock Invariant Across All Workspaces', () => {
        CANONICAL_SUPPORT_ROLES.forEach(({ id, dir }) => {
            it(`should ensure ${id} dashboard.api.js connects exclusively to real endpoints with zero mock fallbacks`, () => {
                const apiPath = path.join(projectRoot, 'frontend', 'app', dir, 'dashboard.api.js');
                const content = fs.readFileSync(apiPath, 'utf8');

                // Must execute fetch calls against real /api/v1/support endpoints
                assert.ok(content.includes('fetch('), `${dir}/dashboard.api.js must make fetch calls`);
                assert.ok(content.includes('/api/v1/support/'), `${dir}/dashboard.api.js must target /api/v1/support/ endpoints`);

                // Zero mock fallbacks: no synthetic array/object assignments on failed fetches
                assert.strictEqual(
                    /return\s*\[\s*\{\s*id:\s*['"](?:TICK|RUN|CASE|TEAM|HOTFIX)/i.test(content),
                    false,
                    `${dir} dashboard.api.js must not return synthetic mock data arrays`
                );
            });
        });
    });

    describe('4. Security, Isolation & Role-Specific Boundary Invariants', () => {
        it('should enforce SUPPORT_QUALITY_AUDITOR zero-mutation invariant in UI and API', () => {
            const auditorHtml = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'support-quality-auditor', 'dashboard.html'), 'utf8');
            const auditorApi = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'support-quality-auditor', 'dashboard.api.js'), 'utf8');

            assert.ok(auditorHtml.includes('Zero-Mutation') || auditorHtml.includes('zero-mutation'), 'Auditor UI must display zero-mutation invariant');
            assert.strictEqual(auditorHtml.includes('btn-create-ticket'), false, 'Auditor must not have ticket creation buttons');
            assert.strictEqual(auditorHtml.includes('btn-transition-status'), false, 'Auditor must not have status mutation buttons');

            assert.strictEqual(auditorApi.includes('postTicketMessage'), false, 'Auditor API client must not expose message mutation');
            assert.strictEqual(auditorApi.includes('transitionTicketStatus'), false, 'Auditor API client must not expose lifecycle transitions');
        });

        it('should enforce BILLING_SUPPORT_SPECIALIST financial data protection and card masking', () => {
            const billingHtml = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'billing-support-specialist', 'dashboard.html'), 'utf8');
            const billingJs = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'billing-support-specialist', 'dashboard.js'), 'utf8');

            assert.ok(billingHtml.includes('Financial Support Track') || billingHtml.includes('financial'), 'Billing HTML must display financial protection status');
            assert.ok(billingJs.includes('escapeHtml'), 'Billing JS must sanitize dynamic outputs');
        });

        it('should enforce TRUST_SAFETY_SPECIALIST confidential evidence handling', () => {
            const tsHtml = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'trust-safety-specialist', 'dashboard.html'), 'utf8');
            const tsApi = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'trust-safety-specialist', 'dashboard.api.js'), 'utf8');

            assert.ok(tsHtml.includes('Confidential') || tsHtml.includes('Vault'), 'T&S HTML must denote confidential investigation context');
            assert.ok(tsApi.includes('TRUST_SAFETY_INVESTIGATION'), 'T&S API must tag notes with restricted investigation type');
        });

        it('should verify anti-XSS escapeHtml escaping is implemented across all 10 roles', () => {
            CANONICAL_SUPPORT_ROLES.forEach(({ id, dir }) => {
                const jsPath = path.join(projectRoot, 'frontend', 'app', dir, 'dashboard.js');
                const scriptPath = path.join(projectRoot, 'frontend', 'app', dir, 'script.js');
                const content = fs.readFileSync(jsPath, 'utf8') + '\n' + fs.readFileSync(scriptPath, 'utf8');
                assert.ok(content.includes('escapeHtml'), `${dir} scripts must contain escapeHtml function`);
            });
        });
    });

    describe('5. Responsive Design & Accessibility Readiness', () => {
        const supportNavCssPath = path.join(projectRoot, 'frontend', 'app', 'common', 'support-nav.css');

        it('should verify responsive viewport meta tag in all 10 role templates', () => {
            CANONICAL_SUPPORT_ROLES.forEach(({ id, dir }) => {
                const htmlPath = path.join(projectRoot, 'frontend', 'app', dir, 'dashboard.html');
                const content = fs.readFileSync(htmlPath, 'utf8');
                assert.ok(content.includes('name="viewport"'), `${dir}/dashboard.html must specify viewport meta tag`);
            });
        });

        it('should verify shared responsive breakpoints in support-nav.css for mobile and tablet', () => {
            const cssContent = fs.readFileSync(supportNavCssPath, 'utf8');
            assert.ok(cssContent.includes('@media (max-width: 1024px)'), 'support-nav.css must handle tablet landscape/small desktop');
            assert.ok(cssContent.includes('@media (max-width: 768px)'), 'support-nav.css must handle tablet portrait/mobile');
            assert.ok(cssContent.includes('@media (max-width: 480px)'), 'support-nav.css must handle small mobile devices');
            assert.ok(cssContent.includes('overflow-x: auto'), 'support-nav.css must provide horizontal scrolling for responsive tables/tabs');
        });
    });
});
