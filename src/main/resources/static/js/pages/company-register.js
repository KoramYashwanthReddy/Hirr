/**
 * HirrApp Enterprise Company Registration Wizard Logic
 */

let currentStep = 1;
let registrationData = {};
let uploadedFiles = {};

document.addEventListener('DOMContentLoaded', () => {
    setupPasswordStrengthMeter();
    setupAutosaveListener();
    setupLiveValidation();
    setupFileDropZones();
    evaluateDomainSignal();

    document.querySelectorAll('.wizard-step-form').forEach(form => {
        form.addEventListener('submit', (e) => e.preventDefault());
    });
});

function goToStep(stepNumber) {
    if (stepNumber > currentStep && !validateCurrentStep()) {
        return;
    }

    // Save step data into registrationData object
    saveStepData();

    document.querySelectorAll('.wizard-step-form').forEach(el => {
        el.classList.add('hidden-step');
        el.classList.add('hidden');
    });

    const targetStep = document.getElementById(`step-${stepNumber}-form`);
    if (targetStep) {
        targetStep.classList.remove('hidden-step');
        targetStep.classList.remove('hidden');
    }

    for (let i = 1; i <= 6; i++) {
        const item = document.getElementById(`step-nav-${i}`);
        if (!item) continue;
        if (i < stepNumber) {
            item.classList.add('completed');
            item.classList.remove('active');
        } else if (i === stepNumber) {
            item.classList.add('active');
            item.classList.remove('completed');
        } else {
            item.classList.remove('completed', 'active');
        }
    }

    currentStep = stepNumber;

    if (stepNumber === 5) {
        updateStep4Verification();
    } else if (stepNumber === 6) {
        buildReviewSummary();
    }

    window.scrollTo({ top: 0, behavior: 'smooth' });
}

function showFieldError(fieldId, message) {
    const input = document.getElementById(fieldId);
    const errorEl = document.getElementById(`err-${fieldId}`);

    if (input) {
        input.classList.add('is-invalid');
    }
    if (errorEl) {
        const textSpan = errorEl.querySelector('span');
        if (textSpan && message) {
            textSpan.textContent = message;
        }
        errorEl.classList.add('visible');
    }
}

function clearFieldError(fieldId) {
    const input = document.getElementById(fieldId);
    const errorEl = document.getElementById(`err-${fieldId}`);

    if (input) {
        input.classList.remove('is-invalid');
    }
    if (errorEl) {
        errorEl.classList.remove('visible');
    }
}

function clearAllFieldErrors() {
    document.querySelectorAll('.is-invalid').forEach(el => el.classList.remove('is-invalid'));
    document.querySelectorAll('.field-error-msg').forEach(el => el.classList.remove('visible'));
}

function setupLiveValidation() {
    const fieldIds = ['firstName', 'lastName', 'workEmail', 'password', 'confirmPassword', 'termsAccepted', 'legalName', 'website', 'industry', 'companySize', 'country', 'city'];
    fieldIds.forEach(id => {
        const el = document.getElementById(id);
        if (!el) return;
        const handler = () => clearFieldError(id);
        el.addEventListener('input', handler);
        el.addEventListener('change', handler);
    });
}

function validateCurrentStep() {
    clearAlert();
    clearAllFieldErrors();
    let isValid = true;
    let firstInvalidInput = null;

    if (currentStep === 1) {
        const firstNameEl = document.getElementById('firstName');
        const lastNameEl = document.getElementById('lastName');
        const workEmailEl = document.getElementById('workEmail');
        const passwordEl = document.getElementById('password');
        const confirmPasswordEl = document.getElementById('confirmPassword');
        const termsEl = document.getElementById('termsAccepted');

        const firstName = firstNameEl ? firstNameEl.value.trim() : '';
        const lastName = lastNameEl ? lastNameEl.value.trim() : '';
        const workEmail = workEmailEl ? workEmailEl.value.trim() : '';
        const password = passwordEl ? passwordEl.value : '';
        const confirmPassword = confirmPasswordEl ? confirmPasswordEl.value : '';
        const terms = termsEl ? termsEl.checked : false;

        if (!firstName) {
            showFieldError('firstName', 'First name is required.');
            if (!firstInvalidInput) firstInvalidInput = firstNameEl;
            isValid = false;
        }

        if (!lastName) {
            showFieldError('lastName', 'Last name is required.');
            if (!firstInvalidInput) firstInvalidInput = lastNameEl;
            isValid = false;
        }

        if (!workEmail) {
            showFieldError('workEmail', 'Work email address is required.');
            if (!firstInvalidInput) firstInvalidInput = workEmailEl;
            isValid = false;
        } else if (!validateEmail(workEmail)) {
            showFieldError('workEmail', 'Please enter a valid work email address (e.g. name@company.com).');
            if (!firstInvalidInput) firstInvalidInput = workEmailEl;
            isValid = false;
        }

        if (!password) {
            showFieldError('password', 'Password is required.');
            if (!firstInvalidInput) firstInvalidInput = passwordEl;
            isValid = false;
        } else if (password.length < 8) {
            showFieldError('password', 'Password must be at least 8 characters long.');
            if (!firstInvalidInput) firstInvalidInput = passwordEl;
            isValid = false;
        }

        if (!confirmPassword) {
            showFieldError('confirmPassword', 'Please confirm your password.');
            if (!firstInvalidInput) firstInvalidInput = confirmPasswordEl;
            isValid = false;
        } else if (password && password !== confirmPassword) {
            showFieldError('confirmPassword', 'Passwords do not match. Please re-enter your password.');
            if (!firstInvalidInput) firstInvalidInput = confirmPasswordEl;
            isValid = false;
        }

        if (!terms) {
            showFieldError('termsAccepted', 'You must agree to the Terms of Service and Privacy Policy to proceed.');
            if (!firstInvalidInput) firstInvalidInput = termsEl;
            isValid = false;
        }
    } else if (currentStep === 2) {
        const legalNameEl = document.getElementById('legalName');
        const websiteEl = document.getElementById('website');
        const industryEl = document.getElementById('industry');
        const companySizeEl = document.getElementById('companySize');
        const countryEl = document.getElementById('country');
        const cityEl = document.getElementById('city');

        const legalName = legalNameEl ? legalNameEl.value.trim() : '';
        const website = websiteEl ? websiteEl.value.trim() : '';
        const industry = industryEl ? industryEl.value : '';
        const companySize = companySizeEl ? companySizeEl.value : '';
        const country = countryEl ? countryEl.value : '';
        const city = cityEl ? cityEl.value.trim() : '';

        if (!legalName) {
            showFieldError('legalName', 'Legal company name is required.');
            if (!firstInvalidInput) firstInvalidInput = legalNameEl;
            isValid = false;
        }

        if (!website) {
            showFieldError('website', 'Company website URL is required.');
            if (!firstInvalidInput) firstInvalidInput = websiteEl;
            isValid = false;
        } else if (!validateUrl(website)) {
            showFieldError('website', 'Please enter a valid company website URL (e.g. https://acme.com).');
            if (!firstInvalidInput) firstInvalidInput = websiteEl;
            isValid = false;
        }

        if (!industry) {
            showFieldError('industry', 'Please select an industry.');
            if (!firstInvalidInput) firstInvalidInput = industryEl;
            isValid = false;
        }

        if (!companySize) {
            showFieldError('companySize', 'Please select company size.');
            if (!firstInvalidInput) firstInvalidInput = companySizeEl;
            isValid = false;
        }

        if (!country) {
            showFieldError('country', 'Please select country.');
            if (!firstInvalidInput) firstInvalidInput = countryEl;
            isValid = false;
        }

        if (!city) {
            showFieldError('city', 'City location is required.');
            if (!firstInvalidInput) firstInvalidInput = cityEl;
            isValid = false;
        }
    } else if (currentStep === 4) {
        if (!uploadedFiles['incorporationDoc']) {
            showFieldError('incorporationDoc', 'Certificate of Incorporation is required.');
            isValid = false;
        }
        if (!uploadedFiles['taxDoc']) {
            showFieldError('taxDoc', 'Tax ID / EIN verification document is required.');
            isValid = false;
        }
    }

    if (!isValid) {
        showAlert('Please fill in all highlighted required fields and upload mandatory documents before continuing.', 'error');
        if (firstInvalidInput) {
            firstInvalidInput.focus();
        }
    }

    return isValid;
}

function validateUrl(url) {
    if (!url) return false;
    try {
        const testStr = url.startsWith('http://') || url.startsWith('https://') ? url : 'https://' + url;
        const parsed = new URL(testStr);
        return parsed.hostname && parsed.hostname.includes('.');
    } catch (_) {
        return false;
    }
}

function saveStepData() {
    const getVal = (id) => {
        const el = document.getElementById(id);
        return el ? el.value.trim() : '';
    };

    registrationData = {
        firstName: getVal('firstName'),
        lastName: getVal('lastName'),
        workEmail: getVal('workEmail'),
        phone: getVal('phone'),
        password: document.getElementById('password') ? document.getElementById('password').value : '',
        termsAccepted: document.getElementById('termsAccepted') ? document.getElementById('termsAccepted').checked : false,

        legalName: getVal('legalName'),
        displayName: getVal('displayName') || getVal('legalName'),
        website: getVal('website'),
        industry: getVal('industry'),
        companySize: getVal('companySize'),
        country: getVal('country'),
        state: getVal('state'),
        city: getVal('city'),
        postalCode: getVal('postalCode'),
        registrationNumber: getVal('registrationNumber'),
        taxId: getVal('taxId'),
        description: getVal('description'),

        companyType: getVal('companyType'),
        annualHiringVolume: getVal('annualHiringVolume'),
        expectedRecruiters: parseInt(getVal('expectedRecruiters')) || 2,
        expectedInterviewers: parseInt(getVal('expectedInterviewers')) || 5,
        primaryHiringRegions: getVal('primaryHiringRegions'),

        documents: Object.keys(uploadedFiles).reduce((acc, key) => {
            acc[key] = { name: uploadedFiles[key].name, size: uploadedFiles[key].size };
            return acc;
        }, {})
    };
}

function evaluateDomainSignal() {
    const email = document.getElementById('workEmail') ? document.getElementById('workEmail').value.trim() : '';
    const website = document.getElementById('website') ? document.getElementById('website').value.trim() : '';
    const container = document.getElementById('domain-signal-container');
    if (!container) return;

    if (!email || !website) {
        container.innerHTML = '';
        return;
    }

    const emailDomain = email.includes('@') ? email.substring(email.indexOf('@') + 1).toLowerCase() : '';
    let websiteDomain = website.toLowerCase().replace(/^https?:\/\//, '').replace(/^www\./, '');
    const slashIdx = websiteDomain.indexOf('/');
    if (slashIdx !== -1) websiteDomain = websiteDomain.substring(0, slashIdx);

    const isMatch = (emailDomain && websiteDomain && emailDomain === websiteDomain);

    if (isMatch) {
        container.innerHTML = `<span class="domain-signal-badge match">✓ DOMAIN_MATCH = true (${emailDomain})</span>`;
    } else {
        container.innerHTML = `<span class="domain-signal-badge mismatch">⚠ DOMAIN_MATCH = false (Email: ${emailDomain} vs Website: ${websiteDomain})</span>`;
    }
}

function updateStep4Verification() {
    const badge = document.getElementById('step4-domain-badge');
    const email = registrationData.workEmail || '';
    const website = registrationData.website || '';

    const emailDomain = email.includes('@') ? email.substring(email.indexOf('@') + 1).toLowerCase() : '';
    let websiteDomain = website.toLowerCase().replace(/^https?:\/\//, '').replace(/^www\./, '');
    const slashIdx = websiteDomain.indexOf('/');
    if (slashIdx !== -1) websiteDomain = websiteDomain.substring(0, slashIdx);

    const isMatch = (emailDomain && websiteDomain && emailDomain === websiteDomain);

    if (isMatch) {
        badge.className = 'domain-signal-badge match';
        badge.textContent = `✓ MATCHED (${emailDomain})`;
    } else {
        badge.className = 'domain-signal-badge mismatch';
        badge.textContent = `⚠ MISMATCH (${emailDomain} vs ${websiteDomain})`;
    }
}

function buildReviewSummary() {
    const container = document.getElementById('review-summary-container');
    if (!container) return;

    container.innerHTML = `
        <div>
            <strong style="color: var(--color-primary); font-size: 0.85rem; text-transform: uppercase;">Company Owner</strong>
            <div style="font-weight: 700; font-size: 1.05rem; margin-top: 4px;">${registrationData.firstName} ${registrationData.lastName}</div>
            <div style="color: var(--color-subtext);">${registrationData.workEmail} ${registrationData.phone ? '• ' + registrationData.phone : ''}</div>
        </div>
        <hr style="border: 0; border-top: 1px solid var(--color-border);">
        <div>
            <strong style="color: var(--color-primary); font-size: 0.85rem; text-transform: uppercase;">Company Information</strong>
            <div style="font-weight: 700; font-size: 1.05rem; margin-top: 4px;">${registrationData.legalName}</div>
            <div style="color: var(--color-subtext);">${registrationData.website} • ${registrationData.industry} • ${registrationData.companySize}</div>
            <div style="color: var(--color-subtext); margin-top: 4px;">Location: ${registrationData.city}, ${registrationData.state ? registrationData.state + ', ' : ''}${registrationData.country}</div>
        </div>
        <hr style="border: 0; border-top: 1px solid var(--color-border);">
        <div>
            <strong style="color: var(--color-primary); font-size: 0.85rem; text-transform: uppercase;">Hiring Workspace Metrics</strong>
            <div style="color: var(--color-subtext); margin-top: 4px;">Type: ${registrationData.companyType || 'Privately Owned'} • Volume: ${registrationData.annualHiringVolume || '1-10 hires/year'}</div>
            <div style="color: var(--color-subtext); margin-top: 2px;">Recruiters: ${registrationData.expectedRecruiters} • Interviewers: ${registrationData.expectedInterviewers}</div>
        </div>
        <hr style="border: 0; border-top: 1px solid var(--color-border);">
        <div>
            <strong style="color: var(--color-primary); font-size: 0.85rem; text-transform: uppercase;">Uploaded Verification Documents</strong>
            <div style="margin-top: 6px; display: flex; flex-direction: column; gap: 6px; font-size: 0.9rem;">
                <div>✓ Incorporation: <strong>${uploadedFiles['incorporationDoc'] ? uploadedFiles['incorporationDoc'].name : 'Not uploaded'}</strong></div>
                <div>✓ Tax / EIN: <strong>${uploadedFiles['taxDoc'] ? uploadedFiles['taxDoc'].name : 'Not uploaded'}</strong></div>
                ${uploadedFiles['addressDoc'] ? `<div>✓ Address Proof: <strong>${uploadedFiles['addressDoc'].name}</strong></div>` : ''}
                ${uploadedFiles['logoDoc'] ? `<div>✓ Company Logo: <strong>${uploadedFiles['logoDoc'].name}</strong></div>` : ''}
            </div>
        </div>
    `;
}

async function submitCompanyRegistration() {
    saveStepData();
    const btn = document.getElementById('submit-btn');
    btn.disabled = true;
    btn.textContent = 'Submitting Registration...';
    clearAlert();

    try {
        const formData = new FormData();

        // Append all text/scalar fields from registrationData
        Object.keys(registrationData).forEach(key => {
            if (key !== 'documents' && registrationData[key] !== null && registrationData[key] !== undefined) {
                formData.append(key, registrationData[key]);
            }
        });

        // Append verification files
        const docKeys = ['incorporationDoc', 'taxDoc', 'addressDoc', 'logoDoc'];
        docKeys.forEach(docKey => {
            if (uploadedFiles[docKey] && uploadedFiles[docKey].file) {
                formData.append('files', uploadedFiles[docKey].file);
                formData.append('docTypes', docKey);
                formData.append(docKey, uploadedFiles[docKey].file);
            }
        });

        const response = await fetch('/api/company/register', {
            method: 'POST',
            body: formData
        });

        const result = await response.json();

        if (!response.ok || !result.success) {
            throw new Error(result.message || 'Registration failed.');
        }

        const data = result.data;

        // Store JWT token if provided
        if (data.token) {
            localStorage.setItem('auth_token', data.token);
            localStorage.setItem('hyrr_access_token', data.token);
            localStorage.setItem('user_email', data.ownerEmail);
            localStorage.setItem('company_id', data.companyId);
            if (typeof storage !== 'undefined' && storage.setAuth) {
                storage.setAuth({
                    token: data.token,
                    user: { email: data.ownerEmail, companyId: data.companyId, role: 'COMPANY_OWNER' }
                });
            }
        }

        // Show step 6 completion screen
        document.querySelectorAll('.wizard-step-form').forEach(el => {
            el.classList.add('hidden-step');
            el.classList.add('hidden');
        });
        const completionEl = document.getElementById('step-6-completion');
        if (completionEl) {
            completionEl.classList.remove('hidden-step');
            completionEl.classList.remove('hidden');
        }
        // Mark as step 7 so the beforeunload guard (steps 1-6) no longer fires
        currentStep = 7;

        const titleEl = document.getElementById('completion-title');
        const msgEl = document.getElementById('completion-message');
        const detailsEl = document.getElementById('completion-details-box');
        const iconEl = document.getElementById('completion-status-icon');
        const docsCount = data.uploadedDocumentsCount != null ? data.uploadedDocumentsCount : Object.keys(uploadedFiles).length;

        if (data.status === 'ACTIVE' || data.verificationStatus === 'APPROVED') {
            iconEl.style.background = '#D1FAE5';
            iconEl.style.color = '#10B981';
            iconEl.textContent = '✓';

            titleEl.textContent = 'Company Auto-Approved & Workspace Active!';
            msgEl.textContent = data.message || 'Your organization domain matched cleanly and has been auto-verified.';

            detailsEl.innerHTML = `
                <div style="margin-bottom: 8px;"><strong>Organization:</strong> ${data.companyName}</div>
                <div style="margin-bottom: 8px;"><strong>Status:</strong> <span style="color:#059669; font-weight:700;">ACTIVE (VERIFIED)</span></div>
                <div style="margin-bottom: 8px;"><strong>Domain Match:</strong> <span style="color:#059669; font-weight:700;">${data.domainMatched ? 'VERIFIED' : 'PENDING'}</span></div>
                <div><strong>Verification Documents:</strong> <span style="color:#059669; font-weight:700;">${docsCount} Stored Securely</span></div>
            `;
        } else {
            iconEl.style.background = '#FEF3C7';
            iconEl.style.color = '#D97706';
            iconEl.textContent = '⏱';

            titleEl.textContent = 'Registration Submitted — Under Review';
            msgEl.textContent = data.message || 'Your registration has been submitted and is currently in the compliance review queue.';

            detailsEl.innerHTML = `
                <div style="margin-bottom: 8px;"><strong>Organization:</strong> ${data.companyName}</div>
                <div style="margin-bottom: 8px;"><strong>Status:</strong> <span style="color:#D97706; font-weight:700;">UNDER REVIEW</span></div>
                <div style="margin-bottom: 8px;"><strong>Risk Level:</strong> ${data.riskLevel || 'MEDIUM'}</div>
                <div style="margin-bottom: 8px;"><strong>Verification Documents:</strong> <span style="color:#2563EB; font-weight:700;">${docsCount} Stored for Compliance Review</span></div>
                <div><strong>Next Step:</strong> You will receive an email once Super Admin review is completed.</div>
            `;
        }

    } catch (err) {
        btn.disabled = false;
        btn.textContent = 'Submit Registration & Create Workspace';
        showAlert(err.message || 'An error occurred during submission. Please try again.', 'error');
    }
}

function togglePasswordVisibility(inputId, iconId) {
    const input = document.getElementById(inputId);
    const icon = document.getElementById(iconId);
    if (!input || !icon) return;

    if (input.type === 'password') {
        input.type = 'text';
        icon.innerHTML = `
            <path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19m-6.72-1.07a3 3 0 1 1-4.24-4.24"></path>
            <line x1="1" y1="1" x2="23" y2="23"></line>
        `;
    } else {
        input.type = 'password';
        icon.innerHTML = `
            <path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"></path>
            <circle cx="12" cy="12" r="3"></circle>
        `;
    }
}

function setupPasswordStrengthMeter() {
    const passwordInput = document.getElementById('password');
    const bar = document.getElementById('password-strength-bar');
    const label = document.getElementById('password-strength-label');

    const reqLength = document.getElementById('req-length');
    const reqUppercase = document.getElementById('req-uppercase');
    const reqNumber = document.getElementById('req-number');
    const reqSpecial = document.getElementById('req-special');

    if (!passwordInput) return;

    passwordInput.addEventListener('input', () => {
        const val = passwordInput.value;

        const hasLength = val.length >= 8;
        const hasUppercase = /[A-Z]/.test(val);
        const hasNumber = /[0-9]/.test(val);
        const hasSpecial = /[^A-Za-z0-9]/.test(val);

        updateReqItem(reqLength, hasLength, 'At least 8 characters');
        updateReqItem(reqUppercase, hasUppercase, 'One uppercase letter (A-Z)');
        updateReqItem(reqNumber, hasNumber, 'One number (0-9)');
        updateReqItem(reqSpecial, hasSpecial, 'One special character (!@#$%^&*)');

        let strength = 0;
        if (hasLength) strength += 25;
        if (hasUppercase) strength += 25;
        if (hasNumber) strength += 25;
        if (hasSpecial) strength += 25;

        if (bar) {
            bar.style.width = strength + '%';
            if (strength <= 25) {
                bar.style.backgroundColor = '#EF4444';
                if (label) label.textContent = val ? 'Weak password' : 'Password strength';
            } else if (strength <= 50) {
                bar.style.backgroundColor = '#F59E0B';
                if (label) label.textContent = 'Fair password';
            } else if (strength <= 75) {
                bar.style.backgroundColor = '#3B82F6';
                if (label) label.textContent = 'Good password';
            } else {
                bar.style.backgroundColor = '#10B981';
                if (label) label.textContent = 'Strong password';
            }
        }
    });
}

function updateReqItem(el, isMet, text) {
    if (!el) return;
    if (isMet) {
        el.classList.add('met');
        el.innerHTML = `<span class="req-icon">✓</span> ${text}`;
    } else {
        el.classList.remove('met');
        el.innerHTML = `<span class="req-icon">•</span> ${text}`;
    }
}

function setupAutosaveListener() {
    window.addEventListener('beforeunload', (e) => {
        if (currentStep > 1 && currentStep < 7) {
            e.preventDefault();
            e.returnValue = '';
        }
    });
}

function enterCompanyWorkspace() {
    // Remove all beforeunload guards before navigating — no "Leave site?" dialog
    currentStep = 7;
    const btn = document.getElementById('btn-enter-workspace');
    if (btn) {
        btn.disabled = true;
        btn.classList.add('loading');
        btn.querySelector('.btn-workspace-text').textContent = 'Opening Workspace...';
    }
    // Small delay for the button animation to play, then navigate
    setTimeout(() => {
        window.location.href = 'company.html';
    }, 600);
}

function validateEmail(email) {
    return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);
}

function showAlert(msg, type = 'error') {
    const container = document.getElementById('alert-container');
    if (!container) return;

    container.innerHTML = `
        <div class="alert-box ${type === 'error' ? 'alert-error' : 'alert-info'}">
            ${msg}
        </div>
    `;
}

function clearAlert() {
    const container = document.getElementById('alert-container');
    if (container) container.innerHTML = '';
}

/* =========================================
   FILE UPLOAD HANDLERS
   ========================================= */

function triggerFileInput(id) {
    const input = document.getElementById(id);
    if (input) input.click();
}

function handleFileSelect(docType, input) {
    if (!input || !input.files || !input.files[0]) return;
    const file = input.files[0];

    // Max 10MB limit
    if (file.size > 10 * 1024 * 1024) {
        showFieldError(docType, 'File size exceeds 10MB limit. Please choose a smaller file.');
        input.value = '';
        return;
    }

    clearFieldError(docType);
    uploadedFiles[docType] = {
        name: file.name,
        size: file.size,
        file: file
    };

    const card = document.getElementById(`card-${docType}`);
    const nameEl = document.getElementById(`name-${docType}`);
    const sizeEl = document.getElementById(`size-${docType}`);

    if (card) card.classList.add('has-file');
    if (nameEl) {
        nameEl.textContent = file.name;
        nameEl.title = file.name;
    }
    if (sizeEl) sizeEl.textContent = formatFileSize(file.size);
}

function removeUploadedFile(event, docType) {
    if (event) event.stopPropagation();
    delete uploadedFiles[docType];

    const input = document.getElementById(docType);
    if (input) input.value = '';

    const card = document.getElementById(`card-${docType}`);
    if (card) card.classList.remove('has-file');
}

function formatFileSize(bytes) {
    if (bytes < 1024) return bytes + ' B';
    else if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB';
    else return (bytes / (1024 * 1024)).toFixed(1) + ' MB';
}

function setupFileDropZones() {
    const docTypes = ['incorporationDoc', 'taxDoc', 'addressDoc', 'logoDoc'];
    docTypes.forEach(docType => {
        const card = document.getElementById(`card-${docType}`);
        const input = document.getElementById(docType);
        if (!card || !input) return;

        card.addEventListener('dragover', (e) => {
            e.preventDefault();
            e.stopPropagation();
            card.classList.add('drag-over');
        });

        card.addEventListener('dragleave', (e) => {
            e.preventDefault();
            e.stopPropagation();
            card.classList.remove('drag-over');
        });

        card.addEventListener('drop', (e) => {
            e.preventDefault();
            e.stopPropagation();
            card.classList.remove('drag-over');
            if (e.dataTransfer && e.dataTransfer.files && e.dataTransfer.files.length > 0) {
                input.files = e.dataTransfer.files;
                handleFileSelect(docType, input);
            }
        });
    });
}

window.triggerFileInput = triggerFileInput;
window.handleFileSelect = handleFileSelect;
window.removeUploadedFile = removeUploadedFile;

