/**
 * HirrApp Module 28: Recruitment Quota & Entitlement UI Component
 * Vanilla JavaScript implementation for rendering real-time recruitment usage quotas,
 * progress bars, countdown reset timers, and feature entitlement badges.
 */
(function() {
    'use strict';

    const CANONICAL_FEATURES = [
        { key: 'APPLICATION_PIPELINE', label: 'Application Pipeline & Stages', type: 'BOOLEAN' },
        { key: 'ADVANCED_SCREENING', label: 'Advanced Candidate Screening', type: 'BOOLEAN' },
        { key: 'INTERVIEW_SCHEDULING', label: 'Interview Scheduling & Coordination', type: 'METERED' },
        { key: 'INTERVIEW_EVALUATION_SCORECARDS', label: 'Interview Evaluation Scorecards', type: 'BOOLEAN' },
        { key: 'HIRING_DECISION_WORKFLOW', label: 'Collaborative Hiring Decision Workflow', type: 'BOOLEAN' },
        { key: 'OFFER_MANAGEMENT', label: 'Offer Generation & Approvals', type: 'BOOLEAN' },
        { key: 'CANDIDATE_RECRUITER_MESSAGING', label: 'Candidate Direct Messaging', type: 'METERED' },
        { key: 'RECRUITMENT_ANALYTICS', label: 'Recruitment Analytics & Insights', type: 'BOOLEAN' }
    ];

    class RecruitmentQuotaManager {
        constructor(containerId) {
            this.container = document.getElementById(containerId);
            this.endpoint = '/api/v1/entitlements/enforce/usage';
            this.pollInterval = null;
        }

        async init() {
            if (!this.container) return;
            await this.loadUsageSummary();
            // Refresh every 60 seconds
            this.pollInterval = setInterval(() => this.loadUsageSummary(), 60000);
        }

        destroy() {
            if (this.pollInterval) {
                clearInterval(this.pollInterval);
            }
        }

        async loadUsageSummary() {
            try {
                this.renderLoading();
                const token = localStorage.getItem('token') || sessionStorage.getItem('token');
                const headers = { 'Content-Type': 'application/json' };
                if (token) {
                    headers['Authorization'] = `Bearer ${token}`;
                }

                const response = await fetch(this.endpoint, { headers });
                if (!response.ok) {
                    throw new Error(`Failed to load recruitment usage (Status: ${response.status})`);
                }

                const resJson = await response.json();
                const summary = resJson.data || resJson;
                this.render(summary);
            } catch (err) {
                this.renderError(err.message);
            }
        }

        renderLoading() {
            if (!this.container.hasChildNodes()) {
                this.container.innerHTML = `
                    <div class="quota-loading-state" style="padding: 20px; text-align: center; color: #64748b;">
                        <span class="spinner" style="display: inline-block; width: 24px; height: 24px; border: 2px solid #cbd5e1; border-top-color: #2563eb; border-radius: 50%; animation: spin 1s linear infinite;"></span>
                        <p style="margin-top: 8px;">Loading recruitment quotas and entitlements...</p>
                    </div>
                `;
            }
        }

        renderError(message) {
            this.container.innerHTML = `
                <div class="quota-error-alert" style="padding: 16px; border-radius: 8px; background-color: #fef2f2; border: 1px solid #fecaca; color: #991b1b; margin-bottom: 16px;">
                    <strong>Unable to load recruitment usage quotas:</strong> ${this.escapeHtml(message)}
                    <button type="button" onclick="window.recruitmentQuotaManager.loadUsageSummary()" style="margin-left: 12px; padding: 4px 8px; font-size: 12px; background: #fff; border: 1px solid #dc2626; border-radius: 4px; color: #dc2626; cursor: pointer;">Retry</button>
                </div>
            `;
        }

        render(summary) {
            const planName = this.escapeHtml(summary.planId || 'Standard');
            const isEntitled = summary.isEntitled;
            const features = summary.features || {};

            let html = `
                <div class="recruitment-quota-card" style="background: #ffffff; border: 1px solid #e2e8f0; border-radius: 8px; padding: 24px; margin-bottom: 24px; box-shadow: 0 1px 3px rgba(0,0,0,0.05);">
                    <div style="display: flex; justify-content: space-between; align-items: center; border-bottom: 1px solid #f1f5f9; padding-bottom: 16px; margin-bottom: 20px;">
                        <div>
                            <h3 style="margin: 0; font-size: 18px; font-weight: 600; color: #0f172a;">Recruitment Entitlements & Usage Quotas</h3>
                            <p style="margin: 4px 0 0 0; font-size: 13px; color: #64748b;">Active Plan: <strong>${planName}</strong> (Version ${summary.planVersion || 1})</p>
                        </div>
                        <div>
                            <span style="display: inline-block; padding: 4px 10px; border-radius: 9999px; font-size: 12px; font-weight: 500; ${isEntitled ? 'background: #dcfce7; color: #166534;' : 'background: #fee2e2; color: #991b1b;'}">
                                ${isEntitled ? 'Subscription Active' : 'Subscription Inactive / Expired'}
                            </span>
                        </div>
                    </div>

                    <div class="metered-quotas-section" style="margin-bottom: 24px;">
                        <h4 style="margin: 0 0 12px 0; font-size: 14px; text-transform: uppercase; letter-spacing: 0.05em; color: #475569;">Monthly Metered Quotas</h4>
                        <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(300px, 1fr)); gap: 16px;">
            `;

            let meteredCount = 0;
            CANONICAL_FEATURES.filter(f => f.type === 'METERED').forEach(f => {
                meteredCount++;
                const usage = features[f.key] || {
                    entitled: false,
                    quotaLimit: 0,
                    committedUsage: 0,
                    activeReservedUsage: 0,
                    effectiveUsage: 0,
                    remainingUnits: 0,
                    resetCountdownSeconds: 0
                };
                html += this.renderMeteredCard(f, usage);
            });

            html += `
                        </div>
                    </div>

                    <div class="boolean-features-section">
                        <h4 style="margin: 0 0 12px 0; font-size: 14px; text-transform: uppercase; letter-spacing: 0.05em; color: #475569;">Feature Access Matrix</h4>
                        <div style="display: grid; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); gap: 12px;">
            `;

            CANONICAL_FEATURES.filter(f => f.type === 'BOOLEAN').forEach(f => {
                const feat = features[f.key] || { entitled: false };
                html += this.renderFeatureBadge(f, feat.entitled);
            });

            html += `
                        </div>
                    </div>
                </div>
            `;

            this.container.innerHTML = html;
        }

        renderMeteredCard(featureMeta, usage) {
            const limit = usage.isUnlimited ? 'Unlimited' : (usage.quotaLimit || 0);
            const committed = usage.committedUsage || 0;
            const reserved = usage.activeReservedUsage || 0;
            const effective = usage.effectiveUsage || (committed + reserved);
            const remaining = usage.isUnlimited ? '∞' : (usage.remainingUnits || 0);

            let percent = 0;
            if (!usage.isUnlimited && usage.quotaLimit > 0) {
                percent = Math.min(100, Math.round((effective / usage.quotaLimit) * 100));
            }

            let progressColor = '#10b981'; // green (< 75%)
            if (percent >= 90) {
                progressColor = '#ef4444'; // red (critical)
            } else if (percent >= 75) {
                progressColor = '#f59e0b'; // amber (warning)
            }

            const countdownDays = Math.ceil((usage.resetCountdownSeconds || 0) / 86400);

            return `
                <div style="border: 1px solid #e2e8f0; border-radius: 6px; padding: 16px; background: #fafafa;">
                    <div style="display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 8px;">
                        <span style="font-weight: 600; font-size: 14px; color: #1e293b;">${this.escapeHtml(featureMeta.label)}</span>
                        <span style="font-size: 12px; color: #64748b;">${usage.entitled ? 'Enabled' : 'Disabled'}</span>
                    </div>

                    <div style="display: flex; justify-content: space-between; font-size: 13px; color: #334155; margin-bottom: 6px;">
                        <span>Usage: <strong>${effective}</strong> / ${limit}</span>
                        <span>Remaining: <strong style="color: ${progressColor};">${remaining}</strong></span>
                    </div>

                    <div style="width: 100%; height: 8px; background: #e2e8f0; border-radius: 4px; overflow: hidden; margin-bottom: 8px;">
                        <div style="width: ${percent}%; height: 100%; background-color: ${progressColor}; transition: width 0.3s ease;"></div>
                    </div>

                    <div style="display: flex; justify-content: space-between; font-size: 11px; color: #94a3b8;">
                        <span>Committed: ${committed} | In Flight: ${reserved}</span>
                        <span>Resets in ${countdownDays} days</span>
                    </div>
                </div>
            `;
        }

        renderFeatureBadge(featureMeta, entitled) {
            return `
                <div style="display: flex; align-items: center; justify-content: space-between; padding: 10px 14px; border: 1px solid #e2e8f0; border-radius: 6px; background: ${entitled ? '#ffffff' : '#f8fafc'};">
                    <span style="font-size: 13px; font-weight: 500; color: ${entitled ? '#1e293b' : '#94a3b8'};">${this.escapeHtml(featureMeta.label)}</span>
                    <span style="font-size: 11px; font-weight: 600; padding: 2px 8px; border-radius: 4px; ${entitled ? 'background: #ecfdf5; color: #047857;' : 'background: #f1f5f9; color: #64748b;'}">
                        ${entitled ? '✓ Active' : '✕ Locked'}
                    </span>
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

    window.RecruitmentQuotaManager = RecruitmentQuotaManager;

    document.addEventListener('DOMContentLoaded', () => {
        const container = document.getElementById('recruitment-quotas-container');
        if (container) {
            window.recruitmentQuotaManager = new RecruitmentQuotaManager('recruitment-quotas-container');
            window.recruitmentQuotaManager.init();
        }
    });
})();

