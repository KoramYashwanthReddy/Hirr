/**
 * Module 16: Super Admin Notification Control Center Controller Script
 * Location: /app/superadmin/notification-control-center/script.js
 */
(function () {
    const state = {
        window: '24h',
        registryPage: 0,
        registrySize: 15,
        registryTotalPages: 1,
        registrySearch: '',
        registryProducer: '',
        registryPurpose: '',
        registrySortBy: 'type',
        registrySortDir: 'asc',
        failureSource: 'ALL',
        failureItems: [],
        requestSeq: 0,
        activeAbortController: null
    };

    function escapeHtml(value) {
        if (value === null || value === undefined) return '';
        return String(value)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function formatTimestamp(ts) {
        if (!ts) return 'N/A';
        try {
            const d = new Date(ts);
            if (isNaN(d.getTime())) return String(ts);
            return d.toLocaleString();
        } catch (_) {
            return String(ts);
        }
    }

    function showAlert(title, message) {
        const banner = document.getElementById('ncc-alert-banner');
        const titleEl = document.getElementById('ncc-alert-title');
        const msgEl = document.getElementById('ncc-alert-message');
        if (!banner || !titleEl || !msgEl) return;
        titleEl.textContent = title;
        msgEl.textContent = message;
        banner.hidden = false;
    }

    function hideAlert() {
        const banner = document.getElementById('ncc-alert-banner');
        if (banner) banner.hidden = true;
    }

    function renderDashboardMetrics(dashboard) {
        if (!dashboard) return;
        document.querySelectorAll('.ncc-win-label').forEach(el => {
            el.textContent = dashboard.window || state.window;
        });

        const notif = dashboard.notifications || {};
        const deliv = dashboard.deliveries || {};
        const inbox = dashboard.consumerInbox || {};

        document.getElementById('metric-notif-total').textContent =
            notif.totalInWindow !== undefined ? Number(notif.totalInWindow).toLocaleString() : '0';
        document.getElementById('metric-notif-breakdown').textContent =
            `Unread: ${notif.unreadInWindow ?? 0} | Read: ${notif.readInWindow ?? 0}`;

        const rate = deliv.deliverySuccessRatePercent !== undefined ? `${deliv.deliverySuccessRatePercent}%` : '0%';
        document.getElementById('metric-delivery-rate').textContent = rate;
        document.getElementById('metric-delivery-breakdown').textContent =
            `Sent/Deliv: ${(deliv.sent ?? 0) + (deliv.delivered ?? 0)} | Failed: ${deliv.failed ?? 0} | Suppressed: ${deliv.suppressed ?? 0}`;

        document.getElementById('metric-inbox-backlog').textContent =
            `${inbox.activeBacklogCount ?? 0} Pending`;
        document.getElementById('metric-inbox-breakdown').textContent =
            `Processed (${state.window}): ${inbox.processedInWindow ?? 0} | Retry: ${inbox.retryPendingInWindow ?? 0} | Quarantined: ${inbox.globalQuarantinedCount ?? 0}`;

        // Lifecycle distribution
        const lcContainer = document.getElementById('ncc-lifecycle-container');
        const byLc = notif.byLifecycleStatus || {};
        const lcKeys = Object.keys(byLc);
        if (lcKeys.length === 0) {
            lcContainer.innerHTML = `<div class="ncc-empty-state">No lifecycle states recorded in window</div>`;
        } else {
            lcContainer.innerHTML = lcKeys.map(k => `
                <div class="ncc-lc-box">
                    <span class="ncc-lc-name">${escapeHtml(k)}</span>
                    <span class="ncc-lc-val">${Number(byLc[k] || 0).toLocaleString()}</span>
                </div>
            `).join('');
        }

        // Metric availability honesty list
        const availList = document.getElementById('ncc-availability-list');
        const avail = dashboard.metricAvailability || {};
        availList.innerHTML = Object.entries(avail).map(([key, status]) => {
            const isExact = String(status).startsWith('EXACT');
            const badgeClass = isExact ? 'operational' : 'planned';
            return `
                <li>
                    <span class="ncc-mono">${escapeHtml(key)}</span>
                    <span class="ncc-status-badge ${badgeClass}">${escapeHtml(status)}</span>
                </li>
            `;
        }).join('');
    }

    function renderInventory(inventory) {
        if (!inventory) return;
        const postureEl = document.getElementById('ncc-overall-posture');
        const overall = inventory.overallStatus || 'UNKNOWN';
        postureEl.textContent = overall.replace(/_/g, ' ');
        postureEl.className = 'ncc-posture-pill ' + (
            overall === 'OPERATIONAL' ? 'operational' :
            overall.includes('SIMULATED') ? 'simulated' : 'degraded'
        );

        const components = inventory.components || [];
        document.getElementById('inventory-count-badge').textContent = `${components.length} Components`;

        const container = document.getElementById('ncc-inventory-list');
        if (components.length === 0) {
            container.innerHTML = `<div class="ncc-empty-state">No service inventory components reported.</div>`;
            return;
        }

        container.innerHTML = components.map(comp => {
            const st = String(comp.status || 'UNKNOWN').toUpperCase();
            const badgeClass = st === 'OPERATIONAL' ? 'operational'
                : st === 'SIMULATED' ? 'simulated'
                : st === 'PLANNED' ? 'planned' : 'degraded';

            return `
                <article class="ncc-inv-item">
                    <div class="ncc-inv-top">
                        <span class="ncc-inv-name">${escapeHtml(comp.name)}</span>
                        <span class="ncc-status-badge ${badgeClass}">${escapeHtml(st)}</span>
                    </div>
                    <div class="ncc-inv-desc">${escapeHtml(comp.details)}</div>
                    <div class="ncc-inv-meta">
                        ID: ${escapeHtml(comp.componentId)} | Liveness: ${escapeHtml(comp.liveness)} | Readiness: ${escapeHtml(comp.readiness)}
                    </div>
                </article>
            `;
        }).join('');
    }

    function renderRegistry(registryData) {
        if (!registryData) return;
        const summary = registryData.summary || {};
        document.getElementById('metric-registry-total').textContent =
            `${summary.totalRegisteredTypes ?? registryData.totalElements ?? 0} Types`;
        document.getElementById('registry-results-count').textContent =
            `${registryData.totalElements ?? 0} Matching Types`;

        const items = registryData.items || [];
        const tbody = document.getElementById('ncc-registry-tbody');
        if (items.length === 0) {
            tbody.innerHTML = `<tr><td colspan="7" class="ncc-empty-cell">No notification types match the current filter criteria.</td></tr>`;
        } else {
            tbody.innerHTML = items.map(item => {
                const activeCh = (item.supportedChannels || []).join(', ');
                const plannedCh = (item.plannedChannels || []).join(', ');
                return `
                    <tr>
                        <td>
                            <div class="ncc-mono" style="font-weight:700;">${escapeHtml(item.type)}</div>
                            <div style="font-size:0.74rem; color:#475569; margin-top:2px;">${escapeHtml(item.displayName)}</div>
                            <div style="font-size:0.7rem; color:#64748b; margin-top:2px;">${escapeHtml(item.description)}</div>
                        </td>
                        <td class="ncc-mono">${escapeHtml(item.producingService)}</td>
                        <td>
                            <div style="font-weight:600; font-size:0.74rem;">${escapeHtml(item.communicationPurpose)}</div>
                            <div class="ncc-mono" style="color:#64748b; font-size:0.68rem;">${escapeHtml(item.consentPolicy)}</div>
                        </td>
                        <td>
                            <div><span class="ncc-status-badge operational">Active: ${escapeHtml(activeCh)}</span></div>
                            <div style="margin-top:4px;"><span class="ncc-status-badge planned">Planned: ${escapeHtml(plannedCh)}</span></div>
                        </td>
                        <td class="ncc-mono">${escapeHtml(item.contractVersion)}</td>
                        <td class="ncc-mono" style="font-weight:700;">${Number(item.observedVolume24h || 0).toLocaleString()}</td>
                        <td><span class="ncc-status-badge operational">${escapeHtml(item.operationalStatus)}</span></td>
                    </tr>
                `;
            }).join('');
        }

        state.registryTotalPages = Math.max(1, registryData.totalPages || 1);
        document.getElementById('registry-page-info').textContent =
            `Page ${state.registryPage + 1} of ${state.registryTotalPages} (${registryData.totalElements ?? 0} total)`;
        document.getElementById('btn-registry-prev').disabled = state.registryPage <= 0;
        document.getElementById('btn-registry-next').disabled = (state.registryPage + 1) >= state.registryTotalPages;
    }

    function renderFailures(failuresData) {
        if (!failuresData) return;
        const items = failuresData.items || [];
        state.failureItems = items;
        const tbody = document.getElementById('ncc-failures-tbody');

        if (items.length === 0) {
            tbody.innerHTML = `<tr><td colspan="8" class="ncc-empty-cell">Zero failed, suppressed, or quarantined records in the selected window (${escapeHtml(failuresData.window || state.window)}).</td></tr>`;
            return;
        }

        tbody.innerHTML = items.map((item, idx) => {
            const st = String(item.status || 'UNKNOWN');
            const badgeClass = st === 'SUPPRESSED' ? 'planned' : 'failed';
            const recipientOrTenant = item.maskedRecipient || (item.tenantId ? `Tenant #${item.tenantId}` : 'System');
            return `
                <tr>
                    <td class="ncc-mono">${escapeHtml(item.failureSource)} #${escapeHtml(item.recordId)}</td>
                    <td class="ncc-mono">${escapeHtml(item.channel)}</td>
                    <td><span class="ncc-status-badge ${badgeClass}">${escapeHtml(st)}</span></td>
                    <td class="ncc-mono">${escapeHtml(recipientOrTenant)}</td>
                    <td>${escapeHtml(item.sanitizedError || item.sanitizedSubject || 'N/A')}</td>
                    <td class="ncc-mono">${escapeHtml(item.attemptCount ?? 1)}</td>
                    <td>${escapeHtml(formatTimestamp(item.occurredAt))}</td>
                    <td>
                        <button type="button" class="ncc-btn-sm btn-inspect-failure" data-idx="${idx}">
                            Inspect
                        </button>
                    </td>
                </tr>
            `;
        }).join('');

        tbody.querySelectorAll('.btn-inspect-failure').forEach(btn => {
            btn.addEventListener('click', () => {
                const idx = Number(btn.getAttribute('data-idx'));
                openFailureModal(state.failureItems[idx]);
            });
        });
    }

    function openFailureModal(item) {
        if (!item) return;
        const modal = document.getElementById('ncc-failure-modal');
        const body = document.getElementById('ncc-modal-body');
        body.innerHTML = `
            <div><strong>Source:</strong> <span class="ncc-mono">${escapeHtml(item.failureSource)} #${escapeHtml(item.recordId)}</span></div>
            <div><strong>Status:</strong> <span class="ncc-mono">${escapeHtml(item.status)}</span></div>
            <div><strong>Channel:</strong> <span class="ncc-mono">${escapeHtml(item.channel)}</span></div>
            <div><strong>Category / Event Type:</strong> <span class="ncc-mono">${escapeHtml(item.categoryOrEventType)}</span></div>
            <div><strong>Masked Recipient / Scope:</strong> <span class="ncc-mono">${escapeHtml(item.maskedRecipient || item.tenantId || 'N/A')}</span></div>
            <div><strong>Sanitized Subject:</strong> <div>${escapeHtml(item.sanitizedSubject || 'N/A')}</div></div>
            <div><strong>Sanitized Diagnostic Error:</strong> <pre class="ncc-mono" style="background:#f8fafc;padding:0.65rem;border:1px solid #e2e8f0;border-radius:6px;white-space:pre-wrap;">${escapeHtml(item.sanitizedError || 'None')}</pre></div>
            <div><strong>Attempt Count:</strong> ${escapeHtml(item.attemptCount ?? 1)}</div>
            <div><strong>Timestamp:</strong> ${escapeHtml(formatTimestamp(item.occurredAt))}</div>
        `;
        modal.hidden = false;
        document.getElementById('btn-ncc-modal-close').focus();
    }

    function closeFailureModal() {
        const modal = document.getElementById('ncc-failure-modal');
        if (modal) modal.hidden = true;
    }

    async function loadRegistryOnly() {
        try {
            const data = await window.NotificationControlCenterApi.fetchRegistry({
                search: state.registrySearch,
                producer: state.registryProducer,
                purpose: state.registryPurpose,
                sortBy: state.registrySortBy,
                sortDir: state.registrySortDir,
                page: state.registryPage,
                size: state.registrySize
            });
            renderRegistry(data);
        } catch (err) {
            showAlert('Registry Load Error', err.message || 'Could not load global notification registry.');
        }
    }

    async function loadFailuresOnly() {
        try {
            const data = await window.NotificationControlCenterApi.fetchFailures({
                window: state.window,
                source: state.failureSource,
                page: 0,
                size: 20
            });
            renderFailures(data);
        } catch (err) {
            showAlert('Failure Telemetry Error', err.message || 'Could not load sanitized failure records.');
        }
    }

    async function refreshAll() {
        if (state.activeAbortController) {
            state.activeAbortController.abort();
        }
        const controller = new AbortController();
        state.activeAbortController = controller;
        const currentSeq = ++state.requestSeq;

        hideAlert();
        document.getElementById('ncc-last-updated-text').textContent = 'Syncing...';

        try {
            const [dashboard, inventory, registry, failures] = await Promise.all([
                window.NotificationControlCenterApi.fetchDashboard(state.window, controller.signal),
                window.NotificationControlCenterApi.fetchInventory(controller.signal),
                window.NotificationControlCenterApi.fetchRegistry({
                    search: state.registrySearch,
                    producer: state.registryProducer,
                    purpose: state.registryPurpose,
                    sortBy: state.registrySortBy,
                    sortDir: state.registrySortDir,
                    page: state.registryPage,
                    size: state.registrySize
                }, controller.signal),
                window.NotificationControlCenterApi.fetchFailures({
                    window: state.window,
                    source: state.failureSource,
                    page: 0,
                    size: 20
                }, controller.signal)
            ]);

            if (currentSeq !== state.requestSeq) return;

            renderDashboardMetrics(dashboard);
            renderInventory(inventory);
            renderRegistry(registry);
            renderFailures(failures);
            loadBackgroundJobs();

            document.getElementById('ncc-last-updated-text').textContent =
                `Updated ${new Date().toLocaleTimeString()}`;
        } catch (err) {
            if (err && err.name === 'AbortError') return;
            if (currentSeq !== state.requestSeq) return;
            document.getElementById('ncc-last-updated-text').textContent = 'Sync failed';
            showAlert(
                err.status === 401 || err.status === 403 ? 'Authorization Required' : 'Telemetry Synchronization Error',
                err.message || 'Unable to reach Notification Control Center API.'
            );
        }
    }

    function bindEvents() {
        document.querySelectorAll('.ncc-win-btn').forEach(btn => {
            btn.addEventListener('click', () => {
                document.querySelectorAll('.ncc-win-btn').forEach(b => {
                    b.classList.remove('active');
                    b.setAttribute('aria-pressed', 'false');
                });
                btn.classList.add('active');
                btn.setAttribute('aria-pressed', 'true');
                state.window = btn.getAttribute('data-window') || '24h';
                refreshAll();
            });
        });

        document.getElementById('btn-ncc-refresh').addEventListener('click', refreshAll);
        document.getElementById('btn-ncc-alert-retry').addEventListener('click', refreshAll);

        let searchTimer = null;
        document.getElementById('registry-search-input').addEventListener('input', (e) => {
            clearTimeout(searchTimer);
            searchTimer = setTimeout(() => {
                state.registrySearch = e.target.value || '';
                state.registryPage = 0;
                loadRegistryOnly();
            }, 250);
        });

        document.getElementById('registry-producer-filter').addEventListener('change', (e) => {
            state.registryProducer = e.target.value || '';
            state.registryPage = 0;
            loadRegistryOnly();
        });

        document.getElementById('registry-purpose-filter').addEventListener('change', (e) => {
            state.registryPurpose = e.target.value || '';
            state.registryPage = 0;
            loadRegistryOnly();
        });

        document.getElementById('registry-sort-select').addEventListener('change', (e) => {
            const parts = String(e.target.value || 'type:asc').split(':');
            state.registrySortBy = parts[0] || 'type';
            state.registrySortDir = parts[1] || 'asc';
            state.registryPage = 0;
            loadRegistryOnly();
        });

        document.getElementById('btn-registry-prev').addEventListener('click', () => {
            if (state.registryPage > 0) {
                state.registryPage--;
                loadRegistryOnly();
            }
        });

        document.getElementById('btn-registry-next').addEventListener('click', () => {
            if (state.registryPage + 1 < state.registryTotalPages) {
                state.registryPage++;
                loadRegistryOnly();
            }
        });

        document.getElementById('failure-source-filter').addEventListener('change', (e) => {
            state.failureSource = e.target.value || 'ALL';
            loadFailuresOnly();
        });

        // Module 24: Background Job Event Listeners
        const sweepBtn = document.getElementById('btn-trigger-job-sweep');
        if (sweepBtn) {
            sweepBtn.addEventListener('click', async () => {
                sweepBtn.disabled = true;
                try {
                    await NotificationControlCenterApi.triggerJobSweep();
                    await loadBackgroundJobs();
                } catch (e) {
                    showAlert('Sweep Failed', e.message);
                } finally {
                    sweepBtn.disabled = false;
                }
            });
        }

        const recoveryBtn = document.getElementById('btn-trigger-job-recovery');
        if (recoveryBtn) {
            recoveryBtn.addEventListener('click', async () => {
                recoveryBtn.disabled = true;
                try {
                    await NotificationControlCenterApi.triggerJobRecovery();
                    await loadBackgroundJobs();
                } catch (e) {
                    showAlert('Recovery Failed', e.message);
                } finally {
                    recoveryBtn.disabled = false;
                }
            });
        }

        const jobStatusFilter = document.getElementById('job-status-filter');
        if (jobStatusFilter) {
            jobStatusFilter.addEventListener('change', () => loadBackgroundJobs());
        }

        const jobTypeFilter = document.getElementById('job-type-filter');
        if (jobTypeFilter) {
            jobTypeFilter.addEventListener('change', () => loadBackgroundJobs());
        }

        const jobSearchInput = document.getElementById('job-search-input');
        if (jobSearchInput) {
            let jobTimer = null;
            jobSearchInput.addEventListener('input', () => {
                clearTimeout(jobTimer);
                jobTimer = setTimeout(() => loadBackgroundJobs(), 250);
            });
        }

        document.getElementById('btn-ncc-modal-close').addEventListener('click', closeFailureModal);
        document.addEventListener('keydown', (e) => {
            if (e.key === 'Escape') closeFailureModal();
        });
    }

    async function loadBackgroundJobs() {
        const tbody = document.getElementById('ncc-jobs-tbody');
        if (!tbody) return;

        try {
            const stats = await NotificationControlCenterApi.fetchJobStats();
            if (stats) {
                const elScheduled = document.getElementById('job-stat-scheduled');
                if (elScheduled) elScheduled.textContent = stats.scheduled || 0;
                const elRunning = document.getElementById('job-stat-running');
                if (elRunning) elRunning.textContent = stats.running || 0;
                const elRetry = document.getElementById('job-stat-retry-wait');
                if (elRetry) elRetry.textContent = stats.retryWait || 0;
                const elCompleted = document.getElementById('job-stat-completed');
                if (elCompleted) elCompleted.textContent = stats.completed || 0;
                const elFailed = document.getElementById('job-stat-failed');
                if (elFailed) elFailed.textContent = stats.failed || 0;
                const elCancelled = document.getElementById('job-stat-cancelled');
                if (elCancelled) elCancelled.textContent = stats.cancelled || 0;
                const elStale = document.getElementById('job-stat-stale');
                if (elStale) elStale.textContent = stats.staleRecovered || 0;
                const elEscalated = document.getElementById('job-stat-escalated');
                if (elEscalated) elEscalated.textContent = stats.escalated || 0;
            }

            const status = document.getElementById('job-status-filter')?.value || '';
            const jobType = document.getElementById('job-type-filter')?.value || '';
            const search = document.getElementById('job-search-input')?.value || '';

            const jobsPage = await NotificationControlCenterApi.fetchJobs({
                status, jobType, search, page: 0, size: 20
            });

            const jobs = (jobsPage && (jobsPage.items || jobsPage.content)) || [];
            if (jobs.length === 0) {
                tbody.innerHTML = '<tr><td colspan="8" class="ncc-empty-cell">No scheduled background jobs found matching criteria.</td></tr>';
                return;
            }

            tbody.innerHTML = jobs.map(j => {
                const isActionable = j.status === 'SCHEDULED' || j.status === 'RETRY_WAIT' || j.status === 'RUNNING';
                const isRetryable = j.status === 'FAILED' || j.status === 'EXPIRED';
                return `
                    <tr>
                        <td style="font-family:monospace; font-weight:600;">${escapeHtml(j.jobKey)}</td>
                        <td><span class="ncc-tag">${escapeHtml(j.jobType)}</span></td>
                        <td>${escapeHtml(j.maskedRecipientEmail || ('User #' + j.recipientId))}</td>
                        <td>${formatTimestamp(j.scheduledTime)}</td>
                        <td><span class="ncc-tag ${j.status === 'COMPLETED' ? 'operational' : j.status === 'FAILED' ? 'unsupported' : 'simulated'}">${escapeHtml(j.status)}</span></td>
                        <td>${j.attemptCount}/${j.maxAttempts}</td>
                        <td style="font-size:11px;">Token: ${j.fencingToken}${j.leaseOwner ? '<br>Lease: ' + escapeHtml(j.leaseOwner) : ''}</td>
                        <td>
                            ${isActionable ? `<button type="button" class="ncc-btn-sm btn-cancel-job" data-id="${j.id}" style="color:#dc2626;">Cancel</button>` : ''}
                            ${isRetryable ? `<button type="button" class="ncc-btn-sm btn-retry-job" data-id="${j.id}" style="color:#0284c7;">Retry</button>` : ''}
                        </td>
                    </tr>
                `;
            }).join('');

            tbody.querySelectorAll('.btn-cancel-job').forEach(b => {
                b.addEventListener('click', async () => {
                    const id = b.getAttribute('data-id');
                    if (confirm('Cancel this scheduled job?')) {
                        await NotificationControlCenterApi.cancelJob(id, 'Cancelled via UI');
                        loadBackgroundJobs();
                    }
                });
            });

            tbody.querySelectorAll('.btn-retry-job').forEach(b => {
                b.addEventListener('click', async () => {
                    const id = b.getAttribute('data-id');
                    await NotificationControlCenterApi.retryJob(id);
                    loadBackgroundJobs();
                });
            });

        } catch (e) {
            tbody.innerHTML = `<tr><td colspan="8" class="ncc-empty-cell" style="color:#dc2626;">Failed to load background jobs: ${escapeHtml(e.message)}</td></tr>`;
        }
    }

        document.getElementById('btn-ncc-modal-close').addEventListener('click', closeFailureModal);
        document.addEventListener('keydown', (e) => {
            if (e.key === 'Escape') closeFailureModal();
        });
    }

    document.addEventListener('DOMContentLoaded', () => {
        if (window.SuperAdminSidebar && typeof window.SuperAdminSidebar.render === 'function') {
            window.SuperAdminSidebar.render();
        }
        bindEvents();
        refreshAll();
    });
})();

