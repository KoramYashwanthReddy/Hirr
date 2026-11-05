import { test, describe } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';
import { searchState, CANONICAL_MODES, CANONICAL_VIEW_MODES, CANONICAL_DOMAINS, CANONICAL_SORTS } from '../app/user/search/search-state.js';

describe('HUSP Module 79 — Advanced Search Interaction and Filter Experience Optimization Verification', () => {

    const rootDir = process.cwd();
    const stateJsPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search-state.js');
    const htmlPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.html');
    const cssPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.css');
    const jsPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.js');

    // =========================================================================
    // 1. Search State Model & Search Mode Support
    // =========================================================================

    test('search-state.js should export canonical mode and view constants', () => {
        assert.deepStrictEqual(Array.from(CANONICAL_MODES), ['STANDARD', 'BOOLEAN', 'QUERY_BUILDER', 'NATURAL_LANGUAGE']);
        assert.deepStrictEqual(Array.from(CANONICAL_VIEW_MODES), ['list', 'compact']);
        assert.ok(CANONICAL_DOMAINS.includes('ALL'));
        assert.ok(CANONICAL_SORTS.includes('relevance'));
    });

    test('searchState should manage searchMode with criteria preservation', () => {
        searchState.clearSessionState();
        const initial = searchState.getState();
        assert.strictEqual(initial.searchMode, 'STANDARD');
        assert.strictEqual(initial.viewMode, 'list');
        assert.strictEqual(initial.size, 20);

        // Populate search criteria
        searchState.submitQuery('Senior Java Engineer', false);
        searchState.applyFilters({
            location: 'Bengaluru',
            company: 'TechCorp',
            workMode: 'hybrid',
            experience: 'senior',
            facets: { skills: ['Spring Boot', 'PostgreSQL'] }
        }, false);

        // Switch to BOOLEAN mode with criteria preservation
        searchState.setSearchMode('BOOLEAN', { preserveCriteria: true, pushHistory: false });
        const boolState = searchState.getState();
        assert.strictEqual(boolState.searchMode, 'BOOLEAN');
        assert.ok(boolState.submittedQuery.includes('"Senior Java Engineer"'), 'Query should be quoted');
        assert.ok(boolState.submittedQuery.includes('location:"Bengaluru"'), 'Should preserve location in boolean query');
        assert.ok(boolState.submittedQuery.includes('company:"TechCorp"'), 'Should preserve company in boolean query');
        assert.ok(boolState.submittedQuery.includes('skills:"Spring Boot"'), 'Should preserve skills in boolean query');

        // Switch back to STANDARD mode
        searchState.setSearchMode('STANDARD', { preserveCriteria: true, pushHistory: false });
        const stdState = searchState.getState();
        assert.strictEqual(stdState.searchMode, 'STANDARD');
        assert.ok(stdState.submittedQuery.length > 0, 'Should preserve text without silent loss');
    });

    test('searchState should handle viewMode and pageSize transitions', () => {
        searchState.clearSessionState();
        searchState.changePage(3, false);
        assert.strictEqual(searchState.getState().page, 3);

        // Changing page size resets page to 0
        searchState.changePageSize(50, false);
        assert.strictEqual(searchState.getState().size, 50);
        assert.strictEqual(searchState.getState().page, 0);

        // View mode toggle
        searchState.setViewMode('compact');
        assert.strictEqual(searchState.getState().viewMode, 'compact');
        searchState.setViewMode('list');
        assert.strictEqual(searchState.getState().viewMode, 'list');
    });

    // =========================================================================
    // 2. Centralized Active Filter State & Removal
    // =========================================================================

    test('searchState should provide authoritative active filter chips and individual removal', () => {
        searchState.clearSessionState();
        searchState.submitQuery('Python Developer', false);
        searchState.applyFilters({
            location: 'Hyderabad',
            company: 'Google',
            workMode: 'remote',
            experience: 'mid',
            facets: { skills: ['Django', 'AWS'] }
        }, false);

        const chips = searchState.getActiveFilterChips();
        assert.ok(chips.length >= 6, `Expected at least 6 chips, got ${chips.length}`);

        const keywordChip = chips.find(c => c.category === 'keyword');
        assert.ok(keywordChip && keywordChip.value === 'Python Developer');

        const locChip = chips.find(c => c.category === 'location');
        assert.ok(locChip && locChip.value === 'Hyderabad');

        const skillChip = chips.find(c => c.category === 'skill' && c.value === 'Django');
        assert.ok(skillChip, 'Should contain Django skill chip');

        // Remove a single skill chip
        searchState.removeFilter('skill', 'Django', false);
        const updatedSkills = searchState.getState().filters.facets.skills;
        assert.strictEqual(updatedSkills.length, 1);
        assert.strictEqual(updatedSkills[0], 'AWS');

        // Remove location filter
        searchState.removeFilter('location', null, false);
        assert.strictEqual(searchState.getState().filters.location, '');

        // Clear entire skills filter group
        searchState.clearFilterGroup('skills', false);
        assert.strictEqual(searchState.getState().filters.facets.skills, undefined);

        // Reset all filters
        searchState.resetFilters(false);
        assert.strictEqual(searchState.getState().filters.company, '');
        assert.strictEqual(searchState.getState().filters.workMode, '');
    });

    // =========================================================================
    // 3. URL Serialization & Restoration
    // =========================================================================

    test('searchState should serialize and restore search mode, view, size, and filters in URL parameters', () => {
        searchState.clearSessionState();
        searchState.submitQuery('Architect', false);
        searchState.switchDomain('JOB', false);
        searchState.setSearchMode('BOOLEAN', { preserveCriteria: false, pushHistory: false });
        searchState.setViewMode('compact');
        searchState.changePageSize(50, false);
        searchState.applyFilters({
            location: 'Remote',
            facets: { skills: ['Kafka', 'Redis'] }
        }, false);

        const params = searchState.toSearchParams();
        assert.strictEqual(params.get('q'), 'Architect');
        assert.strictEqual(params.get('type'), 'JOB');
        assert.strictEqual(params.get('mode'), 'BOOLEAN');
        assert.strictEqual(params.get('view'), 'compact');
        assert.strictEqual(params.get('size'), '50');
        assert.strictEqual(params.get('location'), 'Remote');
        assert.strictEqual(params.get('skills'), 'Kafka,Redis');

        // Restore into a fresh state
        searchState.clearSessionState();
        searchState.fromSearchParams(params);
        const restored = searchState.getState();

        assert.strictEqual(restored.submittedQuery, 'Architect');
        assert.strictEqual(restored.activeDomain, 'JOB');
        assert.strictEqual(restored.searchMode, 'BOOLEAN');
        assert.strictEqual(restored.viewMode, 'compact');
        assert.strictEqual(restored.size, 50);
        assert.strictEqual(restored.filters.location, 'Remote');
        assert.deepStrictEqual(restored.filters.facets.skills, ['Kafka', 'Redis']);
    });

    // =========================================================================
    // 4. HTML Elements & Accessibility Structure
    // =========================================================================

    test('search.html should contain Search Mode Selector Tabs with proper ARIA attributes', () => {
        const content = fs.readFileSync(htmlPath, 'utf8');

        assert.ok(content.includes('class="srch-mode-tabs-container"'), 'Must have srch-mode-tabs-container');
        assert.ok(content.includes('id="srch-mode-tab-standard"'), 'Must have standard mode tab');
        assert.ok(content.includes('id="srch-mode-tab-boolean"'), 'Must have boolean mode tab');
        assert.ok(content.includes('id="srch-mode-tab-builder"'), 'Must have query builder mode tab');
        assert.ok(content.includes('id="srch-mode-tab-nlp"'), 'Must have nlp mode tab');
        assert.ok(content.includes('role="tablist"'), 'Must have role=tablist');
        assert.ok(content.includes('role="tab"'), 'Must have role=tab');
    });

    test('search.html should contain Unified Active Filter Summary Bar and Results Toolbar', () => {
        const content = fs.readFileSync(htmlPath, 'utf8');

        assert.ok(content.includes('id="srch-active-filters-bar"'), 'Must have srch-active-filters-bar');
        assert.ok(content.includes('id="srch-active-filters-chips"'), 'Must have srch-active-filters-chips');
        assert.ok(content.includes('id="srch-active-filters-count"'), 'Must have srch-active-filters-count');
        assert.ok(content.includes('id="srch-btn-clear-all-filters"'), 'Must have srch-btn-clear-all-filters');
        assert.ok(content.includes('id="srch-mode-warning-banner"'), 'Must have srch-mode-warning-banner');

        // Results toolbar
        assert.ok(content.includes('id="srch-toolbar-mode-badge"'), 'Must have srch-toolbar-mode-badge');
        assert.ok(content.includes('id="srch-size-select"'), 'Must have srch-size-select');
        assert.ok(content.includes('id="srch-view-list"'), 'Must have srch-view-list');
        assert.ok(content.includes('id="srch-view-compact"'), 'Must have srch-view-compact');

        // Mobile drawer backdrop & badge
        assert.ok(content.includes('id="srch-drawer-backdrop"'), 'Must have srch-drawer-backdrop');
        assert.ok(content.includes('id="srch-filter-count-badge"'), 'Must have srch-filter-count-badge');
    });

    // =========================================================================
    // 5. CSS Styles Verification
    // =========================================================================

    test('search.css should contain all Module 79 interaction styling classes', () => {
        const content = fs.readFileSync(cssPath, 'utf8');

        const expectedSelectors = [
            '.srch-mode-tabs-container',
            '.srch-mode-tab-btn',
            '.srch-mode-warning-banner',
            '.srch-active-filters-bar',
            '.srch-active-filters-header',
            '.srch-active-filters-chips',
            '.srch-active-filter-chip',
            '.srch-chip-category',
            '.srch-chip-value',
            '.srch-chip-remove-btn',
            '.srch-btn-clear-all-filters',
            '.srch-toolbar-card',
            '.srch-toolbar-mode-badge',
            '.mode-boolean',
            '.mode-builder',
            '.mode-nlp',
            '.srch-view-toggle-btn',
            '.view-compact',
            '.srch-drawer-backdrop',
            '.srch-filter-count-badge'
        ];

        expectedSelectors.forEach(sel => {
            assert.ok(content.includes(sel), `Missing CSS selector: ${sel}`);
        });
    });

    // =========================================================================
    // 6. JavaScript Controller Function Integration
    // =========================================================================

    test('search.js should define and wire all Module 79 lifecycle interaction controllers', () => {
        const content = fs.readFileSync(jsPath, 'utf8');

        assert.ok(content.includes('function initSearchModeTabs()'), 'Must define initSearchModeTabs');
        assert.ok(content.includes('function switchSearchMode('), 'Must define switchSearchMode');
        assert.ok(content.includes('function updateSearchModeTabsUI('), 'Must define updateSearchModeTabsUI');
        assert.ok(content.includes('function renderActiveFilterSummary()'), 'Must define renderActiveFilterSummary');
        assert.ok(content.includes('function initResultsToolbarControls()'), 'Must define initResultsToolbarControls');
        assert.ok(content.includes('function initMobileFilterDrawer()'), 'Must define initMobileFilterDrawer');

        // Lifecycle invocations in initSearchPage and renderSearchResults
        assert.ok(content.includes('initSearchModeTabs();'), 'initSearchPage must call initSearchModeTabs');
        assert.ok(content.includes('initResultsToolbarControls();'), 'initSearchPage must call initResultsToolbarControls');
        assert.ok(content.includes('initMobileFilterDrawer();'), 'initSearchPage must call initMobileFilterDrawer');
        assert.ok(content.includes('renderActiveFilterSummary();'), 'renderSearchResults must call renderActiveFilterSummary');
    });

    // =========================================================================
    // 7. Security and Escaping Verification
    // =========================================================================

    test('Active filter chip and search query values must be HTML escaped against XSS', () => {
        const content = fs.readFileSync(jsPath, 'utf8');
        assert.ok(content.includes('escapeHtml(chip.value)'), 'Chip value must be escaped');
        assert.ok(content.includes('escapeHtml(chip.group)'), 'Chip group must be escaped');
        assert.ok(content.includes('escapeHtml(chip.category)'), 'Chip category must be escaped');
    });
});

