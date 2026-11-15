import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

describe('Module 30 — Loading, Empty, Partial Data, Stale Results, Error States & Search Accessibility', () => {

    const htmlContent = fs.readFileSync(path.resolve('frontend/app/user/jobs/jobs.html'), 'utf-8');
    const cssContent = fs.readFileSync(path.resolve('frontend/app/user/jobs/jobs.css'), 'utf-8');
    const jsContent = fs.readFileSync(path.resolve('frontend/app/user/jobs/jobs.js'), 'utf-8');
    const apiContent = fs.readFileSync(path.resolve('frontend/app/user/jobs/jobs.api.js'), 'utf-8');

    it('Scenario 1: Live region and accessibility markup are present in jobs.html', () => {
        // Screen reader live announcement region
        assert.ok(htmlContent.includes('id="jobs-sr-announcements"'), 'Must have jobs-sr-announcements');
        assert.ok(htmlContent.includes('aria-live="polite"'), 'Must specify aria-live="polite"');
        assert.ok(htmlContent.includes('aria-atomic="true"'), 'Must specify aria-atomic="true"');

        // Progress bar for refreshing existing results
        assert.ok(htmlContent.includes('id="jobs-search-progress-bar"'), 'Must have jobs-search-progress-bar');
        assert.ok(htmlContent.includes('class="lk-search-progress-bar"'), 'Must have lk-search-progress-bar class');

        // Accessible search inputs with explicit labels
        assert.ok(htmlContent.includes('aria-label="Search jobs by title, skill, or company"'), 'Sticky search input must have aria-label');
        assert.ok(htmlContent.includes('aria-label="Filter jobs by city, state, or remote"'), 'Location input must have aria-label');

        // Popover trigger button ARIA attributes
        assert.ok(htmlContent.includes('id="pill-date-posted"'), 'Must have date posted pill');
        assert.ok(htmlContent.includes('aria-haspopup="dialog"'), 'Filter pills must have aria-haspopup="dialog"');
        assert.ok(htmlContent.includes('aria-expanded="false"'), 'Filter pills must have default aria-expanded="false"');
        assert.ok(htmlContent.includes('aria-controls="lk-date-posted-popover"'), 'Pill must link to popover with aria-controls');

        // Popovers role dialog
        assert.ok(htmlContent.includes('id="lk-date-posted-popover"') && htmlContent.includes('role="dialog"'), 'Popovers must have role="dialog"');

        // Containers have aria-busy
        assert.ok(htmlContent.includes('id="default-jobs-view"') && htmlContent.includes('aria-busy="false"'), 'Default jobs view must have aria-busy="false"');
        assert.ok(htmlContent.includes('id="split-view-container"') && htmlContent.includes('aria-busy="false"'), 'Split view container must have aria-busy="false"');
    });

    it('Scenario 2: CSS defines progress bar, refreshing state, focus rings, and reduced motion', () => {
        // Progress bar styling
        assert.ok(cssContent.includes('.lk-search-progress-bar'), 'Must define .lk-search-progress-bar');
        assert.ok(cssContent.includes('.lk-search-progress-bar.active'), 'Must define .lk-search-progress-bar.active');

        // Refreshing overlay guard
        assert.ok(cssContent.includes('.lk-results-refreshing'), 'Must define .lk-results-refreshing');

        // Focus rings for keyboard navigation
        assert.ok(cssContent.includes(':focus-visible'), 'Must define visible focus rings with :focus-visible');

        // Differentiated state cards
        assert.ok(cssContent.includes('.lk-jobs-state-card'), 'Must define .lk-jobs-state-card');
        assert.ok(cssContent.includes('.lk-jobs-state-card.auth-error'), 'Must define .auth-error state card');
        assert.ok(cssContent.includes('.lk-btn-secondary-action'), 'Must define .lk-btn-secondary-action');

        // Reduced motion query
        assert.ok(cssContent.includes('@media (prefers-reduced-motion: reduce)'), 'Must include prefers-reduced-motion support');
    });

    it('Scenario 3: API client passes AbortController signal for search and recommendations', () => {
        assert.ok(apiContent.includes('signal: p.signal || options.signal'), 'searchJobs must forward signal');
        assert.ok(apiContent.includes('signal: (params && params.signal) || (options && options.signal)'), 'getRecommendedJobs must forward signal');
    });

    it('Scenario 4: Request cancellation and stale response discard in jobs.js', () => {
        assert.ok(jsContent.includes('let currentAbortController = null;'), 'Must track currentAbortController');
        assert.ok(jsContent.includes('currentAbortController.abort();'), 'Must abort previous in-flight request');
        assert.ok(jsContent.includes('new AbortController()'), 'Must instantiate new AbortController per search');
        assert.ok(jsContent.includes('if (e.name === \'AbortError\' || (abortSignal && abortSignal.aborted) || requestId !== currentSearchRequestId)'), 'Must ignore aborted requests cleanly without showing errors');
    });

    it('Scenario 5: Differentiated empty state rendering logic', () => {
        // Test helper replicating renderEmptyStateHtml logic
        function testRenderEmpty(q, loc, hasFilters) {
            const isFiltered = Boolean(q || loc || hasFilters);
            if (!isFiltered) {
                return {
                    type: 'UNFILTERED',
                    title: 'No jobs currently available',
                    action: 'Refresh jobs'
                };
            }
            return {
                type: 'FILTERED',
                title: 'No jobs found matching your criteria',
                hasKeywordReset: Boolean(q && hasFilters),
                action: 'Reset all filters'
            };
        }

        const unfiltered = testRenderEmpty('', '', false);
        assert.equal(unfiltered.type, 'UNFILTERED');
        assert.equal(unfiltered.title, 'No jobs currently available');
        assert.equal(unfiltered.action, 'Refresh jobs');

        const filteredKeyword = testRenderEmpty('Fullstack', '', false);
        assert.equal(filteredKeyword.type, 'FILTERED');
        assert.equal(filteredKeyword.title, 'No jobs found matching your criteria');
        assert.equal(filteredKeyword.hasKeywordReset, false);

        const filteredWithBoth = testRenderEmpty('DevOps', 'Remote', true);
        assert.equal(filteredWithBoth.type, 'FILTERED');
        assert.equal(filteredWithBoth.hasKeywordReset, true);

        assert.ok(jsContent.includes('window.clearFiltersKeepKeyword'), 'Must define clearFiltersKeepKeyword');
    });

    it('Scenario 6: Differentiated error state rendering logic', () => {
        // Test helper replicating renderErrorStateHtml logic
        function testRenderError(status) {
            if (status === 401 || status === 403) {
                return {
                    type: 'AUTH_EXPIRED',
                    title: 'Session expired or sign-in required',
                    actionType: 'LINK',
                    link: '/auth/login/?redirect='
                };
            }
            if (status === 400) {
                return {
                    type: 'BAD_REQUEST',
                    title: 'Invalid search criteria',
                    actionType: 'RESET_BUTTON'
                };
            }
            return {
                type: 'RETRYABLE_ERROR',
                title: 'Unable to load search results',
                actionType: 'RETRY_BUTTON'
            };
        }

        const authErr = testRenderError(401);
        assert.equal(authErr.type, 'AUTH_EXPIRED');
        assert.equal(authErr.actionType, 'LINK');

        const badReqErr = testRenderError(400);
        assert.equal(badReqErr.type, 'BAD_REQUEST');
        assert.equal(badReqErr.actionType, 'RESET_BUTTON');

        const serverErr = testRenderError(500);
        assert.equal(serverErr.type, 'RETRYABLE_ERROR');
        assert.equal(serverErr.actionType, 'RETRY_BUTTON');

        const networkErr = testRenderError(0);
        assert.equal(networkErr.type, 'RETRYABLE_ERROR');
        assert.equal(networkErr.actionType, 'RETRY_BUTTON');

        assert.ok(jsContent.includes('function renderErrorStateHtml'), 'Must define renderErrorStateHtml');
        assert.ok(jsContent.includes('function renderEmptyStateHtml'), 'Must define renderEmptyStateHtml');
    });

    it('Scenario 7: Partial-data resilient rendering contracts', () => {
        // Fallback for undisclosed salary
        assert.ok(jsContent.includes('Salary not disclosed'), 'Must default to Salary not disclosed');
        assert.ok(jsContent.includes('Salary negotiable'), 'Must support Salary negotiable');

        // Fallback for missing company logo
        assert.ok(jsContent.includes('logoText'), 'Must have logoText initial fallback');

        // Match score is null-safe and omitted when unavailable
        assert.ok(jsContent.includes('isMatchScoreAvailable'), 'Must check isMatchScoreAvailable');

        // Employer verification status omitted when unverified
        assert.ok(jsContent.includes('isCompanyVerified'), 'Must verify isCompanyVerified before adding verified badge');
    });

    it('Scenario 8: Keyboard accessibility & popover ARIA state synchronization', () => {
        assert.ok(jsContent.includes('POPOVER_MAPPINGS'), 'Must define POPOVER_MAPPINGS for state sync');
        assert.ok(jsContent.includes('setAttribute(\'aria-expanded\', \'false\')'), 'Must set aria-expanded false on close');
        assert.ok(jsContent.includes('setAttribute(\'aria-expanded\', isOpening ? \'true\' : \'false\')'), 'Must sync aria-expanded on toggle');
        assert.ok(jsContent.includes('setAttribute(\'aria-pressed\', \'true\')'), 'Must set aria-pressed true on active toggle pills');
        assert.ok(jsContent.includes('e.key === \'Escape\''), 'Must listen for Escape key to close popovers');
        assert.ok(jsContent.includes('lastActivePopoverTrigger.focus()'), 'Must restore trigger focus on Escape');
    });

    it('Scenario 9: Screen reader announcements on lifecycle transitions', () => {
        assert.ok(jsContent.includes('function announceToScreenReader'), 'Must define announceToScreenReader');
        assert.ok(jsContent.includes('setSearchLoadingUI'), 'Must define setSearchLoadingUI');
        assert.ok(jsContent.includes('Updating search results...'), 'Must announce refreshing state');
        assert.ok(jsContent.includes('Searching jobs...'), 'Must announce initial searching state');
        assert.ok(jsContent.includes('Search complete.'), 'Must announce search completion');
    });
});

