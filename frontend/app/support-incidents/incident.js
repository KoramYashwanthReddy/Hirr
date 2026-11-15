/**
 * HirrApp — Security Incident Response & Threat Investigation UI Controller (Module 127)
 */
document.addEventListener('DOMContentLoaded', () => {
    let currentIncidentRef = null;
    let cachedIncidents = [];

    // DOM Elements
    const tableBody = document.getElementById('incidents-table-body');
    const filterStatus = document.getElementById('filter-status');
    const filterSeverity = document.getElementById('filter-severity');
    const filterCategory = document.getElementById('filter-category');
    const filterSearch = document.getElementById('filter-search');

    const modalInvestigation = document.getElementById('modal-investigation');
    const modalCreate = document.getElementById('modal-create');
    const modalEvent = document.getElementById('modal-event');

    // KPI Elements
    const kpiActive = document.getElementById('kpi-active-incidents');
    const kpiTotal = document.getElementById('kpi-total-incidents');
    const kpiCritical = document.getElementById('kpi-critical-incidents');
    const kpiBreaches = document.getElementById('kpi-suspected-breaches');
    const kpiContainment = document.getElementById('kpi-pending-containment');

    async function loadSummary() {
        try {
            const summary = await IncidentApi.getSummary();
            if (summary) {
                kpiActive.textContent = summary.activeIncidents ?? 0;
                kpiTotal.textContent = summary.totalIncidents ?? 0;
                kpiCritical.textContent = (summary.sev1Incidents ?? 0) + (summary.sev2Incidents ?? 0);
                kpiBreaches.textContent = summary.suspectedBreaches ?? 0;
                kpiContainment.textContent = summary.pendingContainmentActions ?? 0;
            }
        } catch (err) {
            console.error('Failed to load incident summary:', err);
        }
    }

    async function loadIncidents() {
        try {
            const filters = {
                status: filterStatus.value,
                severity: filterSeverity.value,
                category: filterCategory.value
            };
            const incidents = await IncidentApi.listIncidents(filters);
            cachedIncidents = incidents || [];
            renderIncidentsTable(cachedIncidents);
        } catch (err) {
            console.error('Failed to load incidents:', err);
            tableBody.innerHTML = `<tr><td colspan="10" style="text-align: center; color: var(--color-danger); padding: 32px;">Error loading incidents. Ensure backend services are running.</td></tr>`;
        }
    }

    function renderIncidentsTable(incidents) {
        if (!incidents || incidents.length === 0) {
            tableBody.innerHTML = `<tr><td colspan="10" style="text-align: center; color: var(--text-muted); padding: 32px;">No security incidents found matching criteria.</td></tr>`;
            return;
        }

        const searchTerm = filterSearch.value.trim().toLowerCase();
        const filtered = incidents.filter(i => {
            if (!searchTerm) return true;
            return (i.incidentReference && i.incidentReference.toLowerCase().includes(searchTerm))
                || (i.title && i.title.toLowerCase().includes(searchTerm))
                || (i.category && i.category.toLowerCase().includes(searchTerm))
                || (i.assignedOwner && i.assignedOwner.toLowerCase().includes(searchTerm));
        });

        tableBody.innerHTML = filtered.map(inc => {
            const sevClass = getSeverityBadgeClass(inc.severity);
            const statusClass = 'badge-status';
            const breachClass = inc.breachStatus && inc.breachStatus.includes('BREACH') ? 'badge-breach' : 'badge-status';
            const contClass = inc.containmentStatus === 'CONTAINED' ? 'badge-contained' : 'badge-status';

            return `
                <tr data-ref="${inc.incidentReference}">
                    <td><strong>${escapeHtml(inc.incidentReference)}</strong></td>
                    <td>${escapeHtml(inc.title)}</td>
                    <td>${escapeHtml(inc.category)}</td>
                    <td><span class="badge ${sevClass}">${escapeHtml(inc.severity)}</span></td>
                    <td><span class="badge ${statusClass}">${escapeHtml(inc.status)}</span></td>
                    <td><span class="badge ${breachClass}">${escapeHtml(inc.breachStatus || 'NOT_ASSESSED')}</span></td>
                    <td><span class="badge ${contClass}">${escapeHtml(inc.containmentStatus || 'NONE')}</span></td>
                    <td>${inc.occurrenceCount || 1}</td>
                    <td>${formatDate(inc.lastObservedAt)}</td>
                    <td>
                        <button class="btn btn-secondary btn-sm btn-investigate" data-ref="${inc.incidentReference}">Investigate</button>
                    </td>
                </tr>
            `;
        }).join('');

        // Attach investigate button clicks
        document.querySelectorAll('.btn-investigate').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                openInvestigationModal(btn.dataset.ref);
            });
        });

        // Row clicks
        document.querySelectorAll('#incidents-table-body tr').forEach(row => {
            row.addEventListener('click', () => {
                if (row.dataset.ref) openInvestigationModal(row.dataset.ref);
            });
        });
    }

    async function openInvestigationModal(reference) {
        currentIncidentRef = reference;
        try {
            const inc = await IncidentApi.getIncident(reference);
            if (!inc) return;

            document.getElementById('modal-incident-title').textContent = inc.title;
            document.getElementById('modal-incident-ref').textContent = `${inc.incidentReference} — Category: ${inc.category} | Status: ${inc.status}`;
            document.getElementById('det-desc').textContent = inc.description || 'No description provided';
            document.getElementById('det-source').textContent = inc.detectionSource || 'Unknown';
            document.getElementById('det-scope').textContent = inc.affectedServices || 'Global Platform';

            document.getElementById('triage-severity').value = inc.severity || 'SEV-3';
            document.getElementById('triage-assignee').value = inc.assignedOwner || '';

            // Load tabs
            loadTimeline(reference);
            loadEvents(reference);
            loadEvidence(reference);
            loadContainment(reference);
            loadRemediation(reference);
            loadBreach(reference);

            modalInvestigation.style.display = 'flex';
        } catch (err) {
            console.error('Failed to open investigation:', err);
            alert('Failed to load incident details: ' + err.message);
        }
    }

    async function loadTimeline(reference) {
        try {
            const timeline = await IncidentApi.getTimeline(reference);
            const list = document.getElementById('timeline-list');
            if (!timeline || timeline.length === 0) {
                list.innerHTML = `<li style="color: var(--text-muted); font-size: 12px;">No timeline entries recorded yet.</li>`;
                return;
            }
            list.innerHTML = timeline.map(t => `
                <li class="timeline-item">
                    <div class="timeline-time">${formatDate(t.createdAt)} — ${escapeHtml(t.actor || 'SYSTEM')} (${escapeHtml(t.actorRole || 'SYSTEM')})</div>
                    <div class="timeline-title">${escapeHtml(t.title)} [${escapeHtml(t.entryType)}]</div>
                    <div class="timeline-desc">${escapeHtml(t.description || '')}</div>
                </li>
            `).join('');
        } catch (err) {
            console.error('Error loading timeline:', err);
        }
    }

    async function loadEvents(reference) {
        try {
            const events = await IncidentApi.getEvents(reference);
            const tbody = document.getElementById('events-table-body');
            if (!events || events.length === 0) {
                tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: var(--text-muted); padding: 16px;">No correlated security events linked.</td></tr>`;
                return;
            }
            tbody.innerHTML = events.map(e => `
                <tr>
                    <td><code>${escapeHtml(e.eventId)}</code></td>
                    <td>${escapeHtml(e.eventType)}</td>
                    <td>${escapeHtml(e.sourceComponent)}</td>
                    <td><span class="badge ${getSeverityBadgeClass(e.severity)}">${escapeHtml(e.severity)}</span></td>
                    <td>${escapeHtml(e.actorEmail || 'anonymous')}</td>
                    <td>${escapeHtml(e.outcome || 'DETECTED')}</td>
                    <td>${formatDate(e.eventTimestamp)}</td>
                </tr>
            `).join('');
        } catch (err) {
            console.error('Error loading events:', err);
        }
    }

    async function loadEvidence(reference) {
        try {
            const evidence = await IncidentApi.getEvidence(reference);
            const tbody = document.getElementById('evidence-table-body');
            if (!evidence || evidence.length === 0) {
                tbody.innerHTML = `<tr><td colspan="6" style="text-align: center; color: var(--text-muted); padding: 16px;">No forensic evidence attached.</td></tr>`;
                return;
            }
            tbody.innerHTML = evidence.map(ev => `
                <tr>
                    <td><code>${escapeHtml(ev.evidenceId)}</code></td>
                    <td>${escapeHtml(ev.evidenceType)}</td>
                    <td>${escapeHtml(ev.source)}</td>
                    <td><code style="color: var(--color-primary);">${escapeHtml(ev.sha256Digest.substring(0, 16))}...</code></td>
                    <td><span class="badge badge-contained">${escapeHtml(ev.integrityStatus)}</span></td>
                    <td>${formatDate(ev.collectedAt)}</td>
                </tr>
            `).join('');
        } catch (err) {
            console.error('Error loading evidence:', err);
        }
    }

    async function loadContainment(reference) {
        try {
            const actions = await IncidentApi.getContainmentActions(reference);
            const container = document.getElementById('containment-actions-list');
            if (!actions || actions.length === 0) {
                container.innerHTML = `<p style="font-size: 12px; color: var(--text-muted);">No containment actions executed.</p>`;
                return;
            }
            container.innerHTML = actions.map(act => `
                <div style="background: rgba(15, 23, 42, 0.5); padding: 10px; border-radius: 6px; margin-bottom: 8px; border: 1px solid var(--border-color); font-size: 12px;">
                    <div style="display: flex; justify-content: space-between; font-weight: 600;">
                        <span>${escapeHtml(act.actionType)} — ${escapeHtml(act.targetIdentifier)}</span>
                        <span class="badge ${act.reversed ? 'badge-sev2' : 'badge-contained'}">${act.reversed ? 'REVERSED' : act.status}</span>
                    </div>
                    <div style="color: var(--text-secondary); margin-top: 4px;">${escapeHtml(act.executionOutcome || act.reason)}</div>
                    ${!act.reversed ? `<button class="btn btn-secondary btn-sm btn-reverse-act" data-action="${act.actionId}" style="margin-top: 6px; padding: 4px 8px; font-size: 11px;">Reverse Action</button>` : ''}
                </div>
            `).join('');

            document.querySelectorAll('.btn-reverse-act').forEach(b => {
                b.addEventListener('click', async () => {
                    if (confirm('Reverse this containment action?')) {
                        await IncidentApi.reverseContainment(currentIncidentRef, b.dataset.action);
                        loadContainment(currentIncidentRef);
                        loadTimeline(currentIncidentRef);
                    }
                });
            });
        } catch (err) {
            console.error('Error loading containment:', err);
        }
    }

    async function loadRemediation(reference) {
        try {
            const tasks = await IncidentApi.getRemediationTasks(reference);
            const container = document.getElementById('remediation-tasks-list');
            if (!tasks || tasks.length === 0) {
                container.innerHTML = `<p style="font-size: 12px; color: var(--text-muted);">No remediation tasks recorded.</p>`;
                return;
            }
            container.innerHTML = tasks.map(t => `
                <div style="background: rgba(15, 23, 42, 0.5); padding: 10px; border-radius: 6px; margin-bottom: 8px; border: 1px solid var(--border-color); font-size: 12px;">
                    <div style="display: flex; justify-content: space-between;">
                        <strong>${escapeHtml(t.title)}</strong>
                        <span class="badge ${t.status === 'VERIFIED' ? 'badge-contained' : 'badge-sev3'}">${t.status}</span>
                    </div>
                    ${t.status === 'OPEN' ? `<button class="btn btn-primary btn-sm btn-verify-task" data-id="${t.taskId}" style="margin-top: 6px; padding: 4px 8px; font-size: 11px;">Verify Task</button>` : ''}
                </div>
            `).join('');

            document.querySelectorAll('.btn-verify-task').forEach(b => {
                b.addEventListener('click', async () => {
                    await IncidentApi.verifyRemediationTask(currentIncidentRef, b.dataset.id, 'Remediation completed and verified by security responder');
                    loadRemediation(currentIncidentRef);
                });
            });
        } catch (err) {
            console.error('Error loading remediation:', err);
        }
    }

    async function loadBreach(reference) {
        try {
            const breach = await IncidentApi.getBreachAssessment(reference);
            if (breach) {
                document.getElementById('breach-status').value = breach.breachStatus || 'NOT_ASSESSED';
                document.getElementById('breach-accounts').value = breach.estimatedAccountsAffected || 0;
                document.getElementById('breach-exfiltration').checked = Boolean(breach.exfiltrationConfirmed);
            }
        } catch (err) {
            console.error('Error loading breach assessment:', err);
        }
    }

    // Tab Switching inside Investigation Modal
    document.querySelectorAll('.modal-tabs .tab-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            document.querySelectorAll('.modal-tabs .tab-btn').forEach(b => b.classList.remove('active'));
            document.querySelectorAll('.modal .tab-content').forEach(c => c.classList.remove('active'));
            btn.classList.add('active');
            const target = document.getElementById(btn.dataset.tab);
            if (target) target.classList.add('active');
        });
    });

    // Close Modals
    document.getElementById('btn-close-investigation-modal').addEventListener('click', () => modalInvestigation.style.display = 'none');
    document.getElementById('btn-close-create-modal').addEventListener('click', () => modalCreate.style.display = 'none');
    document.getElementById('btn-close-event-modal').addEventListener('click', () => modalEvent.style.display = 'none');

    // Open Create & Event Modals
    document.getElementById('btn-open-create-modal').addEventListener('click', () => modalCreate.style.display = 'flex');
    document.getElementById('btn-open-event-modal').addEventListener('click', () => modalEvent.style.display = 'flex');
    document.getElementById('btn-refresh').addEventListener('click', () => {
        loadSummary();
        loadIncidents();
    });

    // Filters changed
    filterStatus.addEventListener('change', loadIncidents);
    filterSeverity.addEventListener('change', loadIncidents);
    filterCategory.addEventListener('change', loadIncidents);
    filterSearch.addEventListener('input', () => renderIncidentsTable(cachedIncidents));

    // Submit Triage
    document.getElementById('btn-submit-triage').addEventListener('click', async () => {
        if (!currentIncidentRef) return;
        const severity = document.getElementById('triage-severity').value;
        const assignedOwner = document.getElementById('triage-assignee').value;
        const justification = document.getElementById('triage-justification').value || 'Triage severity update';
        try {
            await IncidentApi.triageIncident(currentIncidentRef, { severity, assignedOwner, justification });
            alert('Triage saved successfully!');
            openInvestigationModal(currentIncidentRef);
            loadIncidents();
        } catch (e) {
            alert('Error saving triage: ' + e.message);
        }
    });

    // False Positive
    document.getElementById('btn-false-positive').addEventListener('click', async () => {
        if (!currentIncidentRef) return;
        const justification = prompt('Enter justification for marking as False Positive:');
        if (justification) {
            await IncidentApi.triageIncident(currentIncidentRef, { markFalsePositive: true, justification });
            alert('Incident marked as False Positive and closed.');
            modalInvestigation.style.display = 'none';
            loadIncidents();
            loadSummary();
        }
    });

    // Add Note
    document.getElementById('btn-add-note').addEventListener('click', async () => {
        if (!currentIncidentRef) return;
        const content = document.getElementById('note-content').value;
        const noteCategory = document.getElementById('note-category').value;
        if (!content) return alert('Note content is required');
        await IncidentApi.addNote(currentIncidentRef, content, noteCategory);
        document.getElementById('note-content').value = '';
        loadTimeline(currentIncidentRef);
    });

    // Attach Evidence
    document.getElementById('btn-attach-evidence').addEventListener('click', async () => {
        if (!currentIncidentRef) return;
        const evidenceType = document.getElementById('evidence-type').value || 'LOG_TRACE';
        const source = document.getElementById('evidence-source').value || 'SecurityMonitor';
        const payloadContent = document.getElementById('evidence-payload').value;
        if (!payloadContent) return alert('Payload content is required to calculate SHA-256');
        await IncidentApi.attachEvidence(currentIncidentRef, { evidenceType, source, payloadContent });
        document.getElementById('evidence-payload').value = '';
        loadEvidence(currentIncidentRef);
        loadTimeline(currentIncidentRef);
    });

    // Execute Containment
    document.getElementById('btn-execute-containment').addEventListener('click', async () => {
        if (!currentIncidentRef) return;
        const actionType = document.getElementById('containment-action-type').value;
        const targetIdentifier = document.getElementById('containment-target').value;
        const reason = document.getElementById('containment-reason').value || 'Automated containment containment';
        if (!targetIdentifier) return alert('Target identifier is required');
        if (!confirm(`Execute high-impact containment: ${actionType} on target ${targetIdentifier}?`)) return;

        await IncidentApi.executeContainment(currentIncidentRef, { actionType, targetType: 'HOST_OR_USER', targetIdentifier, reason });
        loadContainment(currentIncidentRef);
        loadTimeline(currentIncidentRef);
        loadIncidents();
    });

    // Add Task
    document.getElementById('btn-add-task').addEventListener('click', async () => {
        if (!currentIncidentRef) return;
        const title = document.getElementById('task-title').value;
        if (!title) return alert('Task title is required');
        await IncidentApi.createRemediationTask(currentIncidentRef, { title });
        document.getElementById('task-title').value = '';
        loadRemediation(currentIncidentRef);
    });

    // Save Breach Assessment
    document.getElementById('btn-save-breach').addEventListener('click', async () => {
        if (!currentIncidentRef) return;
        const breachStatus = document.getElementById('breach-status').value;
        const estimatedAccountsAffected = parseInt(document.getElementById('breach-accounts').value, 10) || 0;
        const exfiltrationConfirmed = document.getElementById('breach-exfiltration').checked;
        await IncidentApi.updateBreachAssessment(currentIncidentRef, { breachStatus, estimatedAccountsAffected, exfiltrationConfirmed });
        alert('Breach assessment saved!');
        loadTimeline(currentIncidentRef);
        loadIncidents();
    });

    // Verify Recovery
    document.getElementById('btn-verify-recovery').addEventListener('click', async () => {
        if (!currentIncidentRef) return;
        const checklist = {
            threatContained: document.getElementById('rec-contained').checked,
            vulnerabilitiesMitigated: document.getElementById('rec-mitigated').checked,
            credentialsAddressed: document.getElementById('rec-credentials').checked,
            permissionsReviewed: document.getElementById('rec-permissions').checked,
            cleanupCompleted: document.getElementById('rec-cleanup').checked,
            monitoringActive: document.getElementById('rec-monitoring').checked,
            remainingRisks: 'All items verified'
        };
        try {
            await IncidentApi.verifyRecovery(currentIncidentRef, checklist);
            alert('Recovery verified and incident resolved!');
            loadTimeline(currentIncidentRef);
            loadIncidents();
        } catch (e) {
            alert('Recovery verification failed: ' + e.message);
        }
    });

    // Close Incident
    document.getElementById('btn-close-incident').addEventListener('click', async () => {
        if (!currentIncidentRef) return;
        const closureReason = document.getElementById('close-reason').value || 'Standard resolution verified';
        try {
            await IncidentApi.closeIncident(currentIncidentRef, { closureReason, resolutionSummary: 'Root cause addressed, system healthy.' });
            alert('Incident closed successfully!');
            modalInvestigation.style.display = 'none';
            loadIncidents();
            loadSummary();
        } catch (e) {
            alert('Cannot close incident: ' + e.message);
        }
    });

    // Reopen Incident
    document.getElementById('btn-reopen-incident').addEventListener('click', async () => {
        if (!currentIncidentRef) return;
        const rationale = prompt('Enter rationale for reopening incident:');
        if (rationale) {
            try {
                await IncidentApi.reopenIncident(currentIncidentRef, rationale);
                alert('Incident reopened successfully!');
                openInvestigationModal(currentIncidentRef);
                loadIncidents();
            } catch (e) {
                alert('Cannot reopen: ' + e.message);
            }
        }
    });

    // View Report
    document.getElementById('btn-print-report').addEventListener('click', async () => {
        if (!currentIncidentRef) return;
        try {
            const report = await IncidentApi.getReport(currentIncidentRef);
            const w = window.open('', '_blank');
            w.document.write(`<pre style="font-family: monospace; padding: 24px; white-space: pre-wrap;">${escapeHtml(report)}</pre>`);
        } catch (e) {
            alert('Error generating report: ' + e.message);
        }
    });

    // Submit Create Incident
    document.getElementById('btn-submit-create').addEventListener('click', async () => {
        const title = document.getElementById('create-title').value;
        const category = document.getElementById('create-category').value;
        const severity = document.getElementById('create-severity').value;
        const detectionSource = document.getElementById('create-source').value || 'MANUAL_REPORT';
        const description = document.getElementById('create-desc').value;

        if (!title) return alert('Title is required');
        try {
            const created = await IncidentApi.createIncident({ title, category, severity, detectionSource, description });
            alert(`Incident created: ${created.incidentReference}`);
            modalCreate.style.display = 'none';
            loadSummary();
            loadIncidents();
        } catch (e) {
            alert('Error creating incident: ' + e.message);
        }
    });

    // Submit Ingest Event
    document.getElementById('btn-submit-event').addEventListener('click', async () => {
        const eventType = document.getElementById('ev-type').value;
        const sourceComponent = document.getElementById('ev-source').value;
        const severity = document.getElementById('ev-sev').value;
        const actorEmail = document.getElementById('ev-actor').value;
        const resourceId = document.getElementById('ev-resource').value;

        if (!eventType || !sourceComponent) return alert('Event type and source required');
        try {
            const ev = await IncidentApi.ingestEvent({ eventType, sourceComponent, severity, actorEmail, resourceId, autoCorrelate: true });
            alert(`Event ingested: ${ev.eventId}`);
            modalEvent.style.display = 'none';
            loadSummary();
            loadIncidents();
        } catch (e) {
            alert('Error ingesting event: ' + e.message);
        }
    });

    // Helpers
    function getSeverityBadgeClass(sev) {
        if (!sev) return 'badge-sev3';
        switch (sev.toUpperCase()) {
            case 'SEV-1': case 'CRITICAL': return 'badge-sev1';
            case 'SEV-2': case 'HIGH': return 'badge-sev2';
            case 'SEV-3': case 'MEDIUM': return 'badge-sev3';
            default: return 'badge-sev4';
        }
    }

    function formatDate(ts) {
        if (!ts) return '—';
        const d = new Date(ts);
        return isNaN(d.getTime()) ? ts : d.toLocaleString();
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

    // Initial load
    loadSummary();
    loadIncidents();
});

