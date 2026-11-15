import test from 'node:test';
import assert from 'node:assert/strict';
import { renderJobDetailHTML } from '../app/user/jobs/job-detail/job-detail.render.js';

test('Module 16 — Salary Disclosure & Compensation Standardization Frontend Test Suite', async (t) => {

    await t.test('1. Disclosed Compensation Rendering', async (t2) => {
        await t2.test('renders formatted annual salary range accurately from compensation DTO', () => {
            const job = {
                id: '1601',
                title: 'Senior Distributed Systems Engineer',
                company: 'Stripe Technologies',
                location: 'San Francisco, CA',
                compensation: {
                    disclosureStatus: 'DISCLOSED',
                    salaryMin: 3500000,
                    salaryMax: 5000000,
                    currency: 'INR',
                    period: 'ANNUAL',
                    displayLabel: '₹3,500,000 - ₹5,000,000 / yr'
                }
            };

            const html = renderJobDetailHTML(job);
            assert.ok(html.includes('₹3,500,000 - ₹5,000,000 / yr'), 'Should render canonical display label');
        });

        await t2.test('renders hourly compensation accurately', () => {
            const job = {
                id: '1602',
                title: 'Security Consultant',
                company: 'Fintech Corp',
                location: 'Remote',
                compensation: {
                    disclosureStatus: 'DISCLOSED',
                    salaryMin: 85,
                    salaryMax: 85,
                    currency: 'USD',
                    period: 'HOUR',
                    displayLabel: '$85 / hr'
                }
            };

            const html = renderJobDetailHTML(job);
            assert.ok(html.includes('$85 / hr'), 'Should render hourly rate');
        });
    });

    await t.test('2. Confidential & Undisclosed Compensation', async (t2) => {
        await t2.test('renders "Salary not disclosed" when compensation is confidential', () => {
            const job = {
                id: '1603',
                title: 'VP Engineering',
                company: 'Confidential Employer',
                location: 'New York, NY',
                compensation: {
                    disclosureStatus: 'NOT_DISCLOSED',
                    displayLabel: 'Salary not disclosed',
                    isMaskedForPublic: true
                }
            };

            const html = renderJobDetailHTML(job);
            assert.ok(html.includes('Salary not disclosed'), 'Should display confidential salary label');
            assert.ok(!html.includes('₹0'), 'Should never render zero as placeholder');
        });
    });

    await t.test('3. Legacy & Fallback Compatibility', async (t2) => {
        await t2.test('safely falls back when compensation object is missing', () => {
            const legacyJob = {
                id: '1604',
                title: 'Frontend Developer',
                company: 'Legacy Startup',
                location: 'Remote',
                salaryDisplay: '₹1,200,000 - ₹1,800,000'
            };

            const html = renderJobDetailHTML(legacyJob);
            assert.ok(html.includes('₹1,200,000 - ₹1,800,000'), 'Should safely fall back to legacy salaryDisplay');
        });
    });
});

