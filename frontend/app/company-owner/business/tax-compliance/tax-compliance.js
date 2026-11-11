import { taxComplianceApi } from './tax-compliance.api.js';
import { storage } from '/js/core/storage.js';

document.addEventListener('DOMContentLoaded', async () => {
    const companyId = storage.getActiveCompanyId() || 1;
    initTabs();
    await loadPolicies(companyId);
});

function initTabs() {
    const tabs = document.querySelectorAll('.tax-tab-btn');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');

            const target = tab.getAttribute('data-tab');
            const policiesSec = document.getElementById('view-policies-section');
            const classSec = document.getElementById('view-classifications-section');

            if (target === 'policies') {
                if (policiesSec) policiesSec.style.display = 'block';
                if (classSec) classSec.style.display = 'none';
            } else if (target === 'classifications') {
                if (policiesSec) policiesSec.style.display = 'none';
                if (classSec) classSec.style.display = 'block';
                const companyId = storage.getActiveCompanyId() || 1;
                loadClassifications(companyId);
            }
        });
    });
}

async function loadPolicies(companyId) {
    try {
        const res = await taxComplianceApi.getPolicies(companyId);
        const policies = (res && res.data && res.data.content) ? res.data.content : [];
        const tbody = document.getElementById('policies-table-body');
        const statActive = document.getElementById('stat-active-policies');

        if (statActive) {
            const activeCount = policies.filter(p => p.status === 'ACTIVE').length;
            statActive.textContent = activeCount;
        }

        if (!tbody) return;

        if (policies.length === 0) {
            tbody.innerHTML = '<tr><td colspan="9" style="text-align:center;">No tax policies found for this company.</td></tr>';
            return;
        }

        tbody.innerHTML = policies.map(p => `
            <tr>
                <td><strong>${escapeHtml(p.policyCode)}</strong></td>
                <td>${escapeHtml(p.policyName)}</td>
                <td><span class="badge-status">${escapeHtml(p.jurisdiction)}</span></td>
                <td>${escapeHtml(p.recipientCategory)}</td>
                <td>${escapeHtml(p.calculationMethod)}</td>
                <td>${p.calculationMethod === 'PERCENTAGE' ? (p.ratePercentage + '%') : (p.flatAmount + ' ' + p.currency)}</td>
                <td>${formatDate(p.effectiveFrom)} &rarr; ${p.effectiveUntil ? formatDate(p.effectiveUntil) : 'Present'}</td>
                <td><span class="badge-status badge-${p.status.toLowerCase()}">${escapeHtml(p.status)}</span></td>
                <td>
                    ${p.status === 'DRAFT' ? `<button class="btn-primary btn-sm" onclick="publishPolicy(${p.id})">Publish</button>` : ''}
                    ${p.status === 'ACTIVE' ? `<button class="btn-secondary btn-sm" onclick="suspendPolicy(${p.id})">Suspend</button>` : ''}
                </td>
            </tr>
        `).join('');
    } catch (e) {
        console.warn('Failed to load tax policies:', e);
    }
}

async function loadClassifications(companyId) {
    try {
        const res = await taxComplianceApi.getClassifications(companyId);
        const items = (res && res.data && res.data.content) ? res.data.content : [];
        const tbody = document.getElementById('classifications-table-body');

        if (!tbody) return;

        if (items.length === 0) {
            tbody.innerHTML = '<tr><td colspan="9" style="text-align:center;">No reward tax classifications recorded yet.</td></tr>';
            return;
        }

        tbody.innerHTML = items.map(c => `
            <tr>
                <td><strong>${escapeHtml(c.classificationReference)}</strong></td>
                <td>${escapeHtml(c.rewardObligationReference)}</td>
                <td>${c.grossRewardAmount} ${c.currency}</td>
                <td>${c.taxableBaseAmount} ${c.currency}</td>
                <td style="color:#DC2626; font-weight:600;">-${c.withholdingAmount} ${c.currency}</td>
                <td style="color:#16A34A; font-weight:600;">${c.netPayableRewardAmount} ${c.currency}</td>
                <td><span class="badge-status badge-${c.classificationStatus.toLowerCase()}">${escapeHtml(c.classificationStatus)}</span></td>
                <td>${formatDate(c.classifiedAt)}</td>
                <td>
                    <button class="btn-secondary btn-sm" onclick="viewClearance('${c.rewardObligationReference}')">Verify Clearance</button>
                </td>
            </tr>
        `).join('');
    } catch (e) {
        console.warn('Failed to load classifications:', e);
    }
}

function formatDate(isoStr) {
    if (!isoStr) return '--';
    const d = new Date(isoStr);
    return d.toLocaleDateString();
}

function escapeHtml(str) {
    if (!str) return '';
    return str.replace(/[&<>'"]/g, tag => ({
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        "'": '&#39;',
        '"': '&quot;'
    }[tag] || tag));
}

