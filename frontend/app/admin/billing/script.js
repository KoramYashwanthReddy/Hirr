/* ==========================================================================
   HYRR ADMIN CONSOLE - BILLING & SUBSCRIPTIONS MODULE LOGIC (.bs-*)
   ========================================================================== */
import { adminBillingApi } from './api.js';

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
            <td style="font-weight:600; color:#0F172A;">${item.amount}</td>
            <td onclick="event.stopPropagation();" style="position: relative;">
                <div class="bs-action-dropdown-wrapper">
                    <button type="button" class="bs-btn-view" onclick="window.openBsViewSubscriptionModal('${item.id}')">View</button>
                    <button type="button" class="bs-btn-dots" onclick="window.toggleBsActionMenu('${item.id}', event)" title="More options" aria-label="More options"><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="1.5"/><circle cx="19" cy="12" r="1.5"/><circle cx="5" cy="12" r="1.5"/></svg></button>
                    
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
    syncAdminPlans();

    window.addEventListener('hyrr-plan-created', () => syncAdminPlans());
    window.addEventListener('storage', (e) => {
        if (e.key === 'hyrr_subscription_plans') syncAdminPlans();
    });
}

export async function syncAdminPlans() {
    const plansGrid = document.getElementById('bs-plans-grid');
    const planSelect = document.getElementById('bs-cs-plan-select');

    let plans = [];
    try {
        const res = await fetch('/api/v1/plans');
        if (res.ok) {
            const data = await res.json();
            if (data.data && data.data.length > 0) plans = data.data;
        }
    } catch (e) {}

    if (plans.length === 0) {
        try {
            const cached = localStorage.getItem('hyrr_subscription_plans');
            if (cached) plans = JSON.parse(cached);
        } catch (e) {}
    }

    if (!plans || plans.length === 0) return;

    if (planSelect) {
        const existingVals = Array.from(planSelect.options).map(o => o.value);
        plans.forEach(p => {
            const val = p.name || p.code;
            if (!existingVals.includes(val)) {
                const opt = document.createElement('option');
                opt.value = val;
                const pPrice = typeof p.price === 'number' ? '₹' + p.price.toLocaleString('en-IN') : (p.price || '₹0');
                opt.textContent = `${p.name} (${pPrice})`;
                planSelect.appendChild(opt);
            }
        });
    }

    if (plansGrid) {
        plansGrid.innerHTML = plans.map(p => {
            const price = typeof p.price === 'number' ? `₹${p.price.toLocaleString('en-IN')}` : (p.price || '₹0');
            const cycle = p.billingInterval === 'ANNUAL' ? 'yr' : 'mo';
            return `
                <div style="background:#FFF; border:1px solid #E2E8F0; border-radius:12px; padding:20px; border-top:3px solid #2563EB;">
                    <div style="display:flex; justify-content:space-between; align-items:center;">
                        <h4 style="margin:0; font-size:1.1rem; color:#0F172A;">${p.name}</h4>
                        <span style="font-size:0.7rem; font-weight:700; background:#EFF6FF; color:#2563EB; padding:2px 8px; border-radius:4px;">${p.audience || p.planType || 'ACTIVE'}</span>
                    </div>
                    <div style="font-size:1.5rem; font-weight:700; color:#2563EB; margin:10px 0;">${price} <span style="font-size:0.8rem; font-weight:400; color:#64748B;">/${cycle}</span></div>
                    <p style="font-size:0.8rem; color:#64748B; margin:0 0 14px 0;">${p.description || p.tagline || 'Subscription Plan'}</p>
                    <button type="button" class="bs-btn-outline" style="width:100%; justify-content:center;" onclick="window.openBsSettingsModal ? window.openBsSettingsModal() : null">Manage Tier</button>
                </div>
            `;
        }).join('');
    }
}

export async function loadBillingView() {
    const viewContainer = document.getElementById('view-billing');
    if (!viewContainer) return;
    if (!viewContainer.children || viewContainer.children.length === 0) {
        const paths = [
            'billing/index.html',
            './billing/index.html',
            'admin/billing/index.html',
            '/app/admin/billing/index.html',
            'billing/billing.html',
            './billing/billing.html',
            'admin/billing/billing.html',
            '/app/admin/billing/billing.html'
        ];
        for (const p of paths) {
            try {
                const res = await fetch(p).catch(() => null);
                if (res && res.ok) {
                    const html = await res.text();
                    if (html && html.trim().length > 0) {
                        const parser = new DOMParser();
                        const doc = parser.parseFromString(html, 'text/html');
                        const targetEl = doc.querySelector('#view-billing');
                        viewContainer.innerHTML = targetEl ? targetEl.innerHTML : html;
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
        if (!tab) return;
        const tabs = document.querySelectorAll('.bs-tabs-bar .bs-tab-btn');
        tabs.forEach(t => t.classList.remove('active'));
        if (btn) btn.classList.add('active');

        const panels = document.querySelectorAll('.bs-tab-panel');
        panels.forEach(panel => {
            if (panel.id === `bs-tab-${tab}`) {
                panel.classList.add('active');
                panel.style.display = 'block';
            } else {
                panel.classList.remove('active');
                panel.style.display = 'none';
            }
        });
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
        const modal = document.getElementById('bs-modal-billing-settings');
        if (modal) {
            modal.style.display = 'flex';
            modal.classList.add('active');
        }
    };

    window.switchBsSetSubTab = function(btn, tabName) {
        const tabs = document.querySelectorAll('.bs-set-tab');
        tabs.forEach(t => t.classList.remove('active'));
        if (btn) btn.classList.add('active');
        const toastFn = window.showToast || window.aeShowToast;
        if (toastFn) toastFn(`Switched to Billing Settings > ${tabName.toUpperCase()} tab`, 'info');
    };

    window.updateBsSetPreview = function() {
        const nameVal = document.getElementById('bs-set-org-name')?.value.trim() || 'Hyrr Technologies Pvt. Ltd.';
        const emailVal = document.getElementById('bs-set-org-email')?.value.trim() || 'billing@hyrr.com';
        const phoneVal = document.getElementById('bs-set-org-phone')?.value.trim() || '+91 98765 43210';
        const webVal = document.getElementById('bs-set-org-website')?.value.trim() || 'https://hyrr.com';
        const addrVal = document.getElementById('bs-set-org-address')?.value.replace(/\n/g, '<br>') || '4th Floor, Tech Park, HITEC City<br>Hyderabad, Telangana 500081<br>India';

        const prevName = document.getElementById('bs-set-prev-name');
        const prevEmail = document.getElementById('bs-set-prev-email');
        const prevPhone = document.getElementById('bs-set-prev-phone');
        const prevWeb = document.getElementById('bs-set-prev-web');
        const prevAddr = document.getElementById('bs-set-prev-addr');

        if (prevName) prevName.textContent = nameVal;
        if (prevEmail) prevEmail.textContent = emailVal;
        if (prevPhone) prevPhone.textContent = phoneVal;
        if (prevWeb) prevWeb.textContent = webVal;
        if (prevAddr) prevAddr.innerHTML = addrVal;
    };

    window.saveBsBillingSettings = function(e) {
        if (e) e.preventDefault();
        const modal = document.getElementById('bs-modal-billing-settings');
        if (modal) {
            modal.style.display = 'none';
            modal.classList.remove('active');
        }
        const toastFn = window.showToast || window.aeShowToast;
        if (toastFn) toastFn('Billing Settings saved successfully!', 'success');
        else alert('Billing Settings saved successfully!');
    };

    window.resetBsBillingSettings = function() {
        const form = document.getElementById('form-bs-billing-settings');
        if (form) form.reset();
        window.updateBsSetPreview();
        const toastFn = window.showToast || window.aeShowToast;
        if (toastFn) toastFn('Billing Settings reset to default values.', 'info');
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

/* ==========================================================================
   CREATE SUBSCRIPTION WIZARD LOGIC
   ========================================================================== */
let bsCsCurrentStep = 1;
let bsCsSelectedCustomer = null;
let bsCsSelectedPlan = null;
let bsCsBillingCycle = 'Monthly';

window.openBsCreateModal = function() {
    const modal = document.getElementById('bs-modal-create-subscription');
    const form = document.getElementById('form-bs-create-subscription');
    if (form) form.reset();
    
    bsCsSelectedCustomer = null;
    bsCsSelectedPlan = null;
    bsCsBillingCycle = 'Monthly';

    // Reset customer preview
    const compPreviewTitle = document.getElementById('bs-cs-comp-preview-title');
    const compPreviewSub = document.getElementById('bs-cs-comp-preview-sub');
    if (compPreviewTitle) compPreviewTitle.textContent = 'No company selected';
    if (compPreviewSub) compPreviewSub.textContent = 'Select a company to continue';

    const compPreviewBox = document.getElementById('bs-cs-company-preview');
    if (compPreviewBox) {
        compPreviewBox.style.background = '#F8FAFC';
        compPreviewBox.style.borderColor = '#E2E8F0';
    }

    // Reset plan preview
    const planPreviewTitle = document.getElementById('bs-cs-plan-preview-title');
    const planPreviewSub = document.getElementById('bs-cs-plan-preview-sub');
    if (planPreviewTitle) planPreviewTitle.textContent = 'No plan selected';
    if (planPreviewSub) planPreviewSub.textContent = 'Plan details will appear here';

    const planPreviewBox = document.getElementById('bs-cs-plan-preview');
    if (planPreviewBox) {
        planPreviewBox.style.background = '#F8FAFC';
        planPreviewBox.style.borderColor = '#E2E8F0';
    }

    window.bsCsSetStep(1);

    if (modal) {
        modal.style.display = 'flex';
        modal.classList.add('active');
    }
};

window.bsCsSetStep = function(stepNum) {
    if (stepNum < 1 || stepNum > 4) return;
    bsCsCurrentStep = stepNum;

    for (let i = 1; i <= 4; i++) {
        const stepEl = document.getElementById(`bs-cs-step-${i}`);
        const paneEl = document.getElementById(`bs-cs-pane-${i}`);

        if (stepEl) {
            stepEl.classList.remove('active', 'completed');
            if (i === stepNum) {
                stepEl.classList.add('active');
            } else if (i < stepNum) {
                stepEl.classList.add('completed');
            }
        }

        if (paneEl) {
            if (i === stepNum) {
                paneEl.classList.add('active');
                paneEl.style.display = 'block';
            } else {
                paneEl.classList.remove('active');
                paneEl.style.display = 'none';
            }
        }
    }

    const prevBtn = document.getElementById('bs-cs-btn-prev');
    const nextBtn = document.getElementById('bs-cs-btn-next');
    const submitBtn = document.getElementById('bs-cs-btn-submit');

    if (prevBtn) {
        prevBtn.style.visibility = stepNum === 1 ? 'hidden' : 'visible';
    }

    if (stepNum === 4) {
        if (nextBtn) nextBtn.style.display = 'none';
        if (submitBtn) submitBtn.style.display = 'inline-flex';
        
        // Update review summary
        const custName = bsCsSelectedCustomer ? bsCsSelectedCustomer.name : 'TechNova Solutions';
        const planName = bsCsSelectedPlan ? `${bsCsSelectedPlan.name} ($${bsCsSelectedPlan.price} / ${bsCsBillingCycle === 'Yearly' ? 'yr' : 'mo'})` : 'Enterprise ($499.00 / month)';
        const amount = bsCsSelectedPlan ? `$${bsCsSelectedPlan.price}` : '$499.00';

        const revCust = document.getElementById('bs-cs-rev-customer');
        if (revCust) revCust.textContent = custName;
        const revPlan = document.getElementById('bs-cs-rev-plan');
        if (revPlan) revPlan.textContent = planName;
        const revCycle = document.getElementById('bs-cs-rev-cycle');
        if (revCycle) revCycle.textContent = bsCsBillingCycle;
        const revTotal = document.getElementById('bs-cs-rev-total');
        if (revTotal) revTotal.textContent = amount;

    } else {
        if (nextBtn) nextBtn.style.display = 'inline-flex';
        if (submitBtn) submitBtn.style.display = 'none';
    }
};

window.bsCsGoNext = function() {
    if (bsCsCurrentStep === 1) {
        const compSelect = document.getElementById('bs-cs-company-select');
        const planSelect = document.getElementById('bs-cs-plan-select');
        if (compSelect && !compSelect.value) {
            compSelect.reportValidity();
            return;
        }
        if (planSelect && !planSelect.value) {
            planSelect.reportValidity();
            return;
        }
    }

    if (bsCsCurrentStep < 4) {
        window.bsCsSetStep(bsCsCurrentStep + 1);
    }
};

window.bsCsGoPrev = function() {
    if (bsCsCurrentStep > 1) {
        window.bsCsSetStep(bsCsCurrentStep - 1);
    }
};

window.handleBsCustomerTypeChange = function(type) {
    const compLbl = document.getElementById('bs-cs-type-company-lbl');
    const userLbl = document.getElementById('bs-cs-type-user-lbl');
    const compSelect = document.getElementById('bs-cs-company-select');

    if (type === 'Company') {
        if (compLbl) compLbl.classList.add('active');
        if (userLbl) userLbl.classList.remove('active');
        if (compSelect) {
            compSelect.innerHTML = `
                <option value="" disabled selected>Search and select a company...</option>
                <option value="CMP-001">TechNova Solutions (CMP-001)</option>
                <option value="CMP-002">Acme Corporation (CMP-002)</option>
                <option value="CMP-003">GlobalLogistics Inc (CMP-003)</option>
                <option value="CMP-004">CloudScale Labs (CMP-004)</option>
                <option value="CMP-005">CyberShield AI (CMP-005)</option>
                <option value="CMP-006">NexaHealth Systems (CMP-006)</option>
                <option value="CMP-007">QuantumFin Analytics (CMP-007)</option>
                <option value="CMP-008">DataMind Systems (CMP-008)</option>
                <option value="CMP-009">BioGenetics Labs (CMP-009)</option>
                <option value="CMP-010">EduSmart Portal (CMP-010)</option>
            `;
        }
    } else {
        if (userLbl) userLbl.classList.add('active');
        if (compLbl) compLbl.classList.remove('active');
        if (compSelect) {
            compSelect.innerHTML = `
                <option value="" disabled selected>Search and select a user...</option>
                <option value="USR-001">Koram Charanya (koram@hyrrapp.com)</option>
                <option value="USR-002">Aarav Sharma (aarav.sharma@gmail.com)</option>
                <option value="USR-003">Vikram Tiwari (vikram.tiwari@gmail.com)</option>
                <option value="USR-004">Rohan Kulkarni (rohan.kulkarni@gmail.com)</option>
                <option value="USR-005">Priya Nair (priya.nair@gmail.com)</option>
            `;
        }
    }
};

window.handleBsCompanySelect = function(code) {
    const previewBox = document.getElementById('bs-cs-company-preview');
    const compPreviewTitle = document.getElementById('bs-cs-comp-preview-title');
    const compPreviewSub = document.getElementById('bs-cs-comp-preview-sub');

    const compMap = {
        'CMP-001': { name: 'TechNova Solutions', code: 'CMP-001', email: 'billing@technova.com', status: 'ACTIVE' },
        'CMP-002': { name: 'Acme Corporation', code: 'CMP-002', email: 'contact@acme.com', status: 'ACTIVE' },
        'CMP-003': { name: 'GlobalLogistics Inc', code: 'CMP-003', email: 'finance@globallogistics.com', status: 'PAST DUE' },
        'CMP-004': { name: 'CloudScale Labs', code: 'CMP-004', email: 'admin@cloudscale.com', status: 'ACTIVE' },
        'CMP-005': { name: 'CyberShield AI', code: 'CMP-005', email: 'billing@cybershield.ai', status: 'ACTIVE' },
        'CMP-006': { name: 'NexaHealth Systems', code: 'CMP-006', email: 'contact@nexahealth.com', status: 'TRIAL' },
        'CMP-007': { name: 'QuantumFin Analytics', code: 'CMP-007', email: 'billing@quantumfin.io', status: 'ACTIVE' },
        'CMP-008': { name: 'DataMind Systems', code: 'CMP-008', email: 'admin@datamind.com', status: 'CANCELLED' },
        'CMP-009': { name: 'BioGenetics Labs', code: 'CMP-009', email: 'contact@biogenetics.org', status: 'ACTIVE' },
        'CMP-010': { name: 'EduSmart Portal', code: 'CMP-010', email: 'billing@edusmart.edu', status: 'ACTIVE' },
        'USR-001': { name: 'Koram Charanya', code: 'USR-001', email: 'koram@hyrrapp.com', status: 'ADMIN' },
        'USR-002': { name: 'Aarav Sharma', code: 'USR-002', email: 'aarav.sharma@gmail.com', status: 'USER' }
    };

    const comp = compMap[code];
    if (comp) {
        bsCsSelectedCustomer = comp;
        if (compPreviewTitle) compPreviewTitle.innerHTML = `${comp.name} <span style="font-size:0.75rem; color:#64748B; font-weight:500;">(${comp.code})</span>`;
        if (compPreviewSub) compPreviewSub.innerHTML = `✉️ ${comp.email} • Status: <strong style="color:#059669;">${comp.status}</strong>`;
        if (previewBox) {
            previewBox.style.background = '#ECFDF5';
            previewBox.style.borderColor = '#A7F3D0';
        }
    }
};

window.handleBsPlanSelect = function(planName) {
    const planPreviewTitle = document.getElementById('bs-cs-plan-preview-title');
    const planPreviewSub = document.getElementById('bs-cs-plan-preview-sub');
    const previewBox = document.getElementById('bs-cs-plan-preview');

    let dynamicList = [];
    try {
        const cached = localStorage.getItem('hyrr_subscription_plans');
        if (cached) dynamicList = JSON.parse(cached);
    } catch (e) {}

    const matched = dynamicList.find(p => p && (p.name === planName || p.code === planName));
    const isYearly = bsCsBillingCycle === 'Yearly';

    let displayName = planName;
    let price = '0';
    let features = 'Full platform access';

    if (matched) {
        displayName = matched.name;
        price = matched.price ? String(matched.price).replace(/[^0-9.]/g, '') : '0';
        features = Array.isArray(matched.features) ? matched.features.join(' • ') : (matched.description || 'Full platform access');
    }

    const cycleText = isYearly ? '/ yr' : '/ mo';
    bsCsSelectedPlan = { name: displayName, price: `₹${price} ${cycleText}` };

    if (planPreviewTitle) planPreviewTitle.innerHTML = `${displayName} <span style="color:#059669; font-weight:700; font-size:1rem; margin-left:6px;">₹${price} ${cycleText}</span>`;
    if (planPreviewSub) planPreviewSub.textContent = features;

    if (previewBox) {
        previewBox.style.background = '#EFF6FF';
        previewBox.style.borderColor = '#BFDBFE';
    }
};

window.handleBsCycleChange = function(cycle) {
    bsCsBillingCycle = cycle;
    const planSelect = document.getElementById('bs-cs-plan-select');
    if (planSelect && planSelect.value) {
        window.handleBsPlanSelect(planSelect.value);
    }
};

window.submitBsCreateSubscription = function(e) {
    if (e) e.preventDefault();

    const companyName = bsCsSelectedCustomer ? bsCsSelectedCustomer.name : 'TechNova Solutions';
    const companyCode = bsCsSelectedCustomer ? bsCsSelectedCustomer.code : 'CMP-001';
    const planName = bsCsSelectedPlan ? bsCsSelectedPlan.name.replace(' Plan', '') : 'Enterprise';
    const amount = bsCsSelectedPlan ? `$${bsCsSelectedPlan.price.split(' ')[0]}` : '$499.00';

    const newSub = {
        id: companyCode,
        companyName: companyName,
        companyCode: companyCode,
        plan: planName,
        status: 'ACTIVE',
        billingCycle: bsCsBillingCycle,
        nextBilling: 'Oct 24, 2026',
        amount: amount,
        avatarBg: '#2563EB'
    };

    if (Array.isArray(billingSubscriptionsData)) {
        billingSubscriptionsData.unshift(newSub);
    }

    if (typeof window.renderBsSubscriptionsTable === 'function') {
        window.renderBsSubscriptionsTable(billingSubscriptionsData);
    }

    const modal = document.getElementById('bs-modal-create-subscription');
    if (modal) {
        modal.style.display = 'none';
        modal.classList.remove('active');
    }

    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) {
        toastFn(`Subscription for ${companyName} (${planName}) created successfully!`, 'success');
    } else {
        alert(`Subscription for ${companyName} (${planName}) created successfully!`);
    }
};

/* ==========================================================================
   ADD PAYMENT METHOD MODAL LOGIC
   ========================================================================== */
window.openBsAddPaymentModal = function() {
    const modal = document.getElementById('bs-modal-add-payment-method');
    const form = document.getElementById('form-bs-add-payment-method');
    if (form) form.reset();

    window.switchBsPmTab('card');

    if (modal) {
        modal.style.display = 'flex';
        modal.classList.add('active');
    }
};

window.switchBsPmTab = function(tabName) {
    const tabs = ['card', 'upi', 'netbanking', 'paypal', 'stripe', 'razorpay', 'manual'];
    tabs.forEach(t => {
        const tabEl = document.getElementById(`bs-pm-tab-${t}`);
        const paneEl = document.getElementById(`bs-pm-pane-${t}`);
        if (tabEl) {
            if (t === tabName) tabEl.classList.add('active');
            else tabEl.classList.remove('active');
        }
        if (paneEl) {
            if (t === tabName) {
                paneEl.classList.add('active');
                paneEl.style.display = 'block';
            } else {
                paneEl.classList.remove('active');
                paneEl.style.display = 'none';
            }
        }
    });
};

window.formatBsCardNumber = function(input) {
    if (!input) return;
    let v = input.value.replace(/\D/g, '').slice(0, 16);
    let parts = [];
    for (let i = 0; i < v.length; i += 4) {
        parts.push(v.slice(i, i + 4));
    }
    input.value = parts.join(' ');
};

window.submitBsAddPaymentMethod = function(e) {
    if (e) e.preventDefault();

    const nameVal = document.getElementById('bs-pm-card-name')?.value.trim() || 'Koram Charanya';
    const numVal = document.getElementById('bs-pm-card-num')?.value.trim() || '1234 5678 9012 4242';
    const last4 = numVal.slice(-4) || '4242';
    const expiryVal = document.getElementById('bs-pm-card-expiry')?.value.trim() || '12 / 28';
    const isPrimary = document.getElementById('bs-pm-is-primary')?.checked;

    const modal = document.getElementById('bs-modal-add-payment-method');
    if (modal) {
        modal.style.display = 'none';
        modal.classList.remove('active');
    }

    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) {
        toastFn(`Payment method ending in •••• ${last4} (${nameVal}) added successfully!`, 'success');
    } else {
        alert(`Payment method ending in •••• ${last4} (${nameVal}) added successfully!`);
    }
};

/* ==========================================================================
   CREATE NEW PLAN WIZARD MODAL LOGIC (.bs-cp-*)
   ========================================================================== */
let bsCpCurrentStep = 1;

window.openBsCreatePlanModal = function() {
    const modal = document.getElementById('bs-modal-create-plan');
    const form = document.getElementById('form-bs-create-plan');
    if (form) form.reset();

    // Reset default values if needed
    window.selectBsCpPlanType('paid');
    const charCountEl = document.getElementById('bs-cp-char-count');
    const descEl = document.getElementById('bs-cp-desc');
    if (descEl && charCountEl) {
        charCountEl.textContent = `${descEl.value.length}/500`;
    }

    window.bsCpSetStep(1);

    if (modal) {
        modal.style.display = 'flex';
        modal.classList.add('active');
    }
};

window.bsCpSetStep = function(stepNum) {
    if (stepNum < 1 || stepNum > 5) return;
    bsCpCurrentStep = stepNum;

    for (let i = 1; i <= 5; i++) {
        const stepEl = document.getElementById(`bs-cp-step-${i}`);
        const paneEl = document.getElementById(`bs-cp-pane-${i}`);

        if (stepEl) {
            if (i === stepNum) {
                stepEl.classList.add('active');
                stepEl.classList.remove('completed');
            } else if (i < stepNum) {
                stepEl.classList.remove('active');
                stepEl.classList.add('completed');
            } else {
                stepEl.classList.remove('active', 'completed');
            }
        }

        if (paneEl) {
            if (i === stepNum) {
                paneEl.classList.add('active');
                paneEl.style.display = 'block';
            } else {
                paneEl.classList.remove('active');
                paneEl.style.display = 'none';
            }
        }
    }

    // Update buttons
    const btnBack = document.getElementById('bs-cp-btn-back');
    const btnNext = document.getElementById('bs-cp-btn-next');
    const btnSubmit = document.getElementById('bs-cp-btn-submit');

    if (btnBack) btnBack.style.display = (stepNum > 1) ? 'inline-block' : 'none';
    if (btnNext) btnNext.style.display = (stepNum < 5) ? 'inline-block' : 'none';
    if (btnSubmit) btnSubmit.style.display = (stepNum === 5) ? 'inline-block' : 'none';

    // If on Step 5 (Review), populate review fields
    if (stepNum === 5) {
        window.populateBsCpReview();
    }
};

window.bsCpGoNext = function() {
    if (bsCpCurrentStep < 5) {
        window.bsCpSetStep(bsCpCurrentStep + 1);
    }
};

window.bsCpGoPrev = function() {
    if (bsCpCurrentStep > 1) {
        window.bsCpSetStep(bsCpCurrentStep - 1);
    }
};

window.updateBsCpCharCount = function(textarea) {
    if (!textarea) return;
    const countEl = document.getElementById('bs-cp-char-count');
    if (countEl) countEl.textContent = `${textarea.value.length}/500`;
};

window.selectBsCpPlanType = function(type) {
    const types = ['paid', 'free', 'custom'];
    types.forEach(t => {
        const labelEl = document.getElementById(`bs-cp-type-label-${t}`);
        const radioEl = labelEl ? labelEl.querySelector('input[type="radio"]') : null;
        if (labelEl) {
            if (t === type) {
                labelEl.classList.add('active');
                if (radioEl) radioEl.checked = true;
            } else {
                labelEl.classList.remove('active');
                if (radioEl) radioEl.checked = false;
            }
        }
    });
};

window.populateBsCpReview = function() {
    const nameVal = document.getElementById('bs-cp-name')?.value.trim() || 'Pro';
    const codeVal = document.getElementById('bs-cp-code')?.value.trim() || 'PRO';
    const descVal = document.getElementById('bs-cp-desc')?.value.trim() || 'Everything you need to grow faster with Hirr.';
    const currency = document.getElementById('bs-cp-currency')?.value || 'USD';
    const priceVal = document.getElementById('bs-cp-price')?.value || '199.00';
    const cycleVal = document.getElementById('bs-cp-cycle')?.value || 'Monthly';
    
    let typeVal = 'Paid Plan';
    const activeRadio = document.querySelector('input[name="bs_cp_type"]:checked');
    if (activeRadio) {
        if (activeRadio.value === 'free') typeVal = 'Free Plan';
        else if (activeRadio.value === 'custom') typeVal = 'Custom Plan';
    }

    const revName = document.getElementById('bs-cp-rev-name');
    const revPrice = document.getElementById('bs-cp-rev-price');
    const revType = document.getElementById('bs-cp-rev-type');
    const revDesc = document.getElementById('bs-cp-rev-desc');

    if (revName) revName.textContent = `${nameVal} (${codeVal.toUpperCase()})`;
    if (revPrice) revPrice.textContent = `$${priceVal} / ${cycleVal.toLowerCase() === 'monthly' ? 'mo' : cycleVal.toLowerCase()}`;
    if (revType) revType.textContent = typeVal;
    if (revDesc) revDesc.textContent = descVal;
};

window.submitBsCreatePlan = function(e) {
    if (e) e.preventDefault();

    const nameVal = document.getElementById('bs-cp-name')?.value.trim() || 'Pro';
    const priceVal = document.getElementById('bs-cp-price')?.value || '199.00';
    const cycleVal = document.getElementById('bs-cp-cycle')?.value || 'Monthly';

    // Append to plans grid
    const plansGrid = document.getElementById('bs-plans-grid');
    if (plansGrid) {
        const planCard = document.createElement('div');
        planCard.style.cssText = 'background:#FFF; border:1px solid #E2E8F0; border-radius:12px; padding:20px; border-top:3px solid #2563EB;';
        planCard.innerHTML = `
            <h4 style="margin:0; font-size:1.1rem; color:#0F172A;">${nameVal}</h4>
            <div style="font-size:1.5rem; font-weight:700; color:#2563EB; margin:10px 0;">$${priceVal} <span style="font-size:0.8rem; font-weight:400; color:#64748B;">/${cycleVal === 'Monthly' ? 'mo' : 'yr'}</span></div>
            <p style="font-size:0.8rem; color:#64748B;">0 active subscribers</p>
            <button type="button" class="bs-btn-outline" style="width:100%; justify-content:center;" onclick="window.openBsSettingsModal()">Edit Plan</button>
        `;
        plansGrid.prepend(planCard);
    }

    const modal = document.getElementById('bs-modal-create-plan');
    if (modal) {
        modal.style.display = 'none';
        modal.classList.remove('active');
    }

    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) {
        toastFn(`Subscription plan "${nameVal}" created successfully!`, 'success');
    } else {
        alert(`Subscription plan "${nameVal}" created successfully!`);
    }
};