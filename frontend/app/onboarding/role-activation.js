document.addEventListener('DOMContentLoaded', async () => {
    let currentStep = 1;
    let activationId = null;
    let invitationToken = null;
    let profileData = null;
    let targetRole = 'RECRUITER';

    const headerCompanyName = document.getElementById('headerCompanyName');
    const currentStepLabel = document.getElementById('currentStepLabel');
    const progressPercentText = document.getElementById('progressPercentText');
    const progressBarFill = document.getElementById('progressBarFill');

    const btnBack = document.getElementById('btnBack');
    const btnSaveDraft = document.getElementById('btnSaveDraft');
    const btnContinue = document.getElementById('btnContinue');
    const btnConfirm = document.getElementById('btnConfirm');
    const statusAlert = document.getElementById('statusAlert');

    const urlParams = new URLSearchParams(window.location.search);
    invitationToken = urlParams.get('token') || urlParams.get('inviteToken');

    const token = (typeof window.storage !== 'undefined' && window.storage.getToken)
        ? window.storage.getToken()
        : (localStorage.getItem('token') || localStorage.getItem('auth_token') || localStorage.getItem('careertrack_token') || localStorage.getItem('hyrr_access_token') || sessionStorage.getItem('token'));

    if (!token) {
        window.location.href = `/auth/login/index.html?inviteToken=${encodeURIComponent(invitationToken || '')}`;
        return;
    }

    if (!invitationToken) {
        showAlert('No invitation token provided. Please return to your invitation link.', 'error');
        return;
    }

    // Step Node Click Listeners
    [1, 2, 3, 4].forEach(stepNum => {
        const node = document.getElementById(`nodeStep${stepNum}`);
        if (node) {
            node.addEventListener('click', () => {
                if (stepNum < currentStep || (profileData && profileData.status === 'READY_FOR_REVIEW')) {
                    goToStep(stepNum);
                }
            });
        }
    });

    // 1. Initialize Role Activation Session
    try {
        const initRes = await fetch('/api/role-activation', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Authorization': `Bearer ${token}`
            },
            body: JSON.stringify({ token: invitationToken })
        });

        const initResult = await initRes.json().catch(() => null);

        if (!initRes.ok || !initResult || !initResult.success) {
            const errorMsg = (initResult && (initResult.message || initResult.error))
                ? (initResult.message || initResult.error)
                : `Role activation request failed with HTTP ${initRes.status}.`;

            if (initRes.status === 401 || initRes.status === 403) {
                showAlert(`${errorMsg} Redirecting to login...`, 'error');
                setTimeout(() => {
                    if (typeof window.storage !== 'undefined' && window.storage.clearAuth) {
                        window.storage.clearAuth();
                    } else {
                        localStorage.removeItem('token');
                        localStorage.removeItem('auth_token');
                        localStorage.removeItem('careertrack_token');
                        localStorage.removeItem('hyrr_access_token');
                    }
                    window.location.href = `/auth/login/index.html?inviteToken=${encodeURIComponent(invitationToken || '')}`;
                }, 2500);
                return;
            }

            if (errorMsg.toLowerCase().includes('issued for') || errorMsg.toLowerCase().includes('switch accounts')) {
                showMismatchAlert(errorMsg, invitationToken);
                return;
            }

            if (errorMsg.includes('ACCEPTED') || errorMsg.toLowerCase().includes('already been accepted') || errorMsg.toLowerCase().includes('already been activated')) {
                showAlert('Your workspace role is already activated! Redirecting to workspace...', 'success');
                setTimeout(() => {
                    window.location.href = '/app/recruiter/index.html';
                }, 1500);
                return;
            }

            showAlert(errorMsg, 'error');
            return;
        }

        profileData = initResult.data;
        activationId = profileData.activationId;
        targetRole = profileData.targetRole || 'RECRUITER';

        if (profileData.status === 'COMPLETED' || profileData.verified) {
            showAlert(`Your ${profileData.targetRoleDisplayName || targetRole} workspace is already active! Redirecting to workspace...`, 'success');
            setTimeout(() => {
                const targetUrl = targetRole === 'RECRUITER' ? '/app/recruiter/index.html' : (targetRole === 'COMPANY_ADMIN' ? '/app/company-owner/index.html' : '/app/dashboard/index.html');
                window.location.href = targetUrl;
            }, 1200);
            return;
        }

        renderInitialProfile(profileData);
        renderDynamicRoleFields(targetRole, profileData.roleData || {});

        if (profileData.currentStep && profileData.currentStep > 1) {
            goToStep(Math.min(profileData.currentStep, 4));
        } else {
            goToStep(1);
        }

    } catch (err) {
        console.error('Failed to initiate role activation:', err);
        const detail = (err && err.message) ? err.message : 'Please check your connection and try refreshing.';
        showAlert(`Unable to connect to server: ${detail}`, 'error');
    }

    function renderInitialProfile(data) {
        const rawCompany = data.companyName || 'HirrApp Organization';
        const formattedCompany = rawCompany.charAt(0).toUpperCase() + rawCompany.slice(1);
        const badgeText = document.getElementById('companyBadgeText');
        if (badgeText) {
            badgeText.textContent = formattedCompany;
        } else if (headerCompanyName) {
            headerCompanyName.textContent = formattedCompany;
        }
        document.getElementById('firstName').value = getFirstName(data.userName);
        document.getElementById('lastName').value = getLastName(data.userName);
        document.getElementById('email').value = data.userEmail || '';
        document.getElementById('phone').value = data.phone || '';
        document.getElementById('targetRoleDisplay').value = data.targetRoleDisplayName || data.targetRole || '';

        const roleData = data.roleData || {};
        if (roleData.jobTitle) document.getElementById('jobTitle').value = roleData.jobTitle;
        if (roleData.department) document.getElementById('department').value = roleData.department;
        if (roleData.yearsOfExperience) document.getElementById('yearsOfExperience').value = roleData.yearsOfExperience;
        if (roleData.linkedinUrl) document.getElementById('linkedinUrl').value = roleData.linkedinUrl;
    }

    function getFirstName(fullName) {
        if (!fullName) return '';
        return fullName.split(' ')[0];
    }

    function getLastName(fullName) {
        if (!fullName || !fullName.includes(' ')) return '';
        return fullName.substring(fullName.indexOf(' ') + 1);
    }

    // Render Dynamic Role-Specific Fields
    function renderDynamicRoleFields(role, existingRoleData) {
        const container = document.getElementById('dynamicRoleFieldsContainer');
        container.innerHTML = '';

        const roleTitle = document.getElementById('roleStepTitle');
        const roleSubtitle = document.getElementById('roleStepSubtitle');

        if (role === 'RECRUITER') {
            roleTitle.textContent = 'Recruiter Profile Setup';
            roleSubtitle.textContent = 'Specify your primary recruiting areas, hiring domains, and sourcing specializations.';

            container.innerHTML = `
                <div class="form-grid">
                    <div class="form-group span-2">
                        <label>Primary Recruiting Areas</label>
                        <div class="pill-options-grid">
                            ${renderCheckboxPill('recruitingAreas', 'Tech & Engineering', existingRoleData.recruitingAreas)}
                            ${renderCheckboxPill('recruitingAreas', 'Product & Design', existingRoleData.recruitingAreas)}
                            ${renderCheckboxPill('recruitingAreas', 'Sales & Commercial', existingRoleData.recruitingAreas)}
                            ${renderCheckboxPill('recruitingAreas', 'Marketing & Ops', existingRoleData.recruitingAreas)}
                            ${renderCheckboxPill('recruitingAreas', 'Executive Leadership', existingRoleData.recruitingAreas)}
                        </div>
                    </div>
                    <div class="form-group span-2">
                        <label for="hiringDomains">Primary Hiring Domains / Tech Stacks</label>
                        <input type="text" id="hiringDomains" placeholder="e.g. Java, React, Cloud Architecture, DevOps" value="${escapeHtml(existingRoleData.hiringDomains || '')}">
                    </div>
                    <div class="form-group span-2">
                        <label for="primarySkills">Core Sourcing Skills</label>
                        <input type="text" id="primarySkills" placeholder="e.g. Headhunting, Boolean Search, Technical Vetting" value="${escapeHtml(existingRoleData.primarySkills || '')}">
                    </div>
                </div>
            `;
        } else if (role === 'HIRING_MANAGER') {
            roleTitle.textContent = 'Hiring Manager Profile Setup';
            roleSubtitle.textContent = 'Configure your management scope, teams managed, and requisition domains.';

            container.innerHTML = `
                <div class="form-grid">
                    <div class="form-group span-2">
                        <label for="teamsManaged">Teams / Business Units Managed *</label>
                        <input type="text" id="teamsManaged" required placeholder="e.g. Backend Platform Team, Product Engineering" value="${escapeHtml(existingRoleData.teamsManaged || '')}">
                    </div>
                    <div class="form-group">
                        <label for="managementExperience">Management Experience</label>
                        <select id="managementExperience">
                            <option value="1-2" ${existingRoleData.managementExperience === '1-2' ? 'selected' : ''}>1–2 Years</option>
                            <option value="3-5" ${existingRoleData.managementExperience === '3-5' || !existingRoleData.managementExperience ? 'selected' : ''}>3–5 Years</option>
                            <option value="5-10" ${existingRoleData.managementExperience === '5-10' ? 'selected' : ''}>5–10 Years</option>
                            <option value="10+" ${existingRoleData.managementExperience === '10+' ? 'selected' : ''}>10+ Years</option>
                        </select>
                    </div>
                    <div class="form-group span-2">
                        <label for="hiringAreas">Key Hiring Focus Areas</label>
                        <input type="text" id="hiringAreas" placeholder="e.g. Full Stack Engineers, Engineering Managers" value="${escapeHtml(existingRoleData.hiringAreas || '')}">
                    </div>
                </div>
            `;
        } else if (role === 'INTERVIEWER') {
            roleTitle.textContent = 'Interviewer Profile Setup';
            roleSubtitle.textContent = 'Specify your technical domains and interview evaluation capabilities.';

            container.innerHTML = `
                <div class="form-grid">
                    <div class="form-group span-2">
                        <label>Interview Evaluation Types</label>
                        <div class="pill-options-grid">
                            ${renderCheckboxPill('interviewTypes', 'Technical Coding', existingRoleData.interviewTypes)}
                            ${renderCheckboxPill('interviewTypes', 'System Architecture', existingRoleData.interviewTypes)}
                            ${renderCheckboxPill('interviewTypes', 'Behavioral & Cultural Fit', existingRoleData.interviewTypes)}
                            ${renderCheckboxPill('interviewTypes', 'Product & Domain Design', existingRoleData.interviewTypes)}
                        </div>
                    </div>
                    <div class="form-group span-2">
                        <label for="technicalAreas">Technical Expertise & Core Languages</label>
                        <input type="text" id="technicalAreas" placeholder="e.g. Distributed Systems, Java, AWS, Microservices" value="${escapeHtml(existingRoleData.technicalAreas || '')}">
                    </div>
                </div>
            `;
        } else {
            // COMPANY_ADMIN or OWNER
            roleTitle.textContent = 'Organization Governance Setup';
            roleSubtitle.textContent = 'Specify administrative responsibilities and management scope.';

            container.innerHTML = `
                <div class="form-grid">
                    <div class="form-group span-2">
                        <label for="adminScope">Administrative Scope & Responsibilities</label>
                        <input type="text" id="adminScope" placeholder="e.g. Team Hiring Governance, Budget Approvals, System Config" value="${escapeHtml(existingRoleData.adminScope || '')}">
                    </div>
                </div>
            `;
        }
    }

    function renderCheckboxPill(name, val, selectedList) {
        const isChecked = Array.isArray(selectedList) && selectedList.includes(val);
        return `
            <label class="pill-checkbox">
                <input type="checkbox" name="${name}" value="${escapeHtml(val)}" ${isChecked ? 'checked' : ''}>
                <span class="pill-tag">${escapeHtml(val)}</span>
            </label>
        `;
    }

    // Step Navigation
    function goToStep(stepNum) {
        currentStep = stepNum;

        // Hide all panes
        [1, 2, 3, 4].forEach(i => {
            const pane = document.getElementById(`paneStep${i}`);
            const node = document.getElementById(`nodeStep${i}`);
            if (pane) pane.classList.add('hidden');
            if (node) {
                node.classList.remove('active');
                if (i < currentStep) node.classList.add('completed');
                else node.classList.remove('completed');
            }
        });

        const activePane = document.getElementById(`paneStep${currentStep}`);
        const activeNode = document.getElementById(`nodeStep${currentStep}`);
        if (activePane) activePane.classList.remove('hidden');
        if (activeNode) activeNode.classList.add('active');

        // Progress text & bar update
        const stepTitles = [
            'Step 1 of 4: Confirm Identity',
            'Step 2 of 4: Professional Information',
            'Step 3 of 4: Role-Specific Details',
            'Step 4 of 4: Review & Confirmation'
        ];
        if (currentStepLabel) currentStepLabel.textContent = stepTitles[currentStep - 1];
        const pct = currentStep * 25;
        if (progressPercentText) progressPercentText.textContent = `${pct}% Complete`;
        if (progressBarFill) progressBarFill.style.width = `${pct}%`;

        // Buttons state
        if (btnBack) btnBack.classList.toggle('hidden', currentStep === 1);
        if (currentStep === 4) {
            if (btnContinue) btnContinue.classList.add('hidden');
            if (btnConfirm) btnConfirm.classList.remove('hidden');
            renderReviewSummary();
        } else {
            if (btnContinue) btnContinue.classList.remove('hidden');
            if (btnConfirm) btnConfirm.classList.add('hidden');
        }

        window.scrollTo({ top: 0, behavior: 'smooth' });
    }
    window.goToStep = goToStep;

    let isStepActionRunning = false;

    btnContinue.addEventListener('click', async () => {
        if (isStepActionRunning) return;
        if (!validateStep(currentStep)) return;
        isStepActionRunning = true;
        btnContinue.disabled = true;
        btnContinue.style.pointerEvents = 'none';
        btnContinue.style.opacity = '0.7';

        try {
            await saveStepData(currentStep, false);
            goToStep(currentStep + 1);
        } catch (err) {
            console.error('Error saving step data:', err);
        } finally {
            isStepActionRunning = false;
            btnContinue.disabled = false;
            btnContinue.style.pointerEvents = 'auto';
            btnContinue.style.opacity = '1';
        }
    });

    btnBack.addEventListener('click', () => {
        if (currentStep > 1) {
            goToStep(currentStep - 1);
        }
    });

    btnSaveDraft.addEventListener('click', async () => {
        if (isStepActionRunning) return;
        isStepActionRunning = true;
        btnSaveDraft.disabled = true;
        btnSaveDraft.style.pointerEvents = 'none';
        btnSaveDraft.style.opacity = '0.7';

        try {
            await saveStepData(currentStep, true);
            showAlert('Draft progress saved successfully.', 'success');
        } catch (err) {
            console.error('Error saving draft:', err);
        } finally {
            isStepActionRunning = false;
            btnSaveDraft.disabled = false;
            btnSaveDraft.style.pointerEvents = 'auto';
            btnSaveDraft.style.opacity = '1';
        }
    });

    // Form Validation for step
    function validateStep(step) {
        hideAlert();
        if (step === 1) {
            const fn = document.getElementById('firstName').value.trim();
            const ln = document.getElementById('lastName').value.trim();
            if (!fn || !ln) {
                showAlert('First Name and Last Name are required.', 'error');
                return false;
            }
        } else if (step === 2) {
            const jt = document.getElementById('jobTitle').value.trim();
            const dept = document.getElementById('department').value.trim();
            if (!jt || !dept) {
                showAlert('Job Title and Department are required.', 'error');
                return false;
            }
        }
        return true;
    }

    // Save Step Data to Backend
    async function saveStepData(step, isDraft) {
        const fn = document.getElementById('firstName').value.trim();
        const ln = document.getElementById('lastName').value.trim();
        const phone = document.getElementById('phone').value.trim();
        const jt = document.getElementById('jobTitle').value.trim();
        const dept = document.getElementById('department').value.trim();
        const yoe = document.getElementById('yearsOfExperience').value;
        const linkedin = document.getElementById('linkedinUrl').value.trim();

        // Extract role specific values
        const roleDataObj = {};
        if (targetRole === 'RECRUITER') {
            const selectedAreas = Array.from(document.querySelectorAll('input[name="recruitingAreas"]:checked')).map(cb => cb.value);
            roleDataObj.recruitingAreas = selectedAreas;
            roleDataObj.hiringDomains = document.getElementById('hiringDomains') ? document.getElementById('hiringDomains').value.trim() : '';
            roleDataObj.primarySkills = document.getElementById('primarySkills') ? document.getElementById('primarySkills').value.trim() : '';
        } else if (targetRole === 'HIRING_MANAGER') {
            roleDataObj.teamsManaged = document.getElementById('teamsManaged') ? document.getElementById('teamsManaged').value.trim() : '';
            roleDataObj.managementExperience = document.getElementById('managementExperience') ? document.getElementById('managementExperience').value : '';
            roleDataObj.hiringAreas = document.getElementById('hiringAreas') ? document.getElementById('hiringAreas').value.trim() : '';
        } else if (targetRole === 'INTERVIEWER') {
            const selectedTypes = Array.from(document.querySelectorAll('input[name="interviewTypes"]:checked')).map(cb => cb.value);
            roleDataObj.interviewTypes = selectedTypes;
            roleDataObj.technicalAreas = document.getElementById('technicalAreas') ? document.getElementById('technicalAreas').value.trim() : '';
        } else {
            roleDataObj.adminScope = document.getElementById('adminScope') ? document.getElementById('adminScope').value.trim() : '';
        }

        const body = {
            step: step,
            firstName: fn,
            lastName: ln,
            phone: phone,
            jobTitle: jt,
            department: dept,
            yearsOfExperience: yoe,
            linkedinUrl: linkedin,
            roleSpecificData: roleDataObj,
            isDraft: isDraft
        };

        try {
            const res = await fetch(`/api/role-activation/${activationId}`, {
                method: 'PATCH',
                headers: {
                    'Content-Type': 'application/json',
                    'Authorization': `Bearer ${token}`
                },
                body: JSON.stringify(body)
            });

            const result = await res.json();
            if (res.ok && result.success) {
                profileData = result.data;
            }
        } catch (e) {
            console.error('Failed to save step data:', e);
        }
    }

    // Render Review Step Summary
    function renderReviewSummary() {
        const fn = document.getElementById('firstName').value.trim();
        const ln = document.getElementById('lastName').value.trim();
        const em = document.getElementById('email').value.trim();
        const ph = document.getElementById('phone').value.trim();

        document.getElementById('reviewIdentity').innerHTML = `
            <div class="review-row"><span class="rev-label">Full Name</span><span class="rev-val">${escapeHtml(fn + ' ' + ln)}</span></div>
            <div class="review-row"><span class="rev-label">Email</span><span class="rev-val">${escapeHtml(em)}</span></div>
            <div class="review-row"><span class="rev-label">Phone</span><span class="rev-val">${escapeHtml(ph || 'Not provided')}</span></div>
            <div class="review-row"><span class="rev-label">Assigned Role</span><span class="rev-val font-bold">${escapeHtml(targetRole)}</span></div>
        `;

        const jt = document.getElementById('jobTitle').value.trim();
        const dept = document.getElementById('department').value.trim();
        const yoe = document.getElementById('yearsOfExperience').value;
        const linkedin = document.getElementById('linkedinUrl').value.trim();

        document.getElementById('reviewProfessional').innerHTML = `
            <div class="review-row"><span class="rev-label">Job Title</span><span class="rev-val">${escapeHtml(jt)}</span></div>
            <div class="review-row"><span class="rev-label">Department</span><span class="rev-val">${escapeHtml(dept)}</span></div>
            <div class="review-row"><span class="rev-label">Experience</span><span class="rev-val">${escapeHtml(yoe)} Years</span></div>
            <div class="review-row"><span class="rev-label">LinkedIn</span><span class="rev-val">${escapeHtml(linkedin || 'N/A')}</span></div>
        `;

        let specHtml = '';
        if (targetRole === 'RECRUITER') {
            const areas = Array.from(document.querySelectorAll('input[name="recruitingAreas"]:checked')).map(cb => cb.value).join(', ');
            const domains = document.getElementById('hiringDomains') ? document.getElementById('hiringDomains').value : '';
            specHtml = `
                <div class="review-row"><span class="rev-label">Recruiting Areas</span><span class="rev-val">${escapeHtml(areas || 'General')}</span></div>
                <div class="review-row"><span class="rev-label">Hiring Domains</span><span class="rev-val">${escapeHtml(domains || 'Standard')}</span></div>
            `;
        } else if (targetRole === 'HIRING_MANAGER') {
            const teams = document.getElementById('teamsManaged') ? document.getElementById('teamsManaged').value : '';
            specHtml = `<div class="review-row"><span class="rev-label">Teams Managed</span><span class="rev-val">${escapeHtml(teams)}</span></div>`;
        } else if (targetRole === 'INTERVIEWER') {
            const types = Array.from(document.querySelectorAll('input[name="interviewTypes"]:checked')).map(cb => cb.value).join(', ');
            specHtml = `<div class="review-row"><span class="rev-label">Evaluation Types</span><span class="rev-val">${escapeHtml(types || 'Standard')}</span></div>`;
        } else {
            const scope = document.getElementById('adminScope') ? document.getElementById('adminScope').value : '';
            specHtml = `<div class="review-row"><span class="rev-label">Admin Scope</span><span class="rev-val">${escapeHtml(scope || 'Organization Admin')}</span></div>`;
        }

        document.getElementById('reviewRoleSpecific').innerHTML = specHtml;
    }

    // Final Confirm & Activate Button Listener
    btnConfirm.addEventListener('click', async () => {
        const isConfirmed = document.getElementById('confirmationAccepted').checked;
        if (!isConfirmed) {
            showAlert('You must check the confirmation checkbox to activate your role.', 'error');
            return;
        }

        btnConfirm.disabled = true;
        btnConfirm.textContent = 'Activating Role...';

        try {
            const res = await fetch(`/api/role-activation/${activationId}/confirm`, {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    'Authorization': `Bearer ${token}`
                },
                body: JSON.stringify({ confirmationAccepted: true })
            });

            const result = await res.json();
            if (!res.ok || !result.success || !result.data) {
                showAlert(result.message || 'Role activation confirmation failed.', 'error');
                btnConfirm.disabled = false;
                btnConfirm.innerHTML = 'Confirm & Activate Role &rarr;';
                return;
            }

            const data = result.data;
            // Update token in storage
            if (data.token) {
                localStorage.setItem('token', data.token);
            }

            showAlert(`Role ${data.roleDisplayName || data.role} successfully activated! Redirecting to workspace...`, 'success');

            setTimeout(() => {
                window.location.href = data.redirectUrl || '/app/dashboard/index.html';
            }, 1200);

        } catch (e) {
            console.error('Role activation error:', e);
            showAlert('Network error during confirmation. Please try again.', 'error');
            btnConfirm.disabled = false;
            btnConfirm.innerHTML = 'Confirm & Activate Role &rarr;';
        }
    });

    function showAlert(msg, type) {
        statusAlert.className = `alert-box ${type}`;
        statusAlert.textContent = msg;
        statusAlert.classList.remove('hidden');
    }

    function showMismatchAlert(msg, inviteToken) {
        statusAlert.className = 'alert-box error';
        statusAlert.innerHTML = `
            <div style="display:flex; flex-direction:column; gap:12px;">
                <div><strong>Account Mismatch:</strong> ${escapeHtml(msg)}</div>
                <div>
                    <button type="button" class="btn btn-secondary" style="background:#FFFFFF; border:1px solid #CBD5E1; color:#0F172A; font-weight:600; padding:8px 16px; border-radius:6px; cursor:pointer;" onclick="switchAccountForInvite('${escapeHtml(inviteToken)}')">
                        Switch Account & Sign In &rarr;
                    </button>
                </div>
            </div>
        `;
        statusAlert.classList.remove('hidden');
    }

    window.switchAccountForInvite = function(inviteToken) {
        if (typeof window.storage !== 'undefined' && window.storage.clearAuth) {
            window.storage.clearAuth();
        } else {
            localStorage.removeItem('token');
            localStorage.removeItem('auth_token');
            localStorage.removeItem('careertrack_token');
            localStorage.removeItem('hyrr_access_token');
        }
        window.location.href = `/auth/login/index.html?inviteToken=${encodeURIComponent(inviteToken || '')}`;
    };

    function hideAlert() {
        statusAlert.classList.add('hidden');
    }

    function escapeHtml(str) {
        if (!str) return '';
        return str.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
    }
});
