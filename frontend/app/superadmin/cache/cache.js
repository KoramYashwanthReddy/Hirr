document.addEventListener('DOMContentLoaded', () => {
    loadCacheData();
});

async function getAuthHeaders() {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    return {
        'Content-Type': 'application/json',
        'Authorization': token ? `Bearer ${token}` : ''
    };
}

async function loadCacheData() {
    try {
        const headers = await getAuthHeaders();
        const [metricsRes, policiesRes, diagRes] = await Promise.all([
            fetch('/api/v1/admin/cache/metrics', { headers }),
            fetch('/api/v1/admin/cache/policies', { headers }),
            fetch('/api/v1/admin/cache/diagnostics', { headers })
        ]);

        if (metricsRes.ok) {
            const metrics = await metricsRes.json();
            renderMetrics(metrics);
        }

        let generations = {};
        if (diagRes.ok) {
            const diag = await diagRes.json();
            generations = diag.generations || {};
            renderAudits(diag.recentInvalidations || []);
        }

        if (policiesRes.ok) {
            const policies = await policiesRes.json();
            renderPolicies(policies, generations);
        }
    } catch (err) {
        console.error('Failed to load cache telemetry:', err);
    }
}

function renderMetrics(metrics) {
    const statusEl = document.getElementById('kpi-redis-status');
    const statusSubEl = document.getElementById('kpi-redis-sub');
    if (metrics.redisAvailable) {
        statusEl.innerHTML = '<span class="badge-healthy">OPERATIONAL</span>';
        statusSubEl.textContent = 'Redis Cluster Connected';
    } else {
        statusEl.innerHTML = '<span class="badge-fallback">IN-MEMORY FALLBACK</span>';
        statusSubEl.textContent = 'Graceful resilient memory mode';
    }

    document.getElementById('kpi-hit-ratio').textContent = `${metrics.hitRatio || 0.0}%`;
    document.getElementById('kpi-hit-counts').textContent = `${metrics.cacheHitCount || 0} hits / ${metrics.cacheMissCount || 0} misses`;
    document.getElementById('kpi-stale-suppressed').textContent = metrics.staleWritesSuppressedCount || 0;
    document.getElementById('kpi-fallbacks').textContent = metrics.cacheFallbackCount || 0;
    document.getElementById('kpi-invalidations').textContent = metrics.invalidationCount || 0;
}

function renderPolicies(policies, generations) {
    const tbody = document.getElementById('policies-table-body');
    if (!policies || policies.length === 0) {
        tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; padding:20px; color:#94A3B8;">No cache policies defined</td></tr>';
        return;
    }

    tbody.innerHTML = policies.map(p => {
        const gen = generations[p.category] || 1;
        return `
            <tr>
                <td><strong>${p.category}</strong><br><span style="font-size:0.75rem; color:#64748B;">${p.purpose}</span></td>
                <td><code>${p.keyPrefix}</code></td>
                <td>${p.ttlSeconds}s</td>
                <td>${p.staleWriteProtected ? '<span style="color:#16A34A; font-weight:600;">✓ Active</span>' : '<span style="color:#94A3B8;">-</span>'}</td>
                <td>${p.tenantScoped ? 'Yes (Scoped)' : 'Global'}</td>
                <td><span style="display:inline-block; padding:2px 8px; background:#EEF2FF; color:#4F46E5; border-radius:4px; font-weight:600;">v${gen}</span></td>
                <td style="font-size:0.8125rem; color:#475569;">${p.invalidationTrigger}</td>
                <td>
                    <button class="btn-action-secondary" style="font-size:0.75rem; padding:4px 8px;" onclick="invalidateCategory('${p.category}')">
                        Evict &amp; Bump
                    </button>
                </td>
            </tr>
        `;
    }).join('');
}

function renderAudits(audits) {
    const tbody = document.getElementById('audits-table-body');
    if (!audits || audits.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding:20px; color:#94A3B8;">No recent invalidations recorded</td></tr>';
        return;
    }

    tbody.innerHTML = audits.map(a => `
        <tr>
            <td style="font-size:0.8125rem; color:#64748B;">${a.createdAt ? a.createdAt.replace('T', ' ') : 'Just now'}</td>
            <td><strong>${a.cacheCategory}</strong></td>
            <td><code>${a.cacheKeyPattern}</code></td>
            <td><span style="padding:2px 6px; background:#F1F5F9; border-radius:4px;">${a.generationToken || '-'}</span></td>
            <td>${a.reason || 'Committed domain event'}</td>
            <td>${a.triggeredBy || 'system'}</td>
            <td><span style="color:#16A34A; font-weight:600;">${a.status}</span></td>
        </tr>
    `).join('');
}

async function refreshCatalog() {
    if (!confirm('Are you sure you want to refresh the published plan catalog cache? This will evict cached catalog entries and bump the generation token across all instances.')) return;
    try {
        const headers = await getAuthHeaders();
        const res = await fetch('/api/v1/admin/cache/refresh/plans', {
            method: 'POST',
            headers
        });
        if (res.ok) {
            alert('Published plan catalog cache invalidated successfully.');
            loadCacheData();
        } else {
            alert('Failed to refresh catalog cache: ' + res.statusText);
        }
    } catch (err) {
        alert('Error: ' + err.message);
    }
}

async function invalidateCategory(category) {
    if (!confirm(`Evict and bump generation for cache category '${category}'?`)) return;
    try {
        const headers = await getAuthHeaders();
        const res = await fetch(`/api/v1/admin/cache/invalidate/${category}`, {
            method: 'POST',
            headers
        });
        if (res.ok) {
            alert(`Cache category ${category} invalidated successfully.`);
            loadCacheData();
        } else {
            alert('Failed to invalidate category: ' + res.statusText);
        }
    } catch (err) {
        alert('Error: ' + err.message);
    }
}

async function resetMetrics() {
    if (!confirm('Reset operational telemetry counters (hits, misses, fallbacks)?')) return;
    try {
        const headers = await getAuthHeaders();
        const res = await fetch('/api/v1/admin/cache/metrics/reset', {
            method: 'POST',
            headers
        });
        if (res.ok) {
            loadCacheData();
        }
    } catch (err) {
        alert('Error: ' + err.message);
    }
}
