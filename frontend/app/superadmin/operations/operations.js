/**
 * HirrApp Super Admin - Operations & Governance UI Controller (Module 35)
 */
document.addEventListener('DOMContentLoaded', () => {
    if (window.SuperAdminSidebar) {
        window.SuperAdminSidebar.render();
    }

    const state = {
        activeTab: 'tabOverview',
        selectedIncident: null,
        autoRefresh: true,
        refreshTimer: null
    };

    // DOM Elements
    const healthBadge = document.getElementById('healthBadge');
    const healthText = document.getElementById('healthText');
    const metricOpenIncidents = document.getElementById('metricOpenIncidents');
    const metricCritIncidents = document.getElementById('metricCritIncidents');
    const metricPendingApprovals = document.getElementById('metricPendingApprovals');
    const metricAuditCount = document.getElementById('metricAuditCount');
    const metricKillSwitch = document.getElementById('metricKillSwitch');
    const metricMaintMode = document.getElementById('metricMaintMode');

    const incidentsTableBody = document.querySelector('#incidentsTable tbody');
    const configsTableBody = document.querySelector('#configsTable tbody');
    const privRolesContainer = document.getElementById('privRolesContainer');

    // Modals
    const declareIncidentModal = document.getElementById('declareIncidentModal');
    const incidentDetailModal = document.getElementById('incidentDetailModal');
    const proposeConfigModal = document.getElementById('proposeConfigModal');
    const emergencyModal = document.getElementById('emergencyModal');

    // Tab Navigation
    document.querySelectorAll('.tab-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            document.querySelectorAll('.tab-btn').forEach(b => b.classList.remove('active'));
            document.querySelectorAll('.tab-content').forEach(c => c.classList.remove('active'));

            btn.classList.add('active');
            state.activeTab = btn.dataset.tab;
            const contentEl = document.getElementById(state.activeTab);
            if (contentEl) contentEl.classList.add('active');

            if (state.activeTab === 'tabIncidents') loadIncidents();
            if (state.activeTab === 'tabConfigs') loadConfigurations();
            if (state.activeTab === 'tabPrivileged') loadPrivilegedAccess();
        });
    });

    // Auto Refresh toggle
    const btnAutoRefresh = document.getElementById('btnAutoRefresh');
    if (btnAutoRefresh) {
        btnAutoRefresh.addEventListener('click', () => {
            state.autoRefresh = !state.autoRefresh;
            btnAutoRefresh.textContent = state.autoRefresh ? 'Auto-Refresh: ON (10s)' : 'Auto-Refresh: PAUSED';
            btnAutoRefresh.className = state.autoRefresh ? 'btn btn-primary' : 'btn btn-outline';
        });
    }

    const btnRefreshNow = document.getElementById('btnRefreshNow');
    if (btnRefreshNow) {
        btnRefreshNow.addEventListener('click', refreshDashboard);
    }

    // Modal Triggers
    document.getElementById('btnOpenDeclareIncident').addEventListener('click', () => {
        declareIncidentModal.classList.add('active');
    });

    document.getElementById('btnOpenProposeConfig').addEventListener('click', () => {
        proposeConfigModal.classList.add('active');
    });

    document.getElementById('btnOpenEmergencyControls').addEventListener('click', () => {
        emergencyModal.classList.add('active');
    });

    document.querySelectorAll('.modal-close').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.target.closest('.modal-overlay').classList.remove('active');
        });
    });

    // Forms
    const formDeclareIncident = document.getElementById('formDeclareIncident');
    if (formDeclareIncident) {
        formDeclareIncident.addEventListener('submit', async (e) => {
            e.preventDefault();
            const payload = {
                title: document.getElementById('incTitle').value,
                description: document.getElementById('incDesc').value,
                category: document.getElementById('incCategory').value,
                severity: document.getElementById('incSeverity').value,
                affectedService: document.getElementById('incService').value,
                assignedTo: document.getElementById('incAssignedTo').value
            };
            try {
                await window.OperationsApi.createIncident(payload);
                declareIncidentModal.classList.remove('active');
                formDeclareIncident.reset();
                loadIncidents();
                loadSummary();
            } catch (err) {
                alert('Failed to declare incident: ' + err.message);
            }
        });
    }

    const formProposeConfig = document.getElementById('formProposeConfig');
    if (formProposeConfig) {
        formProposeConfig.addEventListener('submit', async (e) => {
            e.preventDefault();
            const payload = {
                configKey: document.getElementById('cfgKey').value,
                category: document.getElementById('cfgCategory').value,
                proposedValue: document.getElementById('cfgValue').value,
                justification: document.getElementById('cfgJustification').value
            };
            try {
                await window.OperationsApi.proposeConfiguration(payload);
                proposeConfigModal.classList.remove('active');
                formProposeConfig.reset();
                loadConfigurations();
                loadSummary();
            } catch (err) {
                alert('Failed to propose configuration: ' + err.message);
            }
        });
    }

    const formEmergency = document.getElementById('formEmergency');
    if (formEmergency) {
        formEmergency.addEventListener('submit', async (e) => {
            e.preventDefault();
            const controlType = document.getElementById('emControlType').value;
            const active = document.getElementById('emActive').value === 'true';
            const reason = document.getElementById('emReason').value;
            try {
                await window.OperationsApi.toggleEmergencyControl(controlType, active, reason);
                emergencyModal.classList.remove('active');
                formEmergency.reset();
                loadSummary();
            } catch (err) {
                alert('Failed to toggle emergency control: ' + err.message);
            }
        });
    }

    // Incident Filtering
    const btnFilterIncidents = document.getElementById('btnFilterIncidents');
    if (btnFilterIncidents) {
        btnFilterIncidents.addEventListener('click', loadIncidents);
    }

    // Config Filtering
    const btnFilterConfigs = document.getElementById('btnFilterConfigs');
    if (btnFilterConfigs) {
        btnFilterConfigs.addEventListener('click', loadConfigurations);
    }

    // Add Timeline Note
    const btnAddTimelineNote = document.getElementById('btnAddTimelineNote');
    if (btnAddTimelineNote) {
        btnAddTimelineNote.addEventListener('click', async () => {
            if (!state.selectedIncident) return;
            const action = document.getElementById('timelineActionSelect').value;
            const note = document.getElementById('timelineNoteInput').value;
            if (!note.trim()) return;

            try {
                await window.OperationsApi.addIncidentTimelineNote(state.selectedIncident.incidentId, action, note);
                document.getElementById('timelineNoteInput').value = '';
                openIncidentDetail(state.selectedIncident.incidentId);
            } catch (err) {
                alert('Failed to append note: ' + err.message);
            }
        });
    }

    // Update Status
    const btnUpdateIncidentStatus = document.getElementById('btnUpdateIncidentStatus');
    if (btnUpdateIncidentStatus) {
        btnUpdateIncidentStatus.addEventListener('click', async () => {
            if (!state.selectedIncident) return;
            const targetStatus = document.getElementById('detailStatusSelect').value;
            const note = document.getElementById('detailStatusNote').value;
            const rootCause = document.getElementById('detailRootCause').value;
            const resolution = document.getElementById('detailResolution').value;

            try {
                await window.OperationsApi.updateIncidentStatus(state.selectedIncident.incidentId, targetStatus, note, rootCause, resolution);
                openIncidentDetail(state.selectedIncident.incidentId);
                loadIncidents();
                loadSummary();
            } catch (err) {
                alert('Failed to transition status: ' + err.message);
            }
        });
    }

    // API Loading Functions
    async function loadSummary() {
        try {
            const res = await window.OperationsApi.fetchSummary();
            if (res && res.data) {
                const s = res.data;
                const status = s.systemStatus || 'HEALTHY';
                if (healthBadge) {
                    healthBadge.className = 'status-dot ' + (status === 'HEALTHY' || status === 'UP' ? '' : (status === 'DEGRADED' ? 'degraded' : 'critical'));
                }
                if (healthText) {
                    healthText.innerHTML = `<strong>System Operations:</strong> ${status} | Incidents: <strong>${s.totalIncidentsCount}</strong> | Pending Approvals: <strong>${s.pendingConfigurationApprovals}</strong> | Kill Switch: <strong>${s.globalKillSwitchActive ? 'ENGAGED' : 'DISENGAGED'}</strong>`;
                }

                if (metricOpenIncidents) metricOpenIncidents.textContent = s.openIncidentsCount;
                if (metricCritIncidents) {
                    metricCritIncidents.textContent = s.criticalIncidentsCount;
                    metricCritIncidents.style.color = s.criticalIncidentsCount > 0 ? '#ef4444' : '#10b981';
                }
                if (metricPendingApprovals) metricPendingApprovals.textContent = s.pendingConfigurationApprovals;
                if (metricAuditCount) metricAuditCount.textContent = s.recentAuditEventsCount.toLocaleString();
                if (metricKillSwitch) {
                    metricKillSwitch.textContent = s.globalKillSwitchActive ? 'ACTIVE' : 'SAFE';
                    metricKillSwitch.style.color = s.globalKillSwitchActive ? '#ef4444' : '#10b981';
                }
                if (metricMaintMode) {
                    metricMaintMode.textContent = s.maintenanceModeActive ? 'ACTIVE' : 'OFF';
                    metricMaintMode.style.color = s.maintenanceModeActive ? '#f59e0b' : '#10b981';
                }
            }
        } catch (err) {
            console.error('Failed to load summary:', err);
        }
    }

    async function loadIncidents() {
        if (!incidentsTableBody) return;
        try {
            const status = document.getElementById('filterIncStatus').value;
            const severity = document.getElementById('filterIncSeverity').value;
            const service = document.getElementById('filterIncService').value;

            const params = {};
            if (status) params.status = status;
            if (severity) params.severity = severity;
            if (service) params.service = service;

            const res = await window.OperationsApi.fetchIncidents(params);
            incidentsTableBody.innerHTML = '';

            const list = (res && res.data && res.data.content) ? res.data.content : [];
            if (list.length === 0) {
                incidentsTableBody.innerHTML = '<tr><td colspan="7" style="text-align:center; color: var(--ops-text-muted); padding: 20px;">No incidents matching filter criteria</td></tr>';
                return;
            }

            list.forEach(i => {
                const tr = document.createElement('tr');
                const sevBadge = i.severity === 'SEV_1_CRITICAL' ? 'badge-sev1' : (i.severity === 'SEV_2_HIGH' ? 'badge-sev2' : 'badge-sev3');
                const statBadge = i.status === 'OPEN' ? 'badge-open' : (i.status === 'ACKNOWLEDGED' ? 'badge-ack' : (i.status === 'RESOLVED' ? 'badge-res' : 'badge-clo'));

                tr.innerHTML = `
                    <td><span class="ref-pill">${i.incidentId}</span></td>
                    <td><strong>${escapeHtml(i.title)}</strong></td>
                    <td><span class="badge ${sevBadge}">${i.severity}</span></td>
                    <td><span class="badge ${statBadge}">${i.status}</span></td>
                    <td>${escapeHtml(i.affectedService || 'hyrrapp-monolith')}</td>
                    <td>${escapeHtml(i.assignedTo || 'Unassigned')}</td>
                    <td><button class="btn btn-outline btn-sm btn-inspect-inc" data-id="${i.incidentId}">Manage</button></td>
                `;
                incidentsTableBody.appendChild(tr);
            });

            document.querySelectorAll('.btn-inspect-inc').forEach(b => {
                b.addEventListener('click', () => openIncidentDetail(b.dataset.id));
            });
        } catch (err) {
            console.error('Failed to load incidents:', err);
        }
    }

    async function openIncidentDetail(incidentId) {
        try {
            const res = await window.OperationsApi.fetchIncidentDetails(incidentId);
            if (res && res.data) {
                const d = res.data;
                state.selectedIncident = d;

                document.getElementById('detailIncTitle').textContent = `${d.incidentId}: ${d.title}`;
                document.getElementById('detailIncMeta').innerHTML = `Severity: <strong>${d.severity}</strong> | Status: <strong>${d.status}</strong> | Service: <strong>${d.affectedService || 'N/A'}</strong> | Reporter: <strong>${d.reportedBy}</strong>`;
                document.getElementById('detailIncDesc').textContent = d.description || 'No description provided';
                document.getElementById('detailStatusSelect').value = d.status;
                document.getElementById('detailRootCause').value = d.rootCause || '';
                document.getElementById('detailResolution').value = d.resolutionSummary || '';

                const feed = document.getElementById('detailTimelineFeed');
                feed.innerHTML = '';
                if (d.timeline && d.timeline.length > 0) {
                    d.timeline.forEach(t => {
                        const li = document.createElement('li');
                        li.className = 'timeline-item';
                        li.innerHTML = `
                            <div class="timeline-time">${new Date(t.createdAt).toLocaleTimeString()}</div>
                            <div class="timeline-actor">${escapeHtml(t.actor)}: <span style="color:var(--ops-accent);">${t.action}</span></div>
                            <div class="timeline-note">${escapeHtml(t.note || '')}</div>
                        `;
                        feed.appendChild(li);
                    });
                } else {
                    feed.innerHTML = '<li style="color: var(--ops-text-muted);">No timeline notes recorded yet.</li>';
                }

                incidentDetailModal.classList.add('active');
            }
        } catch (err) {
            alert('Failed to load incident: ' + err.message);
        }
    }

    async function loadConfigurations() {
        if (!configsTableBody) return;
        try {
            const status = document.getElementById('filterCfgStatus').value;
            const category = document.getElementById('filterCfgCategory').value;

            const params = {};
            if (status) params.status = status;
            if (category) params.category = category;

            const res = await window.OperationsApi.fetchConfigurations(params);
            configsTableBody.innerHTML = '';

            const list = (res && res.data && res.data.content) ? res.data.content : [];
            if (list.length === 0) {
                configsTableBody.innerHTML = '<tr><td colspan="7" style="text-align:center; color: var(--ops-text-muted); padding: 20px;">No configuration changes found</td></tr>';
                return;
            }

            list.forEach(c => {
                const tr = document.createElement('tr');
                const statBadge = c.status === 'PUBLISHED' ? 'badge-published' : (c.status === 'PENDING_APPROVAL' ? 'badge-pending' : (c.status === 'DRAFT' ? 'badge-draft' : 'badge-rejected'));

                let actionHtml = '';
                if (c.status === 'DRAFT') {
                    actionHtml = `<button class="btn btn-outline btn-sm btn-submit-cfg" data-ref="${c.changeRef}">Submit</button>`;
                } else if (c.status === 'PENDING_APPROVAL') {
                    actionHtml = `
                        <button class="btn btn-success btn-sm btn-approve-cfg" data-ref="${c.changeRef}">Approve</button>
                        <button class="btn btn-danger btn-sm btn-reject-cfg" data-ref="${c.changeRef}">Reject</button>
                    `;
                } else if (c.status === 'APPROVED') {
                    actionHtml = `<button class="btn btn-primary btn-sm btn-publish-cfg" data-ref="${c.changeRef}">Publish</button>`;
                } else if (c.status === 'PUBLISHED') {
                    actionHtml = `<button class="btn btn-outline btn-sm btn-rollback-cfg" data-ref="${c.changeRef}">Rollback</button>`;
                }

                tr.innerHTML = `
                    <td><span class="ref-pill">${c.changeRef}</span></td>
                    <td><code>${escapeHtml(c.configKey)}</code> (v${c.version})</td>
                    <td><span class="badge badge-sev3">${c.category}</span></td>
                    <td><div style="max-width:180px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;">${escapeHtml(c.proposedValue)}</div></td>
                    <td><span class="badge ${statBadge}">${c.status}</span></td>
                    <td>${escapeHtml(c.requestedBy || 'Admin')}</td>
                    <td style="white-space:nowrap;">${actionHtml}</td>
                `;
                configsTableBody.appendChild(tr);
            });

            // Action Listeners
            document.querySelectorAll('.btn-submit-cfg').forEach(b => {
                b.addEventListener('click', async () => {
                    await window.OperationsApi.submitConfigurationForApproval(b.dataset.ref);
                    loadConfigurations();
                    loadSummary();
                });
            });

            document.querySelectorAll('.btn-approve-cfg').forEach(b => {
                b.addEventListener('click', async () => {
                    try {
                        await window.OperationsApi.approveConfiguration(b.dataset.ref, 'Approved by Administrator');
                        loadConfigurations();
                        loadSummary();
                    } catch (e) {
                        alert('Approval failed: ' + e.message);
                    }
                });
            });

            document.querySelectorAll('.btn-reject-cfg').forEach(b => {
                b.addEventListener('click', async () => {
                    const reason = prompt('Enter rejection reason:');
                    if (reason) {
                        await window.OperationsApi.rejectConfiguration(b.dataset.ref, reason);
                        loadConfigurations();
                        loadSummary();
                    }
                });
            });

            document.querySelectorAll('.btn-publish-cfg').forEach(b => {
                b.addEventListener('click', async () => {
                    await window.OperationsApi.publishConfiguration(b.dataset.ref);
                    loadConfigurations();
                    loadSummary();
                });
            });

            document.querySelectorAll('.btn-rollback-cfg').forEach(b => {
                b.addEventListener('click', async () => {
                    const ver = prompt('Enter target version to rollback to:');
                    const reason = prompt('Enter rollback justification:');
                    if (ver && reason) {
                        await window.OperationsApi.rollbackConfiguration(b.dataset.ref, parseInt(ver), reason);
                        loadConfigurations();
                        loadSummary();
                    }
                });
            });
        } catch (err) {
            console.error('Failed to load configurations:', err);
        }
    }

    async function loadPrivilegedAccess() {
        if (!privRolesContainer) return;
        try {
            const res = await window.OperationsApi.fetchPrivilegedRoles();
            privRolesContainer.innerHTML = '';

            const list = (res && res.data) ? res.data : [];
            list.forEach(r => {
                const card = document.createElement('div');
                card.className = 'metric-card';
                card.style.marginBottom = '16px';

                let permsHtml = r.highImpactPermissions.map(p => `<li><code>${p}</code></li>`).join('');

                card.innerHTML = `
                    <div style="display:flex; justify-content:space-between; align-items:center;">
                        <h4 style="margin:0; font-size:1.1rem; color:var(--ops-text-primary);">${r.role}</h4>
                        <span class="badge ${r.separationOfDutiesEnforced ? 'badge-published' : 'badge-sev3'}">
                            ${r.separationOfDutiesEnforced ? 'Separation of Duties Enforced' : 'Direct Authority'}
                        </span>
                    </div>
                    <p style="margin:8px 0; color:var(--ops-text-secondary); font-size:0.9rem;">${r.description}</p>
                    <div style="font-size:0.85rem; color:var(--ops-text-muted); margin-bottom:8px;">
                        Active Assignments: <strong>${r.assignedUsersCount} users</strong>
                    </div>
                    <div style="font-size:0.8rem; font-weight:600; color:var(--ops-text-secondary); text-transform:uppercase;">Protected High-Impact Capabilities:</div>
                    <ul style="margin:6px 0 0 16px; padding:0; font-size:0.85rem; color:var(--ops-text-secondary);">
                        ${permsHtml}
                    </ul>
                `;
                privRolesContainer.appendChild(card);
            });
        } catch (err) {
            console.error('Failed to load privileged roles:', err);
        }
    }

    function escapeHtml(str) {
        if (!str) return '';
        return String(str).replace(/[&<>"']/g, s => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[s]));
    }

    async function refreshDashboard() {
        await Promise.allSettled([loadSummary(), loadIncidents(), loadConfigurations()]);
    }

    // Initial load
    refreshDashboard();

    // Auto-refresh loop
    state.refreshTimer = setInterval(() => {
        if (state.autoRefresh) {
            refreshDashboard();
        }
    }, 10000);
});

