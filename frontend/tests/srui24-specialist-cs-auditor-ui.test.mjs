// SRUI-24: Technical, Billing, Trust & Safety, Customer Success & Quality Auditor UI Verification
import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const projectRoot = path.resolve(__dirname, '..', '..');

describe('SRUI-24: Specialist, Customer Success & Quality Auditor UI Integration', () => {

    // -------------------------------------------------------------
    // 1. TECHNICAL_SUPPORT_SPECIALIST
    // -------------------------------------------------------------
    describe('1. TECHNICAL_SUPPORT_SPECIALIST Role UI & API Client', () => {
        const dir = path.join(projectRoot, 'frontend', 'app', 'technical-support-specialist');

        it('should maintain canonical 4-file structure plus api/script wrappers', () => {
            const files = ['index.html', 'dashboard.html', 'dashboard.css', 'dashboard.js', 'dashboard.api.js', 'api.js', 'script.js'];
            files.forEach(f => {
                assert.ok(fs.existsSync(path.join(dir, f)), `File ${f} must exist in technical-support-specialist`);
            });
        });

        it('should have zero-mock real Spring Boot backend API integration', () => {
            const apiCode = fs.readFileSync(path.join(dir, 'dashboard.api.js'), 'utf8');
            assert.ok(!apiCode.includes('fallback') && !apiCode.includes('simulate') && !apiCode.includes('mock'),
                'dashboard.api.js must not contain mock or fallback simulations');
            assert.ok(!apiCode.includes('action: \'HOTFIX_APPLY\''),
                'Must not fabricate hotfix responses');
            assert.ok(!apiCode.includes('networkStatus: \'ACTIVE\''),
                'Must not fabricate system telemetry diagnostics');
            assert.ok(apiCode.includes('/api/v1/support/tickets/agent'), 'Must call agent tickets endpoint');
            assert.ok(apiCode.includes('/api/v1/support/tickets/'), 'Must call tickets endpoints');
            assert.ok(apiCode.includes('/api/v1/support/lifecycle/tickets/'), 'Must call lifecycle transitions endpoint');
            assert.ok(apiCode.includes('getTechnicalTickets'), 'Must export getTechnicalTickets');
            assert.ok(apiCode.includes('postInternalTechnicalNote'), 'Must export postInternalTechnicalNote');
            assert.ok(apiCode.includes('transitionTicketStatus'), 'Must export transitionTicketStatus');
        });

        it('should render investigation queue table, KPI cards, note/transition modals, and drawer', () => {
            const html = fs.readFileSync(path.join(dir, 'dashboard.html'), 'utf8');
            assert.ok(html.includes('id="table-tech-tickets-body"'), 'Must have technical tickets tbody');
            assert.ok(html.includes('id="metric-tech-total"'), 'Must have total technical cases metric');
            assert.ok(html.includes('id="modal-tech-note"'), 'Must have note modal');
            assert.ok(html.includes('id="modal-tech-transition"'), 'Must have transition modal');
            assert.ok(html.includes('id="drawer-tech-inspect"'), 'Must have inspect drawer');
            assert.ok(html.includes('tech-badge'), 'Must feature tech badge styling');
            assert.ok(html.includes('TECHNICAL_SUPPORT_SPECIALIST'), 'Must display canonical role title');
        });

        it('should guard routes using initSupportNav with proper specialist roles', () => {
            const jsCode = fs.readFileSync(path.join(dir, 'dashboard.js'), 'utf8');
            assert.ok(jsCode.includes("initSupportNav(["), 'Must guard route with initSupportNav');
            assert.ok(jsCode.includes('TECHNICAL_SUPPORT_SPECIALIST'), 'Must include role in authorized list');
            assert.ok(jsCode.includes('if (!authorized) return;'), 'Must return if not authorized');
        });
    });

    // -------------------------------------------------------------
    // 2. BILLING_SUPPORT_SPECIALIST
    // -------------------------------------------------------------
    describe('2. BILLING_SUPPORT_SPECIALIST Role UI & API Client', () => {
        const dir = path.join(projectRoot, 'frontend', 'app', 'billing-support-specialist');

        it('should maintain canonical 4-file structure plus api/script wrappers', () => {
            const files = ['index.html', 'dashboard.html', 'dashboard.css', 'dashboard.js', 'dashboard.api.js', 'api.js', 'script.js'];
            files.forEach(f => {
                assert.ok(fs.existsSync(path.join(dir, f)), `File ${f} must exist in billing-support-specialist`);
            });
        });

        it('should have zero-mock real Spring Boot backend API integration and financial safeguards', () => {
            const apiCode = fs.readFileSync(path.join(dir, 'dashboard.api.js'), 'utf8');
            assert.ok(!apiCode.includes('fallback') && !apiCode.includes('simulate') && !apiCode.includes('mock'),
                'dashboard.api.js must not contain mock or fallback simulations');
            assert.ok(!apiCode.includes('status: \'RECONCILED\''),
                'Must not fabricate subscription reconciliation response');
            assert.ok(apiCode.includes('/api/v1/support/tickets/agent'), 'Must call agent tickets endpoint');
            assert.ok(apiCode.includes('/api/v1/support/lifecycle/tickets/'), 'Must call lifecycle transitions endpoint');
            assert.ok(apiCode.includes('getBillingTickets'), 'Must export getBillingTickets');
            assert.ok(apiCode.includes('postInternalBillingNote'), 'Must export postInternalBillingNote');
            assert.ok(apiCode.includes('transitionTicketStatus'), 'Must export transitionTicketStatus');
        });

        it('should render billing queue table, KPI cards, note/transition modals, and drawer', () => {
            const html = fs.readFileSync(path.join(dir, 'dashboard.html'), 'utf8');
            assert.ok(html.includes('id="table-billing-tickets-body"'), 'Must have billing tickets tbody');
            assert.ok(html.includes('id="metric-billing-total"'), 'Must have total billing metric');
            assert.ok(html.includes('id="modal-billing-note"'), 'Must have billing note modal');
            assert.ok(html.includes('id="modal-billing-transition"'), 'Must have billing transition modal');
            assert.ok(html.includes('id="drawer-billing-inspect"'), 'Must have billing inspect drawer');
            assert.ok(html.includes('billing-badge'), 'Must feature billing badge styling');
            assert.ok(html.includes('BILLING_SUPPORT_SPECIALIST'), 'Must display canonical role title');
        });

        it('should guard routes using initSupportNav with proper billing roles', () => {
            const jsCode = fs.readFileSync(path.join(dir, 'dashboard.js'), 'utf8');
            assert.ok(jsCode.includes("initSupportNav(["), 'Must guard route with initSupportNav');
            assert.ok(jsCode.includes('BILLING_SUPPORT_SPECIALIST'), 'Must include role in authorized list');
            assert.ok(jsCode.includes('if (!authorized) return;'), 'Must return if not authorized');
        });
    });

    // -------------------------------------------------------------
    // 3. TRUST_SAFETY_SPECIALIST
    // -------------------------------------------------------------
    describe('3. TRUST_SAFETY_SPECIALIST Role UI & API Client', () => {
        const dir = path.join(projectRoot, 'frontend', 'app', 'trust-safety-specialist');

        it('should maintain canonical 4-file structure plus api/script wrappers', () => {
            const files = ['index.html', 'dashboard.html', 'dashboard.css', 'dashboard.js', 'dashboard.api.js', 'api.js', 'script.js'];
            files.forEach(f => {
                assert.ok(fs.existsSync(path.join(dir, f)), `File ${f} must exist in trust-safety-specialist`);
            });
        });

        it('should have zero-mock real Spring Boot backend API integration and confidentiality safeguards', () => {
            const apiCode = fs.readFileSync(path.join(dir, 'dashboard.api.js'), 'utf8');
            assert.ok(!apiCode.includes('fallback') && !apiCode.includes('simulate') && !apiCode.includes('mock'),
                'dashboard.api.js must not contain mock or fallback simulations');
            assert.ok(!apiCode.includes('safetyScore: 98'),
                'Must not fabricate safety audit score');
            assert.ok(apiCode.includes('/api/v1/support/tickets/agent'), 'Must call agent tickets endpoint');
            assert.ok(apiCode.includes('/api/v1/support/priority-classification/tickets/'), 'Must call priority classification endpoint');
            assert.ok(apiCode.includes('getTrustTickets'), 'Must export getTrustTickets');
            assert.ok(apiCode.includes('postInternalTrustNote'), 'Must export postInternalTrustNote');
            assert.ok(apiCode.includes('updateTrustClassification'), 'Must export updateTrustClassification');
            assert.ok(apiCode.includes('transitionTicketStatus'), 'Must export transitionTicketStatus');
        });

        it('should render confidential T&S queue table, KPI cards, note/transition modals, and drawer', () => {
            const html = fs.readFileSync(path.join(dir, 'dashboard.html'), 'utf8');
            assert.ok(html.includes('id="table-trust-tickets-body"'), 'Must have trust tickets tbody');
            assert.ok(html.includes('id="metric-trust-total"'), 'Must have total trust cases metric');
            assert.ok(html.includes('id="modal-trust-note"'), 'Must have trust note modal');
            assert.ok(html.includes('id="modal-trust-transition"'), 'Must have trust transition modal');
            assert.ok(html.includes('id="drawer-trust-inspect"'), 'Must have trust inspect drawer');
            assert.ok(html.includes('trust-badge'), 'Must feature trust badge styling');
            assert.ok(html.includes('TRUST_SAFETY_SPECIALIST'), 'Must display canonical role title');
        });

        it('should guard routes using initSupportNav with proper trust & safety roles', () => {
            const jsCode = fs.readFileSync(path.join(dir, 'dashboard.js'), 'utf8');
            assert.ok(jsCode.includes("initSupportNav(["), 'Must guard route with initSupportNav');
            assert.ok(jsCode.includes('TRUST_SAFETY_SPECIALIST'), 'Must include role in authorized list');
            assert.ok(jsCode.includes('if (!authorized) return;'), 'Must return if not authorized');
        });
    });

    // -------------------------------------------------------------
    // 4. CUSTOMER_SUCCESS_MANAGER
    // -------------------------------------------------------------
    describe('4. CUSTOMER_SUCCESS_MANAGER Role UI & API Client', () => {
        const dir = path.join(projectRoot, 'frontend', 'app', 'customer-success-manager');

        it('should maintain canonical 4-file structure plus api/script wrappers', () => {
            const files = ['index.html', 'dashboard.html', 'dashboard.css', 'dashboard.js', 'dashboard.api.js', 'api.js', 'script.js'];
            files.forEach(f => {
                assert.ok(fs.existsSync(path.join(dir, f)), `File ${f} must exist in customer-success-manager`);
            });
        });

        it('should have zero-mock real Spring Boot backend API integration', () => {
            const apiCode = fs.readFileSync(path.join(dir, 'dashboard.api.js'), 'utf8');
            assert.ok(!apiCode.includes('fallback') && !apiCode.includes('simulate') && !apiCode.includes('mock'),
                'dashboard.api.js must not contain mock or fallback simulations');
            assert.ok(!apiCode.includes('recordHealthCheck(companyId, status) {'),
                'Must not fabricate health check in memory');
            assert.ok(apiCode.includes('/api/v1/support/tickets/agent'), 'Must call agent tickets endpoint');
            assert.ok(apiCode.includes('/api/v1/support/tickets/'), 'Must call ticket endpoints');
            assert.ok(apiCode.includes('getAccountsOverview'), 'Must export getAccountsOverview');
            assert.ok(apiCode.includes('postSuccessNote'), 'Must export postSuccessNote');
            assert.ok(apiCode.includes('postCustomerFollowUp'), 'Must export postCustomerFollowUp');
        });

        it('should render customer overview table, KPI cards, follow-up modals, and drawer', () => {
            const html = fs.readFileSync(path.join(dir, 'dashboard.html'), 'utf8');
            assert.ok(html.includes('id="table-cs-tickets-body"'), 'Must have CS tickets tbody');
            assert.ok(html.includes('id="metric-cs-total"'), 'Must have total accounts metric');
            assert.ok(html.includes('id="modal-cs-note"'), 'Must have CS note modal');
            assert.ok(html.includes('id="modal-cs-message"'), 'Must have CS message modal');
            assert.ok(html.includes('id="drawer-cs-inspect"'), 'Must have CS inspect drawer');
            assert.ok(html.includes('cs-badge'), 'Must feature CS badge styling');
            assert.ok(html.includes('CUSTOMER_SUCCESS_MANAGER'), 'Must display canonical role title');
        });

        it('should guard routes using initSupportNav with proper CS manager roles', () => {
            const jsCode = fs.readFileSync(path.join(dir, 'dashboard.js'), 'utf8');
            assert.ok(jsCode.includes("initSupportNav(["), 'Must guard route with initSupportNav');
            assert.ok(jsCode.includes('CUSTOMER_SUCCESS_MANAGER'), 'Must include role in authorized list');
            assert.ok(jsCode.includes('if (!authorized) return;'), 'Must return if not authorized');
        });
    });

    // -------------------------------------------------------------
    // 5. SUPPORT_QUALITY_AUDITOR
    // -------------------------------------------------------------
    describe('5. SUPPORT_QUALITY_AUDITOR Role UI & API Client', () => {
        const dir = path.join(projectRoot, 'frontend', 'app', 'support-quality-auditor');

        it('should maintain canonical 4-file structure plus api/script wrappers', () => {
            const files = ['index.html', 'dashboard.html', 'dashboard.css', 'dashboard.js', 'dashboard.api.js', 'api.js', 'script.js'];
            files.forEach(f => {
                assert.ok(fs.existsSync(path.join(dir, f)), `File ${f} must exist in support-quality-auditor`);
            });
        });

        it('should have zero-mock real Spring Boot backend API integration and zero-mutation boundary', () => {
            const apiCode = fs.readFileSync(path.join(dir, 'dashboard.api.js'), 'utf8');
            assert.ok(!apiCode.includes('fallback') && !apiCode.includes('simulate') && !apiCode.includes('mock'),
                'dashboard.api.js must not contain mock or fallback simulations');
            assert.ok(!apiCode.includes('RUN-2026-001'),
                'Must not fabricate mock audit runs');
            assert.ok(!apiCode.includes('cryptographicMatch: true'),
                'Must not fabricate cryptographic verification');
            assert.ok(apiCode.includes('/api/v1/support/audit/runs'), 'Must call audit runs endpoint');
            assert.ok(apiCode.includes('/api/v1/support/attachments/'), 'Must call attachments integrity endpoint');
            assert.ok(apiCode.includes('getReviewQueue'), 'Must export getReviewQueue');
            assert.ok(apiCode.includes('getAuditRuns'), 'Must export getAuditRuns');
            assert.ok(apiCode.includes('verifyAttachmentIntegrity'), 'Must export verifyAttachmentIntegrity');
        });

        it('should render quality review queue table, KPI cards, integrity form, and read-only drawer', () => {
            const html = fs.readFileSync(path.join(dir, 'dashboard.html'), 'utf8');
            assert.ok(html.includes('id="table-qa-tickets-body"'), 'Must have QA review tickets tbody');
            assert.ok(html.includes('id="metric-qa-total"'), 'Must have total cases available metric');
            assert.ok(html.includes('id="form-verify-integrity"'), 'Must have SHA-256 verification form');
            assert.ok(html.includes('Zero-Mutation') || html.includes('zero-mutation'), 'Must display zero-mutation invariant');
            assert.ok(html.includes('auditor-badge'), 'Must feature auditor badge styling');
            assert.ok(html.includes('SUPPORT_QUALITY_AUDITOR'), 'Must display canonical role title');
        });

        it('should guard routes using initSupportNav with proper quality auditor roles', () => {
            const jsCode = fs.readFileSync(path.join(dir, 'dashboard.js'), 'utf8');
            assert.ok(jsCode.includes("initSupportNav(["), 'Must guard route with initSupportNav');
            assert.ok(jsCode.includes('SUPPORT_QUALITY_AUDITOR'), 'Must include role in authorized list');
            assert.ok(jsCode.includes('if (!authorized) return;'), 'Must return if not authorized');
        });
    });

    // -------------------------------------------------------------
    // 6. Vanilla Monolith Architecture & Security Constraints
    // -------------------------------------------------------------
    describe('6. Architecture & Security Invariants Across All 5 Roles', () => {
        const dirs = [
            path.join(projectRoot, 'frontend', 'app', 'technical-support-specialist'),
            path.join(projectRoot, 'frontend', 'app', 'billing-support-specialist'),
            path.join(projectRoot, 'frontend', 'app', 'trust-safety-specialist'),
            path.join(projectRoot, 'frontend', 'app', 'customer-success-manager'),
            path.join(projectRoot, 'frontend', 'app', 'support-quality-auditor')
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

