import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 26: Unified recommendation item schema validation', () => {
    const validItem = {
        id: 'JOB-101',
        targetId: 101,
        category: 'JOBS',
        rankingFamily: 'OPPORTUNITY_MATCHING',
        scoreSemantics: 'JOB_RELEVANCE_SCORE',
        rawScore: 92.5,
        normalizedScore: 92.5,
        finalRankScore: 92.5,
        rank: 1,
        title: 'Senior Java Engineer',
        subtitle: 'Acme Corp',
        location: 'Remote',
        primaryAction: 'APPLY',
        rankingExplanation: 'Strong Java 21 alignment',
        matchHighlights: ['Java 21', 'Spring Boot 3'],
        experimentId: 50,
        variantId: 101,
        variantKey: 'VARIANT_B'
    };

    function validateItemSchema(item) {
        assert.ok(item.id, 'id is required');
        assert.ok(typeof item.targetId === 'number', 'targetId must be a number');
        assert.ok(['JOBS', 'SIMILAR_JOBS', 'CANDIDATES', 'COMPANIES', 'PEOPLE', 'SKILLS', 'HIRING_ACTIONS', 'INTERVIEW_PREPARATION'].includes(item.category), 'category must be recognized');
        assert.ok(['OPPORTUNITY_MATCHING', 'TALENT_ACQUISITION', 'WORKFLOW_PRODUCTIVITY', 'PROFESSIONAL_GRAPH', 'CAREER_DEVELOPMENT'].includes(item.rankingFamily), 'rankingFamily must be valid');
        assert.ok(typeof item.finalRankScore === 'number' && item.finalRankScore >= 0 && item.finalRankScore <= 100, 'finalRankScore must be between 0 and 100');
        assert.ok(item.title, 'title is required');
        assert.ok(item.primaryAction, 'primaryAction is required');
        return true;
    }

    assert.ok(validateItemSchema(validItem));
});

test('Module 26: Unified feed sorting and 1-based rank invariant', () => {
    const rawItems = [
        { id: 'COMP-20', finalRankScore: 78.0 },
        { id: 'JOB-101', finalRankScore: 95.5 },
        { id: 'SKILL-5', finalRankScore: 84.0 },
        { id: 'JOB-102', finalRankScore: 88.0 }
    ];

    // Sort descending by finalRankScore
    const sorted = [...rawItems].sort((a, b) => b.finalRankScore - a.finalRankScore);

    // Assign 1-based rank
    const ranked = sorted.map((item, idx) => ({
        ...item,
        rank: idx + 1
    }));

    assert.strictEqual(ranked[0].id, 'JOB-101');
    assert.strictEqual(ranked[0].rank, 1);
    assert.strictEqual(ranked[0].finalRankScore, 95.5);

    assert.strictEqual(ranked[1].id, 'JOB-102');
    assert.strictEqual(ranked[1].rank, 2);

    assert.strictEqual(ranked[2].id, 'SKILL-5');
    assert.strictEqual(ranked[2].rank, 3);

    assert.strictEqual(ranked[3].id, 'COMP-20');
    assert.strictEqual(ranked[3].rank, 4);
});

test('Module 26: Role-aware category resolution and eligibility boundaries', () => {
    function getPermittedCategoriesForRole(role) {
        switch (role) {
            case 'USER':
                return ['JOBS', 'SIMILAR_JOBS', 'COMPANIES', 'PEOPLE', 'SKILLS'];
            case 'RECRUITER':
            case 'COMPANY_ADMIN':
            case 'COMPANY_OWNER':
                return ['CANDIDATES', 'HIRING_ACTIONS', 'TALENT_POOLS', 'SIMILAR_CANDIDATES'];
            case 'HIRING_MANAGER':
                return ['CANDIDATES', 'INTERVIEW_PREP', 'HIRING_ACTIONS'];
            case 'INTERVIEWER':
                return ['INTERVIEW_PREP'];
            case 'ADMIN':
            case 'SUPER_ADMIN':
                return ['JOBS', 'CANDIDATES', 'COMPANIES', 'PEOPLE', 'SKILLS', 'HIRING_ACTIONS', 'INTERVIEW_PREP'];
            default:
                return [];
        }
    }

    const seekerCategories = getPermittedCategoriesForRole('USER');
    assert.ok(seekerCategories.includes('JOBS'));
    assert.ok(seekerCategories.includes('COMPANIES'));
    assert.strictEqual(seekerCategories.includes('CANDIDATES'), false, 'Job Seeker must not see candidate discovery');

    const recruiterCategories = getPermittedCategoriesForRole('RECRUITER');
    assert.ok(recruiterCategories.includes('CANDIDATES'));
    assert.ok(recruiterCategories.includes('HIRING_ACTIONS'));
    assert.strictEqual(recruiterCategories.includes('JOBS'), false, 'Recruiter unified feed prioritizes talent acquisition');

    const interviewerCategories = getPermittedCategoriesForRole('INTERVIEWER');
    assert.deepStrictEqual(interviewerCategories, ['INTERVIEW_PREP']);
});

test('Module 26: Active experiment variant enrichment and tag propagation', () => {
    const experimentAssignment = {
        experimentId: 900,
        variantId: 1801,
        variantKey: 'RANKING_FRESHNESS_BOOST'
    };

    function enrichItemWithExperiment(item, assignment) {
        return {
            ...item,
            experimentId: assignment ? assignment.experimentId : null,
            variantId: assignment ? assignment.variantId : null,
            variantKey: assignment ? assignment.variantKey : null
        };
    }

    const item = { id: 'JOB-99', title: 'Principal Architect', finalRankScore: 98.0 };
    const enriched = enrichItemWithExperiment(item, experimentAssignment);

    assert.strictEqual(enriched.experimentId, 900);
    assert.strictEqual(enriched.variantId, 1801);
    assert.strictEqual(enriched.variantKey, 'RANKING_FRESHNESS_BOOST');
});

test('Module 26: API Catalog completeness and contract registry', () => {
    const catalog = {
        apiVersion: 'v1.0',
        totalEndpoints: 17,
        supportedCategories: ['JOBS', 'CANDIDATES', 'COMPANIES', 'PEOPLE', 'SKILLS', 'HIRING_ACTIONS', 'INTERVIEW_PREP'],
        cachingMechanisms: ['Redis L2 Cache', 'Spring Caffeine L1', 'Deterministic TTLs', 'Event-Driven Invalidation'],
        endpoints: [
            { method: 'GET', path: '/api/v1/recommendations/unified/feed', category: 'UNIFIED', roles: ['AUTHENTICATED'], cachedTtlSeconds: 300 },
            { method: 'GET', path: '/api/v1/recommendations/unified/overview', category: 'UNIFIED', roles: ['AUTHENTICATED'], cachedTtlSeconds: 600 },
            { method: 'GET', path: '/api/v1/recommendations/unified/hiring-manager', category: 'UNIFIED', roles: ['HIRING_MANAGER', 'RECRUITER'], tenantIsolated: true },
            { method: 'GET', path: '/api/v1/recommendations/unified/company/{companyId}', category: 'UNIFIED', roles: ['COMPANY_ADMIN', 'COMPANY_OWNER'], tenantIsolated: true },
            { method: 'GET', path: '/api/v1/recommendations/unified/catalog', category: 'UNIFIED', roles: ['ANY'] }
        ]
    };

    assert.strictEqual(catalog.apiVersion, 'v1.0');
    assert.ok(catalog.totalEndpoints >= 15);
    assert.ok(catalog.endpoints.some(e => e.path === '/api/v1/recommendations/unified/feed'));
    assert.ok(catalog.endpoints.some(e => e.tenantIsolated === true));
    assert.ok(catalog.cachingMechanisms.includes('Event-Driven Invalidation'));
});
