/**
 * HYRR Super Admin - Features Script
 * Feature: static/app/superadmin/features/
 */

let allFeatureFlags = [];
let selectedFlag = null;
let currentPage = 0;
let pageSize = 10;
let totalElements = 0;
let totalPages = 1;
let currentSortBy = 'updatedAt';
let currentSortDirection = 'DESC';
let isSubmitting = false;

let selectedFeatureType = 'Release Flag';
let selectedDefaultStatus = 'Disabled';
let selectedTargetingStrategy = 'All Tenants';
let currentWizardStep = 1;

document.addEventListener('DOMContentLoaded', async () => {
    bindDrawerEvents();
    bindViewSwitching();
    bindFormLivePreview();
    bindCardSelectors();
    bindEditModalEvents();
    bindHistoryModalEvents();
    initExportModal();
    initRolloutSlider();
    initFFFilters();
    initRefreshButton();

    await loadFeatureFlags(0);
});

function showAlert(message, type = 'info') {
    const container = document.getElementById('ff-alert-container');
    if (!container) return;

    const banner = document.createElement('div');
    banner.className = `sa-alert-banner ${type}`;
    banner.innerHTML = `
        <div style="display:flex; align-items:center; gap:0.5rem;">
            <span>${message}</span>
        </div>
        <button style="background:none; border:none; cursor:pointer; font-weight:bold; color:inherit;" onclick="this.parentElement.remove()">&times;</button>
    `;

    container.innerHTML = '';
    container.appendChild(banner);

    if (type !== 'error') {
        setTimeout(() => {
            if (banner.parentElement) banner.remove();
        }, 5000);
    }
}

function clearAlert() {
    const container = document.getElementById('ff-alert-container');
    if (container) container.innerHTML = '';
}

async function loadFeatureFlags(page = 0) {
    currentPage = page;
    const tbody = document.getElementById('featureFlagsTableBody');
    if (tbody) {
        tbody.innerHTML = `<tr><td colspan="11" style="text-align:center; padding:2rem; color:#64748b;">
            <div style="display:inline-block; border:2px solid #cbd5e1; border-top-color:#2563eb; border-radius:50%; width:20px; height:20px; animation:spin 0.8s linear infinite;"></div>
            <span style="margin-left:0.5rem;">Loading feature flags from server...</span>
        </td></tr>`;
    }

    const searchInput = document.getElementById('searchFFInput');
    const statusSelect = document.getElementById('filterFFStatus');
    const categorySelect = document.getElementById('filterFFCategory');
    const ownerSelect = document.getElementById('filterFFOwner');

    const params = {
        page: currentPage,
        size: pageSize,
        search: searchInput ? searchInput.value.trim() : '',
        status: statusSelect ? statusSelect.value : 'ALL',
        category: categorySelect ? categorySelect.value : 'ALL',
        owner: ownerSelect ? ownerSelect.value.trim() : '',
        sortBy: currentSortBy,
        sortDirection: currentSortDirection
    };

    try {
        const [pageData, statsData] = await Promise.all([
            window.FeaturesAPI.fetchFeatureFlags(params),
            window.FeaturesAPI.fetchStats().catch(() => null)
        ]);

        if (pageData) {
            allFeatureFlags = pageData.content || [];
            totalElements = pageData.totalElements || 0;
            totalPages = pageData.totalPages || 1;
            renderFFTable(allFeatureFlags);
            renderPaginationControls(pageData);
        }

        if (statsData) {
            updateSummaryMetrics(statsData);
        }
    } catch (err) {
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="11" style="text-align:center; padding:2rem; color:#dc2626;">
                Failed to load feature flags from server: ${err.message || 'Network error'}
            </td></tr>`;
        }
        showAlert(`Error loading feature flags: ${err.message}`, 'error');
    }
}

function updateSummaryMetrics(stats) {
    const totalEl = document.getElementById('ff-stat-total');
    const enabledEl = document.getElementById('ff-stat-enabled');
    const disabledEl = document.getElementById('ff-stat-disabled');
    const archivedEl = document.getElementById('ff-stat-archived');
    const scheduledEl = document.getElementById('ff-stat-scheduled');

    if (totalEl) totalEl.textContent = stats.totalFlags;
    if (enabledEl) enabledEl.textContent = stats.enabledFlags;
    if (disabledEl) disabledEl.textContent = stats.disabledFlags;
    if (archivedEl) archivedEl.textContent = stats.archivedFlags;
    if (scheduledEl && !archivedEl) scheduledEl.textContent = stats.archivedFlags;
}

function renderFFTable(flags) {
    const tbody = document.getElementById('featureFlagsTableBody');
    if (!tbody) return;

    if (!flags || flags.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="11" style="text-align:center; padding:3rem 1rem; color:#64748b;">
                    <div style="font-weight:600; font-size:0.95rem; color:#334155;">No feature flags found</div>
                    <p style="font-size:0.78rem; margin-top:0.25rem;">Try adjusting your search criteria or create a new flag.</p>
                </td>
            </tr>`;
        return;
    }

    tbody.innerHTML = flags.map((f) => {
        const isSelected = selectedFlag && selectedFlag.id === f.id;
        const envClass = (f.environment || f.env || '').toLowerCase() === 'staging' ? 'staging' : 'production';

        const statusDisplay = f.status || (f.enabled ? 'Enabled' : 'Disabled');
        const statusLower = statusDisplay.toLowerCase();

        let barClass = '';
        if (statusLower === 'disabled') barClass = 'disabled';
        else if (statusLower === 'archived') barClass = 'archived';

        const isArchived = statusLower === 'archived';

        return `
            <tr class="${isSelected ? 'selected-row' : ''}" style="cursor:pointer;" onclick="openFeatureDetailsDrawer(${f.id})">
                <td onclick="event.stopPropagation();"><input type="checkbox" ${isSelected ? 'checked' : ''}></td>
                <td>
                    <div class="sa-ff-name-cell">
                        <span class="sa-ff-title">${escapeHtml(f.name)}</span>
                        <span class="sa-ff-key">${escapeHtml(f.flagKey)}</span>
                    </div>
                </td>
                <td style="color:#64748b; font-size:0.73rem; max-width:180px; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;" title="${escapeHtml(f.description || f.desc || '')}">
                    ${escapeHtml(f.description || f.desc || '—')}
                </td>
                <td><span style="font-size:0.73rem; color:#475569; font-weight:500;">${escapeHtml(f.category || 'General')}</span></td>
                <td><span class="sa-env-pill ${envClass}">${escapeHtml(f.environment || f.env || 'Production')}</span></td>
                <td style="color:#475569; font-size:0.73rem;">${escapeHtml(f.targetingScope || f.scope || 'All Tenants')}</td>
                <td>
                    <div class="sa-rollout-cell">
                        <span class="sa-rollout-val">${f.rolloutPercentage !== undefined ? f.rolloutPercentage : (f.rollout || (f.enabled ? 100 : 0))}%</span>
                        <div class="sa-rollout-bar-track">
                            <div class="sa-rollout-bar-fill ${barClass}" style="width: ${f.rolloutPercentage !== undefined ? f.rolloutPercentage : (f.rollout || (f.enabled ? 100 : 0))}%;"></div>
                        </div>
                    </div>
                </td>
                <td><span class="sa-status-pill-ff ${statusLower}">${statusDisplay}</span></td>
                <td style="color:#64748b; font-size:0.73rem;">${f.formattedUpdatedAt || f.updatedAt || 'Recently'}</td>
                <td style="color:#475569; font-size:0.73rem;">${escapeHtml(f.updatedBy || 'System Admin')}</td>
                <td>
                    <div style="display:flex; align-items:center; gap:0.35rem;" onclick="event.stopPropagation();">
                        <button class="sa-btn-view-ff" onclick="openFeatureDetailsDrawer(${f.id})">View</button>
                        ${!isArchived ? `
                            <button class="sa-btn-edit-ff" onclick="toggleFlag(${f.id}, '${statusDisplay}')">
                                ${f.enabled ? 'Disable' : 'Enable'}
                            </button>
                        ` : `
                            <span style="font-size:0.68rem; color:#94a3b8; font-style:italic;">Archived</span>
                        `}
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

function renderPaginationControls(pageData) {
    const pagText = document.getElementById('ff-pagination-text');
    const startIdx = totalElements > 0 ? (currentPage * pageSize) + 1 : 0;
    const endIdx = Math.min((currentPage + 1) * pageSize, totalElements);

    if (pagText) {
        pagText.textContent = `Showing ${startIdx} to ${endIdx} of ${totalElements} flags`;
    }

    const controlsContainer = document.querySelector('.sa-pagination-controls');
    if (!controlsContainer) return;

    controlsContainer.innerHTML = '';

    const btnPrev = document.createElement('button');
    btnPrev.className = 'sa-page-btn';
    btnPrev.innerHTML = '&lt;';
    btnPrev.disabled = currentPage === 0;
    btnPrev.onclick = () => { if (currentPage > 0) loadFeatureFlags(currentPage - 1); };
    controlsContainer.appendChild(btnPrev);

    for (let p = 0; p < totalPages; p++) {
        if (p < 5 || p === totalPages - 1 || Math.abs(p - currentPage) <= 1) {
            const pageBtn = document.createElement('button');
            pageBtn.className = `sa-page-btn ${p === currentPage ? 'active' : ''}`;
            pageBtn.textContent = (p + 1).toString();
            pageBtn.onclick = ((idx) => () => loadFeatureFlags(idx))(p);
            controlsContainer.appendChild(pageBtn);
        }
    }

    const btnNext = document.createElement('button');
    btnNext.className = 'sa-page-btn';
    btnNext.innerHTML = '&gt;';
    btnNext.disabled = currentPage >= totalPages - 1;
    btnNext.onclick = () => { if (currentPage < totalPages - 1) loadFeatureFlags(currentPage + 1); };
    controlsContainer.appendChild(btnNext);
}

function bindViewSwitching() {
    const btnOpenCreate = document.getElementById('btnOpenCreateFeature');
    const btnBack = document.getElementById('btnBackToFeatures');
    const btnCancel = document.getElementById('btnCancelCreateFeature');
    const btnSaveDraft = document.getElementById('btnSaveDraftFeature');
    const btnNext = document.getElementById('btnNextStepFeature');
    const btnPrev = document.getElementById('btnPrevStepFeature');

    const viewList = document.getElementById('view-feature-list');
    const viewCreate = document.getElementById('view-create-feature');

    const showCreate = () => {
        if (viewList) viewList.classList.add('hidden');
        if (viewCreate) viewCreate.classList.remove('hidden');
        resetCreateForm();
        goToWizardStep(1);
        window.scrollTo({ top: 0, behavior: 'smooth' });
    };

    const showList = () => {
        if (viewCreate) viewCreate.classList.add('hidden');
        if (viewList) viewList.classList.remove('hidden');
        window.scrollTo({ top: 0, behavior: 'smooth' });
    };

    if (btnOpenCreate) btnOpenCreate.addEventListener('click', showCreate);
    if (btnBack) btnBack.addEventListener('click', showList);
    if (btnCancel) btnCancel.addEventListener('click', showList);

    if (btnNext) {
        btnNext.addEventListener('click', async () => {
            if (currentWizardStep < 5) {
                if (validateCurrentWizardStep(currentWizardStep)) {
                    goToWizardStep(currentWizardStep + 1);
                }
            } else {
                await submitCreateFeatureForm();
            }
        });
    }

    if (btnPrev) {
        btnPrev.addEventListener('click', () => {
            if (currentWizardStep > 1) {
                goToWizardStep(currentWizardStep - 1);
            }
        });
    }

    if (btnSaveDraft) {
        btnSaveDraft.addEventListener('click', async () => {
            await submitCreateFeatureForm();
        });
    }

    document.querySelectorAll('.sa-step').forEach(stepEl => {
        stepEl.addEventListener('click', () => {
            const stepNum = parseInt(stepEl.getAttribute('data-step') || '1', 10);
            if (stepNum <= currentWizardStep || validateCurrentWizardStep(currentWizardStep)) {
                goToWizardStep(stepNum);
            }
        });
    });
}

function validateCurrentWizardStep(step) {
    if (step === 1) {
        const nameInput = document.getElementById('create-ff-name');
        const keyInput = document.getElementById('create-ff-key');
        const catSelect = document.getElementById('create-ff-category');

        const name = nameInput ? nameInput.value.trim() : '';
        const key = keyInput ? keyInput.value.trim().toUpperCase() : '';
        const category = catSelect ? catSelect.value.trim() : '';

        if (!name) {
            showAlert('Feature Name is required.', 'error');
            if (nameInput) nameInput.focus();
            return false;
        }

        const keyRegex = /^[A-Z0-9_]{3,100}$/;
        if (!key || !keyRegex.test(key)) {
            showAlert('Feature Key must be 3-100 uppercase alphanumeric characters or underscores (e.g. AI_RESUME_PARSER).', 'error');
            if (keyInput) keyInput.focus();
            return false;
        }

        if (!category) {
            showAlert('Please select a Category.', 'error');
            return false;
        }
    }
    return true;
}

function resetCreateForm() {
    const nameInput = document.getElementById('create-ff-name');
    const keyInput = document.getElementById('create-ff-key');
    const descInput = document.getElementById('create-ff-desc');
    const catSelect = document.getElementById('create-ff-category');
    const moduleInput = document.getElementById('create-ff-module');
    const tagsInput = document.getElementById('create-ff-tags');

    if (nameInput) nameInput.value = '';
    if (keyInput) keyInput.value = '';
    if (descInput) descInput.value = '';
    if (catSelect) catSelect.value = 'AI & Automation';
    if (moduleInput) moduleInput.value = '';
    if (tagsInput) tagsInput.value = '';

    selectedDefaultStatus = 'Disabled';
    const cardEnabled = document.getElementById('card-status-enabled');
    const cardDisabled = document.getElementById('card-status-disabled');
    if (cardEnabled) cardEnabled.classList.remove('active');
    if (cardDisabled) cardDisabled.classList.add('active');

    const slider = document.getElementById('rollout-slider');
    const sliderVal = document.getElementById('rollout-slider-val');
    if (slider) slider.value = '0';
    if (sliderVal) sliderVal.textContent = '0%';
}

function goToWizardStep(stepNum) {
    currentWizardStep = stepNum;

    document.querySelectorAll('.sa-step').forEach(stepEl => {
        const s = parseInt(stepEl.getAttribute('data-step') || '1', 10);
        stepEl.classList.remove('active', 'completed');
        if (s === currentWizardStep) {
            stepEl.classList.add('active');
        } else if (s < currentWizardStep) {
            stepEl.classList.add('completed');
        }
    });

    for (let i = 1; i <= 5; i++) {
        const pane = document.getElementById(`wizard-step-${i}`);
        if (pane) {
            if (i === currentWizardStep) pane.classList.remove('hidden');
            else pane.classList.add('hidden');
        }
    }

    const btnPrev = document.getElementById('btnPrevStepFeature');
    const btnNext = document.getElementById('btnNextStepFeature');

    if (btnPrev) {
        if (currentWizardStep > 1) btnPrev.classList.remove('hidden');
        else btnPrev.classList.add('hidden');
    }

    if (btnNext) {
        if (currentWizardStep === 5) {
            btnNext.innerHTML = `Create Feature Flag`;
            btnNext.style.background = '#16a34a';
            btnNext.style.borderColor = '#16a34a';
            updateReviewPane();
        } else {
            btnNext.innerHTML = `Next &rarr;`;
            btnNext.style.background = '#2563eb';
            btnNext.style.borderColor = '#2563eb';
        }
    }

    window.scrollTo({ top: 120, behavior: 'smooth' });
}

function updateReviewPane() {
    const name = document.getElementById('create-ff-name')?.value || 'New Feature';
    const key = document.getElementById('create-ff-key')?.value || 'NEW_FEATURE';
    const cat = document.getElementById('create-ff-category')?.value || 'AI & Automation';
    const rollout = document.getElementById('rollout-slider')?.value || '0';

    const revName = document.getElementById('review-ff-name');
    const revKey = document.getElementById('review-ff-key');
    const revType = document.getElementById('review-ff-type');
    const revCat = document.getElementById('review-ff-cat');
    const revTarget = document.getElementById('review-ff-target');
    const revRollout = document.getElementById('review-ff-rollout');
    const revStatus = document.getElementById('review-ff-status');

    if (revName) revName.textContent = name;
    if (revKey) revKey.textContent = key;
    if (revType) revType.textContent = selectedFeatureType;
    if (revCat) revCat.textContent = cat;
    if (revTarget) revTarget.textContent = selectedTargetingStrategy;
    if (revRollout) revRollout.textContent = `${rollout}% of users`;

    if (revStatus) {
        revStatus.className = `sa-status-pill-ff ${selectedDefaultStatus.toLowerCase()}`;
        revStatus.textContent = selectedDefaultStatus;
    }
}

function bindFormLivePreview() {
    const nameInput = document.getElementById('create-ff-name');
    const keyInput = document.getElementById('create-ff-key');
    const descInput = document.getElementById('create-ff-desc');
    const catSelect = document.getElementById('create-ff-category');

    const prevName = document.getElementById('prev-ff-name');
    const prevKey = document.getElementById('prev-ff-key');
    const prevDesc = document.getElementById('prev-ff-desc');
    const sumCat = document.getElementById('sum-ff-category');

    if (nameInput) {
        nameInput.addEventListener('input', () => {
            const val = nameInput.value.trim();
            if (prevName) prevName.textContent = val || 'Feature Name';
            if (keyInput && (!keyInput.dataset.manualEdited || keyInput.value === '')) {
                keyInput.value = val.toUpperCase().replace(/[^A-Z0-9]+/g, '_').replace(/^_+|_+$/g, '');
                if (prevKey) prevKey.textContent = keyInput.value || 'FEATURE_KEY';
            }
        });
    }

    if (keyInput) {
        keyInput.addEventListener('input', () => {
            keyInput.dataset.manualEdited = 'true';
            keyInput.value = keyInput.value.toUpperCase().replace(/[^A-Z0-9_]/g, '');
            if (prevKey) prevKey.textContent = keyInput.value || 'FEATURE_KEY';
        });
    }

    if (descInput) {
        descInput.addEventListener('input', () => {
            if (prevDesc) prevDesc.textContent = descInput.value || 'Feature flag description...';
            const counter = document.getElementById('create-ff-desc-counter');
            if (counter) counter.textContent = `${descInput.value.length}/500`;
        });
    }

    if (catSelect) {
        catSelect.addEventListener('change', () => {
            if (sumCat) sumCat.textContent = catSelect.value;
        });
    }
}

function bindCardSelectors() {
    document.querySelectorAll('.sa-target-opt-card').forEach(card => {
        card.addEventListener('click', () => {
            document.querySelectorAll('.sa-target-opt-card').forEach(c => c.classList.remove('active'));
            card.classList.add('active');
            selectedTargetingStrategy = card.getAttribute('data-target') || 'All Tenants';
            const sumTargeting = document.getElementById('sum-ff-targeting');
            if (sumTargeting) sumTargeting.textContent = selectedTargetingStrategy;
        });
    });

    const cardEnabled = document.getElementById('card-status-enabled');
    const cardDisabled = document.getElementById('card-status-disabled');
    const prevStatus = document.getElementById('prev-ff-status');

    if (cardEnabled && cardDisabled) {
        cardEnabled.addEventListener('click', () => {
            cardEnabled.classList.add('active');
            cardDisabled.classList.remove('active');
            selectedDefaultStatus = 'Enabled';
            if (prevStatus) {
                prevStatus.className = 'sa-status-pill-ff enabled';
                prevStatus.textContent = 'Enabled';
            }
        });

        cardDisabled.addEventListener('click', () => {
            cardDisabled.classList.add('active');
            cardEnabled.classList.remove('active');
            selectedDefaultStatus = 'Disabled';
            if (prevStatus) {
                prevStatus.className = 'sa-status-pill-ff disabled';
                prevStatus.textContent = 'Disabled';
            }
        });
    }
}

async function submitCreateFeatureForm() {
    if (isSubmitting) return;

    if (!validateCurrentWizardStep(1)) {
        goToWizardStep(1);
        return;
    }

    const name = document.getElementById('create-ff-name')?.value.trim();
    const key = document.getElementById('create-ff-key')?.value.trim().toUpperCase();
    const desc = document.getElementById('create-ff-desc')?.value.trim();
    const category = document.getElementById('create-ff-category')?.value.trim();
    const moduleName = document.getElementById('create-ff-module')?.value.trim();
    const tags = document.getElementById('create-ff-tags')?.value.trim();
    const rollout = parseInt(document.getElementById('rollout-slider')?.value || '0', 10);

    const isEnabled = selectedDefaultStatus === 'Enabled';

    const payload = {
        name,
        flagKey: key,
        description: desc,
        category,
        moduleName,
        tags,
        enabled: isEnabled,
        environment: 'Production',
        targetingScope: selectedTargetingStrategy,
        rolloutPercentage: isEnabled ? (rollout > 0 ? rollout : 100) : 0
    };

    isSubmitting = true;
    const btnNext = document.getElementById('btnNextStepFeature');
    if (btnNext) {
        btnNext.disabled = true;
        btnNext.textContent = 'Creating...';
    }

    try {
        const created = await window.FeaturesAPI.createFeatureFlag(payload);
        showAlert(`Feature flag '${created.name}' (${created.flagKey}) created successfully!`, 'success');

        const viewCreate = document.getElementById('view-create-feature');
        const viewList = document.getElementById('view-feature-list');
        if (viewCreate) viewCreate.classList.add('hidden');
        if (viewList) viewList.classList.remove('hidden');

        await loadFeatureFlags(0);
    } catch (err) {
        showAlert(`Failed to create feature flag: ${err.message}`, 'error');
    } finally {
        isSubmitting = false;
        if (btnNext) {
            btnNext.disabled = false;
            btnNext.textContent = 'Create Feature Flag';
        }
    }
}

async function openFeatureDetailsDrawer(id) {
    let flag = allFeatureFlags.find(f => f.id === id);

    try {
        const fresh = await window.FeaturesAPI.fetchFeatureFlag(id);
        if (fresh) flag = fresh;
    } catch (ignored) {}

    if (!flag) return;
    selectedFlag = flag;

    updateDetailsDrawer(flag);

    const backdrop = document.getElementById('ff-details-modal');
    if (backdrop) {
        backdrop.classList.remove('hidden');
        backdrop.classList.add('active', 'show');
    }
}

function closeFeatureDetailsDrawer() {
    const backdrop = document.getElementById('ff-details-modal');
    if (backdrop) {
        backdrop.classList.remove('active', 'show');
        backdrop.classList.add('hidden');
    }
}

function bindDrawerEvents() {
    const backdrop = document.getElementById('ff-details-modal');
    if (backdrop) {
        backdrop.addEventListener('click', (e) => {
            if (e.target === backdrop) closeFeatureDetailsDrawer();
        });
    }

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            closeFeatureDetailsDrawer();
            closeEditModal();
            closeHistoryModal();
        }
    });

    const btnArchive = document.getElementById('btnFfdArchive');
    if (btnArchive) {
        btnArchive.addEventListener('click', async () => {
            if (!selectedFlag) return;
            if (selectedFlag.status === 'Archived') {
                alert('This feature flag is already archived.');
                return;
            }

            const confirmed = confirm(
                `Are you sure you want to archive '${selectedFlag.name}' [${selectedFlag.flagKey}]?\n\n` +
                `The flag will be disabled and no longer active. Historical records will be retained.`
            );
            if (confirmed) {
                try {
                    await window.FeaturesAPI.archiveFlag(selectedFlag.id, 'Administrative archival from Super Admin UI');
                    showAlert(`Feature flag '${selectedFlag.flagKey}' archived successfully.`, 'success');
                    closeFeatureDetailsDrawer();
                    await loadFeatureFlags(currentPage);
                } catch (err) {
                    showAlert(`Failed to archive flag: ${err.message}`, 'error');
                }
            }
        });
    }

    const btnHistory = document.getElementById('btnFfdHistory');
    if (btnHistory) {
        btnHistory.addEventListener('click', () => {
            if (selectedFlag) openHistoryModal(selectedFlag);
        });
    }

    const btnEdit = document.getElementById('btnFfdEdit');
    if (btnEdit) {
        btnEdit.addEventListener('click', () => {
            if (selectedFlag) openEditModal(selectedFlag);
        });
    }
}

function updateDetailsDrawer(flag) {
    const ffdTitle = document.getElementById('ffdTitle');
    const ffdKey = document.getElementById('ffdKey');
    const ffdStatus = document.getElementById('ffdStatus');
    const ffdDesc = document.getElementById('ffdDesc');
    const ffdEnv = document.getElementById('ffdEnv');
    const ffdRolloutText = document.getElementById('ffdRolloutText');
    const ffdRolloutBar = document.getElementById('ffdRolloutBar');
    const ffdScope = document.getElementById('ffdScope');
    const ffdOwner = document.getElementById('ffdOwner');
    const ffdCreated = document.getElementById('ffdCreated');
    const ffdLastUpdated = document.getElementById('ffdLastUpdated');
    const ffdUpdatedBy = document.getElementById('ffdUpdatedBy');
    const ffdAudience = document.getElementById('ffdAudience');
    const ffdCategory = document.getElementById('ffdCategory');
    const btnFfdDisable = document.getElementById('btnFfdDisable');
    const btnFfdArchive = document.getElementById('btnFfdArchive');

    if (ffdTitle) ffdTitle.textContent = flag.name;
    if (ffdKey) ffdKey.textContent = flag.flagKey;
    if (ffdDesc) ffdDesc.textContent = flag.description || flag.desc || 'No description provided';
    if (ffdEnv) ffdEnv.textContent = flag.environment || flag.env || 'Production';
    if (ffdRolloutText) ffdRolloutText.textContent = `${flag.rolloutPercentage !== undefined ? flag.rolloutPercentage : (flag.rollout || (flag.enabled ? 100 : 0))}% of users`;
    if (ffdRolloutBar) ffdRolloutBar.style.width = `${flag.rolloutPercentage !== undefined ? flag.rolloutPercentage : (flag.rollout || (flag.enabled ? 100 : 0))}%`;
    if (ffdScope) ffdScope.textContent = flag.targetingScope || flag.scope || 'All Tenants';
    if (ffdOwner) ffdOwner.textContent = flag.owner || flag.updatedBy || 'Platform Team';
    if (ffdCreated) ffdCreated.textContent = flag.created || (flag.createdAt ? new Date(flag.createdAt).toLocaleString() : 'Recently');
    if (ffdLastUpdated) ffdLastUpdated.textContent = flag.formattedUpdatedAt || flag.updatedAt || 'Recently';
    if (ffdUpdatedBy) ffdUpdatedBy.textContent = flag.updatedBy || 'System Admin';
    if (ffdAudience) ffdAudience.textContent = flag.targetingScope || flag.scope || 'All organizations and users';
    if (ffdCategory) ffdCategory.textContent = flag.category || 'AI & Automation';

    const statusDisplay = flag.status || (flag.enabled ? 'Enabled' : 'Disabled');
    const isArchived = statusDisplay.toLowerCase() === 'archived';

    if (ffdStatus) {
        ffdStatus.className = `sa-status-pill-ff ${statusDisplay.toLowerCase()}`;
        ffdStatus.textContent = statusDisplay;
    }

    if (btnFfdDisable) {
        if (isArchived) {
            btnFfdDisable.style.display = 'none';
        } else {
            btnFfdDisable.style.display = 'block';
            if (flag.enabled || statusDisplay === 'Enabled') {
                btnFfdDisable.textContent = 'Disable Feature';
                btnFfdDisable.style.background = '#e11d48';
                btnFfdDisable.onclick = () => toggleFlag(flag.id, 'Enabled');
            } else {
                btnFfdDisable.textContent = 'Enable Feature';
                btnFfdDisable.style.background = '#16a34a';
                btnFfdDisable.onclick = () => toggleFlag(flag.id, 'Disabled');
            }
        }
    }

    if (btnFfdArchive) {
        btnFfdArchive.style.display = isArchived ? 'none' : 'block';
    }
}

function bindEditModalEvents() {
    const modal = document.getElementById('ff-edit-modal');
    const btnClose = document.getElementById('btnCloseEditModal');
    const btnCancel = document.getElementById('btnCancelEditModal');
    const form = document.getElementById('editFeatureForm');

    if (btnClose) btnClose.addEventListener('click', closeEditModal);
    if (btnCancel) btnCancel.addEventListener('click', closeEditModal);

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) closeEditModal();
        });
    }

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const id = document.getElementById('edit-ff-id')?.value;
            const name = document.getElementById('edit-ff-name')?.value.trim();
            const desc = document.getElementById('edit-ff-desc')?.value.trim();
            const category = document.getElementById('edit-ff-category')?.value;
            const owner = document.getElementById('edit-ff-owner')?.value.trim();
            const version = document.getElementById('edit-ff-version')?.value;

            if (!id || !name || !category) {
                showEditError('Please fill in required fields.');
                return;
            }

            const btnSave = document.getElementById('btnSaveEditModal');
            if (btnSave) {
                btnSave.disabled = true;
                btnSave.textContent = 'Saving...';
            }

            try {
                const payload = {
                    name,
                    description: desc,
                    category,
                    owner,
                    version: version ? parseInt(version, 10) : undefined
                };

                const updated = await window.FeaturesAPI.updateFeatureFlag(id, payload);
                showAlert(`Feature flag '${updated.name}' updated successfully!`, 'success');
                closeEditModal();
                selectedFlag = updated;
                updateDetailsDrawer(updated);
                await loadFeatureFlags(currentPage);
            } catch (err) {
                showEditError(err.message || 'Failed to update feature flag');
            } finally {
                if (btnSave) {
                    btnSave.disabled = false;
                    btnSave.textContent = 'Save Changes';
                }
            }
        });
    }
}

function openEditModal(flag) {
    const modal = document.getElementById('ff-edit-modal');
    if (!modal) return;

    document.getElementById('edit-ff-id').value = flag.id;
    document.getElementById('edit-ff-version').value = flag.version !== undefined ? flag.version : 0;
    document.getElementById('edit-ff-key').value = flag.flagKey;
    document.getElementById('edit-ff-name').value = flag.name;
    document.getElementById('edit-ff-desc').value = flag.description || flag.desc || '';
    document.getElementById('edit-ff-category').value = flag.category || 'AI & Automation';
    document.getElementById('edit-ff-owner').value = flag.owner || '';

    const errBox = document.getElementById('edit-modal-error');
    if (errBox) {
        errBox.textContent = '';
        errBox.style.display = 'none';
    }

    modal.classList.remove('hidden');
    modal.classList.add('active', 'show');
}

function closeEditModal() {
    const modal = document.getElementById('ff-edit-modal');
    if (modal) {
        modal.classList.remove('active', 'show');
        modal.classList.add('hidden');
    }
}

function showEditError(msg) {
    const errBox = document.getElementById('edit-modal-error');
    if (errBox) {
        errBox.textContent = msg;
        errBox.style.display = 'block';
    }
}

function bindHistoryModalEvents() {
    const modal = document.getElementById('ff-history-modal');
    const btnClose1 = document.getElementById('btnCloseHistoryModal');
    const btnClose2 = document.getElementById('btnCloseHistoryBtn');

    if (btnClose1) btnClose1.addEventListener('click', closeHistoryModal);
    if (btnClose2) btnClose2.addEventListener('click', closeHistoryModal);

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) closeHistoryModal();
        });
    }
}

async function openHistoryModal(flag) {
    const modal = document.getElementById('ff-history-modal');
    const titleEl = document.getElementById('hist-flag-title');
    const container = document.getElementById('ff-history-container');

    if (titleEl) titleEl.textContent = `${flag.name} (${flag.flagKey})`;
    if (container) container.innerHTML = `<div style="text-align:center; color:#94a3b8; padding:2rem 0;">Loading history...</div>`;

    if (modal) {
        modal.classList.remove('hidden');
        modal.classList.add('active', 'show');
    }

    try {
        const history = await window.FeaturesAPI.fetchHistory(flag.id);
        if (!container) return;

        if (!history || history.length === 0) {
            container.innerHTML = `<div style="text-align:center; color:#64748b; padding:2rem 0;">No audit events found for this feature flag.</div>`;
            return;
        }

        container.innerHTML = history.map(item => `
            <div class="sa-history-item">
                <div style="display:flex; justify-content:space-between; align-items:center;">
                    <span class="hist-action">${escapeHtml(item.action || 'ACTION')}</span>
                    <span class="hist-time">${item.timestamp ? new Date(item.timestamp).toLocaleString() : ''}</span>
                </div>
                <div class="hist-actor">By: <strong>${escapeHtml(item.actorEmail || 'System Admin')}</strong></div>
                <div class="hist-details">${escapeHtml(item.details || 'No additional details')}</div>
            </div>
        `).join('');
    } catch (err) {
        if (container) {
            container.innerHTML = `<div style="text-align:center; color:#dc2626; padding:2rem 0;">Failed to load history: ${err.message}</div>`;
        }
    }
}

function closeHistoryModal() {
    const modal = document.getElementById('ff-history-modal');
    if (modal) {
        modal.classList.remove('active', 'show');
        modal.classList.add('hidden');
    }
}

async function toggleFlag(id, currentStatus) {
    const isCurrentlyEnabled = currentStatus === 'Enabled';
    const nextAction = isCurrentlyEnabled ? 'disable' : 'enable';

    const confirmed = confirm(`Are you sure you want to ${nextAction} this feature flag?`);
    if (!confirmed) return;

    try {
        const nextStatus = isCurrentlyEnabled ? 'Disabled' : 'Enabled';
        const res = await window.FeaturesAPI.toggleFlag(id, nextStatus);
        showAlert(`Feature flag ${nextAction}d successfully.`, 'success');

        if (selectedFlag && selectedFlag.id === id) {
            selectedFlag.enabled = !isCurrentlyEnabled;
            selectedFlag.status = nextStatus;
            updateDetailsDrawer(selectedFlag);
        }

        await loadFeatureFlags(currentPage);
    } catch (err) {
        showAlert(`Failed to toggle flag: ${err.message}`, 'error');
    }
}

function initFFFilters() {
    const searchInput = document.getElementById('searchFFInput');
    const statusSelect = document.getElementById('filterFFStatus');
    const categorySelect = document.getElementById('filterFFCategory');
    const ownerSelect = document.getElementById('filterFFOwner');
    const btnReset = document.getElementById('btnResetFFFilters');

    let debounceTimer;
    if (searchInput) {
        searchInput.addEventListener('input', () => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => {
                loadFeatureFlags(0);
            }, 350);
        });
    }

    if (statusSelect) {
        statusSelect.addEventListener('change', () => loadFeatureFlags(0));
    }

    if (categorySelect) {
        categorySelect.addEventListener('change', () => loadFeatureFlags(0));
    }

    if (ownerSelect) {
        ownerSelect.addEventListener('change', () => loadFeatureFlags(0));
    }

    if (btnReset) {
        btnReset.addEventListener('click', () => {
            if (searchInput) searchInput.value = '';
            if (statusSelect) statusSelect.value = 'ALL';
            if (categorySelect) categorySelect.value = 'ALL';
            if (ownerSelect) ownerSelect.value = '';
            loadFeatureFlags(0);
        });
    }
}

function initRefreshButton() {
    const btn = document.getElementById('btnRefreshFlags');
    if (btn) {
        btn.addEventListener('click', async () => {
            await loadFeatureFlags(currentPage);
        });
    }
}

function initRolloutSlider() {
    const slider = document.getElementById('rollout-slider');
    const valEl = document.getElementById('rollout-slider-val');
    const sumRollout = document.getElementById('sum-ff-rollout');

    if (slider && valEl) {
        slider.addEventListener('input', () => {
            valEl.textContent = `${slider.value}%`;
            if (sumRollout) sumRollout.textContent = `${slider.value}% Rollout`;
        });
    }
}

function initExportModal() {
    let selectedFormat = 'CSV';
    const exportModal = document.getElementById('ff-export-modal');
    const btnExport = document.querySelector('.sa-header-actions button:nth-child(2)');
    const btnClose = document.getElementById('btnCloseExportModal');
    const btnCancel = document.getElementById('btnCancelExportModal');
    const btnDownload = document.getElementById('btnDownloadExport');

    const openModal = () => {
        if (exportModal) {
            exportModal.classList.remove('hidden');
            exportModal.classList.add('active', 'show');
        }
    };

    const closeModal = () => {
        if (exportModal) {
            exportModal.classList.remove('active', 'show');
            exportModal.classList.add('hidden');
        }
    };

    if (btnExport) btnExport.addEventListener('click', openModal);
    if (btnClose) btnClose.addEventListener('click', closeModal);
    if (btnCancel) btnCancel.addEventListener('click', closeModal);
    if (exportModal) {
        exportModal.addEventListener('click', (e) => {
            if (e.target === exportModal) closeModal();
        });
    }

    document.querySelectorAll('.sa-export-opt').forEach(opt => {
        opt.addEventListener('click', () => {
            document.querySelectorAll('.sa-export-opt').forEach(o => o.classList.remove('active'));
            opt.classList.add('active');
            selectedFormat = opt.getAttribute('data-fmt') || 'CSV';
        });
    });

    if (btnDownload) {
        btnDownload.addEventListener('click', () => {
            if (!allFeatureFlags || allFeatureFlags.length === 0) {
                alert('No feature flags available to export.');
                closeModal();
                return;
            }

            if (selectedFormat === 'JSON') {
                const dataStr = "data:text/json;charset=utf-8," + encodeURIComponent(JSON.stringify(allFeatureFlags, null, 2));
                const downloadAnchor = document.createElement('a');
                downloadAnchor.setAttribute("href", dataStr);
                downloadAnchor.setAttribute("download", `hyrr_feature_flags_${Date.now()}.json`);
                document.body.appendChild(downloadAnchor);
                downloadAnchor.click();
                downloadAnchor.remove();
            } else {
                let csvContent = "data:text/csv;charset=utf-8,ID,Name,Key,Description,Category,Status,Enabled,Last Updated,Updated By\n";
                allFeatureFlags.forEach(f => {
                    const row = [
                        f.id,
                        `"${(f.name || '').replace(/"/g, '""')}"`,
                        `"${(f.flagKey || '').replace(/"/g, '""')}"`,
                        `"${(f.description || f.desc || '').replace(/"/g, '""')}"`,
                        `"${(f.category || '').replace(/"/g, '""')}"`,
                        f.status || (f.enabled ? 'Enabled' : 'Disabled'),
                        f.enabled,
                        `"${f.formattedUpdatedAt || f.updatedAt || ''}"`,
                        `"${f.updatedBy || ''}"`
                    ].join(",");
                    csvContent += row + "\n";
                });
                const encodedUri = encodeURI(csvContent);
                const link = document.createElement("a");
                link.setAttribute("href", encodedUri);
                link.setAttribute("download", `hyrr_feature_flags_${Date.now()}.csv`);
                document.body.appendChild(link);
                link.click();
                link.remove();
            }

            closeModal();
        });
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

window.selectFlag = openFeatureDetailsDrawer;
window.openFeatureDetailsDrawer = openFeatureDetailsDrawer;
window.closeFeatureDetailsDrawer = closeFeatureDetailsDrawer;
window.toggleFlag = toggleFlag;
window.goToWizardStep = goToWizardStep;
