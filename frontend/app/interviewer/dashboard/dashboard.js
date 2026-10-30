import { dashboardApi } from './dashboard.api.js';
import { storage } from '/js/core/storage.js';

/**
 * Module 34: Interviewer Recommendations & Interview Preparation Dashboard
 */

// Application State
let currentDashboardData = null;
let currentRecommendations = [];
let interviewsState = {
    page: 0,
    size: 10,
    filter: '',
    search: '',
    totalPages: 1,
    totalElements: 0,
    requestSeq: 0
};

let activePrepInterviewId = null;
let activePrepDossier = null;

let activeEvalInterviewId = null;
let evalScores = {
    technicalScore: 4,
    communicationScore: 4,
    problemSolvingScore: 4,
    systemDesignScore: 4,
    recommendation: 'HIRE',
    feedback: ''
};

let searchDebounceTimer = null;

export async function initDashboard() {
    populateUserGreeting();
    setupEventListeners();
    await refreshAllData();
}

/**
 * Refreshes all metrics, recommendation feeds, and assigned interview rows.
 */
async function refreshAllData() {
    const refreshIcon = document.getElementById('iv-refresh-icon');
    if (refreshIcon) refreshIcon.style.animation = 'spin 1s linear infinite';

    try {
        await Promise.all([
            loadDashboardData(),
            loadRecommendedActions(document.getElementById('rec-filter-priority')?.value || ''),
            loadAssignedInterviews()
        ]);
    } finally {
        if (refreshIcon) refreshIcon.style.animation = '';
    }
}

function populateUserGreeting() {
    try {
        const user = storage.getUser();
        if (user) {
            const nameEl = document.getElementById('user-greeting-name');
            const firstName = (user.fullName || user.name || 'Interviewer').split(' ')[0];
            if (nameEl) nameEl.textContent = firstName;
        }
    } catch (e) {}
}

/**
 * Loads high-level dashboard metrics & overview.
 */
async function loadDashboardData() {
    try {
        const res = await dashboardApi.getDashboardMetrics();
        if (res && res.success && res.data) {
            currentDashboardData = res.data;
            renderKPIs(res.data.kpis);
            renderNextInterview(res.data.nextInterview);
            renderTodayInterviews(res.data.todayInterviewsList);
            renderPendingEvaluations(res.data.pendingEvaluationsList);
        }
    } catch (err) {
        console.error('Failed to load dashboard metrics:', err);
    }
}

/**
 * Loads Module 20 Interview Preparation Recommendations & Action Tasks.
 */
async function loadRecommendedActions(priority = '') {
    const container = document.getElementById('recommended-actions-container');
    if (!container) return;

    try {
        const res = await dashboardApi.getInterviewPrepRecommendations(null, priority);
        if (res && res.success && res.data) {
            currentRecommendations = res.data.content || [];
            renderRecommendedActions(currentRecommendations);
        } else {
            container.innerHTML = `
                <div style="text-align:center; padding:24px; color:#64748B;">
                    No pending preparation tasks or overdue evaluations.
                </div>
            `;
        }
    } catch (err) {
        console.error('Failed to load recommendations:', err);
        container.innerHTML = `
            <div style="text-align:center; padding:24px; color:#EF4444;">
                Failed to load interview recommendations. Please try refreshing.
            </div>
        `;
    }
}

/**
 * Loads the primary Assigned Interviews Slate with active filters, search, and pagination.
 */
async function loadAssignedInterviews() {
    const tbody = document.getElementById('assigned-interviews-tbody');
    if (!tbody) return;

    interviewsState.requestSeq++;
    const currentSeq = interviewsState.requestSeq;

    tbody.innerHTML = `
        <tr><td colspan="6" style="text-align:center; padding:28px; color:#64748B;">
            Loading assigned interviews...
        </td></tr>
    `;

    try {
        const res = await dashboardApi.getMyInterviews({
            page: interviewsState.page,
            size: interviewsState.size,
            filter: interviewsState.filter,
            search: interviewsState.search
        });

        if (currentSeq !== interviewsState.requestSeq) return;

        if (res && res.success && res.data) {
            const content = res.data.content || [];
            interviewsState.totalElements = res.data.totalElements || content.length;
            interviewsState.totalPages = res.data.totalPages || 1;

            updateTabCounts(res.data.totalElements);
            renderAssignedInterviews(content);
            renderPaginationControls();
        } else {
            tbody.innerHTML = `
                <tr><td colspan="6" style="text-align:center; padding:32px; color:#64748B;">
                    No assigned interviews found matching your criteria.
                </td></tr>
            `;
        }
    } catch (err) {
        if (currentSeq !== interviewsState.requestSeq) return;
        console.error('Failed to fetch assigned interviews:', err);
        tbody.innerHTML = `
            <tr><td colspan="6" style="text-align:center; padding:32px; color:#EF4444;">
                Failed to load assigned interviews. <button type="button" class="iv-btn secondary sm" onclick="window.retryLoadInterviews()">Retry</button>
            </td></tr>
        `;
    }
}

function updateTabCounts(total) {
    const tabAll = document.getElementById('tab-count-all');
    if (tabAll && !interviewsState.filter) tabAll.textContent = String(total);
}

function renderKPIs(kpis) {
    if (!kpis) return;
    const elToday = document.getElementById('kpi-today');
    const elUpcoming = document.getElementById('kpi-upcoming');
    const elPending = document.getElementById('kpi-pending');
    const elCompleted = document.getElementById('kpi-completed');
    const elTodaySub = document.getElementById('kpi-today-sub');
    const elPendingSub = document.getElementById('kpi-pending-sub');

    if (elToday) elToday.textContent = String(kpis.todayInterviews || 0);
    if (elUpcoming) elUpcoming.textContent = String(kpis.upcomingInterviews || 0);
    if (elPending) elPending.textContent = String(kpis.pendingEvaluations || 0);
    if (elCompleted) elCompleted.textContent = String(kpis.completedInterviews || 0);

    if (elTodaySub) elTodaySub.textContent = kpis.todayInterviews > 0 ? `${kpis.todayInterviews} scheduled for today` : 'No sessions today';
    if (elPendingSub) {
        if (kpis.pendingEvaluations > 0) {
            elPendingSub.textContent = `${kpis.pendingEvaluations} scorecard(s) awaiting completion`;
            elPendingSub.className = 'iv-kpi-sub text-amber';
        } else {
            elPendingSub.textContent = 'All evaluations submitted';
            elPendingSub.className = 'iv-kpi-sub text-success';
        }
    }

    const compRate = document.getElementById('metric-completion-rate');
    const progBar = document.getElementById('metric-progress-bar');
    const weekCount = document.getElementById('metric-week-count');
    const pendCards = document.getElementById('metric-pending-scorecards');

    const rate = kpis.interviewCompletionRate !== undefined ? kpis.interviewCompletionRate : 100;
    if (compRate) compRate.textContent = `${rate}%`;
    if (progBar) progBar.style.width = `${rate}%`;
    if (weekCount) weekCount.textContent = `${kpis.thisWeekCount || 0} Interviews`;
    if (pendCards) pendCards.textContent = `${kpis.pendingEvaluations || 0} Scorecards`;
}

function renderNextInterview(next) {
    const nextTime = document.getElementById('next-time');
    const nextCand = document.getElementById('next-candidate');
    const nextPos = document.getElementById('next-position');
    const nextRound = document.getElementById('next-round');
    const nextDur = document.getElementById('next-duration');
    const btnJoin = document.getElementById('btn-join-next');
    const btnPrep = document.getElementById('btn-prep-next');

    if (!next) {
        if (nextTime) nextTime.textContent = '--:--';
        if (nextCand) nextCand.textContent = 'No upcoming interviews';
        if (nextPos) nextPos.textContent = 'You currently have no sessions on your immediate docket.';
        if (btnJoin) btnJoin.style.display = 'none';
        if (btnPrep) btnPrep.style.display = 'none';
        return;
    }

    if (nextTime) nextTime.textContent = next.time || 'Upcoming';
    if (nextCand) nextCand.textContent = escapeHtml(next.candidateName);
    if (nextPos) nextPos.textContent = escapeHtml(next.position);
    if (nextRound) nextRound.textContent = escapeHtml(next.round || 'Technical Round');
    if (nextDur) nextDur.textContent = next.duration || '45 minutes';

    if (btnJoin) {
        btnJoin.style.display = 'inline-flex';
        btnJoin.onclick = () => openMeetingModal(next);
    }

    if (btnPrep) {
        btnPrep.style.display = 'inline-flex';
        btnPrep.onclick = () => window.openPrepModal(next.id);
    }
}

function renderRecommendedActions(recommendations) {
    const container = document.getElementById('recommended-actions-container');
    if (!container) return;

    if (!recommendations || recommendations.length === 0) {
        container.innerHTML = `
            <div style="text-align:center; padding:24px; background:#F8FAFC; border-radius:8px; border:1px dashed #CBD5E1; color:#059669; font-weight:600;">
                🎉 All interview preparation dossiers, rubrics, and feedback obligations are completely up to date!
            </div>
        `;
        return;
    }

    container.innerHTML = recommendations.map(rec => {
        const priorityColors = {
            CRITICAL: { bg: '#FEF2F2', border: '#FCA5A5', text: '#B91C1C', badge: '#DC2626' },
            HIGH: { bg: '#FFFBEB', border: '#FCD34D', text: '#B45309', badge: '#D97706' },
            MEDIUM: { bg: '#EFF6FF', border: '#93C5FD', text: '#1D4ED8', badge: '#2563EB' },
            LOW: { bg: '#F8FAFC', border: '#E2E8F0', text: '#475569', badge: '#64748B' }
        };
        const pStyle = priorityColors[rec.priority] || priorityColors.MEDIUM;

        const categoryLabels = {
            UPCOMING_INTERVIEW_PREPARATION: 'Preparation Required',
            INTERVIEWER_PREPARATION: 'Panel Briefing',
            CANDIDATE_PROFILE_REVIEW: 'Candidate Profile',
            JOB_REQUIREMENTS_REVIEW: 'Job Requirements',
            INTERVIEW_QUESTION_PREPARATION: 'Question Prompts',
            INTERVIEW_RUBRIC_REVIEW: 'Rubric Review',
            PENDING_INTERVIEW_FEEDBACK: 'Feedback Required',
            INTERVIEW_FEEDBACK_DEADLINE: 'Feedback SLA Breached',
            INTERVIEW_WORKFLOW_BLOCKER: 'Workflow Blocker',
            HIRING_DECISION_REVIEW: 'Hiring Decision'
        };
        const categoryLabel = categoryLabels[rec.prepCategory] || 'Hiring Action';
        const interviewId = rec.targetInterviewId || extractTargetId(rec.recommendationId);

        return `
            <div class="iv-action-card" style="display:flex; justify-content:space-between; align-items:center; padding:16px; border-radius:8px; background:${pStyle.bg}; border:1px solid ${pStyle.border}; box-shadow:0 1px 2px rgba(0,0,0,0.03); flex-wrap:wrap; gap:12px;">
                <div style="display:flex; flex-direction:column; gap:6px; flex:1; min-width:260px;">
                    <div style="display:flex; align-items:center; gap:8px; flex-wrap:wrap;">
                        <span style="font-size:0.75rem; font-weight:700; color:#FFFFFF; background:${pStyle.badge}; padding:2px 8px; border-radius:4px; text-transform:uppercase;">
                            ${escapeHtml(rec.priority || 'MEDIUM')}
                        </span>
                        <span style="font-size:0.75rem; font-weight:600; color:${pStyle.text}; background:#FFFFFF; border:1px solid ${pStyle.border}; padding:2px 8px; border-radius:4px;">
                            ${escapeHtml(categoryLabel)}
                        </span>
                        ${rec.roundType ? `<span style="font-size:0.75rem; font-weight:600; color:#475569; background:#E2E8F0; padding:2px 8px; border-radius:4px;">${escapeHtml(rec.roundType)}</span>` : ''}
                        ${rec.daysWaiting ? `<span style="font-size:0.75rem; color:#64748B;">⏱ ${rec.daysWaiting} day(s) waiting</span>` : ''}
                    </div>
                    <div style="font-size:0.95rem; font-weight:700; color:#0F172A;">
                        ${escapeHtml(rec.title || 'Interview Recommendation')}
                    </div>
                    <div style="font-size:0.875rem; color:#475569; line-height:1.4;">
                        ${escapeHtml(rec.explanation || '')}
                    </div>
                </div>
                <div style="display:flex; align-items:center; gap:8px; flex-shrink:0;">
                    ${interviewId ? `
                        <button type="button" class="iv-btn primary sm" onclick="window.openPrepModal(${interviewId})">
                            📋 Prepare
                        </button>
                    ` : ''}
                    ${rec.actionUrl ? `
                        <a href="${rec.actionUrl}" class="iv-btn secondary sm" style="text-decoration:none; white-space:nowrap;">
                            ${escapeHtml(rec.actionButtonText || 'Open Action')}
                        </a>
                    ` : ''}
                    <button type="button" class="iv-btn secondary sm btn-dismiss-rec" data-rec-id="${escapeHtml(rec.recommendationId)}" style="white-space:nowrap; border-color:#CBD5E1;">
                        Dismiss
                    </button>
                </div>
            </div>
        `;
    }).join('');

    // Attach dismiss handlers with undo support
    container.querySelectorAll('.btn-dismiss-rec').forEach(btn => {
        btn.onclick = async (e) => {
            const recId = e.currentTarget.getAttribute('data-rec-id');
            if (!recId) return;
            try {
                btn.disabled = true;
                btn.textContent = 'Dismissing...';
                await dashboardApi.dismissRecommendation(recId);
                showToast('Recommendation dismissed', 'info');
                await loadRecommendedActions(document.getElementById('rec-filter-priority')?.value || '');
            } catch (err) {
                console.error('Failed to dismiss recommendation:', err);
                btn.disabled = false;
                btn.textContent = 'Dismiss';
                showToast('Failed to dismiss recommendation', 'error');
            }
        };
    });
}

function extractTargetId(recId) {
    if (!recId) return null;
    const parts = recId.split(':');
    const last = parts[parts.length - 1];
    const parsed = parseInt(last, 10);
    return isNaN(parsed) ? null : parsed;
}

/**
 * Renders the assigned interviews table.
 */
function renderAssignedInterviews(interviews) {
    const tbody = document.getElementById('assigned-interviews-tbody');
    if (!tbody) return;

    if (!interviews || interviews.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="6" style="text-align:center; padding:32px; color:#64748B;">
                    No assigned interviews found for this view.
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = interviews.map(iv => {
        const candidateName = iv.candidateName || (iv.candidate && iv.candidate.name) || 'Candidate';
        const candidateId = iv.candidateId || (iv.candidate && iv.candidate.id) || 0;
        const initials = candidateName.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
        const jobTitle = iv.jobTitle || 'Software Engineer';
        const roundName = iv.round || iv.roundType || 'Technical';
        const typeName = iv.interviewType || 'Video';
        const statusName = iv.status || 'SCHEDULED';

        let dateStr = 'Scheduled';
        if (iv.scheduledAt) {
            try {
                const dt = new Date(iv.scheduledAt);
                dateStr = dt.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' }) +
                    ' • ' + dt.toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' });
            } catch (e) {
                dateStr = iv.scheduledAt;
            }
        } else if (iv.scheduledOn && iv.time) {
            dateStr = `${iv.scheduledOn} • ${iv.time}`;
        }

        const statusClass = statusName.toLowerCase();

        return `
            <tr>
                <td>
                    <div style="display:flex; align-items:center; gap:10px;">
                        <div class="candidate-avatar">${initials}</div>
                        <div>
                            <span class="candidate-name">${escapeHtml(candidateName)}</span>
                            <span class="candidate-sub">ID: #${iv.id}</span>
                        </div>
                    </div>
                </td>
                <td>
                    <div style="font-weight:600; color:#0F172A;">${escapeHtml(jobTitle)}</div>
                    <div style="font-size:0.75rem; color:#64748B;">${escapeHtml(iv.companyName || 'HirrApp Platform')}</div>
                </td>
                <td>
                    <span class="iv-tag" style="background:#EEF2FF; color:#4338CA;">${escapeHtml(roundName)}</span>
                    <span style="font-size:0.75rem; color:#64748B; margin-left:4px;">(${escapeHtml(typeName)})</span>
                </td>
                <td>
                    <div style="font-weight:600; color:#334155;">${dateStr}</div>
                    <div style="font-size:0.75rem; color:#64748B;">⏱ ${iv.durationMinutes || 45} mins</div>
                </td>
                <td>
                    <span class="status-badge ${statusClass}">${escapeHtml(statusName)}</span>
                </td>
                <td style="text-align: right;">
                    <div class="iv-action-btn-group">
                        <button type="button" class="iv-btn-sm iv-btn-prep" onclick="window.openPrepModal(${iv.id})" title="Candidate briefing, question prompts & rubric">
                            📋 Prepare
                        </button>
                        <button type="button" class="iv-btn-sm iv-btn-eval" onclick="window.openEvalModal(${iv.id}, '${escapeHtml(candidateName)}', '${escapeHtml(jobTitle)}')" title="Submit evaluation scorecard">
                            ⭐ Evaluate
                        </button>
                        ${iv.meetingLink ? `
                            <button type="button" class="iv-btn-sm iv-btn secondary" onclick="window.triggerJoinModal(${iv.id})" title="Join video room">
                                📹
                            </button>
                        ` : ''}
                        <a href="/app/interviewer/interview-details/interview-details.html?id=${iv.id}" class="iv-btn-sm iv-btn secondary" title="View full details">
                            🔍
                        </a>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

function renderPaginationControls() {
    const bar = document.getElementById('iv-pagination-bar');
    const info = document.getElementById('iv-page-info');
    const prevBtn = document.getElementById('iv-prev-btn');
    const nextBtn = document.getElementById('iv-next-btn');

    if (!bar) return;

    if (interviewsState.totalPages <= 1 && interviewsState.totalElements <= interviewsState.size) {
        bar.style.display = 'none';
        return;
    }

    bar.style.display = 'flex';
    const start = interviewsState.page * interviewsState.size + 1;
    const end = Math.min((interviewsState.page + 1) * interviewsState.size, interviewsState.totalElements);

    if (info) info.textContent = `Showing ${start}–${end} of ${interviewsState.totalElements} interviews`;
    if (prevBtn) prevBtn.disabled = interviewsState.page <= 0;
    if (nextBtn) nextBtn.disabled = interviewsState.page >= interviewsState.totalPages - 1;
}

function renderTodayInterviews(list) {
    const tbody = document.getElementById('today-interviews-tbody');
    if (!tbody) return;

    if (!list || list.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="6" style="text-align:center; padding:24px; color:#64748B;">
                    🎉 You currently have no interviews scheduled for today.
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = list.map(item => {
        const initials = item.candidateName.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
        return `
            <tr>
                <td><strong>${item.time}</strong></td>
                <td>
                    <div class="candidate-cell">
                        <div class="candidate-avatar">${initials}</div>
                        <div>
                            <span class="candidate-name">${escapeHtml(item.candidateName)}</span>
                            <span class="candidate-sub">ID: #${item.candidateId}</span>
                        </div>
                    </div>
                </td>
                <td>${escapeHtml(item.position)}</td>
                <td><span class="iv-tag">${escapeHtml(item.round)}</span></td>
                <td><span class="status-badge scheduled">${escapeHtml(item.status)}</span></td>
                <td style="text-align: right;">
                    <div style="display:flex; gap:6px; justify-content:flex-end;">
                        <button type="button" class="iv-btn-sm iv-btn-prep" onclick="window.openPrepModal(${item.id})">Prepare</button>
                        <button type="button" class="iv-btn primary sm" onclick="window.triggerJoinModal(${item.id})">Join</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

function renderPendingEvaluations(list) {
    const tbody = document.getElementById('pending-evaluations-tbody');
    if (!tbody) return;

    if (!list || list.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="5" style="text-align:center; padding:24px; color:#059669; font-weight:600;">
                    ✅ All evaluations submitted! You are completely caught up.
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = list.map(item => `
        <tr>
            <td><strong>${escapeHtml(item.candidateName)}</strong></td>
            <td>${escapeHtml(item.position)}</td>
            <td><span class="iv-tag">${escapeHtml(item.round)}</span></td>
            <td>${item.date}</td>
            <td style="text-align: right;">
                <button type="button" class="iv-btn primary sm" onclick="window.openEvalModal(${item.id}, '${escapeHtml(item.candidateName)}', '${escapeHtml(item.position)}')">
                    ⭐ Submit Scorecard
                </button>
            </td>
        </tr>
    `).join('');
}

/* ==========================================================================
   INTERVIEW PREPARATION WORKSPACE MODAL
   ========================================================================== */

window.openPrepModal = async function(interviewId) {
    const modal = document.getElementById('iv-prep-modal');
    if (!modal) return;

    activePrepInterviewId = interviewId;
    modal.style.display = 'flex';

    // Show initial skeleton
    document.getElementById('prep-candidate-name').textContent = 'Loading Candidate Briefing...';
    document.getElementById('prep-cand-headline').textContent = 'Fetching dossier...';
    document.getElementById('prep-cand-skills').innerHTML = '<span class="iv-skill-chip">Analyzing...</span>';
    document.getElementById('prep-questions-container').innerHTML = '<div style="color:#64748B; padding:12px;">Loading tailored question prompts...</div>';
    document.getElementById('prep-rubric-tbody').innerHTML = '<tr><td colspan="4" style="text-align:center; padding:16px;">Loading rubric dimensions...</td></tr>';

    try {
        const res = await dashboardApi.getPreparationDossier(interviewId);
        if (res && res.success && res.data) {
            activePrepDossier = res.data;
            populatePrepDossier(res.data);
        } else {
            showToast('Unable to load full prep dossier', 'error');
        }
    } catch (err) {
        console.error('Error fetching prep dossier:', err);
        showToast('Error loading preparation dossier', 'error');
    }
};

function populatePrepDossier(dossier) {
    document.getElementById('prep-candidate-name').textContent = dossier.candidateName || 'Candidate';
    document.getElementById('prep-job-title').textContent = dossier.jobTitle || 'Target Role';
    document.getElementById('prep-round-name').textContent = dossier.roundType || 'Technical Interview';

    let scheduleText = 'Scheduled Session';
    if (dossier.scheduledAt) {
        try {
            const dt = new Date(dossier.scheduledAt);
            scheduleText = dt.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' }) +
                ' • ' + dt.toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' }) +
                ` (${dossier.durationMinutes || 45} min)`;
        } catch (e) {
            scheduleText = dossier.scheduledAt;
        }
    }
    document.getElementById('prep-schedule-info').textContent = scheduleText;

    // Candidate Briefing
    document.getElementById('prep-cand-headline').textContent = dossier.candidateHeadline || 'Candidate Profile';
    document.getElementById('prep-cand-exp').textContent = `${dossier.yearsOfExperience || 2.0} years`;
    document.getElementById('prep-cand-bio').textContent = dossier.candidateBio || 'Candidate profile verified through application resume.';

    const skillsContainer = document.getElementById('prep-cand-skills');
    if (skillsContainer) {
        const skills = dossier.candidateSkills || [];
        if (skills.length > 0) {
            skillsContainer.innerHTML = skills.map(s => `<span class="iv-skill-chip">${escapeHtml(s)}</span>`).join('');
        } else {
            skillsContainer.innerHTML = '<span style="font-size:0.8rem; color:#64748B;">No explicit skills listed.</span>';
        }
    }

    // Job Requirements
    document.getElementById('prep-job-desc').textContent = dossier.jobDescription || 'Review candidate alignment with job requisition criteria.';
    const reqSkillsContainer = document.getElementById('prep-required-skills');
    if (reqSkillsContainer) {
        const reqSkills = dossier.requiredSkills || [];
        if (reqSkills.length > 0) {
            reqSkillsContainer.innerHTML = reqSkills.map(s => `<span class="iv-skill-chip" style="background:#ECFDF5; color:#047857; border-color:#A7F3D0;">${escapeHtml(s)}</span>`).join('');
        } else {
            reqSkillsContainer.innerHTML = '<span style="font-size:0.8rem; color:#64748B;">Standard role competencies apply.</span>';
        }
    }

    // Question Prompts
    const questionsContainer = document.getElementById('prep-questions-container');
    if (questionsContainer) {
        const prompts = dossier.questionPrompts || [];
        if (prompts.length > 0) {
            questionsContainer.innerHTML = prompts.map(p => {
                const diffClass = (p.difficulty || 'INTERMEDIATE').toLowerCase();
                return `
                    <div class="iv-question-prompt-card">
                        <div class="iv-question-header">
                            <span class="iv-question-category">${escapeHtml(p.category || 'Competency')} • ${escapeHtml(p.competency || 'Evaluation')}</span>
                            <span class="iv-difficulty-badge iv-diff-${diffClass}">${escapeHtml(p.difficulty || 'Intermediate')}</span>
                        </div>
                        <div class="iv-question-text">${escapeHtml(p.question || '')}</div>
                        ${p.whatToLookFor ? `
                            <div class="iv-question-lookfor">
                                <strong>What to Look For:</strong> ${escapeHtml(p.whatToLookFor)}
                            </div>
                        ` : ''}
                    </div>
                `;
            }).join('');
        } else {
            questionsContainer.innerHTML = '<div style="color:#64748B; font-size:0.85rem; padding:12px;">Standard behavioral and technical question bank applies.</div>';
        }
    }

    // Rubric Dimensions
    const rubricTbody = document.getElementById('prep-rubric-tbody');
    if (rubricTbody) {
        const dims = dossier.rubricDimensions || [];
        if (dims.length > 0) {
            rubricTbody.innerHTML = dims.map(d => `
                <tr>
                    <td>
                        <strong>${escapeHtml(d.name || 'Dimension')}</strong>
                        <div style="font-size:0.75rem; color:#64748B;">${escapeHtml(d.description || '')}</div>
                    </td>
                    <td>${escapeHtml(d.criteria1 || 'Foundational knowledge with notable gaps')}</td>
                    <td>${escapeHtml(d.criteria3 || 'Demonstrates clear proficiency and role competence')}</td>
                    <td>${escapeHtml(d.criteria5 || 'Exceptional mastery, architectural depth, and edge cases')}</td>
                </tr>
            `).join('');
        } else {
            rubricTbody.innerHTML = '<tr><td colspan="4" style="text-align:center; padding:16px; color:#64748B;">Standard 5-point evaluation rubric.</td></tr>';
        }
    }

    // Checklist State
    document.getElementById('chk-review-profile').checked = !!dossier.reviewedCandidateProfile;
    document.getElementById('chk-review-job').checked = !!dossier.reviewedJobRequirements;
    document.getElementById('chk-review-questions').checked = !!dossier.reviewedQuestions;
    document.getElementById('chk-review-rubric').checked = !!dossier.reviewedRubric;
    document.getElementById('prep-checklist-notes').value = dossier.checklistNotes || '';
    document.getElementById('checklist-save-status').style.display = 'none';
}

/**
 * Persistently saves checklist state to backend via PATCH.
 */
async function saveChecklistProgress() {
    if (!activePrepInterviewId) return;

    const btn = document.getElementById('btn-save-checklist');
    const statusLabel = document.getElementById('checklist-save-status');
    if (btn) btn.disabled = true;

    const payload = {
        reviewedCandidateProfile: document.getElementById('chk-review-profile').checked,
        reviewedJobRequirements: document.getElementById('chk-review-job').checked,
        reviewedQuestions: document.getElementById('chk-review-questions').checked,
        reviewedRubric: document.getElementById('chk-review-rubric').checked,
        notes: document.getElementById('prep-checklist-notes').value,
        markCompleted: false
    };

    try {
        const res = await dashboardApi.updatePrepChecklist(activePrepInterviewId, payload);
        if (res && res.success) {
            if (statusLabel) {
                statusLabel.style.display = 'inline';
                setTimeout(() => { statusLabel.style.display = 'none'; }, 3000);
            }
            showToast('Checklist progress saved', 'success');
        } else {
            showToast('Checklist update failed', 'error');
        }
    } catch (e) {
        console.error('Checklist save error:', e);
        showToast('Failed to save checklist', 'error');
    } finally {
        if (btn) btn.disabled = false;
    }
}

/* ==========================================================================
   SCORECARD EVALUATION MODAL & SUBMISSION
   ========================================================================== */

window.openEvalModal = async function(interviewId, candidateName, positionTitle) {
    const modal = document.getElementById('iv-eval-modal');
    if (!modal) return;

    activeEvalInterviewId = interviewId;
    document.getElementById('eval-cand-name').textContent = candidateName || 'Candidate';
    document.getElementById('eval-position-title').textContent = positionTitle || 'Position';

    // Reset score inputs
    evalScores = {
        technicalScore: 4,
        communicationScore: 4,
        problemSolvingScore: 4,
        systemDesignScore: 4,
        recommendation: 'HIRE',
        feedback: ''
    };

    syncEvalModalUI();
    document.getElementById('eval-feedback-text').value = '';
    modal.style.display = 'flex';

    // Check if evaluation already exists
    try {
        const existing = await dashboardApi.getEvaluation(interviewId);
        if (existing && existing.success && existing.data) {
            const data = existing.data;
            evalScores.technicalScore = data.technicalScore || 4;
            evalScores.communicationScore = data.communicationScore || 4;
            evalScores.problemSolvingScore = data.problemSolvingScore || 4;
            evalScores.systemDesignScore = data.systemDesignScore || 4;
            evalScores.recommendation = data.recommendation || 'HIRE';
            document.getElementById('eval-feedback-text').value = data.feedback || '';
            syncEvalModalUI();
            showToast('Loaded previously saved evaluation', 'info');
        }
    } catch (e) {}
};

function syncEvalModalUI() {
    // Sync dimension star buttons
    document.querySelectorAll('.iv-stars-container').forEach(container => {
        const dim = container.getAttribute('data-dimension');
        const score = evalScores[dim + 'Score'] || 4;
        container.querySelectorAll('.iv-star-btn').forEach(btn => {
            const val = parseInt(btn.getAttribute('data-val'), 10);
            btn.classList.toggle('selected', val === score);
        });
    });

    // Sync recommendation radio cards
    document.querySelectorAll('.iv-rec-radio-card').forEach(card => {
        const rec = card.getAttribute('data-rec');
        card.classList.toggle('selected', rec === evalScores.recommendation);
    });
}

async function handleEvaluationSubmit() {
    if (!activeEvalInterviewId) return;

    evalScores.feedback = document.getElementById('eval-feedback-text').value.trim();

    if (!evalScores.feedback) {
        showToast('Please provide detailed feedback notes before submitting', 'error');
        return;
    }

    const submitBtn = document.getElementById('btn-submit-eval');
    if (submitBtn) {
        submitBtn.disabled = true;
        submitBtn.textContent = 'Submitting Scorecard...';
    }

    try {
        const payload = {
            technicalScore: evalScores.technicalScore,
            communicationScore: evalScores.communicationScore,
            problemSolvingScore: evalScores.problemSolvingScore,
            systemDesignScore: evalScores.systemDesignScore,
            recommendation: evalScores.recommendation,
            feedback: evalScores.feedback
        };

        const res = await dashboardApi.submitEvaluation(activeEvalInterviewId, payload);
        if (res && res.success) {
            document.getElementById('iv-eval-modal').style.display = 'none';
            showToast('Scorecard evaluation submitted successfully!', 'success');
            await refreshAllData();
        } else {
            showToast(res.message || 'Evaluation submission failed', 'error');
        }
    } catch (e) {
        console.error('Failed to submit evaluation:', e);
        showToast(e.message || 'Failed to submit scorecard evaluation', 'error');
    } finally {
        if (submitBtn) {
            submitBtn.disabled = false;
            submitBtn.textContent = 'Submit Scorecard';
        }
    }
}

/* ==========================================================================
   MEETING MODAL & GLOBAL HELPERS
   ========================================================================== */

function openMeetingModal(interview) {
    const modal = document.getElementById('join-meeting-modal');
    if (!modal) return;
    document.getElementById('modal-candidate-name').textContent = interview.candidateName || 'Candidate';
    document.getElementById('modal-position-title').textContent = `${interview.position || 'Software Engineer'} — ${interview.round || 'Technical Round'}`;
    document.getElementById('modal-time-slot').textContent = `${interview.time || '10:30 AM'} (${interview.duration || '45 min'})`;
    document.getElementById('btn-open-meeting-link').href = interview.meetingUrl || '#';
    modal.style.display = 'flex';
}

window.triggerJoinModal = (interviewId) => {
    if (currentDashboardData && currentDashboardData.todayInterviewsList) {
        const found = currentDashboardData.todayInterviewsList.find(i => i.id === interviewId);
        if (found) {
            openMeetingModal(found);
            return;
        }
    }
    openMeetingModal({
        id: interviewId,
        candidateName: `Interview #${interviewId}`,
        position: 'Assigned Position',
        round: 'Panel Round',
        time: 'Scheduled',
        meetingUrl: `/app/interviewer/interview-details/interview-details.html?id=${interviewId}`
    });
};

window.retryLoadInterviews = () => {
    loadAssignedInterviews();
};

/* ==========================================================================
   EVENT LISTENERS SETUP
   ========================================================================== */

function setupEventListeners() {
    // Refresh button
    const refreshBtn = document.getElementById('btn-refresh-dashboard');
    if (refreshBtn) refreshBtn.onclick = () => refreshAllData();

    // Priority filter dropdown for recommendations
    const filterPriority = document.getElementById('rec-filter-priority');
    if (filterPriority) {
        filterPriority.onchange = () => loadRecommendedActions(filterPriority.value);
    }

    // Explorer Tabs (All, Upcoming, Today, Completed)
    document.querySelectorAll('.iv-tab-btn').forEach(btn => {
        btn.onclick = () => {
            document.querySelectorAll('.iv-tab-btn').forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            interviewsState.filter = btn.getAttribute('data-filter') || '';
            interviewsState.page = 0;
            loadAssignedInterviews();
        };
    });

    // Debounced Search
    const searchInput = document.getElementById('iv-search-input');
    if (searchInput) {
        searchInput.oninput = () => {
            clearTimeout(searchDebounceTimer);
            searchDebounceTimer = setTimeout(() => {
                interviewsState.search = searchInput.value.trim();
                interviewsState.page = 0;
                loadAssignedInterviews();
            }, 300);
        };
    }

    // Pagination
    const prevBtn = document.getElementById('iv-prev-btn');
    const nextBtn = document.getElementById('iv-next-btn');
    if (prevBtn) {
        prevBtn.onclick = () => {
            if (interviewsState.page > 0) {
                interviewsState.page--;
                loadAssignedInterviews();
            }
        };
    }
    if (nextBtn) {
        nextBtn.onclick = () => {
            if (interviewsState.page < interviewsState.totalPages - 1) {
                interviewsState.page++;
                loadAssignedInterviews();
            }
        };
    }

    // Prep Modal close & checklist save
    const closePrep = document.getElementById('close-prep-modal');
    if (closePrep) closePrep.onclick = () => { document.getElementById('iv-prep-modal').style.display = 'none'; };
    const btnSaveChecklist = document.getElementById('btn-save-checklist');
    if (btnSaveChecklist) btnSaveChecklist.onclick = saveChecklistProgress;

    // Eval Modal close & stars
    const closeEval = document.getElementById('close-eval-modal');
    const cancelEval = document.getElementById('btn-cancel-eval');
    if (closeEval) closeEval.onclick = () => { document.getElementById('iv-eval-modal').style.display = 'none'; };
    if (cancelEval) cancelEval.onclick = () => { document.getElementById('iv-eval-modal').style.display = 'none'; };

    // Star score buttons
    document.querySelectorAll('.iv-stars-container').forEach(container => {
        const dim = container.getAttribute('data-dimension');
        container.querySelectorAll('.iv-star-btn').forEach(btn => {
            btn.onclick = () => {
                const val = parseInt(btn.getAttribute('data-val'), 10);
                evalScores[dim + 'Score'] = val;
                container.querySelectorAll('.iv-star-btn').forEach(b => b.classList.remove('selected'));
                btn.classList.add('selected');
            };
        });
    });

    // Recommendation radio cards
    document.querySelectorAll('.iv-rec-radio-card').forEach(card => {
        card.onclick = () => {
            document.querySelectorAll('.iv-rec-radio-card').forEach(c => c.classList.remove('selected'));
            card.classList.add('selected');
            evalScores.recommendation = card.getAttribute('data-rec');
        };
    });

    // Submit evaluation
    const submitEvalBtn = document.getElementById('btn-submit-eval');
    if (submitEvalBtn) submitEvalBtn.onclick = handleEvaluationSubmit;

    // Meeting modal close
    const closeMeeting = document.getElementById('close-meeting-modal');
    const cancelMeeting = document.getElementById('btn-cancel-meeting');
    if (closeMeeting) closeMeeting.onclick = () => { document.getElementById('join-meeting-modal').style.display = 'none'; };
    if (cancelMeeting) cancelMeeting.onclick = () => { document.getElementById('join-meeting-modal').style.display = 'none'; };
}

/**
 * Toast Notification Utility
 */
function showToast(message, type = 'info', undoCallback = null) {
    const container = document.getElementById('iv-toast-container');
    if (!container) return;

    const toast = document.createElement('div');
    toast.className = 'iv-toast';
    toast.style.borderLeft = type === 'error' ? '4px solid #EF4444' :
        type === 'success' ? '4px solid #10B981' : '4px solid #3B82F6';

    const msgSpan = document.createElement('span');
    msgSpan.textContent = message;
    toast.appendChild(msgSpan);

    if (undoCallback) {
        const undoBtn = document.createElement('button');
        undoBtn.className = 'iv-toast-undo-btn';
        undoBtn.textContent = 'Undo';
        undoBtn.onclick = () => {
            undoCallback();
            toast.remove();
        };
        toast.appendChild(undoBtn);
    }

    container.appendChild(toast);
    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateY(12px)';
        toast.style.transition = 'all 0.3s ease';
        setTimeout(() => toast.remove(), 300);
    }, 4000);
}

/**
 * Safe HTML Escape to prevent XSS injection
 */
function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initDashboard);
} else {
    initDashboard();
}
