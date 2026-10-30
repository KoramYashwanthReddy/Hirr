import { IntegrationCoreApi } from './api.js';

// State management
let allProviders = [];
let allInstances = [];
let currentScope = '';
let currentCategory = '';
let userContext = {
    role: 'USER',
    isPlatformAdmin: false,
    companyId: null,
    companyName: ''
};

// DOM References
const kpiTotalProviders = document.getElementById('kpiTotalProviders');
const kpiTotalInstances = document.getElementById('kpiTotalInstances');
const kpiConnectedInstances = document.getElementById('kpiConnectedInstances');
const kpiPendingInstances = document.getElementById('kpiPendingInstances');

const instancesTableBody = document.getElementById('instancesTableBody');
const instanceCountLabel = document.getElementById('instanceCountLabel');
const catalogGrid = document.getElementById('catalogGrid');
const catalogCountLabel = document.getElementById('catalogCountLabel');

const scopeTabGroup = document.getElementById('scopeTabGroup');
const tabPlatformScope = document.getElementById('tabPlatformScope');
const filterCategory = document.getElementById('filterCategory');
const btnRefresh = document.getElementById('btnRefresh');

const userRoleBadge = document.getElementById('userRoleBadge');
const userCompanyBadge = document.getElementById('userCompanyBadge');
const navDashboardLink = document.getElementById('navDashboardLink');
const backBtn = document.getElementById('backBtn');

// Modals
const modalRegister = document.getElementById('modalRegister');
const formRegisterInstance = document.getElementById('formRegisterInstance');
const regProviderId = document.getElementById('regProviderId');
const regName = document.getElementById('regName');
const regScope = document.getElementById('regScope');
const regScopePlatformOption = document.getElementById('regScopePlatformOption');
const regCompanyGroup = document.getElementById('regCompanyGroup');
const regCompanyId = document.getElementById('regCompanyId');
const regConfigMetadata = document.getElementById('regConfigMetadata');
const btnOpenRegisterModal = document.getElementById('btnOpenRegisterModal');
const btnCloseRegisterModal = document.getElementById('btnCloseRegisterModal');
const btnCancelRegister = document.getElementById('btnCancelRegister');

const modalStatus = document.getElementById('modalStatus');
const formChangeStatus = document.getElementById('formChangeStatus');
const statusInstanceId = document.getElementById('statusInstanceId');
const statusInstanceName = document.getElementById('statusInstanceName');
const statusCurrentBadge = document.getElementById('statusCurrentBadge');
const statusTargetState = document.getElementById('statusTargetState');
const statusReason = document.getElementById('statusReason');
const btnCloseStatusModal = document.getElementById('btnCloseStatusModal');
const btnCancelStatus = document.getElementById('btnCancelStatus');

const modalActivity = document.getElementById('modalActivity');
const activityTableBody = document.getElementById('activityTableBody');
const btnCloseActivityModal = document.getElementById('btnCloseActivityModal');
const btnCloseActivityBtn = document.getElementById('btnCloseActivityBtn');

// Modals: Ownership & Transfer (Module 03)
const modalOwnership = document.getElementById('modalOwnership');
const btnCloseOwnershipModal = document.getElementById('btnCloseOwnershipModal');
const btnCloseOwnershipBtn = document.getElementById('btnCloseOwnershipBtn');
const btnVerifyOwnershipIntegrity = document.getElementById('btnVerifyOwnershipIntegrity');
const btnOpenTransferFromOwnership = document.getElementById('btnOpenTransferFromOwnership');

const ownInstanceName = document.getElementById('ownInstanceName');
const ownInstanceKey = document.getElementById('ownInstanceKey');
const ownScopeBadge = document.getElementById('ownScopeBadge');
const ownCompanyName = document.getElementById('ownCompanyName');
const ownCompanyMeta = document.getElementById('ownCompanyMeta');
const ownUserName = document.getElementById('ownUserName');
const ownUserMeta = document.getElementById('ownUserMeta');
const ownIntegrityBadge = document.getElementById('ownIntegrityBadge');
const ownIntegrityNotes = document.getElementById('ownIntegrityNotes');
const ownCreatedBy = document.getElementById('ownCreatedBy');
const ownCreatedAt = document.getElementById('ownCreatedAt');
const ownUpdatedBy = document.getElementById('ownUpdatedBy');
const ownUpdatedAt = document.getElementById('ownUpdatedAt');

const modalTransfer = document.getElementById('modalTransfer');
const btnCloseTransferModal = document.getElementById('btnCloseTransferModal');
const btnCancelTransfer = document.getElementById('btnCancelTransfer');
const formTransferOwnership = document.getElementById('formTransferOwnership');
const transferInstanceId = document.getElementById('transferInstanceId');
const transferInstanceName = document.getElementById('transferInstanceName');
const transferTargetScope = document.getElementById('transferTargetScope');
const transferScopePlatformOption = document.getElementById('transferScopePlatformOption');
const transferCompanyGroup = document.getElementById('transferCompanyGroup');
const transferTargetCompanyId = document.getElementById('transferTargetCompanyId');
const transferUserGroup = document.getElementById('transferUserGroup');
const transferTargetUserId = document.getElementById('transferTargetUserId');
const transferReason = document.getElementById('transferReason');
const btnSubmitTransfer = document.getElementById('btnSubmitTransfer');

let currentOwnershipInstanceId = null;

const toastContainer = document.getElementById('toastContainer');

// ==========================================
// INITIALIZATION
// ==========================================
document.addEventListener('DOMContentLoaded', async () => {
    initUserContext();
    bindEvents();
    await loadData();
});

function initUserContext() {
    const token = IntegrationCoreApi.getAuthToken();
    if (!token) return;

    try {
        const payloadBase64 = token.split('.')[1];
        const payloadJson = atob(payloadBase64.replace(/-/g, '+').replace(/_/g, '/'));
        const payload = JSON.parse(payloadJson);

        const roles = payload.roles || [];
        const role = payload.role || (roles.length > 0 ? roles[0].replace('ROLE_', '') : 'USER');
        userContext.role = role;
        userContext.isPlatformAdmin = (role === 'SUPER_ADMIN' || role === 'ADMIN' || roles.includes('ROLE_SUPER_ADMIN') || roles.includes('ROLE_ADMIN'));

        userRoleBadge.textContent = role;
        if (userContext.isPlatformAdmin) {
            tabPlatformScope.style.display = 'inline-block';
            regScopePlatformOption.style.display = 'block';
            regCompanyGroup.style.display = 'block';
            if (transferScopePlatformOption) {
                transferScopePlatformOption.style.display = 'block';
            }
            userRoleBadge.style.backgroundColor = '#EFF6FF';
            userRoleBadge.style.color = '#1D4ED8';
            userRoleBadge.style.borderColor = '#BFDBFE';
        }

        // Dashboard back-link
        const backUrl = userContext.isPlatformAdmin ? '/superadmin/dashboard.html' : '/app/dashboard/';
        navDashboardLink.href = backUrl;
        backBtn.href = backUrl;

    } catch (e) {
        console.warn('Could not parse user JWT payload', e);
    }
}

function bindEvents() {
    btnRefresh.addEventListener('click', () => loadData(true));

    // Scope tab filtering
    scopeTabGroup.querySelectorAll('.ir-tab-btn').forEach(btn => {
        btn.addEventListener('click', (e) => {
            scopeTabGroup.querySelectorAll('.ir-tab-btn').forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            currentScope = btn.dataset.scope;
            applyFilters();
        });
    });

    // Category filter
    filterCategory.addEventListener('change', (e) => {
        currentCategory = e.target.value;
        applyFilters();
    });

    // Register Modal
    btnOpenRegisterModal.addEventListener('click', () => openRegisterModal());
    btnCloseRegisterModal.addEventListener('click', () => closeModal(modalRegister));
    btnCancelRegister.addEventListener('click', () => closeModal(modalRegister));
    formRegisterInstance.addEventListener('submit', handleRegisterSubmit);

    // Status Modal
    btnCloseStatusModal.addEventListener('click', () => closeModal(modalStatus));
    btnCancelStatus.addEventListener('click', () => closeModal(modalStatus));
    formChangeStatus.addEventListener('submit', handleChangeStatusSubmit);

    // Activity Modal
    btnCloseActivityModal.addEventListener('click', () => closeModal(modalActivity));
    btnCloseActivityBtn.addEventListener('click', () => closeModal(modalActivity));

    // Ownership Modal (Module 03)
    btnCloseOwnershipModal.addEventListener('click', () => closeModal(modalOwnership));
    btnCloseOwnershipBtn.addEventListener('click', () => closeModal(modalOwnership));
    btnVerifyOwnershipIntegrity.addEventListener('click', () => handleVerifyOwnershipIntegrity(currentOwnershipInstanceId));
    btnOpenTransferFromOwnership.addEventListener('click', () => {
        closeModal(modalOwnership);
        openTransferModal(currentOwnershipInstanceId);
    });

    // Transfer Modal (Module 03)
    btnCloseTransferModal.addEventListener('click', () => closeModal(modalTransfer));
    btnCancelTransfer.addEventListener('click', () => closeModal(modalTransfer));
    transferTargetScope.addEventListener('change', handleTransferScopeChange);
    formTransferOwnership.addEventListener('submit', handleTransferSubmit);
}

// ==========================================
// DATA LOADING
// ==========================================
async function loadData(showToast = false) {
    try {
        instancesTableBody.innerHTML = '<tr><td colspan="7" class="ir-empty-state">Loading integration data...</td></tr>';
        catalogGrid.innerHTML = '<div class="ir-empty-state" style="grid-column: 1 / -1;">Loading provider catalog...</div>';

        const [providersRes, instancesRes] = await Promise.all([
            IntegrationCoreApi.listProviders(),
            IntegrationCoreApi.listInstances()
        ]);

        allProviders = providersRes || [];
        allInstances = instancesRes || [];

        populateProviderDropdown();
        applyFilters();
        updateKpis();

        if (showToast) {
            showNotification('Integration data synchronized successfully', 'success');
        }
    } catch (err) {
        console.error('Failed to load integration core data:', err);
        showNotification(err.message || 'Failed to load integration data', 'danger');
        instancesTableBody.innerHTML = `<tr><td colspan="7" class="ir-empty-state" style="color:var(--ir-danger);">Failed to load data: ${err.message}</td></tr>`;
    }
}

function updateKpis() {
    kpiTotalProviders.textContent = allProviders.length;
    kpiTotalInstances.textContent = allInstances.length;

    const connected = allInstances.filter(i => i.status === 'CONNECTED').length;
    const pending = allInstances.filter(i => i.status !== 'CONNECTED').length;

    kpiConnectedInstances.textContent = connected;
    kpiPendingInstances.textContent = pending;
}

function populateProviderDropdown() {
    regProviderId.innerHTML = '<option value="">Select a provider...</option>';
    allProviders.forEach(p => {
        const opt = document.createElement('option');
        opt.value = p.providerId;
        opt.textContent = `${p.name} (${p.category})`;
        opt.dataset.supportedScopes = (p.supportedScopes || []).join(',');
        regProviderId.appendChild(opt);
    });
}

// ==========================================
// FILTERING & RENDERING
// ==========================================
function applyFilters() {
    // 1. Filter Instances
    const filteredInstances = allInstances.filter(inst => {
        const matchesScope = !currentScope || inst.scope === currentScope;
        const matchesCategory = !currentCategory || inst.providerCategory === currentCategory;
        return matchesScope && matchesCategory;
    });
    renderInstancesTable(filteredInstances);

    // 2. Filter Providers
    const filteredProviders = allProviders.filter(prov => {
        const matchesScope = !currentScope || (prov.supportedScopes && prov.supportedScopes.includes(currentScope));
        const matchesCategory = !currentCategory || prov.category === currentCategory;
        return matchesScope && matchesCategory;
    });
    renderCatalogGrid(filteredProviders);
}

function renderInstancesTable(instances) {
    instanceCountLabel.textContent = `Showing ${instances.length} of ${allInstances.length} instances`;

    if (!instances || instances.length === 0) {
        instancesTableBody.innerHTML = `
            <tr>
                <td colspan="7" class="ir-empty-state">
                    No integration instances found in this scope. 
                    <button type="button" class="ir-btn ir-btn-secondary ir-btn-sm" style="margin-left:8px;" onclick="document.getElementById('btnOpenRegisterModal').click()">
                        + Register First Instance
                    </button>
                </td>
            </tr>`;
        return;
    }

    instancesTableBody.innerHTML = instances.map(inst => {
        const scopeBadge = `<span class="ir-badge ir-badge-scope">${escapeHtml(inst.scope)}</span>`;
        const statusBadge = `<span class="ir-badge ir-badge-status-${escapeHtml(inst.status)}">${escapeHtml(inst.status)}</span>`;

        let ownerDisplay = 'Platform-wide';
        if (inst.scope === 'COMPANY') {
            ownerDisplay = escapeHtml(inst.companyName || `Company #${inst.companyId}`);
        } else if (inst.scope === 'PERSONAL_USER') {
            ownerDisplay = escapeHtml(inst.userName || `User #${inst.userId}`);
        }

        const dateStr = inst.updatedAt ? new Date(inst.updatedAt).toLocaleDateString(undefined, {
            month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit'
        }) : '-';

        return `
            <tr>
                <td>
                    <div style="font-weight:700; color:var(--ir-text-primary);">${escapeHtml(inst.name)}</div>
                    <div style="font-size:0.75rem; color:var(--ir-text-muted); font-family:var(--ir-font-mono);">${escapeHtml(inst.instanceKey)}</div>
                </td>
                <td>
                    <div style="font-weight:600;">${escapeHtml(inst.providerName || inst.providerId)}</div>
                    <div style="font-size:0.75rem; color:var(--ir-text-muted);">${escapeHtml(inst.providerCategory || '')}</div>
                </td>
                <td>${scopeBadge}</td>
                <td><span style="font-size:0.82rem; color:var(--ir-text-secondary);">${ownerDisplay}</span></td>
                <td>
                    ${statusBadge}
                    ${inst.statusMessage ? `<div style="font-size:0.74rem; color:var(--ir-text-muted); margin-top:2px;">${escapeHtml(inst.statusMessage)}</div>` : ''}
                </td>
                <td style="font-size:0.8rem; color:var(--ir-text-muted);">${dateStr}</td>
                <td style="text-align:right;">
                    <div style="display:inline-flex; gap:6px; justify-content:flex-end;">
                        <button type="button" class="ir-btn ir-btn-secondary ir-btn-sm btn-ownership" data-id="${inst.id}" title="Inspect Tenant Boundaries &amp; Invariants">
                            Owner
                        </button>
                        <button type="button" class="ir-btn ir-btn-secondary ir-btn-sm btn-status" data-id="${inst.id}">
                            State
                        </button>
                        <button type="button" class="ir-btn ir-btn-secondary ir-btn-sm btn-activity" data-id="${inst.id}" title="View Activity Trail">
                            Trail
                        </button>
                        <button type="button" class="ir-btn ir-btn-danger ir-btn-sm btn-delete" data-id="${inst.id}" title="Delete Instance">
                            &times;
                        </button>
                    </div>
                </td>
            </tr>`;
    }).join('');

    // Attach row button events
    instancesTableBody.querySelectorAll('.btn-ownership').forEach(btn => {
        btn.addEventListener('click', () => openOwnershipModal(Number(btn.dataset.id)));
    });
    instancesTableBody.querySelectorAll('.btn-status').forEach(btn => {
        btn.addEventListener('click', () => openStatusModal(Number(btn.dataset.id)));
    });
    instancesTableBody.querySelectorAll('.btn-activity').forEach(btn => {
        btn.addEventListener('click', () => openActivityModal(Number(btn.dataset.id)));
    });
    instancesTableBody.querySelectorAll('.btn-delete').forEach(btn => {
        btn.addEventListener('click', () => handleDeleteInstance(Number(btn.dataset.id)));
    });
}

function renderCatalogGrid(providers) {
    catalogCountLabel.textContent = `Showing ${providers.length} of ${allProviders.length} providers`;

    if (!providers || providers.length === 0) {
        catalogGrid.innerHTML = '<div class="ir-empty-state" style="grid-column: 1 / -1;">No providers match the current category or scope filter.</div>';
        return;
    }

    catalogGrid.innerHTML = providers.map(p => {
        const scopesPills = (p.supportedScopes || []).map(s => `<span class="ir-badge ir-badge-scope" style="font-size:0.68rem;">${escapeHtml(s)}</span>`).join(' ');
        const authBadge = `<span class="ir-badge" style="background:#F3F4F6; color:#374151; border:1px solid #E5E7EB; font-size:0.68rem;">${escapeHtml(p.authType)}</span>`;

        return `
            <div class="ir-provider-card">
                <div>
                    <div class="ir-provider-top">
                        <div class="ir-provider-icon">
                            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" style="color:var(--ir-primary);"><rect x="2" y="2" width="20" height="20" rx="4"></rect><path d="M7 12h10M12 7v10"></path></svg>
                        </div>
                        <div>
                            <div class="ir-provider-cat">${escapeHtml(p.category)}</div>
                            <div class="ir-provider-name">${escapeHtml(p.name)}</div>
                        </div>
                    </div>
                    <p class="ir-provider-desc" style="margin-top:12px;">${escapeHtml(p.description || '')}</p>
                    <div style="display:flex; flex-wrap:wrap; gap:5px; margin-top:12px;">
                        ${authBadge}
                        ${scopesPills}
                    </div>
                </div>
                <div class="ir-provider-footer">
                    <a href="${escapeHtml(p.docsUrl || '#')}" target="_blank" rel="noopener noreferrer" style="font-size:0.78rem; color:var(--ir-text-muted); text-decoration:none;">Docs &nearr;</a>
                    <button type="button" class="ir-btn ir-btn-primary ir-btn-sm btn-quick-register" data-provider-id="${escapeHtml(p.providerId)}" data-provider-name="${escapeHtml(p.name)}">
                        Configure
                    </button>
                </div>
            </div>`;
    }).join('');

    catalogGrid.querySelectorAll('.btn-quick-register').forEach(btn => {
        btn.addEventListener('click', () => {
            openRegisterModal(btn.dataset.providerId, btn.dataset.providerName);
        });
    });
}

// ==========================================
// MODAL ACTIONS
// ==========================================
function openRegisterModal(preselectProviderId = null, preselectProviderName = null) {
    formRegisterInstance.reset();
    if (preselectProviderId) {
        regProviderId.value = preselectProviderId;
        regName.value = preselectProviderName ? `${preselectProviderName} Connection` : '';
    }
    openModal(modalRegister);
}

async function handleRegisterSubmit(e) {
    e.preventDefault();

    const providerId = regProviderId.value.trim();
    const name = regName.value.trim();
    const scope = regScope.value;
    const companyIdStr = regCompanyId ? regCompanyId.value.trim() : '';
    const configMetadata = regConfigMetadata.value.trim();

    // Validate JSON if provided
    if (configMetadata) {
        try {
            JSON.parse(configMetadata);
        } catch (jsonErr) {
            showNotification('Configuration metadata must be valid JSON', 'danger');
            return;
        }
    }

    const payload = {
        providerId,
        name,
        scope,
        configMetadata: configMetadata || null
    };

    if (scope === 'COMPANY' && userContext.isPlatformAdmin && companyIdStr) {
        payload.companyId = Number(companyIdStr);
    }

    try {
        const btnSubmit = document.getElementById('btnSubmitRegister');
        btnSubmit.disabled = true;
        btnSubmit.textContent = 'Registering...';

        const created = await IntegrationCoreApi.createInstance(payload);
        closeModal(modalRegister);
        showNotification(`Registered instance '${created.name}' successfully!`, 'success');
        await loadData();
    } catch (err) {
        showNotification(err.message || 'Failed to create integration instance', 'danger');
    } finally {
        const btnSubmit = document.getElementById('btnSubmitRegister');
        btnSubmit.disabled = false;
        btnSubmit.textContent = 'Register Instance';
    }
}

function openStatusModal(instanceId) {
    const inst = allInstances.find(i => i.id === instanceId);
    if (!inst) return;

    statusInstanceId.value = inst.id;
    statusInstanceName.textContent = inst.name;
    statusCurrentBadge.innerHTML = `<span class="ir-badge ir-badge-status-${escapeHtml(inst.status)}">${escapeHtml(inst.status)}</span>`;
    statusReason.value = '';

    statusTargetState.innerHTML = '';
    const permitted = inst.permittedNextStates || [];
    if (permitted.length === 0) {
        statusTargetState.innerHTML = '<option value="">No permitted transitions available</option>';
        document.getElementById('btnSubmitStatus').disabled = true;
    } else {
        document.getElementById('btnSubmitStatus').disabled = false;
        permitted.forEach(st => {
            const opt = document.createElement('option');
            opt.value = st;
            opt.textContent = `${st}`;
            statusTargetState.appendChild(opt);
        });
    }

    openModal(modalStatus);
}

async function handleChangeStatusSubmit(e) {
    e.preventDefault();
    const id = Number(statusInstanceId.value);
    const targetStatus = statusTargetState.value;
    const reason = statusReason.value.trim();

    if (!targetStatus) return;

    try {
        const btnSubmit = document.getElementById('btnSubmitStatus');
        btnSubmit.disabled = true;
        btnSubmit.textContent = 'Updating...';

        const updated = await IntegrationCoreApi.changeStatus(id, targetStatus, reason);
        closeModal(modalStatus);
        showNotification(`Status updated to ${updated.status}`, 'success');
        await loadData();
    } catch (err) {
        showNotification(err.message || 'Failed to transition status', 'danger');
    } finally {
        const btnSubmit = document.getElementById('btnSubmitStatus');
        btnSubmit.disabled = false;
        btnSubmit.textContent = 'Apply Transition';
    }
}

async function openActivityModal(instanceId) {
    openModal(modalActivity);
    activityTableBody.innerHTML = '<tr><td colspan="5" class="ir-empty-state">Loading activity trail...</td></tr>';

    try {
        const activities = await IntegrationCoreApi.getInstanceActivity(instanceId);
        if (!activities || activities.length === 0) {
            activityTableBody.innerHTML = '<tr><td colspan="5" class="ir-empty-state">No recorded activity logs for this instance yet.</td></tr>';
            return;
        }

        activityTableBody.innerHTML = activities.map(act => {
            const time = act.createdAt ? new Date(act.createdAt).toLocaleString() : '-';
            const trans = (act.previousStatus || act.newStatus)
                ? `${act.previousStatus || 'INIT'} &rarr; ${act.newStatus || '-'}`
                : '-';

            return `
                <tr>
                    <td style="font-size:0.78rem; color:var(--ir-text-muted);">${escapeHtml(time)}</td>
                    <td><span class="ir-badge" style="background:#F1F5F9; color:#1E293B; border:1px solid #CBD5E1;">${escapeHtml(act.eventType)}</span></td>
                    <td style="font-weight:600; font-size:0.8rem;">${trans}</td>
                    <td>
                        <div style="font-weight:600;">${escapeHtml(act.performedBy)}</div>
                        <div style="font-size:0.72rem; color:var(--ir-text-muted);">${escapeHtml(act.userRole)}</div>
                    </td>
                    <td style="font-size:0.82rem; color:var(--ir-text-secondary);">${escapeHtml(act.details || '-')}</td>
                </tr>`;
        }).join('');
    } catch (err) {
        activityTableBody.innerHTML = `<tr><td colspan="5" class="ir-empty-state" style="color:var(--ir-danger);">Failed to load activity trail: ${err.message}</td></tr>`;
    }
}

async function handleDeleteInstance(instanceId) {
    const inst = allInstances.find(i => i.id === instanceId);
    const name = inst ? inst.name : `#${instanceId}`;

    if (!confirm(`Are you sure you want to delete integration instance '${name}'? This will disconnect the instance and remove its configuration.`)) {
        return;
    }

    try {
        await IntegrationCoreApi.deleteInstance(instanceId);
        showNotification(`Integration instance '${name}' deleted successfully`, 'success');
        await loadData();
    } catch (err) {
        showNotification(err.message || 'Failed to delete integration instance', 'danger');
    }
}

// ==========================================
// OWNERSHIP & MULTI-TENANT ACTIONS (Module 03)
// ==========================================
async function openOwnershipModal(instanceId) {
    const inst = allInstances.find(i => i.id === instanceId);
    if (!inst) return;

    currentOwnershipInstanceId = instanceId;
    openModal(modalOwnership);

    ownInstanceName.textContent = inst.name;
    ownInstanceKey.textContent = inst.instanceKey;
    ownScopeBadge.innerHTML = `<span class="ir-badge ir-badge-scope">${escapeHtml(inst.scope)}</span>`;
    ownCompanyName.textContent = 'Loading...';
    ownCompanyMeta.textContent = '';
    ownUserName.textContent = 'Loading...';
    ownUserMeta.textContent = '';
    ownIntegrityBadge.textContent = 'Checking...';
    ownIntegrityBadge.className = 'ir-badge';
    ownIntegrityNotes.textContent = 'Inspecting structural tenant invariants...';
    ownCreatedBy.textContent = '-';
    ownCreatedAt.textContent = '-';
    ownUpdatedBy.textContent = '-';
    ownUpdatedAt.textContent = '-';
    btnOpenTransferFromOwnership.style.display = 'none';

    try {
        const ownership = await IntegrationCoreApi.getOwnership(instanceId);

        ownScopeBadge.innerHTML = `<span class="ir-badge ir-badge-scope">${escapeHtml(ownership.scope)}</span>`;
        if (ownership.scope === 'COMPANY') {
            ownCompanyName.textContent = ownership.companyName || `Company #${ownership.companyId}`;
            ownCompanyMeta.textContent = `Company ID: ${ownership.companyId ?? 'N/A'}`;
            ownUserName.textContent = 'N/A (Organization Scoped)';
            ownUserMeta.textContent = 'No individual user bound';
        } else if (ownership.scope === 'PERSONAL_USER') {
            ownCompanyName.textContent = 'N/A (Personal Scoped)';
            ownCompanyMeta.textContent = 'No company bound';
            ownUserName.textContent = ownership.userName || `User #${ownership.userId}`;
            ownUserMeta.textContent = `User ID: ${ownership.userId ?? 'N/A'}`;
        } else {
            ownCompanyName.textContent = 'Platform / System';
            ownCompanyMeta.textContent = 'Platform-wide resource';
            ownUserName.textContent = 'System Owned';
            ownUserMeta.textContent = 'Platform-level execution';
        }

        if (ownership.invariantsValid) {
            ownIntegrityBadge.textContent = 'Valid Invariants';
            ownIntegrityBadge.style.backgroundColor = '#ECFDF5';
            ownIntegrityBadge.style.color = '#065F46';
            ownIntegrityBadge.style.borderColor = '#A7F3D0';
            ownIntegrityNotes.textContent = 'Structural ownership invariants verified. Scope matches tenant references perfectly.';
        } else {
            ownIntegrityBadge.textContent = 'Invariant Violations';
            ownIntegrityBadge.style.backgroundColor = '#FEF2F2';
            ownIntegrityBadge.style.color = '#991B1B';
            ownIntegrityBadge.style.borderColor = '#FECACA';
            const issues = (ownership.integrityIssues || []).join('; ');
            ownIntegrityNotes.textContent = `Violations detected: ${issues}`;
        }

        ownCreatedBy.textContent = ownership.createdBy ? `User #${ownership.createdBy}` : 'System';
        ownCreatedAt.textContent = ownership.createdAt ? new Date(ownership.createdAt).toLocaleString() : '-';
        ownUpdatedBy.textContent = ownership.updatedBy ? `User #${ownership.updatedBy}` : 'System';
        ownUpdatedAt.textContent = ownership.updatedAt ? new Date(ownership.updatedAt).toLocaleString() : '-';

        const perms = ownership.callerPermissions || [];
        if (perms.includes('TRANSFER_OWNERSHIP') || userContext.isPlatformAdmin) {
            btnOpenTransferFromOwnership.style.display = 'inline-block';
        }
    } catch (err) {
        ownIntegrityBadge.textContent = 'Error';
        ownIntegrityNotes.textContent = `Failed to fetch ownership metadata: ${err.message}`;
        showNotification(err.message || 'Failed to inspect ownership metadata', 'danger');
    }
}

async function handleVerifyOwnershipIntegrity(instanceId) {
    if (!instanceId) return;

    btnVerifyOwnershipIntegrity.disabled = true;
    btnVerifyOwnershipIntegrity.textContent = 'Verifying...';

    try {
        const result = await IntegrationCoreApi.verifyOwnership(instanceId);
        if (result.invariantsValid) {
            ownIntegrityBadge.textContent = 'Valid Invariants';
            ownIntegrityBadge.style.backgroundColor = '#ECFDF5';
            ownIntegrityBadge.style.color = '#065F46';
            ownIntegrityBadge.style.borderColor = '#A7F3D0';
            ownIntegrityNotes.textContent = 'Integrity verification passed: All tenant boundary invariants are structurally sound.';
            showNotification('Ownership invariants verified successfully!', 'success');
        } else {
            ownIntegrityBadge.textContent = 'Violations Detected';
            ownIntegrityBadge.style.backgroundColor = '#FEF2F2';
            ownIntegrityBadge.style.color = '#991B1B';
            ownIntegrityBadge.style.borderColor = '#FECACA';
            const issues = (result.integrityIssues || []).join('; ');
            ownIntegrityNotes.textContent = `Verification warnings: ${issues}`;
            showNotification('Ownership invariant violations detected!', 'danger');
        }
    } catch (err) {
        showNotification(err.message || 'Invariant verification check failed', 'danger');
    } finally {
        btnVerifyOwnershipIntegrity.disabled = false;
        btnVerifyOwnershipIntegrity.innerHTML = '&#10003; Verify Invariants';
    }
}

function openTransferModal(instanceId) {
    const inst = allInstances.find(i => i.id === instanceId);
    if (!inst) return;

    formTransferOwnership.reset();
    transferInstanceId.value = inst.id;
    transferInstanceName.textContent = inst.name;
    transferTargetScope.value = inst.scope === 'PERSONAL_USER' ? 'COMPANY' : 'PERSONAL_USER';
    handleTransferScopeChange();
    openModal(modalTransfer);
}

function handleTransferScopeChange() {
    const target = transferTargetScope.value;
    if (target === 'COMPANY') {
        transferCompanyGroup.style.display = 'block';
        transferUserGroup.style.display = 'none';
        transferTargetCompanyId.required = true;
        transferTargetUserId.required = false;
    } else if (target === 'PERSONAL_USER') {
        transferCompanyGroup.style.display = 'none';
        transferUserGroup.style.display = 'block';
        transferTargetCompanyId.required = false;
        transferTargetUserId.required = true;
    } else { // PLATFORM
        transferCompanyGroup.style.display = 'none';
        transferUserGroup.style.display = 'none';
        transferTargetCompanyId.required = false;
        transferTargetUserId.required = false;
    }
}

async function handleTransferSubmit(e) {
    e.preventDefault();

    const id = Number(transferInstanceId.value);
    const targetScope = transferTargetScope.value;
    const reason = transferReason.value.trim();

    const payload = {
        targetScope,
        reason
    };

    if (targetScope === 'COMPANY') {
        const cId = transferTargetCompanyId.value.trim();
        if (!cId) {
            showNotification('Target Company ID is required for COMPANY scope', 'danger');
            return;
        }
        payload.targetCompanyId = Number(cId);
    } else if (targetScope === 'PERSONAL_USER') {
        const uId = transferTargetUserId.value.trim();
        if (!uId) {
            showNotification('Target User ID is required for PERSONAL_USER scope', 'danger');
            return;
        }
        payload.targetUserId = Number(uId);
    }

    try {
        btnSubmitTransfer.disabled = true;
        btnSubmitTransfer.textContent = 'Transferring...';

        const updated = await IntegrationCoreApi.transferOwnership(id, payload);
        closeModal(modalTransfer);
        showNotification(`Ownership transferred to ${updated.scope} successfully!`, 'success');
        await loadData();
    } catch (err) {
        showNotification(err.message || 'Failed to transfer ownership', 'danger');
    } finally {
        btnSubmitTransfer.disabled = false;
        btnSubmitTransfer.textContent = 'Execute Transfer';
    }
}

// Helpers
function openModal(modal) {
    if (modal) modal.classList.add('open');
}

function closeModal(modal) {
    if (modal) modal.classList.remove('open');
}

function showNotification(message, type = 'info') {
    const toast = document.createElement('div');
    toast.className = 'ir-toast';
    if (type === 'danger') {
        toast.style.backgroundColor = '#991B1B';
    } else if (type === 'success') {
        toast.style.backgroundColor = '#065F46';
    }

    toast.innerHTML = `<span>${escapeHtml(message)}</span>`;
    toastContainer.appendChild(toast);

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transition = 'opacity 0.3s ease';
        setTimeout(() => toast.remove(), 300);
    }, 4000);
}

function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}
