// Advanced Identity Security UI Controller (Module 122)
document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModals();
    initForms();
    loadDashboardData();

    document.getElementById('btn-refresh')?.addEventListener('click', () => {
        loadDashboardData();
    });

    document.getElementById('btn-lookup-user')?.addEventListener('click', () => {
        const userId = document.getElementById('lookup-user-id')?.value;
        if (userId) lookupUserProfile(userId);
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
    const requestModal = document.getElementById('modal-request');
    const openBtn = document.getElementById('btn-open-request-modal');
    const closeBtn = document.getElementById('modal-request-close');
    const cancelBtn = document.getElementById('modal-request-cancel');

    if (openBtn && requestModal) {
        openBtn.addEventListener('click', () => {
            requestModal.style.display = 'block';
        });
    }

    const closeModal = () => {
        if (requestModal) requestModal.style.display = 'none';
    };

    if (closeBtn) closeBtn.addEventListener('click', closeModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeModal);

    window.addEventListener('click', (event) => {
        if (event.target === requestModal) {
            closeModal();
        }
    });

    // Step-up shortcut button switches to step-up tab
    document.getElementById('btn-open-stepup-modal')?.addEventListener('click', () => {
        const stepUpTabBtn = document.querySelector('[data-tab="tab-stepup"]');
        if (stepUpTabBtn) stepUpTabBtn.click();
    });
}

function initForms() {
    const requestForm = document.getElementById('request-form');
    if (requestForm) {
        requestForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const payload = {
                targetUserId: parseInt(document.getElementById('req-target-user-id').value, 10),
                targetUserEmail: document.getElementById('req-target-user-email').value,
                requestedRole: document.getElementById('req-requested-role').value,
                durationHours: parseInt(document.getElementById('req-duration-hours').value, 10),
                purpose: document.getElementById('req-purpose').value
            };

            try {
                await IdentitySecurityApi.requestPrivilegedAccess(payload);
                alert('Privileged access request submitted for dual-control approval!');
                document.getElementById('modal-request').style.display = 'none';
                requestForm.reset();
                loadDashboardData();
            } catch (err) {
                alert(`Error submitting request: ${err.message}`);
            }
        });
    }

    const stepUpForm = document.getElementById('stepup-form');
    if (stepUpForm) {
        stepUpForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const scope = document.getElementById('stepup-scope').value;
            const credential = document.getElementById('stepup-credential').value;
            const resultBox = document.getElementById('stepup-result-box');
            const resultContainer = document.getElementById('stepup-result-container');

            try {
                const token = await IdentitySecurityApi.verifyStepUp(scope, credential);
                resultContainer.style.display = 'block';
                resultBox.className = 'alert text-success';
                resultBox.innerHTML = `<strong>STEP-UP VERIFIED:</strong> Token <code>${escapeHtml(token.authToken)}</code> issued for scope <code>${escapeHtml(token.operationScope)}</code> (Valid for ${token.validitySeconds} seconds)`;
                stepUpForm.reset();
                loadDashboardData();
            } catch (err) {
                resultContainer.style.display = 'block';
                resultBox.className = 'alert text-danger';
                resultBox.innerHTML = `<strong>STEP-UP FAILED:</strong> ${escapeHtml(err.message)}`;
            }
        });
    }
}

async function loadDashboardData() {
    try {
        const [summary, policies, ledger] = await Promise.allSettled([
            IdentitySecurityApi.getSummary(),
            IdentitySecurityApi.getPolicies(),
            IdentitySecurityApi.getAuditLedger()
        ]);

        if (summary.status === 'fulfilled' && summary.value) {
            renderSummary(summary.value);
            if (summary.value.pendingRequests) {
                renderRequests(summary.value.pendingRequests);
            }
        }

        if (policies.status === 'fulfilled' && policies.value) {
            renderPolicies(policies.value);
        }

        if (ledger.status === 'fulfilled' && ledger.value) {
            renderLedger(ledger.value);
        }
    } catch (err) {
        console.error('Failed to load identity security data', err);
    }
}

function renderSummary(summary) {
    document.getElementById('stat-pam-mode').textContent = summary.status || 'STRICT';
    document.getElementById('stat-total-policies').textContent = `${summary.totalPolicies || 6} / 6 ENFORCED`;
    document.getElementById('stat-pending-requests').textContent = `${summary.pendingPrivilegedRequests || 0} PENDING`;
    document.getElementById('stat-blocked-violations').textContent = `${summary.blockedEscalationAttempts || 0} BLOCKED`;
}

function renderPolicies(policies) {
    const tbody = document.getElementById('policies-table-body');
    if (!tbody) return;
    if (!policies || policies.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" class="text-center">No privileged policies defined.</td></tr>';
        return;
    }

    tbody.innerHTML = policies.map(p => `
        <tr>
            <td><code>${escapeHtml(p.operationCode)}</code></td>
            <td><strong>${escapeHtml(p.operationName)}</strong></td>
            <td><code>${escapeHtml(p.requiredPermission)}</code></td>
            <td><span class="badge ${p.requiresStepUpReauth ? 'badge-warning' : 'badge-info'}">${p.requiresStepUpReauth ? 'REQUIRED' : 'NONE'}</span></td>
            <td>${p.maxReauthAgeSeconds}s</td>
            <td><span class="badge ${p.disallowSelfModification ? 'badge-danger' : 'badge-info'}">${p.disallowSelfModification ? 'BLOCKED' : 'PERMITTED'}</span></td>
            <td><span class="badge ${p.disallowLastAdminDemotion ? 'badge-danger' : 'badge-info'}">${p.disallowLastAdminDemotion ? 'PROTECTED' : 'N/A'}</span></td>
        </tr>
    `).join('');
}

function renderRequests(requests) {
    const tbody = document.getElementById('requests-table-body');
    if (!tbody) return;
    if (!requests || requests.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" class="text-center">No pending privileged access requests.</td></tr>';
        return;
    }

    tbody.innerHTML = requests.map(r => `
        <tr>
            <td><code>${escapeHtml(r.requestId)}</code></td>
            <td>${escapeHtml(r.requesterEmail)}</td>
            <td>${escapeHtml(r.targetUserEmail)}</td>
            <td><span class="badge badge-info">${escapeHtml(r.requestedRole)}</span></td>
            <td><span class="badge badge-warning">${escapeHtml(r.status)}</span></td>
            <td>${formatDate(r.expiresAt)}</td>
            <td>
                ${r.status === 'PENDING' ? `<button class="btn btn-sm btn-primary" onclick="approveRequest('${escapeHtml(r.requestId)}')">Approve</button>` : '-'}
            </td>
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
            <td><code>${escapeHtml(e.auditId)}</code></td>
            <td>${formatDate(e.createdAt)}</td>
            <td><strong>${escapeHtml(e.eventType)}</strong></td>
            <td>${escapeHtml(e.actorEmail)}</td>
            <td>${escapeHtml(e.targetEmail || '-')}</td>
            <td><code>${escapeHtml(e.operationScope)}</code></td>
            <td><span class="badge ${e.outcome === 'SUCCESS' ? 'badge-success' : (e.outcome === 'BLOCKED' || e.outcome === 'DENIED' ? 'badge-danger' : 'badge-warning')}">${escapeHtml(e.outcome)}</span></td>
            <td><span class="hash-code" title="${escapeHtml(e.eventDigestSha256)}">${(e.eventDigestSha256 || '').substring(0, 12)}...</span></td>
        </tr>
    `).join('');
}

async function approveRequest(requestId) {
    if (!confirm(`Are you sure you want to approve privileged access request ${requestId}?`)) return;
    try {
        await IdentitySecurityApi.approvePrivilegedAccess(requestId);
        alert('Privileged access request approved successfully!');
        loadDashboardData();
    } catch (err) {
        alert(`Failed to approve request: ${err.message}`);
    }
}

async function lookupUserProfile(userId) {
    const container = document.getElementById('profile-details-container');
    const box = document.getElementById('profile-details-box');
    try {
        const profile = await IdentitySecurityApi.getUserProfile(userId);
        container.style.display = 'block';
        box.innerHTML = `
            <h3>Security Profile for User #${profile.userId}</h3>
            <p><strong>MFA Enforced For Role:</strong> ${profile.mfaEnforcedForRole ? 'YES' : 'NO'}</p>
            <p><strong>MFA Enabled:</strong> ${profile.mfaEnabled ? 'YES' : 'NO'}</p>
            <p><strong>Failed Login Count:</strong> ${profile.failedLoginCount}</p>
            <p><strong>Locked Until:</strong> ${profile.lockedUntil ? formatDate(profile.lockedUntil) : 'NOT LOCKED'}</p>
            <p><strong>Sessions Revoked Before:</strong> ${profile.sessionsRevokedBefore ? formatDate(profile.sessionsRevokedBefore) : 'NONE'}</p>
            <p><strong>Security Flags:</strong> <code>${escapeHtml(profile.securityFlags || 'NONE')}</code></p>
        `;
    } catch (err) {
        container.style.display = 'block';
        box.innerHTML = `<span class="text-danger">Failed to lookup user profile: ${escapeHtml(err.message)}</span>`;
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

