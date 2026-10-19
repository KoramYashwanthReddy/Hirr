import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { careerGrowthApi } from './career-growth.api.js';

let currentTargetRole = '';
let currentAnalysis = null;
let currentObjectives = [];

document.addEventListener('DOMContentLoaded', async () => {
    initTopbar();
    initFooter();

    setupRoleSelector();
    await loadInitialData();
});

async function loadInitialData() {
    await fetchAndRenderAnalysis(currentTargetRole);
    await fetchAndRenderObjectives();
    await fetchAndRenderProgress();
}

function setupRoleSelector() {
    const applyBtn = document.getElementById('cg-btn-apply-role');
    const input = document.getElementById('cg-custom-role-input');

    if (applyBtn && input) {
        applyBtn.addEventListener('click', () => {
            const val = input.value.trim();
            if (val) {
                currentTargetRole = val;
                fetchAndRenderAnalysis(currentTargetRole);
            }
        });

        input.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') {
                const val = input.value.trim();
                if (val) {
                    currentTargetRole = val;
                    fetchAndRenderAnalysis(currentTargetRole);
                }
            }
        });
    }
}

async function fetchAndRenderAnalysis(role = '') {
    renderLoadingState();
    try {
        const data = await careerGrowthApi.getSkillGapAnalysis(role);
        currentAnalysis = data;
        if (!data) {
            renderErrorState('Unable to load career analysis. Please try again.');
            return;
        }

        currentTargetRole = data.targetRole || role;
        renderTargetRoles(data.availableTargetRoles || [], currentTargetRole);
        renderCareerReadiness(data);
        renderSkillsTable(data.skills || []);
        renderRecommendedSkills(data.recommendedSkills || []);
    } catch (err) {
        console.error('[CareerGrowth] Analysis load error:', err);
        renderErrorState('A network or server error occurred while analyzing career skills.');
    }
}

function renderLoadingState() {
    const explanationEl = document.getElementById('cg-readiness-explanation');
    if (explanationEl) {
        explanationEl.textContent = 'Analyzing target career requirements and evaluating profile competencies...';
    }
}

function renderErrorState(msg) {
    const explanationEl = document.getElementById('cg-readiness-explanation');
    if (explanationEl) {
        explanationEl.textContent = msg;
    }
}

function renderTargetRoles(roles, activeRole) {
    const container = document.getElementById('cg-role-chips-container');
    if (!container) return;

    if (!roles || roles.length === 0) {
        roles = [activeRole || 'Java Backend Engineer'];
    }

    container.innerHTML = roles.map(r => `
        <button type="button" class="cg-role-chip ${r.toLowerCase() === activeRole.toLowerCase() ? 'active' : ''}" data-role="${escapeHtml(r)}">
            ${escapeHtml(r)}
        </button>
    `).join('');

    container.querySelectorAll('.cg-role-chip').forEach(btn => {
        btn.addEventListener('click', () => {
            const selected = btn.getAttribute('data-role');
            if (selected && selected !== currentTargetRole) {
                currentTargetRole = selected;
                fetchAndRenderAnalysis(currentTargetRole);
            }
        });
    });
}

function renderCareerReadiness(data) {
    const scoreValEl = document.getElementById('cg-score-value');
    const badgeEl = document.getElementById('cg-readiness-badge');
    const expEl = document.getElementById('cg-readiness-explanation');
    const barsContainer = document.getElementById('cg-dimension-bars-container');

    const score = (data.readinessScore !== null && data.readinessScore !== undefined) ? data.readinessScore : 0;
    if (scoreValEl) scoreValEl.textContent = `${Math.round(score)}%`;

    if (badgeEl) {
        let badgeClass = 'developing';
        let badgeText = 'Developing Competencies';
        if (score >= 80) {
            badgeClass = 'ready';
            badgeText = 'High Role Readiness';
        } else if (score >= 60) {
            badgeClass = 'moderate';
            badgeText = 'Moderate Preparedness';
        }
        badgeEl.className = `cg-readiness-badge ${badgeClass}`;
        badgeEl.textContent = badgeText;
    }

    if (expEl) {
        expEl.textContent = data.explanation || 'Skill coverage evaluated against active target job postings.';
    }

    if (barsContainer && Array.isArray(data.dimensionScores)) {
        barsContainer.innerHTML = data.dimensionScores.map(d => {
            const percent = d.maxScore > 0 ? Math.min(100, Math.round((d.score / d.maxScore) * 100)) : 0;
            return `
                <div class="cg-dim-row" title="${escapeHtml(d.description || d.dimensionName)}">
                    <span class="cg-dim-name">${escapeHtml(d.dimensionName)}</span>
                    <div class="cg-dim-track">
                        <div class="cg-dim-fill" style="width: ${percent}%;"></div>
                    </div>
                    <span class="cg-dim-score">${Math.round(d.score)} / ${Math.round(d.maxScore)}</span>
                </div>
            `;
        }).join('');
    }
}

function renderSkillsTable(skills) {
    const countLabel = document.getElementById('cg-skills-count-label');
    const tbody = document.getElementById('cg-skills-table-body');
    if (!tbody) return;

    if (countLabel) {
        countLabel.textContent = `${skills.length} skills evaluated against market`;
    }

    if (skills.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="7" style="text-align: center; padding: 24px; color: #64748B;">
                    No specific skill requirements found for this target track.
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = skills.map(s => {
        const reqClass = s.requirementType === 'REQUIRED' ? 'cg-badge-req' : 'cg-badge-pref';
        const gapBadge = getGapBadgeMarkup(s.gapStatus);
        const prioBadge = getPriorityBadgeMarkup(s.priority);
        const isMatched = s.gapStatus === 'STRONG_MATCH';

        return `
            <tr>
                <td><strong>${escapeHtml(s.skillName)}</strong></td>
                <td><span style="color: #64748B; font-size: 12px;">${escapeHtml(s.skillCategory || 'General')}</span></td>
                <td><span class="cg-badge ${reqClass}">${escapeHtml(s.requirementType)}</span></td>
                <td>
                    <span style="font-size: 12px; color: #334155;">
                        ${escapeHtml(s.userEvidence || 'NONE')}
                        ${s.userProficiency && s.userProficiency !== 'NONE' ? ` • ${escapeHtml(s.userProficiency)}` : ''}
                    </span>
                </td>
                <td>${gapBadge}</td>
                <td>${prioBadge}</td>
                <td>
                    ${!isMatched ? `
                        <button type="button" class="cg-btn-plan" data-add-skill="${escapeHtml(s.skillName)}" data-role="${escapeHtml(currentTargetRole)}">
                            + Plan Goal
                        </button>
                    ` : `
                        <span style="color: #166534; font-size: 11.5px; font-weight: 600;">&#10003; Covered</span>
                    `}
                </td>
            </tr>
        `;
    }).join('');

    tbody.querySelectorAll('.cg-btn-plan').forEach(btn => {
        btn.addEventListener('click', async () => {
            const skillName = btn.getAttribute('data-add-skill');
            const targetRole = btn.getAttribute('data-role');
            await handleAddObjective(skillName, targetRole);
        });
    });
}

function renderRecommendedSkills(recommendations) {
    const grid = document.getElementById('cg-rec-cards-grid');
    if (!grid) return;

    if (!recommendations || recommendations.length === 0) {
        grid.innerHTML = `
            <div style="grid-column: 1 / -1; padding: 24px; text-align: center; color: #64748B; background: #FFFFFF; border-radius: 8px;">
                You are well-aligned with all key requirements for this target career role!
            </div>
        `;
        return;
    }

    grid.innerHTML = recommendations.map(rec => {
        const prioBadge = getPriorityBadgeMarkup(rec.priority);
        const paths = Array.isArray(rec.recommendedLearningPaths) ? rec.recommendedLearningPaths : [];

        return `
            <article class="cg-rec-card">
                <div>
                    <div class="cg-rec-card-top">
                        <h3 class="cg-rec-skill-name">${escapeHtml(rec.skillName)}</h3>
                        <span class="cg-rec-demand">${rec.marketDemandScore || 50}% Demand</span>
                    </div>
                    <div style="margin-bottom: 8px;">
                        ${prioBadge}
                        <span style="font-size: 11px; color: #64748B; margin-left: 6px;">${escapeHtml(rec.skillCategory || 'Technology')}</span>
                    </div>
                    <p class="cg-rec-desc">${escapeHtml(rec.actionableAdvice || rec.skillGapDescription || 'Core competency for target role.')}</p>
                    ${paths.length > 0 ? `
                        <div style="font-size: 11px; font-weight: 600; color: #475569; margin-top: 6px;">Learning Objectives:</div>
                        <ul class="cg-rec-paths">
                            ${paths.map(p => `<li>${escapeHtml(p)}</li>`).join('')}
                        </ul>
                    ` : ''}
                </div>
                <div class="cg-rec-footer">
                    <span style="font-size: 11.5px; color: #64748B;">${rec.openJobsRequiringSkill || 1} active jobs</span>
                    <button type="button" class="cg-btn-plan" data-add-skill="${escapeHtml(rec.skillName)}" data-role="${escapeHtml(rec.targetRoleTitle || currentTargetRole)}">
                        + Add to Learning Plan
                    </button>
                </div>
            </article>
        `;
    }).join('');

    grid.querySelectorAll('.cg-btn-plan').forEach(btn => {
        btn.addEventListener('click', async () => {
            const skillName = btn.getAttribute('data-add-skill');
            const targetRole = btn.getAttribute('data-role');
            await handleAddObjective(skillName, targetRole);
        });
    });
}

async function fetchAndRenderObjectives() {
    const listEl = document.getElementById('cg-obj-list-container');
    if (!listEl) return;

    try {
        const objectives = await careerGrowthApi.getLearningObjectives();
        currentObjectives = objectives || [];

        if (currentObjectives.length === 0) {
            listEl.innerHTML = `
                <div style="text-align: center; padding: 24px; color: #64748B;">
                    No learning goals planned yet. Click "+ Plan Goal" on any missing skill above to track your learning milestones!
                </div>
            `;
            return;
        }

        listEl.innerHTML = currentObjectives.map(obj => {
            const prioBadge = getPriorityBadgeMarkup(obj.priority);
            return `
                <div class="cg-obj-item" data-id="${obj.id}">
                    <div class="cg-obj-info">
                        <div class="cg-obj-name">${escapeHtml(obj.skillName)}</div>
                        <div class="cg-obj-meta">
                            Target Track: ${escapeHtml(obj.targetRole || 'General')} • Priority: ${prioBadge}
                        </div>
                    </div>
                    <div class="cg-obj-actions">
                        <select class="cg-obj-status-select" data-id="${obj.id}">
                            <option value="PLANNED" ${obj.status === 'PLANNED' ? 'selected' : ''}>Planned</option>
                            <option value="IN_PROGRESS" ${obj.status === 'IN_PROGRESS' ? 'selected' : ''}>In Progress</option>
                            <option value="COMPLETED" ${obj.status === 'COMPLETED' ? 'selected' : ''}>Completed</option>
                            <option value="DISMISSED" ${obj.status === 'DISMISSED' ? 'selected' : ''}>Dismissed</option>
                        </select>
                        <button type="button" class="cg-btn-delete" data-id="${obj.id}" title="Delete goal">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 6h18"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                        </button>
                    </div>
                </div>
            `;
        }).join('');

        // Wire status updates
        listEl.querySelectorAll('.cg-obj-status-select').forEach(select => {
            select.addEventListener('change', async (e) => {
                const id = select.getAttribute('data-id');
                const newStatus = e.target.value;
                await handleUpdateStatus(id, newStatus);
            });
        });

        // Wire delete buttons
        listEl.querySelectorAll('.cg-btn-delete').forEach(btn => {
            btn.addEventListener('click', async () => {
                const id = btn.getAttribute('data-id');
                await handleDeleteObjective(id);
            });
        });
    } catch (err) {
        console.warn('[CareerGrowth] Objectives fetch error:', err);
    }
}

async function fetchAndRenderProgress() {
    try {
        const stats = await careerGrowthApi.getLearningProgress();
        const totalEl = document.getElementById('cg-stat-total');
        const plannedEl = document.getElementById('cg-stat-planned');
        const inProgEl = document.getElementById('cg-stat-inprogress');
        const compEl = document.getElementById('cg-stat-completed');
        const rateEl = document.getElementById('cg-stat-rate');

        if (totalEl) totalEl.textContent = stats.totalObjectives || 0;
        if (plannedEl) plannedEl.textContent = stats.plannedCount || 0;
        if (inProgEl) inProgEl.textContent = stats.inProgressCount || 0;
        if (compEl) compEl.textContent = stats.completedCount || 0;
        if (rateEl) rateEl.textContent = `${Math.round(stats.completionRate || 0)}%`;
    } catch (err) {
        console.warn('[CareerGrowth] Progress fetch error:', err);
    }
}

async function handleAddObjective(skillName, targetRole) {
    try {
        await careerGrowthApi.createLearningObjective({
            skillName,
            targetRole: targetRole || currentTargetRole,
            status: 'PLANNED',
            priority: 'HIGH'
        });
        await fetchAndRenderObjectives();
        await fetchAndRenderProgress();
    } catch (err) {
        alert('Failed to add learning objective: ' + (err.message || 'Error occurred'));
    }
}

async function handleUpdateStatus(id, status) {
    try {
        await careerGrowthApi.updateLearningObjective(id, { status });
        await fetchAndRenderObjectives();
        await fetchAndRenderProgress();
    } catch (err) {
        alert('Failed to update objective: ' + (err.message || 'Error occurred'));
    }
}

async function handleDeleteObjective(id) {
    try {
        await careerGrowthApi.deleteLearningObjective(id);
        await fetchAndRenderObjectives();
        await fetchAndRenderProgress();
    } catch (err) {
        alert('Failed to delete objective: ' + (err.message || 'Error occurred'));
    }
}

function getGapBadgeMarkup(gapStatus) {
    switch (gapStatus) {
        case 'STRONG_MATCH':
            return '<span class="cg-badge cg-badge-strong">Strong Match</span>';
        case 'PARTIAL_MATCH':
            return '<span class="cg-badge cg-badge-partial">Partial Match</span>';
        case 'RELATED_MATCH':
            return '<span class="cg-badge cg-badge-related">Related Skill</span>';
        case 'MISSING_SKILL':
            return '<span class="cg-badge cg-badge-missing">Missing Skill</span>';
        case 'OPTIONAL_SKILL':
        default:
            return '<span class="cg-badge cg-badge-optional">Optional</span>';
    }
}

function getPriorityBadgeMarkup(priority) {
    switch (priority) {
        case 'CRITICAL':
            return '<span class="cg-badge cg-badge-critical">Critical</span>';
        case 'HIGH':
            return '<span class="cg-badge cg-badge-high">High</span>';
        case 'MEDIUM':
            return '<span class="cg-badge cg-badge-medium">Medium</span>';
        case 'LOW':
        default:
            return '<span class="cg-badge cg-badge-low">Low</span>';
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}
