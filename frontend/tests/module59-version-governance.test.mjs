import { test, describe } from 'node:test';
import assert from 'node:assert/strict';

describe('Module 59 - Subscription Configuration Governance & Propagation JS Tests', () => {

    test('should identify sensitive downgrades requiring 4-eyes approval', () => {
        function evaluateSensitiveDowngrades(activeTerms, draftTerms) {
            let hasSensitiveDowngrades = false;
            const reasons = [];

            // 1. Feature revocation
            if (activeTerms.features && draftTerms.features) {
                activeTerms.features.forEach(f => {
                    if (!draftTerms.features.includes(f)) {
                        hasSensitiveDowngrades = true;
                        reasons.push(`Feature revoked: ${f}`);
                    }
                });
            }

            // 2. Quota reductions
            if (activeTerms.limits && draftTerms.limits) {
                Object.keys(draftTerms.limits).forEach(key => {
                    const activeLimit = activeTerms.limits[key];
                    const draftLimit = draftTerms.limits[key];
                    if (typeof activeLimit === 'number' && typeof draftLimit === 'number') {
                        if (draftLimit < activeLimit) {
                            hasSensitiveDowngrades = true;
                            reasons.push(`Quota reduced for ${key}: ${activeLimit} -> ${draftLimit}`);
                        }
                    }
                });
            }

            // 3. Price increases
            if (draftTerms.price > activeTerms.price) {
                hasSensitiveDowngrades = true;
                reasons.push(`Price increase: ${activeTerms.price} -> ${draftTerms.price}`);
            }

            return { hasSensitiveDowngrades, reasons };
        }

        const active = {
            features: ['JOB_APPLICATIONS_PREMIUM', 'INTERVIEW_RECORDING', 'AI_RESUME_ANALYSIS'],
            limits: { job_application_limit: 100, team_seats: 10 },
            price: 999.00
        };

        // Test 1: Harmless upgrade (increase quota, add feature)
        const harmless = {
            features: ['JOB_APPLICATIONS_PREMIUM', 'INTERVIEW_RECORDING', 'AI_RESUME_ANALYSIS', 'ANALYTICS_EXPORT'],
            limits: { job_application_limit: 200, team_seats: 10 },
            price: 999.00
        };
        const res1 = evaluateSensitiveDowngrades(active, harmless);
        assert.equal(res1.hasSensitiveDowngrades, false);
        assert.equal(res1.reasons.length, 0);

        // Test 2: Sensitive downgrade (reduced quota)
        const reducedQuota = {
            features: ['JOB_APPLICATIONS_PREMIUM', 'INTERVIEW_RECORDING', 'AI_RESUME_ANALYSIS'],
            limits: { job_application_limit: 50, team_seats: 10 },
            price: 999.00
        };
        const res2 = evaluateSensitiveDowngrades(active, reducedQuota);
        assert.equal(res2.hasSensitiveDowngrades, true);
        assert.ok(res2.reasons[0].includes('Quota reduced'));

        // Test 3: Sensitive downgrade (revoked feature)
        const revokedFeature = {
            features: ['JOB_APPLICATIONS_PREMIUM'],
            limits: { job_application_limit: 100, team_seats: 10 },
            price: 999.00
        };
        const res3 = evaluateSensitiveDowngrades(active, revokedFeature);
        assert.equal(res3.hasSensitiveDowngrades, true);
        assert.ok(res3.reasons[0].includes('Feature revoked'));
    });

    test('should strictly enforce separation of duties on draft approvals', () => {
        function canApprove(version, actorEmail, allowSelfApproval = false) {
            if (allowSelfApproval) return true;
            const author = version.createdBy || version.updatedBy;
            if (author && author.toLowerCase() === actorEmail.toLowerCase()) {
                return false; // Creator cannot approve own draft
            }
            return true;
        }

        const draft = {
            id: 42,
            versionNumber: 3,
            createdBy: 'author@hyrrapp.com',
            status: 'PENDING_APPROVAL'
        };

        // Author cannot approve
        assert.equal(canApprove(draft, 'author@hyrrapp.com', false), false);
        assert.equal(canApprove(draft, 'AUTHOR@HYRRAPP.COM', false), false);

        // Distinct reviewer can approve
        assert.equal(canApprove(draft, 'reviewer@hyrrapp.com', false), true);
    });

    test('should compute safe forward restoration version numbers preserving audit trail', () => {
        function computeRestorationForwardVersion(versions, sourceVersionId) {
            const maxVersion = versions.reduce((max, v) => (v.versionNumber > max ? v.versionNumber : max), 0);
            const source = versions.find(v => v.id === sourceVersionId);
            if (!source) throw new Error('Source version not found');

            return {
                newVersionNumber: maxVersion + 1,
                sourceVersionNumber: source.versionNumber,
                status: 'DRAFT',
                changeSummary: `Restored from Version ${source.versionNumber}`
            };
        }

        const versions = [
            { id: 1, versionNumber: 1, status: 'SUPERSEDED' },
            { id: 2, versionNumber: 2, status: 'SUPERSEDED' },
            { id: 3, versionNumber: 3, status: 'PUBLISHED' }
        ];

        // Restoring version 1 should produce forward Version 4 (never mutating v1 or v3)
        const forwardDraft = computeRestorationForwardVersion(versions, 1);
        assert.equal(forwardDraft.newVersionNumber, 4);
        assert.equal(forwardDraft.sourceVersionNumber, 1);
        assert.equal(forwardDraft.status, 'DRAFT');
        assert.equal(forwardDraft.changeSummary, 'Restored from Version 1');
    });
});

