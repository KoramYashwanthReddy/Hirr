import { companyRegisterApi } from './api.js';

let currentStep = 1;
let registrationResult = null;
let verifiedSessionToken = null;
let verifiedEmail = null;
let otpCountdownInterval = null;
const uploadedFilesMap = new Map();

window.handleSendOtp = async function(isResend = false) {
    const emailInput = document.getElementById('otp-email-input');
    const errEl = document.getElementById('err-otp-email');
    const sendBtn = document.getElementById('btn-send-otp');
    const emailVal = emailInput ? emailInput.value.trim() : '';

    if (!emailVal || !emailVal.includes('@')) {
        if (errEl) {
            errEl.innerHTML = 'Valid work email address is required';
            errEl.style.display = 'block';
        }
        if (emailInput) emailInput.classList.add('is-invalid');
        return;
    }

    if (errEl) errEl.style.display = 'none';
    if (emailInput) emailInput.classList.remove('is-invalid');

    if (sendBtn) {
        sendBtn.disabled = true;
        sendBtn.textContent = 'Sending Code...';
    }

    try {
        const res = await companyRegisterApi.sendOtp(emailVal);
        document.getElementById('otp-target-email-text').textContent = res.data.email || emailVal;

        // Switch to OTP verify view
        document.getElementById('otp-send-view').style.display = 'none';
        document.getElementById('otp-verify-view').style.display = 'block';

        // Clear and focus first OTP digit box
        for (let i = 1; i <= 6; i++) {
            const box = document.getElementById(`otp-digit-${i}`);
            if (box) box.value = '';
        }
        document.getElementById('otp-digit-1')?.focus();

        startOtpTimer(res.data.expiresInSeconds || 600);
        if (isResend) alert('A new 6-digit verification code has been sent to your email.');
    } catch (err) {
        const isDuplicate = (err.message && (err.message.includes('already exists') || err.message.includes('exists')));
        const displayMsg = isDuplicate 
            ? 'An account with this work email already exists.'
            : (err.message || 'Failed to send OTP code. Please try again.');

        if (errEl) {
            errEl.innerHTML = `
                <div class="otp-error-alert">
                    <span>${displayMsg}</span>
                    ${isDuplicate ? '<a href="/auth/login/" class="otp-error-link">Sign in &rarr;</a>' : ''}
                </div>
            `;
            errEl.style.display = 'block';
        }
        if (emailInput) emailInput.classList.add('is-invalid');
    } finally {
        if (sendBtn) {
            sendBtn.disabled = false;
            sendBtn.textContent = 'Send Verification Code';
        }
    }
};

window.handleVerifyOtp = async function() {
    let code = '';
    for (let i = 1; i <= 6; i++) {
        code += (document.getElementById(`otp-digit-${i}`)?.value || '');
    }

    if (code.length < 6) {
        const verifyErr = document.getElementById('err-otp-verify');
        if (verifyErr) {
            verifyErr.innerHTML = `
                <div class="otp-error-alert" style="margin-top:0;">
                    <span>Please enter all 6 digits of your verification code.</span>
                </div>
            `;
            verifyErr.style.display = 'block';
        }
        return;
    }

    const emailVal = document.getElementById('otp-target-email-text').textContent.trim();
    const verifyBtn = document.getElementById('btn-verify-otp');
    if (verifyBtn) {
        verifyBtn.disabled = true;
        verifyBtn.textContent = 'Verifying...';
    }

    try {
        const res = await companyRegisterApi.verifyOtp(emailVal, code);
        if (res.success && res.data && res.data.verified) {
            verifiedSessionToken = res.data.verificationSessionToken;
            verifiedEmail = res.data.email;

            // Stop timer
            if (otpCountdownInterval) clearInterval(otpCountdownInterval);

            // Hide OTP Gate Card & Display Registration Wizard Header + Forms
            document.getElementById('otp-gate-container').style.display = 'none';
            document.getElementById('registration-wizard-header').style.display = 'block';
            document.getElementById('wizard-forms-wrapper').style.display = 'block';

            // Render prominent success banner
            const alertBox = document.getElementById('alert-container');
            if (alertBox) {
                alertBox.innerHTML = `
                    <div class="verification-success-alert">
                        <div style="display:flex; align-items:center; gap:12px;">
                            <div class="success-icon-badge">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#059669" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><polyline points="20 6 9 17 4 12"/></svg>
                            </div>
                            <div>
                                <strong style="color:#065F46; font-size:14px; font-weight:700;">Business Email Verified Successfully</strong>
                                <div style="color:#047857; font-size:13px; margin-top:2px;">We have verified <strong>${verifiedEmail}</strong> and auto-filled your work email address below. Please complete your company registration details.</div>
                            </div>
                        </div>
                        <button type="button" onclick="this.parentElement.remove()" class="close-alert-btn">&times;</button>
                    </div>
                `;
            }

            // Auto-populate & lock verified email field in Step 1
            const workEmailInput = document.getElementById('workEmail');
            if (workEmailInput) {
                workEmailInput.value = verifiedEmail;
                workEmailInput.readOnly = true;
                workEmailInput.classList.add('verified-readonly');
            }

            window.goToStep(1);
        } else {
            const verifyErr = document.getElementById('err-otp-verify');
            if (verifyErr) {
                verifyErr.innerHTML = `
                    <div class="otp-error-alert" style="margin-top:0;">
                        <span>${res.message || 'Verification failed. Please check the code and try again.'}</span>
                    </div>
                `;
                verifyErr.style.display = 'block';
            }
        }
    } catch (err) {
        const verifyErr = document.getElementById('err-otp-verify');
        if (verifyErr) {
            verifyErr.innerHTML = `
                <div class="otp-error-alert" style="margin-top:0;">
                    <span>${err.message || 'OTP verification failed.'}</span>
                </div>
            `;
            verifyErr.style.display = 'block';
        }
    } finally {
        if (verifyBtn) {
            verifyBtn.disabled = false;
            verifyBtn.textContent = 'Verify Email';
        }
    }
};

window.handleChangeEmailPrompt = function() {
    if (confirm('Changing your work email address will cancel current verification and restart email verification. Continue?')) {
        if (verifiedSessionToken) {
            companyRegisterApi.changeEmail(verifiedSessionToken);
        }
        verifiedSessionToken = null;
        verifiedEmail = null;
        if (otpCountdownInterval) clearInterval(otpCountdownInterval);

        // Clear alerts & reset views
        const alertBox = document.getElementById('alert-container');
        if (alertBox) alertBox.innerHTML = '';

        document.getElementById('registration-wizard-header').style.display = 'none';
        document.getElementById('wizard-forms-wrapper').style.display = 'none';
        document.getElementById('otp-gate-container').style.display = 'block';
        document.getElementById('otp-verify-view').style.display = 'none';
        document.getElementById('otp-send-view').style.display = 'block';
        
        const emailInput = document.getElementById('otp-email-input');
        if (emailInput) {
            emailInput.value = '';
            emailInput.focus();
        }
    }
};

function startOtpTimer(seconds) {
    if (otpCountdownInterval) clearInterval(otpCountdownInterval);
    let remaining = seconds;
    const timerDisplay = document.getElementById('otp-timer-display');

    function update() {
        const m = Math.floor(remaining / 60);
        const s = remaining % 60;
        if (timerDisplay) {
            timerDisplay.textContent = `Code expires in ${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
        }
        if (remaining <= 0) {
            clearInterval(otpCountdownInterval);
            if (timerDisplay) timerDisplay.textContent = 'Code expired. Request a new code.';
        }
        remaining--;
    }
    update();
    otpCountdownInterval = setInterval(update, 1000);
}

const heroTitles = {
    1: { title: "Let’s get to know you", sub: "Set up your foundational profile to unlock personalized talent benchmarks, verified recruiters, and roles curated for your seniority." },
    2: { title: "Company Profile & Identity", sub: "Provide your official business identity, website domain, and headquarters location for verification." },
    3: { title: "Organization Metrics & Scope", sub: "Specify your company structure and hiring volume to tailor recruiter seats and workflow features." },
    4: { title: "Document Attachments", sub: "Upload official business documents to verify organizational identity and receive your verified badge." },
    5: { title: "Compliance & Security Signals", sub: "Hirr evaluates domain matching, duplicate checks, and security signals for auto-approval." },
    6: { title: "Review & Workspace Launch", sub: "Verify your registration details before launching your official organization workspace." }
};

window.goToStep = function(step) {
    if (step < 1 || step > 6) return;
    currentStep = step;

    // Update Step Subheader
    const counterText = document.getElementById('step-counter-text');
    if (counterText) counterText.textContent = `STEP 0${step} / 06`;

    // Update Hero Title & Subtitle
    const heroTitle = document.getElementById('hero-step-title');
    const heroSub = document.getElementById('hero-step-subtitle');
    if (heroTitle && heroTitles[step]) heroTitle.textContent = heroTitles[step].title;
    if (heroSub && heroTitles[step]) heroSub.textContent = heroTitles[step].sub;

    // Toggle Forms
    for (let i = 1; i <= 6; i++) {
        const formEl = document.getElementById(`step-${i}-form`);
        const nodeEl = document.getElementById(`step-node-${i}`);
        if (formEl) formEl.classList.add('hidden-step');
        if (nodeEl) nodeEl.classList.remove('active', 'completed');
    }

    const activeForm = document.getElementById(`step-${step}-form`);
    const activeNode = document.getElementById(`step-node-${step}`);
    if (activeForm) activeForm.classList.remove('hidden-step');
    if (activeNode) activeNode.classList.add('active');

    // Mark previous nodes completed
    for (let i = 1; i < step; i++) {
        const prevNode = document.getElementById(`step-node-${i}`);
        if (prevNode) prevNode.classList.add('completed');
    }

    recalculateRegistrationProgress();

    if (step === 5) evaluateDomainSignal();
    if (step === 6) renderReviewSummary();

    window.scrollTo({ top: 0, behavior: 'smooth' });
};

window.handlePrevStep = function() {
    if (currentStep > 1) {
        window.goToStep(currentStep - 1);
    }
};

window.recalculateRegistrationProgress = function() {
    const requiredFields = [
        { id: 'firstName', weight: 15 },
        { id: 'lastName', weight: 15 },
        { id: 'workEmail', weight: 15 },
        { id: 'password', weight: 10 },
        { id: 'termsAccepted', weight: 5, isCheck: true },
        { id: 'legalName', weight: 10 },
        { id: 'website', weight: 10 },
        { id: 'industry', weight: 5 },
        { id: 'companySize', weight: 5 },
        { id: 'city', weight: 5 },
        { id: 'country', weight: 5 }
    ];

    let score = 0;
    requiredFields.forEach(f => {
        const el = document.getElementById(f.id);
        if (el) {
            if (f.isCheck ? el.checked : (el.value && el.value.trim().length > 0)) {
                score += f.weight;
            }
        }
    });

    if (uploadedFilesMap.has('incorporationDoc')) score += 5;
    if (uploadedFilesMap.has('taxDoc')) score += 5;

    const finalPct = Math.min(100, Math.max(10, score));
    const pctText = document.getElementById('step-percentage-text');
    const fillLine = document.getElementById('step-progress-fill');
    
    if (pctText) pctText.textContent = `${finalPct}% COMPLETED`;
    if (fillLine) fillLine.style.width = `${finalPct}%`;
};

window.handlePasswordInput = function() {
    const password = document.getElementById('password')?.value || '';
    const box = document.getElementById('pw-requirements-box');
    if (!box) return;

    if (password.length === 0) {
        box.classList.remove('visible');
        return;
    }

    const hasLen = password.length >= 8;
    const hasUpper = /[A-Z]/.test(password);
    const hasNum = /[0-9]/.test(password);
    const hasSpec = /[!@#$%^&*(),.?":{}|<>]/.test(password);

    updateReqItem('req-length', hasLen);
    updateReqItem('req-uppercase', hasUpper);
    updateReqItem('req-number', hasNum);
    updateReqItem('req-special', hasSpec);

    if (hasLen && hasUpper && hasNum && hasSpec) {
        box.classList.remove('visible');
    } else {
        box.classList.add('visible');
    }
};

function updateReqItem(id, isMet) {
    const item = document.getElementById(id);
    if (!item) return;
    if (isMet) {
        item.classList.add('met');
    } else {
        item.classList.remove('met');
    }
}

window.togglePasswordVisibility = function(inputId, iconId) {
    const input = document.getElementById(inputId);
    if (input) {
        input.type = input.type === 'password' ? 'text' : 'password';
    }
};

window.selectRadioCard = function(labelEl, hiddenInputId, val) {
    const cards = labelEl.parentElement.querySelectorAll('.stage-option-card, .option-radio-card');
    cards.forEach(c => c.classList.remove('active'));
    labelEl.classList.add('active');

    const hidden = document.getElementById(hiddenInputId);
    if (hidden) hidden.value = val;
    recalculateRegistrationProgress();
};

window.addSuggestion = function(text) {
    const desc = document.getElementById('description');
    if (desc) {
        desc.value = text;
        window.handleDescriptionCount();
        window.recalculateRegistrationProgress();
    }
};

window.handleDescriptionCount = function() {
    const desc = document.getElementById('description')?.value || '';
    const charEl = document.getElementById('desc-char-count');
    if (charEl) charEl.textContent = `${desc} (${desc.length} / 120)`;
};

window.triggerFileInput = function(id) {
    const input = document.getElementById(id);
    if (input) input.click();
};

window.handleFileSelect = function(id, inputEl) {
    if (inputEl.files && inputEl.files[0]) {
        const file = inputEl.files[0];
        uploadedFilesMap.set(id, file);

        const card = document.getElementById(`card-${id}`);
        const nameLabel = document.getElementById(`name-${id}`);

        if (card) card.classList.add('has-file');
        if (nameLabel) nameLabel.textContent = file.name;

        // Logo image preview
        if (id === 'logoDoc' && file.type.startsWith('image/')) {
            const reader = new FileReader();
            reader.onload = function(e) {
                const previewBox = document.getElementById('logo-preview-box');
                if (previewBox) {
                    previewBox.innerHTML = `<img src="${e.target.result}" alt="Logo Preview">`;
                }
            };
            reader.readAsDataURL(file);
        }

        recalculateRegistrationProgress();
    }
};

window.removeUploadedFile = function(evt, id) {
    if (evt) evt.stopPropagation();
    uploadedFilesMap.delete(id);

    const input = document.getElementById(id);
    if (input) input.value = '';

    const card = document.getElementById(`card-${id}`);
    if (card) card.classList.remove('has-file');

    if (id === 'logoDoc') {
        const previewBox = document.getElementById('logo-preview-box');
        if (previewBox) previewBox.innerHTML = `<span class="avatar-placeholder-icon">🏢</span>`;
    }

    recalculateRegistrationProgress();
};

window.evaluateDomainSignal = async function() {
    const email = document.getElementById('workEmail')?.value || '';
    const website = document.getElementById('website')?.value || '';
    const container = document.getElementById('domain-signal-container');
    const badgeStep5 = document.getElementById('step4-domain-badge');

    if (!email || !website) return;

    try {
        const res = await companyRegisterApi.checkDomain(email, website);
        if (res && res.success && res.data) {
            const isMatch = res.data.domainMatched;
            const matchText = isMatch ? 'DOMAIN MATCHED ✓' : 'DOMAIN MISMATCH';

            if (container) {
                container.innerHTML = `
                    <div style="margin-top: 8px; font-size: 0.8rem; font-weight: 700; color: ${isMatch ? '#065F46' : '#92400E'}; background: ${isMatch ? '#D1FAE5' : '#FEF3C7'}; padding: 6px 12px; border-radius: 6px; display: inline-block;">
                        ${matchText} (${res.data.emailDomain} == ${res.data.websiteDomain})
                    </div>
                `;
            }

            if (badgeStep5) {
                badgeStep5.textContent = matchText;
                badgeStep5.className = `signal-badge ${isMatch ? 'match' : 'evaluating'}`;
            }
        }
    } catch (e) {
        console.warn('Domain check evaluation warning:', e);
    }
};

function renderReviewSummary() {
    const container = document.getElementById('review-summary-container');
    if (!container) return;

    const firstName = document.getElementById('firstName')?.value || '';
    const lastName = document.getElementById('lastName')?.value || '';
    const workEmail = document.getElementById('workEmail')?.value || '';
    const legalName = document.getElementById('legalName')?.value || '';
    const website = document.getElementById('website')?.value || '';
    const industry = document.getElementById('industry')?.value || '';
    const companySize = document.getElementById('companySize')?.value || '';
    const country = document.getElementById('country')?.value || '';
    const city = document.getElementById('city')?.value || '';

    container.innerHTML = `
        <div style="display: grid; grid-template-columns: repeat(2, 1fr); gap: 16px;">
            <div><strong style="color:#64748B; font-size:0.8rem; display:block;">OWNER NAME</strong> ${firstName} ${lastName}</div>
            <div><strong style="color:#64748B; font-size:0.8rem; display:block;">WORK EMAIL</strong> ${workEmail}</div>
            <div><strong style="color:#64748B; font-size:0.8rem; display:block;">COMPANY NAME</strong> ${legalName}</div>
            <div><strong style="color:#64748B; font-size:0.8rem; display:block;">WEBSITE</strong> ${website}</div>
            <div><strong style="color:#64748B; font-size:0.8rem; display:block;">INDUSTRY & SIZE</strong> ${industry} (${companySize})</div>
            <div><strong style="color:#64748B; font-size:0.8rem; display:block;">LOCATION</strong> ${city}, ${country}</div>
        </div>
    `;
}

window.saveDraftProgress = function() {
    alert('Progress draft saved to cloud automatically.');
};

window.submitCompanyRegistration = async function() {
    const submitBtn = document.getElementById('submit-btn');
    if (submitBtn) {
        submitBtn.disabled = true;
        submitBtn.textContent = 'Launching Workspace...';
    }

    const formData = new FormData();
    formData.append('verificationSessionToken', verifiedSessionToken || '');
    formData.append('firstName', document.getElementById('firstName')?.value || '');
    formData.append('lastName', document.getElementById('lastName')?.value || '');
    formData.append('workEmail', document.getElementById('workEmail')?.value || '');
    formData.append('phone', document.getElementById('phone')?.value || '');
    formData.append('contactJobTitle', document.getElementById('contactJobTitle')?.value || '');
    formData.append('password', document.getElementById('password')?.value || '');
    formData.append('termsAccepted', document.getElementById('termsAccepted')?.checked || false);

    formData.append('legalName', document.getElementById('legalName')?.value || '');
    formData.append('displayName', document.getElementById('displayName')?.value || document.getElementById('legalName')?.value || '');
    formData.append('website', document.getElementById('website')?.value || '');
    formData.append('industry', document.getElementById('industry')?.value || '');
    formData.append('companySize', document.getElementById('companySize')?.value || '');
    formData.append('country', document.getElementById('country')?.value || '');
    formData.append('state', document.getElementById('state')?.value || '');
    formData.append('city', document.getElementById('city')?.value || '');
    formData.append('postalCode', document.getElementById('postalCode')?.value || '');
    formData.append('registrationNumber', document.getElementById('registrationNumber')?.value || '');
    formData.append('taxId', document.getElementById('taxId')?.value || '');
    formData.append('description', document.getElementById('description')?.value || '');

    formData.append('companyType', document.getElementById('companyType')?.value || 'Private Equity / Venture Backed');
    formData.append('annualHiringVolume', document.getElementById('annualHiringVolume')?.value || '11-50 hires/year');
    formData.append('primaryHiringRegions', document.getElementById('primaryHiringRegions')?.value || '');
    formData.append('expectedRecruiters', document.getElementById('expectedRecruiters')?.value || '2');
    formData.append('expectedInterviewers', document.getElementById('expectedInterviewers')?.value || '5');

    // Attach documents
    if (uploadedFilesMap.has('incorporationDoc')) formData.append('incorporationDoc', uploadedFilesMap.get('incorporationDoc'));
    if (uploadedFilesMap.has('taxDoc')) formData.append('taxDoc', uploadedFilesMap.get('taxDoc'));
    if (uploadedFilesMap.has('addressDoc')) formData.append('addressDoc', uploadedFilesMap.get('addressDoc'));
    if (uploadedFilesMap.has('logoDoc')) formData.append('logoDoc', uploadedFilesMap.get('logoDoc'));

    try {
        const response = await companyRegisterApi.registerCompanyMultipart(formData);
        registrationResult = response;

        // Show Completion Screen
        document.getElementById('step-6-form')?.classList.add('hidden-step');
        document.getElementById('step-6-completion')?.classList.remove('hidden-step');

        const detailsBox = document.getElementById('completion-details-box');
        if (detailsBox && response && response.data) {
            detailsBox.innerHTML = `
                <div><strong>Company ID:</strong> ${response.data.companyId || 'N/A'}</div>
                <div><strong>Domain Match:</strong> ${response.data.domainMatched ? '✓ Verified Official Domain' : 'Standard Domain'}</div>
                <div><strong>Risk Assessment:</strong> ${response.data.riskLevel || 'LOW'} (Score: ${response.data.riskScore || 0})</div>
                <div><strong>Verification Status:</strong> <span style="color:#2563EB; font-weight:700;">${response.data.verificationStatus || 'SUBMITTED'}</span></div>
            `;
        }
    } catch (err) {
        alert(err.message || 'Company registration failed. Please verify fields and try again.');
    } finally {
        if (submitBtn) {
            submitBtn.disabled = false;
            submitBtn.textContent = 'Submit & Launch Workspace →';
        }
    }
};

window.enterCompanyWorkspace = function() {
    if (registrationResult && registrationResult.data && (registrationResult.data.status === 'ACTIVE' || registrationResult.data.verificationStatus === 'APPROVED')) {
        window.location.href = '/app/company-owner/dashboard/';
    } else {
        window.location.href = '/landing/company-register/workspace.html';
    }
};

document.addEventListener('DOMContentLoaded', () => {
    // Setup 6-digit OTP box navigation & paste support
    for (let i = 1; i <= 6; i++) {
        const box = document.getElementById(`otp-digit-${i}`);
        if (box) {
            box.addEventListener('keyup', (e) => {
                if (e.key >= '0' && e.key <= '9') {
                    if (i < 6) document.getElementById(`otp-digit-${i + 1}`)?.focus();
                    else handleVerifyOtp(); // Auto-verify on last digit!
                } else if (e.key === 'Backspace') {
                    if (i > 1 && !box.value) document.getElementById(`otp-digit-${i - 1}`)?.focus();
                }
            });

            box.addEventListener('paste', (e) => {
                const pasteData = (e.clipboardData || window.clipboardData).getData('text').trim();
                if (/^\d{6}$/.test(pasteData)) {
                    e.preventDefault();
                    for (let j = 0; j < 6; j++) {
                        const digitBox = document.getElementById(`otp-digit-${j + 1}`);
                        if (digitBox) digitBox.value = pasteData[j];
                    }
                    document.getElementById('otp-digit-6')?.focus();
                    handleVerifyOtp();
                }
            });
        }
    }
});
