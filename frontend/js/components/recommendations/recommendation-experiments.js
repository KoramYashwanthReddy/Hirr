import { apiClient } from '/js/core/api-client.js';

/**
 * Module 25: Recommendation Experiments, A/B Testing & Ranking Optimization UI Component.
 * Allows administrators and engineers to manage experiment lifecycles, configure variants,
 * inspect deterministic traffic allocations, evaluate statistical lift (p-value, z-score, CI),
 * and trigger emergency rollbacks safely.
 */
export class RecommendationExperimentManager {
    constructor(containerId = 'rec-experiments-root') {
        this.container = null;
        this.containerId = containerId;
        this.activeFilterStatus = '';
        this.activeFilterCategory = '';
        this.experiments = [];
        this.selectedExperiment = null;
    }

    init() {
        if (typeof document === 'undefined') return;
        this.container = document.getElementById(this.containerId);
        if (!this.container) return;
        this.renderShell();
        this.loadExperiments();
    }

    renderShell() {
        this.container.innerHTML = `
            <div class="rec-exp-shell">
                <header class="rec-exp-header">
                    <div>
                        <h2 class="rec-exp-title">Recommendation Experiments & A/B Testing</h2>
                        <p class="rec-exp-subtitle">Scientific evaluation of ranking models, deterministic variant allocation, guardrails, and statistical lift.</p>
                    </div>
                    <div class="rec-exp-controls">
                        <select id="rec-exp-filter-status" class="rec-select">
                            <option value="">All Statuses</option>
                            <option value="RUNNING">Running</option>
                            <option value="READY">Ready</option>
                            <option value="DRAFT">Draft</option>
                            <option value="PAUSED">Paused</option>
                            <option value="COMPLETED">Completed</option>
                            <option value="CANCELLED">Cancelled</option>
                        </select>
                        <select id="rec-exp-filter-category" class="rec-select">
                            <option value="">All Categories</option>
                            <option value="JOBS">Jobs</option>
                            <option value="CANDIDATES">Candidates</option>
                            <option value="COMPANIES">Companies</option>
                            <option value="PEOPLE">People</option>
                            <option value="HIRING_ACTIONS">Hiring Actions</option>
                        </select>
                        <button type="button" id="rec-exp-btn-refresh" class="rec-btn-refresh">Refresh</button>
                        <button type="button" id="rec-exp-btn-create" class="rec-btn-create">+ New Experiment</button>
                    </div>
                </header>

                <div class="rec-exp-main-layout">
                    <div class="rec-exp-list-panel">
                        <div class="rec-exp-list-header">
                            <span>Experiments</span>
                            <span id="rec-exp-count-badge" class="rec-badge-count">0</span>
                        </div>
                        <div id="rec-exp-list-content" class="rec-exp-items-container">
                            <div class="rec-loading-spinner">Loading experiments...</div>
                        </div>
                    </div>

                    <div class="rec-exp-detail-panel">
                        <div id="rec-exp-detail-content" class="rec-exp-detail-container">
                            <div class="rec-empty-state">Select an experiment on the left to inspect configuration, metrics, and statistical evaluation.</div>
                        </div>
                    </div>
                </div>

                <!-- Create Experiment Modal -->
                <div id="rec-exp-modal-create" class="rec-exp-modal" style="display: none;">
                    <div class="rec-exp-modal-content">
                        <div class="rec-exp-modal-header">
                            <h3>Create Recommendation Experiment</h3>
                            <button type="button" id="rec-exp-modal-close" class="rec-btn-close">&times;</button>
                        </div>
                        <form id="rec-exp-form-create" class="rec-exp-form">
                            <div class="rec-form-row">
                                <label for="form-exp-key">Experiment Key (Unique)</label>
                                <input type="text" id="form-exp-key" required placeholder="e.g. EXP-JOB-WEIGHTS-2026" />
                            </div>
                            <div class="rec-form-row">
                                <label for="form-exp-name">Name</label>
                                <input type="text" id="form-exp-name" required placeholder="e.g. Job Recommendation Freshness Weight Test" />
                            </div>
                            <div class="rec-form-row">
                                <label for="form-exp-category">Recommendation Category</label>
                                <select id="form-exp-category" required>
                                    <option value="JOBS">Jobs</option>
                                    <option value="CANDIDATES">Candidates</option>
                                    <option value="COMPANIES">Companies</option>
                                    <option value="PEOPLE">People</option>
                                    <option value="HIRING_ACTIONS">Hiring Actions</option>
                                </select>
                            </div>
                            <div class="rec-form-row">
                                <label for="form-exp-metric">Primary Evaluation Metric</label>
                                <select id="form-exp-metric" required>
                                    <option value="CLICK_THROUGH_RATE">Click-Through Rate (CTR)</option>
                                    <option value="APPLICATION_RATE">Application Rate</option>
                                    <option value="SAVE_RATE">Save Rate</option>
                                    <option value="DISMISSAL_RATE">Dismissal Rate</option>
                                    <option value="NDCG_AT_K">NDCG@K</option>
                                </select>
                            </div>
                            <div class="rec-form-row">
                                <label for="form-exp-hypothesis">Hypothesis</label>
                                <textarea id="form-exp-hypothesis" rows="2" placeholder="Increasing freshness weight from 0.15 to 0.35 will increase CTR by 8% without increasing dismissal rate."></textarea>
                            </div>
                            <div class="rec-form-row-dual">
                                <div>
                                    <label for="form-exp-min-sample">Min Sample Size (per variant)</label>
                                    <input type="number" id="form-exp-min-sample" value="100" min="20" />
                                </div>
                                <div>
                                    <label for="form-exp-confidence">Confidence Threshold</label>
                                    <input type="number" id="form-exp-confidence" value="0.95" step="0.01" min="0.80" max="0.99" />
                                </div>
                            </div>
                            <div class="rec-form-variants-header">
                                <h4>Variants (Total Allocation Must = 100%)</h4>
                            </div>
                            <div class="rec-variant-row">
                                <strong>Control (Baseline):</strong>
                                <input type="text" id="form-ctrl-name" value="Baseline Control" placeholder="Control Name" required />
                                <input type="number" id="form-ctrl-alloc" value="50" min="1" max="99" required /> %
                            </div>
                            <div class="rec-variant-row">
                                <strong>Variant A (Treatment):</strong>
                                <input type="text" id="form-v1-name" value="Treatment A" placeholder="Treatment Name" required />
                                <input type="number" id="form-v1-alloc" value="50" min="1" max="99" required /> %
                            </div>
                            <div class="rec-modal-actions">
                                <button type="button" id="rec-exp-btn-cancel-create" class="rec-btn-secondary">Cancel</button>
                                <button type="submit" class="rec-btn-primary">Create Draft Experiment</button>
                            </div>
                        </form>
                    </div>
                </div>
            </div>
        `;

        this.bindEvents();
    }

    bindEvents() {
        const refreshBtn = document.getElementById('rec-exp-btn-refresh');
        if (refreshBtn) refreshBtn.addEventListener('click', () => this.loadExperiments());

        const statusSelect = document.getElementById('rec-exp-filter-status');
        if (statusSelect) {
            statusSelect.addEventListener('change', (e) => {
                this.activeFilterStatus = e.target.value;
                this.loadExperiments();
            });
        }

        const categorySelect = document.getElementById('rec-exp-filter-category');
        if (categorySelect) {
            categorySelect.addEventListener('change', (e) => {
                this.activeFilterCategory = e.target.value;
                this.loadExperiments();
            });
        }

        const createBtn = document.getElementById('rec-exp-btn-create');
        const modal = document.getElementById('rec-exp-modal-create');
        const closeBtn = document.getElementById('rec-exp-modal-close');
        const cancelBtn = document.getElementById('rec-exp-btn-cancel-create');

        if (createBtn && modal) {
            createBtn.addEventListener('click', () => { modal.style.display = 'flex'; });
        }
        if (closeBtn && modal) {
            closeBtn.addEventListener('click', () => { modal.style.display = 'none'; });
        }
        if (cancelBtn && modal) {
            cancelBtn.addEventListener('click', () => { modal.style.display = 'none'; });
        }

        const form = document.getElementById('rec-exp-form-create');
        if (form) {
            form.addEventListener('submit', (e) => this.handleCreateExperiment(e));
        }
    }

    async loadExperiments() {
        const listContainer = document.getElementById('rec-exp-list-content');
        if (!listContainer) return;
        listContainer.innerHTML = `<div class="rec-loading-spinner">Loading experiments...</div>`;

        try {
            let url = `/api/v1/recommendations/experiments?page=0&size=50`;
            if (this.activeFilterStatus) url += `&status=${this.activeFilterStatus}`;
            if (this.activeFilterCategory) url += `&category=${this.activeFilterCategory}`;

            const response = await apiClient.get(url);
            const data = response?.data?.content || response?.content || [];
            this.experiments = data;

            const badge = document.getElementById('rec-exp-count-badge');
            if (badge) badge.innerText = data.length;

            if (data.length === 0) {
                listContainer.innerHTML = `<div class="rec-empty-state">No experiments found. Create one to begin A/B testing.</div>`;
                return;
            }

            listContainer.innerHTML = data.map(exp => `
                <div class="rec-exp-card ${this.selectedExperiment?.id === exp.id ? 'active' : ''}" data-exp-id="${exp.id}">
                    <div class="rec-exp-card-header">
                        <span class="rec-exp-card-key">${this.escapeHtml(exp.experimentKey)}</span>
                        <span class="rec-status-badge status-${exp.status?.toLowerCase()}">${exp.status}</span>
                    </div>
                    <div class="rec-exp-card-name">${this.escapeHtml(exp.name)}</div>
                    <div class="rec-exp-card-meta">
                        <span>${exp.category || 'ALL'}</span> &bull;
                        <span>${exp.primaryMetric}</span> &bull;
                        <span>${exp.variants?.length || 0} Variants</span>
                    </div>
                </div>
            `).join('');

            listContainer.querySelectorAll('.rec-exp-card').forEach(card => {
                card.addEventListener('click', () => {
                    const id = Number(card.getAttribute('data-exp-id'));
                    const exp = this.experiments.find(e => e.id === id);
                    if (exp) this.selectExperiment(exp);
                });
            });

            // Automatically select first or preserve selection
            if (this.selectedExperiment) {
                const refreshed = this.experiments.find(e => e.id === this.selectedExperiment.id);
                if (refreshed) this.selectExperiment(refreshed);
            } else if (this.experiments.length > 0) {
                this.selectExperiment(this.experiments[0]);
            }
        } catch (error) {
            listContainer.innerHTML = `<div class="rec-error-state">Failed to load experiments: ${this.escapeHtml(error.message || 'Unknown error')}</div>`;
        }
    }

    async selectExperiment(exp) {
        this.selectedExperiment = exp;
        document.querySelectorAll('.rec-exp-card').forEach(c => {
            c.classList.toggle('active', Number(c.getAttribute('data-exp-id')) === exp.id);
        });

        const detailContainer = document.getElementById('rec-exp-detail-content');
        if (!detailContainer) return;
        detailContainer.innerHTML = `<div class="rec-loading-spinner">Evaluating experiment data...</div>`;

        try {
            // Load live statistical evaluation
            const evalResponse = await apiClient.get(`/api/v1/recommendations/experiments/${exp.id}/evaluation`);
            const evaluation = evalResponse?.data || null;

            this.renderExperimentDetail(exp, evaluation);
        } catch (error) {
            this.renderExperimentDetail(exp, null, error.message);
        }
    }

    renderExperimentDetail(exp, evaluation, evalError = null) {
        const detailContainer = document.getElementById('rec-exp-detail-content');
        if (!detailContainer) return;

        const isRunning = exp.status === 'RUNNING';
        const isDraft = exp.status === 'DRAFT';
        const isReady = exp.status === 'READY';
        const isPaused = exp.status === 'PAUSED';

        let actionButtons = '';
        if (isDraft) {
            actionButtons += `<button type="button" class="rec-btn-action" data-action="PREPARE">Prepare for Launch</button>`;
        }
        if (isReady || isPaused) {
            actionButtons += `<button type="button" class="rec-btn-action btn-activate" data-action="ACTIVATE">Activate Experiment</button>`;
        }
        if (isRunning) {
            actionButtons += `<button type="button" class="rec-btn-action btn-pause" data-action="PAUSE">Pause Experiment</button>`;
            actionButtons += `<button type="button" class="rec-btn-action btn-complete" data-action="COMPLETE">Complete Experiment</button>`;
            actionButtons += `<button type="button" class="rec-btn-action btn-rollback" data-action="ROLLBACK">Emergency Rollback</button>`;
        }

        const variantsHtml = (exp.variants || []).map(v => `
            <div class="rec-var-row">
                <div class="rec-var-info">
                    <span class="rec-var-name">${this.escapeHtml(v.name)}</span>
                    <span class="rec-var-badge ${v.isControl ? 'badge-ctrl' : 'badge-trt'}">${v.isControl ? 'CONTROL' : 'TREATMENT'}</span>
                </div>
                <div class="rec-var-alloc">${v.trafficAllocation}% Traffic</div>
                <div class="rec-var-strategy">${v.rankingStrategy || 'BALANCED'}</div>
            </div>
        `).join('');

        let evaluationHtml = '';
        if (evaluation) {
            const perfRows = (evaluation.variantPerformances || []).map(p => {
                const liftClass = p.relativeLiftPercent > 0 ? 'lift-pos' : (p.relativeLiftPercent < 0 ? 'lift-neg' : '');
                return `
                    <tr>
                        <td><strong>${this.escapeHtml(p.variantKey)}</strong> ${p.isControl ? '(Control)' : ''}</td>
                        <td>${p.exposureCount || 0}</td>
                        <td>${p.conversionCount || 0}</td>
                        <td><strong>${(p.conversionRate * 100).toFixed(2)}%</strong></td>
                        <td class="${liftClass}">${p.isControl ? '-' : (p.relativeLiftPercent > 0 ? '+' : '') + p.relativeLiftPercent + '%'}</td>
                        <td>${p.isControl ? '-' : p.pValue}</td>
                        <td>${p.isControl ? '-' : `[${p.confidenceIntervalLower}, ${p.confidenceIntervalUpper}]`}</td>
                        <td>${p.isControl ? '-' : (p.statisticallySignificant ? '<span class="rec-sig-yes">Significant</span>' : '<span class="rec-sig-no">Not Significant</span>')}</td>
                    </tr>
                `;
            }).join('');

            const gr = evaluation.guardrailReport;
            const guardrailHtml = gr ? `
                <div class="rec-guardrails-box ${gr.allGuardrailsPassed ? 'gr-pass' : 'gr-breach'}">
                    <div class="rec-gr-title">Guardrail Metrics: ${gr.allGuardrailsPassed ? 'ALL PASSED' : 'BREACH DETECTED'}</div>
                    <div class="rec-gr-items">
                        <span>P95 Latency: ${gr.observedP95LatencyMs}ms (<= ${gr.p95LatencyThresholdMs}ms)</span>
                        <span>Error Rate: ${(gr.observedErrorRate * 100).toFixed(2)}% (<= ${(gr.maxErrorRateThreshold * 100).toFixed(0)}%)</span>
                        <span>Dismissal Rate: ${(gr.observedDismissalRate * 100).toFixed(2)}% (<= ${(gr.maxDismissalRateThreshold * 100).toFixed(0)}%)</span>
                    </div>
                    ${gr.breachDetails ? `<div class="rec-gr-breach-text">${this.escapeHtml(gr.breachDetails)}</div>` : ''}
                </div>
            ` : '';

            evaluationHtml = `
                <div class="rec-eval-section">
                    <div class="rec-eval-header">
                        <h4>Statistical Performance & Attribution</h4>
                        <span class="rec-status-badge status-${evaluation.resultStatus?.toLowerCase()}">${evaluation.resultStatus}</span>
                    </div>
                    <div class="rec-eval-summary">${this.escapeHtml(evaluation.summaryRecommendation || '')}</div>
                    ${guardrailHtml}
                    <div class="rec-table-responsive">
                        <table class="rec-eval-table">
                            <thead>
                                <tr>
                                    <th>Variant</th>
                                    <th>Exposures</th>
                                    <th>Conversions</th>
                                    <th>Rate</th>
                                    <th>Relative Lift</th>
                                    <th>P-Value</th>
                                    <th>95% CI</th>
                                    <th>Status</th>
                                </tr>
                            </thead>
                            <tbody>${perfRows}</tbody>
                        </table>
                    </div>
                </div>
            `;
        } else if (evalError) {
            evaluationHtml = `<div class="rec-eval-section"><div class="rec-error-state">${this.escapeHtml(evalError)}</div></div>`;
        }

        detailContainer.innerHTML = `
            <div class="rec-detail-header">
                <div>
                    <span class="rec-exp-card-key">${this.escapeHtml(exp.experimentKey)}</span>
                    <h3 class="rec-detail-title">${this.escapeHtml(exp.name)}</h3>
                    <div class="rec-detail-meta">
                        <span>Status: <strong>${exp.status}</strong></span> &bull;
                        <span>Category: <strong>${exp.category || 'ALL'}</strong></span> &bull;
                        <span>Primary Metric: <strong>${exp.primaryMetric}</strong></span> &bull;
                        <span>Config Version: <strong>v${exp.configurationVersion}</strong></span>
                    </div>
                </div>
                <div class="rec-detail-actions">${actionButtons}</div>
            </div>

            <div class="rec-detail-body">
                <div class="rec-hypothesis-card">
                    <strong>Hypothesis:</strong> ${this.escapeHtml(exp.hypothesis || 'No hypothesis stated.')}
                </div>

                <div class="rec-variants-card">
                    <h4>Traffic Allocation & Variant Profiles</h4>
                    <div class="rec-variants-list">${variantsHtml}</div>
                </div>

                ${evaluationHtml}
            </div>
        `;

        detailContainer.querySelectorAll('.rec-btn-action').forEach(btn => {
            btn.addEventListener('click', () => {
                const action = btn.getAttribute('data-action');
                this.handleLifecycleAction(exp.id, action);
            });
        });
    }

    async handleLifecycleAction(expId, action) {
        if (action === 'ROLLBACK') {
            const reason = prompt('Please document the required reason for this emergency rollback:');
            if (!reason) return;
            try {
                await apiClient.post(`/api/v1/recommendations/experiments/${expId}/rollback`, {
                    reason,
                    details: 'Initiated from Admin experimentation dashboard'
                });
                alert('Emergency rollback successful. Ranking restored to baseline.');
                this.loadExperiments();
            } catch (err) {
                alert('Rollback failed: ' + (err.message || 'Unknown error'));
            }
            return;
        }

        const confirmMsg = `Are you sure you want to trigger '${action}' on this experiment?`;
        if (!confirm(confirmMsg)) return;

        try {
            await apiClient.post(`/api/v1/recommendations/experiments/${expId}/transition`, {
                action,
                reason: `Triggered via Admin UI (${action})`
            });
            this.loadExperiments();
        } catch (err) {
            alert(`Action failed: ${err.message || 'Unknown error'}`);
        }
    }

    async handleCreateExperiment(e) {
        e.preventDefault();
        const key = document.getElementById('form-exp-key')?.value?.trim();
        const name = document.getElementById('form-exp-name')?.value?.trim();
        const category = document.getElementById('form-exp-category')?.value;
        const metric = document.getElementById('form-exp-metric')?.value;
        const hypothesis = document.getElementById('form-exp-hypothesis')?.value?.trim();
        const minSample = Number(document.getElementById('form-exp-min-sample')?.value || 100);
        const confidence = Number(document.getElementById('form-exp-confidence')?.value || 0.95);

        const ctrlName = document.getElementById('form-ctrl-name')?.value?.trim();
        const ctrlAlloc = Number(document.getElementById('form-ctrl-alloc')?.value || 50);
        const v1Name = document.getElementById('form-v1-name')?.value?.trim();
        const v1Alloc = Number(document.getElementById('form-v1-alloc')?.value || 50);

        if (ctrlAlloc + v1Alloc !== 100) {
            alert(`Allocations must sum to exactly 100%. Current sum: ${ctrlAlloc + v1Alloc}%`);
            return;
        }

        const payload = {
            experimentKey: key,
            name,
            category,
            primaryMetric: metric,
            hypothesis,
            minSampleSize: minSample,
            confidenceThreshold: confidence,
            variants: [
                {
                    variantKey: 'CONTROL',
                    name: ctrlName,
                    isControl: true,
                    trafficAllocation: ctrlAlloc,
                    rankingStrategy: 'BALANCED'
                },
                {
                    variantKey: 'VARIANT_A',
                    name: v1Name,
                    isControl: false,
                    trafficAllocation: v1Alloc,
                    rankingStrategy: 'FRESHNESS_FIRST'
                }
            ]
        };

        try {
            await apiClient.post('/api/v1/recommendations/experiments', payload);
            const modal = document.getElementById('rec-exp-modal-create');
            if (modal) modal.style.display = 'none';
            alert('Experiment created successfully in DRAFT status.');
            this.loadExperiments();
        } catch (err) {
            alert('Creation failed: ' + (err.message || 'Unknown error'));
        }
    }

    escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }
}
