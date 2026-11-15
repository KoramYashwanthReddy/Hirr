/**
 * Controller script for Module 105 Security Operations Workspace
 */
document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    loadCatalog();
    loadIncidents();
    loadCampaigns();
    loadEvidence();
    initEventListeners();
});

function initTabs() {
    const tabs = document.querySelectorAll('.tab-btn');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            document.querySelectorAll('.tab-content').forEach(c => c.classList.remove('active'));

            tab.classList.add('active');
            const targetId = tab.getAttribute('data-tab');
            const targetEl = document.getElementById(targetId);
            if (targetEl) targetEl.classList.add('active');

            if (targetId === 'incidents') loadIncidents();
            if (targetId === 'reviews') loadCampaigns();
            if (targetId === 'evidence') loadEvidence();
        });
    });
}

// =========================================================================
// Incidents Tab
// =========================================================================

async function loadIncidents() {
    try {
        const status = document.getElementById('filter-incident-status').value;
        const severity = document.getElementById('filter-incident-severity').value;
        const params = {};
        if (status) params.status = status;
        if (severity) params.severity = severity;

        const list = await SecurityOperationsApi.searchIncidents(params).catch(() => []);
        const tbody = document.getElementById('incidents-tbody');
        tbody.innerHTML = '';

        let openCount = 0;
        let critCount = 0;
        let resolvedCount = 0;

        if (list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="9" style="text-align:center; color:var(--text-muted);">No security incidents matching filter</td></tr>';
        } else {
            list.forEach(inc => {
                if (!['RESOLVED', 'CLOSED', 'FALSE_POSITIVE'].includes(inc.status)) openCount++;
                if (['CRITICAL', 'HIGH'].includes(inc.severity) && !['CLOSED', 'FALSE_POSITIVE'].includes(inc.status)) critCount++;
                if (['RESOLVED', 'CLOSED'].includes(inc.status)) resolvedCount++;

                const tr = document.createElement('tr');
                const sevBadge = inc.severity === 'CRITICAL' ? 'badge-red' : (inc.severity === 'HIGH' ? 'badge-yellow' : 'badge-blue');
                const statusBadge = ['RESOLVED', 'CLOSED'].includes(inc.status) ? 'badge-green' : (inc.status === 'FALSE_POSITIVE' ? 'badge-purple' : 'badge-red');

                tr.innerHTML = `
                    <td class="mono"><strong>${escapeHtml(inc.incidentReference)}</strong></td>
                    <td>${escapeHtml(inc.title)}</td>
                    <td><span class="badge badge-purple">${escapeHtml(inc.category)}</span></td>
                    <td><span class="badge ${sevBadge}">${escapeHtml(inc.severity)}</span></td>
                    <td><span class="badge ${statusBadge}">${escapeHtml(inc.status)}</span></td>
                    <td>${escapeHtml(inc.detectionSource)}</td>
                    <td>${escapeHtml(inc.reportedBy)}</td>
                    <td>${formatDate(inc.createdAt)}</td>
                    <td>
                        <button class="btn btn-secondary" style="padding:4px 8px; font-size:11px;"
                                onclick="openTransitionModal('${escapeHtml(inc.incidentReference)}', '${escapeHtml(inc.status)}')">Update</button>
                    </td>
                `;
                tbody.appendChild(tr);
            });
        }

        document.getElementById('stat-open-incidents').textContent = openCount;
        document.getElementById('stat-critical-incidents').textContent = critCount;
        document.getElementById('stat-resolved-incidents').textContent = resolvedCount;

    } catch (err) {
        console.error('Error loading incidents:', err);
    }
}

// =========================================================================
// Access Review Campaigns Tab
// =========================================================================

async function loadCampaigns() {
    try {
        const list = await SecurityOperationsApi.listCampaigns().catch(() => []);
        const tbody = document.getElementById('campaigns-tbody');
        tbody.innerHTML = '';

        if (list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="9" style="text-align:center; color:var(--text-muted);">No access review campaigns available</td></tr>';
            return;
        }

        list.forEach(c => {
            const tr = document.createElement('tr');
            const statusBadge = c.status === 'COMPLETED' ? 'badge-green' : 'badge-blue';
            tr.innerHTML = `
                <td class="mono"><strong>${escapeHtml(c.campaignId)}</strong></td>
                <td>${escapeHtml(c.name)}</td>
                <td><span class="badge badge-purple">${escapeHtml(c.scopeType)}</span></td>
                <td><span class="badge ${statusBadge}">${escapeHtml(c.status)}</span></td>
                <td>${c.totalItems}</td>
                <td>${c.reviewedItems}</td>
                <td>${c.revokedItems}</td>
                <td>${formatDate(c.dueDate)}</td>
                <td>
                    <button class="btn btn-primary" style="padding:4px 8px; font-size:11px;"
                            onclick="viewCampaignItems('${escapeHtml(c.campaignId)}', '${escapeHtml(c.name)}')">View Items</button>
                </td>
            `;
            tbody.appendChild(tr);
        });

    } catch (err) {
        console.error('Error loading campaigns:', err);
    }
}

window.viewCampaignItems = async function(campaignId, campaignName) {
    try {
        const items = await SecurityOperationsApi.listCampaignItems(campaignId);
        document.getElementById('selected-campaign-title').textContent = `${campaignName} (${campaignId})`;
        const card = document.getElementById('campaign-items-card');
        card.style.display = 'block';

        const tbody = document.getElementById('campaign-items-tbody');
        tbody.innerHTML = '';

        if (items.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; color:var(--text-muted);">No items in this campaign</td></tr>';
            return;
        }

        items.forEach(it => {
            const tr = document.createElement('tr');
            const decBadge = it.decision === 'APPROVE' ? 'badge-green' : (it.decision === 'REVOKE' ? 'badge-red' : (it.decision === 'MODIFY' ? 'badge-yellow' : 'badge-blue'));
            const isPending = it.decision === 'PENDING';

            tr.innerHTML = `
                <td class="mono">${escapeHtml(it.itemId)}</td>
                <td><strong>${escapeHtml(it.subjectDisplayName)}</strong><br><span class="mono" style="font-size:11px; color:var(--text-muted);">${escapeHtml(it.subjectIdentifier)}</span></td>
                <td><span class="badge badge-purple">${escapeHtml(it.assignedRole)}</span></td>
                <td class="mono" style="font-size:11px;">${escapeHtml(it.effectivePermissions || '-')}</td>
                <td><span class="badge ${decBadge}">${escapeHtml(it.decision)}</span></td>
                <td>${escapeHtml(it.remediationStatus)}</td>
                <td>${escapeHtml(it.assignedReviewer)}</td>
                <td>
                    <button class="btn btn-secondary" style="padding:4px 8px; font-size:11px;"
                            onclick="openDecisionModal('${escapeHtml(it.itemId)}', '${escapeHtml(it.subjectDisplayName)}')">Decide</button>
                </td>
            `;
            tbody.appendChild(tr);
        });

        card.scrollIntoView({ behavior: 'smooth' });

    } catch (err) {
        alert('Failed to load campaign items: ' + err.message);
    }
};

// =========================================================================
// Compliance Evidence Tab
// =========================================================================

async function loadEvidence() {
    try {
        const list = await SecurityOperationsApi.listEvidence().catch(() => []);
        const tbody = document.getElementById('evidence-tbody');
        tbody.innerHTML = '';

        if (list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="9" style="text-align:center; color:var(--text-muted);">No compliance evidence registered</td></tr>';
            return;
        }

        list.forEach(ev => {
            const tr = document.createElement('tr');
            const statusBadge = ev.verificationStatus === 'VERIFIED' ? 'badge-green' : (ev.verificationStatus === 'REJECTED' ? 'badge-red' : 'badge-yellow');
            tr.innerHTML = `
                <td class="mono"><strong>${escapeHtml(ev.evidenceId)}</strong></td>
                <td>${escapeHtml(ev.title)}</td>
                <td><span class="badge badge-blue mono">${escapeHtml(ev.controlId)}</span></td>
                <td>${escapeHtml(ev.category)}</td>
                <td>${escapeHtml(ev.sourceType)}</td>
                <td class="mono">${escapeHtml(ev.sha256Checksum ? ev.sha256Checksum.substring(0, 10) + '...' : '-')}</td>
                <td><span class="badge ${statusBadge}">${escapeHtml(ev.verificationStatus)}</span></td>
                <td>${escapeHtml(ev.collectedBy)}</td>
                <td>
                    <div style="display:flex; gap:6px;">
                        <button class="btn btn-secondary" style="padding:4px 8px; font-size:11px;"
                                onclick="handleVerifyEvidence('${escapeHtml(ev.evidenceId)}')">Verify</button>
                    </div>
                </td>
            `;
            tbody.appendChild(tr);
        });

    } catch (err) {
        console.error('Error loading evidence:', err);
    }
}

window.handleVerifyEvidence = async function(evidenceId) {
    try {
        const res = await SecurityOperationsApi.verifyEvidenceIntegrity(evidenceId);
        alert(`Integrity Check for ${res.evidenceId}: ${res.verificationStatus}\nChecksum: ${res.storedChecksum.substring(0, 16)}...\nResult: ${res.message}`);
        loadEvidence();
    } catch (err) {
        alert('Evidence verification failed: ' + err.message);
    }
};

// =========================================================================
// Catalog Tab
// =========================================================================

async function loadCatalog() {
    try {
        const catalog = await SecurityOperationsApi.getCatalog().catch(() => null);
        if (!catalog) return;

        const domainsContainer = document.getElementById('catalog-domains-container');
        domainsContainer.innerHTML = '';
        (catalog.domains || []).forEach(d => {
            const card = document.createElement('div');
            card.className = 'stat-card';
            card.innerHTML = `
                <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:8px;">
                    <span style="font-weight:700; color:var(--text-primary);">${escapeHtml(d.name)}</span>
                    <span class="badge badge-blue mono">${escapeHtml(d.code)}</span>
                </div>
                <p style="font-size:12px; color:var(--text-secondary); line-height:1.4;">${escapeHtml(d.description)}</p>
            `;
            domainsContainer.appendChild(card);
        });

        const controlsTbody = document.getElementById('catalog-controls-tbody');
        controlsTbody.innerHTML = '';
        (catalog.complianceControls || []).forEach(ctrl => {
            const tr = document.createElement('tr');
            tr.innerHTML = `
                <td class="mono"><strong>${escapeHtml(ctrl.controlId)}</strong></td>
                <td>${escapeHtml(ctrl.title)}</td>
                <td><span class="badge badge-purple">${escapeHtml(ctrl.category)}</span></td>
                <td><span class="badge badge-green">${escapeHtml(ctrl.frequency)}</span></td>
            `;
            controlsTbody.appendChild(tr);
        });

        const invariantsList = document.getElementById('catalog-invariants-list');
        invariantsList.innerHTML = '';
        (catalog.securityInvariants || []).forEach(inv => {
            const li = document.createElement('li');
            li.textContent = inv;
            invariantsList.appendChild(li);
        });

    } catch (err) {
        console.error('Error loading catalog:', err);
    }
}

// =========================================================================
// Modals & Event Listeners
// =========================================================================

function initEventListeners() {
    // Incident filters
    document.getElementById('filter-incident-status').addEventListener('change', loadIncidents);
    document.getElementById('filter-incident-severity').addEventListener('change', loadIncidents);

    // Create Incident Modal
    const incModal = document.getElementById('modal-create-incident');
    document.getElementById('btn-open-create-incident').addEventListener('click', () => { incModal.style.display = 'flex'; });
    document.getElementById('btn-close-incident-modal').addEventListener('click', () => { incModal.style.display = 'none'; });
    document.getElementById('btn-cancel-incident').addEventListener('click', () => { incModal.style.display = 'none'; });

    document.getElementById('form-create-incident').addEventListener('submit', async (e) => {
        e.preventDefault();
        const payload = {
            title: document.getElementById('inc-title').value.trim(),
            category: document.getElementById('inc-category').value,
            severity: document.getElementById('inc-severity').value,
            priority: document.getElementById('inc-priority').value,
            affectedSystems: document.getElementById('inc-affected').value.trim(),
            description: document.getElementById('inc-desc').value.trim()
        };

        try {
            await SecurityOperationsApi.createIncident(payload);
            incModal.style.display = 'none';
            alert('Security incident filed successfully!');
            loadIncidents();
        } catch (err) {
            alert('Failed to report incident: ' + err.message);
        }
    });

    // Transition Status Modal
    const transModal = document.getElementById('modal-transition-status');
    const targetStatusSelect = document.getElementById('trans-target-status');
    targetStatusSelect.addEventListener('change', () => {
        const val = targetStatusSelect.value;
        document.getElementById('group-trans-resolution').style.display = (val === 'CLOSED') ? 'block' : 'none';
    });

    document.getElementById('btn-close-transition-modal').addEventListener('click', () => { transModal.style.display = 'none'; });
    document.getElementById('btn-cancel-transition').addEventListener('click', () => { transModal.style.display = 'none'; });

    document.getElementById('form-transition-status').addEventListener('submit', async (e) => {
        e.preventDefault();
        const ref = document.getElementById('trans-incident-ref').value;
        const targetStatus = document.getElementById('trans-target-status').value;
        const reason = document.getElementById('trans-reason').value.trim();
        const resolutionSummary = document.getElementById('trans-resolution').value.trim();

        try {
            await SecurityOperationsApi.transitionIncidentStatus(ref, {
                targetStatus,
                reason,
                resolutionSummary
            });
            transModal.style.display = 'none';
            alert(`Incident ${ref} transitioned to ${targetStatus}!`);
            loadIncidents();
        } catch (err) {
            alert('Transition failed: ' + err.message);
        }
    });

    // Decision Modal
    const decModal = document.getElementById('modal-review-decision');
    document.getElementById('btn-close-decision-modal').addEventListener('click', () => { decModal.style.display = 'none'; });
    document.getElementById('btn-cancel-decision').addEventListener('click', () => { decModal.style.display = 'none'; });

    document.getElementById('form-review-decision').addEventListener('submit', async (e) => {
        e.preventDefault();
        const itemId = document.getElementById('dec-item-id').value;
        const decision = document.getElementById('dec-decision').value;
        const rationale = document.getElementById('dec-rationale').value.trim();

        try {
            await SecurityOperationsApi.submitReviewDecision(itemId, { decision, rationale });
            decModal.style.display = 'none';
            alert('Access review decision submitted successfully!');
            loadCampaigns();
            document.getElementById('campaign-items-card').style.display = 'none';
        } catch (err) {
            alert('Decision rejected: ' + err.message);
        }
    });

    // Create Campaign Modal
    const campModal = document.getElementById('modal-create-campaign');
    document.getElementById('btn-open-create-campaign').addEventListener('click', () => {
        const d = new Date();
        d.setDate(d.getDate() + 30);
        document.getElementById('camp-due').value = d.toISOString().split('T')[0];
        campModal.style.display = 'flex';
    });
    document.getElementById('btn-close-campaign-modal').addEventListener('click', () => { campModal.style.display = 'none'; });
    document.getElementById('btn-cancel-campaign').addEventListener('click', () => { campModal.style.display = 'none'; });

    document.getElementById('form-create-campaign').addEventListener('submit', async (e) => {
        e.preventDefault();
        const name = document.getElementById('camp-name').value.trim();
        const scopeType = document.getElementById('camp-scope').value;
        const dueDate = new Date(document.getElementById('camp-due').value).toISOString();

        try {
            await SecurityOperationsApi.createCampaign({ name, scopeType, dueDate });
            campModal.style.display = 'none';
            alert('Access review campaign initiated!');
            loadCampaigns();
        } catch (err) {
            alert('Failed to launch campaign: ' + err.message);
        }
    });

    // Register Evidence Modal
    const evdModal = document.getElementById('modal-register-evidence');
    document.getElementById('btn-open-register-evidence').addEventListener('click', () => { evdModal.style.display = 'flex'; });
    document.getElementById('btn-close-evidence-modal').addEventListener('click', () => { evdModal.style.display = 'none'; });
    document.getElementById('btn-cancel-evidence').addEventListener('click', () => { evdModal.style.display = 'none'; });

    document.getElementById('form-register-evidence').addEventListener('submit', async (e) => {
        e.preventDefault();
        const title = document.getElementById('evd-title').value.trim();
        const controlId = document.getElementById('evd-control').value;
        const category = document.getElementById('evd-category').value;
        const rawContentForChecksum = document.getElementById('evd-content').value.trim();

        try {
            await SecurityOperationsApi.registerEvidence({
                title, controlId, category, sourceType: 'CONFIG_AUDIT', rawContentForChecksum
            });
            evdModal.style.display = 'none';
            alert('Compliance evidence registered and hashed!');
            loadEvidence();
        } catch (err) {
            alert('Failed to register evidence: ' + err.message);
        }
    });

    // Close items drawer
    document.getElementById('btn-close-campaign-items').addEventListener('click', () => {
        document.getElementById('campaign-items-card').style.display = 'none';
    });

    document.getElementById('btn-trigger-refresh-campaigns').addEventListener('click', loadCampaigns);

    // Export CSV
    document.getElementById('btn-export-evidence').addEventListener('click', () => {
        window.location.href = SecurityOperationsApi.getExportUrl();
    });
}

window.openTransitionModal = function(reference, currentStatus) {
    document.getElementById('trans-incident-ref').value = reference;
    document.getElementById('modal-transition-status').style.display = 'flex';
};

window.openDecisionModal = function(itemId, subjectName) {
    document.getElementById('dec-item-id').value = itemId;
    document.getElementById('dec-subject').value = subjectName;
    document.getElementById('modal-review-decision').style.display = 'flex';
};

function formatDate(isoStr) {
    if (!isoStr) return '-';
    try {
        const d = new Date(isoStr);
        return d.toLocaleDateString() + ' ' + d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    } catch (e) {
        return isoStr;
    }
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

