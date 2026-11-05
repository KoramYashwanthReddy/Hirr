/**
 * HirrApp Super Admin - Messaging Reliability & DLQ Dashboard Controller (Module 36)
 */
document.addEventListener('DOMContentLoaded', () => {
    initMessagingDashboard();
});

let currentDlqPage = 0;
let currentReconPage = 0;
let activeDlqItem = null;

function initMessagingDashboard() {
    setupTabs();
    loadSummary();
    loadDlqList();
    loadBackpressure();
    loadReconciliationRuns();

    // Event listeners
    document.getElementById('dlqStatusFilter')?.addEventListener('change', () => { currentDlqPage = 0; loadDlqList(); });
    document.getElementById('dlqCategoryFilter')?.addEventListener('change', () => { currentDlqPage = 0; loadDlqList(); });
    document.getElementById('refreshSummaryBtn')?.addEventListener('click', () => { loadSummary(); loadBackpressure(); });
    document.getElementById('triggerReconBtn')?.addEventListener('click', openTriggerReconModal);
    document.getElementById('confirmReconBtn')?.addEventListener('click', executeTriggerRecon);
    document.getElementById('confirmReplayBtn')?.addEventListener('click', executeSingleReplay);
    document.getElementById('previewReplayBtn')?.addEventListener('click', executePreviewReplay);
}

function setupTabs() {
    const tabs = document.querySelectorAll('.tab-btn');
    tabs.forEach(btn => {
        btn.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            document.querySelectorAll('.tab-content').forEach(c => c.classList.remove('active'));

            btn.classList.add('active');
            const target = btn.getAttribute('data-target');
            document.getElementById(target)?.classList.add('active');

            if (target === 'tab-backpressure') loadBackpressure();
            if (target === 'tab-reconciliation') loadReconciliationRuns();
            if (target === 'tab-dlq') loadDlqList();
        });
    });
}

async function loadSummary() {
    try {
        const res = await MessagingApi.fetchSummary();
        if (res && res.success && res.data) {
            const data = res.data;
            document.getElementById('brokerStatusBadge').textContent = data.brokerStatus;
            document.getElementById('brokerStatusBadge').className = `badge badge-${data.brokerStatus === 'UP' ? 'success' : data.brokerStatus === 'DEGRADED' ? 'warning' : 'danger'}`;
            document.getElementById('outboxPendingCount').textContent = data.outboxPendingCount;
            document.getElementById('dlqActiveCount').textContent = data.dlqActiveCount;
            document.getElementById('reconciliationStatusText').textContent = data.lastReconciliationStatus;
            document.getElementById('backpressureStatusText').textContent = data.backpressureActive ? 'THROTTLED' : 'HEALTHY';
            document.getElementById('backpressureStatusText').className = `stat-card-value ${data.backpressureActive ? 'text-danger' : 'text-success'}`;
        }
    } catch (err) {
        console.error('Failed to load messaging summary:', err);
    }
}

async function loadDlqList() {
    const tbody = document.getElementById('dlqTableBody');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="7" class="text-center">Loading DLQ messages...</td></tr>';

    const status = document.getElementById('dlqStatusFilter')?.value || '';
    const category = document.getElementById('dlqCategoryFilter')?.value || '';

    try {
        const res = await MessagingApi.fetchDeadLetters({ page: currentDlqPage, size: 15, status, category });
        if (!res || !res.success || !res.data || !res.data.content || res.data.content.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" class="text-center text-muted">No dead-letter messages found matching criteria.</td></tr>';
            return;
        }

        tbody.innerHTML = '';
        res.data.content.forEach(item => {
            const tr = document.createElement('tr');
            tr.innerHTML = `
                <td><code>${escapeHtml(item.id.substring(0, 8))}...</code></td>
                <td><strong>${escapeHtml(item.eventType)}</strong></td>
                <td><span class="badge ${getCategoryBadgeClass(item.failureCategory)}">${escapeHtml(item.failureCategory)}</span></td>
                <td><span class="badge ${getStatusBadgeClass(item.status)}">${escapeHtml(item.status)}</span></td>
                <td>${item.attemptCount} / ${item.replayCount}</td>
                <td>${item.createdAt ? new Date(item.createdAt).toLocaleString() : '-'}</td>
                <td>
                    <button class="btn btn-secondary btn-sm" onclick="openDetailsModal('${item.id}')">Inspect</button>
                    ${item.status !== 'REPLAYED' && item.status !== 'DISCARDED' ? `
                        <button class="btn btn-primary btn-sm" onclick="openReplayModal('${item.id}')">Replay</button>
                        <button class="btn btn-warning btn-sm" onclick="quarantineItem('${item.id}')">Quarantine</button>
                        <button class="btn btn-danger btn-sm" onclick="discardItem('${item.id}')">Discard</button>
                    ` : ''}
                </td>
            `;
            tbody.appendChild(tr);
        });
    } catch (err) {
        console.error('Failed to load DLQ list:', err);
        tbody.innerHTML = '<tr><td colspan="7" class="text-center text-danger">Error loading DLQ messages.</td></tr>';
    }
}

async function loadBackpressure() {
    try {
        const res = await MessagingApi.fetchBackpressureStatus();
        if (res && res.success && res.data) {
            const bp = res.data;
            document.getElementById('activeInFlightCount').textContent = bp.activeInFlightMessages;
            document.getElementById('maxConcurrencyLimit').textContent = bp.maxConcurrencyLimit;
            document.getElementById('loadFactorGauge').textContent = `${(bp.currentLoadFactor * 100).toFixed(1)}%`;
            document.getElementById('dbHealthBadge').textContent = bp.databaseHealthy ? 'HEALTHY' : 'UNHEALTHY';
            document.getElementById('dbHealthBadge').className = `badge badge-${bp.databaseHealthy ? 'success' : 'danger'}`;
            document.getElementById('redisHealthBadge').textContent = bp.redisHealthy ? 'HEALTHY' : 'UNHEALTHY';
            document.getElementById('redisHealthBadge').className = `badge badge-${bp.redisHealthy ? 'success' : 'danger'}`;

            renderConsumerControls(bp);
        }
    } catch (err) {
        console.error('Failed to load backpressure metrics:', err);
    }
}

function renderConsumerControls(bp) {
    const container = document.getElementById('consumerControlsContainer');
    if (!container) return;
    container.innerHTML = '';

    const pausedSet = new Set(bp.pausedConsumers || []);
    const consumers = ['notifications', 'automation_rules', 'billing_sync', 'search_indexer', 'recruitment_webhooks'];

    consumers.forEach(group => {
        const isPaused = pausedSet.has(group.toLowerCase());
        const inFlight = (bp.consumerInFlightCounts && bp.consumerInFlightCounts[group.toLowerCase()]) || 0;

        const card = document.createElement('div');
        card.className = 'stat-card';
        card.style.display = 'flex';
        card.style.justifyContent = 'space-between';
        card.style.alignItems = 'center';
        card.style.marginBottom = '12px';

        card.innerHTML = `
            <div>
                <strong style="font-size: 15px;">${group}</strong>
                <div style="font-size: 12px; color: var(--text-secondary); margin-top: 4px;">
                    In-flight: <strong>${inFlight}</strong> | Status: <span class="badge ${isPaused ? 'badge-danger' : 'badge-success'}">${isPaused ? 'PAUSED' : 'ACTIVE'}</span>
                </div>
            </div>
            <div>
                ${isPaused ? `
                    <button class="btn btn-primary btn-sm" onclick="resumeConsumerGroup('${group}')">Resume</button>
                ` : `
                    <button class="btn btn-warning btn-sm" onclick="pauseConsumerGroup('${group}')">Pause</button>
                `}
            </div>
        `;
        container.appendChild(card);
    });
}

async function pauseConsumerGroup(group) {
    const reason = prompt(`Reason for pausing consumer group [${group}]:`);
    if (!reason) return;
    try {
        await MessagingApi.pauseConsumer(group, reason);
        alert(`Consumer group [${group}] paused.`);
        loadBackpressure();
    } catch (err) {
        alert('Failed to pause consumer: ' + err.message);
    }
}

async function resumeConsumerGroup(group) {
    if (!confirm(`Resume consumer group [${group}]?`)) return;
    try {
        await MessagingApi.resumeConsumer(group);
        alert(`Consumer group [${group}] resumed.`);
        loadBackpressure();
    } catch (err) {
        alert('Failed to resume consumer: ' + err.message);
    }
}

async function loadReconciliationRuns() {
    const tbody = document.getElementById('reconRunsTableBody');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="7" class="text-center">Loading reconciliation runs...</td></tr>';

    try {
        const res = await MessagingApi.fetchReconciliationRuns({ page: currentReconPage, size: 10 });
        if (!res || !res.success || !res.data || !res.data.content || res.data.content.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" class="text-center text-muted">No reconciliation runs recorded.</td></tr>';
            return;
        }

        tbody.innerHTML = '';
        res.data.content.forEach(run => {
            const tr = document.createElement('tr');
            tr.innerHTML = `
                <td><code>${escapeHtml(run.runId)}</code></td>
                <td><span class="badge ${run.status === 'COMPLETED' ? 'badge-success' : run.status === 'COMPLETED_WITH_INCONSISTENCIES' ? 'badge-warning' : 'badge-danger'}">${run.status}</span></td>
                <td>${run.recordsInspected || 0}</td>
                <td>${run.inconsistentCount || 0}</td>
                <td>${run.repairedCount || 0}</td>
                <td>${run.startedAt ? new Date(run.startedAt).toLocaleString() : '-'}</td>
                <td>
                    <button class="btn btn-secondary btn-sm" onclick="viewReconciliationDetails('${run.runId}')">Inspect Items</button>
                </td>
            `;
            tbody.appendChild(tr);
        });
    } catch (err) {
        console.error('Failed to load reconciliation runs:', err);
        tbody.innerHTML = '<tr><td colspan="7" class="text-center text-danger">Error loading runs.</td></tr>';
    }
}

async function viewReconciliationDetails(runId) {
    const modal = document.getElementById('reconDetailsModal');
    const container = document.getElementById('reconItemsList');
    if (!modal || !container) return;

    container.innerHTML = '<p class="text-muted">Loading run inconsistencies...</p>';
    modal.classList.add('show');

    try {
        const res = await MessagingApi.fetchRunItems(runId);
        if (!res || !res.success || !res.data || res.data.length === 0) {
            container.innerHTML = '<div class="alert alert-success">Zero inconsistencies detected in this run. System state is perfectly aligned.</div>';
            return;
        }

        let html = `
            <table class="data-table">
                <thead>
                    <tr>
                        <th>Type</th>
                        <th>Severity</th>
                        <th>Event ID</th>
                        <th>Action</th>
                        <th>Status</th>
                        <th>Action</th>
                    </tr>
                </thead>
                <tbody>
        `;

        res.data.forEach(item => {
            html += `
                <tr>
                    <td><code>${escapeHtml(item.inconsistencyType)}</code></td>
                    <td><span class="badge ${item.severity === 'CRITICAL' ? 'badge-danger' : 'badge-warning'}">${item.severity}</span></td>
                    <td><code>${escapeHtml(item.eventId || '-')}</code></td>
                    <td>${escapeHtml(item.repairAction)}</td>
                    <td><span class="badge ${item.repairStatus === 'REPAIRED' ? 'badge-success' : 'badge-warning'}">${item.repairStatus}</span></td>
                    <td>
                        ${item.repairStatus !== 'REPAIRED' ? `
                            <button class="btn btn-primary btn-sm" onclick="executeItemRepair(${item.id})">Repair</button>
                        ` : '<span class="text-muted">Repaired</span>'}
                    </td>
                </tr>
            `;
        });

        html += '</tbody></table>';
        container.innerHTML = html;
    } catch (err) {
        container.innerHTML = '<p class="text-danger">Failed to fetch run items: ' + err.message + '</p>';
    }
}

async function executeItemRepair(itemId) {
    try {
        await MessagingApi.repairReconciliationItem(itemId);
        alert('Item repaired successfully.');
        loadReconciliationRuns();
        closeModal('reconDetailsModal');
    } catch (err) {
        alert('Repair failed: ' + err.message);
    }
}

function openTriggerReconModal() {
    document.getElementById('triggerReconModal')?.classList.add('show');
}

async function executeTriggerRecon() {
    const justification = document.getElementById('reconJustificationInput')?.value;
    if (!justification || justification.trim().length === 0) {
        alert('Justification is mandatory.');
        return;
    }
    const scope = document.getElementById('reconScopeSelect')?.value || 'GLOBAL';
    const lookback = parseInt(document.getElementById('reconLookbackInput')?.value || '1440', 10);
    const autoRepair = document.getElementById('reconAutoRepairCheck')?.checked ?? true;

    try {
        await MessagingApi.triggerReconciliation(scope, lookback, autoRepair, justification);
        alert('Reconciliation run started.');
        closeModal('triggerReconModal');
        loadReconciliationRuns();
        loadSummary();
    } catch (err) {
        alert('Failed to trigger reconciliation: ' + err.message);
    }
}

// DLQ Actions
async function openDetailsModal(id) {
    try {
        const res = await MessagingApi.fetchDeadLetterDetails(id);
        if (res && res.success && res.data) {
            const data = res.data;
            document.getElementById('dlqDetailEventId').textContent = data.eventId;
            document.getElementById('dlqDetailType').textContent = data.eventType;
            document.getElementById('dlqDetailCategory').textContent = data.failureCategory;
            document.getElementById('dlqDetailReason').textContent = data.failureReason || 'N/A';
            document.getElementById('dlqDetailPayload').textContent = data.payload || '{}';
            document.getElementById('dlqDetailsModal')?.classList.add('show');
        }
    } catch (err) {
        alert('Failed to load message details: ' + err.message);
    }
}

async function openReplayModal(id) {
    activeDlqItem = id;
    document.getElementById('replayDlqId').textContent = id;
    document.getElementById('replayReasonInput').value = '';
    document.getElementById('sideEffectsContainer').style.display = 'none';
    document.getElementById('replayModal')?.classList.add('show');

    // Automatically trigger dry-run preview
    executePreviewReplay();
}

async function executePreviewReplay() {
    if (!activeDlqItem) return;
    try {
        const res = await MessagingApi.previewReplay(activeDlqItem);
        if (res && res.success && res.data) {
            const preview = res.data;
            const container = document.getElementById('sideEffectsContainer');
            const list = document.getElementById('sideEffectsList');
            list.innerHTML = '';

            if (preview.potentialSideEffects && preview.potentialSideEffects.length > 0) {
                preview.potentialSideEffects.forEach(se => {
                    const li = document.createElement('li');
                    li.textContent = se;
                    list.appendChild(li);
                });
                container.style.display = 'block';
            } else {
                container.style.display = 'none';
            }
        }
    } catch (err) {
        console.warn('Dry-run preview failed:', err);
    }
}

async function executeSingleReplay() {
    if (!activeDlqItem) return;
    const reason = document.getElementById('replayReasonInput')?.value;
    if (!reason || reason.trim().length === 0) {
        alert('Operational reason / justification is mandatory.');
        return;
    }

    try {
        const res = await MessagingApi.replaySingle(activeDlqItem, reason, false);
        alert(res.message || 'Message replayed successfully.');
        closeModal('replayModal');
        loadDlqList();
        loadSummary();
    } catch (err) {
        alert('Replay failed: ' + err.message);
    }
}

async function quarantineItem(id) {
    const reason = prompt('Reason for quarantining this message:');
    if (!reason) return;
    try {
        await MessagingApi.quarantineMessage(id, reason);
        alert('Message quarantined.');
        loadDlqList();
        loadSummary();
    } catch (err) {
        alert('Quarantine failed: ' + err.message);
    }
}

async function discardItem(id) {
    const reason = prompt('Reason for discarding poison message:');
    if (!reason) return;
    try {
        await MessagingApi.discardMessage(id, reason);
        alert('Message discarded.');
        loadDlqList();
        loadSummary();
    } catch (err) {
        alert('Discard failed: ' + err.message);
    }
}

function closeModal(id) {
    document.getElementById(id)?.classList.remove('show');
}

function getCategoryBadgeClass(category) {
    switch (category) {
        case 'TRANSIENT': return 'badge-info';
        case 'PERMANENT_SCHEMA_VIOLATION': return 'badge-danger';
        case 'PERMANENT_PAYLOAD_CORRUPT': return 'badge-danger';
        case 'BUSINESS_RULE_VIOLATION': return 'badge-warning';
        case 'DEPENDENCY_OUTAGE': return 'badge-warning';
        case 'SECURITY_VIOLATION': return 'badge-danger';
        default: return 'badge-neutral';
    }
}

function getStatusBadgeClass(status) {
    switch (status) {
        case 'DEAD_LETTERED': return 'badge-danger';
        case 'QUARANTINED': return 'badge-warning';
        case 'REPLAY_PENDING': return 'badge-info';
        case 'REPLAYING': return 'badge-info';
        case 'REPLAYED': return 'badge-success';
        case 'DISCARDED': return 'badge-neutral';
        default: return 'badge-neutral';
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return str.replace(/&/g, '&amp;')
              .replace(/</g, '&lt;')
              .replace(/>/g, '&gt;')
              .replace(/"/g, '&quot;')
              .replace(/'/g, '&#039;');
}

window.openDetailsModal = openDetailsModal;
window.openReplayModal = openReplayModal;
window.quarantineItem = quarantineItem;
window.discardItem = discardItem;
window.closeModal = closeModal;
window.executeItemRepair = executeItemRepair;
window.viewReconciliationDetails = viewReconciliationDetails;
window.pauseConsumerGroup = pauseConsumerGroup;
window.resumeConsumerGroup = resumeConsumerGroup;

