/**
 * Search Governance API Client for HUSP Module 41.
 * Connects Super Admin Search Governance UI to backend /api/v1/search/admin/governance/** endpoints.
 */
class SearchGovernanceApi {
    constructor() {
        this.baseUrl = '/api/v1/search/admin/governance';
    }

    getAuthHeader() {
        const token = localStorage.getItem('hyrr_access_token') ||
                      localStorage.getItem('auth_token') ||
                      localStorage.getItem('token');
        return token ? { 'Authorization': `Bearer ${token}` } : {};
    }

    async request(endpoint, options = {}) {
        const url = `${this.baseUrl}${endpoint}`;
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            'X-Correlation-Id': 'sa-gov-' + Date.now(),
            ...this.getAuthHeader(),
            ...(options.headers || {})
        };

        const response = await fetch(url, {
            ...options,
            headers
        });

        if (response.status === 401 || response.status === 403) {
            const err = new Error(response.status === 403 ? 'Access Forbidden: Platform Administrator permissions required.' : 'Authentication expired');
            err.status = response.status;
            throw err;
        }

        const data = await response.json();
        if (!response.ok || (data && data.success === false)) {
            const msg = data && data.message ? data.message : `Request failed with status ${response.status}`;
            const err = new Error(msg);
            err.status = response.status;
            err.data = data;
            throw err;
        }

        return data;
    }

    async getOverview() {
        return this.request('/overview');
    }

    async getPolicies() {
        return this.request('/policies');
    }

    async updatePolicies(command) {
        return this.request('/policies', {
            method: 'PUT',
            body: JSON.stringify(command)
        });
    }

    async getIndices() {
        return this.request('/indices');
    }

    async provisionIndex(family = 'ALL') {
        const query = family ? `?family=${encodeURIComponent(family)}` : '';
        return this.request(`/indices/provision${query}`, {
            method: 'POST'
        });
    }

    async resetPolicies() {
        return this.request('/policies/reset', {
            method: 'POST'
        });
    }

    async getAuditLog(params = {}) {
        const queryParts = [];
        if (params.limit) queryParts.push(`limit=${encodeURIComponent(params.limit)}`);
        if (params.action) queryParts.push(`action=${encodeURIComponent(params.action)}`);
        if (params.status) queryParts.push(`status=${encodeURIComponent(params.status)}`);
        const query = queryParts.length ? `?${queryParts.join('&')}` : '';
        return this.request(`/audit-log${query}`);
    }

    // =========================================================================
    // Module 81: Advanced Search Performance Profiling & Query Optimization
    // =========================================================================

    async getPerformanceOverview() {
        const res = await fetch('/api/v1/search/performance-profiling/overview', {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async getDependencyBreakdown() {
        const res = await fetch('/api/v1/search/performance-profiling/dependencies', {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async getSlowQueries(limit = 20) {
        const res = await fetch(`/api/v1/search/performance-profiling/slow-queries?limit=${encodeURIComponent(limit)}`, {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async analyzeQueryComplexity(query) {
        const res = await fetch('/api/v1/search/performance-profiling/analyze-complexity', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            },
            body: JSON.stringify({ query: query || '' })
        });
        return await res.json();
    }

    async getOptimizationFindings() {
        const res = await fetch('/api/v1/search/performance-profiling/findings', {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async runSearchBenchmarks() {
        const res = await fetch('/api/v1/search/performance-profiling/benchmark', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async getProfilingConfig() {
        const res = await fetch('/api/v1/search/performance-profiling/config', {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async updateProfilingConfig(config) {
        const res = await fetch('/api/v1/search/performance-profiling/config', {
            method: 'PUT',
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            },
            body: JSON.stringify(config)
        });
        return await res.json();
    }

    // =========================================================================
    // Module 82: Search Quality Monitoring & Continuous Evaluation
    // =========================================================================

    async getSearchQualityOverview() {
        const res = await fetch('/api/v1/search/quality/overview', {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async getSearchRelevanceMetrics(datasetVersion = 'eval_v2026_q4') {
        const res = await fetch(`/api/v1/search/quality/relevance?datasetVersion=${encodeURIComponent(datasetVersion)}`, {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async getEvaluationDatasets() {
        const res = await fetch('/api/v1/search/quality/datasets', {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async triggerContinuousEvaluation(datasetVersion = 'eval_v2026_q4') {
        const res = await fetch(`/api/v1/search/quality/evaluate?datasetVersion=${encodeURIComponent(datasetVersion)}`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async getSearchQualityRegressions(status = 'ALL') {
        const res = await fetch(`/api/v1/search/quality/regressions?status=${encodeURIComponent(status)}`, {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async getRankingConsistency(category = 'ALL') {
        const res = await fetch(`/api/v1/search/quality/ranking-consistency?category=${encodeURIComponent(category)}`, {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async getSearchExperienceMetrics(timeRange = '24h') {
        const res = await fetch(`/api/v1/search/quality/experience?timeRange=${encodeURIComponent(timeRange)}`, {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async recordSearchQualityEvent(event) {
        const res = await fetch('/api/v1/search/quality/events', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            },
            body: JSON.stringify(event || {})
        });
        return await res.json();
    }

    async getSearchEvaluationHistory(limit = 10) {
        const res = await fetch(`/api/v1/search/quality/history?limit=${encodeURIComponent(limit)}`, {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    // =========================================================================
    // Module 83: Search Index Freshness & Data Quality Monitoring
    // =========================================================================

    async getFreshnessOverview() {
        const res = await fetch('/api/v1/search/governance/freshness/overview', {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async getSearchIndexFreshnessOverview() {
        return await this.getFreshnessOverview();
    }

    async compareSourceToIndex(category, documentId) {
        const res = await fetch(`/api/v1/search/governance/freshness/compare/${encodeURIComponent(category)}/${encodeURIComponent(documentId)}`, {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async compareDocumentFreshness(category, documentId) {
        return await this.compareSourceToIndex(category, documentId);
    }

    async runVerification(jobRequest) {
        const res = await fetch('/api/v1/search/governance/freshness/verify', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            },
            body: JSON.stringify(jobRequest || {})
        });
        return await res.json();
    }

    async runIndexVerification(verificationType = 'INCREMENTAL', category = 'ALL') {
        return await this.runVerification({ verificationMode: verificationType, category });
    }

    async getFindings(category = 'ALL', type = null) {
        const query = type ? `?category=${encodeURIComponent(category)}&type=${encodeURIComponent(type)}` : `?category=${encodeURIComponent(category)}`;
        const res = await fetch(`/api/v1/search/governance/freshness/findings${query}`, {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async getIndexQualityFindings(status = 'ALL', category = 'ALL') {
        return await this.getFindings(category);
    }

    async getSyncFailures(category = 'ALL', status = null) {
        const query = status ? `?category=${encodeURIComponent(category)}&status=${encodeURIComponent(status)}` : `?category=${encodeURIComponent(category)}`;
        const res = await fetch(`/api/v1/search/governance/freshness/failures${query}`, {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async getIndexSyncFailures(status = 'ALL') {
        return await this.getSyncFailures('ALL', status);
    }

    async executeReconciliation(cmd) {
        const res = await fetch('/api/v1/search/governance/freshness/reconcile', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            },
            body: JSON.stringify(cmd || {})
        });
        return await res.json();
    }

    async reconcileIndexFinding(findingId, actionType = null) {
        return await this.executeReconciliation({
            repairType: actionType || 'REINDEX_DOCUMENT',
            reason: `Reconciliation for finding ${findingId}`
        });
    }

    async reconcileIndexDocument(action) {
        return await this.executeReconciliation(action);
    }

    async getVerificationHistory(limit = 10) {
        const res = await fetch(`/api/v1/search/governance/freshness/history?limit=${encodeURIComponent(limit)}`, {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async getIndexVerificationHistory(limit = 10) {
        return await this.getVerificationHistory(limit);
    }

    // =========================================================================
    // Module 84: Search Abuse Detection & Intelligent Query Protection
    // =========================================================================

    async getSearchAbuseOverview() {
        const res = await fetch('/api/v1/search/governance/abuse/overview', {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async getSearchIncidents(category = null, riskLevel = null, limit = 50) {
        let query = `?limit=${encodeURIComponent(limit)}`;
        if (category) query += `&category=${encodeURIComponent(category)}`;
        if (riskLevel) query += `&riskLevel=${encodeURIComponent(riskLevel)}`;
        const res = await fetch(`/api/v1/search/governance/abuse/incidents${query}`, {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async getSearchRestrictions() {
        const res = await fetch('/api/v1/search/governance/abuse/restrictions', {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async createSearchRestriction(request) {
        const res = await fetch('/api/v1/search/governance/abuse/restrictions', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            },
            body: JSON.stringify(request || {})
        });
        return await res.json();
    }

    async releaseSearchRestriction(restrictionId) {
        const res = await fetch(`/api/v1/search/governance/abuse/restrictions/${encodeURIComponent(restrictionId)}`, {
            method: 'DELETE',
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async validateQuerySecurity(request) {
        const res = await fetch('/api/v1/search/governance/abuse/validate-query', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            },
            body: JSON.stringify(request || {})
        });
        return await res.json();
    }

    async getSearchAbuseConfig() {
        const res = await fetch('/api/v1/search/governance/abuse/config', {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async updateSearchAbuseConfig(config) {
        const res = await fetch('/api/v1/search/governance/abuse/config', {
            method: 'PUT',
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            },
            body: JSON.stringify(config || {})
        });
        return await res.json();
    }

    // =========================================================================
    // Module 85: Search Ranking Experiments & Configuration Rollback Management
    // =========================================================================

    async getRankingExperimentOverview() {
        const res = await fetch('/api/v1/search/governance/ranking/overview', {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async getRankingConfigurations() {
        const res = await fetch('/api/v1/search/governance/ranking/configurations', {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async getRankingConfiguration(version) {
        const res = await fetch(`/api/v1/search/governance/ranking/configurations/${encodeURIComponent(version)}`, {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async getActiveRankingConfiguration() {
        const res = await fetch('/api/v1/search/governance/ranking/configurations/active', {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async createRankingConfiguration(config, operator = 'SuperAdmin') {
        const res = await fetch(`/api/v1/search/governance/ranking/configurations?operator=${encodeURIComponent(operator)}`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            },
            body: JSON.stringify(config || {})
        });
        return await res.json();
    }

    async validateRankingConfiguration(config) {
        const res = await fetch('/api/v1/search/governance/ranking/configurations/validate', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            },
            body: JSON.stringify(config || {})
        });
        return await res.json();
    }

    async compareRankingConfigurations(baseVersion, targetVersion) {
        const query = baseVersion ? `?baseVersion=${encodeURIComponent(baseVersion)}&targetVersion=${encodeURIComponent(targetVersion)}`
                                  : `?targetVersion=${encodeURIComponent(targetVersion)}`;
        const res = await fetch(`/api/v1/search/governance/ranking/configurations/compare${query}`, {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async activateRankingConfiguration(version, operator = 'SuperAdmin', notes = '') {
        const res = await fetch(`/api/v1/search/governance/ranking/configurations/${encodeURIComponent(version)}/activate?operator=${encodeURIComponent(operator)}`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            },
            body: JSON.stringify({ notes })
        });
        return await res.json();
    }

    async getRankingExperiments() {
        const res = await fetch('/api/v1/search/governance/ranking/experiments', {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async getRankingExperiment(experimentId) {
        const res = await fetch(`/api/v1/search/governance/ranking/experiments/${encodeURIComponent(experimentId)}`, {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async createRankingExperiment(experiment, operator = 'SuperAdmin') {
        const res = await fetch(`/api/v1/search/governance/ranking/experiments?operator=${encodeURIComponent(operator)}`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            },
            body: JSON.stringify(experiment || {})
        });
        return await res.json();
    }

    async updateRankingExperimentStatus(experimentId, status, operator = 'SuperAdmin', notes = '') {
        const res = await fetch(`/api/v1/search/governance/ranking/experiments/${encodeURIComponent(experimentId)}/status?status=${encodeURIComponent(status)}&operator=${encodeURIComponent(operator)}`, {
            method: 'PUT',
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            },
            body: JSON.stringify({ notes })
        });
        return await res.json();
    }

    async evaluateRankingExperiment(experimentId, datasetVersion = 'eval_v2026_q4', operator = 'SuperAdmin') {
        const res = await fetch(`/api/v1/search/governance/ranking/experiments/${encodeURIComponent(experimentId)}/evaluate?datasetVersion=${encodeURIComponent(datasetVersion)}&operator=${encodeURIComponent(operator)}`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async promoteRankingExperiment(experimentId, operator = 'SuperAdmin', notes = '') {
        const res = await fetch(`/api/v1/search/governance/ranking/experiments/${encodeURIComponent(experimentId)}/promote?operator=${encodeURIComponent(operator)}`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            },
            body: JSON.stringify({ notes })
        });
        return await res.json();
    }

    async executeRankingRollback(request, operator = 'SuperAdmin') {
        const res = await fetch(`/api/v1/search/governance/ranking/rollback?operator=${encodeURIComponent(operator)}`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            },
            body: JSON.stringify(request || {})
        });
        return await res.json();
    }

    async getRankingRollbackHistory() {
        const res = await fetch('/api/v1/search/governance/ranking/rollback/history', {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }

    async getRankingAuditTrail() {
        const res = await fetch('/api/v1/search/governance/ranking/audit', {
            headers: {
                'Content-Type': 'application/json',
                ...this.getAuthHeader()
            }
        });
        return await res.json();
    }
}

window.searchGovernanceApi = new SearchGovernanceApi();
if (typeof module !== 'undefined' && module.exports) {
    module.exports = { SearchGovernanceApi };
}

