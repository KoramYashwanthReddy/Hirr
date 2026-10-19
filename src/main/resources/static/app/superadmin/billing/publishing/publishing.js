/**
 * Super Admin Controlled Plan Publishing & Billing Configuration Controller (Module 52)
 */
document.addEventListener('DOMContentLoaded', function() {
    'use strict';

    let selectedPlanId = null;
    let selectedVersionId = null;
    let activeDraftVersionId = null;

    // Toast helper
    function showToast(message, type = 'info') {
        const container = document.getElementById('toast-container');
        if (!container) return;

        const toast = document.createElement('div');
        toast.className = `pub-toast pub-toast-${type}`;
        toast.textContent = message;
        container.appendChild(toast);

        setTimeout(() => {
            toast.style.opacity = '0';
            toast.style.transition = 'opacity 0.3s ease';
            setTimeout(() => toast.remove(), 300);
        }, 4000);
    }

    // Tab Navigation
    const tabButtons = document.querySelectorAll('.pub-tab-btn');
    const tabContents = document.querySelectorAll('.pub-tab-content');

    tabButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            const tabId = btn.getAttribute('data-tab');
            switchTab(tabId);
        });
    });

    function switchTab(tabId) {
        tabButtons.forEach(b => b.classList.remove('active'));
        tabContents.forEach(c => c.style.display = 'none');

        const activeBtn = document.querySelector(`.pub-tab-btn[data-tab="${tabId}"]`);
        const activeContent = document.getElementById(tabId);

        if (activeBtn) activeBtn.classList.add('active');
        if (activeContent) activeContent.style.display = 'block';

        if (tabId === 'tab-overview') loadOverview();
        if (tabId === 'tab-catalog') loadCatalog();
        if (tabId === 'tab-scheduled') loadScheduledAndApprovals();
        if (tabId === 'tab-config') loadBillingConfig();
    }

    // Modal helpers
    function openModal(modalId) {
        const modal = document.getElementById(modalId);
        if (modal) modal.style.display = 'flex';
    }

    function closeModal(modalId) {
        const modal = document.getElementById(modalId);
        if (modal) modal.style.display = 'none';
    }

    document.querySelectorAll('[data-close]').forEach(btn => {
        btn.addEventListener('click', () => {
            const modalId = btn.getAttribute('data-close');
            closeModal(modalId);
        });
    });

    // 1. Load Overview & Metrics
    async function loadOverview() {
        try {
            const overview = await PublishingApi.getOverview();
            if (!overview) return;

            document.getElementById('metric-total-plans').textContent = overview.totalPlans || '0';
            document.getElementById('metric-published-plans').textContent = overview.publishedPlans || '0';
            document.getElementById('metric-draft-plans').textContent = overview.draftPlans || '0';
            document.getElementById('metric-pending-approval').textContent = overview.pendingApprovalPlans || '0';
            document.getElementById('metric-scheduled-plans').textContent = overview.scheduledPlans || '0';
            document.getElementById('metric-deprecated-plans').textContent = (overview.deprecatedPlans || 0) + (overview.retiredPlans || 0);

            // Warnings
            const alertsContainer = document.getElementById('alerts-container');
            alertsContainer.innerHTML = '';
            if (overview.healthWarnings && overview.healthWarnings.length > 0) {
                overview.healthWarnings.forEach(w => {
                    const box = document.createElement('div');
                    box.className = 'pub-warning-box';
                    box.innerHTML = `<strong>Configuration Notice:</strong> ${w}`;
                    alertsContainer.appendChild(box);
                });
            }

            // Recent publications table
            const tbody = document.getElementById('tbody-recent-publications');
            tbody.innerHTML = '';
            if (overview.recentPublications && overview.recentPublications.length > 0) {
                overview.recentPublications.forEach(p => {
                    const tr = document.createElement('tr');
                    tr.innerHTML = `
                        <td><strong>${p.planCode || '-'}</strong></td>
                        <td>v${p.versionNumber || '1'}</td>
                        <td>${p.name || '-'}</td>
                        <td>${p.currency || 'INR'} ${p.price || '0'} / ${p.billingInterval || 'MONTHLY'}</td>
                        <td>${p.publishedAt ? new Date(p.publishedAt).toLocaleString() : '-'}</td>
                        <td>${p.publishedBy || 'System'}</td>
                        <td>${p.changeSummary || 'Authoritative published terms'}</td>
                    `;
                    tbody.appendChild(tr);
                });
            } else {
                tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; color: var(--pub-text-muted);">No published releases found.</td></tr>`;
            }
        } catch (err) {
            console.error('Failed to load overview:', err);
            showToast('Failed to load overview: ' + err.message, 'error');
        }
    }

    // 2. Load Plan Catalog
    async function loadCatalog() {
        try {
            const plans = await PublishingApi.getPlans();
            const tbody = document.getElementById('tbody-catalog-plans');
            tbody.innerHTML = '';

            if (!plans || plans.length === 0) {
                tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; color: var(--pub-text-muted);">No plans found in catalog.</td></tr>`;
                return;
            }

            plans.forEach(plan => {
                const tr = document.createElement('tr');
                const priceStr = plan.currentPrice !== undefined && plan.currentPrice !== null
                    ? `${plan.currency || 'INR'} ${plan.currentPrice} / ${plan.billingInterval || 'MONTHLY'}`
                    : 'Unpriced';

                const statusClass = (plan.status || 'ACTIVE').toLowerCase();
                tr.innerHTML = `
                    <td><strong>${plan.code}</strong></td>
                    <td>${plan.name}</td>
                    <td><span class="pub-badge" style="background:#1E3A8A; color:#93C5FD;">${plan.audience || 'INDIVIDUAL'}</span></td>
                    <td>v${plan.currentVersionNumber || 1}</td>
                    <td>${priceStr}</td>
                    <td><span class="pub-badge pub-badge-${statusClass}">${plan.status || 'ACTIVE'}</span></td>
                    <td>
                        <button class="pub-btn pub-btn-sm pub-btn-secondary btn-view-versions" data-id="${plan.id}" data-code="${plan.code}">
                            View Versions (${plan.versions ? plan.versions.length : 1})
                        </button>
                    </td>
                `;
                tbody.appendChild(tr);
            });

            document.querySelectorAll('.btn-view-versions').forEach(btn => {
                btn.addEventListener('click', () => {
                    const id = btn.getAttribute('data-id');
                    const code = btn.getAttribute('data-code');
                    selectPlan(id, code);
                });
            });
        } catch (err) {
            console.error('Failed to load catalog:', err);
            showToast('Failed to load plan catalog: ' + err.message, 'error');
        }
    }

    async function selectPlan(planId, planCode) {
        selectedPlanId = planId;
        const panel = document.getElementById('panel-plan-versions');
        panel.style.display = 'block';
        document.getElementById('title-selected-plan-versions').textContent = `Versions for Plan: [${planCode}]`;

        await loadPlanVersions(planId);
        panel.scrollIntoView({ behavior: 'smooth' });
    }

    async function loadPlanVersions(planId) {
        try {
            const versions = await PublishingApi.getPlanVersions(planId);
            const tbody = document.getElementById('tbody-plan-versions');
            tbody.innerHTML = '';

            if (!versions || versions.length === 0) {
                tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; color: var(--pub-text-muted);">No versions recorded.</td></tr>`;
                return;
            }

            versions.forEach(v => {
                const tr = document.createElement('tr');
                const status = v.status || 'DRAFT';
                const statusBadge = `<span class="pub-badge pub-badge-${status.toLowerCase()}">${status}</span>`;

                let actionBtns = '';

                if (status === 'DRAFT' || status === 'VALIDATED') {
                    actionBtns += `<button class="pub-btn pub-btn-sm pub-btn-secondary btn-edit-draft" data-id="${v.id}">Edit</button> `;
                    actionBtns += `<button class="pub-btn pub-btn-sm pub-btn-secondary btn-validate-ver" data-id="${v.id}">Validate</button> `;
                    actionBtns += `<button class="pub-btn pub-btn-sm pub-btn-secondary btn-diff-ver" data-id="${v.id}">Diff</button> `;
                    actionBtns += `<button class="pub-btn pub-btn-sm pub-btn-secondary btn-submit-approval" data-id="${v.id}">Submit</button> `;
                    actionBtns += `<button class="pub-btn pub-btn-sm pub-btn-primary btn-publish-ver" data-id="${v.id}">Publish</button> `;
                } else if (status === 'PENDING_APPROVAL') {
                    actionBtns += `<button class="pub-btn pub-btn-sm pub-btn-success btn-open-approve" data-id="${v.id}">Approve</button> `;
                    actionBtns += `<button class="pub-btn pub-btn-sm pub-btn-danger btn-open-reject" data-id="${v.id}">Reject</button> `;
                    actionBtns += `<button class="pub-btn pub-btn-sm pub-btn-secondary btn-diff-ver" data-id="${v.id}">Diff</button> `;
                } else if (status === 'SCHEDULED') {
                    actionBtns += `<button class="pub-btn pub-btn-sm pub-btn-danger btn-cancel-sched" data-id="${v.id}">Cancel Schedule</button> `;
                    actionBtns += `<button class="pub-btn pub-btn-sm pub-btn-primary btn-publish-ver" data-id="${v.id}">Publish Now</button> `;
                } else if (status === 'PUBLISHED') {
                    actionBtns += `<button class="pub-btn pub-btn-sm pub-btn-secondary btn-clone-ver" data-id="${v.id}">Clone into Draft</button> `;
                    actionBtns += `<button class="pub-btn pub-btn-sm pub-btn-secondary btn-deprecate-ver" data-id="${v.id}">Deprecate</button> `;
                    actionBtns += `<button class="pub-btn pub-btn-sm pub-btn-danger btn-open-retire" data-id="${v.id}">Retire</button> `;
                } else {
                    actionBtns += `<button class="pub-btn pub-btn-sm pub-btn-secondary btn-clone-ver" data-id="${v.id}">Clone</button> `;
                }

                tr.innerHTML = `
                    <td><strong>v${v.versionNumber}</strong></td>
                    <td>${v.name}</td>
                    <td>${statusBadge}</td>
                    <td>${v.currency || 'INR'} ${v.price} / ${v.billingInterval}</td>
                    <td>${v.trialPeriodDays ? v.trialPeriodDays + ' days' : 'None'}</td>
                    <td>${v.approvedBy || '-'}</td>
                    <td>${v.scheduledPublishAt ? new Date(v.scheduledPublishAt).toLocaleString() : '-'}</td>
                    <td><div style="display:flex; gap:6px; flex-wrap:wrap;">${actionBtns}</div></td>
                `;
                tbody.appendChild(tr);
            });

            // Bind actions
            bindVersionActionListeners();
        } catch (err) {
            console.error('Failed to load plan versions:', err);
            showToast('Failed to load versions: ' + err.message, 'error');
        }
    }

    function bindVersionActionListeners() {
        document.querySelectorAll('.btn-edit-draft').forEach(btn => {
            btn.addEventListener('click', () => loadDraftInEditor(btn.getAttribute('data-id')));
        });
        document.querySelectorAll('.btn-validate-ver').forEach(btn => {
            btn.addEventListener('click', () => triggerValidation(btn.getAttribute('data-id')));
        });
        document.querySelectorAll('.btn-diff-ver').forEach(btn => {
            btn.addEventListener('click', () => triggerDiffPreview(btn.getAttribute('data-id')));
        });
        document.querySelectorAll('.btn-submit-approval').forEach(btn => {
            btn.addEventListener('click', () => triggerSubmitApproval(btn.getAttribute('data-id')));
        });
        document.querySelectorAll('.btn-open-approve').forEach(btn => {
            btn.addEventListener('click', () => {
                selectedVersionId = btn.getAttribute('data-id');
                openModal('modal-approve');
            });
        });
        document.querySelectorAll('.btn-open-reject').forEach(btn => {
            btn.addEventListener('click', () => {
                selectedVersionId = btn.getAttribute('data-id');
                openModal('modal-reject');
            });
        });
        document.querySelectorAll('.btn-publish-ver').forEach(btn => {
            btn.addEventListener('click', () => triggerImmediatePublish(btn.getAttribute('data-id')));
        });
        document.querySelectorAll('.btn-cancel-sched').forEach(btn => {
            btn.addEventListener('click', () => triggerCancelSchedule(btn.getAttribute('data-id')));
        });
        document.querySelectorAll('.btn-deprecate-ver').forEach(btn => {
            btn.addEventListener('click', () => triggerDeprecate(btn.getAttribute('data-id')));
        });
        document.querySelectorAll('.btn-open-retire').forEach(btn => {
            btn.addEventListener('click', () => openRetireModal(btn.getAttribute('data-id')));
        });
        document.querySelectorAll('.btn-clone-ver').forEach(btn => {
            btn.addEventListener('click', () => triggerClone(btn.getAttribute('data-id')));
        });
    }

    // 3. Draft Editor Functions
    async function loadDraftInEditor(versionId) {
        try {
            const v = await PublishingApi.getPlanVersion(versionId);
            activeDraftVersionId = v.id;

            document.getElementById('draft-version-id').value = v.id;
            document.getElementById('draft-plan-id').value = v.planId;
            document.getElementById('draft-name').value = v.name || '';
            document.getElementById('draft-currency').value = v.currency || 'INR';
            document.getElementById('draft-price').value = v.price || 0;
            document.getElementById('draft-interval').value = v.billingInterval || 'MONTHLY';
            document.getElementById('draft-trial').value = v.trialPeriodDays || 0;
            document.getElementById('draft-change-summary').value = v.changeSummary || '';

            if (v.features) {
                document.getElementById('draft-features').value = typeof v.features === 'string' ? v.features : JSON.stringify(v.features);
            } else {
                document.getElementById('draft-features').value = '';
            }

            if (v.limits) {
                document.getElementById('draft-limits').value = typeof v.limits === 'string' ? v.limits : JSON.stringify(v.limits);
            } else {
                document.getElementById('draft-limits').value = '';
            }

            document.getElementById('draft-editor-validation-box').innerHTML = '';
            switchTab('tab-editor');
            showToast(`Loaded draft version v${v.versionNumber} in editor`, 'info');
        } catch (err) {
            showToast('Failed to load draft in editor: ' + err.message, 'error');
        }
    }

    document.getElementById('btn-save-draft').addEventListener('click', async () => {
        const versionId = document.getElementById('draft-version-id').value;
        if (!versionId) {
            showToast('No active draft version selected', 'error');
            return;
        }

        let parsedFeatures = null;
        const featuresText = document.getElementById('draft-features').value.trim();
        if (featuresText) {
            try {
                parsedFeatures = JSON.parse(featuresText);
            } catch (e) {
                parsedFeatures = featuresText.split(',').map(s => s.trim());
            }
        }

        let parsedLimits = null;
        const limitsText = document.getElementById('draft-limits').value.trim();
        if (limitsText) {
            try {
                parsedLimits = JSON.parse(limitsText);
            } catch (e) {
                showToast('Limits must be valid JSON: ' + e.message, 'error');
                return;
            }
        }

        const payload = {
            name: document.getElementById('draft-name').value.trim(),
            currency: document.getElementById('draft-currency').value,
            price: parseFloat(document.getElementById('draft-price').value),
            billingInterval: document.getElementById('draft-interval').value,
            trialPeriodDays: parseInt(document.getElementById('draft-trial').value, 10) || 0,
            changeSummary: document.getElementById('draft-change-summary').value.trim(),
            features: parsedFeatures,
            featureLimits: parsedLimits
        };

        try {
            await PublishingApi.updateDraftVersion(versionId, payload);
            showToast('Draft version saved successfully', 'success');
            await triggerValidation(versionId);
        } catch (err) {
            showToast('Failed to save draft: ' + err.message, 'error');
        }
    });

    document.getElementById('btn-validate-draft').addEventListener('click', () => {
        const versionId = document.getElementById('draft-version-id').value;
        if (versionId) triggerValidation(versionId);
        else showToast('Please select or save a draft version first', 'error');
    });

    async function triggerValidation(versionId) {
        try {
            const res = await PublishingApi.validateDraft(versionId);
            const box = document.getElementById('draft-editor-validation-box');
            if (!box) return;

            if (res.valid) {
                box.innerHTML = `
                    <div class="pub-warning-box" style="background:var(--pub-success-bg); border-color:var(--pub-success); color:#6EE7B7;">
                        <strong>Validation Passed:</strong> Version configuration is structurally complete, price is non-negative, and currency is valid.
                    </div>
                `;
                showToast('Draft validation passed. State updated to VALIDATED.', 'success');
            } else {
                let issuesHtml = res.issues.map(i => `<li><strong>${i.field}:</strong> ${i.message}</li>`).join('');
                box.innerHTML = `
                    <div class="pub-warning-box" style="background:var(--pub-danger-bg); border-color:var(--pub-danger); color:#FCA5A5;">
                        <strong>Validation Errors (${res.issues.length}):</strong>
                        <ul style="margin:6px 0 0 0; padding-left:20px;">${issuesHtml}</ul>
                    </div>
                `;
                showToast('Draft has validation errors. Fix issues before publication.', 'error');
            }

            if (selectedPlanId) loadPlanVersions(selectedPlanId);
        } catch (err) {
            showToast('Validation failed: ' + err.message, 'error');
        }
    }

    // 4. Diff & Preview Functions
    async function triggerDiffPreview(draftVersionId) {
        try {
            const diff = await PublishingApi.previewDiff(draftVersionId);
            if (!diff) return;

            document.getElementById('diff-financial-text').innerHTML = `
                <strong>Authoritative Commercial Impact:</strong> ${diff.financialImpactSummary}
            `;

            const warningsBox = document.getElementById('diff-warnings-box');
            warningsBox.innerHTML = '';
            if (diff.warnings && diff.warnings.length > 0) {
                diff.warnings.forEach(w => {
                    const el = document.createElement('div');
                    el.className = 'pub-warning-box';
                    el.textContent = w;
                    warningsBox.appendChild(el);
                });
            }

            // Published version side
            document.getElementById('diff-pub-version').textContent = diff.hasPublishedVersion ? `v${diff.publishedVersionNumber}` : 'None';
            document.getElementById('diff-pub-price').textContent = diff.hasPublishedVersion ? `${diff.currentCurrency} ${diff.currentPrice}` : '-';
            document.getElementById('diff-pub-currency').textContent = diff.hasPublishedVersion ? diff.currentCurrency : '-';
            document.getElementById('diff-pub-interval').textContent = diff.hasPublishedVersion ? diff.currentInterval : '-';
            document.getElementById('diff-pub-trial').textContent = diff.hasPublishedVersion ? `${diff.currentTrialDays || 0} days` : '-';

            // Proposed draft side
            document.getElementById('diff-draft-version').textContent = `v${diff.draftVersionNumber}`;
            const priceEl = document.getElementById('diff-draft-price');
            priceEl.textContent = `${diff.proposedCurrency} ${diff.proposedPrice}`;
            if (diff.priceChanged) priceEl.className = 'pub-diff-highlight';
            else priceEl.className = '';

            document.getElementById('diff-draft-currency').textContent = diff.proposedCurrency;
            document.getElementById('diff-draft-interval').textContent = diff.proposedInterval;
            document.getElementById('diff-draft-trial').textContent = `${diff.proposedTrialDays || 0} days`;

            // Features diff
            const addedUl = document.getElementById('diff-added-features');
            addedUl.innerHTML = '';
            if (diff.addedFeatures && diff.addedFeatures.length > 0) {
                diff.addedFeatures.forEach(f => addedUl.innerHTML += `<li>${f}</li>`);
            } else {
                addedUl.innerHTML = `<li>None</li>`;
            }

            const removedUl = document.getElementById('diff-removed-features');
            removedUl.innerHTML = '';
            if (diff.removedFeatures && diff.removedFeatures.length > 0) {
                diff.removedFeatures.forEach(f => removedUl.innerHTML += `<li>${f}</li>`);
            } else {
                removedUl.innerHTML = `<li>None</li>`;
            }

            switchTab('tab-diff');
        } catch (err) {
            showToast('Failed to generate diff preview: ' + err.message, 'error');
        }
    }

    // 5. Submit, Approve, Reject, Schedule, Publish Actions
    async function triggerSubmitApproval(versionId) {
        const notes = prompt('Enter change notes for submission:');
        if (notes === null) return;
        try {
            await PublishingApi.submitForApproval(versionId, notes);
            showToast('Draft version submitted for approval', 'success');
            if (selectedPlanId) loadPlanVersions(selectedPlanId);
        } catch (err) {
            showToast('Failed to submit: ' + err.message, 'error');
        }
    }

    document.getElementById('btn-confirm-approve').addEventListener('click', async () => {
        if (!selectedVersionId) return;
        const notes = document.getElementById('approve-notes').value.trim();
        try {
            await PublishingApi.approveVersion(selectedVersionId, notes);
            closeModal('modal-approve');
            showToast('Plan version approved for publication', 'success');
            if (selectedPlanId) loadPlanVersions(selectedPlanId);
            loadScheduledAndApprovals();
        } catch (err) {
            showToast('Approval rejected: ' + err.message, 'error');
        }
    });

    document.getElementById('btn-confirm-reject').addEventListener('click', async () => {
        if (!selectedVersionId) return;
        const reason = document.getElementById('reject-reason').value.trim();
        if (!reason) {
            showToast('Rejection reason is required', 'error');
            return;
        }
        try {
            await PublishingApi.rejectVersion(selectedVersionId, reason);
            closeModal('modal-reject');
            showToast('Plan version rejected and reverted to DRAFT', 'info');
            if (selectedPlanId) loadPlanVersions(selectedPlanId);
            loadScheduledAndApprovals();
        } catch (err) {
            showToast('Rejection failed: ' + err.message, 'error');
        }
    });

    async function triggerImmediatePublish(versionId) {
        if (!confirm('Are you sure you want to publish this plan version immediately? Active terms will become immutable and live in the public catalog.')) return;
        try {
            await PublishingApi.publishImmediately(versionId);
            showToast('Plan version published successfully! Catalog cache invalidated.', 'success');
            if (selectedPlanId) loadPlanVersions(selectedPlanId);
            loadOverview();
        } catch (err) {
            showToast('Publication failed: ' + err.message, 'error');
        }
    }

    async function triggerCancelSchedule(versionId) {
        if (!confirm('Cancel scheduled publication for this version?')) return;
        try {
            await PublishingApi.cancelScheduledPublication(versionId, 'Cancelled by operator');
            showToast('Scheduled publication cancelled', 'info');
            if (selectedPlanId) loadPlanVersions(selectedPlanId);
            loadScheduledAndApprovals();
        } catch (err) {
            showToast('Failed to cancel schedule: ' + err.message, 'error');
        }
    }

    async function triggerDeprecate(versionId) {
        const reason = prompt('Enter reason for deprecation:');
        if (reason === null) return;
        try {
            await PublishingApi.deprecateVersion(versionId, reason);
            showToast('Plan version deprecated. Hidden from new checkouts; existing subscribers preserved.', 'info');
            if (selectedPlanId) loadPlanVersions(selectedPlanId);
            loadOverview();
        } catch (err) {
            showToast('Deprecation failed: ' + err.message, 'error');
        }
    }

    async function openRetireModal(versionId) {
        selectedVersionId = versionId;
        if (!selectedPlanId) return;

        try {
            const impact = await PublishingApi.getRetirementImpact(selectedPlanId);
            const summaryBox = document.getElementById('retire-impact-summary');
            const summaryText = document.getElementById('retire-impact-text');
            const recList = document.getElementById('retire-recommendations-list');

            summaryText.innerHTML = `
                <strong>Active Subscriptions Found: ${impact.activeSubscriptionsCount}</strong><br>
                ${impact.message}
            `;
            recList.innerHTML = '';
            impact.migrationRecommendations.forEach(r => recList.innerHTML += `<li>${r}</li>`);

            openModal('modal-retire');
        } catch (err) {
            showToast('Failed to assess retirement impact: ' + err.message, 'error');
        }
    }

    document.getElementById('btn-confirm-retire').addEventListener('click', async () => {
        if (!selectedVersionId) return;
        const reason = document.getElementById('retire-reason').value.trim();
        if (!reason) {
            showToast('Retirement justification is required', 'error');
            return;
        }

        try {
            await PublishingApi.retireVersion(selectedVersionId, reason);
            closeModal('modal-retire');
            showToast('Plan version retired successfully', 'success');
            if (selectedPlanId) loadPlanVersions(selectedPlanId);
            loadOverview();
        } catch (err) {
            showToast('Retirement failed: ' + err.message, 'error');
        }
    });

    async function triggerClone(versionId) {
        const reason = prompt('Enter change summary for new draft version:', 'Cloned from version ' + versionId);
        if (reason === null) return;
        try {
            const cloned = await PublishingApi.cloneVersionAsDraft(versionId, reason);
            showToast(`Created draft v${cloned.versionNumber} successfully`, 'success');
            if (selectedPlanId) loadPlanVersions(selectedPlanId);
        } catch (err) {
            showToast('Failed to clone version: ' + err.message, 'error');
        }
    }

    // 6. Scheduled Releases & Approvals Queue
    async function loadScheduledAndApprovals() {
        try {
            const overview = await PublishingApi.getOverview();
            const plans = await PublishingApi.getPlans();
            const tbody = document.getElementById('tbody-approvals-queue');
            tbody.innerHTML = '';

            let count = 0;
            for (const plan of plans) {
                const versions = await PublishingApi.getPlanVersions(plan.id);
                for (const v of versions) {
                    if (v.status === 'PENDING_APPROVAL' || v.status === 'SCHEDULED') {
                        count++;
                        const tr = document.createElement('tr');
                        const statusBadge = `<span class="pub-badge pub-badge-${v.status.toLowerCase()}">${v.status}</span>`;
                        tr.innerHTML = `
                            <td><strong>${v.planCode}</strong></td>
                            <td>v${v.versionNumber}</td>
                            <td>${v.currency || 'INR'} ${v.price} / ${v.billingInterval}</td>
                            <td>${v.createdBy || '-'}</td>
                            <td>${statusBadge}</td>
                            <td>${v.scheduledPublishAt ? new Date(v.scheduledPublishAt).toLocaleString() : '-'}</td>
                            <td>
                                ${v.status === 'PENDING_APPROVAL'
                                    ? `<button class="pub-btn pub-btn-sm pub-btn-success btn-open-approve" data-id="${v.id}">Approve</button>
                                       <button class="pub-btn pub-btn-sm pub-btn-danger btn-open-reject" data-id="${v.id}">Reject</button>`
                                    : `<button class="pub-btn pub-btn-sm pub-btn-danger btn-cancel-sched" data-id="${v.id}">Cancel</button>`}
                            </td>
                        `;
                        tbody.appendChild(tr);
                    }
                }
            }

            if (count === 0) {
                tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; color: var(--pub-text-muted);">No pending approvals or scheduled releases.</td></tr>`;
            } else {
                bindVersionActionListeners();
            }
        } catch (err) {
            console.error('Failed to load approvals queue:', err);
        }
    }

    document.getElementById('btn-trigger-scheduled-worker').addEventListener('click', async () => {
        try {
            await PublishingApi.executeDueScheduled();
            showToast('Executed due scheduled publications worker', 'success');
            loadOverview();
            loadScheduledAndApprovals();
        } catch (err) {
            showToast('Worker execution failed: ' + err.message, 'error');
        }
    });

    // 7. Centralized Billing Configuration
    async function loadBillingConfig() {
        try {
            const cfg = await PublishingApi.getConfiguration();
            if (!cfg) return;

            document.getElementById('cfg-default-currency').value = cfg.defaultCurrency || 'INR';
            document.getElementById('cfg-supported-currencies').value = (cfg.supportedCurrencies || ['INR', 'USD', 'EUR', 'GBP']).join(',');
            document.getElementById('cfg-approval-required').value = cfg.approvalRequiredForPublication ? 'true' : 'false';
            document.getElementById('cfg-allow-self-approval').value = cfg.allowSelfApproval ? 'true' : 'false';
            document.getElementById('cfg-max-scheduling-days').value = cfg.maxSchedulingDaysAhead || 90;
            document.getElementById('cfg-grace-period-days').value = cfg.gracePeriodDays || 7;
            document.getElementById('cfg-dunning-retry-count').value = cfg.dunningMaxRetryCount || 4;
            document.getElementById('cfg-public-checkout').value = cfg.publicCheckoutEnabled ? 'true' : 'false';
        } catch (err) {
            showToast('Failed to load configuration: ' + err.message, 'error');
        }
    }

    document.getElementById('btn-save-billing-config').addEventListener('click', async (e) => {
        e.preventDefault();
        const reason = document.getElementById('cfg-change-reason').value.trim();
        if (!reason) {
            showToast('Audit trail change reason is required', 'error');
            return;
        }

        const payload = {
            defaultCurrency: document.getElementById('cfg-default-currency').value.trim(),
            supportedCurrencies: document.getElementById('cfg-supported-currencies').value.split(',').map(s => s.trim().toUpperCase()),
            approvalRequiredForPublication: document.getElementById('cfg-approval-required').value === 'true',
            allowSelfApproval: document.getElementById('cfg-allow-self-approval').value === 'true',
            maxSchedulingDaysAhead: parseInt(document.getElementById('cfg-max-scheduling-days').value, 10),
            gracePeriodDays: parseInt(document.getElementById('cfg-grace-period-days').value, 10),
            dunningMaxRetryCount: parseInt(document.getElementById('cfg-dunning-retry-count').value, 10),
            publicCheckoutEnabled: document.getElementById('cfg-public-checkout').value === 'true',
            changeReason: reason
        };

        try {
            await PublishingApi.updateConfiguration(payload);
            showToast('Billing configuration updated and audited successfully', 'success');
            document.getElementById('cfg-change-reason').value = '';
        } catch (err) {
            showToast('Failed to update configuration: ' + err.message, 'error');
        }
    });

    document.getElementById('btn-refresh-data').addEventListener('click', () => {
        loadOverview();
        showToast('Refreshed console data', 'info');
    });

    // Initial Load
    loadOverview();
});
