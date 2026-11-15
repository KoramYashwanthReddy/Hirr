// Support Team Lead Dashboard Controller
import { initSupportNav } from '../common/support-nav.js';
import { teamLeadApi } from './dashboard.api.js';
import { renderMetricCard, WidgetState } from '../common/support-widgets.js';

let allQueues = [];
let allTickets = [];
let allAgents = [];
let selectedReassignTicket = null;
let activeInspectRef = null;

let filterQueue = 'ALL';
let filterStatus = 'ALL';
let filterPriority = 'ALL';
let searchQuery = '';

document.addEventListener('DOMContentLoaded', async () => {
    const authorized = initSupportNav([
        'SUPPORT_TEAM_LEAD', 'SUPPORT_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 
        'SUPPORT_SPECIALIST', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 
        'TRUST_SAFETY_SPECIALIST', 'ESCALATION_MANAGER', 'CUSTOMER_SUCCESS_MANAGER',
        'ADMIN', 'SUPER_ADMIN'
    ], 'lead');
    if (!authorized) return;

    setupRefresh();
    setupFilters();
    setupReassignModal();
    setupInspectDrawer();
    setupLogout();

    await loadAllLeadData();
});

function setupRefresh() {
    const btn = document.getElementById('btn-refresh-lead');
    if (btn) btn.addEventListener('click', loadAllLeadData);
}

function setupFilters() {
    const queueSelect = document.getElementById('select-team-queue-filter');
    if (queueSelect) {
        queueSelect.addEventListener('change', (e) => {
            filterQueue = e.target.value;
            filterAndRenderTickets();
        });
    }

    const statusSelect = document.getElementById('select-lead-status-filter');
    if (statusSelect) {
        statusSelect.addEventListener('change', (e) => {
            filterStatus = e.target.value;
            filterAndRenderTickets();
        });
    }

    const prioritySelect = document.getElementById('select-lead-priority-filter');
    if (prioritySelect) {
        prioritySelect.addEventListener('change', (e) => {
            filterPriority = e.target.value;
            filterAndRenderTickets();
        });
    }

    const searchInput = document.getElementById('input-lead-search');
    if (searchInput) {
        searchInput.addEventListener('input', (e) => {
            searchQuery = e.target.value.toLowerCase().trim();
            filterAndRenderTickets();
        });
    }
}

function setupReassignModal() {
    const modal = document.getElementById('modal-reassign-ticket');
    const closeBtn = document.getElementById('btn-close-reassign-modal');
    const cancelBtn = document.getElementById('btn-cancel-reassign');
    const form = document.getElementById('form-reassign-ticket');

    const closeModal = () => {
        if (modal) modal.style.display = 'none';
        selectedReassignTicket = null;
        const feedback = document.getElementById('reassign-feedback');
        if (feedback) feedback.style.display = 'none';
    };

    if (closeBtn) closeBtn.addEventListener('click', closeModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeModal);

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!selectedReassignTicket) return;

            const agentSelect = document.getElementById('select-reassign-agent');
            const teamSelect = document.getElementById('select-reassign-team');
            const reasonInput = document.getElementById('input-reassign-reason');
            const feedback = document.getElementById('reassign-feedback');
            const confirmBtn = document.getElementById('btn-confirm-reassign');

            if (!agentSelect || !agentSelect.value) {
                alert('Please select an agent for reassignment.');
                return;
            }

            try {
                if (confirmBtn) confirmBtn.disabled = true;
                if (feedback) {
                    feedback.style.display = 'block';
                    feedback.style.color = '#38bdf8';
                    feedback.textContent = 'Processing reassignment...';
                }

                await teamLeadApi.reassignTicket(selectedReassignTicket.reference || selectedReassignTicket.publicReference, {
                    agentUserId: agentSelect.value,
                    targetTeamId: teamSelect && teamSelect.value ? teamSelect.value : null,
                    reason: reasonInput ? reasonInput.value.trim() : 'Team lead operational reassignment'
                });

                if (feedback) {
                    feedback.style.color = '#34d399';
                    feedback.textContent = 'Ticket successfully reassigned!';
                }
                setTimeout(async () => {
                    closeModal();
                    await loadAllLeadData();
                }, 1000);
            } catch (err) {
                if (feedback) {
                    feedback.style.color = '#ef4444';
                    feedback.textContent = `Reassignment failed: ${err.message}`;
                }
            } finally {
                if (confirmBtn) confirmBtn.disabled = false;
            }
        });
    }
}

function setupInspectDrawer() {
    const drawer = document.getElementById('drawer-lead-inspect');
    const closeBtn = document.getElementById('btn-close-inspect-drawer');
    const noteBtn = document.getElementById('btn-submit-supervisor-note');

    if (closeBtn && drawer) {
        closeBtn.addEventListener('click', () => {
            drawer.style.display = 'none';
            activeInspectRef = null;
        });
    }

    if (noteBtn) {
        noteBtn.addEventListener('click', async () => {
            const input = document.getElementById('input-supervisor-note');
            if (!input || !input.value.trim() || !activeInspectRef) return;
            try {
                noteBtn.disabled = true;
                await teamLeadApi.postInternalNote(activeInspectRef, `[SUPERVISOR NOTE] ${input.value.trim()}`);
                input.value = '';
                await loadInspectNotes(activeInspectRef);
            } catch (err) {
                alert(`Failed to save supervisory note: ${err.message}`);
            } finally {
                noteBtn.disabled = false;
            }
        });
    }
}

function setupLogout() {
    const logoutBtn = document.getElementById('btn-support-logout');
    if (logoutBtn) {
        logoutBtn.addEventListener('click', () => {
            try {
                localStorage.clear();
                sessionStorage.clear();
            } catch (_) {}
            window.location.href = '/auth/login/';
        });
    }
}

async function loadAllLeadData() {
    await Promise.all([loadQueues(), loadRoster(), loadTickets()]);
}

async function loadQueues() {
    try {
        allQueues = await teamLeadApi.getTeamQueues();
        const filterSelect = document.getElementById('select-team-queue-filter');
        const modalTeamSelect = document.getElementById('select-reassign-team');

        const queueOptions = allQueues.map(q => `<option value="${escapeHtml(q.id || q.queueId)}">${escapeHtml(q.name || q.queueName || q.id)}</option>`).join('');

        if (filterSelect) {
            filterSelect.innerHTML = '<option value="ALL">All Managed Queues</option>' + queueOptions;
        }
        if (modalTeamSelect) {
            modalTeamSelect.innerHTML = '<option value="">-- Current Queue --</option>' + queueOptions;
        }

        const queueCountEl = document.getElementById('metric-queue-count');
        if (queueCountEl) queueCountEl.textContent = allQueues.length;
    } catch (_) {}
}

async function loadRoster() {
    const container = document.getElementById('container-team-roster');
    const agentSelect = document.getElementById('select-reassign-agent');
    const onlineEl = document.getElementById('metric-agents-online');

    try {
        allAgents = await teamLeadApi.getTeamAvailability();
        if (!Array.isArray(allAgents)) allAgents = [];

        const onlineCount = allAgents.filter(a => a.status === 'AVAILABLE' || a.status === 'BUSY').length;
        if (onlineEl) onlineEl.textContent = onlineCount;

        if (container) {
            if (!allAgents.length) {
                container.innerHTML = '<div style="color: #64748b; font-size: 12px;">No active agents found in current roster.</div>';
            } else {
                container.innerHTML = allAgents.map(a => {
                    const statusClass = `status-dot-${(a.status || 'offline').toLowerCase()}`;
                    const activeCount = a.activeTicketsCount || a.activeTickets || 0;
                    const maxCap = a.maxCapacity || 5;
                    return `
                        <div class="agent-roster-card">
                            <div class="agent-roster-header">
                                <div style="display: flex; align-items: center; gap: 6px;">
                                    <span class="status-dot ${statusClass}"></span>
                                    <strong style="color: #f8fafc; font-size: 13px;">${escapeHtml(a.agentName || a.agentEmail || `Agent #${a.agentUserId}`)}</strong>
                                </div>
                                <span class="ticket-badge-pill" style="font-size: 10px;">${escapeHtml(a.status || 'OFFLINE')}</span>
                            </div>
                            <div style="display: flex; justify-content: space-between; font-size: 11px; color: #94a3b8;">
                                <span>Load: ${activeCount}/${maxCap}</span>
                                <span style="color: ${activeCount >= maxCap ? '#ef4444' : '#34d399'};">${Math.round((activeCount / maxCap) * 100)}% capacity</span>
                            </div>
                        </div>
                    `;
                }).join('');
            }
        }

        if (agentSelect) {
            agentSelect.innerHTML = '<option value="">-- Choose Agent --</option>' +
                allAgents.map(a => `<option value="${a.agentUserId || a.id}">${escapeHtml(a.agentName || a.agentEmail || `Agent #${a.agentUserId}`)} (${a.status || 'OFFLINE'} &bull; ${a.activeTicketsCount || 0}/${a.maxCapacity || 5})</option>`).join('');
        }
    } catch (e) {
        if (container) container.innerHTML = `<div style="color: #ef4444; font-size: 12px;">Error loading roster: ${escapeHtml(e.message)}</div>`;
    }
}

async function loadTickets() {
    const tbody = document.getElementById('table-lead-tickets-body');
    if (tbody) tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;padding:24px;color:#94a3b8;">Loading team triage data...</td></tr>';

    try {
        allTickets = await teamLeadApi.getTeamTickets();
        updateTicketMetrics();
        filterAndRenderTickets();
    } catch (err) {
        if (tbody) tbody.innerHTML = `<tr><td colspan="7" style="text-align:center;padding:24px;color:#ef4444;">Error: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function updateTicketMetrics() {
    const pendingEl = document.getElementById('metric-pending-reassignment');
    if (pendingEl) {
        const count = allTickets.filter(t => !t.assignedAgent && !t.assignedAgentId || t.status === 'NEW').length;
        pendingEl.textContent = count;
    }

    const escalatedEl = document.getElementById('metric-escalated-cases');
    if (escalatedEl) {
        const count = allTickets.filter(t => t.priority === 'CRITICAL' || t.status === 'ESCALATED' || t.severity === 'CRITICAL').length;
        escalatedEl.textContent = count;
    }
}

function filterAndRenderTickets() {
    const tbody = document.getElementById('table-lead-tickets-body');
    if (!tbody) return;

    let filtered = [...allTickets];

    if (filterQueue !== 'ALL') {
        filtered = filtered.filter(t => t.targetTeamId === filterQueue || t.queueId === filterQueue);
    }

    if (filterStatus !== 'ALL') {
        filtered = filtered.filter(t => String(t.status).toUpperCase() === filterStatus);
    }

    if (filterPriority !== 'ALL') {
        filtered = filtered.filter(t => String(t.priority).toUpperCase() === filterPriority);
    }

    if (searchQuery) {
        filtered = filtered.filter(t => {
            const ref = (t.reference || t.publicReference || '').toLowerCase();
            const sub = (t.subject || '').toLowerCase();
            const assignee = (t.assignedAgent || t.assignedAgentName || '').toLowerCase();
            return ref.includes(searchQuery) || sub.includes(searchQuery) || assignee.includes(searchQuery);
        });
    }

    if (!filtered.length) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;padding:24px;color:#94a3b8;">No matching tickets in queue.</td></tr>';
        return;
    }

    tbody.innerHTML = filtered.map(t => {
        const ref = t.reference || t.publicReference || t.id;
        const priorityColor = (t.priority === 'CRITICAL' || t.priority === 'HIGH') ? '#ef4444' : (t.priority === 'MEDIUM' ? '#f59e0b' : '#38bdf8');
        return `
            <tr>
                <td style="font-family:monospace;font-weight:700;color:#38bdf8;">${escapeHtml(ref)}</td>
                <td style="font-weight:600;color:#f8fafc;">${escapeHtml(t.subject || 'Support Ticket')}</td>
                <td><span class="ticket-badge-pill" style="font-size: 11px;">${escapeHtml(t.status || 'OPEN')}</span></td>
                <td><span style="color:${priorityColor};font-weight:600;font-size:12px;">${escapeHtml(t.priority || 'MEDIUM')}</span></td>
                <td><span style="font-size: 11px; color: #94a3b8;">${escapeHtml(t.targetTeamId || t.categoryName || 'Triage')}</span></td>
                <td style="color:#cbd5e1;">${escapeHtml(t.assignedAgent || t.assignedAgentName || 'Unassigned')}</td>
                <td>
                    <div style="display:flex;gap:6px;">
                        <button type="button" class="ticket-btn ticket-btn-secondary btn-reassign" data-ref="${escapeHtml(ref)}" style="padding:4px 8px;font-size:11px;color:#fbbf24;border-color:#d97706;">
                            Reassign
                        </button>
                        <button type="button" class="ticket-btn ticket-btn-secondary btn-inspect" data-ref="${escapeHtml(ref)}" style="padding:4px 8px;font-size:11px;">
                            Inspect
                        </button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    tbody.querySelectorAll('.btn-reassign').forEach(btn => {
        btn.addEventListener('click', () => openReassignModal(btn.dataset.ref));
    });

    tbody.querySelectorAll('.btn-inspect').forEach(btn => {
        btn.addEventListener('click', () => openInspectDrawer(btn.dataset.ref));
    });
}

async function openReassignModal(reference) {
    const ticket = allTickets.find(t => (t.reference || t.publicReference || t.id) === reference);
    if (!ticket) return;

    selectedReassignTicket = ticket;
    const modal = document.getElementById('modal-reassign-ticket');
    const refEl = document.getElementById('modal-reassign-reference');
    const subEl = document.getElementById('modal-reassign-subject');
    const recBox = document.getElementById('modal-recommendation-box');
    const recText = document.getElementById('modal-recommendation-text');

    if (refEl) refEl.textContent = reference;
    if (subEl) subEl.textContent = ticket.subject || 'Ticket';
    if (recBox) recBox.style.display = 'none';

    try {
        const rec = await teamLeadApi.getAssignmentRecommendations(reference);
        if (rec && rec.recommendedAgentName) {
            if (recBox) recBox.style.display = 'block';
            if (recText) recText.textContent = `${rec.recommendedAgentName} (Confidence: ${rec.confidenceScore || 'High'})`;
        }
    } catch (_) {}

    if (modal) modal.style.display = 'flex';
}

async function openInspectDrawer(reference) {
    activeInspectRef = reference;
    const drawer = document.getElementById('drawer-lead-inspect');
    const refEl = document.getElementById('inspect-ticket-reference');
    const subEl = document.getElementById('inspect-ticket-subject');
    const metaEl = document.getElementById('inspect-ticket-meta');

    if (refEl) refEl.textContent = reference;
    if (drawer) drawer.style.display = 'block';

    try {
        const detail = await teamLeadApi.getTicketDetails(reference);
        if (subEl) subEl.textContent = detail.subject || 'Ticket Details';
        if (metaEl) metaEl.textContent = `Status: ${detail.status || 'OPEN'} &bull; Priority: ${detail.priority || 'NORMAL'} &bull; Requester: ${detail.requesterName || 'Customer'}`;

        await Promise.all([
            loadInspectMessages(reference),
            loadInspectNotes(reference),
            loadInspectHistory(reference)
        ]);
    } catch (err) {
        alert(`Failed to load inspection details: ${err.message}`);
    }
}

async function loadInspectMessages(reference) {
    const container = document.getElementById('container-inspect-messages');
    if (!container) return;
    try {
        const msgs = await teamLeadApi.getConversationMessages(reference);
        if (!msgs.length) {
            container.innerHTML = '<span style="color: #64748b;">No conversation messages yet.</span>';
            return;
        }
        container.innerHTML = msgs.map(m => `
            <div style="background: #0b1120; padding: 6px 10px; border-radius: 4px; border: 1px solid #1e293b;">
                <div style="display:flex;justify-content:space-between;font-size:10px;color:#94a3b8;margin-bottom:2px;">
                    <strong>${escapeHtml(m.senderName || 'Sender')}</strong>
                    <span>${formatDate(m.createdAt)}</span>
                </div>
                <div style="color: #e2e8f0;">${escapeHtml(m.content || m.body || '')}</div>
            </div>
        `).join('');
    } catch (e) {
        container.innerHTML = `<span style="color: #ef4444;">Failed to load messages: ${escapeHtml(e.message)}</span>`;
    }
}

async function loadInspectNotes(reference) {
    const container = document.getElementById('container-inspect-notes');
    if (!container) return;
    try {
        const notes = await teamLeadApi.getInternalNotes(reference);
        if (!notes.length) {
            container.innerHTML = '<span style="color: #64748b;">No internal notes recorded.</span>';
            return;
        }
        container.innerHTML = notes.map(n => `
            <div style="background: #0b1120; border-left: 2px solid #fbbf24; padding: 6px 10px; border-radius: 0 4px 4px 0; border-top: 1px solid #1e293b; border-right: 1px solid #1e293b; border-bottom: 1px solid #1e293b;">
                <div style="display:flex;justify-content:space-between;font-size:10px;color:#fbbf24;margin-bottom:2px;">
                    <strong>${escapeHtml(n.authorName || 'Staff Agent')}</strong>
                    <span style="color: #64748b;">${formatDate(n.createdAt)}</span>
                </div>
                <div style="color: #cbd5e1;">${escapeHtml(n.content || '')}</div>
            </div>
        `).join('');
    } catch (e) {
        container.innerHTML = `<span style="color: #ef4444;">Failed to load notes: ${escapeHtml(e.message)}</span>`;
    }
}

async function loadInspectHistory(reference) {
    const container = document.getElementById('container-inspect-history');
    if (!container) return;
    try {
        const history = await teamLeadApi.getTicketOwnershipHistory(reference);
        if (!history.length) {
            container.innerHTML = '<span style="color: #64748b;">No ownership history recorded.</span>';
            return;
        }
        container.innerHTML = history.map(h => `
            <div style="padding: 3px 0; border-bottom: 1px solid #1e293b;">
                <span style="color: #38bdf8;">${formatDate(h.timestamp || h.createdAt)}</span> &bull;
                <strong>${escapeHtml(h.action || 'Assigned')}</strong>: ${escapeHtml(h.details || h.reason || '')}
            </div>
        `).join('');
    } catch (_) {
        container.innerHTML = '<span style="color: #64748b;">History unavailable.</span>';
    }
}

function formatDate(isoStr) {
    if (!isoStr) return '-';
    try {
        const d = new Date(isoStr);
        return isNaN(d.getTime()) ? String(isoStr) : d.toLocaleString('en-US', { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' });
    } catch (_) {
        return String(isoStr);
    }
}

export function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}
