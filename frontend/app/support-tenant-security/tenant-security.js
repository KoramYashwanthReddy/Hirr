// Enterprise Tenant Security UI Controller (Module 121)
document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModals();
    initForms();
    loadDashboardData();

    document.getElementById('btn-refresh')?.addEventListener('click', () => {
        loadDashboardData();
    });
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
    const grantModal = document.getElementById('modal-grant');
    const openBtn = document.getElementById('btn-open-grant-modal');
    const closeBtn = document.getElementById('modal-grant-close');
    const cancelBtn = document.getElementById('modal-grant-cancel');

    if (openBtn && grantModal) {
        openBtn.addEventListener('click', () => {
            grantModal.style.display = 'block';
        });
    }

    const closeModal = () => {
        if (grantModal) grantModal.style.display = 'none';
    };

    if (closeBtn) closeBtn.addEventListener('click', closeModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeModal);

    window.addEventListener('click', (event) => {
        if (event.target === grantModal) {
            closeModal();
        }
    });
}

function initForms() {
    const grantForm = document.getElementById('grant-form');
    if (grantForm) {
        grantForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const payload = {
                sourceCompanyId: parseInt(document.getElementById('grant-source-company').value, 10),
                targetCompanyId: parseInt(document.getElementById('grant-target-company').value, 10),
                resourceType: document.getElementById('grant-resource-type').value,
                targetResourceId: document.getElementById('grant-target-resource-id').value,
                accessLevel: document.getElementById('grant-access-level').value,
                durationMinutes: parseInt(document.getElementById('grant-duration-minutes').value, 10),
                reason: document.getElementById('grant-reason').value
            };

            try {
                await TenantSecurityApi.grantCrossCompanyAccess(payload);
                alert('Cross-company access authorization granted successfully!');
                document.getElementById('modal-grant').style.display = 'none';
                grantForm.reset();
                loadDashboardData();
            } catch (err) {
                alert(`Error granting access: ${err.message}`);
            }
        });
    }

    const testerForm = document.getElementById('tester-form');
    if (testerForm) {
        testerForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const resultBox = document.getElementById('validation-result-box');
            const resultContainer = document.getElementById('validation-result-container');

            const payload = {
                actorUsername: document.getElementById('test-actor-username').value,
                actorCompanyId: parseInt(document.getElementById('test-actor-company-id').value, 10),
                resourceCompanyId: parseInt(document.getElementById('test-target-company-id').value, 10),
                resourceType: document.getElementById('test-resource-type').value,
                resourceId: document.getElementById('test-resource-id').value,
                action: document.getElementById('test-action').value
            };

            try {
                const res = await TenantSecurityApi.validateTenantAccess(payload);
                resultContainer.style.display = 'block';
                if (res.allowed) {
                    resultBox.className = 'alert text-success';
                    resultBox.innerHTML = `<strong>ACCESS ALLOWED:</strong> ${escapeHtml(res.reason || 'Authorized')} (Decision: ${res.decision})`;
                } else {
                    resultBox.className = 'alert text-danger';
                    resultBox.innerHTML = `<strong>ACCESS BLOCKED:</strong> ${escapeHtml(res.reason || 'Tenant Isolation Violation')} (Decision: ${res.decision}, Exception: ${res.exceptionThrown || 'None'})`;
                }
                loadDashboardData();
            } catch (err) {
                resultContainer.style.display = 'block';
                resultBox.className = 'alert text-danger';
                resultBox.innerHTML = `<strong>ERROR:</strong> ${escapeHtml(err.message)}`;
            }
        });
    }
}

async function loadDashboardData() {
    try {
        const [summary, catalog, policies, grants, ledger] = await Promise.allSettled([
            TenantSecurityApi.getSummary(),
            TenantSecurityApi.getCatalog(),
            TenantSecurityApi.getPolicies(),
            TenantSecurityApi.getActiveGrants(),
            TenantSecurityApi.getAuditLedger()
        ]);

        if (summary.status === 'fulfilled' && summary.value) {
            renderSummary(summary.value);
        }

        if (policies.status === 'fulfilled' && policies.value) {
            renderPolicies(policies.value);
        }

        if (grants.status === 'fulfilled' && grants.value) {
            renderGrants(grants.value);
        }

        if (catalog.status === 'fulfilled' && catalog.value && catalog.value.resourceOwnershipRules) {
            renderOwnershipRules(catalog.value.resourceOwnershipRules);
        }

        if (ledger.status === 'fulfilled' && ledger.value) {
            renderLedger(ledger.value);
        }
    } catch (err) {
        console.error('Failed to load tenant security dashboard data', err);
    }
}

function renderSummary(summary) {
    document.getElementById('stat-isolation-mode').textContent = summary.isolationMode || 'STRICT';
    document.getElementById('stat-active-policies').textContent = `${summary.activePoliciesCount || 0} ENFORCED`;
    document.getElementById('stat-active-grants').textContent = `${summary.activeCrossCompanyGrantsCount || 0} ACTIVE`;
    document.getElementById('stat-blocked-violations').textContent = `${summary.blockedViolationsCount || 0} VIOLATIONS`;
}

function renderPolicies(policies) {
    const tbody = document.getElementById('policies-table-body');
    if (!tbody) return;
    if (!policies || policies.length === 0) {
        tbody.innerHTML = '<tr><td colspan="5" class="text-center">No tenant policies defined.</td></tr>';
        return;
    }

    tbody.innerHTML = policies.map(p => `
        <tr>
            <td><strong>${escapeHtml(p.policyCode)}</strong></td>
            <td>${escapeHtml(p.policyName)}</td>
            <td><span class="badge badge-info">${escapeHtml(p.scope || 'GLOBAL')}</span></td>
            <td>${escapeHtml(p.enforcementMode || 'ENFORCED')}</td>
            <td><span class="badge ${p.active ? 'badge-success' : 'badge-warning'}">${p.active ? 'ACTIVE' : 'INACTIVE'}</span></td>
        </tr>
    `).join('');
}

function renderGrants(grants) {
    const tbody = document.getElementById('grants-table-body');
    if (!tbody) return;
    if (!grants || grants.length === 0) {
        tbody.innerHTML = '<tr><td colspan="8" class="text-center">No active cross-company grants.</td></tr>';
        return;
    }

    tbody.innerHTML = grants.map(g => `
        <tr>
            <td><code>${escapeHtml(g.authId)}</code></td>
            <td>Company #${g.sourceCompanyId}</td>
            <td>Company #${g.targetCompanyId}</td>
            <td>${escapeHtml(g.resourceType)} (${escapeHtml(g.targetResourceId || '*')})</td>
            <td><span class="badge badge-info">${escapeHtml(g.accessLevel)}</span></td>
            <td>${formatDate(g.expiresAt)}</td>
            <td><span class="badge ${g.status === 'ACTIVE' ? 'badge-success' : 'badge-danger'}">${escapeHtml(g.status)}</span></td>
            <td>
                ${g.status === 'ACTIVE' ? `<button class="btn btn-sm btn-danger" onclick="revokeGrant('${escapeHtml(g.authId)}')">Revoke</button>` : '-'}
            </td>
        </tr>
    `).join('');
}

function renderOwnershipRules(rules) {
    const tbody = document.getElementById('ownership-table-body');
    if (!tbody) return;
    if (!rules || rules.length === 0) {
        tbody.innerHTML = '<tr><td colspan="5" class="text-center">No ownership rules defined.</td></tr>';
        return;
    }

    tbody.innerHTML = rules.map(r => `
        <tr>
            <td><strong>${escapeHtml(r.entityName)}</strong></td>
            <td><code>${escapeHtml(r.hierarchyPath)}</code></td>
            <td><code>${escapeHtml(r.tenantKeyColumn)}</code></td>
            <td><span class="badge badge-success">${r.massAssignmentGuard ? 'ENABLED' : 'DISABLED'}</span></td>
            <td><span class="badge badge-info">${escapeHtml(r.idorExceptionMode)}</span></td>
        </tr>
    `).join('');
}

function renderLedger(entries) {
    const tbody = document.getElementById('ledger-table-body');
    if (!tbody) return;
    if (!entries || entries.length === 0) {
        tbody.innerHTML = '<tr><td colspan="8" class="text-center">No audit ledger entries recorded.</td></tr>';
        return;
    }

    tbody.innerHTML = entries.map(e => `
        <tr>
            <td><code>${escapeHtml(e.ledgerId)}</code></td>
            <td>${formatDate(e.createdAt)}</td>
            <td>${escapeHtml(e.actorUsername || 'system')} (C#${e.actorCompanyId || 'N/A'})</td>
            <td>${escapeHtml(e.resourceType)} #${escapeHtml(e.resourceId)} (C#${e.resourceCompanyId})</td>
            <td>${escapeHtml(e.eventType)}</td>
            <td><span class="badge ${e.decision === 'ALLOWED' ? 'badge-success' : 'badge-danger'}">${escapeHtml(e.decision)}</span></td>
            <td>${escapeHtml(e.blockReason || '-')}</td>
            <td><span class="hash-code" title="${escapeHtml(e.eventHash)}">${(e.eventHash || '').substring(0, 12)}...</span></td>
        </tr>
    `).join('');
}

async function revokeGrant(authId) {
    if (!confirm(`Are you sure you want to revoke cross-company authorization ${authId}?`)) return;
    try {
        await TenantSecurityApi.revokeCrossCompanyAccess(authId);
        alert('Grant revoked successfully.');
        loadDashboardData();
    } catch (err) {
        alert(`Failed to revoke grant: ${err.message}`);
    }
}

function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function formatDate(dateStr) {
    if (!dateStr) return '-';
    try {
        const d = new Date(dateStr);
        return d.toLocaleString();
    } catch (e) {
        return dateStr;
    }
}

