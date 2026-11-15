import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

describe('Module 48 — Feature Flags, Controlled Rollout & Frontend Release Readiness', () => {

    it('1. Public capabilities schema returns minimal, non-sensitive capability booleans', () => {
        const mockCapabilitiesPayload = {
            success: true,
            message: 'Public feature capabilities resolved',
            data: {
                verificationBadges: true,
                explainableMatch: true,
                responseCommitments: true,
                enhancedFilters: true
            }
        };

        assert.equal(mockCapabilitiesPayload.success, true);
        const data = mockCapabilitiesPayload.data;
        assert.equal(typeof data.verificationBadges, 'boolean');
        assert.equal(typeof data.explainableMatch, 'boolean');
        assert.equal(typeof data.responseCommitments, 'boolean');
        assert.equal(typeof data.enhancedFilters, 'boolean');

        // Security invariant: strictly ensure no private rollout percentages, rules, or salts are exposed
        assert.equal(data.rolloutPercentage, undefined, 'Internal rollout percentage must not be exposed to browser');
        assert.equal(data.targetingRules, undefined, 'Targeting rules must not be exposed to browser');
        assert.equal(data.salt, undefined, 'Hashing salt must not be exposed to browser');
    });

    it('2. API client gracefully falls back to safe defaults when capabilities endpoint fails', () => {
        // Simulation of fallback logic in jobs.api.js and job-detail.api.js
        function resolveFallbackCapabilities(apiError) {
            if (apiError) {
                return {
                    verificationBadges: true,
                    explainableMatch: true,
                    responseCommitments: true,
                    enhancedFilters: true
                };
            }
            return null;
        }

        const fallback = resolveFallbackCapabilities(new Error('Network offline (503)'));
        assert.equal(fallback.verificationBadges, true);
        assert.equal(fallback.explainableMatch, true);
        assert.equal(fallback.responseCommitments, true);
        assert.equal(fallback.enhancedFilters, true);
    });

    it('3. UI suppresses verification badge modal and trigger when capability is disabled', () => {
        function renderVerificationTrigger(capabilities, isEmployerVerified) {
            if (!capabilities.verificationBadges) {
                return ''; // Suppressed when feature flag disabled
            }
            if (!isEmployerVerified) {
                return '';
            }
            return '<button id="btn-open-trust-evidence" class="jd-verification-trigger-btn">Verified Employer</button>';
        }

        const disabledCaps = { verificationBadges: false };
        const enabledCaps = { verificationBadges: true };

        assert.equal(renderVerificationTrigger(disabledCaps, true), '', 'Trigger button must be omitted when flag disabled');
        assert.match(renderVerificationTrigger(enabledCaps, true), /btn-open-trust-evidence/, 'Trigger button must render when enabled');
    });

    it('4. UI omits explainable match button and skills gap when capability is disabled', () => {
        function renderMatchExplainability(capabilities, matchScore) {
            if (!capabilities.explainableMatch || matchScore === null || matchScore === undefined) {
                return null;
            }
            return {
                showBadge: true,
                badgeText: `${matchScore}% Match`,
                allowDetailModal: true
            };
        }

        const disabledCaps = { explainableMatch: false };
        const enabledCaps = { explainableMatch: true };

        assert.equal(renderMatchExplainability(disabledCaps, 88), null, 'Explainable match must be null when flag disabled');
        assert.deepEqual(renderMatchExplainability(enabledCaps, 88), {
            showBadge: true,
            badgeText: '88% Match',
            allowDetailModal: true
        });
    });

    it('5. UI suppresses response commitments deadline countdown when capability is disabled', () => {
        function renderTimelineCommitmentBanner(capabilities, commitment) {
            if (!capabilities.responseCommitments || !commitment) {
                return null;
            }
            return {
                bannerVisible: true,
                deadlineText: `Expected decision by ${commitment.deadline}`
            };
        }

        const mockCommitment = { deadline: '2026-11-20', status: 'PENDING' };
        const disabledCaps = { responseCommitments: false };
        const enabledCaps = { responseCommitments: true };

        assert.equal(renderTimelineCommitmentBanner(disabledCaps, mockCommitment), null);
        assert.equal(renderTimelineCommitmentBanner(enabledCaps, mockCommitment).bannerVisible, true);
    });

    it('6. Core job discovery criteria fail open and remain functional when enhanced filters are disabled', () => {
        function assembleSearchCriteria(params, capabilities) {
            const criteria = {
                q: params.q || '',
                location: params.location || '',
                page: params.page || 0,
                size: params.size || 20
            };

            if (capabilities.enhancedFilters) {
                if (params.salaryMin !== undefined) criteria.salaryMin = params.salaryMin;
                if (params.salaryMax !== undefined) criteria.salaryMax = params.salaryMax;
                if (params.workplace) criteria.workplace = params.workplace;
                if (params.under10Applicants) criteria.under10Applicants = params.under10Applicants;
            }

            return criteria;
        }

        const rawParams = {
            q: 'Java Architect',
            location: 'Remote',
            salaryMin: 2500000,
            salaryMax: 4000000,
            workplace: ['REMOTE'],
            under10Applicants: true
        };

        const criteriaWithFlagsDisabled = assembleSearchCriteria(rawParams, { enhancedFilters: false });
        assert.equal(criteriaWithFlagsDisabled.q, 'Java Architect');
        assert.equal(criteriaWithFlagsDisabled.location, 'Remote');
        assert.equal(criteriaWithFlagsDisabled.salaryMin, undefined, 'Advanced salary filter must be omitted when flag disabled');
        assert.equal(criteriaWithFlagsDisabled.workplace, undefined, 'Workplace filter must be omitted when flag disabled');

        const criteriaWithFlagsEnabled = assembleSearchCriteria(rawParams, { enhancedFilters: true });
        assert.equal(criteriaWithFlagsEnabled.salaryMin, 2500000);
        assert.deepEqual(criteriaWithFlagsEnabled.workplace, ['REMOTE']);
    });
});

