/**
 * HirrApp AI Support Administration Workspace Controller
 * Module 81: AI Support Service, Model Integration & Privacy Controls
 */
document.addEventListener('DOMContentLoaded', () => {
    loadDashboard();
});

function switchTab(tabId) {
    document.querySelectorAll('.tab-btn').forEach(btn => btn.classList.remove('active'));
    document.querySelectorAll('.tab-panel').forEach(panel => panel.classList.remove('active'));

    const activeBtn = Array.from(document.querySelectorAll('.tab-btn')).find(b =>
        b.getAttribute('onclick').includes(tabId)
    );
    if (activeBtn) activeBtn.classList.add('active');

    const panel = document.getElementById(`panel-${tabId}`);
    if (panel) panel.classList.add('active');

    if (tabId === 'usage') loadUsageRecords();
}

async function loadDashboard() {
    try {
        await Promise.all([
            loadMetrics(),
            loadProviders(),
            loadPrivacyPolicies()
        ]);
    } catch (e) {
        console.error('Failed to load dashboard:', e);
    }
}

async function loadMetrics() {
    try {
        const metrics = await window.aiAdminApi.getWorkspaceMetrics();
        document.getElementById('val-ai-status').textContent = metrics.isAiEnabledGlobally ? 'ENABLED' : 'DISABLED';
        document.getElementById('val-primary-provider').textContent = metrics.primaryProviderId;
        document.getElementById('val-total-requests').textContent = metrics.totalRequestsExecuted;
        document.getElementById('val-success-count').textContent = metrics.successfulRequestsCount;
        document.getElementById('val-privacy-denied').textContent = metrics.rejectedPrivacyCount;
        document.getElementById('val-fallback-count').textContent = metrics.fallbackRequestsCount;
        document.getElementById('val-failed-count').textContent = metrics.failedRequestsCount;
        document.getElementById('val-avg-latency').textContent = `${metrics.averageLatencyMs} ms`;
    } catch (e) {
        console.warn('Could not load metrics:', e);
    }
}

async function loadProviders() {
    const tbody = document.getElementById('provider-table-body');
    try {
        const providers = await window.aiAdminApi.getProviderConfigs();
        if (!providers || providers.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7">No AI providers found.</td></tr>';
            return;
        }

        tbody.innerHTML = providers.map(p => `
            <tr>
                <td><strong>${escapeHtml(p.providerId)}</strong><br><small style="color: var(--text-muted);">${escapeHtml(p.providerName)}</small></td>
                <td><code>${escapeHtml(p.modelIdentifier)}</code></td>
                <td><span class="badge ${p.isEnabled ? 'success' : 'danger'}">${p.isEnabled ? 'ACTIVE' : 'DISABLED'}</span></td>
                <td><span class="badge ${p.isPrimary ? 'info' : 'secondary'}">${p.isPrimary ? 'PRIMARY' : 'SECONDARY'}</span></td>
                <td>${p.timeoutMs} ms</td>
                <td>${p.maxInputTokens} in / ${p.maxOutputTokens} out</td>
                <td>
                    <button class="btn btn-secondary" onclick="openEditProvider('${escapeHtml(p.providerId)}', '${escapeHtml(p.modelIdentifier)}', ${p.timeoutMs}, ${p.isEnabled}, ${p.isPrimary})">Edit</button>
                </td>
            </tr>
        `).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="7" style="color: var(--accent-red);">Failed to load providers: ${escapeHtml(e.message)}</td></tr>`;
    }
}

async function loadPrivacyPolicies() {
    const tbody = document.getElementById('privacy-table-body');
    try {
        const policies = await window.aiAdminApi.getPrivacyPolicies();
        if (!policies || policies.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7">No privacy policies defined.</td></tr>';
            return;
        }

        tbody.innerHTML = policies.map(pol => `
            <tr>
                <td><strong>${escapeHtml(pol.policyCode)}</strong></td>
                <td><code>${escapeHtml(pol.operationType)}</code></td>
                <td><span class="badge ${pol.dataClassification === 'RESTRICTED' ? 'danger' : (pol.dataClassification === 'CONFIDENTIAL' ? 'warning' : 'info')}">${escapeHtml(pol.dataClassification)}</span></td>
                <td><span class="badge ${pol.allowExternalProcessing ? 'success' : 'danger'}">${pol.allowExternalProcessing ? 'ALLOWED' : 'PROHIBITED'}</span></td>
                <td>${pol.redactionRequired ? 'Yes (PII sanitization)' : 'No'}</td>
                <td><span class="badge ${pol.isActive ? 'success' : 'secondary'}">${pol.isActive ? 'ACTIVE' : 'INACTIVE'}</span></td>
                <td>
                    <button class="btn btn-secondary" onclick="togglePolicy('${escapeHtml(pol.policyCode)}', ${!pol.isActive})">${pol.isActive ? 'Deactivate' : 'Activate'}</button>
                </td>
            </tr>
        `).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="7" style="color: var(--accent-red);">Failed to load policies: ${escapeHtml(e.message)}</td></tr>`;
    }
}

async function loadUsageRecords() {
    const tbody = document.getElementById('usage-table-body');
    try {
        const page = await window.aiAdminApi.getUsageRecords();
        const records = page.content || [];
        if (records.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8">No usage records recorded yet.</td></tr>';
            return;
        }

        tbody.innerHTML = records.map(r => `
            <tr>
                <td><code>${escapeHtml(r.requestId)}</code></td>
                <td>${escapeHtml(r.operationType)}</td>
                <td>${escapeHtml(r.providerId)}</td>
                <td><span class="badge ${r.dataClassification === 'RESTRICTED' ? 'danger' : 'info'}">${escapeHtml(r.dataClassification)}</span></td>
                <td><span class="badge ${r.executionStatus === 'SUCCESS' ? 'success' : (r.executionStatus === 'REJECTED_PRIVACY' ? 'amber' : 'danger')}">${escapeHtml(r.executionStatus)}</span></td>
                <td>${r.durationMs} ms</td>
                <td>${r.totalTokens || 0}</td>
                <td><small>${new Date(r.createdAt).toLocaleTimeString()}</small></td>
            </tr>
        `).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" style="color: var(--accent-red);">Failed to load usage: ${escapeHtml(e.message)}</td></tr>`;
    }
}

function openEditProvider(providerId, modelId, timeout, isEnabled, isPrimary) {
    document.getElementById('modal-provider-id').value = providerId;
    document.getElementById('modal-model-id').value = modelId;
    document.getElementById('modal-timeout-ms').value = timeout;
    document.getElementById('modal-is-enabled').value = String(isEnabled);
    document.getElementById('modal-is-primary').value = String(isPrimary);
    document.getElementById('edit-provider-modal').style.display = 'flex';
}

async function saveProviderConfig() {
    const pId = document.getElementById('modal-provider-id').value;
    const payload = {
        modelIdentifier: document.getElementById('modal-model-id').value,
        timeoutMs: parseInt(document.getElementById('modal-timeout-ms').value, 10),
        isEnabled: document.getElementById('modal-is-enabled').value === 'true',
        isPrimary: document.getElementById('modal-is-primary').value === 'true'
    };

    try {
        await window.aiAdminApi.updateProviderConfig(pId, payload);
        closeModal('edit-provider-modal');
        await loadDashboard();
    } catch (e) {
        alert('Failed to update provider: ' + e.message);
    }
}

async function runDiagnostic() {
    const providerId = document.getElementById('diag-provider-select').value;
    const box = document.getElementById('diag-result-box');
    const content = document.getElementById('diag-result-content');
    content.textContent = 'Running diagnostic probe...';
    box.style.display = 'block';

    try {
        const res = await window.aiAdminApi.triggerDiagnostic(providerId);
        content.textContent = JSON.stringify(res, null, 2);
    } catch (e) {
        content.textContent = `Diagnostic Error: ${e.message}`;
    }
}

function openTestModal() {
    document.getElementById('test-ai-modal').style.display = 'flex';
    document.getElementById('test-output-box').style.display = 'none';
}

async function submitControlledTest() {
    const payload = {
        operationType: document.getElementById('test-op-type').value,
        dataClassification: document.getElementById('test-classification').value,
        prompt: document.getElementById('test-prompt').value
    };

    const box = document.getElementById('test-output-box');
    const content = document.getElementById('test-output-content');
    content.textContent = 'Executing...';
    box.style.display = 'block';

    try {
        const res = await window.aiAdminApi.executeAiOperation(payload);
        content.textContent = JSON.stringify(res, null, 2);
        loadMetrics();
    } catch (e) {
        content.textContent = `Execution Error: ${e.message}`;
    }
}

function closeModal(modalId) {
    const modal = document.getElementById(modalId);
    if (modal) modal.style.display = 'none';
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

