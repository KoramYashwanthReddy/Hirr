/**
 * HirrApp Module 112: Container Orchestration & Environment Promotion UI Controller
 */

import * as api from './orchestration.api.js';

const state = {
    summary: null,
    catalog: null,
    clusters: [],
    services: [],
    policies: [],
    promotions: []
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
            document.querySelectorAll('.orch-tab-panel').forEach(p => p.classList.remove('active'));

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
    const btnTriggerPromotion = document.getElementById('btnTriggerPromotion');
    const btnTriggerPromotionTab = document.getElementById('btnTriggerPromotionTab');
    const btnTriggerRollback = document.getElementById('btnTriggerRollback');
    const btnTriggerRollbackTab = document.getElementById('btnTriggerRollbackTab');
    const btnNewService = document.getElementById('btnNewService');
    const btnNewServiceTab = document.getElementById('btnNewServiceTab');
    const btnNewPolicyTab = document.getElementById('btnNewPolicyTab');

    if (btnTriggerPromotion) btnTriggerPromotion.addEventListener('click', () => openModal('modalTriggerPromotion'));
    if (btnTriggerPromotionTab) btnTriggerPromotionTab.addEventListener('click', () => openModal('modalTriggerPromotion'));
    if (btnTriggerRollback) btnTriggerRollback.addEventListener('click', () => openModal('modalTriggerRollback'));
    if (btnTriggerRollbackTab) btnTriggerRollbackTab.addEventListener('click', () => openModal('modalTriggerRollback'));
    if (btnNewService) btnNewService.addEventListener('click', () => openModal('modalCreateService'));
    if (btnNewServiceTab) btnNewServiceTab.addEventListener('click', () => openModal('modalCreateService'));
    if (btnNewPolicyTab) btnNewPolicyTab.addEventListener('click', () => openModal('modalCreateNetworkPolicy'));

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
            showToast('Orchestration and networking topology refreshed');
        });
    }

    // Submit Trigger Promotion
    const btnSubmitPromotion = document.getElementById('btnSubmitPromotion');
    if (btnSubmitPromotion) {
        btnSubmitPromotion.addEventListener('click', async (e) => {
            e.preventDefault();
            const artifactId = document.getElementById('promArtifactId').value;
            const imageDigest = document.getElementById('promImageDigest').value;
            const sourceEnvironment = document.getElementById('promSourceEnv').value;
            const targetEnvironment = document.getElementById('promTargetEnv').value;
            const promotionStrategy = document.getElementById('promStrategy').value;

            if (!artifactId || !imageDigest) {
                showToast('Artifact ID and image digest are required', true);
                return;
            }

            try {
                btnSubmitPromotion.disabled = true;
                btnSubmitPromotion.textContent = 'Promoting...';
                const res = await api.triggerPromotion({
                    artifactId,
                    imageDigest,
                    sourceEnvironment,
                    targetEnvironment,
                    promotionStrategy
                });
                closeModal('modalTriggerPromotion');
                showToast(`Promotion [${res.promotionId}] triggered: ${res.status}`);
                loadPromotions();
                loadSummary();
            } catch (err) {
                showToast(err.message || 'Promotion trigger failed', true);
            } finally {
                btnSubmitPromotion.disabled = false;
                btnSubmitPromotion.textContent = 'Submit Promotion';
            }
        });
    }

    // Submit Approval
    const btnSubmitApproval = document.getElementById('btnSubmitApproval');
    if (btnSubmitApproval) {
        btnSubmitApproval.addEventListener('click', async (e) => {
            e.preventDefault();
            const promotionId = document.getElementById('approvePromotionId').value;
            const decision = document.getElementById('approveDecision').value;
            const notes = document.getElementById('approveNotes').value;

            if (!notes || notes.trim().length === 0) {
                showToast('Review notes are required for approval', true);
                return;
            }

            try {
                btnSubmitApproval.disabled = true;
                btnSubmitApproval.textContent = 'Submitting...';
                const res = await api.approvePromotion(promotionId, {
                    approved: decision === 'APPROVED',
                    notes
                });
                closeModal('modalApprovePromotion');
                showToast(`Promotion [${res.promotionId}] decision: ${res.status}`);
                loadPromotions();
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
            const reason = document.getElementById('rollbackReason').value;

            if (!reason || reason.trim().length === 0) {
                showToast('Incident reason is required for rollback', true);
                return;
            }

            try {
                btnSubmitRollback.disabled = true;
                btnSubmitRollback.textContent = 'Rolling back...';
                const res = await api.rollbackPromotion(targetEnvironment, reason);
                closeModal('modalTriggerRollback');
                showToast(`Rollback promotion [${res.promotionId}] executed: ${res.status}`);
                loadPromotions();
                loadSummary();
            } catch (err) {
                showToast(err.message || 'Rollback execution failed', true);
            } finally {
                btnSubmitRollback.disabled = false;
                btnSubmitRollback.textContent = 'Execute Rollback';
            }
        });
    }

    // Submit Create Service
    const btnSubmitCreateService = document.getElementById('btnSubmitCreateService');
    if (btnSubmitCreateService) {
        btnSubmitCreateService.addEventListener('click', async (e) => {
            e.preventDefault();
            const serviceId = document.getElementById('svcId').value;
            const clusterId = document.getElementById('svcClusterId').value;
            const serviceName = document.getElementById('svcName').value;
            const imageReference = document.getElementById('svcImageRef').value;
            const imageDigest = document.getElementById('svcImageDigest').value;
            const runAsUser = document.getElementById('svcRunAsUser').value;
            const containerPort = parseInt(document.getElementById('svcPort').value, 10) || 8080;

            if (!serviceId || !serviceName || !imageReference || !imageDigest) {
                showToast('All fields are required', true);
                return;
            }

            try {
                btnSubmitCreateService.disabled = true;
                btnSubmitCreateService.textContent = 'Registering...';
                const res = await api.createService({
                    serviceId,
                    clusterId,
                    serviceName,
                    imageReference,
                    imageDigest,
                    targetEnvironment: clusterId.includes('PROD') ? 'PRODUCTION' : (clusterId.includes('STAGING') ? 'STAGING' : 'DEVELOPMENT'),
                    runAsUser,
                    containerPort
                });
                closeModal('modalCreateService');
                showToast(`Service [${res.serviceId}] registered with non-root user [${res.runAsUser}]`);
                loadServices();
                loadSummary();
            } catch (err) {
                showToast(err.message || 'Service registration failed', true);
            } finally {
                btnSubmitCreateService.disabled = false;
                btnSubmitCreateService.textContent = 'Register Service';
            }
        });
    }

    // Submit Create Network Policy
    const btnSubmitCreatePolicy = document.getElementById('btnSubmitCreatePolicy');
    if (btnSubmitCreatePolicy) {
        btnSubmitCreatePolicy.addEventListener('click', async (e) => {
            e.preventDefault();
            const policyId = document.getElementById('netpolId').value;
            const name = document.getElementById('netpolName').value;
            const targetServiceId = document.getElementById('netpolTargetSvc').value;
            const allowedPorts = document.getElementById('netpolPorts').value;
            const tlsRequired = document.getElementById('netpolTls').checked;
            const isPublicExposure = document.getElementById('netpolPublic').checked;

            if (!policyId || !name || !targetServiceId) {
                showToast('Policy ID, name, and target service are required', true);
                return;
            }

            try {
                btnSubmitCreatePolicy.disabled = true;
                btnSubmitCreatePolicy.textContent = 'Creating...';
                const res = await api.createNetworkPolicy({
                    policyId,
                    name,
                    targetServiceId,
                    allowedPorts,
                    tlsRequired,
                    isPublicExposure
                });
                closeModal('modalCreateNetworkPolicy');
                showToast(`Network policy [${res.policyId}] enforced successfully`);
                loadNetworkPolicies();
                loadSummary();
            } catch (err) {
                showToast(err.message || 'Network policy creation failed', true);
            } finally {
                btnSubmitCreatePolicy.disabled = false;
                btnSubmitCreatePolicy.textContent = 'Create Policy';
            }
        });
    }
}

async function loadAllData() {
    await Promise.allSettled([
        loadSummary(),
        loadServices(),
        loadNetworkPolicies(),
        loadPromotions(),
        loadClusters(),
        loadCatalog()
    ]);
}

async function loadSummary() {
    try {
        const summary = await api.fetchDashboardSummary();
        state.summary = summary;

        const kpiPromotionRate = document.getElementById('kpiPromotionRate');
        const kpiServicesCount = document.getElementById('kpiServicesCount');
        const kpiUserPrivilege = document.getElementById('kpiUserPrivilege');
        const kpiNetworkStatus = document.getElementById('kpiNetworkStatus');
        const kpiProdHealth = document.getElementById('kpiProdHealth');
        const runtimeHealthBadge = document.getElementById('runtimeHealthBadge');

        if (kpiPromotionRate) kpiPromotionRate.textContent = `${Math.round(summary.promotionSuccessRate || 100)}%`;
        if (kpiServicesCount) kpiServicesCount.textContent = summary.activeServicesCount || 0;
        if (kpiUserPrivilege) kpiUserPrivilege.textContent = summary.defaultUserPrivilege || '10001:10001';
        if (kpiNetworkStatus) kpiNetworkStatus.textContent = summary.networkIsolationEnforced ? 'ENFORCED' : 'UNRESTRICTED';
        if (kpiProdHealth) kpiProdHealth.textContent = summary.productionHealthStatus || 'HEALTHY';
        if (runtimeHealthBadge) {
            runtimeHealthBadge.textContent = summary.productionHealthStatus || 'HEALTHY';
            runtimeHealthBadge.className = `status-pill ${summary.productionHealthStatus === 'HEALTHY' ? 'status-healthy' : 'status-failed'}`;
        }
    } catch (err) {
        console.error('Failed to load dashboard summary:', err);
    }
}

async function loadServices() {
    try {
        const services = await api.fetchServices();
        state.services = services;

        const tbody = document.getElementById('servicesTableBody');
        if (tbody) {
            if (services.length === 0) {
                tbody.innerHTML = '<tr><td colspan="8" class="text-center">No container services registered.</td></tr>';
            } else {
                tbody.innerHTML = services.map(s => `
                    <tr>
                        <td class="font-mono"><strong>${escapeHtml(s.serviceId)}</strong></td>
                        <td>${escapeHtml(s.serviceName)}</td>
                        <td><span class="status-pill status-${s.targetEnvironment.toLowerCase()}">${escapeHtml(s.targetEnvironment)}</span></td>
                        <td>
                            <div>${escapeHtml(s.imageReference)}</div>
                            <div class="font-mono" style="font-size: 11px; color: #8892b0;" title="${escapeHtml(s.imageDigest)}">${escapeHtml(s.imageDigest ? s.imageDigest.substring(0, 16) + '...' : '')}</div>
                        </td>
                        <td class="font-mono">${escapeHtml(s.runAsUser)}</td>
                        <td class="font-mono">${s.containerPort} / ${s.hostPort ? s.hostPort : 'None (Private)'}</td>
                        <td class="font-mono">${escapeHtml(s.cpuLimit)} / ${escapeHtml(s.memoryLimit)}</td>
                        <td><span class="status-pill status-${s.healthStatus.toLowerCase()}">${escapeHtml(s.healthStatus)}</span></td>
                    </tr>
                `).join('');
            }
        }
    } catch (err) {
        console.error('Failed to load services:', err);
    }
}

async function loadNetworkPolicies() {
    try {
        const policies = await api.fetchNetworkPolicies();
        state.policies = policies;

        const tbody = document.getElementById('policiesTableBody');
        if (tbody) {
            if (policies.length === 0) {
                tbody.innerHTML = '<tr><td colspan="9" class="text-center">No network policies configured.</td></tr>';
            } else {
                tbody.innerHTML = policies.map(p => `
                    <tr>
                        <td class="font-mono"><strong>${escapeHtml(p.policyId)}</strong></td>
                        <td>${escapeHtml(p.name)}</td>
                        <td class="font-mono">${escapeHtml(p.targetServiceId)}</td>
                        <td>${escapeHtml(p.allowedIngressSources)}</td>
                        <td>${escapeHtml(p.allowedEgressDestinations)}</td>
                        <td class="font-mono">${escapeHtml(p.allowedPorts)}</td>
                        <td>${p.isPublicExposure ? '<span class="status-pill status-failed">PUBLIC</span>' : '<span class="status-pill status-active">PRIVATE</span>'}</td>
                        <td>${p.tlsRequired ? 'Enforced' : 'Disabled'}</td>
                        <td><span class="status-pill status-${p.status.toLowerCase()}">${escapeHtml(p.status)}</span></td>
                    </tr>
                `).join('');
            }
        }
    } catch (err) {
        console.error('Failed to load network policies:', err);
    }
}

async function loadPromotions() {
    try {
        const promotions = await api.fetchPromotions();
        state.promotions = promotions;

        const tbody = document.getElementById('promotionsTableBody');
        if (tbody) {
            if (promotions.length === 0) {
                tbody.innerHTML = '<tr><td colspan="10" class="text-center">No environment promotion history found.</td></tr>';
            } else {
                tbody.innerHTML = promotions.map(p => `
                    <tr>
                        <td class="font-mono"><strong>${escapeHtml(p.promotionId)}</strong></td>
                        <td class="font-mono">${escapeHtml(p.artifactId)}</td>
                        <td class="font-mono" title="${escapeHtml(p.imageDigest)}">${escapeHtml(p.imageDigest ? p.imageDigest.substring(0, 12) + '...' : '')}</td>
                        <td>${escapeHtml(p.sourceEnvironment)} &rarr; <strong>${escapeHtml(p.targetEnvironment)}</strong></td>
                        <td>${escapeHtml(p.promotionStrategy)}</td>
                        <td>${escapeHtml(p.initiatedBy)}</td>
                        <td>${escapeHtml(p.approvedBy || 'N/A')}</td>
                        <td><span class="status-pill status-${p.status.toLowerCase()}">${escapeHtml(p.status)}</span></td>
                        <td>${p.verificationPassed ? '<span class="status-pill status-healthy">PASSED</span>' : '<span class="status-pill status-queued">PENDING</span>'}</td>
                        <td>
                            ${p.status === 'QUEUED' ? `
                                <button class="btn btn-primary btn-sm btn-approve" data-id="${escapeHtml(p.promotionId)}" data-target="${escapeHtml(p.sourceEnvironment)} &rarr; ${escapeHtml(p.targetEnvironment)} (${escapeHtml(p.artifactId)})">Approve</button>
                            ` : '-'}
                        </td>
                    </tr>
                `).join('');

                tbody.querySelectorAll('.btn-approve').forEach(btn => {
                    btn.addEventListener('click', () => {
                        const promId = btn.getAttribute('data-id');
                        const target = btn.getAttribute('data-target');
                        document.getElementById('approvePromotionId').value = promId;
                        document.getElementById('approveTargetDetails').textContent = `Target: ${target} (ID: ${promId})`;
                        openModal('modalApprovePromotion');
                    });
                });
            }
        }
    } catch (err) {
        console.error('Failed to load promotions:', err);
    }
}

async function loadClusters() {
    try {
        const clusters = await api.fetchClusters();
        state.clusters = clusters;

        const tbody = document.getElementById('clustersTableBody');
        if (tbody) {
            if (clusters.length === 0) {
                tbody.innerHTML = '<tr><td colspan="8" class="text-center">No clusters configured.</td></tr>';
            } else {
                tbody.innerHTML = clusters.map(c => `
                    <tr>
                        <td class="font-mono"><strong>${escapeHtml(c.clusterId)}</strong></td>
                        <td>${escapeHtml(c.name)}</td>
                        <td>${escapeHtml(c.orchestrationType)}</td>
                        <td><span class="status-pill status-${c.environment.toLowerCase()}">${escapeHtml(c.environment)}</span></td>
                        <td>${c.nodeCount}</td>
                        <td>${c.activeServicesCount}</td>
                        <td>${escapeHtml(c.networkMode)}</td>
                        <td><span class="status-pill status-${c.status.toLowerCase()}">${escapeHtml(c.status)}</span></td>
                    </tr>
                `).join('');
            }
        }
    } catch (err) {
        console.error('Failed to load clusters:', err);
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
                        <span class="status-pill status-active">${escapeHtml(d.domainKey)}</span>
                    </h3>
                    <p class="catalog-desc">${escapeHtml(d.description)}</p>
                </div>
            `).join('');
        }
    } catch (err) {
        console.error('Failed to load catalog:', err);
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

