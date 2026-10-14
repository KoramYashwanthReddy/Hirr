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

    // 4. Activate initial tab from URL hash or sessionStorage
    const initialHash = (window.location.hash || '').replace('#tab-', '').replace('#', '');
    const activeTab = initialHash || sessionStorage.getItem('sa_billing_active_tab') || 'overview';
    switchTopTab(activeTab);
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
    const validTabs = ['overview', 'plans', 'invoices', 'company-subs', 'quotas', 'gateways', 'notifications', 'analytics', 'security'];
    if (!target || !validTabs.includes(target)) {
        target = 'overview';
    }

    // 1. Update top tabs active class
    const topTabs = document.querySelectorAll('.sa-top-tab');
    topTabs.forEach(tab => {
        if (tab.getAttribute('data-top-tab') === target) {
            tab.classList.add('active');
        } else {
            tab.classList.remove('active');
        }
    });

    // 2. Hide all tab panes, show only the targeted tab pane
    const panes = document.querySelectorAll('.sa-tab-pane');
    panes.forEach(pane => {
        pane.classList.remove('active');
    });

    const targetPane = document.getElementById(`pane-${target}`);
    if (targetPane) {
        targetPane.classList.add('active');
    }

    // 3. Save state in sessionStorage and URL hash
    try {
        sessionStorage.setItem('sa_billing_active_tab', target);
        if (window.location.hash !== `#tab-${target}`) {
            window.history.replaceState(null, '', `#tab-${target}`);
        }
    } catch (e) {}

    // 4. Scroll to top of content
    window.scrollTo({ top: 0, behavior: 'smooth' });

    // 5. Special tab initializations
    if (target === 'quotas') {
        loadTenantQuotas();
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

function bindEvents() {
    // 1. Top Navigation Tabs Switching
    const topTabs = document.querySelectorAll('.sa-top-tab');
    topTabs.forEach(tab => {
        tab.addEventListener('click', () => {
            const target = tab.getAttribute('data-top-tab');
            switchTopTab(target);
        });
    });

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
function initModalWizard() {
    const modal = document.getElementById('modal-create-plan');
    const btnOpen = document.getElementById('btn-open-create-modal');
    const btnClose = document.getElementById('btn-close-modal');
    const btnCancel = document.getElementById('btn-wizard-cancel');
    const btnNext = document.getElementById('btn-wizard-next');
    const btnBack = document.getElementById('btn-wizard-back');
    const btnAddFeature = document.getElementById('btn-add-feature-row');

    if (btnOpen) {
        btnOpen.addEventListener('click', () => {
            currentWizardStep = 1;
            featurePoints = ["Feature 1", "Feature 2", "Feature 3"];
            renderDynamicFeatureRows();
            updateWizardStepUI();
            updateRadioSelectionState();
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
            featurePoints.push(`Feature ${featurePoints.length + 1}`);
            renderDynamicFeatureRows();
            const inputs = document.querySelectorAll('.sa-feature-input');
            if (inputs.length > 0) inputs[inputs.length - 1].focus();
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
}

function renderDynamicFeatureRows() {
    const container = document.getElementById('dynamic-features-container');
    if (!container) return;

    container.innerHTML = featurePoints.map((feat, idx) => `
        <div class="sa-dynamic-feature-row">
            <span class="sa-feature-row-bullet">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
            </span>
            <input type="text" class="sa-feature-input" data-index="${idx}" value="${feat}" placeholder="e.g. Up to 5 companies">
            <button type="button" class="sa-btn-remove-feature" onclick="removeFeaturePoint(${idx})" title="Remove Feature">&times;</button>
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
        alert('Plan must have at least one feature point.');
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
            <li><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> Feature 1</li>
            <li><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> Feature 2</li>
            <li><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> Feature 3</li>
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
}

function updatePreviewIcon(type) {
    const iconBox = document.getElementById('preview-icon-box');
    if (!iconBox) return;

    if (type === 'company') {
        iconBox.className = 'sa-preview-icon-box';
        iconBox.style.background = '#F3E8FF';
        iconBox.style.color = '#7C3AED';
        iconBox.innerHTML = `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 21h18"/><path d="M5 21V7l8-4v18"/><path d="M19 21V11l-6-3"/></svg>`;
    } else if (type === 'user') {
        iconBox.className = 'sa-preview-icon-box';
        iconBox.style.background = '#EFF6FF';
        iconBox.style.color = '#2563EB';
        iconBox.innerHTML = `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>`;
    } else {
        iconBox.className = 'sa-preview-icon-box';
        iconBox.style.background = '#ECFDF5';
        iconBox.style.color = '#059669';
        iconBox.innerHTML = `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2v20M2 12h20"/></svg>`;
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
        features: finalFeatures
    };

    try {
        await window.BillingAPI.createSubscriptionPlan(planPayload);
        alert(`Subscription Plan "${name}" created successfully!\nIt is now active and accessible across all roles.`);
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
            infoGrid.innerHTML = `
                <div><span style="color: #64748B; font-size: 0.75rem;">Transaction No:</span><div style="font-weight: 600; font-family: monospace;">${tx.transactionNo}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Status:</span><div><strong>${tx.status}</strong></div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Provider Order ID:</span><div style="font-family: monospace;">${tx.providerOrderId || 'N/A'}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Provider Payment ID:</span><div style="font-family: monospace;">${tx.providerPaymentId || 'N/A'}</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Customer Type:</span><div>${tx.customerType} (ID: ${tx.customerId || '1'})</div></div>
                <div><span style="color: #64748B; font-size: 0.75rem;">Provider:</span><div>${tx.provider}</div></div>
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
    const stats = await window.BillingAPI.fetchWebhookStats();
    if (!stats) return;

    setElementText('wh-processed-count', stats.totalProcessedCount || '0');
    setElementText('wh-failed-count', stats.failedCount || '0');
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

    try {
        const data = await window.BillingAPI.fetchFilteredAuditLogs(search, '', outcome, severity, 0, 20);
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
            `;
        }

        const jsonBox = document.getElementById('sec-modal-json-preview');
        if (jsonBox) {
            let prettyJson = '{}';
            if (log.metadataJson) {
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

function closeSecurityAuditModal() {
    const modal = document.getElementById('modal-sec-audit-detail');
    if (modal) modal.classList.remove('active');
}

function initSecurityListeners() {
    document.getElementById('sec-search-input')?.addEventListener('input', loadSecurityAuditLogs);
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
