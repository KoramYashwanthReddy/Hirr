import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

import { budgetAnalyticsApi } from '../app/recruiter/referrals/budget-analytics.api.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

describe('Module 80 — Company Referral Budget, Bounty & Campaign Analytics UI Tests', () => {

    describe('1. HTML Markup & Recruiter Workspace Layout', () => {
        const htmlPath = path.resolve(__dirname, '../app/recruiter/referrals/budget-analytics.html');
        const html = fs.readFileSync(htmlPath, 'utf-8');

        it('includes sub-navigation tabs across all three referral views', () => {
            assert.ok(html.includes('id="nav-campaigns"'), 'Must include campaigns navigation link');
            assert.ok(html.includes('id="nav-pipeline"'), 'Must include pipeline monitoring navigation link');
            assert.ok(html.includes('id="nav-budget-analytics"'), 'Must include budget & bounty analytics navigation link');
            assert.ok(html.includes('/app/recruiter/referrals/referrals.html'), 'Must link to campaigns page');
            assert.ok(html.includes('/app/recruiter/referrals/pipeline.html'), 'Must link to pipeline monitoring page');
            assert.ok(html.includes('/app/recruiter/referrals/budget-analytics.html'), 'Must link to budget analytics page');
        });

        it('includes authoritative KPI summary cards for company credit budget & rewards', () => {
            assert.ok(html.includes('id="kpi-total-funded"'), 'Must include credit funding balance KPI');
            assert.ok(html.includes('id="kpi-allocated-budget"'), 'Must include allocated budget KPI');
            assert.ok(html.includes('id="kpi-available-budget"'), 'Must include available budget KPI');
            assert.ok(html.includes('id="kpi-reserved-budget"'), 'Must include reserved obligations KPI');
            assert.ok(html.includes('id="kpi-credits-issued"'), 'Must include actual issued credits KPI');
            assert.ok(html.includes('id="kpi-credits-pending"'), 'Must include pending rewards KPI');
        });

        it('includes campaign status filter tabs and count badges', () => {
            assert.ok(html.includes('id="tab-status-all"'), 'Must include All status tab');
            assert.ok(html.includes('id="tab-status-active"'), 'Must include Active status tab');
            assert.ok(html.includes('id="tab-status-draft"'), 'Must include Draft status tab');
            assert.ok(html.includes('id="tab-status-paused"'), 'Must include Paused status tab');
            assert.ok(html.includes('id="tab-status-closed"'), 'Must include Closed status tab');
        });

        it('includes search, date range filters, compare launcher, and refresh controls', () => {
            assert.ok(html.includes('id="input-search"'), 'Must include search input');
            assert.ok(html.includes('id="filter-start-date"'), 'Must include start date filter');
            assert.ok(html.includes('id="filter-end-date"'), 'Must include end date filter');
            assert.ok(html.includes('id="btn-clear-filters"'), 'Must include clear filters button');
            assert.ok(html.includes('id="btn-refresh-analytics"'), 'Must include refresh button');
            assert.ok(html.includes('id="btn-open-compare"'), 'Must include compare campaigns button');
        });

        it('includes campaign budget & performance table with pagination', () => {
            assert.ok(html.includes('id="analytics-table"'), 'Must include campaigns table');
            assert.ok(html.includes('id="analytics-tbody"'), 'Must include table body');
            assert.ok(html.includes('id="ba-pagination"'), 'Must include pagination container');
            assert.ok(html.includes('id="btn-page-prev"'), 'Must include previous page button');
            assert.ok(html.includes('id="btn-page-next"'), 'Must include next page button');
        });

        it('includes slide-over campaign performance drawer with recruitment funnel and credit efficiency', () => {
            assert.ok(html.includes('id="ba-drawer"'), 'Must include campaign drawer');
            assert.ok(html.includes('id="ba-drawer-backdrop"'), 'Must include drawer backdrop');
            assert.ok(html.includes('id="btn-drawer-close"'), 'Must include close drawer button');
            assert.ok(html.includes('id="drawer-campaign-title"'), 'Must include campaign title header');
            assert.ok(html.includes('id="fn-referrals"'), 'Must include funnel referrals metric');
            assert.ok(html.includes('id="fn-apps"'), 'Must include funnel applied metric');
            assert.ok(html.includes('id="fn-screened"'), 'Must include funnel screening metric');
            assert.ok(html.includes('id="fn-interviewed"'), 'Must include funnel interview metric');
            assert.ok(html.includes('id="fn-hired"'), 'Must include funnel hired metric');
            assert.ok(html.includes('id="drawer-efficiency"'), 'Must include credits per hire metric');
            assert.ok(html.includes('id="btn-drawer-allocate"'), 'Must include allocate budget action in drawer');
            assert.ok(html.includes('id="btn-drawer-reward-terms"'), 'Must include configure reward terms action');
            assert.ok(html.includes('id="drawer-allocation-tbody"'), 'Must include budget allocation history list');
        });

        it('includes budget allocation and reward configuration modals', () => {
            assert.ok(html.includes('id="modal-allocate-overlay"'), 'Must include budget allocation modal');
            assert.ok(html.includes('id="input-allocate-amount"'), 'Must include allocation amount input');
            assert.ok(html.includes('id="btn-confirm-allocate"'), 'Must include confirm allocation button');

            assert.ok(html.includes('id="modal-reward-overlay"'), 'Must include reward terms modal');
            assert.ok(html.includes('id="input-default-credits"'), 'Must include default reward input');
            assert.ok(html.includes('id="input-max-credits-cap"'), 'Must include max reward cap input');
            assert.ok(html.includes('Historical Term Integrity'), 'Must include frozen notice for immutable terms');

            assert.ok(html.includes('id="modal-compare-overlay"'), 'Must include cross-campaign comparison modal');
            assert.ok(html.includes('id="compare-grid"'), 'Must include comparison grid');
        });
    });

    describe('2. Design System & CSS Styling Validation', () => {
        const cssPath = path.resolve(__dirname, '../app/recruiter/referrals/budget-analytics.css');
        const css = fs.readFileSync(cssPath, 'utf-8');

        it('defines proper styles for subnavigation, metric cards, funnel bars, and drawer', () => {
            assert.ok(css.includes('.ba-nav-tabs'), 'Must define subnavigation container');
            assert.ok(css.includes('.ba-nav-tab'), 'Must define subnavigation link');
            assert.ok(css.includes('.ba-kpi-grid'), 'Must define KPI grid layout');
            assert.ok(css.includes('.ba-progress-bar'), 'Must define progress bar container');
            assert.ok(css.includes('.ba-progress-fill'), 'Must define progress fill element');
            assert.ok(css.includes('.ba-funnel-step'), 'Must define recruitment funnel step layout');
            assert.ok(css.includes('.ba-drawer'), 'Must define slide-over drawer layout');
            assert.ok(css.includes('.ba-compare-grid'), 'Must define campaign comparison grid');
        });
    });

    describe('3. Recruiter Navigation & Sidebar Integration', () => {
        const sidebarPath = path.resolve(__dirname, '../app/recruiter/layout/sidebar/sidebar.js');
        const sidebar = fs.readFileSync(sidebarPath, 'utf-8');

        const referralsHtmlPath = path.resolve(__dirname, '../app/recruiter/referrals/referrals.html');
        const referralsHtml = fs.readFileSync(referralsHtmlPath, 'utf-8');

        const pipelineHtmlPath = path.resolve(__dirname, '../app/recruiter/referrals/pipeline.html');
        const pipelineHtml = fs.readFileSync(pipelineHtmlPath, 'utf-8');

        it('sidebar includes navigation link for Budget & Analytics under RECRUITMENT', () => {
            assert.ok(sidebar.includes('data-path="/referrals/budget-analytics"'), 'Must have data-path for budget analytics');
            assert.ok(sidebar.includes('/app/recruiter/referrals/budget-analytics.html'), 'Must link to budget analytics HTML');
            assert.ok(sidebar.includes('Budget &amp; Analytics') || sidebar.includes('Budget & Analytics'), 'Must display navigation label');
        });

        it('referrals.html links to budget-analytics.html in subnavigation', () => {
            assert.ok(referralsHtml.includes('/app/recruiter/referrals/budget-analytics.html'), 'Campaigns page must link to budget analytics');
            assert.ok(referralsHtml.includes('id="nav-budget-analytics"'), 'Campaigns page must have budget analytics nav tab');
        });

        it('pipeline.html links to budget-analytics.html in subnavigation', () => {
            assert.ok(pipelineHtml.includes('/app/recruiter/referrals/budget-analytics.html'), 'Pipeline page must link to budget analytics');
            assert.ok(pipelineHtml.includes('id="nav-budget-analytics"'), 'Pipeline page must have budget analytics nav tab');
        });
    });

    describe('4. Frontend API Client Layer Contract', () => {
        it('exports all required Module 80 API functions', () => {
            assert.equal(typeof budgetAnalyticsApi.getCompanyBudgetOverview, 'function');
            assert.equal(typeof budgetAnalyticsApi.listCampaignsPerformance, 'function');
            assert.equal(typeof budgetAnalyticsApi.getCampaignPerformance, 'function');
            assert.equal(typeof budgetAnalyticsApi.getCampaignAllocations, 'function');
            assert.equal(typeof budgetAnalyticsApi.allocateCampaignBudget, 'function');
            assert.equal(typeof budgetAnalyticsApi.updateCampaignRewardConfig, 'function');
            assert.equal(typeof budgetAnalyticsApi.compareCampaigns, 'function');
        });

        it('targets the canonical Module 80 API base path /api/v1/referrals/budget-analytics', () => {
            const apiCode = fs.readFileSync(path.resolve(__dirname, '../app/recruiter/referrals/budget-analytics.api.js'), 'utf-8');
            assert.ok(apiCode.includes('/api/v1/referrals/budget-analytics'), 'API must target /api/v1/referrals/budget-analytics');
            assert.ok(apiCode.includes('/overview'), 'API must support /overview');
            assert.ok(apiCode.includes('/campaigns'), 'API must support /campaigns');
            assert.ok(apiCode.includes('/allocations'), 'API must support /allocations');
            assert.ok(apiCode.includes('/allocate'), 'API must support /allocate');
            assert.ok(apiCode.includes('/reward-config'), 'API must support /reward-config');
            assert.ok(apiCode.includes('/comparison'), 'API must support /comparison');
        });
    });

    describe('5. Strict Domain Boundary & Financial Invariants', () => {
        it('ensures no cash payouts or fiat disbursements exist in the frontend code', () => {
            const jsCode = fs.readFileSync(path.resolve(__dirname, '../app/recruiter/referrals/budget-analytics.js'), 'utf-8');
            const apiCode = fs.readFileSync(path.resolve(__dirname, '../app/recruiter/referrals/budget-analytics.api.js'), 'utf-8');
            const htmlCode = fs.readFileSync(path.resolve(__dirname, '../app/recruiter/referrals/budget-analytics.html'), 'utf-8');

            const allCode = jsCode + apiCode + htmlCode;
            assert.ok(!allCode.includes('payoutToBank'), 'Must not contain bank payout operations');
            assert.ok(!allCode.includes('disburseCash'), 'Must not contain cash disbursement operations');
            assert.ok(!allCode.includes('stripeTransfer'), 'Must not contain stripe payout operations');
        });

        it('confirms credit units are explicitly labeled as Hirr Credits', () => {
            const html = fs.readFileSync(path.resolve(__dirname, '../app/recruiter/referrals/budget-analytics.html'), 'utf-8');
            assert.ok(html.includes('Hirr Credits'), 'Must reference Hirr Credits');
        });
    });
});
