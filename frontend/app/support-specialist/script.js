// Support Specialist Workspace Controller
import { initSupportNav, getEffectiveUser } from '../common/support-nav.js';
import { specialistApi } from './api.js';

let currentSpecialization = 'ALL';
let activeTickets = [];
let selectedTicket = null;

document.addEventListener('DOMContentLoaded', async () => {
    // Route guard: Accessible by specialists, leads, managers, support admins, and admins
    const authorized = initSupportNav(['SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN'], 'specialist');
    if (!authorized) return;

    setupSpecializationTabs();
    setupActions();
    await loadSpecializedTickets();
});

function setupSpecializationTabs() {
    const tabs = document.querySelectorAll('.specialist-tab-btn');
    tabs.forEach(tab => {
        tab.addEventListener('click', async (e) => {
            tabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
            currentSpecialization = tab.getAttribute('data-spec') || 'ALL';
            await loadSpecializedTickets();
        });
    });
}

function setupActions() {
    const refreshBtn = document.getElementById('btn-refresh-specialist');
    if (refreshBtn) {
        refreshBtn.addEventListener('click', () => loadSpecializedTickets());
    }

    const drawerCloseBtn = document.getElementById('btn-close-specialist-drawer');
    if (drawerCloseBtn) {
        drawerCloseBtn.addEventListener('click', closeSpecialistDrawer);
    }

    const formRemediation = document.getElementById('form-specialist-remediation');
    if (formRemediation) {
        formRemediation.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!selectedTicket) return;
            const actionType = document.getElementById('remediation-action-type').value;
            const rationale = document.getElementById('remediation-rationale').value;
            const statusEl = document.getElementById('remediation-feedback');
            try {
                statusEl.textContent = 'Executing remediation action...';
                statusEl.style.color = '#38bdf8';
                await specialistApi.executeRemediation(selectedTicket.reference, { action: actionType, rationale });
                statusEl.textContent = 'Action executed successfully.';
                statusEl.style.color = '#10b981';
                setTimeout(() => {
                    closeSpecialistDrawer();
                    loadSpecializedTickets();
                }, 1200);
            } catch (err) {
                statusEl.textContent = 'Error: ' + err.message;
                statusEl.style.color = '#ef4444';
            }
        });
    }

    const formEscalate = document.getElementById('form-specialist-escalate');
    if (formEscalate) {
        formEscalate.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!selectedTicket) return;
            const tier = document.getElementById('escalate-tier-select').value;
            const notes = document.getElementById('escalate-notes').value;
            const statusEl = document.getElementById('escalate-feedback');
            try {
                statusEl.textContent = 'Submitting escalation...';
                statusEl.style.color = '#38bdf8';
                await specialistApi.escalateTicket(selectedTicket.reference, { targetTier: tier, notes });
                statusEl.textContent = 'Ticket escalated to ' + tier;
                statusEl.style.color = '#10b981';
                setTimeout(() => {
                    closeSpecialistDrawer();
                    loadSpecializedTickets();
                }, 1200);
            } catch (err) {
                statusEl.textContent = 'Error: ' + err.message;
                statusEl.style.color = '#ef4444';
            }
        });
    }
}

async function loadSpecializedTickets() {
    const tbody = document.getElementById('table-specialist-tickets-body');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;padding:24px;color:#94a3b8;">Loading specialized queue...</td></tr>';

    try {
        const tickets = await specialistApi.getSpecializedTickets(currentSpecialization);
        activeTickets = tickets || [];
        updateMetrics(activeTickets);
        renderTicketsTable(activeTickets);
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align:center;padding:24px;color:#ef4444;">Failed to load specialized queue: ${err.message}</td></tr>`;
    }
}

function updateMetrics(tickets) {
    const techCount = tickets.filter(t => (t.category || '').toUpperCase().includes('TECH')).length;
    const billingCount = tickets.filter(t => (t.category || '').toUpperCase().includes('BILLING')).length;
    const trustCount = tickets.filter(t => (t.category || '').toUpperCase().includes('TRUST') || (t.category || '').toUpperCase().includes('SAFETY')).length;
    const escalationCount = tickets.filter(t => t.escalated || t.priority === 'CRITICAL' || t.severity === 'S1').length;

    const elTech = document.getElementById('metric-tech-count');
    if (elTech) elTech.textContent = techCount;
    const elBilling = document.getElementById('metric-billing-count');
    if (elBilling) elBilling.textContent = billingCount;
    const elTrust = document.getElementById('metric-trust-count');
    if (elTrust) elTrust.textContent = trustCount;
    const elEscalation = document.getElementById('metric-escalation-count');
    if (elEscalation) elEscalation.textContent = escalationCount;
}

function renderTicketsTable(tickets) {
    const tbody = document.getElementById('table-specialist-tickets-body');
    if (!tbody) return;

    if (tickets.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;padding:24px;color:#94a3b8;">No specialized cases pending in this category.</td></tr>';
        return;
    }

    tbody.innerHTML = tickets.map(t => {
        const specClass = getSpecializationClass(t.category);
        return `
            <tr>
                <td style="font-family:monospace;font-weight:600;color:#38bdf8;">${escapeHtml(t.reference || t.id)}</td>
                <td style="font-weight:600;color:#f8fafc;">${escapeHtml(t.subject || 'Specialized Support Case')}</td>
                <td><span class="specialization-pill ${specClass}">${escapeHtml(t.category || 'General Tier 2')}</span></td>
                <td><span class="ticket-status-badge status-${(t.status || 'OPEN').toLowerCase()}">${escapeHtml(t.status || 'OPEN')}</span></td>
                <td><span class="ticket-priority-badge priority-${(t.priority || 'MEDIUM').toLowerCase()}">${escapeHtml(t.priority || 'MEDIUM')}</span></td>
                <td style="color:#94a3b8;font-size:12px;">${formatDate(t.createdAt || t.created_at)}</td>
                <td>
                    <button type="button" class="ticket-btn ticket-btn-secondary btn-inspect-spec" data-ref="${escapeHtml(t.reference || t.id)}" style="padding:4px 8px;font-size:12px;">
                        Investigate &rarr;
                    </button>
                </td>
            </tr>
        `;
    }).join('');

    tbody.querySelectorAll('.btn-inspect-spec').forEach(btn => {
        btn.addEventListener('click', () => {
            const ref = btn.getAttribute('data-ref');
            const target = activeTickets.find(t => (t.reference || t.id) === ref);
            if (target) openSpecialistDrawer(target);
        });
    });
}

function getSpecializationClass(category = '') {
    const cat = category.toUpperCase();
    if (cat.includes('TECH')) return 'specialization-tech';
    if (cat.includes('BILL')) return 'specialization-billing';
    if (cat.includes('TRUST') || cat.includes('SAFETY')) return 'specialization-trust';
    return 'specialization-escalation';
}

async function openSpecialistDrawer(ticket) {
    selectedTicket = ticket;
    const drawer = document.getElementById('specialist-drawer');
    if (!drawer) return;

    document.getElementById('drawer-spec-title').textContent = `${ticket.reference || ticket.id} — ${ticket.subject || 'Case Investigation'}`;
    document.getElementById('drawer-spec-desc').textContent = ticket.description || 'No initial details provided.';
    document.getElementById('drawer-spec-cat').textContent = ticket.category || 'Specialized Tier 2';
    document.getElementById('drawer-spec-priority').textContent = ticket.priority || 'Normal';

    const diagContainer = document.getElementById('specialist-diagnostics-view');
    diagContainer.innerHTML = '<span style="color:#94a3b8;">Collecting live system telemetry...</span>';

    drawer.classList.add('open');

    try {
        const diag = await specialistApi.getTicketDiagnostics(ticket.reference || ticket.id);
        renderDiagnostics(diag);
    } catch (err) {
        diagContainer.innerHTML = `<span style="color:#ef4444;">Diagnostic fetch failed: ${err.message}</span>`;
    }
}

function renderDiagnostics(diag) {
    const diagContainer = document.getElementById('specialist-diagnostics-view');
    if (!diagContainer) return;
    const logs = diag.errorLogs || ['No anomalous errors logged.'];
    diagContainer.innerHTML = `
        <div style="background:#020617;padding:12px;border-radius:6px;border:1px solid #1e293b;font-family:monospace;font-size:12px;color:#94a3b8;line-height:1.5;">
            <div style="color:#38bdf8;margin-bottom:6px;">[Telemetry] Client: ${escapeHtml(diag.clientEnvironment || 'Standard Web Agent')} | Status: ${escapeHtml(diag.networkStatus || 'HEALTHY')}</div>
            <div>${logs.map(l => `<div>&bull; ${escapeHtml(l)}</div>`).join('')}</div>
        </div>
    `;
}

function closeSpecialistDrawer() {
    const drawer = document.getElementById('specialist-drawer');
    if (drawer) drawer.classList.remove('open');
    selectedTicket = null;
    const fb1 = document.getElementById('remediation-feedback');
    if (fb1) fb1.textContent = '';
    const fb2 = document.getElementById('escalate-feedback');
    if (fb2) fb2.textContent = '';
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

function formatDate(iso) {
    if (!iso) return 'Just now';
    try {
        return new Date(iso).toLocaleDateString(undefined, { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' });
    } catch {
        return iso;
    }
}

