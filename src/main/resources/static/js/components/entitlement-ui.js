/**
 * ============================================================
 * HIRRAPP SHARED ENTITLEMENT & USAGE UI COMPONENT
 * Module 35: Premium & Pro UI Integration
 * Location: /js/components/entitlement-ui.js
 * ============================================================
 */

import { apiClient } from '/js/core/api-client.js';

let cachedUsageSummary = null;
let cachedTimestamp = 0;
const CACHE_TTL_MS = 15000; // 15-second client-side TTL for fresh quota views

export const entitlementUi = {

    /**
     * Fetch active workspace usage summary from backend
     */
    async getWorkspaceUsage(companyId = null, forceRefresh = false) {
        const now = Date.now();
        if (!forceRefresh && cachedUsageSummary && (now - cachedTimestamp < CACHE_TTL_MS)) {
            return cachedUsageSummary;
        }

        try {
            const url = companyId 
                ? `/api/v1/workspace/usage?companyId=${encodeURIComponent(companyId)}` 
                : '/api/v1/workspace/usage';
            const res = await apiClient.request(url, { method: 'GET' });
            if (res && res.data) {
                cachedUsageSummary = res.data;
                cachedTimestamp = now;
                return cachedUsageSummary;
            }
            return null;
        } catch (e) {
            console.warn('[EntitlementUI] Could not fetch workspace usage:', e);
            return null;
        }
    },

    /**
     * Invalidate in-memory cached quota summary (e.g. after consuming quota or switching company)
     */
    invalidateCache() {
        cachedUsageSummary = null;
        cachedTimestamp = 0;
        window.dispatchEvent(new CustomEvent('workspace-usage-invalidated'));
    },

    /**
     * Evaluate single feature access via 4-tier engine
     */
    async evaluateFeature(featureCode, companyId = null) {
        try {
            const url = companyId
                ? `/api/v1/workspace/features/evaluate?featureCode=${encodeURIComponent(featureCode)}&companyId=${encodeURIComponent(companyId)}`
                : `/api/v1/workspace/features/evaluate?featureCode=${encodeURIComponent(featureCode)}`;
            const res = await apiClient.request(url, { method: 'GET' });
            return res?.data || null;
        } catch (e) {
            return null;
        }
    },

    /**
     * Render an accessible plan badge inside target container
     */
    renderPlanBadge(planTier = 'free', containerEl, options = {}) {
        if (!containerEl) return;
        const tier = (planTier || 'free').toLowerCase();
        const label = options.customLabel || tier.toUpperCase();
        
        let badgeHtml = '';
        if (tier === 'pro') {
            badgeHtml = `<span class="entitlement-badge pro" role="status" aria-label="Pro Subscription Plan">PRO</span>`;
        } else if (tier === 'premium') {
            badgeHtml = `<span class="entitlement-badge premium" role="status" aria-label="Premium Subscription Plan">PREMIUM</span>`;
        } else if (tier === 'enterprise') {
            badgeHtml = `<span class="entitlement-badge enterprise" role="status" aria-label="Enterprise Subscription Plan">ENTERPRISE</span>`;
        } else {
            if (options.showUpgradeLink) {
                const upgradeUrl = options.upgradeUrl || '/app/user/upgrade/upgrade.html';
                badgeHtml = `<a href="${upgradeUrl}" class="lk-upgrade-tag" title="Upgrade to unlock premium features">⚡ UPGRADE</a>`;
            } else {
                badgeHtml = `<span class="entitlement-badge free" role="status" aria-label="Free Subscription Plan">FREE</span>`;
            }
        }
        containerEl.innerHTML = badgeHtml;
    },

    /**
     * Render quota progress items into target element
     */
    renderQuotaList(quotas, containerEl, options = {}) {
        if (!containerEl || !Array.isArray(quotas)) return;

        const html = quotas.map(q => {
            const allowed = q.allowed || 0;
            const used = q.used || 0;
            const pct = allowed > 0 ? Math.min(100, Math.round((used / allowed) * 100)) : 0;
            
            let colorClass = 'success';
            if (pct >= 100) colorClass = 'danger';
            else if (pct >= 80) colorClass = 'warning';

            const remainingText = allowed > 0 
                ? (q.remaining <= 0 ? 'Quota reached' : `${q.remaining} remaining`)
                : 'Unlimited';

            return `
                <div class="entitlement-quota-item" id="quota-item-${q.featureCode}">
                    <div class="entitlement-quota-meta">
                        <span>${escapeHtml(q.featureName || q.featureCode)}</span>
                        <span><strong>${used}</strong> / ${allowed > 0 ? allowed : '∞'} (${remainingText})</span>
                    </div>
                    <div class="entitlement-progress-bar" role="progressbar" aria-valuenow="${used}" aria-valuemin="0" aria-valuemax="${allowed}" aria-label="${escapeHtml(q.featureName || q.featureCode)}">
                        <div class="entitlement-progress-fill ${colorClass}" style="width: ${pct}%;"></div>
                    </div>
                </div>
            `;
        }).join('');

        containerEl.innerHTML = html;
    },

    /**
     * Show modal when a quota limit is exceeded (HTTP 402)
     */
    showQuotaLimitModal(quotaInfo = {}, upgradeUrl = null) {
        let overlay = document.getElementById('entitlement-limit-modal');
        if (!overlay) {
            overlay = document.createElement('div');
            overlay.id = 'entitlement-limit-modal';
            overlay.className = 'quota-modal-overlay';
            document.body.appendChild(overlay);
        }

        const featureName = quotaInfo.featureName || quotaInfo.feature || 'Workspace Operation';
        const limit = quotaInfo.configuredLimit || quotaInfo.allowed || 'the allowed maximum';
        const targetUrl = upgradeUrl || quotaInfo.upgradeUrl || '/app/user/upgrade/upgrade.html';

        overlay.innerHTML = `
            <div class="quota-modal-card" role="dialog" aria-modal="true" aria-labelledby="quota-modal-title">
                <div class="quota-modal-icon">
                    <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2">
                        <circle cx="12" cy="12" r="10"/>
                        <line x1="12" y1="8" x2="12" y2="12"/>
                        <line x1="12" y1="16" x2="12.01" y2="16"/>
                    </svg>
                </div>
                <h3 class="quota-modal-title" id="quota-modal-title">Usage Limit Reached</h3>
                <p class="quota-modal-desc">
                    You have reached the maximum allowed limit of <strong>${limit}</strong> for <strong>${escapeHtml(featureName)}</strong> on your current subscription plan.
                </p>
                <div class="quota-modal-actions">
                    <button type="button" class="quota-modal-btn-secondary" id="btn-close-quota-modal">Dismiss</button>
                    <a href="${targetUrl}" class="quota-modal-btn-primary">Upgrade Plan</a>
                </div>
            </div>
        `;

        overlay.classList.add('active');

        const closeBtn = document.getElementById('btn-close-quota-modal');
        if (closeBtn) {
            closeBtn.onclick = () => overlay.classList.remove('active');
        }
        overlay.onclick = (e) => {
            if (e.target === overlay) overlay.classList.remove('active');
        };
    },

    /**
     * Handle API error from protected endpoints. If 402 or 403, triggers appropriate UI modal.
     */
    handleEntitlementError(err, defaultUpgradeUrl = null) {
        if (err?.status === 402 || err?.data?.error === 'USAGE_LIMIT_EXCEEDED' || err?.message?.includes('exceeded')) {
            this.showQuotaLimitModal({
                feature: err.data?.feature || 'Operation',
                configuredLimit: err.data?.configuredLimit,
                currentUsage: err.data?.currentUsage,
                upgradeUrl: err.data?.upgradeUrl || defaultUpgradeUrl
            });
            return true;
        }

        if (err?.status === 403 && (err?.data?.error === 'FEATURE_NOT_ENTITLED' || err?.message?.includes('entitled'))) {
            this.showQuotaLimitModal({
                feature: err.data?.feature || 'Premium Feature',
                configuredLimit: 'Plan Entitlement Required',
                upgradeUrl: defaultUpgradeUrl
            });
            return true;
        }

        return false;
    }
};

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}
