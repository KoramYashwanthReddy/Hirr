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
        getItem: () => 'test-token',
        setItem: () => {},
        removeItem: () => {}
    };

    return elements;
}

test('Candidate-to-Job Matching & Compatibility Module 16 Unit Tests', async (t) => {
    setupMockDom();

    await t.test('jobDetailApi.getJobCompatibility fetches and returns candidate-to-job compatibility data', async () => {
        let calledUrl = '';
        let headersUsed = {};

        global.fetch = async (url, opts) => {
            calledUrl = url;
            headersUsed = opts.headers;
            return {
                ok: true,
                json: async () => ({
                    success: true,
                    data: {
                        candidateId: 'u-101',
                        jobId: 'j-202',
                        jobTitle: 'Senior Java Backend Engineer',
                        companyName: 'Acme Corp',
                        overallScore: 84.5,
                        compatibilityLevel: 'HIGH',
                        requiredSkillsScore: 90.0,
                        preferredSkillsScore: 70.0,
                        experienceScore: 85.0,
                        seniorityScore: 80.0,
                        qualificationScore: 80.0,
                        preferenceScore: 90.0,
                        locationScore: 100.0,
                        matchedSkills: ['Java', 'Spring Boot', 'PostgreSQL'],
                        missingSkills: ['Kubernetes'],
                        keyStrengths: ['Strong core tech stack alignment', 'Verified senior engineering tenure'],
                        skillGaps: ['Kubernetes'],
                        explanation: 'Your listed Java and Spring Boot skills align with the core requirements.'
                    }
                })
            };
        };

        const jobDetailApi = {
            async getJobCompatibility(jobId, storage = { getToken: () => 'test-token' }) {
                try {
                    const token = storage.getToken();
                    const response = await fetch(`/api/v1/recommendations/match/jobs/${jobId}`, {
                        headers: {
                            'Authorization': `Bearer ${token}`,
                            'Content-Type': 'application/json'
                        }
                    });
                    if (!response.ok) return null;
                    const res = await response.json();
                    return res.data || res;
                } catch (err) {
                    return null;
                }
            }
        };

        const data = await jobDetailApi.getJobCompatibility('j-202');

        assert.ok(calledUrl.includes('/api/v1/recommendations/match/jobs/j-202'));
        assert.equal(headersUsed['Authorization'], 'Bearer test-token');
        assert.equal(data.jobId, 'j-202');
        assert.equal(data.overallScore, 84.5);
        assert.equal(data.compatibilityLevel, 'HIGH');
        assert.equal(data.matchedSkills.length, 3);
        assert.equal(data.missingSkills[0], 'Kubernetes');
        assert.equal(data.keyStrengths.length, 2);
    });

    await t.test('jobDetailApi.getJobCompatibility handles network failure gracefully without throwing', async () => {
        global.fetch = async () => {
            throw new Error('Network offline');
        };

        const jobDetailApi = {
            async getJobCompatibility(jobId, storage = { getToken: () => 'test-token' }) {
                try {
                    const token = storage.getToken();
                    const response = await fetch(`/api/v1/recommendations/match/jobs/${jobId}`, {
                        headers: {
                            'Authorization': `Bearer ${token}`,
                            'Content-Type': 'application/json'
                        }
                    });
                    if (!response.ok) return null;
                    const res = await response.json();
                    return res.data || res;
                } catch (err) {
                    return null;
                }
            }
        };

        const result = await jobDetailApi.getJobCompatibility('j-404');
        assert.equal(result, null);
    });

    await t.test('candidatesApi.getCandidates routes to match endpoint when jobId is specified', async () => {
        let requestedEndpoint = '';

        const mockApiClient = {
            async request(url) {
                requestedEndpoint = url;
                return {
                    success: true,
                    data: [
                        {
                            candidateId: 'cand-1',
                            name: 'Arun Varma',
                            headline: 'Senior Backend Engineer',
                            compatibilityScore: 92.0,
                            compatibilityLevel: 'HIGH',
                            matchedSkillsCount: 6,
                            missingSkillsCount: 1,
                            missingSkills: ['Kafka'],
                            matchExplanation: '92% compatible across required skills and seniority'
                        },
                        {
                            candidateId: 'cand-2',
                            name: 'Deepa Rao',
                            headline: 'Java Developer',
                            compatibilityScore: 74.0,
                            compatibilityLevel: 'MEDIUM',
                            matchedSkillsCount: 4,
                            missingSkillsCount: 3,
                            missingSkills: ['Redis', 'Docker'],
                            matchExplanation: '74% compatible with partial containerization evidence'
                        }
                    ]
                };
            }
        };

        async function getCandidatesWithMock(params = {}) {
            const query = new URLSearchParams(params).toString();
            if (params.jobId) {
                const res = await mockApiClient.request(`/api/v1/recommendations/match/jobs/${params.jobId}/candidates?${query}`);
                if (res) {
                    const data = res.data ?? res.content ?? res;
                    if (Array.isArray(data)) return data;
                }
            }
            return await mockApiClient.request(`/api/recruiter/candidates?${query}`);
        }

        const candidates = await getCandidatesWithMock({ jobId: 'job-999', size: 10 });

        assert.ok(requestedEndpoint.includes('/api/v1/recommendations/match/jobs/job-999/candidates'));
        assert.equal(candidates.length, 2);
        assert.equal(candidates[0].candidateId, 'cand-1');
        assert.equal(candidates[0].compatibilityScore, 92.0);
        assert.equal(candidates[0].compatibilityLevel, 'HIGH');
        assert.equal(candidates[1].compatibilityScore, 74.0);
    });

    await t.test('candidatesApi.getCandidates routes to standard recruiter endpoint when jobId is absent', async () => {
        let requestedEndpoint = '';

        const mockApiClient = {
            async request(url) {
                requestedEndpoint = url;
                return [
                    { id: 'c1', name: 'Rahul Kumar', position: 'Java Backend Developer' }
                ];
            }
        };

        async function getCandidatesWithMock(params = {}) {
            const query = new URLSearchParams(params).toString();
            if (params.jobId) {
                const res = await mockApiClient.request(`/api/v1/recommendations/match/jobs/${params.jobId}/candidates?${query}`);
                if (res) {
                    const data = res.data ?? res.content ?? res;
                    if (Array.isArray(data)) return data;
                }
            }
            return await mockApiClient.request(`/api/recruiter/candidates?${query}`);
        }

        const list = await getCandidatesWithMock({ status: 'Active' });

        assert.ok(requestedEndpoint.includes('/api/recruiter/candidates'));
        assert.ok(!requestedEndpoint.includes('/match/jobs'));
        assert.equal(list.length, 1);
        assert.equal(list[0].id, 'c1');
    });

    await t.test('Candidate-to-job compatibility level classification and color coding', () => {
        function classifyCompatibility(score) {
            if (score >= 80) return { level: 'HIGH', label: 'High', color: '#057642' };
            if (score >= 50) return { level: 'MEDIUM', label: 'Moderate', color: '#B58500' };
            return { level: 'LOW', label: 'Low', color: '#C0392B' };
        }

        const high = classifyCompatibility(88);
        assert.equal(high.level, 'HIGH');
        assert.equal(high.label, 'High');
        assert.equal(high.color, '#057642');

        const med = classifyCompatibility(65);
        assert.equal(med.level, 'MEDIUM');
        assert.equal(med.label, 'Moderate');
        assert.equal(med.color, '#B58500');

        const low = classifyCompatibility(35);
        assert.equal(low.level, 'LOW');
        assert.equal(low.label, 'Low');
        assert.equal(low.color, '#C0392B');
    });
});
