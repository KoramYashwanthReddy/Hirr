/**
 * Hiring Calibration & Decision Consensus Workspace Controller
 * Module 55 - HirrApp Collaborative Hiring Calibration
 * Zero-AI Fair Hiring Calibration Implementation
 */

import { calibrationApi } from './calibration.api.js';

let currentCompanyId = 1;
let currentApplicationId = null;
let currentWorkspace = null;

document.addEventListener('DOMContentLoaded', async () => {
    initCompanyContext();
    initUrlParams();
    setupEventListeners();
    await loadApplicationOptions();
    if (currentApplicationId) {
        await loadWorkspace(currentApplicationId);
    }
});

function initCompanyContext() {
    const storedCompanyId = localStorage.getItem('currentCompanyId') || localStorage.getItem('companyId');
    if (storedCompanyId) {
        currentCompanyId = parseInt(storedCompanyId, 10);
    }
}

function initUrlParams() {
    const urlParams = new URLSearchParams(window.location.search);
    const appId = urlParams.get('applicationId');
    if (appId) {
        currentApplicationId = parseInt(appId, 10);
    }
}

function setupEventListeners() {
    // Tabs Navigation
    document.querySelectorAll('.tab-button').forEach(btn => {
        btn.addEventListener('click', () => {
            const tabId = btn.getAttribute('data-tab');
            switchTab(tabId);
        });
    });

    // Application Selector
    const appSelect = document.getElementById('applicationSelect');
    if (appSelect) {
        appSelect.addEventListener('change', async (e) => {
            const val = e.target.value;
            if (val) {
                currentApplicationId = parseInt(val, 10);
                const url = new URL(window.location.href);
                url.searchParams.set('applicationId', currentApplicationId);
                window.history.pushState({}, '', url);
                await loadWorkspace(currentApplicationId);
            }
        });
    }

    // Refresh Workspace
    const btnRefresh = document.getElementById('btnRefreshWorkspace');
    if (btnRefresh) {
        btnRefresh.addEventListener('click', async () => {
            if (currentApplicationId) {
                await loadWorkspace(currentApplicationId);
            }
        });
    }

    // Modal Triggers
    const btnNewTopic = document.getElementById('btnNewTopic');
    if (btnNewTopic) {
        btnNewTopic.addEventListener('click', () => openModal('modalNewTopic'));
    }

    const btnNewAction = document.getElementById('btnNewAction');
    if (btnNewAction) {
        btnNewAction.addEventListener('click', () => openModal('modalNewAction'));
    }

    // Modal Close Buttons
    document.querySelectorAll('[data-close-modal]').forEach(btn => {
        btn.addEventListener('click', () => {
            document.querySelectorAll('.modal').forEach(m => m.classList.remove('active'));
        });
    });

    // Form: New Topic
    const formNewTopic = document.getElementById('formNewTopic');
    if (formNewTopic) {
        formNewTopic.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!currentWorkspace) return;
            try {
                const req = {
                    topicType: document.getElementById('topicType').value,
                    title: document.getElementById('topicTitle').value.trim(),
                    description: document.getElementById('topicDescription').value.trim()
                };
                await calibrationApi.createDiscussionTopic(currentCompanyId, currentWorkspace.id, req);
                closeAllModals();
                formNewTopic.reset();
                await loadDiscussions();
                await loadReadiness();
            } catch (err) {
                alert('Failed to create topic: ' + (err.message || err));
            }
        });
    }

    // Form: Add Comment
    const formAddComment = document.getElementById('formAddComment');
    if (formAddComment) {
        formAddComment.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!currentWorkspace) return;
            const topicId = document.getElementById('commentTopicId').value;
            try {
                const req = {
                    content: document.getElementById('commentContent').value.trim(),
                    agreement: document.getElementById('commentAgreement').value
                };
                await calibrationApi.addDiscussionComment(currentCompanyId, currentWorkspace.id, topicId, req);
                closeAllModals();
                formAddComment.reset();
                await loadDiscussions();
            } catch (err) {
                alert('Failed to add comment: ' + (err.message || err));
            }
        });
    }

    // Form: New Action Item
    const formNewAction = document.getElementById('formNewAction');
    if (formNewAction) {
        formNewAction.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!currentWorkspace) return;
            try {
                const assigneeVal = document.getElementById('actionAssigneeId').value;
                const dueDateVal = document.getElementById('actionDueDate').value;
                const req = {
                    description: document.getElementById('actionDescription').value.trim(),
                    assignedToUserId: assigneeVal ? parseInt(assigneeVal, 10) : null,
                    dueDate: dueDateVal || null
                };
                await calibrationApi.createActionItem(currentCompanyId, currentWorkspace.id, req);
                closeAllModals();
                formNewAction.reset();
                await loadActionItems();
                await loadReadiness();
            } catch (err) {
                alert('Failed to create action item: ' + (err.message || err));
            }
        });
    }

    // Form: Resolve Action Item
    const formResolveAction = document.getElementById('formResolveAction');
    if (formResolveAction) {
        formResolveAction.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!currentWorkspace) return;
            const actionId = document.getElementById('resolveActionId').value;
            try {
                const req = {
                    resolutionNotes: document.getElementById('actionResolutionNotes').value.trim()
                };
                await calibrationApi.resolveActionItem(currentCompanyId, currentWorkspace.id, actionId, req);
                closeAllModals();
                formResolveAction.reset();
                await loadActionItems();
                await loadReadiness();
            } catch (err) {
                alert('Failed to resolve action item: ' + (err.message || err));
            }
        });
    }

    // Form: Record Consensus
    const formRecordConsensus = document.getElementById('recordConsensusForm');
    if (formRecordConsensus) {
        formRecordConsensus.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!currentWorkspace) return;
            try {
                const req = {
                    consensusOutcome: document.getElementById('consensusOutcomeSelect').value,
                    summaryRationale: document.getElementById('consensusRationaleInput').value.trim(),
                    keyStrengths: document.getElementById('keyStrengthsInput').value.trim(),
                    primaryConcerns: document.getElementById('primaryConcernsInput').value.trim(),
                    conditions: document.getElementById('conditionsInput').value.trim()
                };
                currentWorkspace = await calibrationApi.recordConsensus(currentCompanyId, currentWorkspace.id, req);
                updateWorkspaceHeader(currentWorkspace);
                await loadConsensusHistory();
                await loadReadiness();
                alert('Calibration consensus successfully recorded.');
            } catch (err) {
                alert('Failed to record consensus: ' + (err.message || err));
            }
        });
    }

    // Button: Submit Official Hiring Decision (delegates to Module 24)
    const btnSubmitDecision = document.getElementById('btnSubmitOfficialDecision');
    if (btnSubmitDecision) {
        btnSubmitDecision.addEventListener('click', async () => {
            if (!currentWorkspace) return;
            if (!confirm('Are you sure you want to advance this calibration consensus to the official hiring decision process (Module 24)?')) {
                return;
            }
            try {
                btnSubmitDecision.disabled = true;
                btnSubmitDecision.innerHTML = '<i class="fa-solid fa-spinner fa-spin"></i> Submitting to Decision Engine...';
                const decision = await calibrationApi.submitOfficialDecision(currentCompanyId, currentWorkspace.id);
                alert(`Official hiring decision created successfully with status: ${decision.decision || 'SUBMITTED'}.`);
                await loadWorkspace(currentApplicationId);
            } catch (err) {
                alert('Failed to submit official decision: ' + (err.message || err));
            } finally {
                btnSubmitDecision.disabled = false;
                btnSubmitDecision.innerHTML = '<i class="fa-solid fa-paper-plane"></i> Submit Official Hiring Decision';
            }
        });
    }
}

function switchTab(tabId) {
    document.querySelectorAll('.tab-button').forEach(btn => {
        const isCurrent = btn.getAttribute('data-tab') === tabId;
        btn.classList.toggle('active', isCurrent);
        btn.setAttribute('aria-selected', isCurrent ? 'true' : 'false');
    });

    document.querySelectorAll('.tab-content').forEach(content => {
        content.classList.toggle('active', content.id === tabId);
    });
}

function openModal(modalId) {
    const modal = document.getElementById(modalId);
    if (modal) modal.classList.add('active');
}

function closeAllModals() {
    document.querySelectorAll('.modal').forEach(m => m.classList.remove('active'));
}

async function loadApplicationOptions() {
    try {
        const apps = await calibrationApi.getActiveApplications(currentCompanyId);
        const select = document.getElementById('applicationSelect');
        if (!select) return;

        select.innerHTML = '<option value="">Choose an active candidate...</option>';
        if (apps && apps.length > 0) {
            apps.forEach(app => {
                const opt = document.createElement('option');
                opt.value = app.id;
                opt.textContent = `#${app.id} - ${app.candidateName || 'Candidate'} (${app.jobTitle || 'Role'})`;
                if (currentApplicationId && app.id === currentApplicationId) {
                    opt.selected = true;
                }
                select.appendChild(opt);
            });
            if (!currentApplicationId && apps[0]) {
                currentApplicationId = apps[0].id;
                select.value = apps[0].id;
            }
        }
    } catch (e) {
        console.warn('Could not load application options:', e);
    }
}

async function loadWorkspace(applicationId) {
    try {
        currentWorkspace = await calibrationApi.getWorkspace(currentCompanyId, applicationId);
        updateWorkspaceHeader(currentWorkspace);

        // Load all tab data in parallel
        await Promise.all([
            loadMatrix(),
            loadReviewers(),
            loadDiscussions(),
            loadActionItems(),
            loadConsensusHistory(),
            loadReadiness()
        ]);
    } catch (err) {
        console.error('Error loading workspace:', err);
        alert('Could not load calibration workspace: ' + (err.message || err));
    }
}

function updateWorkspaceHeader(ws) {
    if (!ws) return;

    const candNameElem = document.getElementById('candidateNameDisplay');
    const jobTitleElem = document.getElementById('jobTitleDisplay');
    const consensusBadge = document.getElementById('consensusStatusBadge');
    const readinessBadge = document.getElementById('readinessStatusBadge');

    if (candNameElem) {
        candNameElem.textContent = ws.candidateAnonymized
            ? `Candidate: ${ws.candidateName} (Blind Mode)`
            : `Candidate: ${ws.candidateName}`;
    }

    if (jobTitleElem) {
        jobTitleElem.textContent = `Job: ${ws.jobTitle || 'Requisition'}`;
    }

    if (consensusBadge) {
        consensusBadge.textContent = (ws.consensusStatus || 'PENDING').replace(/_/g, ' ');
        consensusBadge.className = 'badge ' + getConsensusBadgeClass(ws.consensusStatus);
    }

    if (readinessBadge) {
        readinessBadge.textContent = (ws.decisionReadinessStatus || 'NOT_READY').replace(/_/g, ' ');
        readinessBadge.className = 'badge ' + (ws.decisionReadinessStatus === 'READY' ? 'badge-success' : 'badge-warning');
    }

    // Populate consensus form fields if previously recorded
    if (ws.consensusOutcome) {
        const outcomeSelect = document.getElementById('consensusOutcomeSelect');
        if (outcomeSelect) outcomeSelect.value = ws.consensusOutcome;
    }
    if (ws.consensusRationale) {
        const rationaleInput = document.getElementById('consensusRationaleInput');
        if (rationaleInput) rationaleInput.value = ws.consensusRationale;
    }
}

function getConsensusBadgeClass(status) {
    switch (status) {
        case 'CONSENSUS_REACHED':
        case 'READY_FOR_DECISION':
            return 'badge-success';
        case 'SPLIT_DECISION':
        case 'IN_DISCUSSION':
            return 'badge-warning';
        case 'DECISION_BLOCKED':
            return 'badge-danger';
        case 'SUBMITTED':
            return 'badge-info';
        default:
            return 'badge-secondary';
    }
}

async function loadMatrix() {
    if (!currentWorkspace) return;
    try {
        const matrix = await calibrationApi.getEvaluationMatrix(currentCompanyId, currentWorkspace.id);
        renderMatrixTable(matrix);
    } catch (e) {
        console.error('Failed to load matrix:', e);
    }
}

function renderMatrixTable(matrix) {
    const theadRow = document.getElementById('matrixTableHeader');
    const tbody = document.getElementById('matrixTableBody');
    const disparityBadge = document.getElementById('disparitySummaryBadge');

    if (!theadRow || !tbody) return;

    if (!matrix || !matrix.criteriaComparisons || matrix.criteriaComparisons.length === 0) {
        tbody.innerHTML = '<tr><td colspan="4" class="empty-state">No structured interview scorecards submitted yet for this candidate.</td></tr>';
        if (disparityBadge) disparityBadge.textContent = 'No Scorecards Available';
        return;
    }

    // Update disparity badge
    if (disparityBadge) {
        if (matrix.hasSignificantDisparities) {
            disparityBadge.className = 'badge badge-danger';
            disparityBadge.innerHTML = `<i class="fa-solid fa-triangle-exclamation"></i> Disparities Detected (${matrix.disparityCount})`;
        } else {
            disparityBadge.className = 'badge badge-success';
            disparityBadge.innerHTML = `<i class="fa-solid fa-circle-check"></i> Scoring Alignment Good`;
        }
    }

    // Rebuild header row with reviewer names
    const reviewers = matrix.reviewers || [];
    let headerHtml = `
        <th class="col-criterion">Evaluation Criterion</th>
        <th class="col-verdict">Consensus Verdict</th>
    `;
    reviewers.forEach(r => {
        headerHtml += `<th class="col-reviewer">${escapeHtml(r.reviewerName || 'Reviewer')}<br><small class="text-muted">${escapeHtml(r.roundName || 'Round')}</small></th>`;
    });
    theadRow.innerHTML = headerHtml;

    // Render criterion rows
    let bodyHtml = '';
    matrix.criteriaComparisons.forEach(crit => {
        const verdictBadge = getVerdictBadgeHtml(crit.verdict, crit.variance);
        bodyHtml += `
            <tr class="${crit.hasDisparity ? 'row-disparity' : ''}">
                <td class="col-criterion">
                    <strong>${escapeHtml(crit.criterionName)}</strong>
                    ${crit.variance != null ? `<div class="criterion-variance text-muted">Variance: ±${crit.variance.toFixed(1)} pts</div>` : ''}
                </td>
                <td class="col-verdict">${verdictBadge}</td>
        `;

        reviewers.forEach(r => {
            const assessment = crit.reviewerAssessments ? crit.reviewerAssessments[r.reviewerId] : null;
            if (assessment) {
                bodyHtml += `
                    <td class="col-reviewer-score">
                        <div class="score-pill">${assessment.rating != null ? assessment.rating + '/5' : '—'}</div>
                        ${assessment.notes ? `<div class="reviewer-notes" title="${escapeHtml(assessment.notes)}">${escapeHtml(assessment.notes)}</div>` : ''}
                    </td>
                `;
            } else {
                bodyHtml += `<td class="col-reviewer-score text-muted">—</td>`;
            }
        });

        bodyHtml += `</tr>`;
    });

    tbody.innerHTML = bodyHtml;
}

function getVerdictBadgeHtml(verdict, variance) {
    switch (verdict) {
        case 'AGREEMENT':
            return '<span class="verdict-badge verdict-agree"><i class="fa-solid fa-check"></i> Alignment</span>';
        case 'MINOR_VARIANCE':
            return `<span class="verdict-badge verdict-minor"><i class="fa-solid fa-circle-info"></i> Minor (±${variance})</span>`;
        case 'MATERIAL_DISAGREEMENT':
            return `<span class="verdict-badge verdict-danger"><i class="fa-solid fa-triangle-exclamation"></i> Disparity (±${variance})</span>`;
        case 'OPPOSING_RECOMMENDATIONS':
            return '<span class="verdict-badge verdict-opposing"><i class="fa-solid fa-arrows-split-up-and-left"></i> Opposing</span>';
        default:
            return '<span class="verdict-badge verdict-neutral">Pending</span>';
    }
}

async function loadReviewers() {
    if (!currentWorkspace) return;
    try {
        const reviewers = await calibrationApi.getReviewerProgress(currentCompanyId, currentWorkspace.id);
        renderReviewers(reviewers);
    } catch (e) {
        console.error('Failed to load reviewers:', e);
    }
}

function renderReviewers(reviewers) {
    const grid = document.getElementById('reviewersGrid');
    if (!grid) return;

    if (!reviewers || reviewers.length === 0) {
        grid.innerHTML = '<div class="empty-state">No interviewers scheduled or assigned yet for this candidate.</div>';
        return;
    }

    grid.innerHTML = reviewers.map(r => {
        const isComplete = r.progressState === 'COMPLETED';
        const statusBadgeClass = isComplete ? 'badge-success' : (r.progressState === 'CLARIFICATION_REQUESTED' ? 'badge-warning' : 'badge-secondary');

        return `
            <div class="reviewer-card ${isComplete ? 'card-complete' : 'card-pending'}">
                <div class="reviewer-card-header">
                    <div class="reviewer-meta">
                        <h4>${escapeHtml(r.reviewerName || 'Interviewer')}</h4>
                        <span class="round-name">${escapeHtml(r.roundName || 'Interview Round')}</span>
                    </div>
                    <span class="badge ${statusBadgeClass}">${(r.progressState || 'NOT_STARTED').replace(/_/g, ' ')}</span>
                </div>
                <div class="reviewer-card-body">
                    <div class="stat-row">
                        <span>Overall Recommendation:</span>
                        <strong>${r.recommendation ? escapeHtml(r.recommendation.replace(/_/g, ' ')) : '—'}</strong>
                    </div>
                    <div class="stat-row">
                        <span>Overall Score:</span>
                        <strong>${r.overallScore != null ? r.overallScore + ' / 5' : '—'}</strong>
                    </div>
                    ${r.submittedAt ? `<div class="stat-row text-muted"><small>Submitted: ${new Date(r.submittedAt).toLocaleDateString()}</small></div>` : ''}
                </div>
                <div class="reviewer-card-footer">
                    <button class="btn btn-sm btn-outline" onclick="window.requestClarification(${r.reviewerId}, '${escapeHtml(r.reviewerName)}')">
                        <i class="fa-solid fa-circle-question"></i> Request Clarification
                    </button>
                </div>
            </div>
        `;
    }).join('');
}

// Global clarification handler
window.requestClarification = function(reviewerId, reviewerName) {
    openModal('modalNewAction');
    const desc = document.getElementById('actionDescription');
    const assignee = document.getElementById('actionAssigneeId');
    if (desc) desc.value = `Follow-up clarification requested from ${reviewerName} regarding interview scorecard ratings.`;
    if (assignee) assignee.value = reviewerId;
};

async function loadDiscussions() {
    if (!currentWorkspace) return;
    try {
        const topics = await calibrationApi.getDiscussionTopics(currentCompanyId, currentWorkspace.id);
        renderDiscussions(topics);
    } catch (e) {
        console.error('Failed to load discussions:', e);
    }
}

function renderDiscussions(topics) {
    const list = document.getElementById('discussionList');
    const counter = document.getElementById('openDiscussionsCount');
    if (!list) return;

    if (!topics || topics.length === 0) {
        list.innerHTML = '<div class="empty-state">No structured calibration discussions started yet.</div>';
        if (counter) counter.textContent = '0';
        return;
    }

    const openCount = topics.filter(t => t.status === 'OPEN').length;
    if (counter) counter.textContent = openCount;

    list.innerHTML = topics.map(t => {
        const isOpen = t.status === 'OPEN';
        return `
            <div class="discussion-card ${isOpen ? 'topic-open' : 'topic-resolved'}">
                <div class="topic-header">
                    <div class="topic-title-group">
                        <span class="badge ${isOpen ? 'badge-primary' : 'badge-success'}">${escapeHtml(t.topicType || 'TOPIC')}</span>
                        <h3>${escapeHtml(t.title)}</h3>
                    </div>
                    <div class="topic-actions">
                        ${isOpen ? `
                            <button class="btn btn-sm btn-outline" onclick="window.resolveTopic(${t.id})">
                                <i class="fa-solid fa-check"></i> Resolve Topic
                            </button>
                        ` : '<span class="text-success"><i class="fa-solid fa-check-double"></i> Resolved</span>'}
                        <button class="btn btn-sm btn-primary" onclick="window.replyToTopic(${t.id})">
                            <i class="fa-solid fa-reply"></i> Add Comment
                        </button>
                    </div>
                </div>
                ${t.description ? `<p class="topic-desc">${escapeHtml(t.description)}</p>` : ''}
                
                <!-- Comments list -->
                <div class="comments-thread" id="comments-${t.id}">
                    ${renderComments(t.comments || [])}
                </div>
            </div>
        `;
    }).join('');
}

function renderComments(comments) {
    if (!comments || comments.length === 0) {
        return '<div class="no-comments text-muted">No comments yet.</div>';
    }
    return comments.map(c => `
        <div class="comment-bubble">
            <div class="comment-meta">
                <strong>${escapeHtml(c.authorName || 'Reviewer')}</strong>
                <span class="agreement-indicator badge ${getAgreementBadgeClass(c.agreement)}">${escapeHtml(c.agreement || 'NEUTRAL')}</span>
                <span class="comment-date">${c.createdAt ? new Date(c.createdAt).toLocaleDateString() : ''}</span>
            </div>
            <div class="comment-body">${escapeHtml(c.content)}</div>
        </div>
    `).join('');
}

function getAgreementBadgeClass(agreement) {
    switch (agreement) {
        case 'AGREE': return 'badge-success';
        case 'DISAGREE': return 'badge-danger';
        case 'SEEKING_CLARIFICATION': return 'badge-warning';
        default: return 'badge-secondary';
    }
}

window.replyToTopic = function(topicId) {
    const input = document.getElementById('commentTopicId');
    if (input) input.value = topicId;
    openModal('modalAddComment');
};

window.resolveTopic = async function(topicId) {
    const notes = prompt('Enter resolution summary for this topic:');
    if (notes && currentWorkspace) {
        try {
            await calibrationApi.resolveDiscussionTopic(currentCompanyId, currentWorkspace.id, topicId, { resolutionSummary: notes });
            await loadDiscussions();
            await loadReadiness();
        } catch (e) {
            alert('Could not resolve topic: ' + (e.message || e));
        }
    }
};

async function loadActionItems() {
    if (!currentWorkspace) return;
    try {
        const items = await calibrationApi.getActionItems(currentCompanyId, currentWorkspace.id);
        renderActionItems(items);
    } catch (e) {
        console.error('Failed to load action items:', e);
    }
}

function renderActionItems(items) {
    const list = document.getElementById('actionItemsList');
    const counter = document.getElementById('openActionsCount');
    if (!list) return;

    if (!items || items.length === 0) {
        list.innerHTML = '<div class="empty-state">No calibration action items currently assigned.</div>';
        if (counter) counter.textContent = '0';
        return;
    }

    const openCount = items.filter(a => a.status === 'PENDING').length;
    if (counter) counter.textContent = openCount;

    list.innerHTML = items.map(item => {
        const isPending = item.status === 'PENDING';
        return `
            <div class="action-item-card ${isPending ? 'action-pending' : 'action-resolved'}">
                <div class="action-info">
                    <div class="action-title-row">
                        <span class="badge ${isPending ? 'badge-warning' : 'badge-success'}">${item.status}</span>
                        <h4>${escapeHtml(item.description)}</h4>
                    </div>
                    <div class="action-meta text-muted">
                        ${item.assignedToName ? `<span>Assignee: <strong>${escapeHtml(item.assignedToName)}</strong></span> • ` : ''}
                        ${item.dueDate ? `<span>Due: ${item.dueDate}</span> • ` : ''}
                        <span>Created: ${item.createdAt ? new Date(item.createdAt).toLocaleDateString() : ''}</span>
                    </div>
                    ${item.resolutionNotes ? `<div class="resolution-notes"><strong>Resolution:</strong> ${escapeHtml(item.resolutionNotes)}</div>` : ''}
                </div>
                <div class="action-buttons">
                    ${isPending ? `
                        <button class="btn btn-sm btn-success" onclick="window.promptResolveAction(${item.id})">
                            <i class="fa-solid fa-check"></i> Mark Resolved
                        </button>
                    ` : ''}
                </div>
            </div>
        `;
    }).join('');
}

window.promptResolveAction = function(actionId) {
    const input = document.getElementById('resolveActionId');
    if (input) input.value = actionId;
    openModal('modalResolveAction');
};

async function loadConsensusHistory() {
    if (!currentWorkspace) return;
    try {
        const history = await calibrationApi.getConsensusHistory(currentCompanyId, currentWorkspace.id);
        renderConsensusHistory(history);
    } catch (e) {
        console.error('Failed to load consensus history:', e);
    }
}

function renderConsensusHistory(history) {
    const timeline = document.getElementById('consensusHistoryTimeline');
    if (!timeline) return;

    if (!history || history.length === 0) {
        timeline.innerHTML = '<div class="empty-state">No revisions recorded yet. Fill out the consensus form above to record team consensus.</div>';
        return;
    }

    timeline.innerHTML = history.map(item => `
        <div class="history-item">
            <div class="history-marker"></div>
            <div class="history-content">
                <div class="history-header">
                    <span class="badge badge-primary">${escapeHtml((item.consensusOutcome || '').replace(/_/g, ' '))}</span>
                    <span class="history-rev">Rev #${item.revisionNumber}</span>
                    <span class="history-date">${item.recordedAt ? new Date(item.recordedAt).toLocaleString() : ''}</span>
                    <span class="history-author">by ${escapeHtml(item.recordedByName || 'Hiring Lead')}</span>
                </div>
                <div class="history-rationale">${escapeHtml(item.summaryRationale || '')}</div>
                ${item.conditions ? `<div class="history-conditions"><strong>Conditions:</strong> ${escapeHtml(item.conditions)}</div>` : ''}
            </div>
        </div>
    `).join('');
}

async function loadReadiness() {
    if (!currentWorkspace) return;
    try {
        const readiness = await calibrationApi.getDecisionReadiness(currentCompanyId, currentWorkspace.id);
        renderReadiness(readiness);
    } catch (e) {
        console.error('Failed to load readiness:', e);
    }
}

function renderReadiness(readiness) {
    const summaryText = document.getElementById('readinessSummaryText');
    const btnSubmit = document.getElementById('btnSubmitOfficialDecision');

    if (!readiness) return;

    if (summaryText) {
        summaryText.textContent = readiness.readyForDecision
            ? 'All calibration guardrails met! The hiring panel is ready to submit an official hiring decision.'
            : `Blocked: ${readiness.blockers ? readiness.blockers.join(', ') : 'Prerequisites incomplete.'}`;
    }

    // Update Checklist items
    updateChecklistItem('chkEvaluations', readiness.completedReviewers >= readiness.totalAssignedReviewers && readiness.totalAssignedReviewers > 0,
        `Interview evaluations submitted (${readiness.completedReviewsRatio})`);
    
    updateChecklistItem('chkActionItems', readiness.unresolvedActionItemsCount === 0,
        `All action items resolved (${readiness.unresolvedActionItemsCount} open)`);
    
    updateChecklistItem('chkDiscussions', readiness.openDiscussionTopicsCount === 0,
        `All discussion topics resolved (${readiness.openDiscussionTopicsCount} open)`);
    
    updateChecklistItem('chkConsensus', readiness.consensusRecorded,
        readiness.consensusRecorded ? `Consensus recorded (${readiness.consensusOutcome})` : 'Consensus outcome required');

    // Enable/disable official submission button
    if (btnSubmit) {
        btnSubmit.disabled = !readiness.readyForDecision || readiness.officialDecisionExists;
        if (readiness.officialDecisionExists) {
            btnSubmit.innerHTML = `<i class="fa-solid fa-check"></i> Official Decision Already Submitted (${readiness.officialDecisionStatus})`;
            btnSubmit.className = 'btn btn-secondary btn-block';
        }
    }
}

function updateChecklistItem(id, isPassed, labelText) {
    const item = document.getElementById(id);
    if (!item) return;

    item.className = 'checklist-item ' + (isPassed ? 'passed' : 'failed');
    item.innerHTML = `
        <i class="fa-solid ${isPassed ? 'fa-circle-check text-success' : 'fa-circle-xmark text-danger'}"></i>
        <span>${escapeHtml(labelText)}</span>
    `;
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
