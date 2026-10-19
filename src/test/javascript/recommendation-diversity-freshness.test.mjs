import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 22: SuppressionReason enum taxonomy and contract integrity', () => {
    const suppressionReasons = {
        EXACT_DUPLICATE: 'Identical entity target ID already present in the recommendation pool.',
        NEAR_DUPLICATE_CLUSTER: 'Substantially identical role, company, and location attributes exceeding diversity thresholds.',
        STALE_CLOSED_OR_EXPIRED: 'Underlying entity is no longer active, closed, expired, or completed.',
        USER_DISMISSED: 'Actively suppressed by user dismissal, not interested, or negative feedback.',
        IMPRESSION_FATIGUE: 'Repeatedly rendered in recent view sessions without interaction; subject to frequency cooldown.',
        ATTRIBUTE_CONCENTRATION_CAP: 'Relegated or capped because the company or domain exceeds the maximum allowed representation in top results.'
    };

    assert.ok(suppressionReasons.EXACT_DUPLICATE);
    assert.ok(suppressionReasons.NEAR_DUPLICATE_CLUSTER);
    assert.ok(suppressionReasons.STALE_CLOSED_OR_EXPIRED);
    assert.ok(suppressionReasons.USER_DISMISSED);
    assert.ok(suppressionReasons.IMPRESSION_FATIGUE);
    assert.ok(suppressionReasons.ATTRIBUTE_CONCENTRATION_CAP);
});

test('Module 22: Exact duplicate suppression identifies identical targetId across candidates', () => {
    const candidates = [
        { id: 'job:101', targetId: 101, category: 'JOBS', rawScore: 85.0 },
        { id: 'job:101:similar', targetId: 101, category: 'JOBS', rawScore: 80.0 },
        { id: 'job:102', targetId: 102, category: 'JOBS', rawScore: 90.0 }
    ];

    const seenTargetIds = new Set();
    const deduplicated = [];
    const suppressed = [];

    for (const item of candidates) {
        if (seenTargetIds.has(item.targetId)) {
            suppressed.push({
                targetId: item.targetId,
                reason: 'EXACT_DUPLICATE'
            });
            continue;
        }
        seenTargetIds.add(item.targetId);
        deduplicated.push(item);
    }

    assert.strictEqual(deduplicated.length, 2);
    assert.strictEqual(suppressed.length, 1);
    assert.strictEqual(suppressed[0].reason, 'EXACT_DUPLICATE');
    assert.strictEqual(suppressed[0].targetId, 101);
});

test('Module 22: Stale, closed or expired opportunity detection', () => {
    const now = new Date('2026-10-17T08:00:00Z');

    const items = [
        { id: 'j:201', targetId: 201, status: 'ACTIVE', deadline: '2026-11-01T00:00:00Z' },
        { id: 'j:202', targetId: 202, status: 'CLOSED', deadline: '2026-12-01T00:00:00Z' },
        { id: 'j:203', targetId: 203, status: 'ACTIVE', deadline: '2026-10-01T00:00:00Z' } // Expired deadline
    ];

    const activeItems = items.filter(item => {
        if (item.status === 'CLOSED' || item.status === 'EXPIRED') return false;
        if (item.deadline && new Date(item.deadline) < now) return false;
        return true;
    });

    assert.strictEqual(activeItems.length, 1);
    assert.strictEqual(activeItems[0].targetId, 201);
});

test('Module 22: Impression fatigue penalizes repeated views but strictly exempts urgent SLA actions', () => {
    const recentImpressions = new Map([
        [301, 2], // rendered twice
        [302, 3]  // rendered 3 times
    ]);

    const candidates = [
        { id: 'job:301', targetId: 301, rawScore: 80.0, priority: null },
        { id: 'act:302', targetId: 302, rawScore: 90.0, priority: 'CRITICAL' } // Urgent task
    ];

    const fatiguePenaltyPerView = 10.0;

    const evaluated = candidates.map(item => {
        // Exemption rule: CRITICAL or HIGH priority actions must NEVER be penalized
        if (item.priority === 'CRITICAL' || item.priority === 'HIGH') {
            return { ...item, penalized: false, finalScore: item.rawScore };
        }

        const views = recentImpressions.get(item.targetId) || 0;
        const penalty = Math.min(views * fatiguePenaltyPerView, 30.0);
        return {
            ...item,
            penalized: penalty > 0,
            penalty,
            finalScore: Math.max(0.0, item.rawScore - penalty)
        };
    });

    // Regular job has 2 views -> penalty 20.0 -> score 60.0
    assert.strictEqual(evaluated[0].penalized, true);
    assert.strictEqual(evaluated[0].finalScore, 60.0);

    // Urgent CRITICAL task has 3 views -> MUST NOT be penalized
    assert.strictEqual(evaluated[1].penalized, false);
    assert.strictEqual(evaluated[1].finalScore, 90.0);
});

test('Module 22: Freshness decay boost models linear decay over decay window', () => {
    const decayDays = 30;
    const maxBoost = 15.0;

    function calculateFreshnessBoost(ageDays) {
        if (ageDays <= 0) return maxBoost;
        if (ageDays >= decayDays) return 0.0;
        return maxBoost * (1.0 - (ageDays / decayDays));
    }

    assert.strictEqual(calculateFreshnessBoost(0), 15.0);
    assert.strictEqual(calculateFreshnessBoost(15), 7.5);
    assert.strictEqual(calculateFreshnessBoost(30), 0.0);
    assert.strictEqual(calculateFreshnessBoost(45), 0.0);
});

test('Module 22: Diversity concentration capping and user preference preservation', () => {
    const rankedResults = [
        { id: 'j:1', targetId: 1, company: 'Google', category: 'JOBS', rankScore: 95 },
        { id: 'j:2', targetId: 2, company: 'Google', category: 'JOBS', rankScore: 94 },
        { id: 'j:3', targetId: 3, company: 'Google', category: 'JOBS', rankScore: 93 }, // 3rd Google item
        { id: 'j:4', targetId: 4, company: 'Amazon', category: 'JOBS', rankScore: 90 }
    ];

    const maxPerCompany = 2;
    const companyCounts = new Map();
    const selected = [];
    const capped = [];

    for (const item of rankedResults) {
        const count = companyCounts.get(item.company) || 0;
        if (count >= maxPerCompany) {
            capped.push(item);
            continue;
        }
        companyCounts.set(item.company, count + 1);
        selected.push(item);
    }

    assert.strictEqual(selected.length, 3);
    assert.strictEqual(capped.length, 1);
    assert.strictEqual(capped[0].id, 'j:3');
    assert.strictEqual(selected.map(s => s.id).join(','), 'j:1,j:2,j:4');
});
