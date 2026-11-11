import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

// Import Module 11 UI components & API client
import {
    escapeHtml,
    renderCampaignJobs
} from '../app/admin/referral/campaigns.js';

import { referralCampaignsApi } from '../app/admin/referral/campaigns.api.js';

describe('Module 11: Job-Specific Referral Campaign Configuration UI & API Tests', () => {

    it('campaigns.html contains Module 11 elements for job associations', () => {
        const htmlPath = path.resolve(__dirname, '../app/admin/referral/campaigns.html');
        assert.ok(fs.existsSync(htmlPath), 'campaigns.html must exist');

        const html = fs.readFileSync(htmlPath, 'utf-8');
        assert.ok(html.includes('drawer-associated-jobs-list'), 'Must contain jobs list container');
        assert.ok(html.includes('drawer-jobs-count-badge'), 'Must contain jobs count badge');
        assert.ok(html.includes('btn-open-associate-job'), 'Must contain associate job trigger button');
        assert.ok(html.includes('modal-associate-job'), 'Must contain associate job modal');
        assert.ok(html.includes('form-associate-job'), 'Must contain associate job form');
        assert.ok(html.includes('input-search-available-jobs'), 'Must contain search input for available jobs');
        assert.ok(html.includes('available-jobs-results'), 'Must contain available jobs search results container');
        assert.ok(html.includes('modal-edit-job'), 'Must contain edit job association modal');
        assert.ok(html.includes('form-edit-job'), 'Must contain edit job association form');
    });

    it('renderCampaignJobs displays empty message when no jobs are associated', () => {
        // Minimal simulated DOM element
        const fakeContainer = { innerHTML: '' };
        globalThis.document = {
            getElementById: (id) => (id === 'drawer-associated-jobs-list' ? fakeContainer : null)
        };

        renderCampaignJobs([], 100, 1);
        assert.ok(fakeContainer.innerHTML.includes('No jobs currently associated'));
    });

    it('renderCampaignJobs renders cards for associated jobs with eligibility badges and action buttons', () => {
        const fakeContainer = {
            innerHTML: '',
            querySelectorAll: () => []
        };
        globalThis.document = {
            getElementById: (id) => (id === 'drawer-associated-jobs-list' ? fakeContainer : null)
        };

        const mockJobs = [
            {
                id: 1,
                jobId: 501,
                jobTitle: 'Senior Cloud Architect',
                jobDepartment: 'Infrastructure',
                jobLocation: 'San Francisco, CA',
                jobStatus: 'ACTIVE',
                associationStatus: 'ACTIVE',
                employmentType: 'FULL_TIME',
                openingsCount: 3,
                displayPriority: 10,
                customNotes: 'High priority Q3 hire',
                eligibleForReferral: true,
                eligibilityReason: 'Active and open for candidate referrals'
            },
            {
                id: 2,
                jobId: 502,
                jobTitle: 'Draft Engineering Role',
                jobDepartment: 'Engineering',
                jobLocation: 'Remote',
                jobStatus: 'DRAFT',
                associationStatus: 'ACTIVE',
                employmentType: 'FULL_TIME',
                openingsCount: 1,
                displayPriority: 0,
                customNotes: null,
                eligibleForReferral: false,
                eligibilityReason: "Job status is 'DRAFT' (must be ACTIVE or PUBLISHED)"
            }
        ];

        renderCampaignJobs(mockJobs, 100, 1);

        assert.ok(fakeContainer.innerHTML.includes('Senior Cloud Architect'));
        assert.ok(fakeContainer.innerHTML.includes('Draft Engineering Role'));
        assert.ok(fakeContainer.innerHTML.includes('✓ Eligible for referrals'));
        assert.ok(fakeContainer.innerHTML.includes('✗ Job status is &#39;DRAFT&#39;'));
        assert.ok(fakeContainer.innerHTML.includes('High priority Q3 hire'));
        assert.ok(fakeContainer.innerHTML.includes('btn-edit-assoc-job'));
        assert.ok(fakeContainer.innerHTML.includes('btn-remove-assoc-job'));
    });

    it('referralCampaignsApi dispatches correct HTTP requests for Module 11', async () => {
        let calledUrl = '';
        let calledMethod = '';
        let calledBody = null;

        globalThis.fetch = async (url, options = {}) => {
            calledUrl = url;
            calledMethod = options.method || 'GET';
            calledBody = options.body ? JSON.parse(options.body) : null;
            return {
                ok: true,
                status: 200,
                json: async () => ({ success: true, data: { test: true } })
            };
        };

        // 1. getCampaignJobs
        await referralCampaignsApi.getCampaignJobs(100, 1, 'ACTIVE');
        assert.ok(calledUrl.includes('/api/v1/referrals/campaigns/100/jobs?companyId=1&status=ACTIVE'));
        assert.equal(calledMethod, 'GET');

        // 2. associateJobToCampaign
        await referralCampaignsApi.associateJobToCampaign(100, { jobId: 501, displayPriority: 5 }, 1);
        assert.ok(calledUrl.includes('/api/v1/referrals/campaigns/100/jobs?companyId=1'));
        assert.equal(calledMethod, 'POST');
        assert.equal(calledBody.jobId, 501);
        assert.equal(calledBody.displayPriority, 5);

        // 3. updateCampaignJob
        await referralCampaignsApi.updateCampaignJob(100, 501, { displayPriority: 25 }, 1);
        assert.ok(calledUrl.includes('/api/v1/referrals/campaigns/100/jobs/501?companyId=1'));
        assert.equal(calledMethod, 'PUT');
        assert.equal(calledBody.displayPriority, 25);

        // 4. removeCampaignJob
        await referralCampaignsApi.removeCampaignJob(100, 501, 1);
        assert.ok(calledUrl.includes('/api/v1/referrals/campaigns/100/jobs/501?companyId=1'));
        assert.equal(calledMethod, 'DELETE');

        // 5. getAvailableJobsForCampaign
        await referralCampaignsApi.getAvailableJobsForCampaign(100, { companyId: 1, query: 'Backend', page: 0, size: 10 });
        assert.ok(calledUrl.includes('/api/v1/referrals/campaigns/100/available-jobs?companyId=1&query=Backend&page=0&size=10'));
        assert.equal(calledMethod, 'GET');
    });
});

