import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('SRUI-14 Existing Conversation, Internal Notes, Attachments & Secure Evidence UI Integration Governance', () => {

    it('Suite 1: Customer-Visible Ticket Conversations & Confidentiality Separation (Module 36)', () => {
        // 1. Company Owner Customer View
        const coApi = fs.readFileSync(path.resolve('frontend/app/company-owner/tickets/tickets.api.js'), 'utf8');
        const coJs = fs.readFileSync(path.resolve('frontend/app/company-owner/tickets/tickets.js'), 'utf8');
        const coHtml = fs.readFileSync(path.resolve('frontend/app/company-owner/tickets/tickets.html'), 'utf8');

        assert.strictEqual(coApi.includes('/conversation/messages'), true, 'coApi must call real conversation messages endpoint');
        assert.strictEqual(coJs.includes('postMessage'), true, 'coJs must post conversation messages');
        assert.strictEqual(coJs.includes('escapeHtml'), true, 'coJs must safely escape untrusted message content');
        assert.strictEqual(coHtml.includes('id="co-reply-input"'), true, 'coHtml must define customer reply input');
        assert.strictEqual(coHtml.includes('id="co-btn-send-reply"'), true, 'coHtml must define send reply button');

        // Zero internal note exposure in customer-facing files
        assert.strictEqual(coApi.includes('/internal-notes'), false, 'Company owner API must NEVER query internal notes');
        assert.strictEqual(coJs.includes('/internal-notes'), false, 'Company owner JS must NEVER call internal notes');
        assert.strictEqual(coHtml.includes('internal-note'), false, 'Company owner HTML must NOT reference internal notes');

        // 2. Candidate Help Portal Customer View
        const userApi = fs.readFileSync(path.resolve('frontend/app/user/help/customer-support-portal.api.js'), 'utf8');
        const userJs = fs.readFileSync(path.resolve('frontend/app/user/help/help.js'), 'utf8');
        const userHtml = fs.readFileSync(path.resolve('frontend/app/user/help/help.html'), 'utf8');

        assert.strictEqual(userApi.includes('/conversation/messages'), true, 'userApi must query conversation messages');
        assert.strictEqual(userJs.includes('loadCustomerConversationMessages'), true, 'userJs must load conversation messages');
        assert.strictEqual(userHtml.includes('id="hlp-conversation-messages"'), true, 'userHtml must define conversation container');

        // Zero internal note exposure in user help
        assert.strictEqual(userApi.includes('/internal-notes'), false, 'User help API must NEVER query internal notes');
        assert.strictEqual(userJs.includes('/internal-notes'), false, 'User help JS must NEVER call internal notes');
        assert.strictEqual(userHtml.includes('internal-note'), false, 'User help HTML must NOT reference internal notes');
    });

    it('Suite 2: Authorized Internal Support Notes & Case Discussions (Module 34)', () => {
        const adminApi = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/api.js'), 'utf8');
        const adminJs = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/script.js'), 'utf8');
        const adminHtml = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/index.html'), 'utf8');

        // 1. Internal Notes API Client
        assert.strictEqual(adminApi.includes('/internal-notes'), true, 'adminApi must target internal-notes endpoint');
        assert.strictEqual(adminApi.includes('fetchInternalNotes'), true, 'adminApi must export fetchInternalNotes');
        assert.strictEqual(adminApi.includes('fetchInternalNotesSummary'), true, 'adminApi must export fetchInternalNotesSummary');
        assert.strictEqual(adminApi.includes('createInternalNote'), true, 'adminApi must export createInternalNote');
        assert.strictEqual(adminApi.includes('replyToInternalNote'), true, 'adminApi must export replyToInternalNote');
        assert.strictEqual(adminApi.includes('getAuthHeaders'), true, 'adminApi must use getAuthHeaders for internal notes');

        // 2. Internal Notes DOM Elements
        assert.strictEqual(adminHtml.includes('id="container-internal-notes-list"'), true, 'adminHtml must define internal notes list');
        assert.strictEqual(adminHtml.includes('id="form-add-internal-note"'), true, 'adminHtml must define add note form');
        assert.strictEqual(adminHtml.includes('id="input-internal-note-content"'), true, 'adminHtml must define note content textarea');
        assert.strictEqual(adminHtml.includes('id="internal-note-char-counter"'), true, 'adminHtml must define character counter');
        assert.strictEqual(adminHtml.includes('id="btn-submit-internal-note"'), true, 'adminHtml must define submit note button');

        // 3. Threaded Discussion Handling & Safe Rendering
        assert.strictEqual(adminJs.includes('loadInternalNotesInDrawer'), true, 'adminJs must define loadInternalNotesInDrawer');
        assert.strictEqual(adminJs.includes('btn-toggle-reply'), true, 'adminJs must support reply toggles');
        assert.strictEqual(adminJs.includes('btn-submit-reply'), true, 'adminJs must support threaded replies');
        assert.strictEqual(adminJs.includes('btnSubmit.disabled = true'), true, 'adminJs must guard against double submission on note creation');
    });

    it('Suite 3: Secure Attachment Upload, Validation & Malware Safeguards (Module 37 & 38)', () => {
        const adminApi = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/api.js'), 'utf8');
        const adminJs = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/script.js'), 'utf8');
        const adminHtml = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/index.html'), 'utf8');

        // 1. Attachment Endpoints
        assert.strictEqual(adminApi.includes('/attachments'), true, 'adminApi must call /attachments endpoint');
        assert.strictEqual(adminApi.includes('fetchTicketAttachments'), true, 'adminApi must export fetchTicketAttachments');
        assert.strictEqual(adminApi.includes('uploadTicketAttachment'), true, 'adminApi must export uploadTicketAttachment');
        assert.strictEqual(adminApi.includes('downloadAttachmentBlob'), true, 'adminApi must export downloadAttachmentBlob');
        assert.strictEqual(adminApi.includes('rescanTicketAttachment'), true, 'adminApi must export rescanTicketAttachment');

        // 2. DOM Elements for Attachment Handling
        assert.strictEqual(adminHtml.includes('id="agent-attachments-list"'), true, 'adminHtml must define agent attachments list');
        assert.strictEqual(adminHtml.includes('id="btn-agent-select-file"'), true, 'adminHtml must define select file button');
        assert.strictEqual(adminHtml.includes('id="input-agent-attachment-file"'), true, 'adminHtml must define file input');
        assert.strictEqual(adminHtml.includes('id="select-agent-attachment-visibility"'), true, 'adminHtml must define visibility selector');
        assert.strictEqual(adminHtml.includes('id="btn-agent-upload-attachment"'), true, 'adminHtml must define upload button');

        // 3. Security Checks & Client-Side Validation
        assert.strictEqual(adminJs.includes('10 * 1024 * 1024'), true, 'adminJs must enforce client-side 10MB maximum file size check');
        assert.strictEqual(adminJs.includes('QUARANTINED'), true, 'adminJs must handle QUARANTINED attachments');
        assert.strictEqual(adminJs.includes('btn.disabled = true'), true, 'adminJs must disable actions during async operations');

        // 4. Company Owner Attachment Integration
        const coApi = fs.readFileSync(path.resolve('frontend/app/company-owner/tickets/tickets.api.js'), 'utf8');
        const coJs = fs.readFileSync(path.resolve('frontend/app/company-owner/tickets/tickets.js'), 'utf8');
        const coHtml = fs.readFileSync(path.resolve('frontend/app/company-owner/tickets/tickets.html'), 'utf8');

        assert.strictEqual(coApi.includes('getAttachments'), true, 'coApi must export getAttachments');
        assert.strictEqual(coApi.includes('uploadAttachment'), true, 'coApi must export uploadAttachment');
        assert.strictEqual(coApi.includes('downloadAttachment'), true, 'coApi must export downloadAttachment');
        assert.strictEqual(coHtml.includes('id="co-attachments-list"'), true, 'coHtml must define co-attachments-list');
        assert.strictEqual(coHtml.includes('id="co-btn-add-attachment"'), true, 'coHtml must define co-btn-add-attachment');
        assert.strictEqual(coJs.includes('loadCustomerAttachments'), true, 'coJs must implement loadCustomerAttachments');
    });

    it('Suite 4: Secure Evidence History, Cryptographic Integrity & Retention (Module 40)', () => {
        const adminApi = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/api.js'), 'utf8');
        const adminJs = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/script.js'), 'utf8');
        const adminHtml = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/index.html'), 'utf8');

        // 1. Evidence History & Integrity Endpoints
        assert.strictEqual(adminApi.includes('/evidence'), true, 'adminApi must target evidence endpoint');
        assert.strictEqual(adminApi.includes('fetchAttachmentEvidence'), true, 'adminApi must export fetchAttachmentEvidence');
        assert.strictEqual(adminApi.includes('fetchAttachmentIntegrity'), true, 'adminApi must export fetchAttachmentIntegrity');
        assert.strictEqual(adminApi.includes('verifyAttachmentIntegrityOnDemand'), true, 'adminApi must export verifyAttachmentIntegrityOnDemand');
        assert.strictEqual(adminApi.includes('applyAttachmentRetentionHold'), true, 'adminApi must export applyAttachmentRetentionHold');

        // 2. Evidence Modal in Agent Workspace
        assert.strictEqual(adminHtml.includes('id="modal-attachment-evidence"'), true, 'adminHtml must define evidence modal');
        assert.strictEqual(adminHtml.includes('id="btn-verify-integrity-on-demand"'), true, 'adminHtml must define verify integrity button');
        assert.strictEqual(adminHtml.includes('id="evidence-integrity-badge"'), true, 'adminHtml must define integrity badge');
        assert.strictEqual(adminHtml.includes('id="btn-confirm-apply-hold"') || adminHtml.includes('id="btn-toggle-apply-hold"'), true, 'adminHtml must define retention hold button');

        // 3. Evidence Event Wiring
        assert.strictEqual(adminJs.includes('setupEvidenceRetentionEvents'), true, 'adminJs must wire setupEvidenceRetentionEvents');
        assert.strictEqual(adminJs.includes('openAttachmentEvidenceModal'), true, 'adminJs must define openAttachmentEvidenceModal');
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
