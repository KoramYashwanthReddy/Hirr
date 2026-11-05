import test from 'node:test';
import assert from 'node:assert/strict';
import { SearchStateManager, SEARCH_STATUS, CANONICAL_DOMAINS, CANONICAL_SORTS } from '../app/user/search/search-state.js';

/**
 * HirrApp Unified Search Platform (HUSP) — Module 35 Frontend Test Suite
 * Search State, History, and Interaction Management
 *
 * Verifies:
 * - Canonical Search State Model initialization & state invariants
 * - Explicit transitions: query submission, domain switch, filter application, sort, pagination
 * - Normalization & boundary validation (domains, sorts, page bounds)
 * - URL serialization & deserialization (shareable, minimal, parameter encoding)
 * - Browser Back / Forward (popstate) restoration without history-push loops
 * - Asynchronous request sequencing & stale response protection
 * - Safe handling of aborted/cancelled requests without error flashing
 * - Separation between autocomplete typing and committed search context
 * - Privacy & storage boundaries (zero token/secret leakage into storage)
 */

test('Module 35 - Canonical State Model: initializes with clean default structure and invariants', () => {
    const manager = new SearchStateManager();
    const state = manager.getState();

    assert.equal(state.submittedQuery, '');
    assert.equal(state.typedQuery, '');
    assert.equal(state.activeDomain, 'ALL');
    assert.equal(state.page, 0);
    assert.equal(state.size, 20);
    assert.equal(state.sort, 'relevance');
    assert.equal(state.status, SEARCH_STATUS.IDLE);
    assert.equal(state.totalCount, 0);
    assert.equal(state.partialResults, false);
    assert.equal(state.errorMessage, null);
    assert.deepEqual(state.filters, {
        location: '',
        workMode: '',
        company: '',
        experience: '',
        facets: {}
    });
});

test('Module 35 - Query Submission Transition: normalizes query, resets page, preserves domain & compatible filters', () => {
    const manager = new SearchStateManager();
    manager.switchDomain('JOB', false);
    manager.applyFilters({ location: 'Bengaluru', workMode: 'hybrid' }, false);
    manager.changePage(3, false);

    const updated = manager.submitQuery('   Staff Java Architect   ', false);

    assert.equal(updated.submittedQuery, 'Staff Java Architect');
    assert.equal(updated.typedQuery, 'Staff Java Architect');
    assert.equal(updated.page, 0, 'Pagination must reset to 0 on new query submission');
    assert.equal(updated.activeDomain, 'JOB', 'Active domain must be preserved');
    assert.equal(updated.filters.location, 'Bengaluru', 'Filters must be preserved');
    assert.equal(updated.filters.workMode, 'hybrid');
});

test('Module 35 - Autocomplete Boundary: typing updates typedQuery without overwriting submittedQuery', () => {
    const manager = new SearchStateManager();
    manager.submitQuery('Fullstack Engineer', false);

    // User starts typing in autocomplete input
    manager.setTypedQuery('Fullstack Engineer and Go');
    const state = manager.getState();

    assert.equal(state.typedQuery, 'Fullstack Engineer and Go');
    assert.equal(state.submittedQuery, 'Fullstack Engineer', 'Committed search query must not change merely on typing');
});

test('Module 35 - Domain Switch Transition: normalizes aliases, resets page, preserves query and sort', () => {
    const manager = new SearchStateManager();
    manager.submitQuery('Cloud Infrastructure', false);
    manager.changeSort('recent', false);
    manager.changePage(2, false);

    // Test alias normalization: 'people' -> 'CANDIDATE', 'jobs' -> 'JOB'
    manager.switchDomain('people', false);
    let state = manager.getState();
    assert.equal(state.activeDomain, 'CANDIDATE');
    assert.equal(state.page, 0, 'Page must reset on domain switch');
    assert.equal(state.submittedQuery, 'Cloud Infrastructure');
    assert.equal(state.sort, 'recent');

    manager.switchDomain('jobs', false);
    state = manager.getState();
    assert.equal(state.activeDomain, 'JOB');

    manager.switchDomain('documents', false);
    state = manager.getState();
    assert.equal(state.activeDomain, 'DOCUMENT');

    // Unknown domain falls back to 'ALL'
    manager.switchDomain('unknown_domain', false);
    state = manager.getState();
    assert.equal(state.activeDomain, 'ALL');
});

test('Module 35 - Filter & Sort Transitions: apply and reset filters, validate sort options', () => {
    const manager = new SearchStateManager();
    manager.submitQuery('Kubernetes', false);
    manager.changePage(4, false);

    // Apply filters
    manager.applyFilters({ location: 'Hyderabad', company: 'Google', experience: 'senior' }, false);
    let state = manager.getState();
    assert.equal(state.page, 0, 'Page must reset on filter application');
    assert.equal(state.filters.location, 'Hyderabad');
    assert.equal(state.filters.company, 'Google');
    assert.equal(state.filters.experience, 'senior');
    assert.equal(state.submittedQuery, 'Kubernetes');

    // Change sort (date alias maps to recent)
    manager.changeSort('date', false);
    state = manager.getState();
    assert.equal(state.sort, 'recent');
    assert.equal(state.page, 0);

    // Invalid sort falls back to relevance
    manager.changeSort('unsupported_sort', false);
    state = manager.getState();
    assert.equal(state.sort, 'relevance');

    // Reset filters
    manager.resetFilters(false);
    state = manager.getState();
    assert.equal(state.filters.location, '');
    assert.equal(state.filters.company, '');
    assert.equal(state.filters.experience, '');
    assert.equal(state.submittedQuery, 'Kubernetes', 'Query must remain intact when resetting filters');
});

test('Module 35 - Pagination Boundaries: clamps negative or invalid page numbers, preserves all search parameters', () => {
    const manager = new SearchStateManager();
    manager.submitQuery('Python Developer', false);
    manager.switchDomain('JOB', false);
    manager.applyFilters({ location: 'Remote' }, false);
    manager.changeSort('recent', false);

    // Valid page change
    manager.changePage(3, false);
    let state = manager.getState();
    assert.equal(state.page, 3);
    assert.equal(state.submittedQuery, 'Python Developer');
    assert.equal(state.activeDomain, 'JOB');
    assert.equal(state.filters.location, 'Remote');
    assert.equal(state.sort, 'recent');

    // Negative page clamps to 0
    manager.changePage(-5, false);
    assert.equal(manager.getState().page, 0);

    // Non-numeric page clamps to 0
    manager.changePage('invalid_page', false);
    assert.equal(manager.getState().page, 0);
});

test('Module 35 - URL Serialization: serializes only non-default, non-sensitive parameters with safe encoding', () => {
    const manager = new SearchStateManager();
    
    // Default state produces empty query string
    assert.equal(manager.toSearchParams().toString(), '');

    // Populated state serializes correctly
    manager.submitQuery('C++ & Linux Kernel', false);
    manager.switchDomain('JOB', false);
    manager.applyFilters({ location: 'Bengaluru, India', workMode: 'onsite' }, false);
    manager.changeSort('recent', false);
    manager.changePage(2, false);

    const searchParams = manager.toSearchParams();
    assert.equal(searchParams.get('q'), 'C++ & Linux Kernel');
    assert.equal(searchParams.get('type'), 'JOB');
    assert.equal(searchParams.get('location'), 'Bengaluru, India');
    assert.equal(searchParams.get('workMode'), 'onsite');
    assert.equal(searchParams.get('sort'), 'recent');
    assert.equal(searchParams.get('page'), '2');

    // URL string encodes special characters safely
    const urlStr = searchParams.toString();
    assert.ok(urlStr.includes('q=C%2B%2B+%26+Linux+Kernel'));
});

test('Module 35 - URL Deserialization: restores state accurately from query string and rejects invalid values', () => {
    const manager = new SearchStateManager();
    const queryStr = '?q=Data+Engineer&type=PEOPLE&page=4&sort=date&location=Mumbai&workMode=hybrid&unknownKey=hackedValue';

    const restored = manager.fromSearchParams(queryStr);

    assert.equal(restored.submittedQuery, 'Data Engineer');
    assert.equal(restored.typedQuery, 'Data Engineer');
    assert.equal(restored.activeDomain, 'CANDIDATE', 'PEOPLE alias should normalize to CANDIDATE');
    assert.equal(restored.page, 4);
    assert.equal(restored.sort, 'recent', 'date alias should normalize to recent');
    assert.equal(restored.filters.location, 'Mumbai');
    assert.equal(restored.filters.workMode, 'hybrid');
    assert.equal(restored.filters.unknownKey, undefined, 'Unknown parameters must not enter filters');
});

test('Module 35 - PopState Navigation: restores history snapshot without pushState infinite loops', () => {
    const manager = new SearchStateManager();

    // Emulate history state snapshot
    const fakeHistoryState = {
        q: 'Site Reliability Engineer',
        type: 'JOB',
        page: 1,
        sort: 'relevance',
        filters: { location: 'Delhi', workMode: 'remote' }
    };

    let pushCount = 0;
    manager.syncUrl = () => { pushCount++; };

    // Simulate popstate event
    const restored = manager.handlePopState({ state: fakeHistoryState });

    assert.equal(restored.submittedQuery, 'Site Reliability Engineer');
    assert.equal(restored.activeDomain, 'JOB');
    assert.equal(restored.page, 1);
    assert.equal(restored.filters.location, 'Delhi');
    assert.equal(restored.filters.workMode, 'remote');
    assert.equal(pushCount, 0, 'Popstate restoration must not invoke syncUrl to prevent infinite navigation loops');
});

test('Module 35 - Request Lifecycle: generates unique request IDs and ignores stale asynchronous responses', () => {
    const manager = new SearchStateManager();

    // Request 1 starts
    const req1 = manager.beginSearchRequest();
    assert.equal(req1.requestId, 1);
    assert.equal(manager.getState().status, SEARCH_STATUS.LOADING);

    // Request 2 starts before Request 1 completes (e.g. user submitted new search or changed filter)
    const req2 = manager.beginSearchRequest();
    assert.equal(req2.requestId, 2);
    assert.equal(manager.getState().status, SEARCH_STATUS.LOADING);

    // Request 2 completes successfully first
    const req2Handled = manager.handleSearchSuccess(req2.requestId, { totalCount: 15, partialResults: false });
    assert.equal(req2Handled, true);
    assert.equal(manager.getState().status, SEARCH_STATUS.SUCCESS);
    assert.equal(manager.getState().totalCount, 15);

    // Stale Request 1 completes later with older data (e.g. totalCount: 5)
    const req1Handled = manager.handleSearchSuccess(req1.requestId, { totalCount: 5 });
    assert.equal(req1Handled, false, 'Older request must be detected as stale and dropped');
    assert.equal(manager.getState().totalCount, 15, 'State must not be overwritten by stale request');
    assert.equal(manager.getState().status, SEARCH_STATUS.SUCCESS);
});

test('Module 35 - Request Lifecycle: cancelled/aborted requests do not trigger false error states', () => {
    const manager = new SearchStateManager();
    const req = manager.beginSearchRequest();

    // Abort controller simulates user navigation or keystroke cancellation
    const abortErr = new Error('The user aborted a request.');
    abortErr.name = 'AbortError';

    const errorHandled = manager.handleSearchError(req.requestId, abortErr);
    assert.equal(errorHandled, false, 'AbortError must not transition state to ERROR');
    assert.notEqual(manager.getState().status, SEARCH_STATUS.ERROR);
});

test('Module 35 - Storage & Session Boundaries: clearSessionState resets all context on identity change', () => {
    const manager = new SearchStateManager();
    manager.submitQuery('Confidential Leadership Role', false);
    manager.applyFilters({ location: 'Singapore' }, false);

    assert.equal(manager.getState().submittedQuery, 'Confidential Leadership Role');

    // User logs out or changes account
    manager.clearSessionState();
    const cleared = manager.getState();

    assert.equal(cleared.submittedQuery, '');
    assert.equal(cleared.typedQuery, '');
    assert.equal(cleared.activeDomain, 'ALL');
    assert.equal(cleared.filters.location, '');
    assert.equal(cleared.status, SEARCH_STATUS.IDLE);
});

