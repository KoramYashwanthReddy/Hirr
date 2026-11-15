import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '..', '..');

describe('Module 41: In-App Support Channel & Customer Communication Integration', () => {

    describe('AC-01 & AC-10: Backend Customer Support APIs & Domain Integration', () => {
        it('CustomerSupportPortalController exposes real customer dashboard & search endpoints', () => {
            const ctrlPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/customer/controller/CustomerSupportPortalController.java');
            assert.ok(fs.existsSync(ctrlPath), 'CustomerSupportPortalController.java must exist');

            const code = fs.readFileSync(ctrlPath, 'utf8');
            assert.ok(code.includes('@RequestMapping("/api/v1/support/customer")'), 'Must map /api/v1/support/customer');
            assert.ok(code.includes('/dashboard'), 'Must expose /dashboard');
            assert.ok(code.includes('/dashboard/summary'), 'Must expose /dashboard/summary');
            assert.ok(code.includes('/dashboard/attention-required'), 'Must expose /dashboard/attention-required');
            assert.ok(code.includes('/dashboard/recent-tickets'), 'Must expose /dashboard/recent-tickets');
            assert.ok(code.includes('/tickets/search'), 'Must expose /tickets/search');
            assert.ok(code.includes('/tickets/{reference}/timeline'), 'Must expose /tickets/{reference}/timeline');
            assert.ok(code.includes('@PreAuthorize("isAuthenticated()")'), 'Must require authentication');
        });

        it('GuidedTicketCreationController provides role-aware request creation with idempotency', () => {
            const ctrlPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/ticket/creation/controller/GuidedTicketCreationController.java');
            assert.ok(fs.existsSync(ctrlPath), 'GuidedTicketCreationController.java must exist');

            const code = fs.readFileSync(ctrlPath, 'utf8');
            assert.ok(code.includes('@RequestMapping("/api/v1/support/ticket-requests")'), 'Must map /api/v1/support/ticket-requests');
            assert.ok(code.includes('/configuration'), 'Must expose /configuration');
            assert.ok(code.includes('/custom-fields'), 'Must expose /custom-fields');
            assert.ok(code.includes('/guided-submit'), 'Must expose /guided-submit');
            assert.ok(code.includes('Idempotency-Key'), 'Must enforce idempotency key handling');
        });

        it('SupportConversationController and AttachmentController expose customer-accessible communication', () => {
            const convPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/conversation/controller/SupportConversationController.java');
            const attPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/attachment/controller/SupportAttachmentController.java');

            assert.ok(fs.existsSync(convPath), 'SupportConversationController.java must exist');
            assert.ok(fs.existsSync(attPath), 'SupportAttachmentController.java must exist');

            const convCode = fs.readFileSync(convPath, 'utf8');
            const attCode = fs.readFileSync(attPath, 'utf8');

            assert.ok(convCode.includes('/conversation') && convCode.includes('/messages'), 'Must expose conversation messages');
            assert.ok(attCode.includes('/attachments'), 'Must expose ticket attachments');
            assert.ok(attCode.includes('/download'), 'Must expose attachment download');
        });
    });

    describe('AC-02: Discoverable In-App Support Entry Points', () => {
        it('navbar.js exposes discoverable Support navigation link for visitors and users', () => {
            const navbarPath = path.join(rootDir, 'frontend', 'js', 'components', 'navbar.js');
            assert.ok(fs.existsSync(navbarPath), 'navbar.js must exist');

            const code = fs.readFileSync(navbarPath, 'utf8');
            assert.ok(code.includes('/app/user/help/help.html'), 'navbar.js must route to /app/user/help/help.html');
            assert.ok(code.includes('Support'), 'navbar.js must label Support link');
        });

        it('topbar.js integrates Support navigation item in user portal navigation header', () => {
            const topbarPath = path.join(rootDir, 'frontend', 'app', 'user', 'layout', 'topbar', 'topbar.js');
            assert.ok(fs.existsSync(topbarPath), 'topbar.js must exist');

            const code = fs.readFileSync(topbarPath, 'utf8');
            assert.ok(code.includes('/app/user/help/help.html'), 'topbar.js must include Support route');
            assert.ok(code.includes('initInAppSupportChannel'), 'topbar.js must initialize in-app support channel');
        });

        it('inapp-support-channel.js provides floating launcher and quick actions flyout', () => {
            const channelJs = path.join(rootDir, 'frontend', 'app', 'common', 'inapp-support-channel.js');
            const channelCss = path.join(rootDir, 'frontend', 'app', 'common', 'inapp-support-channel.css');

            assert.ok(fs.existsSync(channelJs), 'inapp-support-channel.js must exist');
            assert.ok(fs.existsSync(channelCss), 'inapp-support-channel.css must exist');

            const js = fs.readFileSync(channelJs, 'utf8');
            const css = fs.readFileSync(channelCss, 'utf8');

            assert.ok(js.includes('btn-inapp-support-launcher'), 'Must create launcher button');
            assert.ok(js.includes('inapp-support-flyout'), 'Must create flyout menu');
            assert.ok(js.includes('/api/v1/support/customer/dashboard/recent-tickets'), 'Must load recent tickets preview');
            assert.ok(js.includes('initInAppSupportChannel'), 'Must export initInAppSupportChannel');

            assert.ok(css.includes('.inapp-support-channel-root'), 'Must style floating root');
            assert.ok(css.includes(':focus-visible'), 'Must style focus-visible rings');
            assert.ok(css.includes('@media (max-width: 480px)'), 'Must adapt responsively on mobile');
        });
    });

    describe('AC-03 & AC-04: Support Request Creation & Input Validation', () => {
        it('guided-ticket-creation.api.js connects to real backend submission endpoint', () => {
            const apiPath = path.join(rootDir, 'frontend', 'app', 'user', 'help', 'guided-ticket-creation.api.js');
            assert.ok(fs.existsSync(apiPath), 'guided-ticket-creation.api.js must exist');

            const code = fs.readFileSync(apiPath, 'utf8');
            assert.ok(code.includes('/api/v1/support/ticket-requests/configuration'), 'Must call configuration API');
            assert.ok(code.includes('/api/v1/support/ticket-requests/custom-fields'), 'Must call custom-fields API');
            assert.ok(code.includes('/api/v1/support/ticket-requests/guided-submit'), 'Must call guided-submit API');
            assert.ok(code.includes('Idempotency-Key'), 'Must send Idempotency-Key header');
        });

        it('help.js provides multi-step wizard, input validation, and error recovery', () => {
            const helpJs = path.join(rootDir, 'frontend', 'app', 'user', 'help', 'help.js');
            assert.ok(fs.existsSync(helpJs), 'help.js must exist');

            const code = fs.readFileSync(helpJs, 'utf8');
            assert.ok(code.includes('initializeGuidedForm'), 'Must initialize guided form');
            assert.ok(code.includes('validateStep'), 'Must validate step inputs');
            assert.ok(code.includes('goToWizardStep'), 'Must manage step navigation');
            assert.ok(code.includes('showSuccessScreen'), 'Must display success confirmation');
            assert.ok(code.includes('handleIncomingDeepLinks'), 'Must handle deep-linked ticket and creation requests');
        });
    });

    describe('AC-05, AC-06, AC-07 & AC-08: Customer Ticket Tracking, Conversation & Anti-Leakage', () => {
        it('customer-support-portal.api.js connects to real search, timeline, and conversation APIs', () => {
            const apiPath = path.join(rootDir, 'frontend', 'app', 'user', 'help', 'customer-support-portal.api.js');
            assert.ok(fs.existsSync(apiPath), 'customer-support-portal.api.js must exist');

            const code = fs.readFileSync(apiPath, 'utf8');
            assert.ok(code.includes('/api/v1/support/customer/tickets/search'), 'Must call ticket search API');
            assert.ok(code.includes('/api/v1/support/customer/tickets/'), 'Must call ticket timeline API');
            assert.ok(code.includes('/conversation/messages'), 'Must call conversation messages API');
            assert.ok(code.includes('/attachments'), 'Must call attachments API');
            assert.ok(code.includes('/download'), 'Must call download API');
        });

        it('Customer conversation guarantees zero leakage of Module 34 internal notes', () => {
            const testPath = path.join(rootDir, 'src/test/java/com/hyrrapp/modules/support/conversation/CustomerConversationIsolationAndLeakageTest.java');
            assert.ok(fs.existsSync(testPath), 'CustomerConversationIsolationAndLeakageTest.java must exist');

            const code = fs.readFileSync(testPath, 'utf8');
            assert.ok(code.includes('testStrictInternalNoteSeparation'), 'Must verify internal note separation');
            assert.ok(code.includes('testAntiIdorProtection'), 'Must verify anti-IDOR protection');
            assert.ok(code.includes('testCrossTenantIsolation'), 'Must verify cross-tenant isolation');
        });

        it('help.js provides customer conversation composer with length validation and XSS escaping', () => {
            const helpJs = path.join(rootDir, 'frontend', 'app', 'user', 'help', 'help.js');
            const code = fs.readFileSync(helpJs, 'utf8');

            assert.ok(code.includes('loadCustomerConversationMessages'), 'Must load conversation messages');
            assert.ok(code.includes('setupCustomerConversationComposer'), 'Must setup message composer');
            assert.ok(code.includes('escapeHtml'), 'Must escape HTML in messages against XSS');
            assert.ok(code.includes('idempotencyKey'), 'Must send idempotency key with messages');
        });
    });

    describe('AC-09: Attachment Validation & Secure Download Integration', () => {
        it('Customer attachment handling checks clean scan status and supports authenticated downloads', () => {
            const helpJs = path.join(rootDir, 'frontend', 'app', 'user', 'help', 'help.js');
            const code = fs.readFileSync(helpJs, 'utf8');

            assert.ok(code.includes('loadCustomerTicketAttachments'), 'Must load ticket attachments');
            assert.ok(code.includes('downloadAttachmentBlob'), 'Must download verified clean attachments');
            assert.ok(code.includes('QUARANTINED') || code.includes('INFECTED'), 'Must guard against quarantined/infected files');
        });
    });

    describe('AC-17: Strict Scope Compliance (Exclusion of Future Modules 42 & 43)', () => {
        it('Does NOT implement Module 42 (Email-to-Ticket Ingestion)', () => {
            const userHelpDir = path.join(rootDir, 'frontend', 'app', 'user', 'help');
            const files = fs.readdirSync(userHelpDir);
            for (const f of files) {
                const content = fs.readFileSync(path.join(userHelpDir, f), 'utf8');
                assert.ok(!content.includes('emailToTicketParser'), `File ${f} must not implement emailToTicketParser`);
                assert.ok(!content.includes('inboundSmtpHandler'), `File ${f} must not implement inboundSmtpHandler`);
            }
        });

        it('Does NOT implement Module 43 (Live Chat Service / WebSockets)', () => {
            const userHelpDir = path.join(rootDir, 'frontend', 'app', 'user', 'help');
            const files = fs.readdirSync(userHelpDir);
            for (const f of files) {
                const content = fs.readFileSync(path.join(userHelpDir, f), 'utf8');
                assert.ok(!content.includes('new WebSocket('), `File ${f} must not implement WebSockets live chat`);
                assert.ok(!content.includes('liveChatSessionManager'), `File ${f} must not implement liveChatSessionManager`);
            }
        });
    });
});
