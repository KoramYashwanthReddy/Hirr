// Technical Support Specialist Controller
import { initSupportNav } from '../common/support-nav.js';
import { renderMetricCard, WidgetState } from '../common/support-widgets.js';
import {
    getTechnicalTickets,
    getTicketDetails,
    getTicketHistory,
    postInternalTechnicalNote,
    transitionTicketStatus,
    getAttachmentEvidence
} from './dashboard.api.js';

let allTechTickets = [];
let currentTargetRef = null;

document.addEventListener('DOMContentLoaded', async () => {
    const authorized = initSupportNav([
        'TECHNICAL_SUPPORT_SPECIALIST', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD',
        'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN'
    ], 'specialist');
    if (!authorized) return;

    setupActions();
    setupModals();
    await loadTechnicalQueue();
});

function setupActions() {
    const btnRefresh = document.getElementById('btn-refresh-tech');
    if (btnRefresh) btnRefresh.addEventListener('click', loadTechnicalQueue);

    const filterStatus = document.getElementById('select-tech-status-filter');
    if (filterStatus) filterStatus.addEventListener('change', renderTable);

    const searchInput = document.getElementById('input-tech-search');
    if (searchInput) searchInput.addEventListener('input', renderTable);

    const btnCloseInspect = document.getElementById('btn-close-tech-inspect');
    if (btnCloseInspect) btnCloseInspect.addEventListener('click', closeInspectDrawer);
}

function setupModals() {
    // Note Modal
    const modalNote = document.getElementById('modal-tech-note');
    const btnCloseNote = document.getElementById('btn-close-note-modal');
    const btnCancelNote = document.getElementById('btn-cancel-tech-note');
    const formNote = document.getElementById('form-tech-note');

    const hideNote = () => { if (modalNote) modalNote.style.display = 'none'; currentTargetRef = null; };
    if (btnCloseNote) btnCloseNote.addEventListener('click', hideNote);
    if (btnCancelNote) btnCancelNote.addEventListener('click', hideNote);

    if (formNote) {
        formNote.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!currentTargetRef) return;
            const text = document.getElementById('input-tech-note-text')?.value?.trim();
            if (!text) {
                alert('Please enter technical troubleshooting findings.');
                return;
            }

            try {
                await postInternalTechnicalNote(currentTargetRef, text);
                hideNote();
                formNote.reset();
                await loadTechnicalQueue();
            } catch (err) {
                alert(`Failed to save technical note: ${err.message}`);
            }
        });
    }

    // Transition Modal
    const modalTransition = document.getElementById('modal-tech-transition');
    const btnCloseTransition = document.getElementById('btn-close-transition-modal');
    const btnCancelTransition = document.getElementById('btn-cancel-tech-transition');
    const formTransition = document.getElementById('form-tech-transition');

    const hideTransition = () => { if (modalTransition) modalTransition.style.display = 'none'; currentTargetRef = null; };
    if (btnCloseTransition) btnCloseTransition.addEventListener('click', hideTransition);
    if (btnCancelTransition) btnCancelTransition.addEventListener('click', hideTransition);

    if (formTransition) {
        formTransition.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!currentTargetRef) return;
            const targetStatus = document.getElementById('select-tech-target-status')?.value;
            const reason = document.getElementById('input-tech-transition-reason')?.value?.trim();

            if (!reason) {
                alert('Please enter transition rationale.');
                return;
            }

            try {
                await transitionTicketStatus(currentTargetRef, targetStatus, reason);
                hideTransition();
                formTransition.reset();
                await loadTechnicalQueue();
            } catch (err) {
                alert(`Failed to transition status: ${err.message}`);
            }
        });
    }
}

export async function loadTechnicalQueue() {
    const tbody = document.getElementById('table-tech-tickets-body');
    if (tbody) tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;padding:24px;color:#94a3b8;">Loading technical queue...</td></tr>';

    try {
        const tickets = await getTechnicalTickets();
        allTechTickets = tickets;

        const total = tickets.length;
        const critical = tickets.filter(t => t.priority === 'CRITICAL' || t.severity === 'CRITICAL').length;
        const awaiting = tickets.filter(t => t.status === 'AWAITING_CUSTOMER').length;
        const resolved = tickets.filter(t => t.status === 'RESOLVED' || t.status === 'CLOSED').length;

        const elTotal = document.getElementById('metric-tech-total')?.parentElement;
        const elCrit = document.getElementById('metric-tech-critical')?.parentElement;
        const elAwaiting = document.getElementById('metric-tech-awaiting')?.parentElement;
        const elResolved = document.getElementById('metric-tech-resolved')?.parentElement;

        renderMetricCard(elTotal, { title: 'Active Tech Cases', value: total, subtitle: 'Tier 2 technical investigations', color: '#38bdf8', state: WidgetState.SUCCESS });
        renderMetricCard(elCrit, { title: 'Critical SLA Bugs', value: critical, subtitle: 'High severity platform defects', color: '#ef4444', state: WidgetState.SUCCESS });
        renderMetricCard(elAwaiting, { title: 'Awaiting Customer', value: awaiting, subtitle: 'Diagnostic details requested', color: '#f59e0b', state: WidgetState.SUCCESS });
        renderMetricCard(elResolved, { title: 'Resolved Defects', value: resolved, subtitle: 'Technical remediations completed', color: '#10b981', state: WidgetState.SUCCESS });

        renderTable();
    } catch (err) {
        if (tbody) tbody.innerHTML = `<tr><td colspan="7" style="text-align:center;padding:24px;color:#ef4444;">Error loading technical cases: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export function renderTable() {
    const tbody = document.getElementById('table-tech-tickets-body');
    if (!tbody) return;

    const filterStatus = document.getElementById('select-tech-status-filter')?.value || 'ALL';
    const searchVal = (document.getElementById('input-tech-search')?.value || '').trim().toLowerCase();

    const filtered = allTechTickets.filter(t => {
        if (filterStatus !== 'ALL' && t.status !== filterStatus) return false;
        if (searchVal) {
            const matchRef = (t.referenceNumber || t.reference || t.id || '').toLowerCase().includes(searchVal);
            const matchSub = (t.subject || '').toLowerCase().includes(searchVal);
            if (!matchRef && !matchSub) return false;
        }
        return true;
    });

    if (!filtered.length) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;padding:24px;color:#94a3b8;">No technical tickets matching selection.</td></tr>';
        return;
    }

    tbody.innerHTML = filtered.map(t => {
        const ref = t.referenceNumber || t.reference || t.id;
        const priority = t.priority || 'MEDIUM';
        const status = t.status || 'OPEN';
        const category = t.category || 'TECHNICAL';
        const assignee = t.assignedAgentName || (t.assignedAgentUserId ? `Agent #${t.assignedAgentUserId}` : '<span style="color: #94a3b8;">Unassigned</span>');

        const pColor = priority === 'CRITICAL' ? '#ef4444' : (priority === 'HIGH' ? '#f59e0b' : '#38bdf8');
        const sColor = status === 'RESOLVED' || status === 'CLOSED' ? '#10b981' : (status === 'IN_PROGRESS' ? '#38bdf8' : '#94a3b8');

        return `
            <tr>
                <td style="font-family:monospace;font-weight:700;color:#38bdf8;">${escapeHtml(ref)}</td>
                <td style="font-weight:600;color:#f8fafc;max-width:240px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${escapeHtml(t.subject || 'Technical Case')}</td>
                <td><span style="color: ${sColor}; font-weight: 600; font-size: 11px;">● ${escapeHtml(status)}</span></td>
                <td><span style="color: ${pColor}; font-weight: 700; font-size: 11px;">${escapeHtml(priority)}</span></td>
                <td><span class="ticket-badge" style="background:#334155;font-size:11px;">${escapeHtml(category)}</span></td>
                <td style="color:#94a3b8;font-size:12px;">${assignee}</td>
                <td>
                    <div style="display:flex;gap:4px;flex-wrap:wrap;">
                        <button type="button" class="btn-tech-inspect ticket-btn-secondary" data-ref="${ref}" style="padding:2px 6px;font-size:11px;">
                            Inspect
                        </button>
                        <button type="button" class="btn-tech-note ticket-btn-secondary" data-ref="${ref}" style="padding:2px 6px;font-size:11px;color:#38bdf8;border-color:rgba(56,189,248,0.4);">
                            Add Note
                        </button>
                        <button type="button" class="btn-tech-transition ticket-btn-secondary" data-ref="${ref}" style="padding:2px 6px;font-size:11px;color:#10b981;border-color:rgba(16,185,129,0.4);">
                            Transition
                        </button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    tbody.querySelectorAll('.btn-tech-inspect').forEach(btn => {
        btn.addEventListener('click', () => openInspectDrawer(btn.dataset.ref));
    });

    tbody.querySelectorAll('.btn-tech-note').forEach(btn => {
        btn.addEventListener('click', () => openNoteModal(btn.dataset.ref));
    });

    tbody.querySelectorAll('.btn-tech-transition').forEach(btn => {
        btn.addEventListener('click', () => openTransitionModal(btn.dataset.ref));
    });
}

function openNoteModal(ref) {
    currentTargetRef = ref;
    document.getElementById('tech-note-modal-ref').textContent = ref;
    const modal = document.getElementById('modal-tech-note');
    if (modal) modal.style.display = 'flex';
}

function openTransitionModal(ref) {
    currentTargetRef = ref;
    document.getElementById('tech-transition-modal-ref').textContent = ref;
    const modal = document.getElementById('modal-tech-transition');
    if (modal) modal.style.display = 'flex';
}

async function openInspectDrawer(ref) {
    currentTargetRef = ref;
    const drawer = document.getElementById('drawer-tech-inspect');
    if (!drawer) return;

    document.getElementById('inspect-tech-ref').textContent = ref;
    document.getElementById('inspect-tech-subject').textContent = 'Loading details...';
    document.getElementById('inspect-tech-meta').textContent = '';
    document.getElementById('container-tech-notes').innerHTML = 'Loading notes...';
    document.getElementById('container-tech-history').innerHTML = 'Loading history...';
    document.getElementById('container-tech-evidence').innerHTML = 'Loading evidence...';

    drawer.style.display = 'flex';

    try {
        const ticket = await getTicketDetails(ref);
        document.getElementById('inspect-tech-subject').textContent = ticket.subject || 'Technical Case';
        document.getElementById('inspect-tech-meta').textContent = `Category: ${ticket.category || 'TECHNICAL'} | Priority: ${ticket.priority} | Status: ${ticket.status}`;

        // Populate Notes
        const notesContainer = document.getElementById('container-tech-notes');
        const notes = ticket.internalNotes || ticket.notes || [];
        if (!notes.length) {
            notesContainer.innerHTML = '<span style="color:#64748b;">No internal technical notes recorded.</span>';
        } else {
            notesContainer.innerHTML = notes.map(n => `
                <div class="note-bubble internal">
                    <div style="display:flex;justify-content:space-between;margin-bottom:2px;">
                        <strong style="color:#38bdf8;">${escapeHtml(n.authorName || 'Technical Specialist')}</strong>
                        <span style="color:#64748b;font-size:10px;">${escapeHtml(n.createdAt || '')}</span>
                    </div>
                    <div>${escapeHtml(n.content || '')}</div>
                </div>
            `).join('');
        }

        // History
        const histContainer = document.getElementById('container-tech-history');
        const history = await getTicketHistory(ref).catch(() => []);
        const events = Array.isArray(history) ? history : (history.events || history.entries || []);
        if (!events.length) {
            histContainer.innerHTML = '<span style="color:#64748b;">No prior activity events recorded.</span>';
        } else {
            histContainer.innerHTML = events.map(e => `
                <div class="timeline-entry">
                    <span style="color:#94a3b8;font-size:10px;">${escapeHtml(e.timestamp || e.createdAt || '')}</span>
                    <div><strong>${escapeHtml(e.eventType || e.action || 'Activity')}</strong>: ${escapeHtml(e.details || e.reason || '')}</div>
                </div>
            `).join('');
        }

        // Evidence
        const evidenceContainer = document.getElementById('container-tech-evidence');
        const evidence = await getAttachmentEvidence(ref).catch(() => []);
        const evList = Array.isArray(evidence) ? evidence : (evidence.items || []);
        if (!evList.length) {
            evidenceContainer.innerHTML = '<span style="color:#64748b;">No diagnostic attachments or evidence linked.</span>';
        } else {
            evidenceContainer.innerHTML = evList.map(item => `
                <div style="margin-bottom:4px;display:flex;justify-content:space-between;">
                    <span>📄 ${escapeHtml(item.fileName || item.attachmentId)}</span>
                    <span style="color:#94a3b8;">${escapeHtml(item.action || 'UPLOADED')}</span>
                </div>
            `).join('');
        }

    } catch (err) {
        document.getElementById('inspect-tech-subject').textContent = 'Error loading details';
        document.getElementById('inspect-tech-meta').textContent = err.message;
    }
}

function closeInspectDrawer() {
    const drawer = document.getElementById('drawer-tech-inspect');
    if (drawer) drawer.style.display = 'none';
    currentTargetRef = null;
}

export function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/[&<>"']/g, m => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#039;'
    }[m]));
}

export const technicalController = {
    loadTechnicalQueue,
    renderTable
};

export default technicalController;
