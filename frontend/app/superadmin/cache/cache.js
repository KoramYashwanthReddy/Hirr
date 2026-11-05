document.addEventListener('DOMContentLoaded', () => {
    loadCacheData();
});

let cachedPoliciesList = [];

async function getAuthHeaders() {
    const token = localStorage.getItem('hyrrapp_access_token') || localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    return {
        'Content-Type': 'application/json',
        'Authorization': token ? `Bearer ${token}` : ''
    };
}

async function loadCacheData() {
    try {
        const headers = await getAuthHeaders();
        const [metricsRes, policiesRes, failuresRes, outageRes] = await Promise.all([
            fetch('/api/v1/admin/cache/distributed/metrics', { headers }),
            fetch('/api/v1/admin/cache/distributed/policies', { headers }),
            fetch('/api/v1/admin/cache/distributed/invalidations/failures', { headers }),
            fetch('/api/v1/admin/cache/distributed/outage-policies', { headers })
        ]);

        if (metricsRes.ok) {
            const metrics = await metricsRes.json();
            renderMetrics(metrics);
        }

        if (policiesRes.ok) {
            const policies = await policiesRes.json();
            cachedPoliciesList = policies;
            renderPolicies(policies);
            populateNamespaceSelect(policies);
        }

        if (failuresRes.ok) {
            const failures = await failuresRes.json();
            renderFailures(failures);
        }

        if (outageRes.ok) {
            const outagePolicies = await outageRes.json();
            renderOutagePolicies(outagePolicies);
        }
    } catch (err) {
        console.error('Failed to load distributed cache telemetry:', err);
    }
}

function renderMetrics(metrics) {
    const statusEl = document.getElementById('kpi-redis-status');
    const statusSubEl = document.getElementById('kpi-redis-sub');
    if (metrics.redisAvailable) {
        statusEl.innerHTML = '<span class="badge-healthy">OPERATIONAL</span>';
        statusSubEl.textContent = metrics.connectionStatus || 'Redis Connected';
    } else {
        statusEl.innerHTML = '<span class="badge-fallback">DEGRADED FALLBACK</span>';
        statusSubEl.textContent = 'Graceful local/PostgreSQL mode';
    }

    document.getElementById('kpi-hit-ratio').textContent = `${metrics.hitRatio || 0.0}%`;
    document.getElementById('kpi-hit-counts').textContent = `${metrics.cacheHits || 0} hits / ${metrics.cacheMisses || 0} misses (${metrics.totalRequests || 0} total)`;
    document.getElementById('kpi-stale-suppressed').textContent = metrics.staleWritesSuppressed || 0;
    document.getElementById('kpi-fallbacks').textContent = metrics.cacheFallbacks || 0;
    document.getElementById('kpi-invalidations').textContent = metrics.invalidationCount || 0;
    document.getElementById('kpi-invalidation-sub').textContent = `${metrics.pendingInvalidations || 0} pending / ${metrics.failedInvalidations || 0} failed`;
    document.getElementById('kpi-policies-count').textContent = metrics.registeredNamespacesCount || 0;
}

function renderPolicies(policies) {
    const tbody = document.getElementById('policies-table-body');
    if (!policies || policies.length === 0) {
        tbody.innerHTML = '<tr><td colspan="9" style="text-align:center; padding:20px; color:#94A3B8;">No distributed cache policies registered</td></tr>';
        return;
    }

    tbody.innerHTML = policies.map(p => {
        const isActive = p.status === 'ACTIVE';
        const statusBadge = isActive ? '<span class="badge-active">ACTIVE</span>' : '<span class="badge-disabled">DISABLED</span>';
        const toggleTarget = isActive ? 'DISABLED' : 'ACTIVE';
        const toggleLabel = isActive ? 'Disable' : 'Enable';

        return `
            <tr>
                <td><code><strong>${escapeHtml(p.namespace)}</strong></code></td>
                <td>
                    <div style="font-weight:600; color:#1E293B;">${escapeHtml(p.serviceName || '')}</div>
                    <div style="font-size:0.75rem; color:#64748B;">${escapeHtml(p.domain || '')}</div>
                </td>
                <td><code style="font-size:0.75rem;">${escapeHtml(p.canonicalSource || '')}</code></td>
                <td>${p.defaultTtlSeconds}s / ${p.maxTtlSeconds}s</td>
                <td>${Math.round((p.jitterRatio || 0.15) * 100)}%</td>
                <td>${p.allowNegativeCaching ? '<span style="color:#15803D;">Yes (' + p.negativeTtlSeconds + 's)</span>' : '<span style="color:#94A3B8;">No</span>'}</td>
                <td>${p.tenantIsolated ? '<span style="color:#4338CA; font-weight:600;">Yes</span>' : '<span style="color:#64748B;">Global</span>'}</td>
                <td>${statusBadge}</td>
                <td>
                    <div style="display:flex; gap:6px;">
                        <button class="btn-action-sm" onclick="togglePolicyStatus('${p.namespace}', '${toggleTarget}')">${toggleLabel}</button>
                        <button class="btn-action-sm" style="color:#DC2626;" onclick="openEvictionForNamespace('${p.namespace}')">Evict</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

function renderFailures(failures) {
    const tbody = document.getElementById('failures-table-body');
    if (!failures || failures.length === 0) {
        tbody.innerHTML = '<tr><td colspan="9" style="text-align:center; padding:20px; color:#15803D; font-weight:500;">✓ No failed invalidation events. Cache reconciliation is fully synchronized.</td></tr>';
        return;
    }

    tbody.innerHTML = failures.map(f => `
        <tr>
            <td><code>${escapeHtml(f.invalidationId || '')}</code></td>
            <td><code>${escapeHtml(f.namespace || '')}</code></td>
            <td><code>${escapeHtml(f.cacheKeyPattern || '')}</code></td>
            <td>${f.tenantId ? escapeHtml(f.tenantId) : '<span style="color:#94A3B8;">—</span>'}</td>
            <td>${escapeHtml(f.reason || '')}</td>
            <td><span style="font-weight:600; color:#DC2626;">${f.retryCount || 0}</span></td>
            <td><span style="color:#B91C1C; font-size:0.75rem;">${escapeHtml(f.errorMessage || 'Unknown error')}</span></td>
            <td><span style="font-size:0.75rem; color:#64748B;">${f.createdAt ? new Date(f.createdAt).toLocaleString() : ''}</span></td>
            <td>
                <button class="btn-action-sm" onclick="retrySingleInvalidation(${f.id})">Retry</button>
            </td>
        </tr>
    `).join('');
}

function renderOutagePolicies(matrix) {
    const tbody = document.getElementById('outage-policies-body');
    if (!matrix || Object.keys(matrix).length === 0) {
        tbody.innerHTML = '<tr><td colspan="2" style="text-align:center; padding:20px; color:#94A3B8;">No outage policies found</td></tr>';
        return;
    }

    tbody.innerHTML = Object.entries(matrix).map(([type, strategy]) => `
        <tr>
            <td><code><strong>${escapeHtml(type)}</strong></code></td>
            <td style="line-height:1.4;">${escapeHtml(strategy)}</td>
        </tr>
    `).join('');
}

function populateNamespaceSelect(policies) {
    const select = document.getElementById('evictNamespace');
    if (!select) return;

    select.innerHTML = '<option value="">-- Select Namespace --</option>' +
        policies.map(p => `<option value="${p.namespace}">${p.namespace} (${p.serviceName})</option>`).join('');
}

function onNamespaceSelectChange() {
    const ns = document.getElementById('evictNamespace').value;
    const patternInput = document.getElementById('evictPattern');
    if (ns) {
        patternInput.value = `${ns}:*`;
    } else {
        patternInput.value = '';
    }
}

function openEvictionModal() {
    document.getElementById('evictionModal').style.display = 'flex';
}

function closeEvictionModal() {
    document.getElementById('evictionModal').style.display = 'none';
}

function openEvictionForNamespace(ns) {
    openEvictionModal();
    const select = document.getElementById('evictNamespace');
    select.value = ns;
    onNamespaceSelectChange();
}

async function submitTargetedEviction(e) {
    e.preventDefault();

    const namespace = document.getElementById('evictNamespace').value;
    const cacheKeyPattern = document.getElementById('evictPattern').value;
    const tenantId = document.getElementById('evictTenantId').value;
    const reason = document.getElementById('evictReason').value;
    const dryRun = document.getElementById('evictDryRun').checked;

    if (!reason || reason.trim().length < 5) {
        alert('Mandatory justification reason must be at least 5 characters long for audit logging.');
        return;
    }

    try {
        const headers = await getAuthHeaders();
        const res = await fetch('/api/v1/admin/cache/distributed/evict', {
            method: 'POST',
            headers,
            body: JSON.stringify({
                namespace,
                cacheKeyPattern,
                tenantId: tenantId ? tenantId.trim() : null,
                reason,
                dryRun
            })
        });

        const data = await res.json();
        if (res.ok) {
            alert(`Targeted Eviction Success: ${data.message} ${dryRun ? '(Dry Run Mode)' : ''}`);
            closeEvictionModal();
            loadCacheData();
        } else {
            alert(`Targeted Eviction Error: ${data.message || 'Operation failed'}`);
        }
    } catch (err) {
        console.error('Eviction submission error:', err);
        alert('Failed to connect to cache eviction endpoint.');
    }
}

async function togglePolicyStatus(namespace, status) {
    if (!confirm(`Are you sure you want to change status of cache namespace [${namespace}] to ${status}?`)) {
        return;
    }

    try {
        const headers = await getAuthHeaders();
        const res = await fetch(`/api/v1/admin/cache/distributed/policies/${encodeURIComponent(namespace)}/status?status=${encodeURIComponent(status)}`, {
            method: 'POST',
            headers
        });

        if (res.ok) {
            loadCacheData();
        } else {
            alert('Failed to update cache policy status.');
        }
    } catch (err) {
        console.error('Error toggling policy status:', err);
    }
}

async function retrySingleInvalidation(id) {
    try {
        const headers = await getAuthHeaders();
        const res = await fetch(`/api/v1/admin/cache/distributed/invalidations/${id}/retry`, {
            method: 'POST',
            headers
        });

        if (res.ok) {
            loadCacheData();
        } else {
            alert('Retry execution failed.');
        }
    } catch (err) {
        console.error('Error retrying invalidation:', err);
    }
}

async function retryAllFailedInvalidations() {
    try {
        const headers = await getAuthHeaders();
        const res = await fetch('/api/v1/admin/cache/distributed/invalidations/retry-all?maxRetries=5', {
            method: 'POST',
            headers
        });

        if (res.ok) {
            const data = await res.json();
            alert(`Successfully retried ${data.retriedCount || 0} failed invalidations.`);
            loadCacheData();
        } else {
            alert('Bulk retry request failed.');
        }
    } catch (err) {
        console.error('Error in bulk retry:', err);
    }
}

function escapeHtml(text) {
    if (!text) return '';
    return String(text)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}
