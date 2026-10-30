import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { initProfileMenu } from '../layout/profile-menu/profile-menu.js';
import { applicationsApi } from './applications.api.js';

let allApps = [];

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();
    initProfileMenu();

    try {
        const res = await applicationsApi.getApplications();
        allApps = res.applications || [];
        renderApps(allApps);
        setupEventListeners();
    } catch (e) {
        console.error('Failed to load applications:', e);
    }
});

function renderApps(apps) {
    const tbody = document.getElementById('ca-apps-tbody');
    if (!tbody) return;

    if (!apps || apps.length === 0) {
        tbody.innerHTML = `<tr><td colspan="5" style="text-align: center; padding: 24px; color: #64748B;">No applications found.</td></tr>`;
        return;
    }

    tbody.innerHTML = apps.map(a => `
        <tr>
            <td>
                <div style="display: flex; align-items: center;">
                    <div class="ca-cand-avatar-sm">${a.avatar}</div>
                    <span style="font-weight: 600; color: #0F172A;">${a.candidate}</span>
                </div>
            </td>
            <td style="color: #475569;">${a.position}</td>
            <td style="color: #64748B;">${a.appliedOn}</td>
            <td><span class="${a.statusClass}">${a.status}</span></td>
            <td>
                <button type="button" class="ca-action-btn" title="Options">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="5" r="1"/><circle cx="12" cy="12" r="1"/><circle cx="12" cy="19" r="1"/></svg>
                </button>
            </td>
        </tr>
    `).join('');
}

function setupEventListeners() {
    const search = document.getElementById('ca-apps-search');
    const statusSelect = document.getElementById('ca-apps-status');

    function filter() {
        const query = (search?.value || '').toLowerCase();
        const status = statusSelect?.value || 'All';

        const filtered = allApps.filter(a => {
            const matchesQuery = a.candidate.toLowerCase().includes(query) || a.position.toLowerCase().includes(query);
            const matchesStatus = status === 'All' || a.status.toLowerCase() === status.toLowerCase();
            return matchesQuery && matchesStatus;
        });

        renderApps(filtered);
    }

    if (search) search.addEventListener('input', filter);
    if (statusSelect) statusSelect.addEventListener('change', filter);
}
