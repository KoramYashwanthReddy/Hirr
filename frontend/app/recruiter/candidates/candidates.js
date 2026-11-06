import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { candidatesApi } from './candidates.api.js';

let currentCompanyId = null;
let currentJobId = null;
let currentMode = 'RECOMMENDATIONS'; // 'RECOMMENDATIONS' | 'SAVED' | 'TALENT_POOLS'
let currentPoolId = 'java-backend';
let currentPage = 0;
const pageSize = 10;
let totalPages = 0;
let totalElements = 0;
let savedCandidatesCount = 0;
let activeJobs = [];
let requestSequence = 0;
let searchDebounceTimeout = null;
let skillDebounceTimeout = null;
let currentFeedbackCandidate = null;
let currentDetailCandidate = null;
let selectedSkills = []; // [{ id: number|null, name: string, category?: string, isRequired?: boolean }]
let skillMatchingMode = 'ANY'; // 'ANY' | 'ALL' | 'REQUIRED_AND_OPTIONAL'

document.addEventListener('DOMContentLoaded', async () => {
    try {
        if (typeof initSidebar === 'function') initSidebar();
        if (typeof initTopbar === 'function') initTopbar();
    } catch (e) {
        console.warn('Sidebar/topbar initialization notice:', e);
    }

    setupEventListeners();
    await initializeContext();
    await updateSavedCount();
    await loadCandidates(0);
});

/**
 * Initializes recruiter company context and active job requisitions dropdown.
 */
async function initializeContext() {
    try {
        const context = await candidatesApi.getDiscoveryContext();
        if (context) {
            currentCompanyId = context.companyId;
            activeJobs = Array.isArray(context.activeJobs) ? context.activeJobs : [];

            const companyBadge = document.getElementById('rc-company-badge');
            const companyName = document.getElementById('rc-company-name');
            if (companyBadge && companyName && context.companyName) {
                companyName.textContent = context.companyName;
                companyBadge.style.display = 'inline-flex';
            }

            const jobSelector = document.getElementById('rc-job-selector');
            if (jobSelector) {
                jobSelector.innerHTML = '<option value="">All Requisitions (General Discovery)</option>';
                activeJobs.forEach(job => {
                    const opt = document.createElement('option');
                    opt.value = job.id;
                    opt.textContent = `${job.title} (${job.location || 'Remote'})`;
                    jobSelector.appendChild(opt);
                });

                // Check URL parameter for preselected jobId
                const urlParams = new URLSearchParams(window.location.search);
                const queryJobId = urlParams.get('jobId');
                if (queryJobId) {
                    jobSelector.value = queryJobId;
                    currentJobId = Number(queryJobId);
                }
            }

            updateRequisitionBanner();
        }
    } catch (e) {
        console.warn('Could not load recruiter discovery context:', e);
    }
}

/**
 * Updates or hides the active requisition hiring context banner.
 */
function updateRequisitionBanner() {
    const banner = document.getElementById('rc-requisition-banner');
    if (!banner) return;

    if (!currentJobId) {
        banner.style.display = 'none';
        return;
    }

    const job = activeJobs.find(j => Number(j.id) === Number(currentJobId));
    if (!job) {
        banner.style.display = 'none';
        return;
    }

    banner.style.display = 'flex';
    const titleEl = document.getElementById('rc-banner-job-title');
    const deptEl = document.getElementById('rc-banner-job-dept');
    const locEl = document.getElementById('rc-banner-job-loc');
    const typeEl = document.getElementById('rc-banner-job-type');
    const statusEl = document.getElementById('rc-banner-job-status');
    const skillsContainer = document.getElementById('rc-banner-skills-chips');

    if (titleEl) titleEl.textContent = job.title;
    if (deptEl) deptEl.textContent = job.department || 'General';
    if (locEl) locEl.textContent = `📍 ${job.location || 'Remote'}`;
    if (typeEl) typeEl.textContent = job.employmentType || 'Full-time';
    if (statusEl) statusEl.textContent = job.status || 'Active';

    if (skillsContainer) {
        const skills = (job.skills || '')
            .split(',')
            .map(s => s.trim())
            .filter(Boolean);

        if (skills.length > 0) {
            skillsContainer.innerHTML = skills.slice(0, 5)
                .map(s => `<span class="rc-skill-chip matched">${escapeHtml(s)}</span>`)
                .join('');
        } else {
            skillsContainer.innerHTML = '<span style="font-size:0.75rem; color:#94A3B8;">No specified criteria</span>';
        }
    }
}

/**
 * Loads and renders candidates from the backend discovery engine.
 * Protects against race conditions using a sequence counter.
 */
async function loadCandidates(page = 0) {
    currentPage = page;
    const thisSequence = ++requestSequence;

    renderLoadingSkeleton();

    try {
        const filters = buildFilterParams();
        let response;

        if (currentMode === 'SAVED') {
            response = await candidatesApi.getSavedCandidates({
                page: currentPage,
                size: pageSize
            });
        } else if (currentMode === 'TALENT_POOLS') {
            response = await candidatesApi.discoverTalentPoolCandidates({
                poolId: currentPoolId,
                page: currentPage,
                size: pageSize,
                ...filters
            });
        } else {
            response = await candidatesApi.discoverCandidates(filters);
        }

        // Drop response if a newer request was dispatched
        if (thisSequence !== requestSequence) {
            return;
        }

        const candidates = response?.content || (Array.isArray(response) ? response : []);
        totalElements = response?.totalElements ?? candidates.length;
        totalPages = response?.totalPages ?? Math.ceil(totalElements / pageSize);

        updateCandidateCount(totalElements);
        updatePaginationUI();
        renderCandidates(candidates);
    } catch (error) {
        if (thisSequence !== requestSequence) return;
        console.error('Candidate discovery error:', error);
        renderErrorState();
        updateCandidateCount(0);
        updatePaginationUI();
    }
}

/**
 * Renders skeleton loading placeholder rows.
 */
function renderLoadingSkeleton() {
    const tbody = document.getElementById('cands-table-body');
    if (!tbody) return;

    tbody.innerHTML = Array(3).fill(0).map(() => `
        <tr class="rc-skeleton-row">
            <td>
                <div class="rc-candidate-cell">
                    <div class="rc-skeleton-shimmer" style="width:44px; height:44px; border-radius:50%; flex-shrink:0;"></div>
                    <div style="display:flex; flex-direction:column; gap:6px; width:180px;">
                        <div class="rc-skeleton-shimmer" style="height:14px; width:70%;"></div>
                        <div class="rc-skeleton-shimmer" style="height:12px; width:90%;"></div>
                        <div class="rc-skeleton-shimmer" style="height:10px; width:50%;"></div>
                    </div>
                </div>
            </td>
            <td>
                <div class="rc-skeleton-shimmer" style="height:14px; width:60px; margin-bottom:4px;"></div>
                <div class="rc-skeleton-shimmer" style="height:10px; width:80px;"></div>
            </td>
            <td>
                <div style="display:flex; gap:4px; margin-bottom:6px;">
                    <div class="rc-skeleton-shimmer" style="height:18px; width:60px; border-radius:4px;"></div>
                    <div class="rc-skeleton-shimmer" style="height:18px; width:50px; border-radius:4px;"></div>
                </div>
                <div class="rc-skeleton-shimmer" style="height:12px; width:200px;"></div>
            </td>
            <td><div class="rc-skeleton-shimmer" style="height:24px; width:90px; border-radius:6px;"></div></td>
            <td><div class="rc-skeleton-shimmer" style="height:20px; width:70px; border-radius:4px;"></div></td>
            <td style="text-align:right;">
                <div style="display:inline-flex; gap:6px;">
                    <div class="rc-skeleton-shimmer" style="height:28px; width:60px; border-radius:6px;"></div>
                    <div class="rc-skeleton-shimmer" style="height:28px; width:70px; border-radius:6px;"></div>
                </div>
            </td>
        </tr>
    `).join('');
}

/**
 * Builds API query parameters from current UI controls.
 */
function buildFilterParams() {
    const jobSelector = document.getElementById('rc-job-selector');
    const searchInput = document.getElementById('cands-search-input');
    const locFilter = document.getElementById('cands-loc-filter');
    const workModeFilter = document.getElementById('cands-workmode-filter');
    const expFilter = document.getElementById('cands-exp-filter');
    const eduFilter = document.getElementById('cands-edu-filter');
    const scoreFilter = document.getElementById('cands-score-filter');
    const appliedFilter = document.getElementById('cands-applied-filter');
    const sortFilter = document.getElementById('cands-sort-filter');

    const params = {
        page: currentPage,
        size: pageSize
    };

    if (jobSelector && jobSelector.value) {
        params.jobId = Number(jobSelector.value);
    }
    if (searchInput && searchInput.value.trim()) {
        params.query = searchInput.value.trim();
    }
    if (locFilter && locFilter.value) {
        params.location = locFilter.value;
    }
    if (workModeFilter && workModeFilter.value) {
        params.workMode = workModeFilter.value;
    }
    if (expFilter && expFilter.value) {
        const [min, max] = expFilter.value.split('-');
        if (min) params.minExperience = Number(min);
        if (max) params.maxExperience = Number(max);
    }
    if (eduFilter && eduFilter.value) {
        params.educationLevel = eduFilter.value;
    }
    if (scoreFilter && scoreFilter.value) {
        params.minScore = Number(scoreFilter.value);
    }
    if (appliedFilter && appliedFilter.value !== '') {
        params.hasApplied = (appliedFilter.value === 'true');
    }
    if (sortFilter && sortFilter.value) {
        const [sortBy, sortDirection] = sortFilter.value.split(':');
        if (sortBy) params.sortBy = sortBy;
        if (sortDirection) params.sortDirection = sortDirection;
    }

    if (selectedSkills.length > 0) {
        const canonicalIds = selectedSkills.filter(s => s.id).map(s => s.id);
        if (canonicalIds.length > 0) {
            params.canonicalSkillIds = canonicalIds;
        }
        params.skills = selectedSkills.map(s => s.name);
        params.skillMatchingMode = skillMatchingMode;
        if (skillMatchingMode === 'REQUIRED_AND_OPTIONAL') {
            const req = selectedSkills.filter(s => s.isRequired).map(s => s.name);
            const opt = selectedSkills.filter(s => !s.isRequired).map(s => s.name);
            if (req.length > 0) {
                params.requiredSkills = req;
                params.optionalSkills = opt;
            } else {
                params.requiredSkills = [selectedSkills[0].name];
                params.optionalSkills = selectedSkills.slice(1).map(s => s.name);
            }
        }
    }

    return params;
}

/**
 * Renders candidate rows into the table.
 */
function renderCandidates(candidates) {
    const tbody = document.getElementById('cands-table-body');
    if (!tbody) return;

    if (!candidates || candidates.length === 0) {
        renderEmptyState();
        return;
    }

    tbody.innerHTML = candidates.map(c => {
        const candidateId = c.candidateId || c.id;
        const score = c.relevanceScore ?? c.compatibilityScore ?? c.matchScore ?? c.skillMatchScore ?? 0;
        const scoreType = c.scoreType || (currentJobId ? 'JOB_COMPATIBILITY' : 'TALENT_RELEVANCE');
        const level = c.relevanceLevel || c.compatibilityLevel || (score >= 80 ? 'EXCELLENT_MATCH' : (score >= 65 ? 'STRONG_MATCH' : 'MODERATE_MATCH'));

        let matchClass = 'rc-match-developing';
        let matchLabel = 'Fit';
        if (scoreType === 'TALENT_POOL_RELEVANCE') {
            matchLabel = 'Pool Relevance';
        } else if (scoreType === 'SIMILARITY') {
            matchLabel = 'Similarity';
        } else {
            matchLabel = 'Compatibility';
        }

        if (score >= 80 || level === 'HIGH_RELEVANCE' || level === 'EXCELLENT_MATCH') {
            matchClass = 'rc-match-excellent';
        } else if (score >= 65 || level === 'MODERATE_RELEVANCE' || level === 'STRONG_MATCH') {
            matchClass = 'rc-match-strong';
        } else if (score >= 50 || level === 'MODERATE_MATCH') {
            matchClass = 'rc-match-moderate';
        }

        const candidateName = escapeHtml(c.fullName || 'Candidate');
        const headline = escapeHtml(c.headline || 'Software Professional');
        const location = escapeHtml(c.location || 'Remote / Flexible');
        const initials = getInitials(candidateName);

        const verifiedSkills = Array.isArray(c.verifiedSkills) ? c.verifiedSkills : [];
        const matchedSkills = Array.isArray(c.matchedSkills) ? c.matchedSkills : [];
        const missingSkills = Array.isArray(c.missingSkills) ? c.missingSkills : [];
        const explanation = c.matchExplanation || c.explanation || c.relevanceExplanation || '';

        const visibleMatched = matchedSkills.slice(0, 3);
        const otherVerified = verifiedSkills.filter(s => !matchedSkills.includes(s)).slice(0, 2);
        const visibleMissing = missingSkills.slice(0, 2);

        const skillsHtml = `
            <div class="rc-skills-chip-group">
                ${visibleMatched.map(s => `<span class="rc-skill-chip matched" title="Verified matching requirement">✓ ${escapeHtml(s)}</span>`).join('')}
                ${otherVerified.map(s => `<span class="rc-skill-chip" title="Verified candidate skill">${escapeHtml(s)}</span>`).join('')}
                ${visibleMissing.map(s => `<span class="rc-skill-chip missing" title="Skill gap for selected role">✕ ${escapeHtml(s)}</span>`).join('')}
            </div>
            ${explanation ? `<div class="rc-explanation-quote" title="${escapeHtml(explanation)}">${escapeHtml(truncate(explanation, 95))}</div>` : ''}
        `;

        const tenureYears = c.yearsOfExperience != null ? Number(c.yearsOfExperience).toFixed(1) : '2.0';
        const isSaved = Boolean(c.isSaved || currentMode === 'SAVED');

        const statusHtml = c.hasApplied ? `
            <span class="rc-applied-indicator" title="Candidate submitted application to this requisition">
                <svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>
                Applied
            </span>
        ` : `
            <span class="rc-discovered-indicator" title="Discovered via talent recommendation engine">
                Discovered
            </span>
        `;

        return `
            <tr id="cand-row-${candidateId}">
                <td>
                    <div class="rc-candidate-cell">
                        ${c.avatarUrl ?
                            `<img src="${escapeHtml(c.avatarUrl)}" class="rc-candidate-avatar" alt="${candidateName}">` :
                            `<div class="rc-candidate-avatar">${initials}</div>`
                        }
                        <div class="rc-candidate-meta">
                            <a href="/app/recruiter/candidate-profile/candidate-profile.html?id=${candidateId}" class="rc-candidate-name" data-candidate-id="${candidateId}" title="Click to view candidate intelligence preview">
                                ${candidateName}
                            </a>
                            <div class="rc-candidate-headline">${headline}</div>
                            <div class="rc-cand-loc-badge">📍 ${location}</div>
                        </div>
                    </div>
                </td>
                <td>
                    <strong style="color:#0F172A; font-size:0.9rem;">${tenureYears} yrs</strong>
                    <div style="font-size:0.75rem; color:#64748B;">Career Tenure</div>
                </td>
                <td>${skillsHtml}</td>
                <td>
                    <span class="rc-match-badge ${matchClass}" title="${Math.round(score)}% ${matchLabel} (${scoreType})">
                        ${Math.round(score)}% ${matchLabel}
                    </span>
                </td>
                <td>${statusHtml}</td>
                <td style="text-align:right;">
                    <div class="rc-action-btn-group">
                        <button type="button" class="rc-btn-sm rc-btn-save ${isSaved ? 'saved' : ''}"
                            title="${isSaved ? 'Saved to shortlist (click to remove)' : 'Save candidate to shortlist'}"
                            data-candidate-id="${candidateId}"
                            data-candidate-name="${candidateName}"
                            data-is-saved="${isSaved}">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="${isSaved ? 'currentColor' : 'none'}" stroke="currentColor" stroke-width="2.2"><polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/></svg>
                        </button>

                        <button type="button" class="rc-btn-sm rc-btn-secondary rc-btn-preview"
                            title="Preview candidate intelligence and explainable match breakdown"
                            data-candidate-id="${candidateId}">
                            Preview
                        </button>

                        <a href="/app/recruiter/candidate-profile/candidate-profile.html?id=${candidateId}" class="rc-btn-sm rc-btn-secondary" title="View candidate profile">
                            Profile
                        </a>

                        <a href="/app/recruiter/interview-scheduling/interview-scheduling.html?candidateId=${candidateId}" class="rc-btn-sm rc-btn-primary" title="Schedule interview for this candidate">
                            Schedule
                        </a>

                        <button type="button" class="rc-btn-sm rc-btn-feedback" title="Provide recommendation feedback"
                            data-candidate-id="${candidateId}"
                            data-candidate-name="${candidateName}"
                            data-candidate-headline="${headline}">
                            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
                        </button>

                        <button type="button" class="rc-btn-sm rc-btn-dismiss" title="Dismiss recommendation"
                            data-candidate-id="${candidateId}"
                            data-candidate-name="${candidateName}">
                            ✕
                        </button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    attachRowActionListeners(tbody);
}

/**
 * Attaches interactive listeners to row buttons (Save, Dismiss, Feedback).
 */
function attachRowActionListeners(container) {
    // Candidate In-Depth Preview listeners (Module 20)
    container.querySelectorAll('.rc-btn-preview').forEach(btn => {
        btn.addEventListener('click', () => openCandidateDetailModal(btn.dataset.candidateId));
    });

    container.querySelectorAll('.rc-candidate-name').forEach(link => {
        link.addEventListener('click', (e) => {
            e.preventDefault();
            openCandidateDetailModal(link.dataset.candidateId);
        });
    });

    // Save / Bookmark listeners
    container.querySelectorAll('.rc-btn-save').forEach(btn => {
        btn.addEventListener('click', () => handleToggleSaveCandidate(btn));
    });

    // Dismissal listeners
    container.querySelectorAll('.rc-btn-dismiss').forEach(btn => {
        btn.addEventListener('click', () => handleDismissCandidate(btn.dataset.candidateId, btn.dataset.candidateName));
    });

    // Feedback modal trigger listeners
    container.querySelectorAll('.rc-btn-feedback').forEach(btn => {
        btn.addEventListener('click', () => openFeedbackModal({
            candidateId: btn.dataset.candidateId,
            fullName: btn.dataset.candidateName,
            headline: btn.dataset.candidateHeadline
        }));
    });
}

/**
 * Handles saving or unsaving a candidate.
 */
async function handleToggleSaveCandidate(btn) {
    const candidateId = btn.dataset.candidateId;
    const candidateName = btn.dataset.candidateName;
    const isCurrentlySaved = btn.dataset.isSaved === 'true';

    btn.disabled = true;

    try {
        if (isCurrentlySaved) {
            await candidatesApi.unsaveCandidate(candidateId);
            btn.dataset.isSaved = 'false';
            btn.classList.remove('saved');
            btn.title = 'Save candidate to shortlist';
            const svg = btn.querySelector('svg');
            if (svg) svg.setAttribute('fill', 'none');
            showToast(`Removed ${candidateName} from saved collection`);

            if (currentMode === 'SAVED') {
                const row = document.getElementById(`cand-row-${candidateId}`);
                if (row) row.remove();
                totalElements = Math.max(0, totalElements - 1);
                updateCandidateCount(totalElements);
                if (totalElements === 0) renderEmptyState();
            }
        } else {
            await candidatesApi.saveCandidate(candidateId, currentJobId);
            btn.dataset.isSaved = 'true';
            btn.classList.add('saved');
            btn.title = 'Saved to shortlist (click to remove)';
            const svg = btn.querySelector('svg');
            if (svg) svg.setAttribute('fill', 'currentColor');
            showToast(`Saved ${candidateName} to shortlist`);
        }
        await updateSavedCount();
    } catch (e) {
        console.error('Failed to toggle candidate save status:', e);
        showToast('Could not update saved status. Please try again.');
    } finally {
        btn.disabled = false;
    }
}

/**
 * Handles dismissing a candidate recommendation with an undo option.
 */
async function handleDismissCandidate(candidateId, candidateName) {
    if (!candidateId) return;

    const row = document.getElementById(`cand-row-${candidateId}`);
    if (row) {
        row.style.opacity = '0.3';
        row.style.pointerEvents = 'none';
    }

    try {
        await candidatesApi.dismissCandidate(candidateId, {
            reason: 'NOT_A_FIT',
            jobId: currentJobId
        });

        if (row) row.remove();

        totalElements = Math.max(0, totalElements - 1);
        updateCandidateCount(totalElements);

        showUndoToast(`Dismissed recommendation for ${candidateName}`, async () => {
            try {
                await candidatesApi.undoDismissCandidate(candidateId);
                await loadCandidates(currentPage);
                showToast(`Reversed dismissal for ${candidateName}`);
            } catch (e) {
                console.error('Failed to undo dismissal:', e);
            }
        });

        const tbody = document.getElementById('cands-table-body');
        if (tbody && tbody.children.length === 0) {
            await loadCandidates(currentPage > 0 ? currentPage - 1 : 0);
        }
    } catch (e) {
        console.error('Failed to dismiss candidate:', e);
        if (row) {
            row.style.opacity = '1';
            row.style.pointerEvents = 'auto';
        }
        showToast('Could not dismiss candidate. Please try again.');
    }
}

/**
 * Updates the total saved candidates count in the header tab pill.
 */
async function updateSavedCount() {
    try {
        const res = await candidatesApi.getSavedCandidates({ page: 0, size: 1 });
        savedCandidatesCount = res?.totalElements ?? 0;
        const pill = document.getElementById('rc-saved-count-pill');
        if (pill) pill.textContent = savedCandidatesCount;
    } catch (e) {
        console.debug('Saved candidates count check skipped');
    }
}

/**
 * Loads and renders dynamic talent pool archetypes with live counts.
 */
async function loadTalentPools() {
    const chipsContainer = document.getElementById('rc-talent-pools-chips');
    if (!chipsContainer) return;

    try {
        const pools = await candidatesApi.getTalentPools();
        if (Array.isArray(pools) && pools.length > 0) {
            chipsContainer.innerHTML = pools.map(p => {
                const isActive = p.poolId === currentPoolId;
                const activeStyle = isActive
                    ? 'background:#2563EB; color:#FFFFFF; border-color:#2563EB;'
                    : 'background:#F8FAFC; color:#334155; border-color:#E2E8F0;';
                const countBadgeStyle = isActive
                    ? 'background:rgba(255,255,255,0.25); color:#FFFFFF;'
                    : 'background:#E2E8F0; color:#475569;';

                return `
                    <button type="button" class="rc-pool-chip-btn" data-pool-id="${escapeHtml(p.poolId)}"
                        style="display:inline-flex; align-items:center; gap:6px; padding:6px 14px; border-radius:8px; border:1px solid; font-size:0.825rem; font-weight:600; cursor:pointer; transition:all 0.15s; ${activeStyle}">
                        <span>${escapeHtml(p.poolName)}</span>
                        <span style="font-size:0.7rem; padding:1px 6px; border-radius:10px; ${countBadgeStyle}">${p.candidateCount || 0}</span>
                    </button>
                `;
            }).join('');

            chipsContainer.querySelectorAll('.rc-pool-chip-btn').forEach(btn => {
                btn.addEventListener('click', () => {
                    currentPoolId = btn.dataset.poolId;
                    loadTalentPools();
                    loadCandidates(0);
                });
            });
        }
    } catch (e) {
        console.error('Failed to load talent pool archetypes:', e);
    }
}

/**
 * Opens the recommendation feedback modal.
 */
function openFeedbackModal(candidate) {
    currentFeedbackCandidate = candidate;
    const modal = document.getElementById('rc-feedback-modal');
    const nameEl = document.getElementById('rc-modal-cand-name');
    const headEl = document.getElementById('rc-modal-cand-headline');
    const reasonSelect = document.getElementById('rc-feedback-reason-select');
    const notesEl = document.getElementById('rc-feedback-notes');

    if (nameEl) nameEl.textContent = candidate.fullName;
    if (headEl) headEl.textContent = candidate.headline || 'Software Professional';
    if (reasonSelect) reasonSelect.value = '';
    if (notesEl) notesEl.value = '';

    if (modal) modal.style.display = 'flex';
}

function closeFeedbackModal() {
    const modal = document.getElementById('rc-feedback-modal');
    if (modal) modal.style.display = 'none';
    currentFeedbackCandidate = null;
}

async function submitFeedback() {
    if (!currentFeedbackCandidate) return;

    const modal = document.getElementById('rc-feedback-modal');
    const sentimentRadio = modal?.querySelector('input[name="feedbackSentiment"]:checked');
    const reasonSelect = document.getElementById('rc-feedback-reason-select');
    const notesEl = document.getElementById('rc-feedback-notes');

    const sentiment = sentimentRadio?.value || 'RELEVANT';
    const reason = reasonSelect?.value || '';
    const notes = notesEl?.value.trim() || '';

    const combinedReason = reason ? (notes ? `${reason}: ${notes}` : reason) : notes;

    try {
        await candidatesApi.recordFeedback(
            currentFeedbackCandidate.candidateId,
            sentiment,
            combinedReason,
            currentJobId
        );
        showToast(`Feedback recorded for ${currentFeedbackCandidate.fullName}`);
        closeFeedbackModal();
    } catch (e) {
        console.error('Failed to submit feedback:', e);
        showToast('Could not record feedback. Please try again.');
    }
}

/**
 * Renders appropriate empty state depending on current mode and filters.
 */
function renderEmptyState() {
    const tbody = document.getElementById('cands-table-body');
    if (!tbody) return;

    const searchInput = document.getElementById('cands-search-input');
    const hasSearch = searchInput && searchInput.value.trim().length > 0;

    if (currentMode === 'SAVED') {
        tbody.innerHTML = `
            <tr>
                <td colspan="6" class="rc-state-card">
                    <div class="rc-state-icon">⭐</div>
                    <div class="rc-state-title">No Saved Candidates Yet</div>
                    <div class="rc-state-subtitle">Candidates bookmarked from your discovery feed will appear here for easy review and shortlisting.</div>
                    <button type="button" class="rc-state-action-btn" id="rc-empty-goto-rec-btn">Go to Recommended Candidates</button>
                </td>
            </tr>
        `;
        document.getElementById('rc-empty-goto-rec-btn')?.addEventListener('click', () => switchMode('RECOMMENDATIONS'));
        return;
    }

    if (hasSearch) {
        tbody.innerHTML = `
            <tr>
                <td colspan="6" class="rc-state-card">
                    <div class="rc-state-icon">🔍</div>
                    <div class="rc-state-title">No Matching Candidates Found</div>
                    <div class="rc-state-subtitle">No candidate profiles match your search criteria. Try adjusting keywords or clearing filter thresholds.</div>
                    <button type="button" class="rc-state-action-btn" id="rc-empty-clear-filters-btn">Clear Search & Filters</button>
                </td>
            </tr>
        `;
        document.getElementById('rc-empty-clear-filters-btn')?.addEventListener('click', resetAllFilters);
        return;
    }

    tbody.innerHTML = `
        <tr>
            <td colspan="6" class="rc-state-card">
                <div class="rc-state-icon">👥</div>
                <div class="rc-state-title">No Candidate Recommendations Available</div>
                <div class="rc-state-subtitle">We could not identify matching candidates for the selected parameters. Try selecting another active requisition or adjusting filters.</div>
            </td>
        </tr>
    `;
}

/**
 * Renders error state with retry action.
 */
function renderErrorState() {
    const tbody = document.getElementById('cands-table-body');
    if (!tbody) return;

    tbody.innerHTML = `
        <tr>
            <td colspan="6" class="rc-state-card">
                <div class="rc-state-icon">⚠️</div>
                <div class="rc-state-title">Candidate Discovery Service Unavailable</div>
                <div class="rc-state-subtitle">Could not connect to the recommendation engine. Please verify your recruiter permissions or retry.</div>
                <button type="button" class="rc-state-action-btn" id="rc-retry-btn">Retry Discovery</button>
            </td>
        </tr>
    `;

    document.getElementById('rc-retry-btn')?.addEventListener('click', () => loadCandidates(0));
}

function updateCandidateCount(count) {
    const countBadge = document.getElementById('rc-candidate-count');
    if (countBadge) {
        countBadge.textContent = `${count} ${count === 1 ? 'candidate' : 'candidates'}`;
    }
}

function updatePaginationUI() {
    const bar = document.getElementById('cands-pagination-bar');
    const info = document.getElementById('cands-pagination-info');
    const indicator = document.getElementById('cands-page-indicator');
    const prevBtn = document.getElementById('cands-prev-btn');
    const nextBtn = document.getElementById('cands-next-btn');

    if (!bar) return;

    if (totalElements === 0) {
        bar.style.display = 'none';
        return;
    }

    bar.style.display = 'flex';
    const start = currentPage * pageSize + 1;
    const end = Math.min((currentPage + 1) * pageSize, totalElements);
    if (info) info.textContent = `Showing ${start}–${end} of ${totalElements} candidates`;
    if (indicator) indicator.textContent = `Page ${currentPage + 1} of ${Math.max(1, totalPages)}`;

    if (prevBtn) prevBtn.disabled = (currentPage <= 0);
    if (nextBtn) nextBtn.disabled = (currentPage >= totalPages - 1);
}

function switchMode(newMode) {
    currentMode = newMode;
    const reqBtn = document.getElementById('mode-req-btn');
    const savedBtn = document.getElementById('mode-saved-btn');
    const poolBtn = document.getElementById('mode-pool-btn');
    const jobSelectorBox = document.getElementById('rc-job-selector-box');
    const poolsContainer = document.getElementById('rc-talent-pools-container');

    [reqBtn, savedBtn, poolBtn].forEach(btn => {
        if (!btn) return;
        btn.className = 'rc-btn-sm rc-mode-btn-inactive';
        btn.setAttribute('aria-selected', 'false');
    });

    if (newMode === 'RECOMMENDATIONS') {
        if (reqBtn) {
            reqBtn.className = 'rc-btn-sm rc-btn-primary';
            reqBtn.setAttribute('aria-selected', 'true');
        }
        if (jobSelectorBox) jobSelectorBox.style.display = 'flex';
        if (poolsContainer) poolsContainer.style.display = 'none';
        updateRequisitionBanner();
    } else if (newMode === 'SAVED') {
        if (savedBtn) {
            savedBtn.className = 'rc-btn-sm rc-btn-primary';
            savedBtn.setAttribute('aria-selected', 'true');
        }
        if (jobSelectorBox) jobSelectorBox.style.display = 'none';
        if (poolsContainer) poolsContainer.style.display = 'none';
        const banner = document.getElementById('rc-requisition-banner');
        if (banner) banner.style.display = 'none';
    } else if (newMode === 'TALENT_POOLS') {
        if (poolBtn) {
            poolBtn.className = 'rc-btn-sm rc-btn-primary';
            poolBtn.setAttribute('aria-selected', 'true');
        }
        if (jobSelectorBox) jobSelectorBox.style.display = 'none';
        if (poolsContainer) poolsContainer.style.display = 'block';
        const banner = document.getElementById('rc-requisition-banner');
        if (banner) banner.style.display = 'none';
        loadTalentPools();
    }

    loadCandidates(0);
}

function resetAllFilters() {
    const searchInput = document.getElementById('cands-search-input');
    const clearBtn = document.getElementById('cands-search-clear-btn');
    const locFilter = document.getElementById('cands-loc-filter');
    const workModeFilter = document.getElementById('cands-workmode-filter');
    const expFilter = document.getElementById('cands-exp-filter');
    const eduFilter = document.getElementById('cands-edu-filter');
    const scoreFilter = document.getElementById('cands-score-filter');
    const appliedFilter = document.getElementById('cands-applied-filter');
    const sortFilter = document.getElementById('cands-sort-filter');
    const skillInput = document.getElementById('cands-skill-input');
    const suggestionsDropdown = document.getElementById('cands-skill-suggestions');

    if (searchInput) searchInput.value = '';
    if (clearBtn) clearBtn.style.display = 'none';
    if (locFilter) locFilter.value = '';
    if (workModeFilter) workModeFilter.value = '';
    if (expFilter) expFilter.value = '';
    if (eduFilter) eduFilter.value = '';
    if (scoreFilter) scoreFilter.value = '';
    if (appliedFilter) appliedFilter.value = '';
    if (sortFilter) sortFilter.value = 'COMPATIBILITY:DESC';
    if (skillInput) skillInput.value = '';
    if (suggestionsDropdown) {
        suggestionsDropdown.style.display = 'none';
        suggestionsDropdown.innerHTML = '';
    }

    selectedSkills = [];
    skillMatchingMode = 'ANY';
    const anyBtn = document.getElementById('skill-mode-any-btn');
    const allBtn = document.getElementById('skill-mode-all-btn');
    const reqBtn = document.getElementById('skill-mode-req-btn');
    [anyBtn, allBtn, reqBtn].forEach(b => b?.classList.remove('active'));
    anyBtn?.classList.add('active');
    renderSelectedSkillChips();

    loadCandidates(0);
}

function setupEventListeners() {
    const jobSelector = document.getElementById('rc-job-selector');
    const clearReqBtn = document.getElementById('rc-clear-req-btn');
    const refreshBtn = document.getElementById('rc-refresh-btn');
    const refreshIcon = document.getElementById('rc-refresh-icon');
    const searchInput = document.getElementById('cands-search-input');
    const searchClearBtn = document.getElementById('cands-search-clear-btn');
    const locFilter = document.getElementById('cands-loc-filter');
    const workModeFilter = document.getElementById('cands-workmode-filter');
    const expFilter = document.getElementById('cands-exp-filter');
    const eduFilter = document.getElementById('cands-edu-filter');
    const scoreFilter = document.getElementById('cands-score-filter');
    const appliedFilter = document.getElementById('cands-applied-filter');
    const sortFilter = document.getElementById('cands-sort-filter');
    const resetBtn = document.getElementById('cands-reset-filters-btn');
    const prevBtn = document.getElementById('cands-prev-btn');
    const nextBtn = document.getElementById('cands-next-btn');

    const modeReqBtn = document.getElementById('mode-req-btn');
    const modeSavedBtn = document.getElementById('mode-saved-btn');
    const modePoolBtn = document.getElementById('mode-pool-btn');

    modeReqBtn?.addEventListener('click', () => switchMode('RECOMMENDATIONS'));
    modeSavedBtn?.addEventListener('click', () => switchMode('SAVED'));
    modePoolBtn?.addEventListener('click', () => switchMode('TALENT_POOLS'));

    jobSelector?.addEventListener('change', () => {
        currentJobId = jobSelector.value ? Number(jobSelector.value) : null;
        updateRequisitionBanner();
        loadCandidates(0);
    });

    clearReqBtn?.addEventListener('click', () => {
        if (jobSelector) jobSelector.value = '';
        currentJobId = null;
        updateRequisitionBanner();
        loadCandidates(0);
    });

    refreshBtn?.addEventListener('click', async () => {
        if (refreshIcon) refreshIcon.classList.add('spinning');
        refreshBtn.disabled = true;
        try {
            await loadCandidates(currentPage);
            await updateSavedCount();
        } finally {
            setTimeout(() => {
                if (refreshIcon) refreshIcon.classList.remove('spinning');
                refreshBtn.disabled = false;
            }, 500);
        }
    });

    searchInput?.addEventListener('input', () => {
        if (searchClearBtn) {
            searchClearBtn.style.display = searchInput.value ? 'block' : 'none';
        }
        clearTimeout(searchDebounceTimeout);
        searchDebounceTimeout = setTimeout(() => {
            loadCandidates(0);
        }, 300);
    });

    searchClearBtn?.addEventListener('click', () => {
        if (searchInput) searchInput.value = '';
        searchClearBtn.style.display = 'none';
        loadCandidates(0);
    });

    locFilter?.addEventListener('change', () => loadCandidates(0));
    workModeFilter?.addEventListener('change', () => loadCandidates(0));
    expFilter?.addEventListener('change', () => loadCandidates(0));
    eduFilter?.addEventListener('change', () => loadCandidates(0));
    scoreFilter?.addEventListener('change', () => loadCandidates(0));
    appliedFilter?.addEventListener('change', () => loadCandidates(0));
    sortFilter?.addEventListener('change', () => loadCandidates(0));

    resetBtn?.addEventListener('click', resetAllFilters);

    prevBtn?.addEventListener('click', () => {
        if (currentPage > 0) loadCandidates(currentPage - 1);
    });

    nextBtn?.addEventListener('click', () => {
        if (currentPage < totalPages - 1) loadCandidates(currentPage + 1);
    });

    // Feedback modal buttons
    document.getElementById('rc-feedback-close-btn')?.addEventListener('click', closeFeedbackModal);
    document.getElementById('rc-feedback-cancel-btn')?.addEventListener('click', closeFeedbackModal);
    document.getElementById('rc-feedback-submit-btn')?.addEventListener('click', submitFeedback);

    // Candidate Detail Modal buttons (Module 20)
    document.getElementById('rc-detail-close-btn')?.addEventListener('click', closeCandidateDetailModal);
    document.getElementById('rc-detail-close-footer-btn')?.addEventListener('click', closeCandidateDetailModal);
    const detailModal = document.getElementById('rc-candidate-detail-modal');
    detailModal?.addEventListener('click', (e) => {
        if (e.target === detailModal) closeCandidateDetailModal();
    });

    // Setup Canonical Skill Autocomplete
    setupSkillAutocomplete();
}

/**
 * Sets up Canonical Skill Autocomplete, Tag Management, and Matching Modes (Module 10 / Module 20).
 */
function setupSkillAutocomplete() {
    const skillInput = document.getElementById('cands-skill-input');
    const suggestionsDropdown = document.getElementById('cands-skill-suggestions');
    const clearSkillsBtn = document.getElementById('cands-clear-skills-btn');

    const anyBtn = document.getElementById('skill-mode-any-btn');
    const allBtn = document.getElementById('skill-mode-all-btn');
    const reqBtn = document.getElementById('skill-mode-req-btn');

    // Matching mode toggles
    [anyBtn, allBtn, reqBtn].forEach(btn => {
        if (!btn) return;
        btn.addEventListener('click', () => {
            [anyBtn, allBtn, reqBtn].forEach(b => b?.classList.remove('active'));
            btn.classList.add('active');
            skillMatchingMode = btn.dataset.mode;
            renderSelectedSkillChips();
            loadCandidates(0);
        });
    });

    // Clear all skills
    clearSkillsBtn?.addEventListener('click', () => {
        selectedSkills = [];
        renderSelectedSkillChips();
        loadCandidates(0);
    });

    // Input autocomplete
    if (skillInput && suggestionsDropdown) {
        skillInput.addEventListener('input', () => {
            const query = skillInput.value.trim();
            clearTimeout(skillDebounceTimeout);
            if (!query) {
                suggestionsDropdown.style.display = 'none';
                suggestionsDropdown.innerHTML = '';
                return;
            }

            skillDebounceTimeout = setTimeout(async () => {
                try {
                    const results = await candidatesApi.searchCanonicalSkills(query, 8);
                    if (Array.isArray(results) && results.length > 0) {
                        suggestionsDropdown.innerHTML = results.map(s => {
                            const isAlreadySelected = selectedSkills.some(sel => sel.name.toLowerCase() === (s.name || s.label || '').toLowerCase());
                            return `
                                <div class="rc-skill-suggestion-item" data-id="${s.id || ''}" data-name="${escapeHtml(s.name || s.label || '')}" data-category="${escapeHtml(s.category || 'Skill')}">
                                    <span>${escapeHtml(s.name || s.label || '')} ${isAlreadySelected ? '✓' : ''}</span>
                                    <span class="rc-suggestion-category">${escapeHtml(s.category || 'Skill')}</span>
                                </div>
                            `;
                        }).join('');
                        suggestionsDropdown.style.display = 'block';

                        suggestionsDropdown.querySelectorAll('.rc-skill-suggestion-item').forEach(item => {
                            item.addEventListener('click', () => {
                                const skillId = item.dataset.id ? Number(item.dataset.id) : null;
                                const skillName = item.dataset.name;
                                const category = item.dataset.category;
                                addSelectedSkill(skillId, skillName, category);
                                skillInput.value = '';
                                suggestionsDropdown.style.display = 'none';
                                suggestionsDropdown.innerHTML = '';
                            });
                        });
                    } else {
                        // Allow adding custom skill
                        suggestionsDropdown.innerHTML = `
                            <div class="rc-skill-suggestion-item" data-id="" data-name="${escapeHtml(query)}" data-category="Custom">
                                <span>Add "<strong>${escapeHtml(query)}</strong>"</span>
                                <span class="rc-suggestion-category">Enter</span>
                            </div>
                        `;
                        suggestionsDropdown.style.display = 'block';
                        suggestionsDropdown.querySelector('.rc-skill-suggestion-item')?.addEventListener('click', () => {
                            addSelectedSkill(null, query, 'Custom');
                            skillInput.value = '';
                            suggestionsDropdown.style.display = 'none';
                        });
                    }
                } catch (e) {
                    console.error('Skill search error:', e);
                }
            }, 250);
        });

        skillInput.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') {
                e.preventDefault();
                const firstItem = suggestionsDropdown.querySelector('.rc-skill-suggestion-item');
                if (firstItem && suggestionsDropdown.style.display !== 'none') {
                    firstItem.click();
                } else if (skillInput.value.trim()) {
                    addSelectedSkill(null, skillInput.value.trim(), 'Custom');
                    skillInput.value = '';
                    suggestionsDropdown.style.display = 'none';
                }
            } else if (e.key === 'Escape') {
                suggestionsDropdown.style.display = 'none';
            }
        });

        // Close dropdown when clicking outside
        document.addEventListener('click', (e) => {
            if (!skillInput.contains(e.target) && !suggestionsDropdown.contains(e.target)) {
                suggestionsDropdown.style.display = 'none';
            }
        });
    }
}

function addSelectedSkill(id, name, category) {
    if (!name) return;
    const cleanName = name.trim();
    if (selectedSkills.some(s => s.name.toLowerCase() === cleanName.toLowerCase())) {
        return; // already selected
    }
    const isRequired = (skillMatchingMode === 'REQUIRED_AND_OPTIONAL') && (selectedSkills.length === 0);
    selectedSkills.push({ id, name: cleanName, category, isRequired });
    renderSelectedSkillChips();
    loadCandidates(0);
}

function removeSelectedSkill(index) {
    selectedSkills.splice(index, 1);
    renderSelectedSkillChips();
    loadCandidates(0);
}

function toggleSkillRequired(index) {
    if (skillMatchingMode !== 'REQUIRED_AND_OPTIONAL') return;
    selectedSkills[index].isRequired = !selectedSkills[index].isRequired;
    renderSelectedSkillChips();
    loadCandidates(0);
}

function renderSelectedSkillChips() {
    const chipsBar = document.getElementById('cands-selected-skills-bar');
    const chipsContainer = document.getElementById('cands-selected-skills-chips');
    if (!chipsBar || !chipsContainer) return;

    if (selectedSkills.length === 0) {
        chipsBar.style.display = 'none';
        chipsContainer.innerHTML = '';
        return;
    }

    chipsBar.style.display = 'flex';
    chipsContainer.innerHTML = selectedSkills.map((s, idx) => {
        const isReq = Boolean(s.isRequired);
        const reqClass = (skillMatchingMode === 'REQUIRED_AND_OPTIONAL' && isReq) ? 'required' : '';
        const reqBadge = (skillMatchingMode === 'REQUIRED_AND_OPTIONAL')
            ? `<span style="cursor:pointer; font-size:0.65rem; padding:1px 4px; border-radius:3px; background:${isReq ? '#B45309' : '#94A3B8'}; color:#FFF; margin-right:4px;" title="Click to toggle Required / Optional">${isReq ? 'REQ' : 'OPT'}</span>`
            : '';

        return `
            <span class="rc-selected-skill-chip ${reqClass}" data-index="${idx}">
                ${reqBadge}
                <span>${escapeHtml(s.name)}</span>
                <button type="button" class="chip-remove-btn" data-index="${idx}" title="Remove skill filter" aria-label="Remove ${escapeHtml(s.name)}">×</button>
            </span>
        `;
    }).join('');

    chipsContainer.querySelectorAll('.chip-remove-btn').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            removeSelectedSkill(Number(btn.dataset.index));
        });
    });

    if (skillMatchingMode === 'REQUIRED_AND_OPTIONAL') {
        chipsContainer.querySelectorAll('.rc-selected-skill-chip').forEach(chip => {
            chip.addEventListener('click', (e) => {
                if (e.target.closest('.chip-remove-btn')) return;
                toggleSkillRequired(Number(chip.dataset.index));
            });
        });
    }
}

/**
 * Opens Candidate In-Depth Profile & Explainable Match Modal (Module 18, 20).
 */
async function openCandidateDetailModal(candidateId) {
    const modal = document.getElementById('rc-candidate-detail-modal');
    if (!modal) return;

    modal.style.display = 'flex';

    const nameEl = document.getElementById('rc-cand-detail-title');
    const headlineEl = document.getElementById('rc-cand-detail-headline');
    const matchBadge = document.getElementById('rc-detail-match-badge');
    const locEl = document.getElementById('rc-detail-location');
    const expEl = document.getElementById('rc-detail-exp');
    const eduEl = document.getElementById('rc-detail-education');
    const avatarEl = document.getElementById('rc-detail-avatar');
    const explanationText = document.getElementById('rc-detail-explanation-text');
    const matchedFactorsList = document.getElementById('rc-detail-matched-factors');
    const missingFactorsList = document.getElementById('rc-detail-missing-factors');
    const skillsList = document.getElementById('rc-detail-skills-list');
    const timelineList = document.getElementById('rc-detail-timeline-list');
    const eduList = document.getElementById('rc-detail-education-list');
    const scheduleLink = document.getElementById('rc-detail-schedule-link');
    const saveBtn = document.getElementById('rc-detail-save-btn');
    const dismissBtn = document.getElementById('rc-detail-dismiss-btn');

    if (nameEl) nameEl.textContent = 'Loading Candidate Profile...';
    if (headlineEl) headlineEl.textContent = 'Retrieving verified intelligence data...';
    if (explanationText) explanationText.textContent = 'Evaluating match compatibility...';
    if (matchedFactorsList) matchedFactorsList.innerHTML = '<li>Evaluating...</li>';
    if (missingFactorsList) missingFactorsList.innerHTML = '<li>Evaluating...</li>';
    if (skillsList) skillsList.innerHTML = '<span class="rc-skill-chip">Loading skills...</span>';
    if (timelineList) timelineList.innerHTML = '<div class="rc-timeline-item">Loading timeline...</div>';
    if (eduList) eduList.innerHTML = '<div class="rc-education-item">Loading credentials...</div>';

    try {
        const detail = await candidatesApi.getCandidateDetail(candidateId, currentJobId);
        currentDetailCandidate = detail;

        const candidateName = detail.fullName || 'Candidate';
        const headline = detail.headline || 'Software Professional';
        const location = detail.location || 'Remote / Flexible';
        const yearsOfExp = detail.yearsOfExperience != null ? Number(detail.yearsOfExperience).toFixed(1) : '2.0';
        const highestEdu = detail.education || detail.highestDegree || 'Higher Education';
        const initials = getInitials(candidateName);

        if (nameEl) nameEl.textContent = candidateName;
        if (headlineEl) headlineEl.textContent = headline;
        if (locEl) locEl.textContent = `📍 ${location}`;
        if (expEl) expEl.textContent = `⏱️ ${yearsOfExp} yrs verified tenure`;
        if (eduEl) eduEl.textContent = `🎓 ${highestEdu}`;
        if (avatarEl) avatarEl.textContent = initials;

        const score = Math.round(detail.compatibilityScore ?? detail.relevanceScore ?? detail.matchScore ?? 0);
        const level = detail.compatibilityLevel || (score >= 80 ? 'EXCELLENT_MATCH' : (score >= 65 ? 'STRONG_MATCH' : 'MODERATE_MATCH'));
        if (matchBadge) {
            matchBadge.textContent = `${score}% ${formatLevel(level)}`;
            matchBadge.className = `rc-match-badge ${score >= 80 ? 'rc-match-excellent' : (score >= 65 ? 'rc-match-strong' : 'rc-match-moderate')}`;
        }

        const explanation = detail.matchExplanation || detail.explanation || detail.relevanceExplanation ||
            `Candidate profile exhibits strong alignment with ${score}% overall evaluated compatibility score.`;
        if (explanationText) explanationText.textContent = explanation;

        const matchedSkills = Array.isArray(detail.matchedSkills) ? detail.matchedSkills : [];
        const missingSkills = Array.isArray(detail.missingSkills) ? detail.missingSkills : [];
        const verifiedSkills = Array.isArray(detail.verifiedSkills) ? detail.verifiedSkills : [];

        if (matchedFactorsList) {
            if (matchedSkills.length > 0) {
                matchedFactorsList.innerHTML = matchedSkills.map(s => `<li>✓ Verified alignment in ${escapeHtml(s)}</li>`).join('');
            } else {
                matchedFactorsList.innerHTML = '<li>✓ General profile and career alignment</li>';
            }
        }

        if (missingFactorsList) {
            if (missingSkills.length > 0) {
                missingFactorsList.innerHTML = missingSkills.map(s => `<li>✕ Gap identified in requirement: ${escapeHtml(s)}</li>`).join('');
            } else {
                missingFactorsList.innerHTML = '<li>✓ No critical skill gaps identified</li>';
            }
        }

        if (skillsList) {
            if (verifiedSkills.length > 0) {
                skillsList.innerHTML = verifiedSkills.map(s => {
                    const isMatched = matchedSkills.includes(s);
                    return `<span class="rc-skill-chip ${isMatched ? 'matched' : ''}" title="${isMatched ? 'Matching Requisition' : 'Verified Canonical Skill'}">${isMatched ? '✓ ' : ''}${escapeHtml(s)}</span>`;
                }).join('');
            } else {
                skillsList.innerHTML = '<span style="font-size:0.8rem; color:#64748B;">No verified canonical skills recorded.</span>';
            }
        }

        if (timelineList) {
            const experiences = Array.isArray(detail.experiences) ? detail.experiences : [];
            if (experiences.length > 0) {
                timelineList.innerHTML = experiences.map(exp => `
                    <div class="rc-timeline-item">
                        <div>
                            <div class="rc-timeline-role">${escapeHtml(exp.title || 'Role')}</div>
                            <div class="rc-timeline-company">${escapeHtml(exp.company || 'Company')}</div>
                        </div>
                        <div class="rc-timeline-duration">
                            ${escapeHtml(exp.startDate || '')} – ${exp.isCurrent ? 'Present' : escapeHtml(exp.endDate || '')}
                            ${exp.durationYears ? ` (${exp.durationYears} yrs)` : ''}
                        </div>
                    </div>
                `).join('');
            } else {
                timelineList.innerHTML = `
                    <div class="rc-timeline-item">
                        <div>
                            <div class="rc-timeline-role">${headline}</div>
                            <div class="rc-timeline-company">Verified Career History</div>
                        </div>
                        <div class="rc-timeline-duration">${yearsOfExp} years total</div>
                    </div>
                `;
            }
        }

        if (eduList) {
            const educations = Array.isArray(detail.educations) ? detail.educations : [];
            if (educations.length > 0) {
                eduList.innerHTML = educations.map(edu => `
                    <div class="rc-education-item">
                        <div>
                            <div class="rc-timeline-role">${escapeHtml(edu.degree || highestEdu)}</div>
                            <div class="rc-timeline-company">${escapeHtml(edu.institution || 'Accredited Institution')}</div>
                        </div>
                        <div class="rc-timeline-duration">${escapeHtml(edu.endYear || edu.graduationYear || '')}</div>
                    </div>
                `).join('');
            } else {
                eduList.innerHTML = `
                    <div class="rc-education-item">
                        <div>
                            <div class="rc-timeline-role">${escapeHtml(highestEdu)}</div>
                            <div class="rc-timeline-company">Accredited Academic Institution</div>
                        </div>
                    </div>
                `;
            }
        }

        if (scheduleLink) {
            scheduleLink.href = `/app/recruiter/interview-scheduling/interview-scheduling.html?candidateId=${candidateId}${currentJobId ? `&jobId=${currentJobId}` : ''}`;
        }
        if (saveBtn) {
            const isSaved = Boolean(detail.isSaved);
            saveBtn.textContent = isSaved ? 'Saved in Shortlist' : 'Save to Shortlist';
            saveBtn.onclick = async () => {
                await candidatesApi.saveCandidate(candidateId, currentJobId);
                saveBtn.textContent = 'Saved in Shortlist';
                showToast(`Saved ${candidateName} to shortlist`);
                await updateSavedCount();
            };
        }
        if (dismissBtn) {
            dismissBtn.onclick = async () => {
                await handleDismissCandidate(candidateId, candidateName);
                closeCandidateDetailModal();
            };
        }

    } catch (e) {
        console.error('Failed to load candidate detail modal:', e);
        if (nameEl) nameEl.textContent = 'Candidate Profile';
        if (headlineEl) headlineEl.textContent = 'Could not load in-depth profile details';
        showToast('Failed to load candidate detail breakdown.');
    }
}

function closeCandidateDetailModal() {
    const modal = document.getElementById('rc-candidate-detail-modal');
    if (modal) modal.style.display = 'none';
    currentDetailCandidate = null;
}

function formatLevel(lvl) {
    if (!lvl) return 'Fit';
    return String(lvl).replace(/_/g, ' ');
}

function showToast(message) {
    const container = document.getElementById('rc-toast-container');
    if (!container) return;

    const toast = document.createElement('div');
    toast.className = 'rc-toast';
    toast.innerHTML = `<span>${escapeHtml(message)}</span>`;

    container.appendChild(toast);
    setTimeout(() => {
        if (toast.parentElement) toast.remove();
    }, 4000);
}

function showUndoToast(message, onUndo) {
    const container = document.getElementById('rc-toast-container');
    if (!container) return;

    const toast = document.createElement('div');
    toast.className = 'rc-toast';
    toast.innerHTML = `
        <span>${escapeHtml(message)}</span>
        <button type="button" class="rc-toast-undo-btn">Undo</button>
    `;

    const undoBtn = toast.querySelector('.rc-toast-undo-btn');
    undoBtn?.addEventListener('click', () => {
        toast.remove();
        if (onUndo) onUndo();
    });

    container.appendChild(toast);
    setTimeout(() => {
        if (toast.parentElement) toast.remove();
    }, 6000);
}

function getInitials(name) {
    if (!name) return 'C';
    const parts = name.trim().split(/\s+/);
    if (parts.length === 1) return parts[0].substring(0, 2).toUpperCase();
    return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}

function truncate(str, maxLen) {
    if (!str || str.length <= maxLen) return str;
    return str.substring(0, maxLen).trim() + '...';
}

function escapeHtml(text) {
    if (!text) return '';
    return String(text)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}
