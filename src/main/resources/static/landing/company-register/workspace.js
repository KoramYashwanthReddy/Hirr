(function() {
    'use strict';

    let currentCaseId = null;

    document.addEventListener('DOMContentLoaded', () => {
        loadWorkspaceState();
    });

    async function loadWorkspaceState() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        try {
            const res = await fetch('/api/company-verification/workspace', {
                headers: { 'Authorization': 'Bearer ' + token, 'Accept': 'application/json' }
            });
            const data = await res.json();
            if (res.ok && data.success) {
                renderWorkspace(data.data);
            } else {
                console.error("Failed to load workspace state", data);
            }
        } catch (err) {
            console.error("Error loading workspace", err);
        }
    }

    function renderWorkspace(ws) {
        currentCaseId = ws.caseId;

        document.getElementById('ws-company-name').textContent = ws.companyName || 'Organization Workspace';
        document.getElementById('ws-case-num').textContent = `Case ID: ${ws.caseNumber || 'N/A'}`;
        document.getElementById('user-email-display').textContent = ws.ownerEmail || 'Owner Account';

        const statusPill = document.getElementById('ws-status-pill');
        statusPill.textContent = (ws.statusFormatted || ws.status || 'UNDER REVIEW').toUpperCase();
        statusPill.className = `status-pill ${(ws.status || 'under_review').toLowerCase()}`;

        const progress = ws.progressPercentage || 35;
        document.getElementById('ws-progress-text').textContent = `${progress}%`;
        document.getElementById('ws-progress-bar').style.width = `${progress}%`;

        // Render Alert Banner if change requests active
        const alertBanner = document.getElementById('ws-alert-banner');
        if (ws.activeChangeRequests && ws.activeChangeRequests.length > 0) {
            alertBanner.style.display = 'flex';
            const req = ws.activeChangeRequests[0];
            document.getElementById('ws-alert-desc').textContent = `Action Required (${req.targetStage || 'COMPLIANCE'}): ${req.reason}`;
        } else {
            alertBanner.style.display = 'none';
        }

        // Render Stepper Grid
        if (ws.stages && ws.stages.length > 0) {
            const stepperEl = document.getElementById('stepper-grid');
            stepperEl.innerHTML = ws.stages.map((st, idx) => {
                const statusClass = (st.status || 'LOCKED').toLowerCase();
                const isApproved = st.status === 'APPROVED';
                return `
                    <div class="step-card ${statusClass}">
                        <div class="step-num">${isApproved ? '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><polyline points="20 6 9 17 4 12"/></svg>' : idx + 1}</div>
                        <div class="step-title">${idx + 1}. ${formatStageName(st.stageType)}</div>
                        <div class="step-status">${formatStatus(st.status)}</div>
                    </div>
                `;
            }).join('');
        }

        // Render Documents List with Version Numbers
        const docsEl = document.getElementById('docs-list');
        if (ws.documents && ws.documents.length > 0) {
            docsEl.innerHTML = ws.documents.map(doc => `
                <div class="doc-item">
                    <div class="doc-info">
                        <div class="doc-icon">PDF</div>
                        <div>
                            <div class="doc-name">${escapeHtml(doc.originalFileName)} <span style="background:rgba(37,99,235,0.2); color:#60A5FA; font-size:0.75rem; padding:1px 6px; border-radius:4px; margin-left:6px;">v${doc.versionNumber || 1}</span></div>
                            <div class="doc-meta">${doc.fileSizeFormatted || ''} • Uploaded ${new Date(doc.uploadedAt).toLocaleDateString()}</div>
                        </div>
                    </div>
                    <div>
                        <a href="${doc.downloadUrl}" target="_blank" class="btn-secondary" style="font-size:0.75rem; text-decoration:none; padding:4px 10px;">Download</a>
                    </div>
                </div>
            `).join('');
        } else {
            docsEl.innerHTML = '<div style="color:#64748B; font-size:0.875rem; padding:1rem 0;">No verification documents uploaded yet.</div>';
        }

        // Render Timeline
        const timelineEl = document.getElementById('timeline-list');
        if (ws.timeline && ws.timeline.length > 0) {
            timelineEl.innerHTML = ws.timeline.map(ev => `
                <li class="timeline-item">
                    <div class="timeline-dot"></div>
                    <div class="timeline-time">${new Date(ev.createdAt).toLocaleString()}</div>
                    <div class="timeline-action">${escapeHtml(ev.action)} (${escapeHtml(ev.stage || 'GLOBAL')})</div>
                    <div class="timeline-detail">${escapeHtml(ev.details || '')} — <span style="color:#64748B;">by ${escapeHtml(ev.actorEmail)}</span></div>
                </li>
            `).join('');
        }
    }

    window.handleDocUpload = async function(input) {
        if (!input.files || input.files.length === 0 || !currentCaseId) return;
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const file = input.files[0];

        const formData = new FormData();
        formData.append('caseId', currentCaseId);
        formData.append('documentType', 'BUSINESS_LICENSE');
        formData.append('file', file);

        try {
            const res = await fetch('/api/company-verification/documents', {
                method: 'POST',
                headers: { 'Authorization': 'Bearer ' + token },
                body: formData
            });
            const data = await res.json();
            if (res.ok && data.success) {
                alert('Document uploaded successfully!');
                loadWorkspaceState();
            } else {
                alert('Upload failed: ' + (data.message || 'Error'));
            }
        } catch (err) {
            alert('Document upload failed: ' + err.message);
        }
    };

    window.openResubmitModal = function() {
        document.getElementById('resubmit-modal').style.display = 'flex';
    };

    window.closeResubmitModal = function() {
        document.getElementById('resubmit-modal').style.display = 'none';
    };

    window.submitResubmission = async function() {
        const notes = document.getElementById('resubmit-notes').value;
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');

        try {
            const res = await fetch('/api/company-verification/resubmit', {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    'Authorization': 'Bearer ' + token
                },
                body: JSON.stringify({ notes: notes })
            });
            const data = await res.json();
            if (res.ok && data.success) {
                alert('Resubmitted successfully! Your updates are now under review.');
                closeResubmitModal();
                loadWorkspaceState();
            } else {
                alert('Resubmission failed: ' + (data.message || 'Error'));
            }
        } catch (err) {
            alert('Resubmission failed: ' + err.message);
        }
    };

    function formatStageName(name) {
        if (!name) return '';
        return name.replace(/_/g, ' ').toLowerCase().replace(/\b\w/g, l => l.toUpperCase());
    }

    function formatStatus(status) {
        if (!status) return 'Pending';
        return status.replace(/_/g, ' ').toLowerCase().replace(/\b\w/g, l => l.toUpperCase());
    }

    function escapeHtml(str) {
        if (!str) return '';
        return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
    }
})();
