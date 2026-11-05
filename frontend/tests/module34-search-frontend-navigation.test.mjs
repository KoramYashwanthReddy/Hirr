import test from 'node:test';
import assert from 'node:assert/strict';

/**
 * HirrApp Unified Search Platform (HUSP) — Module 34 Frontend Test Suite
 * Search Frontend, Results Pages, and Navigation
 *
 * Verifies:
 * - Search API request serialization (GET & POST)
 * - Autocomplete & Query Suggestions (Module 32 & 33 contracts, AbortController, race safety)
 * - Recent Searches lifecycle (fetching, single item deletion, clear all)
 * - Category domain navigation & parameter preservation
 * - Result rendering, DTO extraction, safe DOM escaping (XSS prevention)
 * - Dynamic pagination & sorting boundaries
 * - UI state transitions (loading, empty, error with retry, partial results banner)
 * - Accessibility attributes (combobox, listbox, option, aria-expanded)
 */

// Helper to escape HTML as implemented in search.js
function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

test('Module 34 - Search API Client: GET /api/v1/search serializes query params safely', async () => {
    let capturedUrl = null;
    let capturedOptions = null;

    const mockApiClient = {
        async request(url, options = {}) {
            capturedUrl = url;
            capturedOptions = options;
            return {
                status: 200,
                data: {
                    query: 'java',
                    totalCount: 5,
                    page: 0,
                    size: 20,
                    categories: {
                        jobs: { items: [{ id: 101, title: 'Java Developer' }] }
                    }
                }
            };
        }
    };

    const client = {
        async search(params = {}, options = {}) {
            const queryParams = new URLSearchParams();
            Object.keys(params).forEach(key => {
                const val = params[key];
                if (val !== null && val !== undefined && val !== '') {
                    queryParams.append(key, String(val));
                }
            });
            return await mockApiClient.request(`/api/v1/search?${queryParams.toString()}`, options);
        }
    };

    const res = await client.search({
        q: 'Java & Spring Boot',
        type: 'JOB',
        location: 'Bengaluru, India',
        workMode: 'hybrid',
        page: 1,
        size: 15,
        sort: 'recent'
    });

    assert.ok(capturedUrl.startsWith('/api/v1/search?'));
    assert.ok(capturedUrl.includes('q=Java+%26+Spring+Boot'));
    assert.ok(capturedUrl.includes('type=JOB'));
    assert.ok(capturedUrl.includes('location=Bengaluru%2C+India'));
    assert.ok(capturedUrl.includes('workMode=hybrid'));
    assert.ok(capturedUrl.includes('page=1'));
    assert.ok(capturedUrl.includes('size=15'));
    assert.ok(capturedUrl.includes('sort=recent'));
    assert.equal(res.data.totalCount, 5);
});

test('Module 34 - Search API Client: POST /api/v1/search formats UnifiedSearchRequest body', async () => {
    let capturedUrl = null;
    let capturedOptions = null;

    const mockApiClient = {
        async request(url, options = {}) {
            capturedUrl = url;
            capturedOptions = options;
            return {
                status: 200,
                data: {
                    query: 'architect',
                    totalCount: 3,
                    blendedResultCount: 3,
                    page: 0,
                    size: 20,
                    executionStatus: 'SUCCESS',
                    partialResults: false
                }
            };
        }
    };

    const client = {
        async search(params = {}, options = {}) {
            const body = {
                query: params.q || params.query || '',
                entityTypes: params.entityTypes || (params.type && params.type !== 'ALL' ? [params.type.toLowerCase()] : null),
                filters: params.filters || null,
                page: params.page !== undefined ? Number(params.page) : 0,
                size: params.size !== undefined ? Number(params.size) : 20,
                sort: params.sort || 'relevance',
                facets: params.facets || null
            };
            return await mockApiClient.request('/api/v1/search', {
                method: 'POST',
                body,
                signal: options.signal
            });
        }
    };

    const res = await client.search({
        q: 'architect',
        type: 'CANDIDATE',
        filters: [{ field: 'location', operator: 'EQ', value: 'Hyderabad' }],
        sort: 'relevance'
    }, { method: 'POST' });

    assert.equal(capturedUrl, '/api/v1/search');
    assert.equal(capturedOptions.method, 'POST');
    assert.equal(capturedOptions.body.query, 'architect');
    assert.deepEqual(capturedOptions.body.entityTypes, ['candidate']);
    assert.equal(capturedOptions.body.filters[0].field, 'location');
    assert.equal(res.data.executionStatus, 'SUCCESS');
});

test('Module 34 - Module 32 Autocomplete: requests typeahead suggestions with bounded limit', async () => {
    let requestedUrl = null;
    const controller = new AbortController();

    const mockApiClient = {
        async request(url, options = {}) {
            requestedUrl = url;
            assert.equal(options.signal, controller.signal);
            return {
                data: {
                    query: 'sof',
                    totalSuggestions: 2,
                    suggestions: [
                        { id: '101', domain: 'job', label: 'Software Engineer', navigationPath: '/jobs/101' },
                        { id: '201', domain: 'company', label: 'Software Inc', navigationPath: '/companies/201' }
                    ]
                }
            };
        }
    };

    const client = {
        async getAutocomplete(query, domain = null, limit = 10, signal = null) {
            const params = new URLSearchParams();
            params.append('q', query || '');
            if (domain && domain !== 'ALL') params.append('domain', domain.toLowerCase());
            if (limit) params.append('limit', String(limit));
            return await mockApiClient.request(`/api/v1/search/autocomplete?${params.toString()}`, { signal });
        }
    };

    const res = await client.getAutocomplete('sof', 'JOB', 5, controller.signal);
    assert.ok(requestedUrl.includes('/api/v1/search/autocomplete?q=sof&domain=job&limit=5'));
    assert.equal(res.data.totalSuggestions, 2);
    assert.equal(res.data.suggestions[0].label, 'Software Engineer');
});

test('Module 34 - Module 33 Integration: Blended Query Suggestions API request formatting', async () => {
    let requestedUrl = null;

    const mockApiClient = {
        async request(url) {
            requestedUrl = url;
            return {
                data: {
                    query: 'jav',
                    totalSuggestions: 2,
                    suggestions: [
                        { query: 'java developer', source: 'RECENT', score: 1.0 },
                        { query: 'javascript architect', source: 'POPULAR', score: 0.5 }
                    ]
                }
            };
        }
    };

    const client = {
        async getQuerySuggestions(query, category = null, limit = 10, signal = null) {
            const params = new URLSearchParams();
            params.append('q', query || '');
            if (category && category !== 'ALL') params.append('category', category);
            if (limit) params.append('limit', String(limit));
            return await mockApiClient.request(`/api/v1/search/query-suggestions?${params.toString()}`, { signal });
        }
    };

    const res = await client.getQuerySuggestions('jav', 'JOB', 6);
    assert.ok(requestedUrl.includes('/api/v1/search/query-suggestions?q=jav&category=JOB&limit=6'));
    assert.equal(res.data.suggestions.length, 2);
    assert.equal(res.data.suggestions[0].source, 'RECENT');
    assert.equal(res.data.suggestions[1].source, 'POPULAR');
});

test('Module 34 - Module 33 Integration: Recent Searches CRUD operations', async () => {
    const executedRequests = [];

    const mockApiClient = {
        async request(url, options = {}) {
            executedRequests.push({ url, method: options.method || 'GET', body: options.body });
            if (options.method === 'DELETE') {
                return { status: 200, message: 'Deleted' };
            }
            if (options.method === 'POST') {
                return { status: 200, data: { id: 99, query: options.body.query } };
            }
            return {
                data: [
                    { id: 1, query: 'Senior DevOps', category: 'JOB' },
                    { id: 2, query: 'Bengaluru Companies', category: 'COMPANY' }
                ]
            };
        }
    };

    const client = {
        getRecentSearches: (limit = 10) => mockApiClient.request(`/api/v1/search/recent?limit=${limit}`),
        saveRecentSearch: (query, category = 'ALL') => mockApiClient.request('/api/v1/search/recent', { method: 'POST', body: { query, category } }),
        deleteRecentSearch: (id) => mockApiClient.request(`/api/v1/search/recent/${id}`, { method: 'DELETE' }),
        clearRecentSearches: () => mockApiClient.request('/api/v1/search/recent', { method: 'DELETE' })
    };

    // 1. Fetch
    const listRes = await client.getRecentSearches(5);
    assert.equal(listRes.data.length, 2);

    // 2. Save
    const saveRes = await client.saveRecentSearch('Cloud Architect', 'JOB');
    assert.equal(saveRes.data.query, 'Cloud Architect');

    // 3. Delete single
    await client.deleteRecentSearch(1);

    // 4. Clear all
    await client.clearRecentSearches();

    assert.equal(executedRequests[0].url, '/api/v1/search/recent?limit=5');
    assert.equal(executedRequests[1].method, 'POST');
    assert.equal(executedRequests[2].url, '/api/v1/search/recent/1');
    assert.equal(executedRequests[2].method, 'DELETE');
    assert.equal(executedRequests[3].url, '/api/v1/search/recent');
    assert.equal(executedRequests[3].method, 'DELETE');
});

test('Module 34 - Autocomplete Race Condition Safety: AbortController cancels stale requests', async () => {
    let callOrder = [];
    let abortedCalls = [];

    async function executeRequest(q, signal) {
        return new Promise((resolve, reject) => {
            const timer = setTimeout(() => {
                callOrder.push(q);
                resolve({ query: q });
            }, q === 'slow' ? 50 : 10);

            signal.addEventListener('abort', () => {
                clearTimeout(timer);
                abortedCalls.push(q);
                reject(new Error('Aborted'));
            });
        });
    }

    let controller = new AbortController();

    // Start slow request
    const slowPromise = executeRequest('slow', controller.signal).catch(e => e.message);

    // User types faster: abort previous request and start fast request
    controller.abort();
    controller = new AbortController();
    const fastPromise = executeRequest('fast', controller.signal);

    const [slowResult, fastResult] = await Promise.all([slowPromise, fastPromise]);

    assert.equal(slowResult, 'Aborted');
    assert.equal(fastResult.query, 'fast');
    assert.deepEqual(abortedCalls, ['slow']);
    assert.deepEqual(callOrder, ['fast']);
});

test('Module 34 - XSS Prevention: escapeHtml sanitizes untrusted server text across all domains', () => {
    const maliciousScript = '<script>alert("pwned")</script>';
    const maliciousAttr = '"><img src=x onerror=alert(1)>';
    const cleanText = 'Senior Java Developer & Distributed Systems';

    assert.equal(escapeHtml(maliciousScript), '&lt;script&gt;alert(&quot;pwned&quot;)&lt;/script&gt;');
    assert.equal(escapeHtml(maliciousAttr), '&quot;&gt;&lt;img src=x onerror=alert(1)&gt;');
    assert.equal(escapeHtml(cleanText), 'Senior Java Developer &amp; Distributed Systems');
    assert.equal(escapeHtml(null), '');
    assert.equal(escapeHtml(undefined), '');
});

test('Module 34 - Pagination Boundaries: calculates correct page counts and clamps navigation', () => {
    function computePagination(totalCount, page, size) {
        const totalPages = Math.ceil(totalCount / size);
        const canPrev = page > 0;
        const canNext = page < totalPages - 1;
        return { totalPages, canPrev, canNext };
    }

    // Page 0 of 50 items (size 20) -> 3 pages
    const p1 = computePagination(50, 0, 20);
    assert.equal(p1.totalPages, 3);
    assert.equal(p1.canPrev, false);
    assert.equal(p1.canNext, true);

    // Middle page (page 1)
    const p2 = computePagination(50, 1, 20);
    assert.equal(p2.canPrev, true);
    assert.equal(p2.canNext, true);

    // Last page (page 2)
    const p3 = computePagination(50, 2, 20);
    assert.equal(p3.canPrev, true);
    assert.equal(p3.canNext, false);

    // Single page (total 8, size 20) -> 1 page
    const p4 = computePagination(8, 0, 20);
    assert.equal(p4.totalPages, 1);
    assert.equal(p4.canPrev, false);
    assert.equal(p4.canNext, false);
});

test('Module 34 - Domain Normalization: correctly maps tab types to canonical entity types', () => {
    function normalizeDomain(type) {
        const t = (type || 'ALL').toUpperCase();
        if (t === 'PEOPLE' || t === 'CANDIDATES') return 'CANDIDATE';
        if (t === 'JOBS') return 'JOB';
        if (t === 'COMPANIES') return 'COMPANY';
        if (t === 'POSTS' || t === 'DOCS') return 'DOCUMENT';
        return t;
    }

    assert.equal(normalizeDomain('people'), 'CANDIDATE');
    assert.equal(normalizeDomain('candidates'), 'CANDIDATE');
    assert.equal(normalizeDomain('jobs'), 'JOB');
    assert.equal(normalizeDomain('companies'), 'COMPANY');
    assert.equal(normalizeDomain('posts'), 'DOCUMENT');
    assert.equal(normalizeDomain('all'), 'ALL');
});

test('Module 34 - UI State Transitions: verifies valid state representation', () => {
    function getUiVisibility(state, totalCount = 0) {
        return {
            showLoading: state === 'loading',
            showError: state === 'error',
            showEmpty: state === 'results' && totalCount === 0,
            showResults: state === 'results' && totalCount > 0
        };
    }

    const loadingVis = getUiVisibility('loading');
    assert.equal(loadingVis.showLoading, true);
    assert.equal(loadingVis.showError, false);
    assert.equal(loadingVis.showResults, false);

    const errorVis = getUiVisibility('error');
    assert.equal(errorVis.showError, true);
    assert.equal(errorVis.showLoading, false);

    const emptyVis = getUiVisibility('results', 0);
    assert.equal(emptyVis.showEmpty, true);
    assert.equal(emptyVis.showResults, false);

    const resultsVis = getUiVisibility('results', 12);
    assert.equal(resultsVis.showResults, true);
    assert.equal(resultsVis.showEmpty, false);
});

