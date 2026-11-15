/**
 * HirrApp Module 113: API & Event Contract Testing UI Controller
 */

import * as api from './contracts.api.js';

document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModals();
    initEventListeners();
    refreshAllData();
});

function initTabs() {
    const tabButtons = document.querySelectorAll('.tab-btn');
    tabButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            tabButtons.forEach(b => b.classList.remove('active'));
            document.querySelectorAll('.tab-content').forEach(c => c.classList.remove('active'));

            btn.classList.add('active');
            const targetId = btn.getAttribute('data-tab');
            const targetContent = document.getElementById(targetId);
            if (targetContent) {
                targetContent.classList.add('active');
            }
        });
    });
}

function initModals() {
    // Open modal buttons
    document.getElementById('btnOpenNewApi')?.addEventListener('click', () => openModal('modalNewApi'));
    document.getElementById('btnOpenNewEvent')?.addEventListener('click', () => openModal('modalNewEvent'));
    document.getElementById('btnOpenTriggerVerif')?.addEventListener('click', () => openModal('modalTriggerVerif'));
    document.getElementById('btnOpenAnalyzeDiff')?.addEventListener('click', () => {
        // Switch to diff analyzer tab
        const diffTabBtn = document.querySelector('[data-tab="diffToolTab"]');
        if (diffTabBtn) diffTabBtn.click();
    });

    // Close buttons
    document.querySelectorAll('[data-close]').forEach(btn => {
        btn.addEventListener('click', () => {
            const modalId = btn.getAttribute('data-close');
            closeModal(modalId);
        });
    });

    // Close on overlay click
    document.querySelectorAll('.modal-overlay').forEach(overlay => {
        overlay.addEventListener('click', (e) => {
            if (e.target === overlay) {
                overlay.classList.remove('open');
            }
        });
    });
}

function openModal(modalId) {
    const modal = document.getElementById(modalId);
    if (modal) modal.classList.add('open');
}

function closeModal(modalId) {
    const modal = document.getElementById(modalId);
    if (modal) modal.classList.remove('open');
}

function initEventListeners() {
    document.getElementById('btnRefresh')?.addEventListener('click', refreshAllData);

    // Register API contract
    document.getElementById('btnSubmitNewApi')?.addEventListener('click', async (e) => {
        e.preventDefault();
        try {
            const data = {
                contractId: document.getElementById('apiContractId').value.trim(),
                name: document.getElementById('apiName').value.trim(),
                apiPath: document.getElementById('apiPath').value.trim(),
                httpMethod: document.getElementById('apiHttpMethod').value,
                schemaDefinition: document.getElementById('apiSchemaDef').value.trim()
            };
            await api.createApiContract(data);
            closeModal('modalNewApi');
            refreshAllData();
            alert('API Contract registered successfully');
        } catch (err) {
            alert('Error registering API contract: ' + err.message);
        }
    });

    // Register Event contract
    document.getElementById('btnSubmitNewEvent')?.addEventListener('click', async (e) => {
        e.preventDefault();
        try {
            const data = {
                contractId: document.getElementById('evtContractId').value.trim(),
                eventCode: document.getElementById('evtEventCode').value.trim(),
                eventName: document.getElementById('evtName').value.trim(),
                eventType: document.getElementById('evtType').value.trim(),
                idempotencyKeyField: document.getElementById('evtIdempotencyField').value.trim(),
                schemaDefinition: document.getElementById('evtSchemaDef').value.trim()
            };
            await api.createEventContract(data);
            closeModal('modalNewEvent');
            refreshAllData();
            alert('Event Contract registered successfully');
        } catch (err) {
            alert('Error registering Event contract: ' + err.message);
        }
    });

    // Trigger verification
    document.getElementById('btnSubmitTriggerVerif')?.addEventListener('click', async (e) => {
        e.preventDefault();
        try {
            const data = {
                contractId: document.getElementById('verifContractId').value.trim(),
                contractType: document.getElementById('verifContractType').value,
                verificationType: document.getElementById('verifScope').value,
                triggeredBy: 'sre-console-user'
            };
            await api.triggerVerification(data);
            closeModal('modalTriggerVerif');
            refreshAllData();
            alert('Verification executed successfully');
        } catch (err) {
            alert('Error executing verification: ' + err.message);
        }
    });

    // Compatibility Diff tool execution
    document.getElementById('btnExecuteAnalysis')?.addEventListener('click', async () => {
        const baseSchema = document.getElementById('analyzerBaseSchema').value;
        const candidateSchema = document.getElementById('analyzerCandidateSchema').value;
        const resultsBox = document.getElementById('analyzerResultsBox');
        const pill = document.getElementById('analyzerStatusPill');
        const summary = document.getElementById('analyzerSummaryText');
        const diffDetails = document.getElementById('analyzerDiffDetails');

        try {
            const res = await api.analyzeCompatibility({
                baseSchema,
                candidateSchema,
                contractType: 'API'
            });

            resultsBox.style.display = 'block';
            pill.textContent = res.status;
            pill.className = 'pill';

            if (res.status === 'COMPATIBLE') {
                pill.classList.add('pill-compatible');
            } else if (res.status === 'BREAKING_CHANGE') {
                pill.classList.add('pill-breaking');
            } else if (res.status === 'REVIEW_REQUIRED') {
                pill.classList.add('pill-review');
            } else {
                pill.classList.add('pill-warning');
            }

            summary.textContent = res.summary;

            let details = `Base Schema SHA-256: ${res.baseHash}\nCandidate SHA-256:   ${res.candidateHash}\nCI/CD Promotion Gate: ${res.isAllowedInCiCd ? 'ALLOWED' : 'BLOCKED'}\n\n`;

            if (res.breakingChanges && res.breakingChanges.length > 0) {
                details += 'âš  BREAKING CHANGES (INV-CONTRACT-02 Violation):\n' + res.breakingChanges.map(b => ' - ' + b).join('\n') + '\n\n';
            }
            if (res.reviewRequiredNotes && res.reviewRequiredNotes.length > 0) {
                details += 'â„¹ REVIEW REQUIRED NOTES:\n' + res.reviewRequiredNotes.map(r => ' - ' + r).join('\n') + '\n\n';
            }
            if (res.compatibleChanges && res.compatibleChanges.length > 0) {
                details += 'âœ“ COMPATIBLE ADDITIONS:\n' + res.compatibleChanges.map(c => ' - ' + c).join('\n') + '\n\n';
            }

            diffDetails.textContent = details;
        } catch (err) {
            alert('Error running compatibility diff: ' + err.message);
        }
    });
}

export async function refreshAllData() {
    await Promise.allSettled([
        loadSummary(),
        loadApiContracts(),
        loadEventContracts(),
        loadVerifications(),
        loadBaselines(),
        loadCatalog()
    ]);
}

async function loadSummary() {
    try {
        const s = await api.fetchDashboardSummary();
        document.getElementById('kpiPassRate').textContent = s.verificationPassRatePercent + '%';
        document.getElementById('kpiApiCount').textContent = s.totalApiContracts;
        document.getElementById('kpiActiveApiSub').textContent = `${s.activeApiContracts} Active`;
        document.getElementById('kpiEventCount').textContent = s.totalEventContracts;
        document.getElementById('kpiActiveEventSub').textContent = `${s.activeEventContracts} Active`;
        document.getElementById('kpiBaselinesCount').textContent = s.activeBaselines;
    } catch (e) {
        console.error('Failed to load dashboard summary:', e);
    }
}

async function loadApiContracts() {
    const tbody = document.getElementById('apiContractsTbody');
    try {
        const list = await api.fetchApiContracts();
        if (!list || list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;">No API contracts registered.</td></tr>';
            return;
        }
        tbody.innerHTML = list.map(c => `
            <tr>
                <td class="mono"><strong>${escapeHtml(c.contractId)}</strong></td>
                <td>${escapeHtml(c.name)}</td>
                <td class="mono">${escapeHtml(c.apiPath)}</td>
                <td><span class="pill pill-info">${escapeHtml(c.httpMethod)}</span></td>
                <td class="mono">v${escapeHtml(c.contractVersion)}</td>
                <td>${escapeHtml(c.classification)}</td>
                <td>${escapeHtml(c.authRequirement)}</td>
                <td><span class="pill pill-active">${escapeHtml(c.status)}</span></td>
            </tr>
        `).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" style="color:red; text-align:center;">Error: ${escapeHtml(e.message)}</td></tr>`;
    }
}

async function loadEventContracts() {
    const tbody = document.getElementById('eventContractsTbody');
    try {
        const list = await api.fetchEventContracts();
        if (!list || list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;">No event contracts registered.</td></tr>';
            return;
        }
        tbody.innerHTML = list.map(e => `
            <tr>
                <td class="mono"><strong>${escapeHtml(e.contractId)}</strong></td>
                <td class="mono">${escapeHtml(e.eventCode)}</td>
                <td>${escapeHtml(e.eventName)}</td>
                <td class="mono">${escapeHtml(e.eventType)}</td>
                <td class="mono">v${escapeHtml(e.contractVersion)}</td>
                <td class="mono" style="color: var(--contract-success);">${escapeHtml(e.idempotencyKeyField)}</td>
                <td>${escapeHtml(e.envelopeStandard)}</td>
                <td><span class="pill pill-active">${escapeHtml(e.status)}</span></td>
            </tr>
        `).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" style="color:red; text-align:center;">Error: ${escapeHtml(e.message)}</td></tr>`;
    }
}

async function loadVerifications() {
    const tbody = document.getElementById('verificationsTbody');
    try {
        const list = await api.fetchVerifications();
        if (!list || list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;">No verification runs recorded.</td></tr>';
            return;
        }
        tbody.innerHTML = list.map(v => {
            const statusClass = v.status === 'PASSED' ? 'pill-passed' :
                (v.status === 'BREAKING_CHANGE' || v.status === 'FAILED' ? 'pill-breaking' : 'pill-review');
            return `
                <tr>
                    <td class="mono"><strong>${escapeHtml(v.verificationId)}</strong></td>
                    <td class="mono">${escapeHtml(v.contractId)}</td>
                    <td><span class="pill pill-info">${escapeHtml(v.contractType)}</span></td>
                    <td>${escapeHtml(v.verificationType)}</td>
                    <td><span class="pill ${statusClass}">${escapeHtml(v.status)}</span></td>
                    <td class="mono">${v.durationMs}ms</td>
                    <td style="max-width: 350px; font-size: 12px;">${escapeHtml(v.findings)}</td>
                    <td style="font-size: 12px;">${new Date(v.executedAt).toLocaleString()}</td>
                </tr>
            `;
        }).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" style="color:red; text-align:center;">Error: ${escapeHtml(e.message)}</td></tr>`;
    }
}

async function loadBaselines() {
    const tbody = document.getElementById('baselinesTbody');
    try {
        const list = await api.fetchBaselines();
        if (!list || list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;">No baselines approved.</td></tr>';
            return;
        }
        tbody.innerHTML = list.map(b => `
            <tr>
                <td class="mono"><strong>${escapeHtml(b.baselineId)}</strong></td>
                <td class="mono">${escapeHtml(b.contractId)}</td>
                <td>${escapeHtml(b.contractType)}</td>
                <td class="mono">v${escapeHtml(b.contractVersion)}</td>
                <td><span class="pill ${b.isActive ? 'pill-active' : 'pill-review'}">${b.isActive ? 'ACTIVE' : 'INACTIVE'}</span></td>
                <td>${escapeHtml(b.approvedBy)}</td>
                <td class="mono" style="font-size: 11px;">${escapeHtml(b.baselineHash ? b.baselineHash.substring(0, 16) + '...' : '')}</td>
                <td>
                    ${!b.isActive ? `<button class="btn btn-secondary btn-sm" onclick="window.approveBaseline('${escapeHtml(b.baselineId)}')">Activate</button>` : '<span style="color:var(--contract-success);">&#10003; Approved</span>'}
                </td>
            </tr>
        `).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" style="color:red; text-align:center;">Error: ${escapeHtml(e.message)}</td></tr>`;
    }
}

window.approveBaseline = async function(baselineId) {
    try {
        await api.approveBaseline(baselineId, { approvedBy: 'sre-console-user', reviewNotes: 'Approved via SRE Console' });
        refreshAllData();
        alert('Baseline approved and activated');
    } catch (e) {
        alert('Error approving baseline: ' + e.message);
    }
};

async function loadCatalog() {
    try {
        const cat = await api.fetchCatalog();
        document.getElementById('archModuleTitle').textContent = `${cat.title} (${cat.version})`;
        document.getElementById('archModuleDesc').textContent = `Phase: ${cat.phase} &bull; Roadmap Module: ${cat.module}`;

        const invContainer = document.getElementById('invariantsList');
        if (cat.invariants) {
            invContainer.innerHTML = cat.invariants.map(inv => `
                <div style="background: rgba(2, 6, 23, 0.4); border-left: 3px solid var(--contract-primary); padding: 12px 16px; border-radius: 0 6px 6px 0;">
                    <div style="font-weight: 600; color: var(--contract-primary); font-family: var(--font-mono); font-size: 13px;">${escapeHtml(inv.id)}: ${escapeHtml(inv.name)}</div>
                    <div style="font-size: 12px; color: var(--contract-text-muted); margin-top: 4px;">${escapeHtml(inv.description)}</div>
                </div>
            `).join('');
        }
    } catch (e) {
        console.error('Failed to load catalog:', e);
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

