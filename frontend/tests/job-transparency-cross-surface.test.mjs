import test from 'node:test';
import assert from 'node:assert/strict';
import { renderJobCardHTML } from '../app/user/jobs/job-card.render.js';
import { renderJobDetailHTML } from '../app/user/jobs/job-detail/job-detail.render.js';

test('Module 20 — Salary and Employment Transparency Across Search Cards & Job Details', async (t) => {

    await t.test('1. Search & Recommendation Card Transparency Rendering', async (t2) => {
        await t2.test('renders authoritative salary, workplace, and employment pills on card', () => {
            const job = {
                id: '2001',
                title: 'Senior Staff Engineer',
                company: 'Fintech Scale Inc',
                location: 'Bengaluru, India',
                compensation: {
                    displayLabel: '₹3,500,000 - ₹5,000,000 / year'
                },
                workplaceArrangement: {
                    workModeDisplay: 'Hybrid',
                    employmentTypeDisplay: 'Full-time'
                },
                requirementsSummary: {
                    experienceRangeFormatted: '5-9 yrs',
                    isFresherEligible: false
                }
            };

            const html = renderJobCardHTML(job);
            assert.ok(html.includes('₹3,500,000 - ₹5,000,000 / year'), 'Card should render formatted salary range');
            assert.ok(html.includes('Hybrid'), 'Card should render Hybrid workplace pill');
            assert.ok(html.includes('Full-time'), 'Card should render Full-time employment pill');
            assert.ok(html.includes('5-9 yrs'), 'Card should render 5-9 yrs experience pill');
        });

        await t2.test('renders Fresher Friendly pill on card for entry-level jobs', () => {
            const job = {
                id: '2002',
                title: 'Associate Engineer Trainee',
                company: 'NextGen Systems',
                location: 'Remote',
                compensation: {
                    displayLabel: '₹600,000 - ₹800,000 / year'
                },
                workplaceArrangement: {
                    workModeDisplay: 'Remote',
                    employmentTypeDisplay: 'Full-time'
                },
                requirementsSummary: {
                    isFresherEligible: true
                }
            };

            const html = renderJobCardHTML(job);
            assert.ok(html.includes('Fresher Friendly'), 'Card should render Fresher Friendly pill');
        });

        await t2.test('renders "Salary not disclosed" on card when employer chooses confidential disclosure', () => {
            const job = {
                id: '2003',
                title: 'VP of Engineering',
                company: 'Stealth Startup',
                location: 'Mumbai, India',
                isSalaryDisclosed: false,
                workplaceArrangement: {
                    workModeDisplay: 'On-site',
                    employmentTypeDisplay: 'Full-time'
                }
            };

            const html = renderJobCardHTML(job);
            assert.ok(html.includes('Salary not disclosed'), 'Card should render Salary not disclosed');
            assert.ok(!html.includes('₹0'), 'Must not invent ₹0 fallback');
        });
    });

    await t.test('2. Cross-Surface Semantic Consistency', async (t2) => {
        await t2.test('both card and detail page present identical salary and workplace values', () => {
            const job = {
                id: '2004',
                title: 'Principal Backend Engineer',
                company: 'Global Retail Cloud',
                location: 'Hyderabad, India',
                compensation: {
                    displayLabel: '₹4,00,000 / month'
                },
                workplaceArrangement: {
                    workModeDisplay: 'Hybrid',
                    employmentTypeDisplay: 'Full-time'
                },
                requirementsSummary: {
                    experienceRangeFormatted: '8-12 yrs',
                    isFresherEligible: false
                }
            };

            const cardHtml = renderJobCardHTML(job);
            const detailHtml = renderJobDetailHTML(job);

            // Both surfaces must contain the exact same salary and workplace values
            assert.ok(cardHtml.includes('₹4,00,000 / month'), 'Card must show ₹4,00,000 / month');
            assert.ok(detailHtml.includes('₹4,00,000 / month'), 'Detail page must show ₹4,00,000 / month');

            assert.ok(cardHtml.includes('Hybrid'), 'Card must show Hybrid');
            assert.ok(detailHtml.includes('Hybrid'), 'Detail page must show Hybrid');
        });
    });
});

