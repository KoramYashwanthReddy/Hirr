// Support Lead Controller Logic
import { fetchQueues, transferTicketAgent, fetchAgentInbox } from './api.js';
import { initSupportNav } from '../common/support-nav.js';

let allEscalationTickets = [];

document.addEventListener('DOMContentLoaded', async () => {
    const isAuthorized = initSupportNav(['SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN'], 'lead');
    if (!isAuthorized) return;

    setupQueuesList();
    setupTransferForm();
    setupEscalationQueue();
    await Promise.all([
        loadQueues(),
        loadEscalationCases()
    ]);
});

function setupEscalationQueue() {
    const btn = document.getElementById('btn-refresh-escalations');
    const select = document.getElementById('select-lead-category-filter');
    if (btn) btn.addEventListener('click', loadEscalationCases);
    if (select) {
        select.addEventListener('change', () => {
            renderEscalationCases();
        });
    }
}

async function loadEscalationCases() {
    const tbody = document.getElementById('tbody-lead-escalations');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="7" class="ticket-empty">Loading specialized cases...</td></tr>';

    try {
        const res = await fetchAgentInbox({ view: 'ALL' });
        const items = res.items || [];
        allEscalationTickets = items;
        renderEscalationCases();
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="7" class="ticket-empty" style="color: #ef4444;">Failed to load cases: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function renderEscalationCases() {
    const tbody = document.getElementById('tbody-lead-escalations');
    const select = document.getElementById('select-lead-category-filter');
    if (!tbody) return;

    const filterCat = select ? select.value : 'ALL';
    let filtered = allEscalationTickets;

    if (filterCat !== 'ALL') {
        filtered = filtered.filter(t => (t.categoryCode || '').toUpperCase() === filterCat);
    }

    if (filtered.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" class="ticket-empty">No specialized cases matching filter.</td></tr>';
        return;
    }

    tbody.innerHTML = filtered.map(t => {
        const isUrgent = t.priority === 'CRITICAL' || t.priority === 'HIGH' || t.severity === 'CRITICAL';
        return `
            <tr>
                <td><strong style="color: #38bdf8; font-family: monospace;">${escapeHtml(t.publicReference || t.reference)}</strong></td>
                <td>${escapeHtml(t.subject)}</td>
                <td>
                    <span class="ticket-badge-pill" style="font-size: 10px; background: rgba(56, 189, 248, 0.15); color: #38bdf8;">
                        ${escapeHtml(t.categoryName || t.categoryCode || 'General')}
                    </span>
                </td>
                <td>
                    <span style="color: ${isUrgent ? '#ef4444' : '#f59e0b'}; font-weight: 700;">
                        ${isUrgent ? '⚠️ ' : ''}${escapeHtml(t.severity || t.priority || 'STANDARD')}
                    </span>
                </td>
                <td><span style="color: #10b981;">● ${escapeHtml(t.status)}</span></td>
                <td>${escapeHtml(t.assignedQueueName || (t.assignedAgentName ? `Agent: ${t.assignedAgentName}` : 'Unassigned Pool'))}</td>
                <td style="font-size: 11px; color: #94a3b8;">${formatDate(t.createdAt)}</td>
            </tr>
        `;
    }).join('');
}

function formatDate(iso) {
    if (!iso) return '-';
    try {
        const d = new Date(iso);
        return d.toLocaleDateString() + ' ' + d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    } catch (_) {
        return iso;
    }
}

function setupQueuesList() {
    const btn = document.getElementById('btn-refresh-queues');
    if (btn) btn.addEventListener('click', loadQueues);
}

async function loadQueues() {
    const tbody = document.getElementById('tbody-support-queues');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="6" class="ticket-empty">Loading queues...</td></tr>';
    try {
        const queues = await fetchQueues();
        if (!queues || queues.length === 0) {
            tbody.innerHTML = '<tr><td colspan="6" class="ticket-empty">No queues configured yet.</td></tr>';
            return;
        }
        tbody.innerHTML = queues.map(q => `
            <tr>
                <td><strong style="color: #38bdf8; font-family: monospace;">${escapeHtml(q.code || q.queueId)}</strong></td>
                <td>${escapeHtml(q.name)}</td>
                <td>${escapeHtml(q.department || 'General')}</td>
                <td><span style="color: #10b981;">● ${q.enabled !== false ? 'ACTIVE' : 'DISABLED'}</span></td>
                <td>${escapeHtml(q.priorityTier || 'STANDARD')}</td>
                <td>${escapeHtml(q.routingStrategy || 'ROUND_ROBIN')}</td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="6" class="ticket-empty" style="color: #ef4444;">Failed to load queues: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function setupTransferForm() {
    const form = document.getElementById('form-lead-transfer');
    const msg = document.getElementById('transfer-status-msg');
    if (!form) return;

    form.addEventListener('submit', async (e) => {
        e.preventDefault();
        const ref = document.getElementById('input-transfer-ticket-ref').value.trim();
        const agentId = parseInt(document.getElementById('input-transfer-agent-id').value, 10);
        const reason = document.getElementById('input-transfer-reason').value.trim();

        if (msg) {
            msg.style.display = 'block';
            msg.style.color = '#38bdf8';
            msg.textContent = 'Transferring ticket...';
        }

        try {
            await transferTicketAgent(ref, agentId, null, reason, 'Lead manual transfer');
            if (msg) {
                msg.style.color = '#10b981';
                msg.textContent = `Ticket ${ref} successfully reassigned to agent #${agentId}.`;
            }
            form.reset();
        } catch (err) {
            if (msg) {
                msg.style.color = '#ef4444';
                msg.textContent = `Transfer failed: ${err.message}`;
            }
        }
    });
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/[&<>"']/g, m => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#039;'
    }[m]));
}

