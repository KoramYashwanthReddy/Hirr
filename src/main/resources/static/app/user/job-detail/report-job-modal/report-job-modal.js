import { renderMainCategoryView } from './views/main-category-view.js';
import { renderSpamScamForm } from './views/spam-scam-form.js';
import { renderDiscriminatoryForm } from './views/discriminatory-form.js';
import { renderBrokenIncorrectForm } from './views/broken-incorrect-form.js';
import { renderInfringementDefamationForm } from './views/infringement-defamation-form.js';
import { renderReportSuccessView } from './views/report-success-view.js';

let modalOverlay = null;
let currentStep = 'main';
let historyStack = [];
let jobContext = { title: '', company: '' };

/**
 * Open the Report Job Modal for a specified job
 */
export function openReportJobModal(jobTitle = 'Job Posting', companyName = 'Company') {
    jobContext = { title: jobTitle, company: companyName };
    currentStep = 'main';
    historyStack = [];

    initModalDOM();
    renderCurrentStep();
    showModal();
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

function handleSubmit() {
    const selectedRadio = modalOverlay.querySelector('input[name="report_reason"]:checked');
    const reasonValue = selectedRadio ? selectedRadio.value : 'general_report';

    console.log(`[Report Submitted] Job: ${jobContext.title} (${jobContext.company}), Reason: ${reasonValue}`);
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
