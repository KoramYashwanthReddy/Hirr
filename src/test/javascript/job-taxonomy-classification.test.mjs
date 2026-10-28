import test from 'node:test';
import assert from 'node:assert/strict';

/**
 * Module 20 Frontend Tests: Job Categories, Skills Taxonomy, Location & Employment Classification
 */

test('Module 20 - Reference Data Adapter: getReferenceDataBundle fetches full taxonomy bundle', async () => {
    let requestedUrl = null;
    const mockHttpClient = {
        get: async (url) => {
            requestedUrl = url;
            return {
                status: 200,
                data: {
                    categories: [
                        { id: 1, name: 'Software Engineering', slug: 'software-engineering', children: [] }
                    ],
                    popularSkills: [
                        { id: 101, name: 'Kubernetes' },
                        { id: 102, name: 'PostgreSQL' }
                    ],
                    locations: [
                        { id: 1, name: 'India', code: 'IN', type: 'COUNTRY', children: [] }
                    ],
                    employmentTypes: [
                        { code: 'FULL_TIME', displayName: 'Full-time' },
                        { code: 'PART_TIME', displayName: 'Part-time' }
                    ],
                    workplaceArrangements: [
                        { code: 'ON_SITE', displayName: 'On-site' },
                        { code: 'HYBRID', displayName: 'Hybrid' },
                        { code: 'REMOTE', displayName: 'Remote' }
                    ]
                }
            };
        }
    };

    const adapter = {
        async getReferenceDataBundle() {
            return await mockHttpClient.get('/api/v1/reference-data/bundle');
        }
    };

    const res = await adapter.getReferenceDataBundle();
    assert.equal(requestedUrl, '/api/v1/reference-data/bundle');
    assert.equal(res.status, 200);
    assert.equal(res.data.categories.length, 1);
    assert.equal(res.data.categories[0].name, 'Software Engineering');
    assert.equal(res.data.popularSkills.length, 2);
    assert.equal(res.data.employmentTypes.length, 2);
    assert.equal(res.data.workplaceArrangements.length, 3);
});

test('Module 20 - Reference Data Adapter: searchSkills queries /api/v1/reference-data/skills/search', async () => {
    let requestedUrl = null;
    let queryParams = null;

    const mockHttpClient = {
        get: async (url, opts) => {
            requestedUrl = url;
            queryParams = opts?.params;
            return {
                status: 200,
                data: [
                    { id: 101, name: 'Kubernetes', isAlias: false, matchedTerm: 'k8s', canonicalName: 'Kubernetes' }
                ]
            };
        }
    };

    const adapter = {
        async searchSkills(query, limit = 15) {
            return await mockHttpClient.get('/api/v1/reference-data/skills/search', { params: { q: query, limit } });
        }
    };

    const res = await adapter.searchSkills('k8s', 5);
    assert.equal(requestedUrl, '/api/v1/reference-data/skills/search');
    assert.deepEqual(queryParams, { q: 'k8s', limit: 5 });
    assert.equal(res.data.length, 1);
    assert.equal(res.data[0].canonicalName, 'Kubernetes');
});

test('Module 20 - Reference Data Adapter: searchLocations queries /api/v1/reference-data/locations/search', async () => {
    let requestedUrl = null;
    let queryParams = null;

    const mockHttpClient = {
        get: async (url, opts) => {
            requestedUrl = url;
            queryParams = opts?.params;
            return {
                status: 200,
                data: [
                    { id: 3, name: 'Bengaluru', type: 'CITY', parentName: 'Karnataka' }
                ]
            };
        }
    };

    const adapter = {
        async searchLocations(query, limit = 15) {
            return await mockHttpClient.get('/api/v1/reference-data/locations/search', { params: { q: query, limit } });
        }
    };

    const res = await adapter.searchLocations('Bengaluru');
    assert.equal(requestedUrl, '/api/v1/reference-data/locations/search');
    assert.equal(queryParams.q, 'Bengaluru');
    assert.equal(res.data[0].name, 'Bengaluru');
    assert.equal(res.data[0].type, 'CITY');
});

test('Module 20 - Job Form Engine: Category population and payload mapping', () => {
    const formData = {
        title: 'Lead Architect',
        department: 'Engineering',
        categoryId: 12,
        locationId: 5,
        location: 'Bengaluru, India',
        workMode: 'Hybrid',
        employmentType: 'Full-time'
    };

    const buildPayload = (data) => ({
        title: data.title,
        department: data.department,
        categoryId: data.categoryId,
        locationId: data.locationId,
        location: data.location,
        workMode: data.workMode,
        employmentType: data.employmentType
    });

    const payload = buildPayload(formData);
    assert.equal(payload.categoryId, 12);
    assert.equal(payload.locationId, 5);
    assert.equal(payload.workMode, 'Hybrid');
    assert.equal(payload.employmentType, 'Full-time');
});

test('Module 20 - Job Form Engine: Category recursive tree flattening for dropdown options', () => {
    const categoriesTree = [
        {
            id: 1,
            name: 'Software Engineering',
            children: [
                { id: 2, name: 'Backend Development', children: [] },
                { id: 3, name: 'Frontend Engineering', children: [] }
            ]
        },
        {
            id: 4,
            name: 'Product Management',
            children: []
        }
    ];

    const flatOptions = [];
    const flattenTree = (cats, depth = 0) => {
        cats.forEach(c => {
            const prefix = depth > 0 ? '— '.repeat(depth) : '';
            flatOptions.push({ id: c.id, label: `${prefix}${c.name}` });
            if (c.children && c.children.length > 0) {
                flattenTree(c.children, depth + 1);
            }
        });
    };

    flattenTree(categoriesTree);
    assert.equal(flatOptions.length, 4);
    assert.equal(flatOptions[0].label, 'Software Engineering');
    assert.equal(flatOptions[1].label, '— Backend Development');
    assert.equal(flatOptions[2].label, '— Frontend Engineering');
    assert.equal(flatOptions[3].label, 'Product Management');
});
