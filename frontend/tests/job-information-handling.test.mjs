import test from 'node:test';
import assert from 'node:assert/strict';
import { renderJobDetailHTML } from '../app/user/jobs/job-detail/job-detail.render.js';

test('Module 19 — Missing, Unavailable, Unverified & Conflicting Information Frontend Test Suite', async (t) => {

    await t.test('1. Truthful Information State Display', async (t2) => {
        await t2.test('renders truthful "Salary not disclosed by employer" when salary is undisclosed', () => {
            const job = {
                id: '1901',
                title: 'Confidential Finance Director',
                company: 'Private Capital LLC',
                location: 'Mumbai, India',
                isSalaryDisclosed: false,
                informationHandling: {
                    hasConflictingInformation: false,
                    fields: {
                        salary: {
                            fieldName: 'salary',
                            state: 'UNDISCLOSED',
                            displayValue: 'Salary not disclosed by employer'
                        }
                    }
                }
            };

            const html = renderJobDetailHTML(job);
            assert.ok(html.includes('Salary not disclosed by employer'), 'Should render truthful undisclosed salary label');
            assert.ok(!html.includes('₹0'), 'Must not invent ₹0 default');
        });

        await t2.test('renders Clarification Notice banner when job has conflicting information', () => {
            const job = {
                id: '1902',
                title: 'Data Platform Engineer',
                company: 'Fast Data Corp',
                location: 'Remote',
                informationHandling: {
                    hasConflictingInformation: true,
                    candidateNotice: 'Some job details require clarification with the hiring team.'
                }
            };

            const html = renderJobDetailHTML(job);
            assert.ok(html.includes('Needs Clarification'), 'Should render Needs Clarification indicator in header');
            assert.ok(html.includes('lk-clarification-banner'), 'Should render clarification notice banner');
            assert.ok(html.includes('Note for Applicants'), 'Should include friendly applicant note');
            assert.ok(html.includes('Some job details require clarification with the hiring team.'), 'Should display truthful candidate notice');
        });

        await t2.test('renders Employer Verification status truthfully in job overview', () => {
            const job = {
                id: '1903',
                title: 'Senior Frontend Architect',
                company: 'Verified Tech Inc',
                location: 'Bengaluru, India',
                informationHandling: {
                    hasConflictingInformation: false,
                    fields: {
                        companyVerification: {
                            fieldName: 'companyVerification',
                            state: 'VERIFIED',
                            displayValue: 'Verified Employer',
                            isVerified: true
                        }
                    }
                }
            };

            const html = renderJobDetailHTML(job);
            assert.ok(html.includes('Employer Verification:'), 'Should render Employer Verification label');
            assert.ok(html.includes('Verified Employer'), 'Should render Verified Employer status');
        });
    });

    await t.test('2. Prevention of Misleading Defaults', async (t2) => {
        await t2.test('does not invent ₹0 or 0 years when attributes are missing', () => {
            const job = {
                id: '1904',
                title: 'Generic Role',
                company: 'Test Company',
                location: 'Remote',
                informationHandling: {
                    hasConflictingInformation: false,
                    fields: {
                        salary: {
                            fieldName: 'salary',
                            state: 'MISSING',
                            displayValue: 'Salary not provided'
                        },
                        experience: {
                            fieldName: 'experience',
                            state: 'MISSING',
                            displayValue: 'Experience not specified'
                        }
                    }
                }
            };

            const html = renderJobDetailHTML(job);
            assert.ok(html.includes('Salary not provided'), 'Should render Salary not provided');
            assert.ok(!html.includes('₹0'), 'Must not render ₹0');
            assert.ok(!html.includes('0 yrs'), 'Must not render 0 yrs default for missing experience');
        });
    });
});

