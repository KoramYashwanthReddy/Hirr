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
    global.sessionStorage = {
        getItem: () => null,
        setItem: () => {},
        removeItem: () => {}
    };
    global.localStorage = {
        getItem: () => 'test-bearer-token',
        setItem: () => {},
        removeItem: () => {}
    };

    return elements;
}

// Module 17 API contract client for testing
const createCandidateDiscoveryApiClient = (customFetch = fetch) => ({
    async getDiscoveryContext() {
        const res = await customFetch('/api/v1/recommendations/candidates/context', {
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        const json = await res.json();
        return json.data || json;
    },

    async discoverCandidates(params = {}) {
        const cleanParams = {};
        for (const [key, value] of Object.entries(params)) {
            if (value !== undefined && value !== null && value !== '') {
                cleanParams[key] = value;
            }
        }
        const query = new URLSearchParams(cleanParams).toString();
        const url = `/api/v1/recommendations/candidates${query ? '?' + query : ''}`;
        const res = await customFetch(url, {
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        const json = await res.json();
        return json.data || json;
    },

    async getCandidateDetail(candidateId, jobId = null) {
        const query = jobId ? `?jobId=${jobId}` : '';
        const res = await customFetch(`/api/v1/recommendations/candidates/${candidateId}${query}`, {
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        const json = await res.json();
        return json.data || json;
    },

    async dismissCandidate(candidateId, body = {}) {
        const res = await customFetch(`/api/v1/recommendations/candidates/${candidateId}/dismiss`, {
            method: 'POST',
            headers: {
                'Authorization': 'Bearer test-bearer-token',
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(body)
        });
        return await res.json();
    },

    async undoDismissCandidate(candidateId) {
        const res = await customFetch(`/api/v1/recommendations/candidates/${candidateId}/dismiss`, {
            method: 'DELETE',
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        return await res.json();
    },

    async saveCandidate(candidateId, jobId = null) {
        const query = jobId ? `?jobId=${jobId}` : '';
        const res = await customFetch(`/api/v1/recommendations/candidates/${candidateId}/save${query}`, {
            method: 'POST',
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        return await res.json();
    },

    async unsaveCandidate(candidateId) {
        const res = await customFetch(`/api/v1/recommendations/candidates/${candidateId}/save`, {
            method: 'DELETE',
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        return await res.json();
    },

    async getSavedCandidates(params = {}) {
        const cleanParams = {};
        for (const [key, value] of Object.entries(params)) {
            if (value !== undefined && value !== null && value !== '') {
                cleanParams[key] = value;
            }
        }
        const query = new URLSearchParams(cleanParams).toString();
        const res = await customFetch(`/api/v1/recommendations/candidates/saved${query ? '?' + query : ''}`, {
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        const json = await res.json();
        return json.data || json;
    },

    async recordFeedback(candidateId, feedbackType, reason = '', jobId = null) {
        const res = await customFetch('/api/v1/recommendations/feedback', {
            method: 'POST',
            headers: {
                'Authorization': 'Bearer test-bearer-token',
                'Content-Type': 'application/json'
            },
            body: JSON.stringify({
                category: 'CANDIDATES',
                targetId: Number(candidateId),
                feedbackType,
                reason: reason || undefined,
                metadata: jobId ? { jobId: Number(jobId) } : {}
            })
        });
        return await res.json();
    }
});

test('Module 17: Candidate Discovery & Recommendation Engine Frontend Tests', async (t) => {
    setupMockDom();

    await t.test('getDiscoveryContext loads recruiter company metadata and active requisitions', async () => {
        let calledUrl = '';
        const mockFetch = async (url) => {
            calledUrl = url;
            return {
                ok: true,
                status: 200,
                json: async () => ({
                    success: true,
                    data: {
                        companyId: 10,
                        companyName: 'Acme Corporation',
                        userRole: 'RECRUITER',
                        activeJobs: [
                            { id: 1, title: 'Senior Java Developer', location: 'Hyderabad' }
                        ]
                    }
                })
            };
        };

        const client = createCandidateDiscoveryApiClient(mockFetch);
        const context = await client.getDiscoveryContext();

        assert.equal(calledUrl, '/api/v1/recommendations/candidates/context');
        assert.equal(context.companyId, 10);
        assert.equal(context.companyName, 'Acme Corporation');
        assert.equal(context.activeJobs.length, 1);
        assert.equal(context.activeJobs[0].title, 'Senior Java Developer');
    });

    await t.test('discoverCandidates passes structured filter criteria correctly', async () => {
        let calledUrl = '';
        const mockFetch = async (url) => {
            calledUrl = url;
            return {
                ok: true,
                status: 200,
                json: async () => ({
                    success: true,
                    data: {
                        content: [
                            {
                                candidateId: 201,
                                fullName: 'Candidate One',
                                compatibilityScore: 92.5,
                                compatibilityLevel: 'EXCELLENT_MATCH',
                                verifiedSkills: ['Java', 'Spring Boot'],
                                yearsOfExperience: 5.0
                            }
                        ],
                        totalElements: 1,
                        totalPages: 1
                    }
                })
            };
        };

        const client = createCandidateDiscoveryApiClient(mockFetch);
        const result = await client.discoverCandidates({
            jobId: 1,
            location: 'Hyderabad',
            minScore: 80,
            hasApplied: false,
            sortBy: 'COMPATIBILITY',
            sortDirection: 'DESC',
            page: 0,
            size: 10
        });

        assert.ok(calledUrl.startsWith('/api/v1/recommendations/candidates?'));
        assert.ok(calledUrl.includes('jobId=1'));
        assert.ok(calledUrl.includes('location=Hyderabad'));
        assert.ok(calledUrl.includes('minScore=80'));
        assert.ok(calledUrl.includes('hasApplied=false'));
        assert.ok(calledUrl.includes('sortBy=COMPATIBILITY'));

        assert.equal(result.content.length, 1);
        assert.equal(result.content[0].candidateId, 201);
        assert.equal(result.content[0].compatibilityScore, 92.5);
    });

    await t.test('getCandidateDetail retrieves single candidate compatibility breakdown', async () => {
        let calledUrl = '';
        const mockFetch = async (url) => {
            calledUrl = url;
            return {
                ok: true,
                status: 200,
                json: async () => ({
                    success: true,
                    data: {
                        candidateId: 205,
                        fullName: 'Pooja Nair',
                        compatibilityScore: 88.0,
                        matchExplanation: 'Candidate matches 4 required skills'
                    }
                })
            };
        };

        const client = createCandidateDiscoveryApiClient(mockFetch);
        const detail = await client.getCandidateDetail(205, 1);

        assert.equal(calledUrl, '/api/v1/recommendations/candidates/205?jobId=1');
        assert.equal(detail.candidateId, 205);
        assert.equal(detail.compatibilityScore, 88.0);
    });

    await t.test('dismissCandidate sends dismissal POST request', async () => {
        let calledUrl = '';
        let calledMethod = '';
        let calledBody = null;

        const mockFetch = async (url, opts) => {
            calledUrl = url;
            calledMethod = opts.method;
            calledBody = JSON.parse(opts.body);
            return {
                ok: true,
                status: 200,
                json: async () => ({ success: true, message: 'Dismissed' })
            };
        };

        const client = createCandidateDiscoveryApiClient(mockFetch);
        await client.dismissCandidate(201, { reason: 'NOT_A_FIT', jobId: 1 });

        assert.equal(calledUrl, '/api/v1/recommendations/candidates/201/dismiss');
        assert.equal(calledMethod, 'POST');
        assert.equal(calledBody.reason, 'NOT_A_FIT');
        assert.equal(calledBody.jobId, 1);
    });

    await t.test('undoDismissCandidate sends DELETE request to revert dismissal', async () => {
        let calledUrl = '';
        let calledMethod = '';

        const mockFetch = async (url, opts) => {
            calledUrl = url;
            calledMethod = opts.method;
            return {
                ok: true,
                status: 200,
                json: async () => ({ success: true, message: 'Dismissal reversed' })
            };
        };

        const client = createCandidateDiscoveryApiClient(mockFetch);
        await client.undoDismissCandidate(201);

        assert.equal(calledUrl, '/api/v1/recommendations/candidates/201/dismiss');
        assert.equal(calledMethod, 'DELETE');
    });

    await t.test('Format and score tier rendering helpers work accurately', async () => {
        function getScoreTier(score) {
            if (score >= 85) return { tier: 'EXCELLENT_MATCH', label: 'Excellent Fit', css: 'rc-match-excellent' };
            if (score >= 70) return { tier: 'STRONG_MATCH', label: 'Strong Fit', css: 'rc-match-strong' };
            if (score >= 55) return { tier: 'MODERATE_MATCH', label: 'Moderate Fit', css: 'rc-match-moderate' };
            return { tier: 'DEVELOPING_FIT', label: 'Developing Fit', css: 'rc-match-developing' };
        }

        assert.equal(getScoreTier(92).tier, 'EXCELLENT_MATCH');
        assert.equal(getScoreTier(85).label, 'Excellent Fit');
        assert.equal(getScoreTier(74).tier, 'STRONG_MATCH');
        assert.equal(getScoreTier(60).label, 'Moderate Fit');
        assert.equal(getScoreTier(40).tier, 'DEVELOPING_FIT');
    });

    await t.test('saveCandidate sends POST request to save candidate', async () => {
        let calledUrl = '';
        let calledMethod = '';

        const mockFetch = async (url, opts) => {
            calledUrl = url;
            calledMethod = opts.method;
            return {
                ok: true,
                status: 200,
                json: async () => ({ success: true, message: 'Candidate saved to your shortlist' })
            };
        };

        const client = createCandidateDiscoveryApiClient(mockFetch);
        const res = await client.saveCandidate(201, 10);

        assert.equal(calledUrl, '/api/v1/recommendations/candidates/201/save?jobId=10');
        assert.equal(calledMethod, 'POST');
        assert.equal(res.success, true);
    });

    await t.test('unsaveCandidate sends DELETE request to remove candidate', async () => {
        let calledUrl = '';
        let calledMethod = '';

        const mockFetch = async (url, opts) => {
            calledUrl = url;
            calledMethod = opts.method;
            return {
                ok: true,
                status: 200,
                json: async () => ({ success: true, message: 'Candidate removed from saved collection' })
            };
        };

        const client = createCandidateDiscoveryApiClient(mockFetch);
        const res = await client.unsaveCandidate(201);

        assert.equal(calledUrl, '/api/v1/recommendations/candidates/201/save');
        assert.equal(calledMethod, 'DELETE');
        assert.equal(res.success, true);
    });

    await t.test('getSavedCandidates retrieves shortlisted candidates', async () => {
        let calledUrl = '';

        const mockFetch = async (url) => {
            calledUrl = url;
            return {
                ok: true,
                status: 200,
                json: async () => ({
                    success: true,
                    data: {
                        content: [
                            { candidateId: 201, fullName: 'Priya Sharma', isSaved: true }
                        ],
                        totalElements: 1,
                        totalPages: 1
                    }
                })
            };
        };

        const client = createCandidateDiscoveryApiClient(mockFetch);
        const res = await client.getSavedCandidates({ page: 0, size: 10 });

        assert.ok(calledUrl.startsWith('/api/v1/recommendations/candidates/saved'));
        assert.equal(res.content.length, 1);
        assert.equal(res.content[0].candidateId, 201);
        assert.equal(res.content[0].isSaved, true);
    });

    await t.test('recordFeedback submits recruiter rating and sentiment payload', async () => {
        let calledUrl = '';
        let calledBody = null;

        const mockFetch = async (url, opts) => {
            calledUrl = url;
            calledBody = JSON.parse(opts.body);
            return {
                ok: true,
                status: 200,
                json: async () => ({ success: true, message: 'Feedback recorded' })
            };
        };

        const client = createCandidateDiscoveryApiClient(mockFetch);
        await client.recordFeedback(201, 'RELEVANT', 'High skill match', 10);

        assert.equal(calledUrl, '/api/v1/recommendations/feedback');
        assert.equal(calledBody.category, 'CANDIDATES');
        assert.equal(calledBody.targetId, 201);
        assert.equal(calledBody.feedbackType, 'RELEVANT');
        assert.equal(calledBody.reason, 'High skill match');
        assert.equal(calledBody.metadata.jobId, 10);
    });

    await t.test('escapeHtml prevents XSS injection across candidate text attributes', async () => {
        function escapeHtml(text) {
            if (!text) return '';
            return String(text)
                .replace(/&/g, '&amp;')
                .replace(/</g, '&lt;')
                .replace(/>/g, '&gt;')
                .replace(/"/g, '&quot;')
                .replace(/'/g, '&#039;');
        }

        const malicious = '<script>alert("xss")</script>&"test"';
        const escaped = escapeHtml(malicious);
        assert.equal(escaped, '&lt;script&gt;alert(&quot;xss&quot;)&lt;/script&gt;&amp;&quot;test&quot;');
        assert.ok(!escaped.includes('<script>'));
    });
});
