/**
 * HirrApp — Reliable Processing Console UI Logic (Module 129)
 */
document.addEventListener('DOMContentLoaded', () => {
    initProcessingConsole();
});

let currentJobs = [];
let currentOutbox = [];
let currentLocks = [];
let currentDeadLetters = [];
let selectedJobId = null;
let selectedDlqId = null;

async function initProcessingConsole() {
    setupTabNavigation();
    setupEventListeners();
    await loadSummary();
    await loadJobs();
}

function setupTabNavigation() {
    const tabBtns = document.querySelectorAll('.tab-btn');
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            tabBtns.forEach(b => b.classList.remove('active'));
            document.querySelectorAll('.tab-content').forEach(c => c.classList.remove('active'));

            btn.classList.add('active');
            const targetId = btn.getAttribute('data-tab');
            const targetContent = document.getElementById(targetId);
            if (targetContent) {
                targetContent.classList.add('active');
            }

            if (targetId === 'tab-jobs') {
                loadJobs();
            } else if (targetId === 'tab-outbox') {
                loadOutbox();
            } else if (targetId === 'tab-locks') {
                loadScheduledLocks();
            } else if (targetId === 'tab-dlq') {
                loadDeadLetters();
            }
        });
    });
}

function setupEventListeners() {
    const statusFilter = document.getElementById('filter-status');
    if (statusFilter) {
        statusFilter.addEventListener('change', () => loadJobs());
    }

    const btnRefresh = document.getElementById('btn-refresh');
    if (btnRefresh) {
        btnRefresh.addEventListener('click', async () => {
            await loadSummary();
            await loadJobs();
        });
    }

    const btnEnqueue = document.getElementById('btn-enqueue-job');
    if (btnEnqueue) {
        btnEnqueue.addEventListener('click', openEnqueueModal);
    }

    const btnPublishOutbox = document.getElementById('btn-publish-outbox');
    if (btnPublishOutbox) {
        btnPublishOutbox.addEventListener('click', openPublishOutboxModal);
    }

    document.querySelectorAll('.modal-close-btn').forEach(btn => {
        btn.addEventListener('click', closeAllModals);
    });
}

async function loadSummary() {
    try {
        const summary = await ProcessingApi.getSummary();
        if (!summary) return;

        document.getElementById('kpi-queued').textContent = summary.queuedJobs || 0;
        document.getElementById('kpi-running').textContent = (summary.runningJobs || 0) + (summary.claimedJobs || 0);
        document.getElementById('kpi-succeeded').textContent = summary.succeededJobs || 0;
        document.getElementById('kpi-retry-wait').textContent = summary.retryWaitJobs || 0;
        document.getElementById('kpi-dead-letter').textContent = summary.deadLetteredJobs || 0;
        document.getElementById('kpi-outbox-pending').textContent = summary.pendingOutboxEvents || 0;
    } catch (e) {
        console.error('Failed to load processing summary:', e);
    }
}

async function loadJobs() {
    try {
        const status = document.getElementById('filter-status')?.value || '';
        const jobs = await ProcessingApi.listJobs({ status });
        currentJobs = jobs || [];
        renderJobsTable(currentJobs);
    } catch (e) {
        console.error('Failed to load jobs:', e);
    }
}

function renderJobsTable(jobs) {
    const tbody = document.getElementById('jobs-table-body');
    if (!tbody) return;

    if (!jobs || jobs.length === 0) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: var(--text-muted); padding: 32px;">No background jobs recorded.</td></tr>`;
        return;
    }

    tbody.innerHTML = jobs.map(job => {
        const statusBadge = getStatusBadge(job.status);
        const attemptsDisplay = `${job.attemptCount} / ${job.maxAttempts}`;
        const formattedDate = new Date(job.createdAt).toLocaleString();

        return `
            <tr>
                <td><strong>${escapeHtml(job.jobId)}</strong></td>
                <td>${escapeHtml(job.jobType)}</td>
                <td><span style="font-weight: 600;">P${job.priority}</span></td>
                <td>${statusBadge}</td>
                <td>${attemptsDisplay}</td>
                <td>${escapeHtml(job.claimedBy || '-')}</td>
                <td>${formattedDate}</td>
                <td>
                    <button class="btn btn-secondary btn-sm" onclick="viewJobAttempts('${escapeHtml(job.jobId)}')">Attempts</button>
                    <button class="btn btn-secondary btn-sm" onclick="viewAuditLedger('${escapeHtml(job.jobId)}')">Audit</button>
                    ${job.status === 'QUEUED' || job.status === 'RETRY_WAIT' ? `<button class="btn btn-danger btn-sm" onclick="cancelJob('${escapeHtml(job.jobId)}')">Cancel</button>` : ''}
                </td>
            </tr>
        `;
    }).join('');
}

async function loadOutbox() {
    try {
        const outbox = await ProcessingApi.listOutboxEvents();
        currentOutbox = outbox || [];
        renderOutboxTable(currentOutbox);
    } catch (e) {
        console.error('Failed to load outbox:', e);
    }
}

function renderOutboxTable(events) {
    const tbody = document.getElementById('outbox-table-body');
    if (!tbody) return;

    if (!events || events.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: var(--text-muted); padding: 32px;">No outbox events recorded.</td></tr>`;
        return;
    }

    tbody.innerHTML = events.map(e => {
        return `
            <tr>
                <td><strong>${escapeHtml(e.eventId)}</strong></td>
                <td>${escapeHtml(e.eventType)}</td>
                <td>${escapeHtml(e.aggregateType)}: ${escapeHtml(e.aggregateId)}</td>
                <td><span class="badge ${e.status === 'PUBLISHED' ? 'badge-succeeded' : 'badge-queued'}">${escapeHtml(e.status)}</span></td>
                <td>${e.attemptCount} / ${e.maxAttempts}</td>
                <td>${new Date(e.createdAt).toLocaleString()}</td>
                <td>
                    <button class="btn btn-secondary btn-sm" onclick="viewAuditLedger('${escapeHtml(e.eventId)}')">Audit</button>
                </td>
            </tr>
        `;
    }).join('');
}

async function loadScheduledLocks() {
    try {
        const locks = await ProcessingApi.listScheduledLocks();
        currentLocks = locks || [];
        renderLocksTable(currentLocks);
    } catch (e) {
        console.error('Failed to load locks:', e);
    }
}

function renderLocksTable(locks) {
    const tbody = document.getElementById('locks-table-body');
    if (!tbody) return;

    if (!locks || locks.length === 0) {
        tbody.innerHTML = `<tr><td colspan="6" style="text-align: center; color: var(--text-muted); padding: 32px;">No scheduled locks registered.</td></tr>`;
        return;
    }

    tbody.innerHTML = locks.map(l => {
        const isActive = l.lastExecutionStatus === 'RUNNING';
        return `
            <tr>
                <td><strong>${escapeHtml(l.taskName)}</strong></td>
                <td><code>${escapeHtml(l.lockKey)}</code></td>
                <td><span class="badge ${isActive ? 'badge-running' : 'badge-succeeded'}">${escapeHtml(l.lastExecutionStatus)}</span></td>
                <td>${escapeHtml(l.lockedBy || '-')}</td>
                <td>${l.lastExecutionStart ? new Date(l.lastExecutionStart).toLocaleString() : '-'}</td>
                <td>${l.missedExecutionsCount || 0}</td>
            </tr>
        `;
    }).join('');
}

async function loadDeadLetters() {
    try {
        const dlq = await ProcessingApi.listDeadLetters();
        currentDeadLetters = dlq || [];
        renderDlqTable(currentDeadLetters);
    } catch (e) {
        console.error('Failed to load dead letters:', e);
    }
}

function renderDlqTable(items) {
    const tbody = document.getElementById('dlq-table-body');
    if (!tbody) return;

    if (!items || items.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: var(--text-muted); padding: 32px;">Dead letter queue is empty. Zero terminal failures.</td></tr>`;
        return;
    }

    tbody.innerHTML = items.map(item => {
        const isReplayed = item.replayStatus === 'REPLAYED';
        return `
            <tr>
                <td><strong>${escapeHtml(item.dlqId)}</strong></td>
                <td>${escapeHtml(item.entityType)}: ${escapeHtml(item.entityId)}</td>
                <td><span class="badge badge-dead_lettered">${escapeHtml(item.failureCategory)}</span></td>
                <td>${escapeHtml(item.failureReason || '-')}</td>
                <td><span class="badge ${isReplayed ? 'badge-succeeded' : 'badge-queued'}">${escapeHtml(item.replayStatus)}</span></td>
                <td>${new Date(item.createdAt).toLocaleString()}</td>
                <td>
                    ${!isReplayed ? `<button class="btn btn-warning btn-sm" onclick="openReplayModal('${escapeHtml(item.dlqId)}')">Replay</button>` : `<span style="color: var(--text-muted); font-size: 12px;">Replayed</span>`}
                </td>
            </tr>
        `;
    }).join('');
}

// Modal Handlers

function openEnqueueModal() {
    document.getElementById('modal-enqueue-job').classList.add('active');
}

async function submitEnqueueJob() {
    const jobType = document.getElementById('enqueue-job-type').value;
    const priority = parseInt(document.getElementById('enqueue-priority').value, 10);
    const idempotencyKey = 'idem_job_' + Date.now();

    try {
        await ProcessingApi.enqueueJob({
            jobType,
            priority,
            idempotencyKey,
            payload: { triggeredBy: 'UI_ADMIN', timestamp: Date.now() }
        });
        closeAllModals();
        await loadSummary();
        await loadJobs();
    } catch (e) {
        alert('Job enqueue failed: ' + e.message);
    }
}

function openPublishOutboxModal() {
    document.getElementById('modal-publish-outbox').classList.add('active');
}

async function submitPublishOutbox() {
    const eventType = document.getElementById('outbox-event-type').value;
    const aggregateType = document.getElementById('outbox-agg-type').value;
    const aggregateId = 'AGG-' + Date.now();

    try {
        await ProcessingApi.publishOutboxEvent({
            eventType,
            aggregateType,
            aggregateId,
            payload: { action: 'OUTBOX_TEST', timestamp: Date.now() }
        });
        closeAllModals();
        await loadSummary();
        await loadOutbox();
    } catch (e) {
        alert('Outbox event publish failed: ' + e.message);
    }
}

async function cancelJob(jobId) {
    if (!confirm(`Cancel job ${jobId}?`)) return;
    try {
        await ProcessingApi.cancelJob(jobId, 'Cancelled via administrative console');
        await loadSummary();
        await loadJobs();
    } catch (e) {
        alert('Failed to cancel job: ' + e.message);
    }
}

function openReplayModal(dlqId) {
    selectedDlqId = dlqId;
    document.getElementById('replay-dlq-id').textContent = dlqId;
    document.getElementById('modal-replay-dlq').classList.add('active');
}

async function submitReplayDlq() {
    const reason = document.getElementById('replay-reason').value;
    if (!reason) {
        alert('Reason is required for audit trail');
        return;
    }

    try {
        await ProcessingApi.replayDeadLetter(selectedDlqId, { reason, forceReplay: false });
        closeAllModals();
        await loadSummary();
        await loadDeadLetters();
        await loadJobs();
    } catch (e) {
        alert('Replay failed: ' + e.message);
    }
}

async function viewJobAttempts(jobId) {
    try {
        const attempts = await ProcessingApi.getJobAttempts(jobId);
        const container = document.getElementById('job-attempts-container');
        if (!container) return;

        if (!attempts || attempts.length === 0) {
            container.innerHTML = '<p style="color: var(--text-muted);">No execution attempts recorded.</p>';
        } else {
            container.innerHTML = attempts.map(att => `
                <div style="background: rgba(0,0,0,0.3); border: 1px solid var(--border-color); border-radius: 6px; padding: 12px; margin-bottom: 8px;">
                    <div style="display: flex; justify-content: space-between; margin-bottom: 4px;">
                        <strong>Attempt #${att.attemptNumber} (${att.outcome})</strong>
                        <span style="color: var(--text-secondary); font-size: 11px;">Worker: ${escapeHtml(att.workerId)}</span>
                    </div>
                    <div style="font-size: 12px; color: var(--text-secondary);">
                        Duration: ${att.durationMs || 0}ms | Category: ${escapeHtml(att.errorCategory || 'NONE')}
                    </div>
                    ${att.errorMessage ? `<div style="font-size: 11px; color: var(--danger); margin-top: 4px;">Error: ${escapeHtml(att.errorMessage)}</div>` : ''}
                </div>
            `).join('');
        }

        document.getElementById('attempts-job-id-header').textContent = jobId;
        document.getElementById('modal-job-attempts').classList.add('active');
    } catch (e) {
        alert('Failed to load attempts: ' + e.message);
    }
}

async function viewAuditLedger(entityId) {
    try {
        const ledger = await ProcessingApi.getAuditLedger(entityId);
        const container = document.getElementById('audit-ledger-container');
        if (!container) return;

        if (!ledger || ledger.length === 0) {
            container.innerHTML = '<p style="color: var(--text-muted);">No audit events recorded.</p>';
        } else {
            container.innerHTML = ledger.map(item => `
                <div style="background: rgba(0,0,0,0.3); border: 1px solid var(--border-color); border-radius: 6px; padding: 12px; margin-bottom: 8px;">
                    <div style="display: flex; justify-content: space-between; margin-bottom: 4px;">
                        <strong>${escapeHtml(item.action)}</strong>
                        <span style="color: var(--text-secondary); font-size: 11px;">${new Date(item.createdAt).toLocaleString()}</span>
                    </div>
                    <div style="font-size: 12px; color: var(--text-secondary); margin-bottom: 4px;">
                        State: <span style="color: var(--warning);">${escapeHtml(item.previousState || 'NONE')}</span> &rarr; <span style="color: var(--success);">${escapeHtml(item.newState || '-')}</span>
                        | Actor: <strong>${escapeHtml(item.actor)}</strong> (${escapeHtml(item.actorRole || 'SYSTEM')})
                    </div>
                    <div style="font-family: monospace; font-size: 11px; color: var(--text-muted); word-break: break-all;">
                        SHA-256: ${escapeHtml(item.sha256Checksum)}
                    </div>
                </div>
            `).join('');
        }

        document.getElementById('audit-entity-id-header').textContent = entityId;
        document.getElementById('modal-audit-ledger').classList.add('active');
    } catch (e) {
        alert('Failed to load audit ledger: ' + e.message);
    }
}

function closeAllModals() {
    document.querySelectorAll('.modal-overlay').forEach(m => m.classList.remove('active'));
}

function getStatusBadge(status) {
    if (!status) return `<span class="badge">UNKNOWN</span>`;
    const s = status.toUpperCase();
    if (s === 'SUCCEEDED' || s === 'COMPLETED') return `<span class="badge badge-succeeded">${escapeHtml(s)}</span>`;
    if (s === 'QUEUED') return `<span class="badge badge-queued">QUEUED</span>`;
    if (s === 'CLAIMED' || s === 'RUNNING') return `<span class="badge badge-claimed">${escapeHtml(s)}</span>`;
    if (s === 'RETRY_WAIT') return `<span class="badge badge-retry_wait">RETRY WAIT</span>`;
    if (s === 'DEAD_LETTERED' || s === 'FAILED_PERMANENTLY' || s === 'FAILED') return `<span class="badge badge-dead_lettered">${escapeHtml(s)}</span>`;
    return `<span class="badge">${escapeHtml(s)}</span>`;
}

function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

window.initProcessingConsole = initProcessingConsole;
window.submitEnqueueJob = submitEnqueueJob;
window.submitPublishOutbox = submitPublishOutbox;
window.submitReplayDlq = submitReplayDlq;
window.cancelJob = cancelJob;
window.viewJobAttempts = viewJobAttempts;
window.viewAuditLedger = viewAuditLedger;
window.openReplayModal = openReplayModal;
window.closeAllModals = closeAllModals;

