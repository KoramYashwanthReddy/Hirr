import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { pipelineApi } from './pipeline.api.js';

let pipelineData = { stages: [], candidates: [], columns: [] };
let activeJobId = null;
let currentView = 'BOARD'; // 'BOARD' or 'LIST'
let selectedAppIds = new Set();
let activeCollabApp = null;

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    const urlParams = new URLSearchParams(window.location.search);
    activeJobId = urlParams.get('jobId') || urlParams.get('job_id');

    const initialParams = {};
    if (activeJobId) {
        initialParams.jobId = activeJobId;
        const jobBadge = document.getElementById('pipeline-job-badge');
        if (jobBadge) {
            jobBadge.textContent = `Job: #${activeJobId}`;
            jobBadge.style.display = 'inline-block';
        }
        const jobInput = document.getElementById('filter-job-id');
        if (jobInput) jobInput.value = activeJobId;
    }

    await loadPipeline(initialParams);
    setupEventListeners();
});

async function loadPipeline(params = {}, append = false) {
    const finalParams = { ...params };
    if (activeJobId && !finalParams.jobId) {
        finalParams.jobId = activeJobId;
    }

    // Read filter inputs
    const filterJob = document.getElementById('filter-job-id')?.value.trim();
    if (filterJob) finalParams.jobId = filterJob;

    const filterRecruiter = document.getElementById('filter-recruiter-id')?.value.trim();
    if (filterRecruiter) finalParams.assignedRecruiterId = filterRecruiter;

    const filterHm = document.getElementById('filter-hm-id')?.value.trim();
    if (filterHm) finalParams.assignedHiringManagerId = filterHm;

    const filterTag = document.getElementById('filter-tag')?.value.trim();
    if (filterTag) finalParams.tag = filterTag;

    const filterOverdue = document.getElementById('filter-overdue-only')?.checked;
    if (filterOverdue) finalParams.overdueOnly = true;

    const searchInput = document.getElementById('pipeline-search-input')?.value.trim();
    if (searchInput) finalParams.search = searchInput;
    finalParams.page = append ? (pipelineData.page || 0) + 1 : 0;
    finalParams.size = 50;

    try {
        const nextPage = await pipelineApi.getPipeline(finalParams);
        if (append) {
            nextPage.candidates = [...(pipelineData.candidates || []), ...(nextPage.candidates || [])];
        }
        pipelineData = nextPage;
        renderCurrentView();
    } catch (err) {
        console.error('Failed to load recruitment pipeline:', err);
        const board = document.getElementById('kanban-board');
        if (board) {
            board.innerHTML = `
                <div style="grid-column: 1 / -1; padding: 48px; text-align: center; color: #EF4444; background: #FEF2F2; border-radius: 8px; border: 1px solid #FCA5A5;">
                    <div style="font-weight: 700; font-size: 1.1rem; margin-bottom: 6px;">Unable to load recruitment pipeline</div>
                    <p style="color: #991B1B; font-size: 0.9rem;">${err.message || 'Please verify your permissions or try refreshing the page.'}</p>
                </div>
            `;
        }
        renderLoadMore();
    }
}

function renderLoadMore() {
    document.getElementById('pipeline-load-more')?.remove();
    if (!pipelineData.hasNext) return;

    const button = document.createElement('button');
    button.id = 'pipeline-load-more';
    button.type = 'button';
    button.textContent = 'Load more candidates';
    button.style.cssText = 'display:block;margin:16px auto;padding:10px 18px;border:1px solid #CBD5E1;border-radius:8px;background:#fff;color:#0F172A;font-weight:600;cursor:pointer;';
    button.addEventListener('click', async () => {
        button.disabled = true;
        button.textContent = 'Loading…';
        await loadPipeline({}, true);
    });
    document.getElementById('list-view-container')?.after(button);
}

function renderCurrentView() {
    const totalAppsElem = document.getElementById('total-apps-count');
    if (totalAppsElem) {
        totalAppsElem.textContent = pipelineData.totalApplications || (pipelineData.candidates ? pipelineData.candidates.length : 0);
    }

    if (currentView === 'BOARD') {
        document.getElementById('kanban-board').style.display = 'flex';
        document.getElementById('list-view-container').style.display = 'none';
        renderBoard();
    } else {
        document.getElementById('kanban-board').style.display = 'none';
        document.getElementById('list-view-container').style.display = 'block';
        renderList();
    }
    renderLoadMore();
    updateBulkToolbar();
}

function renderBoard() {
    const board = document.getElementById('kanban-board');
    if (!board) return;

    const stages = (pipelineData.columns && pipelineData.columns.length > 0)
        ? pipelineData.columns.map(c => c.stageName || c.stageCode)
        : (pipelineData.stages && pipelineData.stages.length > 0
            ? pipelineData.stages
            : ['Applied', 'Screening', 'Shortlisted', 'Interview', 'Offer', 'Hired']);

    board.innerHTML = stages.map(stage => {
        const stageCands = (pipelineData.candidates || []).filter(c => {
            const cStage = (c.stage || '').toLowerCase();
            const sName = (stage || '').toLowerCase();
            return cStage === sName || cStage.replace(/\s+/g, '') === sName.replace(/\s+/g, '');
        });

        const stageColumn = (pipelineData.columns || []).find(c => (c.stageName || c.stageCode) === stage);
        const stageTotal = stageColumn ? stageColumn.count : stageCands.length;
        return `
            <div class="rc-kanban-col">
                <div class="rc-col-header">
                    <span class="rc-col-title">${stage}</span>
                    <span class="rc-col-count">${stageTotal}</span>
                </div>
                <div style="flex:1;">
                    ${stageCands.length === 0 ? `
                        <div style="padding:24px 8px; text-align:center; color:#94A3B8; font-size:0.8rem; font-style:italic;">
                            No candidates
                        </div>
                    ` : stageCands.map(c => {
                        const isSelected = selectedAppIds.has(c.id);
                        return `
                        <div class="rc-kanban-card ${isSelected ? 'selected' : ''}" data-id="${c.id}" data-version="${c.version ?? ''}">
                            <div style="display:flex; justify-content:space-between; align-items:flex-start;">
                                <div style="display:flex; align-items:center; gap:8px;">
                                    <input type="checkbox" class="cand-select-chk" data-id="${c.id}" ${isSelected ? 'checked' : ''} style="cursor:pointer;" onclick="event.stopPropagation();">
                                    <div>
                                        <div style="font-weight:700; color:#0F172A; font-size:0.9rem;">${c.name}</div>
                                        <div style="font-size:0.78rem; color:#64748B; margin-top:2px;">${c.job || 'Role'} • ${c.experience || 'N/A'}</div>
                                    </div>
                                </div>
                                <span style="font-size:0.7rem; font-weight:700; background:#EFF6FF; color:#2563EB; padding:2px 6px; border-radius:4px;">
                                    ${c.appId || ('HIR-' + c.id)}
                                </span>
                            </div>

                            <!-- Ownership Indicators -->
                            <div style="margin-top:8px; display:flex; flex-wrap:wrap; gap:6px;">
                                ${c.assignedRecruiterName ? `
                                    <span class="badge-recruiter" title="Recruiter">👤 ${c.assignedRecruiterName}</span>
                                ` : '<span style="font-size:0.72rem; color:#94A3B8; font-style:italic;">Recruiter: None</span>'}

                                ${c.assignedHiringManagerName ? `
                                    <span class="badge-hm" title="Hiring Manager">👔 ${c.assignedHiringManagerName}</span>
                                ` : ''}
                            </div>

                            <!-- Next Action & Overdue Badge -->
                            ${c.nextAction ? `
                                <div style="margin-top:6px;">
                                    <span class="${c.isNextActionOverdue ? 'badge-overdue' : 'badge-next-action'}">
                                        ${c.isNextActionOverdue ? '⚠️ Overdue: ' : '⚡ '} ${c.nextAction}
                                    </span>
                                </div>
                            ` : ''}

                            <!-- Candidate Tags -->
                            ${c.candidateTags ? `
                                <div style="margin-top:6px; display:flex; flex-wrap:wrap; gap:4px;">
                                    ${c.candidateTags.split(',').map(tag => `<span class="badge-tag">#${tag.trim()}</span>`).join('')}
                                </div>
                            ` : ''}

                            <div style="display:flex; justify-content:space-between; align-items:center; margin-top:10px; padding-top:8px; border-top:1px solid #F1F5F9;">
                                <span style="font-size:0.72rem; color:#94A3B8;">${c.location || 'Remote'}</span>
                                <div style="display:flex; gap:6px;">
                                    <button class="rc-btn-sm rc-btn-secondary btn-collab-cand" data-id="${c.id}" style="padding:2px 8px; font-size:0.7rem;">Collaborate</button>
                                    <button class="rc-btn-sm rc-btn-primary btn-move-cand" data-id="${c.id}" data-name="${c.name}" data-version="${c.version ?? ''}" style="padding:2px 8px; font-size:0.7rem;">Move</button>
                                </div>
                            </div>
                        </div>
                    `;
                    }).join('')}
                </div>
            </div>
        `;
    }).join('');

    bindCardEventListeners();
}

function renderList() {
    const tbody = document.getElementById('list-table-body');
    if (!tbody) return;

    const candidates = pipelineData.candidates || [];
    if (candidates.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="9" style="text-align:center; padding:32px; color:#94A3B8; font-style:italic;">
                    No candidates found matching the criteria.
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = candidates.map(c => {
        const isSelected = selectedAppIds.has(c.id);
        return `
            <tr class="${isSelected ? 'selected' : ''}">
                <td><input type="checkbox" class="cand-select-chk" data-id="${c.id}" ${isSelected ? 'checked' : ''}></td>
                <td>
                    <div style="font-weight:700; color:#0F172A;">${c.name}</div>
                    <div style="font-size:0.75rem; color:#64748B;">${c.email} • ${c.appId || ('HIR-' + c.id)}</div>
                </td>
                <td>${c.job || 'Role'}</td>
                <td><span class="rc-col-count">${c.stage}</span></td>
                <td>${c.assignedRecruiterName ? `👤 ${c.assignedRecruiterName}` : '<span style="color:#94A3B8;">Unassigned</span>'}</td>
                <td>${c.assignedHiringManagerName ? `👔 ${c.assignedHiringManagerName}` : '<span style="color:#94A3B8;">Unassigned</span>'}</td>
                <td>
                    ${c.nextAction ? `
                        <span class="${c.isNextActionOverdue ? 'badge-overdue' : 'badge-next-action'}">
                            ${c.isNextActionOverdue ? '⚠️ ' : '⚡ '} ${c.nextAction}
                        </span>
                    ` : '<span style="color:#94A3B8;">None</span>'}
                </td>
                <td>
                    ${c.candidateTags ? c.candidateTags.split(',').map(tag => `<span class="badge-tag">#${tag.trim()}</span>`).join(' ') : '—'}
                </td>
                <td>
                    <div style="display:flex; gap:6px;">
                        <button class="rc-btn-sm rc-btn-secondary btn-collab-cand" data-id="${c.id}" style="padding:2px 6px; font-size:0.72rem;">Collaborate</button>
                        <button class="rc-btn-sm rc-btn-primary btn-move-cand" data-id="${c.id}" data-name="${c.name}" data-version="${c.version ?? ''}" style="padding:2px 6px; font-size:0.72rem;">Move</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    bindCardEventListeners();
}

function bindCardEventListeners() {
    // Checkbox selections
    document.querySelectorAll('.cand-select-chk').forEach(chk => {
        chk.addEventListener('change', (e) => {
            const id = Number(e.target.getAttribute('data-id'));
            if (e.target.checked) {
                selectedAppIds.add(id);
            } else {
                selectedAppIds.delete(id);
            }
            renderCurrentView();
        });
    });

    // Move Button
    document.querySelectorAll('.btn-move-cand').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const id = e.target.getAttribute('data-id');
            const name = e.target.getAttribute('data-name');
            const version = e.target.getAttribute('data-version') || '';
            document.getElementById('move-app-id').value = id;
            document.getElementById('move-cand-name').value = name;
            document.getElementById('move-app-version').value = version;
            document.getElementById('modal-move-stage').style.display = 'flex';
        });
    });

    // Collaborate Button
    document.querySelectorAll('.btn-collab-cand').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            e.stopPropagation();
            const id = Number(e.target.getAttribute('data-id'));
            await openCollaborationModal(id);
        });
    });
}

function updateBulkToolbar() {
    const toolbar = document.getElementById('bulk-toolbar');
    const countElem = document.getElementById('bulk-count');
    if (!toolbar) return;

    if (selectedAppIds.size > 0) {
        toolbar.style.display = 'flex';
        countElem.textContent = selectedAppIds.size;
    } else {
        toolbar.style.display = 'none';
    }
}

async function openCollaborationModal(applicationId) {
    activeCollabApp = (pipelineData.candidates || []).find(c => c.id === applicationId);
    if (!activeCollabApp) return;

    document.getElementById('collab-cand-name').textContent = activeCollabApp.name;
    document.getElementById('collab-app-id').textContent = activeCollabApp.appId || ('HIR-' + activeCollabApp.id);
    document.getElementById('collab-job-title').textContent = activeCollabApp.job || 'Role';
    document.getElementById('collab-current-stage').textContent = activeCollabApp.stage;

    document.getElementById('collab-next-action-input').value = activeCollabApp.nextAction || '';
    document.getElementById('collab-tags-input').value = activeCollabApp.candidateTags || '';

    document.getElementById('collab-current-recruiter').textContent = 'Current: ' + (activeCollabApp.assignedRecruiterName || 'Unassigned');
    document.getElementById('collab-current-hm').textContent = 'Current: ' + (activeCollabApp.assignedHiringManagerName || 'Unassigned');

    document.getElementById('collab-recruiter-id-input').value = activeCollabApp.assignedRecruiterId || '';
    document.getElementById('collab-hm-id-input').value = activeCollabApp.assignedHiringManagerId || '';

    // Load comments, tasks, timeline
    await Promise.all([
        loadComments(applicationId),
        loadTasks(applicationId),
        loadTimeline(applicationId)
    ]);

    document.getElementById('modal-candidate-collaboration').style.display = 'flex';
}

async function loadComments(applicationId) {
    const container = document.getElementById('collab-comments-list');
    if (!container) return;
    container.innerHTML = '<div style="color:#94A3B8; font-size:0.85rem; padding:12px;">Loading comments...</div>';

    try {
        const comments = await pipelineApi.getComments(applicationId);
        if (!comments || comments.length === 0) {
            container.innerHTML = '<div style="color:#94A3B8; font-size:0.85rem; padding:12px; font-style:italic;">No internal comments yet. Add one above.</div>';
            return;
        }

        container.innerHTML = comments.map(c => `
            <div class="comment-card">
                <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:4px;">
                    <div style="font-size:0.8rem; font-weight:700; color:#1E293B;">
                        ${c.authorName} <span style="font-weight:400; color:#64748B;">(${c.authorRole})</span>
                    </div>
                    <div style="display:flex; align-items:center; gap:8px;">
                        <span style="font-size:0.7rem; color:#94A3B8;">${new Date(c.createdAt).toLocaleString()}</span>
                        <button type="button" class="btn-delete-comment" data-id="${c.id}" style="background:none; border:none; color:#EF4444; cursor:pointer; font-size:0.75rem;">✕</button>
                    </div>
                </div>
                <div style="font-size:0.85rem; color:#334155;">${c.commentText}</div>
            </div>
        `).join('');

        container.querySelectorAll('.btn-delete-comment').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const commentId = e.target.getAttribute('data-id');
                if (confirm('Delete this comment?')) {
                    await pipelineApi.deleteComment(applicationId, commentId);
                    await loadComments(applicationId);
                }
            });
        });
    } catch (e) {
        container.innerHTML = `<div style="color:#EF4444; font-size:0.82rem; padding:10px;">${e.message || 'Comments unavailable under current plan.'}</div>`;
    }
}

async function loadTasks(applicationId) {
    const container = document.getElementById('collab-tasks-list');
    if (!container) return;
    container.innerHTML = '<div style="color:#94A3B8; font-size:0.85rem; padding:12px;">Loading tasks...</div>';

    try {
        const tasks = await pipelineApi.getTasks(applicationId);
        if (!tasks || tasks.length === 0) {
            container.innerHTML = '<div style="color:#94A3B8; font-size:0.85rem; padding:12px; font-style:italic;">No follow-up tasks registered.</div>';
            return;
        }

        container.innerHTML = tasks.map(t => `
            <div class="task-card">
                <div>
                    <div style="font-weight:700; font-size:0.88rem; color:#1E293B; ${t.status === 'COMPLETED' ? 'text-decoration:line-through; color:#94A3B8;' : ''}">
                        ${t.title}
                    </div>
                    <div style="font-size:0.75rem; color:#64748B; margin-top:2px;">
                        Assigned to: ${t.assignedUserName || 'User #' + t.assignedUserId} • Priority: <strong>${t.priority}</strong>
                        ${t.dueAt ? ` • Due: ${new Date(t.dueAt).toLocaleDateString()}` : ''}
                    </div>
                </div>
                <div style="display:flex; align-items:center; gap:6px;">
                    <span class="rc-col-count" style="font-size:0.7rem;">${t.status}</span>
                    ${t.status === 'PENDING' || t.status === 'IN_PROGRESS' ? `
                        <button type="button" class="rc-btn-sm rc-btn-primary btn-complete-task" data-id="${t.id}" style="padding:2px 8px; font-size:0.7rem;">Done</button>
                        <button type="button" class="rc-btn-sm rc-btn-secondary btn-cancel-task" data-id="${t.id}" style="padding:2px 8px; font-size:0.7rem;">Cancel</button>
                    ` : ''}
                </div>
            </div>
        `).join('');

        container.querySelectorAll('.btn-complete-task').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const taskId = e.target.getAttribute('data-id');
                await pipelineApi.completeTask(applicationId, taskId);
                await loadTasks(applicationId);
            });
        });

        container.querySelectorAll('.btn-cancel-task').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const taskId = e.target.getAttribute('data-id');
                await pipelineApi.cancelTask(applicationId, taskId);
                await loadTasks(applicationId);
            });
        });
    } catch (e) {
        container.innerHTML = `<div style="color:#EF4444; font-size:0.82rem; padding:10px;">${e.message || 'Tasks unavailable under current plan.'}</div>`;
    }
}

async function loadTimeline(applicationId) {
    const container = document.getElementById('collab-timeline-stream');
    if (!container) return;
    container.innerHTML = '<div style="color:#94A3B8; font-size:0.85rem; padding:12px;">Loading timeline...</div>';

    try {
        const events = await pipelineApi.getTimeline(applicationId);
        if (!events || events.length === 0) {
            container.innerHTML = '<div style="color:#94A3B8; font-size:0.85rem; padding:12px; font-style:italic;">No recorded activity yet.</div>';
            return;
        }

        container.innerHTML = events.map(ev => `
            <div class="timeline-item">
                <div class="timeline-dot"></div>
                <div style="display:flex; justify-content:space-between; align-items:flex-start;">
                    <div style="font-weight:700; font-size:0.85rem; color:#1E293B;">${ev.summary}</div>
                    <span style="font-size:0.7rem; color:#94A3B8;">${new Date(ev.timestamp).toLocaleString()}</span>
                </div>
                <div style="font-size:0.8rem; color:#64748B; margin-top:2px;">${ev.detail}</div>
                <div style="font-size:0.7rem; color:#94A3B8; margin-top:2px;">By: ${ev.actorName} (${ev.actorRole})</div>
            </div>
        `).join('');
    } catch (e) {
        container.innerHTML = `<div style="color:#EF4444; font-size:0.82rem; padding:10px;">Unable to load activity timeline.</div>`;
    }
}

function setupEventListeners() {
    // View Switchers
    document.getElementById('btn-view-board')?.addEventListener('click', () => {
        currentView = 'BOARD';
        document.getElementById('btn-view-board').className = 'rc-btn-sm rc-btn-primary';
        document.getElementById('btn-view-list').className = 'rc-btn-sm rc-btn-secondary';
        renderCurrentView();
    });

    document.getElementById('btn-view-list')?.addEventListener('click', () => {
        currentView = 'LIST';
        document.getElementById('btn-view-list').className = 'rc-btn-sm rc-btn-primary';
        document.getElementById('btn-view-board').className = 'rc-btn-sm rc-btn-secondary';
        renderCurrentView();
    });

    // Select All Checkbox (List view)
    document.getElementById('th-select-all')?.addEventListener('change', (e) => {
        const checked = e.target.checked;
        (pipelineData.candidates || []).forEach(c => {
            if (checked) selectedAppIds.add(c.id);
            else selectedAppIds.delete(c.id);
        });
        renderCurrentView();
    });

    // Search and Reset
    document.getElementById('btn-pipeline-search')?.addEventListener('click', async () => {
        await loadPipeline({});
    });

    document.getElementById('btn-pipeline-reset')?.addEventListener('click', async () => {
        document.getElementById('pipeline-search-input').value = '';
        document.getElementById('filter-job-id').value = '';
        document.getElementById('filter-recruiter-id').value = '';
        document.getElementById('filter-hm-id').value = '';
        document.getElementById('filter-tag').value = '';
        document.getElementById('filter-overdue-only').checked = false;
        selectedAppIds.clear();
        await loadPipeline({});
    });

    // Collab Modal Tabs
    document.querySelectorAll('.collab-tab-btn').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const targetTab = e.target.getAttribute('data-tab');
            document.querySelectorAll('.collab-tab-btn').forEach(b => b.classList.remove('active'));
            document.querySelectorAll('.collab-tab-pane').forEach(p => p.style.display = 'none');
            e.target.classList.add('active');
            document.getElementById(targetTab).style.display = 'block';
        });
    });

    // Close Collab Modal
    document.getElementById('btn-close-collab-modal')?.addEventListener('click', () => {
        document.getElementById('modal-candidate-collaboration').style.display = 'none';
        activeCollabApp = null;
    });

    // Save Next Action
    document.getElementById('btn-save-next-action')?.addEventListener('click', async () => {
        if (!activeCollabApp) return;
        const nextAction = document.getElementById('collab-next-action-input').value.trim();
        const dueAt = document.getElementById('collab-next-action-due').value;
        try {
            await pipelineApi.updateNextAction(activeCollabApp.id, nextAction, dueAt || null);
            alert('Next action updated successfully');
            await loadPipeline();
        } catch (err) {
            alert('Failed to update next action: ' + (err.message || 'Validation error'));
        }
    });

    // Save Tags
    document.getElementById('btn-save-tags')?.addEventListener('click', async () => {
        if (!activeCollabApp) return;
        const tagsStr = document.getElementById('collab-tags-input').value;
        const tags = tagsStr.split(',').map(s => s.trim()).filter(s => s.length > 0);
        try {
            await pipelineApi.updateTags(activeCollabApp.id, tags);
            alert('Tags updated successfully');
            await loadPipeline();
        } catch (err) {
            alert('Failed to update tags: ' + (err.message || 'Validation error'));
        }
    });

    // Save Recruiter Assignment
    document.getElementById('btn-assign-recruiter-save')?.addEventListener('click', async () => {
        if (!activeCollabApp) return;
        const rId = document.getElementById('collab-recruiter-id-input').value.trim();
        if (!rId) return alert('Enter Recruiter User ID');
        try {
            await pipelineApi.assignRecruiter(activeCollabApp.id, rId);
            alert('Recruiter assigned successfully');
            await loadPipeline();
            document.getElementById('collab-current-recruiter').textContent = 'Current: Recruiter #' + rId;
        } catch (err) {
            alert('Failed to assign recruiter: ' + (err.message || 'Validation error'));
        }
    });

    // Save Hiring Manager Assignment
    document.getElementById('btn-assign-hm-save')?.addEventListener('click', async () => {
        if (!activeCollabApp) return;
        const hmId = document.getElementById('collab-hm-id-input').value.trim();
        if (!hmId) return alert('Enter Hiring Manager User ID');
        try {
            await pipelineApi.assignHiringManager(activeCollabApp.id, hmId);
            alert('Hiring manager assigned successfully');
            await loadPipeline();
            document.getElementById('collab-current-hm').textContent = 'Current: Hiring Manager #' + hmId;
        } catch (err) {
            alert('Failed to assign hiring manager: ' + (err.message || 'Validation error'));
        }
    });

    // Unassign Hiring Manager
    document.getElementById('btn-unassign-hm')?.addEventListener('click', async () => {
        if (!activeCollabApp) return;
        try {
            await pipelineApi.unassignHiringManager(activeCollabApp.id);
            alert('Hiring manager unassigned');
            await loadPipeline();
            document.getElementById('collab-current-hm').textContent = 'Current: Unassigned';
        } catch (err) {
            alert('Failed to unassign hiring manager: ' + (err.message || 'Error'));
        }
    });

    // Add Comment
    document.getElementById('btn-add-comment')?.addEventListener('click', async () => {
        if (!activeCollabApp) return;
        const text = document.getElementById('collab-comment-input').value.trim();
        const vis = document.getElementById('collab-comment-vis').value;
        if (!text) return alert('Enter comment text');
        try {
            await pipelineApi.addComment(activeCollabApp.id, text, vis);
            document.getElementById('collab-comment-input').value = '';
            await loadComments(activeCollabApp.id);
            await loadTimeline(activeCollabApp.id);
        } catch (err) {
            alert('Failed to add comment: ' + (err.message || 'Subscription entitlement error'));
        }
    });

    // Create Follow-up Task
    document.getElementById('btn-create-task')?.addEventListener('click', async () => {
        if (!activeCollabApp) return;
        const title = document.getElementById('task-title-input').value.trim();
        const assignee = document.getElementById('task-assignee-input').value.trim();
        const priority = document.getElementById('task-priority-input').value;
        const dueAt = document.getElementById('task-due-input').value;

        if (!title || !assignee) return alert('Title and Assignee are required');
        try {
            await pipelineApi.createTask(activeCollabApp.id, {
                title,
                assignedUserId: Number(assignee),
                priority,
                dueAt: dueAt || null
            });
            document.getElementById('task-title-input').value = '';
            document.getElementById('task-assignee-input').value = '';
            await loadTasks(activeCollabApp.id);
            await loadTimeline(activeCollabApp.id);
        } catch (err) {
            alert('Failed to create task: ' + (err.message || 'Subscription entitlement error'));
        }
    });

    // Move modal handlers
    document.getElementById('btn-close-move-modal')?.addEventListener('click', () => {
        document.getElementById('modal-move-stage').style.display = 'none';
    });

    document.getElementById('form-move-stage')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const appId = document.getElementById('move-app-id').value;
        const newStage = document.getElementById('move-target-stage').value;
        const reason = document.getElementById('move-reason').value;
        const notes = document.getElementById('move-notes').value;
        const version = document.getElementById('move-app-version').value;

        try {
            await pipelineApi.moveCandidateStage(appId, newStage, reason, notes, version ? Number(version) : null);
            document.getElementById('modal-move-stage').style.display = 'none';
            await loadPipeline();
        } catch (err) {
            alert('Failed to move stage: ' + (err.message || 'Validation error'));
        }
    });

    // Bulk toolbar buttons
    document.getElementById('btn-bulk-clear')?.addEventListener('click', () => {
        selectedAppIds.clear();
        renderCurrentView();
    });

    document.getElementById('btn-bulk-move')?.addEventListener('click', () => {
        document.getElementById('modal-bulk-move-stage').style.display = 'flex';
    });

    document.getElementById('btn-close-bulk-move')?.addEventListener('click', () => {
        document.getElementById('modal-bulk-move-stage').style.display = 'none';
    });

    document.getElementById('btn-confirm-bulk-move')?.addEventListener('click', async () => {
        const stage = document.getElementById('bulk-move-target-stage').value;
        const notes = document.getElementById('bulk-move-notes').value;
        const appIds = Array.from(selectedAppIds);

        try {
            for (const id of appIds) {
                await pipelineApi.moveCandidateStage(id, stage, notes, notes);
            }
            alert(`Moved ${appIds.length} candidates to ${stage}`);
            document.getElementById('modal-bulk-move-stage').style.display = 'none';
            selectedAppIds.clear();
            await loadPipeline();
        } catch (err) {
            alert('Bulk move failed: ' + (err.message || 'Error'));
        }
    });

    document.getElementById('btn-bulk-assign')?.addEventListener('click', () => {
        document.getElementById('modal-bulk-assign-team').style.display = 'flex';
    });

    document.getElementById('btn-close-bulk-assign')?.addEventListener('click', () => {
        document.getElementById('modal-bulk-assign-team').style.display = 'none';
    });

    document.getElementById('btn-confirm-bulk-assign')?.addEventListener('click', async () => {
        const role = document.getElementById('bulk-assign-role').value;
        const userId = document.getElementById('bulk-assign-user-id').value;
        if (!userId) return alert('Enter User ID');

        try {
            const res = await pipelineApi.executeBulkAssignment(Array.from(selectedAppIds), userId, role);
            alert(`Bulk assignment completed: ${res.successCount || 0} succeeded, ${res.failureCount || 0} failed`);
            document.getElementById('modal-bulk-assign-team').style.display = 'none';
            selectedAppIds.clear();
            await loadPipeline();
        } catch (err) {
            alert('Bulk assignment error: ' + (err.message || 'Subscription limit exceeded'));
        }
    });

    document.getElementById('btn-bulk-tags')?.addEventListener('click', () => {
        document.getElementById('modal-bulk-tags').style.display = 'flex';
    });

    document.getElementById('btn-close-bulk-tags')?.addEventListener('click', () => {
        document.getElementById('modal-bulk-tags').style.display = 'none';
    });

    document.getElementById('btn-confirm-bulk-tags')?.addEventListener('click', async () => {
        const action = document.getElementById('bulk-tag-action').value;
        const tagsInput = document.getElementById('bulk-tag-input').value;
        const tags = tagsInput.split(',').map(s => s.trim()).filter(s => s.length > 0);
        if (tags.length === 0) return alert('Enter at least one tag');

        try {
            const res = await pipelineApi.executeBulkTags(Array.from(selectedAppIds), tags, action);
            alert(`Bulk tags applied: ${res.successCount || 0} succeeded, ${res.failureCount || 0} failed`);
            document.getElementById('modal-bulk-tags').style.display = 'none';
            selectedAppIds.clear();
            await loadPipeline();
        } catch (err) {
            alert('Bulk tags error: ' + (err.message || 'Subscription limit exceeded'));
        }
    });

    document.getElementById('btn-bulk-task')?.addEventListener('click', () => {
        document.getElementById('modal-bulk-task').style.display = 'flex';
    });

    document.getElementById('btn-close-bulk-task')?.addEventListener('click', () => {
        document.getElementById('modal-bulk-task').style.display = 'none';
    });

    document.getElementById('btn-confirm-bulk-task')?.addEventListener('click', async () => {
        const title = document.getElementById('bulk-task-title').value.trim();
        const assignee = document.getElementById('bulk-task-assignee').value.trim();
        const priority = document.getElementById('bulk-task-priority').value;
        const dueAt = document.getElementById('bulk-task-due').value;

        if (!title || !assignee) return alert('Title and Assignee are required');

        try {
            const res = await pipelineApi.executeBulkTasks(Array.from(selectedAppIds), {
                title,
                assignedUserId: Number(assignee),
                priority,
                dueAt: dueAt || null
            });
            alert(`Bulk tasks created: ${res.successCount || 0} succeeded, ${res.failureCount || 0} failed`);
            document.getElementById('modal-bulk-task').style.display = 'none';
            selectedAppIds.clear();
            await loadPipeline();
        } catch (err) {
            alert('Bulk task error: ' + (err.message || 'Subscription limit exceeded'));
        }
    });
}
