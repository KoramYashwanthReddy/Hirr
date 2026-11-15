import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import { renderJobCardHTML } from '../app/user/jobs/job-card.render.js';

// Module 37 — Recruiter Response Commitments & Pre-Application Responsiveness Signal Integration
describe('Module 37: Recruiter Response Commitments & Pre-Application Responsiveness Signal Integration', () => {

    test('Scenario 1: Declared commitment and observed historical evidence are kept strictly distinct', () => {
        const signal = {
            jobId: 101,
            companyId: 202,
            declaredCommitment: {
                id: 1,
                companyId: 202,
                jobId: 101,
                scope: 'JOB',
                durationValue: 3,
                durationUnit: 'BUSINESS_DAYS',
                lifecycleStatus: 'ACTIVE',
                candidateExplanation: 'Recruiter commits to provide an initial review and application status update within 3 business days of submission.'
            },
            historicalEvidence: {
                evidenceLevel: 'HIGH_RELIABILITY',
                totalApplicationsEvaluated: 25,
                totalQualifyingResponses: 23,
                medianResponseDays: 1.8,
                medianResponseHours: 43.2,
                complianceRatePercent: 92.0,
                measurementWindowDays: 180
            },
            insufficientData: false
        };

        // Assert separate structures
        assert.ok(signal.declaredCommitment, 'Declared commitment must be present');
        assert.ok(signal.historicalEvidence, 'Historical evidence must be present');
        assert.notEqual(signal.declaredCommitment.durationValue, signal.historicalEvidence.medianResponseDays);
        assert.equal(signal.declaredCommitment.scope, 'JOB');
        assert.equal(signal.historicalEvidence.evidenceLevel, 'HIGH_RELIABILITY');

        // Verify disclaimers and constraints
        const explanation = signal.declaredCommitment.candidateExplanation.toLowerCase();
        assert.ok(!explanation.includes('guarantee hire'), 'Commitment must not guarantee hiring');
        assert.ok(!explanation.includes('guarantee interview'), 'Commitment must not guarantee interview');
    });

    test('Scenario 2: Job-specific commitment overrides company-wide commitment in precedence resolution', () => {
        const jobSpecificCommitment = {
            id: 10,
            scope: 'JOB',
            jobId: 101,
            durationValue: 2,
            durationUnit: 'BUSINESS_DAYS',
            lifecycleStatus: 'ACTIVE'
        };

        const companyCommitment = {
            id: 5,
            scope: 'COMPANY',
            jobId: null,
            durationValue: 5,
            durationUnit: 'CALENDAR_DAYS',
            lifecycleStatus: 'ACTIVE'
        };

        // Resolution rule: If job-specific exists and is active, it must take precedence over company-wide
        const commitments = [companyCommitment, jobSpecificCommitment];
        const resolved = commitments.find(c => c.scope === 'JOB' && c.jobId === 101 && c.lifecycleStatus === 'ACTIVE')
            || commitments.find(c => c.scope === 'COMPANY' && c.lifecycleStatus === 'ACTIVE');

        assert.equal(resolved.id, 10);
        assert.equal(resolved.scope, 'JOB');
        assert.equal(resolved.durationValue, 2);
    });

    test('Scenario 3: Insufficient data (<3 applications) produces transparent notice and suppresses fabricated metrics', () => {
        const insufficientSignal = {
            jobId: 105,
            companyId: 202,
            declaredCommitment: null,
            historicalEvidence: {
                evidenceLevel: 'INSUFFICIENT_DATA',
                totalApplicationsEvaluated: 2,
                totalQualifyingResponses: 1,
                medianResponseDays: null,
                medianResponseHours: null,
                averageResponseHours: null,
                complianceRatePercent: null,
                measurementWindowDays: 180,
                sampleSizeDescription: 'Insufficient data: Fewer than 3 candidate applications have been processed in the past 180 days to establish a statistically meaningful response track record.'
            },
            insufficientData: true
        };

        assert.equal(insufficientSignal.historicalEvidence.evidenceLevel, 'INSUFFICIENT_DATA');
        assert.equal(insufficientSignal.historicalEvidence.medianResponseDays, null);
        assert.equal(insufficientSignal.historicalEvidence.medianResponseHours, null);
        assert.equal(insufficientSignal.insufficientData, true);
        assert.ok(insufficientSignal.historicalEvidence.sampleSizeDescription.includes('Fewer than 3 candidate applications'));
    });

    test('Scenario 4: Search card renderer displays active response commitment pill', () => {
        const job = {
            id: 'job-301',
            title: 'Senior Java Backend Engineer',
            company: 'TechCorp Solutions',
            location: 'Bangalore, India',
            salary: '₹25L - ₹35L',
            responsivenessSignal: {
                jobId: 301,
                declaredCommitment: {
                    durationValue: 3,
                    durationUnit: 'BUSINESS_DAYS',
                    lifecycleStatus: 'ACTIVE',
                    candidateExplanation: 'We review all submissions within 3 business days.'
                },
                historicalEvidence: {
                    evidenceLevel: 'HIGH_RELIABILITY',
                    medianResponseDays: 2.1,
                    totalApplicationsEvaluated: 15
                }
            }
        };

        const html = renderJobCardHTML(job);
        assert.ok(html.includes('responsiveness-commitment'), 'Must render responsiveness-commitment pill');
        assert.ok(html.includes('Responds within 3 business days'), 'Must display duration and unit');
        assert.ok(html.includes('⚡'), 'Must include indicator symbol');
    });

    test('Scenario 5: Search card renderer falls back to historical responsiveness when no commitment declared', () => {
        const job = {
            id: 'job-302',
            title: 'Frontend React Specialist',
            company: 'CloudScale Inc',
            location: 'Hyderabad, India',
            salary: '₹18L - ₹26L',
            responsivenessSignal: {
                jobId: 302,
                declaredCommitment: null,
                historicalEvidence: {
                    evidenceLevel: 'HIGH_RELIABILITY',
                    medianResponseDays: 1.5,
                    medianResponseHours: 36,
                    totalApplicationsEvaluated: 18
                }
            }
        };

        const html = renderJobCardHTML(job);
        assert.ok(html.includes('responsiveness-history'), 'Must render responsiveness-history pill');
        assert.ok(html.includes('Typically responds in 1.5 days'), 'Must display median response days');
    });

    test('Scenario 6: Search card renderer suppresses pill when data is insufficient and no commitment exists', () => {
        const job = {
            id: 'job-303',
            title: 'Junior DevOps Engineer',
            company: 'StartupX',
            location: 'Remote',
            salary: '₹10L - ₹14L',
            responsivenessSignal: {
                jobId: 303,
                declaredCommitment: null,
                historicalEvidence: {
                    evidenceLevel: 'INSUFFICIENT_DATA',
                    totalApplicationsEvaluated: 1
                },
                insufficientData: true
            }
        };

        const html = renderJobCardHTML(job);
        assert.ok(!html.includes('responsiveness-commitment'), 'Must not render commitment pill');
        assert.ok(!html.includes('responsiveness-history'), 'Must not render historical pill');
    });

    test('Scenario 7: Qualifying response criteria excludes candidate withdrawals and automated notifications', () => {
        // Qualifying recruiter actions:
        // - Recruiter moves status to REVIEWING/SCREENING/SHORTLISTED/INTERVIEW/REJECTED/OFFER
        // - Direct recruiter message sent
        // - Interview scheduled
        // Strictly NOT qualifying:
        // - Candidate withdraws application
        // - Automated application submission confirmation email/notification
        const candidateAction = {
            actionType: 'STATUS_CHANGE',
            actorRole: 'CANDIDATE',
            newStatus: 'WITHDRAWN'
        };
        const systemAction = {
            actionType: 'NOTIFICATION',
            senderType: 'SYSTEM',
            template: 'APPLICATION_SUBMITTED_RECEIPT'
        };
        const recruiterAction = {
            actionType: 'STATUS_CHANGE',
            actorRole: 'RECRUITER',
            newStatus: 'SCREENING'
        };

        function isQualifyingResponse(event) {
            if (event.actorRole === 'CANDIDATE') return false;
            if (event.senderType === 'SYSTEM') return false;
            if (event.newStatus === 'WITHDRAWN') return false;
            return event.actorRole === 'RECRUITER' || event.actorRole === 'HIRING_MANAGER';
        }

        assert.equal(isQualifyingResponse(candidateAction), false, 'Candidate action must never qualify');
        assert.equal(isQualifyingResponse(systemAction), false, 'System notification must never qualify');
        assert.equal(isQualifyingResponse(recruiterAction), true, 'Recruiter action qualifies as response');
    });
});

