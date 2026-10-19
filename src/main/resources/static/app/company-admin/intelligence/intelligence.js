/**
 * HirrApp — Company Admin Hiring Intelligence & Recommendation Controller (Module 35)
 * Coordinates Unified Intelligence, Candidate Recommendations, Bottleneck Radar, and Pipeline Health.
 */

import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { initProfileMenu } from '../layout/profile-menu/profile-menu.js';
import { companyAdminIntelligenceApi } from './intelligence.api.js';

// Application State
const state = {
    loading: false,
    intelligence: null,
    analytics: null,
    requisitions: [],
    candidates: [],
    selectedJobId: '',
    selectedStage: null,
    searchQuery: '',
    minScore: 0,
    experienceLevel: '',
    page: 0,
    size: 6,
    totalPages: 1,
    savedCandidates: new Set(),
    dismissedCandidates: new Set(),
    dismissedActions: new Set()
};

// DOM Elements cache
const elements = {};

document.addEventListener('DOMContentLoaded', async () => {
    // 1. Initialize Company Admin Layout
    initSidebar();
    initTopbar();
    initProfileMenu();

    // 2. Cache DOM Elements
    cacheElements();

    // 3. Register Event Listeners
    setupEventListeners();

    // 4. Initial Load
    await loadInitialData();
});

function cacheElements() {
    elements.refreshBtn = document.getElementById('cai-refresh-btn');
    elements.jobFilterSelect = document.getElementById('cai-job-select');
    elements.searchCandidateInput = document.getElementById('cai-candidate-search');
    elements.scoreFilterSelect = document.getElementById('cai-score-select');
    elements.expFilterSelect = document.getElementById('cai-exp-select');

    // KPI Card Elements
    elements.kpiJobs = document.getElementById('cai-kpi-jobs');
    elements.kpiSupply = document.getElementById('cai-kpi-supply');
    elements.kpiFit = document.getElementById('cai-kpi-fit');
    elements.kpiBottlenecks = document.getElementById('cai-kpi-bottlenecks');

    // Containers
    elements.pipelineTrack = document.getElementById('cai-pipeline-track');
    elements.actionsList = document.getElementById('cai-actions-list');
    elements.bottlenecksList = document.getElementById('cai-bottlenecks-list');
    elements.candidateGrid = document.getElementById('cai-candidate-grid');
    elements.jobComparisonTbody = document.getElementById('cai-comparison-tbody');
    elements.paginationContainer = document.getElementById('cai-pagination');
    elements.toastContainer = document.getElementById('cai-toast-container');
}

function setupEventListeners() {
    elements.refreshBtn?.addEventListener('click', () => {
        showToast('Refreshing intelligence and candidate matches...', 'info');
        loadInitialData(true);
    });

    elements.jobFilterSelect?.addEventListener('change', (e) => {
        state.selectedJobId = e.target.value;
        state.page = 0;
        loadCandidates();
    });

    elements.scoreFilterSelect?.addEventListener('change', (e) => {
        state.minScore = Number(e.target.value) || 0;
        state.page = 0;
        loadCandidates();
    });

    elements.expFilterSelect?.addEventListener('change', (e) => {
        state.experienceLevel = e.target.value;
        state.page = 0;
        loadCandidates();
    });

    // Debounced search
    let searchTimeout;
    elements.searchCandidateInput?.addEventListener('input', (e) => {
        clearTimeout(searchTimeout);
        searchTimeout = setTimeout(() => {
            state.searchQuery = e.target.value.trim();
            state.page = 0;
            loadCandidates();
        }, 300);
    });
}

/**
 * Loads composite intelligence, requisition context, and candidate recommendations.
 */
async function loadInitialData(isRefresh = false) {
    state.loading = true;
    renderLoadingStates();

    try {
        const [intelData, reqContext] = await Promise.allSettled([
            companyAdminIntelligenceApi.getHiringIntelligence(),
            companyAdminIntelligenceApi.getRequisitionsContext()
        ]);

        if (intelData.status === 'fulfilled' && intelData.value) {
            state.intelligence = intelData.value;
            renderKpis(intelData.value);
            renderPipelineStageDistribution(intelData.value.pipelineDistribution || {});
            renderBottlenecks(intelData.value.operationalBottlenecks || []);
            renderHiringActions(intelData.value.prioritizedHiringActions || []);
            renderJobComparison(intelData.value.jobComparisons || []);
        } else {
            console.warn('[Intelligence UI] Failed or empty intelligence data:', intelData.reason);
            renderEmptyKpis();
        }

        if (reqContext.status === 'fulfilled' && reqContext.value?.activeJobs) {
            state.requisitions = reqContext.value.activeJobs;
            populateRequisitionDropdown(reqContext.value.activeJobs);
        }

        // Fetch candidate recommendations
        await loadCandidates();

    } catch (err) {
        console.error('[Intelligence UI] Error loading dashboard data:', err);
        showToast(err.message || 'Failed to load intelligence metrics', 'error');
    } finally {
        state.loading = false;
    }
}

/**
 * Loads recommended candidates with applied filters and pagination.
 */
async function loadCandidates() {
    if (!elements.candidateGrid) return;
    elements.candidateGrid.innerHTML = `
        <div class="cai-skeleton" style="height: 180px;"></div>
        <div class="cai-skeleton" style="height: 180px;"></div>
        <div class="cai-skeleton" style="height: 180px;"></div>
    `;

    try {
        const params = {
            jobId: state.selectedJobId || undefined,
            page: state.page,
            size: state.size,
            minScore: state.minScore > 0 ? state.minScore : undefined,
            experienceLevel: state.experienceLevel || undefined
        };

        const res = await companyAdminIntelligenceApi.getCandidateRecommendations(params);

        if (res && (res.content || res.recommendations || Array.isArray(res))) {
            const list = res.content || res.recommendations || res;
            state.candidates = list.filter(c => !state.dismissedCandidates.has(c.id));
            state.totalPages = res.totalPages || 1;
            renderCandidates(state.candidates);
            renderPagination();
        } else {
            // Fallback to top matches in intelligence payload if candidates endpoint has no custom records
            const fallbackMatches = (state.intelligence?.topCandidateMatches || [])
                .filter(c => !state.dismissedCandidates.has(c.id));
            state.candidates = fallbackMatches;
            state.totalPages = 1;
            renderCandidates(fallbackMatches);
            renderPagination();
        }
    } catch (err) {
        console.warn('[Intelligence UI] Candidate recommendation query error, using intelligence cache:', err);
        const fallback = (state.intelligence?.topCandidateMatches || [])
            .filter(c => !state.dismissedCandidates.has(c.id));
        renderCandidates(fallback);
    }
}

function renderLoadingStates() {
    if (elements.pipelineTrack) {
        elements.pipelineTrack.innerHTML = `
            <div class="cai-skeleton" style="height: 70px; flex: 1;"></div>
            <div class="cai-skeleton" style="height: 70px; flex: 1;"></div>
            <div class="cai-skeleton" style="height: 70px; flex: 1;"></div>
            <div class="cai-skeleton" style="height: 70px; flex: 1;"></div>
        `;
    }
    if (elements.actionsList) {
        elements.actionsList.innerHTML = `
            <div class="cai-skeleton" style="height: 60px; margin-bottom: 8px;"></div>
            <div class="cai-skeleton" style="height: 60px;"></div>
        `;
    }
    if (elements.bottlenecksList) {
        elements.bottlenecksList.innerHTML = `
            <div class="cai-skeleton" style="height: 50px; margin-bottom: 8px;"></div>
            <div class="cai-skeleton" style="height: 50px;"></div>
        `;
    }
}

function renderKpis(data) {
    if (elements.kpiJobs) {
        elements.kpiJobs.textContent = data.activeRequisitionsCount ?? 0;
    }
    if (elements.kpiSupply) {
        elements.kpiSupply.textContent = data.totalCandidatePoolCount ?? 0;
    }
    if (elements.kpiFit) {
        const fit = data.highFitMatchesPercentage ?? 0;
        elements.kpiFit.textContent = `${Math.round(fit)}%`;
    }
    if (elements.kpiBottlenecks) {
        const count = data.operationalBottlenecks?.length ?? 0;
        elements.kpiBottlenecks.textContent = count;
        elements.kpiBottlenecks.style.color = count > 0 ? 'var(--ca-orange-main)' : 'var(--ca-green-main)';
    }
}

function renderEmptyKpis() {
    if (elements.kpiJobs) elements.kpiJobs.textContent = '0';
    if (elements.kpiSupply) elements.kpiSupply.textContent = '0';
    if (elements.kpiFit) elements.kpiFit.textContent = '0%';
    if (elements.kpiBottlenecks) elements.kpiBottlenecks.textContent = '0';
}

function populateRequisitionDropdown(jobs) {
    if (!elements.jobFilterSelect) return;
    elements.jobFilterSelect.innerHTML = `<option value="">All Active Requisitions (${jobs.length})</option>`;
    jobs.forEach(job => {
        const opt = document.createElement('option');
        opt.value = job.id;
        opt.textContent = `${escapeHtml(job.title)} (${escapeHtml(job.department || 'General')})`;
        elements.jobFilterSelect.appendChild(opt);
    });
}

/**
 * Renders pipeline stage distribution cards with visual load bars.
 */
function renderPipelineStageDistribution(distribution) {
    if (!elements.pipelineTrack) return;
    const stages = Object.entries(distribution);

    if (stages.length === 0) {
        elements.pipelineTrack.innerHTML = `
            <div class="cai-state-box" style="padding: 24px;">
                <p class="cai-state-desc">No active applicants currently in the recruitment pipeline.</p>
            </div>
        `;
        return;
    }

    const maxCount = Math.max(...stages.map(([_, count]) => count), 1);

    elements.pipelineTrack.innerHTML = stages.map(([stageName, count]) => {
        const pct = Math.round((count / maxCount) * 100);
        const isActive = state.selectedStage === stageName;
        return `
            <div class="cai-stage-card ${isActive ? 'active' : ''}" data-stage="${escapeHtml(stageName)}">
                <div class="cai-stage-name">${escapeHtml(stageName)}</div>
                <div class="cai-stage-count">${count}</div>
                <div class="cai-stage-bar">
                    <div class="cai-stage-bar-fill" style="width: ${pct}%"></div>
                </div>
            </div>
        `;
    }).join('');

    elements.pipelineTrack.querySelectorAll('.cai-stage-card').forEach(card => {
        card.addEventListener('click', () => {
            const stage = card.getAttribute('data-stage');
            state.selectedStage = state.selectedStage === stage ? null : stage;
            renderPipelineStageDistribution(distribution);
            showToast(state.selectedStage ? `Filtered to stage: ${state.selectedStage}` : 'Cleared stage filter', 'info');
        });
    });
}

/**
 * Renders actionable hiring recommendations.
 */
function renderHiringActions(actions) {
    if (!elements.actionsList) return;
    const activeActions = actions.filter(a => !state.dismissedActions.has(a.id));

    if (activeActions.length === 0) {
        elements.actionsList.innerHTML = `
            <div class="cai-state-box" style="padding: 24px;">
                <svg class="cai-state-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/>
                    <polyline points="22 4 12 14.01 9 11.01"/>
                </svg>
                <h4 class="cai-state-title">All Caught Up!</h4>
                <p class="cai-state-desc">No outstanding recruitment actions require immediate intervention.</p>
            </div>
        `;
        return;
    }

    elements.actionsList.innerHTML = activeActions.map(action => {
        const priority = (action.priority || 'MEDIUM').toUpperCase();
        return `
            <div class="cai-action-item" id="action-item-${escapeHtml(action.id)}">
                <div class="cai-action-content">
                    <div class="cai-action-header">
                        <span class="cai-priority-badge cai-priority-${priority}">${priority}</span>
                        <span class="cai-action-title">${escapeHtml(action.title || action.actionType || 'Hiring Task')}</span>
                    </div>
                    <div class="cai-action-desc">${escapeHtml(action.description || action.recommendationReason || '')}</div>
                </div>
                <div class="cai-action-controls">
                    ${action.targetUrl ? `
                        <a href="${escapeHtml(action.targetUrl)}" class="cai-btn cai-btn-primary" style="padding: 6px 12px; font-size: 12px;">Take Action &rarr;</a>
                    ` : ''}
                    <button type="button" class="cai-btn cai-btn-secondary cai-dismiss-action-btn" data-id="${escapeHtml(action.id)}" style="padding: 6px 10px; font-size: 12px;" title="Dismiss recommendation">
                        ✕
                    </button>
                </div>
            </div>
        `;
    }).join('');

    elements.actionsList.querySelectorAll('.cai-dismiss-action-btn').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const id = e.currentTarget.getAttribute('data-id');
            state.dismissedActions.add(id);
            try {
                await companyAdminIntelligenceApi.dismissHiringAction(id);
            } catch (_) {}
            const item = document.getElementById(`action-item-${id}`);
            if (item) item.remove();
            showToast('Action recommendation dismissed', 'info');
        });
    });
}

/**
 * Renders operational bottleneck radar alerts.
 */
function renderBottlenecks(bottlenecks) {
    if (!elements.bottlenecksList) return;

    if (bottlenecks.length === 0) {
        elements.bottlenecksList.innerHTML = `
            <div class="cai-state-box" style="padding: 24px;">
                <svg class="cai-state-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <circle cx="12" cy="12" r="10"/>
                    <path d="M12 6v6l4 2"/>
                </svg>
                <h4 class="cai-state-title">Pipeline Running Smoothly</h4>
                <p class="cai-state-desc">Zero operational bottlenecks detected across active interview and screening stages.</p>
            </div>
        `;
        return;
    }

    elements.bottlenecksList.innerHTML = bottlenecks.map(b => {
        const isUrgent = b.severity === 'HIGH' || b.daysStagnant >= 5;
        return `
            <div class="cai-bottleneck-card ${isUrgent ? 'urgent' : ''}">
                <div class="cai-bottleneck-info">
                    <span class="cai-bottleneck-title">${escapeHtml(b.title || b.stage || 'Operational Delay')}</span>
                    <span class="cai-bottleneck-desc">${escapeHtml(b.message || b.description || 'Candidates pending stage transition.')}</span>
                </div>
                ${b.actionUrl ? `
                    <a href="${escapeHtml(b.actionUrl)}" class="cai-btn ${isUrgent ? 'cai-btn-primary' : 'cai-btn-secondary'}" style="padding: 6px 12px; font-size: 12px;">Review &rarr;</a>
                ` : ''}
            </div>
        `;
    }).join('');
}

/**
 * Renders candidates discovery cards with compatibility scores and match reasons.
 */
function renderCandidates(candidates) {
    if (!elements.candidateGrid) return;

    if (!candidates || candidates.length === 0) {
        elements.candidateGrid.innerHTML = `
            <div class="cai-state-box" style="grid-column: 1 / -1; padding: 40px;">
                <svg class="cai-state-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/>
                    <circle cx="9" cy="7" r="4"/>
                    <path d="M23 21v-2a4 4 0 0 0-3-3.87"/>
                    <path d="M16 3.13a4 4 0 0 1 0 7.75"/>
                </svg>
                <h4 class="cai-state-title">No Candidate Recommendations Found</h4>
                <p class="cai-state-desc">No candidates matched the selected criteria or requisition scope. Try adjusting your filters.</p>
            </div>
        `;
        return;
    }

    elements.candidateGrid.innerHTML = candidates.map(c => {
        const score = Math.round(c.compatibilityScore ?? c.score ?? 75);
        const scoreTierClass = getScoreTierClass(score);
        const name = c.candidateName || c.fullName || 'Candidate';
        const headline = c.headline || c.currentTitle || 'Software Professional';
        const initials = getInitials(name);
        const skills = c.matchedSkills || c.skills || [];
        const isSaved = state.savedCandidates.has(c.id);

        return `
            <div class="cai-candidate-card" id="candidate-card-${escapeHtml(c.id)}">
                <div class="cai-candidate-header">
                    <div class="cai-candidate-meta">
                        <div class="cai-candidate-avatar">${escapeHtml(initials)}</div>
                        <div>
                            <h4 class="cai-candidate-name">${escapeHtml(name)}</h4>
                            <div class="cai-candidate-headline">${escapeHtml(headline)}</div>
                        </div>
                    </div>
                    <div class="cai-score-pill">
                        <span class="cai-score-value ${scoreTierClass}">${score}%</span>
                        <span class="cai-score-label">Match</span>
                    </div>
                </div>

                ${c.matchReason ? `
                    <div class="cai-explain-box">
                        <p class="cai-explain-text">${escapeHtml(c.matchReason)}</p>
                    </div>
                ` : ''}

                <div class="cai-skills-list">
                    ${skills.slice(0, 4).map(s => `
                        <span class="cai-skill-tag matched">${escapeHtml(s)}</span>
                    `).join('')}
                    ${skills.length > 4 ? `
                        <span class="cai-skill-tag">+${skills.length - 4}</span>
                    ` : ''}
                </div>

                <div class="cai-candidate-actions">
                    <button type="button" class="cai-btn ${isSaved ? 'cai-btn-primary' : 'cai-btn-secondary'} cai-save-btn" data-id="${escapeHtml(c.id)}" style="flex: 1;">
                        ${isSaved ? '★ Shortlisted' : '☆ Shortlist'}
                    </button>
                    <a href="/app/company-admin/candidates/profile?id=${encodeURIComponent(c.candidateId || c.id)}" class="cai-btn cai-btn-secondary" style="padding: 8px 12px;" title="View Candidate Profile">
                        Profile &rarr;
                    </a>
                    <button type="button" class="cai-btn cai-btn-secondary cai-dismiss-candidate-btn" data-id="${escapeHtml(c.id)}" title="Dismiss candidate" style="padding: 8px 12px;">
                        ✕
                    </button>
                </div>
            </div>
        `;
    }).join('');

    // Attach Candidate Actions
    elements.candidateGrid.querySelectorAll('.cai-save-btn').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const id = e.currentTarget.getAttribute('data-id');
            const isCurrentlySaved = state.savedCandidates.has(id);
            try {
                if (isCurrentlySaved) {
                    await companyAdminIntelligenceApi.removeSavedCandidate(id);
                    state.savedCandidates.delete(id);
                    e.currentTarget.textContent = '☆ Shortlist';
                    e.currentTarget.className = 'cai-btn cai-btn-secondary cai-save-btn';
                    showToast('Candidate removed from shortlist', 'info');
                } else {
                    await companyAdminIntelligenceApi.saveCandidate(id);
                    state.savedCandidates.add(id);
                    e.currentTarget.textContent = '★ Shortlisted';
                    e.currentTarget.className = 'cai-btn cai-btn-primary cai-save-btn';
                    showToast('Candidate added to shortlist', 'success');
                }
            } catch (err) {
                showToast(err.message || 'Failed to update shortlist status', 'error');
            }
        });
    });

    elements.candidateGrid.querySelectorAll('.cai-dismiss-candidate-btn').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const id = e.currentTarget.getAttribute('data-id');
            state.dismissedCandidates.add(id);
            try {
                await companyAdminIntelligenceApi.dismissCandidate(id);
            } catch (_) {}
            const card = document.getElementById(`candidate-card-${id}`);
            if (card) card.remove();
            showToast('Candidate recommendation dismissed', 'info');
        });
    });
}

/**
 * Renders job comparison matrix table.
 */
function renderJobComparison(jobs) {
    if (!elements.jobComparisonTbody) return;

    if (jobs.length === 0) {
        elements.jobComparisonTbody.innerHTML = `
            <tr>
                <td colspan="5" style="text-align: center; color: var(--ca-text-muted); padding: 24px;">
                    No comparative job opening analytics available.
                </td>
            </tr>
        `;
        return;
    }

    elements.jobComparisonTbody.innerHTML = jobs.map(job => `
        <tr>
            <td>
                <strong>${escapeHtml(job.jobTitle || 'Requisition')}</strong>
                <div style="font-size: 11px; color: var(--ca-text-muted);">${escapeHtml(job.department || 'Engineering')}</div>
            </td>
            <td>${job.activeCandidatesCount ?? 0}</td>
            <td>
                <span style="font-weight: 700; color: var(--ca-blue-primary);">
                    ${Math.round(job.averageMatchScore ?? 0)}%
                </span>
            </td>
            <td>
                <span class="cai-kpi-badge" style="background: var(--ca-green-light); color: var(--ca-green-main);">
                    ${escapeHtml(job.hiringVelocity || 'Healthy')}
                </span>
            </td>
            <td>
                <a href="/app/company-admin/jobs/detail?id=${encodeURIComponent(job.jobId || '')}" class="cai-btn cai-btn-secondary" style="padding: 4px 10px; font-size: 12px;">
                    View &rarr;
                </a>
            </td>
        </tr>
    `).join('');
}

function renderPagination() {
    if (!elements.paginationContainer) return;
    if (state.totalPages <= 1) {
        elements.paginationContainer.innerHTML = '';
        return;
    }

    elements.paginationContainer.innerHTML = `
        <div style="display: flex; justify-content: center; align-items: center; gap: 8px; margin-top: 20px;">
            <button type="button" class="cai-btn cai-btn-secondary" id="cai-prev-page" ${state.page === 0 ? 'disabled' : ''}>
                &larr; Previous
            </button>
            <span style="font-size: 13px; color: var(--ca-text-muted);">
                Page ${state.page + 1} of ${state.totalPages}
            </span>
            <button type="button" class="cai-btn cai-btn-secondary" id="cai-next-page" ${state.page >= state.totalPages - 1 ? 'disabled' : ''}>
                Next &rarr;
            </button>
        </div>
    `;

    document.getElementById('cai-prev-page')?.addEventListener('click', () => {
        if (state.page > 0) {
            state.page--;
            loadCandidates();
        }
    });

    document.getElementById('cai-next-page')?.addEventListener('click', () => {
        if (state.page < state.totalPages - 1) {
            state.page++;
            loadCandidates();
        }
    });
}

function getScoreTierClass(score) {
    if (score >= 80) return 'cai-score-tier-high';
    if (score >= 65) return 'cai-score-tier-med';
    return 'cai-score-tier-low';
}

function getInitials(name) {
    if (!name) return 'CA';
    const parts = name.trim().split(/\s+/);
    if (parts.length === 1) return parts[0].substring(0, 2).toUpperCase();
    return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}

function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function showToast(message, type = 'info') {
    if (!elements.toastContainer) return;
    const toast = document.createElement('div');
    toast.className = `cai-toast ${type}`;
    toast.textContent = message;
    elements.toastContainer.appendChild(toast);

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transition = 'opacity 0.25s ease';
        setTimeout(() => toast.remove(), 250);
    }, 3500);
}
