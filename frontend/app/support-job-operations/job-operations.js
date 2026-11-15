// HirrApp Support Job Operations UI Controller
document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModals();
    bindEvents();
    loadAllData();
});

function initTabs() {
    const tabs = document.querySelectorAll('.job-tab');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            document.querySelectorAll('.job-tab-content').forEach(c => c.classList.remove('active'));
            tab.classList.add('active');
            const targetId = tab.getAttribute('data-tab');
            const targetEl = document.getElementById(targetId);
            if (targetEl) targetEl.classList.add('active');
        });
    });
}

function initModals() {
    // Enqueue Modal
    const btnOpenEnqueue = document.getElementById('btnOpenEnqueueModal');
    const modalEnqueue = document.getElementById('modalEnqueue');
    const btnCloseEnqueue = document.getElementById('btnCloseEnqueue');
    if (btnOpenEnqueue && modalEnqueue) {
        btnOpenEnqueue.addEventListener('click', () => modalEnqueue.classList.add('active'));
    }
    if (btnCloseEnqueue && modalEnqueue) {
        btnCloseEnqueue.addEventListener('click', () => modalEnqueue.classList.remove('active'));
    }

    // Job Details Modal
    const modalDetails = document.getElementById('modalJobDetails');
    const btnCloseDetails = document.getElementById('btnCloseJobDetails');
    if (btnCloseDetails && modalDetails) {
        btnCloseDetails.addEventListener('click', () => modalDetails.classList.remove('active'));
    }

    // Requeue Modal
    const modalRequeue = document.getElementById('modalRequeue');
    const btnCloseRequeue = document.getElementById('btnCloseRequeue');
    if (btnCloseRequeue && modalRequeue) {
        btnCloseRequeue.addEventListener('click', () => modalRequeue.classList.remove('active'));
    }
}

function bindEvents() {
    const btnRefresh = document.getElementById('btnRefresh');
    if (btnRefresh) btnRefresh.addEventListener('click', loadAllData);

    const btnRecoverStale = document.getElementById('btnRecoverStale');
    if (btnRecoverStale) {
        btnRecoverStale.addEventListener('click', async () => {
            try {
                const count = await window.JobOperationsApi.recoverStaleLeases();
                alert(`Recovered ${count} stale job lease(s).`);
                loadAllData();
            } catch (e) {
                alert('Recovery failed: ' + e.message);
            }
        });
    }

    // Filter changes
    const filterType = document.getElementById('filterJobType');
    const filterStatus = document.getElementById('filterStatus');
    const searchCorr = document.getElementById('searchCorrelation');
    if (filterType) filterType.addEventListener('change', loadJobs);
    if (filterStatus) filterStatus.addEventListener('change', loadJobs);
    if (searchCorr) {
        searchCorr.addEventListener('input', debounce(loadJobs, 300));
    }

    // Enqueue Form
    const formEnqueue = document.getElementById('formEnqueue');
    if (formEnqueue) {
        formEnqueue.addEventListener('submit', handleEnqueueSubmit);
    }

    // Requeue Form
    const formRequeue = document.getElementById('formRequeue');
    if (formRequeue) {
        formRequeue.addEventListener('submit', handleRequeueSubmit);
    }
}

async function loadAllData() {
    await Promise.allSettled([
        loadDashboardMetrics(),
        loadJobs(),
        loadDeadLetters(),
        loadPolicies(),
        loadJobTypes()
    ]);
}

async function loadDashboardMetrics() {
    try {
        const m = await window.JobOperationsApi.getDashboard();
        document.getElementById('kpiTotalJobs').textContent = m.totalJobs ?? 0;
        document.getElementById('kpiQueued').textContent = (m.queuedCount ?? 0);
        document.getElementById('kpiProcessing').textContent = m.processingCount ?? 0;
        document.getElementById('kpiRetryWait').textContent = m.retryWaitCount ?? 0;
        document.getElementById('kpiSuccessRate').textContent = `${m.successRatePercent ?? 100}%`;
        document.getElementById('kpiSucceededSub').textContent = `${m.succeededCount ?? 0} Succeeded`;
        document.getElementById('kpiDeadLetter').textContent = m.deadLetterCount ?? 0;
        document.getElementById('dlBadge').textContent = m.deadLetterCount ?? 0;
    } catch (e) {
        console.error('Failed to load metrics:', e);
    }
}

async function loadJobs() {
    const jobType = document.getElementById('filterJobType')?.value || '';
    const status = document.getElementById('filterStatus')?.value || '';
    const correlationId = document.getElementById('searchCorrelation')?.value || '';
    const tbody = document.getElementById('jobTableBody');

    try {
        const page = await window.JobOperationsApi.getJobs({ jobType, status, correlationId, size: 25 });
        const jobs = page.content || [];
        if (jobs.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8">No background jobs found.</td></tr>';
            return;
        }

        tbody.innerHTML = jobs.map(j => `
            <tr>
                <td><code>${escapeHtml(j.jobId)}</code></td>
                <td><strong>${escapeHtml(j.jobType)}</strong></td>
                <td><span class="job-badge badge-${j.status.toLowerCase()}">${j.status}</span></td>
                <td>P${j.priority}</td>
                <td>${j.attemptCount} / ${j.maxAttempts}</td>
                <td>${j.workerId ? `<code>${escapeHtml(j.workerId)}</code>` : '<span style="color:var(--text-secondary)">Unassigned</span>'}</td>
                <td>${j.nextAttemptAt ? new Date(j.nextAttemptAt).toLocaleTimeString() : (j.scheduledAt ? new Date(j.scheduledAt).toLocaleTimeString() : '-')}</td>
                <td>
                    <button class="job-btn job-btn-sm" onclick="viewJobDetails('${j.jobId}')">View</button>
                    ${['QUEUED', 'SCHEDULED', 'RETRY_WAIT'].includes(j.status) ? `<button class="job-btn job-btn-sm job-btn-danger" onclick="cancelJobPrompt('${j.jobId}')">Cancel</button>` : ''}
                </td>
            </tr>
        `).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" class="job-text-danger">Failed to load jobs: ${e.message}</td></tr>`;
    }
}

async function loadDeadLetters() {
    const tbody = document.getElementById('deadLetterTableBody');
    try {
        const page = await window.JobOperationsApi.getDeadLetterJobs(0, 20);
        const records = page.content || [];
        if (records.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8">No dead-lettered jobs in quarantine.</td></tr>';
            return;
        }

        tbody.innerHTML = records.map(dl => `
            <tr>
                <td><code>${escapeHtml(dl.deadLetterId)}</code></td>
                <td><code>${escapeHtml(dl.jobId)}</code></td>
                <td>${escapeHtml(dl.jobType)}</td>
                <td>${escapeHtml(dl.reason)}</td>
                <td><span class="job-text-danger">${escapeHtml(dl.finalErrorCategory || 'UNKNOWN')}</span></td>
                <td>${new Date(dl.quarantinedAt).toLocaleString()}</td>
                <td>${dl.requeuedAt ? `<span class="job-badge badge-succeeded">Requeued by ${escapeHtml(dl.requeuedBy)}</span>` : '<span class="job-badge badge-dead_lettered">Quarantined</span>'}</td>
                <td>
                    ${!dl.requeuedAt ? `<button class="job-btn job-btn-sm job-btn-primary" onclick="openRequeueModal('${dl.jobId}')">Requeue</button>` : '<span style="color:var(--text-secondary)">-</span>'}
                </td>
            </tr>
        `).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" class="job-text-danger">Failed to load dead letters: ${e.message}</td></tr>`;
    }
}

async function loadPolicies() {
    const container = document.getElementById('policiesContainer');
    try {
        const policies = await window.JobOperationsApi.getRetryPolicies();
        container.innerHTML = policies.map(p => `
            <div class="job-policy-card">
                <div class="job-policy-header">
                    <strong>${escapeHtml(p.name)}</strong>
                    <span class="job-badge badge-succeeded">v${p.version} &bull; ${p.status}</span>
                </div>
                <div class="job-subtext" style="margin-bottom:8px;">${escapeHtml(p.description || '')}</div>
                <div style="font-size:12px; line-height:1.6;">
                    <div><strong>Max Attempts:</strong> ${p.maxAttempts}</div>
                    <div><strong>Initial Delay:</strong> ${p.initialDelaySeconds}s &bull; <strong>Multiplier:</strong> ${p.backoffMultiplier}x</div>
                    <div><strong>Max Delay:</strong> ${p.maxDelaySeconds}s &bull; <strong>Jitter:</strong> +/- ${p.jitterPercent}%</div>
                    <div style="margin-top:6px; color:var(--text-secondary)"><strong>Retryable:</strong> ${p.retryableErrorCategories.join(', ')}</div>
                </div>
            </div>
        `).join('');
    } catch (e) {
        container.innerHTML = `<div class="job-text-danger">Failed to load policies: ${e.message}</div>`;
    }
}

async function loadJobTypes() {
    const container = document.getElementById('typesContainer');
    try {
        const types = await window.JobOperationsApi.getJobTypes();
        container.innerHTML = types.map(t => `
            <div class="job-type-card">
                <div class="job-type-header">
                    <strong>${escapeHtml(t.displayName)}</strong>
                    <span class="job-badge badge-queued">Schema v${t.schemaVersion}</span>
                </div>
                <p class="job-subtext" style="margin-bottom:8px;">${escapeHtml(t.description)}</p>
                <div style="font-size:12px; color:var(--text-secondary); line-height:1.6;">
                    <div><code>${escapeHtml(t.jobType)}</code></div>
                    <div>Default Policy: <strong>${escapeHtml(t.defaultRetryPolicy)}</strong></div>
                    <div>Timeout: ${t.timeoutSeconds}s &bull; Tenant Scoped: ${t.tenantScoped ? 'Yes' : 'No'}</div>
                    <div>Required Fields: ${t.requiredPayloadFields.length > 0 ? t.requiredPayloadFields.join(', ') : 'None'}</div>
                </div>
            </div>
        `).join('');
    } catch (e) {
        container.innerHTML = `<div class="job-text-danger">Failed to load job types: ${e.message}</div>`;
    }
}

async function viewJobDetails(jobId) {
    const modal = document.getElementById('modalJobDetails');
    const body = document.getElementById('jobDetailsBody');
    modal.classList.add('active');
    body.innerHTML = '<div class="job-loading">Loading job details...</div>';

    try {
        const job = await window.JobOperationsApi.getJobById(jobId);
        body.innerHTML = `
            <div style="font-size:13px; line-height:1.7;">
                <div><strong>Job ID:</strong> <code>${job.jobId}</code></div>
                <div><strong>Type:</strong> ${job.jobType} (v${job.schemaVersion})</div>
                <div><strong>Status:</strong> <span class="job-badge badge-${job.status.toLowerCase()}">${job.status}</span></div>
                <div><strong>Priority:</strong> P${job.priority} &bull; <strong>Attempts:</strong> ${job.attemptCount} / ${job.maxAttempts}</div>
                <div><strong>Idempotency Key:</strong> ${job.idempotencyKey ? `<code>${escapeHtml(job.idempotencyKey)}</code>` : 'None'}</div>
                <div><strong>Payload Checksum:</strong> <code>${job.payloadChecksum}</code></div>
                <div><strong>Worker / Lease:</strong> ${job.workerId ? `<code>${job.workerId}</code> (Expires: ${new Date(job.leaseExpiry).toLocaleTimeString()})` : 'None'}</div>
                ${job.safeErrorSummary ? `<div class="job-text-warning"><strong>Last Error:</strong> [${job.lastErrorCategory}] ${escapeHtml(job.safeErrorSummary)}</div>` : ''}
                
                <h4 style="margin-top:16px; margin-bottom:6px;">Payload:</h4>
                <pre style="background:var(--bg-dark); padding:10px; border-radius:4px; overflow-x:auto;">${escapeHtml(JSON.stringify(job.payload, null, 2))}</pre>

                <h4 style="margin-top:16px; margin-bottom:6px;">Execution Attempt History:</h4>
                ${job.executionHistory && job.executionHistory.length > 0 ? `
                    <table class="job-table" style="font-size:12px;">
                        <thead>
                            <tr><th>#</th><th>Worker</th><th>Started</th><th>Outcome</th><th>Duration</th><th>Summary</th></tr>
                        </thead>
                        <tbody>
                            ${job.executionHistory.map(h => `
                                <tr>
                                    <td>${h.attemptNumber}</td>
                                    <td><code>${escapeHtml(h.workerId)}</code></td>
                                    <td>${new Date(h.startedAt).toLocaleTimeString()}</td>
                                    <td><span class="job-badge ${h.outcome === 'SUCCEEDED' ? 'badge-succeeded' : 'badge-failed'}">${h.outcome}</span></td>
                                    <td>${h.executionDurationMs} ms</td>
                                    <td>${escapeHtml(h.safeErrorSummary || '-')}</td>
                                </tr>
                            `).join('')}
                        </tbody>
                    </table>
                ` : '<div class="job-subtext">No execution attempts recorded yet.</div>'}
            </div>
        `;
    } catch (e) {
        body.innerHTML = `<div class="job-text-danger">Failed to load details: ${e.message}</div>`;
    }
}

async function cancelJobPrompt(jobId) {
    const reason = prompt('Enter reason for cancelling this background job:');
    if (!reason) return;
    try {
        await window.JobOperationsApi.cancelJob(jobId, reason);
        loadJobs();
        loadDashboardMetrics();
        alert('Job cancelled successfully.');
    } catch (e) {
        alert('Failed to cancel job: ' + e.message);
    }
}

function openRequeueModal(jobId) {
    document.getElementById('reqJobId').value = jobId;
    document.getElementById('reqReason').value = '';
    document.getElementById('modalRequeue').classList.add('active');
}

async function handleRequeueSubmit(e) {
    e.preventDefault();
    const jobId = document.getElementById('reqJobId').value;
    const reason = document.getElementById('reqReason').value.trim();
    if (!reason) return;

    try {
        await window.JobOperationsApi.requeueJob(jobId, reason);
        document.getElementById('modalRequeue').classList.remove('active');
        loadAllData();
        alert('Job requeued successfully.');
    } catch (err) {
        alert('Failed to requeue: ' + err.message);
    }
}

async function handleEnqueueSubmit(e) {
    e.preventDefault();
    const jobType = document.getElementById('enqJobType').value;
    const idempotencyKey = document.getElementById('enqIdempotencyKey').value.trim() || null;
    const priority = parseInt(document.getElementById('enqPriority').value, 10);
    const tenantId = parseInt(document.getElementById('enqTenantId').value, 10);
    let payload = {};
    try {
        payload = JSON.parse(document.getElementById('enqPayload').value || '{}');
    } catch (err) {
        alert('Invalid JSON in payload');
        return;
    }

    try {
        await window.JobOperationsApi.enqueueJob({
            jobType,
            idempotencyKey,
            priority,
            tenantId,
            payload
        });
        document.getElementById('modalEnqueue').classList.remove('active');
        loadAllData();
        alert('Job enqueued successfully!');
    } catch (err) {
        alert('Failed to enqueue job: ' + err.message);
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

function debounce(func, wait) {
    let timeout;
    return function executedFunction(...args) {
        const later = () => {
            clearTimeout(timeout);
            func(...args);
        };
        clearTimeout(timeout);
        timeout = setTimeout(later, wait);
    };
}

window.viewJobDetails = viewJobDetails;
window.cancelJobPrompt = cancelJobPrompt;
window.openRequeueModal = openRequeueModal;

