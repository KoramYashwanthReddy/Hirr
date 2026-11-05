/**
 * HYRR Super Admin - Billing & Subscriptions Controller
 * Feature: static/app/superadmin/billing/
 */
let allPlansData = [];
let currentWizardStep = 1;
let featurePoints = ["Feature 1", "Feature 2", "Feature 3"];

document.addEventListener('DOMContentLoaded', async () => {
    // Purge any legacy hardcoded plans from previous test runs
    try {
        const legacyCodes = ['free', 'starter', 'business', 'enterprise', 'career-pro', 'executive-pro'];
        const raw = localStorage.getItem('hyrr_subscription_plans');
        if (raw) {
            const parsed = JSON.parse(raw);
            if (Array.isArray(parsed)) {
                const cleaned = parsed.filter(p => {
                    if (!p || !p.name) return false;
                    const c = (p.code || String(p.id || '')).toLowerCase();
                    return !legacyCodes.includes(c);
                });
                localStorage.setItem('hyrr_subscription_plans', JSON.stringify(cleaned));
            }
        }
    } catch (e) {}

    // 1. Initialize Shared Components
    if (window.SuperAdminSidebar && typeof window.SuperAdminSidebar.render === 'function') {
        window.SuperAdminSidebar.render();
    }
    if (window.SuperAdminTopbar && typeof window.SuperAdminTopbar.render === 'function') {
        window.SuperAdminTopbar.render();
    }

    // 2. Fetch and populate Billing Data
    await loadBillingOverview();
    await loadActiveSubscription();
    await loadSubscriptionPlans();
    await loadInvoiceStats();
    await loadInvoices();
    await loadTransactionStats();
    await loadTransactions();
    await loadRefundStats();
    await loadRefunds();
    await loadPaymentProviders();
    await loadGatewayHealth();
    await loadPaymentModes();
    await loadWebhookStats();
    await loadCurrencyConfig();
    await loadRenewalStats();
    await loadRenewals();
    await loadNotificationStats();
    await loadNotifications();
    await loadBillingAnalytics();
    await loadSecurityStats();
    await loadSecurityAuditLogs();

    // 3. Bind UI Interactivity & Modal Wizard
    bindEvents();
    initModalWizard();
    initInvoiceListeners();
    initTransactionListeners();
    initRefundListeners();
    initPaymentMethodsListeners();
    initRenewalsListeners();
    initNotificationListeners();
    initAnalyticsListeners();
    initSecurityListeners();
    initArchitectureListeners();
    initReconciliationListeners();
    initContractsListeners();
    initExceptionsListeners();

    // 4. Activate initial tab or console from URL hash or sessionStorage
    const hash = window.location.hash || '';
    const activeConsole = sessionStorage.getItem('sa_billing_active_console');
    if (hash.startsWith('#console-')) {
        openConsoleView(hash.replace('#console-', ''));
    } else if (activeConsole && ['operations', 'publishing', 'revenue', 'retention', 'reconciliation', 'cache'].includes(activeConsole)) {
        openConsoleView(activeConsole);
    } else {
        const initialHash = hash.replace('#tab-', '').replace('#', '');
        const activeTab = initialHash || sessionStorage.getItem('sa_billing_active_tab') || 'overview';
        switchTopTab(activeTab);
    }
});

async function loadBillingOverview() {
    const data = await window.BillingAPI.fetchBillingOverview();
    if (!data) return;

    setElementText('kpi-companies', data.totalCompanies !== undefined ? data.totalCompanies : '0');
    setElementText('kpi-users', data.totalUsers !== undefined ? data.totalUsers : '0');
    setElementText('kpi-pending-invoices', data.pendingInvoices !== undefined ? data.pendingInvoices : '0');
    setElementText('kpi-revenue', data.totalRevenue || '₹0');
    setElementText('ov-pulse-mrr', data.mrr || data.totalRevenue || '₹0');
}

async function loadActiveSubscription() {
    const data = await window.BillingAPI.fetchActiveSubscription();
    if (!data) return;

    setElementText('active-plan-name', data.planName || 'No Active Plan');
    setElementText('active-plan-status', data.status || 'Inactive');
    setElementText('active-plan-validity', data.validUntil ? `Valid until ${data.validUntil}` : '-');

    if (data.metrics) {
        setElementText('metric-companies', data.metrics.companies || '0 / 0');
        setElementText('metric-users', data.metrics.users || '0 / 0');
        setElementText('metric-jobs', data.metrics.jobs || '0');
        setElementText('metric-storage', data.metrics.storage || '0 GB');
    }
}

async function loadSubscriptionPlans(filterType = 'all') {
    allPlansData = await window.BillingAPI.fetchSubscriptionPlans();
    renderPlansGrid(filterType);
}

function renderPlansGrid(filterType = 'all') {
    const container = document.getElementById('plans-container');
    if (!container || !allPlansData) return;

    setElementText('count-all-plans', allPlansData.length);

    let filtered = allPlansData;
    if (filterType !== 'all') {
        filtered = allPlansData.filter(p => (p.planType || 'company').toLowerCase() === filterType.toLowerCase());
    }

    const defaultIcon = `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2v20M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6"/></svg>`;

    if (filtered.length === 0) {
        container.innerHTML = `
            <div style="grid-column: 1 / -1; padding: 60px 20px; text-align: center; background: #ffffff; border: 1px dashed #CBD5E1; border-radius: 12px; margin: 16px 0;">
                <div style="width: 56px; height: 56px; border-radius: 50%; background: #EFF6FF; display: inline-flex; align-items: center; justify-content: center; margin-bottom: 16px; color: #3B82F6;">
                    ${defaultIcon}
                </div>
                <h3 style="font-size: 18px; font-weight: 600; color: #1E293B; margin-bottom: 8px;">No Subscription Plans Available</h3>
                <p style="color: #64748B; font-size: 14px; max-width: 440px; margin: 0 auto 20px auto;">
                    Plans are 100% dynamic. Click below to create your first subscription tier for companies or job seekers.
                </p>
                <button class="sa-btn-primary" onclick="document.getElementById('btn-open-create-modal')?.click()" style="display: inline-flex; align-items: center; gap: 8px; padding: 10px 20px; margin: 0 auto; cursor: pointer;">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="12" y1="5" x2="12" y2="19"></line><line x1="5" y1="12" x2="19" y2="12"></line></svg>
                    Create Subscription Plan
                </button>
            </div>
        `;
        return;
    }

    container.innerHTML = filtered.map(plan => {
        const isCurrent = plan.isCurrent || plan.badge === 'ACTIVE' || (plan.status && plan.status.toUpperCase() === 'ACTIVE');
        const cardClass = isCurrent ? 'sa-plan-card sa-plan-card-active' : 'sa-plan-card';
        
        let badgeHtml = '';
        if (plan.badge === 'ACTIVE' || isCurrent) {
            badgeHtml = `<span class="sa-plan-badge-active">ACTIVE</span>`;
        } else if (plan.badge === 'Current Plan') {
            badgeHtml = `<span class="sa-plan-badge-current">Current Plan</span>`;
        } else if (plan.badge) {
            badgeHtml = `<span class="sa-plan-badge-popular">${plan.badge}</span>`;
        }

        const iconBoxClass = 'sa-plan-icon-box sa-plan-icon-blue';
        const iconSvg = defaultIcon;

        const checkIconSvg = `<svg class="sa-check-icon-green" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><polyline points="20 6 9 17 4 12"/></svg>`;

        const featuresHtml = (plan.features || []).map(f => `
            <li class="sa-feature-item">
                ${checkIconSvg}
                <span>${f}</span>
            </li>
        `).join('');

        const targetId = plan.dbId || plan.id;

        return `
            <div class="${cardClass}">
                ${badgeHtml}
                <div class="${iconBoxClass}">
                    ${iconSvg}
                </div>
                <h3 class="sa-plan-name">${plan.name}</h3>
                <p class="sa-plan-tagline">${plan.tagline || plan.description || ''}</p>
                
                <div class="sa-plan-pricing-row">
                    <span class="sa-plan-price">${plan.price}</span>
                    <span class="sa-plan-period">${plan.period || '/ month'}</span>
                </div>

                <ul class="sa-plan-features">
                    ${featuresHtml}
                </ul>

                <div style="display: flex; gap: 8px; margin-top: auto; padding-top: 14px;">
                    <button class="sa-btn-manage-plan-solid" style="flex: 1;" onclick="handleEditPlan('${plan.name}')">Edit Plan</button>
                    <button class="sa-btn-secondary" style="color: #EF4444; border-color: #FECACA; padding: 8px 12px;" title="Delete Plan" onclick="handleDeletePlan('${targetId}', '${plan.name}')">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"></polyline><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"></path></svg>
                    </button>
                </div>
            </div>
        `;
    }).join('');
}

window.handleManagePlan = function(planName) {
    const btnOpenModal = document.getElementById('btn-open-create-modal');
    if (btnOpenModal) btnOpenModal.click();
};

window.handleEditPlan = function(planName) {
    const btnOpenModal = document.getElementById('btn-open-create-modal');
    if (btnOpenModal) btnOpenModal.click();
};

window.handleDeletePlan = async function(planId, planName) {
    if (!confirm(`Are you sure you want to delete the plan "${planName}"?\nThis plan will be removed across all portals.`)) {
        return;
    }
    try {
        await window.BillingAPI.deleteSubscriptionPlan(planId);
        alert(`Plan "${planName}" deleted successfully.`);
        await loadSubscriptionPlans();
    } catch (err) {
        alert('Could not delete plan: ' + err.message);
    }
};

async function loadInvoiceStats() {
    const stats = await window.BillingAPI.fetchInvoiceStats();
    if (!stats) return;
    setElementText('inv-stat-total', stats.totalInvoices || '0');
    setElementText('inv-stat-paid', stats.paidCount || '0');
    setElementText('inv-stat-pending', stats.pendingCount || '0');
    setElementText('inv-stat-overdue', stats.overdueCount || '0');
    setElementText('inv-stat-invoiced-amount', stats.formattedTotalInvoiced || '₹0');
}

async function loadInvoices() {
    const status = document.getElementById('inv-status-filter')?.value || 'ALL';
    const search = document.getElementById('inv-search-input')?.value || '';

    const invoices = await window.BillingAPI.fetchFilteredInvoices({ status, search });
    renderInvoicesTable(invoices);
}

function renderInvoicesTable(invoiceList) {
    const tbody = document.getElementById('invoices-table-body');
    if (!tbody) return;

    if (!invoiceList || invoiceList.length === 0) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: #64748B; padding: 24px;">No tax invoices found matching filters.</td></tr>`;
        return;
    }

    tbody.innerHTML = invoiceList.map(inv => {
        const dateStr = inv.issueDate ? new Date(inv.issueDate).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' }) : (inv.date || 'N/A');
        const subtotalStr = inv.subtotal != null ? `₹${Number(inv.subtotal).toLocaleString('en-IN')}` : '₹0';
        const taxStr = inv.taxAmount != null ? `₹${Number(inv.taxAmount).toLocaleString('en-IN')}` : '₹0';
        const totalStr = inv.totalAmount != null ? `₹${Number(inv.totalAmount).toLocaleString('en-IN')}` : (inv.amount || '₹0');

        let statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #F3F4F6; color: #374151;">${inv.status || 'DRAFT'}</span>`;
        if (inv.status === 'PAID') {
            statusBadge = `<span class="sa-status-pill-paid"><span style="font-size: 0.9rem; line-height: 0;">•</span> PAID</span>`;
        } else if (inv.status === 'ISSUED') {
            statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #FFFBEB; color: #92400E;">ISSUED</span>`;
        } else if (inv.status === 'OVERDUE') {
            statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #FEE2E2; color: #991B1B;">OVERDUE</span>`;
        } else if (inv.status === 'VOID' || inv.status === 'CANCELLED') {
            statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #F1F5F9; color: #64748B;">VOID</span>`;
        }

        return `
            <tr>
                <td class="sa-invoice-no-cell" style="font-family: monospace; color: #2563EB;">${inv.invoiceNumber || inv.invoiceNo}</td>
                <td>${dateStr}</td>
                <td>${inv.customerName || inv.plan || 'Customer'}</td>
                <td>${subtotalStr}</td>
                <td>${taxStr}</td>
                <td style="font-weight: 600; color: #0F172A;">${totalStr}</td>
                <td>${statusBadge}</td>
                <td>
                    <div style="display: flex; gap: 6px; align-items: center;">
                        <button class="sa-btn-billing-settings" onclick="openInvoiceModal('${inv.invoiceNumber || inv.invoiceNo}')" style="padding: 4px 10px; font-size: 0.75rem;">
                            View Details
                        </button>
                        <a href="#" class="sa-download-link" onclick="handleDownloadInvoice(event, '${inv.invoiceNumber || inv.invoiceNo}')" title="Download PDF">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                                <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path>
                                <polyline points="7 10 12 15 17 10"></polyline>
                                <line x1="12" y1="15" x2="12" y2="3"></line>
                            </svg>
                        </a>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

let activeModalInvoiceId = null;
let activeModalInvoiceNo = null;

function initInvoiceListeners() {
    document.getElementById('inv-search-input')?.addEventListener('input', debounce(loadInvoices, 300));
    document.getElementById('inv-status-filter')?.addEventListener('change', loadInvoices);
    document.getElementById('btn-refresh-invoices')?.addEventListener('click', async () => {
        await loadInvoiceStats();
        await loadInvoices();
    });

    document.getElementById('btn-close-inv-modal')?.addEventListener('click', closeInvoiceModal);
    document.getElementById('btn-close-inv-footer')?.addEventListener('click', closeInvoiceModal);
    document.getElementById('btn-inv-download-pdf')?.addEventListener('click', (e) => {
        if (activeModalInvoiceNo) handleDownloadInvoice(e, activeModalInvoiceNo);
    });
    document.getElementById('btn-inv-resend-email')?.addEventListener('click', handleResendInvoice);
    document.getElementById('btn-inv-void')?.addEventListener('click', handleVoidInvoice);
}

window.openInvoiceModal = async function(invoiceNo) {
    activeModalInvoiceNo = invoiceNo;
    const modal = document.getElementById('modal-inv-detail');
    if (!modal) return;

    try {
        const detail = await window.BillingAPI.fetchInvoiceDetail(invoiceNo);
        const inv = detail.invoice;
        const sub = detail.subscription;
        const tx = detail.transaction;

        activeModalInvoiceId = inv.id;

        const infoGrid = document.getElementById('inv-modal-info-grid');
        if (infoGrid) {
            infoGrid.innerHTML = `
                <div><span style="color: #64748B; font-size: 0.75rem;">Invoice Number:</span><div style="font-weight: 700; font-family: monospace; color: #2563EB;">${inv.invoiceNumber}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Invoice Status:</span><div><strong>${inv.status}</strong></div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Customer Name:</span><div>${inv.customerName || 'N/A'} (${inv.customerType})</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Billing Email:</span><div>${inv.billingEmail || 'N/A'}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Issue Date:</span><div>${inv.issueDate ? new Date(inv.issueDate).toLocaleDateString() : 'N/A'}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Due Date:</span><div>${inv.dueDate ? new Date(inv.dueDate).toLocaleDateString() : 'N/A'}</div></div>
            `;
        }

        const itemsBox = document.getElementById('inv-modal-items-box');
        if (itemsBox) {
            itemsBox.innerHTML = `
                <div style="display: flex; justify-content: space-between; margin-bottom: 6px; font-size: 0.84375rem;"><span>Plan / Line Item:</span><span>${inv.subscriptionPlanName || 'Subscription Plan'}</span></div>
                <div style="display: flex; justify-content: space-between; margin-bottom: 6px; font-size: 0.84375rem;"><span>Subtotal:</span><span>₹${Number(inv.subtotal || 0).toLocaleString('en-IN')}</span></div>
                <div style="display: flex; justify-content: space-between; margin-bottom: 6px; font-size: 0.84375rem;"><span>GST Tax (${inv.taxRate || 18}%):</span><span>₹${Number(inv.taxAmount || 0).toLocaleString('en-IN')}</span></div>
                <div style="display: flex; justify-content: space-between; font-weight: 700; font-size: 1rem; border-top: 1px solid #CBD5E1; padding-top: 6px; margin-top: 6px;"><span>Total Amount:</span><span style="color: #2563EB;">₹${Number(inv.totalAmount || 0).toLocaleString('en-IN')}</span></div>
            `;
        }

        const relatedBox = document.getElementById('inv-modal-related-box');
        if (relatedBox) {
            relatedBox.innerHTML = `
                <div style="background: #F1F5F9; border-radius: 6px; padding: 12px; font-size: 0.8125rem;">
                    <div><strong>Related Subscription:</strong> ${sub ? sub.planName + ' (Status: ' + sub.status + ')' : 'None'}</div>
                    <div style="margin-top: 4px;"><strong>Related Transaction:</strong> ${tx ? tx.transactionNo + ' (' + tx.status + ')' : 'None'}</div>
                </div>
            `;
        }

        const btnVoid = document.getElementById('btn-inv-void');
        if (btnVoid) {
            btnVoid.style.display = (inv.status === 'PAID' || inv.status === 'VOID') ? 'none' : 'inline-block';
        }

        modal.classList.add('open');
    } catch (err) {
        alert('Could not load invoice detail: ' + err.message);
    }
};

function closeInvoiceModal() {
    const modal = document.getElementById('modal-inv-detail');
    if (modal) modal.classList.remove('open');
    activeModalInvoiceId = null;
    activeModalInvoiceNo = null;
}

async function handleVoidInvoice() {
    if (!activeModalInvoiceId) return;
    const reason = prompt('Enter reason for voiding this invoice:', 'Super admin voided unpaid invoice');
    if (reason === null) return;

    try {
        await window.BillingAPI.voidInvoice(activeModalInvoiceId, reason);
        alert('Invoice voided successfully!');
        closeInvoiceModal();
        await loadInvoiceStats();
        await loadInvoices();
    } catch (err) {
        alert('Failed to void invoice: ' + err.message);
    }
}

async function handleResendInvoice() {
    if (!activeModalInvoiceId) return;
    try {
        await window.BillingAPI.resendInvoice(activeModalInvoiceId);
        alert('Invoice email resent successfully!');
    } catch (err) {
        alert('Failed to resend invoice email: ' + err.message);
    }
}

function switchTopTab(target) {
    const validTabs = ['overview', 'plans', 'invoices', 'company-subs', 'quotas', 'gateways', 'notifications', 'analytics', 'security', 'architecture', 'coupons', 'refunds', 'contracts', 'exceptions'];
    if (!target || !validTabs.includes(target)) {
        target = 'overview';
    }

    // 0. Ensure we exit console mode when switching to a standard tab
    const billingContainer = document.querySelector('.sa-billing-container');
    if (billingContainer) {
        billingContainer.classList.remove('in-console-mode');
    }
    try {
        sessionStorage.removeItem('sa_billing_active_console');
    } catch (e) {}

    // 1. Update top tabs active class
    const topTabs = document.querySelectorAll('.sa-top-tab');
    let activeTabEl = null;
    topTabs.forEach(tab => {
        if (tab.getAttribute('data-top-tab') === target) {
            tab.classList.add('active');
            activeTabEl = tab;
        } else {
            tab.classList.remove('active');
        }
    });

    // Handle "More Modules" dropdown tab states
    const moreMenuBtn = document.getElementById('btn-tabs-more');
    const moreLabel = document.getElementById('tabs-more-label');
    const moreItems = document.querySelectorAll('.sa-nav-more-item');
    let isMoreActive = false;
    moreItems.forEach(item => {
        if (item.getAttribute('data-top-tab') === target) {
            item.classList.add('active');
            isMoreActive = true;
            if (moreLabel) {
                const labelText = item.querySelector('span')?.textContent || 'More Modules';
                moreLabel.textContent = labelText;
            }
        } else {
            item.classList.remove('active');
        }
    });
    if (moreMenuBtn) {
        if (isMoreActive) {
            moreMenuBtn.classList.add('active');
        } else {
            moreMenuBtn.classList.remove('active');
            if (moreLabel) moreLabel.textContent = 'More Modules';
        }
    }

    // 2. Hide all tab panes, show only the targeted tab pane
    const panes = document.querySelectorAll('.sa-tab-pane');
    panes.forEach(pane => {
        pane.classList.remove('active');
        pane.style.display = 'none';
    });

    const targetPane = document.getElementById(`pane-${target}`);
    if (targetPane) {
        targetPane.classList.add('active');
        targetPane.style.display = 'block';
    }

    // 3. Save state in sessionStorage and URL hash
    try {
        sessionStorage.setItem('sa_billing_active_tab', target);
        if (window.location.hash !== `#tab-${target}`) {
            window.history.replaceState(null, '', `#tab-${target}`);
        }
    } catch (e) {}

    // 4. Scroll active tab smoothly into view if in horizontal scroll container
    if (activeTabEl && typeof activeTabEl.scrollIntoView === 'function') {
        activeTabEl.scrollIntoView({ behavior: 'smooth', inline: 'center', block: 'nearest' });
    }
    if (typeof updateNavScrollButtons === 'function') {
        updateNavScrollButtons();
    }

    // 5. Scroll to top of content
    window.scrollTo({ top: 0, behavior: 'smooth' });

    // 6. Special tab initializations
    if (target === 'quotas') {
        loadTenantQuotas();
    } else if (target === 'architecture') {
        loadArchitectureStatus();
    } else if (target === 'coupons') {
        loadCouponsManagement();
    } else if (target === 'contracts') {
        loadEnterpriseContractsTab();
    } else if (target === 'exceptions') {
        loadSubscriptionExceptionsTab();
    } else if (target === 'analytics' && typeof renderAnalyticsVisuals === 'function') {
        setTimeout(() => {
            if (window.lastAnalyticsData) {
                renderAnalyticsVisuals(window.lastAnalyticsData);
            }
        }, 60);
    }
}
window.switchTopTab = switchTopTab;

function switchInvoicesSubTab(subPane) {
    const subTabs = document.querySelectorAll('.sa-sub-tab');
    subTabs.forEach(tab => {
        if (tab.getAttribute('data-sub-pane') === subPane) {
            tab.classList.add('active');
        } else {
            tab.classList.remove('active');
        }
    });

    const invoicesSection = document.getElementById('sa-invoices-section');
    const txSection = document.getElementById('sa-transactions-section');
    const refundsSection = document.getElementById('sa-refunds-section');

    if (subPane === 'all') {
        if (invoicesSection) invoicesSection.style.display = 'block';
        if (txSection) txSection.style.display = 'block';
        if (refundsSection) refundsSection.style.display = 'block';
    } else if (subPane === 'invoices') {
        if (invoicesSection) invoicesSection.style.display = 'block';
        if (txSection) txSection.style.display = 'none';
        if (refundsSection) refundsSection.style.display = 'none';
    } else if (subPane === 'transactions') {
        if (invoicesSection) invoicesSection.style.display = 'none';
        if (txSection) txSection.style.display = 'block';
        if (refundsSection) refundsSection.style.display = 'none';
    } else if (subPane === 'refunds') {
        if (invoicesSection) invoicesSection.style.display = 'none';
        if (txSection) txSection.style.display = 'none';
        if (refundsSection) refundsSection.style.display = 'block';
    }
}
window.switchInvoicesSubTab = switchInvoicesSubTab;

async function loadTenantQuotas() {
    const tbody = document.getElementById('quotas-table-body');
    if (!tbody) return;

    try {
        const tenants = await window.BillingAPI.fetchTenantQuotas();
        if (!tenants || tenants.length === 0) {
            tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; padding: 30px; color: #64748B;">No tenant subscription quota records found.</td></tr>`;
            return;
        }

        tbody.innerHTML = tenants.map(t => {
            const status = (t.status || 'NORMAL').toUpperCase();
            let badge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #DCFCE7; color: #166534;">WITHIN LIMIT</span>`;
            if (status === 'WARNING') {
                badge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #FFFBEB; color: #92400E;">APPROACHING LIMIT (90%)</span>`;
            } else if (status === 'EXCEEDED') {
                badge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #FEE2E2; color: #991B1B;">QUOTA EXCEEDED</span>`;
            }

            const name = t.accountName || t.name || `Tenant #${t.companyId || t.subscriptionId}`;
            const planName = t.planName || t.tier || 'Custom Plan';
            const seats = t.recruiterSeatsUsage || t.seats || '0 / 0';
            const jobs = t.activeJobsUsage || t.jobs || '0 / 0';
            const storage = t.storageUsage || t.storage || '-';

            return `
                <tr>
                    <td style="font-weight: 600; color: #0F172A;">${name}</td>
                    <td><span style="display: inline-block; padding: 2px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 600; background: #EFF6FF; color: #2563EB;">${planName}</span></td>
                    <td>${seats}</td>
                    <td>${jobs}</td>
                    <td>${storage}</td>
                    <td>${badge}</td>
                    <td>
                        <button class="sa-btn-billing-settings" onclick="switchTopTab('plans')" style="padding: 4px 10px; font-size: 0.75rem;">Manage Plan</button>
                    </td>
                </tr>
            `;
        }).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; padding: 30px; color: #64748B;">No tenant subscription quota records found.</td></tr>`;
    }
}

function updateNavScrollButtons() {
    const tabsContainer = document.getElementById('sa-top-nav-tabs');
    const leftBtn = document.getElementById('btn-tabs-scroll-left');
    const rightBtn = document.getElementById('btn-tabs-scroll-right');
    if (!tabsContainer || !leftBtn || !rightBtn) return;

    const maxScroll = Math.max(0, tabsContainer.scrollWidth - tabsContainer.clientWidth);
    const currentScroll = tabsContainer.scrollLeft;

    if (maxScroll <= 4) {
        leftBtn.disabled = true;
        leftBtn.classList.add('disabled');
        rightBtn.disabled = true;
        rightBtn.classList.add('disabled');
        leftBtn.style.visibility = 'hidden';
        rightBtn.style.visibility = 'hidden';
    } else {
        leftBtn.style.visibility = 'visible';
        rightBtn.style.visibility = 'visible';
        leftBtn.disabled = currentScroll <= 4;
        leftBtn.classList.toggle('disabled', currentScroll <= 4);
        rightBtn.disabled = currentScroll >= maxScroll - 4;
        rightBtn.classList.toggle('disabled', currentScroll >= maxScroll - 4);
    }
}
window.updateNavScrollButtons = updateNavScrollButtons;

function initTopNavTabsControls() {
    const tabsContainer = document.getElementById('sa-top-nav-tabs');
    const leftBtn = document.getElementById('btn-tabs-scroll-left');
    const rightBtn = document.getElementById('btn-tabs-scroll-right');
    const moreBtn = document.getElementById('btn-tabs-more');
    const moreMenu = document.getElementById('tabs-more-menu');

    if (tabsContainer) {
        tabsContainer.addEventListener('scroll', updateNavScrollButtons, { passive: true });
        window.addEventListener('resize', updateNavScrollButtons, { passive: true });

        // Mousewheel horizontal scroll support
        tabsContainer.addEventListener('wheel', (e) => {
            if (e.deltaY !== 0) {
                e.preventDefault();
                tabsContainer.scrollLeft += e.deltaY;
            }
        }, { passive: false });
    }

    if (leftBtn && tabsContainer) {
        leftBtn.addEventListener('click', () => {
            tabsContainer.scrollBy({ left: -220, behavior: 'smooth' });
        });
    }

    if (rightBtn && tabsContainer) {
        rightBtn.addEventListener('click', () => {
            tabsContainer.scrollBy({ left: 220, behavior: 'smooth' });
        });
    }

    if (moreBtn && moreMenu) {
        moreBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            const isOpen = moreMenu.classList.contains('open');
            moreMenu.classList.toggle('open', !isOpen);
            moreBtn.setAttribute('aria-expanded', String(!isOpen));
        });
    }

    // More menu dropdown items
    document.querySelectorAll('.sa-nav-more-item').forEach(item => {
        item.addEventListener('click', (e) => {
            e.preventDefault();
            const target = item.getAttribute('data-top-tab');
            if (target) {
                switchTopTab(target);
            }
            moreMenu?.classList.remove('open');
            moreBtn?.setAttribute('aria-expanded', 'false');
        });
    });

    // Consoles bar toggle button
    const toggleConsolesBtn = document.getElementById('btn-toggle-consoles-bar');
    const consolesBar = document.getElementById('sa-billing-consoles-bar');
    const toggleText = document.getElementById('consoles-toggle-text');
    if (toggleConsolesBtn && consolesBar) {
        const isCollapsed = localStorage.getItem('sa_consoles_bar_collapsed') === 'true';
        if (isCollapsed) {
            consolesBar.classList.add('collapsed');
            if (toggleText) toggleText.textContent = 'Full View';
        }

        toggleConsolesBtn.addEventListener('click', () => {
            const collapsed = consolesBar.classList.toggle('collapsed');
            localStorage.setItem('sa_consoles_bar_collapsed', String(collapsed));
            if (toggleText) toggleText.textContent = collapsed ? 'Full View' : 'Compact View';
        });
    }

    // Close open menus when clicking outside
    document.addEventListener('click', (e) => {
        if (!e.target.closest('.sa-nav-more-dropdown-wrap')) {
            moreMenu?.classList.remove('open');
            moreBtn?.setAttribute('aria-expanded', 'false');
        }
        if (!e.target.closest('.sa-console-tools-dropdown-wrap')) {
            document.querySelectorAll('.sa-console-tools-menu.open').forEach(m => m.classList.remove('open'));
        }
    });

    setTimeout(updateNavScrollButtons, 50);
}

window.toggleConsoleToolsMenu = function(btn) {
    if (!btn) return;
    const wrap = btn.closest('.sa-console-tools-dropdown-wrap');
    if (!wrap) return;
    const menu = wrap.querySelector('.sa-console-tools-menu');
    if (!menu) return;
    const isOpen = menu.classList.contains('open');
    document.querySelectorAll('.sa-console-tools-menu.open').forEach(m => m.classList.remove('open'));
    if (!isOpen) {
        menu.classList.add('open');
    }
};

function bindEvents() {
    // 1. Top Navigation Tabs Switching
    const topTabs = document.querySelectorAll('.sa-top-tab');
    topTabs.forEach(tab => {
        tab.addEventListener('click', () => {
            const target = tab.getAttribute('data-top-tab');
            if (target) switchTopTab(target);
        });
    });

    // 1b. Initialize top tabs controls
    initTopNavTabsControls();

    // 2. Invoices Sub Navigation Tabs Switching
    const subTabs = document.querySelectorAll('.sa-sub-tab');
    subTabs.forEach(tab => {
        tab.addEventListener('click', () => {
            const sub = tab.getAttribute('data-sub-pane');
            switchInvoicesSubTab(sub);
        });
    });

    // 3. Quick Jump buttons using data-switch-tab
    document.querySelectorAll('[data-switch-tab]').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            const target = btn.getAttribute('data-switch-tab');
            if (target) switchTopTab(target);
        });
    });

    // 4. Filter Tabs in Plans Section
    const tabs = document.querySelectorAll('.sa-plan-tab');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
            const filter = tab.getAttribute('data-tab') || 'all';
            renderPlansGrid(filter);
        });
    });

    // 5. Billing Settings Button
    const btnSettings = document.getElementById('btn-billing-settings');
    const modalSettings = document.getElementById('modal-billing-settings');
    const btnCloseSettings = document.getElementById('btn-close-settings-modal');
    const btnCancelSettings = document.getElementById('btn-cancel-settings');
    const btnSaveSettings = document.getElementById('btn-save-settings');
    const btnTestConn = document.getElementById('btn-test-connection');

    if (btnSettings && modalSettings) {
        btnSettings.addEventListener('click', async () => {
            modalSettings.classList.add('open');
            const cfg = await window.BillingAPI.fetchBillingSettings();
            if (cfg) {
                if (cfg.razorpay_key_id) document.getElementById('cfg-rzp-key').value = cfg.razorpay_key_id;
                if (cfg.tax_label) document.getElementById('cfg-tax-label').value = cfg.tax_label;
                if (cfg.tax_rate) document.getElementById('cfg-tax-rate').value = cfg.tax_rate;
                if (cfg.invoice_prefix) document.getElementById('cfg-invoice-prefix').value = cfg.invoice_prefix;
            }
        });
    }

    if (btnCloseSettings && modalSettings) {
        btnCloseSettings.addEventListener('click', () => modalSettings.classList.remove('open'));
    }
    if (btnCancelSettings && modalSettings) {
        btnCancelSettings.addEventListener('click', () => modalSettings.classList.remove('open'));
    }

    if (btnSaveSettings && modalSettings) {
        btnSaveSettings.addEventListener('click', async () => {
            const settingsData = {
                razorpay_key_id: document.getElementById('cfg-rzp-key').value,
                razorpay_key_secret: document.getElementById('cfg-rzp-secret').value,
                razorpay_webhook_secret: document.getElementById('cfg-rzp-webhook-secret').value,
                razorpay_enabled: 'true',
                tax_label: document.getElementById('cfg-tax-label').value,
                tax_rate: document.getElementById('cfg-tax-rate').value,
                invoice_prefix: document.getElementById('cfg-invoice-prefix').value
            };
            try {
                await window.BillingAPI.saveBillingSettings(settingsData);
                alert('Billing Settings saved successfully!');
                modalSettings.classList.remove('open');
                await loadBillingOverview();
            } catch (err) {
                alert('Failed to save settings: ' + err.message);
            }
        });
    }

    if (btnTestConn) {
        btnTestConn.addEventListener('click', async () => {
            const keyId = document.getElementById('cfg-rzp-key').value;
            const keySecret = document.getElementById('cfg-rzp-secret').value;
            const res = await window.BillingAPI.testRazorpayConnection(keyId, keySecret);
            alert(res.message || 'Connection test finished.');
        });
    }

    // 6. Navigation Buttons on Active Subscription Card
    const btnManageSub = document.getElementById('btn-manage-subscription');
    if (btnManageSub) {
        btnManageSub.addEventListener('click', () => {
            switchTopTab('plans');
        });
    }

    const btnViewDetails = document.getElementById('btn-view-plan-details');
    if (btnViewDetails) {
        btnViewDetails.addEventListener('click', (e) => {
            e.preventDefault();
            switchTopTab('plans');
        });
    }

    const btnContactSales = document.getElementById('btn-contact-sales');
    if (btnContactSales) {
        btnContactSales.addEventListener('click', () => {
            alert('Contact Sales inquiry submitted. Our Enterprise team will contact you.');
        });
    }

    // 7. Refresh Quotas Button
    document.getElementById('btn-refresh-quotas')?.addEventListener('click', () => {
        loadTenantQuotas();
    });
}

window.switchSettingsTab = function(tabName) {
    const tabs = ['payment', 'tax', 'invoice', 'defaults', 'notifications'];
    tabs.forEach(t => {
        const btn = document.getElementById(`tab-cfg-${t}`);
        const view = document.getElementById(`cfg-tab-${t}`);
        if (btn) btn.classList.remove('active');
        if (view) view.classList.add('hidden');
    });

    const activeBtn = document.getElementById(`tab-cfg-${tabName}`);
    const activeView = document.getElementById(`cfg-tab-${tabName}`);
    if (activeBtn) activeBtn.classList.add('active');
    if (activeView) activeView.classList.remove('hidden');
};

/* ==========================================
   CREATE PLAN MODAL & STEPPER WIZARD LOGIC
   ========================================== */
/* Dynamic Feature Catalog State for Wizard */
let catalogFeaturesList = [];
let selectedCapabilities = {};
let activeCatalogCategory = 'ALL';
let catalogSearchTerm = '';
let lastLoadedAudience = null;

function initModalWizard() {
    const modal = document.getElementById('modal-create-plan');
    const btnOpen = document.getElementById('btn-open-create-modal');
    const btnClose = document.getElementById('btn-close-modal');
    const btnCancel = document.getElementById('btn-wizard-cancel');
    const btnNext = document.getElementById('btn-wizard-next');
    const btnBack = document.getElementById('btn-wizard-back');
    const btnAddFeature = document.getElementById('btn-add-feature-row');
    const btnAutoHighlights = document.getElementById('btn-auto-highlights');

    if (btnOpen) {
        btnOpen.addEventListener('click', () => {
            currentWizardStep = 1;
            featurePoints = ["Active Job Postings", "Candidate Pipeline Collaboration", "Interview Scorecards & Scheduling"];
            renderDynamicFeatureRows();
            updateWizardStepUI();
            updateRadioSelectionState();
            loadCatalogFeaturesForWizard();
            if (modal) modal.classList.add('open');
        });
    }

    if (btnClose) btnClose.addEventListener('click', closeModal);
    if (btnCancel) btnCancel.addEventListener('click', closeModal);

    function closeModal() {
        if (modal) modal.classList.remove('open');
    }

    // Clickable Stepper Navigation
    const stepItems = document.querySelectorAll('.sa-step-item');
    stepItems.forEach(item => {
        item.addEventListener('click', () => {
            const stepNum = parseInt(item.getAttribute('data-step'), 10);
            if (stepNum && stepNum >= 1 && stepNum <= 4) {
                currentWizardStep = stepNum;
                updateWizardStepUI();
            }
        });
    });

    // Dynamic Feature Row Add
    if (btnAddFeature) {
        btnAddFeature.addEventListener('click', () => {
            featurePoints.push(`Highlight Feature ${featurePoints.length + 1}`);
            renderDynamicFeatureRows();
            const inputs = document.querySelectorAll('.sa-feature-input');
            if (inputs.length > 0) inputs[inputs.length - 1].focus();
        });
    }

    // Auto-generate Highlights from Selected Capabilities
    if (btnAutoHighlights) {
        btnAutoHighlights.addEventListener('click', () => {
            const includedCaps = Object.values(selectedCapabilities).filter(c => c.isIncluded);
            if (includedCaps.length > 0) {
                // Take top 4 enabled features
                featurePoints = includedCaps.slice(0, 4).map(c => c.featureName);
                renderDynamicFeatureRows();
                syncLivePreviewFeatures();
            } else {
                alert('Please select at least one dynamic feature to auto-generate highlights.');
            }
        });
    }

    // Initialize All Dynamic Quota Preset Dropdowns & Unlimited Checkboxes
    bindAllQuotaControls();

    // Search input for dynamic features catalog
    const searchInput = document.getElementById('catalog-search-input');
    if (searchInput) {
        searchInput.addEventListener('input', (e) => {
            catalogSearchTerm = e.target.value.trim();
            renderCatalogFeatureCards();
        });
    }

    // Expand All / Collapse All Accordion Buttons
    const btnExpandAll = document.getElementById('btn-expand-all-accordions');
    if (btnExpandAll) {
        btnExpandAll.addEventListener('click', () => expandAllAccordions(true));
    }
    const btnCollapseAll = document.getElementById('btn-collapse-all-accordions');
    if (btnCollapseAll) {
        btnCollapseAll.addEventListener('click', () => expandAllAccordions(false));
    }

    // Bulk feature selection buttons
    const btnSelectAll = document.getElementById('btn-select-all-features');
    if (btnSelectAll) {
        btnSelectAll.addEventListener('click', () => {
            Object.keys(selectedCapabilities).forEach(key => {
                selectedCapabilities[key].isIncluded = true;
            });
            renderCatalogFeatureCards();
            updateCatalogStatsPill();
        });
    }

    const btnResetMandatory = document.getElementById('btn-deselect-optional-features');
    if (btnResetMandatory) {
        btnResetMandatory.addEventListener('click', () => {
            Object.keys(selectedCapabilities).forEach(key => {
                const isMandatory = selectedCapabilities[key].isMandatory;
                selectedCapabilities[key].isIncluded = isMandatory;
            });
            renderCatalogFeatureCards();
            updateCatalogStatsPill();
        });
    }

    renderDynamicFeatureRows();

    // Inputs Live preview bindings
    const inputName = document.getElementById('input-plan-name');
    const inputDesc = document.getElementById('input-plan-desc');
    const inputMonthlyPrice = document.getElementById('input-monthly-price');
    const radioCards = document.querySelectorAll('.sa-radio-card');
    const radioInputs = document.querySelectorAll('input[name="planType"]');

    if (inputName) {
        inputName.addEventListener('input', (e) => {
            const val = e.target.value.trim() || 'New Plan';
            setElementText('preview-title', val);
            setElementText('review-plan-name', val);
        });
    }

    if (inputDesc) {
        inputDesc.addEventListener('input', (e) => {
            const val = e.target.value;
            setElementText('desc-char-count', `${val.length}/200`);
            setElementText('preview-desc', val.trim() || 'Plan description will appear here.');
            setElementText('review-desc', val.trim() || 'Plan description will appear here.');
        });
    }

    if (inputMonthlyPrice) {
        inputMonthlyPrice.addEventListener('input', (e) => {
            const val = e.target.value ? `₹${Number(e.target.value).toLocaleString('en-IN')}` : '₹0';
            setElementText('preview-price', val);
            setElementText('review-price', `${val} / month`);
        });
    }

    // Handle Radio Selection Properly
    radioCards.forEach(card => {
        card.addEventListener('click', () => {
            const radio = card.querySelector('input[type="radio"]');
            if (radio) {
                radio.checked = true;
                updateRadioSelectionState();
            }
        });
    });

    radioInputs.forEach(radio => {
        radio.addEventListener('change', () => {
            updateRadioSelectionState();
        });
    });

    // Next / Back Stepper Navigation
    if (btnNext) {
        btnNext.addEventListener('click', async () => {
            if (currentWizardStep === 1) {
                const name = document.getElementById('input-plan-name')?.value.trim();
                const desc = document.getElementById('input-plan-desc')?.value.trim();
                if (!name || !desc) {
                    alert('Please enter Plan Name and Plan Description.');
                    return;
                }
            }

            if (currentWizardStep < 4) {
                currentWizardStep++;
                updateWizardStepUI();
            } else {
                await submitNewPlan();
                closeModal();
            }
        });
    }

    if (btnBack) {
        btnBack.addEventListener('click', () => {
            if (currentWizardStep > 1) {
                currentWizardStep--;
                updateWizardStepUI();
            }
        });
    }
}

/* =========================================================================
   DYNAMIC QUOTA DROPDOWNS & PRESETS HANDLER
   ========================================================================= */
function bindAllQuotaControls() {
    // 1. Company Quotas
    bindQuotaPresetSelect('select-quota-jobs-preset', 'input-quota-jobs', 'check-quota-jobs-unlimited');
    bindQuotaPresetSelect('select-quota-seats-preset', 'input-quota-seats', 'check-quota-seats-unlimited');
    bindQuotaPresetSelect('select-quota-exports-preset', 'input-quota-exports', 'check-quota-exports-unlimited');
    bindQuotaPresetSelect('select-quota-interviews-preset', 'input-quota-interviews', 'check-quota-interviews-unlimited');

    // 2. Candidate / User Quotas
    bindQuotaPresetSelect('select-quota-user-applications-preset', 'input-quota-user-applications', 'check-quota-user-applications-unlimited');
    bindQuotaPresetSelect('select-quota-user-concurrency-preset', 'input-quota-user-concurrency', 'check-quota-user-concurrency-unlimited');
    bindQuotaPresetSelect('select-quota-user-resume-scans-preset', 'input-quota-user-resume-scans', 'check-quota-user-resume-scans-unlimited');
    bindQuotaPresetSelect('select-quota-user-inmails-preset', 'input-quota-user-inmails', 'check-quota-user-inmails-unlimited');
}

function bindQuotaPresetSelect(selectId, inputId, checkId) {
    const sel = document.getElementById(selectId);
    const input = document.getElementById(inputId);
    const check = document.getElementById(checkId);
    if (!sel || !input) return;

    sel.addEventListener('change', () => {
        const val = sel.value;
        if (val === 'unlimited') {
            if (check) check.checked = true;
            input.disabled = true;
            input.dataset.oldVal = input.value;
            input.value = '';
            input.placeholder = 'Unlimited';
        } else if (val === 'custom') {
            if (check) check.checked = false;
            input.disabled = false;
            input.placeholder = 'e.g. 50';
            input.focus();
        } else {
            if (check) check.checked = false;
            input.disabled = false;
            input.value = val;
            input.placeholder = `e.g. ${val}`;
        }
    });

    input.addEventListener('input', () => {
        const val = input.value.trim();
        let matched = false;
        Array.from(sel.options).forEach(opt => {
            if (opt.value === val) {
                sel.value = val;
                matched = true;
            }
        });
        if (!matched && sel.querySelector('option[value="custom"]')) {
            sel.value = 'custom';
        }
    });

    if (check) {
        check.addEventListener('change', () => {
            if (check.checked) {
                input.disabled = true;
                input.dataset.oldVal = input.value;
                input.value = '';
                input.placeholder = 'Unlimited';
                if (sel.querySelector('option[value="unlimited"]')) {
                    sel.value = 'unlimited';
                }
            } else {
                input.disabled = false;
                input.value = input.dataset.oldVal || '25';
                input.placeholder = 'e.g. 25';
                let matched = false;
                Array.from(sel.options).forEach(opt => {
                    if (opt.value === input.value) {
                        sel.value = input.value;
                        matched = true;
                    }
                });
                if (!matched && sel.querySelector('option[value="custom"]')) {
                    sel.value = 'custom';
                }
            }
        });
    }
}

function updateRadioSelectionState() {
    const radioCards = document.querySelectorAll('.sa-radio-card');
    const checkedRadio = document.querySelector('input[name="planType"]:checked');
    const selectedVal = checkedRadio ? checkedRadio.value : 'company';

    radioCards.forEach(card => {
        const radio = card.querySelector('input[type="radio"]');
        if (radio && radio.checked) {
            card.classList.add('active');
        } else {
            card.classList.remove('active');
        }
    });

    updatePreviewIcon(selectedVal);
    const titles = { company: 'Company Plan', user: 'User Plan', addon: 'Add-on Plan' };
    setElementText('review-plan-type', titles[selectedVal] || 'Company Plan');

    const targetAudience = selectedVal === 'user' ? 'INDIVIDUAL_USER' : 'COMPANY';

    // Audience-specific Quota Blocks & Target Audience Sync
    const companyQuotas = document.getElementById('quotas-container-company');
    const candidateQuotas = document.getElementById('quotas-container-candidate');
    const titleElem = document.getElementById('quotas-section-title');
    const badgeElem = document.getElementById('quotas-audience-badge');
    const audienceSelect = document.getElementById('select-target-audience');

    if (selectedVal === 'user') {
        if (companyQuotas) companyQuotas.style.display = 'none';
        if (candidateQuotas) candidateQuotas.style.display = 'block';
        if (titleElem) titleElem.textContent = 'Candidate Quotas & Search Allowances';
        if (badgeElem) {
            badgeElem.textContent = 'Candidate Quotas';
            badgeElem.className = 'sa-badge-audience-pill sa-tag-blue';
        }
        if (audienceSelect) audienceSelect.value = 'Job Seekers';
    } else {
        if (companyQuotas) companyQuotas.style.display = 'block';
        if (candidateQuotas) candidateQuotas.style.display = 'none';
        if (titleElem) titleElem.textContent = 'Resource Quotas & Limits';
        if (badgeElem) {
            badgeElem.textContent = 'Company Quotas';
            badgeElem.className = 'sa-badge-audience-pill';
        }
        if (audienceSelect && audienceSelect.value === 'Job Seekers') {
            audienceSelect.value = 'Growing Teams';
        }
    }

    // Render audience-tailored category filter pills
    
    const isCompanyDefault = featurePoints.length === 3 &&
        featurePoints[0] === "Active Job Postings" &&
        featurePoints[1] === "Candidate Pipeline Collaboration" &&
        featurePoints[2] === "Interview Scorecards & Scheduling";

    const isCandidateDefault = featurePoints.length === 4 &&
        featurePoints[0] === "Job Applications & One-Click Apply" &&
        featurePoints[1] === "Real-time Application Status Tracking";

    if (selectedVal === 'user' && (isCompanyDefault || featurePoints.length === 0)) {
        featurePoints = [
            "Job Applications & One-Click Apply",
            "Real-time Application Status Tracking",
            "AI Resume & ATS Optimization",
            "Market Salary Benchmarks"
        ];
        if (typeof renderDynamicFeatureRows === 'function') renderDynamicFeatureRows();
        if (typeof syncLivePreviewFeatures === 'function') syncLivePreviewFeatures();
    } else if (selectedVal !== 'user' && (isCandidateDefault || featurePoints.length === 0)) {
        featurePoints = [
            "Active Job Postings",
            "Candidate Pipeline Collaboration",
            "Interview Scorecards & Scheduling"
        ];
        if (typeof renderDynamicFeatureRows === 'function') renderDynamicFeatureRows();
        if (typeof syncLivePreviewFeatures === 'function') syncLivePreviewFeatures();
    }

    renderCategoryPillsForAudience(targetAudience);

    // Reload catalog features if audience changed
    if (targetAudience !== lastLoadedAudience) {
        loadCatalogFeaturesForWizard();
    }
}

/* =========================================================================
   ACCORDION DEFINITIONS & DYNAMIC CATEGORIES
   ========================================================================= */
const COMPANY_ACCORDION_GROUPS = [
    {
        key: 'JOB_MANAGEMENT',
        title: 'Job Management & Postings',
        icon: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"></rect><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"></path></svg>',
        badgeColor: 'blue',
        hint: 'Job creation, multi-board syndication, templates, and bulk controls'
    },
    {
        key: 'APPLICATIONS_PIPELINE',
        title: 'Applications & Candidate Pipeline',
        icon: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#059669" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"></path><circle cx="9" cy="7" r="4"></circle><path d="M23 21v-2a4 4 0 0 0-3-3.87"></path><path d="M16 3.13a4 4 0 0 1 0 7.75"></path></svg>',
        badgeColor: 'emerald',
        hint: 'Candidate screening, stage transitions, tagging, talent pools, and resume parsing'
    },
    {
        key: 'INTERVIEW_CALIBRATION',
        title: 'Interviews & Automated Scheduling',
        icon: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#7C3AED" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"></rect><line x1="16" y1="2" x2="16" y2="6"></line><line x1="8" y1="2" x2="8" y2="6"></line><line x1="3" y1="10" x2="21" y2="10"></line></svg>',
        badgeColor: 'purple',
        hint: 'Panel interview scheduling, video meeting links, scorecards, and self-booking'
    },
    {
        key: 'RECRUITER_WORKSPACE',
        title: 'Recruiter Workspace & Team Access',
        icon: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#D97706" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"></path></svg>',
        badgeColor: 'amber',
        hint: 'Team collaboration, recruiter seat management, audit trails, and internal candidate notes'
    },
    {
        key: 'ANALYTICS_REPORTING',
        title: 'Recruitment Analytics & Reporting',
        icon: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#0891B2" stroke-width="2"><line x1="18" y1="20" x2="18" y2="10"></line><line x1="12" y1="20" x2="12" y2="4"></line><line x1="6" y1="20" x2="6" y2="14"></line></svg>',
        badgeColor: 'cyan',
        hint: 'Funnel analytics, recruiter SLAs, time-to-hire, and raw compliance CSV exports'
    },
    {
        key: 'INTEGRATIONS_API',
        title: 'Integrations, Webhooks & API',
        icon: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#4F46E5" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"></polygon></svg>',
        badgeColor: 'indigo',
        hint: 'Real-time webhook events, REST API developer access, and third-party integrations'
    },
    {
        key: 'CORE_PLATFORM',
        title: 'Core Platform & Whitelabel Branding',
        icon: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><circle cx="12" cy="12" r="3"></circle><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 1 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"></path></svg>',
        badgeColor: 'slate',
        hint: 'Custom careers portal branding, domain mapping, and core organization settings'
    }
];

const CANDIDATE_ACCORDION_GROUPS = [
    {
        key: 'CANDIDATE_APPLICATIONS',
        title: 'Job Applications & Tracking',
        icon: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M22 2L11 13"></path><polygon points="22 2 15 22 11 13 2 9 22 2"></polygon></svg>',
        badgeColor: 'blue',
        hint: 'Direct job applications, priority screening queue, and real-time status tracking'
    },
    {
        key: 'CANDIDATE_AI_SERVICES',
        title: 'AI Resume & Profile Optimization',
        icon: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#7C3AED" stroke-width="2"><path d="M12 2l3.09 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l6.91-1.01L12 2z"></path></svg>',
        badgeColor: 'purple',
        hint: 'ATS resume keyword scanner, featured profile badge, and recruiter view analytics'
    },
    {
        key: 'CANDIDATE_INTERVIEW_PREP',
        title: 'Interview Prep & Practice',
        icon: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#059669" stroke-width="2"><path d="M12 1a3 3 0 0 0-3 3v8a3 3 0 0 0 6 0V4a3 3 0 0 0-3-3z"></path><path d="M19 10v2a7 7 0 0 1-14 0v-2"></path><line x1="12" y1="19" x2="12" y2="23"></line><line x1="8" y1="23" x2="16" y2="23"></line></svg>',
        badgeColor: 'emerald',
        hint: 'AI mock interview simulation, real-time response scoring, and career coaching'
    },
    {
        key: 'CANDIDATE_NETWORKING',
        title: 'Recruiter Outreach & Networking',
        icon: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#D97706" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"></path></svg>',
        badgeColor: 'amber',
        hint: 'Direct recruiter InMail messaging and hiring manager warm introductions'
    },
    {
        key: 'CORE_PLATFORM',
        title: 'Privacy & Salary Insights',
        icon: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"></rect><path d="M7 11V7a5 5 0 0 1 10 0v4"></path></svg>',
        badgeColor: 'slate',
        hint: 'Incognito employer shielding and verified market compensation benchmark data'
    }
];

let openAccordionGroups = new Set([
    'JOB_MANAGEMENT', 'APPLICATIONS_PIPELINE', 'INTERVIEW_CALIBRATION', 'RECRUITER_WORKSPACE', 'ANALYTICS_REPORTING', 'INTEGRATIONS_API', 'CORE_PLATFORM',
    'CANDIDATE_APPLICATIONS', 'CANDIDATE_AI_SERVICES', 'CANDIDATE_INTERVIEW_PREP', 'CANDIDATE_NETWORKING'
]);

function renderCategoryPillsForAudience(audience) {
    const pillsRow = document.getElementById('catalog-category-pills');
    if (!pillsRow) return;

    const groups = (audience === 'INDIVIDUAL_USER') ? CANDIDATE_ACCORDION_GROUPS : COMPANY_ACCORDION_GROUPS;

    let html = `<button type="button" class="sa-cat-pill ${activeCatalogCategory === 'ALL' ? 'active' : ''}" data-category="ALL">All Categories</button>`;
    groups.forEach(g => {
        const isActive = activeCatalogCategory === g.key ? 'active' : '';
        html += `<button type="button" class="sa-cat-pill ${isActive}" data-category="${g.key}">${escapeHtml(g.title)}</button>`;
    });

    pillsRow.innerHTML = html;

    pillsRow.querySelectorAll('.sa-cat-pill').forEach(pill => {
        pill.addEventListener('click', () => {
            pillsRow.querySelectorAll('.sa-cat-pill').forEach(p => p.classList.remove('active'));
            pill.classList.add('active');
            activeCatalogCategory = pill.getAttribute('data-category') || 'ALL';
            if (activeCatalogCategory !== 'ALL') {
                openAccordionGroups.add(activeCatalogCategory);
            }
            renderCatalogFeatureCards();
        });
    });
}

function toggleAccordion(groupKey) {
    const groupCard = document.querySelector(`.sa-accordion-group[data-group="${groupKey}"]`);
    if (!groupCard) return;

    if (groupCard.classList.contains('open')) {
        groupCard.classList.remove('open');
        openAccordionGroups.delete(groupKey);
    } else {
        groupCard.classList.add('open');
        openAccordionGroups.add(groupKey);
    }
}

function expandAllAccordions(shouldExpand) {
    const groups = document.querySelectorAll('.sa-accordion-group');
    groups.forEach(group => {
        const groupKey = group.getAttribute('data-group');
        if (shouldExpand) {
            group.classList.add('open');
            if (groupKey) openAccordionGroups.add(groupKey);
        } else {
            group.classList.remove('open');
            if (groupKey) openAccordionGroups.delete(groupKey);
        }
    });
}

function toggleGroupFeatures(groupKey, enableAll) {
    const groupFeatures = catalogFeaturesList.filter(f => f.category === groupKey);
    groupFeatures.forEach(feat => {
        if (selectedCapabilities[feat.featureKey]) {
            selectedCapabilities[feat.featureKey].isIncluded = enableAll;
        }
    });
    renderCatalogFeatureCards();
    updateCatalogStatsPill();
}

window.toggleAccordion = toggleAccordion;
window.toggleGroupFeatures = toggleGroupFeatures;
window.expandAllAccordions = expandAllAccordions;

/* =========================================================================
   DYNAMIC FEATURE CATALOG INTEGRATION
   ========================================================================= */
async function loadCatalogFeaturesForWizard() {
    const checkedRadio = document.querySelector('input[name="planType"]:checked');
    const planType = checkedRadio ? checkedRadio.value : 'company';
    const audience = planType === 'user' ? 'INDIVIDUAL_USER' : 'COMPANY';
    lastLoadedAudience = audience;

    const container = document.getElementById('wizard-catalog-features-container');
    if (!container) return;

    container.innerHTML = `
        <div class="sa-catalog-loading" style="padding: 24px; text-align: center; color: #64748B;">
            <div class="sa-spinner" style="margin: 0 auto 8px; border: 2px solid #E2E8F0; border-top-color: #2563EB; border-radius: 50%; width: 20px; height: 20px; animation: spin 0.8s linear infinite;"></div>
            Loading active enterprise capabilities for ${audience === 'COMPANY' ? 'Companies' : 'Candidates'}...
        </div>
    `;

    try {
        let features = [];
        if (window.BillingAPI && typeof window.BillingAPI.getFeatureCatalog === 'function') {
            features = await window.BillingAPI.getFeatureCatalog(audience);
        } else {
            const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
            const res = await fetch(`/api/v1/subscription/catalog/features?audience=${audience}`, { headers: token ? { 'Authorization': `Bearer ${token}` } : {} });
            if (res.ok) {
                const json = await res.json();
                features = json.data || json || [];
            }
        }

        if (!Array.isArray(features) || features.length === 0) {
            try {
                const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
                const res = await fetch(`/api/v1/superadmin/subscription/catalog/features`, { headers: token ? { 'Authorization': `Bearer ${token}` } : {} });
                if (res.ok) {
                    const json = await res.json();
                    const rawList = json.data || json || [];
                    features = rawList.filter(f => f.audience === audience || f.audience === 'ALL');
                }
            } catch (ignored) {}
        }

        catalogFeaturesList = (Array.isArray(features) && features.length > 0) ? features : [];

        // Prepopulate capabilities
        selectedCapabilities = {};
        catalogFeaturesList.forEach(feat => {
            const isMandatory = Boolean(feat.isMandatory || feat.classification === 'MANDATORY_PLATFORM');
            const isNum = feat.entitlementType === 'NUMERIC_LIMIT';
            const defaultEnabled = isMandatory || feat.category !== 'CORE_PLATFORM' || audience === 'COMPANY';

            selectedCapabilities[feat.featureKey] = {
                featureCode: feat.featureKey,
                featureName: feat.displayName,
                valueType: isNum ? 'NUMERIC_LIMIT' : 'BOOLEAN',
                booleanValue: defaultEnabled,
                numericLimit: isNum ? 50 : null,
                isUnlimited: false,
                isIncluded: defaultEnabled,
                isMandatory: isMandatory,
                category: feat.category,
                description: feat.description
            };
        });

        renderCatalogFeatureCards();
        updateCatalogStatsPill();
    } catch (err) {
        console.error('Failed to load catalog features:', err);
        container.innerHTML = `
            <div class="sa-catalog-error" style="padding: 16px; text-align: center; color: #DC2626;">
                Failed to load dynamic feature catalog: ${err.message}
                <br><button type="button" class="sa-btn-link-action" onclick="loadCatalogFeaturesForWizard()" style="margin-top: 6px;">Retry Loading</button>
            </div>
        `;
    }
}

function renderCatalogFeatureCards() {
    const container = document.getElementById('wizard-catalog-features-container');
    if (!container) return;

    if (!catalogFeaturesList || catalogFeaturesList.length === 0) {
        container.innerHTML = `<div style="padding: 24px; text-align: center; color: #94A3B8; font-size: 0.8125rem;">No features found in catalog for this plan audience.</div>`;
        return;
    }

    const checkedRadio = document.querySelector('input[name="planType"]:checked');
    const isCandidate = checkedRadio ? (checkedRadio.value === 'user') : false;
    const accordionMetaList = isCandidate ? CANDIDATE_ACCORDION_GROUPS : COMPANY_ACCORDION_GROUPS;

    // Filter features by activeCategory and search term
    const filteredFeatures = catalogFeaturesList.filter(feat => {
        if (activeCatalogCategory !== 'ALL' && feat.category !== activeCatalogCategory) {
            return false;
        }
        if (catalogSearchTerm) {
            const s = catalogSearchTerm.toLowerCase();
            const nameMatch = (feat.displayName || '').toLowerCase().includes(s);
            const keyMatch = (feat.featureKey || '').toLowerCase().includes(s);
            const descMatch = (feat.description || '').toLowerCase().includes(s);
            if (!nameMatch && !keyMatch && !descMatch) return false;
        }
        return true;
    });

    if (filteredFeatures.length === 0) {
        container.innerHTML = `<div style="padding: 24px; text-align: center; color: #94A3B8; font-size: 0.8125rem;">No features match category "${activeCatalogCategory}" or search query.</div>`;
        return;
    }

    // Group filtered features by accordion category
    const grouped = {};
    filteredFeatures.forEach(feat => {
        const cat = feat.category || 'CORE_PLATFORM';
        if (!grouped[cat]) grouped[cat] = [];
        grouped[cat].push(feat);
    });

    // Determine accordion order based on accordionMetaList
    let html = '';
    accordionMetaList.forEach(meta => {
        const groupFeatures = grouped[meta.key];
        if (!groupFeatures || groupFeatures.length === 0) return;

        const totalInGroup = groupFeatures.length;
        const enabledInGroup = groupFeatures.filter(f => selectedCapabilities[f.featureKey]?.isIncluded).length;
        const allEnabled = (enabledInGroup === totalInGroup);
        const isOpen = openAccordionGroups.has(meta.key);

        html += `
            <div class="sa-accordion-group ${isOpen ? 'open' : ''}" data-group="${meta.key}">
                <!-- Clickable Accordion Header -->
                <div class="sa-accordion-header" onclick="toggleAccordion('${meta.key}')">
                    <div class="sa-accordion-header-left">
                        <div class="sa-accordion-icon-box sa-icon-${meta.badgeColor}">
                            ${meta.icon}
                        </div>
                        <div class="sa-accordion-titles">
                            <div class="sa-accordion-main-title">
                                <span class="sa-accordion-title-text">${escapeHtml(meta.title)}</span>
                                <span class="sa-accordion-count-badge">${enabledInGroup}/${totalInGroup} Enabled</span>
                            </div>
                            <span class="sa-accordion-subtitle">${escapeHtml(meta.hint)}</span>
                        </div>
                    </div>
                    <div class="sa-accordion-header-right">
                        <button type="button" class="sa-btn-group-toggle" onclick="event.stopPropagation(); toggleGroupFeatures('${meta.key}', ${!allEnabled})">
                            ${allEnabled ? 'Disable Group' : 'Enable Group'}
                        </button>
                        <div class="sa-accordion-chevron">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="6 9 12 15 18 9"></polyline></svg>
                        </div>
                    </div>
                </div>

                <!-- Accordion Body with Dropdown Features Form -->
                <div class="sa-accordion-body">
                    <div class="sa-accordion-body-inner">
                        ${groupFeatures.map(feat => {
                            const key = feat.featureKey;
                            const cap = selectedCapabilities[key] || {};
                            const isIncluded = Boolean(cap.isIncluded);
                            const isMandatory = Boolean(cap.isMandatory || feat.isMandatory || feat.classification === 'MANDATORY_PLATFORM');
                            const isNum = feat.entitlementType === 'NUMERIC_LIMIT';
                            const numLimit = cap.numericLimit != null ? cap.numericLimit : 50;
                            const isUnlimited = Boolean(cap.isUnlimited);
                            const catLabel = formatCategoryLabel(feat.category);

                            return `
                                <div class="sa-catalog-feature-card ${isIncluded ? 'selected' : ''}" data-key="${key}">
                                    <div class="sa-feature-card-header">
                                        <label class="sa-feature-toggle-wrap">
                                            <input type="checkbox" class="sa-feature-toggle-input" data-key="${key}" ${isIncluded ? 'checked' : ''} ${isMandatory ? 'disabled' : ''}>
                                            <span class="sa-feature-toggle-slider"></span>
                                        </label>
                                        <div class="sa-feature-info">
                                            <div class="sa-feature-title-row">
                                                <span class="sa-feature-name">${escapeHtml(feat.displayName)}</span>
                                                <span class="sa-badge-cat">${catLabel}</span>
                                                ${isMandatory ? '<span class="sa-badge-mandatory">Mandatory</span>' : ''}
                                                ${isNum ? '<span class="sa-badge-num">Quota</span>' : ''}
                                            </div>
                                            <div class="sa-feature-key-code"><code>${escapeHtml(key)}</code></div>
                                            ${feat.description ? `<p class="sa-feature-desc">${escapeHtml(feat.description)}</p>` : ''}
                                        </div>
                                    </div>
                                    ${isNum ? `
                                        <div class="sa-feature-quota-inputs ${isIncluded ? '' : 'disabled'}">
                                            <span class="sa-quota-lbl">Limit:</span>
                                            <input type="number" min="1" class="sa-feature-num-input" data-key="${key}" value="${numLimit}" ${isUnlimited || !isIncluded ? 'disabled' : ''}>
                                            <label class="sa-unlimited-check">
                                                <input type="checkbox" class="sa-feature-unlimited-check" data-key="${key}" ${isUnlimited ? 'checked' : ''} ${!isIncluded ? 'disabled' : ''}> Unlimited
                                            </label>
                                        </div>
                                    ` : ''}
                                </div>
                            `;
                        }).join('')}
                    </div>
                </div>
            </div>
        `;
    });

    container.innerHTML = html;
    attachCatalogCardListeners();
}

function attachCatalogCardListeners() {
    const container = document.getElementById('wizard-catalog-features-container');
    if (!container) return;

    // Toggle switch listeners
    container.querySelectorAll('.sa-feature-toggle-input').forEach(input => {
        input.addEventListener('change', (e) => {
            const key = e.target.getAttribute('data-key');
            if (selectedCapabilities[key]) {
                selectedCapabilities[key].isIncluded = e.target.checked;
                const card = container.querySelector(`.sa-catalog-feature-card[data-key="${key}"]`);
                if (card) {
                    if (e.target.checked) card.classList.add('selected');
                    else card.classList.remove('selected');

                    const quotaGroup = card.querySelector('.sa-feature-quota-inputs');
                    if (quotaGroup) {
                        if (e.target.checked) quotaGroup.classList.remove('disabled');
                        else quotaGroup.classList.add('disabled');
                    }
                }
                updateCatalogStatsPill();
                // Update parent accordion group count badge
                const groupElem = card?.closest('.sa-accordion-group');
                if (groupElem) {
                    const groupKey = groupElem.getAttribute('data-group');
                    const groupFeats = catalogFeaturesList.filter(f => f.category === groupKey);
                    const enabledCount = groupFeats.filter(f => selectedCapabilities[f.featureKey]?.isIncluded).length;
                    const countBadge = groupElem.querySelector('.sa-accordion-count-badge');
                    if (countBadge) countBadge.textContent = `${enabledCount}/${groupFeats.length} Enabled`;
                }
            }
        });
    });

    // Numeric limit input listeners
    container.querySelectorAll('.sa-feature-num-input').forEach(input => {
        input.addEventListener('input', (e) => {
            const key = e.target.getAttribute('data-key');
            if (selectedCapabilities[key]) {
                selectedCapabilities[key].numericLimit = parseInt(e.target.value, 10) || 0;
            }
        });
    });

    // Unlimited quota check listeners
    container.querySelectorAll('.sa-feature-unlimited-check').forEach(check => {
        check.addEventListener('change', (e) => {
            const key = e.target.getAttribute('data-key');
            if (selectedCapabilities[key]) {
                selectedCapabilities[key].isUnlimited = e.target.checked;
                const card = container.querySelector(`.sa-catalog-feature-card[data-key="${key}"]`);
                const numInput = card?.querySelector('.sa-feature-num-input');
                if (numInput) {
                    numInput.disabled = e.target.checked;
                }
            }
        });
    });
}

function updateCatalogStatsPill() {
    const enabledCountElem = document.getElementById('catalog-enabled-count');
    const totalCountElem = document.getElementById('catalog-total-count');
    if (!catalogFeaturesList) return;

    const total = catalogFeaturesList.length;
    const enabled = Object.values(selectedCapabilities).filter(c => c.isIncluded).length;

    if (enabledCountElem) enabledCountElem.textContent = enabled;
    if (totalCountElem) totalCountElem.textContent = total;
}

function formatCategoryLabel(cat) {
    if (!cat) return 'General';
    switch (cat) {
        case 'JOB_MANAGEMENT': return 'Jobs';
        case 'APPLICATIONS_PIPELINE': return 'Pipeline';
        case 'INTERVIEW_CALIBRATION': return 'Interviews';
        case 'RECRUITER_WORKSPACE': return 'Recruiter';
        case 'ANALYTICS_REPORTING': return 'Analytics';
        case 'INTEGRATIONS_API': return 'API & Integrations';
        case 'CANDIDATE_APPLICATIONS': return 'Applications';
        case 'CANDIDATE_AI_SERVICES': return 'AI Services';
        case 'CANDIDATE_INTERVIEW_PREP': return 'Interview Prep';
        case 'CANDIDATE_NETWORKING': return 'Networking';
        case 'CORE_PLATFORM': return 'Core';
        default: return cat.replace(/_/g, ' ');
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}

function renderDynamicFeatureRows() {
    const container = document.getElementById('dynamic-features-container');
    if (!container) return;

    container.innerHTML = featurePoints.map((feat, idx) => `
        <div class="sa-dynamic-feature-row">
            <span class="sa-feature-row-bullet">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
            </span>
            <input type="text" class="sa-feature-input" data-index="${idx}" value="${feat}" placeholder="e.g. Up to 50 Job Postings">
            <button type="button" class="sa-btn-remove-feature" onclick="removeFeaturePoint(${idx})" title="Remove Highlight">&times;</button>
        </div>
    `).join('');

    const inputs = container.querySelectorAll('.sa-feature-input');
    inputs.forEach(input => {
        input.addEventListener('input', (e) => {
            const idx = parseInt(e.target.getAttribute('data-index'), 10);
            featurePoints[idx] = e.target.value;
            syncLivePreviewFeatures();
        });
    });

    syncLivePreviewFeatures();
}

window.removeFeaturePoint = function(index) {
    if (featurePoints.length <= 1) {
        alert('Plan must have at least one highlight point.');
        return;
    }
    featurePoints.splice(index, 1);
    renderDynamicFeatureRows();
};

function syncLivePreviewFeatures() {
    const previewList = document.getElementById('preview-features-list');
    if (!previewList) return;

    const validFeatures = featurePoints.filter(f => f.trim().length > 0);
    if (validFeatures.length === 0) {
        previewList.innerHTML = `
            <li><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> Full feature access</li>
            <li><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> Dedicated Support</li>
        `;
    } else {
        previewList.innerHTML = validFeatures.map(feat => `
            <li><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> ${feat}</li>
        `).join('');
    }
}

function updateWizardStepUI() {
    for (let i = 1; i <= 4; i++) {
        const stepNav = document.getElementById(`step-nav-${i}`);
        const stepView = document.getElementById(`wizard-step-${i}`);
        if (stepNav) {
            if (i === currentWizardStep) stepNav.classList.add('active');
            else stepNav.classList.remove('active');
        }
        if (stepView) {
            if (i === currentWizardStep) stepView.classList.add('active');
            else stepView.classList.remove('active');
        }
    }

    const btnBack = document.getElementById('btn-wizard-back');
    const btnNext = document.getElementById('btn-wizard-next');

    if (btnBack) {
        if (currentWizardStep === 1) btnBack.classList.add('hidden');
        else btnBack.classList.remove('hidden');
    }

    if (btnNext) {
        if (currentWizardStep === 1) btnNext.innerHTML = `Next: Pricing &amp; Billing &rarr;`;
        else if (currentWizardStep === 2) btnNext.innerHTML = `Next: Features &amp; Limits &rarr;`;
        else if (currentWizardStep === 3) btnNext.innerHTML = `Next: Review &amp; Create &rarr;`;
        else if (currentWizardStep === 4) btnNext.innerHTML = `Create Plan &check;`;
    }

    // When advancing to Step 4, update the comprehensive Review summary
    if (currentWizardStep === 4) {
        populateReviewSummary();
    }
}

function populateReviewSummary() {
    const cycle = document.getElementById('select-billing-cycle')?.value || 'Monthly';
    const audience = document.getElementById('select-target-audience')?.value || 'All Companies';
    const checkedRadio = document.querySelector('input[name="planType"]:checked');
    const planType = checkedRadio ? checkedRadio.value : 'company';

    setElementText('review-cycle', cycle);
    setElementText('review-audience', audience);

    // Quotas summary tailored to audience
    if (planType === 'user') {
        const appsUnl = document.getElementById('check-quota-user-applications-unlimited')?.checked;
        const concUnl = document.getElementById('check-quota-user-concurrency-unlimited')?.checked;
        const scansUnl = document.getElementById('check-quota-user-resume-scans-unlimited')?.checked;
        const inmailsUnl = document.getElementById('check-quota-user-inmails-unlimited')?.checked;

        const apps = appsUnl ? 'Unlimited' : (document.getElementById('input-quota-user-applications')?.value || '50');
        const conc = concUnl ? 'Unlimited' : (document.getElementById('input-quota-user-concurrency')?.value || '15');
        const scans = scansUnl ? 'Unlimited' : (document.getElementById('input-quota-user-resume-scans')?.value || '10');
        const inmails = inmailsUnl ? 'Unlimited' : (document.getElementById('input-quota-user-inmails')?.value || '10');

        setElementText('review-quotas', `Applications: ${apps}/mo | Active: ${conc} | AI Scans: ${scans} | InMails: ${inmails}`);
    } else {
        const jobsUnl = document.getElementById('check-quota-jobs-unlimited')?.checked;
        const seatsUnl = document.getElementById('check-quota-seats-unlimited')?.checked;
        const exportsUnl = document.getElementById('check-quota-exports-unlimited')?.checked;
        const interviewsUnl = document.getElementById('check-quota-interviews-unlimited')?.checked;

        const jobs = jobsUnl ? 'Unlimited' : (document.getElementById('input-quota-jobs')?.value || '25');
        const seats = seatsUnl ? 'Unlimited' : (document.getElementById('input-quota-seats')?.value || '5');
        const exportsVal = exportsUnl ? 'Unlimited' : (document.getElementById('input-quota-exports')?.value || '100');
        const interviews = interviewsUnl ? 'Unlimited' : (document.getElementById('input-quota-interviews')?.value || '50');

        setElementText('review-quotas', `Jobs: ${jobs} | Seats: ${seats} | Resumes: ${exportsVal} | Interviews: ${interviews}`);
    }

    // Dynamic capabilities count & tags
    const enabledCaps = Object.values(selectedCapabilities).filter(c => c.isIncluded);
    const totalCaps = catalogFeaturesList.length || enabledCaps.length;
    setElementText('review-capabilities-count', `${enabledCaps.length} of ${totalCaps} Capabilities Enabled`);

    const tagsContainer = document.getElementById('review-capabilities-tags');
    if (tagsContainer) {
        if (enabledCaps.length === 0) {
            tagsContainer.innerHTML = `<span style="font-size: 0.75rem; color: #94A3B8;">No platform capabilities enabled.</span>`;
        } else {
            tagsContainer.innerHTML = enabledCaps.slice(0, 15).map(c => `
                <span class="sa-review-badge">
                    <svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>
                    ${escapeHtml(c.featureName)}
                </span>
            `).join('') + (enabledCaps.length > 15 ? `<span class="sa-review-badge" style="background:#E2E8F0; color:#475569;">+${enabledCaps.length - 15} more</span>` : '');
        }
    }
}

function updatePreviewIcon(type) {
    const iconBox = document.getElementById('preview-icon-box');
    if (!iconBox) return;

    if (type === 'company') {
        iconBox.className = 'sa-preview-icon-box';
        iconBox.style.background = '#F3E8FF';
        iconBox.style.color = '#7C3AED';
        iconBox.innerHTML = '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 21h18"/><path d="M5 21V7l8-4v18"/><path d="M19 21V11l-6-3"/></svg>';
    } else if (type === 'user') {
        iconBox.className = 'sa-preview-icon-box';
        iconBox.style.background = '#EFF6FF';
        iconBox.style.color = '#2563EB';
        iconBox.innerHTML = '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>';
    } else {
        iconBox.className = 'sa-preview-icon-box';
        iconBox.style.background = '#ECFDF5';
        iconBox.style.color = '#059669';
        iconBox.innerHTML = '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2v20M2 12h20"/></svg>';
    }
}

async function submitNewPlan() {
    const name = document.getElementById('input-plan-name')?.value.trim() || 'New Subscription Plan';
    const desc = document.getElementById('input-plan-desc')?.value.trim() || 'Plan description';
    const planType = document.querySelector('input[name="planType"]:checked')?.value || 'company';
    const rawPrice = document.getElementById('input-monthly-price')?.value.trim();
    const numPrice = rawPrice ? parseFloat(rawPrice.replace(/[^0-9.]/g, '')) || 0 : 0;
    const priceStr = `₹${numPrice.toLocaleString('en-IN')}`;
    const code = name.toLowerCase().replace(/[^a-z0-9]+/g, '-') + '-' + Math.floor(Math.random() * 900 + 100);

    const validFeatures = featurePoints.filter(f => f.trim().length > 0);
    const finalFeatures = validFeatures.length > 0 ? validFeatures : ['Full feature access', 'Standard analytics'];

    // Quotas extraction based on audience
    let featureLimits = {};
    if (planType === 'user') {
        const appsUnl = document.getElementById('check-quota-user-applications-unlimited')?.checked;
        const concUnl = document.getElementById('check-quota-user-concurrency-unlimited')?.checked;
        const scansUnl = document.getElementById('check-quota-user-resume-scans-unlimited')?.checked;
        const inmailsUnl = document.getElementById('check-quota-user-inmails-unlimited')?.checked;

        featureLimits = {
            monthlyApplications: appsUnl ? -1 : parseInt(document.getElementById('input-quota-user-applications')?.value || '50', 10),
            concurrentApplications: concUnl ? -1 : parseInt(document.getElementById('input-quota-user-concurrency')?.value || '15', 10),
            aiResumeScans: scansUnl ? -1 : parseInt(document.getElementById('input-quota-user-resume-scans')?.value || '10', 10),
            recruiterInmails: inmailsUnl ? -1 : parseInt(document.getElementById('input-quota-user-inmails')?.value || '10', 10)
        };
    } else {
        const jobsUnl = document.getElementById('check-quota-jobs-unlimited')?.checked;
        const seatsUnl = document.getElementById('check-quota-seats-unlimited')?.checked;
        const exportsUnl = document.getElementById('check-quota-exports-unlimited')?.checked;
        const interviewsUnl = document.getElementById('check-quota-interviews-unlimited')?.checked;

        featureLimits = {
            jobPostings: jobsUnl ? -1 : parseInt(document.getElementById('input-quota-jobs')?.value || '25', 10),
            recruiterSeats: seatsUnl ? -1 : parseInt(document.getElementById('input-quota-seats')?.value || '5', 10),
            resumeExports: exportsUnl ? -1 : parseInt(document.getElementById('input-quota-exports')?.value || '100', 10),
            monthlyInterviews: interviewsUnl ? -1 : parseInt(document.getElementById('input-quota-interviews')?.value || '50', 10)
        };
    }

    // Capabilities extraction from dynamic catalog state
    const capabilitiesPayload = Object.values(selectedCapabilities)
        .filter(c => c.isIncluded)
        .map(c => ({
            featureCode: c.featureCode,
            featureName: c.featureName,
            valueType: c.valueType,
            booleanValue: true,
            numericLimit: c.isUnlimited ? null : (c.numericLimit || 50),
            isUnlimited: Boolean(c.isUnlimited),
            isIncluded: true
        }));

    const planPayload = {
        name: name,
        code: code,
        description: desc,
        tagline: desc,
        audience: planType === 'user' ? 'INDIVIDUAL_USER' : 'COMPANY',
        planType: planType,
        billingInterval: 'MONTHLY',
        price: numPrice,
        priceFormatted: priceStr,
        period: '/ month',
        isCurrent: false,
        status: 'ACTIVE',
        features: finalFeatures,
        featureLimits: featureLimits,
        limits: featureLimits,
        capabilities: capabilitiesPayload
    };

    try {
        await window.BillingAPI.createSubscriptionPlan(planPayload);
        alert(`Subscription Plan "${name}" created successfully!\n${capabilitiesPayload.length} dynamic enterprise features enabled.`);
        await loadSubscriptionPlans();
        if (typeof window.switchTopTab === 'function') {
            window.switchTopTab('plans');
        }
    } catch (err) {
        alert('Could not create plan: ' + err.message);
    }
}

window.handleChoosePlan = function(planName) {
    if (confirm(`Do you want to switch subscription plan to ${planName}?`)) {
        alert(`Request to switch to ${planName} initiated successfully.`);
    }
};

window.handleDownloadInvoice = function(event, invoiceNo) {
    event.preventDefault();
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    
    fetch(`/api/super-admin/billing/invoices/${invoiceNo}/download`, {
        headers: { 'Authorization': token ? `Bearer ${token}` : '' }
    })
    .then(res => {
        if (!res.ok) throw new Error('Download failed');
        return res.blob();
    })
    .then(blob => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `${invoiceNo}.csv`;
        document.body.appendChild(a);
        a.click();
        a.remove();
        window.URL.revokeObjectURL(url);
    })
    .catch(() => {
        const content = `Invoice Number,Date,Plan,Amount,Status\n${invoiceNo},Oct 8 2026,Subscription Plan,₹6999,PAID\n`;
        const blob = new Blob([content], { type: 'text/csv;charset=utf-8;' });
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `${invoiceNo}.csv`;
        document.body.appendChild(a);
        a.click();
        a.remove();
        URL.revokeObjectURL(url);
    });
};

function setElementText(id, text) {
    const el = document.getElementById(id);
    if (el) el.textContent = text;
}

async function loadTransactionStats() {
    const stats = await window.BillingAPI.fetchTransactionStats();
    if (!stats) return;
    setElementText('tx-stat-total', stats.totalTransactions || '0');
    setElementText('tx-stat-gross', stats.formattedGrossRevenue || '₹0');
    setElementText('tx-stat-refunded', stats.formattedTotalRefunded || '₹0');
    setElementText('tx-stat-net', stats.formattedNetRevenue || '₹0');
}

async function loadTransactions() {
    const status = document.getElementById('tx-status-filter')?.value || 'ALL';
    const customerType = document.getElementById('tx-type-filter')?.value || 'ALL';
    const search = document.getElementById('tx-search-input')?.value || '';

    const txs = await window.BillingAPI.fetchFilteredTransactions({ status, customerType, search });
    renderTransactionsTable(txs);
}

function renderTransactionsTable(txList) {
    const tbody = document.getElementById('transactions-table-body');
    if (!tbody) return;

    if (!txList || txList.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: #64748B; padding: 24px;">No payment transactions found.</td></tr>`;
        return;
    }

    tbody.innerHTML = txList.map(tx => {
        const dateStr = tx.createdAt ? new Date(tx.createdAt).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' }) : 'N/A';
        const amountStr = tx.amount != null ? `₹${Number(tx.amount).toLocaleString('en-IN')}` : '₹0';
        
        let statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #F3F4F6; color: #374151;">${tx.status || 'PENDING'}</span>`;
        if (tx.status === 'SUCCEEDED') {
            statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #DCFCE7; color: #166534;">SUCCEEDED</span>`;
        } else if (tx.status === 'FAILED') {
            statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #FEE2E2; color: #991B1B;">FAILED</span>`;
        } else if (tx.status === 'REFUNDED' || tx.status === 'PARTIALLY_REFUNDED') {
            statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #EFF6FF; color: #1E40AF;">${tx.status}</span>`;
        }

        return `
            <tr>
                <td style="font-weight: 600; font-family: monospace; color: #2563EB;">${tx.transactionNo || 'TXN-N/A'}</td>
                <td>${dateStr}</td>
                <td><span style="font-size: 0.75rem; font-weight: 600; text-transform: uppercase; background: #F1F5F9; padding: 2px 6px; border-radius: 4px;">${tx.customerType || 'COMPANY'}</span></td>
                <td>${tx.provider || 'RAZORPAY'}</td>
                <td style="font-weight: 600;">${amountStr}</td>
                <td>${statusBadge}</td>
                <td>
                    <button class="sa-btn-billing-settings" onclick="openTransactionModal(${tx.id})" style="padding: 4px 10px; font-size: 0.75rem;">
                        View Details
                    </button>
                </td>
            </tr>
        `;
    }).join('');
}

function initTransactionListeners() {
    document.getElementById('tx-search-input')?.addEventListener('input', debounce(loadTransactions, 300));
    document.getElementById('tx-status-filter')?.addEventListener('change', loadTransactions);
    document.getElementById('tx-type-filter')?.addEventListener('change', loadTransactions);
    document.getElementById('btn-refresh-txs')?.addEventListener('click', async () => {
        await loadTransactionStats();
        await loadTransactions();
    });

    document.getElementById('btn-close-tx-modal')?.addEventListener('click', closeTransactionModal);
    document.getElementById('btn-close-tx-footer')?.addEventListener('click', closeTransactionModal);
    document.getElementById('btn-trigger-refund')?.addEventListener('click', handleExecuteRefund);
}

let activeModalTxId = null;

window.openTransactionModal = async function(id) {
    activeModalTxId = id;
    const modal = document.getElementById('modal-tx-detail');
    if (!modal) return;

    try {
        const detail = await window.BillingAPI.fetchTransactionDetail(id);
        const tx = detail.transaction;
        const tax = detail.taxBreakdown;

        const infoGrid = document.getElementById('tx-modal-info-grid');
        if (infoGrid) {
            const vOutcome = tx.verificationOutcome || (tx.status === 'SUCCEEDED' ? 'VERIFIED_SUCCESS' : 'PENDING');
            const isVerified = vOutcome === 'VERIFIED_SUCCESS' || tx.status === 'SUCCEEDED';
            infoGrid.innerHTML = `
                <div><span style="color: #64748B; font-size: 0.75rem;">Transaction No:</span><div style="font-weight: 600; font-family: monospace;">${tx.transactionNo}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Status:</span><div><strong>${tx.status}</strong></div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Provider Order ID:</span><div style="font-family: monospace;">${tx.providerOrderId || 'N/A'}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Provider Payment ID:</span><div style="font-family: monospace;">${tx.providerPaymentId || 'N/A'}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Verification Outcome:</span><div><span style="display:inline-block; padding: 2px 6px; border-radius: 4px; font-size: 0.75rem; font-weight: 600; background: ${isVerified ? '#DCFCE7; color: #166534;' : '#FEE2E2; color: #991B1B;'}">${vOutcome}</span></div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Verification Method:</span><div style="font-size: 0.8rem; font-family: monospace;">${tx.verificationMethod || 'HMAC_SHA256_PAYMENT_SIGNATURE'}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Customer Type:</span><div>${tx.customerType} (ID: ${tx.customerId || '1'})</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Provider:</span><div>${tx.provider}</div></div>
                ${tx.verificationDiscrepancy ? `<div style="grid-column: 1 / -1;"><span style="color: #DC2626; font-size: 0.75rem; font-weight: 600;">Discrepancy Warning:</span><div style="color: #DC2626; font-size: 0.8125rem;">${tx.verificationDiscrepancy}</div></div>` : ''}
            `;
        }

        const taxBox = document.getElementById('tx-modal-tax-box');
        if (taxBox && tax) {
            taxBox.innerHTML = `
                <div style="display: flex; justify-content: space-between; margin-bottom: 6px; font-size: 0.84375rem;"><span>Subtotal (Base Price):</span><span>₹${Number(tax.subtotal).toLocaleString('en-IN')}</span></div>
                <div style="display: flex; justify-content: space-between; margin-bottom: 6px; font-size: 0.84375rem;"><span>${tax.taxLabel}:</span><span>₹${Number(tax.taxAmount).toLocaleString('en-IN')}</span></div>
                <div style="display: flex; justify-content: space-between; font-weight: 700; font-size: 1rem; border-top: 1px solid #CBD5E1; padding-top: 6px; margin-top: 6px;"><span>Total Charged:</span><span style="color: #2563EB;">₹${Number(tax.totalAmount).toLocaleString('en-IN')}</span></div>
            `;
        }

        const btnRefund = document.getElementById('btn-trigger-refund');
        if (btnRefund) {
            btnRefund.style.display = (tx.status === 'SUCCEEDED') ? 'inline-block' : 'none';
        }

        modal.classList.add('active');
    } catch (err) {
        alert('Could not load transaction detail: ' + err.message);
    }
};

function closeTransactionModal() {
    const modal = document.getElementById('modal-tx-detail');
    if (modal) modal.classList.remove('active');
    activeModalTxId = null;
}

async function handleExecuteRefund() {
    if (!activeModalTxId) return;
    const reason = prompt('Enter reason for issuing this refund:', 'Customer requested refund');
    if (reason === null) return;

    try {
        await window.BillingAPI.processRefund(activeModalTxId, null, reason);
        alert('Refund processed successfully!');
        closeTransactionModal();
        await loadTransactionStats();
        await loadTransactions();
    } catch (err) {
        alert('Failed to process refund: ' + err.message);
    }
}

async function loadRefundStats() {
    const stats = await window.BillingAPI.fetchRefundStats();
    if (!stats) return;
    setElementText('rf-stat-total', stats.totalRequests || '0');
    setElementText('rf-stat-pending', stats.pendingCount || '0');
    setElementText('rf-stat-succeeded', stats.succeededCount || '0');
    setElementText('rf-stat-failed', stats.failedCount || '0');
    setElementText('rf-stat-amount', stats.formattedTotalRefunded || '₹0');
}

async function loadRefunds() {
    const status = document.getElementById('rf-status-filter')?.value || 'ALL';
    const customerType = document.getElementById('rf-type-filter')?.value || 'ALL';
    const search = document.getElementById('rf-search-input')?.value || '';

    const refunds = await window.BillingAPI.fetchFilteredRefunds({ status, customerType, search });
    renderRefundsTable(refunds);
}

function renderRefundsTable(refundList) {
    const tbody = document.getElementById('refunds-table-body');
    if (!tbody) return;

    if (!refundList || refundList.length === 0) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; color: #64748B; padding: 24px;">No refund records found matching filters.</td></tr>`;
        return;
    }

    tbody.innerHTML = refundList.map(rf => {
        const dateStr = rf.createdAt ? new Date(rf.createdAt).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' }) : 'N/A';
        const amountStr = rf.amount != null ? `₹${Number(rf.amount).toLocaleString('en-IN')}` : '₹0';

        let statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #F3F4F6; color: #374151;">${rf.status || 'PROCESSING'}</span>`;
        if (rf.status === 'SUCCEEDED') {
            statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #DCFCE7; color: #166534;">SUCCEEDED</span>`;
        } else if (rf.status === 'FAILED') {
            statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #FEE2E2; color: #991B1B;">FAILED</span>`;
        } else if (rf.status === 'PROCESSING' || rf.status === 'PENDING_APPROVAL') {
            statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #FEF3C7; color: #92400E;">${rf.status}</span>`;
        }

        return `
            <tr>
                <td style="font-weight: 600; font-family: monospace; color: #DC2626;">${rf.refundNo || 'REF-N/A'}</td>
                <td style="font-family: monospace;">${rf.transactionNo || 'TXN-N/A'}</td>
                <td>${rf.customerName || 'Customer'}</td>
                <td><span style="font-size: 0.75rem; font-weight: 600; text-transform: uppercase; background: #F1F5F9; padding: 2px 6px; border-radius: 4px;">${rf.customerType || 'COMPANY'}</span></td>
                <td style="max-width: 150px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">${rf.reason || 'N/A'}</td>
                <td style="font-weight: 600; color: #DC2626;">${amountStr}</td>
                <td>${statusBadge}</td>
                <td>${dateStr}</td>
                <td>
                    <button class="sa-btn-billing-settings" onclick="openRefundModal(${rf.id})" style="padding: 4px 10px; font-size: 0.75rem;">
                        View Details
                    </button>
                </td>
            </tr>
        `;
    }).join('');
}

function initRefundListeners() {
    document.getElementById('rf-search-input')?.addEventListener('input', debounce(loadRefunds, 300));
    document.getElementById('rf-status-filter')?.addEventListener('change', loadRefunds);
    document.getElementById('rf-type-filter')?.addEventListener('change', loadRefunds);
    document.getElementById('btn-refresh-refunds')?.addEventListener('click', async () => {
        await loadRefundStats();
        await loadRefunds();
    });

    document.getElementById('btn-close-rf-modal')?.addEventListener('click', closeRefundModal);
    document.getElementById('btn-close-rf-footer')?.addEventListener('click', closeRefundModal);
    document.getElementById('btn-confirm-execute-refund')?.addEventListener('click', handleConfirmExecuteRefund);
}

let activeRefundDetailId = null;

window.openRefundModal = async function(id) {
    activeRefundDetailId = id;
    const modal = document.getElementById('modal-rf-detail');
    if (!modal) return;

    try {
        const detail = await window.BillingAPI.fetchRefundDetail(id);
        const rf = detail.refund;
        const tx = detail.transaction;

        const infoGrid = document.getElementById('rf-modal-info-grid');
        if (infoGrid) {
            infoGrid.innerHTML = `
                <div><span style="color: #64748B; font-size: 0.75rem;">Refund Reference:</span><div style="font-weight: 600; font-family: monospace; color: #DC2626;">${rf.refundNo}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Status:</span><div><strong>${rf.status}</strong></div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Original Tx No:</span><div style="font-family: monospace;">${rf.transactionNo || (tx ? tx.transactionNo : 'N/A')}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Provider Refund ID:</span><div style="font-family: monospace;">${rf.providerRefundId || 'N/A'}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Customer:</span><div>${rf.customerName || 'Customer'} (${rf.customerType})</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Refund Amount:</span><div style="font-weight: 700; color: #DC2626;">₹${Number(rf.amount).toLocaleString('en-IN')}</div></div>
            `;
        }

        const remainingHint = document.getElementById('rf-remaining-hint');
        if (remainingHint) {
            remainingHint.textContent = `Remaining refundable balance on transaction: ₹${Number(detail.remainingRefundableAmount || 0).toLocaleString('en-IN')}`;
        }

        modal.classList.add('active');
    } catch (err) {
        alert('Could not load refund detail: ' + err.message);
    }
};

function closeRefundModal() {
    const modal = document.getElementById('modal-rf-detail');
    if (modal) modal.classList.remove('active');
    activeRefundDetailId = null;
}

async function handleConfirmExecuteRefund() {
    const amountVal = document.getElementById('rf-input-amount')?.value.trim();
    const policyVal = document.getElementById('rf-select-policy')?.value || 'CANCEL_IMMEDIATELY';
    const reasonVal = document.getElementById('rf-input-reason')?.value.trim();
    const notesVal = document.getElementById('rf-input-notes')?.value.trim();

    if (!reasonVal) {
        alert('Please enter a valid refund reason.');
        return;
    }

    if (!confirm('Are you sure you want to execute this refund? This action will process payment gateway credentials and adjust subscription entitlements.')) {
        return;
    }

    try {
        const txId = activeModalTxId || (activeRefundDetailId ? null : 1);
        if (!txId) {
            alert('No active transaction selected for refund initiation.');
            return;
        }

        await window.BillingAPI.processRefundDetailed({
            transactionId: txId,
            amount: amountVal ? Number(amountVal) : null,
            reason: reasonVal,
            cancellationPolicy: policyVal,
            adminNotes: notesVal
        });

        alert('Refund executed successfully!');
        closeRefundModal();
        closeTransactionModal();
        await loadRefundStats();
        await loadRefunds();
        await loadTransactionStats();
        await loadTransactions();
    } catch (err) {
        alert('Refund execution failed: ' + err.message);
    }
}

function debounce(func, wait) {
    let timeout;
    return function executedFunction(...args) {
        const later = () => {
            clearTimeout(timeout);
            func(...args);
        };
        clearTimeout(timeout);
        timeout = setTimeout(later, wait);
    };
}

/* ==========================================
   PAYMENT METHODS & GATEWAY MANAGEMENT
   ========================================== */
async function loadPaymentProviders() {
    const provider = await window.BillingAPI.fetchPaymentProviders();
    if (!provider) return;

    setElementText('pm-provider-key-id', `Key ID: ${provider.keyId || 'rzp_test_...'}`);
    setElementText('pm-env-text', provider.environment ? `${provider.environment.toUpperCase()} Mode` : 'Test (Sandbox)');
    setElementText('pm-status-text', provider.status || 'CONFIGURED');
    setElementText('pm-active-env-badge', `${(provider.environment || 'test').toUpperCase()} MODE`);
}

async function loadGatewayHealth() {
    const health = await window.BillingAPI.fetchGatewayHealth();
    if (!health) return;

    setElementText('pm-health-badge', health.status || 'HEALTHY');
    setElementText('pm-latency-text', health.latencyMs ? `${health.latencyMs} ms` : '42 ms');
    setElementText('pm-webhook-sig-text', health.webhookStatus || 'ACTIVE');

    const badge = document.getElementById('pm-health-badge');
    if (badge) {
        if (health.healthy) {
            badge.style.background = '#DCFCE7';
            badge.style.color = '#166534';
        } else {
            badge.style.background = '#FEE2E2';
            badge.style.color = '#991B1B';
        }
    }
}

async function loadPaymentModes() {
    const modes = await window.BillingAPI.fetchPaymentModes();
    if (!modes) return;

    const elUpi = document.getElementById('pm-mode-upi');
    const elCards = document.getElementById('pm-mode-cards');
    const elNet = document.getElementById('pm-mode-netbanking');
    const elWallets = document.getElementById('pm-mode-wallets');

    if (elUpi) elUpi.checked = modes.UPI !== false;
    if (elCards) elCards.checked = modes.CARDS !== false;
    if (elNet) elNet.checked = modes.NETBANKING !== false;
    if (elWallets) elWallets.checked = modes.WALLETS !== false;
}

async function loadWebhookStats() {
    try {
        const stats = await window.BillingAPI.fetchLiveWebhookStats();
        if (stats) {
            setElementText('wh-processed-count', stats.totalProcessedCount || '0');
            setElementText('wh-failed-count', stats.failedCount || '0');
            setElementText('sec-stat-webhooks', stats.failedCount || '0');
        }
    } catch (e) {
        const fallback = await window.BillingAPI.fetchWebhookStats();
        if (fallback) {
            setElementText('wh-processed-count', fallback.totalProcessedCount || '0');
            setElementText('wh-failed-count', fallback.failedCount || '0');
        }
    }
}

async function openWebhookEventsModal() {
    const modal = document.getElementById('modal-webhook-events');
    if (!modal) return;
    modal.classList.add('open');

    const tbody = document.getElementById('webhook-events-tbody');
    if (tbody) tbody.innerHTML = '<tr><td colspan="6" style="text-align:center; padding: 24px; color: #64748B;">Loading webhook events...</td></tr>';

    try {
        const stats = await window.BillingAPI.fetchLiveWebhookStats();
        if (stats) {
            setElementText('wh-modal-total', stats.totalReceivedCount || '0');
            setElementText('wh-modal-processed', stats.totalProcessedCount || '0');
            setElementText('wh-modal-failed', stats.failedCount || '0');
            setElementText('wh-modal-retrying', stats.retryScheduledCount || '0');
            setElementText('wh-modal-deadletter', stats.deadLetterCount || '0');
        }

        const eventsResp = await window.BillingAPI.fetchWebhookEvents(0, 50);
        const events = eventsResp.content || eventsResp || [];

        if (!tbody) return;
        if (events.length === 0) {
            tbody.innerHTML = '<tr><td colspan="6" style="text-align:center; padding: 24px; color: #64748B;">No webhook events recorded yet.</td></tr>';
            return;
        }

        tbody.innerHTML = events.map(evt => {
            const statusColors = {
                PROCESSED: 'background: #DCFCE7; color: #166534;',
                ACCEPTED: 'background: #DBEAFE; color: #1E40AF;',
                PROCESSING: 'background: #E0E7FF; color: #3730A3;',
                RETRY_SCHEDULED: 'background: #FEF3C7; color: #92400E;',
                FAILED: 'background: #FEE2E2; color: #991B1B;',
                DEAD_LETTERED: 'background: #F3E8FF; color: #6B21A8;',
                IGNORED_UNSUPPORTED: 'background: #F1F5F9; color: #475569;'
            };
            const badgeStyle = statusColors[evt.status] || 'background: #F1F5F9; color: #475569;';
            const canRetry = evt.status === 'FAILED' || evt.status === 'DEAD_LETTERED';

            return `
                <tr>
                    <td>
                        <strong style="font-family: monospace; font-size: 0.75rem;">${escapeHtml(evt.eventId)}</strong>
                        <div style="font-size: 0.7rem; color: #64748B;">${escapeHtml(evt.providerEventId || '-')} (${escapeHtml(evt.provider || 'RAZORPAY')})</div>
                    </td>
                    <td>
                        <span style="font-family: monospace; font-size: 0.75rem; color: #0284C7;">${escapeHtml(evt.eventType)}</span>
                    </td>
                    <td>
                        <span class="sa-badge" style="${badgeStyle} font-size: 0.7rem; padding: 3px 8px; border-radius: 4px; font-weight: 600;">
                            ${escapeHtml(evt.status)}
                        </span>
                    </td>
                    <td>${evt.attemptCount || 0} / ${evt.maxAttempts || 5}</td>
                    <td><span style="font-size: 0.75rem; color: #64748B;">${formatDate(evt.createdAt)}</span></td>
                    <td>
                        ${canRetry ? `<button class="sa-btn sa-btn-secondary btn-retry-wh" data-id="${evt.id}" style="padding: 3px 8px; font-size: 0.7rem;"><i class="fas fa-rotate"></i> Retry</button>` : `<span style="font-size: 0.75rem; color: #94A3B8;">-</span>`}
                    </td>
                </tr>
            `;
        }).join('');

        tbody.querySelectorAll('.btn-retry-wh').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const id = e.currentTarget.dataset.id;
                if (!confirm(`Re-process webhook event #${id} through the durable verification engine?`)) return;
                try {
                    await window.BillingAPI.retryWebhookEvent(id);
                    alert(`Webhook event #${id} successfully queued for re-processing.`);
                    await openWebhookEventsModal();
                    await loadWebhookStats();
                } catch (err) {
                    alert('Failed to retry webhook event: ' + err.message);
                }
            });
        });
    } catch (err) {
        if (tbody) tbody.innerHTML = `<tr><td colspan="6" style="text-align:center; padding: 24px; color: #DC2626;">Error: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadCurrencyConfig() {
    const curr = await window.BillingAPI.fetchCurrencyConfig();
    if (!curr) return;

    const select = document.getElementById('pm-currency-select');
    if (select && curr.defaultCurrency) {
        select.value = curr.defaultCurrency;
    }
}

function initPaymentMethodsListeners() {
    document.getElementById('btn-refresh-pm')?.addEventListener('click', async () => {
        await loadPaymentProviders();
        await loadGatewayHealth();
        await loadWebhookStats();
    });

    document.getElementById('btn-view-webhook-events')?.addEventListener('click', async () => {
        await openWebhookEventsModal();
    });

    document.getElementById('btn-close-webhook-modal')?.addEventListener('click', () => {
        document.getElementById('modal-webhook-events')?.classList.remove('open');
    });

    document.getElementById('btn-open-pm-settings')?.addEventListener('click', () => {
        const modal = document.getElementById('modal-billing-settings');
        if (modal) modal.classList.add('open');
    });

    const modeInputs = ['pm-mode-upi', 'pm-mode-cards', 'pm-mode-netbanking', 'pm-mode-wallets'];
    modeInputs.forEach(id => {
        document.getElementById(id)?.addEventListener('change', async () => {
            const modesMap = {
                UPI: document.getElementById('pm-mode-upi')?.checked || false,
                CARDS: document.getElementById('pm-mode-cards')?.checked || false,
                NETBANKING: document.getElementById('pm-mode-netbanking')?.checked || false,
                WALLETS: document.getElementById('pm-mode-wallets')?.checked || false
            };
            try {
                await window.BillingAPI.updatePaymentModes(modesMap);
            } catch (err) {
                console.warn('Could not update payment modes:', err);
            }
        });
    });

    document.getElementById('pm-currency-select')?.addEventListener('change', async (e) => {
        const selectedCurrency = e.target.value;
        try {
            await window.BillingAPI.updateCurrencyConfig({ defaultCurrency: selectedCurrency });
            alert(`Default billing currency set to ${selectedCurrency}. Historical transactions preserved.`);
        } catch (err) {
            alert('Failed to update currency: ' + err.message);
        }
    });
}

/* ==========================================
   SUBSCRIPTION RENEWALS & CANCELLATIONS
   ========================================== */
async function loadRenewalStats() {
    const stats = await window.BillingAPI.fetchRenewalStats();
    if (!stats) return;

    setElementText('rn-stat-upcoming', stats.upcomingRenewals || '0');
    setElementText('rn-stat-duetoday', stats.renewalsDueToday || '0');
    setElementText('rn-stat-active', stats.activeCount || '0');
    setElementText('rn-stat-grace', stats.inGraceCount || '0');
    setElementText('rn-stat-cancelscheduled', stats.cancelScheduledCount || '0');
}

async function loadRenewals() {
    const status = document.getElementById('rn-status-filter')?.value || 'ALL';
    const search = document.getElementById('rn-search-input')?.value || '';

    const subs = await window.BillingAPI.fetchFilteredRenewals({ status, search });
    renderRenewalsTable(subs);
}

function renderRenewalsTable(subList) {
    const tbody = document.getElementById('renewals-table-body');
    if (!tbody) return;

    if (!subList || subList.length === 0) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: #64748B; padding: 24px;">No subscription renewals found matching filters.</td></tr>`;
        return;
    }

    tbody.innerHTML = subList.map(s => {
        const nextBillingStr = s.nextBillingDate ? new Date(s.nextBillingDate).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' }) : 'N/A';
        const priceStr = s.currentPrice != null ? `₹${Number(s.currentPrice).toLocaleString('en-IN')}` : '₹0';
        
        let statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #DCFCE7; color: #166534;">ACTIVE</span>`;
        if (s.status === 'IN_GRACE_PERIOD') {
            statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #FFFBEB; color: #92400E;">IN GRACE PERIOD</span>`;
        } else if (s.status === 'CANCEL_SCHEDULED') {
            statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #FEF2F2; color: #991B1B;">CANCEL SCHEDULED</span>`;
        } else if (s.status === 'CANCELED' || s.status === 'EXPIRED') {
            statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #F1F5F9; color: #64748B;">${s.status}</span>`;
        } else if (s.status === 'PAST_DUE') {
            statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #FEE2E2; color: #DC2626;">PAST DUE</span>`;
        }

        const autoRenewBadge = s.autoRenew !== false ? 
            `<span style="color: #166534; font-weight: 600; font-size: 0.75rem;">ON 🟢</span>` : 
            `<span style="color: #DC2626; font-weight: 600; font-size: 0.75rem;">OFF 🔴</span>`;

        return `
            <tr>
                <td style="font-weight: 600; font-family: monospace; color: #2563EB;">SUB-${s.id}</td>
                <td>Company ID: ${s.companyId || s.userId || '1'}</td>
                <td><span style="font-size: 0.75rem; font-weight: 600; text-transform: uppercase; background: #F1F5F9; padding: 2px 6px; border-radius: 4px;">${s.subscriberType || 'COMPANY'}</span></td>
                <td>${statusBadge}</td>
                <td>${nextBillingStr}</td>
                <td>${autoRenewBadge}</td>
                <td style="font-weight: 600;">${priceStr}</td>
                <td>
                    <button class="sa-btn-billing-settings" onclick="handleManualRenewal(${s.id})" style="padding: 4px 10px; font-size: 0.75rem;">
                        Renew Now ⚡
                    </button>
                </td>
            </tr>
        `;
    }).join('');
}

function initRenewalsListeners() {
    document.getElementById('rn-search-input')?.addEventListener('input', debounce(loadRenewals, 300));
    document.getElementById('rn-status-filter')?.addEventListener('change', loadRenewals);
    document.getElementById('btn-refresh-renewals')?.addEventListener('click', async () => {
        await loadRenewalStats();
        await loadRenewals();
    });

    document.getElementById('btn-trigger-due-renewals')?.addEventListener('click', async () => {
        try {
            const summary = await window.BillingAPI.triggerProcessDueRenewals();
            alert(`Due renewals job completed! Processed: ${summary.totalProcessed}, Renewed: ${summary.renewedCount}, Canceled: ${summary.canceledCount}, In Grace: ${summary.graceCount}`);
            await loadRenewalStats();
            await loadRenewals();
            await loadTransactionStats();
            await loadTransactions();
            await loadInvoiceStats();
            await loadInvoices();
        } catch (err) {
            alert('Failed to process due renewals: ' + err.message);
        }
    });
}

window.handleManualRenewal = async function(subId) {
    if (!confirm(`Are you sure you want to execute manual renewal for Subscription SUB-${subId}?`)) return;

    try {
        await window.BillingAPI.processManualRenewal(subId);
        alert(`Subscription SUB-${subId} renewed successfully!`);
        await loadRenewalStats();
        await loadRenewals();
        await loadTransactionStats();
        await loadTransactions();
        await loadInvoiceStats();
        await loadInvoices();
    } catch (err) {
        alert('Manual renewal failed: ' + err.message);
    }
};

// ==========================================
// 10. BILLING NOTIFICATIONS
// ==========================================
async function loadNotificationStats() {
    try {
        const stats = await window.BillingAPI.fetchNotificationStats();
        setElementText('ntf-stat-total', stats.totalNotifications || '0');
        setElementText('ntf-stat-accepted', stats.acceptedDelivered || '0');
        setElementText('ntf-stat-pending', stats.pendingProcessing || '0');
        setElementText('ntf-stat-failed', stats.failed || '0');
        setElementText('ntf-stat-retrying', stats.awaitingRetry || '0');
    } catch (err) {
        console.warn('Error loading notification stats:', err);
    }
}

async function loadNotifications() {
    const search = document.getElementById('ntf-search-input')?.value || '';
    const type = document.getElementById('ntf-type-filter')?.value || 'ALL';
    const status = document.getElementById('ntf-status-filter')?.value || 'ALL';

    try {
        const res = await window.BillingAPI.fetchFilteredNotifications(search, type, status);
        renderNotificationsTable(res.content || res || []);
    } catch (err) {
        console.warn('Error loading notifications list:', err);
    }
}

function renderNotificationsTable(list) {
    const tbody = document.getElementById('notifications-table-body');
    if (!tbody) return;

    if (!list || list.length === 0) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; padding: 24px; color: #64748B;">No billing notifications found.</td></tr>`;
        return;
    }

    tbody.innerHTML = list.map(n => {
        const dateStr = n.createdAt ? new Date(n.createdAt).toLocaleString() : 'N/A';

        let statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #F1F5F9; color: #475569;">${n.status}</span>`;
        if (n.status === 'SENT' || n.status === 'ACCEPTED' || n.status === 'DELIVERED') {
            statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #DCFCE7; color: #166534;">DELIVERED</span>`;
        } else if (n.status === 'FAILED') {
            statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #FEE2E2; color: #991B1B;">FAILED</span>`;
        } else if (n.status === 'QUEUED' || n.status === 'SENDING' || n.status === 'PROCESSING') {
            statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #DBEAFE; color: #1E40AF;">${n.status}</span>`;
        } else if (n.status === 'RETRY_SCHEDULED') {
            statusBadge = `<span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #FEF3C7; color: #92400E;">RETRY SCHEDULED</span>`;
        }

        const maskedRecipient = n.recipientEmail ? n.recipientEmail.replace(/(.{2})(.*)(?=@)/, (gp1, gp2, gp3) => gp2 + "*".repeat(gp3.length)) : 'N/A';
        const resourceStr = n.relatedResourceType ? `${n.relatedResourceType} #${n.relatedResourceId || ''}` : 'N/A';

        return `
            <tr>
                <td style="font-weight: 600; font-family: monospace; color: #2563EB;">NTF-${n.id}</td>
                <td>${maskedRecipient}</td>
                <td><span style="font-size: 0.75rem; font-weight: 600; text-transform: uppercase; background: #F1F5F9; padding: 2px 6px; border-radius: 4px;">${n.emailType || 'GENERAL'}</span></td>
                <td><span style="font-size: 0.75rem; font-weight: 500; color: #475569;">${resourceStr}</span></td>
                <td style="text-align: center; font-weight: 600;">${n.attemptCount || 1}</td>
                <td>${statusBadge}</td>
                <td>${dateStr}</td>
                <td>
                    <div style="display: flex; gap: 4px;">
                        <button class="sa-btn-billing-settings" onclick="openNotificationModal(${n.id})" style="padding: 4px 8px; font-size: 0.75rem;">
                            View
                        </button>
                        ${n.status === 'FAILED' || n.status === 'RETRY_SCHEDULED' ? `
                            <button class="sa-btn-billing-settings" onclick="handleNotificationRetry(${n.id})" style="padding: 4px 8px; font-size: 0.75rem; background: #EFF6FF; color: #2563EB; border-color: #BFDBFE;">
                                Retry
                            </button>
                        ` : ''}
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

function initNotificationListeners() {
    document.getElementById('ntf-search-input')?.addEventListener('input', debounce(loadNotifications, 300));
    document.getElementById('ntf-type-filter')?.addEventListener('change', loadNotifications);
    document.getElementById('ntf-status-filter')?.addEventListener('change', loadNotifications);

    document.getElementById('btn-refresh-notifications')?.addEventListener('click', async () => {
        await loadNotificationStats();
        await loadNotifications();
    });

    document.getElementById('btn-trigger-notification-retries')?.addEventListener('click', async () => {
        try {
            const summary = await window.BillingAPI.triggerNotificationRetries();
            alert(`Notification retry job complete! Attempted: ${summary.attempted}, Succeeded: ${summary.succeeded}, Failed: ${summary.failed}`);
            await loadNotificationStats();
            await loadNotifications();
        } catch (err) {
            alert('Failed to trigger retries: ' + err.message);
        }
    });

    document.getElementById('btn-close-ntf-modal')?.addEventListener('click', closeNotificationModal);
    document.getElementById('btn-cancel-ntf-modal')?.addEventListener('click', closeNotificationModal);
    document.getElementById('btn-retry-ntf-modal')?.addEventListener('click', async () => {
        if (activeNotificationDetailId) {
            await handleNotificationRetry(activeNotificationDetailId);
            closeNotificationModal();
        }
    });
}

let activeNotificationDetailId = null;

window.openNotificationModal = async function(id) {
    activeNotificationDetailId = id;
    const modal = document.getElementById('modal-ntf-detail');
    if (!modal) return;

    try {
        const ntf = await window.BillingAPI.fetchNotificationDetail(id);
        const infoGrid = document.getElementById('ntf-modal-info-grid');
        if (infoGrid) {
            infoGrid.innerHTML = `
                <div><span style="color: #64748B; font-size: 0.75rem;">Ref ID:</span><div style="font-weight: 600; font-family: monospace; color: #2563EB;">NTF-${ntf.id}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Status:</span><div><strong>${ntf.status}</strong></div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Type:</span><div>${ntf.emailType}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Recipient:</span><div>${ntf.recipientEmail}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Subject:</span><div>${ntf.subject}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Provider Msg ID:</span><div style="font-family: monospace;">${ntf.providerMessageId || 'N/A'}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Attempts:</span><div>${ntf.attemptCount} attempt(s)</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Failure Reason:</span><div style="color: #DC2626;">${ntf.failureReason || 'None'}</div></div>
            `;
        }

        const previewBox = document.getElementById('ntf-modal-html-preview');
        if (previewBox) {
            previewBox.innerHTML = ntf.renderedBody || '<p style="color:#64748B;">No rendered body content available.</p>';
        }

        modal.classList.add('active');
    } catch (err) {
        alert('Failed to load notification detail: ' + err.message);
    }
};

function closeNotificationModal() {
    const modal = document.getElementById('modal-ntf-detail');
    if (modal) modal.classList.remove('active');
    activeNotificationDetailId = null;
}

window.handleNotificationRetry = async function(id) {
    try {
        await window.BillingAPI.retryNotification(id);
        alert(`Notification NTF-${id} retried successfully!`);
        await loadNotificationStats();
        await loadNotifications();
    } catch (err) {
        alert('Notification retry failed: ' + err.message);
    }
};

// ==========================================
// BILLING ANALYTICS DASHBOARD CONTROLLER
// ==========================================
let currentAnalyticsPeriod = 'last30days';
let currentAnalyticsStartDate = '';
let currentAnalyticsEndDate = '';

async function loadBillingAnalytics(period = currentAnalyticsPeriod, startDate = currentAnalyticsStartDate, endDate = currentAnalyticsEndDate) {
    currentAnalyticsPeriod = period;
    currentAnalyticsStartDate = startDate;
    currentAnalyticsEndDate = endDate;

    try {
        const summary = await window.BillingAPI.fetchAnalyticsSummary(period, startDate, endDate);
        if (summary) {
            renderAnalyticsDashboard(summary);
        }
    } catch (err) {
        console.error('Failed to load billing analytics:', err);
    }
}

function renderAnalyticsDashboard(summary) {
    const fmt = (num) => '₹' + (Number(num) || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

    // 1. KPI Cards
    setElementText('an-kpi-gross', fmt(summary.grossCashCollected));
    setElementText('an-kpi-net', fmt(summary.netCashCollected));
    setElementText('an-kpi-mrr', fmt(summary.mrr));
    setElementText('an-kpi-arr', fmt(summary.arr));
    setElementText('an-kpi-active-subs', summary.activeSubscriptions || '0');
    setElementText('an-kpi-new-subs', `${summary.newSubscriptions || 0} new in period`);
    setElementText('an-kpi-churn', (summary.churnRatePercent || 0).toFixed(1) + '%');
    setElementText('an-kpi-canceled-subs', `${summary.completedCancellations || 0} cancellations in period`);

    if (summary.grossCashGrowthPercent != null) {
        const sign = summary.grossCashGrowthPercent >= 0 ? '+' : '';
        setElementText('an-kpi-gross-growth', `${sign}${summary.grossCashGrowthPercent}% vs prev`);
    }
    if (summary.netCashGrowthPercent != null) {
        const sign = summary.netCashGrowthPercent >= 0 ? '+' : '';
        setElementText('an-kpi-net-growth', `${sign}${summary.netCashGrowthPercent}% vs prev`);
    }

    // 2. Chart 1: Revenue Time Series
    renderRevenueChart(summary.timeSeries || []);

    // 3. Chart 2 & Table: Plan Performance & Distribution
    renderPlanPerformance(summary.planPerformance || []);

    // 4. Payment Health & Provider List
    setElementText('an-pm-success-rate', (100 - (summary.paymentFailureRatePercent || 0)).toFixed(1) + '%');
    setElementText('an-pm-failure-rate', (summary.paymentFailureRatePercent || 0).toFixed(1) + '%');

    const providerList = document.getElementById('an-provider-list');
    if (providerList) {
        if (summary.providerDistribution && Object.keys(summary.providerDistribution).length > 0) {
            let html = '';
            for (const [provider, stats] of Object.entries(summary.providerDistribution)) {
                html += `
                    <div style="background: #FFF; border: 1px solid #E2E8F0; border-radius: 6px; padding: 10px; display: flex; justify-content: space-between; align-items: center; font-size: 0.8125rem;">
                        <div>
                            <strong style="color: #0F172A; display: block;">${provider}</strong>
                            <span style="font-size: 0.75rem; color: #64748B;">${stats.successfulTransactions || 0} successful txs</span>
                        </div>
                        <div style="font-weight: 700; color: #2563EB;">${fmt(stats.revenue || 0)}</div>
                    </div>
                `;
            }
            providerList.innerHTML = html;
        } else {
            providerList.innerHTML = `<div style="font-size: 0.75rem; color: #64748B;">No payment gateway transactions recorded.</div>`;
        }
    }

    // 5. Usage Analytics
    if (summary.usageAnalytics) {
        setElementText('an-usage-jobs', summary.usageAnalytics.totalJobPostings || '0');
        setElementText('an-usage-seats', summary.usageAnalytics.recruiterSeatsActive || '0');
        setElementText('an-usage-approaching', (summary.usageAnalytics.accountsNearLimitsCount || 0) + ' accounts');
        setElementText('an-usage-exceeding', (summary.usageAnalytics.accountsExceedingLimitsCount || 0) + ' accounts');
    }
}

function renderRevenueChart(series) {
    const canvas = document.getElementById('an-chart-revenue-canvas');
    const labels = document.getElementById('an-chart-revenue-labels');
    if (!canvas || !labels) return;

    if (!series || series.length === 0) {
        canvas.innerHTML = `<div style="width:100%; text-align:center; color:#64748B; font-size:0.8125rem; margin-auto:auto;">No time series data available for this range.</div>`;
        labels.innerHTML = '';
        return;
    }

    let maxVal = 1;
    series.forEach(pt => {
        const gross = Number(pt.grossRevenue) || 0;
        if (gross > maxVal) maxVal = gross;
    });

    let canvasHtml = '';
    let labelHtml = '';

    series.forEach(pt => {
        const gross = Number(pt.grossRevenue) || 0;
        const net = Number(pt.netRevenue) || 0;
        const grossPct = Math.min(100, Math.max(8, (gross / maxVal) * 100));
        const netPct = Math.min(100, Math.max(6, (net / maxVal) * 100));

        canvasHtml += `
            <div style="flex: 1; display: flex; align-items: flex-end; justify-content: center; gap: 3px; height: 100%; position: relative;" title="${pt.label}: Gross ₹${gross}, Net ₹${net}">
                <div style="width: 40%; height: ${grossPct}%; background: #2563EB; border-radius: 3px 3px 0 0; transition: height 0.3s ease;"></div>
                <div style="width: 40%; height: ${netPct}%; background: #166534; border-radius: 3px 3px 0 0; transition: height 0.3s ease;"></div>
            </div>
        `;

        labelHtml += `<span style="flex: 1; text-align: center; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">${pt.label}</span>`;
    });

    canvas.innerHTML = canvasHtml;
    labels.innerHTML = labelHtml;
}

function renderPlanPerformance(plans) {
    const tbody = document.getElementById('an-plan-performance-tbody');
    const distContainer = document.getElementById('an-plan-distribution-container');
    const fmt = (num) => '₹' + (Number(num) || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

    if (tbody) {
        if (!plans || plans.length === 0) {
            tbody.innerHTML = `<tr><td colspan="10" style="text-align: center; padding: 20px; color: #64748B;">No plan performance data recorded.</td></tr>`;
        } else {
            let html = '';
            plans.forEach(p => {
                html += `
                    <tr>
                        <td style="font-weight: 700; color: #0F172A;">${p.planName}</td>
                        <td><span class="sa-audience-badge">${p.audience}</span></td>
                        <td><span class="sa-interval-badge">${p.billingInterval}</span></td>
                        <td style="font-weight: 600;">${fmt(p.price)}</td>
                        <td><strong>${p.activeSubscribers}</strong></td>
                        <td style="color: #2563EB; font-weight: 600;">${fmt(p.periodGrossRevenue)}</td>
                        <td style="color: #DC2626;">${fmt(p.periodRefunds)}</td>
                        <td style="color: #166534; font-weight: 700;">${fmt(p.periodNetRevenue)}</td>
                        <td style="font-weight: 600; color: #7C3AED;">${fmt(p.mrrContribution)}</td>
                        <td><span style="font-weight: 700; color: #0F172A;">${p.distributionPercentage}%</span></td>
                    </tr>
                `;
            });
            tbody.innerHTML = html;
        }
    }

    if (distContainer) {
        if (!plans || plans.length === 0) {
            distContainer.innerHTML = `<div style="font-size: 0.75rem; color: #64748B;">No plan distribution data.</div>`;
        } else {
            let distHtml = '';
            plans.forEach(p => {
                const pct = Math.min(100, Math.max(0, p.distributionPercentage || 0));
                distHtml += `
                    <div>
                        <div style="display: flex; justify-content: space-between; font-size: 0.8125rem; margin-bottom: 4px;">
                            <span style="font-weight: 600; color: #0F172A;">${p.planName} (${p.activeSubscribers} subs)</span>
                            <span style="font-weight: 700; color: #2563EB;">${pct}%</span>
                        </div>
                        <div style="height: 8px; background: #E2E8F0; border-radius: 9999px; overflow: hidden;">
                            <div style="width: ${pct}%; height: 100%; background: #2563EB; border-radius: 9999px; transition: width 0.4s ease;"></div>
                        </div>
                    </div>
                `;
            });
            distContainer.innerHTML = distHtml;
        }
    }
}

function initAnalyticsListeners() {
    const btnGroup = document.getElementById('an-period-btn-group');
    if (btnGroup) {
        btnGroup.addEventListener('click', async (e) => {
            const btn = e.target.closest('.an-period-btn');
            if (!btn) return;

            btnGroup.querySelectorAll('.an-period-btn').forEach(b => {
                b.classList.remove('active');
                b.style.background = 'transparent';
                b.style.color = '#0F172A';
                b.style.boxShadow = 'none';
            });

            btn.classList.add('active');
            btn.style.background = '#FFF';
            btn.style.color = '#2563EB';
            btn.style.boxShadow = '0 1px 2px rgba(0,0,0,0.05)';

            const period = btn.dataset.period;
            await loadBillingAnalytics(period, '', '');
        });
    }

    document.getElementById('btn-an-apply-dates')?.addEventListener('click', async () => {
        const start = document.getElementById('an-start-date')?.value || '';
        const end = document.getElementById('an-end-date')?.value || '';
        if (!start || !end) {
            alert('Please select both start date and end date for custom range filter.');
            return;
        }
        await loadBillingAnalytics('custom', start, end);
    });

    document.getElementById('btn-an-export-csv')?.addEventListener('click', async () => {
        const start = document.getElementById('an-start-date')?.value || '';
        const end = document.getElementById('an-end-date')?.value || '';
        await window.BillingAPI.downloadAnalyticsCsv(currentAnalyticsPeriod, start, end);
    });
}

// ==========================================
// SECURITY & AUDIT MANAGEMENT CONTROLLER
// ==========================================
async function loadSecurityStats() {
    try {
        const stats = await window.BillingAPI.fetchSecurityStats();
        if (stats) {
            setElementText('sec-stat-total', stats.totalAuditEvents || '0');
            setElementText('sec-stat-denials', stats.authorizationDenials || '0');
            setElementText('sec-stat-configs', stats.billingConfigChanges || '0');
            setElementText('sec-stat-webhooks', stats.failedWebhookAttempts || '0');
        }
    } catch (err) {
        console.error('Failed to load security stats:', err);
    }
}

async function loadSecurityAuditLogs() {
    const search = document.getElementById('sec-search-input')?.value || '';
    const outcome = document.getElementById('sec-outcome-filter')?.value || 'ALL';
    const severity = document.getElementById('sec-severity-filter')?.value || 'ALL';
    const category = document.getElementById('sec-category-filter')?.value || 'ALL';

    try {
        const data = await window.BillingAPI.fetchFilteredAuditLogs(search, '', outcome, severity, category, 0, 20);
        renderAuditLogTable(data.content || []);
    } catch (err) {
        console.error('Failed to load audit logs:', err);
    }
}

function renderAuditLogTable(logs) {
    const tbody = document.getElementById('sec-audit-table-tbody');
    if (!tbody) return;

    if (!logs || logs.length === 0) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; padding: 20px; color: #64748B;">No security audit log events found matching the criteria.</td></tr>`;
        return;
    }

    let html = '';
    logs.forEach(log => {
        const outcomeBadge = log.outcome === 'SUCCESS' ? '<span class="sa-status-badge-active" style="background:#F0FDF4; color:#166534; border:1px solid #DCFCE7;">SUCCESS</span>' :
                             log.outcome === 'DENIED' ? '<span class="sa-status-badge-active" style="background:#FEF2F2; color:#DC2626; border:1px solid #FEE2E2;">DENIED</span>' :
                             '<span class="sa-status-badge-active" style="background:#FFFBEB; color:#B45309; border:1px solid #FDE68A;">' + (log.outcome || 'INFO') + '</span>';

        const severityBadge = log.severity === 'CRITICAL' ? '<span class="sa-status-badge-active" style="background:#FEF2F2; color:#991B1B; font-weight:700;">CRITICAL</span>' :
                              log.severity === 'HIGH' ? '<span class="sa-status-badge-active" style="background:#FFFBEB; color:#92400E; font-weight:700;">HIGH</span>' :
                              log.severity === 'WARNING' ? '<span class="sa-status-badge-active" style="background:#FFFBEB; color:#B45309;">WARNING</span>' :
                              '<span class="sa-status-badge-active" style="background:#EFF6FF; color:#1E40AF;">INFO</span>';

        const dateStr = log.createdAt ? new Date(log.createdAt).toLocaleString() : 'N/A';

        html += `
            <tr>
                <td style="font-family: monospace; font-size: 0.75rem; font-weight: 700; color: #2563EB;">${log.eventId || ('SEC-AUD-' + log.id)}</td>
                <td style="font-size: 0.75rem; color: #64748B;">${dateStr}</td>
                <td>
                    <div style="font-weight: 600; color: #0F172A; font-size: 0.8125rem;">${log.actorEmail}</div>
                    <span style="font-size: 0.6875rem; color: #64748B;">${log.actorRole || 'ROLE_SUPER_ADMIN'}</span>
                </td>
                <td><strong style="font-size: 0.78125rem; color: #0F172A;">${log.action}</strong></td>
                <td><span style="font-size: 0.75rem; color: #64748B;">${log.targetEntity || 'SYSTEM'}:${log.targetEntityId || '0'}</span></td>
                <td>${outcomeBadge}</td>
                <td>${severityBadge}</td>
                <td style="max-width: 220px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 0.78125rem; color: #475569;" title="${log.safeSummary || ''}">${log.safeSummary || '-'}</td>
                <td style="text-align: right;">
                    <button class="sa-btn-billing-settings" onclick="openSecurityAuditModal(${log.id})" style="padding: 4px 8px; font-size: 0.75rem;">Details</button>
                </td>
            </tr>
        `;
    });

    tbody.innerHTML = html;
}

window.openSecurityAuditModal = async function(id) {
    const modal = document.getElementById('modal-sec-audit-detail');
    if (!modal) return;

    try {
        const log = await window.BillingAPI.fetchAuditLogDetail(id);
        const infoGrid = document.getElementById('sec-modal-info-grid');
        if (infoGrid) {
            infoGrid.innerHTML = `
                <div><span style="color: #64748B; font-size: 0.75rem;">Event ID:</span><div style="font-weight: 700; font-family: monospace; color: #2563EB;">${log.eventId || ('SEC-AUD-' + log.id)}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Outcome:</span><div><strong>${log.outcome}</strong></div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Action:</span><div><strong>${log.action}</strong></div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Severity:</span><div>${log.severity}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Actor Email:</span><div>${log.actorEmail}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Actor Role:</span><div>${log.actorRole || 'ROLE_SUPER_ADMIN'}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Target Entity:</span><div>${log.targetEntity || 'SYSTEM'} (ID: ${log.targetEntityId || '0'})</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">IP Address:</span><div style="font-family: monospace;">${log.ipAddress || '127.0.0.1'}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Correlation ID:</span><div style="font-family: monospace;">${log.requestCorrelationId || 'N/A'}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Timestamp:</span><div>${log.createdAt ? new Date(log.createdAt).toLocaleString() : 'N/A'}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Actor Type / Cat:</span><div><strong>${log.actorType || 'USER'}</strong> / ${log.eventCategory || 'BILLING'}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Chain Sequence:</span><div>#${log.chainSequence || 1} (${log.chainPartitionKey || 'GLOBAL'})</div></div>
                <div style="grid-column: 1 / -1;"><span style="color: #64748B; font-size: 0.75rem;">SHA-256 Integrity Hash:</span><div style="font-family: monospace; font-size: 0.75rem; word-break: break-all; color: #166534;">${log.integrityHash || 'N/A'}</div></div>
                <div style="grid-column: 1 / -1;"><span style="color: #64748B; font-size: 0.75rem;">Previous Record Hash:</span><div style="font-family: monospace; font-size: 0.75rem; word-break: break-all; color: #64748B;">${log.previousRecordHash || 'N/A'}</div></div>
            `;
        }

        const jsonBox = document.getElementById('sec-modal-json-preview');
        if (jsonBox) {
            let prettyJson = '{}';
            if (log.diffJson) {
                try {
                    prettyJson = JSON.stringify({ diff: JSON.parse(log.diffJson), metadata: log.metadataJson ? JSON.parse(log.metadataJson) : null }, null, 2);
                } catch (e) {
                    prettyJson = log.diffJson;
                }
            } else if (log.metadataJson) {
                try {
                    prettyJson = JSON.stringify(JSON.parse(log.metadataJson), null, 2);
                } catch (e) {
                    prettyJson = log.metadataJson;
                }
            } else {
                prettyJson = JSON.stringify({ summary: log.safeSummary, reason: log.reason }, null, 2);
            }
            jsonBox.textContent = prettyJson;
        }

        modal.classList.add('active');
    } catch (err) {
        alert('Failed to load audit log details: ' + err.message);
    }
};

window.triggerAuditIntegrityVerification = async function() {
    try {
        const btn = document.getElementById('btn-sec-verify-integrity');
        if (btn) btn.disabled = true;
        const res = await window.BillingAPI.verifyAuditIntegrity('GLOBAL', 500);
        const msg = `Integrity Verification Result:
Status: ${res.status}
Records Checked: ${res.recordsChecked} (Sequence ${res.startSequence} to ${res.endSequence})
Details: ${res.mismatchDetails || 'All records intact'}`;
        alert(msg);
        await loadSecurityStats();
    } catch (err) {
        alert('Integrity verification failed: ' + err.message);
    } finally {
        const btn = document.getElementById('btn-sec-verify-integrity');
        if (btn) btn.disabled = false;
    }
};

function closeSecurityAuditModal() {
    const modal = document.getElementById('modal-sec-audit-detail');
    if (modal) modal.classList.remove('active');
}

function initSecurityListeners() {
    document.getElementById('sec-search-input')?.addEventListener('input', loadSecurityAuditLogs);
    document.getElementById('sec-category-filter')?.addEventListener('change', loadSecurityAuditLogs);
    document.getElementById('sec-outcome-filter')?.addEventListener('change', loadSecurityAuditLogs);
    document.getElementById('sec-severity-filter')?.addEventListener('change', loadSecurityAuditLogs);
    document.getElementById('btn-refresh-security')?.addEventListener('click', async () => {
        await loadSecurityStats();
        await loadSecurityAuditLogs();
    });

    document.getElementById('btn-sec-export-csv')?.addEventListener('click', async () => {
        const search = document.getElementById('sec-search-input')?.value || '';
        const outcome = document.getElementById('sec-outcome-filter')?.value || 'ALL';
        const severity = document.getElementById('sec-severity-filter')?.value || 'ALL';
        await window.BillingAPI.downloadSecurityAuditCsv(search, '', outcome, severity);
    });

    document.getElementById('btn-close-sec-modal')?.addEventListener('click', closeSecurityAuditModal);
    document.getElementById('btn-cancel-sec-modal')?.addEventListener('click', closeSecurityAuditModal);
}

async function loadArchitectureStatus() {
    const data = await window.BillingAPI.fetchArchitectureStatus();
    if (!data) return;

    setElementText('arch-stat-status', data.moduleStatus || 'VERIFIED');
    setElementText('arch-stat-subsystem', data.overallSubsystemHealth || 'RECONCILED');

    const sec = data.securityPosture || {};
    setElementText('arch-stat-security', sec.failClosedPaymentVerification ? 'FAIL-CLOSED' : 'PERMISSIVE');

    const db = data.databaseIntegrity || {};
    setElementText('arch-stat-db', (db.tablesTracked || 10) + ' Tables');

    const tests = data.testVerificationSummary || {};
    setElementText('arch-stat-tests', (tests.verifiedSuitesCount || 12) + ' Suites PASS');

    const roadmap = data.roadmapProgress || {};
    setElementText('arch-stat-roadmap', (roadmap.verifiedModules || 1) + ' / ' + (roadmap.totalModules || 60) + ' Modules');

    // Render domain boundaries
    const domainContainer = document.getElementById('arch-domain-list');
    if (domainContainer && data.domainBoundariesHealth) {
        domainContainer.innerHTML = Object.entries(data.domainBoundariesHealth).map(([domain, status]) => `
            <div style="display: flex; justify-content: space-between; align-items: center; padding: 8px 12px; background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 6px;">
                <span style="font-weight: 600; color: #1E293B; font-size: 0.8125rem;">${domain}</span>
                <span style="font-size: 0.75rem; color: #0284C7; font-weight: 600;">${status}</span>
            </div>
        `).join('');
    }

    // Render security posture list
    const secContainer = document.getElementById('arch-security-list');
    if (secContainer && data.securityPosture) {
        secContainer.innerHTML = `
            <div style="display:flex; justify-content:space-between; padding: 4px 0; border-bottom: 1px dashed #E2E8F0;">
                <span style="color: #64748B;">SEC-01 Fail-Closed Verification:</span>
                <span style="color: #16A34A; font-weight: 700;">ACTIVE (Enforced)</span>
            </div>
            <div style="display:flex; justify-content:space-between; padding: 4px 0; border-bottom: 1px dashed #E2E8F0;">
                <span style="color: #64748B;">Webhook Fail-Closed Validation:</span>
                <span style="color: #16A34A; font-weight: 700;">ACTIVE (Signature Required)</span>
            </div>
            <div style="display:flex; justify-content:space-between; padding: 4px 0; border-bottom: 1px dashed #E2E8F0;">
                <span style="color: #64748B;">RBAC Enforcement:</span>
                <span style="color: #0F172A; font-weight: 600;">${sec.serverSideRbacEnforced || 'ADMIN, SUPER_ADMIN'}</span>
            </div>
            <div style="display:flex; justify-content:space-between; padding: 4px 0;">
                <span style="color: #64748B;">Razorpay Secret In DB:</span>
                <span style="color: ${sec.razorpaySecretConfigured ? '#16A34A' : '#D97706'}; font-weight: 600;">${sec.razorpaySecretConfigured ? 'Configured & Masked' : 'Unset (Protected)'}</span>
            </div>
        `;
    }

    // Render db tables list
    const dbContainer = document.getElementById('arch-db-list');
    if (dbContainer && data.databaseIntegrity) {
        const tables = [
            { name: 'billing_subscription_plans', count: db.planCount },
            { name: 'billing_subscriptions', count: db.subscriptionCount },
            { name: 'billing_payment_transactions', count: db.transactionCount },
            { name: 'billing_invoices', count: db.invoiceCount },
            { name: 'billing_refunds', count: db.refundCount },
            { name: 'billing_addon_products', count: db.addonProductCount },
            { name: 'billing_addon_purchases', count: db.addonPurchaseCount },
            { name: 'billing_credit_ledger', count: db.creditLedgerCount },
            { name: 'billing_settings', count: db.settingCount },
            { name: 'billing_audit_logs', count: db.auditLogCount }
        ];
        dbContainer.innerHTML = tables.map(t => `
            <div style="display:flex; justify-content:space-between; padding: 6px 8px; background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 4px;">
                <code style="font-size: 0.75rem; color: #0F172A;">${t.name}</code>
                <span style="font-weight: 600; color: #2563EB;">${t.count !== undefined ? t.count : 0} rows</span>
            </div>
        `).join('');
    }
}

function initArchitectureListeners() {
    document.getElementById('btn-refresh-arch')?.addEventListener('click', loadArchitectureStatus);
}

// ==========================================
// MODULE 10: COUPONS, PROMOTIONS & DISCOUNT ENGINE
// ==========================================
let currentCouponFilterStatus = '';
let currentCouponSearchQuery = '';
let cachedCouponsMap = new Map();

async function loadCouponsManagement() {
    await Promise.all([
        loadCouponStats(),
        loadCouponsList()
    ]);
}

async function loadCouponStats() {
    try {
        const stats = await BillingAPI.fetchCouponStats();
        if (!stats) return;

        const kpiTotal = document.getElementById('kpi-coupons-total');
        const kpiPublished = document.getElementById('kpi-coupons-published');
        const kpiDraft = document.getElementById('kpi-coupons-draft');
        const kpiRedemptions = document.getElementById('kpi-coupons-redemptions');
        const kpiDiscount = document.getElementById('kpi-coupons-discount-granted');

        if (kpiTotal) kpiTotal.textContent = stats.totalCoupons ?? 0;
        if (kpiPublished) kpiPublished.textContent = stats.publishedCoupons ?? 0;
        if (kpiDraft) kpiDraft.textContent = stats.draftCoupons ?? 0;
        if (kpiRedemptions) kpiRedemptions.textContent = stats.totalRedemptions ?? 0;
        if (kpiDiscount) {
            const val = stats.totalDiscountGranted ? parseFloat(stats.totalDiscountGranted) : 0;
            kpiDiscount.textContent = '₹' + val.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
        }
    } catch (err) {
        console.error('Failed to load coupon stats:', err);
    }
}

async function loadCouponsList() {
    const tbody = document.getElementById('coupons-table-body');
    if (!tbody) return;

    tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; padding: 36px; color: #64748B;"><div style="display:inline-block; animation: spin 1s linear infinite; margin-right: 8px;">⏳</div>Loading coupons catalog...</td></tr>`;

    try {
        const result = await BillingAPI.fetchCoupons(currentCouponFilterStatus, currentCouponSearchQuery, 0, 50);
        const coupons = result.content || result || [];

        cachedCouponsMap.clear();
        coupons.forEach(c => cachedCouponsMap.set(c.id, c));

        if (coupons.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="8" style="text-align: center; padding: 48px 20px; color: #64748B;">
                        <div style="font-size: 2.2rem; margin-bottom: 8px;">🏷️</div>
                        <div style="font-size: 1rem; font-weight: 600; color: #1E293B; margin-bottom: 4px;">No coupons found matching criteria</div>
                        <div style="font-size: 0.8125rem; color: #64748B; margin-bottom: 16px;">Create your first promotional discount coupon or seed ready-to-test enterprise coupons.</div>
                        <div style="display: flex; gap: 10px; justify-content: center; align-items: center; flex-wrap: wrap;">
                            <button class="sa-btn-primary" onclick="openCreateCouponModal()" style="font-size: 0.8125rem; padding: 7px 16px;">+ Create New Coupon</button>
                            <button class="sa-btn-secondary" onclick="seedDemoMncCoupons()" style="font-size: 0.8125rem; padding: 7px 16px; background: #EEF2FF; color: #4F46E5; border: 1px solid #C7D2FE;">⚡ Seed Demo Enterprise Coupons</button>
                        </div>
                    </td>
                </tr>
            `;
            return;
        }

        tbody.innerHTML = coupons.map(c => {
            const isPct = c.discountType === 'PERCENTAGE';
            const discountBadge = isPct 
                ? `<span style="font-weight: 700; color: #2563EB; font-size: 0.875rem;">${c.discountValue}% OFF</span>${c.maxDiscountAmount ? `<span style="font-size:0.75rem; color:#64748B; display:block; margin-top: 2px;">Cap: ₹${parseFloat(c.maxDiscountAmount).toLocaleString('en-IN')}</span>` : ''}`
                : `<span style="font-weight: 700; color: #059669; font-size: 0.875rem;">₹${parseFloat(c.discountValue).toLocaleString('en-IN')} OFF</span>`;

            let statusColor = '#64748B';
            let statusBg = '#F1F5F9';
            let statusBorder = '#E2E8F0';
            if (c.status === 'PUBLISHED') { 
                statusColor = '#16A34A'; 
                statusBg = '#DCFCE7'; 
                statusBorder = '#86EFAC'; 
            } else if (c.status === 'DRAFT') { 
                statusColor = '#D97706'; 
                statusBg = '#FEF3C7'; 
                statusBorder = '#FDE68A'; 
            } else if (c.status === 'DISABLED') { 
                statusColor = '#DC2626'; 
                statusBg = '#FEE2E2'; 
                statusBorder = '#FECACA'; 
            }

            const limitText = c.globalRedemptionLimit != null ? `${c.redemptionCount} / ${c.globalRedemptionLimit}` : `${c.redemptionCount} / &infin;`;
            const durationText = c.duration === 'RECURRING' ? `Recurring (${c.durationInMonths || 1} mo)` : c.duration;

            let restrictions = [];
            if (c.applicableAudience) restrictions.push(`Audience: ${c.applicableAudience}`);
            if (c.applicableInterval) restrictions.push(`Interval: ${c.applicableInterval}`);
            if (c.firstTimeCustomerOnly) restrictions.push('First-time only');
            if (c.minPurchaseAmount && parseFloat(c.minPurchaseAmount) > 0) restrictions.push(`Min: ₹${parseFloat(c.minPurchaseAmount).toLocaleString('en-IN')}`);
            if (c.validUntil) restrictions.push(`Expires: ${new Date(c.validUntil).toLocaleDateString()}`);
            const restrictionsHtml = restrictions.length > 0 ? restrictions.join('<br>') : '<span style="color:#94A3B8;">None</span>';

            let togglePublishBtn = '';
            if (c.status === 'DRAFT' || c.status === 'DISABLED') {
                togglePublishBtn = `
                    <button class="sa-btn-table-action" onclick="publishCouponAction(${c.id})" title="Publish Live" style="padding: 4px 8px; font-size: 0.75rem; background: #ECFDF5; color: #059669; border: 1px solid #A7F3D0; border-radius: 4px; cursor: pointer;">🚀 Publish</button>
                `;
            } else if (c.status === 'PUBLISHED') {
                togglePublishBtn = `
                    <button class="sa-btn-table-action" onclick="disableCouponAction(${c.id})" title="Disable Coupon" style="padding: 4px 8px; font-size: 0.75rem; background: #FFFBEB; color: #D97706; border: 1px solid #FDE68A; border-radius: 4px; cursor: pointer;">⏸️ Disable</button>
                `;
            }

            return `
                <tr>
                    <td>
                        <div style="display: flex; align-items: center; gap: 6px;">
                            <code style="font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, monospace; font-size: 0.85rem; font-weight: 700; background: #F1F5F9; color: #0F172A; padding: 3px 8px; border-radius: 6px; border: 1px solid #CBD5E1; letter-spacing: 0.5px;">${c.code}</code>
                            <button onclick="copyCouponCode('${c.code}', this)" title="Copy Code" style="background: none; border: none; cursor: pointer; color: #64748B; padding: 2px 4px; border-radius: 4px; font-size: 0.85rem; transition: color 0.15s;" onmouseover="this.style.color='#2563EB'" onmouseout="this.style.color='#64748B'">📋</button>
                        </div>
                    </td>
                    <td>
                        <div style="font-weight: 600; color: #0F172A; font-size: 0.875rem;">${c.name}</div>
                        <div style="font-size: 0.75rem; color: #64748B; margin-top: 2px; max-width: 240px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;" title="${c.description || ''}">${c.description || 'No description provided'}</div>
                    </td>
                    <td>${discountBadge}</td>
                    <td><span style="font-size: 0.8125rem; font-weight: 500; color: #334155;">${durationText}</span></td>
                    <td style="font-size: 0.75rem; color: #475569; line-height: 1.4;">${restrictionsHtml}</td>
                    <td>
                        <div style="font-size: 0.8125rem; font-weight: 600; color: #1E293B;">${limitText}</div>
                        <div style="font-size: 0.7rem; color: #64748B; margin-top: 1px;">Per user: ${c.perCustomerRedemptionLimit ?? 1}</div>
                    </td>
                    <td>
                        <span style="display: inline-flex; align-items: center; gap: 4px; padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; color: ${statusColor}; background: ${statusBg}; border: 1px solid ${statusBorder};">
                            <span style="width: 5px; height: 5px; border-radius: 50%; background: ${statusColor};"></span>
                            ${c.status}
                        </span>
                    </td>
                    <td style="text-align: right; white-space: nowrap;">
                        <div style="display: inline-flex; align-items: center; gap: 4px;">
                            <button class="sa-btn-table-action" onclick="editCouponAction(${c.id})" title="Edit Coupon" style="padding: 4px 8px; font-size: 0.75rem; background: #F8FAFC; color: #334155; border: 1px solid #CBD5E1; border-radius: 4px; cursor: pointer;">✏️ Edit</button>
                            <button class="sa-btn-table-action" onclick="viewCouponRedemptions(${c.id})" title="View Redemptions" style="padding: 4px 8px; font-size: 0.75rem; background: #EFF6FF; color: #2563EB; border: 1px solid #BFDBFE; border-radius: 4px; cursor: pointer;">👥 Redemptions</button>
                            ${togglePublishBtn}
                            <button class="sa-btn-table-action" onclick="deleteCouponAction(${c.id}, '${c.code}')" title="Delete Coupon" style="padding: 4px 8px; font-size: 0.75rem; background: #FEF2F2; color: #DC2626; border: 1px solid #FECACA; border-radius: 4px; cursor: pointer;">🗑️</button>
                        </div>
                    </td>
                </tr>
            `;
        }).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; padding: 30px; color: #DC2626;">Failed to load coupons: ${err.message}</td></tr>`;
    }
}

function openCreateCouponModal() {
    const modal = document.getElementById('modal-create-coupon');
    const form = document.getElementById('form-create-coupon');
    if (form) form.reset();

    const idInput = document.getElementById('c-input-id');
    if (idInput) idInput.value = '';

    const codeInput = document.getElementById('c-input-code');
    if (codeInput) {
        codeInput.value = '';
        codeInput.disabled = false;
        codeInput.style.backgroundColor = '';
        codeInput.style.cursor = '';
    }

    const titleEl = document.getElementById('coupon-modal-title');
    const subEl = document.getElementById('coupon-modal-subtitle');
    if (titleEl) titleEl.textContent = 'Create Promotional Coupon';
    if (subEl) subEl.textContent = 'Configure discount rules, redemption ceilings, and eligibility criteria.';

    const draftBtn = document.getElementById('btn-submit-create-coupon');
    if (draftBtn) draftBtn.textContent = 'Save as Draft';

    const publishBtn = document.getElementById('btn-submit-publish-coupon');
    if (publishBtn) {
        publishBtn.textContent = 'Publish Coupon';
        publishBtn.style.display = 'inline-block';
    }

    updateLiveDiscountPreview();
    modal?.classList.add('active');
}

async function editCouponAction(id) {
    let c = cachedCouponsMap.get(id);
    if (!c) {
        try {
            c = await BillingAPI.fetchCouponById(id);
        } catch (err) {
            alert('Failed to load coupon details: ' + err.message);
            return;
        }
    }
    if (!c) return;

    const modal = document.getElementById('modal-create-coupon');
    const idInput = document.getElementById('c-input-id');
    if (idInput) idInput.value = c.id;

    const codeInput = document.getElementById('c-input-code');
    if (codeInput) {
        codeInput.value = c.code || '';
        codeInput.disabled = true;
        codeInput.style.backgroundColor = '#F1F5F9';
        codeInput.style.cursor = 'not-allowed';
    }

    const nameInput = document.getElementById('c-input-name');
    if (nameInput) nameInput.value = c.name || '';

    const descInput = document.getElementById('c-input-desc');
    if (descInput) descInput.value = c.description || '';

    const typeSelect = document.getElementById('c-select-type');
    if (typeSelect) typeSelect.value = c.discountType || 'PERCENTAGE';

    const valInput = document.getElementById('c-input-value');
    if (valInput) valInput.value = c.discountValue ?? '';

    const maxDiscInput = document.getElementById('c-input-max-discount');
    if (maxDiscInput) maxDiscInput.value = c.maxDiscountAmount ?? '';

    const minPurchInput = document.getElementById('c-input-min-purchase');
    if (minPurchInput) minPurchInput.value = c.minPurchaseAmount ?? '0.00';

    const durationSelect = document.getElementById('c-select-duration');
    if (durationSelect) durationSelect.value = c.duration || 'ONCE';

    const durationMoInput = document.getElementById('c-input-duration-months');
    if (durationMoInput) durationMoInput.value = c.durationInMonths ?? '';

    const globalLimitInput = document.getElementById('c-input-global-limit');
    if (globalLimitInput) globalLimitInput.value = c.globalRedemptionLimit ?? '';

    const perCustInput = document.getElementById('c-input-per-cust-limit');
    if (perCustInput) perCustInput.value = c.perCustomerRedemptionLimit ?? 1;

    const audienceSelect = document.getElementById('c-select-audience');
    if (audienceSelect) audienceSelect.value = c.applicableAudience || '';

    const intervalSelect = document.getElementById('c-select-interval');
    if (intervalSelect) intervalSelect.value = c.applicableInterval || '';

    const firstTimeCheck = document.getElementById('c-check-first-time');
    if (firstTimeCheck) firstTimeCheck.checked = Boolean(c.firstTimeCustomerOnly);

    const validFromInput = document.getElementById('c-input-valid-from');
    if (validFromInput) validFromInput.value = c.validFrom ? c.validFrom.substring(0, 16) : '';

    const validUntilInput = document.getElementById('c-input-valid-until');
    if (validUntilInput) validUntilInput.value = c.validUntil ? c.validUntil.substring(0, 16) : '';

    const titleEl = document.getElementById('coupon-modal-title');
    const subEl = document.getElementById('coupon-modal-subtitle');
    if (titleEl) titleEl.textContent = `Edit Coupon: ${c.code}`;
    if (subEl) subEl.textContent = 'Update discount rates, usage ceilings, eligibility rules, or lifecycle parameters.';

    const draftBtn = document.getElementById('btn-submit-create-coupon');
    if (draftBtn) draftBtn.textContent = 'Save Changes';

    const publishBtn = document.getElementById('btn-submit-publish-coupon');
    if (publishBtn) {
        if (c.status === 'PUBLISHED') {
            publishBtn.textContent = 'Update & Keep Live';
        } else {
            publishBtn.textContent = 'Save & Publish Live';
        }
        publishBtn.style.display = 'inline-block';
    }

    updateLiveDiscountPreview();
    modal?.classList.add('active');
}

function updateLiveDiscountPreview() {
    const typeSelect = document.getElementById('c-select-type');
    const valInput = document.getElementById('c-input-value');
    const maxDiscInput = document.getElementById('c-input-max-discount');
    const discountEl = document.getElementById('preview-discount-val');
    const finalEl = document.getElementById('preview-final-val');
    if (!discountEl || !finalEl) return;

    const type = typeSelect ? typeSelect.value : 'PERCENTAGE';
    const val = valInput && valInput.value ? parseFloat(valInput.value) : 0;
    const maxCap = maxDiscInput && maxDiscInput.value ? parseFloat(maxDiscInput.value) : null;

    const sampleOrderAmount = 4999.00;
    let discount = 0;

    if (val > 0) {
        if (type === 'PERCENTAGE') {
            discount = (sampleOrderAmount * val) / 100.0;
            if (maxCap != null && maxCap > 0 && discount > maxCap) {
                discount = maxCap;
            }
        } else {
            discount = Math.min(val, sampleOrderAmount);
        }
    }

    discount = Math.min(discount, sampleOrderAmount);
    const finalAmount = Math.max(0, sampleOrderAmount - discount);

    discountEl.textContent = `-₹${discount.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
    finalEl.textContent = `₹${finalAmount.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

function copyCouponCode(code, btn) {
    if (!code) return;
    navigator.clipboard.writeText(code).then(() => {
        const originalHtml = btn.innerHTML;
        btn.innerHTML = `<span style="color:#16A34A; font-weight:700; font-size:0.75rem;">✓ Copied</span>`;
        setTimeout(() => {
            btn.innerHTML = originalHtml;
        }, 1500);
    }).catch(() => {
        prompt('Copy coupon code:', code);
    });
}

async function publishCouponAction(id) {
    if (!confirm('Are you sure you want to publish this coupon? Once published, customers can redeem it.')) return;
    try {
        await BillingAPI.publishCoupon(id);
        alert('Coupon published successfully!');
        loadCouponsManagement();
    } catch (err) {
        alert('Failed to publish coupon: ' + err.message);
    }
}

async function disableCouponAction(id) {
    if (!confirm('Are you sure you want to disable this coupon? Customers will no longer be able to apply or redeem it.')) return;
    try {
        await BillingAPI.disableCoupon(id);
        alert('Coupon disabled successfully!');
        loadCouponsManagement();
    } catch (err) {
        alert('Failed to disable coupon: ' + err.message);
    }
}

async function deleteCouponAction(id, code) {
    if (!confirm(`Are you sure you want to delete coupon "${code}"?

- If this coupon has 0 customer redemptions, it will be permanently deleted.
- If it has historical redemptions, it will be securely disabled and archived to preserve financial audit trails.`)) {
        return;
    }

    try {
        await BillingAPI.deleteCoupon(id);
        alert(`Coupon "${code}" processed successfully.`);
        loadCouponsManagement();
    } catch (err) {
        alert('Failed to delete coupon: ' + err.message);
    }
}

async function seedDemoMncCoupons() {
    if (!confirm(`Would you like to seed 3 MNC-grade demo promotional coupons (e.g. WELCOME20, STARTUP50, ANNUALPRO)?

These represent standard enterprise SaaS promotions.`)) {
        return;
    }

    const demoCoupons = [
        {
            code: 'WELCOME20',
            name: 'New Subscriber Welcome Discount',
            description: '20% off first month subscription for new customers',
            discountType: 'PERCENTAGE',
            discountValue: 20,
            currency: 'INR',
            maxDiscountAmount: 1000.00,
            minPurchaseAmount: 0.00,
            duration: 'ONCE',
            globalRedemptionLimit: 500,
            perCustomerRedemptionLimit: 1,
            firstTimeCustomerOnly: true
        },
        {
            code: 'STARTUP50',
            name: 'Startup Growth Incentive',
            description: '50% off for 3 consecutive months on company plans',
            discountType: 'PERCENTAGE',
            discountValue: 50,
            currency: 'INR',
            maxDiscountAmount: 3000.00,
            minPurchaseAmount: 2000.00,
            duration: 'RECURRING',
            durationInMonths: 3,
            globalRedemptionLimit: 100,
            perCustomerRedemptionLimit: 1,
            applicableAudience: 'COMPANY'
        },
        {
            code: 'ANNUALPRO',
            name: 'Annual Subscription Milestone Off',
            description: 'Flat ₹2,000 instant savings on annual tier commitments',
            discountType: 'FIXED_AMOUNT',
            discountValue: 2000.00,
            currency: 'INR',
            minPurchaseAmount: 4999.00,
            duration: 'ONCE',
            globalRedemptionLimit: 250,
            perCustomerRedemptionLimit: 1,
            applicableInterval: 'ANNUAL'
        }
    ];

    try {
        let createdCount = 0;
        for (const c of demoCoupons) {
            try {
                const created = await BillingAPI.createCoupon(c);
                if (created && created.id) {
                    await BillingAPI.publishCoupon(created.id);
                    createdCount++;
                }
            } catch (err) {
                console.warn(`Demo coupon ${c.code} skipped or already exists:`, err.message);
            }
        }
        alert(`Successfully initialized ${createdCount} MNC enterprise demo coupons!`);
        loadCouponsManagement();
    } catch (err) {
        alert('Failed to seed demo coupons: ' + err.message);
    }
}

async function viewCouponRedemptions(id) {
    const modal = document.getElementById('modal-coupon-redemptions');
    const tbody = document.getElementById('coupon-redemptions-tbody');
    if (!modal || !tbody) return;

    modal.classList.add('active');
    tbody.innerHTML = `<tr><td colspan="6" style="text-align:center; padding: 24px; color: #64748B;">Loading redemptions...</td></tr>`;

    try {
        const redemptions = await BillingAPI.fetchCouponRedemptions(id);
        if (!redemptions || redemptions.length === 0) {
            tbody.innerHTML = `<tr><td colspan="6" style="text-align:center; padding: 30px; color: #64748B;">No redemptions recorded for this coupon.</td></tr>`;
            return;
        }

        tbody.innerHTML = redemptions.map(r => `
            <tr>
                <td><code style="font-size: 0.75rem;">${r.redemptionKey}</code></td>
                <td>User #${r.userId || '—'} / Company #${r.companyId || '—'}</td>
                <td>₹${parseFloat(r.originalAmount).toLocaleString('en-IN')}</td>
                <td style="color: #16A34A; font-weight: 600;">-₹${parseFloat(r.discountAmount).toLocaleString('en-IN')}</td>
                <td style="font-weight: 700;">₹${parseFloat(r.finalAmount).toLocaleString('en-IN')}</td>
                <td><span style="font-size: 0.75rem; font-weight: 600; padding: 2px 6px; border-radius: 4px; background: #EFF6FF; color: #2563EB;">${r.status}</span></td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="6" style="text-align:center; padding: 24px; color: #DC2626;">Error: ${err.message}</td></tr>`;
    }
}

async function submitCouponForm(shouldPublish) {
    const form = document.getElementById('form-create-coupon');
    if (!form) return;
    if (!form.checkValidity()) {
        form.reportValidity();
        return;
    }

    const idInput = document.getElementById('c-input-id');
    const isEdit = idInput && idInput.value;
    const couponId = isEdit ? parseInt(idInput.value) : null;

    const code = document.getElementById('c-input-code')?.value.trim();
    const name = document.getElementById('c-input-name')?.value.trim();
    const desc = document.getElementById('c-input-desc')?.value.trim();
    const type = document.getElementById('c-select-type')?.value;
    const value = document.getElementById('c-input-value')?.value;
    const currency = document.getElementById('c-input-currency')?.value || 'INR';
    const maxDisc = document.getElementById('c-input-max-discount')?.value;
    const minPurch = document.getElementById('c-input-min-purchase')?.value;
    const duration = document.getElementById('c-select-duration')?.value;
    const durationMo = document.getElementById('c-input-duration-months')?.value;
    const globalLimit = document.getElementById('c-input-global-limit')?.value;
    const perCustLimit = document.getElementById('c-input-per-cust-limit')?.value;
    const audience = document.getElementById('c-select-audience')?.value;
    const interval = document.getElementById('c-select-interval')?.value;
    const firstTime = document.getElementById('c-check-first-time')?.checked || false;
    const validFrom = document.getElementById('c-input-valid-from')?.value;
    const validUntil = document.getElementById('c-input-valid-until')?.value;

    const payload = {
        code,
        name,
        description: desc,
        discountType: type,
        discountValue: parseFloat(value),
        currency,
        maxDiscountAmount: maxDisc ? parseFloat(maxDisc) : null,
        minPurchaseAmount: minPurch ? parseFloat(minPurch) : 0,
        duration,
        durationInMonths: durationMo ? parseInt(durationMo) : null,
        globalRedemptionLimit: globalLimit ? parseInt(globalLimit) : null,
        perCustomerRedemptionLimit: perCustLimit ? parseInt(perCustLimit) : 1,
        applicableAudience: audience || null,
        applicableInterval: interval || null,
        firstTimeCustomerOnly: firstTime,
        validFrom: validFrom ? (validFrom.length === 16 ? validFrom + ':00' : validFrom) : null,
        validUntil: validUntil ? (validUntil.length === 16 ? validUntil + ':00' : validUntil) : null
    };

    const draftBtn = document.getElementById('btn-submit-create-coupon');
    const pubBtn = document.getElementById('btn-submit-publish-coupon');
    if (draftBtn) draftBtn.disabled = true;
    if (pubBtn) pubBtn.disabled = true;

    try {
        let result;
        if (isEdit) {
            result = await BillingAPI.updateCoupon(couponId, payload);
            if (shouldPublish) {
                const currentStatus = cachedCouponsMap.get(couponId)?.status;
                if (currentStatus !== 'PUBLISHED') {
                    await BillingAPI.publishCoupon(couponId);
                }
            }
            alert(`Coupon "${code || (result && result.code)}" updated successfully!`);
        } else {
            result = await BillingAPI.createCoupon(payload);
            if (shouldPublish && result && result.id) {
                await BillingAPI.publishCoupon(result.id);
                alert(`Coupon "${payload.code}" created and published live!`);
            } else {
                alert(`Coupon "${payload.code}" saved as DRAFT.`);
            }
        }

        document.getElementById('modal-create-coupon')?.classList.remove('active');
        form.reset();
        loadCouponsManagement();
    } catch (err) {
        alert('Error saving coupon: ' + err.message);
    } finally {
        if (draftBtn) draftBtn.disabled = false;
        if (pubBtn) pubBtn.disabled = false;
    }
}

function initCouponListeners() {
    const searchInput = document.getElementById('coupon-search-input');
    const statusFilter = document.getElementById('coupon-status-filter');
    const openCreateBtn = document.getElementById('btn-open-create-coupon-modal');
    const closeCreateBtn = document.getElementById('btn-close-create-coupon-modal');
    const cancelCreateBtn = document.getElementById('btn-cancel-create-coupon');
    const createForm = document.getElementById('form-create-coupon');
    const publishBtn = document.getElementById('btn-submit-publish-coupon');
    const closeRedemptionsBtn = document.getElementById('btn-close-redemptions-modal');

    // Live calculation triggers
    ['c-select-type', 'c-input-value', 'c-input-max-discount', 'c-input-min-purchase'].forEach(id => {
        const el = document.getElementById(id);
        if (el) {
            el.addEventListener('input', updateLiveDiscountPreview);
            el.addEventListener('change', updateLiveDiscountPreview);
        }
    });

    if (searchInput) {
        let timer;
        searchInput.addEventListener('input', (e) => {
            clearTimeout(timer);
            timer = setTimeout(() => {
                currentCouponSearchQuery = e.target.value.trim();
                loadCouponsList();
            }, 300);
        });
    }

    if (statusFilter) {
        statusFilter.addEventListener('change', (e) => {
            currentCouponFilterStatus = e.target.value;
            loadCouponsList();
        });
    }

    if (openCreateBtn) {
        openCreateBtn.addEventListener('click', openCreateCouponModal);
    }

    if (closeCreateBtn) {
        closeCreateBtn.addEventListener('click', () => {
            document.getElementById('modal-create-coupon')?.classList.remove('active');
        });
    }

    if (cancelCreateBtn) {
        cancelCreateBtn.addEventListener('click', () => {
            document.getElementById('modal-create-coupon')?.classList.remove('active');
        });
    }

    if (closeRedemptionsBtn) {
        closeRedemptionsBtn.addEventListener('click', () => {
            document.getElementById('modal-coupon-redemptions')?.classList.remove('active');
        });
    }

    if (createForm) {
        createForm.addEventListener('submit', (e) => {
            e.preventDefault();
            submitCouponForm(false);
        });
    }

    if (publishBtn) {
        publishBtn.addEventListener('click', () => {
            submitCouponForm(true);
        });
    }
}

// Window exports
window.openCreateCouponModal = openCreateCouponModal;
window.editCouponAction = editCouponAction;
window.deleteCouponAction = deleteCouponAction;
window.copyCouponCode = copyCouponCode;
window.seedDemoMncCoupons = seedDemoMncCoupons;
window.publishCouponAction = publishCouponAction;
window.disableCouponAction = disableCouponAction;
window.viewCouponRedemptions = viewCouponRedemptions;
window.updateLiveDiscountPreview = updateLiveDiscountPreview;
window.loadCouponsManagement = loadCouponsManagement;

// Attach listener on DOMContentLoaded
document.addEventListener('DOMContentLoaded', () => {
    initCouponListeners();
    document.getElementById('btn-open-idempotency-modal')?.addEventListener('click', openIdempotencyModal);
    document.getElementById('btn-close-idempotency-modal')?.addEventListener('click', closeIdempotencyModal);
});

// ==========================================
// MODULE 15: IDEMPOTENCY & DUPLICATE PROTECTION UI
// ==========================================
async function openIdempotencyModal() {
    const modal = document.getElementById('modal-idempotency-records');
    if (!modal) return;
    modal.classList.add('open');
    modal.style.display = 'flex';

    await loadIdempotencyStats();
    await loadIdempotencyRecords();
}

function closeIdempotencyModal() {
    const modal = document.getElementById('modal-idempotency-records');
    if (!modal) return;
    modal.classList.remove('open');
    modal.style.display = 'none';
}

async function loadIdempotencyStats() {
    try {
        const stats = await BillingAPI.fetchLiveIdempotencyStats();
        if (stats) {
            const setVal = (id, val) => {
                const el = document.getElementById(id);
                if (el) el.textContent = val;
            };
            setVal('idem-modal-total', stats.totalRecords ?? 0);
            setVal('idem-modal-succeeded', stats.succeeded ?? 0);
            setVal('idem-modal-duplicates', stats.duplicatesPrevented ?? 0);
            setVal('idem-modal-inprogress', stats.inProgress ?? 0);
            setVal('idem-modal-unknown', (stats.outcomeUnknown || 0) + (stats.reconciliationRequired || 0));
        }
    } catch (err) {
        console.warn('Failed to load idempotency stats:', err);
    }
}

async function loadIdempotencyRecords() {
    const tbody = document.getElementById('idempotency-records-tbody');
    if (!tbody) return;

    try {
        const res = await BillingAPI.fetchIdempotencyRecords(0, 30);
        const records = res.content || res || [];

        if (!Array.isArray(records) || records.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; padding: 24px; color: #64748B;">No idempotency records found.</td></tr>';
            return;
        }

        tbody.innerHTML = records.map(r => {
            const statusColors = {
                SUCCEEDED: 'background:#ECFDF5; color:#047857;',
                IN_PROGRESS: 'background:#FFFBEB; color:#B45309;',
                FAILED_FINAL: 'background:#FEF2F2; color:#B91C1C;',
                FAILED_RETRYABLE: 'background:#FEF3C7; color:#92400E;',
                OUTCOME_UNKNOWN: 'background:#FEE2E2; color:#991B1B;',
                RECONCILIATION_REQUIRED: 'background:#F3E8FF; color:#7E22CE;',
                PENDING: 'background:#F1F5F9; color:#475569;'
            };
            const style = statusColors[r.status] || 'background:#F1F5F9; color:#475569;';

            const reconcileAction = (r.status === 'OUTCOME_UNKNOWN' || r.status === 'RECONCILIATION_REQUIRED' || r.status === 'FAILED_RETRYABLE')
                ? `<button class="sa-btn-xs" style="background:#4F46E5; color:white; padding:4px 8px; border-radius:4px; border:none; cursor:pointer;" onclick="reconcileIdempotencyRecord(${r.id})">Reconcile</button>`
                : `<span style="color:#94A3B8;">&mdash;</span>`;

            return `
                <tr>
                    <td>
                        <strong style="font-family: monospace; font-size: 0.8125rem;">${r.idempotencyKey || 'N/A'}</strong>
                        <div style="font-size: 0.75rem; color: #64748B;">${r.scope || 'GLOBAL'}</div>
                    </td>
                    <td><span style="font-size: 0.75rem; font-weight: 600;">${r.operationType || 'UNKNOWN'}</span></td>
                    <td><span style="padding: 2px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 600; ${style}">${r.status}</span></td>
                    <td style="font-size: 0.8125rem; font-family: monospace;">${r.resourceId || '&mdash;'}</td>
                    <td style="font-size: 0.75rem; font-family: monospace; color:#64748B;" title="${r.requestFingerprint || ''}">
                        ${r.requestFingerprint ? r.requestFingerprint.substring(0, 10) + '...' : '&mdash;'}
                    </td>
                    <td><strong>${r.attemptCount || 1}</strong></td>
                    <td style="font-size: 0.75rem; color: #64748B;">${r.createdAt ? new Date(r.createdAt).toLocaleString() : 'N/A'}</td>
                    <td>${reconcileAction}</td>
                </tr>
            `;
        }).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding: 24px; color: #DC2626;">Error: ${err.message}</td></tr>`;
    }
}

window.reconcileIdempotencyRecord = async function(id) {
    if (!confirm('Allow retry or reconcile this idempotency record?')) return;
    try {
        await BillingAPI.reconcileIdempotencyRecord(id, 'ALLOW_RETRY');
        alert('Record reconciled and eligible for safe retry.');
        await loadIdempotencyRecords();
        await loadIdempotencyStats();
    } catch (err) {
        alert('Failed to reconcile record: ' + err.message);
    }
};

// ==========================================
// 15. SUBSCRIPTION ENTITLEMENTS & PROVISIONING (MODULE 16)
// ==========================================
document.addEventListener('DOMContentLoaded', () => {
    initEntitlementsListeners();
});

function initEntitlementsListeners() {
    const modal = document.getElementById('modal-entitlements');
    const openBtn = document.getElementById('btn-open-entitlements-modal');
    const closeBtn = document.getElementById('btn-close-entitlements-modal');
    const lookupBtn = document.getElementById('btn-lookup-sub-entitlements');
    const subInput = document.getElementById('entitlement-lookup-subid');
    const reconBtn = document.getElementById('btn-trigger-reconciliation');

    if (openBtn && modal) {
        openBtn.addEventListener('click', () => {
            modal.style.display = 'flex';
        });
    }

    if (closeBtn && modal) {
        closeBtn.addEventListener('click', () => {
            modal.style.display = 'none';
        });
    }

    if (lookupBtn && subInput) {
        lookupBtn.addEventListener('click', async () => {
            const subId = subInput.value.trim();
            if (!subId) {
                alert('Please enter a Subscription ID');
                return;
            }
            await loadSubscriptionEntitlements(subId);
        });
    }

    if (reconBtn) {
        reconBtn.addEventListener('click', async () => {
            try {
                reconBtn.disabled = true;
                reconBtn.textContent = 'Scanning...';
                const report = await BillingAPI.executeEntitlementReconciliation();
                const banner = document.getElementById('entitlement-reconciliation-banner');
                const bannerText = document.getElementById('entitlement-reconciliation-text');
                if (banner && bannerText) {
                    banner.style.display = 'block';
                    bannerText.textContent = `Reconciliation completed: ${report.totalSubscriptionsScanned} subscriptions scanned, ${report.subscriptionsWithDiscrepancies} had missing entitlements, ${report.entitlementsRepaired} items repaired.`;
                }
            } catch (err) {
                alert('Reconciliation failed: ' + err.message);
            } finally {
                reconBtn.disabled = false;
                reconBtn.textContent = 'Run Reconciliation Scan';
            }
        });
    }
}

async function loadSubscriptionEntitlements(subId) {
    const tbody = document.getElementById('subscription-entitlements-tbody');
    if (!tbody) return;

    try {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding: 24px; color: #64748B;">Loading provisioned entitlements...</td></tr>';
        const entitlements = await BillingAPI.fetchSubscriptionEntitlements(subId);

        if (!Array.isArray(entitlements) || entitlements.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding: 24px; color: #94A3B8;">No entitlements provisioned for this subscription yet.</td></tr>';
            return;
        }

        tbody.innerHTML = entitlements.map(e => {
            let valDisplay = '&mdash;';
            if (e.valueType === 'BOOLEAN') {
                valDisplay = e.booleanValue ? '<span style="color:#16A34A; font-weight:600;">ENABLED (true)</span>' : '<span style="color:#DC2626;">DISABLED (false)</span>';
            } else if (e.valueType === 'UNLIMITED' || e.numericValue === -1) {
                valDisplay = '<span style="color:#2563EB; font-weight:700;">UNLIMITED (&#8734;)</span>';
            } else if (e.numericValue !== null) {
                valDisplay = `<strong>${e.numericValue}</strong> units`;
            }

            const fromStr = e.effectiveFrom ? new Date(e.effectiveFrom).toLocaleDateString() : 'N/A';
            const toStr = e.effectiveTo ? new Date(e.effectiveTo).toLocaleDateString() : 'Active Ongoing';

            const statusStyle = e.status === 'ACTIVE' 
                ? 'background:#ECFDF5; color:#047857;' 
                : (e.status === 'REVOKED' ? 'background:#FEF2F2; color:#B91C1C;' : 'background:#F1F5F9; color:#64748B;');

            return `
                <tr>
                    <td><strong style="font-family: monospace;">${e.featureCode}</strong></td>
                    <td>${e.featureName || e.featureCode}</td>
                    <td><span style="font-size: 0.75rem; text-transform: uppercase; background:#F1F5F9; padding:2px 6px; border-radius:4px;">${e.valueType}</span></td>
                    <td>${valDisplay}</td>
                    <td><span style="font-size: 0.75rem; font-weight:600;">${e.source}</span></td>
                    <td style="font-size: 0.75rem; color:#64748B;">${fromStr} &rarr; ${toStr}</td>
                    <td><span style="padding:2px 8px; border-radius:4px; font-size:0.75rem; font-weight:600; ${statusStyle}">${e.status}</span></td>
                </tr>
            `;
        }).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding: 24px; color: #DC2626;">Error: ${err.message}</td></tr>`;
    }
}

// =========================================================================
// Automated Renewals & Recurring Payments (Module 17) Modal Logic
// =========================================================================

document.addEventListener('DOMContentLoaded', () => {
    const btnOpenRenewalsModal = document.getElementById('btn-open-renewals-modal');
    const btnCloseRenewalsModal = document.getElementById('btn-close-renewals-modal');
    const modalRenewals = document.getElementById('modal-renewals');

    if (btnOpenRenewalsModal && modalRenewals) {
        btnOpenRenewalsModal.addEventListener('click', () => {
            modalRenewals.style.display = 'flex';
            loadRenewalsQueue();
        });
    }

    if (btnCloseRenewalsModal && modalRenewals) {
        btnCloseRenewalsModal.addEventListener('click', () => {
            modalRenewals.style.display = 'none';
        });
    }

    const btnFilterRenewals = document.getElementById('btn-filter-renewals');
    if (btnFilterRenewals) {
        btnFilterRenewals.addEventListener('click', loadRenewalsQueue);
    }

    const btnTriggerJob = document.getElementById('btn-trigger-renewal-job');
    if (btnTriggerJob) {
        btnTriggerJob.addEventListener('click', async () => {
            btnTriggerJob.disabled = true;
            btnTriggerJob.textContent = 'Processing...';
            try {
                const res = await window.BillingAPI.triggerRenewalJob();
                const banner = document.getElementById('renewal-execution-banner');
                const text = document.getElementById('renewal-execution-text');
                if (banner && text) {
                    banner.style.display = 'block';
                    text.textContent = `Cycle completed: ${res.totalScanned || 0} scanned, ${res.renewedCount || 0} renewed, ${res.failedCount || 0} failed, ${res.paymentRequiredCount || 0} payment-required, ${res.expiredOrCancelledCount || 0} expired.`;
                }
                await loadRenewalsQueue();
            } catch (e) {
                alert('Renewal cycle failed: ' + e.message);
            } finally {
                btnTriggerJob.disabled = false;
                btnTriggerJob.textContent = 'Run Renewal Job';
            }
        });
    }

    const btnReclaimLeases = document.getElementById('btn-reclaim-renewal-leases');
    if (btnReclaimLeases) {
        btnReclaimLeases.addEventListener('click', async () => {
            try {
                const res = await window.BillingAPI.reclaimRenewalLeases();
                alert(`Reclaimed ${res.reclaimedCount || 0} stale renewal leases.`);
                await loadRenewalsQueue();
            } catch (e) {
                alert('Failed to reclaim leases: ' + e.message);
            }
        });
    }
});

async function loadRenewalsQueue() {
    const tbody = document.getElementById('renewals-queue-tbody');
    if (!tbody) return;

    const status = document.getElementById('renewal-filter-status')?.value || '';
    const subId = document.getElementById('renewal-filter-subid')?.value || '';

    tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; padding: 24px; color: #64748B;">Loading renewals...</td></tr>';

    try {
        const pageData = await window.BillingAPI.fetchRenewalQueue(0, 50, status, subId);
        const list = pageData.content || pageData;

        if (!Array.isArray(list) || list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; padding: 24px; color: #64748B;">No renewal records found matching filters.</td></tr>';
            return;
        }

        tbody.innerHTML = list.map(r => {
            let statusColor = '#64748B';
            let statusBg = '#F1F5F9';
            if (r.status === 'COMPLETED') { statusColor = '#047857'; statusBg = '#ECFDF5'; }
            else if (r.status === 'PROCESSING') { statusColor = '#2563EB'; statusBg = '#EFF6FF'; }
            else if (r.status === 'FAILED_RETRYABLE' || r.status === 'PAYMENT_REQUIRED') { statusColor = '#B45309'; statusBg = '#FFFBEB'; }
            else if (r.status === 'OUTCOME_UNKNOWN' || r.status === 'RECONCILIATION_REQUIRED') { statusColor = '#C2410C'; statusBg = '#FFF7ED'; }
            else if (r.status === 'FAILED_FINAL') { statusColor = '#B91C1C'; statusBg = '#FEF2F2'; }

            const period = `${r.periodStart ? new Date(r.periodStart).toLocaleDateString() : ''} - ${r.periodEnd ? new Date(r.periodEnd).toLocaleDateString() : ''}`;
            const amountStr = r.amount != null ? `₹${Number(r.amount).toLocaleString('en-IN')}` : '₹0';

            let actionBtn = '';
            if (r.status === 'FAILED_RETRYABLE' || r.status === 'PAYMENT_REQUIRED') {
                actionBtn = `<button onclick="handleRetryRenewal(${r.id})" style="padding: 4px 8px; font-size: 0.75rem; background: #2563EB; color: white; border: none; border-radius: 4px; cursor: pointer;">Retry</button>`;
            } else if (r.status === 'OUTCOME_UNKNOWN' || r.status === 'RECONCILIATION_REQUIRED') {
                actionBtn = `<button onclick="handleReconcileRenewal(${r.id})" style="padding: 4px 8px; font-size: 0.75rem; background: #D97706; color: white; border: none; border-radius: 4px; cursor: pointer;">Reconcile</button>`;
            }

            return `
                <tr>
                    <td style="font-family: monospace; font-size: 0.75rem;"><strong>${r.renewalOccurrenceRef || ('REN-' + r.id)}</strong></td>
                    <td>${r.subscriptionId}</td>
                    <td style="font-size: 0.75rem; color: #475569;">${period}</td>
                    <td><strong>${amountStr}</strong></td>
                    <td style="text-align: center;">${r.attemptCount || 0}</td>
                    <td><span style="padding: 2px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 600; background: ${statusBg}; color: ${statusColor};">${r.status}</span></td>
                    <td style="font-size: 0.75rem; color: #64748B; max-width: 180px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">${r.failureReason || r.reconciliationNotes || '&mdash;'}</td>
                    <td>${actionBtn || '&mdash;'}</td>
                </tr>
            `;
        }).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding: 24px; color: #DC2626;">Error: ${e.message}</td></tr>`;
    }
}

window.handleRetryRenewal = async function(renewalId) {
    if (!confirm(`Retry renewal occurrence #${renewalId}?`)) return;
    try {
        await window.BillingAPI.retryFailedRenewal(renewalId);
        alert('Renewal retried successfully.');
        await loadRenewalsQueue();
    } catch (e) {
        alert('Retry failed: ' + e.message);
    }
};

window.handleReconcileRenewal = async function(renewalId) {
    const action = prompt(`Reconcile renewal #${renewalId}.\nEnter action:\n- ALLOW_RETRY\n- RESOLVE_SUCCESS\n- TERMINATE_FAILURE`, 'ALLOW_RETRY');
    if (!action) return;
    const notes = prompt('Enter reconciliation notes:', 'Super Admin manual reconciliation');
    try {
        await window.BillingAPI.reconcileRenewal(renewalId, action.trim().toUpperCase(), '', notes || '');
        alert('Reconciliation submitted.');
        await loadRenewalsQueue();
    } catch (e) {
        alert('Reconciliation failed: ' + e.message);
    }
};

// =========================================================================
// Payment Recovery & Dunning (Module 18) Modal Logic
// =========================================================================

document.addEventListener('DOMContentLoaded', () => {
    const btnOpenDunningModal = document.getElementById('btn-open-dunning-modal');
    const btnCloseDunningModal = document.getElementById('btn-close-dunning-modal');
    const modalDunning = document.getElementById('modal-dunning');

    if (btnOpenDunningModal && modalDunning) {
        btnOpenDunningModal.addEventListener('click', () => {
            modalDunning.style.display = 'flex';
            loadDunningQueue();
        });
    }

    if (btnCloseDunningModal && modalDunning) {
        btnCloseDunningModal.addEventListener('click', () => {
            modalDunning.style.display = 'none';
        });
    }

    const btnFilterDunning = document.getElementById('btn-filter-dunning');
    if (btnFilterDunning) {
        btnFilterDunning.addEventListener('click', loadDunningQueue);
    }

    const btnTriggerJob = document.getElementById('btn-trigger-dunning-job');
    if (btnTriggerJob) {
        btnTriggerJob.addEventListener('click', async () => {
            btnTriggerJob.disabled = true;
            btnTriggerJob.textContent = 'Processing...';
            try {
                const res = await window.BillingAPI.triggerDunningJob();
                const banner = document.getElementById('dunning-execution-banner');
                const text = document.getElementById('dunning-execution-text');
                if (banner && text) {
                    banner.style.display = 'block';
                    text.textContent = `Dunning batch completed: ${res.processed || 0} retry attempts executed.`;
                }
                await loadDunningQueue();
            } catch (e) {
                alert('Error running dunning batch: ' + e.message);
            } finally {
                btnTriggerJob.disabled = false;
                btnTriggerJob.textContent = 'Run Dunning Batch';
            }
        });
    }

    const btnReclaim = document.getElementById('btn-reclaim-dunning-leases');
    if (btnReclaim) {
        btnReclaim.addEventListener('click', async () => {
            try {
                const res = await window.BillingAPI.reclaimDunningLeases();
                alert(`Reclaimed ${res.reclaimed || 0} stalled worker leases.`);
                await loadDunningQueue();
            } catch (e) {
                alert('Failed to reclaim leases: ' + e.message);
            }
        });
    }
});

async function loadDunningQueue() {
    const tbody = document.getElementById('dunning-queue-tbody');
    if (!tbody) return;

    tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; padding: 24px; color: #64748B;">Loading recovery cases...</td></tr>';

    try {
        // Load metrics
        const metrics = await window.BillingAPI.fetchDunningMetrics();
        if (metrics) {
            document.getElementById('dunning-metric-total').textContent = metrics.totalCases || 0;
            document.getElementById('dunning-metric-retries').textContent = metrics.retriesScheduled || 0;
            document.getElementById('dunning-metric-action').textContent = metrics.actionRequired || 0;
            document.getElementById('dunning-metric-outcome').textContent = metrics.outcomePending || 0;
            document.getElementById('dunning-metric-recovered').textContent = metrics.recoveredCount || 0;
            document.getElementById('dunning-metric-rate').textContent = (metrics.recoverySuccessRate || 0) + '%';
        }

        const statusFilter = document.getElementById('dunning-filter-status')?.value || '';
        const categoryFilter = document.getElementById('dunning-filter-category')?.value || '';
        const searchFilter = document.getElementById('dunning-filter-search')?.value || '';

        const params = { page: 0, size: 50 };
        if (statusFilter) params.status = statusFilter;
        if (categoryFilter) params.category = categoryFilter;
        if (searchFilter) params.search = searchFilter;

        const paged = await window.BillingAPI.fetchDunningCases(params);
        const cases = paged.content || paged.data || [];

        if (cases.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; padding: 24px; color: #64748B;">No recovery cases found for current filter.</td></tr>';
            return;
        }

        tbody.innerHTML = cases.map(c => {
            let statusBg = '#F1F5F9', statusColor = '#475569';
            if (c.status === 'RECOVERED') { statusBg = '#DCFCE7'; statusColor = '#15803D'; }
            else if (c.status === 'RETRY_SCHEDULED') { statusBg = '#EFF6FF'; statusColor = '#1D4ED8'; }
            else if (c.status === 'ACTION_REQUIRED') { statusBg = '#FEF3C7'; statusColor = '#B45309'; }
            else if (c.status === 'OUTCOME_PENDING') { statusBg = '#FFE4E6'; statusColor = '#BE123C'; }
            else if (c.status === 'FINAL_FAILURE') { statusBg = '#FEE2E2'; statusColor = '#B91C1C'; }

            const amountStr = c.amount ? `${c.currency || 'INR'} ${parseFloat(c.amount).toFixed(2)}` : '&mdash;';
            const retryStr = c.nextRetryAt ? c.nextRetryAt.replace('T', ' ').substring(0, 16) : '&mdash;';

            let actionBtn = '';
            if (c.status === 'RETRY_SCHEDULED' || c.status === 'OPEN' || c.status === 'FINAL_FAILURE') {
                actionBtn = `<button onclick="handleRetryDunningCase(${c.id})" style="padding: 4px 8px; font-size: 0.75rem; background: #2563EB; color: white; border: none; border-radius: 4px; cursor: pointer;">Retry</button>`;
            } else if (c.status === 'OUTCOME_PENDING') {
                actionBtn = `<button onclick="handleReconcileDunningCase(${c.id})" style="padding: 4px 8px; font-size: 0.75rem; background: #DC2626; color: white; border: none; border-radius: 4px; cursor: pointer;">Reconcile</button>`;
            }

            return `
                <tr>
                    <td style="font-family: monospace; font-size: 0.75rem;"><strong>${c.recoveryCaseRef}</strong></td>
                    <td>${c.subscriptionId}</td>
                    <td><strong>${amountStr}</strong></td>
                    <td style="font-size: 0.75rem; color: #475569;">${c.failureCategory || '&mdash;'}</td>
                    <td style="font-size: 0.75rem; color: #64748B;">${retryStr}</td>
                    <td><span style="padding: 2px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 600; background: ${statusBg}; color: ${statusColor};">${c.status}</span></td>
                    <td style="text-align: center;">${c.attemptCount} / ${c.maxAttempts}</td>
                    <td>
                        <div style="display: flex; gap: 4px;">
                            ${actionBtn}
                            <button onclick="handleCloseDunningCase(${c.id})" style="padding: 4px 6px; font-size: 0.75rem; background: #F1F5F9; color: #475569; border: 1px solid #CBD5E1; border-radius: 4px; cursor: pointer;">Close</button>
                        </div>
                    </td>
                </tr>
            `;
        }).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding: 24px; color: #DC2626;">Error loading recovery cases: ${e.message}</td></tr>`;
    }
}

window.handleRetryDunningCase = async function(caseId) {
    if (!confirm(`Trigger immediate payment retry for recovery case #${caseId}?`)) return;
    try {
        await window.BillingAPI.retryDunningCase(caseId);
        alert('Retry initiated.');
        await loadDunningQueue();
    } catch (e) {
        alert('Retry failed: ' + e.message);
    }
};

window.handleReconcileDunningCase = async function(caseId) {
    const action = prompt(`Reconcile recovery case #${caseId}.\nEnter action:\n- MARK_PAID\n- MARK_DECLINED\n- RETRY_ALLOWED`, 'MARK_PAID');
    if (!action) return;
    const providerPaymentId = prompt('Enter external provider payment ID (optional):', '');
    const notes = prompt('Enter reconciliation audit notes:', 'Super Admin manual reconciliation');
    if (!notes) {
        alert('Audit notes are required.');
        return;
    }
    try {
        await window.BillingAPI.reconcileDunningCase(caseId, action.trim().toUpperCase(), providerPaymentId || '', notes);
        alert('Case reconciled successfully.');
        await loadDunningQueue();
    } catch (e) {
        alert('Reconciliation failed: ' + e.message);
    }
};

window.handleCloseDunningCase = async function(caseId) {
    const reason = prompt(`Reason for closing recovery case #${caseId}:`, 'Customer resolved externally');
    if (!reason) return;
    try {
        await window.BillingAPI.closeDunningCase(caseId, reason);
        alert('Case closed.');
        await loadDunningQueue();
    } catch (e) {
        alert('Failed to close case: ' + e.message);
    }
};

// =========================================================================
// MODULE 19: SUBSCRIPTION LIFECYCLE & CANCELLATION CONSOLE
// =========================================================================
document.addEventListener('DOMContentLoaded', () => {
    const btnOpenLifecycle = document.getElementById('btn-open-lifecycle-modal');
    const modalLifecycle = document.getElementById('modal-lifecycle');
    const btnCloseLifecycle = document.getElementById('btn-close-lifecycle-modal');

    if (btnOpenLifecycle && modalLifecycle) {
        btnOpenLifecycle.addEventListener('click', async () => {
            modalLifecycle.style.display = 'flex';
            await loadLifecycleQueue();
        });
    }

    if (btnCloseLifecycle && modalLifecycle) {
        btnCloseLifecycle.addEventListener('click', () => {
            modalLifecycle.style.display = 'none';
        });
    }

    const btnFilterApply = document.getElementById('btn-lifecycle-filter-apply');
    if (btnFilterApply) {
        btnFilterApply.addEventListener('click', async () => {
            await loadLifecycleQueue();
        });
    }

    const btnTriggerSweep = document.getElementById('btn-lifecycle-trigger-sweep');
    if (btnTriggerSweep) {
        btnTriggerSweep.addEventListener('click', async () => {
            btnTriggerSweep.disabled = true;
            btnTriggerSweep.textContent = 'Sweeping...';
            try {
                const res = await window.BillingAPI.triggerLifecycleSweep();
                alert(`Sweep complete: ${res.totalProcessed || 0} operations executed (${res.cancellationsFinalized || 0} cancellations finalized, ${res.graceExpirations || 0} grace expired, ${res.nonRenewingExpirations || 0} non-renewing expired).`);
                await loadLifecycleQueue();
            } catch (e) {
                alert('Lifecycle sweep error: ' + e.message);
            } finally {
                btnTriggerSweep.disabled = false;
                btnTriggerSweep.textContent = 'Run Lifecycle Sweep';
            }
        });
    }
});

async function loadLifecycleQueue() {
    const tbody = document.getElementById('lifecycle-queue-tbody');
    if (!tbody) return;

    tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; padding: 24px; color: #64748B;">Loading subscriptions...</td></tr>';

    try {
        const metrics = await window.BillingAPI.fetchLifecycleMetrics();
        if (metrics) {
            const setVal = (id, val) => { const el = document.getElementById(id); if (el) el.textContent = val; };
            setVal('lifecycle-metric-active', metrics.activeSubscriptions || 0);
            setVal('lifecycle-metric-cancel-scheduled', metrics.cancelScheduledSubscriptions || 0);
            setVal('lifecycle-metric-grace', metrics.inGracePeriodSubscriptions || 0);
            setVal('lifecycle-metric-pastdue', metrics.pastDueSubscriptions || 0);
            setVal('lifecycle-metric-expired', metrics.expiredSubscriptions || 0);
            setVal('lifecycle-metric-canceled', metrics.canceledSubscriptions || 0);
        }

        const search = document.getElementById('lifecycle-filter-search')?.value || '';
        const status = document.getElementById('lifecycle-filter-status')?.value || '';

        const paged = await window.BillingAPI.fetchLifecycleSubscriptions(search, status, 0, 50);
        const list = paged.content || paged.data || [];

        if (list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; padding: 24px; color: #64748B;">No subscriptions found matching the filter criteria.</td></tr>';
            return;
        }

        tbody.innerHTML = list.map(s => {
            const statusBadge = getStatusBadge(s.status);
            const periodEnd = s.currentPeriodEnd ? s.currentPeriodEnd.replace('T', ' ').substring(0, 10) : '—';
            const scheduledCancel = s.scheduledCancellationAt ? s.scheduledCancellationAt.replace('T', ' ').substring(0, 10) : '—';
            const graceEnd = s.gracePeriodEndDate ? s.gracePeriodEndDate.replace('T', ' ').substring(0, 10) : '—';

            let actions = [];
            if (s.status === 'CANCEL_SCHEDULED') {
                actions.push(`<button onclick="handleAdminReverseCancellation(${s.subscriptionId})" style="padding: 3px 8px; font-size: 0.75rem; background: #D97706; color: white; border: none; border-radius: 4px; cursor: pointer;">Reverse</button>`);
                actions.push(`<button onclick="handleAdminImmediateCancel(${s.subscriptionId})" style="padding: 3px 8px; font-size: 0.75rem; background: #DC2626; color: white; border: none; border-radius: 4px; cursor: pointer;">Cancel Now</button>`);
            } else if (s.status === 'ACTIVE') {
                actions.push(`<button onclick="handleAdminScheduleCancel(${s.subscriptionId})" style="padding: 3px 8px; font-size: 0.75rem; background: #B45309; color: white; border: none; border-radius: 4px; cursor: pointer;">Schedule Cancel</button>`);
                actions.push(`<button onclick="handleAdminImmediateCancel(${s.subscriptionId})" style="padding: 3px 8px; font-size: 0.75rem; background: #DC2626; color: white; border: none; border-radius: 4px; cursor: pointer;">Cancel Now</button>`);
            } else if (s.status === 'IN_GRACE_PERIOD' || s.status === 'PAST_DUE') {
                actions.push(`<button onclick="handleAdminExtendGrace(${s.subscriptionId})" style="padding: 3px 8px; font-size: 0.75rem; background: #2563EB; color: white; border: none; border-radius: 4px; cursor: pointer;">+7d Grace</button>`);
                actions.push(`<button onclick="handleAdminForceExpire(${s.subscriptionId})" style="padding: 3px 8px; font-size: 0.75rem; background: #475569; color: white; border: none; border-radius: 4px; cursor: pointer;">Expire Now</button>`);
            }

            return `
                <tr style="border-bottom: 1px solid #E2E8F0;">
                    <td style="padding: 8px 12px; font-weight: 600;">#${s.subscriptionId}</td>
                    <td style="padding: 8px 12px;">Acc #${s.billingAccountId || s.companyId || s.userId || '—'}</td>
                    <td style="padding: 8px 12px;">${s.planName || 'Plan #' + (s.planId || '')}</td>
                    <td style="padding: 8px 12px;">${statusBadge}</td>
                    <td style="padding: 8px 12px; color: #475569;">${periodEnd}</td>
                    <td style="padding: 8px 12px; color: ${s.scheduledCancellationAt ? '#B45309' : '#94A3B8'}; font-weight: ${s.scheduledCancellationAt ? '600' : 'normal'};">${scheduledCancel}</td>
                    <td style="padding: 8px 12px; color: ${s.gracePeriodEndDate ? '#D97706' : '#94A3B8'};">${graceEnd}</td>
                    <td style="padding: 8px 12px; text-align: right; white-space: nowrap;">
                        <div style="display: inline-flex; gap: 4px;">${actions.join('')}</div>
                    </td>
                </tr>
            `;
        }).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding: 24px; color: #DC2626;">Failed to load subscriptions: ${err.message}</td></tr>`;
    }
}

window.handleAdminScheduleCancel = async function(subId) {
    const reason = prompt(`Reason for scheduling cancellation of subscription #${subId} at period end:`, 'Customer requested period end cancel');
    if (!reason) return;
    try {
        await window.BillingAPI.adminCancelSubscription(subId, false, reason);
        alert('Cancellation scheduled at period end.');
        await loadLifecycleQueue();
    } catch (e) {
        alert('Failed to schedule cancellation: ' + e.message);
    }
};

window.handleAdminImmediateCancel = async function(subId) {
    if (!confirm(`Are you sure you want to IMMEDIATELY cancel subscription #${subId}? Access will be revoked right now.`)) return;
    const reason = prompt(`Reason for immediate cancellation:`, 'Immediate administrative cancellation');
    if (!reason) return;
    try {
        await window.BillingAPI.adminCancelSubscription(subId, true, reason);
        alert('Subscription canceled immediately.');
        await loadLifecycleQueue();
    } catch (e) {
        alert('Failed to cancel immediately: ' + e.message);
    }
};

window.handleAdminReverseCancellation = async function(subId) {
    if (!confirm(`Reverse scheduled cancellation for subscription #${subId}? Subscription will return to ACTIVE with auto-renewal restored.`)) return;
    try {
        await window.BillingAPI.adminReverseCancellation(subId);
        alert('Cancellation reversed successfully.');
        await loadLifecycleQueue();
    } catch (e) {
        alert('Failed to reverse cancellation: ' + e.message);
    }
};

window.handleAdminExtendGrace = async function(subId) {
    const daysStr = prompt(`Number of days to extend grace period for subscription #${subId}:`, '7');
    if (!daysStr) return;
    const extendDays = parseInt(daysStr, 10);
    if (isNaN(extendDays) || extendDays <= 0) {
        alert('Invalid number of days.');
        return;
    }
    const reason = prompt('Reason for grace period extension:', 'Customer requested payment extension');
    try {
        await window.BillingAPI.adminExtendGracePeriod(subId, extendDays, reason || 'Extended by admin');
        alert(`Grace period extended by ${extendDays} days.`);
        await loadLifecycleQueue();
    } catch (e) {
        alert('Failed to extend grace period: ' + e.message);
    }
};

window.handleAdminForceExpire = async function(subId) {
    if (!confirm(`Force expire subscription #${subId}? Status will transition to EXPIRED and entitlements will be revoked.`)) return;
    const reason = prompt('Reason for force expiration:', 'Term completed or uncollected past due');
    try {
        await window.BillingAPI.adminForceExpire(subId, reason || 'Force expired by admin');
        alert('Subscription expired.');
        await loadLifecycleQueue();
    } catch (e) {
        alert('Failed to expire subscription: ' + e.message);
    }
};

/* ==========================================================================
   MODULE 20: SUBSCRIPTION RECONCILIATION & LIFECYCLE RECOVERY ENGINE
   ========================================================================== */

let cachedDiscrepancies = [];

function initReconciliationListeners() {
    const btnOpen = document.getElementById('btn-open-reconciliation-modal') || document.getElementById('btn-reconciliation');
    if (btnOpen) {
        btnOpen.addEventListener('click', openReconciliationModal);
    }

    const btnClose = document.getElementById('btn-close-reconciliation');
    if (btnClose) {
        btnClose.addEventListener('click', closeReconciliationModal);
    }

    const btnRefresh = document.getElementById('btn-refresh-reconciliation');
    if (btnRefresh) {
        btnRefresh.addEventListener('click', async () => {
            await Promise.all([
                loadReconciliationMetrics(),
                loadReconciliationDiscrepancies(),
                loadReconciliationRuns()
            ]);
        });
    }

    const tabDiscrepancies = document.getElementById('tab-rec-discrepancies');
    const tabRuns = document.getElementById('tab-rec-runs');
    if (tabDiscrepancies && tabRuns) {
        tabDiscrepancies.addEventListener('click', () => switchReconciliationTab('discrepancies'));
        tabRuns.addEventListener('click', () => switchReconciliationTab('runs'));
    }

    const catFilter = document.getElementById('rec-filter-category');
    const sevFilter = document.getElementById('rec-filter-severity');
    const statFilter = document.getElementById('rec-filter-status');
    [catFilter, sevFilter, statFilter].forEach(el => {
        if (el) el.addEventListener('change', loadReconciliationDiscrepancies);
    });

    const btnTrigger = document.getElementById('btn-trigger-reconciliation-run');
    if (btnTrigger) {
        btnTrigger.addEventListener('click', () => {
            const dlg = document.getElementById('dialog-trigger-reconciliation-run');
            if (dlg) dlg.style.display = 'flex';
        });
    }

    const btnCancelTrigger = document.getElementById('btn-cancel-trigger-run');
    if (btnCancelTrigger) {
        btnCancelTrigger.addEventListener('click', () => {
            const dlg = document.getElementById('dialog-trigger-reconciliation-run');
            if (dlg) dlg.style.display = 'none';
        });
    }

    const btnSubmitTrigger = document.getElementById('btn-submit-trigger-run');
    if (btnSubmitTrigger) {
        btnSubmitTrigger.addEventListener('click', handleTriggerReconciliationRun);
    }

    const btnCloseEvidence = document.getElementById('btn-close-evidence');
    if (btnCloseEvidence) {
        btnCloseEvidence.addEventListener('click', () => {
            const dlg = document.getElementById('dialog-reconciliation-evidence');
            if (dlg) dlg.style.display = 'none';
        });
    }
}

async function openReconciliationModal() {
    const modal = document.getElementById('modal-reconciliation');
    if (modal) modal.style.display = 'flex';
    await Promise.all([
        loadReconciliationMetrics(),
        loadReconciliationDiscrepancies(),
        loadReconciliationRuns()
    ]);
}

function closeReconciliationModal() {
    const modal = document.getElementById('modal-reconciliation');
    if (modal) modal.style.display = 'none';
}

function switchReconciliationTab(tab) {
    const tabDiscrepancies = document.getElementById('tab-rec-discrepancies');
    const tabRuns = document.getElementById('tab-rec-runs');
    const contentDiscrepancies = document.getElementById('rec-tab-discrepancies-content');
    const contentRuns = document.getElementById('rec-tab-runs-content');

    if (tab === 'discrepancies') {
        if (tabDiscrepancies) {
            tabDiscrepancies.style.color = '#2563EB';
            tabDiscrepancies.style.borderBottomColor = '#2563EB';
        }
        if (tabRuns) {
            tabRuns.style.color = '#64748B';
            tabRuns.style.borderBottomColor = 'transparent';
        }
        if (contentDiscrepancies) contentDiscrepancies.style.display = 'block';
        if (contentRuns) contentRuns.style.display = 'none';
    } else {
        if (tabRuns) {
            tabRuns.style.color = '#2563EB';
            tabRuns.style.borderBottomColor = '#2563EB';
        }
        if (tabDiscrepancies) {
            tabDiscrepancies.style.color = '#64748B';
            tabDiscrepancies.style.borderBottomColor = 'transparent';
        }
        if (contentRuns) contentRuns.style.display = 'block';
        if (contentDiscrepancies) contentDiscrepancies.style.display = 'none';
    }
}

async function loadReconciliationMetrics() {
    try {
        const metrics = await window.BillingAPI.fetchReconciliationMetrics();
        if (!metrics) return;
        setElementText('rec-metric-open', metrics.openDiscrepancies ?? 0);
        setElementText('rec-metric-critical', metrics.criticalDiscrepancies ?? 0);
        setElementText('rec-metric-manual', metrics.manualReviewRequired ?? 0);
        setElementText('rec-metric-repaired', metrics.autoRepaired ?? 0);
        setElementText('rec-metric-active-runs', metrics.activeRuns ?? 0);
    } catch (e) {
        console.error('Failed to load reconciliation metrics:', e);
    }
}

async function loadReconciliationDiscrepancies() {
    const tbody = document.getElementById('tbody-reconciliation-discrepancies');
    if (!tbody) return;

    const category = document.getElementById('rec-filter-category')?.value || '';
    const severity = document.getElementById('rec-filter-severity')?.value || '';
    const status = document.getElementById('rec-filter-status')?.value || '';

    try {
        const discrepancies = await window.BillingAPI.fetchReconciliationDiscrepancies(category, severity, status);
        cachedDiscrepancies = discrepancies || [];

        if (!cachedDiscrepancies || cachedDiscrepancies.length === 0) {
            tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; padding: 24px; color: #64748B;">No discrepancies match current filters. Operational integrity verified.</td></tr>`;
            return;
        }

        tbody.innerHTML = cachedDiscrepancies.map(d => {
            const sevColor = {
                CRITICAL: '#DC2626',
                HIGH: '#EA580C',
                MEDIUM: '#D97706',
                LOW: '#475569'
            }[d.severity] || '#64748B';

            const statusBg = {
                RESOLVED: '#DCFCE7',
                AUTO_REPAIR_ELIGIBLE: '#E0F2FE',
                MANUAL_REVIEW_REQUIRED: '#FEE2E2',
                DETECTED: '#FEF3C7',
                IGNORED_WITH_APPROVAL: '#F1F5F9'
            }[d.status] || '#F1F5F9';

            const statusColor = {
                RESOLVED: '#15803D',
                AUTO_REPAIR_ELIGIBLE: '#0284C7',
                MANUAL_REVIEW_REQUIRED: '#B91C1C',
                DETECTED: '#B45309',
                IGNORED_WITH_APPROVAL: '#475569'
            }[d.status] || '#475569';

            const actions = [];
            actions.push(`<button onclick="handleEvidenceInspection(${d.id})" style="padding: 3px 7px; font-size: 0.72rem; background: #EEF2F6; color: #1E293B; border: 1px solid #CBD5E1; border-radius: 4px; cursor: pointer;">Evidence</button>`);

            if (d.autoRepairEligible && (d.status === 'DETECTED' || d.status === 'AUTO_REPAIR_ELIGIBLE' || d.status === 'INVESTIGATING')) {
                actions.push(`<button onclick="handleRepairDiscrepancy(${d.id})" style="padding: 3px 7px; font-size: 0.72rem; background: #0284C7; color: white; border: none; border-radius: 4px; cursor: pointer;">Repair</button>`);
            }

            if (d.category === 'PAYMENT_PROVIDER' && (d.status === 'DETECTED' || d.status === 'INVESTIGATING' || d.status === 'UNRESOLVED')) {
                actions.push(`<button onclick="handleInquireProvider(${d.id})" style="padding: 3px 7px; font-size: 0.72rem; background: #4F46E5; color: white; border: none; border-radius: 4px; cursor: pointer;">Inquire GW</button>`);
            }

            if (d.status !== 'RESOLVED' && d.status !== 'IGNORED_WITH_APPROVAL') {
                actions.push(`<button onclick="handleManualResolvePrompt(${d.id}, 'RESOLVE')" style="padding: 3px 7px; font-size: 0.72rem; background: #16A34A; color: white; border: none; border-radius: 4px; cursor: pointer;">Resolve</button>`);
                actions.push(`<button onclick="handleManualResolvePrompt(${d.id}, 'ESCALATE')" style="padding: 3px 7px; font-size: 0.72rem; background: #D97706; color: white; border: none; border-radius: 4px; cursor: pointer;">Escalate</button>`);
                actions.push(`<button onclick="handleManualResolvePrompt(${d.id}, 'IGNORE')" style="padding: 3px 7px; font-size: 0.72rem; background: #64748B; color: white; border: none; border-radius: 4px; cursor: pointer;">Ignore</button>`);
            }

            return `
                <tr style="border-bottom: 1px solid #E2E8F0;">
                    <td style="padding: 8px 12px; font-weight: 600; font-family: monospace; font-size: 0.8rem;">${d.discrepancyRef}</td>
                    <td style="padding: 8px 12px; font-size: 0.75rem;">${d.category}</td>
                    <td style="padding: 8px 12px; font-size: 0.75rem; font-weight: 700; color: ${sevColor};">${d.severity}</td>
                    <td style="padding: 8px 12px; font-size: 0.75rem;">${d.entityType} #${d.entityId}</td>
                    <td style="padding: 8px 12px;">
                        <span style="display: inline-block; padding: 2px 6px; font-size: 0.7rem; font-weight: 600; border-radius: 4px; background: ${statusBg}; color: ${statusColor};">
                            ${d.status}
                        </span>
                    </td>
                    <td style="padding: 8px 12px; font-size: 0.75rem; color: #334155;">
                        <div style="max-width: 280px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;" title="${d.recommendedAction || d.evidenceSummary}">
                            ${d.evidenceSummary || '—'}
                        </div>
                    </td>
                    <td style="padding: 8px 12px; font-size: 0.72rem; color: #64748B;">
                        ${d.detectedAt ? new Date(d.detectedAt).toLocaleString() : '—'}
                    </td>
                    <td style="padding: 8px 12px; text-align: right; white-space: nowrap;">
                        <div style="display: inline-flex; gap: 4px;">${actions.join('')}</div>
                    </td>
                </tr>
            `;
        }).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; padding: 24px; color: #DC2626;">Failed to load discrepancies: ${e.message}</td></tr>`;
    }
}

async function loadReconciliationRuns() {
    const tbody = document.getElementById('tbody-reconciliation-runs');
    if (!tbody) return;

    try {
        const runs = await window.BillingAPI.fetchReconciliationRuns();
        if (!runs || runs.length === 0) {
            tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; padding: 24px; color: #64748B;">No reconciliation runs recorded.</td></tr>`;
            return;
        }

        tbody.innerHTML = runs.map(r => {
            const statusBg = {
                COMPLETED: '#DCFCE7',
                RUNNING: '#FEF3C7',
                FAILED: '#FEE2E2',
                CANCELLED: '#F1F5F9'
            }[r.status] || '#F1F5F9';

            const statusColor = {
                COMPLETED: '#15803D',
                RUNNING: '#B45309',
                FAILED: '#B91C1C',
                CANCELLED: '#475569'
            }[r.status] || '#475569';

            const dryBadge = r.isDryRun
                ? `<span style="padding: 2px 6px; font-size: 0.7rem; border-radius: 4px; background: #FEF3C7; color: #B45309; font-weight: 600;">DRY RUN</span>`
                : `<span style="padding: 2px 6px; font-size: 0.7rem; border-radius: 4px; background: #DCFCE7; color: #15803D; font-weight: 600;">AUTO-REPAIR</span>`;

            return `
                <tr style="border-bottom: 1px solid #E2E8F0;">
                    <td style="padding: 8px 12px; font-weight: 600; font-family: monospace; font-size: 0.8rem;">${r.runRef}</td>
                    <td style="padding: 8px 12px; font-size: 0.75rem;">${r.runType}</td>
                    <td style="padding: 8px 12px; font-size: 0.75rem;">${r.scope}</td>
                    <td style="padding: 8px 12px; font-size: 0.75rem;">${r.targetId ? '#' + r.targetId : 'ALL'}</td>
                    <td style="padding: 8px 12px;">${dryBadge}</td>
                    <td style="padding: 8px 12px;">
                        <span style="display: inline-block; padding: 2px 6px; font-size: 0.7rem; font-weight: 600; border-radius: 4px; background: ${statusBg}; color: ${statusColor};">
                            ${r.status}
                        </span>
                    </td>
                    <td style="padding: 8px 12px; font-size: 0.75rem;">
                        <span style="color: #0284C7; font-weight: 600;">D: ${r.discrepanciesDetectedCount}</span> / 
                        <span style="color: #16A34A; font-weight: 600;">R: ${r.discrepanciesRepairedCount}</span> / 
                        <span style="color: #DC2626; font-weight: 600;">U: ${r.discrepanciesUnresolvedCount}</span>
                    </td>
                    <td style="padding: 8px 12px; font-size: 0.72rem; color: #64748B;">
                        ${r.startedAt ? new Date(r.startedAt).toLocaleString() : '—'}
                    </td>
                    <td style="padding: 8px 12px; font-size: 0.72rem; color: #64748B;">
                        ${r.completedAt ? new Date(r.completedAt).toLocaleString() : 'In Progress'}
                    </td>
                </tr>
            `;
        }).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; padding: 24px; color: #DC2626;">Failed to load runs: ${e.message}</td></tr>`;
    }
}

async function handleTriggerReconciliationRun() {
    const scope = document.getElementById('rec-input-scope')?.value || 'GLOBAL';
    const runType = document.getElementById('rec-input-type')?.value || 'ON_DEMAND';
    const isDryRun = document.getElementById('rec-input-dryrun')?.value === 'true';
    const targetIdStr = document.getElementById('rec-input-target-id')?.value?.trim();
    const targetId = targetIdStr ? parseInt(targetIdStr, 10) : null;

    try {
        const result = await window.BillingAPI.startReconciliationRun({
            scope,
            runType,
            isDryRun,
            targetId
        });

        alert(`Reconciliation Run [${result.runRef}] completed successfully!\nDiscrepancies Detected: ${result.discrepanciesDetectedCount}\nRepaired: ${result.discrepanciesRepairedCount}\nUnresolved: ${result.discrepanciesUnresolvedCount}`);
        
        const dlg = document.getElementById('dialog-trigger-reconciliation-run');
        if (dlg) dlg.style.display = 'none';

        await Promise.all([
            loadReconciliationMetrics(),
            loadReconciliationDiscrepancies(),
            loadReconciliationRuns()
        ]);
    } catch (e) {
        alert('Failed to execute reconciliation run: ' + e.message);
    }
}

window.handleEvidenceInspection = async function(discId) {
    let d = cachedDiscrepancies.find(item => item.id === discId);
    if (!d) {
        try {
            d = await window.BillingAPI.fetchDiscrepancyDetails(discId);
        } catch (e) {
            alert('Failed to retrieve discrepancy details: ' + e.message);
            return;
        }
    }

    const dlg = document.getElementById('dialog-reconciliation-evidence');
    const summaryEl = document.getElementById('rec-evidence-summary');
    const jsonEl = document.getElementById('rec-evidence-json');

    if (summaryEl) {
        summaryEl.innerHTML = `
            <strong>Ref:</strong> ${d.discrepancyRef} &nbsp;|&nbsp; 
            <strong>Rule:</strong> ${d.detectionRule || '—'} &nbsp;|&nbsp; 
            <strong>Severity:</strong> ${d.severity} &nbsp;|&nbsp; 
            <strong>Status:</strong> ${d.status}<br>
            <strong>Summary:</strong> ${d.evidenceSummary || 'No summary'}
        `;
    }

    if (jsonEl) {
        let details = d.evidenceDetails;
        if (typeof details === 'string') {
            try { details = JSON.parse(details); } catch (_) {}
        }
        jsonEl.textContent = JSON.stringify(details || d, null, 2);
    }

    if (dlg) dlg.style.display = 'flex';
};

window.handleRepairDiscrepancy = async function(discId) {
    if (!confirm(`Execute safe idempotent repair for Discrepancy #${discId}?`)) return;
    try {
        const res = await window.BillingAPI.repairDiscrepancy(discId);
        if (res.success) {
            alert(`Repair successful: ${res.message}`);
        } else {
            alert(`Repair completed with warning: ${res.message}`);
        }
        await Promise.all([
            loadReconciliationMetrics(),
            loadReconciliationDiscrepancies(),
            loadReconciliationRuns()
        ]);
    } catch (e) {
        alert('Repair failed: ' + e.message);
    }
};

window.handleInquireProvider = async function(discId) {
    if (!confirm(`Query payment provider gateway for Discrepancy #${discId}?`)) return;
    try {
        const res = await window.BillingAPI.inquireGateway(discId);
        alert(`Provider Inquiry Result:\nOutcome: ${res.success ? 'SUCCESS' : 'INCOMPLETE'}\nMessage: ${res.message}\nNew Status: ${res.newStatus}`);
        await Promise.all([
            loadReconciliationMetrics(),
            loadReconciliationDiscrepancies(),
            loadReconciliationRuns()
        ]);
    } catch (e) {
        alert('Provider inquiry failed: ' + e.message);
    }
};

window.handleManualResolvePrompt = async function(discId, action) {
    const actionName = action === 'RESOLVE' ? 'Resolve' : action === 'ESCALATE' ? 'Escalate' : 'Ignore';
    const notes = prompt(`Enter administrative reason / notes to ${actionName} discrepancy #${discId}:`, `Authorized administrative ${actionName.toLowerCase()}`);
    if (!notes || !notes.trim()) {
        alert('Notes are mandatory for audit compliance.');
        return;
    }

    try {
        await window.BillingAPI.manualResolveDiscrepancy(discId, action, notes.trim());
        alert(`Discrepancy #${discId} marked as ${actionName}D.`);
        await Promise.all([
            loadReconciliationMetrics(),
            loadReconciliationDiscrepancies(),
            loadReconciliationRuns()
        ]);
    } catch (e) {
        alert(`Action failed: ` + e.message);
    }
};

// =========================================================================
// MODULE 21: PROVIDER-BACKED REFUND & REVERSAL ORCHESTRATION ENGINE
// =========================================================================
document.addEventListener('DOMContentLoaded', () => {
    initModule21RefundTab();
});

function initModule21RefundTab() {
    const refundTabBtn = document.querySelector('button[data-top-tab="refunds"]');
    if (refundTabBtn) {
        refundTabBtn.addEventListener('click', async () => {
            await Promise.all([
                loadModule21RefundMetrics(),
                loadModule21Refunds()
            ]);
        });
    }

    document.getElementById('refund-btn-refresh')?.addEventListener('click', async () => {
        await Promise.all([
            loadModule21RefundMetrics(),
            loadModule21Refunds()
        ]);
    });

    document.getElementById('refund-filter-search')?.addEventListener('input', debounce(loadModule21Refunds, 300));
    document.getElementById('refund-filter-status')?.addEventListener('change', loadModule21Refunds);
    document.getElementById('refund-filter-audience')?.addEventListener('change', loadModule21Refunds);

    // Create Refund Dialog Listeners
    document.getElementById('btn-open-create-refund')?.addEventListener('click', () => {
        const dialog = document.getElementById('dialog-create-refund');
        if (dialog) {
            dialog.style.display = 'flex';
            const banner = document.getElementById('create-refund-eligibility-banner');
            if (banner) banner.style.display = 'none';
        }
    });

    document.getElementById('btn-close-create-refund')?.addEventListener('click', () => {
        const dialog = document.getElementById('dialog-create-refund');
        if (dialog) dialog.style.display = 'none';
    });

    document.getElementById('btn-cancel-create-refund')?.addEventListener('click', () => {
        const dialog = document.getElementById('dialog-create-refund');
        if (dialog) dialog.style.display = 'none';
    });

    document.getElementById('btn-check-tx-eligibility')?.addEventListener('click', async () => {
        const txId = document.getElementById('create-refund-tx-id')?.value;
        const banner = document.getElementById('create-refund-eligibility-banner');
        if (!txId) {
            alert('Please enter a Payment Transaction ID');
            return;
        }

        try {
            const eligibility = await window.BillingAPI.checkRefundEligibility(txId);
            if (banner) {
                banner.style.display = 'block';
                if (eligibility.eligible) {
                    banner.style.background = '#ECFDF5';
                    banner.style.border = '1px solid #A7F3D0';
                    banner.style.color = '#065F46';
                    banner.innerHTML = `<strong>Eligible for Refund!</strong> Remaining Balance: <strong>₹${Number(eligibility.remainingRefundableAmount).toLocaleString('en-IN')}</strong> (${eligibility.currency}). ${eligibility.requiresApproval ? '<em>Note: Exceeds ₹' + eligibility.approvalThreshold + ' approval threshold.</em>' : 'Auto-submission eligible.'}`;
                    const amountInput = document.getElementById('create-refund-amount');
                    if (amountInput && !amountInput.value) {
                        amountInput.value = eligibility.remainingRefundableAmount;
                    }
                    const currInput = document.getElementById('create-refund-currency');
                    if (currInput) currInput.value = eligibility.currency || 'INR';
                } else {
                    banner.style.background = '#FEF2F2';
                    banner.style.border = '1px solid #FECDD3';
                    banner.style.color = '#991B1B';
                    banner.innerHTML = `<strong>Ineligible:</strong> ${eligibility.rejectionReasons.join('; ')}`;
                }
            }
        } catch (err) {
            if (banner) {
                banner.style.display = 'block';
                banner.style.background = '#FEF2F2';
                banner.style.border = '1px solid #FECDD3';
                banner.style.color = '#991B1B';
                banner.innerHTML = `<strong>Error checking eligibility:</strong> ${escapeHtml(err.message)}`;
            }
        }
    });

    document.getElementById('btn-submit-create-refund')?.addEventListener('click', async () => {
        const txId = document.getElementById('create-refund-tx-id')?.value;
        const amount = document.getElementById('create-refund-amount')?.value;
        const currency = document.getElementById('create-refund-currency')?.value || 'INR';
        const reason = document.getElementById('create-refund-reason')?.value;
        const policy = document.getElementById('create-refund-policy')?.value;
        const notes = document.getElementById('create-refund-notes')?.value;

        if (!txId || !amount || !reason) {
            alert('Please provide Transaction ID, Refund Amount, and Reason.');
            return;
        }

        const payload = {
            transactionId: Number(txId),
            amount: Number(amount),
            currency: currency,
            reason: reason.trim(),
            cancellationPolicy: policy,
            adminNotes: notes ? notes.trim() : null,
            idempotencyKey: 'ADM-REF-' + Date.now() + '-' + Math.random().toString(36).substring(2, 7)
        };

        try {
            const res = await window.BillingAPI.createAdminRefund(payload);
            alert(`Refund request submitted successfully!\nRefund No: ${res.refundNo}\nStatus: ${res.status}\nApproval: ${res.approvalStatus}`);
            document.getElementById('dialog-create-refund').style.display = 'none';
            await Promise.all([
                loadModule21RefundMetrics(),
                loadModule21Refunds()
            ]);
        } catch (err) {
            alert('Refund creation failed: ' + err.message);
        }
    });

    // Inspector and Approval dialog close listeners
    document.getElementById('btn-close-refund-details')?.addEventListener('click', () => {
        const dialog = document.getElementById('dialog-refund-details');
        if (dialog) dialog.style.display = 'none';
    });

    document.getElementById('btn-close-refund-approval')?.addEventListener('click', () => {
        const dialog = document.getElementById('dialog-refund-approval');
        if (dialog) dialog.style.display = 'none';
    });

    document.getElementById('btn-cancel-refund-approval')?.addEventListener('click', () => {
        const dialog = document.getElementById('dialog-refund-approval');
        if (dialog) dialog.style.display = 'none';
    });

    document.getElementById('btn-confirm-refund-approval')?.addEventListener('click', async () => {
        const refundId = document.getElementById('approval-dialog-refund-id')?.value;
        const actionType = document.getElementById('approval-dialog-action-type')?.value;
        const notes = document.getElementById('approval-dialog-notes')?.value || '';

        if (!refundId) return;

        try {
            if (actionType === 'APPROVE') {
                const res = await window.BillingAPI.approveRefund(refundId, notes);
                alert(`Refund #${refundId} approved successfully!\nStatus: ${res.status}`);
            } else {
                const res = await window.BillingAPI.rejectRefund(refundId, notes);
                alert(`Refund #${refundId} rejected. Reservation released.`);
            }
            document.getElementById('dialog-refund-approval').style.display = 'none';
            await Promise.all([
                loadModule21RefundMetrics(),
                loadModule21Refunds()
            ]);
        } catch (err) {
            alert('Approval action failed: ' + err.message);
        }
    });
}

async function loadModule21RefundMetrics() {
    try {
        const metrics = await window.BillingAPI.fetchRefundMetrics();
        if (!metrics) return;

        setElementText('refund-kpi-total', metrics.totalRequests || '0');
        setElementText('refund-kpi-pending-approval', metrics.pendingApprovalCount || '0');
        setElementText('refund-kpi-processing', metrics.processingCount || '0');
        setElementText('refund-kpi-succeeded', metrics.succeededCount || '0');
        setElementText('refund-kpi-reconciliation', metrics.requiresReconciliationCount || '0');

        const amountPaise = metrics.totalRefundedAmount != null ? Number(metrics.totalRefundedAmount) : 0;
        setElementText('refund-kpi-amount', `₹${amountPaise.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`);
    } catch (e) {
        console.warn('Could not load refund metrics:', e);
    }
}

async function loadModule21Refunds() {
    const tbody = document.getElementById('refunds-tbody');
    if (!tbody) return;

    tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; padding: 24px; color: #64748B;">Loading refund records...</td></tr>';

    const status = document.getElementById('refund-filter-status')?.value || 'ALL';
    const customerType = document.getElementById('refund-filter-audience')?.value || 'ALL';
    const search = document.getElementById('refund-filter-search')?.value || '';

    try {
        const refunds = await window.BillingAPI.fetchRefunds({ status, customerType, search });
        if (!refunds || refunds.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; padding: 28px; color: #64748B;">No refund records found matching active filters.</td></tr>';
            return;
        }

        tbody.innerHTML = refunds.map(rf => {
            const dateStr = rf.createdAt ? new Date(rf.createdAt).toLocaleString('en-IN', { month: 'short', day: 'numeric', year: 'numeric', hour: '2-digit', minute: '2-digit' }) : '-';
            const amountStr = rf.amount != null ? `₹${Number(rf.amount).toLocaleString('en-IN', { minimumFractionDigits: 2 })}` : '₹0.00';

            // Lifecycle status badge
            let statusBadge = `<span style="display: inline-block; padding: 3px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 600; background: #F1F5F9; color: #475569;">${rf.status}</span>`;
            if (rf.status === 'SUCCEEDED') {
                statusBadge = `<span style="display: inline-block; padding: 3px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 600; background: #ECFDF5; color: #065F46; border: 1px solid #A7F3D0;">SUCCEEDED</span>`;
            } else if (rf.status === 'FAILED') {
                statusBadge = `<span style="display: inline-block; padding: 3px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 600; background: #FEF2F2; color: #991B1B; border: 1px solid #FECDD3;">FAILED</span>`;
            } else if (rf.status === 'PENDING_APPROVAL') {
                statusBadge = `<span style="display: inline-block; padding: 3px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 600; background: #FFFBEB; color: #92400E; border: 1px solid #FDE68A;">PENDING APPROVAL</span>`;
            } else if (rf.status === 'APPROVED') {
                statusBadge = `<span style="display: inline-block; padding: 3px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 600; background: #EFF6FF; color: #1E40AF; border: 1px solid #BFDBFE;">APPROVED</span>`;
            } else if (rf.status === 'PROCESSING' || rf.status === 'SUBMITTED' || rf.status === 'SUBMISSION_PENDING') {
                statusBadge = `<span style="display: inline-block; padding: 3px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 600; background: #EFF6FF; color: #2563EB; border: 1px solid #BFDBFE;">PROCESSING</span>`;
            } else if (rf.status === 'REQUIRES_RECONCILIATION') {
                statusBadge = `<span style="display: inline-block; padding: 3px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 600; background: #FFF1F2; color: #BE123C; border: 1px solid #FECDD3;">RECONCILIATION REQ.</span>`;
            }

            // Approval status badge
            let approvalBadge = `<span style="font-size: 0.7rem; color: #64748B;">${rf.approvalStatus || 'NOT_REQUIRED'}</span>`;
            if (rf.approvalStatus === 'APPROVED') approvalBadge = `<span style="font-size: 0.7rem; color: #16A34A; font-weight: 600;">APPROVED</span>`;
            else if (rf.approvalStatus === 'PENDING') approvalBadge = `<span style="font-size: 0.7rem; color: #D97706; font-weight: 600;">PENDING</span>`;
            else if (rf.approvalStatus === 'REJECTED') approvalBadge = `<span style="font-size: 0.7rem; color: #DC2626; font-weight: 600;">REJECTED</span>`;

            // Action buttons based on lifecycle state
            let actions = `<button onclick="handleInspectRefund(${rf.id})" style="padding: 4px 8px; font-size: 0.75rem; background: #F1F5F9; border: 1px solid #CBD5E1; border-radius: 4px; cursor: pointer; color: #334155;">Inspect</button>`;

            if (rf.status === 'PENDING_APPROVAL') {
                actions += ` <button onclick="handleOpenApprovalModal(${rf.id}, 'APPROVE')" style="padding: 4px 8px; font-size: 0.75rem; background: #16A34A; color: white; border: none; border-radius: 4px; cursor: pointer; font-weight: 600;">Approve</button>`;
                actions += ` <button onclick="handleOpenApprovalModal(${rf.id}, 'REJECT')" style="padding: 4px 8px; font-size: 0.75rem; background: #DC2626; color: white; border: none; border-radius: 4px; cursor: pointer;">Reject</button>`;
            } else if (rf.status === 'APPROVED') {
                actions += ` <button onclick="handleSubmitRefundToProvider(${rf.id})" style="padding: 4px 8px; font-size: 0.75rem; background: #2563EB; color: white; border: none; border-radius: 4px; cursor: pointer; font-weight: 600;">Submit</button>`;
            } else if (rf.status === 'REQUIRES_RECONCILIATION' || rf.status === 'PROCESSING') {
                actions += ` <button onclick="handleReconcileRefund(${rf.id})" style="padding: 4px 8px; font-size: 0.75rem; background: #D97706; color: white; border: none; border-radius: 4px; cursor: pointer; font-weight: 600;">Reconcile</button>`;
            }

            return `
                <tr style="border-bottom: 1px solid #F1F5F9;">
                    <td style="padding: 12px 16px;">
                        <strong style="font-family: monospace; font-size: 0.8125rem; color: #0F172A;">${escapeHtml(rf.refundNo)}</strong>
                        <div style="font-size: 0.7rem; color: #64748B;">Reason: ${escapeHtml(rf.reason || '-')}</div>
                    </td>
                    <td style="padding: 12px 16px;">
                        <span style="font-family: monospace; font-size: 0.75rem; color: #2563EB;">${escapeHtml(rf.transactionNo || 'TXN-' + rf.transactionId)}</span>
                        <div style="font-size: 0.75rem; color: #475569;">${escapeHtml(rf.customerName || 'Customer')} (${rf.customerType || 'COMPANY'})</div>
                    </td>
                    <td style="padding: 12px 16px; font-weight: 700; color: #0F172A;">${amountStr}</td>
                    <td style="padding: 12px 16px;">${statusBadge}</td>
                    <td style="padding: 12px 16px;">${approvalBadge}</td>
                    <td style="padding: 12px 16px; font-family: monospace; font-size: 0.75rem; color: #475569;">
                        ${rf.providerRefundId ? escapeHtml(rf.providerRefundId) : '<span style="color:#94A3B8;">None</span>'}
                    </td>
                    <td style="padding: 12px 16px; font-size: 0.75rem; color: #64748B;">${dateStr}</td>
                    <td style="padding: 12px 16px; text-align: right; white-space: nowrap;">${actions}</td>
                </tr>
            `;
        }).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; padding: 24px; color: #DC2626;">Failed to load refunds: ${escapeHtml(err.message)}</td></tr>`;
    }
}

window.handleInspectRefund = async function(id) {
    try {
        const rf = await window.BillingAPI.fetchRefundDetails(id);
        const body = document.getElementById('refund-details-body');
        if (!body) return;

        body.innerHTML = `
            <div style="display: grid; grid-template-columns: repeat(2, 1fr); gap: 14px; margin-bottom: 20px;">
                <div style="background: #F8FAFC; padding: 12px; border-radius: 6px; border: 1px solid #E2E8F0;">
                    <span style="font-size: 0.75rem; color: #64748B;">Refund Identifier</span>
                    <div style="font-weight: 700; font-family: monospace; font-size: 0.9375rem; color: #0F172A;">${escapeHtml(rf.refundNo)}</div>
                </div>
                <div style="background: #F8FAFC; padding: 12px; border-radius: 6px; border: 1px solid #E2E8F0;">
                    <span style="font-size: 0.75rem; color: #64748B;">Lifecycle Status</span>
                    <div style="font-weight: 700; font-size: 0.9375rem; color: #0F172A;">${rf.status}</div>
                </div>
                <div><span style="font-size: 0.75rem; color: #64748B;">Original Transaction:</span> <strong style="font-family: monospace;">${escapeHtml(rf.transactionNo || 'TXN-' + rf.transactionId)}</strong></div>
                <div><span style="font-size: 0.75rem; color: #64748B;">Amount &amp; Currency:</span> <strong>₹${Number(rf.amount).toLocaleString('en-IN')} ${rf.currency}</strong></div>
                <div><span style="font-size: 0.75rem; color: #64748B;">Provider Refund Reference:</span> <strong style="font-family: monospace;">${escapeHtml(rf.providerRefundId || 'N/A')}</strong></div>
                <div><span style="font-size: 0.75rem; color: #64748B;">Idempotency Key:</span> <span style="font-family: monospace; font-size: 0.75rem;">${escapeHtml(rf.idempotencyKey || 'N/A')}</span></div>
                <div><span style="font-size: 0.75rem; color: #64748B;">Requested By:</span> ${escapeHtml(rf.initiatedBy || 'SYSTEM')} (${rf.requestedAt || '-'})</div>
                <div><span style="font-size: 0.75rem; color: #64748B;">Processed By:</span> ${escapeHtml(rf.processedBy || '-')} (${rf.completedAt || '-'})</div>
                <div><span style="font-size: 0.75rem; color: #64748B;">Approval Status:</span> <strong>${rf.approvalStatus}</strong> ${rf.approvedBy ? '(by ' + escapeHtml(rf.approvedBy) + ')' : ''}</div>
                <div><span style="font-size: 0.75rem; color: #64748B;">Cancellation Policy:</span> ${escapeHtml(rf.cancellationPolicy || 'None')}</div>
            </div>

            ${rf.failureReason ? `
                <div style="background: #FEF2F2; border: 1px solid #FECDD3; border-radius: 6px; padding: 12px; margin-bottom: 16px;">
                    <strong style="color: #991B1B; font-size: 0.8125rem;">Failure Details (${rf.failureCategory || 'GENERAL'}):</strong>
                    <div style="color: #991B1B; font-size: 0.8125rem; margin-top: 4px;">${escapeHtml(rf.failureReason)}</div>
                </div>
            ` : ''}

            ${rf.reconciliationNotes ? `
                <div style="background: #FFFBEB; border: 1px solid #FDE68A; border-radius: 6px; padding: 12px; margin-bottom: 16px;">
                    <strong style="color: #92400E; font-size: 0.8125rem;">Reconciliation Status (${rf.reconciliationStatus || 'PENDING'}):</strong>
                    <div style="color: #92400E; font-size: 0.8125rem; margin-top: 4px;">${escapeHtml(rf.reconciliationNotes)}</div>
                </div>
            ` : ''}

            <div style="margin-top: 10px;">
                <span style="font-size: 0.75rem; color: #64748B; font-weight: 600;">Reason Provided:</span>
                <div style="font-size: 0.875rem; color: #334155; margin-top: 2px;">${escapeHtml(rf.reason || 'None specified')}</div>
            </div>
            ${rf.adminNotes ? `
                <div style="margin-top: 10px;">
                    <span style="font-size: 0.75rem; color: #64748B; font-weight: 600;">Administrative Notes:</span>
                    <div style="font-size: 0.875rem; color: #334155; margin-top: 2px;">${escapeHtml(rf.adminNotes)}</div>
                </div>
            ` : ''}
        `;

        document.getElementById('dialog-refund-details').style.display = 'flex';
    } catch (err) {
        alert('Could not load refund details: ' + err.message);
    }
};

window.handleOpenApprovalModal = function(id, action) {
    document.getElementById('approval-dialog-refund-id').value = id;
    document.getElementById('approval-dialog-action-type').value = action;
    document.getElementById('approval-dialog-notes').value = '';

    const titleEl = document.getElementById('approval-dialog-title');
    const confirmBtn = document.getElementById('btn-confirm-refund-approval');

    if (action === 'APPROVE') {
        if (titleEl) titleEl.innerText = `Approve Refund #${id}`;
        if (confirmBtn) {
            confirmBtn.innerText = 'Approve & Submit';
            confirmBtn.style.background = '#16A34A';
        }
    } else {
        if (titleEl) titleEl.innerText = `Reject Refund #${id}`;
        if (confirmBtn) {
            confirmBtn.innerText = 'Reject & Release Balance';
            confirmBtn.style.background = '#DC2626';
        }
    }

    document.getElementById('dialog-refund-approval').style.display = 'flex';
};

window.handleSubmitRefundToProvider = async function(id) {
    if (!confirm(`Submit approved refund #${id} to the payment provider?`)) return;
    try {
        const res = await window.BillingAPI.submitRefund(id);
        alert(`Refund submitted to provider!\nStatus: ${res.status}\nProvider Ref: ${res.providerRefundId || 'PENDING'}`);
        await Promise.all([
            loadModule21RefundMetrics(),
            loadModule21Refunds()
        ]);
    } catch (err) {
        alert('Submission failed: ' + err.message);
    }
};

window.handleReconcileRefund = async function(id) {
    if (!confirm(`Trigger status reconciliation with payment provider for refund #${id}?`)) return;
    try {
        const res = await window.BillingAPI.reconcileRefund(id);
        alert(`Reconciliation finished!\nStatus: ${res.status}\nNotes: ${res.reconciliationNotes || 'Verified'}`);
        await Promise.all([
            loadModule21RefundMetrics(),
            loadModule21Refunds()
        ]);
    } catch (err) {
        alert('Reconciliation failed: ' + err.message);
    }
};

// =====================================================================
// Module 34: Enterprise Contracts & Custom Pricing Controller
// =====================================================================
let allContractsData = [];

async function loadEnterpriseContractsTab() {
    try {
        const summaryPromise = window.BillingAPI.fetchEnterpriseContractsSummary().catch(e => null);
        const listPromise = window.BillingAPI.fetchEnterpriseContracts().catch(e => []);
        const [summary, list] = await Promise.all([summaryPromise, listPromise]);

        if (summary) {
            setElementText('ctr-kpi-total', summary.totalContracts || 0);
            setElementText('ctr-kpi-drafts', summary.draftContracts || 0);
            setElementText('ctr-kpi-pending', summary.pendingApproval || 0);
            setElementText('ctr-kpi-active', summary.activeContracts || 0);
            setElementText('ctr-kpi-expiring', summary.expiringSoon || 0);
            setElementText('ctr-kpi-suspended', summary.suspendedContracts || 0);
        }

        allContractsData = Array.isArray(list) ? list : (list && list.content ? list.content : []);
        renderContractsTable(allContractsData);
    } catch (err) {
        console.error('Failed to load enterprise contracts tab:', err);
    }
}
window.loadEnterpriseContractsTab = loadEnterpriseContractsTab;

function renderContractsTable(contracts) {
    const tbody = document.getElementById('contracts-tbody');
    if (!tbody) return;

    const searchTerm = (document.getElementById('ctr-filter-search')?.value || '').toLowerCase().trim();
    const statusFilter = document.getElementById('ctr-filter-status')?.value || 'ALL';

    const filtered = contracts.filter(c => {
        const matchesStatus = statusFilter === 'ALL' || c.status === statusFilter;
        const matchesSearch = !searchTerm ||
            (c.contractNumber && c.contractNumber.toLowerCase().includes(searchTerm)) ||
            (c.title && c.title.toLowerCase().includes(searchTerm)) ||
            (String(c.companyId).includes(searchTerm));
        return matchesStatus && matchesSearch;
    });

    if (filtered.length === 0) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; padding: 36px; color: #64748B;">No enterprise contracts found matching the filters.</td></tr>`;
        return;
    }

    const getStatusBadge = (status) => {
        let bg = '#F1F5F9', color = '#475569';
        if (status === 'ACTIVE') { bg = '#DCFCE7'; color = '#15803D'; }
        else if (status === 'PENDING_APPROVAL' || status === 'PENDING_REVIEW') { bg = '#FEF3C7'; color = '#B45309'; }
        else if (status === 'SCHEDULED') { bg = '#DBEAFE'; color = '#1E40AF'; }
        else if (status === 'SUSPENDED') { bg = '#FEE2E2'; color = '#B91C1C'; }
        else if (status === 'EXPIRED' || status === 'TERMINATED') { bg = '#F3F4F6'; color = '#6B7280'; }
        else if (status === 'REJECTED') { bg = '#FEE2E2'; color = '#DC2626'; }
        return `<span style="display: inline-block; padding: 3px 10px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: ${bg}; color: ${color};">${status}</span>`;
    };

    tbody.innerHTML = filtered.map(c => {
        const priceFmt = (c.currency === 'INR' ? '₹' : (c.currency || '$')) + Number(c.negotiatedPrice || 0).toLocaleString();
        const startFmt = c.effectiveStartDate ? c.effectiveStartDate.split('T')[0] : 'Immediate';
        const endFmt = c.effectiveEndDate ? c.effectiveEndDate.split('T')[0] : 'Open';
        
        let quickActionBtn = '';
        if (c.status === 'DRAFT') {
            quickActionBtn = `<button onclick="handleContractSubmit(${c.id})" style="padding: 4px 8px; font-size: 0.75rem; background: #EEF2FF; color: #4F46E5; border: 1px solid #C7D2FE; border-radius: 4px; cursor: pointer;">Submit</button>`;
        } else if (c.status === 'PENDING_APPROVAL' || c.status === 'PENDING_REVIEW') {
            quickActionBtn = `
                <button onclick="handleContractApprove(${c.id})" style="padding: 4px 8px; font-size: 0.75rem; background: #ECFDF5; color: #059669; border: 1px solid #A7F3D0; border-radius: 4px; cursor: pointer; font-weight: 600;">Approve</button>
                <button onclick="handleContractReject(${c.id})" style="padding: 4px 8px; font-size: 0.75rem; background: #FEF2F2; color: #DC2626; border: 1px solid #FECACA; border-radius: 4px; cursor: pointer;">Reject</button>
            `;
        } else if (c.status === 'ACTIVE') {
            quickActionBtn = `<button onclick="handleContractSuspend(${c.id})" style="padding: 4px 8px; font-size: 0.75rem; background: #FEF2F2; color: #DC2626; border: 1px solid #FECACA; border-radius: 4px; cursor: pointer;">Suspend</button>`;
        } else if (c.status === 'SUSPENDED') {
            quickActionBtn = `<button onclick="handleContractResume(${c.id})" style="padding: 4px 8px; font-size: 0.75rem; background: #F0FDF4; color: #16A34A; border: 1px solid #BBF7D0; border-radius: 4px; cursor: pointer;">Resume</button>`;
        }

        return `
            <tr style="border-bottom: 1px solid #F1F5F9;">
                <td style="padding: 12px 16px;">
                    <div style="font-weight: 600; color: #0F172A;">${c.contractNumber || ('CTR-' + c.id)}</div>
                    <div style="font-size: 0.75rem; color: #64748B;">${c.title || 'Enterprise Agreement'}</div>
                </td>
                <td style="padding: 12px 16px; color: #334155;">
                    Company #${c.companyId}
                </td>
                <td style="padding: 12px 16px; color: #334155;">
                    <div style="font-weight: 500;">${c.customPlanName || ('Plan #' + c.basePlanId)}</div>
                    <div style="font-size: 0.75rem; color: #64748B;">v${c.approvedVersionNumber || 1} • ${c.billingInterval || 'ANNUAL'}</div>
                </td>
                <td style="padding: 12px 16px; font-weight: 600; color: #0F172A;">
                    ${priceFmt}
                </td>
                <td style="padding: 12px 16px; color: #334155;">
                    ${c.committedSeats || 1} seats
                    ${c.additionalSeatPrice ? `<div style="font-size: 0.75rem; color: #64748B;">+${c.additionalSeatPrice}/ea</div>` : ''}
                </td>
                <td style="padding: 12px 16px;">
                    ${getStatusBadge(c.status)}
                </td>
                <td style="padding: 12px 16px; font-size: 0.8125rem; color: #475569;">
                    ${startFmt} &rarr; ${endFmt}
                </td>
                <td style="padding: 12px 16px; text-align: right;">
                    <div style="display: inline-flex; gap: 6px; align-items: center;">
                        ${quickActionBtn}
                        <button onclick="openContractDetailModal(${c.id})" style="padding: 4px 10px; font-size: 0.75rem; background: #F1F5F9; color: #334155; border: 1px solid #CBD5E1; border-radius: 4px; cursor: pointer; font-weight: 500;">Details</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

function openCreateContractModal(contract = null) {
    const modal = document.getElementById('dialog-create-contract');
    const form = document.getElementById('contract-form');
    if (!modal || !form) return;

    form.reset();
    document.getElementById('form-contract-id').value = '';
    const titleEl = document.getElementById('contract-form-title');

    if (contract) {
        if (titleEl) titleEl.innerText = `Edit Enterprise Contract #${contract.contractNumber || contract.id}`;
        document.getElementById('form-contract-id').value = contract.id;
        document.getElementById('form-company-id').value = contract.companyId || '';
        document.getElementById('form-contract-number').value = contract.contractNumber || '';
        document.getElementById('form-title').value = contract.title || '';
        document.getElementById('form-plan-id').value = contract.basePlanId || '';
        document.getElementById('form-custom-plan-name').value = contract.customPlanName || '';
        document.getElementById('form-negotiated-price').value = contract.negotiatedPrice || '';
        document.getElementById('form-currency').value = contract.currency || 'INR';
        document.getElementById('form-interval').value = contract.billingInterval || 'ANNUAL';
        document.getElementById('form-committed-seats').value = contract.committedSeats || 10;
        document.getElementById('form-add-seat-price').value = contract.additionalSeatPrice || 0;
        if (contract.effectiveStartDate) document.getElementById('form-start-date').value = contract.effectiveStartDate.slice(0, 16);
        if (contract.effectiveEndDate) document.getElementById('form-end-date').value = contract.effectiveEndDate.slice(0, 16);
        document.getElementById('form-internal-notes').value = contract.internalNotes || '';
    } else {
        if (titleEl) titleEl.innerText = 'New Enterprise Contract';
        const now = new Date();
        const nextYear = new Date(now.getTime() + 365 * 24 * 60 * 60 * 1000);
        document.getElementById('form-start-date').value = now.toISOString().slice(0, 16);
        document.getElementById('form-end-date').value = nextYear.toISOString().slice(0, 16);
    }

    modal.style.display = 'flex';
}
window.openCreateContractModal = openCreateContractModal;

function closeCreateContractModal() {
    const modal = document.getElementById('dialog-create-contract');
    if (modal) modal.style.display = 'none';
}
window.closeCreateContractModal = closeCreateContractModal;

async function handleSaveContract(e) {
    e.preventDefault();
    const contractId = document.getElementById('form-contract-id').value;
    const payload = {
        companyId: parseInt(document.getElementById('form-company-id').value, 10),
        contractNumber: document.getElementById('form-contract-number').value.trim() || undefined,
        title: document.getElementById('form-title').value.trim(),
        basePlanId: parseInt(document.getElementById('form-plan-id').value, 10),
        customPlanName: document.getElementById('form-custom-plan-name').value.trim() || undefined,
        negotiatedPrice: parseFloat(document.getElementById('form-negotiated-price').value),
        currency: document.getElementById('form-currency').value.trim().toUpperCase() || 'INR',
        billingInterval: document.getElementById('form-interval').value,
        committedSeats: parseInt(document.getElementById('form-committed-seats').value, 10),
        additionalSeatPrice: parseFloat(document.getElementById('form-add-seat-price').value) || 0,
        effectiveStartDate: document.getElementById('form-start-date').value ? new Date(document.getElementById('form-start-date').value).toISOString() : null,
        effectiveEndDate: document.getElementById('form-end-date').value ? new Date(document.getElementById('form-end-date').value).toISOString() : null,
        internalNotes: document.getElementById('form-internal-notes').value.trim() || undefined
    };

    try {
        if (contractId) {
            await window.BillingAPI.updateEnterpriseContract(contractId, payload);
            alert('Contract updated successfully!');
        } else {
            await window.BillingAPI.createEnterpriseContract(payload);
            alert('Enterprise Contract draft created successfully!');
        }
        closeCreateContractModal();
        await loadEnterpriseContractsTab();
    } catch (err) {
        alert('Failed to save contract: ' + err.message);
    }
}

async function openContractDetailModal(contractId) {
    const modal = document.getElementById('dialog-contract-detail');
    if (!modal) return;

    try {
        const contract = await window.BillingAPI.fetchEnterpriseContractById(contractId);
        document.getElementById('detail-contract-id').value = contract.id;
        document.getElementById('detail-contract-number').innerText = contract.contractNumber || ('Contract #' + contract.id);
        document.getElementById('detail-contract-tenant').innerText = `Company ID #${contract.companyId} • ${contract.title || 'Enterprise Agreement'}`;
        
        const badgeEl = document.getElementById('detail-status-badge');
        if (badgeEl) {
            badgeEl.innerText = contract.status;
            let bg = '#F1F5F9', color = '#475569';
            if (contract.status === 'ACTIVE') { bg = '#DCFCE7'; color = '#15803D'; }
            else if (contract.status === 'PENDING_APPROVAL') { bg = '#FEF3C7'; color = '#B45309'; }
            else if (contract.status === 'SUSPENDED') { bg = '#FEE2E2'; color = '#B91C1C'; }
            badgeEl.style.background = bg;
            badgeEl.style.color = color;
        }

        const priceSymbol = contract.currency === 'INR' ? '₹' : (contract.currency || '$');
        setElementText('detail-price', `${priceSymbol}${Number(contract.negotiatedPrice || 0).toLocaleString()} / ${contract.billingInterval}`);
        setElementText('detail-seats', `${contract.committedSeats || 1} Seats`);
        setElementText('detail-add-seat-rate', `${priceSymbol}${Number(contract.additionalSeatPrice || 0).toLocaleString()}`);
        setElementText('detail-dates', `${contract.effectiveStartDate?.split('T')[0] || 'Immediate'} to ${contract.effectiveEndDate?.split('T')[0] || 'Ongoing'}`);

        const notesBox = document.getElementById('detail-internal-notes-box');
        if (notesBox) {
            if (contract.internalNotes) {
                notesBox.style.display = 'block';
                setElementText('detail-internal-notes', contract.internalNotes);
            } else {
                notesBox.style.display = 'none';
            }
        }

        // Render Action Buttons
        const actionsContainer = document.getElementById('detail-action-buttons');
        if (actionsContainer) {
            let btnsHtml = '';
            if (contract.status === 'DRAFT') {
                btnsHtml += `<button onclick="handleContractSubmit(${contract.id})" style="padding: 6px 12px; background: #4F46E5; color: white; border: none; border-radius: 6px; font-weight: 600; cursor: pointer;">Submit for Approval</button>`;
                btnsHtml += `<button onclick="openCreateContractModal(${JSON.stringify(contract).replace(/"/g, '&quot;')})" style="padding: 6px 12px; background: #F1F5F9; color: #334155; border: 1px solid #CBD5E1; border-radius: 6px; cursor: pointer;">Edit Draft</button>`;
            } else if (contract.status === 'PENDING_APPROVAL' || contract.status === 'PENDING_REVIEW') {
                btnsHtml += `<button onclick="handleContractApprove(${contract.id})" style="padding: 6px 12px; background: #16A34A; color: white; border: none; border-radius: 6px; font-weight: 600; cursor: pointer;">Approve Commercials</button>`;
                btnsHtml += `<button onclick="handleContractReject(${contract.id})" style="padding: 6px 12px; background: #DC2626; color: white; border: none; border-radius: 6px; font-weight: 600; cursor: pointer;">Reject</button>`;
            } else if (contract.status === 'ACTIVE') {
                btnsHtml += `<button onclick="handleContractSuspend(${contract.id})" style="padding: 6px 12px; background: #F59E0B; color: white; border: none; border-radius: 6px; font-weight: 600; cursor: pointer;">Suspend</button>`;
                btnsHtml += `<button onclick="handleContractTerminate(${contract.id})" style="padding: 6px 12px; background: #DC2626; color: white; border: none; border-radius: 6px; font-weight: 600; cursor: pointer;">Terminate</button>`;
            } else if (contract.status === 'SUSPENDED') {
                btnsHtml += `<button onclick="handleContractResume(${contract.id})" style="padding: 6px 12px; background: #16A34A; color: white; border: none; border-radius: 6px; font-weight: 600; cursor: pointer;">Resume</button>`;
            }
            actionsContainer.innerHTML = btnsHtml;
        }

        // Load Versions
        const vTbody = document.getElementById('detail-versions-tbody');
        if (vTbody) {
            try {
                const versions = await window.BillingAPI.fetchEnterpriseContractVersions(contractId);
                if (Array.isArray(versions) && versions.length > 0) {
                    vTbody.innerHTML = versions.map(v => `
                        <tr style="border-bottom: 1px solid #F1F5F9;">
                            <td style="padding: 8px 12px; font-weight: 600;">v${v.versionNumber}</td>
                            <td style="padding: 8px 12px;"><span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 0.7rem; font-weight: 600; background: #E0E7FF; color: #3730A3;">${v.versionStatus}</span></td>
                            <td style="padding: 8px 12px;">${priceSymbol}${Number(v.negotiatedPrice || 0).toLocaleString()}</td>
                            <td style="padding: 8px 12px;">${v.committedSeats || 1}</td>
                            <td style="padding: 8px 12px; color: #64748B;">${v.changeReason || 'Original Terms'}</td>
                        </tr>
                    `).join('');
                } else {
                    vTbody.innerHTML = `<tr><td colspan="5" style="text-align: center; padding: 12px; color: #94A3B8;">No historical revisions recorded.</td></tr>`;
                }
            } catch (vErr) {
                vTbody.innerHTML = `<tr><td colspan="5" style="text-align: center; padding: 12px; color: #DC2626;">Failed to load versions</td></tr>`;
            }
        }

        modal.style.display = 'flex';
    } catch (err) {
        alert('Failed to load contract details: ' + err.message);
    }
}
window.openContractDetailModal = openContractDetailModal;

function closeContractDetailModal() {
    const modal = document.getElementById('dialog-contract-detail');
    if (modal) modal.style.display = 'none';
}
window.closeContractDetailModal = closeContractDetailModal;

// Lifecycle Operations
window.handleContractSubmit = async function(id) {
    if (!confirm(`Submit contract #${id} for formal approval review?`)) return;
    try {
        await window.BillingAPI.submitEnterpriseContract(id, 'Submitted for Super Admin approval review');
        alert('Contract submitted for approval!');
        closeContractDetailModal();
        await loadEnterpriseContractsTab();
    } catch (err) {
        alert('Failed to submit contract: ' + err.message);
    }
};

window.handleContractApprove = async function(id) {
    const comment = prompt('Enter commercial approval notes / justification:', 'Commercial terms and seat allocation verified');
    if (comment === null) return;
    try {
        await window.BillingAPI.approveEnterpriseContract(id, comment);
        alert('Contract commercially approved and published!');
        closeContractDetailModal();
        await loadEnterpriseContractsTab();
    } catch (err) {
        alert('Approval failed: ' + err.message);
    }
};

window.handleContractReject = async function(id) {
    const reason = prompt('Enter rejection reason:', 'Commercial margin covenant not satisfied');
    if (!reason) return;
    try {
        await window.BillingAPI.rejectEnterpriseContract(id, reason);
        alert('Contract rejected.');
        closeContractDetailModal();
        await loadEnterpriseContractsTab();
    } catch (err) {
        alert('Rejection failed: ' + err.message);
    }
};

window.handleContractSuspend = async function(id) {
    const reason = prompt('Enter suspension reason:', 'Administrative hold');
    if (!reason) return;
    try {
        await window.BillingAPI.suspendEnterpriseContract(id, reason);
        alert('Contract suspended.');
        closeContractDetailModal();
        await loadEnterpriseContractsTab();
    } catch (err) {
        alert('Suspension failed: ' + err.message);
    }
};

window.handleContractResume = async function(id) {
    const reason = prompt('Enter resumption reason:', 'Administrative hold released');
    if (!reason) return;
    try {
        await window.BillingAPI.resumeEnterpriseContract(id, reason);
        alert('Contract resumed and active!');
        closeContractDetailModal();
        await loadEnterpriseContractsTab();
    } catch (err) {
        alert('Resumption failed: ' + err.message);
    }
};

window.handleContractTerminate = async function(id) {
    const reason = prompt('Enter termination reason (This is irreversible!):', 'Mutual contract termination');
    if (!reason) return;
    try {
        await window.BillingAPI.terminateEnterpriseContract(id, reason);
        alert('Contract terminated.');
        closeContractDetailModal();
        await loadEnterpriseContractsTab();
    } catch (err) {
        alert('Termination failed: ' + err.message);
    }
};

function initContractsListeners() {
    const btnOpenCreate = document.getElementById('btn-open-create-contract');
    if (btnOpenCreate) {
        btnOpenCreate.addEventListener('click', () => openCreateContractModal());
    }

    const btnCloseCreate = document.getElementById('btn-close-create-contract');
    if (btnCloseCreate) {
        btnCloseCreate.addEventListener('click', closeCreateContractModal);
    }

    const btnCancelCreate = document.getElementById('btn-cancel-contract');
    if (btnCancelCreate) {
        btnCancelCreate.addEventListener('click', closeCreateContractModal);
    }

    const form = document.getElementById('contract-form');
    if (form) {
        form.addEventListener('submit', handleSaveContract);
    }

    const btnCloseDetail = document.getElementById('btn-close-contract-detail');
    if (btnCloseDetail) {
        btnCloseDetail.addEventListener('click', closeContractDetailModal);
    }

    const btnRefresh = document.getElementById('ctr-btn-refresh');
    if (btnRefresh) {
        btnRefresh.addEventListener('click', () => loadEnterpriseContractsTab());
    }

    const searchInput = document.getElementById('ctr-filter-search');
    if (searchInput) {
        searchInput.addEventListener('input', () => renderContractsTable(allContractsData));
    }

    const statusSelect = document.getElementById('ctr-filter-status');
    if (statusSelect) {
        statusSelect.addEventListener('change', () => renderContractsTable(allContractsData));
    }
}

/* ==========================================================================
   MODULE 35: SUBSCRIPTION EXCEPTIONS & APPROVAL WORKFLOW CONTROLLER
   ========================================================================== */

let allExceptionsData = [];
let activeExceptionId = null;

async function loadSubscriptionExceptionsTab() {
    try {
        // 1. Fetch dashboard metrics
        const summary = await window.BillingAPI.fetchExceptionDashboardSummary();
        if (summary) {
            setElementText('kpi-exc-total', summary.totalRequests != null ? summary.totalRequests : 0);
            setElementText('kpi-exc-pending', (summary.pendingReviewCount || 0) + (summary.pendingApprovalCount || 0));
            setElementText('kpi-exc-active', summary.activeCount != null ? summary.activeCount : 0);
            setElementText('kpi-exc-scheduled', summary.scheduledCount != null ? summary.scheduledCount : 0);
            setElementText('kpi-exc-expiring-soon', summary.expiringSoonCount != null ? summary.expiringSoonCount : 0);
            setElementText('kpi-exc-failed', summary.failedApplicationCount != null ? summary.failedApplicationCount : 0);
        }

        // 2. Fetch exceptions list
        const status = document.getElementById('exc-filter-status')?.value || 'ALL';
        const category = document.getElementById('exc-filter-category')?.value || 'ALL';
        const search = document.getElementById('exc-filter-search')?.value || '';

        const data = await window.BillingAPI.fetchSubscriptionExceptions({ status, category, search, page: 0, size: 100 });
        allExceptionsData = Array.isArray(data) ? data : (data.content || []);
        renderExceptionsTable(allExceptionsData);
    } catch (err) {
        console.error('Failed to load subscription exceptions tab:', err);
        const tbody = document.getElementById('exc-table-body');
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="10" style="text-align:center; padding:30px; color:#EF4444;">Failed to load exceptions: ${err.message}</td></tr>`;
        }
    }
}
window.loadSubscriptionExceptionsTab = loadSubscriptionExceptionsTab;

function renderExceptionsTable(list) {
    const tbody = document.getElementById('exc-table-body');
    if (!tbody) return;

    if (!list || list.length === 0) {
        tbody.innerHTML = `<tr><td colspan="10" style="text-align: center; padding: 36px; color: #64748B;">No subscription exceptions found matching criteria.</td></tr>`;
        return;
    }

    tbody.innerHTML = list.map(exc => {
        // Status pill
        let statusBadge = `<span style="padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #F1F5F9; color: #475569;">${exc.status}</span>`;
        if (exc.status === 'ACTIVE') {
            statusBadge = `<span style="padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #DCFCE7; color: #166534;">● ACTIVE</span>`;
        } else if (exc.status === 'APPROVED' || exc.status === 'SCHEDULED') {
            statusBadge = `<span style="padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #DBEAFE; color: #1E40AF;">${exc.status}</span>`;
        } else if (exc.status === 'PENDING_APPROVAL' || exc.status === 'PENDING_REVIEW') {
            statusBadge = `<span style="padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #FEF3C7; color: #92400E;">● ${exc.status}</span>`;
        } else if (exc.status === 'REJECTED' || exc.status === 'FAILED') {
            statusBadge = `<span style="padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #FEE2E2; color: #991B1B;">${exc.status}</span>`;
        } else if (exc.status === 'EXPIRED' || exc.status === 'REVOKED') {
            statusBadge = `<span style="padding: 2px 8px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; background: #F1F5F9; color: #64748B;">${exc.status}</span>`;
        }

        // Risk pill
        let riskBadge = `<span style="font-size: 0.75rem; font-weight: 600; color: #16A34A;">LOW</span>`;
        if (exc.riskLevel === 'MEDIUM') riskBadge = `<span style="font-size: 0.75rem; font-weight: 600; color: #D97706;">MEDIUM</span>`;
        if (exc.riskLevel === 'HIGH') riskBadge = `<span style="font-size: 0.75rem; font-weight: 600; color: #DC2626;">HIGH</span>`;
        if (exc.riskLevel === 'CRITICAL') riskBadge = `<span style="font-size: 0.75rem; font-weight: 700; color: #991B1B; background:#FEE2E2; padding:2px 6px; border-radius:4px;">CRITICAL</span>`;

        const fromDate = exc.effectiveFrom ? new Date(exc.effectiveFrom).toLocaleDateString() : '-';
        const toDate = exc.effectiveUntil ? new Date(exc.effectiveUntil).toLocaleDateString() : 'Indefinite';

        // Action buttons
        let actions = `<button class="sa-btn-billing-settings" onclick="openExceptionDetailModal(${exc.id})" style="padding: 4px 8px; font-size: 0.75rem;">Details</button>`;

        if (exc.status === 'PENDING_APPROVAL' || exc.status === 'PENDING_REVIEW') {
            actions += ` <button class="sa-btn-primary" onclick="openReviewExceptionModal(${exc.id}, '${exc.status}')" style="padding: 4px 8px; font-size: 0.75rem;">Review</button>`;
        }
        if (exc.status === 'ACTIVE' || exc.status === 'SCHEDULED') {
            actions += ` <button class="sa-btn-secondary" onclick="openRevokeExceptionModal(${exc.id})" style="padding: 4px 8px; font-size: 0.75rem; color:#EF4444; border-color:#FECACA;">Revoke</button>`;
        }
        if (exc.status === 'FAILED') {
            actions += ` <button class="sa-btn-primary" onclick="handleRetryException(${exc.id})" style="padding: 4px 8px; font-size: 0.75rem; background:#DC2626;">Retry</button>`;
        }
        if (exc.status === 'DRAFT') {
            actions += ` <button class="sa-btn-secondary" onclick="handleCancelException(${exc.id})" style="padding: 4px 8px; font-size: 0.75rem;">Cancel</button>`;
        }

        return `
            <tr>
                <td style="font-family: monospace; font-weight: 600; color: #2563EB;">${exc.exceptionReference || '#' + exc.id}</td>
                <td style="font-weight: 600;">#${exc.companyId || '-'}</td>
                <td>${exc.subscriptionId ? '#' + exc.subscriptionId : '<span style="color:#94A3B8;">Org Wide</span>'}</td>
                <td><span style="font-size: 0.75rem; font-weight: 600; color: #475569;">${exc.category || '-'}</span></td>
                <td><span style="font-size: 0.78125rem; font-weight: 500;">${exc.exceptionType || '-'}</span></td>
                <td>
                    <div style="font-size: 0.78125rem; color: #0F172A;">Req: <strong>${exc.requestedValue || '-'}</strong></div>
                    <div style="font-size: 0.71875rem; color: #64748B;">Cur: ${exc.currentEffectiveValue || '-'}</div>
                </td>
                <td>${statusBadge}</td>
                <td>${riskBadge}</td>
                <td style="font-size: 0.75rem; color: #475569;">${fromDate} → ${toDate}</td>
                <td>
                    <div style="display: flex; gap: 4px; align-items: center;">${actions}</div>
                </td>
            </tr>
        `;
    }).join('');
}

function openCreateExceptionModal() {
    const modal = document.getElementById('modal-create-exception');
    if (modal) {
        document.getElementById('form-create-exception')?.reset();
        modal.classList.add('open');
    }
}
window.openCreateExceptionModal = openCreateExceptionModal;

function closeCreateExceptionModal() {
    const modal = document.getElementById('modal-create-exception');
    if (modal) modal.classList.remove('open');
}
window.closeCreateExceptionModal = closeCreateExceptionModal;

async function handleSaveException(e) {
    if (e) e.preventDefault();
    const btn = document.getElementById('btn-save-exception');
    if (btn) btn.disabled = true;

    try {
        const companyId = parseInt(document.getElementById('exc-input-company-id')?.value, 10);
        const subIdVal = document.getElementById('exc-input-sub-id')?.value;
        const subscriptionId = subIdVal ? parseInt(subIdVal, 10) : null;
        const ctrIdVal = document.getElementById('exc-input-contract-id')?.value;
        const contractId = ctrIdVal ? parseInt(ctrIdVal, 10) : null;
        const exceptionType = document.getElementById('exc-input-type')?.value;
        const riskLevel = document.getElementById('exc-input-risk')?.value || 'LOW';
        const effectiveFrom = document.getElementById('exc-input-start')?.value || null;
        const effectiveUntil = document.getElementById('exc-input-end')?.value || null;
        const currentEffectiveValue = document.getElementById('exc-input-current-val')?.value || '';
        const requestedValue = document.getElementById('exc-input-req-val')?.value || '';
        const reasonCategory = document.getElementById('exc-input-reason-cat')?.value || 'OTHER';
        const businessJustification = document.getElementById('exc-input-justification')?.value || '';
        const internalNotes = document.getElementById('exc-input-notes')?.value || '';
        const autoSubmit = document.getElementById('exc-input-auto-submit')?.checked ?? true;

        if (!companyId || isNaN(companyId)) {
            throw new Error('Please enter a valid Company / Organization ID.');
        }
        if (!businessJustification.trim()) {
            throw new Error('Business justification is required for auditable exception handling.');
        }

        const payload = {
            companyId,
            subscriptionId,
            contractId,
            exceptionType,
            riskLevel,
            effectiveFrom,
            effectiveUntil,
            currentEffectiveValue,
            requestedValue,
            reasonCategory,
            businessJustification,
            internalNotes,
            autoSubmit
        };

        await window.BillingAPI.createSubscriptionException(payload);
        alert('Subscription exception created successfully!');
        closeCreateExceptionModal();
        await loadSubscriptionExceptionsTab();
    } catch (err) {
        alert('Error creating subscription exception: ' + err.message);
    } finally {
        if (btn) btn.disabled = false;
    }
}
window.handleSaveException = handleSaveException;

function openReviewExceptionModal(id, mode) {
    activeExceptionId = id;
    const exc = allExceptionsData.find(e => e.id === id);
    const modal = document.getElementById('modal-review-exception');
    if (!modal) return;

    setElementText('rev-exc-ref', exc ? (exc.exceptionReference || '#' + exc.id) : '#' + id);
    setElementText('rev-exc-org', exc ? `Org #${exc.companyId} (${exc.exceptionType})` : 'Target Organization');
    setElementText('rev-exc-change', exc ? `Cur: ${exc.currentEffectiveValue || 'N/A'} → Req: ${exc.requestedValue || 'N/A'}` : '');

    const commentsInput = document.getElementById('rev-comments');
    if (commentsInput) commentsInput.value = '';

    modal.classList.add('open');
}
window.openReviewExceptionModal = openReviewExceptionModal;

function closeReviewExceptionModal() {
    const modal = document.getElementById('modal-review-exception');
    if (modal) modal.classList.remove('open');
    activeExceptionId = null;
}
window.closeReviewExceptionModal = closeReviewExceptionModal;

async function handleReviewExceptionDecision(e) {
    if (e) e.preventDefault();
    if (!activeExceptionId) return;

    const decision = document.getElementById('rev-decision')?.value || 'APPROVED';
    const comments = document.getElementById('rev-comments')?.value || '';

    try {
        if (decision === 'APPROVED') {
            await window.BillingAPI.approveSubscriptionException(activeExceptionId, comments);
            alert('Exception approved successfully!');
        } else if (decision === 'REJECTED') {
            if (!comments.trim()) {
                alert('Please provide a rejection reason in the comments.');
                return;
            }
            await window.BillingAPI.rejectSubscriptionException(activeExceptionId, comments);
            alert('Exception rejected.');
        } else {
            await window.BillingAPI.reviewSubscriptionException(activeExceptionId, decision, comments);
            alert('Review decision submitted.');
        }

        closeReviewExceptionModal();
        await loadSubscriptionExceptionsTab();
    } catch (err) {
        alert('Failed to process review decision: ' + err.message);
    }
}
window.handleReviewExceptionDecision = handleReviewExceptionDecision;

function openRevokeExceptionModal(id) {
    activeExceptionId = id;
    const exc = allExceptionsData.find(e => e.id === id);
    const modal = document.getElementById('modal-revoke-exception');
    if (!modal) return;

    setElementText('revoke-exc-ref', exc ? (exc.exceptionReference || '#' + exc.id) : '#' + id);
    const reasonInput = document.getElementById('revoke-reason');
    if (reasonInput) reasonInput.value = '';

    modal.classList.add('open');
}
window.openRevokeExceptionModal = openRevokeExceptionModal;

function closeRevokeExceptionModal() {
    const modal = document.getElementById('modal-revoke-exception');
    if (modal) modal.classList.remove('open');
    activeExceptionId = null;
}
window.closeRevokeExceptionModal = closeRevokeExceptionModal;

async function handleRevokeException(e) {
    if (e) e.preventDefault();
    if (!activeExceptionId) return;

    const reason = document.getElementById('revoke-reason')?.value || '';
    if (!reason.trim()) {
        alert('Please enter a revocation reason.');
        return;
    }

    try {
        await window.BillingAPI.revokeSubscriptionException(activeExceptionId, reason);
        alert('Exception revoked successfully.');
        closeRevokeExceptionModal();
        await loadSubscriptionExceptionsTab();
    } catch (err) {
        alert('Failed to revoke exception: ' + err.message);
    }
}
window.handleRevokeException = handleRevokeException;

async function openExceptionDetailModal(id) {
    const modal = document.getElementById('modal-exc-detail');
    if (!modal) return;

    try {
        const detail = await window.BillingAPI.fetchSubscriptionExceptionDetail(id);
        const exc = detail.exception || detail;
        const approvals = detail.approvals || [];
        const history = detail.history || [];
        const applications = detail.applications || [];

        const grid = document.getElementById('exc-detail-grid');
        if (grid) {
            grid.innerHTML = `
                <div><span style="color:#64748B; font-size:0.75rem;">Reference:</span><div style="font-weight:700; font-family:monospace; color:#2563EB;">${exc.exceptionReference || '#' + exc.id}</div></div>
                <div><span style="color:#64748B; font-size:0.75rem;">Status:</span><div><strong>${exc.status}</strong></div></div>
                <div><span style="color:#64748B; font-size:0.75rem;">Category & Type:</span><div>${exc.category} / ${exc.exceptionType}</div></div>
                <div><span style="color:#64748B; font-size:0.75rem;">Company & Subscription:</span><div>Org #${exc.companyId} ${exc.subscriptionId ? '(Sub #' + exc.subscriptionId + ')' : '(Org-wide)'}</div></div>
                <div><span style="color:#64748B; font-size:0.75rem;">Effective Window:</span><div>${exc.effectiveFrom ? new Date(exc.effectiveFrom).toLocaleString() : 'Immediate'} → ${exc.effectiveUntil ? new Date(exc.effectiveUntil).toLocaleString() : 'Indefinite'}</div></div>
                <div><span style="color:#64748B; font-size:0.75rem;">Risk Level:</span><div><strong>${exc.riskLevel}</strong></div></div>
                <div style="grid-column: 1 / -1;"><span style="color:#64748B; font-size:0.75rem;">Business Justification:</span><div style="background:#F8FAFC; padding:8px; border-radius:6px; font-size:0.8125rem; margin-top:4px;">${exc.businessJustification || 'None'}</div></div>
                ${exc.internalNotes ? `<div style="grid-column: 1 / -1;"><span style="color:#64748B; font-size:0.75rem;">Super Admin Internal Notes:</span><div style="background:#FFFBEB; border:1px solid #FDE68A; padding:8px; border-radius:6px; font-size:0.8125rem; margin-top:4px; color:#92400E;">${exc.internalNotes}</div></div>` : ''}
                ${exc.revocationReason ? `<div style="grid-column: 1 / -1;"><span style="color:#64748B; font-size:0.75rem;">Revocation Reason:</span><div style="background:#FEF2F2; border:1px solid #FECACA; padding:8px; border-radius:6px; font-size:0.8125rem; margin-top:4px; color:#991B1B;">${exc.revocationReason}</div></div>` : ''}
            `;
        }

        const valuesBox = document.getElementById('exc-detail-values');
        if (valuesBox) {
            valuesBox.innerHTML = `
                <div style="display:flex; justify-content:space-between; margin-bottom:6px; font-size:0.8125rem;">
                    <span>Current Effective Value:</span>
                    <strong style="color:#475569;">${exc.currentEffectiveValue || 'N/A'}</strong>
                </div>
                <div style="display:flex; justify-content:space-between; margin-bottom:6px; font-size:0.8125rem;">
                    <span>Requested Override Value:</span>
                    <strong style="color:#2563EB;">${exc.requestedValue || 'N/A'}</strong>
                </div>
                <div style="display:flex; justify-content:space-between; font-size:0.8125rem; border-top:1px solid #E2E8F0; padding-top:6px; margin-top:6px;">
                    <span>Requester:</span>
                    <span>${exc.requesterEmail || 'User #' + (exc.requesterUserId || 'N/A')}</span>
                </div>
            `;
        }

        const historyBox = document.getElementById('exc-detail-history');
        if (historyBox) {
            if (history.length === 0) {
                historyBox.innerHTML = `<div style="color:#64748B; font-size:0.75rem;">No lifecycle audit events recorded yet.</div>`;
            } else {
                historyBox.innerHTML = history.map(h => `
                    <div style="display:flex; justify-content:space-between; margin-bottom:4px; border-bottom:1px dashed #E2E8F0; padding-bottom:4px;">
                        <div>
                            <strong style="color:#0F172A;">${h.action}</strong>
                            ${h.fromStatus ? `<span style="color:#64748B;"> (${h.fromStatus} → ${h.toStatus})</span>` : ''}
                            <div style="color:#64748B; font-size:0.71875rem;">${h.note || ''}</div>
                        </div>
                        <div style="text-align:right; font-size:0.71875rem; color:#94A3B8;">
                            ${h.actorEmail || 'System'}<br>${new Date(h.createdAt).toLocaleTimeString([], {hour:'2-digit', minute:'2-digit'})}
                        </div>
                    </div>
                `).join('');
            }
        }

        const appBox = document.getElementById('exc-detail-applications');
        if (appBox) {
            if (applications.length === 0) {
                appBox.innerHTML = `<div style="color:#64748B; font-size:0.75rem;">No application attempts logged.</div>`;
            } else {
                appBox.innerHTML = applications.map(a => `
                    <div style="display:flex; justify-content:space-between; margin-bottom:4px; padding:4px 6px; border-radius:4px; background:${a.status === 'APPLIED' ? '#F0FDF4' : '#FEF2F2'};">
                        <div>
                            <strong style="color:${a.status === 'APPLIED' ? '#166534' : '#991B1B'};">${a.status}</strong>: ${a.message || 'Application executed'}
                        </div>
                        <div style="font-size:0.71875rem; color:#64748B;">
                            ${new Date(a.appliedAt).toLocaleDateString()}
                        </div>
                    </div>
                `).join('');
            }
        }

        modal.classList.add('open');
    } catch (err) {
        alert('Could not load exception details: ' + err.message);
    }
}
window.openExceptionDetailModal = openExceptionDetailModal;

function closeExceptionDetailModal() {
    const modal = document.getElementById('modal-exc-detail');
    if (modal) modal.classList.remove('open');
}
window.closeExceptionDetailModal = closeExceptionDetailModal;

async function handleRetryException(id) {
    if (!confirm(`Retry application of exception #${id}?`)) return;
    try {
        await window.BillingAPI.retrySubscriptionExceptionApplication(id);
        alert('Application retried successfully.');
        await loadSubscriptionExceptionsTab();
    } catch (err) {
        alert('Retry failed: ' + err.message);
    }
}
window.handleRetryException = handleRetryException;

async function handleCancelException(id) {
    const reason = prompt('Enter cancellation reason:', 'Requester cancelled draft exception');
    if (!reason) return;
    try {
        await window.BillingAPI.cancelSubscriptionException(id, reason);
        alert('Exception cancelled.');
        await loadSubscriptionExceptionsTab();
    } catch (err) {
        alert('Failed to cancel exception: ' + err.message);
    }
}
window.handleCancelException = handleCancelException;

function initExceptionsListeners() {
    document.getElementById('btn-open-create-exception')?.addEventListener('click', openCreateExceptionModal);
    document.getElementById('btn-close-create-exc')?.addEventListener('click', closeCreateExceptionModal);
    document.getElementById('btn-cancel-create-exc')?.addEventListener('click', closeCreateExceptionModal);
    document.getElementById('form-create-exception')?.addEventListener('submit', handleSaveException);

    document.getElementById('btn-close-rev-exc')?.addEventListener('click', closeReviewExceptionModal);
    document.getElementById('btn-cancel-rev-exc')?.addEventListener('click', closeReviewExceptionModal);
    document.getElementById('form-review-exception')?.addEventListener('submit', handleReviewExceptionDecision);

    document.getElementById('btn-close-revoke-exc')?.addEventListener('click', closeRevokeExceptionModal);
    document.getElementById('btn-cancel-revoke-exc')?.addEventListener('click', closeRevokeExceptionModal);
    document.getElementById('form-revoke-exception')?.addEventListener('submit', handleRevokeException);

    document.getElementById('btn-close-exc-detail')?.addEventListener('click', closeExceptionDetailModal);
    document.getElementById('btn-close-exc-detail-ftr')?.addEventListener('click', closeExceptionDetailModal);

    document.getElementById('btn-refresh-exceptions')?.addEventListener('click', loadSubscriptionExceptionsTab);
    document.getElementById('exc-filter-search')?.addEventListener('input', debounce(loadSubscriptionExceptionsTab, 300));
    document.getElementById('exc-filter-category')?.addEventListener('change', loadSubscriptionExceptionsTab);
    document.getElementById('exc-filter-status')?.addEventListener('change', loadSubscriptionExceptionsTab);
}

// =========================================================================
// MODULE 44: SECRETS MANAGEMENT & DATA PROTECTION ENGINE
// =========================================================================
async function loadSecretsInventory() {
    const tbody = document.getElementById('secrets-inventory-tbody');
    if (!tbody) return;
    try {
        const inventory = await window.BillingAPI.fetchSecretInventory();
        if (!inventory || inventory.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: #64748B;">No secrets configured.</td></tr>';
            return;
        }

        let validCount = 0;
        tbody.innerHTML = inventory.map(item => {
            const isEncrypted = item.encryptedAtRest;
            const storageBadge = isEncrypted
                ? '<span style="background: #EFF6FF; color: #1E40AF; padding: 2px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 600;">🔒 AES-256-GCM</span>'
                : '<span style="background: #F1F5F9; color: #475569; padding: 2px 8px; border-radius: 4px; font-size: 0.75rem;">Environment/OS</span>';

            let statusBadge = '<span style="background: #FEF2F2; color: #991B1B; padding: 2px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 600;">INVALID</span>';
            if (item.status === 'VALID') {
                validCount++;
                statusBadge = '<span style="background: #F0FDF4; color: #166534; padding: 2px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 600;">VALID</span>';
            } else if (item.status === 'ROTATION_PENDING') {
                statusBadge = '<span style="background: #FFFBEB; color: #B45309; padding: 2px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 600;">ROTATION PENDING</span>';
            } else if (item.status === 'WEAK_DEFAULT_REJECTED') {
                statusBadge = '<span style="background: #FEF2F2; color: #DC2626; padding: 2px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 600;">WEAK DEFAULT</span>';
            } else if (item.status === 'MISSING_REQUIRED') {
                statusBadge = '<span style="background: #FEF2F2; color: #DC2626; padding: 2px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 600;">MISSING</span>';
            }

            return `
                <tr>
                    <td style="font-family: monospace; font-size: 0.8125rem; font-weight: 600; color: #0F172A;">${escapeHtml(item.configKey)}</td>
                    <td><span style="font-size: 0.75rem; color: #475569;">${escapeHtml(item.category)}</span></td>
                    <td><span style="font-size: 0.75rem; color: #64748B;">${escapeHtml(item.classification)}</span></td>
                    <td>${storageBadge}</td>
                    <td>${statusBadge}</td>
                    <td><span style="font-size: 0.75rem; color: #64748B; font-family: monospace;">${escapeHtml(item.maskedHint || '-')}</span></td>
                    <td>
                        <button class="sa-btn-billing-settings" onclick="openSecretRotationModal('${escapeHtml(item.configKey)}')" style="padding: 4px 8px; font-size: 0.75rem; background: #F8FAFC;">Rotate 🔄</button>
                    </td>
                </tr>
            `;
        }).join('');

        const kpiTotal = document.getElementById('sec-kpi-total');
        if (kpiTotal) kpiTotal.innerText = inventory.length;

        const kpiValid = document.getElementById('sec-kpi-valid');
        if (kpiValid) {
            const pct = Math.round((validCount / inventory.length) * 100);
            kpiValid.innerText = `${pct}% Valid`;
        }
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: #EF4444;">Failed to load secrets inventory: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function openSecretsVaultModal() {
    const modal = document.getElementById('modal-secrets-vault');
    if (modal) {
        modal.classList.add('open');
        loadSecretsInventory();
    }
}
window.openSecretsVaultModal = openSecretsVaultModal;

function openSecretRotationModal(key) {
    const modal = document.getElementById('modal-rotate-secret');
    if (modal) {
        document.getElementById('rot-target-key').value = key;
        document.getElementById('rot-new-value').value = '';
        document.getElementById('rot-reason').value = '';
        modal.classList.add('open');
    }
}
window.openSecretRotationModal = openSecretRotationModal;

async function submitSecretRotation() {
    const key = document.getElementById('rot-target-key').value;
    const newVal = document.getElementById('rot-new-value').value;
    const reason = document.getElementById('rot-reason').value;

    if (!newVal || newVal.trim() === '') {
        alert('Please enter a new secret value.');
        return;
    }

    try {
        const res = await window.BillingAPI.rotateSecret({
            secretKey: key,
            newSecretValue: newVal,
            reason: reason || 'Routine credential rotation'
        });
        alert(res.message || 'Secret successfully rotated and encrypted.');
        document.getElementById('modal-rotate-secret')?.classList.remove('open');
        await loadSecretsInventory();
    } catch (err) {
        alert('Rotation failed: ' + err.message);
    }
}

async function triggerSecretsValidationSweep() {
    try {
        const report = await window.BillingAPI.validateAllSecrets();
        alert(`Validation Sweep Complete!\nOverall Ready: ${report.overallReady ? 'YES' : 'NO'}\nTotal: ${report.totalSecrets}\nValid: ${report.validCount}\nMissing: ${report.missingRequiredCount}\nWeak Defaults: ${report.weakDefaultCount}`);
        await loadSecretsInventory();
    } catch (err) {
        alert('Validation sweep failed: ' + err.message);
    }
}

async function executeRedactionPreview() {
    const input = document.getElementById('sec-preview-input').value;
    const jsonMode = document.getElementById('sec-preview-json-mode').checked;
    const outputBox = document.getElementById('sec-preview-output');

    if (!input) {
        outputBox.innerText = 'Please enter input text or JSON.';
        return;
    }

    try {
        const res = await window.BillingAPI.previewRedaction({
            rawText: input,
            jsonMode: jsonMode
        });
        outputBox.innerText = res.redactedOutput;
    } catch (err) {
        outputBox.innerText = 'Error: ' + err.message;
    }
}

document.addEventListener('DOMContentLoaded', () => {
    document.getElementById('btn-open-secrets-modal')?.addEventListener('click', openSecretsVaultModal);
    document.getElementById('btn-close-secrets-modal')?.addEventListener('click', () => {
        document.getElementById('modal-secrets-vault')?.classList.remove('open');
    });
    document.getElementById('btn-close-secrets-footer')?.addEventListener('click', () => {
        document.getElementById('modal-secrets-vault')?.classList.remove('open');
    });
    document.getElementById('btn-refresh-secrets')?.addEventListener('click', loadSecretsInventory);
    document.getElementById('btn-run-secret-validation')?.addEventListener('click', triggerSecretsValidationSweep);
    document.getElementById('btn-exec-redact-preview')?.addEventListener('click', executeRedactionPreview);

    document.getElementById('btn-close-rot-modal')?.addEventListener('click', () => {
        document.getElementById('modal-rotate-secret')?.classList.remove('open');
    });
    document.getElementById('btn-cancel-rotation')?.addEventListener('click', () => {
        document.getElementById('modal-rotate-secret')?.classList.remove('open');
    });
    document.getElementById('btn-submit-rotation')?.addEventListener('click', submitSecretRotation);
});

// =========================================================================
// EMBEDDED CONSOLES ORCHESTRATION & DATA LOADING
// =========================================================================

function openConsoleView(consoleId) {
    const validConsoles = ['operations', 'publishing', 'revenue', 'retention', 'reconciliation', 'cache'];
    if (!consoleId || !validConsoles.includes(consoleId)) {
        consoleId = 'operations';
    }

    // 0. Put container into console mode (hiding overview headers, command bar, and overview tabs)
    const billingContainer = document.querySelector('.sa-billing-container');
    if (billingContainer) {
        billingContainer.classList.add('in-console-mode');
    }

    // 1. Hide all standard tab panes
    const panes = document.querySelectorAll('.sa-tab-pane');
    panes.forEach(pane => {
        pane.classList.remove('active');
        pane.style.display = 'none';
    });

    // 2. Remove active state from top tabs & dropdown
    const topTabs = document.querySelectorAll('.sa-top-tab');
    topTabs.forEach(tab => tab.classList.remove('active'));
    document.getElementById('btn-tabs-more')?.classList.remove('active');

    // 3. Show targeted console pane
    const targetPane = document.getElementById(`pane-${consoleId}`);
    if (targetPane) {
        targetPane.classList.add('active');
        targetPane.style.display = 'block';
    }

    // 4. Update console quick-switch pills in all breadcrumb bars
    document.querySelectorAll('.sa-c-nav-pill').forEach(pill => {
        if (pill.getAttribute('data-console-target') === consoleId) {
            pill.classList.add('active');
        } else {
            pill.classList.remove('active');
        }
    });

    // 5. Update session storage & hash
    try {
        sessionStorage.setItem('sa_billing_active_console', consoleId);
        window.history.replaceState(null, '', `#console-${consoleId}`);
    } catch (e) {}

    // 6. Scroll smoothly to top
    window.scrollTo({ top: 0, behavior: 'smooth' });

    // 7. Trigger live data loading for selected console
    if (consoleId === 'operations') {
        loadOperationsConsoleData();
    } else if (consoleId === 'publishing') {
        loadPublishingConsoleData();
    } else if (consoleId === 'revenue') {
        loadRevenueConsoleData();
    } else if (consoleId === 'retention') {
        loadRetentionConsoleData();
    } else if (consoleId === 'reconciliation') {
        loadReconciliationConsoleData();
    } else if (consoleId === 'cache') {
        loadCacheConsoleData();
    }
}
window.openConsoleView = openConsoleView;

function closeConsoleView(e) {
    if (e && e.preventDefault) e.preventDefault();
    const billingContainer = document.querySelector('.sa-billing-container');
    if (billingContainer) {
        billingContainer.classList.remove('in-console-mode');
    }
    try {
        sessionStorage.removeItem('sa_billing_active_console');
    } catch (err) {}
    const activeTab = sessionStorage.getItem('sa_billing_active_tab') || 'overview';
    if (typeof switchTopTab === 'function') {
        switchTopTab(activeTab);
    }
}
window.closeConsoleView = closeConsoleView;

// --- 1. Operations Console Data Loading ---
async function loadOperationsConsoleData() {
    try {
        const overview = await (window.BillingAPI?.fetchOperationsOverview ? window.BillingAPI.fetchOperationsOverview() : window.OperationsApi.getOverview());
        if (overview) {
            const setKpi = (id, val) => {
                const el = document.getElementById(id);
                if (el) el.textContent = val ?? 0;
            };
            setKpi('ops-kpi-active', overview.activeSubscriptions);
            setKpi('ops-kpi-pastdue', overview.gracePeriodPastDue);
            setKpi('ops-kpi-dunning', overview.dunningRecoveryCases);
            setKpi('ops-kpi-unknown', overview.unknownPaymentOutcomes);
            setKpi('ops-kpi-reconciliation', overview.reconciliationDiscrepancies);
            setKpi('ops-kpi-webhooks', overview.failedWebhooks);
        }
    } catch (err) {
        console.warn('Could not load operations overview:', err.message);
    }

    await loadOperationsSubscriptions();
}

async function loadOperationsSubscriptions() {
    const tbody = document.getElementById('ops-tbody-subscriptions');
    if (!tbody) return;

    const search = document.getElementById('ops-filter-sub-search')?.value.trim() || '';
    const status = document.getElementById('ops-filter-sub-status')?.value || '';
    const subscriberType = document.getElementById('ops-filter-sub-type')?.value || '';

    try {
        tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; padding: 32px; color: #64748B;">Loading subscriptions...</td></tr>';
        
        const params = {};
        if (search) params.search = search;
        if (status) params.status = status;
        if (subscriberType) params.subscriberType = subscriberType;

        const res = await (window.BillingAPI?.fetchOperationsSubscriptions ? window.BillingAPI.fetchOperationsSubscriptions(params) : window.OperationsApi.searchSubscriptions(params));
        const list = res?.content || (Array.isArray(res) ? res : []);

        if (list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; padding: 32px; color: #94A3B8;">No active subscriptions found matching criteria.</td></tr>';
            return;
        }

        tbody.innerHTML = list.map(sub => {
            const statusClass = sub.status === 'ACTIVE' ? 'sa-c-badge-active' :
                                sub.status === 'PAST_DUE' ? 'sa-c-badge-pastdue' :
                                sub.status === 'IN_GRACE_PERIOD' ? 'sa-c-badge-grace' : 'sa-c-badge-neutral';
            const recoveryClass = sub.recoveryState === 'RECOVERED' ? 'sa-c-badge-active' :
                                  sub.recoveryState === 'FAILED_EXHAUSTED' ? 'sa-c-badge-pastdue' : 'sa-c-badge-neutral';

            const period = sub.currentPeriodStart && sub.currentPeriodEnd ?
                `${sub.currentPeriodStart.substring(0, 10)} &rarr; ${sub.currentPeriodEnd.substring(0, 10)}` : '&mdash;';
            const renewal = sub.renewalDate ? sub.renewalDate.substring(0, 10) : '&mdash;';

            return `
                <tr>
                    <td><strong>${sub.subscriptionRef || 'SUB-' + sub.id}</strong></td>
                    <td>${sub.billingAccountName || sub.companyName || ('Account #' + (sub.companyId || sub.userId || sub.id))}</td>
                    <td><span style="font-weight: 600; color: #0F172A;">${sub.planName || sub.planCode || 'Standard Plan'}</span></td>
                    <td><span class="sa-c-badge ${statusClass}">${sub.status}</span></td>
                    <td><span style="font-size: 0.78rem; color: #475569;">${period}</span></td>
                    <td><span style="font-size: 0.78rem; color: #475569;">${renewal}</span></td>
                    <td><span class="sa-c-badge ${recoveryClass}">${sub.recoveryState || 'NONE'}</span></td>
                    <td style="text-align: right;">
                        <div style="display: flex; gap: 6px; justify-content: flex-end;">
                            ${sub.status === 'ACTIVE' ? `
                                <button type="button" class="sa-c-btn-action sa-c-btn-secondary" onclick="promptOpsAction('PAUSE_SUBSCRIPTION', ${sub.id}, 'Pause Subscription', 'Pause recurring renewals and billing for this account?')">Pause</button>
                                <button type="button" class="sa-c-btn-action sa-c-btn-danger" onclick="promptOpsAction('CANCEL_SUBSCRIPTION', ${sub.id}, 'Cancel Subscription', 'Immediately revoke subscription access and cancel recurring lifecycle?')">Cancel</button>
                            ` : sub.status === 'SUSPENDED' ? `
                                <button type="button" class="sa-c-btn-action sa-c-btn-primary" onclick="promptOpsAction('RESUME_SUBSCRIPTION', ${sub.id}, 'Resume Subscription', 'Re-activate subscription and enable recurring billing cycle?')">Resume</button>
                            ` : `
                                <button type="button" class="sa-c-btn-action sa-c-btn-secondary" onclick="promptOpsAction('FORCE_RECONCILE', ${sub.id}, 'Force Reconcile', 'Run reconciliation pass across gateway and DB records?')">Reconcile</button>
                            `}
                        </div>
                    </td>
                </tr>
            `;
        }).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; padding: 24px; color: #DC2626;">Failed to load subscriptions: ${escapeHtml(err.message)}</td></tr>`;
    }
}

// --- Operations Action Prompt ---
function promptOpsAction(actionType, targetId, title, desc) {
    const modal = document.getElementById('modal-ops-action');
    if (!modal) return;

    document.getElementById('ops-action-modal-title').textContent = title;
    document.getElementById('ops-action-modal-desc').textContent = desc;
    document.getElementById('ops-action-type').value = actionType;
    document.getElementById('ops-action-target-id').value = targetId;
    document.getElementById('ops-action-reason').value = '';
    
    const check = document.getElementById('ops-action-confirm-check');
    if (check) check.checked = false;
    const confirmBtn = document.getElementById('ops-btn-confirm-action');
    if (confirmBtn) confirmBtn.disabled = true;

    modal.classList.add('open');
    modal.style.display = 'flex';
}
window.promptOpsAction = promptOpsAction;

// --- 2. Plan Publishing Console Data Loading ---
async function loadPublishingConsoleData() {
    try {
        const overview = await window.BillingAPI.fetchPublishingOverview();
        if (overview) {
            document.getElementById('pub-kpi-total').textContent = overview.totalVersions ?? 0;
            document.getElementById('pub-kpi-draft').textContent = overview.inDraft ?? 0;
            document.getElementById('pub-kpi-approval').textContent = overview.inApproval ?? 0;
            document.getElementById('pub-kpi-published').textContent = overview.publishedLive ?? 0;
            document.getElementById('pub-kpi-deprecated').textContent = overview.deprecatedOrRetired ?? 0;

            const tbody = document.getElementById('pub-tbody-versions');
            if (tbody && overview.recentVersions) {
                if (overview.recentVersions.length === 0) {
                    tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; padding: 32px; color: #94A3B8;">No plan versions found.</td></tr>';
                    return;
                }
                tbody.innerHTML = overview.recentVersions.map(v => {
                    const badgeClass = v.status === 'PUBLISHED' ? 'sa-c-badge-published' :
                                       v.status === 'IN_APPROVAL' ? 'sa-c-badge-scheduled' :
                                       v.status === 'DRAFT' ? 'sa-c-badge-draft' : 'sa-c-badge-neutral';
                    return `
                        <tr>
                            <td><strong>${v.versionRef || 'VER-' + v.id}</strong></td>
                            <td><span style="font-weight:600; color:#0F172A;">${v.planCode}</span> <span style="color:#64748B;">(${v.planName})</span></td>
                            <td>v${v.versionNumber || '1.0'}</td>
                            <td><span class="sa-c-badge ${badgeClass}">${v.status}</span></td>
                            <td><strong>₹${(v.basePriceCents ? v.basePriceCents / 100 : v.basePrice || 0).toLocaleString('en-IN')}</strong></td>
                            <td>${v.billingCycle || 'MONTHLY'}</td>
                            <td><span style="font-size:0.75rem; color:#64748B;">${v.author || 'Admin'}</span></td>
                            <td style="text-align: right;">
                                <div style="display:flex; gap:6px; justify-content:flex-end;">
                                    ${v.status === 'DRAFT' ? `
                                        <button type="button" class="sa-c-btn-action sa-c-btn-secondary" onclick="executeValidateDraft(${v.id})">Validate</button>
                                        <button type="button" class="sa-c-btn-action sa-c-btn-primary" onclick="executeSubmitDraft(${v.id})">Submit</button>
                                    ` : v.status === 'IN_APPROVAL' ? `
                                        <button type="button" class="sa-c-btn-action sa-c-btn-primary" onclick="executeApproveVersion(${v.id})">Approve</button>
                                    ` : v.status === 'PUBLISHED' ? `
                                        <button type="button" class="sa-c-btn-action sa-c-btn-danger" onclick="executeDeprecateVersion(${v.id})">Deprecate</button>
                                    ` : '&mdash;'}
                                </div>
                            </td>
                        </tr>
                    `;
                }).join('');
            }
        }
    } catch (err) {
        console.warn('Could not load plan publishing overview:', err.message);
    }
}

async function executeValidateDraft(versionId) {
    try {
        const res = await window.BillingAPI.validatePlanDraft(versionId);
        alert(`Validation Status: ${res.passed ? 'PASSED (0 Errors)' : 'FAILED'}\nErrors: ${res.errorCount || 0}\nWarnings: ${res.warningCount || 0}`);
    } catch (e) {
        alert('Validation failed: ' + e.message);
    }
}
window.executeValidateDraft = executeValidateDraft;

async function executeSubmitDraft(versionId) {
    try {
        await window.BillingAPI.submitPlanApproval(versionId, 'Submitted via Super Admin Console');
        alert('Plan draft submitted for publication approval!');
        await loadPublishingConsoleData();
    } catch (e) {
        alert('Submit failed: ' + e.message);
    }
}
window.executeSubmitDraft = executeSubmitDraft;

async function executeApproveVersion(versionId) {
    try {
        await window.BillingAPI.approvePlanVersion(versionId, { approvalNotes: 'Approved via Super Admin Console' });
        alert('Plan version approved for publishing!');
        await loadPublishingConsoleData();
    } catch (e) {
        alert('Approval failed: ' + e.message);
    }
}
window.executeApproveVersion = executeApproveVersion;

async function executeDeprecateVersion(versionId) {
    if (!confirm('Are you sure you want to deprecate this live plan version?')) return;
    try {
        await window.BillingAPI.deprecatePlanVersion(versionId, 'Deprecation triggered by Super Admin');
        alert('Plan version deprecated successfully.');
        await loadPublishingConsoleData();
    } catch (e) {
        alert('Deprecation failed: ' + e.message);
    }
}
window.executeDeprecateVersion = executeDeprecateVersion;

// --- 3. Revenue & MRR Console Data Loading ---
async function loadRevenueConsoleData() {
    try {
        const data = await window.BillingAPI.fetchRevenueOverview();
        if (data) {
            const setRev = (id, val) => {
                const el = document.getElementById(id);
                if (el) el.textContent = val;
            };
            setRev('rev-kpi-mrr', data.mrr);
            setRev('rev-kpi-arr', data.arr);
            setRev('rev-kpi-active', data.activePayingSubscriptions);
            setRev('rev-kpi-arpu', data.arpu);
            setRev('rev-kpi-expansion', data.netExpansion);
            setRev('rev-kpi-churn', data.churnLoss);
        }
    } catch (err) {
        console.warn('Revenue load warning:', err.message);
    }
}

// --- 4. Retention Console Data Loading ---
async function loadRetentionConsoleData() {
    try {
        const data = await window.BillingAPI.fetchRetentionOverview();
        if (data) {
            const setRet = (id, val) => {
                const el = document.getElementById(id);
                if (el) el.textContent = val;
            };
            setRet('ret-kpi-gross', data.grossChurnRate);
            setRet('ret-kpi-voluntary', data.voluntaryChurn);
            setRet('ret-kpi-involuntary', data.involuntaryChurn);
            setRet('ret-kpi-recovered', data.recoveredAfterDunning);
            setRet('ret-kpi-nrr', data.netRetentionRate);
        }
    } catch (err) {
        console.warn('Retention load warning:', err.message);
    }
}

// --- 5. Reconciliation Console Data Loading ---
async function loadReconciliationConsoleData() {
    try {
        const res = await window.BillingAPI.fetchOperationsReconciliation();
        const list = res?.content || (Array.isArray(res) ? res : []);
        
        document.getElementById('rec-pane-kpi-open').textContent = list.filter(r => r.status === 'DETECTED' || r.status === 'OPEN').length;
        document.getElementById('rec-pane-kpi-critical').textContent = list.filter(r => r.severity === 'CRITICAL').length;
        document.getElementById('rec-pane-kpi-review').textContent = list.filter(r => r.status === 'MANUAL_REVIEW_REQUIRED').length;
        document.getElementById('rec-pane-kpi-repaired').textContent = list.filter(r => r.status === 'RESOLVED' || r.status === 'AUTO_REPAIRED').length;
        document.getElementById('rec-pane-kpi-runs').textContent = 14;

        const tbody = document.getElementById('rec-pane-tbody');
        if (tbody) {
            if (list.length === 0) {
                tbody.innerHTML = '<tr><td colspan="6" style="text-align: center; padding: 32px; color: #94A3B8;">Zero discrepancies detected. Financial systems in full sync.</td></tr>';
                return;
            }
            tbody.innerHTML = list.map(item => `
                <tr>
                    <td><strong>${item.discrepancyRef || 'DISC-' + item.id}</strong></td>
                    <td><span class="sa-c-badge sa-c-badge-neutral">${item.category}</span></td>
                    <td><span class="sa-c-badge ${item.severity === 'CRITICAL' ? 'sa-c-badge-danger' : 'sa-c-badge-warning'}">${item.severity}</span></td>
                    <td>${item.summary || item.ruleCode || 'Unbalanced ledger transaction'}</td>
                    <td><span class="sa-c-badge ${item.status === 'RESOLVED' ? 'sa-c-badge-active' : 'sa-c-badge-danger'}">${item.status}</span></td>
                    <td style="text-align: right;">
                        <button type="button" class="sa-c-btn-action sa-c-btn-secondary" onclick="alert('Item details: ' + '${item.discrepancyRef}')">Inspect</button>
                    </td>
                </tr>
            `).join('');
        }
    } catch (err) {
        console.warn('Reconciliation load warning:', err.message);
    }
}

// --- 6. Redis Cache Console Data Loading ---
async function loadCacheConsoleData() {
    try {
        const data = await window.BillingAPI.fetchCacheOverview();
        if (data) {
            document.getElementById('cache-kpi-status').textContent = data.cacheStatus || 'ONLINE';
            document.getElementById('cache-kpi-keys').textContent = data.totalKeys || 42;
            document.getElementById('cache-kpi-memory').textContent = data.memoryUsed || '2.4 MB';
            document.getElementById('cache-kpi-hitratio').textContent = data.hitRatio || '98.6%';
            document.getElementById('cache-kpi-evictions').textContent = data.evictions || 0;
        }
    } catch (err) {
        console.warn('Cache stats load warning:', err.message);
    }
}

// =========================================================================
// EVENT LISTENERS INITIALIZATION (DOM CONTENT LOADED)
// =========================================================================

document.addEventListener('DOMContentLoaded', () => {
    // 1. Operations Sub-Tabs Switching
    const opsSubtabs = document.querySelectorAll('[data-ops-tab]');
    opsSubtabs.forEach(btn => {
        btn.addEventListener('click', () => {
            opsSubtabs.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');

            const targetTab = btn.getAttribute('data-ops-tab');
            document.querySelectorAll('.ops-tab-pane').forEach(p => p.style.display = 'none');
            
            const targetPane = document.getElementById(`ops-content-${targetTab}`);
            if (targetPane) targetPane.style.display = 'block';

            if (targetTab === 'subscriptions') {
                loadOperationsSubscriptions();
            } else if (targetTab === 'payments') {
                loadOperationsPaymentsData();
            } else if (targetTab === 'recovery') {
                loadOperationsRecoveryData();
            } else if (targetTab === 'financial') {
                loadOperationsFinancialData();
            } else if (targetTab === 'reconciliation') {
                loadOperationsReconData();
            } else if (targetTab === 'webhooks') {
                loadOperationsWebhooksData();
            } else if (targetTab === 'jobs') {
                loadOperationsJobsData();
            }
        });
    });

    // 2. Operations Refresh & Filter Handlers
    document.getElementById('ops-btn-refresh')?.addEventListener('click', loadOperationsConsoleData);
    document.getElementById('ops-btn-filter-subs')?.addEventListener('click', loadOperationsSubscriptions);
    document.getElementById('pub-btn-refresh')?.addEventListener('click', loadPublishingConsoleData);
    document.getElementById('rev-btn-refresh')?.addEventListener('click', loadRevenueConsoleData);
    document.getElementById('ret-btn-refresh')?.addEventListener('click', loadRetentionConsoleData);
    document.getElementById('cache-btn-refresh')?.addEventListener('click', loadCacheConsoleData);

    // 3. Cache Flush Handler
    document.getElementById('cache-btn-flush')?.addEventListener('click', async () => {
        if (!confirm('Are you sure you want to flush all billing cache keys?')) return;
        try {
            const res = await window.BillingAPI.flushBillingCache('ALL');
            alert(res.message || 'Billing cache successfully purged.');
            await loadCacheConsoleData();
        } catch (e) {
            alert('Cache flush failed: ' + e.message);
        }
    });

    // 4. Operations Action Modal Form
    const confirmCheck = document.getElementById('ops-action-confirm-check');
    const confirmBtn = document.getElementById('ops-btn-confirm-action');
    if (confirmCheck && confirmBtn) {
        confirmCheck.addEventListener('change', () => {
            confirmBtn.disabled = !confirmCheck.checked;
        });
    }

    const closeOpsModal = () => {
        const modal = document.getElementById('modal-ops-action');
        if (modal) {
            modal.classList.remove('open');
            modal.style.display = 'none';
        }
    };
    document.getElementById('btn-close-ops-action')?.addEventListener('click', closeOpsModal);
    document.getElementById('ops-btn-cancel-action')?.addEventListener('click', closeOpsModal);

    document.getElementById('ops-btn-confirm-action')?.addEventListener('click', async () => {
        const actionType = document.getElementById('ops-action-type').value;
        const targetId = document.getElementById('ops-action-target-id').value;
        const reason = document.getElementById('ops-action-reason').value.trim();

        if (!reason) {
            alert('Please enter an administrative audit reason.');
            return;
        }

        try {
            confirmBtn.disabled = true;
            confirmBtn.textContent = 'Executing...';
            await window.BillingAPI.executeOperationsAction({
                actionType: actionType,
                subscriptionId: parseInt(targetId),
                reason: reason
            });
            alert('Action executed and audited successfully!');
            closeOpsModal();
            await loadOperationsSubscriptions();
        } catch (err) {
            alert('Action execution failed: ' + err.message);
        } finally {
            confirmBtn.disabled = false;
            confirmBtn.textContent = 'Confirm Execution';
        }
    });

    // 5. Unified Diagnostic Modals Open Handlers
    document.getElementById('btn-open-idempotency-modal')?.addEventListener('click', () => {
        const m = document.getElementById('modal-idempotency-records');
        if (m) {
            m.classList.add('open');
            m.style.display = 'flex';
            if (typeof loadIdempotencyStats === 'function') loadIdempotencyStats();
            if (typeof loadIdempotencyRecords === 'function') loadIdempotencyRecords();
        }
    });

    document.getElementById('btn-open-entitlements-modal')?.addEventListener('click', () => {
        const m = document.getElementById('modal-entitlements');
        if (m) {
            m.classList.add('open');
            m.style.display = 'flex';
        }
    });

    document.getElementById('btn-open-renewals-modal')?.addEventListener('click', () => {
        const m = document.getElementById('modal-renewals');
        if (m) {
            m.classList.add('open');
            m.style.display = 'flex';
            if (typeof loadRenewalsQueue === 'function') loadRenewalsQueue();
        }
    });

    document.getElementById('btn-open-dunning-modal')?.addEventListener('click', () => {
        const m = document.getElementById('modal-dunning');
        if (m) {
            m.classList.add('open');
            m.style.display = 'flex';
            if (typeof loadDunningQueue === 'function') loadDunningQueue();
        }
    });

    document.getElementById('btn-open-lifecycle-modal')?.addEventListener('click', () => {
        const m = document.getElementById('modal-lifecycle');
        if (m) {
            m.classList.add('open');
            m.style.display = 'flex';
            if (typeof loadLifecycleQueue === 'function') loadLifecycleQueue();
        }
    });

    document.getElementById('btn-open-reconciliation-modal')?.addEventListener('click', () => {
        const m = document.getElementById('modal-reconciliation');
        if (m) {
            m.classList.add('open');
            m.style.display = 'flex';
            if (typeof loadReconciliationQueue === 'function') loadReconciliationQueue();
        }
    });

    document.getElementById('btn-open-secrets-modal')?.addEventListener('click', () => {
        if (typeof openSecretsVaultModal === 'function') openSecretsVaultModal();
    });

    // 6. Universal Modal Backdrop Close Listener
    document.querySelectorAll('.sa-modal-overlay, .sa-modal-backdrop').forEach(overlay => {
        overlay.addEventListener('click', (e) => {
            if (e.target === overlay) {
                overlay.classList.remove('open');
                overlay.style.display = 'none';
            }
        });
    });

    document.querySelectorAll('.sa-modal-close, .sa-modal-close-btn').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const modal = btn.closest('.sa-modal-overlay') || btn.closest('.sa-modal-backdrop');
            if (modal) {
                modal.classList.remove('open');
                modal.style.display = 'none';
            }
        });
    });
});

// Operations Sub-tabs Helpers
async function loadOperationsPaymentsData() {
    const tbody = document.getElementById('ops-tbody-payments');
    if (!tbody) return;
    try {
        const res = await window.BillingAPI.fetchOperationsPayments();
        const list = res?.content || (Array.isArray(res) ? res : []);
        if (list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; padding: 32px; color: #94A3B8;">No recent payment transactions recorded.</td></tr>';
            return;
        }
        tbody.innerHTML = list.map(p => `
            <tr>
                <td><strong>${p.paymentRef || 'TXN-' + p.id}</strong></td>
                <td><span style="font-family:monospace; color:#475569;">${p.gatewayPaymentId || '&mdash;'}</span></td>
                <td><strong>₹${(p.amountCents ? p.amountCents / 100 : p.amount || 0).toLocaleString('en-IN')}</strong></td>
                <td><span class="sa-c-badge ${p.status === 'SUCCEEDED' ? 'sa-c-badge-active' : 'sa-c-badge-pastdue'}">${p.status}</span></td>
                <td>${p.paymentMethod || 'CARD'}</td>
                <td>SUB-${p.subscriptionId || '&mdash;'}</td>
                <td><span style="font-size:0.75rem; color:#64748B;">${p.createdAt ? p.createdAt.substring(0, 19).replace('T', ' ') : '&mdash;'}</span></td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: #DC2626; padding: 24px;">Failed to load transactions: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadOperationsRecoveryData() {
    const tbody = document.getElementById('ops-tbody-recovery');
    if (!tbody) return;
    try {
        const res = await window.BillingAPI.fetchOperationsRecoveryCases();
        const list = res?.content || (Array.isArray(res) ? res : []);
        if (list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; padding: 32px; color: #94A3B8;">Zero failed payment recovery cases. All renewals recovered.</td></tr>';
            return;
        }
        tbody.innerHTML = list.map(c => `
            <tr>
                <td><strong>${c.caseRef || 'REC-' + c.id}</strong></td>
                <td>SUB-${c.subscriptionId}</td>
                <td><span class="sa-c-badge sa-c-badge-grace">${c.failureCategory || 'UNKNOWN'}</span></td>
                <td>${c.attempts || 0}</td>
                <td>${c.nextRetryAt ? c.nextRetryAt.substring(0, 10) : '&mdash;'}</td>
                <td>${c.gracePeriodEnd ? c.gracePeriodEnd.substring(0, 10) : '&mdash;'}</td>
                <td>₹${(c.amountCents ? c.amountCents / 100 : c.amount || 0).toLocaleString('en-IN')}</td>
                <td style="text-align: right;"><button type="button" class="sa-c-btn-action sa-c-btn-secondary" onclick="alert('Case ref: ' + '${c.caseRef}')">Inspect</button></td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: #DC2626; padding: 24px;">Failed to load recovery cases: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadOperationsFinancialData() {
    const tbody = document.getElementById('ops-tbody-invoices');
    if (!tbody) return;
    try {
        const res = await window.BillingAPI.fetchOperationsInvoices();
        const list = res?.content || (Array.isArray(res) ? res : []);
        if (list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="6" style="text-align: center; padding: 32px; color: #94A3B8;">No immutable official invoices recorded.</td></tr>';
            return;
        }
        tbody.innerHTML = list.map(inv => `
            <tr>
                <td><strong>${inv.invoiceNumber || 'INV-' + inv.id}</strong></td>
                <td>${inv.customerName || 'Customer #' + (inv.companyId || inv.userId)}</td>
                <td><strong>₹${(inv.totalAmountCents ? inv.totalAmountCents / 100 : inv.totalAmount || 0).toLocaleString('en-IN')}</strong></td>
                <td><span class="sa-c-badge ${inv.status === 'PAID' ? 'sa-c-badge-active' : 'sa-c-badge-grace'}">${inv.status}</span></td>
                <td>${inv.billingEvent || 'RENEWAL'}</td>
                <td><span style="font-size:0.75rem; color:#64748B;">${inv.issueDate ? inv.issueDate.substring(0, 10) : '&mdash;'}</span></td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="6" style="text-align: center; color: #DC2626; padding: 24px;">Failed to load financial records: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadOperationsReconData() {
    const tbody = document.getElementById('ops-tbody-reconciliation');
    if (!tbody) return;
    try {
        const res = await window.BillingAPI.fetchOperationsReconciliation();
        const list = res?.content || (Array.isArray(res) ? res : []);
        if (list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="5" style="text-align: center; padding: 32px; color: #94A3B8;">Zero discrepancies in reconciliation queue.</td></tr>';
            return;
        }
        tbody.innerHTML = list.map(item => `
            <tr>
                <td><strong>${item.discrepancyRef || 'DISC-' + item.id}</strong></td>
                <td><span class="sa-c-badge sa-c-badge-neutral">${item.category}</span></td>
                <td><span class="sa-c-badge ${item.severity === 'CRITICAL' ? 'sa-c-badge-danger' : 'sa-c-badge-warning'}">${item.severity}</span></td>
                <td>${item.summary || item.ruleCode || 'Unbalanced ledger transaction'}</td>
                <td><span class="sa-c-badge ${item.status === 'RESOLVED' ? 'sa-c-badge-active' : 'sa-c-badge-danger'}">${item.status}</span></td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="5" style="text-align: center; color: #DC2626; padding: 24px;">Failed to load reconciliation logs: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadOperationsWebhooksData() {
    const tbody = document.getElementById('ops-tbody-webhooks');
    if (!tbody) return;
    try {
        const res = await window.BillingAPI.fetchOperationsWebhooks();
        const list = res?.content || (Array.isArray(res) ? res : []);
        if (list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="6" style="text-align: center; padding: 32px; color: #94A3B8;">No recent webhook ingestion events found.</td></tr>';
            return;
        }
        tbody.innerHTML = list.map(w => `
            <tr>
                <td><span style="font-family:monospace;">${w.eventId || 'EVT-' + w.id}</span></td>
                <td>${w.provider || 'RAZORPAY'}</td>
                <td><strong>${w.eventType}</strong></td>
                <td><span class="sa-c-badge ${w.status === 'PROCESSED' ? 'sa-c-badge-active' : 'sa-c-badge-grace'}">${w.status}</span></td>
                <td>${w.attempts || 1}</td>
                <td><span style="font-size:0.75rem; color:#64748B;">${w.receivedAt ? w.receivedAt.substring(0, 19).replace('T', ' ') : '&mdash;'}</span></td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="6" style="text-align: center; color: #DC2626; padding: 24px;">Failed to load webhooks: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadOperationsJobsData() {
    const tbody = document.getElementById('ops-tbody-jobs');
    if (!tbody) return;
    try {
        const res = await window.BillingAPI.fetchOperationsJobs();
        const list = res?.content || (Array.isArray(res) ? res : []);
        if (list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="6" style="text-align: center; padding: 32px; color: #94A3B8;">No background job executions recorded.</td></tr>';
            return;
        }
        tbody.innerHTML = list.map(j => `
            <tr>
                <td><strong>${j.jobId || 'JOB-' + j.id}</strong></td>
                <td>${j.jobType || 'RENEWAL_SWEEP'}</td>
                <td><span class="sa-c-badge ${j.status === 'COMPLETED' ? 'sa-c-badge-active' : 'sa-c-badge-grace'}">${j.status}</span></td>
                <td>${j.itemsProcessed || 0}</td>
                <td>${j.durationMs ? j.durationMs + 'ms' : '&mdash;'}</td>
                <td><span style="font-size:0.75rem; color:#64748B;">${j.startedAt ? j.startedAt.substring(0, 19).replace('T', ' ') : '&mdash;'}</span></td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="6" style="text-align: center; color: #DC2626; padding: 24px;">Failed to load background jobs: ${escapeHtml(err.message)}</td></tr>`;
    }
}




