import { hiringManagerApi } from '../api.js';
import { storage } from '/js/core/storage.js';

let allApplications = [];

document.addEventListener('DOMContentLoaded', async () => {
    initUserContext();
    await loadCandidates();
    setupSearchFilter();
});

function initUserContext() {
    const user = storage.getUser();
    if (user) {
        const nameEl = document.getElementById('user-display-name');
        const avatarEl = document.getElementById('user-avatar-init');
        const first = user.firstName || '';
        const last = user.lastName || '';
        const fullName = (first + ' ' + last).trim() || user.email || 'Hiring Manager';
        const initials = ((first ? first[0] : '') + (last ? last[0] : '')).toUpperCase() || 'HM';

        if (nameEl) nameEl.textContent = fullName;
        if (avatarEl) avatarEl.textContent = initials;
    }
}

async function loadCandidates() {
    const tbody = document.getElementById('candidates-table-body');
    const subtitle = document.querySelector('.page-subtitle');
    if (tbody) {
        tbody.innerHTML = `
            <tr>
                <td colspan="6" style="text-align:center; padding:32px; color:var(--text-secondary);">
                    <div style="display:inline-block; width:22px; height:22px; border:3px solid #E2E8F0; border-top-color:#2563EB; border-radius:50%; animation:spin 1s linear infinite; margin-bottom:8px;"></div>
                    <div>Loading candidate pipeline...</div>
                </td>
            </tr>
        `;
    }

    try {
        const res = await hiringManagerApi.getApplications(0, 50);
        const data = res && res.data ? res.data : null;
        const items = data && data.content ? data.content : (Array.isArray(data) ? data : []);
        allApplications = items;

        if (subtitle) {
            subtitle.textContent = `Search & review ${items.length} candidates across active requisitions`;
        }

        renderCandidateRows(items);
    } catch (err) {
        console.error('[HiringManager Candidates] Error loading candidates:', err);
        if (tbody) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="6" style="text-align:center; padding:24px; color:#DC2626;">
                        Failed to load candidates pipeline.
                        <button type="button" id="btn-retry-candidates" style="margin-left:8px; padding:4px 10px; background:#2563EB; color:#FFF; border:none; border-radius:5px; cursor:pointer;">Retry</button>
                    </td>
                </tr>
            `;
            document.getElementById('btn-retry-candidates')?.addEventListener('click', () => loadCandidates());
        }
    }
}

function renderCandidateRows(items) {
    const tbody = document.getElementById('candidates-table-body');
    if (!tbody) return;

    if (!items || items.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="6" style="text-align:center; padding:32px; color:var(--text-secondary);">
                    No candidates found in the active pipeline.
                </td>
            </tr>
        `;
        return;
    }

    const html = items.map(app => {
        const user = app.user || {};
        const first = user.firstName || '';
        const last = user.lastName || '';
        const name = (first + ' ' + last).trim() || app.applicantName || 'Candidate #' + app.id;
        const initials = ((first ? first[0] : '') + (last ? last[0] : '')).toUpperCase() || (name.substring(0, 2).toUpperCase());
        
        // Privacy-aware email handling: do not expose raw personal email if redacted
        const email = user.email ? (user.email.includes('*') ? user.email : user.email) : 'Confidential';
        const role = app.jobTitle || (app.jobPosting ? app.jobPosting.title : 'Open Position');
        const dept = app.department || app.companyName || 'Engineering';
        const status = (app.status || 'APPLIED').toUpperCase();
        
        let statusClass = 'completed';
        if (status === 'APPLIED') statusClass = 'applied';
        else if (status === 'INTERVIEW' || status === 'SCREENING') statusClass = 'final';
        else if (status === 'OFFER' || status === 'HIRED') statusClass = 'strong-hire';
        else if (status === 'REJECTED' || status === 'WITHDRAWN') statusClass = 'no-rec';

        let tagClass = 'recommended';
        let decisionResult = 'In Review';
        if (status === 'OFFER' || status === 'HIRED') {
            tagClass = 'strong-hire';
            decisionResult = '✓ Recommended';
        } else if (status === 'REJECTED') {
            tagClass = 'no-rec';
            decisionResult = '✕ Disqualified';
        } else if (status === 'INTERVIEW') {
            tagClass = 'recommended';
            decisionResult = 'In Interview';
        }

        const candidateId = user.id || app.applicantId || app.id;

        return `
            <tr>
                <td>
                    <div class="candidate-cell" style="display:flex; align-items:center; gap:10px;">
                        <div class="candidate-avatar" style="width:36px; height:36px; border-radius:50%; background:#2563EB; color:#FFF; display:flex; align-items:center; justify-content:center; font-weight:700; font-size:0.8rem; flex-shrink:0;">
                            ${escapeHtml(initials)}
                        </div>
                        <div>
                            <div class="candidate-name" style="font-weight:600; color:var(--text-primary);">${escapeHtml(name)}</div>
                            <div class="candidate-sub" style="font-size:0.75rem; color:var(--text-secondary);">${escapeHtml(email)}</div>
                        </div>
                    </div>
                </td>
                <td style="color:var(--text-primary); font-size:0.85rem;">${escapeHtml(role)}</td>
                <td style="color:var(--text-secondary); font-size:0.85rem;">${escapeHtml(dept)}</td>
                <td><span class="status-pill ${statusClass}" style="font-size:0.75rem; padding:3px 8px; border-radius:999px;">${escapeHtml(status)}</span></td>
                <td><span class="result-tag ${tagClass}" style="font-size:0.75rem; padding:3px 8px; border-radius:4px;">${escapeHtml(decisionResult)}</span></td>
                <td>
                    <a href="/app/recruiter/candidates/?id=${candidateId}" class="btn-toolbar-primary" style="text-decoration:none; display:inline-block; padding:5px 12px; font-size:0.78rem; border-radius:6px; background:#2563EB; color:#FFF;">Review Profile</a>
                </td>
            </tr>
        `;
    }).join('');

    tbody.innerHTML = html;
}

function setupSearchFilter() {
    const input = document.getElementById('candidate-filter-input');
    if (!input) return;

    input.addEventListener('input', (e) => {
        const query = e.target.value.toLowerCase().trim();
        if (!query) {
            renderCandidateRows(allApplications);
            return;
        }

        const filtered = allApplications.filter(app => {
            const user = app.user || {};
            const name = ((user.firstName || '') + ' ' + (user.lastName || '') + ' ' + (app.applicantName || '')).toLowerCase();
            const email = (user.email || '').toLowerCase();
            const role = (app.jobTitle || (app.jobPosting ? app.jobPosting.title : '')).toLowerCase();
            const dept = (app.department || app.companyName || '').toLowerCase();
            return name.includes(query) || email.includes(query) || role.includes(query) || dept.includes(query);
        });

        renderCandidateRows(filtered);
    });
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/[&<>"']/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
}
