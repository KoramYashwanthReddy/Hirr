(function() {
    'use strict';

    let activeCaseId = null;

    document.addEventListener('DOMContentLoaded', () => {
        loadCases();
    });

    window.loadCases = async function() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const statusFilter = document.getElementById('filter-status').value;
        const tbody = document.getElementById('cases-table-body');
        tbody.innerHTML = '<tr><td colspan="8" class="sa-empty-text">Loading verification cases...</td></tr>';

        try {
            let url = '/api/admin/verifications?page=0&size=20';
            if (statusFilter) url += '&status=' + statusFilter;

            const res = await fetch(url, {
                headers: { 'Authorization': 'Bearer ' + token, 'Accept': 'application/json' }
            });
            const data = await res.json();
            if (res.ok && data.success && data.data && data.data.content) {
                renderCasesTable(data.data.content);
            } else {
                tbody.innerHTML = '<tr><td colspan="8" class="sa-empty-text">No verification cases found.</td></tr>';
            }
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="8" class="sa-empty-text">Error loading cases: ${err.message}</td></tr>`;
        }
    };

    function renderCasesTable(cases) {
        const tbody = document.getElementById('cases-table-body');
        if (!cases || cases.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" class="sa-empty-text">No verification cases found.</td></tr>';
            return;
        }

        tbody.innerHTML = cases.map(c => `
            <tr>
                <td style="font-family:monospace; font-weight:700;">${escapeHtml(c.caseNumber)}</td>
                <td>
                    <div style="font-weight:700;">${escapeHtml(c.companyName)}</div>
                    <div style="font-size:0.75rem; color:#94A3B8;">${escapeHtml(c.domain || '')}</div>
                </td>
                <td>
                    <div>${escapeHtml(c.ownerName || 'N/A')}</div>
                    <div style="font-size:0.75rem; color:#94A3B8;">${escapeHtml(c.ownerEmail || '')}</div>
                </td>
                <td><span style="font-weight:600;">${formatStage(c.currentStage)}</span></td>
                <td><span style="font-weight:700; color:${c.priority === 'HIGH' || c.priority === 'ESCALATED' ? '#EF4444' : '#F59E0B'}">${escapeHtml(c.priority)}</span></td>
                <td style="font-size:0.8rem; color:#94A3B8;">${new Date(c.submittedAt).toLocaleDateString()}</td>
                <td><span class="badge-status ${(c.status || 'under_review').toLowerCase()}">${escapeHtml(c.status)}</span></td>
                <td>
                    <button class="btn-action btn-approve" onclick="openCaseDetails(${c.id})">Review & Manage</button>
                </td>
            </tr>
        `).join('');
    }

    window.openCaseDetails = async function(caseId) {
        activeCaseId = caseId;
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const modal = document.getElementById('detail-modal');
        const body = document.getElementById('modal-body-content');
        modal.style.display = 'flex';
        body.innerHTML = 'Loading verification details...';

        try {
            const res = await fetch('/api/admin/verifications/' + caseId, {
                headers: { 'Authorization': 'Bearer ' + token }
            });
            const data = await res.json();
            if (res.ok && data.success) {
                renderCaseDetailsModal(data.data);
            } else {
                body.innerHTML = 'Failed to load case details.';
            }
        } catch (err) {
            body.innerHTML = 'Error loading details: ' + err.message;
        }
    };

    function renderCaseDetailsModal(c) {
        document.getElementById('modal-company-title').textContent = `${c.companyName} (${c.caseNumber})`;
        const body = document.getElementById('modal-body-content');

        const stagesHtml = (c.stages || []).map(st => `
            <div style="background:#1E293B; border:1px solid #334155; border-radius:8px; padding:12px; margin-bottom:8px; display:flex; justify-content:space-between; align-items:center;">
                <div>
                    <strong style="color:#F1F5F9;">${st.sequence}. ${formatStage(st.stageType)}</strong>
                    <div style="font-size:0.75rem; color:#94A3B8;">Status: ${st.status} ${st.reviewNotes ? '— ' + st.reviewNotes : ''}</div>
                </div>
                <div>
                    ${st.status !== 'APPROVED' ? `<button class="btn-action btn-approve" onclick="approveStage(${c.id}, '${st.stageType}')">Approve Stage</button>` : '<span style="color:#10B981; font-weight:700;">✓ Approved</span>'}
                </div>
            </div>
        `).join('');

        const docsHtml = (c.documents || []).map(doc => `
            <div style="background:#1E293B; border:1px solid #334155; border-radius:8px; padding:10px; margin-bottom:8px; display:flex; justify-content:space-between; align-items:center;">
                <div>
                    <strong style="color:#F1F5F9;">${escapeHtml(doc.originalFileName)}</strong>
                    <span style="background:rgba(37,99,235,0.2); color:#60A5FA; font-size:0.75rem; padding:2px 6px; border-radius:4px; margin-left:6px;">v${doc.versionNumber || 1}</span>
                    <div style="font-size:0.75rem; color:#94A3B8;">${doc.documentType} • ${doc.fileSizeFormatted} • Checksum: ${doc.checksum ? doc.checksum.substring(0, 10) + '...' : 'N/A'}</div>
                </div>
                <div>
                    <a href="${doc.downloadUrl}" target="_blank" class="sa-btn-secondary" style="font-size:0.75rem; padding:4px 10px; text-decoration:none;">Download File</a>
                </div>
            </div>
        `).join('');

        body.innerHTML = `
            <div style="display:grid; grid-template-columns: 1fr 1fr; gap:1.5rem; margin-bottom:1.5rem;">
                <div>
                    <h4 style="color:#94A3B8; margin-bottom:8px;">Company Summary</h4>
                    <div><strong>Legal Name:</strong> ${escapeHtml(c.legalName || c.companyName)}</div>
                    <div><strong>Website:</strong> <a href="${escapeHtml(c.website || '#')}" target="_blank" style="color:#60A5FA;">${escapeHtml(c.website || 'N/A')}</a></div>
                    <div><strong>Country:</strong> ${escapeHtml(c.country || 'N/A')}</div>
                    <div><strong>Priority:</strong> ${escapeHtml(c.priority)}</div>
                </div>
                <div>
                    <h4 style="color:#94A3B8; margin-bottom:8px;">Owner Account</h4>
                    <div><strong>Name:</strong> ${escapeHtml(c.ownerName)}</div>
                    <div><strong>Email:</strong> ${escapeHtml(c.ownerEmail)}</div>
                    <div><strong>Phone:</strong> ${escapeHtml(c.ownerPhone || 'N/A')}</div>
                </div>
            </div>

            <div style="display:flex; gap:10px; margin-bottom:1.5rem;">
                <button class="btn-action btn-request-changes" onclick="openRequestChangesModal()">Request Changes / Fixes</button>
                <button class="btn-action btn-reject" onclick="rejectCase(${c.id})">Reject Registration Case</button>
                <button class="sa-btn-secondary" onclick="escalateCase(${c.id})">Escalate Case</button>
            </div>

            <h4 style="color:#94A3B8; margin-bottom:8px;">Verification Stages</h4>
            ${stagesHtml}

            <h4 style="color:#94A3B8; margin-top:1.5rem; margin-bottom:8px;">Submitted Verification Documents (Versioned)</h4>
            ${docsHtml || '<div style="color:#64748B; font-size:0.85rem;">No documents uploaded.</div>'}
        `;
    }

    window.closeDetailModal = function() {
        document.getElementById('detail-modal').style.display = 'none';
    };

    window.approveStage = async function(caseId, stageType) {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        try {
            const res = await fetch(`/api/admin/verifications/${caseId}/stages/${stageType}/approve`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json', 'Authorization': 'Bearer ' + token },
                body: JSON.stringify({ notes: 'Approved by Super Admin' })
            });
            const data = await res.json();
            if (res.ok && data.success) {
                alert(`Stage ${stageType} approved!`);
                openCaseDetails(caseId);
                loadCases();
            } else {
                alert('Failed to approve stage: ' + (data.message || 'Error'));
            }
        } catch (err) {
            alert('Approval error: ' + err.message);
        }
    };

    window.openRequestChangesModal = function() {
        document.getElementById('request-changes-modal').style.display = 'flex';
    };

    window.closeRequestChangesModal = function() {
        document.getElementById('request-changes-modal').style.display = 'none';
    };

    window.submitRequestChanges = async function() {
        if (!activeCaseId) return;
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const stage = document.getElementById('rc-stage').value;
        const category = document.getElementById('rc-category').value;
        const reason = document.getElementById('rc-reason').value;

        try {
            const res = await fetch(`/api/admin/verifications/${activeCaseId}/request-changes`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json', 'Authorization': 'Bearer ' + token },
                body: JSON.stringify({
                    stageType: stage,
                    category: category,
                    reason: reason,
                    notes: 'Requested fixes sent to owner'
                })
            });
            const data = await res.json();
            if (res.ok && data.success) {
                alert('Changes requested successfully!');
                closeRequestChangesModal();
                openCaseDetails(activeCaseId);
                loadCases();
            } else {
                alert('Failed to request changes: ' + (data.message || 'Error'));
            }
        } catch (err) {
            alert('Error sending change request: ' + err.message);
        }
    };

    window.rejectCase = async function(caseId) {
        const reason = prompt('Enter rejection reason:');
        if (!reason) return;
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');

        try {
            const res = await fetch(`/api/admin/verifications/${caseId}/reject`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json', 'Authorization': 'Bearer ' + token },
                body: JSON.stringify({ reason: reason })
            });
            const data = await res.json();
            if (res.ok && data.success) {
                alert('Case rejected.');
                closeDetailModal();
                loadCases();
            } else {
                alert('Failed to reject case: ' + data.message);
            }
        } catch (err) {
            alert('Rejection error: ' + err.message);
        }
    };

    window.escalateCase = async function(caseId) {
        const reason = prompt('Reason for case escalation:');
        if (!reason) return;
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');

        try {
            const res = await fetch(`/api/admin/verifications/${caseId}/escalate`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json', 'Authorization': 'Bearer ' + token },
                body: JSON.stringify({ reason: reason })
            });
            const data = await res.json();
            if (res.ok && data.success) {
                alert('Case escalated to URGENT priority.');
                openCaseDetails(caseId);
                loadCases();
            } else {
                alert('Escalation failed: ' + data.message);
            }
        } catch (err) {
            alert('Escalation error: ' + err.message);
        }
    };

    function formatStage(name) {
        if (!name) return '';
        return name.replace(/_/g, ' ').toLowerCase().replace(/\b\w/g, l => l.toUpperCase());
    }

    function escapeHtml(str) {
        if (!str) return '';
        return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
    }
})();
