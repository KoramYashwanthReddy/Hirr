/**
 * Individual Poster Identity Verification Controller
 * Module 34 — Complete Role-Based UI Integration
 */

import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { individualPosterApi } from '../api.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar('Identity Verification');

    await loadVerificationDetails();
    setupFormEvents();
});

async function loadVerificationDetails() {
    try {
        const [eligRes, verifRes] = await Promise.allSettled([
            individualPosterApi.getEligibility(),
            individualPosterApi.getVerificationDetails()
        ]);

        const elig = (eligRes.status === 'fulfilled' && eligRes.value && eligRes.value.data) ? eligRes.value.data : null;
        const verif = (verifRes.status === 'fulfilled' && verifRes.value && verifRes.value.data) ? verifRes.value.data : null;

        if (elig) {
            updateStatusUI(elig);
        }

        if (verif) {
            populateForm(verif);
        }
    } catch (err) {
        console.warn('Could not load existing verification details:', err);
    }
}

function updateStatusUI(elig) {
    const badge = document.getElementById('status-badge');
    const msg = document.getElementById('status-message');
    const nextStep = document.getElementById('next-step-text');
    const submitBtn = document.getElementById('btn-submit-verif');

    const status = elig.verificationStatus || 'NOT_REQUESTED';
    badge.textContent = status;
    badge.className = `ip-verif-status-badge ${status.toLowerCase()}`;

    if (elig.message) msg.textContent = elig.message;
    if (elig.nextStep) nextStep.textContent = elig.nextStep;

    if (status === 'VERIFIED') {
        submitBtn.textContent = 'Verification Approved ✓';
        submitBtn.disabled = true;
        submitBtn.style.opacity = '0.6';
        submitBtn.style.cursor = 'default';
        disableFormFields();
    } else if (status === 'PENDING_REVIEW') {
        submitBtn.textContent = 'Update Submitted Application';
    } else if (status === 'REJECTED') {
        submitBtn.textContent = 'Resubmit Revised Verification';
        if (elig.rejectionReason) {
            msg.textContent = `Rejection Feedback: ${elig.rejectionReason}`;
            msg.style.color = '#DC2626';
            msg.style.fontWeight = '600';
        }
    }
}

function populateForm(verif) {
    if (verif.professionalTitle) document.getElementById('prof-title').value = verif.professionalTitle;
    if (verif.organizationOrBusinessName) document.getElementById('org-name').value = verif.organizationOrBusinessName;
    if (verif.verificationMethod) document.getElementById('verif-method').value = verif.verificationMethod;
    if (verif.workEmail) document.getElementById('work-email').value = verif.workEmail;
    if (verif.linkedinUrl) document.getElementById('linkedin-url').value = verif.linkedinUrl;
    if (verif.websiteUrl) document.getElementById('website-url').value = verif.websiteUrl;
    if (verif.identityProofReference) document.getElementById('identity-proof').value = verif.identityProofReference;
    if (verif.submissionNotes) document.getElementById('notes').value = verif.submissionNotes;
}

function disableFormFields() {
    const form = document.getElementById('verif-form');
    if (!form) return;
    const inputs = form.querySelectorAll('input, select, textarea');
    inputs.forEach(input => input.disabled = true);
}

function setupFormEvents() {
    const form = document.getElementById('verif-form');
    if (!form) return;

    form.addEventListener('submit', async (e) => {
        e.preventDefault();

        const profTitle = document.getElementById('prof-title')?.value.trim();
        const orgName = document.getElementById('org-name')?.value.trim();
        const verifMethod = document.getElementById('verif-method')?.value;
        const workEmail = document.getElementById('work-email')?.value.trim();
        const linkedinUrl = document.getElementById('linkedin-url')?.value.trim();
        const websiteUrl = document.getElementById('website-url')?.value.trim();
        const identityProof = document.getElementById('identity-proof')?.value.trim();
        const notes = document.getElementById('notes')?.value.trim();

        // Validation
        let hasError = false;
        const errTitle = document.getElementById('err-prof-title');
        if (!profTitle) {
            errTitle.style.display = 'block';
            hasError = true;
        } else {
            errTitle.style.display = 'none';
        }

        if (hasError) return;

        const payload = {
            professionalTitle: profTitle,
            organizationOrBusinessName: orgName || null,
            verificationMethod: verifMethod,
            workEmail: workEmail || null,
            linkedinUrl: linkedinUrl || null,
            websiteUrl: websiteUrl || null,
            identityProofReference: identityProof || null,
            submissionNotes: notes || null
        };

        const submitBtn = document.getElementById('btn-submit-verif');
        submitBtn.disabled = true;
        submitBtn.textContent = 'Submitting Application...';

        try {
            await individualPosterApi.submitVerification(payload);
            alert('Verification application submitted successfully! It is now under review by platform compliance.');
            window.location.href = '/app/individual-poster/dashboard/dashboard.html';
        } catch (err) {
            alert('Submission failed: ' + (err.message || 'Please verify form fields and credentials.'));
            submitBtn.disabled = false;
            submitBtn.textContent = 'Submit Verification Request';
        }
    });
}
