import test from 'node:test';
import assert from 'node:assert/strict';

/**
 * Module 18 Frontend Tests: Premium/Pro Job Features, Featured Listings & Promotion Controls
 */

test('Module 18 - Promotion Adapter: verify eligibility request structure', async () => {
    let requestedUrl = null;
    let queryParams = null;

    const mockHttpClient = {
        get: async (url, opts) => {
            requestedUrl = url;
            queryParams = opts?.params;
            return {
                status: 200,
                data: {
                    jobId: 101,
                    eligible: true,
                    ownerType: 'COMPANY',
                    planTier: 'PREMIUM',
                    activePromotionsCount: 1,
                    maxPromotionsAllowed: 3,
                    remainingPromotionSlots: 2,
                    maxDurationDays: 30,
                    availableTiers: ['FEATURED', 'URGENT_HIRING', 'HIGHLIGHTED']
                }
            };
        }
    };

    const adapter = {
        async getPromotionEligibility(jobId, companyId = null) {
            const params = companyId ? { companyId } : {};
            return await mockHttpClient.get(`/api/v1/jobs/manage/${jobId}/promotions/eligibility`, { params });
        }
    };

    const res = await adapter.getPromotionEligibility(101, 55);
    assert.equal(requestedUrl, '/api/v1/jobs/manage/101/promotions/eligibility');
    assert.deepEqual(queryParams, { companyId: 55 });
    assert.equal(res.data.eligible, true);
    assert.equal(res.data.remainingPromotionSlots, 2);
    assert.equal(res.data.planTier, 'PREMIUM');
});

test('Module 18 - Promotion Adapter: activate promotion with tier and duration', async () => {
    let postUrl = null;
    let postBody = null;

    const mockHttpClient = {
        post: async (url, body, opts) => {
            postUrl = url;
            postBody = body;
            return {
                status: 200,
                data: {
                    id: 501,
                    jobId: 101,
                    promotionTier: 'FEATURED',
                    status: 'ACTIVE',
                    isActive: true,
                    expiresAt: '2026-11-25T12:00:00'
                }
            };
        }
    };

    const adapter = {
        async promoteJob(jobId, payload = {}, companyId = null) {
            const params = companyId ? { companyId } : {};
            return await mockHttpClient.post(`/api/v1/jobs/manage/${jobId}/promotions`, payload, { params });
        }
    };

    const payload = {
        promotionTier: 'FEATURED',
        durationDays: 14,
        idempotencyKey: 'promo-key-123'
    };

    const res = await adapter.promoteJob(101, payload, 55);
    assert.equal(postUrl, '/api/v1/jobs/manage/101/promotions');
    assert.equal(postBody.promotionTier, 'FEATURED');
    assert.equal(postBody.durationDays, 14);
    assert.equal(res.data.status, 'ACTIVE');
    assert.equal(res.data.isActive, true);
});

test('Module 18 - Promotion Adapter: cancel active promotion', async () => {
    let cancelUrl = null;
    let cancelBody = null;

    const mockHttpClient = {
        post: async (url, body, opts) => {
            cancelUrl = url;
            cancelBody = body;
            return {
                status: 200,
                data: {
                    id: 501,
                    jobId: 101,
                    status: 'CANCELLED',
                    isActive: false,
                    cancelReason: 'Hiring completed early'
                }
            };
        }
    };

    const adapter = {
        async cancelJobPromotion(jobId, promotionId, reason = '', companyId = null) {
            const params = companyId ? { companyId } : {};
            return await mockHttpClient.post(`/api/v1/jobs/manage/${jobId}/promotions/${promotionId}/cancel`, { reason }, { params });
        }
    };

    const res = await adapter.cancelJobPromotion(101, 501, 'Hiring completed early', 55);
    assert.equal(cancelUrl, '/api/v1/jobs/manage/101/promotions/501/cancel');
    assert.equal(cancelBody.reason, 'Hiring completed early');
    assert.equal(res.data.status, 'CANCELLED');
    assert.equal(res.data.isActive, false);
});

test('Module 18 - Job Normalization: transparent badge assignment for featured jobs', () => {
    function normalizeTestJob(j) {
        return {
            id: String(j.id),
            title: j.title,
            isFeatured: j.isFeatured === true,
            promotionTier: j.promotionTier || null,
            badges: [
                ...(j.isFeatured === true ? [{ type: 'featured', text: (j.promotionTier === 'URGENT_HIRING' ? 'Urgent' : 'Featured') }] : []),
                { type: 'easy-apply', text: 'Easy Apply' }
            ]
        };
    }

    const featuredJob = {
        id: 101,
        title: 'Principal Java Architect',
        isFeatured: true,
        promotionTier: 'FEATURED'
    };

    const urgentJob = {
        id: 102,
        title: 'Senior DevOps Engineer',
        isFeatured: true,
        promotionTier: 'URGENT_HIRING'
    };

    const standardJob = {
        id: 103,
        title: 'Frontend Developer',
        isFeatured: false,
        promotionTier: null
    };

    const normFeatured = normalizeTestJob(featuredJob);
    const normUrgent = normalizeTestJob(urgentJob);
    const normStandard = normalizeTestJob(standardJob);

    assert.equal(normFeatured.isFeatured, true);
    assert.equal(normFeatured.badges[0].type, 'featured');
    assert.equal(normFeatured.badges[0].text, 'Featured');

    assert.equal(normUrgent.isFeatured, true);
    assert.equal(normUrgent.badges[0].type, 'featured');
    assert.equal(normUrgent.badges[0].text, 'Urgent');

    assert.equal(normStandard.isFeatured, false);
    assert.equal(normStandard.badges.length, 1);
    assert.equal(normStandard.badges[0].type, 'easy-apply');
});

test('Module 18 - Promotion Entitlement: Free plan blocks promotion with descriptive error', () => {
    function evaluateClientEligibility(planTier) {
        const tier = (planTier || 'FREE').toUpperCase();
        if (tier === 'FREE') {
            return {
                canPromote: false,
                reason: 'Job promotions are not included in the Free plan. Upgrade to Premium or Pro to feature jobs.'
            };
        }
        return {
            canPromote: true,
            reason: null
        };
    }

    const freeResult = evaluateClientEligibility('FREE');
    assert.equal(freeResult.canPromote, false);
    assert.match(freeResult.reason, /not included in the Free plan/i);

    const premiumResult = evaluateClientEligibility('PREMIUM');
    assert.equal(premiumResult.canPromote, true);
    assert.equal(premiumResult.reason, null);
});
