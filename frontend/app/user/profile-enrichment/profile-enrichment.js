/**
 * HirrApp Resume Intelligence Module 16 — Profile Auto-Enrichment Controller
 */

import { ProfileEnrichmentApi } from './profile-enrichment.api.js';

document.addEventListener('DOMContentLoaded', () => {
    initEnrichmentWorkspace();
});

let currentEnrichmentId = null;
let allFieldChanges = [];
let allConflicts = [];
let activeConflictToResolve = null;

async function initEnrichmentWorkspace() {
    setupTabNavigation();
    setupEventHandlers();

    const urlParams = new URLSearchParams(window.location.search);
    const stagingId = urlParams.get('stagingId');
    const enrichmentId = urlParams.get('enrichmentId');

    if (enrichmentId) {
        currentEnrichmentId = Number(enrichmentId);
    }

    if (stagingId && !enrichmentId) {
        await handleAutoTriggerFromStaging(stagingId);
    } else {
        await refreshAllData();
    }
}

async function handleAutoTriggerFromStaging(stagingId) {
    showAlert('Running profile auto-enrichment against approved resume data...', 'info');
    try {
        const op = await ProfileEnrichmentApi.triggerEnrichment(stagingId);
        currentEnrichmentId = op.id;
        showAlert(`Enrichment completed successfully (${op.status}). ${op.fieldsAddedCount} fields added, ${op.conflictsCount} conflicts detected.`, 'success');
    } catch (err) {
        showAlert(`Enrichment trigger note: ${err.message}`, 'info');
    }
    await refreshAllData();
}

async function refreshAllData() {
    await Promise.allSettled([
        loadSummaryMetrics(),
        loadCurrentEnrichment(),
        loadUnresolvedConflicts(),
        loadEnrichmentHistory()
    ]);
}

async function loadSummaryMetrics() {
    try {
        const summary = await ProfileEnrichmentApi.getSummary();
        if (!summary) return;

        setText('stat-total-enrichments', summary.totalEnrichmentsCount ?? 0);
        setText('stat-fields-examined', summary.totalFieldsExamined ?? 0);
        setText('stat-fields-added', summary.totalFieldsAdded ?? 0);
        setText('stat-unresolved-conflicts', summary.unresolvedConflictsCount ?? 0);
        setText('stat-duplicates-skipped', summary.totalDuplicatesSkipped ?? 0);

        const statusContainer = document.getElementById('status-badge-container');
        if (statusContainer && summary.lastEnrichmentStatus) {
            statusContainer.innerHTML = createStatusBadge(summary.lastEnrichmentStatus);
        }
    } catch (err) {
        console.error('Failed to load enrichment summary', err);
    }
}

async function loadCurrentEnrichment() {
    try {
        let op = null;
        if (currentEnrichmentId) {
            op = await ProfileEnrichmentApi.getEnrichmentById(currentEnrichmentId);
        } else {
            op = await ProfileEnrichmentApi.getLatestEnrichment();
        }

        if (op) {
            currentEnrichmentId = op.id;
            await loadFieldChanges(op.id);
        } else {
            renderEmptyFieldChanges('No profile enrichment operations found. Approve a resume review to run auto-enrichment.');
        }
    } catch (err) {
        console.error('Failed to load current enrichment', err);
        renderEmptyFieldChanges('Unable to load field changes.');
    }
}

async function loadFieldChanges(enrichmentId) {
    try {
        allFieldChanges = await ProfileEnrichmentApi.getFieldChanges(enrichmentId) || [];
        setText('count-changes', allFieldChanges.length);
        renderFieldChangesTable(allFieldChanges);
    } catch (err) {
        console.error('Failed to load field changes', err);
        renderEmptyFieldChanges('Failed to load field changes.');
    }
}

function renderFieldChangesTable(changes) {
    const tbody = document.getElementById('tbody-field-changes');
    if (!tbody) return;

    if (!changes || changes.length === 0) {
        tbody.innerHTML = `<tr><td colspan="6" class="text-center text-muted py-4">No field comparison records match the selected filter.</td></tr>`;
        return;
    }

    tbody.innerHTML = changes.map(ch => {
        const badge = createChangeTypeBadge(ch.changeType);
        const prevVal = ch.previousValue ? escapeHtml(ch.previousValue) : '<span class="text-muted">(empty)</span>';
        const propVal = ch.proposedValue ? escapeHtml(ch.proposedValue) : '<span class="text-muted">(none)</span>';
        const appliedVal = ch.appliedValue ? escapeHtml(ch.appliedValue) : '<span class="text-muted">(skipped)</span>';

        return `
            <tr>
                <td><strong>${escapeHtml(ch.sectionName)}</strong></td>
                <td><code>${escapeHtml(ch.fieldIdentifier)}</code></td>
                <td>${prevVal}</td>
                <td>${propVal}</td>
                <td><strong>${appliedVal}</strong></td>
                <td>${badge}</td>
            </tr>
        `;
    }).join('');
}

function renderEmptyFieldChanges(message) {
    const tbody = document.getElementById('tbody-field-changes');
    if (tbody) {
        tbody.innerHTML = `<tr><td colspan="6" class="text-center text-muted py-4">${escapeHtml(message)}</td></tr>`;
    }
    setText('count-changes', '0');
}

async function loadUnresolvedConflicts() {
    try {
        allConflicts = await ProfileEnrichmentApi.getUnresolvedConflicts() || [];
        setText('count-conflicts', allConflicts.length);
        renderConflictsList(allConflicts);
    } catch (err) {
        console.error('Failed to load conflicts', err);
        const container = document.getElementById('conflicts-container');
        if (container) {
            container.innerHTML = `<div class="text-center text-muted py-4">Failed to load conflicts.</div>`;
        }
    }
}

function renderConflictsList(conflicts) {
    const container = document.getElementById('conflicts-container');
    if (!container) return;

    if (!conflicts || conflicts.length === 0) {
        container.innerHTML = `
            <div class="text-center text-muted py-4">
                <span style="font-size: 2rem;">&#9989;</span><br>
                <strong>No Unresolved Conflicts!</strong><br>
                All resume values have been reconciled cleanly with your candidate profile.
            </div>
        `;
        return;
    }

    container.innerHTML = conflicts.map(c => `
        <div class="conflict-card" data-conflict-id="${c.id}">
            <div class="conflict-card-header">
                <div class="conflict-field-info">
                    Section: ${escapeHtml(c.sectionName)} &bull; Field: <code>${escapeHtml(c.fieldIdentifier)}</code>
                </div>
                <span class="badge badge-warning">${escapeHtml(c.conflictCategory || 'DISCREPANCY')}</span>
            </div>
            <div class="comparison-grid">
                <div class="comparison-card existing-card">
                    <div class="comparison-card-title">&#128100; Current Profile Value</div>
                    <div class="comparison-card-val">${escapeHtml(c.existingValue || '(Empty)')}</div>
                </div>
                <div class="comparison-card proposed-card">
                    <div class="comparison-card-title">&#128196; Approved Resume Value</div>
                    <div class="comparison-card-val">${escapeHtml(c.proposedValue || '(None)')}</div>
                </div>
            </div>
            <div class="conflict-card-actions">
                <button type="button" class="btn btn-primary btn-sm btn-resolve-conflict" data-conflict-id="${c.id}">
                    Resolve Discrepancy &rarr;
                </button>
            </div>
        </div>
    `).join('');

    // Attach click listeners to conflict action buttons
    container.querySelectorAll('.btn-resolve-conflict').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const conflictId = Number(e.currentTarget.dataset.conflictId);
            openResolveModal(conflictId);
        });
    });
}

async function loadEnrichmentHistory() {
    try {
        const history = await ProfileEnrichmentApi.listEnrichmentHistory() || [];
        renderHistoryTable(history);
    } catch (err) {
        console.error('Failed to load history', err);
        const tbody = document.getElementById('tbody-enrichment-history');
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="8" class="text-center text-muted py-4">Failed to load enrichment history.</td></tr>`;
        }
    }
}

function renderHistoryTable(history) {
    const tbody = document.getElementById('tbody-enrichment-history');
    if (!tbody) return;

    if (!history || history.length === 0) {
        tbody.innerHTML = `<tr><td colspan="8" class="text-center text-muted py-4">No enrichment history recorded yet.</td></tr>`;
        return;
    }

    tbody.innerHTML = history.map(op => `
        <tr>
            <td><code>${escapeHtml(op.enrichmentKey)}</code></td>
            <td>Staging #${op.stagingId || '-'}</td>
            <td>${createStatusBadge(op.status)}</td>
            <td>${op.fieldsExaminedCount}</td>
            <td><strong class="text-success">+${op.fieldsAddedCount}</strong></td>
            <td>${op.conflictsCount > 0 ? `<span class="badge badge-warning">${op.conflictsCount}</span>` : '0'}</td>
            <td>${formatDate(op.createdAt)}</td>
            <td>
                <button type="button" class="btn btn-secondary btn-sm btn-view-history-op" data-enrichment-id="${op.id}">
                    View Changes
                </button>
            </td>
        </tr>
    `).join('');

    tbody.querySelectorAll('.btn-view-history-op').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const id = Number(e.currentTarget.dataset.enrichmentId);
            currentEnrichmentId = id;
            switchTab('changes');
            await loadFieldChanges(id);
        });
    });
}

function openResolveModal(conflictId) {
    const conflict = allConflicts.find(c => c.id === conflictId);
    if (!conflict) return;

    activeConflictToResolve = conflict;

    setText('modal-section', conflict.sectionName);
    setText('modal-field', conflict.fieldIdentifier);
    setText('modal-category', conflict.conflictCategory || 'VALUE_DISCREPANCY');
    setText('modal-existing-val', conflict.existingValue || '(Empty)');
    setText('modal-proposed-val', conflict.proposedValue || '(None)');

    const customInput = document.getElementById('custom-edit-val');
    if (customInput) customInput.value = conflict.proposedValue || '';

    const notesInput = document.getElementById('modal-notes');
    if (notesInput) notesInput.value = '';

    // Reset radio selection to KEEP_EXISTING
    const defaultRadio = document.querySelector('input[name="res-action"][value="KEEP_EXISTING"]');
    if (defaultRadio) defaultRadio.checked = true;

    toggleCustomValVisibility(false);

    const modal = document.getElementById('conflict-modal');
    if (modal) modal.classList.remove('d-none');
}

function closeResolveModal() {
    activeConflictToResolve = null;
    const modal = document.getElementById('conflict-modal');
    if (modal) modal.classList.add('d-none');
}

async function handleConfirmResolve() {
    if (!activeConflictToResolve) return;

    const selectedRadio = document.querySelector('input[name="res-action"]:checked');
    const action = selectedRadio ? selectedRadio.value : 'KEEP_EXISTING';
    const notes = document.getElementById('modal-notes')?.value || '';
    const customVal = document.getElementById('custom-edit-val')?.value || '';

    const payload = {
        action: action,
        resolutionNotes: notes
    };

    if (action === 'EDIT_AND_APPLY') {
        if (!customVal.trim()) {
            alert('Please provide a custom value to apply.');
            return;
        }
        payload.customValue = customVal.trim();
    }

    try {
        await ProfileEnrichmentApi.resolveConflict(activeConflictToResolve.id, payload);
        closeResolveModal();
        showAlert(`Conflict resolved successfully (${action}).`, 'success');
        await refreshAllData();
    } catch (err) {
        alert(`Failed to resolve conflict: ${err.message}`);
    }
}

function setupTabNavigation() {
    const tabBtns = document.querySelectorAll('.tab-btn');
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            const tabName = btn.id.replace('tab-', '');
            switchTab(tabName);
        });
    });
}

function switchTab(tabName) {
    document.querySelectorAll('.tab-btn').forEach(b => {
        const isActive = b.id === `tab-${tabName}`;
        b.classList.toggle('active', isActive);
        b.setAttribute('aria-selected', isActive);
    });

    document.querySelectorAll('.tab-pane').forEach(p => {
        const isActive = p.id === `view-${tabName}`;
        p.classList.toggle('active', isActive);
        p.classList.toggle('d-none', !isActive);
    });
}

function setupEventHandlers() {
    document.getElementById('btn-refresh')?.addEventListener('click', () => {
        refreshAllData();
    });

    document.getElementById('filter-change-type')?.addEventListener('change', (e) => {
        const filter = e.target.value;
        if (filter === 'ALL') {
            renderFieldChangesTable(allFieldChanges);
        } else {
            const filtered = allFieldChanges.filter(c => c.changeType === filter);
            renderFieldChangesTable(filtered);
        }
    });

    document.getElementById('btn-close-modal')?.addEventListener('click', closeResolveModal);
    document.getElementById('btn-cancel-modal')?.addEventListener('click', closeResolveModal);
    document.getElementById('btn-confirm-resolve')?.addEventListener('click', handleConfirmResolve);

    document.querySelectorAll('input[name="res-action"]').forEach(radio => {
        radio.addEventListener('change', (e) => {
            toggleCustomValVisibility(e.target.value === 'EDIT_AND_APPLY');
        });
    });
}

function toggleCustomValVisibility(show) {
    const container = document.getElementById('custom-val-container');
    if (container) {
        container.classList.toggle('d-none', !show);
    }
}

function createChangeTypeBadge(changeType) {
    switch (changeType) {
        case 'FIELD_ADDED':
        case 'RECORD_ADDED':
            return '<span class="badge badge-success">Added</span>';
        case 'FIELD_UPDATED':
            return '<span class="badge badge-info">Updated</span>';
        case 'EQUIVALENT_SKIPPED':
            return '<span class="badge badge-secondary">Duplicate Skipped</span>';
        case 'PRESERVED_EXISTING':
            return '<span class="badge badge-secondary">Preserved</span>';
        case 'CONFLICT_CREATED':
            return '<span class="badge badge-warning">Conflict</span>';
        default:
            return `<span class="badge badge-secondary">${escapeHtml(changeType || 'UNKNOWN')}</span>`;
    }
}

function createStatusBadge(status) {
    switch (status) {
        case 'COMPLETED':
            return '<span class="badge badge-success">Completed</span>';
        case 'COMPLETED_WITH_CONFLICTS':
            return '<span class="badge badge-warning">Conflicts Present</span>';
        case 'PROCESSING':
            return '<span class="badge badge-info">Processing</span>';
        case 'FAILED':
            return '<span class="badge badge-danger">Failed</span>';
        default:
            return `<span class="badge badge-secondary">${escapeHtml(status || 'PENDING')}</span>`;
    }
}

function showAlert(message, type = 'info') {
    const box = document.getElementById('enrichment-alert-box');
    if (!box) return;
    box.className = `enrichment-alert-box alert-${type}`;
    box.textContent = message;
    box.classList.remove('d-none');
    setTimeout(() => {
        box.classList.add('d-none');
    }, 6000);
}

function setText(id, text) {
    const el = document.getElementById(id);
    if (el) el.textContent = text;
}

function escapeHtml(str) {
    if (str == null) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function formatDate(iso) {
    if (!iso) return '-';
    try {
        const d = new Date(iso);
        return d.toLocaleDateString() + ' ' + d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    } catch (_) {
        return iso;
    }
}

