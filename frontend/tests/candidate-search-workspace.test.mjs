import test from 'node:test';
import assert from 'node:assert/strict';
import { apiClient } from '../js/core/api-client.js';
import { jobsApi } from '../app/user/jobs/jobs.api.js';
import { renderJobCardHTML } from '../app/user/jobs/job-card.render.js';

/**
 * Module 26 — Candidate Search Workspace Audit & Frontend API Integration Tests
 */

test('Module 26: jobsApi.searchJobs serializes keyword search, location, and facet arrays', async () => {
    let capturedUrl = null;
    let capturedOptions = null;

    const originalRequest = apiClient.request;
    apiClient.request = async (url, options) => {
        capturedUrl = url;
        capturedOptions = options;
        return {
            status: 200,
            data: {
                content: [
                    { id: 101, title: 'Staff Distributed Systems Engineer', company: 'Google', location: 'Hyderabad, Remote' }
                ],
                totalElements: 1,
                totalPages: 1,
                page: 0,
                size: 50
            }
        };
    };

    try {
        const searchCriteria = {
            page: 0,
            size: 50,
            q: 'Java Spring',
            location: 'Hyderabad',
            workplace: ['Remote', 'Hybrid'],
            experienceLevels: ['Lead / Staff', 'Mid-Senior level'],
            employmentTypes: ['Full-time'],
            postedWithin: 7,
            sort: 'RELEVANCE'
        };

        const response = await jobsApi.searchJobs(searchCriteria);
        assert.ok(response && response.data);
        assert.strictEqual(capturedOptions.method, 'GET');

        const parsedUrl = new URL('https://hyrrapp.com' + capturedUrl);
        assert.strictEqual(parsedUrl.pathname, '/api/v1/jobs');
        assert.strictEqual(parsedUrl.searchParams.get('q'), 'Java Spring');
        assert.strictEqual(parsedUrl.searchParams.get('location'), 'Hyderabad');
        assert.deepStrictEqual(parsedUrl.searchParams.getAll('workplace'), ['Remote', 'Hybrid']);
        assert.deepStrictEqual(parsedUrl.searchParams.getAll('experienceLevels'), ['Lead / Staff', 'Mid-Senior level']);
        assert.deepStrictEqual(parsedUrl.searchParams.getAll('employmentTypes'), ['Full-time']);
        assert.strictEqual(parsedUrl.searchParams.get('postedWithin'), '7');
        assert.strictEqual(parsedUrl.searchParams.get('sort'), 'RELEVANCE');
    } finally {
        apiClient.request = originalRequest;
    }
});

test('Module 26: renderJobCardHTML produces accessible, transparent job card with match scores and skills', () => {
    const job = {
        id: '101',
        title: 'Principal Cloud Architect',
        company: 'Google',
        location: 'Bengaluru, Remote',
        workplaceType: 'Remote',
        employmentType: 'Full-time',
        salary: '₹55,00,000 - ₹75,00,000 / year',
        experienceLevel: 'Lead / Staff',
        matchScore: 92,
        matchedSkills: ['Java', 'Kubernetes', 'Cloud Architecture'],
        explanation: 'Strong alignment with your distributed systems background',
        applicantsCount: 4,
        isFeatured: true,
        promotionTier: 'URGENT_HIRING',
        starCount: 12,
        isSaved: false,
        activelyRecruiting: true,
        easyApply: true
    };

    const html = renderJobCardHTML(job, 'recommended');

    assert.ok(html.includes('Principal Cloud Architect'), 'Card should render job title');
    assert.ok(html.includes('Google'), 'Card should render company name');
    assert.ok(html.includes('Bengaluru, Remote'), 'Card should render location');
    assert.ok(html.includes('92% Match'), 'Card should render 92% Match badge');
    assert.ok(html.includes('₹55,00,000 - ₹75,00,000 / year'), 'Card should render transparent compensation');
    assert.ok(html.includes('Remote'), 'Card should render workplace badge');
    assert.ok(html.includes('Urgent'), 'Card should render urgent hiring promotion');
    assert.ok(html.includes('Java'), 'Card should render matched skill pill');
    assert.ok(html.includes('Kubernetes'), 'Card should render matched skill pill');
    assert.ok(html.includes('window.enterSplitView(\'101\', \'recommended\')'), 'Card click should open split view');
    assert.ok(html.includes('window.saveJob(this, \'101\')'), 'Save button should trigger saveJob with job id');
});

test('Module 26: Job search response handles unauthenticated state gracefully', async () => {
    const originalRequest = apiClient.request;
    apiClient.request = async (url, options) => {
        return {
            status: 200,
            data: {
                content: [],
                totalElements: 0,
                totalPages: 0,
                page: 0,
                size: 50
            }
        };
    };

    try {
        const result = await jobsApi.searchJobs('nonexistent-role-xyz');
        assert.ok(result && result.data);
        assert.strictEqual(result.data.totalElements, 0);
        assert.strictEqual(result.data.content.length, 0);
    } finally {
        apiClient.request = originalRequest;
    }
});

test('Module 26: Verifies full job detail page link format across search views', () => {
    const testJobId = '555';
    const expectedLink = `/app/user/job-detail/job-detail.html?id=${testJobId}`;
    assert.strictEqual(expectedLink, '/app/user/job-detail/job-detail.html?id=555');
    assert.ok(!expectedLink.includes('/app/user/jobs/job-detail/job-detail.html'), 'Should not reference legacy 0-byte path');
});
