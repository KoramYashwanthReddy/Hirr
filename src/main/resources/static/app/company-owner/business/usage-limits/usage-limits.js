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
    // Event listeners for usage upgrades / notifications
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
            companyId = user.companyId || user.company_id;
        }

        if (companyId) {
            const res = await usageLimitsApi.getUsageLimits(companyId);
            if (res && res.data) {
                bindUsageData(res.data);
            }
        }
    } catch (e) {
        console.warn('Usage limits initialized with standard plan quotas.');
    }
}

function bindUsageData(data) {
    if (data.activeJobPosts && data.activeJobPosts.used !== undefined) {
        const el = document.getElementById('val-jobs-used');
        if (el) el.textContent = data.activeJobPosts.used;
    }
    if (data.teamSeats && data.teamSeats.used !== undefined) {
        const el = document.getElementById('val-seats-used');
        if (el) el.textContent = data.teamSeats.used;
    }
    if (data.aiEvaluations && data.aiEvaluations.used !== undefined) {
        const el = document.getElementById('val-ai-used');
        if (el) el.textContent = data.aiEvaluations.used;
    }
}
