import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { renderJobDetailHTML } from '../../main/resources/static/app/user/jobs/job-detail/job-detail.render.js';

describe('Module 22 — Job Details, Employer Information & Job Transparency Frontend Test Suite', () => {

    describe('1. HTML Sanitization & Stored XSS Prevention', () => {
        it('safely escapes malicious job title and company scripts', () => {
            const maliciousJob = {
                id: 101,
                title: '<script>alert("pwned-title")</script>',
                company: '<img src=x onerror=alert("pwned-company")>',
                location: '<script>alert("loc")</script>',
                description: '<script>evil()</script>Normal Description',
                salaryDisplay: 'Competitive'
            };

            const html = renderJobDetailHTML(maliciousJob);

            assert.ok(!html.includes('<script>alert("pwned-title")</script>'), 'Title script must not be rendered raw');
            assert.ok(html.includes('&lt;script&gt;alert(&quot;pwned-title&quot;)&lt;/script&gt;'), 'Title script must be safely escaped');
            assert.ok(!html.includes('<img src=x onerror=alert("pwned-company")>'), 'Company XSS must not be rendered raw');
            assert.ok(html.includes('&lt;img src=x onerror=alert(&quot;pwned-company&quot;)&gt;'), 'Company XSS must be escaped');
            assert.ok(!html.includes('<script>evil()</script>'), 'Description script must not be rendered raw');
        });
    });

    describe('2. Employer Transparency & Verified Badge', () => {
        it('renders verified employer badge when employer is verified', () => {
            const verifiedJob = {
                id: 102,
                title: 'Senior Software Engineer',
                company: 'Acme Cloud Technologies',
                employer: {
                    name: 'Acme Cloud Technologies',
                    isVerified: true,
                    industry: 'Cloud Infrastructure'
                }
            };

            const html = renderJobDetailHTML(verifiedJob);

            assert.ok(html.includes('title="Verified Employer"'), 'Verified badge should be rendered for verified employer');
        });

        it('omits verified employer badge when employer is unverified', () => {
            const unverifiedJob = {
                id: 103,
                title: 'Junior Developer',
                company: 'Startup Co',
                employer: {
                    name: 'Startup Co',
                    isVerified: false
                }
            };

            const html = renderJobDetailHTML(unverifiedJob);

            assert.ok(!html.includes('title="Verified Employer"'), 'Verified badge must NOT be rendered for unverified employer');
        });
    });

    describe('3. Compensation Transparency & Salary Masking', () => {
        it('displays confidential compensation note when salary is not disclosed', () => {
            const confidentialJob = {
                id: 104,
                title: 'Lead Architect',
                company: 'Enterprise Corp',
                isSalaryDisclosed: false,
                salaryDisplay: 'Competitive'
            };

            const html = renderJobDetailHTML(confidentialJob);

            assert.ok(html.includes('Compensation &amp; Transparency'), 'Transparency box should be present');
            assert.ok(html.includes('Competitive'), 'Display salary should be Competitive');
            assert.ok(html.includes('Salary for this position is confidential'), 'Confidential message should be displayed');
        });

        it('displays structured salary range when salary is disclosed', () => {
            const disclosedJob = {
                id: 105,
                title: 'Frontend Engineer',
                company: 'Fintech Solutions',
                isSalaryDisclosed: true,
                salaryDisplay: '$130,000 - $160,000 / year'
            };

            const html = renderJobDetailHTML(disclosedJob);

            assert.ok(html.includes('$130,000 - $160,000 / year'), 'Structured salary range must be rendered');
            assert.ok(html.includes('Policy: Disclosed'), 'Disclosed policy label must be present');
        });
    });

    describe('4. Application Workflow Integration & Status Reflection', () => {
        it('renders disabled "✓ Applied" button when user already applied', () => {
            const appliedJob = {
                id: 106,
                title: 'DevOps Engineer',
                company: 'Cloud Corp',
                hasApplied: true,
                applicationStatus: 'UNDER_REVIEW'
            };

            const html = renderJobDetailHTML(appliedJob);

            assert.ok(html.includes('✓ Applied (UNDER_REVIEW)'), 'Button should display applied state and status');
            assert.ok(html.includes('disabled'), 'Applied button must be disabled');
        });

        it('renders "Apply on Company Site" when externalApplyUrl is provided', () => {
            const externalJob = {
                id: 107,
                title: 'Product Designer',
                company: 'Creative Studio',
                hasApplied: false,
                externalApplyUrl: 'https://creativestudio.com/jobs/designer'
            };

            const html = renderJobDetailHTML(externalJob);

            assert.ok(html.includes('href="https://creativestudio.com/jobs/designer"'), 'External apply link must be rendered');
            assert.ok(html.includes('Apply on Company Site ↗'), 'External apply button label must be rendered');
            assert.ok(html.includes('rel="noopener noreferrer"'), 'Security rel attribute must be present');
        });

        it('renders "Easy Apply" when candidate can apply directly', () => {
            const internalJob = {
                id: 108,
                title: 'Security Analyst',
                company: 'Cyber Defenders',
                hasApplied: false,
                canApply: true
            };

            const html = renderJobDetailHTML(internalJob);

            assert.ok(html.includes('⚡ Easy Apply'), 'Easy Apply button must be rendered');
        });

        it('renders "Applications Closed" when job cannot be applied to', () => {
            const closedJob = {
                id: 109,
                title: 'Archived Position',
                company: 'Old Corp',
                hasApplied: false,
                canApply: false
            };

            const html = renderJobDetailHTML(closedJob);

            assert.ok(html.includes('Applications Closed'), 'Closed status button must be rendered');
            assert.ok(html.includes('disabled'), 'Closed button must be disabled');
        });
    });

    describe('5. Starred Jobs State Reflection', () => {
        it('reflects starred bookmark status in save button', () => {
            const starredJob = {
                id: 110,
                title: 'Backend Engineer',
                company: 'Tech Giant',
                isStarred: true
            };

            const html = renderJobDetailHTML(starredJob);

            assert.ok(html.includes('✓ Saved'), 'Save button must indicate saved state');
            assert.ok(html.includes('Saved ✓'), 'Menu item must indicate saved state');
        });

        it('reflects unstarred bookmark status in save button', () => {
            const unstarredJob = {
                id: 111,
                title: 'QA Engineer',
                company: 'Test Labs',
                isStarred: false
            };

            const html = renderJobDetailHTML(unstarredJob);

            assert.ok(html.includes('>Save<') || html.includes('>Save job<'), 'Save button must prompt user to save');
        });
    });

});
