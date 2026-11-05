/**
 * HirrApp Module 29: Subscription Reconciliation & Lifecycle Sync UI Component
 * Vanilla JavaScript implementation for displaying provider synchronization status,
 * pending plan changes, and triggering targeted subscription reconciliations.
 */
(function() {
    'use strict';

    class SubscriptionReconciliationWidget {
        constructor(containerId, companyId) {
            this.container = document.getElementById(containerId);
            this.companyId = companyId;
            this.statusEndpoint = `/api/v1/billing/reconciliation/status/${companyId}`;
            this.reconcileEndpoint = '/api/v1/billing/reconciliation/targeted';
        }

        async init() {
            if (!this.container || !this.companyId) return;
            await this.loadStatus();
        }

        async loadStatus() {
            try {
                this.renderLoading();
                const token = localStorage.getItem('token') || sessionStorage.getItem('token');
                const headers = { 'Content-Type': 'application/json' };
                if (token) headers['Authorization'] = `Bearer ${token}`;

                const response = await fetch(this.statusEndpoint, { headers });
                if (!response.ok) {
                    throw new Error(`Failed to load reconciliation status (HTTP ${response.status})`);
                }

                const resJson = await response.json();
                const data = resJson.data || resJson;
                this.render(data);
            } catch (err) {
                this.renderError(err.message);
            }
        }

        async triggerReconciliation() {
            try {
                const btn = document.getElementById('btn-trigger-reconciliation');
                if (btn) {
                    btn.disabled = true;
                    btn.innerText = 'Syncing...';
                }

                const token = localStorage.getItem('token') || sessionStorage.getItem('token');
                const headers = { 'Content-Type': 'application/json' };
                if (token) headers['Authorization'] = `Bearer ${token}`;

                const response = await fetch(this.reconcileEndpoint, {
                    method: 'POST',
                    headers,
                    body: JSON.stringify({
                        companyId: this.companyId,
                        dryRun: false,
                        forceRefresh: true
                    })
                });

                if (!response.ok) {
                    throw new Error(`Reconciliation failed (HTTP ${response.status})`);
                }

                const resJson = await response.json();
                const result = resJson.data || resJson;
                this.render(result);
            } catch (err) {
                alert('Sync failed: ' + err.message);
                await this.loadStatus();
            }
        }

        renderLoading() {
            this.container.innerHTML = `
                <div style="padding: 16px; text-align: center; color: #64748b; font-size: 13px;">
                    Checking subscription synchronization with payment provider...
                </div>
            `;
        }

        renderError(msg) {
            this.container.innerHTML = `
                <div style="padding: 12px; border-radius: 6px; background: #fef2f2; border: 1px solid #fecaca; color: #991b1b; font-size: 13px;">
                    <strong>Synchronization Error:</strong> ${this.escapeHtml(msg)}
                    <button type="button" onclick="window.subscriptionReconciliationWidget.loadStatus()" style="margin-left: 8px; font-size: 11px; padding: 2px 6px; cursor: pointer;">Retry</button>
                </div>
            `;
        }

        render(data) {
            const hasDiscrepancy = data.discrepancyFound;
            const statusBefore = data.statusBefore || 'ACTIVE';
            const statusAfter = data.statusAfter || statusBefore;
            const message = data.message || 'Subscription state is fully synchronized.';

            const badgeBg = hasDiscrepancy ? '#fef3c7' : '#dcfce7';
            const badgeColor = hasDiscrepancy ? '#92400e' : '#166534';
            const badgeText = hasDiscrepancy ? '⚠️ Desync Resolved' : '✓ Synchronized';

            this.container.innerHTML = `
                <div style="border: 1px solid #e2e8f0; border-radius: 8px; padding: 18px; background: #ffffff; margin-bottom: 20px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px;">
                        <div>
                            <h4 style="margin: 0; font-size: 15px; font-weight: 600; color: #0f172a;">Billing Provider Synchronization</h4>
                            <p style="margin: 2px 0 0 0; font-size: 12px; color: #64748b;">Current Status: <strong>${this.escapeHtml(statusAfter)}</strong></p>
                        </div>
                        <div style="display: flex; gap: 8px; align-items: center;">
                            <span style="display: inline-block; padding: 4px 10px; border-radius: 9999px; font-size: 11px; font-weight: 600; background: ${badgeBg}; color: ${badgeColor};">
                                ${badgeText}
                            </span>
                            <button id="btn-trigger-reconciliation" type="button" onclick="window.subscriptionReconciliationWidget.triggerReconciliation()" style="padding: 6px 12px; font-size: 12px; font-weight: 500; background: #2563eb; color: #fff; border: none; border-radius: 4px; cursor: pointer;">
                                Reconcile Now
                            </button>
                        </div>
                    </div>
                    <div style="font-size: 12px; color: #475569; padding: 8px 12px; background: #f8fafc; border-radius: 4px; border: 1px solid #f1f5f9;">
                        ${this.escapeHtml(message)}
                    </div>
                </div>
            `;
        }

        escapeHtml(str) {
            if (!str) return '';
            return String(str)
                .replace(/&/g, '&amp;')
                .replace(/</g, '&lt;')
                .replace(/>/g, '&gt;')
                .replace(/"/g, '&quot;')
                .replace(/'/g, '&#39;');
        }
    }

    window.SubscriptionReconciliationWidget = SubscriptionReconciliationWidget;
})();

