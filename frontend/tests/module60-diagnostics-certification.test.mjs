import { test, describe } from 'node:test';
import assert from 'node:assert/strict';

describe('Module 60 - Subscription Usage, Diagnostics & Certification JS Tests', () => {

    test('should differentiate between cumulative submitted applications and concurrent active applications', () => {
        const ACTIVE_STATUSES = ['APPLIED', 'SCREENING', 'SHORTLISTED', 'INTERVIEW', 'OFFER'];

        function calculateCandidateUsage(applications) {
            // Cumulative submitted: all applications ever submitted by candidate
            const cumulativeCount = applications.length;

            // Concurrent active: applications in an active recruitment stage
            const activeCount = applications.filter(app => ACTIVE_STATUSES.includes(app.status)).length;

            return { cumulativeCount, activeCount };
        }

        const candidateApps = [
            { id: 1, status: 'APPLIED' },
            { id: 2, status: 'INTERVIEW' },
            { id: 3, status: 'REJECTED' },   // Historical/terminal
            { id: 4, status: 'WITHDRAWN' },  // Historical/terminal
            { id: 5, status: 'OFFER' }
        ];

        const usage = calculateCandidateUsage(candidateApps);
        assert.equal(usage.cumulativeCount, 5, 'Cumulative submitted count must include all applications');
        assert.equal(usage.activeCount, 3, 'Concurrently active count must only include active lifecycle stages');
    });

    test('should detect usage discrepancies between maintained counters and authoritative database queries', () => {
        function checkDiscrepancy(maintainedCount, authoritativeCount, metricKey) {
            const hasDiscrepancy = (maintainedCount !== authoritativeCount);
            return {
                metricKey,
                hasDiscrepancy,
                delta: authoritativeCount - maintainedCount,
                action: hasDiscrepancy ? 'REALIGN_TO_AUTHORITATIVE_DB' : 'IN_SYNC'
            };
        }

        // Test 1: In sync
        const res1 = checkDiscrepancy(10, 10, 'candidate.applications.submission');
        assert.equal(res1.hasDiscrepancy, false);
        assert.equal(res1.action, 'IN_SYNC');

        // Test 2: Drift detected (e.g. counter missed a webhook or direct retry)
        const res2 = checkDiscrepancy(8, 10, 'candidate.applications.submission');
        assert.equal(res2.hasDiscrepancy, true);
        assert.equal(res2.delta, 2);
        assert.equal(res2.action, 'REALIGN_TO_AUTHORITATIVE_DB');
    });

    test('should evaluate all 13 core subscription certification criteria to determine GO decision', () => {
        function evaluateCertificationDecision(criteria) {
            const required = [
                'canonicalCatalog',
                'dynamicPlanBuilder',
                'independentTiers',
                'numericQuotasEnforced',
                'candidateCumulativeAppsCorrect',
                'candidateActiveConcurrencyCorrect',
                'jobPostingLimitsEnforced',
                'companyTenantIsolation',
                'frontendBypassPrevented',
                'realtimePropagationVerified',
                'versioningGovernanceEnforced',
                'diagnosticsAndReconciliationOperational',
                'e2eAutomatedTestsPassing'
            ];

            const missing = required.filter(key => !criteria[key]);
            const status = (missing.length === 0) ? 'GO' : 'NO_GO';
            return { status, missingCriteria: missing };
        }

        const fullyVerifiedCriteria = {
            canonicalCatalog: true,
            dynamicPlanBuilder: true,
            independentTiers: true,
            numericQuotasEnforced: true,
            candidateCumulativeAppsCorrect: true,
            candidateActiveConcurrencyCorrect: true,
            jobPostingLimitsEnforced: true,
            companyTenantIsolation: true,
            frontendBypassPrevented: true,
            realtimePropagationVerified: true,
            versioningGovernanceEnforced: true,
            diagnosticsAndReconciliationOperational: true,
            e2eAutomatedTestsPassing: true
        };

        const result = evaluateCertificationDecision(fullyVerifiedCriteria);
        assert.equal(result.status, 'GO');
        assert.equal(result.missingCriteria.length, 0);
    });
});

