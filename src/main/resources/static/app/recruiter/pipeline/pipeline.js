import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { pipelineApi } from './pipeline.api.js';

let pipelineData = { stages: [], candidates: [] };

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    await loadPipeline();
    setupEventListeners();
});

async function loadPipeline() {
    pipelineData = await pipelineApi.getPipeline();
    renderBoard();
}

function renderBoard() {
    const board = document.getElementById('kanban-board');
    if (!board) return;

    board.innerHTML = pipelineData.stages.map(stage => {
        const stageCands = pipelineData.candidates.filter(c => c.stage === stage);
        return `
            <div class="rc-kanban-col">
                <div class="rc-col-header">
                    <span class="rc-col-title">${stage}</span>
                    <span class="rc-col-count">${stageCands.length}</span>
                </div>
                <div style="flex:1;">
                    ${stageCands.map(c => `
                        <div class="rc-kanban-card" data-id="${c.id}" data-name="${c.name}">
                            <div style="font-weight:700; color:#0F172A;">${c.name}</div>
                            <div style="font-size:0.78rem; color:#64748B; margin-top:2px;">${c.job} • ${c.exp}</div>
                            <div style="display:flex; justify-content:space-between; align-items:center; margin-top:8px;">
                                <span style="font-size:0.72rem; color:#94A3B8;">${c.loc}</span>
                                <button class="rc-btn-sm rc-btn-secondary btn-move-cand" data-id="${c.id}" data-name="${c.name}" style="padding:2px 6px; font-size:0.7rem;">Move</button>
                            </div>
                        </div>
                    `).join('')}
                </div>
            </div>
        `;
    }).join('');

    document.querySelectorAll('.btn-move-cand').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const id = e.target.getAttribute('data-id');
            const name = e.target.getAttribute('data-name');
            document.getElementById('move-cand-id').value = id;
            document.getElementById('move-cand-name').value = name;
            document.getElementById('modal-move-stage').style.display = 'flex';
        });
    });
}

function setupEventListeners() {
    document.getElementById('btn-close-move-modal')?.addEventListener('click', () => {
        document.getElementById('modal-move-stage').style.display = 'none';
    });

    document.getElementById('form-move-stage')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const candId = document.getElementById('move-cand-id').value;
        const newStage = document.getElementById('move-target-stage').value;

        await pipelineApi.moveCandidateStage(candId, newStage);
        const cand = pipelineData.candidates.find(c => c.id === candId);
        if (cand) cand.stage = newStage;

        document.getElementById('modal-move-stage').style.display = 'none';
        renderBoard();
    });
}
