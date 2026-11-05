import { hiringManagerApi, authApi } from './api.js';
import { storage } from '/js/core/storage.js';
import '/js/core/logout-guard.js';

/**
 * Escapes untrusted text to prevent XSS injection.
 */
function escapeHtml(text) {
    if (text === null || text === undefined) return '';
    return String(text)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

/**
 * Returns score tier styling and human-readable label.
 */
function getScoreTier(score) {
    const num = Number(score) || 0;
    if (num >= 85) return { tier: 'EXCELLENT_MATCH', label: 'Excellent Match', css: 'rc-match-excellent' };
    if (num >= 70) return { tier: 'STRONG_MATCH', label: 'Strong Match', css: 'rc-match-strong' };
    if (num >= 55) return { tier: 'MODERATE_MATCH', label: 'Moderate Match', css: 'rc-match-moderate' };
    return { tier: 'DEVELOPING_FIT', label: 'Developing Match', css: 'rc-match-developing' };
}

/**
 * Module 33: Hiring Manager Dashboard State
 */
const state = {
    activeJobId: null,
    selectedJobObject: null,
    selectedStage: null,
    jobsList: [],
    candidateFilters: {
        query: '',
        location: '',
        minExperience: '',
        maxExperience: '',
        minScore: '',
        sortBy: 'COMPATIBILITY',
        sortDirection: 'DESC',
        page: 0,
        size: 10
    },
    candidateTotalPages: 0,
    candidateTotalElements: 0,
    requestSequence: 0,
    pendingDecisionAppId: null,
    searchDebounceTimer: null
};

/**
 * Shows temporary toast notification with optional Undo action.
 */
function showToast(message, onUndo = null, durationMs = 5000) {
    const container = document.getElementById('hm-toast-container');
    if (!container) return;

    const toast = document.createElement('div');
    toast.className = 'hm-toast';

    const textSpan = document.createElement('span');
    textSpan.textContent = message;
    toast.appendChild(textSpan);

    if (typeof onUndo === 'function') {
        const undoBtn = document.createElement('button');
        undoBtn.type = 'button';
        undoBtn.className = 'hm-toast-undo-btn';
        undoBtn.textContent = 'Undo';
        undoBtn.addEventListener('click', () => {
            onUndo();
            toast.remove();
        });
        toast.appendChild(undoBtn);
    }

    container.appendChild(toast);
    setTimeout(() => {
        if (toast.parentNode) {
            toast.remove();
        }
    }, durationMs);
}

/**
 * Verifies active session token.
 */
function verifyAuth() {
    const token = storage.getToken();
    if (!token) {
        try { storage.clearAuth(); } catch(e) {}
        window.location.replace('/auth/login/');
        return false;
    }
    return true;
}

/**
 * Initializes User Profile details in top navigation.
 */
function initUserProfile() {
    const user = storage.getUser() || {};
    const name = user.name || user.fullName || user.email || 'Hiring Manager';
    const role = user.role || 'HIRING_MANAGER';

    const displayNameEl = document.getElementById('user-display-name');
    if (displayNameEl) displayNameEl.textContent = name;

    const greetingTextEl = document.getElementById('user-greeting-text');
    if (greetingTextEl) greetingTextEl.textContent = `Welcome, ${name}`;

    const roleLabelEl = document.getElementById('user-role-label');
    if (roleLabelEl) roleLabelEl.textContent = role.replace(/_/g, ' ');

    const avatarInitEl = document.getElementById('user-avatar-init');
    if (avatarInitEl) {
        const initials = name.split(' ')
            .filter(Boolean)
            .map(part => part[0])
            .slice(0, 2)
            .join('')
            .toUpperCase() || 'HM';
        avatarInitEl.textContent = initials;
    }

    const logoutBtn = document.getElementById('btn-logout');
    if (logoutBtn) {
        logoutBtn.addEventListener('click', () => authApi.logout());
    }

    const profileMenu = document.getElementById('user-profile-menu');
    if (profileMenu) {
        profileMenu.style.cursor = 'pointer';
        profileMenu.addEventListener('click', (e) => {
            if (e.target.closest('#btn-logout')) return;
            window.location.href = '/app/hiring-manager/profile/';
        });
    }

    const sidebarProfileCard = document.querySelector('.sidebar-profile-card');
    if (sidebarProfileCard) {
        sidebarProfileCard.style.cursor = 'pointer';
        sidebarProfileCard.addEventListener('click', () => {
            window.location.href = '/app/hiring-manager/profile/';
        });
    }
}

/**
 * Loads authorized active job openings for the Hiring Manager requisition selector.
 */
async function loadJobPositions() {
    try {
        const res = await hiringManagerApi.getPositions(0, 50);
        const selector = document.getElementById('hm-requisition-selector');
        if (!selector) return;

        let jobs = [];
        if (res && res.success && res.data) {
            jobs = res.data.content || res.data || [];
        }

        state.jobsList = jobs;
        selector.innerHTML = '<option value="">All Requisitions (General Scope)</option>';

        jobs.forEach(job => {
            const opt = document.createElement('option');
            opt.value = job.id;
            opt.textContent = `${job.title || 'Untitled Opening'} (${job.location || 'Remote'})`;
            selector.appendChild(opt);
        });

        const navBadgeJobs = document.getElementById('nav-badge-jobs');
        if (navBadgeJobs) navBadgeJobs.textContent = String(jobs.length);

    } catch (err) {
        console.warn('Failed to load hiring manager job positions:', err);
    }
}

/**
 * Updates the Requisition Context Banner when a specific opening is chosen.
 */
function updateRequisitionBanner() {
    const banner = document.getElementById('hm-req-context-banner');
    if (!banner) return;

    if (!state.activeJobId) {
        banner.style.display = 'none';
        state.selectedJobObject = null;
        return;
    }

    const job = state.jobsList.find(j => String(j.id) === String(state.activeJobId));
    state.selectedJobObject = job || null;

    if (job) {
        banner.style.display = 'flex';
        document.getElementById('hm-banner-job-title').textContent = job.title || 'Requisition Opening';
        document.getElementById('hm-banner-job-dept').textContent = job.department || job.category || 'Engineering';
        document.getElementById('hm-banner-job-loc').textContent = `📍 ${job.location || 'Remote / Flexible'}`;
        document.getElementById('hm-banner-job-type').textContent = job.employmentType || 'Full-time';

        const skillsContainer = document.getElementById('hm-banner-skills-chips');
        skillsContainer.innerHTML = '';
        const skills = Array.isArray(job.requiredSkills) ? job.requiredSkills : 
                       (job.skills ? String(job.skills).split(',').map(s => s.trim()) : ['Java', 'Spring Boot', 'SQL']);

        skills.slice(0, 5).forEach(skill => {
            const chip = document.createElement('span');
            chip.className = 'hm-skill-chip matched';
            chip.textContent = skill;
            skillsContainer.appendChild(chip);
        });
    } else {
        banner.style.display = 'none';
    }
}

/**
 * Loads overview metrics and hiring pipeline stage distribution.
 */
async function loadDashboardStats() {
    try {
        const res = await hiringManagerApi.getDashboard();
        if (!res || !res.success || !res.data) return;

        const data = res.data;
        const openPositions = data.openPositions ?? 0;
        const totalCandidates = data.totalCandidates ?? 0;
        const pendingReviews = data.pendingReviews ?? 0;
        const totalInterviews = data.totalInterviews ?? 0;

        document.getElementById('kpi-positions').textContent = String(openPositions);
        document.getElementById('kpi-candidates').textContent = String(totalCandidates);
        document.getElementById('kpi-pending').textContent = String(pendingReviews);
        document.getElementById('kpi-interviews').textContent = String(totalInterviews);

        const navBadgeCandidates = document.getElementById('nav-badge-candidates');
        if (navBadgeCandidates) navBadgeCandidates.textContent = String(totalCandidates);

        const navBadgeInterviews = document.getElementById('nav-badge-interviews');
        if (navBadgeInterviews) navBadgeInterviews.textContent = String(totalInterviews);

        const navBadgeDecisions = document.getElementById('nav-badge-decisions');
        if (navBadgeDecisions) navBadgeDecisions.textContent = String(pendingReviews);

        // Render pipeline stage breakdown
        const pipeline = data.pipeline || {};
        const applied = Number(pipeline.APPLIED) || 0;
        const screening = Number(pipeline.SCREENING) || pendingReviews;
        const interview = Number(pipeline.INTERVIEW) || 0;
        const offer = Number(pipeline.OFFER) || 0;
        const hired = Number(pipeline.HIRED) || 0;
        const rejected = Number(pipeline.REJECTED) || 0;

        document.getElementById('stage-count-applied').textContent = String(applied);
        document.getElementById('stage-count-screening').textContent = String(screening);
        document.getElementById('stage-count-interview').textContent = String(interview);
        document.getElementById('stage-count-offer').textContent = String(offer);
        document.getElementById('stage-count-hired').textContent = String(hired);
        document.getElementById('stage-count-rejected').textContent = String(rejected);

        // Update progress bar widths proportional to counts
        const totalPipelineSum = Math.max(1, applied + screening + interview + offer + hired + rejected);
        const progressBar = document.getElementById('hm-pipeline-progress-bar');
        if (progressBar) {
            progressBar.innerHTML = `
                <div class="hm-pipeline-segment applied" style="width: ${(applied / totalPipelineSum * 100).toFixed(1)}%;" title="Applied: ${applied}"></div>
                <div class="hm-pipeline-segment screening" style="width: ${(screening / totalPipelineSum * 100).toFixed(1)}%;" title="Screening: ${screening}"></div>
                <div class="hm-pipeline-segment interview" style="width: ${(interview / totalPipelineSum * 100).toFixed(1)}%;" title="Interview: ${interview}"></div>
                <div class="hm-pipeline-segment offer" style="width: ${(offer / totalPipelineSum * 100).toFixed(1)}%;" title="Offer: ${offer}"></div>
                <div class="hm-pipeline-segment hired" style="width: ${(hired / totalPipelineSum * 100).toFixed(1)}%;" title="Hired: ${hired}"></div>
                <div class="hm-pipeline-segment rejected" style="width: ${(rejected / totalPipelineSum * 100).toFixed(1)}%;" title="Rejected: ${rejected}"></div>
            `;
        }

    } catch (err) {
        console.warn('Failed to load dashboard statistics:', err);
    }
}

/**
 * Loads operational bottlenecks radar from Module 19.
 */
async function loadBottlenecksRadar() {
    try {
        const res = await hiringManagerApi.getHiringActionsOverview();
        if (!res || !res.success || !res.data) return;

        const overview = res.data;
        const reviews = Number(overview.pendingReviewsCount) || 0;
        const feedback = Number(overview.pendingFeedbackCount) || 0;
        const blocked = Number(overview.blockedWorkflowsCount) || 0;
        const deadlines = Number(overview.upcomingDeadlinesCount) || 0;

        const elReviews = document.getElementById('bn-reviews-count');
        const elFeedback = document.getElementById('bn-feedback-count');
        const elBlocked = document.getElementById('bn-blocked-count');
        const elDeadlines = document.getElementById('bn-deadlines-count');

        if (elReviews) elReviews.textContent = String(reviews);
        if (elFeedback) elFeedback.textContent = String(feedback);
        if (elBlocked) elBlocked.textContent = String(blocked);
        if (elDeadlines) elDeadlines.textContent = String(deadlines);

        const cardReviews = document.getElementById('bn-card-reviews');
        if (cardReviews) cardReviews.classList.toggle('alert', reviews > 0);

        const cardFeedback = document.getElementById('bn-card-feedback');
        if (cardFeedback) cardFeedback.classList.toggle('alert', feedback > 0);

        const cardBlocked = document.getElementById('bn-card-blocked');
        if (cardBlocked) cardBlocked.classList.toggle('alert', blocked > 0);

        const cardDeadlines = document.getElementById('bn-card-deadlines');
        if (cardDeadlines) cardDeadlines.classList.toggle('alert', deadlines > 0);

    } catch (err) {
        console.warn('Failed to load bottleneck radar:', err);
    }
}

/**
 * Loads prioritized hiring action recommendations (Module 19 & 20).
 */
async function loadPrioritizedActions() {
    const container = document.getElementById('hm-actions-container');
    const badge = document.getElementById('hm-actions-badge');
    if (!container) return;

    try {
        const params = { page: 0, size: 6 };
        if (state.activeJobId) params.jobId = state.activeJobId;

        const [actionsRes, decisionsRes] = await Promise.allSettled([
            hiringManagerApi.getHiringActions(params),
            hiringManagerApi.getHiringManagerDecisions(0, 5)
        ]);

        let items = [];

        if (actionsRes.status === 'fulfilled' && actionsRes.value && actionsRes.value.data) {
            const content = actionsRes.value.data.content || actionsRes.value.data || [];
            items.push(...content);
        }

        if (decisionsRes.status === 'fulfilled' && decisionsRes.value && decisionsRes.value.data) {
            const decisions = decisionsRes.value.data.content || decisionsRes.value.data || [];
            items.push(...decisions);
        }

        if (badge) badge.textContent = `${items.length} Pending`;

        if (items.length === 0) {
            container.innerHTML = `
                <div style="text-align:center; padding:32px 16px; background:#F8FAFC; border:1px dashed #CBD5E1; border-radius:8px;">
                    <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="#10B981" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"></path><polyline points="22 4 12 14.01 9 11.01"></polyline></svg>
                    <div style="font-weight:700; color:var(--text-primary); margin-top:8px;">All Operational Queues are Clear!</div>
                    <div style="font-size:0.775rem; color:var(--text-muted); margin-top:2px;">No urgent review bottlenecks or overdue interview scorecards detected.</div>
                </div>
            `;
            return;
        }

        container.innerHTML = items.slice(0, 5).map(item => {
            const prio = (item.priority || 'MEDIUM').toUpperCase();
            let prioCss = 'hm-priority-medium';
            if (prio === 'CRITICAL') prioCss = 'hm-priority-critical';
            else if (prio === 'HIGH') prioCss = 'hm-priority-high';
            else if (prio === 'LOW') prioCss = 'hm-priority-low';

            const actionId = item.recommendationId || item.id || `action-${Math.random()}`;
            const title = escapeHtml(item.title || 'Hiring Action Required');
            const summary = escapeHtml(item.summary || item.explanation || 'Action required to maintain candidate SLA momentum.');
            const candName = escapeHtml(item.candidateName || 'Candidate');
            const reqTitle = escapeHtml(item.requisitionTitle || item.jobTitle || 'Active Opening');
            const daysWaiting = item.daysWaiting ? `${item.daysWaiting}d waiting` : '';
            const appId = item.applicationId || null;

            return `
                <div class="hm-action-card" id="action-card-${actionId}">
                    <div class="hm-action-left">
                        <span class="hm-action-priority-badge ${prioCss}">${prio}</span>
                        <div class="hm-action-info">
                            <div class="hm-action-title">${title}</div>
                            <div class="hm-action-desc">${summary}</div>
                            <div style="margin-top: 4px;">
                                ${candName ? `<span class="hm-action-meta-tag">👤 ${candName}</span>` : ''}
                                ${reqTitle ? `<span class="hm-action-meta-tag">💼 ${reqTitle}</span>` : ''}
                                ${daysWaiting ? `<span class="hm-action-meta-tag" style="color:#DC2626; font-weight:700;">⏱ ${daysWaiting}</span>` : ''}
                            </div>
                        </div>
                    </div>
                    <div class="hm-action-btn-group">
                        ${appId ? `
                            <button type="button" class="btn-primary-action" style="padding:6px 12px; font-size:0.775rem;" onclick="window.openDecisionModal(${appId}, '${candName}', '${reqTitle}')">
                                Take Action
                            </button>
                        ` : `
                            <a href="${item.actionUrl || item.deepLinkUrl || '/app/hiring-manager/candidates/'}" class="btn-primary-action" style="padding:6px 12px; font-size:0.775rem; text-decoration:none;">
                                ${item.actionButtonText || 'Review'}
                            </a>
                        `}
                        <button type="button" class="hm-refresh-btn" style="padding:6px 9px;" title="Dismiss recommendation" onclick="window.dismissAction('${actionId}')">✕</button>
                    </div>
                </div>
            `;
        }).join('');

    } catch (err) {
        console.warn('Failed to load prioritized actions:', err);
        container.innerHTML = `
            <div style="padding:16px; color:#DC2626; font-size:0.8rem; background:#FEF2F2; border-radius:8px;">
                Unable to load action recommendations at this time.
            </div>
        `;
    }
}

/**
 * Loads candidates in the executive review slate.
 */
async function loadCandidateApplications() {
    const tbody = document.getElementById('candidates-body');
    const pill = document.getElementById('candidates-slate-pill');
    if (!tbody) return;

    try {
        const res = await hiringManagerApi.getApplications(0, 10, state.selectedStage || '');
        let apps = [];
        if (res && res.success && res.data) {
            apps = res.data.content || res.data || [];
        }

        if (pill) pill.textContent = `${apps.length} Candidate${apps.length === 1 ? '' : 's'}`;

        if (apps.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="5" style="text-align: center; padding: 36px 16px; color: var(--text-muted);">
                        <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="2" style="margin-bottom:6px;"><circle cx="11" cy="11" r="8"></circle><line x1="21" y1="21" x2="16.65" y2="16.65"></line></svg>
                        <div style="font-weight: 600; color: var(--text-primary);">No candidate applications in this stage view</div>
                        <div style="font-size: 0.775rem; margin-top: 2px;">Try selecting another stage from the pipeline distribution bar above.</div>
                    </td>
                </tr>
            `;
            return;
        }

        tbody.innerHTML = apps.map(app => {
            const candName = escapeHtml(app.user ? (app.user.name || app.user.fullName || app.user.email) : `Candidate #${app.id}`);
            const jobTitle = escapeHtml(app.jobTitle || 'Software Engineer');
            const status = escapeHtml(app.status || 'APPLIED');
            const appliedDate = app.appliedDate || (app.createdAt ? String(app.createdAt).substring(0, 10) : 'Recent');

            return `
                <tr>
                    <td>
                        <div style="font-weight:700; color:var(--text-primary); font-size:0.875rem;">${candName}</div>
                        <div style="font-size:0.75rem; color:var(--text-muted);">${app.companyName || 'Acme Corp'} • ID #${app.id}</div>
                    </td>
                    <td>
                        <div style="font-weight:600; font-size:0.825rem;">${jobTitle}</div>
                    </td>
                    <td>
                        <span class="action-count-pill" style="background:#EFF6FF; color:#1D4ED8; font-weight:700;">
                            ${status}
                        </span>
                    </td>
                    <td style="font-size:0.8rem; color:var(--text-muted);">
                        ${appliedDate}
                    </td>
                    <td style="text-align: right;">
                        <button type="button" class="btn-toolbar-primary" style="padding:6px 12px; font-size:0.775rem;" onclick="window.openDecisionModal(${app.id}, '${candName}', '${jobTitle}')">
                            Make Decision
                        </button>
                    </td>
                </tr>
            `;
        }).join('');

    } catch (err) {
        console.warn('Failed to load candidate applications:', err);
        tbody.innerHTML = `
            <tr>
                <td colspan="5" style="text-align: center; padding: 24px; color: #DC2626;">
                    Failed to load candidate applications.
                </td>
            </tr>
        `;
    }
}

/**
 * Loads personalized candidate recommendations with compatibility scoring (Module 16 & 17 & 30).
 */
async function loadCandidateRecommendations() {
    const thisSequence = ++state.requestSequence;
    const tbody = document.getElementById('cand-recs-tbody');
    const badge = document.getElementById('cand-recs-badge');
    const paginationBar = document.getElementById('cand-pagination-bar');
    if (!tbody) return;

    // Show skeleton loading rows
    tbody.innerHTML = `
        <tr>
            <td colspan="6" style="padding: 24px; text-align: center; color: var(--text-muted);">
                <div class="hm-refresh-btn hm-spinning" style="display:inline-block; margin-bottom:6px;"></div>
                <div>Evaluating candidate pool and computing compatibility scores...</div>
            </td>
        </tr>
    `;

    try {
        const queryParams = {
            query: state.candidateFilters.query || undefined,
            location: state.candidateFilters.location || undefined,
            minExperience: state.candidateFilters.minExperience || undefined,
            maxExperience: state.candidateFilters.maxExperience || undefined,
            minScore: state.candidateFilters.minScore || undefined,
            sortBy: state.candidateFilters.sortBy || 'COMPATIBILITY',
            sortDirection: state.candidateFilters.sortDirection || 'DESC',
            page: state.candidateFilters.page || 0,
            size: state.candidateFilters.size || 10
        };

        if (state.activeJobId) {
            queryParams.jobId = state.activeJobId;
        }

        const res = await hiringManagerApi.getCandidateRecommendations(queryParams);

        if (thisSequence !== state.requestSequence) return; // Stale request protection

        let candidates = [];
        let totalElements = 0;
        let totalPages = 1;

        if (res && res.success && res.data) {
            candidates = res.data.content || res.data || [];
            totalElements = res.data.totalElements ?? candidates.length;
            totalPages = res.data.totalPages ?? 1;
        }

        state.candidateTotalElements = totalElements;
        state.candidateTotalPages = totalPages;

        if (badge) badge.textContent = `${totalElements} Candidate${totalElements === 1 ? '' : 's'}`;

        if (candidates.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="6" style="text-align: center; padding: 36px 16px; color: var(--text-muted);">
                        <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="2" style="margin-bottom:6px;"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"></path><circle cx="9" cy="7" r="4"></circle><path d="M23 21v-2a4 4 0 0 0-3-3.87"></path><path d="M16 3.13a4 4 0 0 1 0 7.75"></path></svg>
                        <div style="font-weight: 600; color: var(--text-primary);">No candidate recommendations match your criteria</div>
                        <div style="font-size: 0.775rem; margin-top: 2px;">Try adjusting your filters, location, or minimum match score.</div>
                    </td>
                </tr>
            `;
            if (paginationBar) paginationBar.style.display = 'none';
            return;
        }

        tbody.innerHTML = candidates.map(cand => {
            const candId = cand.candidateId || cand.id;
            const name = escapeHtml(cand.fullName || cand.name || 'Candidate Profile');
            const headline = escapeHtml(cand.headline || cand.currentRole || 'Software Professional');
            const location = escapeHtml(cand.location || 'Remote / Flexible');
            const exp = cand.yearsOfExperience != null ? `${Number(cand.yearsOfExperience).toFixed(1)} yrs` : '2.0 yrs';
            const score = Number(cand.compatibilityScore || cand.score || 0).toFixed(0);
            const scoreMeta = getScoreTier(score);
            const isSaved = Boolean(cand.isSaved);
            const hasApplied = Boolean(cand.hasApplied);

            const matchedSkills = Array.isArray(cand.matchedSkills) ? cand.matchedSkills : [];
            const verifiedSkills = Array.isArray(cand.verifiedSkills) ? cand.verifiedSkills : [];
            const missingSkills = Array.isArray(cand.missingSkills) ? cand.missingSkills : [];
            const explanation = escapeHtml(cand.matchExplanation || '');

            return `
                <tr id="cand-row-${candId}">
                    <td>
                        <div class="hm-cand-cell">
                            <div class="hm-cand-avatar">${name[0] || 'C'}</div>
                            <div>
                                <a href="/app/recruiter/candidate-profile/candidate-profile.html?id=${candId}" class="hm-cand-name">${name}</a>
                                <div class="hm-cand-headline">${headline}</div>
                                <div style="font-size:0.7rem; color:var(--text-muted); margin-top:2px;">📍 ${location}</div>
                            </div>
                        </div>
                    </td>
                    <td>
                        <div style="font-weight:700; font-size:0.85rem; color:var(--text-primary);">${exp}</div>
                        <div style="font-size:0.7rem; color:var(--text-muted);">Career Tenure</div>
                    </td>
                    <td>
                        <div style="display:flex; gap:4px; flex-wrap:wrap; max-width:280px;">
                            ${matchedSkills.slice(0, 3).map(s => `<span class="hm-skill-chip matched">✓ ${escapeHtml(s)}</span>`).join('')}
                            ${verifiedSkills.filter(s => !matchedSkills.includes(s)).slice(0, 2).map(s => `<span class="hm-skill-chip">${escapeHtml(s)}</span>`).join('')}
                            ${missingSkills.slice(0, 1).map(s => `<span class="hm-skill-chip missing">✕ ${escapeHtml(s)}</span>`).join('')}
                        </div>
                        ${explanation ? `<div class="hm-explanation-box">"${explanation}"</div>` : ''}
                    </td>
                    <td>
                        <span class="hm-match-badge ${scoreMeta.css}">
                            <span>●</span>
                            <span>${score}% Match</span>
                        </span>
                        <div style="font-size:0.675rem; color:var(--text-muted); margin-top:2px;">${scoreMeta.label}</div>
                    </td>
                    <td>
                        ${hasApplied ? `
                            <span class="action-count-pill" style="background:#ECFDF5; color:#047857;">Applied to Role</span>
                        ` : `
                            <span class="action-count-pill" style="background:#F1F5F9; color:#475569;">Discovered Talent</span>
                        `}
                    </td>
                    <td style="text-align: right;">
                        <div style="display:inline-flex; gap:6px; align-items:center;">
                            <button type="button" class="hm-btn-save ${isSaved ? 'saved' : ''}" id="save-btn-${candId}" title="${isSaved ? 'Shortlisted' : 'Save / Shortlist'}" onclick="window.toggleSaveCandidate(${candId}, ${state.activeJobId || 'null'})">
                                ${isSaved ? '★' : '☆'}
                            </button>
                            <a href="/app/recruiter/candidate-profile/candidate-profile.html?id=${candId}" class="btn-toolbar-secondary" style="padding:5px 8px; font-size:0.75rem; text-decoration:none;" title="View Profile">
                                Profile
                            </a>
                            <a href="/app/recruiter/interview-scheduling/interview-scheduling.html?candidateId=${candId}${state.activeJobId ? '&jobId=' + state.activeJobId : ''}" class="btn-toolbar-primary" style="padding:5px 8px; font-size:0.75rem; text-decoration:none;" title="Schedule Interview">
                                Schedule
                            </a>
                            <button type="button" class="hm-refresh-btn" style="padding:5px 8px; font-size:0.75rem;" title="Dismiss candidate" onclick="window.dismissCandidate(${candId})">
                                ✕
                            </button>
                        </div>
                    </td>
                </tr>
            `;
        }).join('');

        // Update pagination controls
        if (paginationBar) {
            paginationBar.style.display = totalElements > 0 ? 'flex' : 'none';
            const page = state.candidateFilters.page;
            const size = state.candidateFilters.size;
            const start = page * size + 1;
            const end = Math.min((page + 1) * size, totalElements);
            document.getElementById('cand-page-info').textContent = `Showing ${start}–${end} of ${totalElements} recommended candidates`;
            document.getElementById('cand-prev-btn').disabled = page <= 0;
            document.getElementById('cand-next-btn').disabled = page >= totalPages - 1;
        }

    } catch (err) {
        console.warn('Failed to load candidate recommendations:', err);
        tbody.innerHTML = `
            <tr>
                <td colspan="6" style="text-align: center; padding: 24px; color: #DC2626;">
                    Unable to load candidate recommendations. Please verify network connectivity.
                </td>
            </tr>
        `;
    }
}

/**
 * Window Global Actions: Shortlist, Dismiss, Decision Modal
 */
window.toggleSaveCandidate = async (candidateId, jobId) => {
    const btn = document.getElementById(`save-btn-${candidateId}`);
    const wasSaved = btn ? btn.classList.contains('saved') : false;

    // Optimistic toggle
    if (btn) {
        btn.classList.toggle('saved', !wasSaved);
        btn.textContent = !wasSaved ? '★' : '☆';
    }

    try {
        if (wasSaved) {
            await hiringManagerApi.unsaveCandidate(candidateId);
            showToast('Candidate removed from your shortlist', async () => {
                await hiringManagerApi.saveCandidate(candidateId, jobId);
                if (btn) { btn.classList.add('saved'); btn.textContent = '★'; }
            });
        } else {
            await hiringManagerApi.saveCandidate(candidateId, jobId);
            showToast('Candidate added to your executive shortlist', async () => {
                await hiringManagerApi.unsaveCandidate(candidateId);
                if (btn) { btn.classList.remove('saved'); btn.textContent = '☆'; }
            });
        }
    } catch (err) {
        // Rollback
        if (btn) {
            btn.classList.toggle('saved', wasSaved);
            btn.textContent = wasSaved ? '★' : '☆';
        }
        showToast('Failed to update candidate shortlist status.');
    }
};

window.dismissCandidate = async (candidateId) => {
    const row = document.getElementById(`cand-row-${candidateId}`);
    if (row) row.style.display = 'none';

    try {
        await hiringManagerApi.dismissCandidate(candidateId, { jobId: state.activeJobId || undefined });
        showToast('Candidate recommendation dismissed', () => {
            if (row) row.style.display = '';
        });
    } catch (err) {
        if (row) row.style.display = '';
        showToast('Failed to dismiss candidate recommendation.');
    }
};

window.dismissAction = async (actionId) => {
    const card = document.getElementById(`action-card-${actionId}`);
    if (card) card.style.display = 'none';

    try {
        await hiringManagerApi.dismissHiringAction(actionId);
        showToast('Action recommendation dismissed', () => {
            if (card) card.style.display = '';
        });
    } catch (err) {
        if (card) card.style.display = '';
        showToast('Failed to dismiss action recommendation.');
    }
};

window.openDecisionModal = (applicationId, candidateName, jobTitle) => {
    state.pendingDecisionAppId = applicationId;
    document.getElementById('modal-app-subtitle').textContent = `${candidateName} • ${jobTitle}`;
    document.getElementById('modal-decision-notes').value = '';
    document.getElementById('hm-decision-modal').style.display = 'flex';
};

/**
 * Attaches DOM Event Listeners.
 */
function attachEventListeners() {
    // Requisition selector change
    const reqSelector = document.getElementById('hm-requisition-selector');
    if (reqSelector) {
        reqSelector.addEventListener('change', (e) => {
            state.activeJobId = e.target.value || null;
            state.candidateFilters.page = 0;
            updateRequisitionBanner();
            loadPrioritizedActions();
            loadCandidateRecommendations();
        });
    }

    // Clear requisition banner button
    const clearReqBtn = document.getElementById('hm-clear-req-btn');
    if (clearReqBtn) {
        clearReqBtn.addEventListener('click', () => {
            state.activeJobId = null;
            if (reqSelector) reqSelector.value = '';
            updateRequisitionBanner();
            loadPrioritizedActions();
            loadCandidateRecommendations();
        });
    }

    // Refresh dashboard button
    const refreshBtn = document.getElementById('btn-refresh-dashboard');
    if (refreshBtn) {
        refreshBtn.addEventListener('click', async () => {
            const icon = document.getElementById('hm-refresh-icon');
            if (icon) icon.classList.add('hm-spinning');
            await Promise.allSettled([
                loadDashboardStats(),
                loadBottlenecksRadar(),
                loadPrioritizedActions(),
                loadCandidateApplications(),
                loadCandidateRecommendations()
            ]);
            if (icon) icon.classList.remove('hm-spinning');
            showToast('Dashboard refreshed with latest intelligence.');
        });
    }

    // Pipeline stage pill clicks
    const stagePills = document.querySelectorAll('.hm-stage-pill');
    const clearStageFilterBtn = document.getElementById('btn-clear-stage-filter');

    stagePills.forEach(pill => {
        pill.addEventListener('click', () => {
            const stage = pill.getAttribute('data-stage');
            if (state.selectedStage === stage) {
                state.selectedStage = null;
                pill.classList.remove('active');
                if (clearStageFilterBtn) clearStageFilterBtn.style.display = 'none';
            } else {
                stagePills.forEach(p => p.classList.remove('active'));
                state.selectedStage = stage;
                pill.classList.add('active');
                if (clearStageFilterBtn) clearStageFilterBtn.style.display = 'inline-block';
            }
            loadCandidateApplications();
        });
    });

    if (clearStageFilterBtn) {
        clearStageFilterBtn.addEventListener('click', () => {
            state.selectedStage = null;
            stagePills.forEach(p => p.classList.remove('active'));
            clearStageFilterBtn.style.display = 'none';
            loadCandidateApplications();
        });
    }

    // Candidate Search Input (debounced)
    const searchInput = document.getElementById('cand-search-input');
    if (searchInput) {
        searchInput.addEventListener('input', (e) => {
            clearTimeout(state.searchDebounceTimer);
            state.searchDebounceTimer = setTimeout(() => {
                state.candidateFilters.query = e.target.value.trim();
                state.candidateFilters.page = 0;
                loadCandidateRecommendations();
            }, 300);
        });
    }

    // Filters & Sorting
    const locFilter = document.getElementById('cand-loc-filter');
    if (locFilter) {
        locFilter.addEventListener('change', (e) => {
            state.candidateFilters.location = e.target.value;
            state.candidateFilters.page = 0;
            loadCandidateRecommendations();
        });
    }

    const expFilter = document.getElementById('cand-exp-filter');
    if (expFilter) {
        expFilter.addEventListener('change', (e) => {
            const val = e.target.value;
            if (!val) {
                state.candidateFilters.minExperience = '';
                state.candidateFilters.maxExperience = '';
            } else if (val === '0-2') {
                state.candidateFilters.minExperience = 0;
                state.candidateFilters.maxExperience = 2;
            } else if (val === '2-5') {
                state.candidateFilters.minExperience = 2;
                state.candidateFilters.maxExperience = 5;
            } else if (val === '5-8') {
                state.candidateFilters.minExperience = 5;
                state.candidateFilters.maxExperience = 8;
            } else if (val === '8-') {
                state.candidateFilters.minExperience = 8;
                state.candidateFilters.maxExperience = '';
            }
            state.candidateFilters.page = 0;
            loadCandidateRecommendations();
        });
    }

    const scoreFilter = document.getElementById('cand-score-filter');
    if (scoreFilter) {
        scoreFilter.addEventListener('change', (e) => {
            state.candidateFilters.minScore = e.target.value;
            state.candidateFilters.page = 0;
            loadCandidateRecommendations();
        });
    }

    const sortSelect = document.getElementById('cand-sort-select');
    if (sortSelect) {
        sortSelect.addEventListener('change', (e) => {
            const [sortBy, sortDir] = e.target.value.split(':');
            state.candidateFilters.sortBy = sortBy;
            state.candidateFilters.sortDirection = sortDir || 'DESC';
            state.candidateFilters.page = 0;
            loadCandidateRecommendations();
        });
    }

    const resetBtn = document.getElementById('cand-reset-btn');
    if (resetBtn) {
        resetBtn.addEventListener('click', () => {
            state.candidateFilters = {
                query: '',
                location: '',
                minExperience: '',
                maxExperience: '',
                minScore: '',
                sortBy: 'COMPATIBILITY',
                sortDirection: 'DESC',
                page: 0,
                size: 10
            };
            if (searchInput) searchInput.value = '';
            if (locFilter) locFilter.value = '';
            if (expFilter) expFilter.value = '';
            if (scoreFilter) scoreFilter.value = '';
            if (sortSelect) sortSelect.value = 'COMPATIBILITY:DESC';
            loadCandidateRecommendations();
        });
    }

    // Pagination buttons
    const prevBtn = document.getElementById('cand-prev-btn');
    if (prevBtn) {
        prevBtn.addEventListener('click', () => {
            if (state.candidateFilters.page > 0) {
                state.candidateFilters.page--;
                loadCandidateRecommendations();
            }
        });
    }

    const nextBtn = document.getElementById('cand-next-btn');
    if (nextBtn) {
        nextBtn.addEventListener('click', () => {
            if (state.candidateFilters.page < state.candidateTotalPages - 1) {
                state.candidateFilters.page++;
                loadCandidateRecommendations();
            }
        });
    }

    // Decision Modal controls
    const modal = document.getElementById('hm-decision-modal');
    const closeBtn = document.getElementById('btn-close-decision-modal');
    const cancelBtn = document.getElementById('btn-cancel-decision-modal');
    const submitBtn = document.getElementById('btn-submit-decision-modal');

    const closeModal = () => {
        if (modal) modal.style.display = 'none';
        state.pendingDecisionAppId = null;
    };

    if (closeBtn) closeBtn.addEventListener('click', closeModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeModal);

    if (submitBtn) {
        submitBtn.addEventListener('click', async () => {
            if (!state.pendingDecisionAppId) return;

            const selectedRadio = document.querySelector('input[name="hiringDecision"]:checked');
            const status = selectedRadio ? selectedRadio.value : 'OFFER';
            const feedback = document.getElementById('modal-decision-notes').value.trim();

            submitBtn.disabled = true;
            submitBtn.textContent = 'Saving...';

            try {
                const res = await hiringManagerApi.submitDecision(state.pendingDecisionAppId, status, feedback);
                if (res && res.success) {
                    showToast(`Decision recorded: ${status}`);
                    closeModal();
                    loadDashboardStats();
                    loadBottlenecksRadar();
                    loadPrioritizedActions();
                    loadCandidateApplications();
                } else {
                    showToast('Failed to submit decision: ' + (res.message || 'Server error'));
                }
            } catch (err) {
                showToast('Network error while saving decision.');
            } finally {
                submitBtn.disabled = false;
                submitBtn.textContent = 'Save Decision';
            }
        });
    }

    // Global Topbar Search Navigation (Module 39)
    const hmGlobalSearch = document.getElementById('hm-global-search');
    if (hmGlobalSearch) {
        hmGlobalSearch.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') {
                const q = hmGlobalSearch.value.trim();
                if (q) {
                    window.location.href = `/app/user/search/search.html?q=${encodeURIComponent(q)}`;
                }
            }
        });

        // Global Ctrl+K / Cmd+K shortcut
        document.addEventListener('keydown', (e) => {
            if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
                e.preventDefault();
                hmGlobalSearch.focus();
                hmGlobalSearch.select();
            }
        });
    }
}

/**
 * Module Entry Point
 */
async function initHiringManagerDashboard() {
    if (!verifyAuth()) return;

    initUserProfile();
    attachEventListeners();

    await loadJobPositions();
    await Promise.allSettled([
        loadDashboardStats(),
        loadBottlenecksRadar(),
        loadPrioritizedActions(),
        loadCandidateApplications(),
        loadCandidateRecommendations()
    ]);
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initHiringManagerDashboard);
} else {
    initHiringManagerDashboard();
}
