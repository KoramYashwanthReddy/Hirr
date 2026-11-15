// HirrApp Module 95: Automation Monitoring, Execution History & Failure Investigation UI Logic

document.addEventListener('DOMContentLoaded', () => {
    const currentUserRole = window.currentUserRole || 'ROLE_SUPPORT_ADMIN';
    const isAuditor = currentUserRole === 'ROLE_SUPPORT_AUDITOR' || currentUserRole === 'ROLE_SUPPORT_QUALITY_AUDITOR';

    const roleBadge = document.getElementById('userRoleBadge');
    if (roleBadge) {
        roleBadge.textContent = `ROLE: ${currentUserRole}`;
        if (isAuditor) {
            roleBadge.className = 'badge badge-retrying';
            roleBadge.title = 'Auditor Zero-Mutation Guard Active (Read-Only)';
            const openInvBtn = document.getElementById('btnOpenCreateInvModal');
            if (openInvBtn) openInvBtn.style.display = 'none';
        }
    }

    // Tab Navigation
    const tabButtons = document.querySelectorAll('.tab-btn');
    const tabPanes = document.querySelectorAll('.tab-pane');

    tabButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            const tabName = btn.dataset.tab;
            tabButtons.forEach(b => b.classList.remove('active'));
            tabPanes.forEach(p => {
                p.classList.remove('active');
                p.style.display = 'none';
            });

            btn.classList.add('active');
            const targetPane = document.getElementById(`tab-${tabName}`);
            if (targetPane) {
                targetPane.classList.add('active');
                targetPane.style.display = 'block';
            }

            if (tabName === 'investigations') loadInvestigations();
            if (tabName === 'health') loadHealthOverview();
        });
    });

    // Refresh button
    const btnRefresh = document.getElementById('btnRefresh');
    if (btnRefresh) {
        btnRefresh.addEventListener('click', () => {
            loadDashboard();
            loadExecutions();
            loadInvestigations();
            loadHealthOverview();
        });
    }

    // Modal helpers
    const closeModals = () => {
        document.querySelectorAll('.modal-overlay').forEach(m => m.style.display = 'none');
    };

    document.querySelectorAll('.close-modal').forEach(btn => {
        btn.addEventListener('click', closeModals);
    });

    // Open Create Investigation Modal
    const btnOpenCreateInv = document.getElementById('btnOpenCreateInvModal');
    if (btnOpenCreateInv && !isAuditor) {
        btnOpenCreateInv.addEventListener('click', () => {
            document.getElementById('modalCreateInvestigation').style.display = 'flex';
        });
    }

    // Handle Create Investigation Form Submit
    const formCreateInv = document.getElementById('formCreateInvestigation');
    if (formCreateInv) {
        formCreateInv.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (isAuditor) {
                alert('Auditor Zero-Mutation Guard: Write actions are blocked for auditors.');
                return;
            }

            const data = {
                sourceModule: document.getElementById('invSourceModule').value,
                sourceRecordId: document.getElementById('invSourceRecordId').value.trim(),
                correlationId: document.getElementById('invCorrelationId').value.trim() || null,
                severity: document.getElementById('invSeverity').value,
                failureCategory: document.getElementById('invFailureCategory').value,
                observedSymptoms: document.getElementById('invObservedSymptoms').value.trim() || null,
                suspectedCause: document.getElementById('invSuspectedCause').value.trim() || null
            };

            try {
                const created = await AutomationMonitoringApi.createInvestigation(data);
                closeModals();
                formCreateInv.reset();
                showToast(`Investigation ${created.investigationId} created`, 'success');
                loadDashboard();
                loadInvestigations();
            } catch (err) {
                alert('Failed to create investigation: ' + err.message);
            }
        });
    }

    // Handle Add Note Form Submit
    let activeInvestigationId = null;
    const formAddNote = document.getElementById('formAddNote');
    if (formAddNote) {
        formAddNote.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (isAuditor) {
                alert('Auditor Zero-Mutation Guard: Write actions are blocked for auditors.');
                return;
            }
            if (!activeInvestigationId) return;

            const content = document.getElementById('noteContentInput').value.trim();
            const noteType = document.getElementById('noteTypeSelect').value;

            try {
                await AutomationMonitoringApi.addNote(activeInvestigationId, { content, noteType });
                document.getElementById('noteContentInput').value = '';
                showToast('Note appended', 'success');
                viewInvestigationDetails(activeInvestigationId);
            } catch (err) {
                alert('Failed to add note: ' + err.message);
            }
        });
    }

    // Timeline Button
    const btnLoadTimeline = document.getElementById('btnLoadTimeline');
    if (btnLoadTimeline) {
        btnLoadTimeline.addEventListener('click', () => {
            const corrId = document.getElementById('timelineCorrelationInput').value.trim();
            if (!corrId) {
                alert('Please enter a correlation ID');
                return;
            }
            loadTimeline(corrId);
        });
    }

    // Load Dashboard Metrics
    async function loadDashboard() {
        try {
            const metrics = await AutomationMonitoringApi.getDashboard();
            document.getElementById('metricTotalExecutions').textContent = metrics.totalExecutions || 0;
            document.getElementById('metricSuccessful').textContent = metrics.successfulExecutions || 0;
            document.getElementById('metricFailed').textContent = (metrics.failedExecutions || 0) + (metrics.deadLetteredExecutions || 0);
            document.getElementById('metricDeadLettered').textContent = metrics.deadLetteredExecutions || 0;
            document.getElementById('metricFailureRate').textContent = `${metrics.failureRatePercent || 0}%`;
            document.getElementById('metricActiveInvestigations').textContent = metrics.activeInvestigationsCount || 0;
            document.getElementById('metricMedianDuration').textContent = `${metrics.medianDurationMs || 0}ms`;
        } catch (err) {
            console.error('Failed to load dashboard metrics', err);
        }
    }

    // Load Unified Executions
    async function loadExecutions() {
        const tbody = document.getElementById('executionsTableBody');
        const source = document.getElementById('filterSource').value;
        const status = document.getElementById('filterStatus').value;
        const category = document.getElementById('filterCategory').value;
        const correlationId = document.getElementById('filterCorrelationId').value.trim();

        try {
            const list = await AutomationMonitoringApi.getExecutions({
                source,
                status,
                failureCategory: category,
                correlationId
            });

            if (!list || list.length === 0) {
                tbody.innerHTML = '<tr><td colspan="9" style="text-align:center; padding: 24px;">No executions found matching criteria.</td></tr>';
                return;
            }

            tbody.innerHTML = list.map(item => {
                const normBadge = `<span class="badge badge-${item.normalizedStatus.toLowerCase()}">${item.normalizedStatus}</span>`;
                const duration = item.durationMs !== null && item.durationMs !== undefined ? `${item.durationMs}ms` : '-';
                const attempts = `${item.attemptCount || 1}/${item.maxAttempts || 1}`;
                const failCat = item.failureCategory && item.failureCategory !== 'NONE'
                    ? `<span class="badge badge-failed">${item.failureCategory}</span>`
                    : '<span style="color:var(--text-muted);">-</span>';

                const investigateBtn = isAuditor ? '' : `
                    <button class="btn btn-sm btn-secondary" onclick="openInvestigateModalFor('${item.sourceModule}','${item.sourceRecordId}','${item.correlationId || ''}','${item.failureCategory || ''}')">Investigate</button>
                `;

                const timelineBtn = item.correlationId ? `
                    <button class="btn btn-sm btn-secondary" onclick="switchAndLoadTimeline('${item.correlationId}')">Timeline</button>
                ` : '';

                const recoverBtn = item.recoverySupported && !isAuditor ? `
                    <button class="btn btn-sm btn-danger" onclick="promptRecovery('${item.sourceModule}','${item.sourceRecordId}','${item.availableRecoveryAction}','${item.correlationId || ''}')">Recover</button>
                ` : '';

                return `
                    <tr>
                        <td><strong>${item.sourceModule}</strong></td>
                        <td class="mono"><strong>${item.sourceRecordId}</strong></td>
                        <td>${item.executionType}</td>
                        <td>${normBadge}</td>
                        <td>${attempts}</td>
                        <td>${duration}</td>
                        <td>${failCat}</td>
                        <td class="mono" style="font-size:11px; max-width:180px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;" title="${item.correlationId || ''}">${item.correlationId || '-'}</td>
                        <td>
                            <div style="display:flex; gap:4px;">
                                ${investigateBtn}
                                ${timelineBtn}
                                ${recoverBtn}
                            </div>
                        </td>
                    </tr>
                `;
            }).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="9" style="text-align:center; color:var(--danger); padding:24px;">Error loading executions: ${err.message}</td></tr>`;
        }
    }

    // Load Investigations
    async function loadInvestigations() {
        const tbody = document.getElementById('investigationsTableBody');
        const status = document.getElementById('filterInvStatus').value;

        try {
            const res = await AutomationMonitoringApi.getInvestigations({ status });
            const list = res.content || res || [];

            if (list.length === 0) {
                tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; padding: 24px;">No investigations recorded.</td></tr>';
                return;
            }

            tbody.innerHTML = list.map(inv => {
                const statusBadge = `<span class="badge badge-${inv.status.toLowerCase()}">${inv.status}</span>`;
                const sevBadge = `<span class="badge badge-${inv.severity.toLowerCase()}">${inv.severity}</span>`;
                const dateStr = inv.createdAt ? new Date(inv.createdAt).toLocaleString() : '-';

                const actions = `
                    <button class="btn btn-sm btn-secondary" onclick="viewInvestigationDetails('${inv.investigationId}')">Details</button>
                    ${!isAuditor && inv.status !== 'RESOLVED' && inv.status !== 'CLOSED' ? `
                        <button class="btn btn-sm btn-warning" onclick="promptResolve('${inv.investigationId}')">Resolve</button>
                    ` : ''}
                    ${!isAuditor && (inv.status === 'RESOLVED' || inv.status === 'CLOSED') ? `
                        <button class="btn btn-sm btn-secondary" onclick="reopenInvestigation('${inv.investigationId}')">Reopen</button>
                    ` : ''}
                `;

                return `
                    <tr>
                        <td class="mono"><strong>${inv.investigationId}</strong></td>
                        <td>
                            <div>${inv.sourceModule}</div>
                            <div class="mono" style="font-size:11px; color:var(--text-secondary);">${inv.sourceRecordId}</div>
                        </td>
                        <td>${sevBadge}</td>
                        <td><span class="badge badge-failed">${inv.failureCategory}</span></td>
                        <td>${statusBadge}</td>
                        <td>${inv.assignedInvestigator || '<span style="color:var(--text-muted);">Unassigned</span>'}</td>
                        <td style="font-size:12px;">${dateStr}</td>
                        <td>${actions}</td>
                    </tr>
                `;
            }).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; color:var(--danger); padding:24px;">Error loading investigations: ${err.message}</td></tr>`;
        }
    }

    // Load Timeline
    async function loadTimeline(correlationId, recordId = null) {
        const container = document.getElementById('timelineContainer');
        container.innerHTML = '<div style="color:var(--text-secondary);">Reconstructing timeline across Phase 19 modules...</div>';

        try {
            const events = await AutomationMonitoringApi.getTimeline({ correlationId, recordId });
            if (!events || events.length === 0) {
                container.innerHTML = `<div style="color:var(--text-muted); padding:16px;">No timeline events found for correlation ID <code>${correlationId}</code>.</div>`;
                return;
            }

            container.innerHTML = `
                <div style="margin-bottom:12px;"><strong>Correlation Group:</strong> <code>${correlationId}</code> (${events.length} verified events)</div>
                <div class="timeline">
                    ${events.map(ev => {
                        const ts = ev.timestamp ? new Date(ev.timestamp).toLocaleTimeString() : '';
                        const outcomeClass = (ev.outcome || '').toLowerCase();
                        return `
                            <div class="timeline-item ${outcomeClass}">
                                <div class="timeline-marker"></div>
                                <div class="timeline-content">
                                    <div class="timeline-header">
                                        <strong>${ev.eventCategory} (${ev.sourceModule})</strong>
                                        <span class="mono" style="color:var(--text-secondary);">${ts}</span>
                                    </div>
                                    <div style="font-size:13px; margin: 4px 0;">${escapeHtml(ev.safeSummary)}</div>
                                    <div style="font-size:11px; color:var(--text-muted);">Record: <code class="mono">${ev.sourceRecordReference}</code> | Outcome: <strong>${ev.outcome}</strong></div>
                                </div>
                            </div>
                        `;
                    }).join('')}
                </div>
            `;
        } catch (err) {
            container.innerHTML = `<div style="color:var(--danger);">Failed to load timeline: ${err.message}</div>`;
        }
    }

    // Load Health Overview
    async function loadHealthOverview() {
        const sourcesContainer = document.getElementById('sourcesHealthList');
        const distContainer = document.getElementById('failureDistributionList');

        try {
            const metrics = await AutomationMonitoringApi.getDashboard();

            // Source Availability
            const avail = metrics.sourceAvailability || {};
            sourcesContainer.innerHTML = Object.keys(avail).map(src => `
                <div style="display:flex; justify-content:space-between; align-items:center; background:var(--bg-primary); padding:12px; border-radius:6px; margin-bottom:8px; border:1px solid var(--border);">
                    <div>
                        <strong>${src}</strong>
                        <div style="font-size:11px; color:var(--text-muted);">${(metrics.executionsBySource || {})[src] || 0} executions recorded</div>
                    </div>
                    <span class="badge badge-succeeded">ONLINE &amp; RESPONSIVE</span>
                </div>
            `).join('');

            // Failure Distribution
            const dist = metrics.mostCommonFailures || {};
            const distEntries = Object.entries(dist);
            if (distEntries.length === 0) {
                distContainer.innerHTML = '<div style="color:var(--text-muted); padding:12px;">No failures recorded in current window.</div>';
            } else {
                distContainer.innerHTML = distEntries.map(([cat, count]) => `
                    <div style="display:flex; justify-content:space-between; align-items:center; background:var(--bg-primary); padding:10px 14px; border-radius:6px; margin-bottom:8px; border:1px solid var(--border);">
                        <strong>${cat}</strong>
                        <span class="badge badge-failed">${count} failures</span>
                    </div>
                `).join('');
            }
        } catch (err) {
            console.error('Failed to load health metrics', err);
        }
    }

    // Global action helpers attached to window
    window.openInvestigateModalFor = (source, recordId, correlationId, failureCategory) => {
        document.getElementById('invSourceModule').value = source;
        document.getElementById('invSourceRecordId').value = recordId;
        document.getElementById('invCorrelationId').value = correlationId || '';
        if (failureCategory && failureCategory !== 'NONE') {
            document.getElementById('invFailureCategory').value = failureCategory;
        }
        document.getElementById('modalCreateInvestigation').style.display = 'flex';
    };

    window.switchAndLoadTimeline = (correlationId) => {
        document.querySelectorAll('.tab-btn').forEach(b => b.classList.remove('active'));
        document.querySelectorAll('.tab-pane').forEach(p => { p.classList.remove('active'); p.style.display = 'none'; });

        const timelineTabBtn = document.querySelector('.tab-btn[data-tab="timeline"]');
        const timelinePane = document.getElementById('tab-timeline');
        if (timelineTabBtn && timelinePane) {
            timelineTabBtn.classList.add('active');
            timelinePane.classList.add('active');
            timelinePane.style.display = 'block';
            document.getElementById('timelineCorrelationInput').value = correlationId;
            loadTimeline(correlationId);
        }
    };

    window.viewInvestigationDetails = async (investigationId) => {
        activeInvestigationId = investigationId;
        try {
            const inv = await AutomationMonitoringApi.getInvestigationById(investigationId);
            document.getElementById('detailInvTitle').textContent = `Investigation: ${inv.investigationId}`;
            document.getElementById('detailInvBody').innerHTML = `
                <div style="display:grid; grid-template-columns: 1fr 1fr; gap: 12px; margin-bottom: 12px;">
                    <div><strong>Source:</strong> ${inv.sourceModule} (<code>${inv.sourceRecordId}</code>)</div>
                    <div><strong>Status:</strong> <span class="badge badge-${inv.status.toLowerCase()}">${inv.status}</span></div>
                    <div><strong>Severity:</strong> <span class="badge badge-${inv.severity.toLowerCase()}">${inv.severity}</span></div>
                    <div><strong>Category:</strong> ${inv.failureCategory}</div>
                    <div><strong>Correlation ID:</strong> <code>${inv.correlationId || 'N/A'}</code></div>
                    <div><strong>Opened By:</strong> ${inv.openedBy}</div>
                </div>
                ${inv.observedSymptoms ? `<div style="margin-top:8px;"><strong>Symptoms:</strong> ${escapeHtml(inv.observedSymptoms)}</div>` : ''}
                ${inv.suspectedCause ? `<div style="margin-top:6px;"><strong>Suspected Cause:</strong> ${escapeHtml(inv.suspectedCause)}</div>` : ''}
                ${inv.confirmedRootCause ? `<div style="margin-top:6px; color:var(--warning);"><strong>Confirmed Root Cause:</strong> ${escapeHtml(inv.confirmedRootCause)}</div>` : ''}
                ${inv.resolutionSummary ? `<div style="margin-top:6px; color:var(--success);"><strong>Resolution:</strong> ${escapeHtml(inv.resolutionSummary)}</div>` : ''}
            `;

            const notesList = document.getElementById('detailNotesList');
            if (!inv.notes || inv.notes.length === 0) {
                notesList.innerHTML = '<div style="color:var(--text-muted); font-size:12px;">No investigation notes attached yet.</div>';
            } else {
                notesList.innerHTML = inv.notes.map(n => `
                    <div style="background:var(--bg-primary); border:1px solid var(--border); padding:8px 12px; border-radius:6px; margin-bottom:8px;">
                        <div style="display:flex; justify-content:space-between; font-size:11px; color:var(--text-secondary);">
                            <strong>${n.author} (${n.noteType})</strong>
                            <span>${new Date(n.createdAt).toLocaleTimeString()}</span>
                        </div>
                        <div style="font-size:13px; margin-top:4px;">${escapeHtml(n.content)}</div>
                    </div>
                `).join('');
            }

            document.getElementById('modalInvestigationDetails').style.display = 'flex';
        } catch (err) {
            alert('Failed to load investigation details: ' + err.message);
        }
    };

    window.promptResolve = async (investigationId) => {
        if (isAuditor) {
            alert('Auditor Zero-Mutation Guard: Write actions are blocked for auditors.');
            return;
        }
        const resolutionSummary = prompt('Enter resolution summary / root-cause remediation:');
        if (!resolutionSummary) return;

        try {
            await AutomationMonitoringApi.resolveInvestigation(investigationId, { resolutionSummary });
            showToast(`Investigation ${investigationId} resolved`, 'success');
            loadDashboard();
            loadInvestigations();
            closeModals();
        } catch (err) {
            alert('Failed to resolve investigation: ' + err.message);
        }
    };

    window.reopenInvestigation = async (investigationId) => {
        if (isAuditor) {
            alert('Auditor Zero-Mutation Guard: Write actions are blocked for auditors.');
            return;
        }
        const reason = prompt('Enter reason for reopening investigation:', 'Recurrence detected');
        if (!reason) return;

        try {
            await AutomationMonitoringApi.reopenInvestigation(investigationId, reason);
            showToast(`Investigation ${investigationId} reopened`, 'warning');
            loadDashboard();
            loadInvestigations();
            closeModals();
        } catch (err) {
            alert('Failed to reopen investigation: ' + err.message);
        }
    };

    // Delegated Recovery Trigger
    let recoveryPayload = null;
    window.promptRecovery = (sourceModule, sourceRecordId, recoveryAction, correlationId) => {
        recoveryPayload = { sourceModule, sourceRecordId, recoveryAction, correlationId };
        document.getElementById('recoveryDetailsBox').textContent =
            `Module: ${sourceModule}\nRecord ID: ${sourceRecordId}\nAction: ${recoveryAction}\nCorrelation ID: ${correlationId || 'None'}`;
        document.getElementById('recoveryReasonInput').value = '';
        document.getElementById('modalRecoveryConfirm').style.display = 'flex';
    };

    const btnConfirmRecovery = document.getElementById('btnConfirmExecuteRecovery');
    if (btnConfirmRecovery) {
        btnConfirmRecovery.addEventListener('click', async () => {
            if (isAuditor) {
                alert('Auditor Zero-Mutation Guard: Write actions are blocked for auditors.');
                return;
            }
            if (!recoveryPayload) return;

            const reason = document.getElementById('recoveryReasonInput').value.trim() || 'Manual delegated recovery from monitoring dashboard';
            try {
                const res = await AutomationMonitoringApi.executeRecovery({
                    ...recoveryPayload,
                    reason
                });
                closeModals();
                showToast(`Recovery outcome: ${res.message}`, res.success ? 'success' : 'danger');
                loadDashboard();
                loadExecutions();
            } catch (err) {
                alert('Recovery execution failed: ' + err.message);
            }
        });
    }

    // Filter change listeners
    ['filterSource', 'filterStatus', 'filterCategory'].forEach(id => {
        const el = document.getElementById(id);
        if (el) el.addEventListener('change', loadExecutions);
    });
    const corrFilter = document.getElementById('filterCorrelationId');
    if (corrFilter) corrFilter.addEventListener('keyup', (e) => { if (e.key === 'Enter') loadExecutions(); });
    const invStatusFilter = document.getElementById('filterInvStatus');
    if (invStatusFilter) invStatusFilter.addEventListener('change', loadInvestigations);

    function escapeHtml(str) {
        if (!str) return '';
        return str.replace(/[&<>'"]/g, tag => ({
            '&': '&amp;',
            '<': '&lt;',
            '>': '&gt;',
            "'": '&#39;',
            '"': '&quot;'
        }[tag] || tag));
    }

    function showToast(msg, type = 'info') {
        const toast = document.createElement('div');
        toast.className = 'alert-toast';
        toast.style.background = type === 'success' ? 'var(--success)' : (type === 'danger' ? 'var(--danger)' : 'var(--accent)');
        toast.textContent = msg;
        document.body.appendChild(toast);
        setTimeout(() => toast.remove(), 4000);
    }

    // Initial load
    loadDashboard();
    loadExecutions();
});

