/**
 * HirrApp — Module 29: Audit, Compliance & Security Governance Dashboard JS
 */
(function() {
    'use strict';

    const API_BASE = '/api/v1/integrations/governance';

    function getAuthHeaders() {
        const token = localStorage.getItem('token') || localStorage.getItem('jwt') || '';
        return {
            'Content-Type': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        };
    }

    // Tab Navigation
    document.querySelectorAll('.nav-tab').forEach(tab => {
        tab.addEventListener('click', () => {
            document.querySelectorAll('.nav-tab').forEach(t => t.classList.remove('active'));
            document.querySelectorAll('.tab-pane').forEach(p => p.classList.remove('active'));

            tab.classList.add('active');
            const targetPane = document.getElementById(tab.dataset.tab);
            if (targetPane) targetPane.classList.add('active');

            if (tab.dataset.tab === 'tab-audits') {
                loadAuditLogs();
            } else if (tab.dataset.tab === 'tab-integrity') {
                loadIntegrityHistory();
            } else if (tab.dataset.tab === 'tab-security') {
                loadSecurityEvents();
            } else if (tab.dataset.tab === 'tab-policies') {
                loadPolicies();
            } else if (tab.dataset.tab === 'tab-retention') {
                loadRetentionHistory();
            }
        });
    });

    // Top Action Buttons
    document.getElementById('btnVerifyChainTop').addEventListener('click', () => {
        document.getElementById('tabBtnIntegrity').click();
        runIntegrityVerification();
    });

    document.getElementById('btnExportTop').addEventListener('click', () => {
        document.getElementById('tabBtnExport').click();
    });

    // ── Summary KPI Loader ──
    async function loadSummary() {
        try {
            const res = await fetch(`${API_BASE}/summary`, { headers: getAuthHeaders() });
            if (!res.ok) return;
            const data = await res.json();

            document.getElementById('valTotalAudits').textContent = Number(data.totalAuditRecords || 0).toLocaleString();
            document.getElementById('valSecurityEvents').textContent = Number(data.totalSecurityEvents || 0).toLocaleString();
            document.getElementById('valActivePolicies').textContent = Number(data.activePoliciesCount || 0).toLocaleString();
            document.getElementById('valLegalHoldCount').textContent = Number(data.legalHoldCount || 0).toLocaleString();
            document.getElementById('valEligibleRetention').textContent = Number(data.eligibleForRetentionCount || 0).toLocaleString();

            const statusEl = document.getElementById('valChainIntegrity');
            if (data.chainIntegrityStatus === 'VERIFIED') {
                statusEl.textContent = 'VERIFIED';
                statusEl.style.color = 'var(--success)';
            } else if (data.chainIntegrityStatus === 'TAMPERED') {
                statusEl.textContent = 'TAMPERED';
                statusEl.style.color = 'var(--danger)';
            } else if (data.chainIntegrityStatus === 'BROKEN_CHAIN') {
                statusEl.textContent = 'BROKEN CHAIN';
                statusEl.style.color = 'var(--danger)';
            } else {
                statusEl.textContent = data.chainIntegrityStatus || 'UNCHECKED';
                statusEl.style.color = 'var(--text-secondary)';
            }

            if (data.lastIntegrityVerifiedAt) {
                const date = new Date(data.lastIntegrityVerifiedAt).toLocaleString();
                document.getElementById('valLastVerifiedSub').textContent = `Last verified: ${date}`;
            }
        } catch (e) {
            console.error('Failed to load governance summary', e);
        }
    }

    // ── Audit Logs Search & Display ──
    async function loadAuditLogs() {
        const tbody = document.getElementById('tbodyAudits');
        tbody.innerHTML = '<tr><td colspan="10" style="text-align:center; color:var(--text-muted); padding:24px;">Loading governance audit records...</td></tr>';

        const q = document.getElementById('auditSearchQuery').value.trim();
        const ev = document.getElementById('auditFilterEvent').value;
        const sev = document.getElementById('auditFilterSeverity').value;
        const out = document.getElementById('auditFilterOutcome').value;

        const params = new URLSearchParams({ size: '50' });
        if (q) params.set('query', q);
        if (ev) params.set('eventType', ev);
        if (sev) params.set('severity', sev);
        if (out) params.set('outcome', out);

        try {
            const res = await fetch(`${API_BASE}/audit-logs?${params.toString()}`, { headers: getAuthHeaders() });
            if (!res.ok) {
                tbody.innerHTML = '<tr><td colspan="10" style="text-align:center; color:var(--danger); padding:24px;">Failed to load audit records.</td></tr>';
                return;
            }

            const page = await res.json();
            const records = page.content || [];

            if (records.length === 0) {
                tbody.innerHTML = '<tr><td colspan="10" style="text-align:center; color:var(--text-muted); padding:32px;">No matching audit records found in chain.</td></tr>';
                return;
            }

            tbody.innerHTML = records.map(r => `
                <tr>
                    <td><strong>#${r.sequenceNumber}</strong></td>
                    <td>${new Date(r.createdAt).toLocaleString()}</td>
                    <td><span class="badge badge-shield">${r.eventType}</span></td>
                    <td><span class="badge badge-${getSeverityClass(r.severity)}">${r.severity}</span></td>
                    <td>${escapeHtml(r.actorEmail || 'SYSTEM')}</td>
                    <td style="max-width:280px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;">${escapeHtml(r.actionSummary)}</td>
                    <td><span class="badge badge-${r.outcome === 'SUCCESS' ? 'success' : 'danger'}">${r.outcome}</span></td>
                    <td class="hash-cell" title="${r.recordHash}">${r.recordHash ? r.recordHash.substring(0, 16) + '...' : '-'}</td>
                    <td>${r.legalHold ? '<span class="badge badge-warning" title="Protected under Legal Hold">HOLD</span>' : '-'}</td>
                    <td>
                        <button class="btn btn-secondary btn-sm" onclick="window.viewAuditDetail(${r.id})">Inspect</button>
                        <button class="btn btn-secondary btn-sm" onclick="window.toggleLegalHold(${r.id}, ${r.legalHold})" title="${r.legalHold ? 'Release Legal Hold' : 'Place on Legal Hold'}">${r.legalHold ? 'Release' : 'Hold'}</button>
                    </td>
                </tr>
            `).join('');
        } catch (e) {
            console.error('Failed to load audit logs', e);
            tbody.innerHTML = '<tr><td colspan="10" style="text-align:center; color:var(--danger); padding:24px;">Network error loading audit logs.</td></tr>';
        }
    }

    document.getElementById('btnFilterAudit').addEventListener('click', loadAuditLogs);
    document.getElementById('btnResetAudit').addEventListener('click', () => {
        document.getElementById('auditSearchQuery').value = '';
        document.getElementById('auditFilterEvent').value = '';
        document.getElementById('auditFilterSeverity').value = '';
        document.getElementById('auditFilterOutcome').value = '';
        loadAuditLogs();
    });

    // ── Inspect Audit Detail ──
    window.viewAuditDetail = async function(id) {
        try {
            const res = await fetch(`${API_BASE}/audit-logs/${id}`, { headers: getAuthHeaders() });
            if (!res.ok) return;
            const log = await res.json();

            const container = document.getElementById('auditDetailContent');
            container.innerHTML = `
                <div style="display:grid; grid-template-columns:1fr 1fr; gap:12px; margin-bottom:14px;">
                    <div><strong>Sequence Number:</strong> #${log.sequenceNumber}</div>
                    <div><strong>Timestamp:</strong> ${new Date(log.createdAt).toLocaleString()}</div>
                    <div><strong>Event Type:</strong> ${log.eventType}</div>
                    <div><strong>Outcome:</strong> <span class="badge badge-${log.outcome === 'SUCCESS' ? 'success' : 'danger'}">${log.outcome}</span></div>
                    <div><strong>Actor:</strong> ${escapeHtml(log.actorEmail || 'SYSTEM')} (${log.actorRole || '-'})</div>
                    <div><strong>Resource:</strong> ${log.resourceType} (${log.resourceId || '-'})</div>
                    <div><strong>Legal Hold:</strong> ${log.legalHold ? 'YES' : 'NO'}</div>
                    <div><strong>Correlation ID:</strong> ${log.correlationId || '-'}</div>
                </div>
                <div style="margin-bottom:10px;">
                    <strong>Action Summary:</strong>
                    <div style="background:var(--bg-base); padding:8px 12px; border-radius:var(--radius); margin-top:4px;">${escapeHtml(log.actionSummary)}</div>
                </div>
                <div style="margin-bottom:10px;">
                    <strong>Cryptographic Record Hash (SHA-256):</strong>
                    <div style="font-family:monospace; font-size:0.75rem; background:var(--bg-base); padding:6px 10px; border-radius:var(--radius); color:var(--info); word-break:break-all;">${log.recordHash}</div>
                </div>
                <div style="margin-bottom:10px;">
                    <strong>Predecessor Hash (Linked Node):</strong>
                    <div style="font-family:monospace; font-size:0.75rem; background:var(--bg-base); padding:6px 10px; border-radius:var(--radius); color:var(--text-muted); word-break:break-all;">${log.previousHash}</div>
                </div>
                ${log.detailsJson ? `
                    <div style="margin-top:10px;">
                        <strong>Payload Details (Sanitized):</strong>
                        <pre style="background:var(--bg-base); padding:10px; border-radius:var(--radius); font-size:0.75rem; overflow-x:auto;">${escapeHtml(log.detailsJson)}</pre>
                    </div>
                ` : ''}
            `;

            document.getElementById('modalAuditDetail').classList.add('active');
        } catch (e) {
            console.error('Failed to get audit detail', e);
        }
    };

    document.getElementById('btnCloseAuditDetail').addEventListener('click', () => {
        document.getElementById('modalAuditDetail').classList.remove('active');
    });
    document.getElementById('btnDismissAuditDetail').addEventListener('click', () => {
        document.getElementById('modalAuditDetail').classList.remove('active');
    });

    // ── Toggle Legal Hold ──
    window.toggleLegalHold = async function(id, currentHold) {
        const nextState = !currentHold;
        const reason = prompt(`Enter justification for ${nextState ? 'applying' : 'releasing'} Legal Hold:`);
        if (reason === null) return;

        try {
            const res = await fetch(`${API_BASE}/audit-logs/${id}/legal-hold`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify({ hold: nextState, justification: reason })
            });
            if (res.ok) {
                loadAuditLogs();
                loadSummary();
            } else {
                alert('Failed to update Legal Hold status.');
            }
        } catch (e) {
            console.error('Failed to toggle legal hold', e);
        }
    };

    // ── Cryptographic Integrity Verification ──
    async function runIntegrityVerification() {
        const box = document.getElementById('integrityResultBox');
        box.style.display = 'block';
        box.style.background = 'var(--bg-surface-elevated)';
        box.style.color = 'var(--text-primary)';
        box.innerHTML = 'Executing SHA-256 cryptographic node verification across entire chain...';

        try {
            const res = await fetch(`${API_BASE}/integrity/verify`, {
                method: 'POST',
                headers: getAuthHeaders()
            });
            const result = await res.json();

            if (result.status === 'VERIFIED') {
                box.style.background = 'var(--success-bg)';
                box.style.color = 'var(--success)';
                box.innerHTML = `<strong>VALIDATION SUCCESSFUL:</strong> ${result.message} (${result.totalRecordsChecked} records verified).`;
            } else if (result.status === 'TAMPERED') {
                box.style.background = 'var(--danger-bg)';
                box.style.color = 'var(--danger)';
                box.innerHTML = `<strong>TAMPERING DETECTED!</strong> ${result.message} (Record ID: ${result.tamperedRecordId}, Sequence: ${result.tamperedSequenceNumber}).`;
            } else if (result.status === 'BROKEN_CHAIN') {
                box.style.background = 'var(--danger-bg)';
                box.style.color = 'var(--danger)';
                box.innerHTML = `<strong>CHAIN LINKAGE BROKEN:</strong> ${result.message}`;
            } else {
                box.style.background = 'var(--bg-surface-elevated)';
                box.style.color = 'var(--text-muted)';
                box.innerHTML = result.message || 'No records to verify.';
            }

            loadSummary();
            loadIntegrityHistory();
        } catch (e) {
            box.style.background = 'var(--danger-bg)';
            box.style.color = 'var(--danger)';
            box.innerHTML = 'Network error while attempting chain verification.';
        }
    }

    document.getElementById('btnTriggerVerification').addEventListener('click', runIntegrityVerification);

    async function loadIntegrityHistory() {
        const tbody = document.getElementById('tbodyIntegrityHistory');
        try {
            const res = await fetch(`${API_BASE}/integrity/history?size=20`, { headers: getAuthHeaders() });
            if (!res.ok) return;
            const page = await res.json();
            const runs = page.content || [];

            if (runs.length === 0) {
                tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; color:var(--text-muted); padding:24px;">No verification runs recorded yet.</td></tr>';
                return;
            }

            tbody.innerHTML = runs.map(r => `
                <tr>
                    <td><strong>#${r.id}</strong></td>
                    <td>${new Date(r.createdAt).toLocaleString()}</td>
                    <td>${escapeHtml(r.verifiedBy)}</td>
                    <td>${r.totalRecordsChecked}</td>
                    <td><span class="badge badge-${r.status === 'VERIFIED' ? 'success' : 'danger'}">${r.status}</span></td>
                    <td class="hash-cell">${r.lastVerifiedHash ? r.lastVerifiedHash.substring(0, 16) + '...' : '-'}</td>
                    <td style="font-size:0.75rem; color:var(--text-secondary);">${escapeHtml(r.brokenLinkDetails || 'All links valid')}</td>
                </tr>
            `).join('');
        } catch (e) {
            console.error('Failed to load integrity history', e);
        }
    }

    // ── Security Surveillance Incidents ──
    async function loadSecurityEvents() {
        const tbody = document.getElementById('tbodySecurityEvents');
        try {
            const res = await fetch(`${API_BASE}/security-events?size=20`, { headers: getAuthHeaders() });
            if (!res.ok) return;
            const page = await res.json();
            const events = page.content || [];

            if (events.length === 0) {
                tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; color:var(--text-muted); padding:32px;">No active security governance incidents. System operating in clean state.</td></tr>';
                return;
            }

            tbody.innerHTML = events.map(e => `
                <tr>
                    <td><strong>#${e.incidentId}</strong></td>
                    <td style="font-family:monospace; font-size:0.75rem;">${escapeHtml(e.fingerprint)}</td>
                    <td><strong>${escapeHtml(e.title)}</strong><br><span style="font-size:0.75rem; color:var(--text-secondary);">${escapeHtml(e.summary)}</span></td>
                    <td><span class="badge badge-${getSeverityClass(e.severity)}">${e.severity}</span></td>
                    <td><span class="badge badge-${e.status === 'ACTIVE' ? 'warning' : 'success'}">${e.status}</span></td>
                    <td><strong>${e.occurrenceCount}x</strong></td>
                    <td style="font-size:0.75rem;">${new Date(e.firstDetectedAt).toLocaleString()}</td>
                    <td style="font-size:0.75rem;">${new Date(e.lastDetectedAt).toLocaleString()}</td>
                </tr>
            `).join('');
        } catch (e) {
            console.error('Failed to load security events', e);
        }
    }

    document.getElementById('btnRefreshSecurity').addEventListener('click', loadSecurityEvents);

    // ── Compliance Policies ──
    async function loadPolicies() {
        const tbody = document.getElementById('tbodyPolicies');
        try {
            const res = await fetch(`${API_BASE}/policies`, { headers: getAuthHeaders() });
            if (!res.ok) return;
            const policies = await res.json();

            if (policies.length === 0) {
                tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; color:var(--text-muted); padding:32px;">No compliance policies defined. Click "+ New Policy" to create one.</td></tr>';
                return;
            }

            tbody.innerHTML = policies.map(p => `
                <tr>
                    <td>#${p.id}</td>
                    <td><span class="badge badge-shield">${p.category}</span></td>
                    <td><strong>${escapeHtml(p.policyName)}</strong><br><span style="font-size:0.75rem; color:var(--text-secondary);">${escapeHtml(p.description || '')}</span></td>
                    <td>v${p.version}</td>
                    <td><span class="badge badge-${p.status === 'ACTIVE' ? 'success' : 'info'}">${p.status}</span></td>
                    <td>${escapeHtml(p.createdBy)}</td>
                    <td>${p.activatedAt ? new Date(p.activatedAt).toLocaleString() : '-'}</td>
                    <td>
                        ${p.status !== 'ACTIVE' ? `<button class="btn btn-secondary btn-sm" onclick="window.activatePolicy(${p.id})">Activate</button>` : '<span style="color:var(--success); font-size:0.75rem;">Active</span>'}
                    </td>
                </tr>
            `).join('');
        } catch (e) {
            console.error('Failed to load policies', e);
        }
    }

    window.activatePolicy = async function(id) {
        if (!confirm('Activate this compliance policy version?')) return;
        try {
            const res = await fetch(`${API_BASE}/policies/${id}/activate`, {
                method: 'POST',
                headers: getAuthHeaders()
            });
            if (res.ok) {
                loadPolicies();
                loadSummary();
            } else {
                alert('Failed to activate policy.');
            }
        } catch (e) {
            console.error('Failed to activate policy', e);
        }
    };

    document.getElementById('btnNewPolicy').addEventListener('click', () => {
        document.getElementById('modalCreatePolicy').classList.add('active');
    });
    document.getElementById('btnCloseCreatePolicy').addEventListener('click', () => {
        document.getElementById('modalCreatePolicy').classList.remove('active');
    });
    document.getElementById('btnCancelCreatePolicy').addEventListener('click', () => {
        document.getElementById('modalCreatePolicy').classList.remove('active');
    });

    document.getElementById('formCreatePolicy').addEventListener('submit', async (e) => {
        e.preventDefault();
        const payload = {
            category: document.getElementById('newPolicyCategory').value,
            policyName: document.getElementById('newPolicyName').value.trim(),
            description: document.getElementById('newPolicyDescription').value.trim(),
            rulesJson: document.getElementById('newPolicyRules').value.trim()
        };

        try {
            const res = await fetch(`${API_BASE}/policies`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            if (res.ok) {
                document.getElementById('modalCreatePolicy').classList.remove('active');
                loadPolicies();
                loadSummary();
            } else {
                const err = await res.json().catch(() => ({}));
                alert(`Error: ${err.message || 'Failed to create policy'}`);
            }
        } catch (e) {
            console.error('Failed to submit policy', e);
        }
    });

    // ── Retention Management ──
    document.getElementById('btnPreviewRetention').addEventListener('click', async () => {
        const days = parseInt(document.getElementById('retentionDaysInput').value, 10) || 365;
        const box = document.getElementById('retentionPreviewBox');
        box.style.display = 'block';
        box.innerHTML = 'Calculating retention candidates...';

        try {
            const res = await fetch(`${API_BASE}/retention/preview?retentionDays=${days}`, { headers: getAuthHeaders() });
            if (!res.ok) return;
            const data = await res.json();

            box.innerHTML = `
                <div><strong>Cutoff Date:</strong> ${new Date(data.cutoffDate).toLocaleString()} (older than ${data.retentionDays} days)</div>
                <div><strong>Eligible for Purge:</strong> ${Number(data.eligibleRecordCount).toLocaleString()} records</div>
                <div><strong>Permanently Preserved (Legal Hold):</strong> ${Number(data.legalHoldPreservedCount).toLocaleString()} records (immunized from deletion)</div>
                ${data.earliestEligibleTimestamp ? `<div><strong>Earliest Eligible Record:</strong> ${new Date(data.earliestEligibleTimestamp).toLocaleString()}</div>` : ''}
            `;
        } catch (e) {
            box.innerHTML = 'Error calculating retention preview.';
        }
    });

    async function executeRetention(dryRun) {
        const days = parseInt(document.getElementById('retentionDaysInput').value, 10) || 365;
        const promptMsg = dryRun ? 'Simulate retention job dry-run?' : `WARNING: Execute real retention job for records older than ${days} days?`;
        if (!confirm(promptMsg)) return;

        try {
            const res = await fetch(`${API_BASE}/retention/execute`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify({ retentionDays: days, dryRun: dryRun })
            });
            if (res.ok) {
                const result = await res.json();
                alert(`Retention execution completed: status=${result.status}, eligible=${result.eligibleRecordCount}, processed=${result.processedRecordCount}`);
                loadRetentionHistory();
                loadSummary();
            } else {
                alert('Retention execution failed.');
            }
        } catch (e) {
            console.error('Failed retention execution', e);
        }
    }

    document.getElementById('btnExecuteRetentionDryRun').addEventListener('click', () => executeRetention(true));
    document.getElementById('btnExecuteRetentionReal').addEventListener('click', () => executeRetention(false));

    async function loadRetentionHistory() {
        const tbody = document.getElementById('tbodyRetentionHistory');
        try {
            const res = await fetch(`${API_BASE}/retention/history?size=20`, { headers: getAuthHeaders() });
            if (!res.ok) return;
            const page = await res.json();
            const executions = page.content || [];

            if (executions.length === 0) {
                tbody.innerHTML = '<tr><td colspan="9" style="text-align:center; color:var(--text-muted); padding:24px;">No retention jobs executed yet.</td></tr>';
                return;
            }

            tbody.innerHTML = executions.map(x => `
                <tr>
                    <td><strong>#${x.id}</strong></td>
                    <td>${new Date(x.createdAt).toLocaleString()}</td>
                    <td>${escapeHtml(x.executedBy)}</td>
                    <td>${x.retentionDays} days</td>
                    <td style="font-size:0.75rem;">${new Date(x.cutoffDate).toLocaleDateString()}</td>
                    <td>${x.eligibleRecordCount}</td>
                    <td>${x.processedRecordCount}</td>
                    <td><span class="badge badge-${x.isDryRun ? 'info' : 'success'}">${x.status}</span></td>
                    <td>${x.executionDurationMs} ms</td>
                </tr>
            `).join('');
        } catch (e) {
            console.error('Failed to load retention history', e);
        }
    }

    // ── Evidence Export Center ──
    document.getElementById('btnDownloadEvidence').addEventListener('click', async () => {
        const format = document.getElementById('exportFormat').value;
        const category = document.getElementById('exportCategory').value;
        const justification = document.getElementById('exportJustification').value.trim();
        const limit = parseInt(document.getElementById('exportLimit').value, 10) || 2000;

        const payload = {
            format: format,
            eventType: category || null,
            reason: justification || 'Auditor evidence export request',
            maxRows: limit
        };

        const btn = document.getElementById('btnDownloadEvidence');
        const origText = btn.innerHTML;
        btn.disabled = true;
        btn.innerHTML = 'Generating Signed Evidence Pack...';

        try {
            const res = await fetch(`${API_BASE}/reports/export`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });

            if (!res.ok) {
                alert('Export failed. Check permissions.');
                btn.disabled = false;
                btn.innerHTML = origText;
                return;
            }

            const blob = await res.blob();
            const url = window.URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = url;
            const ext = format.toLowerCase() === 'json' ? 'json' : 'csv';
            a.download = `governance-evidence-${new Date().toISOString().slice(0, 10)}.${ext}`;
            document.body.appendChild(a);
            a.click();
            document.body.removeChild(a);
            window.URL.revokeObjectURL(url);

            btn.disabled = false;
            btn.innerHTML = origText;
            loadSummary();
        } catch (e) {
            console.error('Failed to export evidence', e);
            btn.disabled = false;
            btn.innerHTML = origText;
        }
    });

    // Helpers
    function getSeverityClass(s) {
        if (!s) return 'info';
        switch (s.toUpperCase()) {
            case 'CRITICAL': return 'danger';
            case 'HIGH':
            case 'ERROR': return 'danger';
            case 'MEDIUM':
            case 'WARNING': return 'warning';
            default: return 'info';
        }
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

    // Init
    loadSummary();
    loadAuditLogs();
})();
