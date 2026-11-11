import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const htmlPath = path.resolve('frontend/app/recruiter/referrals/referrals.html');
const cssPath = path.resolve('frontend/app/recruiter/referrals/referrals.css');
const apiPath = path.resolve('frontend/app/recruiter/referrals/referrals.api.js');
const jsPath = path.resolve('frontend/app/recruiter/referrals/referrals.js');
const sidebarPath = path.resolve('frontend/app/recruiter/layout/sidebar/sidebar.js');

test('Module 78 Frontend: Workspace UI files exist and are populated', () => {
    assert.ok(fs.existsSync(htmlPath), 'referrals.html must exist');
    assert.ok(fs.existsSync(cssPath), 'referrals.css must exist');
    assert.ok(fs.existsSync(apiPath), 'referrals.api.js must exist');
    assert.ok(fs.existsSync(jsPath), 'referrals.js must exist');
});

test('Module 78 Frontend: HTML contains workspace KPI cards, status tabs, and creation modal', () => {
    const html = fs.readFileSync(htmlPath, 'utf8');

    assert.ok(html.includes('Referral Campaigns Workspace'), 'HTML must have workspace title');
    assert.ok(html.includes('id="card-kpi-total-campaigns"'), 'Must have total campaigns KPI card');
    assert.ok(html.includes('id="card-kpi-active-campaigns"'), 'Must have active campaigns KPI card');
    assert.ok(html.includes('id="card-kpi-total-referrals"'), 'Must have referred candidates KPI card');
    assert.ok(html.includes('id="card-kpi-rewards"'), 'Must have Hirr Credits rewards card');

    // Tabs
    assert.ok(html.includes('data-status="ALL"'), 'Must have ALL tab');
    assert.ok(html.includes('data-status="ACTIVE"'), 'Must have ACTIVE tab');
    assert.ok(html.includes('data-status="DRAFT"'), 'Must have DRAFT tab');
    assert.ok(html.includes('data-status="SCHEDULED"'), 'Must have SCHEDULED tab');
    assert.ok(html.includes('data-status="PAUSED"'), 'Must have PAUSED tab');
    assert.ok(html.includes('data-status="CLOSED"'), 'Must have CLOSED tab');

    // Drawer and subtabs
    assert.ok(html.includes('id="drawer-campaign-details"'), 'Must have campaign detail drawer');
    assert.ok(html.includes('data-subtab="overview"'), 'Must have overview subtab');
    assert.ok(html.includes('data-subtab="readiness"'), 'Must have readiness subtab');
    assert.ok(html.includes('data-subtab="jobs"'), 'Must have associated jobs subtab');
    assert.ok(html.includes('data-subtab="links"'), 'Must have links & tokens subtab');
    assert.ok(html.includes('data-subtab="history"'), 'Must have history subtab');

    // Create Campaign Form
    assert.ok(html.includes('id="form-create-campaign"'), 'Must have campaign creation form');
    assert.ok(html.includes('id="create-camp-reward"'), 'Must have credit reward input');
    assert.ok(html.includes('id="create-camp-type"'), 'Must have audience type select');
});

test('Module 78 Frontend: API module exposes canonical endpoints', () => {
    const api = fs.readFileSync(apiPath, 'utf8');

    assert.ok(api.includes('/api/v1/referrals/campaigns/workspace-summary'), 'Must call workspace-summary');
    assert.ok(api.includes('/api/v1/referrals/campaigns/${campaignId}/activation-readiness'), 'Must call activation readiness');
    assert.ok(api.includes('/api/v1/referrals/campaigns/${campaignId}/participation'), 'Must call participation summary');
    assert.ok(api.includes('/api/v1/referrals/campaigns/${campaignId}/jobs'), 'Must manage job associations');
    assert.ok(api.includes('/api/v1/referrals/campaigns/${campaignId}/tokens'), 'Must manage tokens');
    assert.ok(api.includes('/api/v1/referrals/tokens/${tokenId}/sharing-payload'), 'Must get sharing payload');
    assert.ok(api.includes('/api/v1/referrals/campaigns/${campaignId}/activate'), 'Must support activate');
    assert.ok(api.includes('/api/v1/referrals/campaigns/${campaignId}/pause'), 'Must support pause');
    assert.ok(api.includes('/api/v1/referrals/campaigns/${campaignId}/resume'), 'Must support resume');
    assert.ok(api.includes('/api/v1/referrals/campaigns/${campaignId}/close'), 'Must support close');
    assert.ok(api.includes('/api/v1/referrals/campaigns/${campaignId}/cancel'), 'Must support cancel');
});

test('Module 78 Frontend: Recruiter sidebar includes Referral Campaigns link', () => {
    const sidebar = fs.readFileSync(sidebarPath, 'utf8');

    assert.ok(sidebar.includes('/app/recruiter/referrals/referrals.html'), 'Sidebar must link to referrals workspace');
    assert.ok(sidebar.includes('Referral Campaigns'), 'Sidebar must display label');
});

