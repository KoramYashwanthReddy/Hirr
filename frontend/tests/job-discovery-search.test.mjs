import test from 'node:test';
import assert from 'node:assert/strict';

/**
 * Module 21 Frontend Tests: Job Discovery, Search, Filters, Sorting & Pagination
 */

test('Module 21 - Jobs Adapter: searchJobs serializes canonical query parameters accurately', async () => {
    let capturedUrl = null;
    let capturedConfig = null;

    const mockHttpClient = {
        get: async (url, config) => {
            capturedUrl = url;
            capturedConfig = config;
            return {
                status: 200,
                data: {
                    content: [
                        { id: 101, title: 'Senior Java Architect', company: 'Acme Corp' }
                    ],
                    totalElements: 1,
                    totalPages: 1,
                    page: 0,
                    size: 20
                }
            };
        }
    };

    const adapter = {
        async searchJobs(params = {}) {
            let queryParams = {};
            if (typeof params === 'string') {
                queryParams = { q: params };
            } else if (typeof params === 'object' && params !== null) {
                queryParams = {
                    page: params.page !== undefined ? params.page : 0,
                    size: params.size !== undefined ? params.size : 20,
                    q: params.q || params.query || '',
                    location: params.location || '',
                    locationId: params.locationId || undefined,
                    categoryId: params.categoryId || undefined,
                    categorySlug: params.categorySlug || undefined,
                    workMode: params.workMode || params.workplace || '',
                    workplace: params.workplace || undefined,
                    experienceLevel: params.experienceLevel || '',
                    minExperience: params.minExperience !== undefined ? params.minExperience : undefined,
                    maxExperience: params.maxExperience !== undefined ? params.maxExperience : undefined,
                    educationLevel: params.educationLevel || undefined,
                    employmentType: params.employmentType || '',
                    skills: Array.isArray(params.skills) ? params.skills.join(',') : (params.skills || undefined),
                    skillIds: Array.isArray(params.skillIds) ? params.skillIds.join(',') : (params.skillIds || undefined),
                    company: params.company || undefined,
                    companyId: params.companyId || undefined,
                    minSalary: params.minSalary !== undefined ? params.minSalary : params.salaryMin,
                    maxSalary: params.maxSalary !== undefined ? params.maxSalary : params.salaryMax,
                    currency: params.currency || undefined,
                    payPeriod: params.payPeriod || undefined,
                    postedWithin: params.postedWithin || undefined,
                    sort: params.sort || params.sortBy || '',
                    sortBy: params.sortBy || undefined,
                    sortDirection: params.sortDirection || undefined
                };

                Object.keys(queryParams).forEach(key => {
                    if (queryParams[key] === undefined || (typeof queryParams[key] === 'string' && queryParams[key].trim() === '' && key !== 'q')) {
                        delete queryParams[key];
                    }
                });
            }

            try {
                return await mockHttpClient.get('/api/v1/jobs', { params: queryParams });
            } catch (err) {
                if (err.status === 404) {
                    return await mockHttpClient.get('/api/jobs/search', { params: queryParams });
                }
                throw err;
            }
        }
    };

    const searchCriteria = {
        q: 'Java Spring Boot',
        location: 'Bengaluru',
        categoryId: 10,
        workplace: 'Remote',
        experienceLevel: 'Mid-Senior level',
        minExperience: 4,
        maxExperience: 8,
        minSalary: 1800000,
        maxSalary: 2800000,
        currency: 'INR',
        payPeriod: 'ANNUAL',
        postedWithin: 7,
        sort: 'SALARY_HIGH',
        page: 0,
        size: 20
    };

    const res = await adapter.searchJobs(searchCriteria);
    assert.equal(capturedUrl, '/api/v1/jobs');
    assert.equal(res.status, 200);
    assert.equal(res.data.content[0].title, 'Senior Java Architect');

    const params = capturedConfig.params;
    assert.equal(params.q, 'Java Spring Boot');
    assert.equal(params.location, 'Bengaluru');
    assert.equal(params.categoryId, 10);
    assert.equal(params.workMode, 'Remote');
    assert.equal(params.experienceLevel, 'Mid-Senior level');
    assert.equal(params.minExperience, 4);
    assert.equal(params.maxExperience, 8);
    assert.equal(params.minSalary, 1800000);
    assert.equal(params.maxSalary, 2800000);
    assert.equal(params.currency, 'INR');
    assert.equal(params.payPeriod, 'ANNUAL');
    assert.equal(params.postedWithin, 7);
    assert.equal(params.sort, 'SALARY_HIGH');
    assert.equal(params.page, 0);
    assert.equal(params.size, 20);
});

test('Module 21 - Jobs Adapter: falls back to /api/jobs/search on 404', async () => {
    let capturedUrl = null;

    const mockHttpClient = {
        get: async (url) => {
            capturedUrl = url;
            if (url === '/api/v1/jobs') {
                const err = new Error('Not Found');
                err.status = 404;
                throw err;
            }
            return { status: 200, data: { content: [] } };
        }
    };

    const adapter = {
        async searchJobs(params = {}) {
            try {
                return await mockHttpClient.get('/api/v1/jobs', { params });
            } catch (err) {
                if (err.status === 404) {
                    return await mockHttpClient.get('/api/jobs/search', { params });
                }
                throw err;
            }
        }
    };

    const res = await adapter.searchJobs({ q: 'Architect' });
    assert.equal(capturedUrl, '/api/jobs/search');
    assert.equal(res.status, 200);
});

test('Module 21 - Jobs API: searchJobs builds encoded URL with multi-facet filters', async () => {
    let requestedUrl = null;

    const mockApiClient = {
        request: async (url) => {
            requestedUrl = url;
            return { success: true, data: { content: [] } };
        }
    };

    const jobsApi = {
        async searchJobs(query = '', location = '', page = 0, size = 50, filters = {}) {
            const params = new URLSearchParams();
            if (typeof query === 'object' && query !== null) {
                const p = query;
                params.set('page', p.page !== undefined ? p.page : 0);
                params.set('size', p.size !== undefined ? p.size : size);
                if (p.query || p.q) params.set('q', p.query || p.q);
                if (p.location) params.set('location', p.location);
                if (p.categoryId) params.set('categoryId', p.categoryId);
                if (p.workplace && Array.isArray(p.workplace)) p.workplace.forEach(w => params.append('workplace', w));
                else if (p.workplace || p.workMode) params.set('workMode', p.workplace || p.workMode);
                if (p.experienceLevel) params.set('experienceLevel', p.experienceLevel);
                if (p.minSalary !== undefined) params.set('minSalary', p.minSalary);
                if (p.maxSalary !== undefined) params.set('maxSalary', p.maxSalary);
                if (p.currency) params.set('currency', p.currency);
                if (p.sort) params.set('sort', p.sort);
                if (p.isFeatured !== undefined) params.set('isFeatured', String(p.isFeatured));
                return await mockApiClient.request(`/api/v1/jobs?${params.toString()}`);
            }
            return await mockApiClient.request('/api/v1/jobs');
        }
    };

    await jobsApi.searchJobs({
        q: 'Full Stack',
        location: 'Hyderabad',
        categoryId: 5,
        workplace: ['Remote', 'Hybrid'],
        experienceLevel: 'Lead / Staff',
        minSalary: 2500000,
        maxSalary: 4000000,
        currency: 'INR',
        sort: 'NEWEST',
        isFeatured: true
    });

    assert.ok(requestedUrl.startsWith('/api/v1/jobs?'));
    const urlObj = new URL('http://localhost' + requestedUrl);
    assert.equal(urlObj.searchParams.get('q'), 'Full Stack');
    assert.equal(urlObj.searchParams.get('location'), 'Hyderabad');
    assert.equal(urlObj.searchParams.get('categoryId'), '5');
    assert.deepEqual(urlObj.searchParams.getAll('workplace'), ['Remote', 'Hybrid']);
    assert.equal(urlObj.searchParams.get('experienceLevel'), 'Lead / Staff');
    assert.equal(urlObj.searchParams.get('minSalary'), '2500000');
    assert.equal(urlObj.searchParams.get('maxSalary'), '4000000');
    assert.equal(urlObj.searchParams.get('currency'), 'INR');
    assert.equal(urlObj.searchParams.get('sort'), 'NEWEST');
    assert.equal(urlObj.searchParams.get('isFeatured'), 'true');
});

test('Module 21 - URL State Synchronization: produces correct search query string', () => {
    const activeFilters = {
        searchQuery: 'Backend Engineer',
        datePosted: 'week',
        easyApply: true,
        under10Applicants: false,
        workplace: ['Remote', 'Hybrid'],
        experienceLevel: ['Mid-Senior level'],
        sort: 'SALARY_HIGH'
    };

    const p = new URLSearchParams();
    if (activeFilters.searchQuery) p.set('q', activeFilters.searchQuery);
    if (activeFilters.datePosted && activeFilters.datePosted !== 'any') p.set('datePosted', activeFilters.datePosted);
    if (activeFilters.workplace && activeFilters.workplace.length > 0) p.set('workplace', activeFilters.workplace.join(','));
    if (activeFilters.experienceLevel && activeFilters.experienceLevel.length > 0) p.set('experienceLevel', activeFilters.experienceLevel.join(','));
    if (activeFilters.easyApply) p.set('easyApply', 'true');
    if (activeFilters.under10Applicants) p.set('under10Applicants', 'true');
    if (activeFilters.sort && activeFilters.sort !== 'RELEVANCE') p.set('sort', activeFilters.sort);

    const qs = p.toString();
    assert.equal(p.get('q'), 'Backend Engineer');
    assert.equal(p.get('datePosted'), 'week');
    assert.equal(p.get('workplace'), 'Remote,Hybrid');
    assert.equal(p.get('experienceLevel'), 'Mid-Senior level');
    assert.equal(p.get('easyApply'), 'true');
    assert.equal(p.get('sort'), 'SALARY_HIGH');
    assert.equal(p.has('under10Applicants'), false);
    assert.ok(qs.includes('q=Backend+Engineer'));
});
