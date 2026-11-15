/**
 * HirrApp Module 114: End-to-End Data Migration & Reconciliation UI Controller
 */

import * as api from './migration.api.js';

let activeMigrationId = 'MIG-LEGACY-TICKETS-001';

document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModals();
    initEventListeners();
    refreshAllData();
});

function initTabs() {
    const tabButtons = document.querySelectorAll('.tab-btn');
    tabButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            tabButtons.forEach(b => b.classList.remove('active'));
            document.querySelectorAll('.tab-content').forEach(c => c.classList.remove('active'));

            btn.classList.add('active');
            const targetId = btn.getAttribute('data-tab');
            const targetContent = document.getElementById(targetId);
            if (targetContent) {
                targetContent.classList.add('active');
            }
        });
    });
}

function initModals() {
    document.getElementById('btnOpenNewMig')?.addEventListener('click', () => openModal('modalNewMig'));
    document.getElementById('btnOpenExecuteMig')?.addEventListener('click', () => {
        document.getElementById('execMigId').value = activeMigrationId;
        openModal('modalExecuteMig');
    });
    document.getElementById('btnOpenTriggerRecon')?.addEventListener('click', () => {
        document.getElementById('reconMigId').value = activeMigrationId;
        openModal('modalTriggerRecon');
    });

    document.querySelectorAll('[data-close]').forEach(btn => {
        btn.addEventListener('click', () => {
            const modalId = btn.getAttribute('data-close');
            closeModal(modalId);
        });
    });

    document.querySelectorAll('.modal-overlay').forEach(overlay => {
        overlay.addEventListener('click', (e) => {
            if (e.target === overlay) overlay.classList.remove('open');
        });
    });
}

function openModal(modalId) {
    const modal = document.getElementById(modalId);
    if (modal) modal.classList.add('open');
}

function closeModal(modalId) {
    const modal = document.getElementById(modalId);
    if (modal) modal.classList.remove('open');
}

function initEventListeners() {
    document.getElementById('btnRefresh')?.addEventListener('click', refreshAllData);

    // Register new migration
    document.getElementById('btnSubmitNewMig')?.addEventListener('click', async (e) => {
        e.preventDefault();
        try {
            const data = {
                migrationId: document.getElementById('newMigId').value.trim(),
                name: document.getElementById('newMigName').value.trim(),
                sourceType: document.getElementById('newMigSourceType').value,
                sourceIdentifier: document.getElementById('newMigSourceIdentifier').value.trim(),
                targetDomain: document.getElementById('newMigTargetDomain').value,
                batchSize: parseInt(document.getElementById('newMigBatchSize').value, 10),
                totalRecordsExpected: parseInt(document.getElementById('newMigTotalExpected').value, 10)
            };
            await api.createDefinition(data);
            closeModal('modalNewMig');
            activeMigrationId = data.migrationId;
            refreshAllData();
            alert('Migration definition registered successfully');
        } catch (err) {
            alert('Error creating migration definition: ' + err.message);
        }
    });

    // Execute migration batch
    document.getElementById('btnSubmitExecuteMig')?.addEventListener('click', async (e) => {
        e.preventDefault();
        try {
            const migrationId = document.getElementById('execMigId').value.trim();
            const batchSize = parseInt(document.getElementById('execBatchSize').value, 10);
            const maxBatches = parseInt(document.getElementById('execMaxBatches').value, 10);

            const result = await api.executeMigration(migrationId, {
                batchSize,
                maxBatchesToRun: maxBatches,
                executedBy: 'sre-console-user'
            });

            closeModal('modalExecuteMig');
            refreshAllData();
            alert(`Execution completed: ${result.summaryMessage}`);
        } catch (err) {
            alert('Error executing migration batches: ' + err.message);
        }
    });

    // Trigger reconciliation
    document.getElementById('btnSubmitTriggerRecon')?.addEventListener('click', async (e) => {
        e.preventDefault();
        try {
            const migrationId = document.getElementById('reconMigId').value.trim();
            const result = await api.triggerReconciliation({
                migrationId,
                checkFinancialDecimals: true,
                executedBy: 'sre-console-user'
            });

            closeModal('modalTriggerRecon');
            refreshAllData();
            alert(`Reconciliation finished with status: ${result.status}\nFindings: ${result.findings}`);
        } catch (err) {
            alert('Error triggering reconciliation: ' + err.message);
        }
    });

    // Filter records
    document.getElementById('btnFilterRecords')?.addEventListener('click', () => {
        const migId = document.getElementById('recordFilterMigrationId').value.trim() || activeMigrationId;
        const status = document.getElementById('recordFilterStatus').value;
        loadRecords(migId, status);
    });
}

export async function refreshAllData() {
    await Promise.allSettled([
        loadSummary(),
        loadDefinitions(),
        loadBatches(activeMigrationId),
        loadRecords(activeMigrationId),
        loadReconciliations(),
        loadCutovers(),
        loadCatalog()
    ]);
}

async function loadSummary() {
    try {
        const s = await api.fetchDashboardSummary();
        document.getElementById('kpiReconRate').textContent = s.overallReconciliationRate + '%';
        document.getElementById('kpiTotalDefs').textContent = s.totalMigrations;
        document.getElementById('kpiActiveDefsSub').textContent = `${s.activeMigrations} Active / In Progress`;
        document.getElementById('kpiMigratedRecs').textContent = s.totalRecordsMigrated;
        document.getElementById('kpiQuarantinedRecs').textContent = s.totalRecordsQuarantined;
    } catch (e) {
        console.error('Failed to load dashboard summary:', e);
    }
}

async function loadDefinitions() {
    const tbody = document.getElementById('definitionsTbody');
    try {
        const list = await api.fetchDefinitions();
        if (!list || list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;">No migrations registered.</td></tr>';
            return;
        }
        tbody.innerHTML = list.map(d => {
            const statusClass = d.status === 'COMPLETED' ? 'pill-completed' :
                (d.status === 'RUNNING' ? 'pill-running' : 'pill-ready');
            return `
                <tr>
                    <td class="mono"><strong>${escapeHtml(d.migrationId)}</strong></td>
                    <td>${escapeHtml(d.name)}</td>
                    <td><span class="pill pill-info">${escapeHtml(d.sourceType)}</span></td>
                    <td class="mono">${escapeHtml(d.targetDomain)}</td>
                    <td class="mono">${d.batchSize}</td>
                    <td><span class="pill ${statusClass}">${escapeHtml(d.status)}</span></td>
                    <td class="mono">${d.totalRecordsExpected}</td>
                    <td>
                        <button class="btn btn-secondary btn-sm" onclick="window.selectMigration('${escapeHtml(d.migrationId)}')">View</button>
                    </td>
                </tr>
            `;
        }).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" style="color:red; text-align:center;">Error: ${escapeHtml(e.message)}</td></tr>`;
    }
}

window.selectMigration = function(migrationId) {
    activeMigrationId = migrationId;
    loadBatches(migrationId);
    loadRecords(migrationId);
    document.getElementById('recordFilterMigrationId').value = migrationId;
    // Switch to batches tab
    const batchTabBtn = document.querySelector('[data-tab="batchesTab"]');
    if (batchTabBtn) batchTabBtn.click();
};

async function loadBatches(migrationId) {
    const tbody = document.getElementById('batchesTbody');
    try {
        const list = await api.fetchBatches(migrationId);
        if (!list || list.length === 0) {
            tbody.innerHTML = `<tr><td colspan="8" style="text-align:center;">No batches executed yet for [${escapeHtml(migrationId)}].</td></tr>`;
            return;
        }
        tbody.innerHTML = list.map(b => {
            const statusClass = b.status === 'COMPLETED' ? 'pill-completed' : 'pill-paused';
            return `
                <tr>
                    <td class="mono"><strong>${escapeHtml(b.batchId)}</strong></td>
                    <td class="mono">${escapeHtml(b.migrationId)}</td>
                    <td class="mono">#${b.batchSequence}</td>
                    <td><span class="pill ${statusClass}">${escapeHtml(b.status)}</span></td>
                    <td class="mono">${b.recordsProcessed}</td>
                    <td class="mono" style="${b.recordsFailed > 0 ? 'color:var(--mig-danger); font-weight:bold;' : ''}">${b.recordsFailed}</td>
                    <td class="mono">${b.durationMs}ms</td>
                    <td style="font-size:12px;">${new Date(b.completedAt).toLocaleString()}</td>
                </tr>
            `;
        }).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" style="color:red; text-align:center;">Error: ${escapeHtml(e.message)}</td></tr>`;
    }
}

async function loadRecords(migrationId, status = '') {
    const tbody = document.getElementById('recordsTbody');
    try {
        const list = await api.fetchRecords(migrationId, status);
        if (!list || list.length === 0) {
            tbody.innerHTML = `<tr><td colspan="8" style="text-align:center;">No records found for [${escapeHtml(migrationId)}].</td></tr>`;
            return;
        }
        tbody.innerHTML = list.map(r => {
            const statusClass = r.status === 'MIGRATED' ? 'pill-migrated' : 'pill-quarantined';
            return `
                <tr>
                    <td class="mono">${escapeHtml(r.mappingId)}</td>
                    <td class="mono">${escapeHtml(r.migrationId)}</td>
                    <td class="mono"><strong>${escapeHtml(r.sourceRecordId)}</strong></td>
                    <td class="mono">${escapeHtml(r.targetRecordId || '-')}</td>
                    <td class="mono">${escapeHtml(r.tenantId)}</td>
                    <td><span class="pill ${statusClass}">${escapeHtml(r.status)}</span></td>
                    <td class="mono" style="font-size:11px;">${escapeHtml(r.payloadHash ? r.payloadHash.substring(0, 16) + '...' : '')}</td>
                    <td style="font-size:12px; color: ${r.errorMessage ? 'var(--mig-danger)' : 'var(--mig-text-muted)'};">${escapeHtml(r.errorMessage || 'Clean')}</td>
                </tr>
            `;
        }).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" style="color:red; text-align:center;">Error: ${escapeHtml(e.message)}</td></tr>`;
    }
}

async function loadReconciliations() {
    const tbody = document.getElementById('reconciliationsTbody');
    try {
        const list = await api.fetchReconciliations();
        if (!list || list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;">No reconciliations executed yet.</td></tr>';
            return;
        }
        tbody.innerHTML = list.map(rc => {
            const statusClass = rc.status === 'RECONCILED' ? 'pill-reconciled' :
                (rc.status === 'RECONCILED_WITH_APPROVED_EXCEPTIONS' ? 'pill-review' : 'pill-mismatch');
            return `
                <tr>
                    <td class="mono"><strong>${escapeHtml(rc.reconciliationId)}</strong></td>
                    <td class="mono">${escapeHtml(rc.migrationId)}</td>
                    <td class="mono">${rc.sourceCount}</td>
                    <td class="mono">${rc.targetCount}</td>
                    <td class="mono" style="color:var(--mig-success); font-weight:bold;">${rc.matchedCount}</td>
                    <td class="mono" style="${rc.discrepancyCount > 0 ? 'color:var(--mig-danger); font-weight:bold;' : ''}">${rc.discrepancyCount}</td>
                    <td><span class="pill ${statusClass}">${escapeHtml(rc.status)}</span></td>
                    <td style="font-size:12px; max-width:300px;">${escapeHtml(rc.findings)}</td>
                </tr>
            `;
        }).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" style="color:red; text-align:center;">Error: ${escapeHtml(e.message)}</td></tr>`;
    }
}

async function loadCutovers() {
    const tbody = document.getElementById('cutoversTbody');
    try {
        const list = await api.fetchCutovers();
        if (!list || list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;">No cutover records available.</td></tr>';
            return;
        }
        tbody.innerHTML = list.map(c => `
            <tr>
                <td class="mono"><strong>${escapeHtml(c.cutoverId)}</strong></td>
                <td class="mono">${escapeHtml(c.migrationId)}</td>
                <td><span class="pill ${c.readinessStatus === 'APPROVED' ? 'pill-approved' : 'pill-ready'}">${escapeHtml(c.readinessStatus)}</span></td>
                <td>${escapeHtml(c.approvedBy || 'Pending')}</td>
                <td>${escapeHtml(c.twoPersonApprover || 'Pending')}</td>
                <td>${c.isCutoverPermitted ? '<span style="color:var(--mig-success);">&#10003; PERMITTED</span>' : '<span style="color:var(--mig-danger);">&#10007; BLOCKED</span>'}</td>
                <td style="font-size:12px;">${escapeHtml(c.cutoverNotes || '-')}</td>
            </tr>
        `).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="7" style="color:red; text-align:center;">Error: ${escapeHtml(e.message)}</td></tr>`;
    }
}

async function loadCatalog() {
    try {
        const cat = await api.fetchCatalog();
        document.getElementById('archModuleTitle').textContent = `${cat.title} (${cat.version})`;
        document.getElementById('archModuleDesc').textContent = `Phase: ${cat.phase} &bull; Roadmap Module: ${cat.module}`;

        const invContainer = document.getElementById('invariantsList');
        if (cat.invariants) {
            invContainer.innerHTML = cat.invariants.map(inv => `
                <div style="background: rgba(2, 6, 23, 0.4); border-left: 3px solid var(--mig-primary); padding: 12px 16px; border-radius: 0 6px 6px 0;">
                    <div style="font-weight: 600; color: var(--mig-primary); font-family: var(--font-mono); font-size: 13px;">${escapeHtml(inv.id)}: ${escapeHtml(inv.name)}</div>
                    <div style="font-size: 12px; color: var(--mig-text-muted); margin-top: 4px;">${escapeHtml(inv.description)}</div>
                </div>
            `).join('');
        }
    } catch (e) {
        console.error('Failed to load catalog:', e);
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

