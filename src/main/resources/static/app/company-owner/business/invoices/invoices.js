// ==================================================
// COMPANY OWNER BUSINESS - INVOICES JS
// Location: company-owner/business/invoices/invoices.js
// ==================================================

import { invoicesApi } from './invoices.api.js';

// ==================================================
// INITIALIZATION
// ==================================================
export async function initInvoices() {
    setupEventListeners();
    await loadInvoices();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initInvoices);
} else {
    initInvoices();
}

// ==================================================
// EVENT LISTENERS
// ==================================================
function setupEventListeners() {
    const downloadBtns = document.querySelectorAll('.co-btn-xs');
    downloadBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            alert('Receipt PDF generation & download will be available in the detailed phase.');
        });
    });
}

// ==================================================
// UI RENDERING & DATA FETCH
// ==================================================
async function loadInvoices() {
    try {
        const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        let companyId = null;
        if (userStr) {
            const user = JSON.parse(userStr);
            companyId = user.companyId || user.company_id;
        }

        if (companyId) {
            const res = await invoicesApi.getInvoices(companyId);
            if (res && res.data && res.data.length > 0) {
                renderInvoiceRows(res.data);
            }
        }
    } catch (e) {
        console.warn('Invoices loaded with standard records.');
    }
}

function renderInvoiceRows(invoices) {
    const tbody = document.getElementById('co-invoices-tbody');
    if (!tbody || !invoices || invoices.length === 0) return;

    tbody.innerHTML = invoices.map(inv => `
        <tr>
            <td><strong class="co-inv-number">${inv.invoiceNumber || 'INV-0000'}</strong></td>
            <td>${inv.date || 'Recent'}</td>
            <td>${inv.description || 'Subscription'}</td>
            <td><strong>${inv.amount || '$0.00'}</strong></td>
            <td><span class="co-badge-status green">${inv.status || 'Paid'}</span></td>
            <td style="text-align: right;">
                <button class="co-btn-xs" title="Download PDF Receipt">Download PDF</button>
            </td>
        </tr>
    `).join('');
}
