/**
 * Super Admin Feature Flag Scheduling UI Controller
 */
(function() {
    let currentPage = 0;
    const pageSize = 10;
    let currentSchedule = null;
    let featuresList = [];
    let environmentsList = [];

    // DOM Elements
    const statTotal = document.getElementById('statTotal');
    const statUpcoming = document.getElementById('statUpcoming');
    const statCompleted = document.getElementById('statCompleted');
    const statFailed = document.getElementById('statFailed');

    const searchInput = document.getElementById('searchInput');
    const statusFilter = document.getElementById('statusFilter');
    const operationFilter = document.getElementById('operationFilter');
    const btnFilterReset = document.getElementById('btnFilterReset');

    const schedulesTableBody = document.getElementById('schedulesTableBody');
    const paginationInfo = document.getElementById('paginationInfo');
    const btnPrevPage = document.getElementById('btnPrevPage');
    const btnNextPage = document.getElementById('btnNextPage');

    const btnOpenCreateSchedule = document.getElementById('btnOpenCreateSchedule');
    const scheduleModal = document.getElementById('scheduleModal');
    const btnModalClose = document.getElementById('btnModalClose');
    const btnCancelModal = document.getElementById('btnCancelModal');
    const scheduleForm = document.getElementById('scheduleForm');
    const modalTitle = document.getElementById('modalTitle');
    const formAlertBox = document.getElementById('formAlertBox');

    // Form inputs
    const editScheduleId = document.getElementById('editScheduleId');
    const scheduleName = document.getElementById('scheduleName');
    const scheduleDescription = document.getElementById('scheduleDescription');
    const scheduleOperationType = document.getElementById('scheduleOperationType');
    const scheduleFeatureFlag = document.getElementById('scheduleFeatureFlag');
    const scheduleEnvironment = document.getElementById('scheduleEnvironment');
    const scheduleRollout = document.getElementById('scheduleRollout');
    const rolloutSelectGroup = document.getElementById('rolloutSelectGroup');
    const rolloutPercentageGroup = document.getElementById('rolloutPercentageGroup');
    const payloadRolloutPercentage = document.getElementById('payloadRolloutPercentage');
    const envEnabledGroup = document.getElementById('envEnabledGroup');
    const payloadEnvEnabled = document.getElementById('payloadEnvEnabled');
    const rolloutStatusGroup = document.getElementById('rolloutStatusGroup');
    const payloadRolloutStatus = document.getElementById('payloadRolloutStatus');
    const scheduleDateTime = document.getElementById('scheduleDateTime');
    const scheduleTimezone = document.getElementById('scheduleTimezone');
    const scheduleMaxRetries = document.getElementById('scheduleMaxRetries');
    const scheduleInitialStatus = document.getElementById('scheduleInitialStatus');

    // Details Modal elements
    const detailsModal = document.getElementById('detailsModal');
    const btnDetailsModalClose = document.getElementById('btnDetailsModalClose');
    const btnDetailsClose = document.getElementById('btnDetailsClose');
    const btnDetailsCancel = document.getElementById('btnDetailsCancel');
    const btnDetailsRetry = document.getElementById('btnDetailsRetry');
    const detName = document.getElementById('detName');
    const detDesc = document.getElementById('detDesc');
    const detStatusBadge = document.getElementById('detStatusBadge');
    const detOperation = document.getElementById('detOperation');
    const detFeature = document.getElementById('detFeature');
    const detEnvironment = document.getElementById('detEnvironment');
    const detRollout = document.getElementById('detRollout');
    const detScheduledTime = document.getElementById('detScheduledTime');
    const detTimezone = document.getElementById('detTimezone');
    const detCreatedBy = document.getElementById('detCreatedBy');
    const detAttempts = document.getElementById('detAttempts');
    const detErrorBox = document.getElementById('detErrorBox');
    const historyTimeline = document.getElementById('historyTimeline');

    document.addEventListener('DOMContentLoaded', init);

    async function init() {
        if (window.initSuperAdminSidebar) window.initSuperAdminSidebar();
        if (window.initSuperAdminTopbar) window.initSuperAdminTopbar();

        detectUserTimezone();
        setupDateTimeDefaults();
        setupEventListeners();

        await Promise.all([
            loadStats(),
            loadDropdownData(),
            loadSchedules()
        ]);
    }

    function detectUserTimezone() {
        try {
            const detected = Intl.DateTimeFormat().resolvedOptions().timeZone;
            if (detected) {
                let found = false;
                for (let i = 0; i < scheduleTimezone.options.length; i++) {
                    if (scheduleTimezone.options[i].value === detected) {
                        scheduleTimezone.selectedIndex = i;
                        found = true;
                        break;
                    }
                }
                if (!found) {
                    const opt = document.createElement('option');
                    opt.value = detected;
                    opt.textContent = `${detected} (Local)`;
                    scheduleTimezone.appendChild(opt);
                    scheduleTimezone.value = detected;
                }
            }
        } catch (e) {
            console.warn('Could not detect timezone', e);
        }
    }

    function setupDateTimeDefaults() {
        const now = new Date();
        now.setMinutes(now.getMinutes() + 10);
        // Format YYYY-MM-DDTHH:mm
        const pad = (n) => String(n).padStart(2, '0');
        const defaultStr = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}T${pad(now.getHours())}:${pad(now.getMinutes())}`;
        scheduleDateTime.min = defaultStr;
        scheduleDateTime.value = defaultStr;
    }

    function setupEventListeners() {
        btnOpenCreateSchedule.addEventListener('click', openCreateModal);
        btnModalClose.addEventListener('click', closeModal);
        btnCancelModal.addEventListener('click', closeModal);

        btnDetailsModalClose.addEventListener('click', closeDetailsModal);
        btnDetailsClose.addEventListener('click', closeDetailsModal);

        scheduleOperationType.addEventListener('change', updatePayloadFieldsVisibility);
        scheduleFeatureFlag.addEventListener('change', onFeatureOrEnvChanged);
        scheduleEnvironment.addEventListener('change', onFeatureOrEnvChanged);

        scheduleForm.addEventListener('submit', handleFormSubmit);

        searchInput.addEventListener('input', debounce(() => { currentPage = 0; loadSchedules(); }, 400));
        statusFilter.addEventListener('change', () => { currentPage = 0; loadSchedules(); });
        operationFilter.addEventListener('change', () => { currentPage = 0; loadSchedules(); });

        btnFilterReset.addEventListener('click', () => {
            searchInput.value = '';
            statusFilter.value = 'ALL';
            operationFilter.value = 'ALL';
            currentPage = 0;
            loadSchedules();
        });

        btnPrevPage.addEventListener('click', () => {
            if (currentPage > 0) {
                currentPage--;
                loadSchedules();
            }
        });

        btnNextPage.addEventListener('click', () => {
            currentPage++;
            loadSchedules();
        });

        btnDetailsCancel.addEventListener('click', async () => {
            if (!currentSchedule) return;
            if (confirm(`Are you sure you want to cancel schedule "${currentSchedule.name}"?`)) {
                try {
                    await ScheduleAPI.cancelSchedule(currentSchedule.id);
                    closeDetailsModal();
                    await Promise.all([loadStats(), loadSchedules()]);
                } catch (err) {
                    alert('Failed to cancel schedule: ' + err.message);
                }
            }
        });

        btnDetailsRetry.addEventListener('click', async () => {
            if (!currentSchedule) return;
            if (confirm(`Retry execution of schedule "${currentSchedule.name}" now?`)) {
                try {
                    await ScheduleAPI.retrySchedule(currentSchedule.id);
                    await openDetailsModal(currentSchedule.id);
                    await Promise.all([loadStats(), loadSchedules()]);
                } catch (err) {
                    alert('Retry failed: ' + err.message);
                }
            }
        });
    }

    async function loadStats() {
        try {
            const stats = await ScheduleAPI.getSummary();
            if (stats) {
                statTotal.textContent = stats.totalSchedules ?? 0;
                statUpcoming.textContent = stats.upcomingSchedules ?? 0;
                statCompleted.textContent = stats.completedSchedules ?? 0;
                statFailed.textContent = stats.failedSchedules ?? 0;
            }
        } catch (err) {
            console.error('Failed to load schedule stats', err);
        }
    }

    async function loadDropdownData() {
        try {
            const [featuresResp, envsResp] = await Promise.all([
                ScheduleAPI.getFeatures(),
                ScheduleAPI.getEnvironments()
            ]);

            featuresList = (featuresResp && featuresResp.content) || (Array.isArray(featuresResp) ? featuresResp : []);
            environmentsList = (envsResp && envsResp.content) || (Array.isArray(envsResp) ? envsResp : []);

            // Populate features
            scheduleFeatureFlag.innerHTML = '<option value="">Select Feature Flag *</option>';
            featuresList.forEach(f => {
                const opt = document.createElement('option');
                opt.value = f.id;
                opt.textContent = `${f.name} [${f.flagKey}]`;
                scheduleFeatureFlag.appendChild(opt);
            });

            // Populate environments
            scheduleEnvironment.innerHTML = '<option value="">Global (All Environments)</option>';
            environmentsList.forEach(e => {
                const opt = document.createElement('option');
                opt.value = e.id;
                opt.textContent = `${e.name} [${e.key}]`;
                scheduleEnvironment.appendChild(opt);
            });

        } catch (err) {
            console.error('Failed to load dropdown data', err);
        }
    }

    async function onFeatureOrEnvChanged() {
        const featureId = scheduleFeatureFlag.value;
        const envId = scheduleEnvironment.value;
        const opType = scheduleOperationType.value;

        if (opType.startsWith('ROLLOUT') && featureId) {
            try {
                const rolloutsResp = await ScheduleAPI.getRollouts(featureId, envId);
                const rollouts = (rolloutsResp && rolloutsResp.content) || (Array.isArray(rolloutsResp) ? rolloutsResp : []);
                scheduleRollout.innerHTML = '<option value="">Select Target Rollout *</option>';
                rollouts.forEach(r => {
                    const opt = document.createElement('option');
                    opt.value = r.id;
                    opt.textContent = `${r.name} (${r.rolloutPercentage}%, ${r.status})`;
                    scheduleRollout.appendChild(opt);
                });
            } catch (e) {
                console.error('Failed to load rollouts for feature', e);
            }
        }
    }

    function updatePayloadFieldsVisibility() {
        const op = scheduleOperationType.value;

        rolloutPercentageGroup.classList.add('hidden');
        envEnabledGroup.classList.add('hidden');
        rolloutStatusGroup.classList.add('hidden');

        if (op === 'ROLLOUT_PERCENTAGE_UPDATE') {
            rolloutPercentageGroup.classList.remove('hidden');
            rolloutSelectGroup.classList.remove('hidden');
            onFeatureOrEnvChanged();
        } else if (op === 'ENVIRONMENT_CONFIG_UPDATE') {
            envEnabledGroup.classList.remove('hidden');
            rolloutSelectGroup.classList.add('hidden');
        } else if (op === 'ROLLOUT_STATUS_CHANGE') {
            rolloutStatusGroup.classList.remove('hidden');
            rolloutSelectGroup.classList.remove('hidden');
            onFeatureOrEnvChanged();
        } else {
            rolloutSelectGroup.classList.add('hidden');
        }
    }

    async function loadSchedules() {
        schedulesTableBody.innerHTML = `
            <tr>
                <td colspan="8" style="text-align:center; padding:32px; color:#64748b;">
                    Loading schedules...
                </td>
            </tr>
        `;

        try {
            const data = await ScheduleAPI.getSchedules({
                status: statusFilter.value,
                operationType: operationFilter.value,
                search: searchInput.value.trim(),
                page: currentPage,
                size: pageSize
            });

            const schedules = (data && data.content) || [];
            const totalElements = (data && data.totalElements) || 0;
            const totalPages = (data && data.totalPages) || 1;

            if (schedules.length === 0) {
                schedulesTableBody.innerHTML = `
                    <tr>
                        <td colspan="8" style="text-align:center; padding:48px 16px; color:#64748b;">
                            <div style="font-weight:600; font-size:15px; margin-bottom:4px;">No feature schedules found</div>
                            <div style="font-size:13px;">Create a new schedule to automate feature flag transitions.</div>
                        </td>
                    </tr>
                `;
                paginationInfo.textContent = 'Showing 0 of 0';
                btnPrevPage.disabled = true;
                btnNextPage.disabled = true;
                return;
            }

            schedulesTableBody.innerHTML = schedules.map(s => renderScheduleRow(s)).join('');
            attachRowActionListeners();

            paginationInfo.textContent = `Showing ${schedules.length} of ${totalElements} schedules (Page ${currentPage + 1} of ${totalPages})`;
            btnPrevPage.disabled = (currentPage === 0);
            btnNextPage.disabled = (currentPage >= totalPages - 1);

        } catch (err) {
            schedulesTableBody.innerHTML = `
                <tr>
                    <td colspan="8" style="text-align:center; padding:32px; color:#dc2626;">
                        Failed to load schedules: ${escapeHtml(err.message)}
                    </td>
                </tr>
            `;
        }
    }

    function renderScheduleRow(s) {
        const statusClass = `status-${s.status.toLowerCase()}`;
        const envLabel = s.environmentName ? `${escapeHtml(s.environmentName)} [${escapeHtml(s.environmentKey)}]` : '<span style="color:#94a3b8;">Global</span>';
        const formattedTime = s.scheduledTimeFormatted || s.scheduledTime || '-';
        const attemptsText = `${s.attemptCount} / ${s.maxRetries}`;

        return `
            <tr data-id="${s.id}">
                <td>
                    <div style="font-weight:600; color:#0f172a;">${escapeHtml(s.name)}</div>
                    ${s.description ? `<div style="font-size:11px; color:#64748b; margin-top:2px;">${escapeHtml(s.description)}</div>` : ''}
                </td>
                <td>
                    <span class="operation-badge">${escapeHtml(formatOperationType(s.operationType))}</span>
                </td>
                <td>
                    <div style="font-weight:500;">${escapeHtml(s.featureFlagName || '')}</div>
                    <code style="font-size:11px; color:#64748b;">${escapeHtml(s.featureFlagKey || '')}</code>
                </td>
                <td>${envLabel}</td>
                <td>
                    <div>${escapeHtml(formattedTime)}</div>
                    <div style="font-size:11px; color:#64748b;">${escapeHtml(s.requestedTimezone || 'UTC')}</div>
                </td>
                <td>
                    <span class="status-badge ${statusClass}">${escapeHtml(s.status)}</span>
                </td>
                <td>
                    <span style="font-size:12px; font-weight:500;">${attemptsText}</span>
                    ${s.lastErrorCode ? `<div style="font-size:10px; color:#dc2626; font-weight:600;">${escapeHtml(s.lastErrorCode)}</div>` : ''}
                </td>
                <td style="text-align:right;">
                    <div class="sa-actions-cell" style="justify-content:flex-end;">
                        <button class="btn-action btn-view-details" data-id="${s.id}">Details</button>
                        ${s.editable ? `<button class="btn-action btn-edit" data-id="${s.id}">Edit</button>` : ''}
                        ${s.cancellable ? `<button class="btn-action btn-action-danger btn-cancel" data-id="${s.id}">Cancel</button>` : ''}
                        ${s.retryable ? `<button class="btn-action btn-action-warning btn-retry" data-id="${s.id}">Retry</button>` : ''}
                    </div>
                </td>
            </tr>
        `;
    }

    function attachRowActionListeners() {
        document.querySelectorAll('.btn-view-details').forEach(btn => {
            btn.addEventListener('click', () => openDetailsModal(btn.dataset.id));
        });
        document.querySelectorAll('.btn-edit').forEach(btn => {
            btn.addEventListener('click', () => openEditModal(btn.dataset.id));
        });
        document.querySelectorAll('.btn-cancel').forEach(btn => {
            btn.addEventListener('click', () => handleCancelAction(btn.dataset.id));
        });
        document.querySelectorAll('.btn-retry').forEach(btn => {
            btn.addEventListener('click', () => handleRetryAction(btn.dataset.id));
        });
    }

    async function openCreateModal() {
        editScheduleId.value = '';
        modalTitle.textContent = 'Schedule New Feature Change';
        formAlertBox.classList.add('hidden');
        scheduleForm.reset();
        setupDateTimeDefaults();
        detectUserTimezone();
        updatePayloadFieldsVisibility();
        scheduleModal.classList.remove('hidden');
    }

    async function openEditModal(id) {
        try {
            const s = await ScheduleAPI.getScheduleById(id);
            if (!s) return;

            editScheduleId.value = s.id;
            modalTitle.textContent = `Edit Schedule: ${s.name}`;
            formAlertBox.classList.add('hidden');

            scheduleName.value = s.name;
            scheduleDescription.value = s.description || '';
            scheduleOperationType.value = s.operationType;
            scheduleFeatureFlag.value = s.featureFlagId;
            scheduleEnvironment.value = s.environmentId || '';
            scheduleMaxRetries.value = s.maxRetries;
            scheduleInitialStatus.value = s.status;

            if (s.requestedTimezone) scheduleTimezone.value = s.requestedTimezone;

            updatePayloadFieldsVisibility();

            if (s.payload) {
                if (s.payload.rolloutPercentage !== undefined) {
                    payloadRolloutPercentage.value = s.payload.rolloutPercentage;
                }
                if (s.payload.enabled !== undefined) {
                    payloadEnvEnabled.value = String(s.payload.enabled);
                }
                if (s.payload.status) {
                    payloadRolloutStatus.value = s.payload.status;
                }
            }

            scheduleModal.classList.remove('hidden');
        } catch (err) {
            alert('Failed to load schedule for editing: ' + err.message);
        }
    }

    function closeModal() {
        scheduleModal.classList.add('hidden');
    }

    async function handleFormSubmit(e) {
        e.preventDefault();
        formAlertBox.classList.add('hidden');

        const isEdit = !!editScheduleId.value;
        const id = editScheduleId.value;

        const payloadObj = {};
        const op = scheduleOperationType.value;

        if (op === 'ROLLOUT_PERCENTAGE_UPDATE') {
            const pct = parseInt(payloadRolloutPercentage.value, 10);
            if (isNaN(pct) || pct < 0 || pct > 100) {
                showFormError('Rollout percentage must be a valid number between 0 and 100.');
                return;
            }
            payloadObj.rolloutPercentage = pct;
        } else if (op === 'ENVIRONMENT_CONFIG_UPDATE') {
            payloadObj.enabled = (payloadEnvEnabled.value === 'true');
        } else if (op === 'ROLLOUT_STATUS_CHANGE') {
            payloadObj.status = payloadRolloutStatus.value;
        }

        const requestData = {
            name: scheduleName.value.trim(),
            description: scheduleDescription.value.trim(),
            operationType: scheduleOperationType.value,
            featureFlagId: parseInt(scheduleFeatureFlag.value, 10),
            environmentId: scheduleEnvironment.value ? parseInt(scheduleEnvironment.value, 10) : null,
            rolloutId: scheduleRollout.value ? parseInt(scheduleRollout.value, 10) : null,
            localDateTime: scheduleDateTime.value,
            timezone: scheduleTimezone.value,
            payload: payloadObj,
            maxRetries: parseInt(scheduleMaxRetries.value, 10) || 3,
            initialStatus: scheduleInitialStatus.value
        };

        try {
            if (isEdit) {
                await ScheduleAPI.updateSchedule(id, requestData);
            } else {
                await ScheduleAPI.createSchedule(requestData);
            }

            closeModal();
            await Promise.all([loadStats(), loadSchedules()]);
        } catch (err) {
            showFormError(err.message);
        }
    }

    function showFormError(msg) {
        formAlertBox.textContent = msg;
        formAlertBox.classList.remove('hidden');
    }

    async function openDetailsModal(id) {
        try {
            const [schedule, history] = await Promise.all([
                ScheduleAPI.getScheduleById(id),
                ScheduleAPI.getScheduleHistory(id)
            ]);

            currentSchedule = schedule;

            detName.textContent = schedule.name;
            detDesc.textContent = schedule.description || 'No description provided';
            detStatusBadge.textContent = schedule.status;
            detStatusBadge.className = `status-badge status-${schedule.status.toLowerCase()}`;

            detOperation.textContent = formatOperationType(schedule.operationType);
            detFeature.textContent = `${schedule.featureFlagName} [${schedule.featureFlagKey}]`;
            detEnvironment.textContent = schedule.environmentName ? `${schedule.environmentName} [${schedule.environmentKey}]` : 'Global';
            detRollout.textContent = schedule.rolloutName || 'N/A';
            detScheduledTime.textContent = schedule.scheduledTimeFormatted || schedule.scheduledTime;
            detTimezone.textContent = schedule.requestedTimezone;
            detCreatedBy.textContent = schedule.createdBy || 'Unknown';
            detAttempts.textContent = `${schedule.attemptCount} / ${schedule.maxRetries}`;

            if (schedule.failureReason) {
                detErrorBox.innerHTML = `<strong>Error (${escapeHtml(schedule.lastErrorCode || 'FAILURE')}):</strong> ${escapeHtml(schedule.failureReason)}`;
                detErrorBox.classList.remove('hidden');
            } else {
                detErrorBox.classList.add('hidden');
            }

            // Buttons
            if (schedule.cancellable) {
                btnDetailsCancel.classList.remove('hidden');
            } else {
                btnDetailsCancel.classList.add('hidden');
            }

            if (schedule.retryable) {
                btnDetailsRetry.classList.remove('hidden');
            } else {
                btnDetailsRetry.classList.add('hidden');
            }

            // Render History
            renderHistoryTimeline(history);

            detailsModal.classList.remove('hidden');
        } catch (err) {
            alert('Failed to load schedule details: ' + err.message);
        }
    }

    function renderHistoryTimeline(history) {
        if (!history || history.length === 0) {
            historyTimeline.innerHTML = '<p style="font-size:13px; color:#64748b;">No execution attempts recorded yet.</p>';
            return;
        }

        historyTimeline.innerHTML = history.map(h => {
            const statusClass = `status-${h.status.toLowerCase()}`;
            return `
                <div class="history-item">
                    <div class="history-item-header">
                        <div>
                            <strong>Attempt #${h.attemptNumber}</strong>
                            <span style="font-size:12px; color:#64748b; margin-left:8px;">${escapeHtml(h.executedAtFormatted || h.executedAt)}</span>
                        </div>
                        <span class="status-badge ${statusClass}">${escapeHtml(h.status)}</span>
                    </div>
                    <div style="font-size:12px; color:#64748b;">
                        Executor: <strong>${escapeHtml(h.executor || 'SYSTEM')}</strong>
                        ${h.durationMs ? ` &bull; Duration: ${h.durationMs}ms` : ''}
                    </div>
                    ${h.errorMessage ? `
                        <div class="history-error-msg">
                            <strong>${escapeHtml(h.errorCode || 'ERROR')}:</strong> ${escapeHtml(h.errorMessage)}
                        </div>
                    ` : ''}
                </div>
            `;
        }).join('');
    }

    function closeDetailsModal() {
        detailsModal.classList.add('hidden');
        currentSchedule = null;
    }

    async function handleCancelAction(id) {
        if (confirm('Are you sure you want to cancel this scheduled feature operation?')) {
            try {
                await ScheduleAPI.cancelSchedule(id);
                await Promise.all([loadStats(), loadSchedules()]);
            } catch (err) {
                alert('Cancellation failed: ' + err.message);
            }
        }
    }

    async function handleRetryAction(id) {
        if (confirm('Trigger a manual retry execution for this failed schedule?')) {
            try {
                await ScheduleAPI.retrySchedule(id);
                await Promise.all([loadStats(), loadSchedules()]);
            } catch (err) {
                alert('Retry execution failed: ' + err.message);
            }
        }
    }

    function formatOperationType(op) {
        switch (op) {
            case 'FEATURE_ACTIVATE': return 'Feature Activate';
            case 'FEATURE_DEACTIVATE': return 'Feature Deactivate';
            case 'ROLLOUT_PERCENTAGE_UPDATE': return 'Rollout % Update';
            case 'ENVIRONMENT_CONFIG_UPDATE': return 'Env Config Update';
            case 'ROLLOUT_STATUS_CHANGE': return 'Rollout Status Change';
            default: return op || 'Unknown';
        }
    }

    function debounce(func, wait) {
        let timeout;
        return function(...args) {
            clearTimeout(timeout);
            timeout = setTimeout(() => func.apply(this, args), wait);
        };
    }

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }
})();
