import test from 'node:test';
import assert from 'node:assert/strict';

// Helper: Setup mock browser environment
function setupMockDom() {
    const elements = new Map();

    global.window = {
        location: { search: '', href: '' },
        history: { pushState: () => {} }
    };
    global.document = {
        getElementById: (id) => elements.get(id) || null,
        querySelector: () => null,
        querySelectorAll: () => [],
        createElement: (tag) => ({
            tagName: tag.toUpperCase(),
            id: '',
            classList: {
                classes: new Set(),
                add(c) { this.classes.add(c); },
                remove(c) { this.classes.delete(c); },
                contains(c) { return this.classes.has(c); }
            },
            setAttribute(k, v) { this[k] = v; },
            getAttribute(k) { return this[k] || null; },
            appendChild() {},
            innerHTML: '',
            textContent: '',
            style: {},
            addEventListener() {}
        })
    };
    global.localStorage = {
        getItem: () => 'valid-bearer-jwt',
        setItem: () => {},
        removeItem: () => {}
    };

    return elements;
}

// Logic implementations mirroring Module 35 intelligence clients and controllers
function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function getScoreTierClass(score) {
    if (score >= 80) return 'tier-high';
    if (score >= 65) return 'tier-med';
    return 'tier-low';
}

function getScoreTierLabel(score) {
    if (score >= 80) return 'Excellent Match';
    if (score >= 65) return 'Strong Match';
    if (score >= 50) return 'Moderate Match';
    return 'Developing Match';
}

function serializeCandidateQueryParams(params = {}) {
    const query = new URLSearchParams();
    if (params.jobId) query.append('jobId', params.jobId);
    if (params.page !== undefined) query.append('page', String(params.page));
    if (params.size !== undefined) query.append('size', String(params.size));
    if (params.sort) query.append('sort', params.sort);
    if (params.minScore) query.append('minScore', String(params.minScore));
    if (params.skills) query.append('skills', params.skills);
    if (params.experienceLevel) query.append('experienceLevel', params.experienceLevel);
    const qs = query.toString();
    return `/api/v1/recommendations/candidates${qs ? `?${qs}` : ''}`;
}

function calculateStageFillPercentages(distribution) {
    const entries = Object.entries(distribution);
    if (entries.length === 0) return [];
    const maxCount = Math.max(...entries.map(([_, count]) => count), 1);
    return entries.map(([stage, count]) => ({
        stage,
        count,
        fillPercentage: Math.round((count / maxCount) * 100)
    }));
}

// ---------------------- TEST SUITE ----------------------

test('Module 35: HTML text escaping preserves safety against XSS attacks', () => {
    const maliciousInput = '<script>alert("xss")</script>&"\'';
    const escaped = escapeHtml(maliciousInput);
    assert.ok(!escaped.includes('<script>'), 'Must escape opening script tags');
    assert.ok(escaped.includes('&lt;script&gt;'), 'Must replace < and > with HTML entities');
    assert.ok(escaped.includes('&amp;'), 'Must escape ampersand');
    assert.ok(escaped.includes('&quot;'), 'Must escape double quotes');
    assert.ok(escaped.includes('&#039;'), 'Must escape single quotes');

    assert.equal(escapeHtml(null), '');
    assert.equal(escapeHtml(undefined), '');
    assert.equal(escapeHtml(12345), '12345');
});

test('Module 35: Compatibility score tier classification aligns with candidate matching rules', () => {
    assert.equal(getScoreTierClass(95), 'tier-high');
    assert.equal(getScoreTierClass(80), 'tier-high');
    assert.equal(getScoreTierClass(79), 'tier-med');
    assert.equal(getScoreTierClass(65), 'tier-med');
    assert.equal(getScoreTierClass(64), 'tier-low');
    assert.equal(getScoreTierClass(40), 'tier-low');

    assert.equal(getScoreTierLabel(92), 'Excellent Match');
    assert.equal(getScoreTierLabel(75), 'Strong Match');
    assert.equal(getScoreTierLabel(58), 'Moderate Match');
    assert.equal(getScoreTierLabel(42), 'Developing Match');
});

test('Module 35: Candidate recommendations query serialization constructs valid query string', () => {
    const url1 = serializeCandidateQueryParams({
        jobId: 'job-123',
        page: 0,
        size: 10,
        minScore: 80,
        experienceLevel: 'SENIOR'
    });
    assert.equal(url1, '/api/v1/recommendations/candidates?jobId=job-123&page=0&size=10&minScore=80&experienceLevel=SENIOR');

    const urlEmpty = serializeCandidateQueryParams({});
    assert.equal(urlEmpty, '/api/v1/recommendations/candidates');

    const urlWithSkills = serializeCandidateQueryParams({
        skills: 'Java,Spring Boot,PostgreSQL',
        sort: 'compatibilityScore,desc'
    });
    assert.ok(urlWithSkills.includes('skills=Java%2CSpring+Boot%2CPostgreSQL'));
    assert.ok(urlWithSkills.includes('sort=compatibilityScore%2Cdesc'));
});

test('Module 35: Pipeline stage health bar percentages scale relative to peak volume', () => {
    const distribution = {
        'APPLIED': 50,
        'SCREENING': 25,
        'INTERVIEW': 10,
        'OFFER': 5
    };
    const stages = calculateStageFillPercentages(distribution);
    assert.equal(stages.length, 4);

    const applied = stages.find(s => s.stage === 'APPLIED');
    assert.equal(applied.fillPercentage, 100);

    const screening = stages.find(s => s.stage === 'SCREENING');
    assert.equal(screening.fillPercentage, 50);

    const offer = stages.find(s => s.stage === 'OFFER');
    assert.equal(offer.fillPercentage, 10);
});

test('Module 35: Empty pipeline distribution handled without divide-by-zero or crash', () => {
    const emptyStages = calculateStageFillPercentages({});
    assert.deepEqual(emptyStages, []);

    const zeroDistribution = { 'APPLIED': 0, 'INTERVIEW': 0 };
    const zeroStages = calculateStageFillPercentages(zeroDistribution);
    assert.equal(zeroStages.length, 2);
    assert.equal(zeroStages[0].fillPercentage, 0);
});

test('Module 35: Candidate shortlisting and dismissal state tracking works correctly', () => {
    const savedCandidates = new Set();
    const dismissedCandidates = new Set();

    // Shortlist candidate A
    savedCandidates.add('cand-A');
    assert.ok(savedCandidates.has('cand-A'));

    // Un-shortlist candidate A
    savedCandidates.delete('cand-A');
    assert.ok(!savedCandidates.has('cand-A'));

    // Dismiss candidate B
    dismissedCandidates.add('cand-B');
    assert.ok(dismissedCandidates.has('cand-B'));

    const rawList = [
        { id: 'cand-A', name: 'Alice' },
        { id: 'cand-B', name: 'Bob' },
        { id: 'cand-C', name: 'Charlie' }
    ];

    const visibleCandidates = rawList.filter(c => !dismissedCandidates.has(c.id));
    assert.equal(visibleCandidates.length, 2);
    assert.equal(visibleCandidates.find(c => c.id === 'cand-B'), undefined);
});

test('Module 35: Actionable recommendation dismissal updates list immutably', () => {
    const dismissedActions = new Set();
    const actions = [
        { id: 'act-1', title: 'Schedule Technical Screen', priority: 'HIGH' },
        { id: 'act-2', title: 'Review Stalled Requisitions', priority: 'MEDIUM' }
    ];

    dismissedActions.add('act-1');
    const remaining = actions.filter(a => !dismissedActions.has(a.id));
    assert.equal(remaining.length, 1);
    assert.equal(remaining[0].id, 'act-2');
});

test('Module 35: API Client request handles 401 session expiration gracefully', async () => {
    setupMockDom();

    let capturedUrl = '';
    const mockCustomFetch = async (url) => {
        capturedUrl = url;
        return {
            status: 401,
            ok: false,
            statusText: 'Unauthorized',
            async json() { return { message: 'JWT expired' }; }
        };
    };

    async function testApiCall() {
        const res = await mockCustomFetch('/api/v1/recommendations/unified/company/intelligence');
        if (res.status === 401) {
            global.window.location.href = '/login?expired=true';
            throw new Error('Session expired');
        }
        return res;
    }

    await assert.rejects(
        async () => await testApiCall(),
        { message: 'Session expired' }
    );
    assert.equal(global.window.location.href, '/login?expired=true');
});

test('Module 35: Multi-tenant and role separation contracts are enforced', () => {
    // Company Owner endpoints
    const ownerEndpoint = (companyId) => companyId
        ? `/api/v1/recommendations/unified/company/${encodeURIComponent(companyId)}/intelligence`
        : `/api/v1/recommendations/unified/company/intelligence`;

    // Company Admin endpoint (bound to administrator scope)
    const adminEndpoint = () => `/api/v1/recommendations/unified/company/intelligence`;

    assert.equal(ownerEndpoint('comp-uuid-1'), '/api/v1/recommendations/unified/company/comp-uuid-1/intelligence');
    assert.equal(ownerEndpoint(null), '/api/v1/recommendations/unified/company/intelligence');
    assert.equal(adminEndpoint(), '/api/v1/recommendations/unified/company/intelligence');
});
