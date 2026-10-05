/**
 * HYRR Super Admin - Features Script
 * Feature: static/app/superadmin/features/
 */
let allFeatureFlags = [];
let selectedFlagId = 1;
let selectedFeatureType = 'Release Flag';
let selectedDefaultStatus = 'Enabled';
let selectedTargetingStrategy = 'All Tenants';
let currentWizardStep = 1;

document.addEventListener('DOMContentLoaded', async () => {
    bindDrawerEvents();
    bindViewSwitching();
    bindFormLivePreview();
    bindCardSelectors();
    initExportModal();
    initRolloutSlider();
    await loadFeatureFlags();
    initFFFilters();
    initRefreshButton();
});

async function loadFeatureFlags() {
    allFeatureFlags = await window.FeaturesAPI.fetchFeatureFlags();
    updateTopMetrics(allFeatureFlags);
    renderFFTable(allFeatureFlags);
}

function updateTopMetrics(flags) {
    const totalEl = document.getElementById('ff-stat-total');
    const enabledEl = document.getElementById('ff-stat-enabled');
    const disabledEl = document.getElementById('ff-stat-disabled');
    const scheduledEl = document.getElementById('ff-stat-scheduled');
    const pagText = document.getElementById('ff-pagination-text');

    if (!flags) return;

    const total = flags.length;
    const enabled = flags.filter(f => f.status === 'Enabled').length;
    const disabled = flags.filter(f => f.status === 'Disabled').length;
    const scheduled = flags.filter(f => f.status === 'Scheduled').length;

    if (totalEl) totalEl.textContent = total;
    if (enabledEl) enabledEl.textContent = enabled;
    if (disabledEl) disabledEl.textContent = disabled;
    if (scheduledEl) scheduledEl.textContent = scheduled;
    if (pagText) pagText.textContent = `Showing 1 to ${Math.min(10, total)} of ${total} flags`;
}

function renderFFTable(flags) {
    const tbody = document.getElementById('featureFlagsTableBody');
    if (!tbody) return;

    if (!flags || flags.length === 0) {
        tbody.innerHTML = `<tr><td colspan="10" style="text-align:center; padding:2rem; color:#64748b;">No feature flags found matching criteria.</td></tr>`;
        return;
    }

    tbody.innerHTML = flags.map((f) => {
        const isSelected = f.id === selectedFlagId;
        let envClass = 'production';
        if (f.env === 'Staging') envClass = 'staging';

        let statusClass = 'enabled';
        if (f.status === 'Disabled') statusClass = 'disabled';
        if (f.status === 'Scheduled') statusClass = 'scheduled';

        let barClass = '';
        if (f.status === 'Disabled') barClass = 'disabled';
        if (f.status === 'Scheduled') barClass = 'scheduled';

        return `
            <tr class="${isSelected ? 'selected-row' : ''}" style="cursor:pointer;" onclick="openFeatureDetailsDrawer(${f.id})">
                <td onclick="event.stopPropagation();"><input type="checkbox" ${isSelected ? 'checked' : ''}></td>
                <td>
                    <div class="sa-ff-name-cell">
                        <span class="sa-ff-title">${f.name}</span>
                        <span class="sa-ff-key">${f.flagKey}</span>
                    </div>
                </td>
                <td style="color:#64748b; font-size:0.73rem; max-width:180px; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;" title="${f.desc}">${f.desc}</td>
                <td><span class="sa-env-pill ${envClass}">${f.env}</span></td>
                <td style="color:#475569;">${f.scope || 'All Tenants'}</td>
                <td>
                    <div class="sa-rollout-cell">
                        <span class="sa-rollout-val">${f.rollout || 100}%</span>
                        <div class="sa-rollout-bar-track">
                            <div class="sa-rollout-bar-fill ${barClass}" style="width: ${f.rollout || 100}%;"></div>
                        </div>
                    </div>
                </td>
                <td><span class="sa-status-pill-ff ${statusClass}">${f.status}</span></td>
                <td style="color:#64748b; font-size:0.73rem;">${f.updatedAt || 'Recently'}</td>
                <td style="color:#475569;">${f.updatedBy || 'System Admin'}</td>
                <td>
                    <div style="display:flex; align-items:center; gap:0.35rem;" onclick="event.stopPropagation();">
                        <button class="sa-btn-view-ff" onclick="openFeatureDetailsDrawer(${f.id})">View</button>
                        <button class="sa-btn-edit-ff" onclick="toggleFlag(${f.id}, '${f.status}')">Edit</button>
                        <button class="sa-btn-tb-more" onclick="openFeatureDetailsDrawer(${f.id})">&bull;&bull;&bull;</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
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
                goToWizardStep(currentWizardStep + 1);
            } else {
                await submitCreateFeatureForm();
                showList();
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
            showList();
        });
    }

    // Top Stepper Stage Tabs Click Listeners
    document.querySelectorAll('.sa-step').forEach(stepEl => {
        stepEl.addEventListener('click', () => {
            const stepNum = parseInt(stepEl.getAttribute('data-step') || '1', 10);
            goToWizardStep(stepNum);
        });
    });
}

function goToWizardStep(stepNum) {
    currentWizardStep = stepNum;

    // 1. Update Stepper Tabs Visual State
    document.querySelectorAll('.sa-step').forEach(stepEl => {
        const s = parseInt(stepEl.getAttribute('data-step') || '1', 10);
        stepEl.classList.remove('active', 'completed');
        if (s === currentWizardStep) {
            stepEl.classList.add('active');
        } else if (s < currentWizardStep) {
            stepEl.classList.add('completed');
        }
    });

    // 2. Show Target Wizard Step Pane & Hide Others
    for (let i = 1; i <= 5; i++) {
        const pane = document.getElementById(`wizard-step-${i}`);
        if (pane) {
            if (i === currentWizardStep) pane.classList.remove('hidden');
            else pane.classList.add('hidden');
        }
    }

    // 3. Update Bottom Action Bar Buttons
    const btnPrev = document.getElementById('btnPrevStepFeature');
    const btnNext = document.getElementById('btnNextStepFeature');

    if (btnPrev) {
        if (currentWizardStep > 1) btnPrev.classList.remove('hidden');
        else btnPrev.classList.add('hidden');
    }

    if (btnNext) {
        if (currentWizardStep === 5) {
            btnNext.innerHTML = `Create &amp; Activate Feature Flag`;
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
    const name = document.getElementById('create-ff-name')?.value || 'AI Resume Parser';
    const key = document.getElementById('create-ff-key')?.value || 'AI_RESUME_PARSER';
    const cat = document.getElementById('create-ff-category')?.value || 'AI & Automation';
    const rollout = document.getElementById('rollout-slider')?.value || '100';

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
    const modSelect = document.getElementById('create-ff-module');

    const prevName = document.getElementById('prev-ff-name');
    const prevKey = document.getElementById('prev-ff-key');
    const prevDesc = document.getElementById('prev-ff-desc');
    const descCounter = document.getElementById('create-ff-desc-counter');
    const sumCat = document.getElementById('sum-ff-category');
    const sumMod = document.getElementById('sum-ff-module');

    let keyManuallyEdited = false;

    if (keyInput) {
        keyInput.addEventListener('input', () => {
            keyManuallyEdited = true;
            if (prevKey) prevKey.textContent = keyInput.value || 'AI_RESUME_PARSER';
        });
    }

    if (nameInput) {
        nameInput.addEventListener('input', () => {
            const val = nameInput.value;
            if (prevName) prevName.textContent = val || 'AI Resume Parser';
            if (!keyManuallyEdited && keyInput) {
                const generatedKey = val.toUpperCase().replace(/[^A-Z0-9]+/g, '_').replace(/^_+|_+$/g, '');
                keyInput.value = generatedKey;
                if (prevKey) prevKey.textContent = generatedKey || 'AI_RESUME_PARSER';
            }
        });
    }

    if (descInput) {
        descInput.addEventListener('input', () => {
            const val = descInput.value;
            if (prevDesc) prevDesc.textContent = val || 'Enable AI-powered resume parsing and data...';
            if (descCounter) descCounter.textContent = `${val.length}/500`;
        });
    }

    if (catSelect) {
        catSelect.addEventListener('change', () => {
            if (sumCat) sumCat.textContent = catSelect.value || 'Not selected';
        });
    }

    if (modSelect) {
        modSelect.addEventListener('change', () => {
            if (sumMod) sumMod.textContent = modSelect.value || 'Not selected';
        });
    }

    // Environment Checkboxes Sync
    const envProd = document.getElementById('env-check-prod');
    const envStaging = document.getElementById('env-check-staging');
    const envDev = document.getElementById('env-check-dev');
    const envAll = document.getElementById('env-check-all');

    const updateEnvSummary = () => {
        const sumEnvs = document.getElementById('sum-ff-envs');
        if (!sumEnvs) return;

        let badgesHtml = '';
        if (envAll && envAll.checked) {
            badgesHtml = `<span class="sa-env-pill production">All Environments</span>`;
        } else {
            if (envProd && envProd.checked) badgesHtml += `<span class="sa-env-pill production">Production</span> `;
            if (envStaging && envStaging.checked) badgesHtml += `<span class="sa-env-pill staging">Staging</span> `;
            if (envDev && envDev.checked) badgesHtml += `<span class="sa-env-pill staging" style="background:#fef08a; color:#854d0e;">Development</span> `;
        }
        sumEnvs.innerHTML = badgesHtml || `<span style="color:#64748b;">None</span>`;
    };

    [envProd, envStaging, envDev, envAll].forEach(chk => {
        if (chk) chk.addEventListener('change', updateEnvSummary);
    });
}

function initRolloutSlider() {
    const slider = document.getElementById('rollout-slider');
    const sliderVal = document.getElementById('rollout-slider-val');
    const sumRollout = document.getElementById('sum-ff-rollout');

    if (slider) {
        slider.addEventListener('input', () => {
            const v = slider.value;
            if (sliderVal) sliderVal.textContent = `${v}%`;
            if (sumRollout) sumRollout.textContent = `${v}% Rollout`;
        });
    }
}

function bindCardSelectors() {
    // Feature Type Cards
    document.querySelectorAll('.sa-type-card').forEach(card => {
        card.addEventListener('click', () => {
            document.querySelectorAll('.sa-type-card').forEach(c => c.classList.remove('active'));
            card.classList.add('active');
            selectedFeatureType = card.getAttribute('data-type') || 'Release Flag';
        });
    });

    // Targeting Cards
    document.querySelectorAll('.sa-target-opt-card').forEach(card => {
        card.addEventListener('click', () => {
            document.querySelectorAll('.sa-target-opt-card').forEach(c => c.classList.remove('active'));
            card.classList.add('active');
            selectedTargetingStrategy = card.getAttribute('data-target') || 'All Tenants';
            const sumTargeting = document.getElementById('sum-ff-targeting');
            if (sumTargeting) sumTargeting.textContent = selectedTargetingStrategy;
        });
    });

    // Default Status Cards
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
    const name = document.getElementById('create-ff-name')?.value || 'New Feature Flag';
    const key = document.getElementById('create-ff-key')?.value || name.toUpperCase().replace(/[^A-Z0-9]+/g, '_');
    const desc = document.getElementById('create-ff-desc')?.value || 'Feature flag description...';
    const category = document.getElementById('create-ff-category')?.value || 'AI & Automation';
    const moduleName = document.getElementById('create-ff-module')?.value || '';
    const tags = document.getElementById('create-ff-tags')?.value || '';
    const rollout = parseInt(document.getElementById('rollout-slider')?.value || '100', 10);

    const envProd = document.getElementById('env-check-prod')?.checked;
    const envStaging = document.getElementById('env-check-staging')?.checked;

    let env = 'Production';
    if (envStaging && !envProd) env = 'Staging';

    const payload = {
        name,
        flagKey: key,
        desc,
        category,
        module: moduleName,
        tags,
        featureType: selectedFeatureType,
        status: selectedDefaultStatus,
        env: env,
        scope: selectedTargetingStrategy,
        rollout: rollout
    };

    const created = await window.FeaturesAPI.createFeatureFlag(payload);

    // Prepend to activity feed log on UI
    const activityBody = document.getElementById('ff-recent-activity-body');
    if (activityBody) {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td style="color:#64748b; font-size:0.72rem;">${created.updatedAt || 'Just now'}</td>
            <td style="color:#334155; font-size:0.74rem;">System Admin</td>
            <td><span style="font-family:monospace; font-size:0.7rem; color:#475569;">${created.flagKey}</span></td>
            <td style="color:${created.status === 'Enabled' ? '#16a34a' : '#dc2626'}; font-weight:600; font-size:0.74rem;">${created.status}</td>
            <td><span class="sa-status-pill-ff enabled" style="font-size:0.68rem; padding:0.1rem 0.45rem;">Success</span></td>
        `;
        activityBody.insertBefore(tr, activityBody.firstChild);
    }

    // Prepend to rollout history feed
    const timelineFeed = document.getElementById('ff-rollout-history-feed');
    if (timelineFeed) {
        const item = document.createElement('div');
        item.className = 'sa-timeline-item';
        item.innerHTML = `
            <span class="sa-timeline-dot ${created.status === 'Enabled' ? 'green' : ''}"></span>
            <span class="sa-timeline-time">${created.updatedAt || 'Just now'}</span>
            <span class="sa-timeline-title">Feature flag created (${created.name})</span>
            <span class="sa-timeline-by">by System Admin</span>
        `;
        timelineFeed.insertBefore(item, timelineFeed.firstChild);
    }

    await loadFeatureFlags();
}

function openFeatureDetailsDrawer(id) {
    selectedFlagId = id;
    const flag = allFeatureFlags.find(f => f.id === id) || allFeatureFlags[0];
    if (!flag) return;

    renderFFTable(allFeatureFlags);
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
            if (e.target === backdrop) {
                closeFeatureDetailsDrawer();
            }
        });
    }

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            closeFeatureDetailsDrawer();
        }
    });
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
    const ffdDependencies = document.getElementById('ffdDependencies');
    const ffdCategory = document.getElementById('ffdCategory');
    const btnFfdDisable = document.getElementById('btnFfdDisable');

    if (ffdTitle) ffdTitle.textContent = flag.name;
    if (ffdKey) ffdKey.textContent = flag.flagKey;
    if (ffdDesc) ffdDesc.textContent = flag.desc;
    if (ffdEnv) ffdEnv.textContent = flag.env;
    if (ffdRolloutText) ffdRolloutText.textContent = `${flag.rollout || 100}% of users`;
    if (ffdRolloutBar) ffdRolloutBar.style.width = `${flag.rollout || 100}%`;
    if (ffdScope) ffdScope.textContent = flag.scope || 'All Tenants';
    if (ffdOwner) ffdOwner.textContent = flag.owner || flag.updatedBy;
    if (ffdCreated) ffdCreated.textContent = flag.created || '12/08/2026, 09:30 AM';
    if (ffdLastUpdated) ffdLastUpdated.textContent = flag.updatedAt || 'Recently';
    if (ffdUpdatedBy) ffdUpdatedBy.textContent = flag.updatedBy || 'System Admin';
    if (ffdAudience) ffdAudience.textContent = flag.targetAudience || 'All organizations and users';
    if (ffdDependencies) ffdDependencies.textContent = flag.dependencies || 'None';
    if (ffdCategory) ffdCategory.textContent = flag.category || 'AI & Automation';

    if (ffdStatus) {
        ffdStatus.className = 'sa-status-pill-ff';
        if (flag.status === 'Enabled') ffdStatus.classList.add('enabled');
        else if (flag.status === 'Disabled') ffdStatus.classList.add('disabled');
        else if (flag.status === 'Scheduled') ffdStatus.classList.add('scheduled');
        ffdStatus.textContent = flag.status;
    }

    if (btnFfdDisable) {
        if (flag.status === 'Enabled') {
            btnFfdDisable.textContent = 'Disable Feature';
            btnFfdDisable.style.background = '#e11d48';
        } else {
            btnFfdDisable.textContent = 'Enable Feature';
            btnFfdDisable.style.background = '#16a34a';
        }
        btnFfdDisable.onclick = () => toggleFlag(flag.id, flag.status);
    }
}

function initFFFilters() {
    const searchInput = document.getElementById('searchFFInput');
    const statusSelect = document.getElementById('filterFFStatus');
    const envSelect = document.getElementById('filterFFEnv');
    const btnReset = document.getElementById('btnResetFFFilters');

    const filterHandler = () => {
        const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
        const selectedStatus = statusSelect ? statusSelect.value : 'ALL';
        const selectedEnv = envSelect ? envSelect.value : 'ALL';

        const filtered = allFeatureFlags.filter(f => {
            const matchesQuery = !query || f.name.toLowerCase().includes(query) || f.flagKey.toLowerCase().includes(query) || f.desc.toLowerCase().includes(query);
            const matchesStatus = selectedStatus === 'ALL' || f.status === selectedStatus;
            const matchesEnv = selectedEnv === 'ALL' || f.env === selectedEnv;
            return matchesQuery && matchesStatus && matchesEnv;
        });

        renderFFTable(filtered);
    };

    if (searchInput) searchInput.addEventListener('input', filterHandler);
    if (statusSelect) statusSelect.addEventListener('change', filterHandler);
    if (envSelect) envSelect.addEventListener('change', filterHandler);

    if (btnReset) {
        btnReset.addEventListener('click', () => {
            if (searchInput) searchInput.value = '';
            if (statusSelect) statusSelect.value = 'ALL';
            if (envSelect) envSelect.value = 'ALL';
            renderFFTable(allFeatureFlags);
        });
    }
}

function initRefreshButton() {
    const btn = document.getElementById('btnRefreshFlags');
    if (btn) {
        btn.addEventListener('click', async () => {
            await loadFeatureFlags();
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

    // Format options card selection
    document.querySelectorAll('.sa-export-opt').forEach(opt => {
        opt.addEventListener('click', () => {
            document.querySelectorAll('.sa-export-opt').forEach(o => o.classList.remove('active'));
            opt.classList.add('active');
            selectedFormat = opt.getAttribute('data-fmt') || 'CSV';
        });
    });

    if (btnDownload) {
        btnDownload.addEventListener('click', () => {
            const envFilter = document.getElementById('export-env-filter')?.value || 'ALL';
            const statusFilter = document.getElementById('export-status-filter')?.value || 'ALL';

            let flagsToExport = allFeatureFlags.filter(f => {
                const matchEnv = envFilter === 'ALL' || f.env === envFilter;
                const matchStatus = statusFilter === 'ALL' || f.status === statusFilter;
                return matchEnv && matchStatus;
            });

            if (selectedFormat === 'JSON') {
                const dataStr = "data:text/json;charset=utf-8," + encodeURIComponent(JSON.stringify(flagsToExport, null, 2));
                const downloadAnchor = document.createElement('a');
                downloadAnchor.setAttribute("href", dataStr);
                downloadAnchor.setAttribute("download", `hyrr_feature_flags_${Date.now()}.json`);
                document.body.appendChild(downloadAnchor);
                downloadAnchor.click();
                downloadAnchor.remove();
            } else {
                let csvContent = "data:text/csv;charset=utf-8,ID,Name,Key,Description,Environment,Scope,Rollout,Status,Last Updated,Updated By\n";
                flagsToExport.forEach(f => {
                    const row = [
                        f.id,
                        `"${(f.name || '').replace(/"/g, '""')}"`,
                        `"${(f.flagKey || '').replace(/"/g, '""')}"`,
                        `"${(f.desc || '').replace(/"/g, '""')}"`,
                        f.env,
                        f.scope || 'All Tenants',
                        `${f.rollout || 100}%`,
                        f.status,
                        `"${f.updatedAt || ''}"`,
                        `"${f.updatedBy || ''}"`
                    ].join(",");
                    csvContent += row + "\n";
                });
                const encodedUri = encodeURI(csvContent);
                const link = document.createElement("a");
                link.setAttribute("href", encodedUri);
                link.setAttribute("download", `hyrr_feature_flags_${Date.now()}.${selectedFormat === 'XLSX' ? 'csv' : 'csv'}`);
                document.body.appendChild(link);
                link.click();
                link.remove();
            }

            closeModal();
        });
    }
}

async function toggleFlag(id, currentStatus) {
    const nextStatus = currentStatus === 'Enabled' ? 'Disabled' : 'Enabled';
    try {
        await window.FeaturesAPI.toggleFlag(id, nextStatus);
        const item = allFeatureFlags.find(f => f.id === id);
        if (item) {
            item.status = nextStatus;
        }
        updateTopMetrics(allFeatureFlags);
        renderFFTable(allFeatureFlags);
        openFeatureDetailsDrawer(id);
    } catch (err) {
        await loadFeatureFlags();
    }
}

// Make functions globally accessible
window.selectFlag = openFeatureDetailsDrawer;
window.openFeatureDetailsDrawer = openFeatureDetailsDrawer;
window.closeFeatureDetailsDrawer = closeFeatureDetailsDrawer;
window.toggleFlag = toggleFlag;
window.goToWizardStep = goToWizardStep;
