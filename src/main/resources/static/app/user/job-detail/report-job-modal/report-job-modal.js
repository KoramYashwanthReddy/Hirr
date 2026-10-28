import { renderMainCategoryView } from './views/main-category-view.js';
import { renderSpamScamForm } from './views/spam-scam-form.js';
import { renderDiscriminatoryForm } from './views/discriminatory-form.js';
import { renderBrokenIncorrectForm } from './views/broken-incorrect-form.js';
import { renderInfringementDefamationForm } from './views/infringement-defamation-form.js';
import { renderReportSuccessView } from './views/report-success-view.js';

let modalOverlay = null;
let currentStep = 'main';
let historyStack = [];
let jobContext = { id: null, title: '', company: '' };

/**
 * Open the Report Job Modal for a specified job.
 * Accepts either (jobTitle, companyName, jobId) or (jobId, jobTitle, companyName).
 */
export function openReportJobModal(arg1 = 'Job Posting', arg2 = 'Company', arg3 = null) {
    let jobId = null;
    let title = 'Job Posting';
    let company = 'Company';

    if (typeof arg1 === 'number' || (typeof arg1 === 'string' && /^\d+$/.test(arg1))) {
        jobId = arg1;
        title = arg2 || 'Job Posting';
        company = arg3 || 'Company';
    } else {
        title = arg1 || 'Job Posting';
        company = arg2 || 'Company';
        jobId = arg3;
    }

    jobContext = { id: jobId, title: title, company: company };
    currentStep = 'main';
    historyStack = [];

    initModalDOM();
    renderCurrentStep();
    showModal();
}

if (typeof window !== 'undefined') {
    window.openReportJobModal = openReportJobModal;
}

function initModalDOM() {
    if (modalOverlay) return;

    modalOverlay = document.createElement('div');
    modalOverlay.id = 'report-job-modal-container';
    modalOverlay.className = 'rjm-overlay';
    modalOverlay.innerHTML = `
        <div class="rjm-dialog" id="rjm-dialog-content">
            <!-- Step content injected dynamically -->
        </div>
    `;

    document.body.appendChild(modalOverlay);

    // Close on backdrop overlay click
    modalOverlay.addEventListener('click', (e) => {
        if (e.target === modalOverlay) {
            closeReportJobModal();
        }
    });

    // Delegated click handler for inner actions
    modalOverlay.addEventListener('click', (e) => {
        const target = e.target.closest('[data-action], [data-category]');
        if (!target) return;

        const action = target.getAttribute('data-action');
        const category = target.getAttribute('data-category');

        if (action === 'close') {
            closeReportJobModal();
        } else if (action === 'back') {
            handleBack();
        } else if (action === 'submit') {
            handleSubmit();
        } else if (action === 'goto-infringement') {
            navigateTo('infringement');
        } else if (category) {
            navigateTo(category);
        }
    });

    // Radio button state change listener
    modalOverlay.addEventListener('change', (e) => {
        if (e.target.classList.contains('rjm-radio-input')) {
            const submitBtn = modalOverlay.querySelector('#rjm-submit-btn');
            if (submitBtn) {
                submitBtn.disabled = false;
            }
        }
    });
}

function renderCurrentStep() {
    const dialog = modalOverlay.querySelector('#rjm-dialog-content');
    if (!dialog) return;

    switch (currentStep) {
        case 'main':
            dialog.innerHTML = renderMainCategoryView();
            break;
        case 'spam':
            dialog.innerHTML = renderSpamScamForm();
            break;
        case 'discriminatory':
            dialog.innerHTML = renderDiscriminatoryForm();
            break;
        case 'broken':
            dialog.innerHTML = renderBrokenIncorrectForm();
            break;
        case 'infringement':
            dialog.innerHTML = renderInfringementDefamationForm();
            break;
        case 'success':
            dialog.innerHTML = renderReportSuccessView();
            break;
        default:
            dialog.innerHTML = renderMainCategoryView();
    }
}

function navigateTo(step) {
    historyStack.push(currentStep);
    currentStep = step;
    renderCurrentStep();
}

function handleBack() {
    if (historyStack.length > 0) {
        currentStep = historyStack.pop();
    } else {
        currentStep = 'main';
    }
    renderCurrentStep();
}

function mapReasonToCategory(reason) {
    if (!reason) return 'OTHER';
    const r = String(reason).toLowerCase();
    if (r.includes('closed') || r.includes('expired') || r.includes('unavailable')) return 'EXPIRED_OR_UNAVAILABLE';
    if (r.includes('incorrect') || r.includes('wrong') || r.includes('formatting') || r.includes('company') || r.includes('location')) return 'INCORRECT_INFO';
    if (r.includes('compensation') || r.includes('salary') || r.includes('pay')) return 'MISLEADING_COMPENSATION';
    if (r.includes('scam') || r.includes('fraud') || r.includes('phishing') || r.includes('suspicious')) return 'SUSPICIOUS_OR_FRAUD';
    if (r.includes('broken') || r.includes('link')) return 'BROKEN_LINK';
    if (r.includes('duplicate')) return 'DUPLICATE_LISTING';
    if (r.includes('discriminat') || r.includes('infringement') || r.includes('defamation') || r.includes('not_belong') || r.includes('inappropriate')) return 'INAPPROPRIATE_CONTENT';
    return 'OTHER';
}

function mapReasonToFraudCategory(reason) {
    if (!reason) return 'OTHER_POLICY_VIOLATION';
    const r = String(reason).toLowerCase();
    if (r.includes('fee') || r.includes('deposit') || r.includes('money') || r.includes('pay') || r.includes('crypto')) {
        return 'FEE_OR_PAYMENT_REQUEST';
    }
    if (r.includes('impersonat') || r.includes('not_belong') || r.includes('identity')) {
        return 'EMPLOYER_IMPERSONATION';
    }
    if (r.includes('scam') || r.includes('fraud') || r.includes('fake') || r.includes('suspicious')) {
        return 'SUSPECTED_FRAUD';
    }
    if (r.includes('whatsapp') || r.includes('telegram') || r.includes('contact')) {
        return 'SUSPICIOUS_CONTACT';
    }
    if (r.includes('compensation') || r.includes('salary') || r.includes('pay')) {
        return 'MISREPRESENTED_COMPENSATION';
    }
    if (r.includes('discriminat') || r.includes('infringement') || r.includes('defamation') || r.includes('inappropriate')) {
        return 'DISCRIMINATORY_CONTENT';
    }
    if (r.includes('phishing') || r.includes('link')) {
        return 'PHISHING_OR_EXTERNAL_LINK';
    }
    if (r.includes('closed') || r.includes('expired') || r.includes('unavailable') || r.includes('incorrect') || r.includes('wrong')) {
        return 'MISLEADING_DESCRIPTION';
    }
    return 'OTHER_POLICY_VIOLATION';
}

async function handleSubmit() {
    const selectedRadio = modalOverlay.querySelector('input[name="report_reason"]:checked');
    const reasonValue = selectedRadio ? selectedRadio.value : 'general_report';

    console.log(`[Report Submitted] Job: ${jobContext.title} (${jobContext.company}), ID: ${jobContext.id}, Reason: ${reasonValue}`);

    if (jobContext.id) {
        try {
            const fraudCategory = mapReasonToFraudCategory(reasonValue);
            const token = localStorage.getItem('token') || sessionStorage.getItem('token');
            const authHeader = token ? { 'Authorization': `Bearer ${token}` } : {};

            if (window.jobAuthenticityAdapter && typeof window.jobAuthenticityAdapter.submitFraudReport === 'function') {
                await window.jobAuthenticityAdapter.submitFraudReport(jobContext.id, {
                    category: fraudCategory,
                    description: `User-reported listing issue: ${reasonValue}`
                });
            } else {
                await fetch(`/api/v1/jobs/${jobContext.id}/reports`, {
                    method: 'POST',
                    headers: {
                        ...authHeader,
                        'Content-Type': 'application/json'
                    },
                    body: JSON.stringify({
                        category: fraudCategory,
                        description: `User-reported listing issue: ${reasonValue}`
                    })
                });
            }
        } catch (err) {
            console.warn('[ReportJobModal] Could not submit fraud report:', err);
        }
    }

    navigateTo('success');
}

function showModal() {
    if (modalOverlay) {
        modalOverlay.classList.add('active');
        document.body.style.overflow = 'hidden';
    }
}

export function closeReportJobModal() {
    if (modalOverlay) {
        modalOverlay.classList.remove('active');
        document.body.style.overflow = '';
    }
}
