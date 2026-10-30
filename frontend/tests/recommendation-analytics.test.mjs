import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 24: MetricCatalog taxonomy, formulas, and limitations integrity', () => {
    const metricCatalog = [
        {
            metricCode: 'CTR',
            name: 'Click-Through Rate',
            category: 'ENGAGEMENT',
            formula: 'Attributed Clicks / Eligible Impressions * 100',
            directObservation: true
        },
        {
            metricCode: 'SAVE_RATE',
            name: 'Job Save Rate',
            category: 'ENGAGEMENT',
            formula: 'User Saved Jobs / Eligible Impressions * 100',
            directObservation: true
        },
        {
            metricCode: 'PRECISION_AT_K',
            name: 'Precision at K',
            category: 'QUALITY',
            formula: 'Relevant Items in Top K / K',
            directObservation: true
        },
        {
            metricCode: 'NDCG_AT_K',
            name: 'Normalized Discounted Cumulative Gain at K',
            category: 'QUALITY',
            formula: 'DCG@K / Ideal DCG@K',
            directObservation: false
        },
        {
            metricCode: 'MRR',
            name: 'Mean Reciprocal Rank',
            category: 'QUALITY',
            formula: '1 / Rank of first relevant item',
            directObservation: true
        },
        {
            metricCode: 'CATALOG_COVERAGE',
            name: 'Catalog Recommendation Coverage',
            category: 'QUALITY',
            formula: 'Unique Recommended Entities / Total Active Catalog Entities * 100',
            directObservation: true
        },
        {
            metricCode: 'CACHE_HIT_RATE',
            name: 'Redis Cache Hit Ratio',
            category: 'PERFORMANCE',
            formula: 'Cache Hits / Total Evaluation Queries * 100',
            directObservation: true
        }
    ];

    assert.strictEqual(metricCatalog.length, 7);
    const codes = metricCatalog.map(m => m.metricCode);
    assert.ok(codes.includes('CTR'));
    assert.ok(codes.includes('PRECISION_AT_K'));
    assert.ok(codes.includes('NDCG_AT_K'));
    assert.ok(codes.includes('MRR'));
    assert.ok(codes.includes('CATALOG_COVERAGE'));
});

test('Module 24: SampleStatus statistical validity and division-by-zero protection', () => {
    function resolveSampleStatus(count, minThreshold = 10) {
        if (count === 0) return 'NO_OBSERVATIONS';
        if (count < minThreshold) return 'INSUFFICIENT_DATA';
        return 'SUFFICIENT';
    }

    function calculateRate(numerator, denominator) {
        if (!denominator || denominator <= 0) return 0.0;
        return Math.round((numerator * 100.0 / denominator) * 100) / 100;
    }

    assert.strictEqual(resolveSampleStatus(0), 'NO_OBSERVATIONS');
    assert.strictEqual(resolveSampleStatus(5, 10), 'INSUFFICIENT_DATA');
    assert.strictEqual(resolveSampleStatus(15, 10), 'SUFFICIENT');

    // Division by zero safety: must return 0.0, never NaN or Infinity
    assert.strictEqual(calculateRate(0, 0), 0.0);
    assert.strictEqual(calculateRate(50, 0), 0.0);
    assert.strictEqual(calculateRate(25, 500), 5.0);
});

test('Module 24: NDCG@K and MRR ranking evaluation algorithms', () => {
    // Relevance grades: 3 = Apply/Hire, 2 = Save/Helpful, 1 = Click/View, 0 = Dismiss/Unengaged
    const rankingSession = [
        { rank: 1, relevance: 0 },
        { rank: 2, relevance: 2 }, // Saved
        { rank: 3, relevance: 3 }, // Applied
        { rank: 4, relevance: 0 },
        { rank: 5, relevance: 1 }  // Clicked
    ];

    // Compute DCG@5 = sum ( (2^rel - 1) / log2(i + 1) )
    function computeDCG(items) {
        let dcg = 0.0;
        for (let i = 0; i < items.length; i++) {
            const rel = items[i].relevance;
            const numerator = Math.pow(2, rel) - 1;
            const denominator = Math.log2(i + 2); // i + 2 because rank starts at 1, log2(1 + 1)
            dcg += numerator / denominator;
        }
        return dcg;
    }

    const actualDCG = computeDCG(rankingSession);

    // Compute Ideal DCG (sort relevance descending: [3, 2, 1, 0, 0])
    const idealItems = [...rankingSession].sort((a, b) => b.relevance - a.relevance);
    const idealDCG = computeDCG(idealItems);

    const ndcg = idealDCG > 0 ? (actualDCG / idealDCG) : 0.0;
    assert.ok(ndcg > 0.0 && ndcg <= 1.0, `NDCG should be between 0 and 1, got ${ndcg}`);

    // Compute MRR: reciprocal rank of first item with relevance >= 2
    let firstRelevantRank = 0;
    for (const item of rankingSession) {
        if (item.relevance >= 2) {
            firstRelevantRank = item.rank;
            break;
        }
    }
    const mrr = firstRelevantRank > 0 ? (1.0 / firstRelevantRank) : 0.0;
    assert.strictEqual(mrr, 0.5); // first relevant item is at rank 2 -> 1/2 = 0.5
});

test('Module 24: Ranking version comparison computes delta percentages correctly', () => {
    function computeDeltaPercentage(base, candidate) {
        if (base === 0.0) return candidate > 0 ? 100.0 : 0.0;
        return Math.round(((candidate - base) / base * 100.0) * 100) / 100;
    }

    const baseCtr = 8.0;
    const candCtr = 10.0;
    const delta = computeDeltaPercentage(baseCtr, candCtr);

    assert.strictEqual(delta, 25.0); // +25% improvement
    assert.strictEqual(computeDeltaPercentage(0.0, 5.0), 100.0);
    assert.strictEqual(computeDeltaPercentage(10.0, 5.0), -50.0);
});

test('Module 24: Company recommendation metrics enforces tenant isolation boundary', () => {
    const callerMemberships = [
        { companyId: 10, role: 'COMPANY_ADMIN' },
        { companyId: 20, role: 'RECRUITER' }
    ];

    function canAccessCompanyAnalytics(userId, targetCompanyId, isPlatformAdmin = false) {
        if (isPlatformAdmin) return true;
        return callerMemberships.some(m => m.companyId === targetCompanyId &&
            (m.role === 'COMPANY_ADMIN' || m.role === 'COMPANY_OWNER'));
    }

    // Company 10: allowed
    assert.strictEqual(canAccessCompanyAnalytics(1, 10, false), true);
    // Company 20: recruiter cannot access full company analytics
    assert.strictEqual(canAccessCompanyAnalytics(1, 20, false), false);
    // Company 99: unassociated company -> strictly forbidden
    assert.strictEqual(canAccessCompanyAnalytics(1, 99, false), false);
    // Platform Super Admin: allowed across all companies
    assert.strictEqual(canAccessCompanyAnalytics(1, 99, true), true);
});
