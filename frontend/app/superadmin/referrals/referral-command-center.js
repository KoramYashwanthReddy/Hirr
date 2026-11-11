/**
 * Module 82: Hirr Super Admin Referral Command Center Controller Script
 * Location: frontend/app/superadmin/referrals/referral-command-center.js
 */

(function () {
    let currentPreset = '30d';
    let trendChart = null;

    document.addEventListener('DOMContentLoaded', () => {
        initSidebar();
        initDateControls();
        loadAllData(currentPreset);
    });

    function initSidebar() {
        if (window.SuperAdminSidebar && typeof window.SuperAdminSidebar.render === 'function') {
            const aside = document.querySelector('.sa-sidebar');
            if (aside) {
                aside.innerHTML = window.SuperAdminSidebar.render();
            }
        }
        if (window.SuperAdminTopbar && typeof window.SuperAdminTopbar.render === 'function') {
            const header = document.querySelector('.sa-topbar');
            if (header) {
                header.innerHTML = window.SuperAdminTopbar.render();
            }
        }
    }

    function initDateControls() {
        const presetBtns = document.querySelectorAll('.sa-preset-btn');
        presetBtns.forEach(btn => {
            btn.addEventListener('click', (e) => {
                presetBtns.forEach(b => b.classList.remove('active'));
                btn.classList.add('active');
                currentPreset = btn.getAttribute('data-preset') || '30d';
                loadAllData(currentPreset);
            });
        });

        const refreshBtn = document.getElementById('btn-refresh-dashboard');
        if (refreshBtn) {
            refreshBtn.addEventListener('click', () => {
                loadAllData(currentPreset);
            });
        }
    }

    async function loadAllData(preset) {
        showLoadingState(true);
        try {
            const [overview, trends, lifecycle, campaigns, exceptions] = await Promise.all([
                window.ReferralCommandCenterApi.fetchOverview(preset),
                window.ReferralCommandCenterApi.fetchTrends(presetToDays(preset)),
                window.ReferralCommandCenterApi.fetchLifecycleBreakdown(),
                window.ReferralCommandCenterApi.fetchCampaignsSummary(),
                window.ReferralCommandCenterApi.fetchOperationalExceptions()
            ]);

            renderOverviewMetrics(overview);
            renderFinancialLedger(overview?.financialMetrics);
            renderPipelineOutcomes(overview?.pipelineOutcomes);
            renderRewardEligibility(overview?.rewardEligibilityMetrics);
            renderOperationalExceptions(overview?.operationalExceptions, exceptions);
            renderQuickLinks(overview?.quickLinks);
            renderTrendChart(trends);
            renderLifecycleBreakdown(lifecycle);
            renderCampaignsSummary(campaigns);

        } catch (err) {
            console.error('Failed to load command center data:', err);
            renderErrorState(err.message || 'Unable to load command center data.');
        } finally {
            showLoadingState(false);
        }
    }

    function presetToDays(preset) {
        if (preset === '7d') return 7;
        if (preset === '90d') return 90;
        if (preset === 'all') return 365;
        return 30;
    }

    function renderOverviewMetrics(overview) {
        if (!overview) return;

        const rm = overview.referralMetrics || {};
        const cm = overview.campaignMetrics || {};
        const fm = overview.financialMetrics || {};
        const ox = overview.operationalExceptions || {};

        // KPIs
        setText('kpi-total-referrals', formatNumber(rm.totalReferrals));
        setText('kpi-period-referrals', formatNumber(rm.periodReferrals));
        setText('kpi-active-pipeline', formatNumber(rm.activeInPipeline));
        setText('kpi-hired-count', formatNumber(rm.hiredCount));
        setText('kpi-conversion-rate', `${(rm.conversionRatePercent || 0).toFixed(1)}%`);

        // Credits Issued (HC)
        setText('kpi-credits-issued', `${formatCredits(fm.totalCreditsIssued)} ${fm.unit || 'HC'}`);
        setText('kpi-period-credits', `${formatCredits(fm.periodCreditsIssued)} ${fm.unit || 'HC'} in period`);

        // Campaigns
        setText('kpi-active-campaigns', formatNumber(cm.activeCampaigns));
        setText('kpi-total-campaigns', `of ${formatNumber(cm.totalCampaigns)} campaigns`);

        // Health Pill
        const healthPill = document.getElementById('platform-health-pill');
        if (healthPill) {
            const health = (ox.systemHealth || 'HEALTHY').toLowerCase();
            healthPill.className = `sa-health-pill ${health}`;
            healthPill.textContent = (ox.systemHealth || 'HEALTHY').replace('_', ' ');
        }
    }

    function renderFinancialLedger(financial) {
        if (!financial) return;

        setText('ledger-total-issued', `${formatCredits(financial.totalCreditsIssued)} ${financial.unit || 'HC'}`);
        setText('ledger-period-issued', `${formatCredits(financial.periodCreditsIssued)} ${financial.unit || 'HC'}`);
        setText('ledger-matured', `${formatCredits(financial.creditsMatured)} ${financial.unit || 'HC'}`);
        setText('ledger-reserved', `${formatCredits(financial.creditsReserved)} ${financial.unit || 'HC'}`);
        setText('ledger-consumed', `${formatCredits(financial.creditsConsumed)} ${financial.unit || 'HC'}`);
        setText('ledger-expired', `${formatCredits(financial.creditsExpired)} ${financial.unit || 'HC'}`);
        setText('ledger-reversed', `${formatCredits(financial.creditsReversed)} ${financial.unit || 'HC'}`);
    }

    function renderPipelineOutcomes(outcomes) {
        if (!outcomes) return;

        setText('pipe-in-progress', formatNumber(outcomes.inProgressCount));
        setText('pipe-qualified', formatNumber(outcomes.qualifiedCount));
        setText('pipe-hired', formatNumber(outcomes.hiredCount));
        setText('pipe-terminal', formatNumber(outcomes.terminalCount));
    }

    function renderRewardEligibility(rewards) {
        if (!rewards) return;

        setText('reward-eligible', formatNumber(rewards.eligibleRewardsCount));
        setText('reward-settled', formatNumber(rewards.settledRewardsCount));
        setText('reward-pending', formatNumber(rewards.pendingRewardsCount));
        setText('reward-forfeited', formatNumber(rewards.forfeitedRewardsCount));
    }

    function renderOperationalExceptions(summary, detail) {
        if (!summary) return;

        setText('exc-quarantines', formatNumber(summary.activeQuarantines));
        setText('exc-conflicts', formatNumber(summary.attributionConflicts));
        setText('exc-recovery', formatNumber(summary.redemptionRecoveryCases));
        setText('exc-total', formatNumber(summary.totalExceptionsCount));

        const quarBox = document.getElementById('box-quarantines');
        if (quarBox) {
            if (summary.activeQuarantines > 0) quarBox.classList.add('has-issues');
            else quarBox.classList.remove('has-issues');
        }

        const confBox = document.getElementById('box-conflicts');
        if (confBox) {
            if (summary.attributionConflicts > 0) confBox.classList.add('has-issues');
            else confBox.classList.remove('has-issues');
        }

        const recBox = document.getElementById('box-recovery');
        if (recBox) {
            if (summary.redemptionRecoveryCases > 0) recBox.classList.add('has-issues');
            else recBox.classList.remove('has-issues');
        }

        // Render Recent Exceptions table (Data Minimized)
        const tbody = document.getElementById('exceptions-table-body');
        if (tbody && detail) {
            tbody.innerHTML = '';
            const allItems = [];

            (detail.recentQuarantines || []).forEach(q => {
                allItems.push({
                    type: 'Quarantine',
                    badgeClass: 'sa-health-pill degraded',
                    ref: q.quarantineUuid,
                    desc: q.defectDescription || q.defectCategory,
                    status: q.remediationStatus,
                    date: q.quarantinedAt
                });
            });

            (detail.recentConflicts || []).forEach(c => {
                allItems.push({
                    type: 'Attribution Conflict',
                    badgeClass: 'sa-health-pill attention_required',
                    ref: `Conflict #${c.id}`,
                    desc: c.conflictClassification,
                    status: c.status,
                    date: c.createdAt
                });
            });

            (detail.recentRecoveryCases || []).forEach(r => {
                allItems.push({
                    type: 'Redemption Recovery',
                    badgeClass: 'sa-health-pill degraded',
                    ref: r.caseReference,
                    desc: `${r.workflowType} (${formatCredits(r.expectedCredits)} HC)`,
                    status: r.recoveryState,
                    date: r.updatedAt
                });
            });

            if (allItems.length === 0) {
                tbody.innerHTML = `<tr><td colspan="5" style="text-align:center; padding:18px; color:var(--sa-text-muted);">No active operational exceptions found. System is healthy.</td></tr>`;
                return;
            }

            allItems.slice(0, 5).forEach(item => {
                const tr = document.createElement('tr');
                tr.innerHTML = `
                    <td><span class="${item.badgeClass}">${item.type}</span></td>
                    <td style="font-family:monospace; font-size:0.75rem;">${escapeHtml(item.ref)}</td>
                    <td>${escapeHtml(item.desc || '')}</td>
                    <td><strong>${escapeHtml(item.status || '')}</strong></td>
                    <td style="color:var(--sa-text-muted); font-size:0.75rem;">${formatDate(item.date)}</td>
                `;
                tbody.appendChild(tr);
            });
        }
    }

    function renderQuickLinks(links) {
        const container = document.getElementById('quick-links-container');
        if (!container || !links) return;

        container.innerHTML = '';
        links.forEach(link => {
            const card = document.createElement('a');
            card.className = 'sa-quicklink-card';
            card.href = link.path;
            card.innerHTML = `
                <div class="sa-quicklink-icon">
                    <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>
                </div>
                <div class="sa-quicklink-info">
                    <h4>${escapeHtml(link.title)}</h4>
                    <p>${escapeHtml(link.description)}</p>
                </div>
            `;
            container.appendChild(card);
        });
    }

    function renderLifecycleBreakdown(data) {
        const container = document.getElementById('lifecycle-breakdown-container');
        if (!container || !data) return;

        container.innerHTML = '';
        const list = document.createElement('div');
        list.className = 'sa-breakdown-list';

        (data.lifecycleBreakdown || []).forEach(item => {
            const row = document.createElement('div');
            row.className = 'sa-breakdown-row';
            row.innerHTML = `
                <div class="sa-breakdown-meta">
                    <span>
                        ${escapeHtml(item.displayName)}
                        ${item.terminal ? '<span class="sa-tag-terminal">Terminal</span>' : ''}
                    </span>
                    <span><strong>${formatNumber(item.count)}</strong> (${(item.percentage || 0).toFixed(1)}%)</span>
                </div>
                <div class="sa-breakdown-bar-bg">
                    <div class="sa-breakdown-bar-fill" style="width: ${Math.min(100, Math.max(0, item.percentage || 0))}%;"></div>
                </div>
            `;
            list.appendChild(row);
        });

        container.appendChild(list);
    }

    function renderCampaignsSummary(summary) {
        if (!summary) return;

        setText('camp-total', formatNumber(summary.totalCampaigns));
        setText('camp-active', formatNumber(summary.activeCampaigns));
        setText('camp-avg-reward', `${formatCredits(summary.averageCreditReward)} HC`);

        const tbody = document.getElementById('top-campaigns-tbody');
        if (!tbody) return;

        tbody.innerHTML = '';
        const top = summary.topCampaigns || [];
        if (top.length === 0) {
            tbody.innerHTML = `<tr><td colspan="4" style="text-align:center; padding:16px; color:var(--sa-text-muted);">No active campaign data found.</td></tr>`;
            return;
        }

        top.forEach(c => {
            const tr = document.createElement('tr');
            tr.innerHTML = `
                <td><strong>${escapeHtml(c.name || c.campaignCode)}</strong></td>
                <td><span class="sa-health-pill healthy">${escapeHtml(c.status)}</span></td>
                <td><strong>${formatCredits(c.creditReward)} HC</strong></td>
                <td>${formatNumber(c.referralCount)}</td>
            `;
            tbody.appendChild(tr);
        });
    }

    function renderTrendChart(trends) {
        const canvas = document.getElementById('referral-trends-chart');
        if (!canvas) return;

        const points = trends || [];
        const labels = points.map(p => p.date);
        const referralCounts = points.map(p => p.referralCount);
        const creditsIssued = points.map(p => p.creditsIssued);

        if (window.Chart) {
            if (trendChart) trendChart.destroy();

            const ctx = canvas.getContext('2d');
            trendChart = new Chart(ctx, {
                type: 'line',
                data: {
                    labels: labels,
                    datasets: [
                        {
                            label: 'Referrals',
                            data: referralCounts,
                            borderColor: '#2563EB',
                            backgroundColor: 'rgba(37, 99, 235, 0.1)',
                            fill: true,
                            tension: 0.3,
                            yAxisID: 'y'
                        },
                        {
                            label: 'Credits Issued (HC)',
                            data: creditsIssued,
                            borderColor: '#10B981',
                            backgroundColor: 'transparent',
                            borderDash: [5, 5],
                            tension: 0.3,
                            yAxisID: 'y1'
                        }
                    ]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    plugins: {
                        legend: { position: 'top' },
                        tooltip: { mode: 'index', intersect: false }
                    },
                    scales: {
                        x: { grid: { display: false } },
                        y: {
                            type: 'linear',
                            display: true,
                            position: 'left',
                            beginAtZero: true,
                            title: { display: true, text: 'Referrals' }
                        },
                        y1: {
                            type: 'linear',
                            display: true,
                            position: 'right',
                            beginAtZero: true,
                            grid: { drawOnChartArea: false },
                            title: { display: true, text: 'Credits (HC)' }
                        }
                    }
                }
            });
        }
    }

    function showLoadingState(isLoading) {
        const overlay = document.getElementById('cc-loading-overlay');
        if (overlay) overlay.style.display = isLoading ? 'block' : 'none';
    }

    function renderErrorState(message) {
        const banner = document.getElementById('cc-error-banner');
        if (banner) {
            banner.textContent = message;
            banner.style.display = 'block';
        }
    }

    function formatNumber(num) {
        if (num === null || num === undefined) return '0';
        return Number(num).toLocaleString();
    }

    function formatCredits(credits) {
        if (credits === null || credits === undefined) return '0.00';
        return Number(credits).toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    }

    function formatDate(val) {
        if (!val) return '—';
        try {
            return new Date(val).toLocaleDateString(undefined, { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' });
        } catch {
            return String(val);
        }
    }

    function setText(id, text) {
        const el = document.getElementById(id);
        if (el) el.textContent = text;
    }

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;');
    }
})();

