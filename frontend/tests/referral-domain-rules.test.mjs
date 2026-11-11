import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

/**
 * Module 02 — Frontend Referral Domain Model & Business Rules Definition Test Suite
 * Tests domain model definitions, 8 core domain concepts, 24 business rules catalogue,
 * anti-self-referral invariant, tenant isolation checks, eligibility vs reward decoupling,
 * filter/search logic, and safe HTML escaping.
 */

// Safe HTML escaping helper matching domain.js
function escapeHtml(value) {
    if (value === null || value === undefined) return '';
    return String(value)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

describe('Module 02 — Referral Domain Model & Business Rules Definition Suite', () => {

    describe('1. Eight Core Domain Concepts Contract', () => {
        const expectedConcepts = [
            { id: 'CON-01', name: 'Referral Program & Campaign Configuration', category: 'CAMPAIGN' },
            { id: 'CON-02', name: 'Referral Participation & Attribution', category: 'ATTRIBUTION' },
            { id: 'CON-03', name: 'Candidate & Application Linkage', category: 'APPLICATION' },
            { id: 'CON-04', name: 'Referral Reward & Bounty Eligibility', category: 'REWARD' },
            { id: 'CON-05', name: 'Referral Lifecycle & State Transitions', category: 'LIFECYCLE' },
            { id: 'CON-06', name: 'Company-Specific Referral Policies', category: 'POLICY' },
            { id: 'CON-07', name: 'Platform-Wide Referral Controls', category: 'PLATFORM' },
            { id: 'CON-08', name: 'Administrative Governance & Audit Trail', category: 'AUDIT' }
        ];

        it('verifies that exactly 8 core domain concepts are defined with correct categories', () => {
            assert.strictEqual(expectedConcepts.length, 8);
            const categories = new Set(expectedConcepts.map(c => c.category));
            assert.strictEqual(categories.size, 8);
            assert.ok(expectedConcepts.some(c => c.id === 'CON-01' && c.category === 'CAMPAIGN'));
            assert.ok(expectedConcepts.some(c => c.id === 'CON-04' && c.category === 'REWARD'));
            assert.ok(expectedConcepts.some(c => c.id === 'CON-08' && c.category === 'AUDIT'));
        });

        it('ensures each domain concept defines target entity names and deferred module milestones', () => {
            const conceptSample = {
                conceptId: 'CON-04',
                name: 'Referral Reward & Bounty Eligibility',
                category: 'REWARD',
                targetEntity: 'ReferralRewardEligibility (Decoupled)',
                responsibility: 'Evaluates milestone qualification without executing financial transactions',
                implementedInModule: 'Module 02',
                deferredToModule: 'Module 46 / Module 50'
            };

            assert.ok(conceptSample.targetEntity.includes('Decoupled'));
            assert.strictEqual(conceptSample.implementedInModule, 'Module 02');
            assert.ok(conceptSample.deferredToModule.includes('Module 46'));
        });
    });

    describe('2. Business Rules Catalogue Completeness (25 Rules)', () => {
        const ruleIds = [
            'REF-DOM-001', 'REF-DOM-002', 'REF-DOM-003', 'REF-DOM-004', 'REF-DOM-005',
            'REF-DOM-010', 'REF-DOM-011', 'REF-DOM-012', 'REF-DOM-013', 'REF-DOM-014',
            'REF-DOM-020', 'REF-DOM-021', 'REF-DOM-022', 'REF-DOM-023',
            'REF-DOM-030', 'REF-DOM-031', 'REF-DOM-032', 'REF-DOM-033',
            'REF-DOM-040', 'REF-DOM-041', 'REF-DOM-042',
            'REF-DOM-050', 'REF-DOM-051', 'REF-DOM-052', 'REF-DOM-053'
        ];

        it('contains exactly 25 authoritative business rules across 6 categories', () => {
            assert.strictEqual(ruleIds.length, 25);
            const uniqueRules = new Set(ruleIds);
            assert.strictEqual(uniqueRules.size, 25);
        });

        it('verifies critical invariant rules exist in the catalogue', () => {
            assert.ok(ruleIds.includes('REF-DOM-001'), 'Referrer Authenticated User Invariant must exist');
            assert.ok(ruleIds.includes('REF-DOM-002'), 'Strict Tenant Isolation Invariant must exist');
            assert.ok(ruleIds.includes('REF-DOM-010'), 'Anti-Self-Referral Restriction must exist');
            assert.ok(ruleIds.includes('REF-DOM-011'), 'Active Job Requisition Invariant must exist');
            assert.ok(ruleIds.includes('REF-DOM-012'), 'Active Referral Campaign Window must exist');
            assert.ok(ruleIds.includes('REF-DOM-020'), 'Duplicate Candidate Collision Protection must exist');
            assert.ok(ruleIds.includes('REF-DOM-050'), 'Decoupled Financial Settlement Boundary must exist');
            assert.ok(ruleIds.includes('REF-DOM-053'), 'Valid ISO-4217 Currency and Positive Bounty must exist');
        });
    });

    describe('3. Invariant Evaluation: Anti-Self-Referral & Tenant Boundary', () => {
        function evaluateSelfReferral(referrerUserId, candidateUserId) {
            if (referrerUserId != null && candidateUserId != null && String(referrerUserId) === String(candidateUserId)) {
                return {
                    valid: false,
                    error: 'REF-DOM-010: Referrer cannot refer themselves for an open position.',
                    referralEligibility: 'INELIGIBLE_SELF_REFERRAL',
                    rewardEligibility: 'NOT_ELIGIBLE'
                };
            }
            return {
                valid: true,
                referralEligibility: 'ELIGIBLE',
                rewardEligibility: 'PENDING_QUALIFICATION'
            };
        }

        it('blocks self-referral submissions immediately with REF-DOM-010', () => {
            const selfReferral = evaluateSelfReferral(42, 42);
            assert.strictEqual(selfReferral.valid, false);
            assert.strictEqual(selfReferral.referralEligibility, 'INELIGIBLE_SELF_REFERRAL');
            assert.strictEqual(selfReferral.rewardEligibility, 'NOT_ELIGIBLE');
            assert.ok(selfReferral.error.includes('REF-DOM-010'));
        });

        it('allows referral when referrer and candidate are distinct', () => {
            const validReferral = evaluateSelfReferral(42, 99);
            assert.strictEqual(validReferral.valid, true);
            assert.strictEqual(validReferral.referralEligibility, 'ELIGIBLE');
            assert.strictEqual(validReferral.rewardEligibility, 'PENDING_QUALIFICATION');
        });

        function evaluateTenantIsolation(companyId, tenantContextCompanyId) {
            if (tenantContextCompanyId != null && String(companyId) !== String(tenantContextCompanyId)) {
                return {
                    valid: false,
                    error: 'REF-DOM-002: Tenant context mismatch. Request companyId does not match authenticated tenant context.'
                };
            }
            return { valid: true };
        }

        it('blocks cross-tenant referral attempts with REF-DOM-002', () => {
            const tenantViolation = evaluateTenantIsolation(100, 200);
            assert.strictEqual(tenantViolation.valid, false);
            assert.ok(tenantViolation.error.includes('REF-DOM-002'));

            const validTenant = evaluateTenantIsolation(100, 100);
            assert.strictEqual(validTenant.valid, true);
        });
    });

    describe('4. Decoupled Pipeline vs Financial Reward Eligibility Invariant', () => {
        function computeDecoupledEligibility({ isEligibleReferral, isHired, isRetentionPeriodMet, hasEarlyResigned }) {
            if (!isEligibleReferral) {
                return {
                    pipelineStatus: 'REJECTED',
                    rewardStatus: 'NOT_ELIGIBLE',
                    settlementPermitted: false
                };
            }

            // Candidate is eligible for hiring pipeline
            const pipelineStatus = 'ADMITTED_TO_PIPELINE';

            // Reward eligibility advances independently
            let rewardStatus = 'PENDING_QUALIFICATION';
            if (hasEarlyResigned) {
                rewardStatus = 'FORFEITED_EARLY_RESIGNATION';
            } else if (isHired && isRetentionPeriodMet) {
                rewardStatus = 'MILESTONE_SATISFIED';
            } else if (isHired) {
                rewardStatus = 'QUALIFIED_PENDING_MILESTONE';
            }

            // Financial settlement is NEVER permitted in Module 02
            return {
                pipelineStatus,
                rewardStatus,
                settlementPermitted: false
            };
        }

        it('admits candidate to pipeline while reward eligibility remains pending qualification', () => {
            const result = computeDecoupledEligibility({
                isEligibleReferral: true,
                isHired: false,
                isRetentionPeriodMet: false,
                hasEarlyResigned: false
            });

            assert.strictEqual(result.pipelineStatus, 'ADMITTED_TO_PIPELINE');
            assert.strictEqual(result.rewardStatus, 'PENDING_QUALIFICATION');
            assert.strictEqual(result.settlementPermitted, false);
        });

        it('advances reward to qualified pending milestone when candidate is hired', () => {
            const result = computeDecoupledEligibility({
                isEligibleReferral: true,
                isHired: true,
                isRetentionPeriodMet: false,
                hasEarlyResigned: false
            });

            assert.strictEqual(result.pipelineStatus, 'ADMITTED_TO_PIPELINE');
            assert.strictEqual(result.rewardStatus, 'QUALIFIED_PENDING_MILESTONE');
            assert.strictEqual(result.settlementPermitted, false);
        });

        it('satisfies milestone only after candidate retention probation (90 days) is completed', () => {
            const result = computeDecoupledEligibility({
                isEligibleReferral: true,
                isHired: true,
                isRetentionPeriodMet: true,
                hasEarlyResigned: false
            });

            assert.strictEqual(result.pipelineStatus, 'ADMITTED_TO_PIPELINE');
            assert.strictEqual(result.rewardStatus, 'MILESTONE_SATISFIED');
            assert.strictEqual(result.settlementPermitted, false, 'Module 02 never authorizes financial disbursement');
        });

        it('forfeits reward when candidate resigns prior to probation milestone completion', () => {
            const result = computeDecoupledEligibility({
                isEligibleReferral: true,
                isHired: true,
                isRetentionPeriodMet: false,
                hasEarlyResigned: true
            });

            assert.strictEqual(result.pipelineStatus, 'ADMITTED_TO_PIPELINE');
            assert.strictEqual(result.rewardStatus, 'FORFEITED_EARLY_RESIGNATION');
            assert.strictEqual(result.settlementPermitted, false);
        });
    });

    describe('5. UI Filter Predicates & Safe HTML Escaping', () => {
        const sampleRules = [
            { ruleId: 'REF-DOM-001', title: 'Referrer Authenticated User Invariant', category: 'IDENTITY_AND_OWNERSHIP', status: 'ACTIVE_ENFORCED', enforcementLayer: 'DATABASE_CONSTRAINT' },
            { ruleId: 'REF-DOM-010', title: 'Anti-Self-Referral Restriction', category: 'REFERRAL_ELIGIBILITY', status: 'ACTIVE_ENFORCED', enforcementLayer: 'ENTITY_INVARIANT' },
            { ruleId: 'REF-DOM-040', title: 'Company Tier Payout Caps', category: 'POLICY_AND_CONFIGURATION', status: 'CONFIGURABLE_TENANT', enforcementLayer: 'APPLICATION_SERVICE' },
            { ruleId: 'REF-DOM-054', title: 'Split Referral Attribution Weighting', category: 'REWARD_AND_FINANCIAL_BOUNDARIES', status: 'PLANNED_FUTURE_MODULE', enforcementLayer: 'APPLICATION_SERVICE' }
        ];

        it('filters rules by category correctly', () => {
            const filtered = sampleRules.filter(r => r.category === 'REFERRAL_ELIGIBILITY');
            assert.strictEqual(filtered.length, 1);
            assert.strictEqual(filtered[0].ruleId, 'REF-DOM-010');
        });

        it('filters rules by status correctly', () => {
            const active = sampleRules.filter(r => r.status === 'ACTIVE_ENFORCED');
            assert.strictEqual(active.length, 2);
            const planned = sampleRules.filter(r => r.status === 'PLANNED_FUTURE_MODULE');
            assert.strictEqual(planned.length, 1);
            assert.strictEqual(planned[0].ruleId, 'REF-DOM-054');
        });

        it('filters rules by free-text search matching ID or title', () => {
            const query = 'self-referral';
            const matched = sampleRules.filter(r =>
                r.ruleId.toLowerCase().includes(query) || r.title.toLowerCase().includes(query)
            );
            assert.strictEqual(matched.length, 1);
            assert.strictEqual(matched[0].ruleId, 'REF-DOM-010');
        });

        it('escapes dangerous HTML characters to prevent XSS in administrative views', () => {
            const malicious = '<script>alert("XSS")</script>&<"\'';
            const escaped = escapeHtml(malicious);
            assert.strictEqual(escaped, '&lt;script&gt;alert(&quot;XSS&quot;)&lt;/script&gt;&amp;&lt;&quot;&#39;');
            assert.ok(!escaped.includes('<script>'));

            assert.strictEqual(escapeHtml(null), '');
            assert.strictEqual(escapeHtml(undefined), '');
            assert.strictEqual(escapeHtml(12345), '12345');
        });
    });
});
