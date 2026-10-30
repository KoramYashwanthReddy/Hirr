import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { initProfileMenu } from '../layout/profile-menu/profile-menu.js';
import { pipelineApi } from './pipeline.api.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();
    initProfileMenu();

    try {
        const res = await pipelineApi.getPipelineStages();
        renderPipeline(res.stages || []);
    } catch (e) {
        console.error('Failed to load pipeline stages:', e);
    }
});

function renderPipeline(stages) {
    const grid = document.getElementById('ca-pipe-grid-container');
    if (!grid) return;

    grid.innerHTML = stages.map(st => `
        <div class="ca-pipe-col">
            <div class="ca-pipe-col-header" style="color: ${st.color};">
                <span>${st.name}</span>
                <span>${st.count}</span>
            </div>
            ${st.candidates.map(c => `
                <div class="ca-pipe-card">
                    <div class="ca-pipe-card-name">${c.name}</div>
                    <div class="ca-pipe-card-role">${c.role}</div>
                </div>
            `).join('')}
        </div>
    `).join('');
}
