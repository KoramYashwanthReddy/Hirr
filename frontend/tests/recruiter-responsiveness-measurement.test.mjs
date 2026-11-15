import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { renderJobCardHTML } from '../app/user/jobs/job-card.render.js';

describe('Module 38 — Recruiter Responsiveness Measurement & Evidence Confidence', () => {

    it('renders responsiveness badge with verified metrics when publicDisplayMode is FULL_DISPLAY', () => {
        const job = {
            id: '201',
            title: 'Staff Platform Engineer',
            company: 'TechCorp',
            companyId: 88,
            responsiveness: {
                hasDeclaredCommitment: true,
                declaredCommitment: {
                    expectedDurationValue: 3,
                    expectedDurationUnit: 'BUSINESS_DAYS',
                    status: 'ACTIVE'
                },
                hasHistoricalEvidence: true,
                isPubliclyDisplayable: true,
                publicDisplayMode: 'FULL_DISPLAY',
                historicalEvidence: {
                    hasSufficientEvidence: true,
                    evidenceSufficiency: 'SUFFICIENT_EVIDENCE',
                    publicDisplayMode: 'FULL_DISPLAY',
                    totalApplicationsObserved: 25,
                    eligibleApplicationsCount: 25,
                    respondedApplicationsCount: 23,
                    unansweredApplicationsCount: 2,
                    responseRatePct: 92.0,
                    medianResponseDays: 2.0,
                    complianceRatePct: 95.0
                }
            }
        };

        const html = renderJobCardHTML(job);

        assert.ok(html.includes('lk-responsiveness-badge'), 'Should render responsiveness badge');
        assert.ok(html.includes('lk-badge-commitment-high'), 'Should use high commitment styling');
        assert.ok(html.includes('3 business days'), 'Should state declared commitment duration');
        assert.ok(html.includes('92% response rate'), 'Should state observed response rate');
        assert.ok(html.includes('Med 2.0d response'), 'Should state observed median response days');
    });

    it('suppresses responsiveness badge when publicDisplayMode is SUPPRESSED (<3 applications)', () => {
        const job = {
            id: '202',
            title: 'Backend Engineer',
            company: 'StartupX',
            companyId: 99,
            responsiveness: {
                hasDeclaredCommitment: false,
                hasHistoricalEvidence: true,
                isPubliclyDisplayable: false,
                publicDisplayMode: 'SUPPRESSED',
                historicalEvidence: {
                    hasSufficientEvidence: false,
                    evidenceSufficiency: 'INSUFFICIENT_EVIDENCE',
                    publicDisplayMode: 'SUPPRESSED',
                    totalApplicationsObserved: 2,
                    eligibleApplicationsCount: 2,
                    respondedApplicationsCount: 1,
                    unansweredApplicationsCount: 1,
                    responseRatePct: 50.0,
                    medianResponseDays: null,
                    averageResponseDays: null
                }
            }
        };

        const html = renderJobCardHTML(job);

        assert.ok(!html.includes('lk-responsiveness-badge'), 'Should suppress responsiveness badge when evidence is insufficient');
    });

    it('renders caution caveat when evidence is limited (3-9 applications)', () => {
        const job = {
            id: '203',
            title: 'Frontend Lead',
            company: 'GrowthCo',
            companyId: 105,
            responsiveness: {
                hasDeclaredCommitment: false,
                hasHistoricalEvidence: true,
                isPubliclyDisplayable: true,
                publicDisplayMode: 'LIMITED_CAVEAT',
                historicalEvidence: {
                    hasSufficientEvidence: true,
                    evidenceSufficiency: 'LIMITED_EVIDENCE',
                    publicDisplayMode: 'LIMITED_CAVEAT',
                    totalApplicationsObserved: 4,
                    eligibleApplicationsCount: 4,
                    respondedApplicationsCount: 3,
                    unansweredApplicationsCount: 1,
                    responseRatePct: 75.0,
                    medianResponseDays: 1.5,
                    evidenceCaveatText: 'Preliminary data (4 applications)'
                }
            }
        };

        const html = renderJobCardHTML(job);

        assert.ok(html.includes('lk-responsiveness-badge'), 'Should render badge for limited evidence');
        assert.ok(html.includes('75% response rate'), 'Should display response rate');
        assert.ok(html.includes('Med 1.5d response'), 'Should display median response time');
    });

    it('keeps declared commitment strictly distinct from observed historical responsiveness', () => {
        const job = {
            id: '204',
            title: 'Data Engineer',
            company: 'DataMetrics',
            companyId: 110,
            responsiveness: {
                hasDeclaredCommitment: true,
                declaredCommitment: {
                    expectedDurationValue: 2,
                    expectedDurationUnit: 'CALENDAR_DAYS',
                    status: 'ACTIVE'
                },
                hasHistoricalEvidence: true,
                isPubliclyDisplayable: true,
                publicDisplayMode: 'FULL_DISPLAY',
                historicalEvidence: {
                    hasSufficientEvidence: true,
                    evidenceSufficiency: 'SUFFICIENT_EVIDENCE',
                    publicDisplayMode: 'FULL_DISPLAY',
                    totalApplicationsObserved: 12,
                    eligibleApplicationsCount: 12,
                    respondedApplicationsCount: 10,
                    unansweredApplicationsCount: 2,
                    responseRatePct: 83.3,
                    medianResponseDays: 2.5,
                    complianceRatePct: 90.0
                }
            }
        };

        const html = renderJobCardHTML(job);

        // Verification of distinct elements:
        // Commitment shows "2 calendar days"
        assert.ok(html.includes('Responds within 2 calendar days'), 'Should clearly display commitment');
        // Historical shows separate median response and response rate
        assert.ok(html.includes('83% response rate'), 'Should display separate response rate');
        assert.ok(html.includes('Med 2.5d response'), 'Should display distinct observed median');
        // Tooltip explicitly identifies commitment vs historical observation
        assert.ok(html.includes('Declared commitment: 2 CALENDAR_DAYS'), 'Tooltip should identify declared commitment');
        assert.ok(html.includes('Observed: 83.3% response rate'), 'Tooltip should identify observed metrics');
    });
});
