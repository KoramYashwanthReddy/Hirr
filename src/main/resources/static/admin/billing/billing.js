/* ==========================================================================
   HYRR ADMIN CONSOLE - BILLING & SUBSCRIPTIONS MODULE LOGIC (.bs-*)
   ========================================================================== */
import { adminBillingApi } from './billing-api.js';

if (typeof window !== 'undefined') window.__bsModuleLoaded = true;

export const sampleBsSubscriptions = [
    {
        id: "cmp-1",
        subId: "CMP-001",
        company: "TechNova Solutions",
        avatar: "T",
        avatarBg: "blue",
        plan: "Enterprise",
        planKey: "enterprise",
        status: "active",
        statusLabel: "ACTIVE",
        cycle: "Monthly",
        cycleKey: "monthly",
        nextBilling: "Oct 12, 2024",
        amount: "$499.00",
        amountVal: "$499.00 / month",
        startDate: "Jan 12, 2024",
        endDate: "-",
        autoRenew: "Enabled",
        industry: "Technology",
        size: "51 - 200 employees",
        email: "billing@technova.com",
        phone: "+91 80 4123 4567",
        website: "https://technova.com"
    },
    {
        id: "cmp-2",
        subId: "CMP-002",
        company: "Acme Corporation",
        avatar: "AC",
        avatarBg: "green",
        plan: "Pro",
        planKey: "pro",
        status: "active",
        statusLabel: "ACTIVE",
        cycle: "Yearly",
        cycleKey: "yearly",
        nextBilling: "Nov 05, 2024",
        amount: "$199.00",
        amountVal: "$2,388.00 / year",
        startDate: "Nov 05, 2023",
        endDate: "Nov 05, 2025",
        autoRenew: "Enabled",
        industry: "Manufacturing",
        size: "201 - 500 employees",
        email: "accounts@acmecorp.com",
        phone: "+1 415 555 0192",
        website: "https://acmecorp.com"
    },
    {
        id: "cmp-3",
        subId: "CMP-003",
        company: "GlobalLogistics Inc",
        avatar: "GL",
        avatarBg: "purple",
        plan: "Business",
        planKey: "business",
        status: "past_due",
        statusLabel: "PAST DUE",
        cycle: "Monthly",
        cycleKey: "monthly",
        nextBilling: "Sep 28, 2024",
        amount: "$199.00",
        amountVal: "$199.00 / month",
        startDate: "Feb 28, 2024",
        endDate: "-",
        autoRenew: "Disabled",
        industry: "Logistics & Supply Chain",
        size: "1000+ employees",
        email: "finance@globallogistics.com",
        phone: "+1 800 555 0144",
        website: "https://globallogistics.com"
    },
    {
        id: "cmp-4",
        subId: "CMP-004",
        company: "CloudScale Labs",
        avatar: "CS",
        avatarBg: "cyan",
        plan: "Startup",
        planKey: "startup",
        status: "active",
        statusLabel: "ACTIVE",
        cycle: "Monthly",
        cycleKey: "monthly",
        nextBilling: "Oct 01, 2024",
        amount: "$49.00",
        amountVal: "$49.00 / month",
        startDate: "Jun 01, 2024",
        endDate: "-",
        autoRenew: "Enabled",
        industry: "SaaS & Cloud Computing",
        size: "1 - 10 employees",
        email: "founders@cloudscale.io",
        phone: "+1 650 555 0122",
        website: "https://cloudscale.io"
    },
    {
        id: "cmp-5",
        subId: "CMP-005",
        company: "CyberShield AI",
        avatar: "CS",
        avatarBg: "teal",
        plan: "Enterprise",
        planKey: "enterprise",
        status: "active",
        statusLabel: "ACTIVE",
        cycle: "Yearly",
        cycleKey: "yearly",
        nextBilling: "Dec 15, 2024",
        amount: "$499.00",
        amountVal: "$5,988.00 / year",
        startDate: "Dec 15, 2023",
        endDate: "Dec 15, 2025",
        autoRenew: "Enabled",
        industry: "Cybersecurity",
        size: "500 - 1000 employees",
        email: "sec-ops@cybershield.ai",
        phone: "+1 202 555 0188",
        website: "https://cybershield.ai"
    },
    {
        id: "cmp-6",
        subId: "CMP-006",
        company: "NexaHealth Systems",
        avatar: "NH",
        avatarBg: "pink",
        plan: "Pro",
        planKey: "pro",
        status: "trial",
        statusLabel: "TRIAL",
        cycle: "Monthly",
        cycleKey: "monthly",
        nextBilling: "Oct 08, 2024",
        amount: "$0.00",
        amountVal: "Trial ($0.00)",
        startDate: "Sep 24, 2024",
        endDate: "Oct 08, 2024",
        autoRenew: "Disabled",
        industry: "Healthcare & MedTech",
        size: "100 - 250 employees",
        email: "admin@nexahealth.org",
        phone: "+1 312 555 0177",
        website: "https://nexahealth.org"
    },
    {
        id: "cmp-7",
        subId: "CMP-007",
        company: "QuantumFin Analytics",
        avatar: "QF",
        avatarBg: "orange",
        plan: "Business",
        planKey: "business",
        status: "active",
        statusLabel: "ACTIVE",
        cycle: "Monthly",
        cycleKey: "monthly",
        nextBilling: "Oct 18, 2024",
        amount: "$199.00",
        amountVal: "$199.00 / month",
        startDate: "Mar 18, 2024",
        endDate: "-",
        autoRenew: "Enabled",
        industry: "Fintech & Banking",
        size: "50 - 100 employees",
        email: "billing@quantumfin.com",
        phone: "+1 212 555 0133",
        website: "https://quantumfin.com"
    },
    {
        id: "cmp-8",
        subId: "CMP-008",
        company: "DataMind Systems",
        avatar: "DM",
        avatarBg: "red",
        plan: "Enterprise",
        planKey: "enterprise",
        status: "cancelled",
        statusLabel: "CANCELLED",
        cycle: "Monthly",
        cycleKey: "monthly",
        nextBilling: "-",
        amount: "$499.00",
        amountVal: "$499.00 / month",
        startDate: "Jan 10, 2023",
        endDate: "Aug 10, 2024",
        autoRenew: "Disabled",
        industry: "Data Science & Big Data",
        size: "200 - 500 employees",
        email: "billing@datamind.io",
        phone: "+1 408 555 0166",
        website: "https://datamind.io"
    },
    {
        id: "cmp-9",
        subId: "CMP-009",
        company: "BioGenetics Labs",
        avatar: "BG",
        avatarBg: "green",
        plan: "Pro",
        planKey: "pro",
        status: "active",
        statusLabel: "ACTIVE",
        cycle: "Yearly",
        cycleKey: "yearly",
        nextBilling: "Jan 20, 2025",
        amount: "$99.00",
        amountVal: "$1,188.00 / year",
        startDate: "Jan 20, 2024",
        endDate: "Jan 20, 2026",
        autoRenew: "Enabled",
        industry: "Biotech & Pharmaceuticals",
        size: "100 - 200 employees",
        email: "contact@biogenetics.com",
        phone: "+1 617 555 0155",
        website: "https://biogenetics.com"
    },
    {
        id: "cmp-10",
        subId: "CMP-010",
        company: "EduSmart Portal",
        avatar: "ES",
        avatarBg: "blue",
        plan: "Startup",
        planKey: "startup",
        status: "active",
        statusLabel: "ACTIVE",
        cycle: "Monthly",
        cycleKey: "monthly",
        nextBilling: "Oct 22, 2024",
        amount: "$49.00",
        amountVal: "$49.00 / month",
        startDate: "May 22, 2024",
        endDate: "-",
        autoRenew: "Enabled",
        industry: "EdTech & Learning",
        size: "10 - 50 employees",
        email: "support@edusmart.edu",
        phone: "+1 206 555 0111",
        website: "https://edusmart.edu"
    }
];

let activeBsSubId = "cmp-1";
let bsCurrentData = [...sampleBsSubscriptions];

export function renderBsTable(items) {
    const tbody = document.getElementById('bs-table-tbody');
    if (!tbody) return;

    if (!items || items.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding: 24px; color:#64748B;">No subscriptions match your search criteria.</td></tr>`;
        return;
    }

    tbody.innerHTML = items.map(item => `
        <tr class="bs-row ${item.id === activeBsSubId ? 'selected' : ''}" data-id="${item.id}" onclick="window.openBsViewSubscriptionModal('${item.id}')">
            <td class="col-comp">
                <div class="bs-avatar ${item.avatarBg}">${item.avatar}</div>
                <div>
                    <div class="bs-comp-name">${item.company}</div>
                    <div class="bs-comp-sub">${item.subId}</div>
                </div>
            </td>
            <td><span class="bs-plan-badge">${item.plan}</span></td>
            <td><span class="bs-status-pill ${item.status}">${item.statusLabel}</span></td>
            <td>${item.cycle}</td>
            <td>${item.nextBilling}</td>
            <td style="font-weight:700; color:#0F172A;">${item.amount}</td>
            <td onclick="event.stopPropagation();" style="position: relative;">
                <div class="bs-action-dropdown-wrapper">
                    <button type="button" class="bs-btn-view" onclick="window.openBsViewSubscriptionModal('${item.id}')">View</button>
                    <button type="button" class="bs-btn-dots" onclick="window.toggleBsActionMenu('${item.id}', event)" title="More options">•••</button>
                    
                    <div class="bs-action-menu" id="bs-action-menu-${item.id}" style="display: none;" onclick="event.stopPropagation()">
                        <button type="button" class="bs-menu-item" onclick="window.openBsViewSubscriptionModal('${item.id}'); window.closeBsActionMenus();">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                            <span>View Details</span>
                        </button>
                        <button type="button" class="bs-menu-item" onclick="window.editBsPlan('${item.id}'); window.closeBsActionMenus();">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                            <span>Edit Plan</span>
                        </button>
                        <button type="button" class="bs-menu-item" onclick="window.toggleBsStatus('${item.id}'); window.closeBsActionMenus();">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>
                            <span>Toggle Status</span>
                        </button>
                        <button type="button" class="bs-menu-item" onclick="window.downloadBsInvoice('${item.id}'); window.closeBsActionMenus();">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                            <span>Download Invoice</span>
                        </button>
                        <button type="button" class="bs-menu-item" onclick="window.sendBsPaymentReminder('${item.id}'); window.closeBsActionMenus();">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>
                            <span>Send Reminder</span>
                        </button>
                        <div class="bs-menu-divider"></div>
                        <button type="button" class="bs-menu-item danger" onclick="window.cancelBsSubscription('${item.id}'); window.closeBsActionMenus();">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                            <span>Cancel Subscription</span>
                        </button>
                    </div>
                </div>
            </td>
        </tr>
    `).join('');

    const countEl = document.getElementById('bs-showing-count');
    if (countEl) {
        countEl.textContent = `Showing 1–${items.length} of ${sampleBsSubscriptions.length} subscriptions`;
    }
}

export function selectBsRow(id) {
    activeBsSubId = id;

    const rows = document.querySelectorAll('#bs-table-tbody tr');
    rows.forEach(r => {
        if (r.getAttribute('data-id') === id) {
            r.classList.add('selected');
        } else {
            r.classList.remove('selected');
        }
    });

    const item = sampleBsSubscriptions.find(s => s.id === id);
    if (!item) return;

    // Update Right Column Subscription Details Panel
    const avatarEl = document.getElementById('bs-detail-avatar');
    if (avatarEl) {
        avatarEl.className = `bs-detail-avatar ${item.avatarBg}`;
        avatarEl.textContent = item.avatar;
    }

    const nameEl = document.getElementById('bs-detail-comp-name');
    if (nameEl) nameEl.textContent = item.company;

    const pillEl = document.getElementById('bs-detail-status-pill');
    if (pillEl) {
        pillEl.className = `bs-status-pill ${item.status}`;
        pillEl.textContent = item.statusLabel;
    }

    const metaEl = document.getElementById('bs-detail-meta-text');
    if (metaEl) metaEl.textContent = `${item.subId} • ${item.plan} plan • Renews on ${item.nextBilling}`;

    const dtPlan = document.getElementById('dt-plan');
    if (dtPlan) dtPlan.textContent = item.plan;

    const dtStatus = document.getElementById('dt-status');
    if (dtStatus) {
        dtStatus.className = `bs-status-pill ${item.status}`;
        dtStatus.textContent = item.statusLabel;
    }

    const dtCycle = document.getElementById('dt-cycle');
    if (dtCycle) dtCycle.textContent = item.cycle;

    const dtNext = document.getElementById('dt-next');
    if (dtNext) dtNext.textContent = item.nextBilling;

    const dtAmount = document.getElementById('dt-amount');
    if (dtAmount) dtAmount.textContent = item.amountVal;

    const dtStart = document.getElementById('dt-start');
    if (dtStart) dtStart.textContent = item.startDate;

    const dtEnd = document.getElementById('dt-end');
    if (dtEnd) dtEnd.textContent = item.endDate;

    const dtAutoRenew = document.getElementById('dt-autorenew');
    if (dtAutoRenew) {
        dtAutoRenew.className = item.autoRenew === 'Enabled' ? 'val green' : 'val';
        dtAutoRenew.textContent = item.autoRenew;
    }

    const dtIndustry = document.getElementById('dt-industry');
    if (dtIndustry) dtIndustry.textContent = item.industry;

    const dtSize = document.getElementById('dt-size');
    if (dtSize) dtSize.textContent = item.size;

    const dtEmail = document.getElementById('dt-email');
    if (dtEmail) dtEmail.textContent = item.email;

    const dtPhone = document.getElementById('dt-phone');
    if (dtPhone) dtPhone.textContent = item.phone;

    const dtWebsite = document.getElementById('dt-website');
    if (dtWebsite) {
        dtWebsite.textContent = `${item.website} ↗`;
        dtWebsite.href = item.website;
    }
}

export function openBsViewSubscriptionModal(id) {
    selectBsRow(id);
    const item = sampleBsSubscriptions.find(s => s.id === id);
    if (!item) return;

    // Pop-up header
    const popAvatar = document.getElementById('bs-pop-avatar');
    if (popAvatar) {
        popAvatar.className = `bs-detail-avatar ${item.avatarBg}`;
        popAvatar.textContent = item.avatar;
    }

    const popName = document.getElementById('bs-pop-company-name');
    if (popName) popName.textContent = item.company;

    const popStatusPill = document.getElementById('bs-pop-status-pill');
    if (popStatusPill) {
        popStatusPill.className = `bs-status-pill ${item.status}`;
        popStatusPill.textContent = item.statusLabel;
    }

    const popMeta = document.getElementById('bs-pop-meta-text');
    if (popMeta) popMeta.textContent = `${item.subId} • ${item.plan} plan • Renews on ${item.nextBilling}`;

    // Pop-up body fields
    const popPlan = document.getElementById('bs-pop-plan');
    if (popPlan) popPlan.textContent = item.plan;

    const popStatus = document.getElementById('bs-pop-status');
    if (popStatus) {
        popStatus.className = `bs-status-pill ${item.status}`;
        popStatus.textContent = item.statusLabel;
    }

    const popCycle = document.getElementById('bs-pop-cycle');
    if (popCycle) popCycle.textContent = item.cycle;

    const popNext = document.getElementById('bs-pop-next');
    if (popNext) popNext.textContent = item.nextBilling;

    const popAmount = document.getElementById('bs-pop-amount');
    if (popAmount) popAmount.textContent = item.amountVal;

    const popStart = document.getElementById('bs-pop-start');
    if (popStart) popStart.textContent = item.startDate;

    const popEnd = document.getElementById('bs-pop-end');
    if (popEnd) popEnd.textContent = item.endDate;

    const popAutoRenew = document.getElementById('bs-pop-autorenew');
    if (popAutoRenew) {
        popAutoRenew.className = item.autoRenew === 'Enabled' ? 'val green' : 'val';
        popAutoRenew.textContent = item.autoRenew;
    }

    const popIndustry = document.getElementById('bs-pop-industry');
    if (popIndustry) popIndustry.textContent = item.industry;

    const popSize = document.getElementById('bs-pop-size');
    if (popSize) popSize.textContent = item.size;

    const popEmail = document.getElementById('bs-pop-email');
    if (popEmail) popEmail.textContent = item.email;

    const popPhone = document.getElementById('bs-pop-phone');
    if (popPhone) popPhone.textContent = item.phone;

    const popWebsite = document.getElementById('bs-pop-website');
    if (popWebsite) {
        popWebsite.textContent = `${item.website} ↗`;
        popWebsite.href = item.website;
    }

    if (typeof window.openUmModal === 'function') {
        window.openUmModal('bs-modal-view-subscription');
    }
}

export function toggleBsFilterPopover(e) {
    if (e) e.stopPropagation();
    const pop = document.getElementById('bs-filter-popover');
    if (!pop) return;
    const isShowing = pop.style.display !== 'none';
    closeBsActionMenus();
    pop.style.display = isShowing ? 'none' : 'block';
}

export function updateBsFilterBadge() {
    const statusVal = document.getElementById('bs-filter-status')?.value || 'all';
    const planVal = document.getElementById('bs-filter-plan')?.value || 'all';
    const cycleVal = document.getElementById('bs-filter-cycle')?.value || 'all';

    let count = 0;
    if (statusVal !== 'all') count++;
    if (planVal !== 'all') count++;
    if (cycleVal !== 'all') count++;

    const badge = document.getElementById('bs-filter-badge');
    const toggleBtn = document.getElementById('bs-btn-filter-toggle');
    if (badge) {
        if (count > 0) {
            badge.textContent = count;
            badge.style.display = 'inline-flex';
            if (toggleBtn) toggleBtn.classList.add('active');
        } else {
            badge.style.display = 'none';
            if (toggleBtn) toggleBtn.classList.remove('active');
        }
    }
}

export function applyBsFiltersFromPopover() {
    filterBsTable();
    updateBsFilterBadge();
    const pop = document.getElementById('bs-filter-popover');
    if (pop) pop.style.display = 'none';
    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) toastFn(`Applied filters: ${bsCurrentData.length} subscriptions found`, 'success');
}

export function closeBsActionMenus() {
    const menus = document.querySelectorAll('.bs-action-menu');
    menus.forEach(m => m.style.display = 'none');
}

export function toggleBsActionMenu(id, event) {
    if (event) event.stopPropagation();
    const targetMenu = document.getElementById(`bs-action-menu-${id}`);
    if (!targetMenu) return;

    const isVisible = targetMenu.style.display !== 'none';
    closeBsActionMenus();
    const pop = document.getElementById('bs-filter-popover');
    if (pop) pop.style.display = 'none';

    if (!isVisible) {
        targetMenu.style.display = 'flex';
    }
}

export function editBsPlan(id) {
    const item = sampleBsSubscriptions.find(s => s.id === id);
    if (!item) return;

    const plans = ['Enterprise', 'Pro', 'Business', 'Startup'];
    const currentPlan = item.plan;
    const nextPlan = plans[(plans.indexOf(currentPlan) + 1) % plans.length];

    const newPlan = prompt(`Change plan for ${item.company}:\n(Available: Enterprise, Pro, Business, Startup)`, nextPlan);
    if (newPlan && newPlan.trim()) {
        item.plan = newPlan.trim();
        item.planKey = item.plan.toLowerCase();
        filterBsTable();
        const toastFn = window.showToast || window.aeShowToast;
        if (toastFn) toastFn(`Updated plan for ${item.company} to "${item.plan}"`, 'success');
    }
}

export function toggleBsStatus(id) {
    const item = sampleBsSubscriptions.find(s => s.id === id);
    if (!item) return;

    const statuses = ['active', 'past_due', 'trial', 'cancelled'];
    const labels = { active: 'ACTIVE', past_due: 'PAST DUE', trial: 'TRIAL', cancelled: 'CANCELLED' };
    const nextIndex = (statuses.indexOf(item.status) + 1) % statuses.length;
    item.status = statuses[nextIndex];
    item.statusLabel = labels[item.status];

    filterBsTable();
    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) toastFn(`Updated status for ${item.company} to "${item.statusLabel}"`, 'success');
}

export function downloadBsInvoice(id) {
    const item = sampleBsSubscriptions.find(s => s.id === id);
    if (!item) return;

    const invoiceContent = `========================================
HYRR RECRUITMENT PLATFORM INVOICE
========================================
Company: ${item.company} (${item.subId})
Plan: ${item.plan}
Amount: ${item.amountVal}
Status: ${item.statusLabel}
Billing Cycle: ${item.cycle}
Next Billing: ${item.nextBilling}
Contact Email: ${item.email}
Date Issued: ${new Date().toLocaleDateString()}
========================================`;

    const blob = new Blob([invoiceContent], { type: 'text/plain' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `Invoice_${item.subId}_${item.company.replace(/[^a-zA-Z0-9]/g, '_')}.txt`;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    URL.revokeObjectURL(url);

    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) toastFn(`Downloaded invoice for ${item.company}`, 'success');
}

export function sendBsPaymentReminder(id) {
    const item = sampleBsSubscriptions.find(s => s.id === id);
    if (!item) return;

    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) toastFn(`Payment reminder sent to ${item.email} for ${item.company}`, 'info');
}

export function cancelBsSubscription(id) {
    const item = sampleBsSubscriptions.find(s => s.id === id);
    if (!item) return;

    if (confirm(`Are you sure you want to cancel the subscription for ${item.company}?`)) {
        item.status = 'cancelled';
        item.statusLabel = 'CANCELLED';
        item.autoRenew = 'Disabled';
        filterBsTable();
        const toastFn = window.showToast || window.aeShowToast;
        if (toastFn) toastFn(`Subscription cancelled for ${item.company}`, 'warning');
    }
}

export function filterBsTable() {
    const searchVal = (document.getElementById('bs-search-input')?.value || '').toLowerCase();
    const statusVal = document.getElementById('bs-filter-status')?.value || 'all';
    const planVal = document.getElementById('bs-filter-plan')?.value || 'all';
    const cycleVal = document.getElementById('bs-filter-cycle')?.value || 'all';

    const filtered = sampleBsSubscriptions.filter(item => {
        const matchesSearch = !searchVal || 
            item.company.toLowerCase().includes(searchVal) ||
            item.subId.toLowerCase().includes(searchVal) ||
            item.plan.toLowerCase().includes(searchVal) ||
            item.email.toLowerCase().includes(searchVal);
        const matchesStatus = statusVal === 'all' || item.status === statusVal;
        const matchesPlan = planVal === 'all' || item.planKey === planVal;
        const matchesCycle = cycleVal === 'all' || item.cycleKey === cycleVal;

        return matchesSearch && matchesStatus && matchesPlan && matchesCycle;
    });

    bsCurrentData = filtered;
    renderBsTable(filtered);
}

export function resetBsFilters() {
    const searchInp = document.getElementById('bs-search-input');
    if (searchInp) searchInp.value = '';
    const statusSel = document.getElementById('bs-filter-status');
    if (statusSel) statusSel.value = 'all';
    const planSel = document.getElementById('bs-filter-plan');
    if (planSel) planSel.value = 'all';
    const cycleSel = document.getElementById('bs-filter-cycle');
    if (cycleSel) cycleSel.value = 'all';

    updateBsFilterBadge();
    const pop = document.getElementById('bs-filter-popover');
    if (pop) pop.style.display = 'none';

    bsCurrentData = [...sampleBsSubscriptions];
    renderBsTable(bsCurrentData);
    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) toastFn('Filters reset to default');
}

export function initBillingViewContent() {
    renderBsTable(sampleBsSubscriptions);
    selectBsRow(activeBsSubId);
}

export async function loadBillingView() {
    const viewContainer = document.getElementById('view-billing');
    if (!viewContainer) return;
    if (!viewContainer.children || viewContainer.children.length === 0) {
        const paths = [
            'billing/billing.html',
            './billing/billing.html',
            'admin/billing/billing.html',
            '/admin/billing/billing.html'
        ];
        for (const p of paths) {
            try {
                const res = await fetch(p).catch(() => null);
                if (res && res.ok) {
                    const html = await res.text();
                    if (html && html.trim().length > 0) {
                        viewContainer.innerHTML = html;
                        break;
                    }
                }
            } catch(e) {}
        }
    }
    initBillingViewContent();
}

if (typeof document !== 'undefined') {
    document.addEventListener('click', (e) => {
        const popPopover = document.getElementById('bs-filter-popover');
        const toggleBtn = document.getElementById('bs-btn-filter-toggle');
        if (popPopover && popPopover.style.display !== 'none') {
            if (!popPopover.contains(e.target) && (!toggleBtn || !toggleBtn.contains(e.target))) {
                popPopover.style.display = 'none';
            }
        }

        if (!e.target.closest('.bs-action-dropdown-wrapper')) {
            closeBsActionMenus();
        }
    });
}

// Window bindings
if (typeof window !== 'undefined') {
    window.sampleBsSubscriptions = sampleBsSubscriptions;
    window.renderBsTable = renderBsTable;
    window.selectBsRow = selectBsRow;
    window.openBsViewSubscriptionModal = openBsViewSubscriptionModal;
    window.filterBsTable = filterBsTable;
    window.resetBsFilters = resetBsFilters;
    window.initBillingViewContent = initBillingViewContent;
    window.loadBillingView = loadBillingView;
    window.ensureBillingViewLoaded = loadBillingView;
    window.toggleBsFilterPopover = toggleBsFilterPopover;
    window.updateBsFilterBadge = updateBsFilterBadge;
    window.applyBsFiltersFromPopover = applyBsFiltersFromPopover;
    window.closeBsActionMenus = closeBsActionMenus;
    window.toggleBsActionMenu = toggleBsActionMenu;
    window.editBsPlan = editBsPlan;
    window.toggleBsStatus = toggleBsStatus;
    window.downloadBsInvoice = downloadBsInvoice;
    window.sendBsPaymentReminder = sendBsPaymentReminder;
    window.cancelBsSubscription = cancelBsSubscription;

    window.switchBsTab = function(btn, tab) {
        const tabs = document.querySelectorAll('.bs-tabs-bar .bs-tab-btn');
        tabs.forEach(t => t.classList.remove('active'));
        if (btn) btn.classList.add('active');
        const toastFn = window.showToast || window.aeShowToast;
        if (toastFn) toastFn(`Switched tab to: ${tab}`);
    };

    window.switchBsSubTab = function(btn, tab) {
        const tabs = document.querySelectorAll('.bs-sub-tabs .bs-sub-tab');
        tabs.forEach(t => t.classList.remove('active'));
        if (btn) btn.classList.add('active');
        const toastFn = window.showToast || window.aeShowToast;
        if (toastFn) toastFn(`Switched view detail to: ${tab}`);
    };

    window.switchBsPopSubTab = function(btn, tabId) {
        const tabs = document.querySelectorAll('#bs-modal-view-subscription .bs-sub-tab');
        tabs.forEach(t => t.classList.remove('active'));
        if (btn) btn.classList.add('active');

        const contents = document.querySelectorAll('#bs-modal-view-subscription .bs-pop-tab-content');
        contents.forEach(c => c.style.display = 'none');

        const target = document.getElementById(`bs-${tabId}`);
        if (target) target.style.display = 'block';
        else {
            const first = document.getElementById('bs-pop-tab-overview');
            if (first) first.style.display = 'block';
        }
    };

    window.exportBsData = function() {
        const toastFn = window.showToast || window.aeShowToast;
        if (toastFn) toastFn("Exporting Subscriptions dataset (CSV/Excel)...", "info");
    };

    window.openBsSettingsModal = function() {
        const toastFn = window.showToast || window.aeShowToast;
        if (toastFn) toastFn("Opening Billing Settings modal...", "info");
    };

    window.openBsCreateModal = function() {
        const toastFn = window.showToast || window.aeShowToast;
        if (toastFn) toastFn("Opening Create Subscription modal...", "info");
    };

    window.editBsSubscription = function() {
        const toastFn = window.showToast || window.aeShowToast;
        if (toastFn) toastFn(`Editing subscription for ${activeBsSubId}`, "info");
    };

    window.openBsRowMenu = function(id, event) {
        if (event) event.stopPropagation();
        toggleBsActionMenu(id, event);
    };

    window.changeBsPageSize = function(size) {
        const toastFn = window.showToast || window.aeShowToast;
        if (toastFn) toastFn(`Rows per page set to ${size}`);
    };
}
