// Support Admin Controller Logic
import {
    fetchSupportTeamsSummary,
    fetchSupportTeams,
    createSupportTeam,
    updateSupportTeamStatus,
    fetchClassificationSummary,
    fetchCategoriesAdmin,
    createCategory,
    updateCategoryStatus,
    fetchPrioritySummary,
    fetchPriorities,
    createPriority,
    fetchLifecycleSummary,
    fetchStatuses
} from './api.js';
import { initSupportNav } from '../common/support-nav.js';

document.addEventListener('DOMContentLoaded', async () => {
    const isAuthorized = initSupportNav(['SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN'], 'admin');
    if (!isAuthorized) return;

    setupTabs();
    setupModals();
    await loadInitialData();
});

function setupTabs() {
    const tabButtons = document.querySelectorAll('.admin-tab-btn');
    tabButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            const tabName = btn.dataset.tab;
            tabButtons.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');

            document.querySelectorAll('.admin-tab-pane').forEach(pane => {
                pane.classList.remove('active');
                pane.style.display = 'none';
            });

            const activePane = document.getElementById(`tab-content-${tabName}`);
            if (activePane) {
                activePane.classList.add('active');
                activePane.style.display = 'block';
            }

            // Lazy load tab data if needed
            if (tabName === 'categories') loadCategories();
            if (tabName === 'priorities') loadPriorities();
            if (tabName === 'lifecycle') loadLifecycle();
        });
    });

    const refreshTeams = document.getElementById('btn-refresh-teams') || document.getElementById('btn-refresh-admin-teams');
    if (refreshTeams) refreshTeams.addEventListener('click', loadAdminTeams);

    const refreshCategories = document.getElementById('btn-refresh-categories');
    if (refreshCategories) refreshCategories.addEventListener('click', loadCategories);

    const refreshPriorities = document.getElementById('btn-refresh-priorities');
    if (refreshPriorities) refreshPriorities.addEventListener('click', loadPriorities);

    const refreshLifecycle = document.getElementById('btn-refresh-lifecycle');
    if (refreshLifecycle) refreshLifecycle.addEventListener('click', loadLifecycle);
}

function setupModals() {
    // Team Modal
    const btnOpenTeam = document.getElementById('btn-open-create-team');
    const modalTeam = document.getElementById('modal-create-team');
    const btnCloseTeam = document.getElementById('btn-close-team-modal');
    const btnCancelTeam = document.getElementById('btn-cancel-team');
    const formTeam = document.getElementById('form-create-team');
    const selectScope = document.getElementById('select-team-scope');
    const divCompanyId = document.getElementById('div-team-company-id');

    if (selectScope && divCompanyId) {
        selectScope.addEventListener('change', () => {
            divCompanyId.style.display = selectScope.value === 'COMPANY' ? 'block' : 'none';
        });
    }

    if (btnOpenTeam && modalTeam) {
        btnOpenTeam.addEventListener('click', () => { modalTeam.style.display = 'flex'; });
    }
    const hideTeamModal = () => { if (modalTeam) modalTeam.style.display = 'none'; };
    if (btnCloseTeam) btnCloseTeam.addEventListener('click', hideTeamModal);
    if (btnCancelTeam) btnCancelTeam.addEventListener('click', hideTeamModal);

    if (formTeam) {
        formTeam.addEventListener('submit', async (e) => {
            e.preventDefault();
            const name = document.getElementById('input-team-name')?.value?.trim();
            const scopeType = selectScope?.value || 'GLOBAL';
            const companyId = scopeType === 'COMPANY' ? parseInt(document.getElementById('input-team-company-id')?.value, 10) : null;
            const description = document.getElementById('input-team-desc')?.value?.trim();

            if (!name) {
                alert('Please provide a team name.');
                return;
            }

            try {
                await createSupportTeam({ name, scopeType, companyId, description, active: true });
                hideTeamModal();
                formTeam.reset();
                await loadAdminTeams();
            } catch (err) {
                alert(`Failed to create team: ${err.message}`);
            }
        });
    }

    // Category Modal
    const btnOpenCat = document.getElementById('btn-open-create-category');
    const modalCat = document.getElementById('modal-create-category');
    const btnCloseCat = document.getElementById('btn-close-cat-modal');
    const btnCancelCat = document.getElementById('btn-cancel-cat');
    const formCat = document.getElementById('form-create-category');

    if (btnOpenCat && modalCat) {
        btnOpenCat.addEventListener('click', () => { modalCat.style.display = 'flex'; });
    }
    const hideCatModal = () => { if (modalCat) modalCat.style.display = 'none'; };
    if (btnCloseCat) btnCloseCat.addEventListener('click', hideCatModal);
    if (btnCancelCat) btnCancelCat.addEventListener('click', hideCatModal);

    if (formCat) {
        formCat.addEventListener('submit', async (e) => {
            e.preventDefault();
            const code = document.getElementById('input-cat-code')?.value?.trim()?.toUpperCase();
            const displayName = document.getElementById('input-cat-name')?.value?.trim();
            const description = document.getElementById('input-cat-desc')?.value?.trim();

            if (!code || !displayName) {
                alert('Please enter both category code and display name.');
                return;
            }

            try {
                await createCategory({ code, displayName, description, active: true, displayOrder: 10 });
                hideCatModal();
                formCat.reset();
                await loadCategories();
            } catch (err) {
                alert(`Failed to create category: ${err.message}`);
            }
        });
    }

    // Priority Modal
    const btnOpenPri = document.getElementById('btn-open-create-priority');
    const modalPri = document.getElementById('modal-create-priority');
    const btnClosePri = document.getElementById('btn-close-pri-modal');
    const btnCancelPri = document.getElementById('btn-cancel-pri');
    const formPri = document.getElementById('form-create-priority');

    if (btnOpenPri && modalPri) {
        btnOpenPri.addEventListener('click', () => { modalPri.style.display = 'flex'; });
    }
    const hidePriModal = () => { if (modalPri) modalPri.style.display = 'none'; };
    if (btnClosePri) btnClosePri.addEventListener('click', hidePriModal);
    if (btnCancelPri) btnCancelPri.addEventListener('click', hidePriModal);

    if (formPri) {
        formPri.addEventListener('submit', async (e) => {
            e.preventDefault();
            const code = document.getElementById('input-pri-code')?.value?.trim()?.toUpperCase();
            const displayName = document.getElementById('input-pri-name')?.value?.trim();
            const fr = parseInt(document.getElementById('input-pri-fr')?.value || '60', 10);
            const tr = parseInt(document.getElementById('input-pri-tr')?.value || '480', 10);

            if (!code || !displayName) {
                alert('Please enter priority code and name.');
                return;
            }

            try {
                await createPriority({ code, displayName, targetFirstResponseMinutes: fr, targetResolutionMinutes: tr, active: true });
                hidePriModal();
                formPri.reset();
                await loadPriorities();
            } catch (err) {
                alert(`Failed to create priority: ${err.message}`);
            }
        });
    }
}

export async function loadInitialData() {
    await Promise.all([
        loadAdminTeams(),
        loadCategories().catch(() => {}),
        loadPriorities().catch(() => {})
    ]);
}

export async function loadAdminTeams() {
    const tbody = document.getElementById('tbody-admin-support-teams') || document.getElementById('table-admin-teams-body');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="6" class="ticket-empty">Loading support teams...</td></tr>';

    try {
        const [summary, teams] = await Promise.all([
            fetchSupportTeamsSummary().catch(() => ({})),
            fetchSupportTeams().catch(() => [])
        ]);

        const teamList = Array.isArray(teams) ? teams : (teams.teams || teams.content || []);

        const kpiTeams = document.getElementById('admin-kpi-teams');
        if (kpiTeams) kpiTeams.textContent = summary.totalTeams || teamList.length || 0;
        const oldKpiTotal = document.getElementById('admin-teams-kpi-total');
        if (oldKpiTotal) oldKpiTotal.textContent = summary.totalTeams || teamList.length || 0;

        const kpiMembers = document.getElementById('admin-kpi-members');
        if (kpiMembers) kpiMembers.textContent = summary.totalMembers || 0;
        const oldKpiMembers = document.getElementById('admin-teams-kpi-members');
        if (oldKpiMembers) oldKpiMembers.textContent = summary.totalMembers || 0;

        const oldKpiSpec = document.getElementById('admin-teams-kpi-specialists');
        if (oldKpiSpec) oldKpiSpec.textContent = summary.specialistTeams || 0;

        const oldKpiScope = document.getElementById('admin-teams-kpi-scope');
        if (oldKpiScope) oldKpiScope.textContent = `${summary.globalTeams || 0} Global / ${summary.companyScopedTeams || 0} Company`;

        if (teamList.length === 0) {
            tbody.innerHTML = '<tr><td colspan="6" class="ticket-empty">No support teams configured yet.</td></tr>';
            return;
        }

        tbody.innerHTML = teamList.map(t => {
            const teamId = t.teamId || t.id;
            const isActive = t.status === 'ACTIVE' || t.active === true;
            return `
                <tr>
                    <td><strong style="color: #38bdf8; font-family: monospace;">${escapeHtml(teamId)}</strong></td>
                    <td style="font-weight: 600; color: #f8fafc;">${escapeHtml(t.name)}</td>
                    <td><span style="font-size: 11px; padding: 2px 6px; border-radius: 4px; background: rgba(56, 189, 248, 0.15); color: #38bdf8; font-weight: 700;">${escapeHtml(t.scopeType || 'GLOBAL')}</span></td>
                    <td style="color: #94a3b8;">${t.companyId ? `Company #${t.companyId}` : 'Platform-Wide'}</td>
                    <td>
                        <span class="ticket-status-pill ${isActive ? 'active' : 'inactive'}">
                            ● ${isActive ? 'ACTIVE' : 'INACTIVE'}
                        </span>
                    </td>
                    <td>
                        <button type="button" class="btn-toggle-team-status ticket-btn-secondary" data-id="${teamId}" data-active="${isActive}" style="padding: 2px 8px; font-size: 11px;">
                            ${isActive ? 'Deactivate' : 'Activate'}
                        </button>
                    </td>
                </tr>
            `;
        }).join('');

        tbody.querySelectorAll('.btn-toggle-team-status').forEach(btn => {
            btn.addEventListener('click', async () => {
                const id = btn.dataset.id;
                const nextStatus = btn.dataset.active === 'true' ? 'INACTIVE' : 'ACTIVE';
                try {
                    await updateSupportTeamStatus(id, nextStatus);
                    await loadAdminTeams();
                } catch (err) {
                    alert(`Failed to update team status: ${err.message}`);
                }
            });
        });

    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="6" class="ticket-empty" style="color: #ef4444;">Failed to load teams: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export async function loadCategories() {
    const tbody = document.getElementById('tbody-admin-categories');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="6" class="ticket-empty">Loading categories...</td></tr>';

    try {
        const [summary, categories] = await Promise.all([
            fetchClassificationSummary().catch(() => ({})),
            fetchCategoriesAdmin().catch(() => [])
        ]);

        const catList = Array.isArray(categories) ? categories : (categories.categories || categories.content || []);

        const kpiCat = document.getElementById('admin-kpi-categories');
        if (kpiCat) kpiCat.textContent = summary.activeCategories || catList.length || 0;

        if (catList.length === 0) {
            tbody.innerHTML = '<tr><td colspan="6" class="ticket-empty">No classification categories configured.</td></tr>';
            return;
        }

        tbody.innerHTML = catList.map(c => {
            const catId = c.id || c.categoryId;
            const isActive = c.active === true || c.status === 'ACTIVE';
            return `
                <tr>
                    <td style="font-family: monospace; color: #94a3b8;">${escapeHtml(catId)}</td>
                    <td><strong style="color: #38bdf8; font-family: monospace;">${escapeHtml(c.code)}</strong></td>
                    <td style="font-weight: 600; color: #f8fafc;">${escapeHtml(c.displayName || c.name)}</td>
                    <td style="color: #94a3b8;">${c.displayOrder || 0}</td>
                    <td>
                        <span class="ticket-status-pill ${isActive ? 'active' : 'inactive'}">
                            ● ${isActive ? 'ACTIVE' : 'INACTIVE'}
                        </span>
                    </td>
                    <td>
                        <button type="button" class="btn-toggle-cat-status ticket-btn-secondary" data-id="${catId}" data-active="${isActive}" style="padding: 2px 8px; font-size: 11px;">
                            ${isActive ? 'Deactivate' : 'Activate'}
                        </button>
                    </td>
                </tr>
            `;
        }).join('');

        tbody.querySelectorAll('.btn-toggle-cat-status').forEach(btn => {
            btn.addEventListener('click', async () => {
                const id = btn.dataset.id;
                const nextActive = btn.dataset.active !== 'true';
                try {
                    await updateCategoryStatus(id, nextActive);
                    await loadCategories();
                } catch (err) {
                    alert(`Failed to toggle category: ${err.message}`);
                }
            });
        });

    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="6" class="ticket-empty" style="color: #ef4444;">Failed to load categories: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export async function loadPriorities() {
    const tbody = document.getElementById('tbody-admin-priorities');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="5" class="ticket-empty">Loading priorities...</td></tr>';

    try {
        const [summary, priorities] = await Promise.all([
            fetchPrioritySummary().catch(() => ({})),
            fetchPriorities().catch(() => [])
        ]);

        const priList = Array.isArray(priorities) ? priorities : (priorities.priorities || priorities.content || []);

        const kpiPri = document.getElementById('admin-kpi-priorities');
        if (kpiPri) kpiPri.textContent = summary.activePriorities || priList.length || 0;

        if (priList.length === 0) {
            tbody.innerHTML = '<tr><td colspan="5" class="ticket-empty">No priority rules found.</td></tr>';
            return;
        }

        tbody.innerHTML = priList.map(p => {
            const isActive = p.active === true || p.status === 'ACTIVE';
            return `
                <tr>
                    <td><strong style="color: #f59e0b; font-family: monospace;">${escapeHtml(p.code)}</strong></td>
                    <td style="font-weight: 600; color: #f8fafc;">${escapeHtml(p.displayName || p.name)}</td>
                    <td style="color: #38bdf8;">${p.targetFirstResponseMinutes ? `${p.targetFirstResponseMinutes}m` : 'N/A'}</td>
                    <td style="color: #a855f7;">${p.targetResolutionMinutes ? `${p.targetResolutionMinutes}m` : 'N/A'}</td>
                    <td>
                        <span class="ticket-status-pill ${isActive ? 'active' : 'inactive'}">
                            ● ${isActive ? 'ACTIVE' : 'INACTIVE'}
                        </span>
                    </td>
                </tr>
            `;
        }).join('');

    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="5" class="ticket-empty" style="color: #ef4444;">Failed to load priorities: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export async function loadLifecycle() {
    const tbody = document.getElementById('tbody-admin-lifecycle');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="5" class="ticket-empty">Loading lifecycle statuses...</td></tr>';

    try {
        const statuses = await fetchStatuses();
        const statusList = Array.isArray(statuses) ? statuses : (statuses.statuses || statuses.content || []);

        if (statusList.length === 0) {
            tbody.innerHTML = '<tr><td colspan="5" class="ticket-empty">No lifecycle statuses configured.</td></tr>';
            return;
        }

        tbody.innerHTML = statusList.map(s => `
            <tr>
                <td><strong style="color: #38bdf8; font-family: monospace;">${escapeHtml(s.code || s.status)}</strong></td>
                <td style="font-weight: 600; color: #f8fafc;">${escapeHtml(s.displayName || s.name || s.code)}</td>
                <td><span style="color: ${s.terminal ? '#ef4444' : '#10b981'}; font-weight: 600;">${s.terminal ? 'Yes (Final)' : 'No (Active)'}</span></td>
                <td><span style="color: ${s.customerVisible ? '#10b981' : '#94a3b8'};">${s.customerVisible ? 'Visible' : 'Internal Only'}</span></td>
                <td style="color: #94a3b8; font-size: 12px;">${escapeHtml(s.description || '-')}</td>
            </tr>
        `).join('');

    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="5" class="ticket-empty" style="color: #ef4444;">Failed to load lifecycle: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/[&<>"']/g, m => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#039;'
    }[m]));
}
