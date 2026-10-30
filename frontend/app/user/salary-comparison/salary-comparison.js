/**
 * Salary Transparency & Offer Comparison Workspace Controller
 * HirrApp Enterprise Recruitment Platform - Module 47
 * Pure Vanilla JavaScript (ECMAScript 2022) - No frameworks
 */
(function() {
    'use strict';

    // State
    let selectedItems = []; // [{ sourceType: 'JOB_ADVERTISEMENT'|'PERSONAL_OFFER', sourceId: 123, label: '...' }]
    let currentMatrix = null;
    let savedComparisons = [];

    document.addEventListener('DOMContentLoaded', init);

    async function init() {
        bindEvents();
        parseUrlParams();

        // If URL provided initial job or offer, load and compare
        if (selectedItems.length > 0) {
            await runComparison();
        } else {
            // Load candidate's recent offers as default selection candidates
            await loadCandidateOffersForSelection();
        }
    }

    function parseUrlParams() {
        const params = new URLSearchParams(window.location.search);
        const jobId = params.get('jobId');
        const offerId = params.get('offerId');

        if (jobId) {
            selectedItems.push({
                sourceType: 'JOB_ADVERTISEMENT',
                sourceId: parseInt(jobId, 10),
                label: `Job #${jobId}`
            });
        }
        if (offerId) {
            selectedItems.push({
                sourceType: 'PERSONAL_OFFER',
                sourceId: parseInt(offerId, 10),
                label: `Offer #${offerId}`
            });
        }
    }

    function bindEvents() {
        const btnSave = document.getElementById('btn-save-comparison');
        if (btnSave) {
            btnSave.addEventListener('click', openSaveModal);
        }

        const btnLoadSaved = document.getElementById('btn-load-saved');
        if (btnLoadSaved) {
            btnLoadSaved.addEventListener('click', openSavedModal);
        }

        const btnAddRecord = document.getElementById('btn-add-record');
        if (btnAddRecord) {
            btnAddRecord.addEventListener('click', openAddRecordModal);
        }

        const modalSaveClose = document.getElementById('modal-save-close');
        if (modalSaveClose) {
            modalSaveClose.addEventListener('click', closeSaveModal);
        }

        const modalSavedClose = document.getElementById('modal-saved-close');
        if (modalSavedClose) {
            modalSavedClose.addEventListener('click', closeSavedModal);
        }

        const modalAddClose = document.getElementById('modal-add-close');
        if (modalAddClose) {
            modalAddClose.addEventListener('click', closeAddRecordModal);
        }

        const formSave = document.getElementById('form-save-comparison');
        if (formSave) {
            formSave.addEventListener('submit', handleSaveSubmit);
        }

        const formAdd = document.getElementById('form-add-record');
        if (formAdd) {
            formAdd.addEventListener('submit', handleAddRecordSubmit);
        }
    }

    async function loadCandidateOffersForSelection() {
        try {
            if (window.CandidateOffersApi && typeof window.CandidateOffersApi.getMyOffers === 'function') {
                const res = await window.CandidateOffersApi.getMyOffers(0, 5);
                if (res && res.data && res.data.content && res.data.content.length > 0) {
                    const firstOffer = res.data.content[0];
                    selectedItems.push({
                        sourceType: 'PERSONAL_OFFER',
                        sourceId: firstOffer.id,
                        label: `${firstOffer.companyName} (${firstOffer.jobTitle})`
                    });
                    if (firstOffer.jobId) {
                        selectedItems.push({
                            sourceType: 'JOB_ADVERTISEMENT',
                            sourceId: firstOffer.jobId,
                            label: `Advertised Range: ${firstOffer.jobTitle}`
                        });
                    }
                    await runComparison();
                } else {
                    renderEmptyState("Select jobs or personal offers above to begin side-by-side compensation comparison.");
                }
            } else {
                renderEmptyState("Select jobs or personal offers above to begin side-by-side compensation comparison.");
            }
        } catch (err) {
            console.warn('[SalaryComparison] Could not load candidate offers:', err);
            renderEmptyState("Select jobs or personal offers above to begin side-by-side compensation comparison.");
        }
    }

    async function runComparison() {
        renderChips();

        if (selectedItems.length === 0) {
            renderEmptyState("No items currently selected. Click 'Add Job or Offer' to compare.");
            return;
        }

        const matrixContainer = document.getElementById('comparison-matrix-container');
        if (matrixContainer) {
            matrixContainer.innerHTML = '<div style="padding:40px; text-align:center; color:#64748B;">Loading compensation comparison matrix...</div>';
        }

        try {
            const payload = selectedItems.map(item => ({
                sourceType: item.sourceType,
                sourceId: item.sourceId
            }));

            const res = await window.SalaryComparisonApi.compareCompensation(payload);
            if (res && res.data) {
                currentMatrix = res.data;
                renderMatrix(currentMatrix);
            }
        } catch (err) {
            console.error('[SalaryComparison] Error comparing compensation:', err);
            if (matrixContainer) {
                matrixContainer.innerHTML = `<div style="padding:30px; text-align:center; color:#EF4444;">
                    <strong>Could not generate comparison:</strong> ${escapeHtml(err.message || 'Error occurred')}
                </div>`;
            }
        }
    }

    function renderChips() {
        const chipsContainer = document.getElementById('selected-chips-container');
        if (!chipsContainer) return;

        if (selectedItems.length === 0) {
            chipsContainer.innerHTML = '<span style="color:#94A3B8; font-size:13px;">No records selected</span>';
            return;
        }

        chipsContainer.innerHTML = selectedItems.map((item, idx) => {
            const typeClass = item.sourceType === 'PERSONAL_OFFER' ? 'offer' : 'job';
            const icon = item.sourceType === 'PERSONAL_OFFER' ? '💼' : '📋';
            return `
                <div class="scw-chip ${typeClass}">
                    <span>${icon}</span>
                    <span>${escapeHtml(item.label || item.sourceType + ' #' + item.sourceId)}</span>
                    <button type="button" class="scw-chip-remove" data-index="${idx}" title="Remove record">&times;</button>
                </div>
            `;
        }).join('');

        chipsContainer.querySelectorAll('.scw-chip-remove').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const idx = parseInt(e.currentTarget.getAttribute('data-index'), 10);
                selectedItems.splice(idx, 1);
                runComparison();
            });
        });
    }

    function renderMatrix(matrix) {
        const matrixContainer = document.getElementById('comparison-matrix-container');
        if (!matrixContainer) return;

        const items = matrix.items || [];
        if (items.length === 0) {
            renderEmptyState("No valid records available for comparison.");
            return;
        }

        let crossCurrencyNotice = '';
        if (matrix.crossCurrencyWarning) {
            crossCurrencyNotice = `
                <div class="scw-warning-banner">
                    <svg width="20" height="20" fill="currentColor" viewBox="0 0 20 20"><path d="M8.257 3.099c.765-1.36 2.722-1.36 3.486 0l5.58 9.92c.75 1.334-.213 2.98-1.742 2.98H4.42c-1.53 0-2.493-1.646-1.743-2.98l5.58-9.92zM11 13a1 1 0 11-2 0 1 1 0 012 0zm-1-8a1 1 0 00-1 1v3a1 1 0 002 0V6a1 1 0 00-1-1z"/></svg>
                    <div>${escapeHtml(matrix.crossCurrencyWarning)}</div>
                </div>
            `;
        }

        const html = `
            ${crossCurrencyNotice}
            <div class="scw-matrix-wrapper">
                <table class="scw-matrix-table">
                    <thead>
                        <tr>
                            <th style="width:200px;">Compensation Item</th>
                            ${items.map(item => `
                                <td class="scw-col-header">
                                    <div class="scw-item-header">
                                        <span class="scw-item-tag ${item.sourceType === 'PERSONAL_OFFER' ? 'offer' : 'job'}">
                                            ${escapeHtml(item.sourceLabel || item.sourceType)}
                                        </span>
                                        <h3 class="scw-item-title">${escapeHtml(item.title)}</h3>
                                        <p class="scw-item-company">${escapeHtml(item.companyName || 'Enterprise Employer')}</p>
                                    </div>
                                </td>
                            `).join('')}
                        </tr>
                    </thead>
                    <tbody>
                        <!-- Base / Fixed Salary -->
                        <tr>
                            <th>Base Compensation</th>
                            ${items.map(item => {
                                const norm = item.normalized;
                                if (!norm || !norm.isNormalized) {
                                    return `<td><span class="scw-subtext">Undisclosed / Irregular</span></td>`;
                                }
                                const rangeText = norm.annualBaseMin === norm.annualBaseMax
                                    ? formatNum(item.currency, norm.annualBaseMin)
                                    : `${formatNum(item.currency, norm.annualBaseMin)} - ${formatNum(item.currency, norm.annualBaseMax)}`;
                                return `
                                    <td>
                                        <div class="scw-salary-highlight">${rangeText}</div>
                                        <div class="scw-subtext">Annual Base (${escapeHtml(item.payPeriod || 'Annual')})</div>
                                    </td>
                                `;
                            }).join('')}
                        </tr>

                        <!-- Monthly Equivalent -->
                        <tr>
                            <th>Monthly Equivalent</th>
                            ${items.map(item => {
                                const norm = item.normalized;
                                if (!norm || !norm.monthlyEquivalentMin) {
                                    return `<td><span class="scw-subtext">N/A</span></td>`;
                                }
                                const mText = norm.monthlyEquivalentMin === norm.monthlyEquivalentMax
                                    ? formatNum(item.currency, norm.monthlyEquivalentMin)
                                    : `${formatNum(item.currency, norm.monthlyEquivalentMin)} - ${formatNum(item.currency, norm.monthlyEquivalentMax)}`;
                                return `<td><strong>${mText}</strong> / month</td>`;
                            }).join('')}
                        </tr>

                        <!-- Variable / Bonus -->
                        <tr>
                            <th>Variable / Incentive</th>
                            ${items.map(item => {
                                const varComp = (item.components || []).find(c => c.category === 'VARIABLE');
                                if (!varComp || !varComp.amount) {
                                    return `<td><span class="scw-subtext">None specified</span></td>`;
                                }
                                return `
                                    <td>
                                        <strong>${formatNum(item.currency, varComp.amount)}</strong>
                                        <div class="scw-subtext">${escapeHtml(varComp.conditions || 'Performance-contingent')}</div>
                                    </td>
                                `;
                            }).join('')}
                        </tr>

                        <!-- One-time Sign-on Bonus -->
                        <tr>
                            <th>One-Time Bonus</th>
                            ${items.map(item => {
                                const oneTime = (item.components || []).find(c => c.category === 'ONE_TIME');
                                if (!oneTime || !oneTime.amount) {
                                    return `<td><span class="scw-subtext">None</span></td>`;
                                }
                                return `
                                    <td>
                                        <strong>${formatNum(item.currency, oneTime.amount)}</strong>
                                        <div class="scw-subtext">${escapeHtml(oneTime.conditions || 'Year 1 only')}</div>
                                    </td>
                                `;
                            }).join('')}
                        </tr>

                        <!-- Year 1 Estimated Cash -->
                        <tr style="background:#F8FAFC;">
                            <th>Est. Year 1 Total Cash</th>
                            ${items.map(item => {
                                const norm = item.normalized;
                                if (!norm || !norm.firstYearEstimatedCashMin) {
                                    return `<td><span class="scw-subtext">N/A</span></td>`;
                                }
                                const cashRange = norm.firstYearEstimatedCashMin === norm.firstYearEstimatedCashMax
                                    ? formatNum(item.currency, norm.firstYearEstimatedCashMin)
                                    : `${formatNum(item.currency, norm.firstYearEstimatedCashMin)} - ${formatNum(item.currency, norm.firstYearEstimatedCashMax)}`;
                                return `
                                    <td>
                                        <div class="scw-salary-highlight" style="color:#059669;">${cashRange}</div>
                                        <div class="scw-subtext">Guaranteed base + 1st year bonus components</div>
                                    </td>
                                `;
                            }).join('')}
                        </tr>

                        <!-- Equity / Stock -->
                        <tr>
                            <th>Equity / Stock Details</th>
                            ${items.map(item => {
                                const eq = (item.components || []).find(c => c.category === 'EQUITY');
                                if (!eq || !eq.formattedAmount) {
                                    return `<td><span class="scw-subtext">No equity grant details</span></td>`;
                                }
                                return `
                                    <td>
                                        <div style="font-size:13px; font-weight:600;">${escapeHtml(eq.formattedAmount)}</div>
                                        <div class="scw-subtext">${escapeHtml(eq.conditions || '')}</div>
                                    </td>
                                `;
                            }).join('')}
                        </tr>

                        <!-- Benefits -->
                        <tr>
                            <th>Benefits & Perks</th>
                            ${items.map(item => {
                                const ben = item.nonCashBenefitsSummary;
                                return `<td><div style="font-size:13px; color:#475569;">${escapeHtml(ben || 'Standard employee benefits')}</div></td>`;
                            }).join('')}
                        </tr>

                        <!-- Work Arrangement & Type -->
                        <tr>
                            <th>Work Arrangement</th>
                            ${items.map(item => `
                                <td>
                                    <div><strong>${escapeHtml(item.workArrangement || 'Full-time')}</strong></div>
                                    <div class="scw-subtext">${escapeHtml(item.employmentType || '')}</div>
                                </td>
                            `).join('')}
                        </tr>

                        <!-- Status & Provenance -->
                        <tr>
                            <th>Data Provenance & Status</th>
                            ${items.map(item => `
                                <td>
                                    <div><span class="scw-subtext">Status:</span> <strong>${escapeHtml(item.recordStatus || 'ACTIVE')}</strong></div>
                                    <div class="scw-subtext">Completeness: ${escapeHtml(item.completeness || 'COMPLETE')}</div>
                                    <div class="scw-subtext">Employer-Provided Data</div>
                                </td>
                            `).join('')}
                        </tr>
                    </tbody>
                </table>
            </div>

            <!-- Calculation Assumptions Box -->
            <div class="scw-assumptions-box">
                <strong>Documented Calculation Assumptions & Integrity Safeguards:</strong>
                <ul>
                    <li>Base salary annualized across standard 12 months, 52 weeks, or 2,080 working hours.</li>
                    <li>First-year estimated cash includes one-time joining bonuses applicable solely to year one.</li>
                    <li>Variable bonuses are performance-contingent targets and are not guaranteed by HirrApp.</li>
                    <li>Equity awards and non-monetary health benefits are tracked separately and excluded from cash totals.</li>
                </ul>
            </div>

            <div class="scw-disclaimer">
                ${escapeHtml(matrix.disclaimer || '')}
            </div>
        `;

        matrixContainer.innerHTML = html;
    }

    function renderEmptyState(message) {
        const matrixContainer = document.getElementById('comparison-matrix-container');
        if (matrixContainer) {
            matrixContainer.innerHTML = `
                <div style="background:#FFFFFF; border:1px solid #E2E8F0; border-radius:12px; padding:48px 24px; text-align:center;">
                    <div style="font-size:36px; margin-bottom:12px;">📊</div>
                    <h3 style="font-size:18px; font-weight:700; color:#0F172A; margin:0 0 8px 0;">Salary Transparency Workspace</h3>
                    <p style="font-size:14px; color:#64748B; max-width:480px; margin:0 auto 20px;">${escapeHtml(message)}</p>
                    <button type="button" class="scw-btn scw-btn-primary" onclick="document.getElementById('btn-add-record').click()">
                        + Add Record to Compare
                    </button>
                </div>
            `;
        }
    }

    // Modal Handlers
    function openSaveModal() {
        if (selectedItems.length === 0) {
            alert('Please select at least one record before saving a comparison.');
            return;
        }
        const overlay = document.getElementById('modal-save-overlay');
        if (overlay) overlay.classList.add('active');
    }

    function closeSaveModal() {
        const overlay = document.getElementById('modal-save-overlay');
        if (overlay) overlay.classList.remove('active');
    }

    async function handleSaveSubmit(e) {
        e.preventDefault();
        const titleInput = document.getElementById('save-title');
        const notesInput = document.getElementById('save-notes');

        const title = titleInput ? titleInput.value.trim() : '';
        const notes = notesInput ? notesInput.value.trim() : '';

        if (!title) {
            alert('Please enter a comparison title.');
            return;
        }

        try {
            const payload = {
                title: title,
                notes: notes,
                items: selectedItems.map(item => ({
                    sourceType: item.sourceType,
                    sourceId: item.sourceId
                }))
            };

            await window.SalaryComparisonApi.saveComparison(payload);
            closeSaveModal();
            alert('Comparison workspace saved successfully!');
        } catch (err) {
            alert('Could not save comparison: ' + (err.message || 'Error occurred'));
        }
    }

    function openAddRecordModal() {
        const overlay = document.getElementById('modal-add-overlay');
        if (overlay) overlay.classList.add('active');
    }

    function closeAddRecordModal() {
        const overlay = document.getElementById('modal-add-overlay');
        if (overlay) overlay.classList.remove('active');
    }

    async function handleAddRecordSubmit(e) {
        e.preventDefault();
        const typeSelect = document.getElementById('add-record-type');
        const idInput = document.getElementById('add-record-id');

        const type = typeSelect ? typeSelect.value : 'JOB_ADVERTISEMENT';
        const id = idInput ? parseInt(idInput.value.trim(), 10) : null;

        if (!id || isNaN(id)) {
            alert('Please enter a valid numeric ID.');
            return;
        }

        // Avoid duplicate selections
        const exists = selectedItems.some(item => item.sourceType === type && item.sourceId === id);
        if (exists) {
            alert('This record is already included in your comparison.');
            return;
        }

        selectedItems.push({
            sourceType: type,
            sourceId: id,
            label: `${type === 'PERSONAL_OFFER' ? 'Offer' : 'Job'} #${id}`
        });

        closeAddRecordModal();
        if (idInput) idInput.value = '';
        await runComparison();
    }

    async function openSavedModal() {
        const overlay = document.getElementById('modal-saved-overlay');
        const listContainer = document.getElementById('saved-comparisons-list');
        if (!overlay || !listContainer) return;

        overlay.classList.add('active');
        listContainer.innerHTML = '<div style="padding:20px; text-align:center; color:#64748B;">Loading your saved comparisons...</div>';

        try {
            const res = await window.SalaryComparisonApi.getSavedComparisons(0, 20);
            const content = (res && res.data && res.data.content) ? res.data.content : [];

            if (content.length === 0) {
                listContainer.innerHTML = '<div style="padding:20px; text-align:center; color:#94A3B8;">No saved comparisons yet.</div>';
                return;
            }

            listContainer.innerHTML = content.map(sc => `
                <div style="border:1px solid #E2E8F0; border-radius:8px; padding:14px 18px; margin-bottom:12px; display:flex; justify-content:space-between; align-items:center;">
                    <div>
                        <div style="font-weight:700; color:#0F172A; font-size:15px;">${escapeHtml(sc.title)}</div>
                        <div style="font-size:12px; color:#64748B;">${(sc.items || []).length} records &bull; Saved ${new Date(sc.createdAt).toLocaleDateString()}</div>
                        ${sc.notes ? `<div style="font-size:12px; color:#475569; margin-top:4px;">${escapeHtml(sc.notes)}</div>` : ''}
                    </div>
                    <div style="display:flex; gap:8px;">
                        <button type="button" class="scw-btn scw-btn-outline btn-load-saved-item" data-id="${sc.id}">Open</button>
                        <button type="button" class="scw-btn scw-btn-outline btn-delete-saved-item" data-id="${sc.id}" style="color:#EF4444; border-color:#FCA5A5;">Delete</button>
                    </div>
                </div>
            `).join('');

            listContainer.querySelectorAll('.btn-load-saved-item').forEach(btn => {
                btn.addEventListener('click', async (e) => {
                    const id = e.currentTarget.getAttribute('data-id');
                    const saved = content.find(s => String(s.id) === String(id));
                    if (saved && saved.items) {
                        selectedItems = saved.items.map(item => ({
                            sourceType: item.sourceType,
                            sourceId: item.sourceId,
                            label: `${item.sourceType === 'PERSONAL_OFFER' ? 'Offer' : 'Job'} #${item.sourceId}`
                        }));
                        closeSavedModal();
                        await runComparison();
                    }
                });
            });

            listContainer.querySelectorAll('.btn-delete-saved-item').forEach(btn => {
                btn.addEventListener('click', async (e) => {
                    const id = e.currentTarget.getAttribute('data-id');
                    if (confirm('Delete this saved comparison?')) {
                        await window.SalaryComparisonApi.deleteSavedComparison(id);
                        openSavedModal(); // refresh
                    }
                });
            });

        } catch (err) {
            listContainer.innerHTML = `<div style="padding:20px; text-align:center; color:#EF4444;">Error loading: ${escapeHtml(err.message)}</div>`;
        }
    }

    function closeSavedModal() {
        const overlay = document.getElementById('modal-saved-overlay');
        if (overlay) overlay.classList.remove('active');
    }

    function formatNum(currency, num) {
        if (num === null || num === undefined) return 'N/A';
        return `${currency || 'USD'} ${Number(num).toLocaleString(undefined, { minimumFractionDigits: 0, maximumFractionDigits: 0 })}`;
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

})();

