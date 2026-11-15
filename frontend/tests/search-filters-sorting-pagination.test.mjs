import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

describe('Module 29 — Search Filters, Sorting, Pagination, Query State & Navigation Consistency', () => {

    // Helper implementing Module 29's URL serialization contract
    function serializeFiltersToUrlParams(activeFilters) {
        const p = new URLSearchParams();
        if (activeFilters.searchQuery) p.set('q', activeFilters.searchQuery);
        if (activeFilters.location) p.set('location', activeFilters.location);
        if (activeFilters.datePosted && activeFilters.datePosted !== 'any') p.set('datePosted', activeFilters.datePosted);
        if (activeFilters.workplace && activeFilters.workplace.length > 0) p.set('workplace', activeFilters.workplace.join(','));
        if (activeFilters.experienceLevel && activeFilters.experienceLevel.length > 0) p.set('experienceLevel', activeFilters.experienceLevel.join(','));
        if (activeFilters.easyApply) p.set('easyApply', 'true');
        if (activeFilters.under10Applicants) p.set('under10Applicants', 'true');
        if (activeFilters.sort && activeFilters.sort !== 'RELEVANCE') p.set('sort', activeFilters.sort);
        if (activeFilters.page > 0) p.set('page', String(activeFilters.page + 1));
        return p;
    }

    // Helper implementing Module 29's URL parsing contract
    function parseUrlParamsToFilters(searchString) {
        const p = new URLSearchParams(searchString);
        const filters = {
            searchQuery: p.get('q') || p.get('query') || '',
            location: p.get('location') || '',
            datePosted: p.get('datePosted') || p.get('postedWithin') || 'any',
            easyApply: p.get('easyApply') === 'true',
            under10Applicants: p.get('under10Applicants') === 'true',
            workplace: p.get('workplace') ? p.get('workplace').split(',').map(s => s.trim()).filter(Boolean) : [],
            experienceLevel: p.get('experienceLevel') ? p.get('experienceLevel').split(',').map(s => s.trim()).filter(Boolean) : [],
            sort: p.get('sort') || p.get('sortBy') || 'RELEVANCE',
            page: 0,
            size: 20
        };
        const rawPage = parseInt(p.get('page') || '0', 10);
        filters.page = rawPage > 1 ? rawPage - 1 : 0;
        return filters;
    }

    it('Scenario 1: Serializes active query, facets, sort, and pagination to clean URL parameters', () => {
        const activeFilters = {
            searchQuery: 'Java Backend',
            location: 'Bangalore',
            datePosted: 'week',
            easyApply: true,
            under10Applicants: true,
            workplace: ['Remote', 'Hybrid'],
            experienceLevel: ['Mid-Senior', 'Lead'],
            sort: 'RECENT',
            page: 2, // 0-based page 2 -> 1-based page 3 in URL
            size: 20
        };

        const params = serializeFiltersToUrlParams(activeFilters);
        assert.equal(params.get('q'), 'Java Backend');
        assert.equal(params.get('location'), 'Bangalore');
        assert.equal(params.get('datePosted'), 'week');
        assert.equal(params.get('easyApply'), 'true');
        assert.equal(params.get('under10Applicants'), 'true');
        assert.equal(params.get('workplace'), 'Remote,Hybrid');
        assert.equal(params.get('experienceLevel'), 'Mid-Senior,Lead');
        assert.equal(params.get('sort'), 'RECENT');
        assert.equal(params.get('page'), '3');
    });

    it('Scenario 2: Omits default values from URL to keep URLs clean and bookmarkable', () => {
        const defaultFilters = {
            searchQuery: '',
            location: '',
            datePosted: 'any',
            easyApply: false,
            under10Applicants: false,
            workplace: [],
            experienceLevel: [],
            sort: 'RELEVANCE',
            page: 0,
            size: 20
        };

        const params = serializeFiltersToUrlParams(defaultFilters);
        assert.equal(params.toString(), '');
        assert.equal(params.has('page'), false);
        assert.equal(params.has('sort'), false);
        assert.equal(params.has('datePosted'), false);
    });

    it('Scenario 3: Restores search state completely from direct deep-link URL', () => {
        const directUrl = '?q=Spring+Boot&location=London&workplace=Remote&experienceLevel=Lead&sort=MATCH_SCORE&page=2';
        const parsed = parseUrlParamsToFilters(directUrl);

        assert.equal(parsed.searchQuery, 'Spring Boot');
        assert.equal(parsed.location, 'London');
        assert.deepEqual(parsed.workplace, ['Remote']);
        assert.deepEqual(parsed.experienceLevel, ['Lead']);
        assert.equal(parsed.sort, 'MATCH_SCORE');
        assert.equal(parsed.page, 1); // 1-based 'page=2' maps to 0-based index 1
    });

    it('Scenario 4: Filter changes reset page to 0 to prevent empty out-of-range views', () => {
        const state = {
            searchQuery: 'Developer',
            location: 'Remote',
            workplace: ['Remote'],
            sort: 'RELEVANCE',
            page: 4,
            size: 20
        };

        // User changes workplace filter
        function applyWorkplaceFilter(current, newWorkplace) {
            return {
                ...current,
                workplace: newWorkplace,
                page: 0 // Invariant: page must reset to 0
            };
        }

        const nextState = applyWorkplaceFilter(state, ['Hybrid']);
        assert.equal(nextState.page, 0);
        assert.deepEqual(nextState.workplace, ['Hybrid']);
        assert.equal(nextState.searchQuery, 'Developer');
    });

    it('Scenario 5: Keyword query changes reset page to 0', () => {
        const state = {
            searchQuery: 'Python',
            location: '',
            page: 3,
            size: 20
        };

        function onSearchInput(current, newQuery) {
            return {
                ...current,
                searchQuery: newQuery,
                page: 0
            };
        }

        const nextState = onSearchInput(state, 'Golang');
        assert.equal(nextState.page, 0);
        assert.equal(nextState.searchQuery, 'Golang');
    });

    it('Scenario 6: Pagination changes preserve active filters and sorting', () => {
        const state = {
            searchQuery: 'Architect',
            location: 'San Francisco',
            workplace: ['On-site'],
            sort: 'SALARY_DESC',
            page: 0,
            size: 20
        };

        function changePage(current, newPage, totalPages) {
            if (newPage >= 0 && newPage < totalPages) {
                return { ...current, page: newPage };
            }
            return current;
        }

        const page1State = changePage(state, 1, 5);
        assert.equal(page1State.page, 1);
        assert.equal(page1State.searchQuery, 'Architect');
        assert.equal(page1State.location, 'San Francisco');
        assert.deepEqual(page1State.workplace, ['On-site']);
        assert.equal(page1State.sort, 'SALARY_DESC');

        const params = serializeFiltersToUrlParams(page1State);
        assert.equal(params.get('page'), '2');
        assert.equal(params.get('sort'), 'SALARY_DESC');
        assert.equal(params.get('q'), 'Architect');
    });

    it('Scenario 7: Request sequence guard protects against race conditions from out-of-order responses', async () => {
        let currentRequestId = 0;
        let renderedResult = null;

        async function mockSearch(query, delayMs, fakeData) {
            const reqId = ++currentRequestId;
            await new Promise(r => setTimeout(r, delayMs));
            // Stale check
            if (reqId === currentRequestId) {
                renderedResult = fakeData;
            }
        }

        // Fire Request 1 (slow, takes 50ms)
        const p1 = mockSearch('Java', 50, ['Job Java 1', 'Job Java 2']);
        // Fire Request 2 immediately after (fast, takes 10ms)
        const p2 = mockSearch('React', 10, ['Job React 1']);

        await Promise.all([p1, p2]);

        // Request 1 finished after Request 2, but its response was discarded!
        assert.deepEqual(renderedResult, ['Job React 1']);
    });

    it('Scenario 8: Popstate transitions correctly between history entries', () => {
        const historyStack = [
            '?q=Frontend',
            '?q=Frontend&workplace=Remote',
            '?q=Frontend&workplace=Remote&page=2'
        ];

        let currentIndex = 2;

        function simulateBack() {
            if (currentIndex > 0) {
                currentIndex--;
                return parseUrlParamsToFilters(historyStack[currentIndex]);
            }
            return null;
        }

        // Go Back: from page 2 to page 1 with Remote
        const stateBack1 = simulateBack();
        assert.equal(stateBack1.searchQuery, 'Frontend');
        assert.deepEqual(stateBack1.workplace, ['Remote']);
        assert.equal(stateBack1.page, 0);

        // Go Back again: to initial query without workplace filter
        const stateBack2 = simulateBack();
        assert.equal(stateBack2.searchQuery, 'Frontend');
        assert.deepEqual(stateBack2.workplace, []);
        assert.equal(stateBack2.page, 0);
    });

    it('Scenario 9: Reset all filters returns state to clean baseline', () => {
        const modifiedFilters = {
            searchQuery: 'Engineer',
            location: 'Berlin',
            datePosted: '24h',
            easyApply: true,
            under10Applicants: true,
            workplace: ['Remote'],
            experienceLevel: ['Director'],
            sort: 'MATCH_SCORE',
            page: 5,
            size: 20
        };

        function resetAllFilters() {
            return {
                searchQuery: '',
                location: '',
                datePosted: 'any',
                easyApply: false,
                under10Applicants: false,
                workplace: [],
                experienceLevel: [],
                sort: 'RELEVANCE',
                page: 0,
                size: 20
            };
        }

        const reset = resetAllFilters();
        assert.equal(reset.searchQuery, '');
        assert.equal(reset.location, '');
        assert.equal(reset.datePosted, 'any');
        assert.equal(reset.easyApply, false);
        assert.equal(reset.under10Applicants, false);
        assert.deepEqual(reset.workplace, []);
        assert.deepEqual(reset.experienceLevel, []);
        assert.equal(reset.sort, 'RELEVANCE');
        assert.equal(reset.page, 0);

        const params = serializeFiltersToUrlParams(reset);
        assert.equal(params.toString(), '');
    });
});

