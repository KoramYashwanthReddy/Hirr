import { test, describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

describe('Module 29: Ticket Reopening, Cancellation, Follow-Up & Resolution Confirmation Governance Tests', () => {

    it('Architectural catalog ticket-lifecycle-mutation-catalog.json exists and defines required policies', () => {
        const catalogPath = path.join(projectRoot, 'src', 'main', 'resources', 'architecture', 'ticket-lifecycle-mutation-catalog.json');
        assert.ok(fs.existsSync(catalogPath), `Catalog not found at ${catalogPath}`);

        const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
        assert.strictEqual(catalog.module, 'MODULE_29');
        assert.strictEqual(catalog.phase, 'PHASE_6_CUSTOMER_SUPPORT_EXPERIENCE');
        assert.ok(catalog.operationsPolicy, 'Must define operationsPolicy');
        assert.ok(catalog.operationsPolicy.reopening, 'Must define reopening policy');
        assert.ok(catalog.operationsPolicy.cancellation, 'Must define cancellation policy');
        assert.ok(catalog.operationsPolicy.followUp, 'Must define followUp policy');
        assert.ok(catalog.operationsPolicy.resolutionConfirmation, 'Must define resolutionConfirmation policy');
        assert.strictEqual(catalog.operationsPolicy.reopening.targetStatus, 'IN_PROGRESS');
        assert.strictEqual(catalog.operationsPolicy.cancellation.targetStatus, 'CANCELLED');
    });

    it('customer-support-portal.api.js exports all Module 29 mutation functions', () => {
        const apiPath = path.join(projectRoot, 'frontend', 'app', 'user', 'help', 'customer-support-portal.api.js');
        assert.ok(fs.existsSync(apiPath), `API file not found at ${apiPath}`);

        const content = fs.readFileSync(apiPath, 'utf8');
        assert.ok(content.includes('export async function fetchCustomerLifecycleOptions('), 'fetchCustomerLifecycleOptions export missing');
        assert.ok(content.includes('export async function reopenTicket('), 'reopenTicket export missing');
        assert.ok(content.includes('export async function cancelTicket('), 'cancelTicket export missing');
        assert.ok(content.includes('export async function submitTicketFollowUp('), 'submitTicketFollowUp export missing');
        assert.ok(content.includes('export async function submitResolutionConfirmation('), 'submitResolutionConfirmation export missing');
        assert.ok(content.includes('/lifecycle-options'), 'lifecycle-options endpoint missing');
        assert.ok(content.includes('/reopen'), 'reopen endpoint missing');
        assert.ok(content.includes('/cancel'), 'cancel endpoint missing');
        assert.ok(content.includes('/follow-ups'), 'follow-ups endpoint missing');
        assert.ok(content.includes('/resolution-confirmations'), 'resolution-confirmations endpoint missing');
    });

    it('help.html contains Module 29 action bar, confirmation banner, and action form controls', () => {
        const htmlPath = path.join(projectRoot, 'frontend', 'app', 'user', 'help', 'help.html');
        assert.ok(fs.existsSync(htmlPath), `HTML file not found at ${htmlPath}`);

        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('id="timeline-resolution-confirmation-section"'), 'Resolution confirmation section missing');
        assert.ok(html.includes('id="btn-confirm-resolved"'), 'Confirm resolved button missing');
        assert.ok(html.includes('id="btn-dispute-resolved"'), 'Dispute resolved button missing');
        assert.ok(html.includes('id="timeline-action-bar"'), 'Action bar missing');
        assert.ok(html.includes('id="btn-action-reopen"'), 'Reopen button missing');
        assert.ok(html.includes('id="btn-action-followup"'), 'Follow-up button missing');
        assert.ok(html.includes('id="btn-action-cancel"'), 'Cancel button missing');
        assert.ok(html.includes('id="timeline-action-form-container"'), 'Action form container missing');
        assert.ok(html.includes('id="timeline-action-reason-input"'), 'Action reason input missing');
        assert.ok(html.includes('id="timeline-action-submit-btn"'), 'Action submit button missing');
    });

    it('help.js implements refreshLifecycleOptionsUI and action event listeners', () => {
        const jsPath = path.join(projectRoot, 'frontend', 'app', 'user', 'help', 'help.js');
        assert.ok(fs.existsSync(jsPath), `help.js not found at ${jsPath}`);

        const js = fs.readFileSync(jsPath, 'utf8');
        assert.ok(js.includes('refreshLifecycleOptionsUI('), 'refreshLifecycleOptionsUI function missing');
        assert.ok(js.includes('btn-action-reopen'), 'btn-action-reopen binding missing');
        assert.ok(js.includes('btn-action-followup'), 'btn-action-followup binding missing');
        assert.ok(js.includes('btn-action-cancel'), 'btn-action-cancel binding missing');
        assert.ok(js.includes('btn-confirm-resolved'), 'btn-confirm-resolved binding missing');
        assert.ok(js.includes('btn-dispute-resolved'), 'btn-dispute-resolved binding missing');
        assert.ok(js.includes('timeline-action-submit-btn'), 'action submit listener missing');
    });
});

