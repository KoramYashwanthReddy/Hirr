/**
 * HYRR Super Admin - Billing Script
 * Feature: static/app/superadmin/billing/
 */
document.addEventListener('DOMContentLoaded', async () => {
    const data = await window.BillingAPI.fetchBillingOverview();
    if (!data) return;
    setVal('b-mrr', data.mrr || '$14,250');
    setVal('b-subs', data.activeSubscriptions || 38);
    setVal('b-inv', data.pendingInvoices || 2);
    setVal('b-rev', data.totalRevenue || '$148,900');
});

function setVal(id, val) {
    const el = document.getElementById(id);
    if (el) el.textContent = val;
}
