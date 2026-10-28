import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { applicationsApi } from './applications.api.js';

let applications = [];
let detailModal = null;

async function initApplicationsPage() {
    initTopbar();
    initFooter();

    initDetailModalDOM();
    setupSearch();
    await loadApplications();
}

async function loadApplications() {
    const tbody = document.getElementById('applications-table-body');
    try {
        const res = await applicationsApi.getMyApplications(0, 50);
        if (res && res.data && res.data.content) {
            applications = res.data.content;
            renderApplications(applications);
        } else {
            renderEmpty();
        }
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="6" style="text-align:center; color:#DC2626; padding:20px;">Failed to load applications. Please ensure you are logged in.</td></tr>`;
    }
}

function renderApplications(list) {
    const tbody = document.getElementById('applications-table-body');
    if (!tbody) return;

    if (!list || list.length === 0) {
        renderEmpty();
        return;
    }

    tbody.innerHTML = list.map(app => {
        const status = (app.status || 'SUBMITTED').toUpperCase();
        const stage = (app.stage || status);
        const badgeClass = getBadgeClass(status);
        const dateStr = app.appliedDate || app.createdAt ? new Date(app.createdAt || app.appliedDate).toLocaleDateString() : 'N/A';

        return `
            <tr>
                <td><strong>${escapeHtml(app.jobTitle || 'Role')}</strong></td>
                <td>${escapeHtml(app.companyName || 'Enterprise')}</td>
                <td>${dateStr}</td>
                <td><span class="usr-stage-step active" style="font-size:0.75rem;">${escapeHtml(stage)}</span></td>
                <td><span class="usr-badge ${badgeClass}">${escapeHtml(status)}</span></td>
                <td>
                    <button class="usr-btn usr-btn-sm usr-btn-secondary btn-view-app" data-app-id="${app.id}">View Details</button>
                </td>
            </tr>
        `;
    }).join('');

    tbody.querySelectorAll('.btn-view-app').forEach(btn => {
        btn.addEventListener('click', () => {
            const appId = btn.getAttribute('data-app-id');
            const targetApp = applications.find(a => String(a.id) === String(appId));
            if (targetApp) {
                openDetailModal(targetApp);
            }
        });
    });
}

function renderEmpty() {
    const tbody = document.getElementById('applications-table-body');
    if (!tbody) return;
    tbody.innerHTML = `
        <tr>
            <td colspan="6" style="text-align:center; padding:36px 16px; color:#64748B;">
                <p style="margin:0 0 12px 0; font-size: 0.95rem;">No active job applications found.</p>
                <a href="/app/user/jobs/jobs.html" class="usr-btn usr-btn-sm usr-btn-primary" style="display:inline-block; text-decoration:none;">Browse Open Jobs</a>
            </td>
        </tr>
    `;
}

function setupSearch() {
    const input = document.getElementById('app-search');
    if (!input) return;

    input.addEventListener('input', () => {
        const query = input.value.trim().toLowerCase();
        if (!query) {
            renderApplications(applications);
            return;
        }

        const filtered = applications.filter(a =>
            (a.jobTitle && a.jobTitle.toLowerCase().includes(query)) ||
            (a.companyName && a.companyName.toLowerCase().includes(query)) ||
            (a.status && a.status.toLowerCase().includes(query))
        );
        renderApplications(filtered);
    });
}

function getBadgeClass(status) {
    switch (status) {
        case 'OFFER':
        case 'HIRED':
            return 'usr-badge-success';
        case 'REJECTED':
            return 'usr-badge-danger';
        case 'WITHDRAWN':
            return 'usr-badge-secondary';
        case 'INTERVIEW':
        case 'SHORTLISTED':
            return 'usr-badge-warning';
        default:
            return 'usr-badge-primary';
    }
}

function initDetailModalDOM() {
    if (detailModal) return;

    detailModal = document.createElement('div');
    detailModal.id = 'app-detail-modal-overlay';
    detailModal.style.cssText = `
        position: fixed; top: 0; left: 0; width: 100vw; height: 100vh;
        background: rgba(15, 23, 42, 0.65); backdrop-filter: blur(4px);
        display: none; align-items: center; justify-content: center;
        z-index: 9999; padding: 16px; box-sizing: border-box;
    `;
    detailModal.innerHTML = `
        <div style="background:#FFF; border-radius:12px; width:100%; max-width:580px; max-height:85vh; display:flex; flex-direction:column; overflow:hidden; box-shadow:0 20px 25px -5px rgba(0,0,0,0.2);">
            <div style="padding:16px 20px; border-bottom:1px solid #E2E8F0; display:flex; justify-content:space-between; align-items:center; background:#F8FAFC;">
                <h3 id="adm-title" style="margin:0; font-size:1.1rem; color:#0F172A; font-weight:700;">Application Details</h3>
                <button id="adm-close" style="background:none; border:none; font-size:1.4rem; cursor:pointer; color:#64748B;">&times;</button>
            </div>
            <div id="adm-body" style="padding:20px; overflow-y:auto; flex:1; display:flex; flex-direction:column; gap:16px;"></div>
            <div id="adm-footer" style="padding:14px 20px; border-top:1px solid #E2E8F0; display:flex; justify-content:flex-end; gap:10px; background:#F8FAFC;"></div>
        </div>
    `;

    document.body.appendChild(detailModal);

    detailModal.addEventListener('click', (e) => {
        if (e.target === detailModal) closeDetailModal();
    });

    detailModal.querySelector('#adm-close')?.addEventListener('click', closeDetailModal);
}

function openDetailModal(app) {
    if (!detailModal) return;

    const titleEl = detailModal.querySelector('#adm-title');
    const bodyEl = detailModal.querySelector('#adm-body');
    const footerEl = detailModal.querySelector('#adm-footer');

    titleEl.textContent = `${app.jobTitle || 'Role'} — ${app.companyName || 'Enterprise'}`;

    const status = (app.status || 'SUBMITTED').toUpperCase();
    const isWithdrawn = status === 'WITHDRAWN';
    const isTerminal = isWithdrawn || status === 'REJECTED' || status === 'HIRED';

    let answersHtml = '';
    if (app.formAnswers && Object.keys(app.formAnswers).length > 0) {
        answersHtml = `
            <div style="border-top:1px solid #E2E8F0; padding-top:12px;">
                <strong style="font-size:0.875rem; color:#1E293B;">Submitted Answers:</strong>
                <div style="margin-top:8px; display:flex; flex-direction:column; gap:6px; background:#F8FAFC; padding:12px; border-radius:8px;">
                    ${Object.entries(app.formAnswers).map(([k, v]) => `
                        <div style="font-size:0.825rem;"><strong style="color:#475569;">${escapeHtml(k)}:</strong> <span style="color:#0F172A;">${escapeHtml(String(v))}</span></div>
                    `).join('')}
                </div>
            </div>
        `;
    }

    bodyEl.innerHTML = `
        <div style="display:grid; grid-template-columns: 1fr 1fr; gap:12px; font-size:0.875rem;">
            <div><strong style="color:#64748B;">Application ID:</strong> <div>#${app.id}</div></div>
            <div><strong style="color:#64748B;">Status:</strong> <div><span class="usr-badge ${getBadgeClass(status)}">${status}</span></div></div>
            <div><strong style="color:#64748B;">Applied Date:</strong> <div>${app.appliedDate || app.createdAt ? new Date(app.createdAt || app.appliedDate).toLocaleString() : 'N/A'}</div></div>
            <div><strong style="color:#64748B;">Current Stage:</strong> <div>${app.stage || status}</div></div>
            ${app.resumeDocumentId || app.resumeId ? `<div><strong style="color:#64748B;">Resume Attached:</strong> <div>Document #${escapeHtml(String(app.resumeDocumentId || app.resumeId))}</div></div>` : ''}
            ${app.jobId ? `<div><strong style="color:#64748B;">Job Listing:</strong> <div><a href="/app/user/job-detail/job-detail.html?id=${app.jobId}" target="_blank" style="color:#0A66C2; text-decoration:none; font-weight:600;">View Job Posting ↗</a></div></div>` : ''}
            ${app.withdrawnAt ? `<div><strong style="color:#64748B;">Withdrawn At:</strong> <div>${new Date(app.withdrawnAt).toLocaleString()}</div></div>` : ''}
        </div>
        ${answersHtml}
    `;

    footerEl.innerHTML = `
        ${!isTerminal ? `<button id="adm-withdraw-btn" class="usr-btn usr-btn-sm usr-btn-danger" style="background:#DC2626; color:#FFF; border:none; padding:8px 16px; border-radius:6px; cursor:pointer;">Withdraw Application</button>` : ''}
        <button id="adm-done-btn" class="usr-btn usr-btn-sm usr-btn-secondary" style="padding:8px 16px; border-radius:6px; cursor:pointer;">Close</button>
    `;

    footerEl.querySelector('#adm-done-btn')?.addEventListener('click', closeDetailModal);

    const withdrawBtn = footerEl.querySelector('#adm-withdraw-btn');
    if (withdrawBtn) {
        withdrawBtn.addEventListener('click', async () => {
            const reason = prompt('Please enter an optional reason for withdrawing your application:') || 'Candidate voluntary withdrawal';
            withdrawBtn.disabled = true;
            withdrawBtn.textContent = 'Withdrawing...';

            try {
                await applicationsApi.withdrawApplication(app.id);
                closeDetailModal();
                alert('Your application has been withdrawn.');
                await loadApplications();
            } catch (err) {
                withdrawBtn.disabled = false;
                withdrawBtn.textContent = 'Withdraw Application';
                alert(err.message || 'Failed to withdraw application.');
            }
        });
    }

    detailModal.style.display = 'flex';
}

function closeDetailModal() {
    if (detailModal) detailModal.style.display = 'none';
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initApplicationsPage);
} else {
    initApplicationsPage();
}
