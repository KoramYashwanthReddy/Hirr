document.addEventListener('DOMContentLoaded', () => {
    const token = localStorage.getItem('token');
    if (!token) {
        window.location.href = '/auth/login/';
        return;
    }

    const companyName = document.getElementById('companyName');
    const caseBadge = document.getElementById('caseBadge');
    const caseStatusPill = document.getElementById('caseStatusPill');
    const actionRequiredBox = document.getElementById('actionRequiredBox');
    const alertTitle = document.getElementById('alertTitle');
    const alertMessage = document.getElementById('alertMessage');
    const activeWorkspaceBanner = document.getElementById('activeWorkspaceBanner');
    const userEmail = document.getElementById('userEmail');
    const docList = document.getElementById('docList');
    const timelineList = document.getElementById('timelineList');
    const docTypeSelect = document.getElementById('docTypeSelect');
    const fileInput = document.getElementById('fileInput');
    const btnBrowseFile = document.getElementById('btnBrowseFile');
    const btnLogout = document.getElementById('btnLogout');

    let currentCaseId = null;

    btnLogout.addEventListener('click', () => {
        localStorage.removeItem('token');
        window.location.href = '/auth/login/';
    });

    btnBrowseFile.addEventListener('click', () => fileInput.click());

    fileInput.addEventListener('change', async () => {
        if (!fileInput.files.length || !currentCaseId) return;
        const file = fileInput.files[0];
        const docType = docTypeSelect.value;

        const formData = new FormData();
        formData.append('caseId', currentCaseId);
        formData.append('documentType', docType);
        formData.append('file', file);

        try {
            btnBrowseFile.disabled = true;
            btnBrowseFile.innerText = 'Uploading...';

            const res = await fetch('/api/company-verification/documents', {
                method: 'POST',
                headers: { 'Authorization': 'Bearer ' + token },
                body: formData
            });

            const data = await res.json();
            if (res.ok && data.success) {
                alert('Document uploaded successfully!');
                fileInput.value = '';
                await fetchVerificationStatus();
            } else {
                alert('Upload failed: ' + (data.message || 'Error uploading file'));
            }
        } catch (e) {
            console.error('Upload error:', e);
            alert('Network error while uploading document.');
        } finally {
            btnBrowseFile.disabled = false;
            btnBrowseFile.innerText = 'Upload Document';
        }
    });

    async function fetchVerificationStatus() {
        try {
            const res = await fetch('/api/company-verification/status', {
                headers: { 'Authorization': 'Bearer ' + token }
            });

            if (res.status === 401 || res.status === 403) {
                window.location.href = '/auth/login/';
                return;
            }

            const data = await res.json();
            if (res.ok && data.success && data.data) {
                renderCaseDetails(data.data);
            }
        } catch (e) {
            console.error('Failed to load verification status:', e);
        }
    }

    function renderCaseDetails(c) {
        currentCaseId = c.id;
        companyName.innerText = c.companyName || 'Company';
        caseBadge.innerText = c.caseNumber || 'N/A';
        userEmail.innerText = c.ownerEmail || '';

        caseStatusPill.innerText = (c.status || '').replace(/_/g, ' ');
        caseStatusPill.className = 'status-pill ' + (c.status || '');

        // Check if Approved / Active
        if (c.status === 'APPROVED' || c.status === 'ACTIVE') {
            activeWorkspaceBanner.style.display = 'block';
        } else {
            activeWorkspaceBanner.style.display = 'none';
        }

        // Action required alert
        if (c.status === 'CHANGES_REQUESTED' || c.status === 'DOCUMENTS_REQUIRED') {
            actionRequiredBox.style.display = 'flex';
            alertTitle.innerText = c.status === 'CHANGES_REQUESTED' ? 'Action Required: Update Details' : 'Documents Required';
            alertMessage.innerText = c.notes || c.rejectionReason || 'Please review and update the required verification items.';
        } else {
            actionRequiredBox.style.display = 'none';
        }

        // Render Stages
        if (c.stages) {
            c.stages.forEach(s => {
                const item = document.getElementById('stg-' + s.stageType);
                if (item) {
                    if (s.status === 'APPROVED') {
                        item.className = 'stage-item completed';
                        item.querySelector('.stage-icon').innerText = '✓';
                    } else if (s.status === 'UNDER_REVIEW' || s.status === 'IN_PROGRESS' || s.status === 'RESUBMITTED') {
                        item.className = 'stage-item active';
                    } else {
                        item.className = 'stage-item';
                    }
                }
            });
        }

        // Render Documents
        if (c.documents && c.documents.length > 0) {
            docList.innerHTML = c.documents.map(d => `
                <div class="doc-item">
                    <div class="doc-info">
                        <span class="doc-title">${escapeHtml(d.originalFileName)}</span>
                        <span class="doc-meta">${escapeHtml(d.documentType)} &bull; ${d.fileSizeFormatted || ''}</span>
                    </div>
                    <div style="display:flex;align-items:center;gap:8px;">
                        <span class="doc-status ${d.status}">${d.status}</span>
                        <a href="${d.downloadUrl}?token=${token}" target="_blank" style="font-size:12px;color:#2563eb;text-decoration:none;">Download</a>
                    </div>
                </div>
            `).join('');
        } else {
            docList.innerHTML = '<div class="empty-text">No verification documents uploaded yet.</div>';
        }

        // Render Timeline
        if (c.auditEvents && c.auditEvents.length > 0) {
            timelineList.innerHTML = c.auditEvents.map(e => `
                <div class="tl-item">
                    <div class="tl-dot"></div>
                    <div class="tl-content">
                        <span class="tl-title">${escapeHtml(e.action.replace(/_/g, ' '))}</span>
                        <span class="tl-details">${escapeHtml(e.details || '')}</span>
                        <span class="tl-time">${new Date(e.createdAt).toLocaleString()}</span>
                    </div>
                </div>
            `).join('');
        } else {
            timelineList.innerHTML = '<div class="empty-text">No timeline records yet.</div>';
        }
    }

    function escapeHtml(str) {
        if (!str) return '';
        return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
    }

    fetchVerificationStatus();
});
