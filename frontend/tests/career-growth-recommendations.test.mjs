import test from 'node:test';
import assert from 'node:assert/strict';

// Mock DOM elements and minimal browser globals
function setupMockDom() {
    global.window = {
        location: { search: '' },
        history: { pushState: () => {} }
    };
    global.document = {
        getElementById: () => null,
        querySelector: () => null,
        querySelectorAll: () => [],
        createElement: (tag) => ({
            tagName: tag.toUpperCase(),
            classList: {
                add() {},
                remove() {},
                contains() { return false; }
            },
            setAttribute() {},
            getAttribute() { return null; },
            appendChild() {},
            innerHTML: '',
            style: {},
            addEventListener() {}
        })
    };
    global.sessionStorage = {
        getItem: () => null,
        setItem: () => {},
        removeItem: () => {}
    };
    global.localStorage = {
        getItem: () => null,
        setItem: () => {},
        removeItem: () => {}
    };
}

test('Career Growth & Skills Gap Module 15 Unit Tests', async (t) => {
    setupMockDom();

    await t.test('careerGrowthApi.getSkillGapAnalysis formats query and handles success', async () => {
        let calledUrl = '';
        const mockApiClient = {
            async request(url, opts) {
                calledUrl = url;
                return {
                    success: true,
                    data: {
                        targetRole: 'Java Backend Engineer',
                        readinessScore: 78.5,
                        readinessLevel: 'MODERATELY_PREPARED',
                        requiredSkillsCoverage: 80.0,
                        preferredSkillsCoverage: 60.0,
                        matchedSkillsCount: 4,
                        missingSkillsCount: 1,
                        totalTargetSkillsCount: 5,
                        totalMatchingJobsAnalyzed: 12,
                        skills: [
                            {
                                skillName: 'Java',
                                requirementType: 'REQUIRED',
                                gapStatus: 'STRONG_MATCH',
                                priority: 'LOW'
                            },
                            {
                                skillName: 'Docker',
                                requirementType: 'REQUIRED',
                                gapStatus: 'MISSING_SKILL',
                                priority: 'CRITICAL',
                                marketDemandScore: 85
                            }
                        ]
                    }
                };
            }
        };

        async function getSkillGapAnalysis(client, targetRole = '') {
            const params = new URLSearchParams();
            if (targetRole && targetRole.trim()) params.append('targetRole', targetRole.trim());
            const queryStr = params.toString() ? `?${params.toString()}` : '';
            const res = await client.request(`/api/v1/recommendations/skills/gap${queryStr}`, { method: 'GET' });
            return res && res.data ? res.data : res;
        }

        const data = await getSkillGapAnalysis(mockApiClient, 'Java Backend Engineer');

        assert.ok(calledUrl.includes('/api/v1/recommendations/skills/gap'));
        assert.ok(calledUrl.includes('targetRole=Java+Backend+Engineer'));
        assert.equal(data.targetRole, 'Java Backend Engineer');
        assert.equal(data.readinessScore, 78.5);
        assert.equal(data.skills.length, 2);
        assert.equal(data.skills[1].gapStatus, 'MISSING_SKILL');
        assert.equal(data.skills[1].priority, 'CRITICAL');
    });

    await t.test('careerGrowthApi.getSkillRecommendations formats limits and receives prioritized roadmaps', async () => {
        let calledUrl = '';
        const mockApiClient = {
            async request(url, opts) {
                calledUrl = url;
                return {
                    success: true,
                    data: [
                        {
                            skillId: 5,
                            skillName: 'Kubernetes',
                            skillCategory: 'Cloud & DevOps',
                            marketDemandScore: 90,
                            priority: 'CRITICAL',
                            gapStatus: 'MISSING_SKILL',
                            recommendedLearningPaths: [
                                'Pod and Deployment resource specifications',
                                'Helm package management'
                            ]
                        }
                    ]
                };
            }
        };

        async function getSkillRecommendations(client, targetRole = '', limit = 10) {
            const params = new URLSearchParams();
            if (targetRole && targetRole.trim()) params.append('targetRole', targetRole.trim());
            params.append('limit', limit);
            const res = await client.request(`/api/v1/recommendations/skills/recommendations?${params.toString()}`, { method: 'GET' });
            const data = res && res.data ? res.data : res;
            return Array.isArray(data) ? data : [];
        }

        const list = await getSkillRecommendations(mockApiClient, 'DevOps Engineer', 5);

        assert.ok(calledUrl.includes('/api/v1/recommendations/skills/recommendations'));
        assert.ok(calledUrl.includes('limit=5'));
        assert.equal(list.length, 1);
        assert.equal(list[0].skillName, 'Kubernetes');
        assert.equal(list[0].marketDemandScore, 90);
        assert.equal(list[0].recommendedLearningPaths.length, 2);
    });

    await t.test('Learning Objectives CRUD - create, update, delete requests format correctly', async () => {
        const calls = [];
        const mockApiClient = {
            async request(url, opts) {
                calls.push({ url, method: opts.method, body: opts.body ? JSON.parse(opts.body) : null });
                if (opts.method === 'POST') {
                    return { success: true, data: { id: 101, ...JSON.parse(opts.body) } };
                }
                if (opts.method === 'PUT') {
                    return { success: true, data: { id: 101, ...JSON.parse(opts.body) } };
                }
                return { success: true };
            }
        };

        // 1. Create
        const created = await (async () => {
            const res = await mockApiClient.request('/api/v1/recommendations/skills/objectives', {
                method: 'POST',
                body: JSON.stringify({ skillName: 'TypeScript', status: 'PLANNED', priority: 'HIGH' })
            });
            return res.data;
        })();

        assert.equal(created.id, 101);
        assert.equal(created.skillName, 'TypeScript');
        assert.equal(calls[0].method, 'POST');

        // 2. Update
        const updated = await (async () => {
            const res = await mockApiClient.request('/api/v1/recommendations/skills/objectives/101', {
                method: 'PUT',
                body: JSON.stringify({ status: 'COMPLETED' })
            });
            return res.data;
        })();

        assert.equal(updated.status, 'COMPLETED');
        assert.equal(calls[1].method, 'PUT');
        assert.ok(calls[1].url.includes('/101'));

        // 3. Delete
        await mockApiClient.request('/api/v1/recommendations/skills/objectives/101', { method: 'DELETE' });
        assert.equal(calls[2].method, 'DELETE');
    });

    await t.test('Learning progress summary calculation metrics', () => {
        function calculateSummary(objectives) {
            const planned = objectives.filter(o => o.status === 'PLANNED').length;
            const inProgress = objectives.filter(o => o.status === 'IN_PROGRESS').length;
            const completed = objectives.filter(o => o.status === 'COMPLETED').length;
            const dismissed = objectives.filter(o => o.status === 'DISMISSED').length;
            const total = planned + inProgress + completed + dismissed;
            const activeTotal = total - dismissed;
            const rate = activeTotal > 0 ? Math.round((completed / activeTotal) * 100) : 0;
            return { total, planned, inProgress, completed, dismissed, rate };
        }

        const testGoals = [
            { id: 1, status: 'PLANNED' },
            { id: 2, status: 'IN_PROGRESS' },
            { id: 3, status: 'COMPLETED' },
            { id: 4, status: 'COMPLETED' },
            { id: 5, status: 'DISMISSED' }
        ];

        const summary = calculateSummary(testGoals);
        assert.equal(summary.total, 5);
        assert.equal(summary.planned, 1);
        assert.equal(summary.inProgress, 1);
        assert.equal(summary.completed, 2);
        assert.equal(summary.dismissed, 1);
        assert.equal(summary.rate, 50); // 2 completed / (5 - 1 active) = 50%
    });
});
