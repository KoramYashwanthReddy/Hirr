/**
 * Super Admin Rollout Management Controller
 */
(function() {
    let currentPage = 0;
    const pageSize = 15;
    let availableFlags = [];
    let availableEnvs = [];

    // DOM Elements
    const statsGrid = document.getElementById('statsGrid');
    const statTotal = document.getElementById('statTotal');
    const statActive = document.getElementById('statActive');
    const statPaused = document.getElementById('statPaused');
    const statStopped = document.getElementById('statStopped');
    const statDraft = document.getElementById('statDraft');

    const searchInput = document.getElementById('searchInput');
    const filterStatus = document.getElementById('filterStatus');
    const filterUnit = document.getElementById('filterUnit');
    const btnRefresh = document.getElementById('btnRefresh');
    const rolloutsTableBody = document.getElementById('rolloutsTableBody');

    const btnOpenCreateRollout = document.getElementById('btnOpenCreateRollout');
    const rolloutModal = document.getElementById('rolloutModal');
    const rolloutModalTitle = document.getElementById('rolloutModalTitle');
    const btnCloseModal = document.getElementById('btnCloseModal');
    const btnCancelModal = document.getElementById('btnCancelModal');
    const rolloutForm = document.getElementById('rolloutForm');
    const rolloutIdInput = document.getElementById('rolloutId');
    const fieldFeatureFlag = document.getElementById('fieldFeatureFlag');
    const fieldEnvironment = document.getElementById('fieldEnvironment');
    const fieldName = document.getElementById('fieldName');
    const fieldDescription = document.getElementById('fieldDescription');
    const fieldUnit = document.getElementById('fieldUnit');
    const fieldPercentage = document.getElementById('fieldPercentage');
    const rangeValDisplay = document.getElementById('rangeValDisplay');
    const groupFeatureSelect = document.getElementById('groupFeatureSelect');
    const groupEnvSelect = document.getElementById('groupEnvSelect');

    const previewModal = document.getElementById('previewModal');
    const btnClosePreview = document.getElementById('btnClosePreview');
    const btnCancelPreview = document.getElementById('btnCancelPreview');
    const previewForm = document.getElementById('previewForm');
    const previewRolloutId = document.getElementById('previewRolloutId');
    const previewSubjectId = document.getElementById('previewSubjectId');
    const previewResultBox = document.getElementById('previewResultBox');

    document.addEventListener('DOMContentLoaded', init);

    async function init() {
        setupEventListeners();
        await Promise.all([loadPrerequisites(), loadStats()]);
        await loadRollouts();
    }

    function setupEventListeners() {
        if (fieldPercentage) {
            fieldPercentage.addEventListener('input', function() {
                rangeValDisplay.textContent = this.value + '%';
            });
        }

        if (btnOpenCreateRollout) {
            btnOpenCreateRollout.addEventListener('click', openCreateModal);
        }

        if (btnCloseModal) btnCloseModal.addEventListener('click', closeModal);
        if (btnCancelModal) btnCancelModal.addEventListener('click', closeModal);
        if (rolloutForm) rolloutForm.addEventListener('submit', handleRolloutSubmit);

        if (btnClosePreview) btnClosePreview.addEventListener('click', closePreviewModal);
        if (btnCancelPreview) btnCancelPreview.addEventListener('click', closePreviewModal);
        if (previewForm) previewForm.addEventListener('submit', handlePreviewSubmit);

        if (btnRefresh) {
            btnRefresh.addEventListener('click', () => {
                loadStats();
                loadRollouts();
            });
        }

        if (filterStatus) filterStatus.addEventListener('change', () => { currentPage = 0; loadRollouts(); });
        if (filterUnit) filterUnit.addEventListener('change', () => { currentPage = 0; loadRollouts(); });

        let searchDebounce;
        if (searchInput) {
            searchInput.addEventListener('input', () => {
                clearTimeout(searchDebounce);
                searchDebounce = setTimeout(() => {
                    currentPage = 0;
                    loadRollouts();
                }, 350);
            });
        }
    }

    async function loadPrerequisites() {
        try {
            const [flagsData, envsData] = await Promise.all([
                RolloutAPI.getFeatureFlags().catch(() => null),
                RolloutAPI.getEnvironments().catch(() => null)
            ]);

            availableFlags = (flagsData && flagsData.content) ? flagsData.content : (Array.isArray(flagsData) ? flagsData : []);
            availableEnvs = (envsData && envsData.content) ? envsData.content : (Array.isArray(envsData) ? envsData : []);

            fieldFeatureFlag.innerHTML = '<option value="">-- Select Feature Flag --</option>';
            availableFlags.forEach(f => {
                const opt = document.createElement('option');
                opt.value = f.id;
                opt.textContent = `${f.name} (${f.flagKey})`;
                fieldFeatureFlag.appendChild(opt);
            });

            fieldEnvironment.innerHTML = '<option value="">-- Select Environment --</option>';
            availableEnvs.forEach(e => {
                const opt = document.createElement('option');
                opt.value = e.id;
                opt.textContent = `${e.name} (${e.key})`;
                fieldEnvironment.appendChild(opt);
            });
        } catch (err) {
            console.error('Failed to load prerequisites:', err);
        }
    }

    async function loadStats() {
        try {
            const stats = await RolloutAPI.getStats();
            if (!stats) return;
            statTotal.textContent = stats.totalRollouts ?? 0;
            statActive.textContent = stats.activeRollouts ?? 0;
            statPaused.textContent = stats.pausedRollouts ?? 0;
            statStopped.textContent = stats.stoppedRollouts ?? 0;
            statDraft.textContent = stats.draftRollouts ?? 0;
        } catch (err) {
            console.error('Failed to load stats:', err);
        }
    }

    async function loadRollouts() {
        rolloutsTableBody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding:30px; color:#64748b;">Loading rollouts...</td></tr>`;

        try {
            const data = await RolloutAPI.getRollouts({
                page: currentPage,
                size: pageSize,
                status: filterStatus.value,
                rolloutUnit: filterUnit.value,
                search: searchInput.value.trim()
            });

            const rollouts = data.content || [];
            if (rollouts.length === 0) {
                rolloutsTableBody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding:30px; color:#64748b;">No rollouts found. Click "Create New Rollout" to get started.</td></tr>`;
                return;
            }

            rolloutsTableBody.innerHTML = '';
            rollouts.forEach(r => {
                const tr = document.createElement('tr');
                tr.innerHTML = `
                    <td>
                        <div style="font-weight:600; color:#0f172a;">${escapeHtml(r.name)}</div>
                        <div style="font-size:11px; color:#64748b;">${escapeHtml(r.description || 'No description')}</div>
                    </td>
                    <td>
                        <div style="font-weight:500;">${escapeHtml(r.featureFlagName || '')}</div>
                        <code style="font-size:11px; color:#2563eb;">${escapeHtml(r.featureFlagKey || '')}</code>
                    </td>
                    <td>
                        <span style="font-weight:500;">${escapeHtml(r.environmentName || '')}</span>
                        <div style="font-size:11px; color:#64748b;">${escapeHtml(r.environmentKey || '')}</div>
                    </td>
                    <td>
                        <span class="unit-badge">${r.rolloutUnit}</span>
                    </td>
                    <td>
                        <div class="percentage-bar-container">
                            <div class="percentage-bar-fill" style="width: ${r.rolloutPercentage}%;"></div>
                        </div>
                        <span style="font-weight:700; font-size:13px;">${r.rolloutPercentage}%</span>
                    </td>
                    <td>
                        <span class="status-badge ${r.status}">${r.status}</span>
                    </td>
                    <td>
                        <div class="sa-actions-cell">
                            ${renderActionButtons(r)}
                        </div>
                    </td>
                `;
                rolloutsTableBody.appendChild(tr);
            });

            bindRowActionListeners();
        } catch (err) {
            console.error('Failed to load rollouts:', err);
            rolloutsTableBody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding:30px; color:#dc2626;">Error: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    function renderActionButtons(r) {
        let buttons = '';

        buttons += `<button class="sa-btn-action btn-preview" data-id="${r.id}" title="Preview / Test Bucket">Test</button>`;

        if (r.status === 'DRAFT') {
            buttons += `<button class="sa-btn-action btn-activate" data-id="${r.id}">Activate</button>`;
            buttons += `<button class="sa-btn-action btn-edit" data-id="${r.id}">Edit</button>`;
            buttons += `<button class="sa-btn-action btn-archive" data-id="${r.id}">Archive</button>`;
        } else if (r.status === 'ACTIVE') {
            buttons += `<button class="sa-btn-action btn-edit" data-id="${r.id}">Edit %</button>`;
            buttons += `<button class="sa-btn-action btn-pause" data-id="${r.id}">Pause</button>`;
            buttons += `<button class="sa-btn-action btn-stop" data-id="${r.id}">Stop</button>`;
        } else if (r.status === 'PAUSED') {
            buttons += `<button class="sa-btn-action btn-activate" data-id="${r.id}">Resume</button>`;
            buttons += `<button class="sa-btn-action btn-edit" data-id="${r.id}">Edit</button>`;
            buttons += `<button class="sa-btn-action btn-stop" data-id="${r.id}">Stop</button>`;
            buttons += `<button class="sa-btn-action btn-archive" data-id="${r.id}">Archive</button>`;
        } else if (r.status === 'STOPPED') {
            buttons += `<button class="sa-btn-action btn-archive" data-id="${r.id}">Archive</button>`;
        }

        return buttons;
    }

    function bindRowActionListeners() {
        document.querySelectorAll('.btn-preview').forEach(btn => {
            btn.addEventListener('click', () => openPreviewModal(btn.dataset.id));
        });

        document.querySelectorAll('.btn-edit').forEach(btn => {
            btn.addEventListener('click', () => openEditModal(btn.dataset.id));
        });

        document.querySelectorAll('.btn-activate').forEach(btn => {
            btn.addEventListener('click', async () => {
                try {
                    btn.disabled = true;
                    await RolloutAPI.activateRollout(btn.dataset.id);
                    await Promise.all([loadStats(), loadRollouts()]);
                } catch (err) {
                    alert('Failed to activate rollout: ' + err.message);
                } finally {
                    btn.disabled = false;
                }
            });
        });

        document.querySelectorAll('.btn-pause').forEach(btn => {
            btn.addEventListener('click', async () => {
                try {
                    btn.disabled = true;
                    await RolloutAPI.pauseRollout(btn.dataset.id);
                    await Promise.all([loadStats(), loadRollouts()]);
                } catch (err) {
                    alert('Failed to pause rollout: ' + err.message);
                } finally {
                    btn.disabled = false;
                }
            });
        });

        document.querySelectorAll('.btn-stop').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (!confirm('Are you sure you want to STOP this rollout? Stopped rollouts cannot be directly resumed.')) return;
                try {
                    btn.disabled = true;
                    await RolloutAPI.stopRollout(btn.dataset.id);
                    await Promise.all([loadStats(), loadRollouts()]);
                } catch (err) {
                    alert('Failed to stop rollout: ' + err.message);
                } finally {
                    btn.disabled = false;
                }
            });
        });

        document.querySelectorAll('.btn-archive').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (!confirm('Archive this rollout?')) return;
                try {
                    btn.disabled = true;
                    await RolloutAPI.archiveRollout(btn.dataset.id);
                    await Promise.all([loadStats(), loadRollouts()]);
                } catch (err) {
                    alert('Failed to archive rollout: ' + err.message);
                } finally {
                    btn.disabled = false;
                }
            });
        });
    }

    function openCreateModal() {
        rolloutIdInput.value = '';
        rolloutModalTitle.textContent = 'Create Feature Flag Rollout';
        groupFeatureSelect.style.display = 'flex';
        groupEnvSelect.style.display = 'flex';
        fieldFeatureFlag.value = '';
        fieldEnvironment.value = '';
        fieldName.value = '';
        fieldDescription.value = '';
        fieldUnit.value = 'USER';
        fieldPercentage.value = 0;
        rangeValDisplay.textContent = '0%';
        rolloutModal.classList.remove('hidden');
    }

    async function openEditModal(id) {
        try {
            const r = await RolloutAPI.getRolloutById(id);
            rolloutIdInput.value = r.id;
            rolloutModalTitle.textContent = 'Edit Rollout: ' + r.name;
            groupFeatureSelect.style.display = 'none';
            groupEnvSelect.style.display = 'none';
            fieldName.value = r.name;
            fieldDescription.value = r.description || '';
            fieldUnit.value = r.rolloutUnit;
            fieldPercentage.value = r.rolloutPercentage;
            rangeValDisplay.textContent = r.rolloutPercentage + '%';
            rolloutModal.classList.remove('hidden');
        } catch (err) {
            alert('Failed to load rollout details: ' + err.message);
        }
    }

    function closeModal() {
        rolloutModal.classList.add('hidden');
    }

    async function handleRolloutSubmit(e) {
        e.preventDefault();
        const id = rolloutIdInput.value;
        const percentage = parseInt(fieldPercentage.value, 10);

        try {
            if (!id) {
                // Create
                const payload = {
                    featureFlagId: parseInt(fieldFeatureFlag.value, 10),
                    environmentId: parseInt(fieldEnvironment.value, 10),
                    name: fieldName.value.trim(),
                    description: fieldDescription.value.trim(),
                    rolloutUnit: fieldUnit.value,
                    rolloutPercentage: percentage
                };
                await RolloutAPI.createRollout(payload);
            } else {
                // Update
                const payload = {
                    name: fieldName.value.trim(),
                    description: fieldDescription.value.trim(),
                    rolloutUnit: fieldUnit.value,
                    rolloutPercentage: percentage
                };
                await RolloutAPI.updateRollout(id, payload);
            }
            closeModal();
            await Promise.all([loadStats(), loadRollouts()]);
        } catch (err) {
            alert('Error saving rollout: ' + err.message);
        }
    }

    function openPreviewModal(id) {
        previewRolloutId.value = id;
        previewSubjectId.value = '';
        previewResultBox.className = 'preview-result-box hidden';
        previewResultBox.textContent = '';
        previewModal.classList.remove('hidden');
    }

    function closePreviewModal() {
        previewModal.classList.add('hidden');
    }

    async function handlePreviewSubmit(e) {
        e.preventDefault();
        const id = previewRolloutId.value;
        const subjectId = previewSubjectId.value.trim();

        try {
            const res = await RolloutAPI.previewRollout(id, subjectId);
            previewResultBox.classList.remove('hidden');
            if (res.eligible) {
                previewResultBox.className = 'preview-result-box eligible';
                previewResultBox.innerHTML = `<strong>ELIGIBLE (Variant: ENABLED)</strong><br>${escapeHtml(res.reason)}`;
            } else {
                previewResultBox.className = 'preview-result-box excluded';
                previewResultBox.innerHTML = `<strong>EXCLUDED (Variant: DISABLED)</strong><br>${escapeHtml(res.reason)}`;
            }
        } catch (err) {
            alert('Error evaluating preview: ' + err.message);
        }
    }

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;');
    }
})();
