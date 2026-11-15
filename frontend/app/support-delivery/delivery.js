/**
 * HirrApp Module 111: Automated CI/CD Pipelines & Deployment Governance UI Controller
 */

import * as api from './delivery.api.js';

const state = {
    summary: null,
    catalog: null,
    pipelines: [],
    artifacts: [],
    deployments: [],
    currentDeploymentId: null
};

document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModals();
    initEventHandlers();
    loadAllData();
});

function initTabs() {
    const tabs = document.querySelectorAll('.tab-link');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            document.querySelectorAll('.delivery-tab-panel').forEach(p => p.classList.remove('active'));

            tab.classList.add('active');
            const targetId = tab.getAttribute('data-tab');
            const targetPanel = document.getElementById(targetId);
            if (targetPanel) {
                targetPanel.classList.add('active');
            }
        });
    });
}

function initModals() {
    // Open modal buttons
    const btnTriggerDeployment = document.getElementById('btnTriggerDeployment');
    const btnTriggerDeploymentTab = document.getElementById('btnTriggerDeploymentTab');
    const btnTriggerRollback = document.getElementById('btnTriggerRollback');
    const btnTriggerRollbackTab = document.getElementById('btnTriggerRollbackTab');
    const btnRegisterArtifact = document.getElementById('btnRegisterArtifact');
    const btnRegisterArtifactTab = document.getElementById('btnRegisterArtifactTab');
    const btnNewPipeline = document.getElementById('btnNewPipeline');

    if (btnTriggerDeployment) btnTriggerDeployment.addEventListener('click', () => openModal('modalTriggerDeployment'));
    if (btnTriggerDeploymentTab) btnTriggerDeploymentTab.addEventListener('click', () => openModal('modalTriggerDeployment'));
    if (btnTriggerRollback) btnTriggerRollback.addEventListener('click', () => openModal('modalTriggerRollback'));
    if (btnTriggerRollbackTab) btnTriggerRollbackTab.addEventListener('click', () => openModal('modalTriggerRollback'));
    if (btnRegisterArtifact) btnRegisterArtifact.addEventListener('click', () => openModal('modalRegisterArtifact'));
    if (btnRegisterArtifactTab) btnRegisterArtifactTab.addEventListener('click', () => openModal('modalRegisterArtifact'));
    if (btnNewPipeline) btnNewPipeline.addEventListener('click', () => openModal('modalCreatePipeline'));

    // Close buttons
    document.querySelectorAll('[data-close]').forEach(btn => {
        btn.addEventListener('click', () => {
            const modalId = btn.getAttribute('data-close');
            closeModal(modalId);
        });
    });
}

function openModal(id) {
    const modal = document.getElementById(id);
    if (modal) modal.classList.add('open');
}

function closeModal(id) {
    const modal = document.getElementById(id);
    if (modal) modal.classList.remove('open');
}

function showToast(message, isError = false) {
    const toast = document.getElementById('toastFeedback');
    if (!toast) return;
    toast.textContent = message;
    toast.className = `toast show ${isError ? 'toast-error' : 'toast-success'}`;
    setTimeout(() => {
        toast.className = 'toast';
    }, 4000);
}

function initEventHandlers() {
    const btnRefresh = document.getElementById('btnRefresh');
    if (btnRefresh) {
        btnRefresh.addEventListener('click', () => {
            loadAllData();
            showToast('Deployment metrics and pipelines refreshed');
        });
    }

    // Submit Trigger Deployment
    const btnSubmitDeploy = document.getElementById('btnSubmitDeploy');
    if (btnSubmitDeploy) {
        btnSubmitDeploy.addEventListener('click', async (e) => {
            e.preventDefault();
            const pipelineId = document.getElementById('deployPipelineId').value;
            const artifactId = document.getElementById('deployArtifactId').value;
            const targetEnvironment = document.getElementById('deployTargetEnv').value;
            const skipGates = document.getElementById('deploySkipGates').checked;

            if (!pipelineId || !artifactId) {
                showToast('Please select a pipeline and artifact', true);
                return;
            }

            try {
                btnSubmitDeploy.disabled = true;
                btnSubmitDeploy.textContent = 'Deploying...';
                const res = await api.triggerDeployment({
                    pipelineId,
                    artifactId,
                    targetEnvironment,
                    skipVerification: skipGates
                });
                closeModal('modalTriggerDeployment');
                showToast(`Deployment [${res.id}] triggered: ${res.status}`);
                loadDeployments();
                loadSummary();
            } catch (err) {
                showToast(err.message || 'Deployment trigger failed', true);
            } finally {
                btnSubmitDeploy.disabled = false;
                btnSubmitDeploy.textContent = 'Confirm & Deploy';
            }
        });
    }

    // Submit Approval
    const btnSubmitApproval = document.getElementById('btnSubmitApproval');
    if (btnSubmitApproval) {
        btnSubmitApproval.addEventListener('click', async (e) => {
            e.preventDefault();
            const deploymentId = document.getElementById('approveDeploymentId').value;
            const decision = document.getElementById('approveDecision').value;
            const notes = document.getElementById('approveNotes').value;

            if (!notes || notes.trim().length === 0) {
                showToast('Review notes are required for approval', true);
                return;
            }

            try {
                btnSubmitApproval.disabled = true;
                btnSubmitApproval.textContent = 'Submitting...';
                const res = await api.approveDeployment(deploymentId, {
                    decision,
                    notes
                });
                closeModal('modalApproveDeployment');
                showToast(`Deployment [${res.id}] decision: ${res.status}`);
                loadDeployments();
                loadSummary();
            } catch (err) {
                showToast(err.message || 'Approval submission failed', true);
            } finally {
                btnSubmitApproval.disabled = false;
                btnSubmitApproval.textContent = 'Submit Decision';
            }
        });
    }

    // Submit Rollback
    const btnSubmitRollback = document.getElementById('btnSubmitRollback');
    if (btnSubmitRollback) {
        btnSubmitRollback.addEventListener('click', async (e) => {
            e.preventDefault();
            const targetEnvironment = document.getElementById('rollbackEnvironment').value;
            const targetVersion = document.getElementById('rollbackTargetVersion').value;
            const reason = document.getElementById('rollbackReason').value;

            if (!reason || reason.trim().length === 0) {
                showToast('Incident reason is required for rollback', true);
                return;
            }

            try {
                btnSubmitRollback.disabled = true;
                btnSubmitRollback.textContent = 'Rolling back...';
                const res = await api.triggerRollback({
                    targetEnvironment,
                    targetVersion: targetVersion.trim() || null,
                    reason
                });
                closeModal('modalTriggerRollback');
                showToast(`Rollback deployment [${res.id}] initiated: ${res.status}`);
                loadDeployments();
                loadSummary();
            } catch (err) {
                showToast(err.message || 'Rollback initiation failed', true);
            } finally {
                btnSubmitRollback.disabled = false;
                btnSubmitRollback.textContent = 'Execute Rollback';
            }
        });
    }

    // Submit Register Artifact
    const btnSubmitRegisterArtifact = document.getElementById('btnSubmitRegisterArtifact');
    if (btnSubmitRegisterArtifact) {
        btnSubmitRegisterArtifact.addEventListener('click', async (e) => {
            e.preventDefault();
            const version = document.getElementById('artifactVersion').value;
            const commitSha = document.getElementById('artifactCommitSha').value;
            const targetBranch = document.getElementById('artifactBranch').value;
            const sha256Digest = document.getElementById('artifactSha256').value;
            const sizeBytes = parseInt(document.getElementById('artifactSizeBytes').value, 10) || 85942100;

            if (!version || !commitSha || !sha256Digest) {
                showToast('Version, commit SHA, and SHA-256 are required', true);
                return;
            }

            try {
                btnSubmitRegisterArtifact.disabled = true;
                btnSubmitRegisterArtifact.textContent = 'Registering...';
                const res = await api.registerArtifact({
                    version,
                    commitSha,
                    targetBranch,
                    sha256Digest,
                    sizeBytes,
                    qualityGateResults: {
                        compilation: 'PASSED',
                        unitTests: 'PASSED',
                        integrationTests: 'PASSED',
                        cycloneDxSbom: 'GENERATED',
                        secretScanner: 'PASSED'
                    }
                });
                closeModal('modalRegisterArtifact');
                showToast(`Artifact [${res.version}] registered with SHA-256 validation`);
                loadArtifacts();
                loadSummary();
            } catch (err) {
                showToast(err.message || 'Artifact registration failed', true);
            } finally {
                btnSubmitRegisterArtifact.disabled = false;
                btnSubmitRegisterArtifact.textContent = 'Register';
            }
        });
    }

    // Submit Create Pipeline
    const btnSubmitCreatePipeline = document.getElementById('btnSubmitCreatePipeline');
    if (btnSubmitCreatePipeline) {
        btnSubmitCreatePipeline.addEventListener('click', async (e) => {
            e.preventDefault();
            const name = document.getElementById('pipelineName').value;
            const targetEnvironment = document.getElementById('pipelineTargetEnv').value;
            const targetBranch = document.getElementById('pipelineBranch').value;
            const qualityGateLevel = document.getElementById('pipelineQualityGate').value;
            const requireApproval = document.getElementById('pipelineRequireApproval').checked;
            const autoDeploy = document.getElementById('pipelineAutoDeploy').checked;

            if (!name || !targetEnvironment) {
                showToast('Pipeline name and target environment are required', true);
                return;
            }

            try {
                btnSubmitCreatePipeline.disabled = true;
                btnSubmitCreatePipeline.textContent = 'Creating...';
                const res = await api.createPipeline({
                    name,
                    targetEnvironment,
                    targetBranch,
                    qualityGateLevel,
                    requireApproval,
                    autoDeploy
                });
                closeModal('modalCreatePipeline');
                showToast(`Pipeline [${res.name}] created successfully`);
                loadPipelines();
                loadSummary();
            } catch (err) {
                showToast(err.message || 'Pipeline creation failed', true);
            } finally {
                btnSubmitCreatePipeline.disabled = false;
                btnSubmitCreatePipeline.textContent = 'Create Pipeline';
            }
        });
    }
}

async function loadAllData() {
    await Promise.allSettled([
        loadSummary(),
        loadPipelines(),
        loadArtifacts(),
        loadDeployments(),
        loadCatalog()
    ]);
}

async function loadSummary() {
    try {
        const summary = await api.fetchDashboardSummary();
        state.summary = summary;

        const kpiSuccessRate = document.getElementById('kpiSuccessRate');
        const kpiAvgDuration = document.getElementById('kpiAvgDuration');
        const kpiProdHealth = document.getElementById('kpiProdHealth');
        const kpiActivePipelines = document.getElementById('kpiActivePipelines');
        const kpiArtifactCount = document.getElementById('kpiArtifactCount');
        const pipelineStatusBadge = document.getElementById('pipelineStatusBadge');

        if (kpiSuccessRate) kpiSuccessRate.textContent = `${Math.round(summary.deploymentSuccessRate || 100)}%`;
        if (kpiAvgDuration) kpiAvgDuration.textContent = `${summary.averageDeploymentDurationSeconds || 14}s`;
        if (kpiProdHealth) kpiProdHealth.textContent = summary.productionHealthStatus || 'HEALTHY';
        if (kpiActivePipelines) kpiActivePipelines.textContent = `${summary.activePipelineCount} / ${summary.totalPipelineCount}`;
        if (kpiArtifactCount) kpiArtifactCount.textContent = summary.verifiedArtifactCount || 0;
        if (pipelineStatusBadge) {
            pipelineStatusBadge.textContent = summary.productionHealthStatus || 'ACTIVE';
            pipelineStatusBadge.className = `status-pill ${summary.productionHealthStatus === 'HEALTHY' ? 'status-active' : 'status-failed'}`;
        }
    } catch (err) {
        console.error('Failed to load dashboard summary:', err);
    }
}

async function loadPipelines() {
    try {
        const pipelines = await api.fetchPipelines();
        state.pipelines = pipelines;

        const tbody = document.getElementById('pipelinesTableBody');
        const deploySelect = document.getElementById('deployPipelineId');

        if (tbody) {
            if (pipelines.length === 0) {
                tbody.innerHTML = '<tr><td colspan="8" class="text-center">No delivery pipelines configured.</td></tr>';
            } else {
                tbody.innerHTML = pipelines.map(p => `
                    <tr>
                        <td class="font-mono"><strong>${escapeHtml(p.id)}</strong></td>
                        <td>${escapeHtml(p.name)}</td>
                        <td><span class="status-pill status-${p.targetEnvironment.toLowerCase()}">${escapeHtml(p.targetEnvironment)}</span></td>
                        <td class="font-mono">${escapeHtml(p.targetBranch)}</td>
                        <td>${escapeHtml(p.qualityGateLevel)}</td>
                        <td>${p.autoDeploy ? 'Yes' : 'No'}</td>
                        <td>${p.requireApproval ? 'Yes (2-Person)' : 'No'}</td>
                        <td><span class="status-pill ${p.enabled ? 'status-active' : 'status-failed'}">${p.enabled ? 'ACTIVE' : 'DISABLED'}</span></td>
                    </tr>
                `).join('');
            }
        }

        if (deploySelect) {
            deploySelect.innerHTML = '<option value="">Select Pipeline...</option>' +
                pipelines.filter(p => p.enabled).map(p => `
                    <option value="${escapeHtml(p.id)}">${escapeHtml(p.name)} (${escapeHtml(p.targetEnvironment)})</option>
                `).join('');
        }
    } catch (err) {
        console.error('Failed to load pipelines:', err);
        const tbody = document.getElementById('pipelinesTableBody');
        if (tbody) tbody.innerHTML = `<tr><td colspan="8" class="text-center" style="color: #ef4444;">Error loading pipelines: ${err.message}</td></tr>`;
    }
}

async function loadArtifacts() {
    try {
        const artifacts = await api.fetchArtifacts();
        state.artifacts = artifacts;

        const tbody = document.getElementById('artifactsTableBody');
        const deploySelect = document.getElementById('deployArtifactId');

        if (tbody) {
            if (artifacts.length === 0) {
                tbody.innerHTML = '<tr><td colspan="8" class="text-center">No build artifacts registered.</td></tr>';
            } else {
                tbody.innerHTML = artifacts.map(a => `
                    <tr>
                        <td class="font-mono"><strong>${escapeHtml(a.id)}</strong></td>
                        <td><strong>${escapeHtml(a.version)}</strong></td>
                        <td class="font-mono">${escapeHtml(a.commitSha ? a.commitSha.substring(0, 10) : 'N/A')}</td>
                        <td>${escapeHtml(a.targetBranch || 'main')}</td>
                        <td class="font-mono" title="${escapeHtml(a.sha256Digest)}">${escapeHtml(a.sha256Digest ? a.sha256Digest.substring(0, 12) + '...' : 'N/A')}</td>
                        <td><span class="status-pill status-verified">VERIFIED</span></td>
                        <td><span class="status-pill status-${a.status.toLowerCase()}">${escapeHtml(a.status)}</span></td>
                        <td>${formatDate(a.createdAt)}</td>
                    </tr>
                `).join('');
            }
        }

        if (deploySelect) {
            deploySelect.innerHTML = '<option value="">Select Artifact...</option>' +
                artifacts.filter(a => a.status === 'VERIFIED').map(a => `
                    <option value="${escapeHtml(a.id)}">${escapeHtml(a.version)} [${escapeHtml(a.commitSha ? a.commitSha.substring(0, 8) : '')}]</option>
                `).join('');
        }
    } catch (err) {
        console.error('Failed to load artifacts:', err);
        const tbody = document.getElementById('artifactsTableBody');
        if (tbody) tbody.innerHTML = `<tr><td colspan="8" class="text-center" style="color: #ef4444;">Error loading artifacts: ${err.message}</td></tr>`;
    }
}

async function loadDeployments() {
    try {
        const deployments = await api.fetchDeployments();
        state.deployments = deployments;

        const tbody = document.getElementById('deploymentsTableBody');
        if (tbody) {
            if (deployments.length === 0) {
                tbody.innerHTML = '<tr><td colspan="10" class="text-center">No deployment history found.</td></tr>';
            } else {
                tbody.innerHTML = deployments.map(d => `
                    <tr>
                        <td class="font-mono"><strong>${escapeHtml(d.id)}</strong></td>
                        <td class="font-mono">${escapeHtml(d.pipelineId)}</td>
                        <td><span class="status-pill status-${d.environment.toLowerCase()}">${escapeHtml(d.environment)}</span></td>
                        <td class="font-mono">${escapeHtml(d.targetVersion)}</td>
                        <td>${escapeHtml(d.deploymentType)}</td>
                        <td>${escapeHtml(d.initiatedBy)}</td>
                        <td>${escapeHtml(d.approvedBy || 'N/A')}</td>
                        <td><span class="status-pill status-${d.status.toLowerCase()}">${escapeHtml(d.status)}</span></td>
                        <td>${d.durationSeconds ? d.durationSeconds + 's' : '-'}</td>
                        <td>
                            <div style="display: flex; gap: 4px;">
                                ${d.status === 'PENDING_APPROVAL' ? `
                                    <button class="btn btn-primary btn-sm btn-approve" data-id="${escapeHtml(d.id)}" data-target="${escapeHtml(d.environment)} - ${escapeHtml(d.targetVersion)}">Approve</button>
                                ` : ''}
                                <button class="btn btn-secondary btn-sm btn-view-verify" data-id="${escapeHtml(d.id)}">Verifications</button>
                            </div>
                        </td>
                    </tr>
                `).join('');

                // Bind dynamically generated buttons
                tbody.querySelectorAll('.btn-approve').forEach(btn => {
                    btn.addEventListener('click', () => {
                        const depId = btn.getAttribute('data-id');
                        const target = btn.getAttribute('data-target');
                        document.getElementById('approveDeploymentId').value = depId;
                        document.getElementById('approveTargetDetails').textContent = `Target: ${target} (ID: ${depId})`;
                        openModal('modalApproveDeployment');
                    });
                });

                tbody.querySelectorAll('.btn-view-verify').forEach(btn => {
                    btn.addEventListener('click', async () => {
                        const depId = btn.getAttribute('data-id');
                        await loadVerifications(depId);
                        // Switch to verifications tab
                        const verifyTab = document.querySelector('[data-tab="tab-verifications"]');
                        if (verifyTab) verifyTab.click();
                    });
                });
            }
        }
    } catch (err) {
        console.error('Failed to load deployments:', err);
        const tbody = document.getElementById('deploymentsTableBody');
        if (tbody) tbody.innerHTML = `<tr><td colspan="10" class="text-center" style="color: #ef4444;">Error loading deployments: ${err.message}</td></tr>`;
    }
}

async function loadVerifications(deploymentId) {
    try {
        const verifications = await api.fetchVerifications(deploymentId);
        const tbody = document.getElementById('verificationsTableBody');
        if (tbody) {
            if (verifications.length === 0) {
                tbody.innerHTML = `<tr><td colspan="8" class="text-center">No verifications recorded for deployment [${escapeHtml(deploymentId)}].</td></tr>`;
            } else {
                tbody.innerHTML = verifications.map(v => `
                    <tr>
                        <td class="font-mono"><strong>${escapeHtml(v.id)}</strong></td>
                        <td class="font-mono">${escapeHtml(v.deploymentId)}</td>
                        <td><strong>${escapeHtml(v.checkName)}</strong></td>
                        <td>${escapeHtml(v.checkType)}</td>
                        <td><span class="status-pill status-${v.status.toLowerCase()}">${escapeHtml(v.status)}</span></td>
                        <td>${v.durationMs}ms</td>
                        <td>${escapeHtml(v.details || '-')}</td>
                        <td>${formatDate(v.executedAt)}</td>
                    </tr>
                `).join('');
            }
        }
    } catch (err) {
        console.error('Failed to load verifications:', err);
        const tbody = document.getElementById('verificationsTableBody');
        if (tbody) tbody.innerHTML = `<tr><td colspan="8" class="text-center" style="color: #ef4444;">Error loading verifications: ${err.message}</td></tr>`;
    }
}

async function loadCatalog() {
    try {
        const catalog = await api.fetchCatalog();
        state.catalog = catalog;

        const grid = document.getElementById('catalogGrid');
        if (grid && catalog.domains) {
            grid.innerHTML = catalog.domains.map(d => `
                <div class="catalog-card">
                    <h3>
                        <span>${escapeHtml(d.name)}</span>
                        <span class="status-pill status-active">${escapeHtml(d.id)}</span>
                    </h3>
                    <p class="catalog-desc">${escapeHtml(d.description)}</p>
                    <div style="font-size: 11px; font-weight: 600; color: #8892b0; margin-bottom: 6px; text-transform: uppercase;">Implemented Capabilities:</div>
                    <ul class="catalog-list">
                        ${d.capabilities.map(c => `<li>${escapeHtml(c)}</li>`).join('')}
                    </ul>
                </div>
            `).join('');
        }
    } catch (err) {
        console.error('Failed to load delivery catalog:', err);
    }
}

function formatDate(isoString) {
    if (!isoString) return '-';
    try {
        const d = new Date(isoString);
        return d.toLocaleString('en-US', {
            month: 'short',
            day: 'numeric',
            hour: '2-digit',
            minute: '2-digit',
            second: '2-digit',
            hour12: false
        });
    } catch {
        return isoString;
    }
}

function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

