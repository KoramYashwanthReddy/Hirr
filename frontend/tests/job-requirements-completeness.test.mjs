import test from 'node:test';
import assert from 'node:assert/strict';
import { renderJobDetailHTML } from '../app/user/jobs/job-detail/job-detail.render.js';

test('Module 18 — Job Requirements & Completeness Frontend Test Suite', async (t) => {

    await t.test('1. Structured Requirements & Completeness Rendering', async (t2) => {
        await t2.test('renders canonical Benefits & Perks section and Completeness indicator', () => {
            const job = {
                id: '1801',
                title: 'Senior Java Backend Engineer',
                company: 'FinTech Cloud Inc',
                location: 'Bengaluru, India',
                requirementsSummary: {
                    minExperienceYears: 3,
                    maxExperienceYears: 6,
                    experienceRangeFormatted: '3-6 yrs',
                    isFresherEligible: false,
                    completenessStatus: 'COMPLETE',
                    completenessScore: 90,
                    benefitsList: ['Comprehensive Health Insurance', '401(k) / PF Match', 'Flexible Working Hours']
                }
            };

            const html = renderJobDetailHTML(job);
            assert.ok(html.includes('Benefits &amp; Perks'), 'Should render Benefits & Perks section heading');
            assert.ok(html.includes('Comprehensive Health Insurance'), 'Should render health insurance benefit');
            assert.ok(html.includes('401(k) / PF Match'), 'Should render PF match benefit');
            assert.ok(html.includes('Requirement Completeness'), 'Should render Requirement Completeness label');
            assert.ok(html.includes('COMPLETE'), 'Should render COMPLETE status');
            assert.ok(html.includes('90/100'), 'Should render score');
            assert.ok(!html.includes('Fresher Friendly'), 'Non-fresher job should not render Fresher Friendly badge');
        });

        await t2.test('renders Fresher Friendly badge for entry-level jobs', () => {
            const job = {
                id: '1802',
                title: 'Associate Software Developer',
                company: 'Innovate Labs',
                location: 'Remote',
                requirementsSummary: {
                    minExperienceYears: 0,
                    maxExperienceYears: 1,
                    experienceRangeFormatted: '0-1 yrs (Fresher Friendly)',
                    isFresherEligible: true,
                    completenessStatus: 'COMPLETE',
                    completenessScore: 85,
                    benefitsList: ['Mentorship Program', 'Health Coverage']
                }
            };

            const html = renderJobDetailHTML(job);
            assert.ok(html.includes('Fresher Friendly'), 'Fresher job should display Fresher Friendly pill');
            assert.ok(html.includes('0-1 yrs (Fresher Friendly)'), 'Experience range should reflect fresher friendliness');
        });
    });

    await t.test('2. Resilient Fallback to Legacy Attributes', async (t2) => {
        await t2.test('safely falls back to legacy benefits and experience formatting when requirementsSummary is absent', () => {
            const legacyJob = {
                id: '1803',
                title: 'Backend Developer',
                company: 'Legacy Systems Ltd',
                location: 'Hyderabad, India',
                minExperienceYears: 2,
                maxExperienceYears: 4,
                benefits: 'Health Insurance, Annual Bonus',
                educationRequirement: 'B.Tech or equivalent'
            };

            const html = renderJobDetailHTML(legacyJob);
            assert.ok(html.includes('Benefits &amp; Perks'), 'Should fallback to rendering benefits section from legacy field');
            assert.ok(html.includes('Health Insurance'), 'Should render legacy benefit item');
            assert.ok(html.includes('Annual Bonus'), 'Should render legacy bonus item');
            assert.ok(html.includes('2 - 4 years'), 'Should render legacy experience format');
        });
    });
});

