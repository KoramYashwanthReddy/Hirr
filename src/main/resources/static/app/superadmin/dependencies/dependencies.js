/**
 * Super Admin Feature Dependencies Controller & View Logic
 */
document.addEventListener('DOMContentLoaded', async function() {
    let currentPage = 0;
    const pageSize = 10;
    let totalPages = 1;

    let flagsCache = [];

    // DOM Elements
    const depsTableBody = document.getElementById('depsTableBody');
    const recordCountEl = document.getElementById('recordCount');
    const pageInfoEl = document.getElementById('pageInfo');
    const btnPrevPage = document.getElementById('btnPrevPage');
    const btnNextPage = document.getElementById('btnNextPage');

    const searchInput = document.getElementById('searchInput');
    const dependentFilter = document.getElementById('dependentFilter');
    const requiredFilter = document.getElementById('requiredFilter');
    const statusFilter = document.getElementById('statusFilter');
    const btnFilterReset = document.getElementById('btnFilterReset');

    const statTotal = document.getElementById('statTotal');
    const statActive = document.getElementById('statActive');
    const statInactive = document.getElementById('statInactive');
    const statFeaturesWithDeps = document.getElementById('statFeaturesWithDeps');

    // Modals
    const depModal = document.getElementById('depModal');
    const depForm = document.getElementById('depForm');
    const depModalTitle = document.getElementById('depModalTitle');
    const depIdInput = document.getElementById('depId');
    const modalDependentId = document.getElementById('modalDependentId');
    const modalRequiredId = document.getElementById('modalRequiredId');
    const statusGroup = document.getElementById('statusGroup');
    const modalStatus = document.getElementById('modalStatus');
    const modalDescription = document.getElementById('modalDescription');
    const validationFeedback = document.getElementById('validationFeedback');
    const btnValidateRelationship = document.getElementById('btnValidateRelationship');

    const btnOpenCreateDep = document.getElementById('btnOpenCreateDep');
    const btnCloseModal = document.getElementById('btnCloseModal');
    const btnCancelModal = document.getElementById('btnCancelModal');

    // Preview Modal
    const previewModal = document.getElementById('previewModal');
    const btnOpenPreviewModal = document.getElementById('btnOpenPreviewModal');
    const btnClosePreviewModal = document.getElementById('btnClosePreviewModal');
    const btnClosePreview = document.getElementById('btnClosePreview');
    const previewFeatureSelect = document.getElementById('previewFeatureSelect');
    const btnRunPreview = document.getElementById('btnRunPreview');
    const previewResultBox = document.getElementById('previewResultBox');
    const previewOverallTitle = document.getElementById('previewOverallTitle');
    const previewOverallReason = document.getElementById('previewOverallReason');
    const previewDepsList = document.getElementById('previewDepsList');

    // History Modal
    const historyModal = document.getElementById('historyModal');
    const btnCloseHistoryModal = document.getElementById('btnCloseHistoryModal');
    const btnCloseHistory = document.getElementById('btnCloseHistory');
    const historyContent = document.getElementById('historyContent');

    // Initialize Metadata & View
    await initMetadata();
    await loadSummary();
    await loadDependencies();

    // Event Listeners
    btnOpenCreateDep.addEventListener('click', () => openCreateModal());
    btnCloseModal.addEventListener('click', () => closeModal());
    btnCancelModal.addEventListener('click', () => closeModal());

    btnOpenPreviewModal.addEventListener('click', () => openPreviewModal());
    btnClosePreviewModal.addEventListener('click', () => closePreviewModal());
    btnClosePreview.addEventListener('click', () => closePreviewModal());

    btnCloseHistoryModal.addEventListener('click', () => closeHistoryModal());
    btnCloseHistory.addEventListener('click', () => closeHistoryModal());

    btnFilterReset.addEventListener('click', () => {
        searchInput.value = '';
        dependentFilter.value = '';
        requiredFilter.value = '';
        statusFilter.value = 'ALL';
        currentPage = 0;
        loadDependencies();
    });

    searchInput.addEventListener('input', debounce(() => { currentPage = 0; loadDependencies(); }, 300));
    dependentFilter.addEventListener('change', () => { currentPage = 0; loadDependencies(); });
    requiredFilter.addEventListener('change', () => { currentPage = 0; loadDependencies(); });
    statusFilter.addEventListener('change', () => { currentPage = 0; loadDependencies(); });

    btnPrevPage.addEventListener('click', () => {
        if (currentPage > 0) {
            currentPage--;
            loadDependencies();
        }
    });

    btnNextPage.addEventListener('click', () => {
        if (currentPage < totalPages - 1) {
            currentPage++;
            loadDependencies();
        }
    });

    btnValidateRelationship.addEventListener('click', handleValidateRelationship);
    depForm.addEventListener('submit', handleFormSubmit);
    btnRunPreview.addEventListener('click', handleRunPreview);

    async function initMetadata() {
        try {
            const flagsRes = await DependencyAPI.getFeatureFlags().catch(() => ({ content: [] }));
            flagsCache = flagsRes.content || (Array.isArray(flagsRes) ? flagsRes : []);

            populateSelect(dependentFilter, flagsCache, 'id', 'name', 'All Dependent Features');
            populateSelect(requiredFilter, flagsCache, 'id', 'name', 'All Required Features');
            populateSelect(modalDependentId, flagsCache, 'id', 'name', 'Select Dependent Feature');
            populateSelect(modalRequiredId, flagsCache, 'id', 'name', 'Select Required Feature');
            populateSelect(previewFeatureSelect, flagsCache, 'id', 'name', 'Select Feature to Preview');
        } catch (e) {
            console.error('Failed to load features metadata', e);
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
            const summary = await DependencyAPI.getSummary();
            if (summary) {
                statTotal.textContent = summary.totalDependencies || 0;
                statActive.textContent = summary.activeDependencies || 0;
                statInactive.textContent = summary.inactiveDependencies || 0;
                statFeaturesWithDeps.textContent = summary.featuresWithDependencies || 0;
            }
        } catch (e) {
            console.error('Failed to load stats summary', e);
        }
    }

    async function loadDependencies() {
        depsTableBody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding:32px; color:#94a3b8;">Loading dependencies...</td></tr>`;
        try {
            const res = await DependencyAPI.getDependencies({
                dependentFlagId: dependentFilter.value,
                requiredFlagId: requiredFilter.value,
                status: statusFilter.value,
                search: searchInput.value.trim(),
                page: currentPage,
                size: pageSize
            });

            const content = res.content || [];
            totalPages = res.totalPages || 1;
            const totalElements = res.totalElements || 0;

            recordCountEl.textContent = `Showing ${content.length} of ${totalElements} relationships`;
            pageInfoEl.textContent = `Page ${currentPage + 1} of ${Math.max(1, totalPages)}`;
            btnPrevPage.disabled = currentPage === 0;
            btnNextPage.disabled = currentPage >= totalPages - 1;

            if (content.length === 0) {
                depsTableBody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding:32px; color:#94a3b8;">No feature dependencies found.</td></tr>`;
                return;
            }

            depsTableBody.innerHTML = content.map(renderDependencyRow).join('');
            attachActionListeners();
        } catch (e) {
            depsTableBody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding:32px; color:#dc2626;">Failed to load dependencies: ${e.message}</td></tr>`;
        }
    }

    function renderDependencyRow(d) {
        const statusBadgeClass = d.status === 'ACTIVE' ? 'badge-status-active' : 'badge-status-inactive';
        const isDeactivatable = d.status === 'ACTIVE';

        return `
            <tr data-id="${d.id}">
                <td>
                    <div style="font-weight:600; color:#0f172a;">${escapeHtml(d.dependentFlagName || d.dependentFlagKey)}</div>
                    <div style="font-size:11px; font-family:monospace; color:#2563eb;">${escapeHtml(d.dependentFlagKey)}</div>
                </td>
                <td style="color:#64748b; font-size:12px; font-weight:600;">
                    &rarr; requires &rarr;
                </td>
                <td>
                    <div style="font-weight:600; color:#0f172a;">${escapeHtml(d.requiredFlagName || d.requiredFlagKey)}</div>
                    <div style="font-size:11px; font-family:monospace; color:#16a34a;">${escapeHtml(d.requiredFlagKey)}</div>
                </td>
                <td>
                    <span class="badge-status ${statusBadgeClass}">${d.status}</span>
                </td>
                <td style="max-width:200px; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; font-size:12px;" title="${escapeHtml(d.description || '')}">
                    ${escapeHtml(d.description || '—')}
                </td>
                <td style="font-size:12px; color:#64748b;">
                    ${escapeHtml(d.createdBy || 'SYSTEM')}
                </td>
                <td style="text-align:right;">
                    <div style="display:inline-flex; gap:4px;">
                        <button class="btn-icon btn-history" title="View Audit History" data-id="${d.id}">
                            <svg width="15" height="15" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z"></path></svg>
                        </button>
                        <button class="btn-icon btn-edit" title="Edit Relationship" data-id="${d.id}">
                            <svg width="15" height="15" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M11 5H6a2 2 0 00-2 2v11a2 2 0 002 2h11a2 2 0 002-2v-5m-1.414-9.414a2 2 0 112.828 2.828L11.828 15H9v-2.828l8.586-8.586z"></path></svg>
                        </button>
                        ${isDeactivatable ? `
                        <button class="btn-icon danger btn-deactivate" title="Deactivate Dependency" data-id="${d.id}">
                            <svg width="15" height="15" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M18.364 18.364A9 9 0 005.636 5.636m12.728 12.728A9 9 0 015.636 5.636m12.728 12.728L5.636 5.636"></path></svg>
                        </button>` : ''}
                    </div>
                </td>
            </tr>
        `;
    }

    function attachActionListeners() {
        document.querySelectorAll('.btn-history').forEach(btn => {
            btn.addEventListener('click', () => openHistoryModal(btn.dataset.id));
        });
        document.querySelectorAll('.btn-edit').forEach(btn => {
            btn.addEventListener('click', () => openEditModal(btn.dataset.id));
        });
        document.querySelectorAll('.btn-deactivate').forEach(btn => {
            btn.addEventListener('click', () => handleDeactivate(btn.dataset.id));
        });
    }

    function openCreateModal() {
        depForm.reset();
        depIdInput.value = '';
        modalDependentId.disabled = false;
        modalRequiredId.disabled = false;
        statusGroup.style.display = 'none';
        validationFeedback.style.display = 'none';
        depModalTitle.textContent = 'Create Feature Dependency';
        depModal.classList.add('active');
    }

    async function openEditModal(id) {
        try {
            const d = await DependencyAPI.getDependencyById(id);
            depIdInput.value = d.id;
            modalDependentId.value = d.dependentFlagId;
            modalDependentId.disabled = true;
            modalRequiredId.value = d.requiredFlagId;
            modalRequiredId.disabled = true;
            statusGroup.style.display = 'block';
            modalStatus.value = d.status;
            modalDescription.value = d.description || '';
            validationFeedback.style.display = 'none';

            depModalTitle.textContent = 'Edit Feature Dependency';
            depModal.classList.add('active');
        } catch (e) {
            alert('Failed to load dependency: ' + e.message);
        }
    }

    function closeModal() {
        depModal.classList.remove('active');
    }

    async function handleValidateRelationship() {
        const depId = modalDependentId.value;
        const reqId = modalRequiredId.value;

        if (!depId || !reqId) {
            validationFeedback.className = 'sa-validation-feedback invalid';
            validationFeedback.textContent = 'Please select both dependent and required features.';
            validationFeedback.style.display = 'block';
            return;
        }

        try {
            const result = await DependencyAPI.validateDependency(parseInt(depId, 10), parseInt(reqId, 10));
            validationFeedback.style.display = 'block';
            if (result.valid) {
                validationFeedback.className = 'sa-validation-feedback valid';
                validationFeedback.textContent = '✅ ' + result.message;
            } else {
                validationFeedback.className = 'sa-validation-feedback invalid';
                validationFeedback.textContent = '❌ ' + result.message;
            }
        } catch (e) {
            validationFeedback.className = 'sa-validation-feedback invalid';
            validationFeedback.textContent = 'Validation failed: ' + e.message;
            validationFeedback.style.display = 'block';
        }
    }

    async function handleFormSubmit(e) {
        e.preventDefault();
        const id = depIdInput.value;
        const depId = parseInt(modalDependentId.value, 10);
        const reqId = parseInt(modalRequiredId.value, 10);
        const desc = modalDescription.value.trim();

        try {
            if (id) {
                await DependencyAPI.updateDependency(id, {
                    status: modalStatus.value,
                    description: desc
                });
            } else {
                await DependencyAPI.createDependency({
                    dependentFlagId: depId,
                    requiredFlagId: reqId,
                    description: desc
                });
            }
            closeModal();
            await loadSummary();
            await loadDependencies();
        } catch (err) {
            alert('Error saving dependency: ' + err.message);
        }
    }

    async function handleDeactivate(id) {
        if (!confirm('Are you sure you want to deactivate this dependency? The dependent feature will no longer require this prerequisite.')) {
            return;
        }
        try {
            await DependencyAPI.deactivateDependency(id);
            await loadSummary();
            await loadDependencies();
        } catch (err) {
            alert('Failed to deactivate dependency: ' + err.message);
        }
    }

    async function openHistoryModal(id) {
        historyContent.innerHTML = 'Loading audit history...';
        historyModal.classList.add('active');
        try {
            const list = await DependencyAPI.getHistory(id);
            if (!list || list.length === 0) {
                historyContent.innerHTML = '<p style="color:#64748b;">No history records found.</p>';
                return;
            }
            historyContent.innerHTML = list.map(h => `
                <div style="background:#f8fafc; border:1px solid #e2e8f0; border-radius:6px; padding:10px 14px;">
                    <div style="display:flex; justify-content:space-between; margin-bottom:4px;">
                        <span style="font-weight:700; color:#0f172a;">${escapeHtml(h.action)}</span>
                        <span style="font-size:11px; color:#64748b;">${new Date(h.createdAt).toLocaleString()}</span>
                    </div>
                    <div style="font-size:12px; color:#475569;">
                        Status: <b>${h.previousStatus || 'NONE'}</b> &rarr; <b>${h.newStatus || 'NONE'}</b>
                    </div>
                    <div style="font-size:12px; color:#334155; margin-top:4px;">
                        <em>${escapeHtml(h.details || 'No justification provided')}</em>
                    </div>
                    <div style="font-size:11px; color:#94a3b8; margin-top:4px;">
                        Actor: ${escapeHtml(h.actor || 'Admin #' + h.actorId)}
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

    function openPreviewModal() {
        previewResultBox.style.display = 'none';
        previewModal.classList.add('active');
    }

    function closePreviewModal() {
        previewModal.classList.remove('active');
    }

    async function handleRunPreview() {
        const featureId = previewFeatureSelect.value;
        if (!featureId) {
            alert('Please select a Feature Flag to preview.');
            return;
        }

        try {
            btnRunPreview.disabled = true;
            btnRunPreview.textContent = 'Evaluating preview...';
            const preview = await DependencyAPI.previewDependencyEvaluation(featureId);

            previewResultBox.style.display = 'block';
            previewOverallTitle.textContent = preview.eligible ? '✅ Feature Evaluates as ENABLED' : '❌ Feature Evaluates as DISABLED';
            previewOverallTitle.style.color = preview.eligible ? '#16a34a' : '#dc2626';
            previewOverallReason.innerHTML = `<b>Reason:</b> <code>${preview.reasonCode}</code> — ${escapeHtml(preview.reason)}`;

            const reqs = preview.requiredDependencies || [];
            if (reqs.length === 0) {
                previewDepsList.innerHTML = '<div style="font-size:12px; color:#64748b;">This feature has no active dependencies.</div>';
            } else {
                previewDepsList.innerHTML = reqs.map(r => `
                    <div class="sa-dep-card">
                        <div style="display:flex; justify-content:space-between; align-items:center;">
                            <span style="font-weight:600; color:#0f172a;">${escapeHtml(r.featureName)} (<code>${escapeHtml(r.featureKey)}</code>)</span>
                            <span class="badge-status ${r.eligible ? 'badge-status-active' : 'badge-status-inactive'}">${r.eligible ? 'ENABLED' : 'DISABLED'}</span>
                        </div>
                        <div style="font-size:12px; color:#475569; margin-top:4px;">
                            ${escapeHtml(r.reason)}
                        </div>
                    </div>
                `).join('');
            }
        } catch (e) {
            alert('Preview evaluation failed: ' + e.message);
        } finally {
            btnRunPreview.disabled = false;
            btnRunPreview.textContent = 'Preview Evaluation Chain';
        }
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
