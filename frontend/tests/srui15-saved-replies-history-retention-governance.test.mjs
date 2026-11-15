/**
 * SRUI-15: Existing Saved Replies, Communication Templates, Ticket History & Retention UI Integration Governance Test
 *
 * Verifies:
 * 1. Saved replies API client integration & authentication headers (Module 39)
 * 2. Response template selection, search, category filtering & contextual preview without auto-sending
 * 3. Draft preservation and confirmation (cannot overwrite non-empty draft without appending/confirming)
 * 4. Ticket history presentation and customer-visible boundary enforcement (Module 41/Module 22 & Module 36)
 * 5. Retention metadata and controls governance (Module 40)
 * 6. Four-File Rule compliance for company-owner/tickets and modular-monolith architectural invariants
 */

import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('SRUI-15 Existing Saved Replies, Communication Templates, Ticket History & Retention UI Integration Governance', () => {

    it('Suite 1: Saved Replies & Response Template API Client Integration (Module 39)', () => {
        const adminApi = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/api.js'), 'utf8');

        // Verify API endpoints and Bearer auth headers
        assert.strictEqual(adminApi.includes('/api/v1/support/saved-replies'), true, 'adminApi must target /api/v1/support/saved-replies');
        assert.strictEqual(adminApi.includes('export async function fetchSavedReplies'), true, 'adminApi must export fetchSavedReplies');
        assert.strictEqual(adminApi.includes('export async function fetchSavedReplyById'), true, 'adminApi must export fetchSavedReplyById');
        assert.strictEqual(adminApi.includes('export async function createSavedReply'), true, 'adminApi must export createSavedReply');
        assert.strictEqual(adminApi.includes('export async function updateSavedReply'), true, 'adminApi must export updateSavedReply');
        assert.strictEqual(adminApi.includes('export async function archiveSavedReply'), true, 'adminApi must export archiveSavedReply');
        assert.strictEqual(adminApi.includes('export async function restoreSavedReply'), true, 'adminApi must export restoreSavedReply');
        assert.strictEqual(adminApi.includes('export async function previewSavedReply'), true, 'adminApi must export previewSavedReply');
        assert.strictEqual(adminApi.includes('export async function toggleSavedReplyFavorite'), true, 'adminApi must export toggleSavedReplyFavorite');
        assert.strictEqual(adminApi.includes('export async function recordSavedReplyUsage'), true, 'adminApi must export recordSavedReplyUsage');

        // Verify that fetchSavedReplies and previewSavedReply pass authenticated headers
        assert.strictEqual(adminApi.includes("headers: getAuthHeaders()"), true, 'Saved replies calls must pass getAuthHeaders()');
        assert.strictEqual(adminApi.includes("headers: getAuthHeaders({ 'Content-Type': 'application/json' })"), true, 'Saved replies mutations must pass getAuthHeaders with JSON content-type');
    });

    it('Suite 2: Template Selection, Contextual Placeholders & Draft Preservation', () => {
        const adminHtml = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/index.html'), 'utf8');
        const adminJs = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/script.js'), 'utf8');

        // Modal and trigger controls exist in HTML
        assert.strictEqual(adminHtml.includes('id="modal-saved-replies-picker"'), true, 'adminHtml must declare saved-replies picker modal');
        assert.strictEqual(adminHtml.includes('id="btn-open-saved-reply-picker-customer"'), true, 'adminHtml must declare customer reply template picker button');
        assert.strictEqual(adminHtml.includes('id="btn-open-saved-reply-picker-note"'), true, 'adminHtml must declare internal note template picker button');
        assert.strictEqual(adminHtml.includes('id="picker-templates-list"'), true, 'adminHtml must declare picker-templates-list');
        assert.strictEqual(adminHtml.includes('id="picker-preview-text"'), true, 'adminHtml must declare picker-preview-text');
        assert.strictEqual(adminHtml.includes('id="btn-confirm-insert-reply"'), true, 'adminHtml must declare btn-confirm-insert-reply');

        // Contextual placeholder resolution & draft insertion invariant in script.js
        assert.strictEqual(adminJs.includes('openSavedRepliesPicker'), true, 'adminJs must implement openSavedRepliesPicker');
        assert.strictEqual(adminJs.includes('selectTemplateForPreview'), true, 'adminJs must implement selectTemplateForPreview');
        assert.strictEqual(adminJs.includes('previewSavedReply'), true, 'adminJs must call previewSavedReply for context resolution');

        // Draft preservation check: if target area has content, append rather than destructively overwrite
        assert.strictEqual(adminJs.includes("targetArea.value.trim().length > 0"), true, 'adminJs must verify if target area already contains text');
        assert.strictEqual(adminJs.includes("targetArea.value.trim() + '\\n\\n' + textToInsert"), true, 'adminJs must append template to existing draft to protect user work');
    });

    it('Suite 3: Ticket History Presentation & Customer-Visible Boundaries', () => {
        const adminApi = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/api.js'), 'utf8');
        const adminJs = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/script.js'), 'utf8');
        const coJs = fs.readFileSync(path.resolve('frontend/app/company-owner/tickets/tickets.js'), 'utf8');
        const coApi = fs.readFileSync(path.resolve('frontend/app/company-owner/tickets/tickets.api.js'), 'utf8');

        // 1. Admin Ticket History APIs
        assert.strictEqual(adminApi.includes('export async function fetchHistorySummary'), true, 'adminApi must export fetchHistorySummary');
        assert.strictEqual(adminApi.includes('export async function fetchTicketHistory'), true, 'adminApi must export fetchTicketHistory');
        assert.strictEqual(adminApi.includes('export async function fetchTicketResolution'), true, 'adminApi must export fetchTicketResolution');
        assert.strictEqual(adminApi.includes('export async function fetchTicketResolutionHistory'), true, 'adminApi must export fetchTicketResolutionHistory');

        // 2. Admin Workspace History Rendering
        assert.strictEqual(adminJs.includes('loadTimelineInDrawer'), true, 'adminJs must implement loadTimelineInDrawer');
        assert.strictEqual(adminJs.includes('container-ticket-timeline-drawer'), true, 'adminJs must render into container-ticket-timeline-drawer');

        // 3. Customer Separation Invariants
        // Customer surface (company-owner) must use customer timeline endpoint and NEVER fetch agent-only internal notes
        assert.strictEqual(coApi.includes('/api/v1/support/customer/tickets'), true, 'coApi must use customer tickets endpoints');
        assert.strictEqual(coApi.includes('/internal-notes'), false, 'coApi must NEVER call internal-notes');
        assert.strictEqual(coJs.includes('renderTimelineAndMessages'), true, 'coJs must render timeline and customer-visible messages');
    });

    it('Suite 4: Retention Metadata & Governance Controls (Module 40)', () => {
        const adminHtml = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/index.html'), 'utf8');
        const adminApi = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/api.js'), 'utf8');
        const adminJs = fs.readFileSync(path.resolve('frontend/app/admin/support-tickets/script.js'), 'utf8');

        // Admin Evidence & Retention Modal
        assert.strictEqual(adminHtml.includes('id="modal-attachment-evidence"'), true, 'adminHtml must declare attachment evidence modal');
        assert.strictEqual(adminHtml.includes('id="evidence-retention-deadline"'), true, 'adminHtml must declare evidence-retention-deadline');
        assert.strictEqual(adminHtml.includes('id="evidence-hold-badge"'), true, 'adminHtml must declare evidence-hold-badge');

        // Retention APIs
        assert.strictEqual(adminApi.includes('fetchRetentionPolicies'), true, 'adminApi must export fetchRetentionPolicies');
        assert.strictEqual(adminApi.includes('applyAttachmentRetentionHold'), true, 'adminApi must export applyAttachmentRetentionHold');
        assert.strictEqual(adminApi.includes('removeAttachmentRetentionHold'), true, 'adminApi must export removeAttachmentRetentionHold');

        // Script wiring
        assert.strictEqual(adminJs.includes('setupEvidenceRetentionEvents'), true, 'adminJs must implement setupEvidenceRetentionEvents');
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
