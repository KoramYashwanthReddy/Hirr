/**
 * HirrApp Module 22: Disposable Email Detection & Suspicious Account Screening UI Controller
 */
(function () {
    'use strict';

    // State
    const state = {
        activeTab: 'tab-screenings',
        companyId: 1, // Default active company context
        screenings: [],
        domains: [],
        findings: []
    };

    // DOM Elements
    let kpiTotalScreenings, kpiClearCount, kpiReviewCount, kpiElevatedCount, kpiDisposableCount, kpiUnverifiedCount;
    let screeningsTableBody, domainRegistryTableBody, findingsListContainer;
    let inspectorInput, btnInspectDomain, inspectorResultContainer, inspectorBadge, inspectorDetails;
    let screenTargetId, screeningSubjectType, btnRunScreening, filterClassification;
    let domainSearchInput, btnSearchDomain, btnOpenAddDomainModal;
    let detailModal, modalTitle, modalBody, btnCloseModal;
    let domainModal, domainModalTitle, domainForm, formDomain, formClassification, formNotes, btnCloseDomainModal, btnCancelDomain;

    function initElements() {
        kpiTotalScreenings = document.getElementById('kpiTotalScreenings');
        kpiClearCount = document.getElementById('kpiClearCount');
        kpiReviewCount = document.getElementById('kpiReviewCount');
        kpiElevatedCount = document.getElementById('kpiElevatedCount');
        kpiDisposableCount = document.getElementById('kpiDisposableCount');
        kpiUnverifiedCount = document.getElementById('kpiUnverifiedCount');

        screeningsTableBody = document.getElementById('screeningsTableBody');
        domainRegistryTableBody = document.getElementById('domainRegistryTableBody');
        findingsListContainer = document.getElementById('findingsListContainer');

        inspectorInput = document.getElementById('inspectorInput');
        btnInspectDomain = document.getElementById('btnInspectDomain');
        inspectorResultContainer = document.getElementById('inspectorResultContainer');
        inspectorBadge = document.getElementById('inspectorBadge');
        inspectorDetails = document.getElementById('inspectorDetails');

        screenTargetId = document.getElementById('screenTargetId');
        screeningSubjectType = document.getElementById('screeningSubjectType');
        btnRunScreening = document.getElementById('btnRunScreening');
        filterClassification = document.getElementById('filterClassification');

        domainSearchInput = document.getElementById('domainSearchInput');
        btnSearchDomain = document.getElementById('btnSearchDomain');
        btnOpenAddDomainModal = document.getElementById('btnOpenAddDomainModal');

        detailModal = document.getElementById('detailModal');
        modalTitle = document.getElementById('modalTitle');
        modalBody = document.getElementById('modalBody');
        btnCloseModal = document.getElementById('btnCloseModal');

        domainModal = document.getElementById('domainModal');
        domainModalTitle = document.getElementById('domainModalTitle');
        domainForm = document.getElementById('domainForm');
        formDomain = document.getElementById('formDomain');
        formClassification = document.getElementById('formClassification');
        formNotes = document.getElementById('formNotes');
        btnCloseDomainModal = document.getElementById('btnCloseDomainModal');
        btnCancelDomain = document.getElementById('btnCancelDomain');
    }

    // Utility: Safe HTML Escaping
    function escapeHtml(str) {
        if (str === null || str === undefined) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }

    // Utility: Date Formatting
    function formatDateTime(dtStr) {
        if (!dtStr) return '-';
        try {
            const d = new Date(dtStr);
            return d.toLocaleString();
        } catch (_) {
            return String(dtStr);
        }
    }

    // Utility: Status Pill Class
    function getClassificationPill(classification) {
        switch (classification) {
            case 'CLEAR':
                return '<span class="status-pill status-clear">CLEAR</span>';
            case 'REVIEW_RECOMMENDED':
                return '<span class="status-pill status-review">REVIEW RECOMMENDED</span>';
            case 'ELEVATED_CONCERN':
                return '<span class="status-pill status-elevated">ELEVATED CONCERN</span>';
            case 'INCONCLUSIVE':
            default:
                return `<span class="status-pill status-inconclusive">${escapeHtml(classification || 'UNKNOWN')}</span>`;
        }
    }

    function initTabs() {
        const tabs = document.querySelectorAll('.tab-btn');
        tabs.forEach(tab => {
            tab.addEventListener('click', () => {
                const targetTabId = tab.getAttribute('data-tab');
                tabs.forEach(t => {
                    t.classList.remove('active');
                    t.setAttribute('aria-selected', 'false');
                });
                tab.classList.add('active');
                tab.setAttribute('aria-selected', 'true');

                document.querySelectorAll('.tab-panel').forEach(panel => {
                    panel.classList.remove('active');
                    panel.hidden = true;
                });

                const targetPanel = document.getElementById(targetTabId);
                if (targetPanel) {
                    targetPanel.classList.add('active');
                    targetPanel.hidden = false;
                }
                state.activeTab = targetTabId;

                if (targetTabId === 'tab-domain-registry' && state.domains.length === 0) {
                    loadDomainRegistry();
                }
            });
        });
    }

    async function loadCompanyOverview() {
        if (typeof emailScreeningApi === 'undefined') return;
        try {
            const overview = await emailScreeningApi.getCompanyOverview(state.companyId);
            if (overview) {
                if (kpiTotalScreenings) kpiTotalScreenings.textContent = overview.totalScreeningsCount || 0;
                if (kpiClearCount) kpiClearCount.textContent = overview.clearScreeningsCount || 0;
                if (kpiReviewCount) kpiReviewCount.textContent = overview.reviewRecommendedCount || 0;
                if (kpiElevatedCount) kpiElevatedCount.textContent = overview.elevatedConcernCount || 0;
                if (kpiDisposableCount) kpiDisposableCount.textContent = overview.disposableEmailCount || 0;
                if (kpiUnverifiedCount) kpiUnverifiedCount.textContent = overview.unverifiedAccountCount || 0;
            }
        } catch (err) {
            console.warn('Could not load company overview metrics:', err);
        }
    }

    async function runScreening() {
        const targetId = screenTargetId.value.trim();
        if (!targetId) {
            alert('Please enter an Account or Candidate ID to screen.');
            return;
        }

        const type = screeningSubjectType.value;
        btnRunScreening.disabled = true;
        btnRunScreening.textContent = 'Screening...';

        try {
            let result;
            if (type === 'ACCOUNT') {
                result = await emailScreeningApi.screenAccount(targetId, { companyId: state.companyId });
            } else {
                result = await emailScreeningApi.screenCandidate(targetId, { companyId: state.companyId });
            }

            if (result) {
                state.screenings.unshift(result);
                if (result.findings && result.findings.length > 0) {
                    state.findings.unshift(...result.findings);
                }
                renderScreeningsTable();
                renderFindingsList();
                loadCompanyOverview();
            }
        } catch (err) {
            alert('Screening error: ' + (err.message || 'Unknown error'));
        } finally {
            btnRunScreening.disabled = false;
            btnRunScreening.textContent = 'Run Account Screening';
        }
    }

    function renderScreeningsTable() {
        if (!screeningsTableBody) return;
        const filter = filterClassification ? filterClassification.value : '';

        const filtered = state.screenings.filter(s => {
            if (!filter) return true;
            return s.overallClassification === filter;
        });

        if (filtered.length === 0) {
            screeningsTableBody.innerHTML = `
                <tr>
                    <td colspan="8" class="text-center empty-state">No screening records found. Run a screening check above.</td>
                </tr>
            `;
            return;
        }

        screeningsTableBody.innerHTML = filtered.map((s, idx) => {
            const findingsCount = s.findings ? s.findings.length : (s.totalFindingsCount || 0);
            return `
                <tr>
                    <td><code>${escapeHtml(s.screeningReference)}</code></td>
                    <td><span class="badge badge-secondary">${escapeHtml(s.subjectType)} #${escapeHtml(s.subjectId)}</span></td>
                    <td>
                        <div><strong>${escapeHtml(s.subjectEmail || '-')}</strong></div>
                        <small class="text-muted">${escapeHtml(s.normalizedDomain || 'No domain')}</small>
                    </td>
                    <td><span class="status-pill status-clear">${escapeHtml(s.screeningStatus || 'COMPLETED')}</span></td>
                    <td>${getClassificationPill(s.overallClassification)}</td>
                    <td><span class="badge ${findingsCount > 0 ? 'badge-primary' : 'badge-outline'}">${findingsCount} signal(s)</span></td>
                    <td>${formatDateTime(s.screenedAt)}</td>
                    <td>
                        <button class="btn btn-secondary btn-sm" onclick="window.viewScreeningDetails(${idx})">View</button>
                    </td>
                </tr>
            `;
        }).join('');
    }

    async function inspectDomain() {
        const input = inspectorInput.value.trim();
        if (!input) {
            alert('Please enter an email address or domain name to inspect.');
            return;
        }

        btnInspectDomain.disabled = true;
        btnInspectDomain.textContent = 'Inspecting...';

        try {
            const isEmail = input.includes('@');
            const payload = isEmail ? { email: input } : { domain: input };
            const result = await emailScreeningApi.checkEmailDomain(payload);

            if (result) {
                inspectorResultContainer.style.display = 'block';
                inspectorBadge.innerHTML = getClassificationPill(result.classification);
                inspectorDetails.innerHTML = `
                    <p><strong>Extracted Domain:</strong> <code>${escapeHtml(result.domain)}</code></p>
                    <p><strong>Classification:</strong> ${escapeHtml(result.classification)}</p>
                    <p><strong>Intelligence Source:</strong> ${escapeHtml(result.sourceType)} (${escapeHtml(result.sourceReference || 'SYSTEM')})</p>
                    <p><strong>Active in Engine:</strong> ${result.active ? 'Yes' : 'No'}</p>
                    <p><strong>Explanation:</strong> ${escapeHtml(result.explanation || '-')}</p>
                    <p><strong>Last Checked:</strong> ${formatDateTime(result.lastCheckedAt)}</p>
                `;
            }
        } catch (err) {
            alert('Inspection failed: ' + (err.message || 'Unknown error'));
        } finally {
            btnInspectDomain.disabled = false;
            btnInspectDomain.textContent = 'Inspect Intelligence';
        }
    }

    async function loadDomainRegistry() {
        if (!domainRegistryTableBody) return;
        const query = domainSearchInput ? domainSearchInput.value.trim() : '';

        try {
            const pageData = await emailScreeningApi.getDomainClassifications(query);
            const list = pageData && pageData.content ? pageData.content : (Array.isArray(pageData) ? pageData : []);
            state.domains = list;

            if (list.length === 0) {
                domainRegistryTableBody.innerHTML = `
                    <tr>
                        <td colspan="8" class="text-center empty-state">No domain classifications found matching query.</td>
                    </tr>
                `;
                return;
            }

            domainRegistryTableBody.innerHTML = list.map(d => `
                <tr>
                    <td><strong>${escapeHtml(d.domain)}</strong></td>
                    <td>${getClassificationPill(d.classification)}</td>
                    <td><code>${escapeHtml(d.sourceType)}</code></td>
                    <td><small>${escapeHtml(d.sourceReference || '-')}</small></td>
                    <td>${d.active ? '<span class="status-pill status-clear">ACTIVE</span>' : '<span class="status-pill status-inconclusive">INACTIVE</span>'}</td>
                    <td>${formatDateTime(d.lastCheckedAt)}</td>
                    <td>${escapeHtml(d.notes || '-')}</td>
                    <td>
                        <button class="btn btn-secondary btn-sm" onclick="window.toggleDomainActive(${d.id}, ${!d.active})">
                            ${d.active ? 'Deactivate' : 'Activate'}
                        </button>
                    </td>
                </tr>
            `).join('');
        } catch (err) {
            domainRegistryTableBody.innerHTML = `
                <tr>
                    <td colspan="8" class="text-center error-state">Failed to load domain intelligence: ${escapeHtml(err.message)}</td>
                </tr>
            `;
        }
    }

    function renderFindingsList() {
        if (!findingsListContainer) return;
        if (state.findings.length === 0) {
            findingsListContainer.innerHTML = '<div class="empty-state">No individual findings recorded yet. Run a screening to view findings.</div>';
            return;
        }

        findingsListContainer.innerHTML = state.findings.map(f => {
            const cardClass = f.confidenceLevel === 'HIGH' ? 'elevated' : 'review';
            return `
                <div class="finding-card ${cardClass}">
                    <div class="finding-header">
                        <span class="finding-title"><code>${escapeHtml(f.reasonCode)}</code></span>
                        <span class="badge ${f.confidenceLevel === 'HIGH' ? 'badge-primary' : 'badge-outline'}">${escapeHtml(f.confidenceLevel)} CONFIDENCE</span>
                    </div>
                    <div class="finding-explanation">${escapeHtml(f.explanation)}</div>
                    <div class="finding-meta">
                        <span><strong>Evidence:</strong> ${escapeHtml(f.evidenceReference || '-')}</span>
                        <span><strong>Category:</strong> ${escapeHtml(f.evidenceCategory || '-')}</span>
                        <span><strong>Source:</strong> ${escapeHtml(f.sourceReference || '-')}</span>
                        <span><strong>Detected:</strong> ${formatDateTime(f.detectedAt)}</span>
                    </div>
                </div>
            `;
        }).join('');
    }

    // Modal Details Window
    window.viewScreeningDetails = function (index) {
        const item = state.screenings[index];
        if (!item || !detailModal) return;

        modalTitle.textContent = `Screening Case: ${item.screeningReference}`;
        modalBody.innerHTML = `
            <div style="margin-bottom: 16px;">
                <p><strong>Subject:</strong> ${escapeHtml(item.subjectType)} #${escapeHtml(item.subjectId)}</p>
                <p><strong>Email Address:</strong> ${escapeHtml(item.subjectEmail || '-')}</p>
                <p><strong>Domain:</strong> <code>${escapeHtml(item.normalizedDomain || '-')}</code></p>
                <p><strong>Classification:</strong> ${getClassificationPill(item.overallClassification)}</p>
                <p><strong>Rule Version:</strong> <code>${escapeHtml(item.ruleVersion || 'v1.0.0')}</code></p>
                <p><strong>Screened At:</strong> ${formatDateTime(item.screenedAt)}</p>
                <p><strong>Summary Outcome:</strong> ${escapeHtml(item.summaryOutcome || '-')}</p>
            </div>
            <h4>Atomic Findings (${item.findings ? item.findings.length : 0})</h4>
            <div style="max-height: 200px; overflow-y: auto; background: #f8fafc; padding: 12px; border-radius: 6px; margin-bottom: 16px;">
                ${item.findings && item.findings.length > 0 ? item.findings.map(f => `
                    <div style="border-bottom: 1px solid #e2e8f0; padding: 6px 0;">
                        <div><strong>${escapeHtml(f.reasonCode)}</strong> (${escapeHtml(f.confidenceLevel)})</div>
                        <div style="font-size: 12px; color: #475569;">${escapeHtml(f.explanation)}</div>
                    </div>
                `).join('') : '<div style="color: #94a3b8; font-size: 13px;">No negative findings identified. Clean account signals.</div>'}
            </div>
            <h4>Raw Evidence JSON</h4>
            <pre style="background: #0f172a; color: #38bdf8; padding: 12px; border-radius: 6px; font-size: 12px; overflow-x: auto;">${escapeHtml(JSON.stringify(item, null, 2))}</pre>
        `;
        detailModal.style.display = 'flex';
    };

    window.toggleDomainActive = async function (id, newActive) {
        try {
            await emailScreeningApi.updateDomainClassification(id, { active: newActive });
            loadDomainRegistry();
        } catch (err) {
            alert('Failed to update domain: ' + (err.message || 'Error'));
        }
    };

    function initListeners() {
        if (btnRunScreening) {
            btnRunScreening.addEventListener('click', runScreening);
        }
        if (filterClassification) {
            filterClassification.addEventListener('change', renderScreeningsTable);
        }
        if (btnInspectDomain) {
            btnInspectDomain.addEventListener('click', inspectDomain);
        }
        if (btnSearchDomain) {
            btnSearchDomain.addEventListener('click', loadDomainRegistry);
        }
        if (domainSearchInput) {
            domainSearchInput.addEventListener('keyup', (e) => {
                if (e.key === 'Enter') loadDomainRegistry();
            });
        }
        if (btnOpenAddDomainModal) {
            btnOpenAddDomainModal.addEventListener('click', () => {
                if (domainModal) {
                    domainForm.reset();
                    domainModal.style.display = 'flex';
                }
            });
        }
        if (btnCloseDomainModal) {
            btnCloseDomainModal.addEventListener('click', () => {
                if (domainModal) domainModal.style.display = 'none';
            });
        }
        if (btnCancelDomain) {
            btnCancelDomain.addEventListener('click', () => {
                if (domainModal) domainModal.style.display = 'none';
            });
        }
        if (domainForm) {
            domainForm.addEventListener('submit', async (e) => {
                e.preventDefault();
                const domain = formDomain.value.trim();
                const classification = formClassification.value;
                const notes = formNotes.value.trim();
                try {
                    await emailScreeningApi.createDomainClassification({ domain, classification, notes });
                    domainModal.style.display = 'none';
                    loadDomainRegistry();
                } catch (err) {
                    alert('Failed to add domain entry: ' + (err.message || 'Error'));
                }
            });
        }
        if (btnCloseModal) {
            btnCloseModal.addEventListener('click', () => {
                if (detailModal) detailModal.style.display = 'none';
            });
        }
        window.addEventListener('click', (e) => {
            if (e.target === detailModal) detailModal.style.display = 'none';
            if (e.target === domainModal) domainModal.style.display = 'none';
        });
    }

    document.addEventListener('DOMContentLoaded', () => {
        initElements();
        initTabs();
        initListeners();
        loadCompanyOverview();
    });

})();

