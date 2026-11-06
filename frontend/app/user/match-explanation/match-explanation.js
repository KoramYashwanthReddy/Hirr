/**
 * HirrApp Resume Intelligence Module 18 — Explainable Match Scoring Controller
 */

import { MatchExplanationApi } from './match-explanation.api.js';

let currentJobId = null;
let cachedResult = null;
let currentFilter = 'ALL';

if (typeof document !== 'undefined') {
    document.addEventListener('DOMContentLoaded', () => {
        initMatchExplanationPage();
    });
}

export async function initMatchExplanationPage() {
    setupEventListeners();
    resolveJobIdFromUrl();
    if (currentJobId) {
        await loadMatchExplanation(currentJobId);
    } else {
        showError('No Job ID specified in URL query parameters.');
    }
}

function resolveJobIdFromUrl() {
    try {
        if (typeof window !== 'undefined' && window.location) {
            const params = new URLSearchParams(window.location.search);
            currentJobId = params.get('jobId') || params.get('id');
            const jobLink = document.getElementById('breadcrumb-job-link');
            const backBtn = document.getElementById('btn-back-to-job');
            if (currentJobId) {
                if (jobLink) jobLink.href = `/app/user/job-detail/job-detail.html?id=${currentJobId}`;
                if (backBtn) backBtn.href = `/app/user/job-detail/job-detail.html?id=${currentJobId}`;
            }
        }
    } catch (_) {}
}

function setupEventListeners() {
    const btnRecompute = document.getElementById('btn-recompute-match');
    if (btnRecompute) {
        btnRecompute.addEventListener('click', async () => {
            if (!currentJobId) return;
            btnRecompute.disabled = true;
            btnRecompute.textContent = 'Recomputing...';
            try {
                const refreshed = await MatchExplanationApi.recomputeMatch(currentJobId);
                if (refreshed) {
                    renderMatchResult(refreshed);
                }
            } catch (err) {
                showError('Failed to recompute match: ' + err.message);
            } finally {
                btnRecompute.disabled = false;
                btnRecompute.innerHTML = '<span class="btn-icon">&#128257;</span> Recompute Match';
            }
        });
    }

    const filterSelect = document.getElementById('filter-requirement-status');
    if (filterSelect) {
        filterSelect.addEventListener('change', (e) => {
            currentFilter = e.target.value;
            renderFilteredRequirements();
        });
    }
}

export async function loadMatchExplanation(jobId) {
    try {
        // Load job context and match explanation in parallel
        const [matchResult, jobDetail] = await Promise.all([
            MatchExplanationApi.getExplainableMatch(jobId),
            MatchExplanationApi.getJobDetail(jobId).catch(() => null)
        ]);

        if (jobDetail && jobDetail.title) {
            const titleEl = document.getElementById('page-job-title');
            const compEl = document.getElementById('page-job-company');
            if (titleEl) titleEl.textContent = `Match Breakdown: ${jobDetail.title}`;
            if (compEl) compEl.textContent = `${jobDetail.company || 'Employer'} • ${jobDetail.location || 'Location'}`;
        }

        if (matchResult) {
            cachedResult = matchResult;
            renderMatchResult(matchResult);
        }
    } catch (err) {
        console.error('Failed to load explainable match:', err);
        showError(err.message || 'Failed to evaluate match explanation.');
    }
}

export function renderMatchResult(result) {
    // 1. Hero Score
    const scoreVal = document.getElementById('hero-score-val');
    if (scoreVal) scoreVal.textContent = `${Math.round(result.score || 0)}%`;

    // 2. Compatibility Level Badge
    const levelBadge = document.getElementById('hero-level-badge');
    if (levelBadge) {
        const level = (result.compatibilityLevel || '').replace('_', ' ');
        levelBadge.textContent = level;
        levelBadge.className = 'level-badge ' + getLevelClass(result.compatibilityLevel);
    }

    // 3. Rule Version
    const versionBadge = document.getElementById('hero-rule-version');
    if (versionBadge && result.scoringRuleVersion) {
        versionBadge.textContent = `Rule ${result.scoringRuleVersion}`;
    }

    // 4. Data Completeness & Provisional
    const compBadge = document.getElementById('hero-completeness-badge');
    if (compBadge && result.dataCompleteness) {
        compBadge.textContent = result.dataCompleteness.replace('_', ' ');
        compBadge.className = result.dataCompleteness === 'COMPLETE' ? 'completeness-badge badge-complete' : 'completeness-badge badge-provisional';
    }

    const provBadge = document.getElementById('hero-provisional-badge');
    if (provBadge) {
        if (result.isProvisional) {
            provBadge.classList.remove('d-none');
        } else {
            provBadge.classList.add('d-none');
        }
    }

    // 5. Summary Text
    const summaryText = document.getElementById('hero-summary-text');
    if (summaryText && result.summaryExplanation) {
        summaryText.textContent = result.summaryExplanation;
    }

    const interpretationText = document.getElementById('hero-interpretation-text');
    if (interpretationText && result.scoreInterpretation) {
        interpretationText.textContent = result.scoreInterpretation;
    }

    // 6. Warnings
    renderWarnings(result.warnings || []);

    // 7. Dimensions Breakdown
    renderDimensions(result.dimensions || []);

    // 8. Requirements Breakdown Table
    renderFilteredRequirements();

    // 9. Strengths & Gaps
    renderInsights(result.keyStrengths || [], result.gapsToAddress || []);
}

function renderWarnings(warnings) {
    const container = document.getElementById('match-warnings-container');
    if (!container) return;

    if (!warnings || warnings.length === 0) {
        container.innerHTML = '';
        container.classList.add('d-none');
        return;
    }

    container.classList.remove('d-none');
    container.innerHTML = warnings.map(w => `
        <div class="warning-card">
            <span class="warning-icon">&#9888;</span>
            <span>${escapeHtml(w)}</span>
        </div>
    `).join('');
}

export function renderDimensions(dimensions) {
    const grid = document.getElementById('dimensions-grid');
    if (!grid) return;

    if (!dimensions || dimensions.length === 0) {
        grid.innerHTML = '<div class="text-muted">No dimension breakdown available.</div>';
        return;
    }

    grid.innerHTML = dimensions.map(d => {
        const pct = d.applicableWeight > 0 ? Math.min(100, Math.round((d.earnedWeight / d.applicableWeight) * 100)) : 100;
        return `
            <div class="dimension-card">
                <div class="dimension-header">
                    <span class="dimension-title">${escapeHtml(d.displayLabel || d.dimensionKey)}</span>
                    <span class="dimension-score-pill">${d.earnedWeight} / ${d.applicableWeight} pts</span>
                </div>
                <div class="dimension-bar-track" role="progressbar" aria-valuenow="${pct}" aria-valuemin="0" aria-valuemax="100">
                    <div class="dimension-bar-fill" style="width: ${pct}%;"></div>
                </div>
                <div class="dimension-desc">${escapeHtml(d.explanation || '')}</div>
            </div>
        `;
    }).join('');
}

function renderFilteredRequirements() {
    const tbody = document.getElementById('requirements-tbody');
    if (!tbody || !cachedResult) return;

    let items = cachedResult.requirements || [];
    if (currentFilter !== 'ALL') {
        items = items.filter(r => r.status === currentFilter);
    }

    if (items.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" class="text-center py-4 text-muted">No requirements found for filter "${escapeHtml(currentFilter)}".</td></tr>`;
        return;
    }

    tbody.innerHTML = items.map(r => `
        <tr>
            <td><strong>${escapeHtml((r.category || '').replace('_', ' '))}</strong></td>
            <td><code>${escapeHtml(r.canonicalName || r.originalLabel || '--')}</code></td>
            <td><span class="status-pill status-${(r.status || '').toLowerCase()}">${escapeHtml((r.status || '').replace('_', ' '))}</span></td>
            <td><strong>${r.earnedContribution ?? 0}</strong> / ${r.applicableWeight ?? 0}</td>
            <td>
                ${r.candidateEvidence ? `<div><strong>${escapeHtml(r.candidateEvidence)}</strong></div>` : '<span class="text-muted">Not evidenced in profile</span>'}
                <small class="text-muted">Source: ${escapeHtml(r.evidenceSource || 'UNSTATED')}</small>
            </td>
            <td><span class="badge">${escapeHtml(r.confidenceLevel || 'UNVERIFIED')}</span></td>
            <td><small>${escapeHtml(r.rationale || '--')}</small></td>
        </tr>
    `).join('');
}

function renderInsights(strengths, gaps) {
    const sList = document.getElementById('strengths-list');
    if (sList) {
        if (!strengths || strengths.length === 0) {
            sList.innerHTML = '<li class="text-muted">No direct strengths identified yet. Add confirmed skills to your profile.</li>';
        } else {
            sList.innerHTML = strengths.map(s => `<li>${escapeHtml(s)}</li>`).join('');
        }
    }

    const gList = document.getElementById('gaps-list');
    if (gList) {
        if (!gaps || gaps.length === 0) {
            gList.innerHTML = '<li class="text-muted">All evaluated requirements are addressed or optional!</li>';
        } else {
            gList.innerHTML = gaps.map(g => `<li>${escapeHtml(g)}</li>`).join('');
        }
    }
}

function getLevelClass(level) {
    switch (level) {
        case 'EXCELLENT_MATCH': return 'badge-excellent';
        case 'STRONG_MATCH': return 'badge-strong';
        case 'MODERATE_MATCH': return 'badge-moderate';
        case 'DEVELOPING_FIT':
        case 'INSUFFICIENT_DATA':
        default: return 'badge-developing';
    }
}

function showError(msg) {
    const box = document.getElementById('match-alert-box');
    if (box) {
        box.className = 'match-alert-box alert-danger';
        box.textContent = msg;
    }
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

