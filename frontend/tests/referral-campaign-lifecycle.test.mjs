import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

// Import Module 10 UI helpers & API client
import {
    escapeHtml,
    formatDateTime,
    validateCampaignForm
} from '../app/admin/referral/campaigns.js';

import { referralCampaignsApi } from '../app/admin/referral/campaigns.api.js';

describe('Module 10: Enterprise Referral Campaign Lifecycle Management Tests', () => {

    it('escapeHtml safely neutralizes HTML and XSS payloads', () => {
        assert.equal(escapeHtml('<script>alert("xss")</script>'), '&lt;script&gt;alert(&quot;xss&quot;)&lt;/script&gt;');
        assert.equal(escapeHtml("Tom's & Jerry's"), 'Tom&#39;s &amp; Jerry&#39;s');
        assert.equal(escapeHtml(null), '');
        assert.equal(escapeHtml(undefined), '');
        assert.equal(escapeHtml(12345), '12345');
    });

    it('formatDateTime safely formats timestamps or provides fallback', () => {
        assert.equal(formatDateTime(null), '—');
        assert.equal(formatDateTime(''), '—');
        const formatted = formatDateTime('2026-11-07T10:00:00Z');
        assert.ok(formatted.includes('2026') || formatted.includes('Nov'));
    });

    it('validateCampaignForm enforces required fields and temporal ordering', () => {
        // Missing name & start date
        const invalid1 = validateCampaignForm({ name: '', startDate: '' });
        assert.equal(invalid1.isValid, false);
        assert.ok(invalid1.errors.name);
        assert.ok(invalid1.errors.startDate);

        // End date before start date
        const invalid2 = validateCampaignForm({
            name: 'Engineering Q4',
            startDate: '2026-12-01T00:00:00',
            endDate: '2026-11-01T00:00:00'
        });
        assert.equal(invalid2.isValid, false);
        assert.ok(invalid2.errors.endDate);

        // Negative bounty
        const invalid3 = validateCampaignForm({
            name: 'Valid Name',
            startDate: '2026-11-10T00:00:00',
            bountyAmount: -500
        });
        assert.equal(invalid3.isValid, false);
        assert.ok(invalid3.errors.bountyAmount);

        // Fully valid payload
        const valid = validateCampaignForm({
            name: 'Full Stack Referral Sprint',
            startDate: '2026-11-10T00:00:00',
            endDate: '2026-12-31T23:59:59',
            bountyAmount: 1500.00
        });
        assert.equal(valid.isValid, true);
        assert.equal(Object.keys(valid.errors).length, 0);
    });

    it('referralCampaignsApi exports all 15 required lifecycle methods', () => {
        assert.equal(typeof referralCampaignsApi.createCampaign, 'function');
        assert.equal(typeof referralCampaignsApi.listCampaigns, 'function');
        assert.equal(typeof referralCampaignsApi.getCampaignById, 'function');
        assert.equal(typeof referralCampaignsApi.updateCampaign, 'function');
        assert.equal(typeof referralCampaignsApi.evaluateActivationReadiness, 'function');
        assert.equal(typeof referralCampaignsApi.transitionCampaign, 'function');
        assert.equal(typeof referralCampaignsApi.activateCampaign, 'function');
        assert.equal(typeof referralCampaignsApi.scheduleCampaign, 'function');
        assert.equal(typeof referralCampaignsApi.pauseCampaign, 'function');
        assert.equal(typeof referralCampaignsApi.resumeCampaign, 'function');
        assert.equal(typeof referralCampaignsApi.closeCampaign, 'function');
        assert.equal(typeof referralCampaignsApi.cancelCampaign, 'function');
        assert.equal(typeof referralCampaignsApi.archiveCampaign, 'function');
        assert.equal(typeof referralCampaignsApi.getCampaignLifecycleHistory, 'function');
        assert.equal(typeof referralCampaignsApi.runSchedulerSweep, 'function');
    });

    it('campaigns.html contains semantic structure, KPI cards, modals, and cross-navigation', () => {
        const htmlPath = path.resolve(__dirname, '../app/admin/referral/campaigns.html');
        assert.ok(fs.existsSync(htmlPath), 'campaigns.html must exist on disk');

        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('Module 10'), 'Must contain Module 10 badge');
        assert.ok(html.includes('id="kpi-total"'), 'Must have total KPI element');
        assert.ok(html.includes('id="kpi-active"'), 'Must have active KPI element');
        assert.ok(html.includes('id="kpi-scheduled"'), 'Must have scheduled KPI element');
        assert.ok(html.includes('id="kpi-paused-draft"'), 'Must have paused/draft KPI element');
        assert.ok(html.includes('id="modal-create-campaign"'), 'Must have create campaign modal');
        assert.ok(html.includes('id="drawer-campaign-detail"'), 'Must have campaign detail drawer');
        assert.ok(html.includes('id="modal-action-reason"'), 'Must have action reason modal');
        assert.ok(html.includes('id="modal-schedule-date"'), 'Must have schedule date modal');
        assert.ok(html.includes('id="btn-trigger-sweep"'), 'Must have lifecycle sweep trigger button');

        // Cross-module nav links check
        assert.ok(html.includes('href="referral.html"'), 'Must link to Module 01');
        assert.ok(html.includes('href="domain.html"'), 'Must link to Module 02');
        assert.ok(html.includes('href="schema.html"'), 'Must link to Module 03');
        assert.ok(html.includes('href="api.html"'), 'Must link to Module 04');
        assert.ok(html.includes('href="rbac.html"'), 'Must link to Module 05');
        assert.ok(html.includes('href="isolation.html"'), 'Must link to Module 06');
        assert.ok(html.includes('href="audit.html"'), 'Must link to Module 07');
        assert.ok(html.includes('href="config.html"'), 'Must link to Module 08');
        assert.ok(html.includes('href="integrity.html"'), 'Must link to Module 09');
        assert.ok(html.includes('href="campaigns.html"'), 'Must link to Module 10');
    });
});

