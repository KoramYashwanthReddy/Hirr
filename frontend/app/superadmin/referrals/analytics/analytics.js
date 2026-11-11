/**
 * Referral Performance Analytics & Enterprise Reporting Controller (Module 89)
 */
(function () {
    'use strict';

    let currentFilters = {
        startDate: null,
        endDate: null,
        companyId: null,
        interval: 'DAILY'
    };

    let campaignsPage = 0;
    let referrersPage = 0;
    const PAGE_SIZE = 10;

    document.addEventListener('DOMContentLoaded', function () {
        initDateControls();
        initEventListeners();
        loadAllAnalytics();
    });

    function initDateControls() {
        setTimeRange('30D');

        document.querySelectorAll('.btn-time-range').forEach(btn => {
            btn.addEventListener('click', function () {
                document.querySelectorAll('.btn-time-range').forEach(b => b.classList.remove('active'));
                this.classList.add('active');

                const range = this.getAttribute('data-range');
                const customContainer = document.getElementById('custom-date-container');

                if (range === 'CUSTOM') {
                    customContainer.style.display = 'flex';
                } else {
                    customContainer.style.display = 'none';
                    setTimeRange(range);
                    loadAllAnalytics();
                }
            });
        });
    }

    function setTimeRange(range) {
        const now = new Date();
        let start = new Date();

        if (range === '7D') {
            start.setDate(now.getDate() - 7);
        } else if (range === '30D') {
            start.setDate(now.getDate() - 30);
        } else if (range === '90D') {
            start.setDate(now.getDate() - 90);
        }

        currentFilters.startDate = start.toISOString();
        currentFilters.endDate = now.toISOString();

        document.getElementById('filter-start-date').value = start.toISOString().split('T')[0];
        document.getElementById('filter-end-date').value = now.toISOString().split('T')[0];
    }

    function initEventListeners() {
        document.getElementById('btn-apply-filters').addEventListener('click', function () {
            const compInput = document.getElementById('filter-company-id').value.trim();
            currentFilters.companyId = compInput ? parseInt(compInput, 10) : null;
            currentFilters.interval = document.getElementById('filter-interval').value;

            const activeRangeBtn = document.querySelector('.btn-time-range.active');
            if (activeRangeBtn && activeRangeBtn.getAttribute('data-range') === 'CUSTOM') {
                const sVal = document.getElementById('filter-start-date').value;
                const eVal = document.getElementById('filter-end-date').value;
                if (sVal) currentFilters.startDate = new Date(sVal + 'T00:00:00').toISOString();
                if (eVal) currentFilters.endDate = new Date(eVal + 'T23:59:59').toISOString();
            }

            campaignsPage = 0;
            referrersPage = 0;
            loadAllAnalytics();
        });

        document.getElementById('btn-refresh-analytics').addEventListener('click', function () {
            loadAllAnalytics();
        });

        // Pagination buttons
        document.getElementById('btn-campaigns-prev').addEventListener('click', function () {
            if (campaignsPage > 0) {
                campaignsPage--;
                loadCampaigns();
            }
        });

        document.getElementById('btn-campaigns-next').addEventListener('click', function () {
            campaignsPage++;
            loadCampaigns();
        });

        document.getElementById('btn-referrers-prev').addEventListener('click', function () {
            if (referrersPage > 0) {
                referrersPage--;
                loadReferrers();
            }
        });

        document.getElementById('btn-referrers-next').addEventListener('click', function () {
            referrersPage++;
            loadReferrers();
        });

        // Modal export
        const modal = document.getElementById('export-modal-overlay');
        document.getElementById('btn-open-export-modal').addEventListener('click', function () {
            modal.classList.add('open');
        });

        document.getElementById('btn-close-export-modal').addEventListener('click', function () {
            modal.classList.remove('open');
        });

        document.getElementById('btn-cancel-export').addEventListener('click', function () {
            modal.classList.remove('open');
        });

        document.getElementById('export-report-form').addEventListener('submit', async function (e) {
            e.preventDefault();
            const btnSubmit = document.getElementById('btn-submit-export');
            btnSubmit.disabled = true;
            btnSubmit.textContent = 'Generating...';

            try {
                const reportType = document.getElementById('export-report-type').value;
                const format = document.getElementById('export-format').value;

                const exportReq = {
                    reportType: reportType,
                    format: format,
                    startDate: currentFilters.startDate,
                    endDate: currentFilters.endDate,
                    companyId: currentFilters.companyId
                };

                const res = await ReferralAnalyticsApi.exportReport(exportReq);
                const url = window.URL.createObjectURL(res.blob);
                const a = document.createElement('a');
                a.href = url;
                a.download = res.fileName;
                document.body.appendChild(a);
                a.click();
                a.remove();
                window.URL.revokeObjectURL(url);

                modal.classList.remove('open');
            } catch (err) {
                alert('Export failed: ' + err.message);
            } finally {
                btnSubmit.disabled = false;
                btnSubmit.textContent = 'Generate & Download';
            }
        });
    }

    function loadAllAnalytics() {
        loadOverview();
        loadFunnel();
        loadTrends();
        loadDistribution();
        loadCampaigns();
        loadReferrers();
        loadCredits();
    }

    async function loadOverview() {
        try {
            const res = await ReferralAnalyticsApi.getOverview(currentFilters);
            const data = res.data;

            document.getElementById('kpi-total-referrals').textContent = Number(data.totalReferrals).toLocaleString();
            document.getElementById('kpi-active-campaigns').textContent = `${data.activeCampaigns} active campaigns`;

            document.getElementById('kpi-total-qualified').textContent = Number(data.totalQualified).toLocaleString();
            document.getElementById('kpi-qual-rate').textContent = `${Number(data.qualificationRate).toFixed(1)}%`;
            document.getElementById('kpi-qual-days').textContent = data.averageTimeToQualifyDays != null ? `Avg: ${data.averageTimeToQualifyDays}d` : 'Avg: -';

            document.getElementById('kpi-total-hired').textContent = Number(data.totalHired).toLocaleString();
            document.getElementById('kpi-conv-rate').textContent = `${Number(data.overallConversionRate).toFixed(1)}% conversion`;
            document.getElementById('kpi-hire-days').textContent = data.averageTimeToHireDays != null ? `Avg: ${data.averageTimeToHireDays}d` : 'Avg: -';

            document.getElementById('kpi-credits-awarded').textContent = `${Number(data.totalCreditsAwarded).toLocaleString()} HC`;
            document.getElementById('kpi-rewards-count').textContent = `${data.totalRewardsIssued} rewards issued`;
        } catch (err) {
            console.error('Error loading overview:', err);
        }
    }

    async function loadFunnel() {
        const container = document.getElementById('funnel-stages-container');
        try {
            const res = await ReferralAnalyticsApi.getFunnel(currentFilters);
            const data = res.data;

            document.getElementById('funnel-summary-badge').textContent = `Overall Conv: ${Number(data.overallFunnelConversionRate).toFixed(2)}%`;

            if (!data.stages || data.stages.length === 0) {
                container.innerHTML = '<div style="text-align: center; padding: 24px; color: #64748b;">No referral records found for this cohort.</div>';
                return;
            }

            let html = '';
            data.stages.forEach(s => {
                const barWidth = Math.max(2, Math.min(100, s.conversionRateFromTotal));
                const transitText = s.averageStageTransitDays != null && s.averageStageTransitDays > 0 ? `(~${s.averageStageTransitDays}d)` : '';

                html += `
                    <div class="funnel-stage">
                        <div class="funnel-stage-name">
                            <span class="funnel-stage-num">${s.stageOrder}</span>
                            <span>${escapeHtml(s.stageDisplayName)} <small style="color: #64748b;">${transitText}</small></span>
                        </div>
                        <div class="funnel-bar-wrapper">
                            <div class="funnel-bar-fill" style="width: ${barWidth}%;"></div>
                        </div>
                        <div class="funnel-count">${Number(s.count).toLocaleString()}</div>
                        <div class="funnel-conv">${Number(s.conversionRateFromTotal).toFixed(1)}% of total</div>
                        <div class="funnel-drop">${s.stageOrder > 1 ? `-${s.dropOffCount} (${Number(s.dropOffRate).toFixed(1)}%)` : '-'}</div>
                    </div>
                `;
            });

            container.innerHTML = html;
        } catch (err) {
            console.error('Error loading funnel:', err);
            container.innerHTML = `<div style="text-align: center; padding: 24px; color: #ef4444;">Failed to load funnel: ${escapeHtml(err.message)}</div>`;
        }
    }

    async function loadTrends() {
        const tbody = document.getElementById('trends-table-body');
        try {
            const res = await ReferralAnalyticsApi.getTrends(currentFilters);
            const data = res.data;

            if (!data.points || data.points.length === 0) {
                tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: #64748b;">No trend points available for this period.</td></tr>';
                return;
            }

            let html = '';
            data.points.forEach(p => {
                html += `
                    <tr>
                        <td><strong>${escapeHtml(p.periodLabel)}</strong></td>
                        <td>${Number(p.submissionsCount).toLocaleString()}</td>
                        <td>${Number(p.applicationsLinkedCount).toLocaleString()}</td>
                        <td>${Number(p.qualifiedCount).toLocaleString()}</td>
                        <td>${Number(p.hiredCount).toLocaleString()}</td>
                        <td>${Number(p.rewardsIssuedCount).toLocaleString()}</td>
                        <td><span style="font-weight: 600; color: #6366f1;">${Number(p.creditsAwarded).toLocaleString()} HC</span></td>
                    </tr>
                `;
            });
            tbody.innerHTML = html;
        } catch (err) {
            console.error('Error loading trends:', err);
            tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: #ef4444;">Failed to load trends: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    async function loadDistribution() {
        const statusBody = document.getElementById('status-distribution-body');
        const lifeBody = document.getElementById('lifecycle-distribution-body');

        try {
            const res = await ReferralAnalyticsApi.getDistribution(currentFilters);
            const data = res.data;

            let sHtml = '';
            if (data.statusBreakdown && data.statusBreakdown.length > 0) {
                data.statusBreakdown.forEach(item => {
                    sHtml += `
                        <tr>
                            <td><strong>${escapeHtml(item.displayName)}</strong></td>
                            <td>${Number(item.count).toLocaleString()}</td>
                            <td>
                                <div class="status-progress-cell">
                                    <div class="status-mini-bar">
                                        <div class="status-mini-fill" style="width: ${item.percentage}%;"></div>
                                    </div>
                                    <span style="font-size: 11px; width: 45px; text-align: right;">${item.percentage.toFixed(1)}%</span>
                                </div>
                            </td>
                        </tr>
                    `;
                });
            } else {
                sHtml = '<tr><td colspan="3" style="text-align: center; color: #64748b;">No status records.</td></tr>';
            }
            statusBody.innerHTML = sHtml;

            let lHtml = '';
            if (data.lifecycleBreakdown && data.lifecycleBreakdown.length > 0) {
                data.lifecycleBreakdown.forEach(item => {
                    lHtml += `
                        <tr>
                            <td><strong>${escapeHtml(item.displayName)}</strong></td>
                            <td>${Number(item.count).toLocaleString()}</td>
                            <td>
                                <div class="status-progress-cell">
                                    <div class="status-mini-bar">
                                        <div class="status-mini-fill" style="width: ${item.percentage}%; background: #10b981;"></div>
                                    </div>
                                    <span style="font-size: 11px; width: 45px; text-align: right;">${item.percentage.toFixed(1)}%</span>
                                </div>
                            </td>
                        </tr>
                    `;
                });
            } else {
                lHtml = '<tr><td colspan="3" style="text-align: center; color: #64748b;">No lifecycle records.</td></tr>';
            }
            lifeBody.innerHTML = lHtml;
        } catch (err) {
            console.error('Error loading distribution:', err);
        }
    }

    async function loadCampaigns() {
        const tbody = document.getElementById('campaigns-table-body');
        try {
            const params = {
                ...currentFilters,
                page: campaignsPage,
                size: PAGE_SIZE
            };
            const res = await ReferralAnalyticsApi.getCampaigns(params);
            const pageData = res.data;

            const total = pageData.totalElements || 0;
            const start = total === 0 ? 0 : (campaignsPage * PAGE_SIZE) + 1;
            const end = Math.min((campaignsPage + 1) * PAGE_SIZE, total);
            document.getElementById('campaigns-page-info').textContent = `Showing ${start}–${end} of ${total}`;

            document.getElementById('btn-campaigns-prev').disabled = campaignsPage === 0;
            document.getElementById('btn-campaigns-next').disabled = end >= total;

            if (!pageData.content || pageData.content.length === 0) {
                tbody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: #64748b;">No recruitment campaigns found.</td></tr>';
                return;
            }

            let html = '';
            pageData.content.forEach(c => {
                html += `
                    <tr>
                        <td>
                            <strong>${escapeHtml(c.campaignName)}</strong>
                            <div style="font-size: 11px; color: #64748b;">${escapeHtml(c.campaignCode)}</div>
                        </td>
                        <td>${escapeHtml(c.companyName)}</td>
                        <td><span class="kpi-pill ${c.status === 'ACTIVE' ? 'positive' : 'info'}">${escapeHtml(c.status)}</span></td>
                        <td>${Number(c.totalReferrals).toLocaleString()}</td>
                        <td>${Number(c.applicationsLinked).toLocaleString()}</td>
                        <td>${Number(c.qualifiedReferrals).toLocaleString()}</td>
                        <td><strong>${Number(c.hiredReferrals).toLocaleString()}</strong></td>
                        <td><span style="font-weight: 600; color: #10b981;">${c.conversionRate.toFixed(1)}%</span></td>
                        <td><strong style="color: #6366f1;">${Number(c.totalCreditsRewarded).toLocaleString()} HC</strong></td>
                    </tr>
                `;
            });
            tbody.innerHTML = html;
        } catch (err) {
            console.error('Error loading campaigns:', err);
            tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; color: #ef4444;">Failed to load campaigns: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    async function loadReferrers() {
        const tbody = document.getElementById('referrers-table-body');
        try {
            const params = {
                ...currentFilters,
                page: referrersPage,
                size: PAGE_SIZE
            };
            const res = await ReferralAnalyticsApi.getReferrers(params);
            const pageData = res.data;

            const total = pageData.totalElements || 0;
            const start = total === 0 ? 0 : (referrersPage * PAGE_SIZE) + 1;
            const end = Math.min((referrersPage + 1) * PAGE_SIZE, total);
            document.getElementById('referrers-page-info').textContent = `Showing ${start}–${end} of ${total}`;

            document.getElementById('btn-referrers-prev').disabled = referrersPage === 0;
            document.getElementById('btn-referrers-next').disabled = end >= total;

            if (!pageData.content || pageData.content.length === 0) {
                tbody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: #64748b;">No referrer activity recorded.</td></tr>';
                return;
            }

            let html = '';
            pageData.content.forEach(r => {
                const lastDate = r.lastReferralDate ? r.lastReferralDate.split('T')[0] : '-';
                html += `
                    <tr>
                        <td><strong>${escapeHtml(r.maskedReferrerName)}</strong></td>
                        <td style="color: #64748b; font-family: monospace;">${escapeHtml(r.maskedReferrerEmail)}</td>
                        <td>${Number(r.totalReferrals).toLocaleString()}</td>
                        <td>${Number(r.applicationsLinked).toLocaleString()}</td>
                        <td>${Number(r.qualifiedReferrals).toLocaleString()}</td>
                        <td><strong>${Number(r.hiredReferrals).toLocaleString()}</strong></td>
                        <td><span style="font-weight: 600; color: #10b981;">${r.conversionRate.toFixed(1)}%</span></td>
                        <td><strong style="color: #6366f1;">${Number(r.totalCreditsEarned).toLocaleString()} HC</strong></td>
                        <td style="font-size: 12px; color: #64748b;">${lastDate}</td>
                    </tr>
                `;
            });
            tbody.innerHTML = html;
        } catch (err) {
            console.error('Error loading referrers:', err);
            tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; color: #ef4444;">Failed to load referrers: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    async function loadCredits() {
        try {
            const res = await ReferralAnalyticsApi.getCredits(currentFilters);
            const data = res.data;

            document.getElementById('credit-flow-awarded').textContent = `+${Number(data.creditsAwarded).toLocaleString()} HC`;
            document.getElementById('credit-flow-redeemed').textContent = `-${Number(data.creditsRedeemed).toLocaleString()} HC`;
            document.getElementById('credit-flow-reserved').textContent = `${Number(data.creditsReserved).toLocaleString()} HC`;
            document.getElementById('credit-flow-released').textContent = `+${Number(data.creditsReleased).toLocaleString()} HC`;
            document.getElementById('credit-flow-expired').textContent = `-${Number(data.creditsExpired).toLocaleString()} HC`;
            document.getElementById('credit-flow-reversed').textContent = `-${Number(data.creditsReversed).toLocaleString()} HC`;
            document.getElementById('credit-flow-adjusted').textContent = `${Number(data.creditsAdjusted).toLocaleString()} HC`;

            const netVal = Number(data.netCreditFlow);
            const netEl = document.getElementById('credit-flow-net');
            netEl.textContent = `${netVal >= 0 ? '+' : ''}${netVal.toLocaleString()} HC`;
            netEl.className = 'credit-val ' + (netVal >= 0 ? 'positive' : 'negative');

            // Snapshot position balances
            document.getElementById('credit-snap-available').textContent = `${Number(data.totalAvailableBalance).toLocaleString()} HC`;
            document.getElementById('credit-snap-pending').textContent = `${Number(data.totalPendingBalance).toLocaleString()} HC`;
            document.getElementById('credit-snap-reserved').textContent = `${Number(data.totalReservedBalance).toLocaleString()} HC`;
            document.getElementById('credit-snap-expired').textContent = `${Number(data.totalExpiredBalance).toLocaleString()} HC`;
            document.getElementById('credit-snap-reversed').textContent = `${Number(data.totalReversedBalance).toLocaleString()} HC`;

            document.getElementById('credit-active-wallets').textContent = Number(data.activeWalletsCount).toLocaleString();
            document.getElementById('credit-total-txs').textContent = Number(data.totalLedgerTransactionsCount).toLocaleString();
        } catch (err) {
            console.error('Error loading credits:', err);
        }
    }

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }
})();

