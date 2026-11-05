import { apiClient } from '/js/core/api-client.js';

/**
 * HirrApp Unified Search Platform (HUSP) — Frontend API Client
 * Module 34: Search Frontend, Results Pages, and Navigation
 *
 * Integrates with:
 * - Module 18: POST /api/v1/search (UnifiedSearchRequest / UnifiedSearchResponse)
 * - Module 18/22: GET /api/v1/search (GlobalSearchResponse with filters, sorting, pagination)
 * - Module 22: GET /api/v1/search/facets (Faceted search and category filters)
 * - Module 32: GET /api/v1/search/autocomplete (Typeahead entity suggestions across domains)
 * - Module 33: GET /api/v1/search/query-suggestions (Blended recent + popular suggestions)
 * - Module 33: GET /api/v1/search/popular (Trending popular searches)
 * - Module 33: GET /api/v1/search/recent (Authenticated personal search history)
 * - Module 33: POST /api/v1/search/recent (Record search submission)
 * - Module 33: DELETE /api/v1/search/recent/{id} (Single item history deletion)
 * - Module 33: DELETE /api/v1/search/recent (Clear all personal history)
 */
export const searchApi = {
    /**
     * Executes unified search using either GET or POST /api/v1/search
     * @param {Object} params - Search parameters (q, type, page, size, sort, filters, etc.)
     * @param {Object} [options] - Additional request options (method: 'GET' | 'POST', signal)
     * @returns {Promise<Object>} API response envelope
     */
    async search(params = {}, options = {}) {
        const method = (options.method || 'GET').toUpperCase();

        if (method === 'POST') {
            const body = {
                query: params.q || params.query || '',
                entityTypes: params.entityTypes || (params.type && params.type !== 'ALL' ? [params.type.toLowerCase()] : null),
                filters: params.filters || null,
                page: params.page !== undefined ? Number(params.page) : 0,
                size: params.size !== undefined ? Number(params.size) : 20,
                sort: params.sort || 'relevance',
                facets: params.facets || null
            };
            return await apiClient.request('/api/v1/search', {
                method: 'POST',
                body,
                signal: options.signal
            });
        }

        // Default: GET /api/v1/search with query parameters
        const queryParams = new URLSearchParams();
        Object.keys(params).forEach(key => {
            const val = params[key];
            if (val !== null && val !== undefined && val !== '') {
                queryParams.append(key, String(val));
            }
        });
        const url = `/api/v1/search?${queryParams.toString()}`;
        return await apiClient.request(url, { signal: options.signal });
    },

    /**
     * Module 32: Instant entity autocomplete across authorized domains (jobs, companies, candidates, documents)
     * @param {string} query - Raw prefix string
     * @param {string} [domain] - Optional domain filter (job, company, candidate, document)
     * @param {number} [limit=10] - Maximum suggestions to return
     * @param {AbortSignal} [signal] - Optional AbortController signal
     * @returns {Promise<Object>} AutocompleteResponse
     */
    async getAutocomplete(query, domain = null, limit = 10, signal = null) {
        const params = new URLSearchParams();
        params.append('q', query || '');
        if (domain && domain !== 'ALL') {
            params.append('domain', domain.toLowerCase());
        }
        if (limit) {
            params.append('limit', String(limit));
        }
        return await apiClient.request(`/api/v1/search/autocomplete?${params.toString()}`, { signal });
    },

    /**
     * Module 33: Blended query suggestions (personal recent searches + aggregated popular queries)
     * @param {string} query - Query prefix
     * @param {string} [category] - Optional category filter
     * @param {number} [limit=10] - Maximum suggestions
     * @param {AbortSignal} [signal] - Optional AbortController signal
     * @returns {Promise<Object>} QuerySuggestionsResponse
     */
    async getQuerySuggestions(query, category = null, limit = 10, signal = null) {
        const params = new URLSearchParams();
        params.append('q', query || '');
        if (category && category !== 'ALL') {
            params.append('category', category);
        }
        if (limit) {
            params.append('limit', String(limit));
        }
        return await apiClient.request(`/api/v1/search/query-suggestions?${params.toString()}`, { signal });
    },

    /**
     * Module 33: Retrieve trending/popular searches (privacy-screened)
     * @param {string} [category] - Optional category
     * @param {number} [limit=10] - Maximum popular queries
     * @returns {Promise<Object>} List of PopularSearchDto
     */
    async getPopularSearches(category = null, limit = 10) {
        const params = new URLSearchParams();
        if (category && category !== 'ALL') {
            params.append('category', category);
        }
        if (limit) {
            params.append('limit', String(limit));
        }
        return await apiClient.request(`/api/v1/search/popular?${params.toString()}`);
    },

    /**
     * Module 33: Retrieve authenticated user's recent search history
     * @param {number} [limit=10] - Number of items to retrieve
     * @returns {Promise<Object>} List of RecentSearchDto
     */
    async getRecentSearches(limit = 10) {
        const params = new URLSearchParams();
        if (limit) params.append('limit', String(limit));
        return await apiClient.request(`/api/v1/search/recent?${params.toString()}`);
    },

    /**
     * Module 33: Explicitly record a search query into history
     * @param {string} query - Search term
     * @param {string} [category='ALL'] - Search category
     * @returns {Promise<Object>} RecentSearchDto
     */
    async saveRecentSearch(query, category = 'ALL') {
        return await apiClient.request('/api/v1/search/recent', {
            method: 'POST',
            body: { query, category }
        });
    },

    /**
     * Module 33: Delete a single recent search history record by ID
     * @param {number|string} id - History record ID
     * @returns {Promise<Object>} Empty success response
     */
    async deleteRecentSearch(id) {
        return await apiClient.request(`/api/v1/search/recent/${id}`, {
            method: 'DELETE'
        });
    },

    /**
     * Module 33: Clear entire recent search history for the authenticated user
     * @returns {Promise<Object>} Empty success response
     */
    async clearRecentSearches() {
        return await apiClient.request('/api/v1/search/recent', {
            method: 'DELETE'
        });
    },

    /**
     * Module 22: Search facets
     * @param {number|string} [companyId] - Optional company ID
     * @returns {Promise<Object>} FacetResponse
     */
    async getFacets(companyId = null) {
        const url = companyId ? `/api/v1/search/facets?companyId=${companyId}` : '/api/v1/search/facets';
        return await apiClient.request(url);
    },

    /**
     * Legacy suggestions method for backward compatibility
     */
    async getSuggestions(query) {
        return await apiClient.request(`/api/v1/search/suggestions?q=${encodeURIComponent(query || '')}`);
    },

    // =========================================================================
    // Module 63: Advanced Search Query Builder and Saved Query Expressions
    // =========================================================================

    /**
     * Fetch authorized searchable fields for a domain
     */
    async getQueryBuilderFields(domain = 'JOB') {
        return await apiClient.request(`/api/v1/search/query-builder/fields?domain=${encodeURIComponent(domain)}`);
    },

    /**
     * Validate structured query builder request
     */
    async validateQueryBuilder(body) {
        return await apiClient.request('/api/v1/search/query-builder/validate', {
            method: 'POST',
            body
        });
    },

    /**
     * Generate preview for structured query builder request
     */
    async previewQueryBuilder(body) {
        return await apiClient.request('/api/v1/search/query-builder/preview', {
            method: 'POST',
            body
        });
    },

    /**
     * Execute structured query directly
     */
    async executeStructuredQuery(body) {
        return await apiClient.request('/api/v1/search/query-builder/execute', {
            method: 'POST',
            body
        });
    },

    /**
     * List saved search queries
     */
    async getSavedQueries(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.domain) queryParams.append('domain', params.domain);
        if (params.label) queryParams.append('label', params.label);
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);
        return await apiClient.request(`/api/v1/search/saved-queries?${queryParams.toString()}`);
    },

    /**
     * Save reusable search expression
     */
    async saveQuery(body) {
        return await apiClient.request('/api/v1/search/saved-queries', {
            method: 'POST',
            body
        });
    },

    /**
     * Get saved query details
     */
    async getSavedQuery(queryId) {
        return await apiClient.request(`/api/v1/search/saved-queries/${encodeURIComponent(queryId)}`);
    },

    /**
     * Update saved query
     */
    async updateSavedQuery(queryId, body) {
        return await apiClient.request(`/api/v1/search/saved-queries/${encodeURIComponent(queryId)}`, {
            method: 'PUT',
            body
        });
    },

    /**
     * Duplicate saved query
     */
    async duplicateSavedQuery(queryId, newName = null) {
        const url = newName
            ? `/api/v1/search/saved-queries/${encodeURIComponent(queryId)}/duplicate?name=${encodeURIComponent(newName)}`
            : `/api/v1/search/saved-queries/${encodeURIComponent(queryId)}/duplicate`;
        return await apiClient.request(url, { method: 'POST' });
    },

    /**
     * Delete saved query
     */
    async deleteSavedQuery(queryId) {
        return await apiClient.request(`/api/v1/search/saved-queries/${encodeURIComponent(queryId)}`, {
            method: 'DELETE'
        });
    },

    /**
     * Execute saved search query
     */
    async executeSavedQuery(queryId, params = {}) {
        const queryParams = new URLSearchParams();
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);
        if (params.sort) queryParams.append('sort', params.sort);
        return await apiClient.request(`/api/v1/search/saved-queries/${encodeURIComponent(queryId)}/execute?${queryParams.toString()}`, {
            method: 'POST'
        });
    },

    // =========================================================================
    // MODULE 64: CONTEXT-AWARE SEARCH QUERY UNDERSTANDING AND INTERPRETATION
    // =========================================================================

    /**
     * Interpret a query or refinement against active session context
     */
    async interpretContextualQuery(body) {
        return await apiClient.request('/api/v1/search/context/interpret', {
            method: 'POST',
            body
        });
    },

    /**
     * Interpret and execute contextual search in one request
     */
    async executeContextualQuery(body) {
        return await apiClient.request('/api/v1/search/context/execute', {
            method: 'POST',
            body
        });
    },

    /**
     * Retrieve active session context
     */
    async getSessionContext(sessionId) {
        return await apiClient.request(`/api/v1/search/context/session?sessionId=${encodeURIComponent(sessionId)}`);
    },

    /**
     * Reset session search context
     */
    async resetSessionContext(sessionId) {
        return await apiClient.request(`/api/v1/search/context/reset?sessionId=${encodeURIComponent(sessionId)}`, {
            method: 'POST'
        });
    },

    /**
     * Restore session context to earlier version
     */
    async restoreSessionContext(sessionId, targetVersion = null) {
        const url = targetVersion !== null
            ? `/api/v1/search/context/restore?sessionId=${encodeURIComponent(sessionId)}&targetVersion=${encodeURIComponent(targetVersion)}`
            : `/api/v1/search/context/restore?sessionId=${encodeURIComponent(sessionId)}`;
        return await apiClient.request(url, { method: 'POST' });
    },

    /**
     * Remove individual condition from active search context
     */
    async removeContextCondition(sessionId, conditionType, conditionValue) {
        const url = `/api/v1/search/context/conditions?sessionId=${encodeURIComponent(sessionId)}&conditionType=${encodeURIComponent(conditionType)}&conditionValue=${encodeURIComponent(conditionValue)}`;
        return await apiClient.request(url, { method: 'DELETE' });
    },

    // =========================================================================
    // MODULE 65: ADVANCED DYNAMIC FILTERS AND MULTI-CRITERIA QUERY COMPOSITION
    // =========================================================================

    /**
     * Discover authorized filter definitions dynamically for domain
     * @param {string} [domain='JOB'] - Target search domain (JOB, CANDIDATE, COMPANY, DOCUMENT, UNIVERSAL)
     * @returns {Promise<Object>} API response with List<DynamicFilterDefinitionDto>
     */
    async getFilterDefinitions(domain = 'JOB') {
        const queryParams = new URLSearchParams();
        if (domain) queryParams.append('domain', domain);
        return await apiClient.request(`/api/v1/search/filters/definitions?${queryParams.toString()}`);
    },

    /**
     * Validate dynamic filter expression tree
     * @param {Object} body - DynamicFilterRequest (domain, filterGroup, rawQuery)
     * @returns {Promise<Object>} DynamicFilterPreviewDto
     */
    async validateFilterExpression(body) {
        return await apiClient.request('/api/v1/search/filters/validate', {
            method: 'POST',
            body
        });
    },

    /**
     * Preview human-readable and compiled Boolean filter expressions
     * @param {Object} body - DynamicFilterRequest
     * @returns {Promise<Object>} DynamicFilterPreviewDto
     */
    async previewFilterExpression(body) {
        return await apiClient.request('/api/v1/search/filters/preview', {
            method: 'POST',
            body
        });
    },

    /**
     * Execute search with dynamic multi-criteria filter composition
     * @param {Object} body - DynamicFilterRequest (domain, filterGroup, rawQuery, page, size, sort)
     * @returns {Promise<Object>} GlobalSearchResponse
     */
    async executeDynamicFilterSearch(body) {
        return await apiClient.request('/api/v1/search/filters/execute', {
            method: 'POST',
            body
        });
    },

    /**
     * Fetch dynamic facet counts for the current filter criteria
     * @param {Object} [body={}] - DynamicFilterRequest
     * @returns {Promise<Object>} List<DynamicFacetResultDto>
     */
    async getFilterFacets(body = {}) {
        return await apiClient.request('/api/v1/search/filters/facets', {
            method: 'POST',
            body
        });
    },

    // =========================================================================
    // MODULE 66: RECRUITMENT-SPECIFIC SKILL MATCHING ENGINE
    // =========================================================================

    /**
     * Evaluate deterministic skill match between job and candidate profile
     * @param {Object} body - SkillMatchRequest (jobId, candidateId, jobSkills, candidateSkills)
     * @returns {Promise<Object>} API response with SkillMatchResponseDto
     */
    async evaluateSkillMatch(body) {
        return await apiClient.request('/api/v1/search/skill-matching/evaluate', {
            method: 'POST',
            body
        });
    },

    /**
     * Evaluate batch candidate skill matching against target job requisition
     * @param {Object} body - BatchSkillMatchRequest (jobId, candidateIds)
     * @returns {Promise<Object>} API response with BatchSkillMatchResponseDto
     */
    async evaluateBatchSkillMatch(body) {
        return await apiClient.request('/api/v1/search/skill-matching/batch', {
            method: 'POST',
            body
        });
    },

    /**
     * Retrieve canonical skill taxonomy and synonym registry
     * @returns {Promise<Object>} API response with List<SkillSynonymEntryDto>
     */
    async getSkillSynonyms() {
        return await apiClient.request('/api/v1/search/skill-matching/synonyms');
    },

    // =========================================================================
    // Module 67: Candidate Experience, Qualification, and Eligibility Matching
    // =========================================================================

    /**
     * Evaluate single candidate experience, qualification, and eligibility against a job requisition
     * @param {Object} body - CandidateEligibilityRequest
     * @returns {Promise<Object>} API response with CandidateEligibilityResponseDto
     */
    async evaluateCandidateEligibility(body) {
        return await apiClient.request('/api/v1/search/eligibility/evaluate', {
            method: 'POST',
            body
        });
    },

    /**
     * Batch evaluate multiple candidates against a target job requisition
     * @param {Object} body - BatchCandidateEligibilityRequest
     * @returns {Promise<Object>} API response with BatchCandidateEligibilityResponseDto
     */
    async evaluateBatchCandidateEligibility(body) {
        return await apiClient.request('/api/v1/search/eligibility/batch', {
            method: 'POST',
            body
        });
    },

    /**
     * Evaluate combined multi-dimensional assessment (Module 66 Skill Matching + Module 67 Eligibility)
     * @param {Object} body - CandidateEligibilityRequest
     * @returns {Promise<Object>} API response with CombinedCandidateEvaluationResponseDto
     */
    async evaluateCombinedCandidate(body) {
        return await apiClient.request('/api/v1/search/eligibility/combined', {
            method: 'POST',
            body
        });
    },

    /**
     * Retrieve standard qualification levels for UI configuration and filter options
     * @returns {Promise<Object>} API response with List of QualificationLevel entries
     */
    async getQualificationLevels() {
        return await apiClient.request('/api/v1/search/eligibility/levels');
    },

    // =========================================================================
    // Module 68: Candidate Match Explanation and Evidence-Based Scoring
    // =========================================================================

    /**
     * Evaluate single candidate match explanation and dimensional evidence breakdown against a job requisition
     * @param {Object} body - CandidateMatchExplanationRequest
     * @returns {Promise<Object>} API response with CandidateMatchExplanationResponseDto
     */
    async evaluateCandidateMatchExplanation(body) {
        return await apiClient.request('/api/v1/search/match-explanation/evaluate', {
            method: 'POST',
            body
        });
    },

    /**
     * Batch evaluate multiple candidates returning ranked match explanations
     * @param {Object} body - BatchMatchExplanationRequest
     * @returns {Promise<Object>} API response with BatchMatchExplanationResponseDto
     */
    async evaluateBatchMatchExplanation(body) {
        return await apiClient.request('/api/v1/search/match-explanation/batch', {
            method: 'POST',
            body
        });
    },

    /**
     * Compare 2 to 5 candidates side-by-side against a job requisition
     * @param {Object} body - CandidateComparisonRequest
     * @returns {Promise<Object>} API response with CandidateComparisonResponseDto
     */
    async compareCandidateMatchExplanations(body) {
        return await apiClient.request('/api/v1/search/match-explanation/compare', {
            method: 'POST',
            body
        });
    },

    /**
     * Retrieve active scoring configuration and dimension weights
     * @returns {Promise<Object>} API response with MatchScoringConfigDto
     */
    async getMatchScoringConfig() {
        return await apiClient.request('/api/v1/search/match-explanation/config');
    },

    // =========================================================================
    // Module 69: Cross-Profile Skill and Competency Matching
    // =========================================================================

    /**
     * Compares multiple candidate profiles to identify shared, unique, and complementary skills
     * @param {Object} body - CrossProfileComparisonRequest
     * @returns {Promise<Object>} API response with CrossProfileComparisonResponseDto
     */
    async compareCandidateProfiles(body) {
        return await apiClient.request('/api/v1/search/cross-profile/compare-profiles', {
            method: 'POST',
            body
        });
    },

    /**
     * Compares multiple candidate profiles against a specific job requisition's requirements
     * @param {Object} body - CandidateJobComparisonRequest
     * @returns {Promise<Object>} API response with CandidateJobComparisonResponseDto
     */
    async compareCandidatesAgainstJob(body) {
        return await apiClient.request('/api/v1/search/cross-profile/compare-against-job', {
            method: 'POST',
            body
        });
    },

    /**
     * Retrieves the server-governed competency framework and skill mappings
     * @returns {Promise<Object>} API response with List<CompetencyDefinitionDto>
     */
    async getCompetencyFramework() {
        return await apiClient.request('/api/v1/search/cross-profile/competency-framework');
    },

    // =========================================================================
    // Module 70: Recruitment Search Result Comparison and Evaluation
    // =========================================================================

    /**
     * Evaluates a cohort of candidates against a common job requisition across 7 dimensions
     * @param {Object} body - CandidateComparisonEvaluationRequest
     * @returns {Promise<Object>} API response with CandidateComparisonEvaluationResponseDto
     */
    async evaluateCandidateComparison(body) {
        return await apiClient.request('/api/v1/search/comparison/evaluate', {
            method: 'POST',
            body
        });
    },

    /**
     * Saves a candidate comparison snapshot
     * @param {Object} body - SaveCandidateComparisonRequest
     * @returns {Promise<Object>} API response with SavedCandidateComparisonDto
     */
    async saveCandidateComparison(body) {
        return await apiClient.request('/api/v1/search/comparison/save', {
            method: 'POST',
            body
        });
    },

    /**
     * Retrieves all saved comparisons for the calling tenant
     * @returns {Promise<Object>} API response with List<SavedCandidateComparisonDto>
     */
    async getSavedCandidateComparisons() {
        return await apiClient.request('/api/v1/search/comparison/saved');
    },

    /**
     * Retrieves a saved comparison snapshot by ID
     * @param {number|string} id - Saved comparison ID
     * @returns {Promise<Object>} API response with SavedCandidateComparisonDto
     */
    async getSavedCandidateComparisonById(id) {
        return await apiClient.request(`/api/v1/search/comparison/saved/${encodeURIComponent(id)}`);
    },

    /**
     * Deletes a saved candidate comparison snapshot by ID
     * @param {number|string} id - Saved comparison ID
     * @returns {Promise<Object>} API response
     */
    async deleteSavedCandidateComparison(id) {
        return await apiClient.request(`/api/v1/search/comparison/saved/${encodeURIComponent(id)}`, {
            method: 'DELETE'
        });
    },

    /**
     * Exports a side-by-side comparison matrix as an RFC-4180 CSV file
     * @param {Object} body - CandidateComparisonEvaluationRequest
     * @returns {Promise<Blob>} Raw CSV Blob
     */
    async exportCandidateComparisonCsv(body) {
        const token = localStorage.getItem('token') || sessionStorage.getItem('token');
        const response = await fetch('/api/v1/search/comparison/export', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                ...(token ? { 'Authorization': `Bearer ${token}` } : {})
            },
            body: JSON.stringify(body)
        });
        if (!response.ok) {
            throw new Error(`Failed to export comparison CSV: ${response.statusText}`);
        }
        return await response.blob();
    },

    // =========================================================================
    // Module 71: Personalized Search Preferences and Relevance Optimization
    // =========================================================================

    /**
     * Retrieve authenticated user's search personalization preferences
     * @returns {Promise<Object>} API response with SearchPreferencesDto
     */
    async getSearchPreferences() {
        return await apiClient.request('/api/v1/search/preferences');
    },

    /**
     * Create or update full search personalization preferences
     * @param {Object} body - SearchPreferencesDto
     * @returns {Promise<Object>} API response with updated SearchPreferencesDto
     */
    async updateSearchPreferences(body) {
        return await apiClient.request('/api/v1/search/preferences', {
            method: 'PUT',
            body
        });
    },

    /**
     * Update an individual preference category (e.g., LOCATION, SKILLS, EXPERIENCE, PRESENTATION)
     * @param {string} category - Preference category name
     * @param {Object} body - UpdatePreferenceCategoryRequest
     * @returns {Promise<Object>} API response with updated SearchPreferencesDto
     */
    async updatePreferenceCategory(category, body) {
        return await apiClient.request(`/api/v1/search/preferences/category/${encodeURIComponent(category)}`, {
            method: 'PATCH',
            body
        });
    },

    /**
     * Reset search preferences to system default values
     * @returns {Promise<Object>} API response with default SearchPreferencesDto
     */
    async resetSearchPreferences() {
        return await apiClient.request('/api/v1/search/preferences', {
            method: 'DELETE'
        });
    },

    /**
     * Toggle master personalization enabled/disabled switch
     * @param {boolean} enabled - New personalization enabled state
     * @returns {Promise<Object>} API response with updated SearchPreferencesDto
     */
    async togglePersonalization(enabled = true) {
        return await apiClient.request(`/api/v1/search/preferences/toggle?enabled=${Boolean(enabled)}`, {
            method: 'POST'
        });
    },

    /**
     * Preview how user's active preferences apply to search relevance and ranking
     * @param {Object} [params={}] - Optional query and sampleJobId
     * @returns {Promise<Object>} API response with PersonalizationPreviewDto
     */
    async previewPersonalization(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.query) queryParams.append('query', params.query);
        if (params.sampleJobId) queryParams.append('sampleJobId', params.sampleJobId);
        return await apiClient.request(`/api/v1/search/preferences/preview?${queryParams.toString()}`, {
            method: 'POST'
        });
    },

    /**
     * Retrieve effective preferences highlighting overrides from active query filters
     * @param {Object} [params={}] - Current explicit search filters (location, workMode, etc.)
     * @returns {Promise<Object>} API response with EffectivePreferencesDto
     */
    async getEffectivePreferences(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.location) queryParams.append('location', params.location);
        if (params.workMode) queryParams.append('workMode', params.workMode);
        if (params.employmentType) queryParams.append('employmentType', params.employmentType);
        if (params.skills) queryParams.append('skills', params.skills);
        return await apiClient.request(`/api/v1/search/preferences/effective?${queryParams.toString()}`);
    },

    // =========================================================================
    // Module 72: Saved Searches and Automated Search Alerts
    // =========================================================================

    /**
     * List saved searches for current authenticated user
     * @param {Object} [params={}] - domain, alertEnabled, page, size
     * @returns {Promise<Object>} API response with Page<SavedSearchDto>
     */
    async getSavedSearches(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.domain) queryParams.append('domain', params.domain);
        if (params.alertEnabled !== undefined && params.alertEnabled !== null) queryParams.append('alertEnabled', params.alertEnabled);
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);
        return await apiClient.request(`/api/v1/search/saved?${queryParams.toString()}`);
    },

    /**
     * Save a search with optional automated alert configuration
     * @param {Object} body - CreateSavedSearchRequest
     * @returns {Promise<Object>} API response with SavedSearchDto
     */
    async createSavedSearch(body) {
        return await apiClient.request('/api/v1/search/saved', {
            method: 'POST',
            body
        });
    },

    /**
     * Retrieve details of a specific saved search
     * @param {string} searchId - Saved search identifier
     * @returns {Promise<Object>} API response with SavedSearchDto
     */
    async getSavedSearch(searchId) {
        return await apiClient.request(`/api/v1/search/saved/${encodeURIComponent(searchId)}`);
    },

    /**
     * Update saved search name, description, or criteria
     * @param {string} searchId - Saved search identifier
     * @param {Object} body - UpdateSavedSearchRequest
     * @returns {Promise<Object>} API response with updated SavedSearchDto
     */
    async updateSavedSearch(searchId, body) {
        return await apiClient.request(`/api/v1/search/saved/${encodeURIComponent(searchId)}`, {
            method: 'PUT',
            body
        });
    },

    /**
     * Duplicate an existing saved search
     * @param {string} searchId - Saved search identifier
     * @param {string} [name=null] - Optional new name for the copy
     * @returns {Promise<Object>} API response with duplicated SavedSearchDto
     */
    async duplicateSavedSearch(searchId, name = null) {
        const url = name
            ? `/api/v1/search/saved/${encodeURIComponent(searchId)}/duplicate?name=${encodeURIComponent(name)}`
            : `/api/v1/search/saved/${encodeURIComponent(searchId)}/duplicate`;
        return await apiClient.request(url, {
            method: 'POST'
        });
    },

    /**
     * Delete a saved search and associated alert delivery history
     * @param {string} searchId - Saved search identifier
     * @returns {Promise<Object>} API response
     */
    async deleteSavedSearch(searchId) {
        return await apiClient.request(`/api/v1/search/saved/${encodeURIComponent(searchId)}`, {
            method: 'DELETE'
        });
    },

    /**
     * Reopen and execute a saved search
     * @param {string} searchId - Saved search identifier
     * @param {Object} [params={}] - page, size
     * @returns {Promise<Object>} API response with SavedSearchExecutionResultDto
     */
    async executeSavedSearch(searchId, params = {}) {
        const queryParams = new URLSearchParams();
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);
        return await apiClient.request(`/api/v1/search/saved/${encodeURIComponent(searchId)}/execute?${queryParams.toString()}`, {
            method: 'POST'
        });
    },

    /**
     * Configure or toggle automated search alerts for a saved search
     * @param {string} searchId - Saved search identifier
     * @param {Object} body - UpdateSearchAlertRequest (alertEnabled, alertFrequency, notificationChannel, status)
     * @returns {Promise<Object>} API response with updated SavedSearchDto
     */
    async updateSearchAlert(searchId, body) {
        return await apiClient.request(`/api/v1/search/saved/${encodeURIComponent(searchId)}/alert`, {
            method: 'PATCH',
            body
        });
    },

    /**
     * Retrieve execution history for a saved search alert
     * @param {string} searchId - Saved search identifier
     * @param {Object} [params={}] - page, size
     * @returns {Promise<Object>} API response with Page<AlertExecutionHistoryDto>
     */
    async getSearchAlertHistory(searchId, params = {}) {
        const queryParams = new URLSearchParams();
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);
        return await apiClient.request(`/api/v1/search/saved/${encodeURIComponent(searchId)}/history?${queryParams.toString()}`);
    },

    /**
     * Manually trigger on-demand alert evaluation for testing or instant verification
     * @param {string} searchId - Saved search identifier
     * @returns {Promise<Object>} API response with AlertEvaluationResultDto
     */
    async evaluateSearchAlertNow(searchId) {
        return await apiClient.request(`/api/v1/search/saved/${encodeURIComponent(searchId)}/evaluate-now`, {
            method: 'POST'
        });
    },

    // =========================================================================
    // Module 73: Advanced Search History and Search Template Management
    // =========================================================================

    /**
     * Retrieve paginated, filtered, and sorted search execution history
     * @param {Object} [params={}] - domain, status, query, from, to, page, size, sortBy, direction
     */
    async getSearchHistory(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.domain) queryParams.append('domain', params.domain);
        if (params.status) queryParams.append('status', params.status);
        if (params.query) queryParams.append('query', params.query);
        if (params.from) queryParams.append('from', params.from);
        if (params.to) queryParams.append('to', params.to);
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);
        if (params.sortBy) queryParams.append('sortBy', params.sortBy);
        if (params.direction) queryParams.append('direction', params.direction);
        return await apiClient.request(`/api/v1/search/history?${queryParams.toString()}`);
    },

    /**
     * Record a completed search execution into history
     * @param {Object} body - RecordSearchExecutionRequest
     */
    async recordSearchHistory(body) {
        return await apiClient.request('/api/v1/search/history', {
            method: 'POST',
            body
        });
    },

    /**
     * Retrieve detailed metadata for a single search execution history record
     * @param {string} executionId - History execution identifier
     */
    async getSearchHistoryDetails(executionId) {
        return await apiClient.request(`/api/v1/search/history/${encodeURIComponent(executionId)}`);
    },

    /**
     * Re-execute a historical search with current authorization, tenant boundaries, and personalization
     * @param {string} executionId - History execution identifier
     * @param {Object} [params={}] - page, size
     */
    async reExecuteSearchHistory(executionId, params = {}) {
        const queryParams = new URLSearchParams();
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);
        return await apiClient.request(`/api/v1/search/history/${encodeURIComponent(executionId)}/re-execute?${queryParams.toString()}`, {
            method: 'POST'
        });
    },

    /**
     * Delete an individual search history record
     * @param {string} executionId - History execution identifier
     */
    async deleteSearchHistoryItem(executionId) {
        return await apiClient.request(`/api/v1/search/history/${encodeURIComponent(executionId)}`, {
            method: 'DELETE'
        });
    },

    /**
     * Clear all search history records for the authenticated user
     */
    async clearSearchHistory() {
        return await apiClient.request('/api/v1/search/history', {
            method: 'DELETE'
        });
    },

    /**
     * Trigger history retention policy pruning
     * @param {number} [retentionDays=90] - Cutoff retention days
     */
    async pruneSearchHistory(retentionDays = 90) {
        return await apiClient.request(`/api/v1/search/history/prune?retentionDays=${encodeURIComponent(retentionDays)}`, {
            method: 'POST'
        });
    },

    /**
     * Retrieve paginated search templates with filtering and search
     * @param {Object} [params={}] - category, domain, query, page, size, sortBy, direction
     */
    async getSearchTemplates(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.category) queryParams.append('category', params.category);
        if (params.domain) queryParams.append('domain', params.domain);
        if (params.query) queryParams.append('query', params.query);
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);
        if (params.sortBy) queryParams.append('sortBy', params.sortBy);
        if (params.direction) queryParams.append('direction', params.direction);
        return await apiClient.request(`/api/v1/search/templates?${queryParams.toString()}`);
    },

    /**
     * Create a new reusable search template
     * @param {Object} body - CreateSearchTemplateRequest
     */
    async createSearchTemplate(body) {
        return await apiClient.request('/api/v1/search/templates', {
            method: 'POST',
            body
        });
    },

    /**
     * Get single search template details
     * @param {string} templateId - Search template identifier
     */
    async getSearchTemplate(templateId) {
        return await apiClient.request(`/api/v1/search/templates/${encodeURIComponent(templateId)}`);
    },

    /**
     * Update an existing search template
     * @param {string} templateId - Search template identifier
     * @param {Object} body - UpdateSearchTemplateRequest
     */
    async updateSearchTemplate(templateId, body) {
        return await apiClient.request(`/api/v1/search/templates/${encodeURIComponent(templateId)}`, {
            method: 'PUT',
            body
        });
    },

    /**
     * Duplicate a search template
     * @param {string} templateId - Search template identifier
     * @param {string} [name=null] - Optional new template name
     */
    async duplicateSearchTemplate(templateId, name = null) {
        const url = name
            ? `/api/v1/search/templates/${encodeURIComponent(templateId)}/duplicate?name=${encodeURIComponent(name)}`
            : `/api/v1/search/templates/${encodeURIComponent(templateId)}/duplicate`;
        return await apiClient.request(url, {
            method: 'POST'
        });
    },

    /**
     * Delete a search template
     * @param {string} templateId - Search template identifier
     */
    async deleteSearchTemplate(templateId) {
        return await apiClient.request(`/api/v1/search/templates/${encodeURIComponent(templateId)}`, {
            method: 'DELETE'
        });
    },

    /**
     * Execute a search template directly through HUSP search orchestration
     * @param {string} templateId - Search template identifier
     * @param {Object} [params={}] - page, size
     */
    async executeSearchTemplate(templateId, params = {}) {
        const queryParams = new URLSearchParams();
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);
        return await apiClient.request(`/api/v1/search/templates/${encodeURIComponent(templateId)}/execute?${queryParams.toString()}`, {
            method: 'POST'
        });
    },

    /**
     * Bridge a template to Module 72 Saved Search with automated alerts
     * @param {string} templateId - Search template identifier
     * @param {Object} [body={}] - CreateSavedSearchFromTemplateRequest
     */
    async createSavedSearchFromTemplate(templateId, body = {}) {
        return await apiClient.request(`/api/v1/search/templates/${encodeURIComponent(templateId)}/to-saved-search`, {
            method: 'POST',
            body
        });
    },

    /**
     * Validate search template schema compatibility and criteria completeness
     * @param {string} templateId - Search template identifier
     */
    async validateSearchTemplate(templateId) {
        return await apiClient.request(`/api/v1/search/templates/${encodeURIComponent(templateId)}/validate`);
    },

    /* =========================================================================
       HUSP Module 74: Secure Search Result Export and Report Management
       ========================================================================= */

    /**
     * Get available export field definitions with authorization status
     */
    async getExportFields() {
        return await apiClient.request('/api/v1/search/exports/fields');
    },

    /**
     * Preview export configuration, authorized columns, and sample rows
     * @param {Object} data - CreateExportJobRequest
     */
    async previewExport(data) {
        return await apiClient.request('/api/v1/search/exports/preview', {
            method: 'POST',
            body: data
        });
    },

    /**
     * Submit an asynchronous search export job
     * @param {Object} data - CreateExportJobRequest
     */
    async submitExportJob(data) {
        return await apiClient.request('/api/v1/search/exports', {
            method: 'POST',
            body: data
        });
    },

    /**
     * Retrieve export job status and progress telemetry
     * @param {string} jobId - Export job identifier
     */
    async getExportJob(jobId) {
        return await apiClient.request(`/api/v1/search/exports/${encodeURIComponent(jobId)}`);
    },

    /**
     * List user's export jobs with optional status filter
     * @param {Object} [params={}] - status, page, size
     */
    async listExportJobs(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.status) queryParams.append('status', params.status);
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);
        return await apiClient.request(`/api/v1/search/exports?${queryParams.toString()}`);
    },

    /**
     * Cancel an in-flight export job
     * @param {string} jobId - Export job identifier
     */
    async cancelExportJob(jobId) {
        return await apiClient.request(`/api/v1/search/exports/${encodeURIComponent(jobId)}/cancel`, {
            method: 'POST'
        });
    },

    /**
     * List user's active search reports
     * @param {Object} [params={}] - search, page, size
     */
    async listReports(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.search) queryParams.append('search', params.search);
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);
        return await apiClient.request(`/api/v1/search/reports?${queryParams.toString()}`);
    },

    /**
     * Retrieve report details and metadata
     * @param {string} reportId - Report identifier
     */
    async getReportDetails(reportId) {
        return await apiClient.request(`/api/v1/search/reports/${encodeURIComponent(reportId)}`);
    },

    /**
     * Download protected report file directly as a Blob
     * @param {string} reportId - Report identifier
     */
    async downloadReport(reportId) {
        const token = localStorage.getItem('token') || sessionStorage.getItem('token');
        const headers = {};
        if (token) headers['Authorization'] = `Bearer ${token}`;

        const res = await fetch(`/api/v1/search/reports/${encodeURIComponent(reportId)}/download`, {
            method: 'GET',
            headers
        });
        if (!res.ok) {
            throw new Error(`Failed to download report (${res.status})`);
        }
        return await res.blob();
    },

    /**
     * Delete report metadata and purge storage file
     * @param {string} reportId - Report identifier
     */
    async deleteReport(reportId) {
        return await apiClient.request(`/api/v1/search/reports/${encodeURIComponent(reportId)}`, {
            method: 'DELETE'
        });
    },

    /**
     * List user's export audit logs
     * @param {Object} [params={}] - actionType, page, size
     */
    async listExportAuditRecords(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.actionType) queryParams.append('actionType', params.actionType);
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);
        return await apiClient.request(`/api/v1/search/reports/audit?${queryParams.toString()}`);
    },

    /* =========================================================================
       HUSP Module 75: Search Workspace and Reusable Search Management
       ========================================================================= */

    /**
     * Get user workspace overview and metric counters
     */
    async getWorkspaceOverview() {
        return await apiClient.request('/api/v1/search/workspace/overview');
    },

    /**
     * List all search workspace collections
     */
    async listWorkspaceCollections() {
        return await apiClient.request('/api/v1/search/workspace/collections');
    },

    /**
     * Create a new search workspace collection
     * @param {Object} data - CreateWorkspaceCollectionRequest
     */
    async createWorkspaceCollection(data) {
        return await apiClient.request('/api/v1/search/workspace/collections', {
            method: 'POST',
            body: data
        });
    },

    /**
     * Get collection details and resolved items
     * @param {string} collectionId - Collection identifier
     */
    async getWorkspaceCollection(collectionId) {
        return await apiClient.request(`/api/v1/search/workspace/collections/${encodeURIComponent(collectionId)}`);
    },

    /**
     * Update collection metadata
     * @param {string} collectionId - Collection identifier
     * @param {Object} data - UpdateWorkspaceCollectionRequest
     */
    async updateWorkspaceCollection(collectionId, data) {
        return await apiClient.request(`/api/v1/search/workspace/collections/${encodeURIComponent(collectionId)}`, {
            method: 'PUT',
            body: data
        });
    },

    /**
     * Delete collection without deleting underlying resources
     * @param {string} collectionId - Collection identifier
     */
    async deleteWorkspaceCollection(collectionId) {
        return await apiClient.request(`/api/v1/search/workspace/collections/${encodeURIComponent(collectionId)}`, {
            method: 'DELETE'
        });
    },

    /**
     * Add a resource to a collection
     * @param {string} collectionId - Collection identifier
     * @param {Object} data - AddResourceToCollectionRequest (resourceType, resourceId, notes, displayOrder)
     */
    async addResourceToCollection(collectionId, data) {
        return await apiClient.request(`/api/v1/search/workspace/collections/${encodeURIComponent(collectionId)}/items`, {
            method: 'POST',
            body: data
        });
    },

    /**
     * Remove a resource item from a collection
     * @param {string} collectionId - Collection identifier
     * @param {string} itemId - Collection item identifier
     */
    async removeResourceFromCollection(collectionId, itemId) {
        return await apiClient.request(`/api/v1/search/workspace/collections/${encodeURIComponent(collectionId)}/items/${encodeURIComponent(itemId)}`, {
            method: 'DELETE'
        });
    },

    /**
     * Reorder items in a collection
     * @param {string} collectionId - Collection identifier
     * @param {Array<string>} itemIdsInOrder - Array of item IDs
     */
    async reorderCollectionItems(collectionId, itemIdsInOrder) {
        return await apiClient.request(`/api/v1/search/workspace/collections/${encodeURIComponent(collectionId)}/reorder`, {
            method: 'PUT',
            body: { itemIdsInOrder }
        });
    },

    /**
     * Toggle favorite or pinned preference for a resource
     * @param {Object} data - ToggleResourcePreferenceRequest (resourceType, resourceId, favorite, pinned)
     */
    async toggleResourcePreference(data) {
        return await apiClient.request('/api/v1/search/workspace/preferences', {
            method: 'POST',
            body: data
        });
    },

    /**
     * List all favorite search resources
     */
    async listWorkspaceFavorites() {
        return await apiClient.request('/api/v1/search/workspace/favorites');
    },

    /**
     * List all pinned quick-access resources
     */
    async listWorkspacePinned() {
        return await apiClient.request('/api/v1/search/workspace/pinned');
    },

    /**
     * Search and filter workspace resources across types
     * @param {Object} [params={}] - query, type, favoriteOnly, pinnedOnly, sort
     */
    async searchWorkspaceResources(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.query) queryParams.append('query', params.query);
        if (params.type) queryParams.append('type', params.type);
        if (params.favoriteOnly !== undefined) queryParams.append('favoriteOnly', params.favoriteOnly);
        if (params.pinnedOnly !== undefined) queryParams.append('pinnedOnly', params.pinnedOnly);
        if (params.sort) queryParams.append('sort', params.sort);
        return await apiClient.request(`/api/v1/search/workspace/resources?${queryParams.toString()}`);
    },

    /**
     * Get recent workspace activity
     * @param {number} [limit=20] - Max activity items
     */
    async getWorkspaceActivity(limit = 20) {
        return await apiClient.request(`/api/v1/search/workspace/activity?limit=${limit}`);
    },

    /**
     * Get user workspace settings
     */
    async getWorkspaceUserSettings() {
        return await apiClient.request('/api/v1/search/workspace/settings');
    },

    /**
     * Update user workspace settings
     * @param {Object} data - UpdateWorkspaceUserSettingsRequest
     */
    async updateWorkspaceUserSettings(data) {
        return await apiClient.request('/api/v1/search/workspace/settings', {
            method: 'PUT',
            body: data
        });
    },

    /**
     * Record resource access timestamp
     * @param {string} resourceType - Resource type
     * @param {string} resourceId - Resource identifier
     */
    async recordWorkspaceResourceAccess(resourceType, resourceId) {
        return await apiClient.request(`/api/v1/search/workspace/resources/${encodeURIComponent(resourceType)}/${encodeURIComponent(resourceId)}/access`, {
            method: 'POST'
        });
    },

    // =========================================================================
    // Module 76: Intelligent Search Suggestions and Query Assistance
    // =========================================================================

    /**
     * Get multi-category intelligent search suggestions (autocomplete, skills, titles, locations, corrections)
     * @param {Object} params - { query, category, domain, limit }
     */
    async getSuggestions(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.query !== undefined) queryParams.append('query', params.query);
        if (params.category) queryParams.append('category', params.category);
        if (params.domain) queryParams.append('domain', params.domain);
        if (params.limit) queryParams.append('limit', params.limit);
        return await apiClient.request(`/api/v1/search/suggestions/query?${queryParams.toString()}`);
    },

    /**
     * Get canonical skill suggestions
     * @param {string} query - Prefix/query
     * @param {number} [limit=10] - Max suggestions
     */
    async getSkillSuggestions(query = '', limit = 10) {
        return await apiClient.request(`/api/v1/search/suggestions/skills?query=${encodeURIComponent(query)}&limit=${limit}`);
    },

    /**
     * Get canonical job title suggestions
     * @param {string} query - Prefix/query
     * @param {number} [limit=10] - Max suggestions
     */
    async getTitleSuggestions(query = '', limit = 10) {
        return await apiClient.request(`/api/v1/search/suggestions/titles?query=${encodeURIComponent(query)}&limit=${limit}`);
    },

    /**
     * Get canonical location suggestions
     * @param {string} query - Prefix/query
     * @param {number} [limit=10] - Max suggestions
     */
    async getLocationSuggestions(query = '', limit = 10) {
        return await apiClient.request(`/api/v1/search/suggestions/locations?query=${encodeURIComponent(query)}&limit=${limit}`);
    },

    /**
     * Get dynamic filter suggestions
     * @param {string} query - Prefix/query
     * @param {string} [domain='JOB'] - Domain (JOB, CANDIDATE)
     * @param {number} [limit=5] - Max suggestions
     */
    async getFilterSuggestions(query = '', domain = 'JOB', limit = 5) {
        return await apiClient.request(`/api/v1/search/suggestions/filters?query=${encodeURIComponent(query)}&domain=${encodeURIComponent(domain)}&limit=${limit}`);
    },

    /**
     * Get authenticated user's recent search suggestions
     * @param {string} query - Prefix/query
     * @param {number} [limit=5] - Max suggestions
     */
    async getRecentSearchSuggestions(query = '', limit = 5) {
        return await apiClient.request(`/api/v1/search/suggestions/recent?query=${encodeURIComponent(query)}&limit=${limit}`);
    },

    /**
     * Evaluate Boolean grammar assistance, error detection, and next token suggestions
     * @param {string} query - Query expression
     * @param {number} [cursorPosition=null] - Optional cursor index
     */
    async getBooleanAssistance(query = '', cursorPosition = null) {
        return await apiClient.request('/api/v1/search/suggestions/boolean-assistance', {
            method: 'POST',
            body: { query, cursorPosition }
        });
    },

    /**
     * Evaluate Deterministic Natural Language query interpretation
     * @param {string} query - Natural language query
     */
    async getNlpAssistance(query = '') {
        return await apiClient.request('/api/v1/search/suggestions/nlp-assistance', {
            method: 'POST',
            body: { query }
        });
    },

    /**
     * Get contextual suggestions based on current query, selected skills, and domain
     * @param {Object} context - { domain, currentQuery, selectedSkills, selectedLocation, selectedJobTitle }
     */
    async getContextualSuggestions(context = {}) {
        return await apiClient.request('/api/v1/search/suggestions/contextual', {
            method: 'POST',
            body: context
        });
    },

    // =========================================================================
    // Module 77: Advanced Search Result Highlighting and Snippet Optimization
    // =========================================================================

    /**
     * Get search result highlighting and snippet configuration
     * @returns {Promise<Object>} SearchHighlightConfig
     */
    async getHighlightConfig() {
        return await apiClient.request('/api/v1/search/highlighting/config');
    },

    /**
     * Generate highlighting and snippets for a single search result
     * @param {Object} request - { query, domain, resultId, fields, maxSnippetLength, maxSnippets }
     * @returns {Promise<Object>} HighlightEvidenceDto
     */
    async generateHighlights(request) {
        return await apiClient.request('/api/v1/search/highlighting/snippets', {
            method: 'POST',
            body: request
        });
    },

    /**
     * Generate batch highlighting and snippets for multiple search results
     * @param {Object} request - { query, domain, items: HighlightRequest[], maxSnippetLength, maxSnippets }
     * @returns {Promise<Object>} HighlightBatchResponse
     */
    async generateBatchHighlights(request) {
        return await apiClient.request('/api/v1/search/highlighting/batch', {
            method: 'POST',
            body: request
        });
    },

    // =========================================================================
    // Module 78: Zero-Result Recovery and Alternative Query Recommendations
    // =========================================================================

    /**
     * Analyze an unsuccessful or low-yield search execution and return deterministic recovery recommendations
     * @param {Object} request - { query, domain, totalResults, isError, errorMessage, activeFilters, lowResultThreshold }
     * @returns {Promise<Object>} RecoveryAnalysisResponse
     */
    async analyzeUnsuccessfulSearch(request) {
        return await apiClient.request('/api/v1/search/zero-result-recovery/analyze', {
            method: 'POST',
            body: request
        });
    },

    /**
     * Preview differences and safety between original and proposed alternative queries
     * @param {Object} request - { originalQuery, proposedQuery, originalFilters, proposedFilters }
     * @returns {Promise<Object>} RecoveryPreviewResponse
     */
    async previewAlternativeQuery(request) {
        return await apiClient.request('/api/v1/search/zero-result-recovery/preview', {
            method: 'POST',
            body: request
        });
    },

    /**
     * Record user application of a recovery recommendation
     * @param {Object} request - { originalQuery, domain, resultCount, classification, selectedRecommendationId, selectedCategory, appliedQuery }
     */
    async recordRecoveryAction(request) {
        return await apiClient.request('/api/v1/search/zero-result-recovery/record-action', {
            method: 'POST',
            body: request
        });
    },

    /**
     * Get zero-result recovery configuration
     * @returns {Promise<Object>} ZeroResultRecoveryConfig
     */
    async getZeroResultRecoveryConfig() {
        return await apiClient.request('/api/v1/search/zero-result-recovery/config');
    },

    // =========================================================================
    // Module 80: Search Ranking Explainability and Decision Transparency
    // =========================================================================

    /**
     * Generate transparent, evidence-based ranking explanation for a search result
     * @param {Object} request - RankingExplanationRequest
     * @returns {Promise<Object>} RankingExplanationResponse
     */
    async explainRanking(request) {
        return await apiClient.request('/api/v1/search/ranking-explanation/explain', {
            method: 'POST',
            body: request
        });
    },

    /**
     * Generate transparent ranking explanations for a batch of search results
     * @param {Object} request - RankingExplanationBatchRequest
     * @returns {Promise<Object>} RankingExplanationBatchResponse
     */
    async explainBatchRanking(request) {
        return await apiClient.request('/api/v1/search/ranking-explanation/batch', {
            method: 'POST',
            body: request
        });
    },

    /**
     * Get system ranking explainability configuration and scoring weights
     * @returns {Promise<Object>} RankingExplainabilityConfigDto
     */
    async getRankingExplainabilityConfig() {
        return await apiClient.request('/api/v1/search/ranking-explanation/config');
    },

    // =========================================================================
    // Module 81: Advanced Search Performance Profiling & Query Optimization
    // =========================================================================

    /**
     * Get system search performance and latency overview
     * @returns {Promise<Object>} SearchLatencyMetricsSummaryDto
     */
    async getSearchPerformanceOverview() {
        return await apiClient.request('/api/v1/search/performance-profiling/overview');
    },

    /**
     * Analyze search query complexity, AST depth, and pathological characteristics
     * @param {string} query - Raw search query string
     * @returns {Promise<Object>} QueryComplexityAnalysisDto
     */
    async analyzeQueryComplexity(query) {
        return await apiClient.request('/api/v1/search/performance-profiling/analyze-complexity', {
            method: 'POST',
            body: { query: query || '' }
        });
    },

    /**
     * Get active search optimization findings and actionable recommendations
     * @returns {Promise<Object>} List<OptimizationFindingDto>
     */
    async getSearchOptimizationFindings() {
        return await apiClient.request('/api/v1/search/performance-profiling/findings');
    },

    // =========================================================================
    // Module 82: Search Quality Monitoring & Continuous Evaluation
    // =========================================================================

    /**
     * Asynchronously record a search outcome or interaction event (e.g., opened result, query refined)
     * @param {Object} event - SearchQualityEventDto
     * @returns {Promise<Object>} API response envelope
     */
    async recordSearchQualityEvent(event) {
        return await apiClient.request('/api/v1/search/quality/events', {
            method: 'POST',
            body: event || {}
        });
    },

    /**
     * Get system-wide search quality KPIs and overall health signals
     * @returns {Promise<Object>} SearchQualityOverviewDto
     */
    async getSearchQualityOverview() {
        return await apiClient.request('/api/v1/search/quality/overview');
    },

    // =========================================================================
    // Module 83: Search Index Freshness & Data Quality Monitoring
    // =========================================================================

    /**
     * Get search index freshness and synchronization health overview
     * @returns {Promise<Object>} IndexFreshnessOverviewDto
     */
    async getSearchIndexFreshnessOverview() {
        return await apiClient.request('/api/v1/search/governance/freshness/overview');
    },

    // =========================================================================
    // Module 84: Search Abuse Detection & Intelligent Query Protection
    // =========================================================================

    /**
     * Get search abuse telemetry and system protection overview
     * @returns {Promise<Object>} SearchAbuseOverviewDto
     */
    async getSearchAbuseOverview() {
        return await apiClient.request('/api/v1/search/governance/abuse/overview');
    },

    /**
     * Validate search query security pre-flight check
     * @param {Object} queryRequest - QuerySecurityValidationRequestDto
     * @returns {Promise<Object>} QuerySecurityValidationResultDto
     */
    async validateQuerySecurity(queryRequest) {
        return await apiClient.request('/api/v1/search/governance/abuse/validate-query', {
            method: 'POST',
            body: queryRequest || {}
        });
    },

    // =========================================================================
    // Module 85: Search Ranking Experiments & Configuration Rollback Management
    // =========================================================================

    /**
     * Get active ranking configuration and factor weights
     * @returns {Promise<Object>} RankingConfigurationDto
     */
    async getActiveRankingConfiguration() {
        return await apiClient.request('/api/v1/search/governance/ranking/configurations/active');
    },

    /**
     * Get ranking experiment overview telemetry
     * @returns {Promise<Object>} RankingExperimentOverviewDto
     */
    async getRankingExperimentOverview() {
        return await apiClient.request('/api/v1/search/governance/ranking/overview');
    },

    /**
     * Deterministically evaluate experiment assignment for active search session
     * @param {string} experimentId
     * @param {number} actorId
     * @param {number} tenantId
     * @returns {Promise<Object>} ExperimentAssignmentResultDto
     */
    async assignRankingExperiment(experimentId, actorId, tenantId) {
        return await apiClient.request(`/api/v1/search/governance/ranking/experiments/${encodeURIComponent(experimentId)}/assign?actorId=${actorId || ''}&tenantId=${tenantId || ''}`, {
            method: 'POST'
        });
    }
};
