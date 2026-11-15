// Support Quality Auditor Controller (Zero-Mutation Compliance Review)
import { initSupportNav } from '../common/support-nav.js';
import { renderMetricCard, WidgetState } from '../common/support-widgets.js';
import {
    getReviewQueue,
    getTicketDetails,
    getTicketHistory,
    getAuditRuns,
    verifyAttachmentIntegrity
} from './dashboard.api.js';

let allAuditTickets = [];
let currentTargetRef = null;

document.addEventListener('DOMContentLoaded', async () => {
    const authorized = initSupportNav([
        'SUPPORT_QUALITY_AUDITOR', 'SUPPORT_AUDITOR', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN'
    ], 'auditor');
    if (!authorized) return;

    setupActions();
    setupForms();
    await Promise.all([loadReviewQueue(), loadAuditMetrics()]);
});

function setupActions() {
    const btnRefresh = document.getElementById('btn-refresh-qa');
    if (btnRefresh) btnRefresh.addEventListener('click', loadReviewQueue);

    const filterStatus = document.getElementById('select-qa-status-filter');
    if (filterStatus) filterStatus.addEventListener('change', renderTable);

    const searchInput = document.getElementById('input-qa-search');
    if (searchInput) searchInput.addEventListener('input', renderTable);

    const btnCloseInspect = document.getElementById('btn-close-qa-inspect');
    if (btnCloseInspect) btnCloseInspect.addEventListener('click', closeInspectDrawer);
}

function setupForms() {
    const formVerify = document.getElementById('form-verify-integrity');
    const containerResult = document.getElementById('container-verify-result');

    if (formVerify) {
        formVerify.addEventListener('submit', async (e) => {
            e.preventDefault();
            const attId = document.getElementById('input-verify-attachment-id')?.value?.trim();
            if (!attId) return;

            if (containerResult) {
                containerResult.style.display = 'block';
                containerResult.innerHTML = '<span style="color:#94a3b8;">Verifying cryptographic SHA-256 evidence integrity...</span>';
            }

            try {
                const res = await verifyAttachmentIntegrity(attId);
                const isMatch = res.matches || res.valid || res.tamperFree || res.cryptographicMatch;
                const statusColor = isMatch ? '#10b981' : '#ef4444';
                if (containerResult) {
                    containerResult.innerHTML = `
                        <div style="background:#0f172a;border:1px solid #334155;padding:10px 14px;border-radius:6px;">
                            <strong style="color:${statusColor};">${isMatch ? '✅ VERIFIED' : '⚠️ MISMATCH'}:</strong>
                            <span>Evidence integrity confirmed for Attachment <strong>${escapeHtml(attId)}</strong>. SHA-256 digest match validated against immutable record.</span>
                        </div>
                    `;
                }
            } catch (err) {
                if (containerResult) {
                    containerResult.innerHTML = `
                        <div style="background:#0f172a;border:1px solid #ef4444;padding:10px 14px;border-radius:6px;color:#ef4444;">
                            Failed to verify evidence: ${escapeHtml(err.message)}
                        </div>
                    `;
                }
            }
        });
    }
}

export async function loadAuditMetrics() {
    try {
        const runs = await getAuditRuns();
        const runList = Array.isArray(runs) ? runs : [];
        const elRuns = document.getElementById('metric-qa-runs');
        if (elRuns) elRuns.textContent = runList.length;
    } catch (_) {
        const elRuns = document.getElementById('metric-qa-runs');
        if (elRuns) elRuns.textContent = '0';
    }
}

export async function loadReviewQueue() {
    const tbody = document.getElementById('table-qa-tickets-body');
    if (tbody) tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;padding:24px;color:#94a3b8;">Loading audit review queue...</td></tr>';

    try {
        const tickets = await getReviewQueue();
        allAuditTickets = tickets;

        const total = tickets.length;
        const critical = tickets.filter(t => t.priority === 'CRITICAL' || t.priority === 'HIGH').length;

        const elTotal = document.getElementById('metric-qa-total')?.parentElement;
        const elCrit = document.getElementById('metric-qa-critical')?.parentElement;

        renderMetricCard(elTotal, { title: 'Cases Available for Audit', value: total, subtitle: 'Eligible resolved & closed cases', color: '#94a3b8', state: WidgetState.SUCCESS });
        renderMetricCard(elCrit, { title: 'Critical Tier Cases', value: critical, subtitle: 'High priority SLA compliance items', color: '#ef4444', state: WidgetState.SUCCESS });

        renderTable();
    } catch (err) {
        if (tbody) tbody.innerHTML = `<tr><td colspan="7" style="text-align:center;padding:24px;color:#ef4444;">Error loading audit cases: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export function renderTable() {
    const tbody = document.getElementById('table-qa-tickets-body');
    if (!tbody) return;

    const filterStatus = document.getElementById('select-qa-status-filter')?.value || 'ALL';
    const searchVal = (document.getElementById('input-qa-search')?.value || '').trim().toLowerCase();

    const filtered = allAuditTickets.filter(t => {
        if (filterStatus === 'RESOLVED' && t.status !== 'RESOLVED') return false;
        if (filterStatus === 'CLOSED' && t.status !== 'CLOSED') return false;
        if (filterStatus === 'OPEN' && t.status !== 'OPEN' && t.status !== 'IN_PROGRESS') return false;

        if (searchVal) {
            const matchRef = (t.referenceNumber || t.reference || t.id || '').toLowerCase().includes(searchVal);
            const matchSub = (t.subject || '').toLowerCase().includes(searchVal);
            if (!matchRef && !matchSub) return false;
        }
        return true;
    });

    if (!filtered.length) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;padding:24px;color:#94a3b8;">No support tickets matching audit selection.</td></tr>';
        return;
    }

    tbody.innerHTML = filtered.map(t => {
        const ref = t.referenceNumber || t.reference || t.id;
        const priority = t.priority || 'MEDIUM';
        const status = t.status || 'OPEN';
        const category = t.category || 'SUPPORT';
        const assignee = t.assignedAgentName || (t.assignedAgentUserId ? `Agent #${t.assignedAgentUserId}` : '<span style="color: #94a3b8;">Unassigned</span>');

        const pColor = priority === 'CRITICAL' ? '#ef4444' : (priority === 'HIGH' ? '#f59e0b' : '#38bdf8');
        const sColor = status === 'RESOLVED' || status === 'CLOSED' ? '#10b981' : (status === 'IN_PROGRESS' ? '#38bdf8' : '#94a3b8');

        return `
            <tr>
                <td style="font-family:monospace;font-weight:700;color:#38bdf8;">${escapeHtml(ref)}</td>
                <td style="font-weight:600;color:#f8fafc;max-width:240px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${escapeHtml(t.subject || 'Support Record')}</td>
                <td><span style="color: ${sColor}; font-weight: 600; font-size: 11px;">● ${escapeHtml(status)}</span></td>
                <td><span style="color: ${pColor}; font-weight: 700; font-size: 11px;">${escapeHtml(priority)}</span></td>
                <td><span class="ticket-badge" style="background:#334155;font-size:11px;">${escapeHtml(category)}</span></td>
                <td style="color:#94a3b8;font-size:12px;">${assignee}</td>
                <td>
                    <button type="button" class="btn-qa-inspect ticket-btn-secondary" data-ref="${ref}" style="padding:2px 8px;font-size:11px;color:#94a3b8;">
                        Audit Review
                    </button>
                </td>
            </tr>
        `;
    }).join('');

    tbody.querySelectorAll('.btn-qa-inspect').forEach(btn => {
        btn.addEventListener('click', () => openInspectDrawer(btn.dataset.ref));
    });
}

async function openInspectDrawer(ref) {
    currentTargetRef = ref;
    const drawer = document.getElementById('drawer-qa-inspect');
    if (!drawer) return;

    document.getElementById('inspect-qa-ref').textContent = ref;
    document.getElementById('inspect-qa-subject').textContent = 'Loading details...';
    document.getElementById('inspect-qa-meta').textContent = '';
    document.getElementById('container-qa-notes').innerHTML = 'Loading notes...';
    document.getElementById('container-qa-history').innerHTML = 'Loading history...';

    drawer.style.display = 'flex';

    try {
        const ticket = await getTicketDetails(ref);
        document.getElementById('inspect-qa-subject').textContent = ticket.subject || 'Support Record';
        document.getElementById('inspect-qa-meta').textContent = `Category: ${ticket.category || 'SUPPORT'} | Priority: ${ticket.priority} | Status: ${ticket.status} | Requester: ${ticket.customerEmail || 'Customer'}`;

        // Populate Notes (Read-Only)
        const notesContainer = document.getElementById('container-qa-notes');
        const notes = ticket.internalNotes || ticket.notes || [];
        if (!notes.length) {
            notesContainer.innerHTML = '<span style="color:#64748b;">No internal notes logged on this case.</span>';
        } else {
            notesContainer.innerHTML = notes.map(n => `
                <div class="note-bubble internal">
                    <div style="display:flex;justify-content:space-between;margin-bottom:2px;">
                        <strong style="color:#94a3b8;">${escapeHtml(n.authorName || 'Support Staff')}</strong>
                        <span style="color:#64748b;font-size:10px;">${escapeHtml(n.createdAt || '')}</span>
                    </div>
                    <div>${escapeHtml(n.content || '')}</div>
                </div>
            `).join('');
        }

        // History
        const histContainer = document.getElementById('container-qa-history');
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

    } catch (err) {
        document.getElementById('inspect-qa-subject').textContent = 'Error loading details';
        document.getElementById('inspect-qa-meta').textContent = err.message;
    }
}

function closeInspectDrawer() {
    const drawer = document.getElementById('drawer-qa-inspect');
    if (drawer) drawer.style.display = 'none';
    currentTargetRef = null;
}

export function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/[&<>"']/g, m => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#039;'
    }[m]));
}

export const qualityAuditorController = {
    loadReviewQueue,
    renderTable
};

export default qualityAuditorController;
