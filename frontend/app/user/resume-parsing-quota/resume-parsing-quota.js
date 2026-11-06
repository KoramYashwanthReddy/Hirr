/**
 * HirrApp Resume Intelligence Module 17 — Parsing Quotas & Usage Accounting Controller
 */

import { ResumeParsingQuotaApi } from './resume-parsing-quota.api.js';

let currentPage = 0;
const pageSize = 10;
let totalPages = 1;
let currentFilter = 'ALL';
let cachedUsageList = [];

if (typeof document !== 'undefined') {
    document.addEventListener('DOMContentLoaded', () => {
        initQuotaPage();
    });
}

export async function initQuotaPage() {
    setupEventListeners();
    await refreshAllData();
}

function setupEventListeners() {
    const btnRefresh = document.getElementById('btn-refresh');
    if (btnRefresh) {
        btnRefresh.addEventListener('click', () => refreshAllData());
    }

    const filterSelect = document.getElementById('filter-status-select');
    if (filterSelect) {
        filterSelect.addEventListener('change', (e) => {
            currentFilter = e.target.value;
            renderFilteredHistory();
        });
    }

    const btnPrev = document.getElementById('btn-prev-page');
    if (btnPrev) {
        btnPrev.addEventListener('click', () => {
            if (currentPage > 0) {
                currentPage--;
                loadUsageHistory(currentPage);
            }
        });
    }

    const btnNext = document.getElementById('btn-next-page');
    if (btnNext) {
        btnNext.addEventListener('click', () => {
            if (currentPage < totalPages - 1) {
                currentPage++;
                loadUsageHistory(currentPage);
            }
        });
    }
}

export async function refreshAllData() {
    showAlert('', 'none');
    try {
        await Promise.all([
            loadEntitlement(),
            loadUsageSummary(),
            loadUsageHistory(currentPage)
        ]);
    } catch (err) {
        console.error('Failed to load quota details:', err);
        showAlert(err.message || 'Failed to load parsing quota data.', 'error');
    }
}

async function loadEntitlement() {
    try {
        const entitlement = await ResumeParsingQuotaApi.getEntitlement();
        if (entitlement) {
            renderEntitlement(entitlement);
        }
    } catch (err) {
        console.warn('Could not fetch entitlement:', err);
    }
}

async function loadUsageSummary() {
    try {
        const summary = await ResumeParsingQuotaApi.getUsageSummary();
        if (summary) {
            renderUsageSummary(summary);
        }
    } catch (err) {
        console.warn('Could not fetch usage summary:', err);
    }
}

export async function loadUsageHistory(page = 0) {
    try {
        const tbody = document.getElementById('usage-history-tbody');
        if (tbody) {
            tbody.innerHTML = `<tr class="table-loading-row"><td colspan="7" class="text-center py-4">Loading usage operations...</td></tr>`;
        }

        const data = await ResumeParsingQuotaApi.getUsageHistory(page, pageSize);
        if (data && data.content) {
            cachedUsageList = data.content;
            totalPages = data.totalPages || 1;
            renderFilteredHistory();
            updatePaginationControls(data);
        } else if (Array.isArray(data)) {
            cachedUsageList = data;
            totalPages = 1;
            renderFilteredHistory();
        }
    } catch (err) {
        console.warn('Could not fetch usage history:', err);
        const tbody = document.getElementById('usage-history-tbody');
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="7" class="text-center py-4 text-danger">Failed to load history: ${escapeHtml(err.message)}</td></tr>`;
        }
    }
}

export function renderEntitlement(entitlement) {
    const tier = entitlement.subscriptionTier || 'FREE';
    const badgeEl = document.getElementById('badge-subscription-tier');
    if (badgeEl) {
        badgeEl.textContent = tier.toUpperCase();
        badgeEl.className = `plan-badge badge-tier-${tier.toLowerCase()}`;
    }

    const descEl = document.getElementById('banner-plan-desc');
    if (descEl) {
        if (entitlement.isUnlimited) {
            descEl.textContent = `Your ${tier} subscription includes unlimited resume parsing per month.`;
        } else {
            descEl.textContent = `Your ${tier} plan grants ${entitlement.monthlyLimit} parses per monthly billing cycle.`;
        }
    }

    const planTierEl = document.getElementById('entitlement-tier');
    if (planTierEl) planTierEl.textContent = tier;

    const startEl = document.getElementById('entitlement-period-start');
    if (startEl && entitlement.periodStart) {
        startEl.textContent = formatDate(entitlement.periodStart);
    }

    const endEl = document.getElementById('entitlement-period-end');
    if (endEl && entitlement.periodEnd) {
        endEl.textContent = formatDate(entitlement.periodEnd);
    }
}

export function renderUsageSummary(summary) {
    const isUnlimited = summary.isUnlimited || summary.totalAllocated === -1;

    // Stat Cards
    const allocEl = document.getElementById('stat-allocated');
    if (allocEl) allocEl.textContent = isUnlimited ? 'Unlimited' : summary.totalAllocated;

    const consumedEl = document.getElementById('stat-consumed');
    if (consumedEl) consumedEl.textContent = summary.consumedCount;

    const reservedEl = document.getElementById('stat-reserved');
    if (reservedEl) reservedEl.textContent = summary.reservedCount;

    const remainingEl = document.getElementById('stat-remaining');
    if (remainingEl) {
        remainingEl.textContent = isUnlimited ? 'Unlimited' : Math.max(0, summary.remainingAvailable);
    }

    // Meter bar
    const barFill = document.getElementById('meter-bar-fill');
    const pctText = document.getElementById('meter-percentage-text');
    const usedText = document.getElementById('meter-used-count');
    const resetDate = document.getElementById('meter-reset-date');
    const warningBanner = document.getElementById('quota-warning-banner');

    if (resetDate && summary.periodEnd) {
        resetDate.textContent = `Resets: ${formatDate(summary.periodEnd)}`;
    }

    if (isUnlimited) {
        if (pctText) pctText.textContent = 'Unlimited (Active)';
        if (barFill) {
            barFill.style.width = '100%';
            barFill.className = 'meter-bar-fill';
        }
        if (usedText) usedText.textContent = `${summary.consumedCount} parses consumed`;
        if (warningBanner) warningBanner.classList.add('d-none');
    } else {
        const total = summary.totalAllocated || 1;
        const used = summary.consumedCount + summary.reservedCount;
        const pct = Math.min(100, Math.round((used / total) * 100));

        if (pctText) pctText.textContent = `${pct}% Used`;
        if (usedText) usedText.textContent = `${used} of ${total} used (${summary.remainingAvailable} remaining)`;

        if (barFill) {
            barFill.style.width = `${pct}%`;
            barFill.className = 'meter-bar-fill';
            if (pct >= 100) {
                barFill.classList.add('danger');
            } else if (pct >= 80) {
                barFill.classList.add('warning');
            }
        }

        if (warningBanner) {
            if (summary.remainingAvailable <= 0) {
                warningBanner.classList.remove('d-none');
            } else {
                warningBanner.classList.add('d-none');
            }
        }
    }
}

function renderFilteredHistory() {
    const tbody = document.getElementById('usage-history-tbody');
    if (!tbody) return;

    let items = cachedUsageList;
    if (currentFilter !== 'ALL') {
        items = items.filter(op => op.status === currentFilter);
    }

    if (items.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" class="text-center py-4 text-muted">No usage operations found for this filter.</td></tr>`;
        return;
    }

    tbody.innerHTML = items.map(op => `
        <tr>
            <td><code>#${op.id}</code></td>
            <td>${formatDateTime(op.createdAt)}</td>
            <td><span class="badge badge-op-type">${escapeHtml(op.operationType || 'STANDARD_PARSE')}</span></td>
            <td><span class="status-pill status-${(op.status || '').toLowerCase()}">${escapeHtml(op.status || '')}</span></td>
            <td><strong>${op.quantity > 0 ? op.quantity : 1}</strong></td>
            <td><code>${escapeHtml(op.jobKey || op.idempotencyKey || '--')}</code></td>
            <td><small class="text-muted">${escapeHtml(op.notes || '--')}</small></td>
        </tr>
    `).join('');
}

function updatePaginationControls(data) {
    const prevBtn = document.getElementById('btn-prev-page');
    const nextBtn = document.getElementById('btn-next-page');
    const pageInd = document.getElementById('page-indicator');
    const infoEl = document.getElementById('pagination-info');

    if (prevBtn) prevBtn.disabled = data.first !== undefined ? data.first : currentPage === 0;
    if (nextBtn) nextBtn.disabled = data.last !== undefined ? data.last : currentPage >= totalPages - 1;
    if (pageInd) pageInd.textContent = `Page ${currentPage + 1} of ${totalPages}`;
    if (infoEl) {
        const total = data.totalElements !== undefined ? data.totalElements : cachedUsageList.length;
        infoEl.textContent = `Showing ${cachedUsageList.length} of ${total} entries`;
    }
}

function showAlert(message, type = 'error') {
    const box = document.getElementById('quota-alert-box');
    if (!box) return;

    if (!message || type === 'none') {
        box.className = 'quota-alert-box d-none';
        box.textContent = '';
        return;
    }

    box.className = `quota-alert-box alert-${type}`;
    box.textContent = message;
}

function formatDate(isoStr) {
    if (!isoStr) return '--';
    try {
        const d = new Date(isoStr);
        return d.toLocaleDateString(undefined, { year: 'numeric', month: 'short', day: 'numeric' });
    } catch (_) {
        return isoStr;
    }
}

function formatDateTime(isoStr) {
    if (!isoStr) return '--';
    try {
        const d = new Date(isoStr);
        return d.toLocaleDateString(undefined, {
            month: 'short',
            day: 'numeric',
            hour: '2-digit',
            minute: '2-digit'
        });
    } catch (_) {
        return isoStr;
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
