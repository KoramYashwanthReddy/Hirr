import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { pipelineApi } from './pipeline.api.js';

let pipelineData = { stages: [], candidates: [], columns: [] };
let activeJobId = null;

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
    }

    await loadPipeline(initialParams);
    setupEventListeners();
});

async function loadPipeline(params = {}) {
    const finalParams = { ...params };
    if (activeJobId && !finalParams.jobId) {
        finalParams.jobId = activeJobId;
    }
    try {
        pipelineData = await pipelineApi.getPipeline(finalParams);
        renderBoard();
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
    }
}

function renderBoard() {
    const board = document.getElementById('kanban-board');
    if (!board) return;

    const totalAppsElem = document.getElementById('total-apps-count');
    if (totalAppsElem) {
        totalAppsElem.textContent = pipelineData.totalApplications || (pipelineData.candidates ? pipelineData.candidates.length : 0);
    }

    // Determine stages to display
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

        return `
            <div class="rc-kanban-col">
                <div class="rc-col-header">
                    <span class="rc-col-title">${stage}</span>
                    <span class="rc-col-count">${stageCands.length}</span>
                </div>
                <div style="flex:1;">
                    ${stageCands.length === 0 ? `
                        <div style="padding:24px 8px; text-align:center; color:#94A3B8; font-size:0.8rem; font-style:italic;">
                            No candidates
                        </div>
                    ` : stageCands.map(c => `
                        <div class="rc-kanban-card" data-id="${c.id}" data-name="${c.name || 'Candidate'}" data-app-id="${c.appId || c.id}" data-version="${c.version ?? ''}">
                            <div style="display:flex; justify-content:space-between; align-items:flex-start;">
                                <div>
                                    <div style="font-weight:700; color:#0F172A; font-size:0.9rem;">${c.name}</div>
                                    <div style="font-size:0.78rem; color:#64748B; margin-top:2px;">${c.job || 'Role'} • ${c.experience || 'N/A'}</div>
                                </div>
                                <span style="font-size:0.7rem; font-weight:700; background:#EFF6FF; color:#2563EB; padding:2px 6px; border-radius:4px;">
                                    ${c.appId || ('HIR-' + c.id)}
                                </span>
                            </div>

                            <div style="margin-top:8px; font-size:0.75rem; color:#64748B;">
                                ${c.assignedRecruiterName ? `
                                    <div style="display:flex; align-items:center; gap:4px; color:#475569;">
                                        <span>👤 ${c.assignedRecruiterName}</span>
                                    </div>
                                ` : `
                                    <span style="color:#94A3B8; font-style:italic;">Unassigned</span>
                                `}
                            </div>

                            ${c.interviewStatus ? `
                                <div style="margin-top:4px; font-size:0.72rem; color:#059669; font-weight:600;">
                                    📅 Interview ${c.interviewStatus}
                                </div>
                            ` : ''}

                            <div style="display:flex; justify-content:space-between; align-items:center; margin-top:10px; padding-top:8px; border-top:1px solid #F1F5F9;">
                                <span style="font-size:0.72rem; color:#94A3B8;">${c.location || 'Remote'}</span>
                                <div style="display:flex; gap:6px;">
                                    <button class="rc-btn-sm rc-btn-secondary btn-assign-cand" data-id="${c.id}" data-name="${c.name}" style="padding:2px 6px; font-size:0.7rem;">Assign</button>
                                    <button class="rc-btn-sm rc-btn-primary btn-move-cand" data-id="${c.id}" data-name="${c.name}" data-version="${c.version ?? ''}" style="padding:2px 6px; font-size:0.7rem;">Move</button>
                                </div>
                            </div>
                        </div>
                    `).join('')}
                </div>
            </div>
        `;
    }).join('');

    // Event listeners for Move button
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

    // Event listeners for Assign button
    document.querySelectorAll('.btn-assign-cand').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const id = e.target.getAttribute('data-id');
            const name = e.target.getAttribute('data-name');
            document.getElementById('assign-app-id').value = id;
            document.getElementById('assign-cand-name').value = name + ' (#' + id + ')';
            document.getElementById('modal-assign-recruiter').style.display = 'flex';
        });
    });

    // Clicking card opens Application Details page
    document.querySelectorAll('.rc-kanban-card').forEach(card => {
        card.addEventListener('click', () => {
            const id = card.getAttribute('data-id');
            window.location.href = `/app/recruiter/application-details/application-details.html?id=${id}`;
        });
    });
}

function setupEventListeners() {
    // Search Button
    document.getElementById('btn-pipeline-search')?.addEventListener('click', async () => {
        const query = document.getElementById('pipeline-search-input').value.trim();
        await loadPipeline({ search: query });
    });

    // Search on Enter key
    document.getElementById('pipeline-search-input')?.addEventListener('keyup', async (e) => {
        if (e.key === 'Enter') {
            const query = e.target.value.trim();
            await loadPipeline({ search: query });
        }
    });

    // Reset Button
    document.getElementById('btn-pipeline-reset')?.addEventListener('click', async () => {
        document.getElementById('pipeline-search-input').value = '';
        await loadPipeline({});
    });

    // Move modal close
    document.getElementById('btn-close-move-modal')?.addEventListener('click', () => {
        document.getElementById('modal-move-stage').style.display = 'none';
    });

    // Toggle rejection reason visibility when REJECTED is selected
    document.getElementById('move-target-stage')?.addEventListener('change', (e) => {
        const isRejected = e.target.value === 'REJECTED';
        const reasonGroup = document.getElementById('rejection-reason-group');
        if (reasonGroup) {
            reasonGroup.style.display = isRejected ? 'block' : 'none';
            document.getElementById('move-reason').required = isRejected;
        }
    });

    // Move form submit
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
            if (err.status === 409 || (err.message && err.message.toLowerCase().includes('concurrent'))) {
                alert('Conflict detected: This application was modified by another team member. The pipeline will now refresh with current data.');
                document.getElementById('modal-move-stage').style.display = 'none';
                await loadPipeline();
            } else {
                alert('Failed to move stage: ' + (err.message || 'Validation error'));
            }
        }
    });

    // Assign modal close
    document.getElementById('btn-close-assign-modal')?.addEventListener('click', () => {
        document.getElementById('modal-assign-recruiter').style.display = 'none';
    });

    // Assign form submit
    document.getElementById('form-assign-recruiter')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const appId = document.getElementById('assign-app-id').value;
        const recruiterId = document.getElementById('assign-recruiter-id').value;
        const notes = document.getElementById('assign-notes').value;

        try {
            await pipelineApi.assignRecruiter(appId, recruiterId, notes);
            document.getElementById('modal-assign-recruiter').style.display = 'none';
            await loadPipeline();
        } catch (err) {
            alert('Failed to assign recruiter: ' + (err.message || 'Authorization error'));
        }
    });
}
