/**
 * Module 49 — Payment Failure, Retry & Recovery Experience
 * Frontend Controller & State Machine
 */
(function(window, document) {
    'use strict';

    let currentCompanyId = null;
    let currentCase = null;
    let currentSummary = null;

    document.addEventListener('DOMContentLoaded', init);

    async function init() {
        loadLayoutComponents();
        parseUrlParams();
        bindEvents();
        await loadAccountOptions();
        await loadRecoveryState();
    }

    function loadLayoutComponents() {
        const topbar = document.getElementById('user-topbar');
        if (topbar) {
            fetch('/app/user/layout/topbar/topbar.html')
                .then(r => r.ok ? r.text() : '')
                .then(html => {
                    topbar.innerHTML = html;
                })
                .catch(() => {});
        }
    }

    function parseUrlParams() {
        const params = new URLSearchParams(window.location.search);
        const compParam = params.get('companyId');
        if (compParam && !isNaN(compParam)) {
            currentCompanyId = parseInt(compParam, 10);
        }
    }

    function bindEvents() {
        // Account selector change
        const dropdown = document.getElementById('pr-account-dropdown');
        if (dropdown) {
            dropdown.addEventListener('change', handleAccountChange);
        }

        // Retry button
        const retryBtn = document.getElementById('btn-retry-now');
        if (retryBtn) {
            retryBtn.addEventListener('click', handleRetryPayment);
        }

        // Update payment method modal trigger
        const updateBtn = document.getElementById('btn-update-method');
        if (updateBtn) {
            updateBtn.addEventListener('click', () => openModal(true));
        }

        // Check status button (for pending outcomes)
        const checkStatusBtn = document.getElementById('btn-check-status');
        if (checkStatusBtn) {
            checkStatusBtn.addEventListener('click', handleCheckStatus);
        }

        // Refresh history button
        const refreshHistBtn = document.getElementById('btn-refresh-history');
        if (refreshHistBtn) {
            refreshHistBtn.addEventListener('click', () => {
                if (currentCase?.id) loadAttemptHistory(currentCase.id);
            });
        }

        // Modal close buttons
        const modalClose = document.getElementById('btn-modal-close');
        const modalCancel = document.getElementById('btn-modal-cancel');
        if (modalClose) modalClose.addEventListener('click', () => openModal(false));
        if (modalCancel) modalCancel.addEventListener('click', () => openModal(false));

        // Modal form submit
        const modalForm = document.getElementById('pr-payment-form');
        if (modalForm) {
            modalForm.addEventListener('submit', handleModalSubmit);
        }
    }

    async function loadAccountOptions() {
        try {
            const res = await recoveryApi.getBillingAccountOptions();
            const accounts = res?.data || [];
            const dropdown = document.getElementById('pr-account-dropdown');
            const selectorBox = document.getElementById('pr-account-selector-box');

            if (!dropdown || !selectorBox) return;

            if (accounts.length > 1) {
                selectorBox.style.display = 'flex';
                dropdown.innerHTML = '';

                accounts.forEach(acc => {
                    const opt = document.createElement('option');
                    if (acc.accountType === 'COMPANY') {
                        opt.value = `company_${acc.companyId}`;
                        opt.textContent = `${acc.companyName || 'Company Account'} (Org)`;
                        if (currentCompanyId && currentCompanyId === acc.companyId) {
                            opt.selected = true;
                        }
                    } else {
                        opt.value = 'personal';
                        opt.textContent = 'Personal Account';
                        if (!currentCompanyId) {
                            opt.selected = true;
                        }
                    }
                    dropdown.appendChild(opt);
                });
            }
        } catch (err) {
            console.warn('Failed to load account options:', err);
        }
    }

    async function handleAccountChange(e) {
        const val = e.target.value;
        if (val.startsWith('company_')) {
            currentCompanyId = parseInt(val.replace('company_', ''), 10);
        } else {
            currentCompanyId = null;
        }

        // Update URL
        const url = new URL(window.location.href);
        if (currentCompanyId) {
            url.searchParams.set('companyId', currentCompanyId);
        } else {
            url.searchParams.delete('companyId');
        }
        window.history.replaceState({}, '', url.toString());

        await loadRecoveryState();
    }

    async function loadRecoveryState() {
        setLoading(true);

        const params = new URLSearchParams(window.location.search);
        const specificCaseId = params.get('caseId');

        try {
            if (specificCaseId) {
                const res = await recoveryApi.getCaseDetails(specificCaseId);
                currentCase = res?.data;
                renderRecoveryCase(currentCase);
                await loadAttemptHistory(currentCase.id);
            } else {
                const res = await recoveryApi.getActiveRecoverySummary(currentCompanyId);
                currentSummary = res?.data;

                if (!currentSummary || !currentSummary.hasActiveRecoveryCase) {
                    renderEmptyState();
                } else {
                    // Fetch full case details
                    const caseRes = await recoveryApi.getCaseDetails(currentSummary.recoveryCaseId);
                    currentCase = caseRes?.data;
                    renderRecoveryCase(currentCase, currentSummary);
                    await loadAttemptHistory(currentCase.id);
                }
            }
        } catch (err) {
            console.error('Error loading recovery state:', err);
            renderEmptyState();
        } finally {
            setLoading(false);
        }
    }

    function renderEmptyState() {
        document.getElementById('pr-empty-state').style.display = 'block';
        document.getElementById('pr-case-container').style.display = 'none';
        document.getElementById('pr-status-banner').style.display = 'none';
    }

    function renderRecoveryCase(caseObj, summary) {
        document.getElementById('pr-empty-state').style.display = 'none';
        document.getElementById('pr-case-container').style.display = 'grid';

        const status = caseObj.status || 'OPEN';
        const failureCat = caseObj.failureCategory || 'PAYMENT_DECLINED';
        const amount = caseObj.amount ? `${caseObj.currency || 'INR'} ${caseObj.amount}` : '--';

        // Overview Grid
        document.getElementById('pr-amount-display').textContent = amount;
        document.getElementById('pr-category-display').textContent = formatCategory(failureCat);
        document.getElementById('pr-ref-display').textContent = caseObj.recoveryCaseRef || `--`;
        document.getElementById('pr-method-display').textContent = caseObj.provider || 'Card / Mandate';

        // Status Badge
        const statusBadge = document.getElementById('pr-case-status-badge');
        statusBadge.textContent = status;
        statusBadge.className = `pr-badge ${getBadgeClass(status)}`;

        // Banner
        updateBanner(status, failureCat, caseObj.customerSafeMessage);

        // Action Box State
        updateActionBox(caseObj, summary);

        // Protection & Entitlement Widget
        document.getElementById('pr-grace-end').textContent = formatDate(caseObj.gracePeriodEndDate);
        document.getElementById('pr-deadline').textContent = formatDate(caseObj.recoveryDeadline);

        const entStatus = document.getElementById('pr-entitlement-status');
        if (status === 'RECOVERED') {
            entStatus.textContent = 'Active & In Good Standing';
            entStatus.style.color = 'var(--pr-success)';
        } else if (status === 'FINAL_FAILURE') {
            entStatus.textContent = 'Access Restricted (Past Due)';
            entStatus.style.color = 'var(--pr-danger)';
        } else {
            entStatus.textContent = 'In Grace Period (Active)';
            entStatus.style.color = 'var(--pr-warning)';
        }

        // Retry Policy Widget
        const maxAttempts = caseObj.maxAttempts || 3;
        const attemptsDone = caseObj.attemptCount || 0;
        const attemptsLeft = Math.max(0, maxAttempts - attemptsDone);

        document.getElementById('pr-attempts-count').textContent = `${attemptsDone} of ${maxAttempts}`;
        document.getElementById('pr-attempts-left').textContent = `${attemptsLeft}`;
        document.getElementById('pr-next-retry').textContent = caseObj.nextRetryAt ? formatDate(caseObj.nextRetryAt) : 'None Scheduled';
    }

    function updateBanner(status, category, safeMsg) {
        const banner = document.getElementById('pr-status-banner');
        const titleEl = document.getElementById('pr-banner-title');
        const msgEl = document.getElementById('pr-banner-message');

        banner.style.display = 'flex';

        if (status === 'RECOVERED') {
            banner.className = 'pr-status-banner success';
            titleEl.textContent = 'Payment Successfully Recovered';
            msgEl.textContent = safeMsg || 'Your subscription is now active and in good standing. Thank you for resolving this payment.';
        } else if (status === 'OUTCOME_PENDING') {
            banner.className = 'pr-status-banner info';
            titleEl.textContent = 'Payment Confirmation Pending';
            msgEl.textContent = safeMsg || 'Payment confirmation is underway with your bank. A duplicate charge will not be submitted while confirmation is in progress.';
        } else if (status === 'FINAL_FAILURE') {
            banner.className = 'pr-status-banner danger';
            titleEl.textContent = 'Recovery Attempts Exhausted';
            msgEl.textContent = safeMsg || 'All automated retry attempts have concluded. Please update your payment method or contact support to reactivate your subscription.';
        } else if (status === 'ACTION_REQUIRED') {
            banner.className = 'pr-status-banner warning';
            titleEl.textContent = 'Customer Action Required';
            msgEl.textContent = safeMsg || 'Your financial institution requires an updated payment method or authorization before payment can be processed.';
        } else {
            banner.className = 'pr-status-banner danger';
            titleEl.textContent = 'Payment Issue Detected';
            msgEl.textContent = safeMsg || 'Your latest subscription renewal payment could not be processed. Your access remains protected during the grace period.';
        }
    }

    function updateActionBox(caseObj, summary) {
        const actionTitle = document.getElementById('pr-action-title');
        const actionDesc = document.getElementById('pr-action-desc');
        const retryBtn = document.getElementById('btn-retry-now');
        const updateBtn = document.getElementById('btn-update-method');
        const checkStatusBtn = document.getElementById('btn-check-status');

        const status = caseObj.status;
        const canRetry = summary ? summary.canRetryNow : (status !== 'OUTCOME_PENDING' && status !== 'RECOVERED' && status !== 'FINAL_FAILURE');

        if (status === 'RECOVERED') {
            actionTitle.textContent = 'No Action Required';
            actionDesc.textContent = 'Your payment has been verified and applied to your billing account.';
            retryBtn.style.display = 'none';
            updateBtn.style.display = 'none';
            checkStatusBtn.style.display = 'none';
        } else if (status === 'OUTCOME_PENDING') {
            actionTitle.textContent = 'Payment Verification In Progress';
            actionDesc.textContent = 'We are awaiting authoritative confirmation from the payment network. You can query the bank status below without triggering an extra charge.';
            retryBtn.style.display = 'none';
            updateBtn.style.display = 'none';
            checkStatusBtn.style.display = 'inline-flex';
        } else if (status === 'FINAL_FAILURE') {
            actionTitle.textContent = 'Update Payment Method to Reactivate';
            actionDesc.textContent = 'Automated retries are completed. Provide a new valid payment method to settle this invoice and restore full subscription privileges.';
            retryBtn.style.display = 'none';
            updateBtn.style.display = 'inline-flex';
            checkStatusBtn.style.display = 'none';
        } else {
            actionTitle.textContent = 'Recommended Action';
            actionDesc.textContent = canRetry
                ? 'You may execute an immediate retry now or update your payment card details.'
                : 'Immediate retry is temporarily in cooldown to prevent repeated bank declines. You may update your payment card to retry immediately.';
            retryBtn.style.display = 'inline-flex';
            retryBtn.disabled = !canRetry;
            updateBtn.style.display = 'inline-flex';
            checkStatusBtn.style.display = 'none';
        }
    }

    async function loadAttemptHistory(caseId) {
        const container = document.getElementById('pr-timeline-container');
        if (!container) return;

        try {
            const res = await recoveryApi.getRecoveryAttempts(caseId);
            const attempts = res?.data || [];

            if (attempts.length === 0) {
                container.innerHTML = '<p style="color: var(--pr-text-muted); font-size: 0.85rem; margin: 0;">No retry attempts recorded yet.</p>';
                return;
            }

            container.innerHTML = attempts.map(att => {
                const isSuccess = att.status === 'SUCCESS';
                const isUnknown = att.status === 'UNKNOWN';
                const dotClass = isSuccess ? 'success' : (isUnknown ? 'info' : 'danger');
                const badgeClass = isSuccess ? 'success' : (isUnknown ? 'info' : 'danger');

                return `
                    <div class="pr-timeline-item">
                        <div class="pr-timeline-dot ${dotClass}"></div>
                        <div class="pr-timeline-head">
                            <span class="pr-timeline-title">Attempt #${att.attemptNumber || 1} &mdash; ${formatAttemptType(att.attemptType)}</span>
                            <span class="pr-badge ${badgeClass}">${att.status || 'EXECUTED'}</span>
                        </div>
                        <div class="pr-timeline-time">${formatDate(att.executedAt)} &bull; ${att.durationMs || 0}ms &bull; By ${att.actor || 'System'}</div>
                        <div class="pr-timeline-body">
                            ${att.failureReason ? `<strong>Reason:</strong> ${escapeHtml(att.failureReason)}` : (isSuccess ? 'Payment confirmed and verified via provider.' : 'Outcome recorded.')}
                            ${att.providerPaymentId ? `<br><small style="color: var(--pr-text-dim);">Transaction Ref: ${escapeHtml(att.providerPaymentId)}</small>` : ''}
                        </div>
                    </div>
                `;
            }).join('');
        } catch (err) {
            container.innerHTML = '<p style="color: var(--pr-text-muted); font-size: 0.85rem;">Failed to load attempt timeline.</p>';
        }
    }

    async function handleRetryPayment() {
        if (!currentCase?.id) return;
        const retryBtn = document.getElementById('btn-retry-now');
        const originalText = retryBtn.innerHTML;

        try {
            retryBtn.disabled = true;
            retryBtn.innerHTML = '<span class="pr-spinner"></span> Processing Retry...';

            const res = await recoveryApi.retryPayment(currentCase.id);
            currentCase = res?.data || currentCase;

            alert('Retry attempt submitted. Authoritative results have been updated.');
            await loadRecoveryState();
        } catch (err) {
            alert(`Retry declined: ${err.message || 'Payment method was not approved by provider.'}`);
            await loadRecoveryState();
        } finally {
            retryBtn.disabled = false;
            retryBtn.innerHTML = originalText;
        }
    }

    async function handleCheckStatus() {
        if (!currentCase?.id) return;
        const btn = document.getElementById('btn-check-status');
        const originalText = btn.innerHTML;

        try {
            btn.disabled = true;
            btn.innerHTML = '<span class="pr-spinner"></span> Verifying With Bank...';

            const res = await recoveryApi.checkRecoveryStatus(currentCase.id);
            currentCase = res?.data || currentCase;

            if (currentCase.status === 'RECOVERED') {
                alert('Success! Your payment was verified as cleared by your financial institution.');
            } else if (currentCase.status === 'OUTCOME_PENDING') {
                alert('Payment verification remains pending with the card network. No duplicate charge will be created.');
            } else {
                alert(`Bank status update: ${currentCase.customerSafeMessage || 'Payment verified as declined.'}`);
            }

            await loadRecoveryState();
        } catch (err) {
            alert(`Verification check error: ${err.message || 'Could not query provider.'}`);
        } finally {
            btn.disabled = false;
            btn.innerHTML = originalText;
        }
    }

    function openModal(show) {
        const modal = document.getElementById('pr-payment-modal');
        if (modal) {
            modal.style.display = show ? 'flex' : 'none';
            if (show) {
                const tokenInput = document.getElementById('pr-modal-token');
                if (tokenInput) tokenInput.focus();
            }
        }
    }

    async function handleModalSubmit(e) {
        e.preventDefault();
        if (!currentCase?.id) return;

        const token = document.getElementById('pr-modal-token').value.trim();
        const mandate = document.getElementById('pr-modal-mandate').value.trim();
        const submitBtn = document.getElementById('btn-modal-submit');
        const originalText = submitBtn.innerHTML;

        if (!token) {
            alert('Please provide a payment method token.');
            return;
        }
        if (!/^[A-Za-z0-9_:-]{1,128}$/.test(token)
                || (mandate && !/^[A-Za-z0-9_:-]{1,128}$/.test(mandate))) {
            alert('Use the token or mandate ID supplied by your payment provider. Do not enter card details.');
            return;
        }

        try {
            submitBtn.disabled = true;
            submitBtn.innerHTML = '<span class="pr-spinner"></span> Saving &amp; Retrying...';

            const payload = {
                paymentMethodToken: token,
                mandateId: mandate || null
            };

            const res = await recoveryApi.updatePaymentMethodAndRetry(currentCase.id, payload);
            currentCase = res?.data || currentCase;

            openModal(false);
            alert('Payment method saved and recovery retry processed.');
            await loadRecoveryState();
        } catch (err) {
            alert(`Payment update failed: ${err.message}`);
        } finally {
            submitBtn.disabled = false;
            submitBtn.innerHTML = originalText;
        }
    }

    function setLoading(isLoading) {
        const loadingEl = document.getElementById('pr-loading-state');
        if (loadingEl) {
            loadingEl.style.display = isLoading ? 'block' : 'none';
        }
    }

    function formatCategory(cat) {
        switch (cat) {
            case 'CONFIRMED_PAYMENT_DECLINED': return 'Card Declined';
            case 'INSUFFICIENT_FUNDS': return 'Insufficient Funds';
            case 'PAYMENT_METHOD_EXPIRED': return 'Card Expired';
            case 'PAYMENT_METHOD_REVOKED': return 'Mandate Revoked';
            case 'CUSTOMER_ACTION_REQUIRED': return 'Authentication Required';
            case 'PROVIDER_TEMPORARY_FAILURE': return 'Provider Temporary Outage';
            case 'UNKNOWN_PAYMENT_OUTCOME': return 'Verification Pending';
            default: return cat.replace(/_/g, ' ');
        }
    }

    function formatAttemptType(type) {
        switch (type) {
            case 'AUTOMATIC_SCHEDULED': return 'Scheduled Retry';
            case 'CUSTOMER_INITIATED': return 'Customer Retry';
            case 'ADMIN_MANUAL': return 'Admin Manual Retry';
            case 'PAYMENT_METHOD_UPDATED': return 'Payment Method Updated';
            default: return type ? type.replace(/_/g, ' ') : 'Retry Attempt';
        }
    }

    function getBadgeClass(status) {
        switch (status) {
            case 'RECOVERED': return 'success';
            case 'OPEN':
            case 'RETRY_SCHEDULED': return 'warning';
            case 'OUTCOME_PENDING': return 'info';
            case 'FINAL_FAILURE': return 'danger';
            case 'ACTION_REQUIRED': return 'warning';
            default: return 'muted';
        }
    }

    function formatDate(dateStr) {
        if (!dateStr) return '--';
        try {
            const d = new Date(dateStr);
            if (isNaN(d.getTime())) return dateStr;
            return d.toLocaleDateString('en-US', {
                year: 'numeric',
                month: 'short',
                day: 'numeric',
                hour: '2-digit',
                minute: '2-digit'
            });
        } catch {
            return dateStr;
        }
    }

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

})(window, document);
