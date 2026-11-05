/**
 * HirrApp Unified Search Platform (HUSP) — Canonical Search State Model
 * Module 35 & Module 79: Search State, Interaction Optimization, and Lifecycle Management
 *
 * Implements:
 * - Authoritative in-memory state representation
 * - Explicit validated state transitions (query submission, domain switch, mode switch, filter, sort, page)
 * - Search Mode transitions (STANDARD, BOOLEAN, QUERY_BUILDER, NATURAL_LANGUAGE) with criteria preservation
 * - Centralized active filter management, removal by chip, and group reset
 * - Safe URL parameter serialization and deserialization
 * - Browser Back / Forward navigation handling without pushState loops
 * - Stale asynchronous response protection via request sequencing & AbortController
 * - Separation between autocomplete typing and committed search context
 * - Privacy-safe storage boundaries (no credentials or private candidate bodies in storage)
 */

export const CANONICAL_DOMAINS = Object.freeze(['ALL', 'CANDIDATE', 'JOB', 'COMPANY', 'DOCUMENT']);
export const CANONICAL_SORTS = Object.freeze(['relevance', 'recent', 'title', 'experience']);
export const CANONICAL_MODES = Object.freeze(['STANDARD', 'BOOLEAN', 'QUERY_BUILDER', 'NATURAL_LANGUAGE']);
export const CANONICAL_VIEW_MODES = Object.freeze(['list', 'compact']);

export const SEARCH_STATUS = Object.freeze({
    IDLE: 'IDLE',
    LOADING: 'LOADING',
    SUCCESS: 'SUCCESS',
    EMPTY: 'EMPTY',
    ERROR: 'ERROR'
});

export class SearchStateManager {
    constructor() {
        this.state = this.getInitialState();
        this.listeners = new Set();
        this.currentRequestId = 0;
        this.searchAbortController = null;
        this.autocompleteAbortController = null;
        this.isNavigatingHistory = false;
    }

    /**
     * Produces clean default state structure.
     */
    getInitialState() {
        return {
            submittedQuery: '',
            typedQuery: '',
            activeDomain: 'ALL',
            searchMode: 'STANDARD',
            viewMode: 'list',
            filters: {
                location: '',
                workMode: '',
                company: '',
                experience: '',
                facets: {}
            },
            sort: 'relevance',
            page: 0,
            size: 20,
            status: SEARCH_STATUS.IDLE,
            requestId: 0,
            totalCount: 0,
            partialResults: false,
            errorMessage: null,
            modeConversionWarning: null
        };
    }

    /**
     * Subscribes a listener callback to state changes.
     * @param {Function} listener
     * @returns {Function} unsubscribe function
     */
    subscribe(listener) {
        if (typeof listener === 'function') {
            this.listeners.add(listener);
        }
        return () => this.listeners.delete(listener);
    }

    notify(changeType = 'STATE_CHANGED') {
        const snapshot = this.getState();
        this.listeners.forEach(fn => {
            try {
                fn(snapshot, changeType);
            } catch (err) {
                console.error('[SearchState] Listener error:', err);
            }
        });
    }

    /**
     * Returns an immutable shallow clone of the current state.
     */
    getState() {
        return {
            ...this.state,
            filters: { ...this.state.filters, facets: { ...this.state.filters.facets } }
        };
    }

    // =========================================================================
    // Normalization & Validation
    // =========================================================================

    normalizeQuery(query) {
        if (!query) return '';
        return String(query).trim().substring(0, 500);
    }

    normalizeDomain(domain) {
        if (!domain) return 'ALL';
        const upper = String(domain).trim().toUpperCase();
        if (upper === 'PEOPLE' || upper === 'CANDIDATES') return 'CANDIDATE';
        if (upper === 'JOBS') return 'JOB';
        if (upper === 'COMPANIES') return 'COMPANY';
        if (upper === 'POSTS' || upper === 'DOCS' || upper === 'DOCUMENTS' || upper === 'CONTENT') return 'DOCUMENT';
        return CANONICAL_DOMAINS.includes(upper) ? upper : 'ALL';
    }

    normalizeMode(mode) {
        if (!mode) return 'STANDARD';
        const upper = String(mode).trim().toUpperCase();
        if (upper === 'AST' || upper === 'BOOL') return 'BOOLEAN';
        if (upper === 'QB' || upper === 'BUILDER') return 'QUERY_BUILDER';
        if (upper === 'NLP' || upper === 'NATURAL') return 'NATURAL_LANGUAGE';
        return CANONICAL_MODES.includes(upper) ? upper : 'STANDARD';
    }

    normalizeViewMode(vm) {
        if (!vm) return 'list';
        const lower = String(vm).trim().toLowerCase();
        return CANONICAL_VIEW_MODES.includes(lower) ? lower : 'list';
    }

    normalizeSort(sort) {
        if (!sort) return 'relevance';
        const lower = String(sort).trim().toLowerCase();
        if (lower === 'date') return 'recent';
        return CANONICAL_SORTS.includes(lower) ? lower : 'relevance';
    }

    normalizePage(page) {
        const parsed = parseInt(page, 10);
        return isNaN(parsed) || parsed < 0 ? 0 : Math.min(parsed, 500);
    }

    normalizeSize(size) {
        const parsed = parseInt(size, 10);
        if ([10, 20, 50, 100].includes(parsed)) return parsed;
        return 20;
    }

    // =========================================================================
    // Explicit State Transitions & Mode Management (Module 79)
    // =========================================================================

    /**
     * Submits a new search query. Resets page to 0. Preserves domain, compatible filters and sort.
     */
    submitQuery(rawQuery, pushHistory = true) {
        const cleanQuery = this.normalizeQuery(rawQuery);
        this.state.submittedQuery = cleanQuery;
        this.state.typedQuery = cleanQuery;
        this.state.page = 0;
        this.state.modeConversionWarning = null;

        if (pushHistory) {
            this.syncUrl(true);
        }
        this.notify('QUERY_SUBMITTED');
        return this.getState();
    }

    /**
     * Updates text currently being typed in autocomplete without committing it as a submitted search.
     * Does NOT push history or reset pagination.
     */
    setTypedQuery(rawQuery) {
        this.state.typedQuery = String(rawQuery || '');
        this.notify('TYPED_QUERY_CHANGED');
    }

    /**
     * Switches the search mode (STANDARD, BOOLEAN, QUERY_BUILDER, NATURAL_LANGUAGE)
     * with compatible criteria preservation and non-destructive warning.
     */
    setSearchMode(mode, { preserveCriteria = true, pushHistory = true } = {}) {
        const targetMode = this.normalizeMode(mode);
        const prevMode = this.state.searchMode;
        if (targetMode === prevMode) return this.getState();

        this.state.modeConversionWarning = null;

        if (preserveCriteria) {
            this._preserveCriteriaAcrossModes(prevMode, targetMode);
        }

        this.state.searchMode = targetMode;
        this.state.page = 0;

        if (pushHistory) {
            this.syncUrl(true);
        }
        this.notify('SEARCH_MODE_CHANGED');
        return this.getState();
    }

    /**
     * Internal helper to convert search criteria seamlessly across modes.
     */
    _preserveCriteriaAcrossModes(fromMode, toMode) {
        const currentQuery = this.state.submittedQuery || '';
        const f = this.state.filters;

        if (toMode === 'BOOLEAN') {
            // Convert Standard / NLP / QB to Boolean AST query representation
            if (!currentQuery.includes('AND') && !currentQuery.includes('OR') && !currentQuery.includes(':')) {
                const parts = [];
                if (currentQuery.trim()) {
                    const q = currentQuery.trim();
                    if (/\s+/.test(q) && !q.startsWith('"')) {
                        parts.push(`"${q}"`);
                    } else {
                        parts.push(q);
                    }
                }
                if (f.location) parts.push(`location:"${f.location}"`);
                if (f.company) parts.push(`company:"${f.company}"`);
                if (f.workMode) parts.push(`workMode:"${f.workMode}"`);
                if (f.experience) parts.push(`experience:"${f.experience}"`);
                if (f.facets && Array.isArray(f.facets.skills) && f.facets.skills.length > 0) {
                    const skillClause = f.facets.skills.map(s => `skills:"${s}"`).join(' AND ');
                    parts.push(skillClause);
                }
                if (parts.length > 0) {
                    this.state.submittedQuery = parts.join(' AND ');
                    this.state.typedQuery = this.state.submittedQuery;
                }
            }
        } else if (toMode === 'STANDARD') {
            // Converting from Boolean or Query Builder back to Standard
            if (fromMode === 'BOOLEAN') {
                // Extract simple fields if possible, warn if complex nested AST
                if (currentQuery.includes('(') || currentQuery.includes('NOT ')) {
                    this.state.modeConversionWarning = 'Complex nested or negative Boolean clauses were simplified for Standard Search mode.';
                }
                // Strip boolean keywords for text input where appropriate
                const simplified = currentQuery
                    .replace(/\b(AND|OR)\b/gi, ' ')
                    .replace(/skills:"([^"]+)"/gi, '$1')
                    .replace(/location:"([^"]+)"/gi, '$1')
                    .replace(/company:"([^"]+)"/gi, '$1')
                    .replace(/workMode:"([^"]+)"/gi, '$1')
                    .replace(/experience:"([^"]+)"/gi, '$1')
                    .replace(/[()"]/g, ' ')
                    .replace(/\s+/g, ' ')
                    .trim();
                if (simplified) {
                    this.state.submittedQuery = simplified;
                    this.state.typedQuery = simplified;
                }
            }
        } else if (toMode === 'NATURAL_LANGUAGE') {
            // Preserve raw text as candidate query for NLP assistance
            if (!this.state.submittedQuery && f.location) {
                this.state.submittedQuery = `Looking for roles in ${f.location}`;
                this.state.typedQuery = this.state.submittedQuery;
            }
        }
    }

    /**
     * Sets the view mode (list vs compact).
     */
    setViewMode(viewMode) {
        const cleanView = this.normalizeViewMode(viewMode);
        if (this.state.viewMode === cleanView) return this.getState();
        this.state.viewMode = cleanView;
        this.notify('VIEW_MODE_CHANGED');
        return this.getState();
    }

    /**
     * Changes page size (10, 20, 50, 100). Resets page to 0.
     */
    changePageSize(size, pushHistory = true) {
        const cleanSize = this.normalizeSize(size);
        if (this.state.size === cleanSize) return this.getState();
        this.state.size = cleanSize;
        this.state.page = 0;
        if (pushHistory) {
            this.syncUrl(true);
        }
        this.notify('PAGE_SIZE_CHANGED');
        return this.getState();
    }

    /**
     * Switches the active search domain. Resets page to 0. Preserves query and sort.
     */
    switchDomain(domain, pushHistory = true) {
        const cleanDomain = this.normalizeDomain(domain);
        if (this.state.activeDomain === cleanDomain) return this.getState();

        this.state.activeDomain = cleanDomain;
        this.state.page = 0;

        if (pushHistory) {
            this.syncUrl(true);
        }
        this.notify('DOMAIN_CHANGED');
        return this.getState();
    }

    /**
     * Applies structured filter changes. Resets page to 0. Preserves query, domain, and sort.
     */
    applyFilters(newFilters = {}, pushHistory = true) {
        this.state.filters = {
            location: (newFilters.location || '').trim(),
            workMode: (newFilters.workMode || '').trim(),
            company: (newFilters.company || '').trim(),
            experience: (newFilters.experience || '').trim(),
            facets: { ...(newFilters.facets || {}) }
        };
        this.state.page = 0;

        if (pushHistory) {
            this.syncUrl(true);
        }
        this.notify('FILTERS_CHANGED');
        return this.getState();
    }

    /**
     * Removes a single active filter condition (Module 79).
     * @param {string} category - 'keyword', 'location', 'company', 'workMode', 'experience', 'skill', or 'facet'
     * @param {string|null} value - specific value for multi-value facet lists
     */
    removeFilter(category, value = null, pushHistory = true) {
        const cat = String(category || '').toLowerCase();
        let changed = false;

        if (cat === 'keyword' || cat === 'q') {
            if (this.state.submittedQuery) {
                this.state.submittedQuery = '';
                this.state.typedQuery = '';
                changed = true;
            }
        } else if (cat === 'location') {
            if (this.state.filters.location) {
                this.state.filters.location = '';
                changed = true;
            }
        } else if (cat === 'company') {
            if (this.state.filters.company) {
                this.state.filters.company = '';
                changed = true;
            }
        } else if (cat === 'workmode' || cat === 'work_mode') {
            if (this.state.filters.workMode) {
                this.state.filters.workMode = '';
                changed = true;
            }
        } else if (cat === 'experience') {
            if (this.state.filters.experience) {
                this.state.filters.experience = '';
                changed = true;
            }
        } else if (cat === 'skill' || cat === 'skills') {
            if (this.state.filters.facets && Array.isArray(this.state.filters.facets.skills)) {
                if (value) {
                    this.state.filters.facets.skills = this.state.filters.facets.skills.filter(
                        s => s.toLowerCase() !== String(value).toLowerCase()
                    );
                } else {
                    this.state.filters.facets.skills = [];
                }
                changed = true;
            }
        } else if (this.state.filters.facets && this.state.filters.facets[category]) {
            if (value && Array.isArray(this.state.filters.facets[category])) {
                this.state.filters.facets[category] = this.state.filters.facets[category].filter(
                    v => String(v).toLowerCase() !== String(value).toLowerCase()
                );
            } else {
                delete this.state.filters.facets[category];
            }
            changed = true;
        }

        if (changed) {
            this.state.page = 0;
            if (pushHistory) {
                this.syncUrl(true);
            }
            this.notify('FILTER_REMOVED');
        }
        return this.getState();
    }

    /**
     * Clears an entire filter category group (Module 79).
     */
    clearFilterGroup(groupKey, pushHistory = true) {
        const gk = String(groupKey || '').toLowerCase();
        let changed = false;

        if (gk === 'location') {
            if (this.state.filters.location) {
                this.state.filters.location = '';
                changed = true;
            }
        } else if (gk === 'company') {
            if (this.state.filters.company) {
                this.state.filters.company = '';
                changed = true;
            }
        } else if (gk === 'workmode' || gk === 'work_mode') {
            if (this.state.filters.workMode) {
                this.state.filters.workMode = '';
                changed = true;
            }
        } else if (gk === 'experience') {
            if (this.state.filters.experience) {
                this.state.filters.experience = '';
                changed = true;
            }
        } else if (gk === 'skills' || gk === 'skill') {
            if (this.state.filters.facets && this.state.filters.facets.skills) {
                delete this.state.filters.facets.skills;
                changed = true;
            }
        } else if (this.state.filters.facets && this.state.filters.facets[groupKey]) {
            delete this.state.filters.facets[groupKey];
            changed = true;
        }

        if (changed) {
            this.state.page = 0;
            if (pushHistory) {
                this.syncUrl(true);
            }
            this.notify('FILTER_GROUP_CLEARED');
        }
        return this.getState();
    }

    /**
     * Returns an authoritative list of all currently active filter chips for summary display (Module 79).
     * @returns {Array<{ id: string, category: string, label: string, value: string, group: string }>}
     */
    getActiveFilterChips() {
        const chips = [];
        const s = this.state;

        if (s.submittedQuery) {
            chips.push({
                id: 'chip-query',
                category: 'keyword',
                group: 'Keywords',
                label: 'Keywords',
                value: s.submittedQuery
            });
        }
        if (s.filters.location) {
            chips.push({
                id: 'chip-location',
                category: 'location',
                group: 'Location',
                label: 'Location',
                value: s.filters.location
            });
        }
        if (s.filters.company) {
            chips.push({
                id: 'chip-company',
                category: 'company',
                group: 'Company',
                label: 'Company',
                value: s.filters.company
            });
        }
        if (s.filters.workMode) {
            chips.push({
                id: 'chip-workmode',
                category: 'workMode',
                group: 'Work Mode',
                label: 'Work Mode',
                value: s.filters.workMode
            });
        }
        if (s.filters.experience) {
            chips.push({
                id: 'chip-experience',
                category: 'experience',
                group: 'Experience',
                label: 'Experience',
                value: s.filters.experience
            });
        }
        if (s.filters.facets) {
            Object.entries(s.filters.facets).forEach(([facetKey, val]) => {
                if (Array.isArray(val)) {
                    val.forEach((itemVal, idx) => {
                        chips.push({
                            id: `chip-${facetKey}-${idx}`,
                            category: facetKey === 'skills' ? 'skill' : 'facet',
                            group: facetKey.charAt(0).toUpperCase() + facetKey.slice(1),
                            label: facetKey.charAt(0).toUpperCase() + facetKey.slice(1),
                            value: String(itemVal)
                        });
                    });
                } else if (val) {
                    chips.push({
                        id: `chip-${facetKey}`,
                        category: 'facet',
                        group: facetKey.charAt(0).toUpperCase() + facetKey.slice(1),
                        label: facetKey.charAt(0).toUpperCase() + facetKey.slice(1),
                        value: String(val)
                    });
                }
            });
        }

        return chips;
    }

    /**
     * Resets all applied filters to default blank values. Resets page to 0.
     */
    resetFilters(pushHistory = true) {
        this.state.filters = {
            location: '',
            workMode: '',
            company: '',
            experience: '',
            facets: {}
        };
        this.state.page = 0;

        if (pushHistory) {
            this.syncUrl(true);
        }
        this.notify('FILTERS_RESET');
        return this.getState();
    }

    /**
     * Changes sort order. Resets page to 0. Preserves query, domain, and filters.
     */
    changeSort(sort, pushHistory = true) {
        const cleanSort = this.normalizeSort(sort);
        if (this.state.sort === cleanSort) return this.getState();

        this.state.sort = cleanSort;
        this.state.page = 0;

        if (pushHistory) {
            this.syncUrl(true);
        }
        this.notify('SORT_CHANGED');
        return this.getState();
    }

    /**
     * Changes pagination index. Preserves query, domain, filters, and sort.
     */
    changePage(page, pushHistory = true) {
        const cleanPage = this.normalizePage(page);
        if (this.state.page === cleanPage) return this.getState();

        this.state.page = cleanPage;

        if (pushHistory) {
            this.syncUrl(true);
        }
        this.notify('PAGE_CHANGED');
        return this.getState();
    }

    // =========================================================================
    // URL Serialization, Parsing & History Management
    // =========================================================================

    /**
     * Serializes committed search state into URLSearchParams safely.
     */
    toSearchParams() {
        const params = new URLSearchParams();
        if (this.state.submittedQuery) {
            params.set('q', this.state.submittedQuery);
        }
        if (this.state.activeDomain && this.state.activeDomain !== 'ALL') {
            params.set('type', this.state.activeDomain);
        }
        if (this.state.searchMode && this.state.searchMode !== 'STANDARD') {
            params.set('mode', this.state.searchMode);
        }
        if (this.state.viewMode && this.state.viewMode !== 'list') {
            params.set('view', this.state.viewMode);
        }
        if (this.state.page > 0) {
            params.set('page', String(this.state.page));
        }
        if (this.state.size && this.state.size !== 20) {
            params.set('size', String(this.state.size));
        }
        if (this.state.sort && this.state.sort !== 'relevance') {
            params.set('sort', this.state.sort);
        }
        if (this.state.filters.location) {
            params.set('location', this.state.filters.location);
        }
        if (this.state.filters.workMode) {
            params.set('workMode', this.state.filters.workMode);
        }
        if (this.state.filters.company) {
            params.set('company', this.state.filters.company);
        }
        if (this.state.filters.experience) {
            params.set('experience', this.state.filters.experience);
        }
        if (this.state.filters.facets && Array.isArray(this.state.filters.facets.skills) && this.state.filters.facets.skills.length > 0) {
            params.set('skills', this.state.filters.facets.skills.join(','));
        }
        return params;
    }

    /**
     * Initializes or restores state from a URL query string or URLSearchParams.
     */
    fromSearchParams(paramsInput) {
        const params = paramsInput instanceof URLSearchParams 
            ? paramsInput 
            : new URLSearchParams(String(paramsInput || ''));

        const q = this.normalizeQuery(params.get('q') || params.get('query') || '');
        const type = this.normalizeDomain(params.get('type') || params.get('category'));
        const mode = this.normalizeMode(params.get('mode'));
        const view = this.normalizeViewMode(params.get('view'));
        const page = this.normalizePage(params.get('page'));
        const size = this.normalizeSize(params.get('size'));
        const sort = this.normalizeSort(params.get('sort'));
        const location = (params.get('location') || '').trim();
        const workMode = (params.get('workMode') || '').trim();
        const company = (params.get('company') || '').trim();
        const experience = (params.get('experience') || '').trim();

        const facets = {};
        const skillsParam = params.get('skills');
        if (skillsParam) {
            facets.skills = skillsParam.split(',').map(s => s.trim()).filter(Boolean);
        }

        this.state.submittedQuery = q;
        this.state.typedQuery = q;
        this.state.activeDomain = type;
        this.state.searchMode = mode;
        this.state.viewMode = view;
        this.state.page = page;
        this.state.size = size;
        this.state.sort = sort;
        this.state.filters = {
            location,
            workMode,
            company,
            experience,
            facets
        };

        this.notify('STATE_RESTORED');
        return this.getState();
    }

    /**
     * Synchronizes browser URL with current state using pushState or replaceState.
     * Guaranteed to never push duplicate entries if navigating history.
     */
    syncUrl(push = true) {
        if (typeof window === 'undefined' || !window.history) return;
        if (this.isNavigatingHistory) return;

        const searchStr = this.toSearchParams().toString();
        const newUrl = searchStr ? `${window.location.pathname}?${searchStr}` : window.location.pathname;

        const currentUrl = window.location.pathname + window.location.search;
        if (newUrl === currentUrl) return;

        const stateSnapshot = this.serializeStateSnapshot();
        if (push) {
            window.history.pushState(stateSnapshot, '', newUrl);
        } else {
            window.history.replaceState(stateSnapshot, '', newUrl);
        }
    }

    /**
     * Captures a minimal, non-sensitive snapshot for window.history.state.
     */
    serializeStateSnapshot() {
        return {
            q: this.state.submittedQuery,
            type: this.state.activeDomain,
            mode: this.state.searchMode,
            view: this.state.viewMode,
            page: this.state.page,
            size: this.state.size,
            sort: this.state.sort,
            filters: { ...this.state.filters }
        };
    }

    /**
     * Handles window popstate (Back/Forward navigation).
     * Prevents pushState loops by toggling isNavigatingHistory.
     */
    handlePopState(event) {
        this.isNavigatingHistory = true;
        try {
            if (event && event.state && typeof event.state === 'object') {
                const s = event.state;
                this.state.submittedQuery = this.normalizeQuery(s.q);
                this.state.typedQuery = this.state.submittedQuery;
                this.state.activeDomain = this.normalizeDomain(s.type);
                this.state.searchMode = this.normalizeMode(s.mode);
                this.state.viewMode = this.normalizeViewMode(s.view);
                this.state.page = this.normalizePage(s.page);
                this.state.size = this.normalizeSize(s.size);
                this.state.sort = this.normalizeSort(s.sort);
                this.state.filters = s.filters ? { ...s.filters } : { location: '', workMode: '', company: '', experience: '', facets: {} };
                this.notify('HISTORY_NAVIGATED');
            } else if (typeof window !== 'undefined') {
                this.fromSearchParams(window.location.search);
            }
        } finally {
            this.isNavigatingHistory = false;
        }
        return this.getState();
    }

    // =========================================================================
    // Request Lifecycle & Stale-Response Protection
    // =========================================================================

    /**
     * Begins a full-search request. Aborts previous in-flight search and increments request ID.
     * @returns {{ requestId: number, signal: AbortSignal }}
     */
    beginSearchRequest() {
        if (this.searchAbortController) {
            this.searchAbortController.abort();
        }
        this.searchAbortController = new AbortController();
        this.currentRequestId++;
        const currentReqId = this.currentRequestId;

        this.state.status = SEARCH_STATUS.LOADING;
        this.state.requestId = currentReqId;
        this.state.errorMessage = null;

        this.notify('SEARCH_REQUEST_STARTED');
        return {
            requestId: currentReqId,
            signal: this.searchAbortController.signal
        };
    }

    /**
     * Validates whether a response corresponds to the active request sequence.
     */
    isCurrentRequest(requestId) {
        return requestId === this.currentRequestId;
    }

    /**
     * Handles search success. Protects against stale responses overwriting newer state.
     */
    handleSearchSuccess(requestId, data = {}) {
        if (!this.isCurrentRequest(requestId)) {
            // Stale response safely dropped
            return false;
        }

        const totalCount = data.totalCount !== undefined ? data.totalCount : 0;
        this.state.totalCount = totalCount;
        this.state.partialResults = Boolean(data.partialResults);
        this.state.status = (totalCount === 0) ? SEARCH_STATUS.EMPTY : SEARCH_STATUS.SUCCESS;
        this.state.errorMessage = null;

        this.notify('SEARCH_REQUEST_SUCCEEDED');
        return true;
    }

    /**
     * Handles search error. Protects against stale failures or intentional cancellations.
     */
    handleSearchError(requestId, error = {}) {
        if (!this.isCurrentRequest(requestId)) {
            return false;
        }

        // Cancelled requests via AbortController are not treated as application failures
        if (error.name === 'AbortError' || (this.searchAbortController && this.searchAbortController.signal.aborted)) {
            return false;
        }

        this.state.status = SEARCH_STATUS.ERROR;
        this.state.errorMessage = error.message || 'Search is temporarily unavailable. Please try again.';
        this.notify('SEARCH_REQUEST_FAILED');
        return true;
    }

    // =========================================================================
    // Storage & Session Boundaries
    // =========================================================================

    /**
     * Clears in-memory search context when user identity changes or session expires.
     */
    clearSessionState() {
        if (this.searchAbortController) {
            this.searchAbortController.abort();
        }
        if (this.autocompleteAbortController) {
            this.autocompleteAbortController.abort();
        }
        this.state = this.getInitialState();
        this.notify('SESSION_CLEARED');
    }
}

export const searchState = new SearchStateManager();
