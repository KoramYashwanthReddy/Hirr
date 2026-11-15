/**
 * HirrApp — Enterprise Data Privacy, Retention & Deletion UI Controller (Module 125)
 */
document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModals();
    bindEvents();
    loadDashboard();
});

function initTabs() {
    const tabButtons = document.querySelectorAll('.tab-btn');
    const tabPanes = document.querySelectorAll('.tab-pane');

    tabButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            const target = btn.getAttribute('data-tab');
            tabButtons.forEach(b => b.classList.remove('active'));
            tabPanes.forEach(p => p.classList.remove('active'));

            btn.classList.add('active');
            const targetPane = document.getElementById(target);
            if (targetPane) targetPane.classList.add('active');
        });
    });
}

function initModals() {
    const openRequestBtn = document.getElementById('btn-open-request-modal');
    const openPolicyBtn = document.getElementById('btn-open-policy-modal');
    const openHoldBtn = document.getElementById('btn-open-hold-modal');

    if (openRequestBtn) {
        openRequestBtn.addEventListener('click', () => {
            document.getElementById('modal-submit-request').classList.add('active');
        });
    }

    if (openPolicyBtn) {
        openPolicyBtn.addEventListener('click', () => {
            document.getElementById('modal-create-policy').classList.add('active');
        });
    }

    if (openHoldBtn) {
        openHoldBtn.addEventListener('click', () => {
            document.getElementById('modal-create-hold').classList.add('active');
        });
    }

    document.querySelectorAll('[data-close]').forEach(el => {
        el.addEventListener('click', () => {
            const modalId = el.getAttribute('data-close');
            const modal = document.getElementById(modalId);
            if (modal) modal.classList.remove('active');
        });
    });
}

function bindEvents() {
    const refreshBtn = document.getElementById('btn-refresh');
    if (refreshBtn) {
        refreshBtn.addEventListener('click', () => {
            loadDashboard();
        });
    }

    // Filter requests
    const filterType = document.getElementById('filter-request-type');
    const filterStatus = document.getElementById('filter-request-status');
    if (filterType) filterType.addEventListener('change', loadRequests);
    if (filterStatus) filterStatus.addEventListener('change', loadRequests);

    // Generate preview button
    const previewBtn = document.getElementById('btn-generate-preview');
    if (previewBtn) {
        previewBtn.addEventListener('click', async () => {
            const subject = document.getElementById('preview-subject-input').value;
            const action = document.getElementById('preview-action-select').value;
            if (!subject) {
                alert('Please enter a target subject identifier.');
                return;
            }
            try {
                previewBtn.disabled = true;
                previewBtn.textContent = 'Generating...';
                await PrivacyApi.generateDeletionPreview(subject, action);
                await loadDeletionPlans();
                await loadSummary();
                document.getElementById('preview-subject-input').value = '';
            } catch (err) {
                alert('Error: ' + err.message);
            } finally {
                previewBtn.disabled = false;
                previewBtn.textContent = 'Generate Preview';
            }
        });
    }

    // Forms
    const reqForm = document.getElementById('form-submit-request');
    if (reqForm) {
        reqForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const payload = {
                requestType: document.getElementById('dsr-type').value,
                subjectIdentifier: document.getElementById('dsr-subject').value,
                requesterEmail: document.getElementById('dsr-requester').value,
                categoryCode: document.getElementById('dsr-category').value,
                companyScope: document.getElementById('dsr-scope').value,
                reason: document.getElementById('dsr-reason').value
            };
            try {
                await PrivacyApi.submitPrivacyRequest(payload);
                document.getElementById('modal-submit-request').classList.remove('active');
                reqForm.reset();
                loadRequests();
                loadSummary();
            } catch (err) {
                alert('Error: ' + err.message);
            }
        });
    }

    const polForm = document.getElementById('form-create-policy');
    if (polForm) {
        polForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const payload = {
                policyName: document.getElementById('pol-name').value,
                categoryCode: document.getElementById('pol-category').value,
                retentionDurationDays: parseInt(document.getElementById('pol-days').value, 10),
                triggeringEvent: document.getElementById('pol-trigger').value,
                postRetentionAction: document.getElementById('pol-action').value,
                companyScope: document.getElementById('pol-scope').value
            };
            try {
                await PrivacyApi.createRetentionPolicy(payload);
                document.getElementById('modal-create-policy').classList.remove('active');
                polForm.reset();
                loadPolicies();
                loadSummary();
            } catch (err) {
                alert('Error: ' + err.message);
            }
        });
    }

    const holdForm = document.getElementById('form-create-hold');
    if (holdForm) {
        holdForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const payload = {
                holdName: document.getElementById('hold-name').value,
                holdType: document.getElementById('hold-type').value,
                targetSubjectIdentifier: document.getElementById('hold-subject').value,
                companyScope: document.getElementById('hold-scope').value,
                reason: document.getElementById('hold-reason').value
            };
            try {
                await PrivacyApi.createRetentionHold(payload);
                document.getElementById('modal-create-hold').classList.remove('active');
                holdForm.reset();
                loadHolds();
                loadSummary();
            } catch (err) {
                alert('Error: ' + err.message);
            }
        });
    }
}

async function loadDashboard() {
    await Promise.all([
        loadSummary(),
        loadRequests(),
        loadPolicies(),
        loadDeletionPlans(),
        loadHolds(),
        loadCategories(),
        loadAuditLedger()
    ]);
}

async function loadSummary() {
    try {
        const summary = await PrivacyApi.getSummary();
        if (!summary) return;

        document.getElementById('kpi-health-score').textContent = summary.privacyHealthScore ? `${summary.privacyHealthScore}%` : '98.8%';
        document.getElementById('kpi-total-categories').textContent = summary.totalCategories || '7';
        document.getElementById('kpi-active-policies').textContent = summary.activeRetentionPolicies || '0';
        document.getElementById('kpi-pending-requests').textContent = summary.pendingPrivacyRequests || '0';
        document.getElementById('kpi-active-holds').textContent = summary.activeRetentionHolds || '0';
    } catch (err) {
        console.error('Error loading summary:', err);
    }
}

async function loadRequests() {
    const tbody = document.getElementById('requests-tbody');
    try {
        const reqType = document.getElementById('filter-request-type')?.value || '';
        const reqStatus = document.getElementById('filter-request-status')?.value || '';
        const requests = await PrivacyApi.getPrivacyRequests(reqType, reqStatus);

        if (!requests || requests.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" class="text-center">No privacy requests found.</td></tr>';
            return;
        }

        tbody.innerHTML = requests.map(r => `
            <tr>
                <td class="code-font">${escapeHtml(r.requestId)}</td>
                <td><span class="badge badge-info">${escapeHtml(r.requestType)}</span></td>
                <td>${escapeHtml(r.subjectIdentifier)}</td>
                <td><span class="badge badge-secondary">${escapeHtml(r.categoryCode || 'N/A')}</span></td>
                <td><span class="badge ${getStatusBadge(r.status)}">${escapeHtml(r.status)}</span></td>
                <td>${escapeHtml(r.requesterEmail)}</td>
                <td>${escapeHtml(r.companyScope)}</td>
                <td>
                    ${r.status === 'PENDING' ? `<button class="btn btn-secondary btn-sm" onclick="quickPreview('${escapeHtml(r.subjectIdentifier)}')">Preview Deletion</button>` : ''}
                </td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" class="text-center" style="color:var(--color-danger)">Failed to load requests: ${err.message}</td></tr>`;
    }
}

async function loadPolicies() {
    const tbody = document.getElementById('policies-tbody');
    try {
        const policies = await PrivacyApi.getRetentionPolicies();
        if (!policies || policies.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" class="text-center">No retention policies configured.</td></tr>';
            return;
        }

        tbody.innerHTML = policies.map(p => `
            <tr>
                <td class="code-font">${escapeHtml(p.policyId)}</td>
                <td><strong>${escapeHtml(p.policyName)}</strong></td>
                <td><span class="badge badge-secondary">${escapeHtml(p.categoryCode)}</span></td>
                <td>${escapeHtml(p.companyScope)}</td>
                <td>${p.retentionDurationDays} days</td>
                <td>${escapeHtml(p.triggeringEvent)}</td>
                <td><span class="badge badge-info">${escapeHtml(p.postRetentionAction)}</span></td>
                <td><span class="badge ${p.isActive ? 'badge-success' : 'badge-secondary'}">${p.isActive ? 'ACTIVE' : 'INACTIVE'}</span></td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" class="text-center" style="color:var(--color-danger)">Failed to load policies: ${err.message}</td></tr>`;
    }
}

async function loadDeletionPlans() {
    const tbody = document.getElementById('plans-tbody');
    try {
        const plans = await PrivacyApi.getDeletionPlans();
        if (!plans || plans.length === 0) {
            tbody.innerHTML = '<tr><td colspan="9" class="text-center">No deletion plans generated.</td></tr>';
            return;
        }

        tbody.innerHTML = plans.map(p => `
            <tr>
                <td class="code-font">${escapeHtml(p.planId)}</td>
                <td>${escapeHtml(p.targetSubjectIdentifier)}</td>
                <td><span class="badge badge-info">${escapeHtml(p.actionType)}</span></td>
                <td>${p.affectedTablesCount} tables</td>
                <td>${p.affectedRecordsCount} records</td>
                <td><span class="badge ${p.hasActiveHold ? 'badge-danger' : 'badge-success'}">${p.hasActiveHold ? 'HOLD ACTIVE' : 'CLEAR'}</span></td>
                <td><span class="badge ${getStatusBadge(p.status)}">${escapeHtml(p.status)}</span></td>
                <td>${p.executedAt ? new Date(p.executedAt).toLocaleString() : 'Pending'}</td>
                <td>
                    ${p.status === 'PREVIEW_GENERATED' ? `
                        <button class="btn btn-danger btn-sm" onclick="executePlan('${escapeHtml(p.planId)}')">Execute</button>
                    ` : ''}
                </td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="9" class="text-center" style="color:var(--color-danger)">Failed to load deletion plans: ${err.message}</td></tr>`;
    }
}

async function loadHolds() {
    const tbody = document.getElementById('holds-tbody');
    try {
        const holds = await PrivacyApi.getRetentionHolds();
        if (!holds || holds.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" class="text-center">No retention holds established.</td></tr>';
            return;
        }

        tbody.innerHTML = holds.map(h => `
            <tr>
                <td class="code-font">${escapeHtml(h.holdId)}</td>
                <td><strong>${escapeHtml(h.holdName)}</strong></td>
                <td><span class="badge badge-warning">${escapeHtml(h.holdType)}</span></td>
                <td>${escapeHtml(h.targetSubjectIdentifier)}</td>
                <td>${escapeHtml(h.companyScope)}</td>
                <td><span class="badge ${h.status === 'ACTIVE' ? 'badge-danger' : 'badge-secondary'}">${escapeHtml(h.status)}</span></td>
                <td>${escapeHtml(h.initiatorEmail)}</td>
                <td>
                    ${h.status === 'ACTIVE' ? `
                        <button class="btn btn-secondary btn-sm" onclick="releaseHold('${escapeHtml(h.holdId)}')">Release</button>
                    ` : ''}
                </td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" class="text-center" style="color:var(--color-danger)">Failed to load holds: ${err.message}</td></tr>`;
    }
}

async function loadCategories() {
    const tbody = document.getElementById('categories-tbody');
    try {
        const categories = await PrivacyApi.getDataCategories();
        if (!categories || categories.length === 0) {
            tbody.innerHTML = '<tr><td colspan="6" class="text-center">No data categories loaded.</td></tr>';
            return;
        }

        tbody.innerHTML = categories.map(c => `
            <tr>
                <td class="code-font"><strong>${escapeHtml(c.categoryCode)}</strong></td>
                <td>${escapeHtml(c.categoryName)}</td>
                <td><span class="badge ${getSensitivityBadge(c.sensitivityTier)}">${escapeHtml(c.sensitivityTier)}</span></td>
                <td>${c.retentionDurationDays} days</td>
                <td>${c.isAnonymizable ? 'Yes' : 'No'}</td>
                <td class="code-font">${escapeHtml(c.storageLocation)}</td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="6" class="text-center" style="color:var(--color-danger)">Failed to load categories: ${err.message}</td></tr>`;
    }
}

async function loadAuditLedger() {
    const tbody = document.getElementById('audit-tbody');
    try {
        const ledger = await PrivacyApi.getAuditLedger();
        if (!ledger || ledger.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" class="text-center">No audit records found.</td></tr>';
            return;
        }

        tbody.innerHTML = ledger.slice(0, 50).map(a => `
            <tr>
                <td class="code-font">${escapeHtml(a.eventId)}</td>
                <td>${new Date(a.createdAt).toLocaleString()}</td>
                <td><span class="badge badge-info">${escapeHtml(a.eventType)}</span></td>
                <td class="code-font">${escapeHtml(a.entityIdentifier)}</td>
                <td>${escapeHtml(a.actorEmail)}</td>
                <td>${escapeHtml(a.action)}</td>
                <td><span class="badge ${a.status === 'SUCCESS' || a.status === 'ACTIVE' ? 'badge-success' : 'badge-warning'}">${escapeHtml(a.status)}</span></td>
                <td class="code-font" title="${escapeHtml(a.sha256Hash)}">${escapeHtml(a.sha256Hash.substring(0, 16))}...</td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" class="text-center" style="color:var(--color-danger)">Failed to load audit ledger: ${err.message}</td></tr>`;
    }
}

function getStatusBadge(status) {
    switch (status) {
        case 'COMPLETED': return 'badge-success';
        case 'PENDING':
        case 'PREVIEW_GENERATED': return 'badge-warning';
        case 'IN_PROGRESS':
        case 'EXECUTING': return 'badge-info';
        case 'BLOCKED_BY_HOLD':
        case 'FAILED':
        case 'REJECTED': return 'badge-danger';
        default: return 'badge-secondary';
    }
}

function getSensitivityBadge(tier) {
    switch (tier) {
        case 'RESTRICTED_PII':
        case 'SPECIAL_CATEGORY': return 'badge-danger';
        case 'CONFIDENTIAL': return 'badge-warning';
        case 'INTERNAL': return 'badge-info';
        default: return 'badge-secondary';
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

window.quickPreview = async (subject) => {
    try {
        await PrivacyApi.generateDeletionPreview(subject, 'HARD_DELETE');
        await loadDeletionPlans();
        await loadSummary();
        alert(`Deletion preview plan generated for ${subject}. Switch to 'Deletion & Anonymization' tab to view.`);
    } catch (err) {
        alert('Error: ' + err.message);
    }
};

window.executePlan = async (planId) => {
    if (!confirm(`Are you sure you want to execute plan ${planId}? This operation is irreversible.`)) {
        return;
    }
    try {
        await PrivacyApi.executeDeletion(planId);
        await loadDeletionPlans();
        await loadRequests();
        await loadSummary();
        alert(`Plan ${planId} executed successfully.`);
    } catch (err) {
        alert('Error: ' + err.message);
    }
};

window.releaseHold = async (holdId) => {
    const notes = prompt(`Enter release justification notes for hold ${holdId}:`);
    if (notes === null) return;
    try {
        await PrivacyApi.releaseRetentionHold(holdId, notes);
        await loadHolds();
        await loadSummary();
        alert(`Hold ${holdId} released.`);
    } catch (err) {
        alert('Error: ' + err.message);
    }
};

