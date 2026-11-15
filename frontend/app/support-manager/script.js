// Support Manager Controller Logic
import {
    fetchTeamWorkload,
    fetchTeamAvailability,
    updateAgentAvailability,
    updateAgentCapacity,
    getBacklogTickets,
    getTicketDetails,
    reassignTicket,
    closeTicket,
    getOwnershipHistory,
    postManagerNote
} from './api.js';
import { initSupportNav } from '../common/support-nav.js';

let allBacklogTickets = [];
let availableAgentsList = [];
let currentInspectingRef = null;
let currentAdjustingAgentId = null;
let currentReassigningRef = null;

document.addEventListener('DOMContentLoaded', async () => {
    const isAuthorized = initSupportNav(['SUPPORT_MANAGER', 'ESCALATION_MANAGER', 'CUSTOMER_SUCCESS_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN'], 'manager');
    if (!isAuthorized) return;

    setupEventListeners();
    await Promise.all([loadWorkload(), loadBacklog()]);
});

function setupEventListeners() {
    const btnRefreshWorkload = document.getElementById('btn-refresh-workloads');
    if (btnRefreshWorkload) btnRefreshWorkload.addEventListener('click', loadWorkload);

    const btnRefreshBacklog = document.getElementById('btn-refresh-backlog');
    if (btnRefreshBacklog) btnRefreshBacklog.addEventListener('click', loadBacklog);

    const statusFilter = document.getElementById('select-mgr-status-filter');
    if (statusFilter) statusFilter.addEventListener('change', renderFilteredBacklog);

    const priorityFilter = document.getElementById('select-mgr-priority-filter');
    if (priorityFilter) priorityFilter.addEventListener('change', renderFilteredBacklog);

    const searchInput = document.getElementById('input-mgr-search');
    if (searchInput) searchInput.addEventListener('input', renderFilteredBacklog);

    // Adjust Capacity Modal events
    const btnCloseCapacity = document.getElementById('btn-close-capacity-modal');
    if (btnCloseCapacity) btnCloseCapacity.addEventListener('click', closeCapacityModal);

    const btnCancelCapacity = document.getElementById('btn-cancel-capacity');
    if (btnCancelCapacity) btnCancelCapacity.addEventListener('click', closeCapacityModal);

    const formCapacity = document.getElementById('form-adjust-capacity');
    if (formCapacity) formCapacity.addEventListener('submit', handleCapacitySubmit);

    // Reassign Modal events
    const btnCloseReassign = document.getElementById('btn-close-mgr-reassign');
    if (btnCloseReassign) btnCloseReassign.addEventListener('click', closeReassignModal);

    const btnCancelReassign = document.getElementById('btn-cancel-mgr-reassign');
    if (btnCancelReassign) btnCancelReassign.addEventListener('click', closeReassignModal);

    const formReassign = document.getElementById('form-mgr-reassign');
    if (formReassign) formReassign.addEventListener('submit', handleReassignSubmit);

    // Inspect Drawer events
    const btnCloseInspect = document.getElementById('btn-close-mgr-inspect');
    if (btnCloseInspect) btnCloseInspect.addEventListener('click', closeInspectDrawer);

    const btnSubmitNote = document.getElementById('btn-submit-mgr-note');
    if (btnSubmitNote) btnSubmitNote.addEventListener('click', handleSubmitManagerNote);
}

export async function loadWorkload() {
    const tbody = document.getElementById('tbody-mgr-workloads');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="6" class="ticket-empty">Loading agent workloads...</td></tr>';

    try {
        const data = await fetchTeamWorkload();
        const agents = data.agents || [];
        availableAgentsList = agents;

        const totalAgentsEl = document.getElementById('mgr-metric-total-agents');
        if (totalAgentsEl) totalAgentsEl.textContent = data.totalAgents || agents.length || 0;

        const availBusyEl = document.getElementById('mgr-metric-avail-busy');
        if (availBusyEl) availBusyEl.textContent = `${data.availableAgents || 0} / ${data.busyAgents || 0}`;

        const activeTicketsEl = document.getElementById('mgr-metric-active-tickets');
        if (activeTicketsEl) activeTicketsEl.textContent = data.totalAssignedActiveTickets || 0;

        const utilEl = document.getElementById('mgr-metric-utilization');
        if (utilEl) utilEl.textContent = `${data.teamUtilizationPercent || 0}%`;

        if (agents.length === 0) {
            tbody.innerHTML = '<tr><td colspan="6" class="ticket-empty">No active support personnel found.</td></tr>';
            return;
        }

        tbody.innerHTML = agents.map(a => {
            const statusColor = a.status === 'AVAILABLE' ? '#10b981' : (a.status === 'BUSY' ? '#f59e0b' : '#64748b');
            const utilColor = a.utilizationPercent > 80 ? '#ef4444' : (a.utilizationPercent > 50 ? '#f59e0b' : '#10b981');
            return `
                <tr>
                    <td style="font-family: monospace; color: #94a3b8;">#${a.agentUserId}</td>
                    <td style="font-weight: 600; color: #f8fafc;">${escapeHtml(a.agentName || `Agent #${a.agentUserId}`)}</td>
                    <td>
                        <span style="color: ${statusColor}; font-weight: 600;">● ${escapeHtml(a.status)}</span>
                    </td>
                    <td style="color: #38bdf8;">${a.activeTicketsCount} / ${a.maxCapacity}</td>
                    <td>
                        <span style="font-weight: 700; color: ${utilColor};">${a.utilizationPercent}%</span>
                        <div class="capacity-bar" style="width: 80px;">
                            <div class="capacity-fill ${a.utilizationPercent > 80 ? 'danger' : (a.utilizationPercent > 50 ? 'high' : 'low')}" style="width: ${Math.min(100, a.utilizationPercent)}%;"></div>
                        </div>
                    </td>
                    <td>
                        <div style="display: flex; gap: 6px;">
                            <button type="button" class="btn-toggle-status ticket-btn-secondary" data-id="${a.agentUserId}" data-status="${a.status}" style="padding: 2px 8px; font-size: 11px;">
                                ${a.status === 'AVAILABLE' ? 'Set Busy' : 'Set Available'}
                            </button>
                            <button type="button" class="btn-open-capacity ticket-btn-secondary" data-id="${a.agentUserId}" data-name="${escapeHtml(a.agentName || `Agent #${a.agentUserId}`)}" data-cap="${a.maxCapacity}" style="padding: 2px 8px; font-size: 11px;">
                                Set Capacity
                            </button>
                        </div>
                    </td>
                </tr>
            `;
        }).join('');

        // Wire toggle status
        tbody.querySelectorAll('.btn-toggle-status').forEach(btn => {
            btn.addEventListener('click', async () => {
                const id = btn.dataset.id;
                const next = btn.dataset.status === 'AVAILABLE' ? 'BUSY' : 'AVAILABLE';
                try {
                    await updateAgentAvailability(id, next, 'Manager operational override');
                    await loadWorkload();
                } catch (err) {
                    alert(`Failed to override availability: ${err.message}`);
                }
            });
        });

        // Wire capacity adjustment modal
        tbody.querySelectorAll('.btn-open-capacity').forEach(btn => {
            btn.addEventListener('click', () => {
                openCapacityModal(btn.dataset.id, btn.dataset.name, btn.dataset.cap);
            });
        });

    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="6" class="ticket-empty" style="color: #ef4444;">Failed to load workloads: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export async function loadBacklog() {
    const tbody = document.getElementById('tbody-mgr-backlog');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="7" class="ticket-empty">Loading department backlog...</td></tr>';

    try {
        const data = await getBacklogTickets(0, 100);
        const tickets = Array.isArray(data) ? data : (data.content || []);
        allBacklogTickets = tickets;

        const unassigned = tickets.filter(t => !t.assignedAgentUserId || t.assignedAgentUserId === null).length;
        const poolEl = document.getElementById('mgr-metric-unassigned-pool');
        if (poolEl) poolEl.textContent = unassigned;

        renderFilteredBacklog();
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="7" class="ticket-empty" style="color: #ef4444;">Failed to load backlog: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export function renderFilteredBacklog() {
    const tbody = document.getElementById('tbody-mgr-backlog');
    if (!tbody) return;

    const statusVal = document.getElementById('select-mgr-status-filter')?.value || 'ALL';
    const priorityVal = document.getElementById('select-mgr-priority-filter')?.value || 'ALL';
    const searchVal = (document.getElementById('input-mgr-search')?.value || '').trim().toLowerCase();

    const filtered = allBacklogTickets.filter(t => {
        if (statusVal !== 'ALL' && t.status !== statusVal) return false;
        if (priorityVal !== 'ALL' && t.priority !== priorityVal) return false;
        if (searchVal) {
            const matchRef = (t.referenceNumber || t.id || '').toLowerCase().includes(searchVal);
            const matchSub = (t.subject || '').toLowerCase().includes(searchVal);
            const matchDesc = (t.description || '').toLowerCase().includes(searchVal);
            if (!matchRef && !matchSub && !matchDesc) return false;
        }
        return true;
    });

    if (filtered.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" class="ticket-empty">No backlog tickets match selected filters.</td></tr>';
        return;
    }

    tbody.innerHTML = filtered.map(t => {
        const ref = t.referenceNumber || t.id;
        const pColor = t.priority === 'CRITICAL' ? '#ef4444' : (t.priority === 'HIGH' ? '#f59e0b' : '#38bdf8');
        const sColor = t.status === 'RESOLVED' || t.status === 'CLOSED' ? '#10b981' : (t.status === 'OPEN' || t.status === 'IN_PROGRESS' ? '#38bdf8' : '#94a3b8');
        const assignee = t.assignedAgentName || (t.assignedAgentUserId ? `Agent #${t.assignedAgentUserId}` : '<span style="color: #ef4444;">Unassigned</span>');

        return `
            <tr>
                <td style="font-family: monospace; font-weight: 700; color: #38bdf8;">${escapeHtml(ref)}</td>
                <td style="font-weight: 500; color: #f8fafc; max-width: 250px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">${escapeHtml(t.subject || 'Untitled Ticket')}</td>
                <td><span class="ticket-badge" style="background: #334155; font-size: 11px;">${escapeHtml(t.category || 'General')}</span></td>
                <td><span style="color: ${sColor}; font-weight: 600; font-size: 12px;">${escapeHtml(t.status || 'NEW')}</span></td>
                <td><span style="color: ${pColor}; font-weight: 600; font-size: 12px;">${escapeHtml(t.priority || 'MEDIUM')}</span></td>
                <td>${assignee}</td>
                <td>
                    <div style="display: flex; gap: 6px;">
                        <button type="button" class="btn-mgr-inspect ticket-btn-secondary" data-ref="${ref}" style="padding: 2px 8px; font-size: 11px;">Inspect</button>
                        <button type="button" class="btn-mgr-reassign ticket-btn-secondary" data-ref="${ref}" style="padding: 2px 8px; font-size: 11px; color: #fbbf24; border-color: rgba(251, 191, 36, 0.4);">Reassign</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    tbody.querySelectorAll('.btn-mgr-inspect').forEach(btn => {
        btn.addEventListener('click', () => openInspectDrawer(btn.dataset.ref));
    });

    tbody.querySelectorAll('.btn-mgr-reassign').forEach(btn => {
        btn.addEventListener('click', () => openReassignModal(btn.dataset.ref));
    });
}

// Adjust Capacity Modal
function openCapacityModal(agentId, agentName, currentCap) {
    currentAdjustingAgentId = agentId;
    const nameEl = document.getElementById('capacity-agent-name');
    if (nameEl) nameEl.textContent = agentName;
    const inputCap = document.getElementById('input-new-capacity');
    if (inputCap) inputCap.value = currentCap || 5;
    const inputReason = document.getElementById('input-capacity-reason');
    if (inputReason) inputReason.value = '';

    const modal = document.getElementById('modal-adjust-capacity');
    if (modal) modal.style.display = 'flex';
}

function closeCapacityModal() {
    const modal = document.getElementById('modal-adjust-capacity');
    if (modal) modal.style.display = 'none';
    currentAdjustingAgentId = null;
}

async function handleCapacitySubmit(e) {
    e.preventDefault();
    if (!currentAdjustingAgentId) return;

    const newCap = parseInt(document.getElementById('input-new-capacity')?.value, 10);
    const reason = document.getElementById('input-capacity-reason')?.value || 'Manager operational adjustment';

    if (!newCap || newCap < 1 || newCap > 20) {
        alert('Please enter a capacity value between 1 and 20.');
        return;
    }

    try {
        await updateAgentCapacity(currentAdjustingAgentId, newCap, reason);
        closeCapacityModal();
        await loadWorkload();
    } catch (err) {
        alert(`Failed to update agent capacity: ${err.message}`);
    }
}

// Reassign Modal
function openReassignModal(ticketRef) {
    currentReassigningRef = ticketRef;
    const refEl = document.getElementById('mgr-reassign-ref');
    if (refEl) refEl.textContent = ticketRef;

    const select = document.getElementById('select-mgr-target-agent');
    if (select) {
        select.innerHTML = '<option value="">-- Choose Agent --</option>' +
            availableAgentsList.map(a => {
                return `<option value="${a.agentUserId}">${escapeHtml(a.agentName || `Agent #${a.agentUserId}`)} (${a.status} - ${a.activeTicketsCount}/${a.maxCapacity})</option>`;
            }).join('');
    }

    const modal = document.getElementById('modal-mgr-reassign');
    if (modal) modal.style.display = 'flex';
}

function closeReassignModal() {
    const modal = document.getElementById('modal-mgr-reassign');
    if (modal) modal.style.display = 'none';
    currentReassigningRef = null;
}

async function handleReassignSubmit(e) {
    e.preventDefault();
    if (!currentReassigningRef) return;

    const targetAgentId = document.getElementById('select-mgr-target-agent')?.value;
    const reason = document.getElementById('input-mgr-reassign-reason')?.value;

    if (!targetAgentId) {
        alert('Please select an agent to assign the ticket to.');
        return;
    }
    if (!reason || reason.trim().length === 0) {
        alert('Please provide an operational rationale for reassignment.');
        return;
    }

    try {
        await reassignTicket(currentReassigningRef, { agentUserId: targetAgentId, reason });
        closeReassignModal();
        await Promise.all([loadWorkload(), loadBacklog()]);
    } catch (err) {
        alert(`Failed to reassign ticket: ${err.message}`);
    }
}

// Manager Inspection Drawer
async function openInspectDrawer(ticketRef) {
    currentInspectingRef = ticketRef;
    const drawer = document.getElementById('drawer-manager-inspect');
    if (!drawer) return;

    document.getElementById('inspect-mgr-ref').textContent = ticketRef;
    document.getElementById('inspect-mgr-subject').textContent = 'Loading details...';
    document.getElementById('inspect-mgr-meta').textContent = '';
    document.getElementById('container-mgr-inspect-notes').innerHTML = '<span style="color: #64748b;">Loading internal notes...</span>';
    document.getElementById('container-mgr-inspect-history').innerHTML = '<span style="color: #64748b;">Loading timeline...</span>';

    drawer.style.display = 'flex';

    try {
        const ticket = await getTicketDetails(ticketRef);
        document.getElementById('inspect-mgr-subject').textContent = ticket.subject || 'Untitled Ticket';
        document.getElementById('inspect-mgr-meta').textContent = `Category: ${ticket.category || 'General'} | Priority: ${ticket.priority} | Status: ${ticket.status} | Customer: ${ticket.customerEmail || 'N/A'}`;

        // Populate Notes
        const notesContainer = document.getElementById('container-mgr-inspect-notes');
        const notes = ticket.internalNotes || ticket.notes || [];
        if (notes.length === 0) {
            notesContainer.innerHTML = '<span style="color: #64748b;">No internal notes logged on this case yet.</span>';
        } else {
            notesContainer.innerHTML = notes.map(n => `
                <div class="note-bubble internal">
                    <div style="display: flex; justify-content: space-between; margin-bottom: 2px;">
                        <strong style="color: #fbbf24;">${escapeHtml(n.authorName || n.authorRole || 'Manager')}</strong>
                        <span style="color: #64748b; font-size: 10px;">${escapeHtml(n.createdAt || '')}</span>
                    </div>
                    <div style="color: #e2e8f0;">${escapeHtml(n.content || n.noteText || '')}</div>
                </div>
            `).join('');
        }

        // Populate Timeline / History
        const histContainer = document.getElementById('container-mgr-inspect-history');
        try {
            const history = await getOwnershipHistory(ticketRef);
            const events = Array.isArray(history) ? history : (history.events || history.entries || []);
            if (events.length === 0) {
                histContainer.innerHTML = '<span style="color: #64748b;">No prior transfer or ownership events recorded.</span>';
            } else {
                histContainer.innerHTML = events.map(e => `
                    <div class="timeline-entry">
                        <span style="color: #94a3b8; font-size: 10px;">${escapeHtml(e.timestamp || e.createdAt || '')}</span>
                        <div><strong>${escapeHtml(e.eventType || e.action || 'Transition')}</strong>: ${escapeHtml(e.details || e.reason || '')}</div>
                    </div>
                `).join('');
            }
        } catch (_) {
            histContainer.innerHTML = '<span style="color: #94a3b8;">Timeline not available for this ticket.</span>';
        }

    } catch (err) {
        document.getElementById('inspect-mgr-subject').textContent = 'Error loading ticket details';
        document.getElementById('inspect-mgr-meta').textContent = err.message;
    }
}

function closeInspectDrawer() {
    const drawer = document.getElementById('drawer-manager-inspect');
    if (drawer) drawer.style.display = 'none';
    currentInspectingRef = null;
}

async function handleSubmitManagerNote() {
    if (!currentInspectingRef) return;
    const noteInput = document.getElementById('input-mgr-manager-note');
    const noteText = noteInput?.value?.trim();
    if (!noteText) {
        alert('Please enter a note before saving.');
        return;
    }

    try {
        await postManagerNote(currentInspectingRef, noteText);
        if (noteInput) noteInput.value = '';
        await openInspectDrawer(currentInspectingRef);
    } catch (err) {
        alert(`Failed to save managerial note: ${err.message}`);
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/[&<>"']/g, m => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#039;'
    }[m]));
}
