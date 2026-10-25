// ==================================================
// COMPANY OWNER BUSINESS - USAGE & LIMITS JS
// Location: company-owner/business/usage-limits/usage-limits.js
// ==================================================

import { usageLimitsApi } from './usage-limits.api.js';

// ==================================================
// INITIALIZATION
// ==================================================
export async function initUsageLimits() {
    setupEventListeners();
    await loadUsageMetrics();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initUsageLimits);
} else {
    initUsageLimits();
}

// ==================================================
// EVENT LISTENERS
// ==================================================
function setupEventListeners() {
    window.addEventListener('company-switched', async () => {
        await loadUsageMetrics();
    });
}

// ==================================================
// UI RENDERING & DATA FETCH
// ==================================================
async function loadUsageMetrics() {
    try {
        const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        let companyId = null;
        if (userStr) {
            const user = JSON.parse(userStr);
            companyId = user.companyId || user.company_id || user.activeCompanyId;
        }

        const data = await usageLimitsApi.getUsageLimits(companyId);
        if (data) {
            bindUsageData(data);
        }
    } catch (e) {
        console.warn('Failed to load usage limits from backend:', e);
    }
}

function bindUsageData(summary) {
    if (!summary) return;

    // 1. Update Plan Badge
    const planBadge = document.getElementById('co-plan-badge');
    if (planBadge) {
        const name = summary.planName || summary.planTier || 'Free Tier';
        planBadge.textContent = name.toUpperCase();
        if (summary.planTier === 'pro') {
            planBadge.style.background = '#2563EB';
            planBadge.style.color = '#FFFFFF';
        } else if (summary.planTier === 'enterprise') {
            planBadge.style.background = '#7C3AED';
            planBadge.style.color = '#FFFFFF';
        } else {
            planBadge.style.background = '#F1F5F9';
            planBadge.style.color = '#475569';
        }
    }

    const quotas = summary.quotas || [];
    const quotaMap = {};
    quotas.forEach(q => {
        quotaMap[q.featureCode] = q;
    });

    // Metric 1: Job Postings
    updateQuotaMetric('jobs', quotaMap['JOB_POSTINGS'] || { used: 0, allowed: 5, remaining: 5 });

    // Metric 2: Team Seats
    updateQuotaMetric('seats', quotaMap['RECRUITER_SEATS'] || { used: 0, allowed: 1, remaining: 1 });

    // Metric 3: Candidate Searches
    updateQuotaMetric('search', quotaMap['CANDIDATE_SEARCH'] || { used: 0, allowed: 20, remaining: 20 });

    // Metric 4: Candidate Profile & Resume Exports
    updateQuotaMetric('exports', quotaMap['RESUME_EXPORTS'] || { used: 0, allowed: 3, remaining: 3 });
}

function updateQuotaMetric(prefix, quota) {
    const used = quota.used || 0;
    const allowed = quota.allowed || 0;
    const remaining = quota.remaining !== undefined ? quota.remaining : Math.max(0, allowed - used);
    const pct = allowed > 0 ? Math.min(100, Math.round((used / allowed) * 100)) : 0;

    const usedEl = document.getElementById(`val-${prefix}-used`);
    const limitEl = document.getElementById(`val-${prefix}-limit`);
    const progressEl = document.getElementById(`progress-${prefix}`);
    const pctEl = document.getElementById(`footer-${prefix}-pct`);
    const availEl = document.getElementById(`footer-${prefix}-avail`);

    if (usedEl) usedEl.textContent = used;
    if (limitEl) limitEl.textContent = allowed > 0 ? allowed : 'Unlimited';
    if (progressEl) {
        progressEl.style.width = `${pct}%`;
        if (pct >= 100) {
            progressEl.className = 'co-progress-fill amber';
        }
    }
    if (pctEl) pctEl.textContent = `${pct}% consumed`;
    if (availEl) {
        if (remaining <= 0 && allowed > 0) {
            availEl.textContent = 'Quota Reached';
            availEl.className = 'co-status-text';
            availEl.style.color = '#EF4444';
            availEl.style.fontWeight = '600';
        } else {
            availEl.textContent = allowed > 0 ? `${remaining} Available` : 'Unlimited';
            availEl.className = 'co-status-text green';
        }
    }
}
