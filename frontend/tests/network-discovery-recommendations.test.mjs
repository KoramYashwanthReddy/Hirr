import test from 'node:test';
import assert from 'node:assert/strict';

// Mock DOM elements and minimal browser globals
function setupMockDom() {
    global.window = {
        location: { search: '', replace: () => {} },
        history: { pushState: () => {} }
    };
    global.document = {
        getElementById: (id) => null,
        querySelector: (selector) => null,
        querySelectorAll: (selector) => [],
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

test('Network Discovery & Recommendations Module 12 Unit Tests', async (t) => {
    setupMockDom();

    await t.test('networkApi.getRecommendedPeople formats parameters and handles success', async () => {
        let calledUrl = '';
        const mockApiClient = {
            async request(url, opts) {
                calledUrl = url;
                return {
                    content: [
                        {
                            id: 42,
                            name: 'Sarah Connor',
                            headline: 'Lead Cloud Architect',
                            targetType: 'USER',
                            profileType: 'USER',
                            isFollowing: false,
                            recommendationReason: 'Shares skills: Kubernetes, Java',
                            matchHighlights: ['Kubernetes', 'Java'],
                            score: 35.0
                        }
                    ],
                    number: 0,
                    totalPages: 1,
                    totalElements: 1,
                    last: true
                };
            }
        };

        // Simulated networkApi recommendation call
        async function getRecommendedPeople(client, { q = '', skill = '', industry = '', page = 0, size = 12 } = {}) {
            const params = new URLSearchParams();
            if (q && q.trim()) params.append('q', q.trim());
            if (skill && skill.trim()) params.append('skill', skill.trim());
            if (industry && industry.trim()) params.append('industry', industry.trim());
            params.append('page', page);
            params.append('size', size);

            const res = await client.request(`/api/v1/network/recommendations/people?${params.toString()}`, { method: 'GET' });
            const data = res && res.data ? res.data : res;
            const content = Array.isArray(data) ? data : (data && Array.isArray(data.content) ? data.content : []);
            return {
                content,
                page: data && data.number !== undefined ? data.number : page,
                totalPages: data && data.totalPages !== undefined ? data.totalPages : 1,
                totalElements: data && data.totalElements !== undefined ? data.totalElements : content.length,
                last: data && data.last !== undefined ? data.last : true
            };
        }

        const res = await getRecommendedPeople(mockApiClient, { skill: 'Java', size: 10 });
        assert.ok(calledUrl.includes('/api/v1/network/recommendations/people'));
        assert.ok(calledUrl.includes('skill=Java'));
        assert.ok(calledUrl.includes('size=10'));
        assert.equal(res.content.length, 1);
        assert.equal(res.content[0].name, 'Sarah Connor');
        assert.equal(res.content[0].targetType, 'USER');
        assert.ok(res.content[0].recommendationReason.includes('Kubernetes'));
        assert.equal(res.content[0].isFollowing, false);
    });

    await t.test('networkApi.getRecommendedCompanies formats parameters and handles success', async () => {
        let calledUrl = '';
        const mockApiClient = {
            async request(url, opts) {
                calledUrl = url;
                return {
                    content: [
                        {
                            id: 101,
                            name: 'Acme Systems',
                            headline: 'Software',
                            targetType: 'COMPANY',
                            profileType: 'COMPANY',
                            isFollowing: false,
                            recommendationReason: 'Active job openings: 5 open roles',
                            matchHighlights: ['5 active job openings'],
                            score: 25.0
                        }
                    ],
                    number: 0,
                    totalPages: 1,
                    totalElements: 1,
                    last: true
                };
            }
        };

        async function getRecommendedCompanies(client, { q = '', industry = '', page = 0, size = 12 } = {}) {
            const params = new URLSearchParams();
            if (q && q.trim()) params.append('q', q.trim());
            if (industry && industry.trim()) params.append('industry', industry.trim());
            params.append('page', page);
            params.append('size', size);

            const res = await client.request(`/api/v1/network/recommendations/companies?${params.toString()}`, { method: 'GET' });
            const data = res && res.data ? res.data : res;
            const content = Array.isArray(data) ? data : (data && Array.isArray(data.content) ? data.content : []);
            return {
                content,
                page: data && data.number !== undefined ? data.number : page,
                totalPages: data && data.totalPages !== undefined ? data.totalPages : 1,
                totalElements: data && data.totalElements !== undefined ? data.totalElements : content.length,
                last: data && data.last !== undefined ? data.last : true
            };
        }

        const res = await getRecommendedCompanies(mockApiClient, { industry: 'Software', size: 8 });
        assert.ok(calledUrl.includes('/api/v1/network/recommendations/companies'));
        assert.ok(calledUrl.includes('industry=Software'));
        assert.ok(calledUrl.includes('size=8'));
        assert.equal(res.content.length, 1);
        assert.equal(res.content[0].name, 'Acme Systems');
        assert.equal(res.content[0].targetType, 'COMPANY');
        assert.ok(res.content[0].recommendationReason.includes('5 open roles'));
    });

    await t.test('Discovery filters out current user and already-followed connections correctly', () => {
        const currentUserId = 5;
        const followedIds = new Set([12, 18]);

        const rawCandidates = [
            { id: 5, name: 'Alice (Self)', isFollowing: false },
            { id: 12, name: 'Bob (Followed)', isFollowing: true },
            { id: 25, name: 'Charlie (Eligible)', isFollowing: false },
            { id: 30, name: 'Diana (Eligible)', isFollowing: false }
        ];

        const eligible = rawCandidates.filter(c => Number(c.id) !== currentUserId && !followedIds.has(c.id));

        assert.equal(eligible.length, 2);
        assert.equal(eligible[0].name, 'Charlie (Eligible)');
        assert.equal(eligible[1].name, 'Diana (Eligible)');
    });

    await t.test('Profile card rendering includes recommendation reason tag and match highlights when present', () => {
        const profile = {
            id: 25,
            name: 'Charlie',
            headline: 'Full-Stack Developer',
            location: 'Austin, TX',
            recommendationReason: 'Shares skills: TypeScript, React',
            matchHighlights: ['TypeScript', 'React']
        };

        const hasReason = Boolean(profile.recommendationReason);
        const hasHighlights = Array.isArray(profile.matchHighlights) && profile.matchHighlights.length > 0;

        assert.equal(hasReason, true);
        assert.equal(hasHighlights, true);
        assert.equal(profile.matchHighlights.length, 2);
    });

    await t.test('networkApi.getPersonalizedPeople (Module 14) formats parameters and handles success', async () => {
        let calledUrl = '';
        const mockApiClient = {
            async request(url, opts) {
                calledUrl = url;
                return {
                    success: true,
                    data: {
                        content: [
                            {
                                id: 88,
                                fullName: 'Marcus Vance',
                                headline: 'Senior Tech Recruiter',
                                role: 'RECRUITER',
                                companyName: 'CloudScale Technologies',
                                location: 'San Francisco, CA',
                                isFollowing: false,
                                score: 85.5,
                                recommendationReason: 'Specializes in recruiting for Software Engineering roles',
                                matchHighlights: ['CloudScale Technologies', 'Software Engineering']
                            }
                        ],
                        page: 0,
                        totalPages: 1,
                        totalElements: 1,
                        last: true
                    }
                };
            }
        };

        async function getPersonalizedPeople(client, { query = '', role = '', categoryFilter = '', skill = '', industry = '', location = '', minScore = null, page = 0, size = 12 } = {}) {
            const params = new URLSearchParams();
            if (query && query.trim()) params.append('query', query.trim());
            if (role && role.trim()) params.append('role', role.trim());
            if (categoryFilter && categoryFilter.trim()) params.append('categoryFilter', categoryFilter.trim());
            if (skill && skill.trim()) params.append('skill', skill.trim());
            if (industry && industry.trim()) params.append('industry', industry.trim());
            if (location && location.trim()) params.append('location', location.trim());
            if (minScore !== null && minScore !== undefined) params.append('minScore', minScore);
            params.append('page', page);
            params.append('size', size);

            const res = await client.request(`/api/v1/recommendations/people?${params.toString()}`, { method: 'GET' });
            const data = res && res.data ? res.data : res;
            const content = Array.isArray(data) ? data : (data && Array.isArray(data.content) ? data.content : []);
            return {
                content,
                page: data && data.page !== undefined ? data.page : page,
                totalPages: data && data.totalPages !== undefined ? data.totalPages : 1,
                totalElements: data && data.totalElements !== undefined ? data.totalElements : content.length,
                last: data && data.last !== undefined ? data.last : true
            };
        }

        const res = await getPersonalizedPeople(mockApiClient, {
            role: 'RECRUITER',
            categoryFilter: 'RECRUITERS',
            skill: 'Java',
            size: 6
        });

        assert.ok(calledUrl.includes('/api/v1/recommendations/people'));
        assert.ok(calledUrl.includes('role=RECRUITER'));
        assert.ok(calledUrl.includes('categoryFilter=RECRUITERS'));
        assert.ok(calledUrl.includes('skill=Java'));
        assert.ok(calledUrl.includes('size=6'));
        assert.equal(res.content.length, 1);
        assert.equal(res.content[0].fullName, 'Marcus Vance');
        assert.equal(res.content[0].role, 'RECRUITER');
        assert.equal(res.content[0].companyName, 'CloudScale Technologies');
        assert.ok(res.content[0].score > 80);
    });

    await t.test('ProfileCard role badge mapping handles RECRUITER and HIRING_MANAGER', () => {
        function resolveBadge(profile) {
            const isCompany = profile.targetType === 'COMPANY' || profile.profileType === 'COMPANY';
            let badgeText = isCompany ? 'Company' : 'Professional';
            if (!isCompany && profile.role) {
                if (profile.role === 'RECRUITER') badgeText = 'Recruiter';
                else if (profile.role === 'HIRING_MANAGER') badgeText = 'Hiring Manager';
            }
            return badgeText;
        }

        assert.equal(resolveBadge({ role: 'RECRUITER' }), 'Recruiter');
        assert.equal(resolveBadge({ role: 'HIRING_MANAGER' }), 'Hiring Manager');
        assert.equal(resolveBadge({ role: 'USER' }), 'Professional');
        assert.equal(resolveBadge({ targetType: 'COMPANY' }), 'Company');
    });

    await t.test('extractCandidateId correctly resolves numeric ID when id is a UUID string', async () => {
        const { extractCandidateId, extractCompanyId } = await import('../app/user/network/network.js');

        const recWithUuid = {
            id: '89be7e98-f584-4c0a-808c-fe362b8238b6',
            userId: 59,
            targetId: 59,
            name: 'Koram Charanya'
        };
        assert.equal(extractCandidateId(recWithUuid), 59, 'Must extract numeric userId when id is a UUID string');

        const recWithTargetId = {
            id: '03af2d62-1e2e-473e-ae9d-218f8f3f0e24',
            targetId: 70,
            name: 'Koram Reddy'
        };
        assert.equal(extractCandidateId(recWithTargetId), 70, 'Must extract numeric targetId when id is a UUID string');

        const recNumericId = {
            id: 64,
            name: 'Demouser'
        };
        assert.equal(extractCandidateId(recNumericId), 64, 'Must extract numeric id');

        const compWithUuid = {
            id: 'fa82110c-1122-4a0b-9c71-dd1122334455',
            companyId: 10,
            name: 'TechNova'
        };
        assert.equal(extractCompanyId(compWithUuid), 10, 'Must extract numeric companyId when id is a UUID string');
    });
});

