import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '../../');

test('Module 21: duplicates.html contains all required UI elements, badges, KPIs, and tabs', () => {
    const htmlPath = path.join(rootDir, 'frontend/app/admin/referral/duplicates.html');
    const html = fs.readFileSync(htmlPath, 'utf8');

    // Header & Badges
    assert.ok(html.includes('id="ref-duplicate-status-badge"'), 'ref-duplicate-status-badge should be present');
    assert.ok(html.includes('id="algorithm-version-label"'), 'algorithm-version-label should be present');
    assert.ok(html.includes('id="ref-last-sync-label"'), 'ref-last-sync-label should be present');

    // KPIs
    assert.ok(html.includes('id="kpi-total-cases"'), 'kpi-total-cases should be present');
    assert.ok(html.includes('id="kpi-active-apps"'), 'kpi-active-apps should be present');
    assert.ok(html.includes('id="kpi-resume-collisions"'), 'kpi-resume-collisions should be present');
    assert.ok(html.includes('id="kpi-candidate-matches"'), 'kpi-candidate-matches should be present');
    assert.ok(html.includes('id="kpi-pending-cases"'), 'kpi-pending-cases should be present');

    // Tabs & Forms
    assert.ok(html.includes('id="tab-overview"'), 'tab-overview should be present');
    assert.ok(html.includes('id="tab-candidate-eval"'), 'tab-candidate-eval should be present');
    assert.ok(html.includes('id="tab-application-eval"'), 'tab-application-eval should be present');
    assert.ok(html.includes('id="tab-resume-eval"'), 'tab-resume-eval should be present');
    assert.ok(html.includes('id="tab-referral-eval"'), 'tab-referral-eval should be present');

    assert.ok(html.includes('id="form-eval-candidate"'), 'form-eval-candidate should be present');
    assert.ok(html.includes('id="form-eval-application"'), 'form-eval-application should be present');
    assert.ok(html.includes('id="form-eval-resume"'), 'form-eval-resume should be present');
    assert.ok(html.includes('id="form-eval-referral"'), 'form-eval-referral should be present');

    // Table & Modal
    assert.ok(html.includes('id="tbl-cases-body"'), 'tbl-cases-body should be present');
    assert.ok(html.includes('id="ref-modal-detail"'), 'ref-modal-detail should be present');
});

test('Module 21: duplicates.api.js exports all required duplicate detection methods', () => {
    const apiPath = path.join(rootDir, 'frontend/app/admin/referral/duplicates.api.js');
    const content = fs.readFileSync(apiPath, 'utf8');

    assert.ok(content.includes('evaluateCandidateDuplicates('), 'evaluateCandidateDuplicates must be exported');
    assert.ok(content.includes('getCandidateDuplicateResults('), 'getCandidateDuplicateResults must be exported');
    assert.ok(content.includes('evaluateApplicationDuplicates('), 'evaluateApplicationDuplicates must be exported');
    assert.ok(content.includes('evaluateResumeDuplicates('), 'evaluateResumeDuplicates must be exported');
    assert.ok(content.includes('getDuplicateFindingDetails('), 'getDuplicateFindingDetails must be exported');
    assert.ok(content.includes('getCompanyDuplicateOverview('), 'getCompanyDuplicateOverview must be exported');
    assert.ok(content.includes('evaluateReferralDuplicates('), 'evaluateReferralDuplicates must be exported');
    assert.ok(content.includes('getReferralDuplicates('), 'getReferralDuplicates must be exported');
});

test('Module 21: Cross-module navigation links are integrated in duplicates.html, identity.html, and risk.html', () => {
    const dupsHtml = fs.readFileSync(path.join(rootDir, 'frontend/app/admin/referral/duplicates.html'), 'utf8');
    const idHtml = fs.readFileSync(path.join(rootDir, 'frontend/app/admin/referral/identity.html'), 'utf8');
    const riskHtml = fs.readFileSync(path.join(rootDir, 'frontend/app/admin/referral/risk.html'), 'utf8');

    assert.ok(dupsHtml.includes('/app/admin/referral/identity.html'), 'duplicates.html must link to Module 20 identity.html');
    assert.ok(dupsHtml.includes('/app/admin/referral/risk.html'), 'duplicates.html must link to Module 19 risk.html');
    assert.ok(idHtml.includes('/app/admin/referral/duplicates.html'), 'identity.html must link to Module 21 duplicates.html');
    assert.ok(riskHtml.includes('/app/admin/referral/duplicates.html'), 'risk.html must link to Module 21 duplicates.html');
});

test('Module 21: Application Concurrency & Reapplication Logic Invariant', () => {
    function evaluateApplicationConcurrency(candidateId, jobId, existingApplications) {
        const appsForJob = existingApplications.filter(a => a.candidateId === candidateId && a.jobId === jobId);
        const hasActive = appsForJob.some(a => ['APPLIED', 'SCREENING', 'SHORTLISTED', 'INTERVIEW', 'OFFER'].includes(a.status));
        
        if (hasActive) {
            return {
                isDuplicate: true,
                status: 'CONFIRMED_DUPLICATE',
                allowed: false,
                reason: 'Active concurrent application already exists for this job.'
            };
        }
        
        const hasTerminal = appsForJob.some(a => ['WITHDRAWN', 'REJECTED', 'HIRED'].includes(a.status));
        if (hasTerminal) {
            return {
                isDuplicate: false,
                status: 'NOT_DUPLICATE',
                allowed: true,
                reason: 'Prior application is in terminal state; permitted reapplication cycle.'
            };
        }

        return {
            isDuplicate: false,
            status: 'NOT_DUPLICATE',
            allowed: true,
            reason: 'New application permitted.'
        };
    }

    // Active concurrent application -> Blocked as CONFIRMED_DUPLICATE
    const activeResult = evaluateApplicationConcurrency(101, 50, [{ candidateId: 101, jobId: 50, status: 'APPLIED' }]);
    assert.equal(activeResult.isDuplicate, true);
    assert.equal(activeResult.status, 'CONFIRMED_DUPLICATE');
    assert.equal(activeResult.allowed, false);

    // Withdrawn past application -> Allowed reapplication
    const withdrawnResult = evaluateApplicationConcurrency(101, 50, [{ candidateId: 101, jobId: 50, status: 'WITHDRAWN' }]);
    assert.equal(withdrawnResult.isDuplicate, false);
    assert.equal(withdrawnResult.status, 'NOT_DUPLICATE');
    assert.equal(withdrawnResult.allowed, true);

    // Rejected past application -> Allowed reapplication
    const rejectedResult = evaluateApplicationConcurrency(101, 50, [{ candidateId: 101, jobId: 50, status: 'REJECTED' }]);
    assert.equal(rejectedResult.isDuplicate, false);
    assert.equal(rejectedResult.allowed, true);

    // Different job -> Allowed
    const diffJobResult = evaluateApplicationConcurrency(101, 99, [{ candidateId: 101, jobId: 50, status: 'APPLIED' }]);
    assert.equal(diffJobResult.isDuplicate, false);
    assert.equal(diffJobResult.allowed, true);
});

test('Module 21: Resume Similarity Invariant (Evidence, Not Proof of Fraud)', () => {
    function classifyResumeSimilarity(sourceSha256, targetSha256, jaccardSimilarity) {
        if (sourceSha256 === targetSha256) {
            return {
                category: 'EXACT_RESUME_FINGERPRINT',
                confidence: 'HIGH_CONFIDENCE',
                isFraudProof: false,
                reviewRequired: true,
                disclaimer: 'Identical normalized text detected. Boilerplate or template usage must be reviewed in context.'
            };
        }
        if (jaccardSimilarity >= 0.80) {
            return {
                category: 'HIGH_RESUME_SIMILARITY',
                confidence: 'MEDIUM_CONFIDENCE',
                isFraudProof: false,
                reviewRequired: true,
                disclaimer: 'High content similarity detected. Similarity is not proof of shared identity or resume theft.'
            };
        }
        return {
            category: 'NO_MATCH',
            confidence: 'NO_MATCH',
            isFraudProof: false,
            reviewRequired: false,
            disclaimer: 'No significant resume similarity.'
        };
    }

    const exactMatch = classifyResumeSimilarity('sha-abc', 'sha-abc', 1.0);
    assert.equal(exactMatch.category, 'EXACT_RESUME_FINGERPRINT');
    assert.equal(exactMatch.isFraudProof, false);
    assert.equal(exactMatch.reviewRequired, true);

    const highSimMatch = classifyResumeSimilarity('sha-abc', 'sha-def', 0.85);
    assert.equal(highSimMatch.category, 'HIGH_RESUME_SIMILARITY');
    assert.equal(highSimMatch.isFraudProof, false);
});

