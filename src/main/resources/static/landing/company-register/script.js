import { companyRegisterApi } from './api.js';

let currentStep = 1;
let registrationResult = null;

window.goToStep = function(step) {
    if (step < 1 || step > 6) return;
    currentStep = step;
    
    // Hide all steps
    for (let i = 1; i <= 6; i++) {
        const formEl = document.getElementById(`step-${i}-form`);
        const navEl = document.getElementById(`step-nav-${i}`);
        if (formEl) formEl.classList.add('hidden-step');
        if (navEl) navEl.classList.remove('active', 'completed');
    }

    // Show active step
    const targetForm = document.getElementById(`step-${step}-form`);
    const targetNav = document.getElementById(`step-nav-${step}`);
    if (targetForm) targetForm.classList.remove('hidden-step');
    if (targetNav) targetNav.classList.add('active');

    // Mark previous steps completed
    for (let i = 1; i < step; i++) {
        const prevNav = document.getElementById(`step-nav-${i}`);
        if (prevNav) prevNav.classList.add('completed');
    }

    if (step === 6) renderReviewSummary();
};

function renderReviewSummary() {
    const container = document.getElementById('review-summary-container');
    if (!container) return;

    const firstName = document.getElementById('reg-firstname')?.value || '';
    const lastName = document.getElementById('reg-lastname')?.value || '';
    const workEmail = document.getElementById('reg-workemail')?.value || '';
    const companyName = document.getElementById('reg-legalname')?.value || '';
    const website = document.getElementById('reg-website')?.value || '';

    container.innerHTML = `
        <div style="display:grid; grid-template-columns:1fr 1fr; gap:16px;">
            <div><strong>Owner Name:</strong> ${firstName} ${lastName}</div>
            <div><strong>Work Email:</strong> ${workEmail}</div>
            <div><strong>Company Name:</strong> ${companyName}</div>
            <div><strong>Website:</strong> ${website}</div>
        </div>
    `;
}

window.submitCompanyRegistration = async function() {
    const submitBtn = document.getElementById('submit-btn');
    if (submitBtn) {
        submitBtn.disabled = true;
        submitBtn.textContent = 'Registering Organization...';
    }

    const payload = {
        firstName: document.getElementById('reg-firstname')?.value || 'Admin',
        lastName: document.getElementById('reg-lastname')?.value || 'User',
        workEmail: document.getElementById('reg-workemail')?.value || '',
        phone: document.getElementById('reg-phone')?.value || '',
        password: document.getElementById('reg-password')?.value || '',
        termsAccepted: true,
        legalName: document.getElementById('reg-legalname')?.value || '',
        displayName: document.getElementById('reg-legalname')?.value || '',
        website: document.getElementById('reg-website')?.value || '',
        industry: document.getElementById('reg-industry')?.value || 'Technology',
        companySize: document.getElementById('reg-size')?.value || '10-50'
    };

    try {
        const response = await companyRegisterApi.registerCompany(payload);
        registrationResult = response;
        
        // Hide step 6 and show completion step
        const step6 = document.getElementById('step-6-form');
        const completion = document.getElementById('step-6-completion');
        if (step6) step6.classList.add('hidden-step');
        if (completion) completion.classList.remove('hidden-step');

    } catch (err) {
        alert(err.message || 'Company registration failed. Please check inputs and try again.');
    } finally {
        if (submitBtn) {
            submitBtn.disabled = false;
            submitBtn.textContent = 'Submit & Launch Workspace →';
        }
    }
};

window.enterCompanyWorkspace = function() {
    window.location.replace('/app/company/');
};

document.addEventListener('DOMContentLoaded', () => {
    window.goToStep(1);
});
