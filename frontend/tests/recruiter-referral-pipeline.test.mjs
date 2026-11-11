import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

import { pipelineApi } from '../app/recruiter/referrals/pipeline.api.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

describe('Module 79 — Recruiter Referral Pipeline Monitoring & Candidate Progress UI Tests', () => {

    describe('1. HTML Markup & Recruiter Workspace Layout', () => {
        const htmlPath = path.resolve(__dirname, '../app/recruiter/referrals/pipeline.html');
        const html = fs.readFileSync(htmlPath, 'utf-8');

        it('includes sub-navigation tabs between Campaigns Workspace and Referral Pipeline Monitoring', () => {
            assert.ok(html.includes('id="nav-campaigns"'), 'Must include campaigns navigation link');
            assert.ok(html.includes('id="nav-pipeline"'), 'Must include pipeline monitoring navigation link');
            assert.ok(html.includes('/app/recruiter/referrals/referrals.html'), 'Must link to campaigns page');
            assert.ok(html.includes('/app/recruiter/referrals/pipeline.html'), 'Must link to pipeline monitoring page');
        });

        it('includes authoritative KPI summary cards for pipeline metrics', () => {
            assert.ok(html.includes('id="kpi-total-referrals"'), 'Must include total referrals KPI');
            assert.ok(html.includes('id="kpi-awaiting-review"'), 'Must include awaiting review KPI');
            assert.ok(html.includes('id="kpi-in-evaluation"'), 'Must include in-evaluation KPI');
            assert.ok(html.includes('id="kpi-hired"'), 'Must include hired/completed KPI');
            assert.ok(html.includes('id="kpi-inactive"'), 'Must include inactive/terminal KPI');
            assert.ok(html.includes('id="kpi-attention-required"'), 'Must include attention required KPI');
        });

        it('includes stage filter tabs and badges', () => {
            assert.ok(html.includes('id="tab-stage-all"'), 'Must include All stage tab');
            assert.ok(html.includes('id="tab-stage-review"'), 'Must include Awaiting Review tab');
            assert.ok(html.includes('id="tab-stage-evaluation"'), 'Must include In Evaluation tab');
            assert.ok(html.includes('id="tab-stage-hired"'), 'Must include Hired tab');
            assert.ok(html.includes('id="tab-stage-inactive"'), 'Must include Inactive / Terminal tab');
            assert.ok(html.includes('id="tab-stage-attention"'), 'Must include Attention Required tab');
        });

        it('includes search, attention toggle, and clear filter controls', () => {
            assert.ok(html.includes('id="input-search"'), 'Must include search input');
            assert.ok(html.includes('id="check-attention-only"'), 'Must include attention only checkbox');
            assert.ok(html.includes('id="btn-clear-filters"'), 'Must include clear filters button');
            assert.ok(html.includes('id="btn-refresh-pipeline"'), 'Must include refresh button');
        });

        it('includes candidate table and pagination elements', () => {
            assert.ok(html.includes('id="pipeline-table"'), 'Must include pipeline table');
            assert.ok(html.includes('id="pipeline-tbody"'), 'Must include table body');
            assert.ok(html.includes('id="pipe-pagination"'), 'Must include pagination bar');
            assert.ok(html.includes('id="btn-page-prev"'), 'Must include previous page button');
            assert.ok(html.includes('id="btn-page-next"'), 'Must include next page button');
        });

        it('includes slide-over candidate details drawer with timeline and deep links', () => {
            assert.ok(html.includes('id="pipe-drawer"'), 'Must include details drawer');
            assert.ok(html.includes('id="pipe-drawer-backdrop"'), 'Must include drawer backdrop');
            assert.ok(html.includes('id="btn-drawer-close"'), 'Must include drawer close button');
            assert.ok(html.includes('id="drawer-candidate-name"'), 'Must include drawer candidate title');
            assert.ok(html.includes('id="drawer-attention-alert"'), 'Must include attention banner');
            assert.ok(html.includes('id="btn-drawer-candidate-profile"'), 'Must include deep link to candidate profile');
            assert.ok(html.includes('id="btn-drawer-application-details"'), 'Must include deep link to application details');
            assert.ok(html.includes('id="btn-drawer-job-requisition"'), 'Must include deep link to job requisition');
            assert.ok(html.includes('id="pipe-timeline"'), 'Must include authoritative progress timeline container');
        });
    });

    describe('2. Recruiter Sidebar & Cross-Linking Integration', () => {
        const sidebarPath = path.resolve(__dirname, '../app/recruiter/layout/sidebar/sidebar.js');
        const sidebar = fs.readFileSync(sidebarPath, 'utf-8');

        it('includes navigation item for Referral Pipeline in recruiter sidebar', () => {
            assert.ok(sidebar.includes('/app/recruiter/referrals/pipeline.html'), 'Sidebar must contain link to pipeline.html');
            assert.ok(sidebar.includes('Referral Pipeline'), 'Sidebar must display Referral Pipeline label');
        });

        const referralsHtmlPath = path.resolve(__dirname, '../app/recruiter/referrals/referrals.html');
        const referralsHtml = fs.readFileSync(referralsHtmlPath, 'utf-8');

        it('includes sub-navigation tab in referrals.html cross-linking to pipeline.html', () => {
            assert.ok(referralsHtml.includes('/app/recruiter/referrals/pipeline.html'), 'Campaigns page must link to pipeline.html');
            assert.ok(referralsHtml.includes('Referral Pipeline Monitoring'), 'Campaigns page must display pipeline monitoring tab');
        });
    });

    describe('3. API Client Layer Contract', () => {
        it('exports required pipeline API methods', () => {
            assert.equal(typeof pipelineApi.getPipelineSummary, 'function', 'getPipelineSummary must be defined');
            assert.equal(typeof pipelineApi.listPipeline, 'function', 'listPipeline must be defined');
            assert.equal(typeof pipelineApi.getPipelineDetail, 'function', 'getPipelineDetail must be defined');
            assert.equal(typeof pipelineApi.getPipelineTimeline, 'function', 'getPipelineTimeline must be defined');
        });

        it('constructs correct query parameters for listPipeline with filters', async () => {
            let capturedUrl = '';
            const originalFetch = globalThis.fetch;
            globalThis.fetch = async (url) => {
                capturedUrl = url;
                return {
                    ok: true,
                    json: async () => ({ success: true, data: { content: [], totalElements: 0 } })
                };
            };

            try {
                await pipelineApi.listPipeline({
                    companyId: 42,
                    search: 'Alice',
                    stage: 'IN_EVALUATION',
                    attentionOnly: true,
                    page: 1,
                    size: 25,
                    sortBy: 'submittedAt',
                    direction: 'DESC'
                });

                assert.ok(capturedUrl.includes('/api/v1/referrals/pipeline'), 'URL must match endpoint');
                assert.ok(capturedUrl.includes('companyId=42'), 'Must include companyId');
                assert.ok(capturedUrl.includes('search=Alice'), 'Must include search');
                assert.ok(capturedUrl.includes('stage=IN_EVALUATION'), 'Must include stage');
                assert.ok(capturedUrl.includes('attentionOnly=true'), 'Must include attentionOnly');
                assert.ok(capturedUrl.includes('page=1'), 'Must include page');
                assert.ok(capturedUrl.includes('size=25'), 'Must include size');
            } finally {
                globalThis.fetch = originalFetch;
            }
        });

        it('handles detail and timeline fetching with submission ID and company ID', async () => {
            const capturedUrls = [];
            const originalFetch = globalThis.fetch;
            globalThis.fetch = async (url) => {
                capturedUrls.push(url);
                return {
                    ok: true,
                    json: async () => ({ success: true, data: { submissionId: 99 } })
                };
            };

            try {
                await pipelineApi.getPipelineDetail(99, 42);
                await pipelineApi.getPipelineTimeline(99, 42);

                assert.ok(capturedUrls[0].includes('/api/v1/referrals/pipeline/99?companyId=42'), 'Detail URL must include submission ID and company ID');
                assert.ok(capturedUrls[1].includes('/api/v1/referrals/pipeline/99/timeline?companyId=42'), 'Timeline URL must include submission ID and company ID');
            } finally {
                globalThis.fetch = originalFetch;
            }
        });
    });

    describe('4. Financial Non-Interference & Security Boundaries', () => {
        const pipelineJsPath = path.resolve(__dirname, '../app/recruiter/referrals/pipeline.js');
        const pipelineJs = fs.readFileSync(pipelineJsPath, 'utf-8');

        it('pipeline UI does not execute credit issuance, balance alterations, or ledger transactions', () => {
            assert.ok(!pipelineJs.includes('/api/v1/credits/award'), 'Must not call credit award endpoints');
            assert.ok(!pipelineJs.includes('/api/v1/credits/reserve'), 'Must not call credit reserve endpoints');
            assert.ok(!pipelineJs.includes('/api/v1/credits/redeem'), 'Must not call credit redeem endpoints');
            assert.ok(!pipelineJs.includes('grantCredits'), 'Must not invoke credit granting logic');
            assert.ok(!pipelineJs.includes('adjustBalance'), 'Must not invoke balance adjustment logic');
        });
    });
});

