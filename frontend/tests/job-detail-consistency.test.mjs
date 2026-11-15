import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

describe('Module 31 — Canonical Job Details Page & Search-to-Detail Data Consistency', () => {

    const htmlContent = fs.readFileSync(path.resolve('frontend/app/user/job-detail/job-detail.html'), 'utf-8');
    const jsContent = fs.readFileSync(path.resolve('frontend/app/user/job-detail/job-detail.js'), 'utf-8');
    const apiContent = fs.readFileSync(path.resolve('frontend/app/user/job-detail/job-detail.api.js'), 'utf-8');
    const jobsJsContent = fs.readFileSync(path.resolve('frontend/app/user/jobs/jobs.js'), 'utf-8');

    it('Scenario 1: Canonical modern endpoint /api/v1/jobs/{id} is prioritized in job-detail.api.js', () => {
        // Must prioritize /api/v1/jobs/${jobId}
        assert.ok(apiContent.includes('/api/v1/jobs/${jobId}'), 'Must prioritize /api/v1/jobs/${jobId}');
        // Must maintain legacy fallback
        assert.ok(apiContent.includes('/api/jobs/${jobId}/details'), 'Must maintain legacy fallback');
        // Must throw structured error with status
        assert.ok(apiContent.includes('error.status = response.status;'), 'Must preserve HTTP response status on error');
    });

    it('Scenario 2: job-detail.js invokes jobDetailApi.getJobDetail and validates numeric job ID', () => {
        assert.ok(jsContent.includes('jobDetailApi.getJobDetail'), 'Must invoke jobDetailApi.getJobDetail');
        assert.ok(jsContent.includes('/^\\d+$/') || jsContent.includes('/^\\d+$/.test(jobId.trim())'), 'Must validate job ID format');
    });

    it('Scenario 3: Honest missing field handling (no fake Competitive or fabricated company descriptions)', () => {
        // No fabricated fallback descriptions
        assert.ok(!jsContent.includes('is seeking an experienced ${jobTitle} to join their team'), 'Must not synthesize fake opportunity descriptions');
        assert.ok(jsContent.includes('No detailed description was provided for this job posting.'), 'Must provide honest description fallback');

        // Honest salary fallbacks
        assert.ok(!jsContent.includes("'Competitive Compensation'"), 'Must not invent Competitive Compensation');
        assert.ok(jsContent.includes("'Salary negotiable'") && jsContent.includes("'Salary not disclosed'"), 'Must format undisclosed salaries honestly');
    });

    it('Scenario 4: Error states are differentiated between 404, 401/403, and server errors', () => {
        // Differentiated error rendering
        assert.ok(jsContent.includes('status === 401 || status === 403'), 'Must handle 401/403 restricted access');
        assert.ok(jsContent.includes('Access Restricted'), 'Must display Access Restricted banner for unpublished/unauthorized jobs');
        assert.ok(jsContent.includes('Job not found'), 'Must display Job not found for 404');
        assert.ok(jsContent.includes('Unable to load job details'), 'Must display server error state with retry button');
    });

    it('Scenario 5: Closed, expired, and applied lifecycle states render honest notification banners', () => {
        // Applications closed banner
        assert.ok(jsContent.includes('Applications are closed for this role'), 'Must render Applications closed banner');
        assert.ok(jsContent.includes('Applications Closed'), 'Easy apply button must indicate Applications Closed');

        // Applied banner
        assert.ok(jsContent.includes('You have applied to this position'), 'Must render You have applied banner');
        assert.ok(jsContent.includes('✓ Applied'), 'Apply button must show applied checkmark');

        // Candidate sidebar status card
        assert.ok(jsContent.includes('jd-side-status-card'), 'Must render sidebar status card');
        assert.ok(!jsContent.includes('onclick="alert(\'Opening job post editor...\')"'), 'Must not display recruiter Edit job button to candidates');
    });

    it('Scenario 6: Search context preservation and return URL resolution', () => {
        // Exported resolveReturnUrl
        assert.ok(jsContent.includes('export function resolveReturnUrl()'), 'Must export resolveReturnUrl');
        assert.ok(jsContent.includes('hyrr_last_jobs_search_url'), 'Must check hyrr_last_jobs_search_url in sessionStorage');
        assert.ok(jsContent.includes('document.referrer'), 'Must inspect document.referrer as fallback');

        // jobs.js updates search context in sessionStorage
        assert.ok(jobsJsContent.includes("sessionStorage.setItem('hyrr_last_jobs_search_url', window.location.href)"), 'jobs.js must save current search URL to sessionStorage');

        // jobs.js links directly to canonical job-detail.html
        assert.ok(jobsJsContent.includes('/app/user/job-detail/job-detail.html?id='), 'jobs.js must link to canonical job-detail.html');
        assert.ok(!jobsJsContent.includes('/app/user/jobs/job-detail/job-detail.html?id='), 'jobs.js must not retain legacy nested links');
    });
});

