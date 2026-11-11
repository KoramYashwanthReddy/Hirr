import ReferralConsentEvidenceApi from './referral-consent-evidence.api.js';

document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initComplianceTab();
    initConsentTab();
    initDisclosureTab();
    initEvidenceTab();
    initReviewDeskTab();
});

function initTabs() {
    const tabBtns = document.querySelectorAll('.rce-tab-btn');
    const tabContents = document.querySelectorAll('.rce-tab-content');

    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            const targetId = btn.getAttribute('data-tab');
            tabBtns.forEach(b => b.classList.remove('active'));
            tabContents.forEach(c => c.style.display = 'none');

            btn.classList.add('active');
            const targetContent = document.getElementById(targetId);
            if (targetContent) {
                targetContent.style.display = 'block';
            }
        });
    });
}

function showNotification(message, type = 'info') {
    const el = document.getElementById('rce-notification');
    if (!el) return;
    el.className = `rce-alert rce-alert-${type}`;
    el.textContent = message;
    el.style.display = 'block';
    setTimeout(() => {
        el.style.display = 'none';
    }, 5000);
}

// 1. Compliance
function initComplianceTab() {
    const btn = document.getElementById('btn-check-compliance');
    const input = document.getElementById('compliance-app-id');
    const resultBox = document.getElementById('compliance-result');

    btn?.addEventListener('click', async () => {
        const appId = input.value.trim();
        if (!appId) {
            showNotification('Please enter a Job Application ID', 'warning');
            return;
        }

        try {
            const summary = await ReferralConsentEvidenceApi.getComplianceSummary(appId);
            renderComplianceSummary(summary);
            resultBox.style.display = 'block';
        } catch (err) {
            showNotification(err.message, 'danger');
            resultBox.style.display = 'none';
        }
    });
}

function renderComplianceSummary(s) {
    const overallEl = document.getElementById('comp-overall');
    const consentEl = document.getElementById('comp-consent');
    const disclosureEl = document.getElementById('comp-disclosure');
    const evidenceEl = document.getElementById('comp-evidence');
    const issuesContainer = document.getElementById('compliance-issues-container');

    overallEl.textContent = s.overallCompliant ? 'COMPLIANT' : 'NON-COMPLIANT';
    overallEl.style.color = s.overallCompliant ? 'var(--rce-success)' : 'var(--rce-danger)';

    consentEl.textContent = s.consentCompliant ? 'ACTIVE' : 'PENDING';
    consentEl.style.color = s.consentCompliant ? 'var(--rce-success)' : 'var(--rce-warning)';

    disclosureEl.textContent = s.disclosureCompliant ? 'ACKNOWLEDGED' : 'PENDING';
    disclosureEl.style.color = s.disclosureCompliant ? 'var(--rce-success)' : 'var(--rce-warning)';

    evidenceEl.textContent = s.evidenceCompliant ? 'SATISFIED' : 'PENDING';
    evidenceEl.style.color = s.evidenceCompliant ? 'var(--rce-success)' : 'var(--rce-warning)';

    if (s.complianceIssues && s.complianceIssues.length > 0) {
        issuesContainer.innerHTML = `
            <div class="rce-alert rce-alert-warning">
                <strong>Attention Required:</strong>
                <ul style="margin: 8px 0 0 16px; padding: 0;">
                    ${s.complianceIssues.map(i => `<li>${i}</li>`).join('')}
                </ul>
            </div>
        `;
    } else {
        issuesContainer.innerHTML = `
            <div class="rce-alert rce-alert-success">
                All candidate consent, referral disclosure, and verification evidence requirements are satisfied.
            </div>
        `;
    }
}

// 2. Consent
function initConsentTab() {
    const form = document.getElementById('form-capture-consent');
    form?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const payload = {
            consentPurpose: document.getElementById('consent-purpose').value,
            applicationId: document.getElementById('consent-app-id').value ? Number(document.getElementById('consent-app-id').value) : null,
            policyVersion: document.getElementById('consent-policy-version').value,
            presentedTextSnapshot: document.getElementById('consent-text').value
        };

        try {
            await ReferralConsentEvidenceApi.captureConsent(payload);
            showNotification('Affirmative candidate consent recorded successfully!', 'success');
            form.reset();
        } catch (err) {
            showNotification(err.message, 'danger');
        }
    });

    const loadBtn = document.getElementById('btn-load-consents');
    const appIdInput = document.getElementById('search-consent-app-id');
    loadBtn?.addEventListener('click', async () => {
        const appId = appIdInput.value.trim();
        if (!appId) {
            showNotification('Please enter an application ID', 'warning');
            return;
        }
        try {
            const list = await ReferralConsentEvidenceApi.getConsentsForApplication(appId);
            renderConsentsTable(list);
        } catch (err) {
            showNotification(err.message, 'danger');
        }
    });
}

function renderConsentsTable(list) {
    const tbody = document.querySelector('#consents-table tbody');
    if (!list || list.length === 0) {
        tbody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: var(--rce-text-muted);">No consent records found.</td></tr>';
        return;
    }

    tbody.innerHTML = list.map(c => `
        <tr>
            <td>${c.id}</td>
            <td><strong>${c.consentPurpose}</strong></td>
            <td><span class="rce-badge rce-badge-${c.consentStatus === 'GRANTED' ? 'success' : 'danger'}">${c.consentStatus}</span></td>
            <td>${c.policyVersion}</td>
            <td>${c.capturedAt || '-'}</td>
            <td>
                ${c.consentStatus === 'GRANTED' ? `
                    <button class="rce-btn rce-btn-danger" style="padding: 4px 8px; font-size: 12px;" onclick="window.withdrawConsentHandler(${c.id})">Withdraw</button>
                ` : '-'}
            </td>
        </tr>
    `).join('');
}

window.withdrawConsentHandler = async (consentId) => {
    if (!confirm('Are you sure you wish to withdraw this consent? This may halt recruitment processing.')) return;
    try {
        await ReferralConsentEvidenceApi.withdrawConsent(consentId, { withdrawalReason: 'Withdrawn via UI portal' });
        showNotification(`Consent #${consentId} has been withdrawn`, 'info');
        document.getElementById('btn-load-consents')?.click();
    } catch (err) {
        showNotification(err.message, 'danger');
    }
};

// 3. Referral Disclosure
function initDisclosureTab() {
    const fetchBtn = document.getElementById('btn-fetch-disclosure');
    const input = document.getElementById('disclosure-app-id');
    const container = document.getElementById('disclosure-container');
    let currentDisclosure = null;

    fetchBtn?.addEventListener('click', async () => {
        const appId = input.value.trim();
        if (!appId) {
            showNotification('Please enter a Job Application ID', 'warning');
            return;
        }
        try {
            currentDisclosure = await ReferralConsentEvidenceApi.getDisclosureForApplication(appId);
            renderDisclosure(currentDisclosure);
            container.style.display = 'block';
        } catch (err) {
            showNotification(err.message, 'danger');
            container.style.display = 'none';
        }
    });

    const ackBtn = document.getElementById('btn-ack-disclosure');
    ackBtn?.addEventListener('click', async () => {
        if (!currentDisclosure) return;
        try {
            const updated = await ReferralConsentEvidenceApi.acknowledgeDisclosure({
                jobApplicationId: currentDisclosure.jobApplicationId,
                referralSubmissionId: currentDisclosure.referralSubmissionId
            });
            showNotification('Referral disclosure acknowledged!', 'success');
            renderDisclosure(updated);
        } catch (err) {
            showNotification(err.message, 'danger');
        }
    });
}

function renderDisclosure(d) {
    document.getElementById('disc-referrer').textContent = d.referrerDisplayName || 'A verified referrer';
    document.getElementById('disc-campaign').textContent = d.campaignCode || 'DEFAULT';
    const statusBadge = document.getElementById('disc-status');
    statusBadge.textContent = d.disclosureStatus;
    statusBadge.className = `rce-badge rce-badge-${d.disclosureStatus === 'ACKNOWLEDGED' ? 'success' : 'warning'}`;

    const ackTimeEl = document.getElementById('disc-ack-time');
    const actionContainer = document.getElementById('disc-action-container');

    if (d.disclosureStatus === 'ACKNOWLEDGED') {
        ackTimeEl.textContent = `Acknowledged on: ${d.acknowledgedAt || '-'}`;
        actionContainer.style.display = 'none';
    } else {
        ackTimeEl.textContent = 'Pending candidate affirmative acknowledgment';
        actionContainer.style.display = 'block';
    }
}

// 4. Verification Evidence
function initEvidenceTab() {
    const form = document.getElementById('form-submit-evidence');
    form?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const payload = {
            jobApplicationId: Number(document.getElementById('evid-app-id').value),
            evidenceCategory: document.getElementById('evid-category').value,
            fileName: document.getElementById('evid-filename').value,
            contentType: document.getElementById('evid-content-type').value,
            fileSizeBytes: Number(document.getElementById('evid-filesize').value),
            documentReference: document.getElementById('evid-reference').value
        };

        try {
            await ReferralConsentEvidenceApi.submitEvidence(payload);
            showNotification('Verification evidence registered and placed in review!', 'success');
            form.reset();
        } catch (err) {
            showNotification(err.message, 'danger');
        }
    });

    const loadBtn = document.getElementById('btn-load-evidence');
    const input = document.getElementById('search-evid-app-id');
    loadBtn?.addEventListener('click', async () => {
        const appId = input.value.trim();
        if (!appId) {
            showNotification('Please enter an application ID', 'warning');
            return;
        }
        try {
            const list = await ReferralConsentEvidenceApi.getEvidenceForApplication(appId);
            renderEvidenceTable(list);
        } catch (err) {
            showNotification(err.message, 'danger');
        }
    });
}

function renderEvidenceTable(list) {
    const tbody = document.querySelector('#evidence-table tbody');
    if (!list || list.length === 0) {
        tbody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: var(--rce-text-muted);">No evidence documents found.</td></tr>';
        return;
    }

    tbody.innerHTML = list.map(e => `
        <tr>
            <td>${e.id}</td>
            <td><strong>${e.evidenceCategory}</strong></td>
            <td>${e.fileName}</td>
            <td><span class="rce-badge rce-badge-${e.verificationStatus === 'ACCEPTED' ? 'success' : (e.verificationStatus === 'REJECTED' ? 'danger' : 'warning')}">${e.verificationStatus}</span></td>
            <td>${e.submittedAt || '-'}</td>
            <td>${e.reviewDecisionNotes || '-'}</td>
        </tr>
    `).join('');
}

// 5. Recruiter Review Desk
function initReviewDeskTab() {
    const refreshBtn = document.getElementById('btn-refresh-pending-reviews');
    refreshBtn?.addEventListener('click', loadPendingReviews);

    let activeReviewEvidenceId = null;
    const reviewCard = document.getElementById('review-action-card');
    const targetIdEl = document.getElementById('review-target-id');
    const submitBtn = document.getElementById('btn-submit-review');
    const cancelBtn = document.getElementById('btn-cancel-review');

    window.openReviewModal = (id) => {
        activeReviewEvidenceId = id;
        targetIdEl.textContent = `#${id}`;
        reviewCard.style.display = 'block';
    };

    cancelBtn?.addEventListener('click', () => {
        reviewCard.style.display = 'none';
        activeReviewEvidenceId = null;
    });

    submitBtn?.addEventListener('click', async () => {
        if (!activeReviewEvidenceId) return;
        const decision = document.getElementById('review-decision').value;
        const notes = document.getElementById('review-notes').value;

        try {
            await ReferralConsentEvidenceApi.reviewEvidence(activeReviewEvidenceId, {
                decision,
                reviewNotes: notes
            });
            showNotification(`Decision ${decision} recorded for evidence #${activeReviewEvidenceId}`, 'success');
            reviewCard.style.display = 'none';
            activeReviewEvidenceId = null;
            loadPendingReviews();
        } catch (err) {
            showNotification(err.message, 'danger');
        }
    });
}

async function loadPendingReviews() {
    try {
        const page = await ReferralConsentEvidenceApi.listPendingReview(0, 20);
        const tbody = document.querySelector('#pending-reviews-table tbody');
        const items = page.content || [];

        if (items.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: var(--rce-text-muted);">No pending reviews.</td></tr>';
            return;
        }

        tbody.innerHTML = items.map(ev => `
            <tr>
                <td>${ev.id}</td>
                <td>${ev.jobApplicationId}</td>
                <td><strong>${ev.evidenceCategory}</strong></td>
                <td>${ev.fileName}</td>
                <td>${ev.evidenceSource}</td>
                <td>${ev.submittedAt || '-'}</td>
                <td>
                    <button class="rce-btn rce-btn-primary" style="padding: 4px 8px; font-size: 12px;" onclick="window.openReviewModal(${ev.id})">Review</button>
                </td>
            </tr>
        `).join('');
    } catch (err) {
        showNotification(err.message, 'danger');
    }
}

