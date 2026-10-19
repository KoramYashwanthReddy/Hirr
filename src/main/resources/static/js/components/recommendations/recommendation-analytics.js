import { apiClient } from '/js/core/api-client.js';

/**
 * Module 24: Recommendation Quality Evaluation & Performance Analytics UI Component.
 * Fetches and renders evidence-based recommendation analytics, NDCG@K, MRR, Precision@K,
 * CTR, catalog coverage, latency percentiles, and ranking version comparisons.
 */
export class RecommendationAnalyticsDashboard {
    constructor(containerId = 'rec-analytics-root') {
        this.container = null;
        this.containerId = containerId;
        this.activeWindow = 'LAST_7_DAYS';
        this.activeCategory = '';
    }

    init() {
        if (typeof document === 'undefined') return;
        this.container = document.getElementById(this.containerId);
        if (!this.container) return;
        this.renderShell();
        this.loadOverview();
    }

    renderShell() {
        this.container.innerHTML = `
            <div class="rec-analytics-shell">
                <header class="rec-analytics-header">
                    <div>
                        <h2 class="rec-analytics-title">Recommendation Quality & Performance Analytics</h2>
                        <p class="rec-analytics-subtitle">Authoritative measurement of recommendation exposure, engagement, ranking quality (NDCG, MRR, Precision), diversity, and latency.</p>
                    </div>
                    <div class="rec-analytics-controls">
                        <select id="rec-filter-category" class="rec-select">
                            <option value="">All Categories</option>
                            <option value="JOBS">Jobs</option>
                            <option value="CANDIDATES">Candidates</option>
                            <option value="COMPANIES">Companies</option>
                            <option value="PEOPLE">People</option>
                            <option value="HIRING_ACTIONS">Hiring Actions</option>
                        </select>
                        <select id="rec-filter-window" class="rec-select">
                            <option value="LAST_24_HOURS">Last 24 Hours</option>
                            <option value="LAST_7_DAYS" selected>Last 7 Days</option>
                            <option value="LAST_30_DAYS">Last 30 Days</option>
                            <option value="LAST_90_DAYS">Last 90 Days</option>
                        </select>
                        <button type="button" id="rec-btn-refresh" class="rec-btn-refresh">Refresh</button>
                    </div>
                </header>

                <div class="rec-analytics-tabs" role="tablist">
                    <button class="rec-tab-btn active" data-tab="overview" role="tab" aria-selected="true">Overview & KPIs</button>
                    <button class="rec-tab-btn" data-tab="quality" role="tab" aria-selected="false">Quality & NDCG</button>
                    <button class="rec-tab-btn" data-tab="engagement" role="tab" aria-selected="false">Engagement Funnel</button>
                    <button class="rec-tab-btn" data-tab="performance" role="tab" aria-selected="false">Performance & Cache</button>
                    <button class="rec-tab-btn" data-tab="comparison" role="tab" aria-selected="false">Ranking Comparison</button>
                </div>

                <div id="rec-analytics-content" class="rec-tab-content">
                    <div class="rec-loading-spinner">Loading recommendation analytics...</div>
                </div>
            </div>
        `;

        this.bindEvents();
    }

    bindEvents() {
        const catSelect = this.container.querySelector('#rec-filter-category');
        const winSelect = this.container.querySelector('#rec-filter-window');
        const refreshBtn = this.container.querySelector('#rec-btn-refresh');

        catSelect.addEventListener('change', (e) => {
            this.activeCategory = e.target.value;
            this.reloadCurrentTab();
        });

        winSelect.addEventListener('change', (e) => {
            this.activeWindow = e.target.value;
            this.reloadCurrentTab();
        });

        refreshBtn.addEventListener('click', () => {
            this.reloadCurrentTab();
        });

        const tabBtns = this.container.querySelectorAll('.rec-tab-btn');
        tabBtns.forEach(btn => {
            btn.addEventListener('click', () => {
                tabBtns.forEach(b => {
                    b.classList.remove('active');
                    b.setAttribute('aria-selected', 'false');
                });
                btn.classList.add('active');
                btn.setAttribute('aria-selected', 'true');
                this.switchTab(btn.getAttribute('data-tab'));
            });
        });
    }

    async reloadCurrentTab() {
        const activeBtn = this.container.querySelector('.rec-tab-btn.active');
        const tab = activeBtn ? activeBtn.getAttribute('data-tab') : 'overview';
        this.switchTab(tab);
    }

    async switchTab(tab) {
        const contentEl = this.container.querySelector('#rec-analytics-content');
        contentEl.innerHTML = '<div class="rec-loading-spinner">Loading analytics data...</div>';

        try {
            const queryParams = new URLSearchParams({
                timeWindow: this.activeWindow
            });
            if (this.activeCategory) {
                queryParams.append('category', this.activeCategory);
            }

            switch (tab) {
                case 'overview': {
                    const res = await apiClient.request(`/api/v1/recommendations/analytics/overview?${queryParams.toString()}`);
                    this.renderOverview(res.data, contentEl);
                    break;
                }
                case 'quality': {
                    const res = await apiClient.request(`/api/v1/recommendations/analytics/quality?${queryParams.toString()}`);
                    this.renderQuality(res.data, contentEl);
                    break;
                }
                case 'engagement': {
                    const res = await apiClient.request(`/api/v1/recommendations/analytics/engagement?${queryParams.toString()}`);
                    this.renderEngagement(res.data, contentEl);
                    break;
                }
                case 'performance': {
                    const res = await apiClient.request(`/api/v1/recommendations/analytics/performance?${queryParams.toString()}`);
                    this.renderPerformance(res.data, contentEl);
                    break;
                }
                case 'comparison': {
                    const res = await apiClient.request(`/api/v1/recommendations/analytics/comparison?${queryParams.toString()}`);
                    this.renderComparison(res.data, contentEl);
                    break;
                }
                default:
                    this.loadOverview();
            }
        } catch (err) {
            contentEl.innerHTML = `<div class="rec-error-alert">${this.escapeHtml(err.message || 'Failed to load recommendation analytics')}</div>`;
        }
    }

    renderOverview(data, el) {
        if (!data) return;
        el.innerHTML = `
            <div class="rec-kpi-grid">
                <div class="rec-kpi-card">
                    <span class="rec-kpi-label">Total Impressions</span>
                    <span class="rec-kpi-value">${data.totalImpressions.toLocaleString()}</span>
                    <span class="rec-kpi-sub">${data.uniqueUsersExposed.toLocaleString()} unique users exposed</span>
                </div>
                <div class="rec-kpi-card">
                    <span class="rec-kpi-label">Click-Through Rate (CTR)</span>
                    <span class="rec-kpi-value">${data.clickThroughRate.toFixed(1)}%</span>
                    <span class="rec-kpi-sub">Attributed clicks / impressions</span>
                </div>
                <div class="rec-kpi-card">
                    <span class="rec-kpi-label">Job Save Rate</span>
                    <span class="rec-kpi-value">${data.saveRate.toFixed(1)}%</span>
                    <span class="rec-kpi-sub">Bookmarked recommendations</span>
                </div>
                <div class="rec-kpi-card">
                    <span class="rec-kpi-label">Application Rate</span>
                    <span class="rec-kpi-value">${data.applicationRate.toFixed(1)}%</span>
                    <span class="rec-kpi-sub">Attributed completed applications</span>
                </div>
            </div>

            <div class="rec-section-card">
                <h3 class="rec-section-title">Statistical Confidence & Sample Validity</h3>
                <div class="rec-status-badge status-${(data.sampleStatus || 'SUFFICIENT').toLowerCase()}">
                    Status: ${data.sampleStatus || 'SUFFICIENT'} (${data.sampleCount || 0} observations)
                </div>
                <p class="rec-disclaimer-note">${this.escapeHtml(data.limitationsNotice || '')}</p>
            </div>
        `;
    }

    renderQuality(data, el) {
        if (!data) return;
        el.innerHTML = `
            <div class="rec-kpi-grid">
                <div class="rec-kpi-card">
                    <span class="rec-kpi-label">NDCG@${data.evalK || 5}</span>
                    <span class="rec-kpi-value">${(data.ndcgAtK || 0.0).toFixed(2)}</span>
                    <span class="rec-kpi-sub">Normalized Discounted Gain</span>
                </div>
                <div class="rec-kpi-card">
                    <span class="rec-kpi-label">Mean Reciprocal Rank (MRR)</span>
                    <span class="rec-kpi-value">${(data.meanReciprocalRank || 0.0).toFixed(2)}</span>
                    <span class="rec-kpi-sub">1 / Rank of first relevant item</span>
                </div>
                <div class="rec-kpi-card">
                    <span class="rec-kpi-label">Precision@${data.evalK || 5}</span>
                    <span class="rec-kpi-value">${(data.precisionAtK || 0.0).toFixed(2)}</span>
                    <span class="rec-kpi-sub">Relevant items among top ${data.evalK || 5}</span>
                </div>
                <div class="rec-kpi-card">
                    <span class="rec-kpi-label">Catalog Coverage</span>
                    <span class="rec-kpi-value">${data.catalogCoverage.toFixed(1)}%</span>
                    <span class="rec-kpi-sub">${data.uniqueEntitiesRecommended} of ${data.totalActiveCatalogEntities} active entities</span>
                </div>
            </div>

            <div class="rec-section-card">
                <h3 class="rec-section-title">Relevance Grading Rubric</h3>
                <p class="rec-rubric-text"><code>${this.escapeHtml(data.relevanceGradingRubric || '')}</code></p>
                <p class="rec-disclaimer-note">${this.escapeHtml(data.methodologyNotes || '')}</p>
            </div>
        `;
    }

    renderEngagement(data, el) {
        if (!data) return;
        el.innerHTML = `
            <div class="rec-kpi-grid">
                <div class="rec-kpi-card">
                    <span class="rec-kpi-label">Total Clicks</span>
                    <span class="rec-kpi-value">${data.totalClicks.toLocaleString()}</span>
                    <span class="rec-kpi-sub">${data.clickThroughRate.toFixed(1)}% CTR</span>
                </div>
                <div class="rec-kpi-card">
                    <span class="rec-kpi-label">Saves / Bookmarks</span>
                    <span class="rec-kpi-value">${data.totalSaves.toLocaleString()}</span>
                    <span class="rec-kpi-sub">${data.saveRate.toFixed(1)}% Save Rate</span>
                </div>
                <div class="rec-kpi-card">
                    <span class="rec-kpi-label">Applications Completed</span>
                    <span class="rec-kpi-value">${data.totalApplicationsCompleted.toLocaleString()}</span>
                    <span class="rec-kpi-sub">${data.applicationCompletionRate.toFixed(1)}% from clicks</span>
                </div>
                <div class="rec-kpi-card">
                    <span class="rec-kpi-label">Dismissal Rate</span>
                    <span class="rec-kpi-value">${data.dismissalRate.toFixed(1)}%</span>
                    <span class="rec-kpi-sub">${data.totalDismissals.toLocaleString()} dismissals</span>
                </div>
            </div>

            <div class="rec-section-card">
                <h3 class="rec-section-title">Attribution Window & Rules</h3>
                <p class="rec-disclaimer-note">${this.escapeHtml(data.attributionModelNote || '')}</p>
            </div>
        `;
    }

    renderPerformance(data, el) {
        if (!data) return;
        el.innerHTML = `
            <div class="rec-kpi-grid">
                <div class="rec-kpi-card">
                    <span class="rec-kpi-label">Avg API Latency</span>
                    <span class="rec-kpi-value">${data.avgLatencyMs.toFixed(1)} ms</span>
                    <span class="rec-kpi-sub">P50: ${data.p50LatencyMs.toFixed(0)}ms | P95: ${data.p95LatencyMs.toFixed(0)}ms</span>
                </div>
                <div class="rec-kpi-card">
                    <span class="rec-kpi-label">Cache Hit Rate</span>
                    <span class="rec-kpi-value">${data.cacheHitRate.toFixed(1)}%</span>
                    <span class="rec-kpi-sub">${data.cacheHits.toLocaleString()} hits / ${data.cacheMisses.toLocaleString()} misses</span>
                </div>
                <div class="rec-kpi-card">
                    <span class="rec-kpi-label">Error Rate</span>
                    <span class="rec-kpi-value">${data.errorRate.toFixed(2)}%</span>
                    <span class="rec-kpi-sub">${data.totalErrors} errors</span>
                </div>
                <div class="rec-kpi-card">
                    <span class="rec-kpi-label">System Health</span>
                    <span class="rec-kpi-value status-healthy">${data.healthStatus || 'HEALTHY'}</span>
                    <span class="rec-kpi-sub">${data.totalApiRequests.toLocaleString()} evaluated requests</span>
                </div>
            </div>
        `;
    }

    renderComparison(data, el) {
        if (!data) return;
        el.innerHTML = `
            <div class="rec-comparison-box">
                <div class="rec-version-header">
                    <span class="badge-version baseline">${this.escapeHtml(data.baselineVersion)} (Baseline)</span>
                    <span class="vs-text">vs</span>
                    <span class="badge-version candidate">${this.escapeHtml(data.candidateVersion)} (Candidate)</span>
                </div>
                <table class="rec-comparison-table">
                    <thead>
                        <tr>
                            <th>Metric</th>
                            <th>Baseline (${data.baselineVersion})</th>
                            <th>Candidate (${data.candidateVersion})</th>
                            <th>Delta %</th>
                        </tr>
                    </thead>
                    <tbody>
                        <tr>
                            <td>Click-Through Rate (CTR)</td>
                            <td>${data.baselineCtr.toFixed(1)}%</td>
                            <td>${data.candidateCtr.toFixed(1)}%</td>
                            <td class="${data.ctrDeltaPercentage >= 0 ? 'pos' : 'neg'}">${data.ctrDeltaPercentage >= 0 ? '+' : ''}${data.ctrDeltaPercentage.toFixed(1)}%</td>
                        </tr>
                        <tr>
                            <td>Precision@5</td>
                            <td>${data.baselinePrecisionAtK.toFixed(2)}</td>
                            <td>${data.candidatePrecisionAtK.toFixed(2)}</td>
                            <td class="${data.precisionDeltaPercentage >= 0 ? 'pos' : 'neg'}">${data.precisionDeltaPercentage >= 0 ? '+' : ''}${data.precisionDeltaPercentage.toFixed(1)}%</td>
                        </tr>
                        <tr>
                            <td>NDCG@5</td>
                            <td>${data.baselineNdcgAtK.toFixed(2)}</td>
                            <td>${data.candidateNdcgAtK.toFixed(2)}</td>
                            <td class="${data.ndcgDeltaPercentage >= 0 ? 'pos' : 'neg'}">${data.ndcgDeltaPercentage >= 0 ? '+' : ''}${data.ndcgDeltaPercentage.toFixed(1)}%</td>
                        </tr>
                        <tr>
                            <td>Mean Reciprocal Rank (MRR)</td>
                            <td>${data.baselineMrr.toFixed(2)}</td>
                            <td>${data.candidateMrr.toFixed(2)}</td>
                            <td class="${data.mrrDeltaPercentage >= 0 ? 'pos' : 'neg'}">${data.mrrDeltaPercentage >= 0 ? '+' : ''}${data.mrrDeltaPercentage.toFixed(1)}%</td>
                        </tr>
                    </tbody>
                </table>
                <p class="rec-disclaimer-note">${this.escapeHtml(data.experimentalNotice || '')}</p>
            </div>
        `;
    }

    loadOverview() {
        this.switchTab('overview');
    }

    escapeHtml(str) {
        if (!str) return '';
        const d = document.createElement('div');
        d.textContent = str;
        return d.innerHTML;
    }
}
