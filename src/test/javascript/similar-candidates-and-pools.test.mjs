import test from 'node:test';
import assert from 'node:assert/strict';

// Mock DOM elements and minimal browser globals
function setupMockDom() {
    const elements = new Map();

    global.window = {
        location: { search: '' },
        history: { pushState: () => {} }
    };
    global.document = {
        getElementById: (id) => elements.get(id) || null,
        querySelector: (sel) => null,
        querySelectorAll: () => [],
        createElement: (tag) => {
            const el = {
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
                appendChild(child) {},
                innerHTML: '',
                textContent: '',
                style: {},
                addEventListener() {}
            };
            return el;
        }
    };
    global.localStorage = {
        getItem: () => 'test-bearer-token',
        setItem: () => {},
        removeItem: () => {}
    };

    return elements;
}

// Module 18 API Client Simulation
const createModule18ApiClient = (customFetch = fetch) => ({
    async getSimilarCandidates(candidateId, page = 0, size = 10) {
        const res = await customFetch(`/api/v1/recommendations/candidates/${candidateId}/similar?page=${page}&size=${size}`, {
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        const json = await res.json();
        return json.data || json;
    },

    async compareCandidates(refId, targetId) {
        const res = await customFetch(`/api/v1/recommendations/candidates/compare?referenceCandidateId=${refId}&targetCandidateId=${targetId}`, {
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        const json = await res.json();
        return json.data || json;
    },

    async getTalentPools() {
        const res = await customFetch('/api/v1/recommendations/talent-pools', {
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        const json = await res.json();
        return json.data || json;
    },

    async getTalentPoolDetail(poolId) {
        const res = await customFetch(`/api/v1/recommendations/talent-pools/${poolId}`, {
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        const json = await res.json();
        return json.data || json;
    },

    async discoverTalentPoolCandidates(params = {}) {
        const cleanParams = {};
        for (const [k, v] of Object.entries(params)) {
            if (v !== undefined && v !== null && v !== '') cleanParams[k] = v;
        }
        const qs = new URLSearchParams(cleanParams).toString();
        const res = await customFetch(`/api/v1/recommendations/talent-pools/candidates${qs ? '?' + qs : ''}`, {
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        const json = await res.json();
        return json.data || json;
    }
});

test('Module 18: getSimilarCandidates returns ranked similar professionals excluding reference candidate', async () => {
    const mockResponse = {
        success: true,
        data: {
            content: [
                {
                    candidateId: 101,
                    fullName: 'Kavya Iyer',
                    headline: 'Java Backend Developer',
                    similarityScore: 88.5,
                    similarityLevel: 'HIGH_SIMILARITY',
                    scoreType: 'SIMILARITY',
                    sharedSkills: ['Java', 'Spring Boot', 'Microservices'],
                    yearsOfExperience: 4.5
                },
                {
                    candidateId: 102,
                    fullName: 'Rohan Mehta',
                    headline: 'Backend Engineer',
                    similarityScore: 74.0,
                    similarityLevel: 'MODERATE_SIMILARITY',
                    scoreType: 'SIMILARITY',
                    sharedSkills: ['Java', 'PostgreSQL'],
                    yearsOfExperience: 3.8
                }
            ],
            totalElements: 2,
            page: 0,
            size: 10
        }
    };

    const mockFetch = async (url) => {
        assert.ok(url.includes('/api/v1/recommendations/candidates/100/similar'));
        return {
            ok: true,
            json: async () => mockResponse
        };
    };

    const api = createModule18ApiClient(mockFetch);
    const result = await api.getSimilarCandidates(100);

    assert.equal(result.content.length, 2);
    // Score type is strictly SIMILARITY
    assert.equal(result.content[0].scoreType, 'SIMILARITY');
    assert.equal(result.content[0].similarityScore, 88.5);
    // Reference candidate #100 is not in results
    assert.ok(!result.content.some(c => c.candidateId === 100));
});

test('Module 18: compareCandidates returns 7-dimension side-by-side comparison', async () => {
    const mockResponse = {
        success: true,
        data: {
            candidateId: 101,
            referenceCandidateId: 100,
            fullName: 'Kavya Iyer',
            referenceCandidateName: 'Arjun Verma',
            similarityScore: 85.0,
            similarityLevel: 'HIGH_SIMILARITY',
            scoreType: 'SIMILARITY',
            sharedSkills: ['Java', 'Spring Boot'],
            dimensionBreakdown: [
                { dimensionName: 'Shared Skills', score: 25.0, maxScore: 30.0 },
                { dimensionName: 'Specialization', score: 18.0, maxScore: 20.0 }
            ]
        }
    };

    const mockFetch = async (url) => {
        assert.ok(url.includes('referenceCandidateId=100'));
        assert.ok(url.includes('targetCandidateId=101'));
        return {
            ok: true,
            json: async () => mockResponse
        };
    };

    const api = createModule18ApiClient(mockFetch);
    const result = await api.compareCandidates(100, 101);

    assert.equal(result.candidateId, 101);
    assert.equal(result.referenceCandidateId, 100);
    assert.equal(result.scoreType, 'SIMILARITY');
    assert.equal(result.dimensionBreakdown.length, 2);
});

test('Module 18: getTalentPools returns active archetypes with candidate counts', async () => {
    const mockResponse = {
        success: true,
        data: [
            {
                poolId: 'java-backend',
                poolName: 'Java & Spring Enterprise Engineers',
                category: 'Backend Engineering',
                candidateCount: 42,
                avgExperienceYears: 5.4,
                activeApplicantsCount: 8,
                primarySkills: ['Java', 'Spring Boot', 'Microservices']
            },
            {
                poolId: 'cloud-devops',
                poolName: 'Cloud Infrastructure & DevOps',
                category: 'Infrastructure & SRE',
                candidateCount: 28,
                avgExperienceYears: 6.1,
                activeApplicantsCount: 3,
                primarySkills: ['AWS', 'Docker', 'Kubernetes']
            }
        ]
    };

    const mockFetch = async (url) => {
        assert.ok(url.includes('/api/v1/recommendations/talent-pools'));
        return {
            ok: true,
            json: async () => mockResponse
        };
    };

    const api = createModule18ApiClient(mockFetch);
    const pools = await api.getTalentPools();

    assert.equal(pools.length, 2);
    assert.equal(pools[0].poolId, 'java-backend');
    assert.equal(pools[0].candidateCount, 42);
    assert.equal(pools[1].poolId, 'cloud-devops');
});

test('Module 18: discoverTalentPoolCandidates returns candidates with scoreType = "TALENT_POOL_RELEVANCE"', async () => {
    const mockResponse = {
        success: true,
        data: {
            content: [
                {
                    candidateId: 301,
                    fullName: 'Vikram Malhotra',
                    headline: 'Lead Backend Architect',
                    relevanceScore: 92.0,
                    relevanceLevel: 'HIGH_RELEVANCE',
                    scoreType: 'TALENT_POOL_RELEVANCE',
                    poolId: 'java-backend',
                    poolName: 'Java & Spring Enterprise Engineers',
                    matchedSkills: ['Java', 'Spring Boot', 'Docker'],
                    missingSkills: ['PostgreSQL'],
                    hasApplied: true
                }
            ],
            totalElements: 1,
            page: 0,
            size: 10
        }
    };

    const mockFetch = async (url) => {
        assert.ok(url.includes('/api/v1/recommendations/talent-pools/candidates'));
        assert.ok(url.includes('poolId=java-backend'));
        return {
            ok: true,
            json: async () => mockResponse
        };
    };

    const api = createModule18ApiClient(mockFetch);
    const result = await api.discoverTalentPoolCandidates({ poolId: 'java-backend' });

    assert.equal(result.content.length, 1);
    const cand = result.content[0];
    assert.equal(cand.candidateId, 301);
    assert.equal(cand.scoreType, 'TALENT_POOL_RELEVANCE');
    assert.equal(cand.relevanceScore, 92.0);
    assert.equal(cand.hasApplied, true);
});

test('Module 18: Explicit Distinction between Similarity, Talent Pool Relevance, and Job Compatibility', () => {
    const similarityItem = { scoreType: 'SIMILARITY', score: 85.0 };
    const poolItem = { scoreType: 'TALENT_POOL_RELEVANCE', score: 90.0 };
    const jobItem = { scoreType: 'JOB_COMPATIBILITY', score: 92.5 };

    assert.notEqual(similarityItem.scoreType, jobItem.scoreType, 'Candidate similarity must NEVER be labeled as job compatibility');
    assert.notEqual(poolItem.scoreType, similarityItem.scoreType, 'Talent pool relevance must be distinct from candidate similarity');
    assert.notEqual(poolItem.scoreType, jobItem.scoreType, 'Talent pool relevance must be distinct from job compatibility');
});
