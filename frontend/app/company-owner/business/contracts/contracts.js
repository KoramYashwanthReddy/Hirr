import { ContractsApi } from './contracts.api.js';

document.addEventListener('DOMContentLoaded', async () => {
    const loadingState = document.getElementById('contract-loading');
    const emptyState = document.getElementById('contract-empty');
    const contractContent = document.getElementById('contract-content');

    let currentContract = null;
    let currentOrgId = null;

    try {
        const user = await ContractsApi.getCurrentUser();
        currentOrgId = user.companyId || user.organizationId;

        if (!currentOrgId) {
            loadingState.style.display = 'none';
            emptyState.style.display = 'block';
            return;
        }

        currentContract = await ContractsApi.getOrganizationContract(currentOrgId);
        loadingState.style.display = 'none';

        if (!currentContract) {
            emptyState.style.display = 'block';
            return;
        }

        renderContractDetails(currentContract);
        contractContent.style.display = 'block';

        // Load versions
        loadVersions(currentContract.id);

        // Load documents
        loadDocuments(currentContract.id);

        // Setup simulator
        setupPricingSimulator(currentContract);

    } catch (err) {
        console.error('Error loading enterprise contract:', err);
        loadingState.style.display = 'none';
        emptyState.style.display = 'block';
        document.getElementById('empty-text').textContent = 'Unable to load contract details. Standard subscription billing applies.';
    }

    function renderContractDetails(contract) {
        document.getElementById('display-contract-number').textContent = contract.contractNumber || '—';
        document.getElementById('display-contract-title').textContent = contract.title || 'Enterprise Commercial Agreement';
        document.getElementById('display-contract-plan').textContent = contract.customPlanName || contract.planName || 'Enterprise Custom Plan';

        const statusBadge = document.getElementById('display-status-badge');
        statusBadge.textContent = contract.status;
        statusBadge.className = 'co-contract-status-badge badge-' + contract.status.toLowerCase();

        document.getElementById('metric-price').textContent = `${contract.currency} ${Number(contract.negotiatedPrice).toLocaleString()}`;
        document.getElementById('metric-price-hint').textContent = `Billed ${contract.billingInterval}`;

        document.getElementById('metric-seats').textContent = `${contract.committedSeats} Seats`;
        document.getElementById('metric-add-seat').textContent = `+${contract.currency} ${Number(contract.additionalSeatPrice).toLocaleString()} / addl. seat`;

        document.getElementById('metric-dates').textContent = `${formatDate(contract.startDate)} — ${formatDate(contract.endDate)}`;
        document.getElementById('metric-renewal').textContent = `${contract.renewalPolicy} (Renewal: ${formatDate(contract.renewalDate)})`;

        document.getElementById('metric-payment-terms').textContent = contract.paymentTerms || 'NET_30';
        document.getElementById('metric-discount').textContent = contract.discountType !== 'NONE'
            ? `${contract.discountValue} (${contract.discountType})` : 'None';
    }

    async function loadVersions(contractId) {
        const tbody = document.getElementById('versions-table-body');
        try {
            const versions = await ContractsApi.getContractVersions(contractId);
            if (!versions || versions.length === 0) {
                tbody.innerHTML = '<tr><td colspan="6" style="text-align:center;color:#94a3b8;">No historical versions available</td></tr>';
                return;
            }
            tbody.innerHTML = versions.map(v => `
                <tr>
                    <td><strong>v${v.versionNumber}</strong></td>
                    <td><span class="co-contract-status-badge badge-${v.status.toLowerCase()}">${v.status}</span></td>
                    <td>${v.currency} ${Number(v.negotiatedPrice).toLocaleString()} / ${v.billingInterval}</td>
                    <td>${v.committedSeats} seats</td>
                    <td>${formatDate(v.effectiveStartDate)} — ${formatDate(v.effectiveEndDate)}</td>
                    <td>${v.changeReason || '—'}</td>
                </tr>
            `).join('');
        } catch (e) {
            tbody.innerHTML = '<tr><td colspan="6" style="text-align:center;color:#ef4444;">Failed to load versions</td></tr>';
        }
    }

    async function loadDocuments(contractId) {
        const docList = document.getElementById('documents-list');
        try {
            const docs = await ContractsApi.getContractDocuments(contractId);
            if (!docs || docs.length === 0) {
                docList.innerHTML = '<p style="color:#94a3b8;font-size:0.875rem;">No signed contract documents uploaded.</p>';
                return;
            }
            docList.innerHTML = docs.map(d => `
                <div style="display:flex;justify-content:space-between;align-items:center;padding:12px;background:#f8fafc;border:1px solid #e2e8f0;border-radius:6px;margin-bottom:8px;">
                    <div>
                        <strong>${escapeHtml(d.documentName)}</strong>
                        <span style="font-size:0.75rem;color:#64748b;margin-left:8px;">(${escapeHtml(d.documentType)})</span>
                    </div>
                    <a href="${escapeHtml(d.fileUrl)}" target="_blank" rel="noopener noreferrer" style="color:#4f46e5;font-weight:600;font-size:0.875rem;text-decoration:none;">View / Download</a>
                </div>
            `).join('');
        } catch (e) {
            docList.innerHTML = '<p style="color:#ef4444;font-size:0.875rem;">Failed to load documents.</p>';
        }
    }

    function setupPricingSimulator(contract) {
        const inputSeats = document.getElementById('sim-seats-input');
        const btnCalc = document.getElementById('sim-calc-btn');
        const resultBox = document.getElementById('sim-result-box');

        if (inputSeats) {
            inputSeats.value = contract.committedSeats || 1;
            inputSeats.min = contract.committedSeats || 1;
        }

        btnCalc?.addEventListener('click', async () => {
            const seats = parseInt(inputSeats.value, 10) || contract.committedSeats;
            try {
                btnCalc.disabled = true;
                btnCalc.textContent = 'Calculating...';
                const preview = await ContractsApi.previewPricing(contract.id, seats);
                
                resultBox.style.display = 'block';
                document.getElementById('sim-res-base').textContent = `${preview.currency} ${Number(preview.negotiatedBasePrice).toLocaleString()}`;
                document.getElementById('sim-res-seats').textContent = `${preview.additionalSeats} additional seats = ${preview.currency} ${Number(preview.additionalSeatsTotal).toLocaleString()}`;
                document.getElementById('sim-res-subtotal').textContent = `${preview.currency} ${Number(preview.subtotalBeforeDiscount).toLocaleString()}`;
                document.getElementById('sim-res-discount').textContent = `- ${preview.currency} ${Number(preview.discountAmount).toLocaleString()}`;
                document.getElementById('sim-res-tax').textContent = `${preview.currency} ${Number(preview.taxAmount).toLocaleString()} (18%)`;
                document.getElementById('sim-res-total').textContent = `${preview.currency} ${Number(preview.finalPayableAmount).toLocaleString()}`;
                document.getElementById('sim-res-explanation').textContent = preview.pricingExplanation;
            } catch (err) {
                alert('Failed to simulate pricing: ' + err.message);
            } finally {
                btnCalc.disabled = false;
                btnCalc.textContent = 'Calculate Price Breakdown';
            }
        });
    }

    function formatDate(d) {
        if (!d) return '—';
        return new Date(d).toLocaleDateString('en-US', { year: 'numeric', month: 'short', day: 'numeric' });
    }

    function escapeHtml(str) {
        if (!str) return '';
        return str.replace(/[&<>"']/g, m => ({
            '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
        }[m]));
    }
});
