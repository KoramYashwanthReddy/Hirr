/**
 * Super Admin Company Overrides Controller & View Logic
 */
document.addEventListener('DOMContentLoaded', async function() {
    let currentPage = 0;
    const pageSize = 10;
    let totalPages = 1;

    let companiesCache = [];
    let flagsCache = [];
    let envsCache = [];

    // DOM Elements
    const overridesTableBody = document.getElementById('overridesTableBody');
    const recordCountEl = document.getElementById('recordCount');
    const pageInfoEl = document.getElementById('pageInfo');
    const btnPrevPage = document.getElementById('btnPrevPage');
    const btnNextPage = document.getElementById('btnNextPage');

    const searchInput = document.getElementById('searchInput');
    const companyFilter = document.getElementById('companyFilter');
    const flagFilter = document.getElementById('flagFilter');
    const typeFilter = document.getElementById('typeFilter');
    const statusFilter = document.getElementById('statusFilter');
    const btnFilterReset = document.getElementById('btnFilterReset');

    const statTotal = document.getElementById('statTotal');
    const statActive = document.getElementById('statActive');
    const statScheduled = document.getElementById('statScheduled');
    const statRevoked = document.getElementById('statRevoked');

    // Modals
    const overrideModal = document.getElementById('overrideModal');
    const overrideForm = document.getElementById('overrideForm');
    const overrideModalTitle = document.getElementById('overrideModalTitle');
    const overrideIdInput = document.getElementById('overrideId');
    const modalCompanyId = document.getElementById('modalCompanyId');
    const modalFeatureFlagId = document.getElementById('modalFeatureFlagId');
    const modalEnvironmentId = document.getElementById('modalEnvironmentId');
    const modalOverrideType = document.getElementById('modalOverrideType');
    const modalRolloutPercentage = document.getElementById('modalRolloutPercentage');
    const rolloutPercentageGroup = document.getElementById('rolloutPercentageGroup');
    const modalStartsAt = document.getElementById('modalStartsAt');
    const modalExpiresAt = document.getElementById('modalExpiresAt');
    const modalReason = document.getElementById('modalReason');

    const btnOpenCreateOverride = document.getElementById('btnOpenCreateOverride');
    const btnCloseModal = document.getElementById('btnCloseModal');
    const btnCancelModal = document.getElementById('btnCancelModal');

    // Diagnostic Modal
    const diagModal = document.getElementById('diagModal');
    const btnOpenDiagnosticModal = document.getElementById('btnOpenDiagnosticModal');
    const btnCloseDiagModal = document.getElementById('btnCloseDiagModal');
    const btnCloseDiag = document.getElementById('btnCloseDiag');
    const diagCompanyId = document.getElementById('diagCompanyId');
    const diagFeatureKey = document.getElementById('diagFeatureKey');
    const btnRunDiag = document.getElementById('btnRunDiag');
    const diagResultBox = document.getElementById('diagResultBox');
    const diagResultTitle = document.getElementById('diagResultTitle');
    const diagResultContent = document.getElementById('diagResultContent');

    // History Modal
    const historyModal = document.getElementById('historyModal');
    const btnCloseHistoryModal = document.getElementById('btnCloseHistoryModal');
    const btnCloseHistory = document.getElementById('btnCloseHistory');
    const historyContent = document.getElementById('historyContent');

    // Initialize Metadata & View
    await initMetadata();
    await loadSummary();
    await loadOverrides();

    // Event Listeners
    modalOverrideType.addEventListener('change', function() {
        if (this.value === 'ROLLOUT_PERCENTAGE') {
            rolloutPercentageGroup.style.display = 'block';
            modalRolloutPercentage.required = true;
        } else {
            rolloutPercentageGroup.style.display = 'none';
            modalRolloutPercentage.required = false;
        }
    });

    btnOpenCreateOverride.addEventListener('click', () => openCreateModal());
    btnCloseModal.addEventListener('click', () => closeModal());
    btnCancelModal.addEventListener('click', () => closeModal());

    btnOpenDiagnosticModal.addEventListener('click', () => openDiagModal());
    btnCloseDiagModal.addEventListener('click', () => closeDiagModal());
    btnCloseDiag.addEventListener('click', () => closeDiagModal());

    btnCloseHistoryModal.addEventListener('click', () => closeHistoryModal());
    btnCloseHistory.addEventListener('click', () => closeHistoryModal());

    btnFilterReset.addEventListener('click', () => {
        searchInput.value = '';
        companyFilter.value = '';
        flagFilter.value = '';
        typeFilter.value = 'ALL';
        statusFilter.value = 'ALL';
        currentPage = 0;
        loadOverrides();
    });

    searchInput.addEventListener('input', debounce(() => { currentPage = 0; loadOverrides(); }, 300));
    companyFilter.addEventListener('change', () => { currentPage = 0; loadOverrides(); });
    flagFilter.addEventListener('change', () => { currentPage = 0; loadOverrides(); });
    typeFilter.addEventListener('change', () => { currentPage = 0; loadOverrides(); });
    statusFilter.addEventListener('change', () => { currentPage = 0; loadOverrides(); });

    btnPrevPage.addEventListener('click', () => {
        if (currentPage > 0) {
            currentPage--;
            loadOverrides();
        }
    });

    btnNextPage.addEventListener('click', () => {
        if (currentPage < totalPages - 1) {
            currentPage++;
            loadOverrides();
        }
    });

    overrideForm.addEventListener('submit', handleFormSubmit);
    btnRunDiag.addEventListener('click', handleRunDiag);

    async function initMetadata() {
        try {
            const [companiesRes, flagsRes, envsRes] = await Promise.all([
                CompanyOverrideAPI.getCompanies().catch(() => ({ content: [] })),
                CompanyOverrideAPI.getFeatureFlags().catch(() => ({ content: [] })),
                CompanyOverrideAPI.getEnvironments().catch(() => [])
            ]);

            companiesCache = companiesRes.content || (Array.isArray(companiesRes) ? companiesRes : []);
            flagsCache = flagsRes.content || (Array.isArray(flagsRes) ? flagsRes : []);
            envsCache = Array.isArray(envsRes) ? envsRes : (envsRes.content || []);

            populateSelect(companyFilter, companiesCache, 'id', 'name', 'All Companies');
            populateSelect(modalCompanyId, companiesCache, 'id', 'name', 'Select Company');
            populateSelect(diagCompanyId, companiesCache, 'id', 'name', 'Select Company');

            populateSelect(flagFilter, flagsCache, 'id', 'name', 'All Features');
            populateSelect(modalFeatureFlagId, flagsCache, 'id', 'name', 'Select Feature Flag');
            populateSelect(diagFeatureKey, flagsCache, 'key', 'name', 'Select Feature');

            populateSelect(modalEnvironmentId, envsCache, 'id', 'name', 'All Environments (Global)');
        } catch (e) {
            console.error('Failed to load metadata', e);
        }
    }

    function populateSelect(selectEl, items, valKey, labelKey, defaultText) {
        selectEl.innerHTML = defaultText ? `<option value="">${defaultText}</option>` : '';
        items.forEach(item => {
            const opt = document.createElement('option');
            opt.value = item[valKey];
            opt.textContent = `${item[labelKey]}${item.key ? ' (' + item.key + ')' : ''}`;
            selectEl.appendChild(opt);
        });
    }

    async function loadSummary() {
        try {
            const summary = await CompanyOverrideAPI.getSummary();
            if (summary) {
                statTotal.textContent = summary.totalOverrides || 0;
                statActive.textContent = summary.activeOverrides || 0;
                statScheduled.textContent = summary.scheduledOverrides || 0;
                statRevoked.textContent = (summary.revokedOverrides || 0) + (summary.expiredOverrides || 0);
            }
        } catch (e) {
            console.error('Failed to load stats summary', e);
        }
    }

    async function loadOverrides() {
        overridesTableBody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding:32px; color:#94a3b8;">Loading overrides...</td></tr>`;
        try {
            const res = await CompanyOverrideAPI.getOverrides({
                companyId: companyFilter.value,
                featureFlagId: flagFilter.value,
                overrideType: typeFilter.value,
                status: statusFilter.value,
                search: searchInput.value.trim(),
                page: currentPage,
                size: pageSize
            });

            const content = res.content || [];
            totalPages = res.totalPages || 1;
            const totalElements = res.totalElements || 0;

            recordCountEl.textContent = `Showing ${content.length} of ${totalElements} overrides`;
            pageInfoEl.textContent = `Page ${currentPage + 1} of ${Math.max(1, totalPages)}`;
            btnPrevPage.disabled = currentPage === 0;
            btnNextPage.disabled = currentPage >= totalPages - 1;

            if (content.length === 0) {
                overridesTableBody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding:32px; color:#94a3b8;">No company overrides found.</td></tr>`;
                return;
            }

            overridesTableBody.innerHTML = content.map(renderOverrideRow).join('');
            attachActionListeners();
        } catch (e) {
            overridesTableBody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding:32px; color:#dc2626;">Failed to load overrides: ${e.message}</td></tr>`;
        }
    }

    function renderOverrideRow(o) {
        let typeBadgeClass = 'badge-type-enable';
        if (o.overrideType === 'DISABLE') typeBadgeClass = 'badge-type-disable';
        if (o.overrideType === 'ROLLOUT_PERCENTAGE') typeBadgeClass = 'badge-type-rollout';

        let statusBadgeClass = 'badge-status-draft';
        if (o.status === 'ACTIVE') statusBadgeClass = 'badge-status-active';
        if (o.status === 'SCHEDULED') statusBadgeClass = 'badge-status-scheduled';
        if (o.status === 'EXPIRED') statusBadgeClass = 'badge-status-expired';
        if (o.status === 'REVOKED') statusBadgeClass = 'badge-status-revoked';

        const validity = formatValidity(o.startsAt, o.expiresAt);
        const typeDisplay = o.overrideType === 'ROLLOUT_PERCENTAGE'
                ? `ROLLOUT (${o.rolloutPercentage}%)`
                : o.overrideType;

        const isRevocable = o.status === 'ACTIVE' || o.status === 'SCHEDULED';
        const isEditable = o.status === 'ACTIVE' || o.status === 'SCHEDULED' || o.status === 'DRAFT';

        return `
            <tr data-id="${o.id}">
                <td>
                    <div style="font-weight:600; color:#0f172a;">${escapeHtml(o.companyName || 'Company #' + o.companyId)}</div>
                    <div style="font-size:11px; color:#64748b;">ID: ${o.companyId}</div>
                </td>
                <td>
                    <div style="font-weight:600; color:#0f172a;">${escapeHtml(o.featureFlagName || o.featureFlagKey)}</div>
                    <div style="font-size:11px; font-family:monospace; color:#2563eb;">${escapeHtml(o.featureFlagKey)}</div>
                </td>
                <td>
                    <span style="font-size:12px; font-weight:500; color:#475569;">
                        ${o.environmentKey ? escapeHtml(o.environmentKey.toUpperCase()) : '🌍 Global (All Envs)'}
                    </span>
                </td>
                <td>
                    <span class="badge-override-type ${typeBadgeClass}">${typeDisplay}</span>
                </td>
                <td>
                    <span class="badge-override-status ${statusBadgeClass}">${o.status}</span>
                </td>
                <td style="font-size:12px; color:#475569;">
                    ${validity}
                </td>
                <td style="max-width:200px; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; font-size:12px;" title="${escapeHtml(o.reason)}">
                    ${escapeHtml(o.reason)}
                </td>
                <td style="text-align:right;">
                    <div style="display:inline-flex; gap:4px;">
                        <button class="btn-icon btn-history" title="View Audit History" data-id="${o.id}">
                            <svg width="15" height="15" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z"></path></svg>
                        </button>
                        ${isEditable ? `
                        <button class="btn-icon btn-edit" title="Edit Override" data-id="${o.id}">
                            <svg width="15" height="15" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M11 5H6a2 2 0 00-2 2v11a2 2 0 002 2h11a2 2 0 002-2v-5m-1.414-9.414a2 2 0 112.828 2.828L11.828 15H9v-2.828l8.586-8.586z"></path></svg>
                        </button>` : ''}
                        ${isRevocable ? `
                        <button class="btn-icon danger btn-revoke" title="Revoke Override" data-id="${o.id}">
                            <svg width="15" height="15" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M18.364 18.364A9 9 0 005.636 5.636m12.728 12.728A9 9 0 015.636 5.636m12.728 12.728L5.636 5.636"></path></svg>
                        </button>` : ''}
                    </div>
                </td>
            </tr>
        `;
    }

    function formatValidity(startsAt, expiresAt) {
        if (!startsAt && !expiresAt) return '<span style="color:#16a34a;">Immediate &amp; Permanent</span>';
        let str = '';
        if (startsAt) str += `From: ${new Date(startsAt).toLocaleDateString()}<br>`;
        if (expiresAt) str += `Until: ${new Date(expiresAt).toLocaleDateString()}`;
        else str += 'No Expiry';
        return str;
    }

    function attachActionListeners() {
        document.querySelectorAll('.btn-history').forEach(btn => {
            btn.addEventListener('click', () => openHistoryModal(btn.dataset.id));
        });
        document.querySelectorAll('.btn-edit').forEach(btn => {
            btn.addEventListener('click', () => openEditModal(btn.dataset.id));
        });
        document.querySelectorAll('.btn-revoke').forEach(btn => {
            btn.addEventListener('click', () => handleRevoke(btn.dataset.id));
        });
    }

    function openCreateModal() {
        overrideForm.reset();
        overrideIdInput.value = '';
        modalCompanyId.disabled = false;
        modalFeatureFlagId.disabled = false;
        modalEnvironmentId.disabled = false;
        rolloutPercentageGroup.style.display = 'none';
        modalRolloutPercentage.required = false;
        overrideModalTitle.textContent = 'Create Company Override';
        overrideModal.classList.add('active');
    }

    async function openEditModal(overrideId) {
        try {
            const o = await CompanyOverrideAPI.getOverrideById(overrideId);
            overrideIdInput.value = o.id;
            modalCompanyId.value = o.companyId;
            modalCompanyId.disabled = true;
            modalFeatureFlagId.value = o.featureFlagId;
            modalFeatureFlagId.disabled = true;
            modalEnvironmentId.value = o.environmentId || '';
            modalEnvironmentId.disabled = true;
            modalOverrideType.value = o.overrideType;

            if (o.overrideType === 'ROLLOUT_PERCENTAGE') {
                rolloutPercentageGroup.style.display = 'block';
                modalRolloutPercentage.required = true;
                modalRolloutPercentage.value = o.rolloutPercentage || '';
            } else {
                rolloutPercentageGroup.style.display = 'none';
                modalRolloutPercentage.required = false;
            }

            modalStartsAt.value = o.startsAt ? toLocalDatetimeInput(o.startsAt) : '';
            modalExpiresAt.value = o.expiresAt ? toLocalDatetimeInput(o.expiresAt) : '';
            modalReason.value = o.reason || '';

            overrideModalTitle.textContent = 'Edit Company Override';
            overrideModal.classList.add('active');
        } catch (e) {
            alert('Failed to load override details: ' + e.message);
        }
    }

    function closeModal() {
        overrideModal.classList.remove('active');
    }

    async function handleFormSubmit(e) {
        e.preventDefault();
        const id = overrideIdInput.value;
        const payload = {
            companyId: parseInt(modalCompanyId.value, 10),
            featureFlagId: parseInt(modalFeatureFlagId.value, 10),
            environmentId: modalEnvironmentId.value ? parseInt(modalEnvironmentId.value, 10) : null,
            overrideType: modalOverrideType.value,
            rolloutPercentage: modalOverrideType.value === 'ROLLOUT_PERCENTAGE' ? parseInt(modalRolloutPercentage.value, 10) : null,
            startsAt: modalStartsAt.value ? new Date(modalStartsAt.value).toISOString() : null,
            expiresAt: modalExpiresAt.value ? new Date(modalExpiresAt.value).toISOString() : null,
            reason: modalReason.value.trim()
        };

        try {
            if (id) {
                await CompanyOverrideAPI.updateOverride(id, {
                    overrideType: payload.overrideType,
                    rolloutPercentage: payload.rolloutPercentage,
                    startsAt: payload.startsAt,
                    expiresAt: payload.expiresAt,
                    reason: payload.reason
                });
            } else {
                await CompanyOverrideAPI.createOverride(payload);
            }
            closeModal();
            await loadSummary();
            await loadOverrides();
        } catch (err) {
            alert('Error saving override: ' + err.message);
        }
    }

    async function handleRevoke(id) {
        if (!confirm('Are you sure you want to revoke this override? The feature evaluation will immediately fall back to default targeting/rollout rules.')) {
            return;
        }
        try {
            await CompanyOverrideAPI.revokeOverride(id);
            await loadSummary();
            await loadOverrides();
        } catch (err) {
            alert('Failed to revoke override: ' + err.message);
        }
    }

    async function openHistoryModal(id) {
        historyContent.innerHTML = 'Loading audit history...';
        historyModal.classList.add('active');
        try {
            const list = await CompanyOverrideAPI.getHistory(id);
            if (!list || list.length === 0) {
                historyContent.innerHTML = '<p style="color:#64748b;">No history records found.</p>';
                return;
            }
            historyContent.innerHTML = list.map(h => `
                <div style="background:#f8fafc; border:1px solid #e2e8f0; border-radius:6px; padding:10px 14px;">
                    <div style="display:flex; justify-content:space-between; margin-bottom:4px;">
                        <span style="font-weight:700; color:#0f172a;">${escapeHtml(h.action)}</span>
                        <span style="font-size:11px; color:#64748b;">${new Date(h.changedAt).toLocaleString()}</span>
                    </div>
                    <div style="font-size:12px; color:#475569;">
                        Status: <b>${h.previousStatus || 'NONE'}</b> &rarr; <b>${h.newStatus}</b> |
                        Type: <b>${h.overrideType}</b>
                    </div>
                    <div style="font-size:12px; color:#334155; margin-top:4px;">
                        <em>${escapeHtml(h.reason || 'No justification provided')}</em>
                    </div>
                    <div style="font-size:11px; color:#94a3b8; margin-top:4px;">
                        Changed By: ${escapeHtml(h.changedByEmail || 'Admin #' + h.changedBy)}
                    </div>
                </div>
            `).join('');
        } catch (e) {
            historyContent.innerHTML = `<p style="color:#dc2626;">Failed to load history: ${e.message}</p>`;
        }
    }

    function closeHistoryModal() {
        historyModal.classList.remove('active');
    }

    function openDiagModal() {
        diagResultBox.style.display = 'none';
        diagModal.classList.add('active');
    }

    function closeDiagModal() {
        diagModal.classList.remove('active');
    }

    async function handleRunDiag() {
        const compId = diagCompanyId.value;
        const flagKey = diagFeatureKey.value;
        if (!compId || !flagKey) {
            alert('Please select both a Company and a Feature Flag.');
            return;
        }

        try {
            btnRunDiag.disabled = true;
            btnRunDiag.textContent = 'Evaluating...';
            const diag = await CompanyOverrideAPI.getEffectiveFeature(compId, flagKey);

            diagResultBox.style.display = 'block';
            diagResultTitle.textContent = diag.eligible ? '✅ Feature ENABLED for Company' : '❌ Feature DISABLED for Company';
            diagResultTitle.style.color = diag.eligible ? '#16a34a' : '#dc2626';

            let overrideInfo = 'None (Standard evaluation)';
            if (diag.activeOverride) {
                overrideInfo = `Active Override ID #${diag.activeOverride.id} (${diag.activeOverride.overrideType})`;
            }

            diagResultContent.innerHTML = `
                <div><b>Company:</b> ${escapeHtml(diag.companyName)} (ID: ${diag.companyId})</div>
                <div><b>Feature Key:</b> <code>${escapeHtml(diag.featureKey)}</code></div>
                <div><b>Environment:</b> ${escapeHtml(diag.environmentKey || 'DEFAULT')}</div>
                <div><b>Reason Code:</b> <code>${diag.reasonCode}</code></div>
                <div><b>Explanation:</b> ${escapeHtml(diag.reason)}</div>
                <div><b>Active Company Override:</b> ${overrideInfo}</div>
                <div><b>Evaluated At:</b> ${new Date(diag.evaluatedAt).toLocaleString()}</div>
            `;
        } catch (e) {
            alert('Diagnostic evaluation failed: ' + e.message);
        } finally {
            btnRunDiag.disabled = false;
            btnRunDiag.textContent = 'Run Diagnostic Evaluation';
        }
    }

    function toLocalDatetimeInput(iso) {
        const d = new Date(iso);
        const pad = n => n.toString().padStart(2, '0');
        return `${d.getFullYear()}-${pad(d.getMonth()+1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
    }

    function debounce(fn, ms) {
        let timer;
        return function(...args) {
            clearTimeout(timer);
            timer = setTimeout(() => fn.apply(this, args), ms);
        };
    }

    function escapeHtml(str) {
        if (!str) return '';
        return str.toString()
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }
});
