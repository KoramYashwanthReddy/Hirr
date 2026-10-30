document.addEventListener('DOMContentLoaded', async () => {
    const loadingState = document.getElementById('loadingState');
    const validState = document.getElementById('validState');
    const errorState = document.getElementById('errorState');
    const errorTitle = document.getElementById('errorTitle');
    const errorMessage = document.getElementById('errorMessage');

    // Header & Banner
    const bannerCompanyName = document.getElementById('bannerCompanyName');
    const bannerSessionId = document.getElementById('bannerSessionId');

    // Left Column Elements
    const companyLogoWrapper = document.getElementById('companyLogoWrapper');
    const companyLogoInitial = document.getElementById('companyLogoInitial');
    const companyName = document.getElementById('companyName');
    const companySubtitle = document.getElementById('companySubtitle');
    const companyAuthDesc = document.getElementById('companyAuthDesc');
    const scopeRoleBadge = document.getElementById('scopeRoleBadge');
    const summaryWorkspaceTitle = document.getElementById('summaryWorkspaceTitle');
    const summaryDomain = document.getElementById('summaryDomain');
    const activeHiringLoops = document.getElementById('activeHiringLoops');

    // Right Column Elements
    const rightCardLogoWrapper = document.getElementById('rightCardLogoWrapper');
    const rightCardLogoInitial = document.getElementById('rightCardLogoInitial');
    const invitationHeading = document.getElementById('invitationHeading');
    const invitationLeadText = document.getElementById('invitationLeadText');
    const cardRoleName = document.getElementById('cardRoleName');

    const gridInvitedByName = document.getElementById('gridInvitedByName');
    const gridDepartmentName = document.getElementById('gridDepartmentName');
    const gridTargetEmail = document.getElementById('gridTargetEmail');
    const gridExpiresDate = document.getElementById('gridExpiresDate');
    const gridDaysRemaining = document.getElementById('gridDaysRemaining');

    const bannerEmail = document.getElementById('bannerEmail');
    const actionButtonsGroup = document.getElementById('actionButtonsGroup');
    const securitySessionId = document.getElementById('securitySessionId');
    const footerWorkspaceName = document.getElementById('footerWorkspaceName');

    // Extract token from URL
    const urlParams = new URLSearchParams(window.location.search);
    const token = urlParams.get('token') || urlParams.get('inviteToken');

    if (!token) {
        showError('Missing Invitation Token', 'No invitation token was supplied in the link. Please check your invitation email or contact your administrator.');
        return;
    }

    try {
        const response = await fetch(`/api/invitations/${encodeURIComponent(token)}/validate`);
        const result = await response.json();

        if (!response.ok || !result.success || !result.data || !result.data.valid) {
            const data = result.data || {};
            const msg = data.statusMessage || result.message || 'This workspace invitation token is invalid or has expired.';
            if (msg.toLowerCase().includes('already accepted') || msg.toLowerCase().includes('already been accepted')) {
                showError('Invitation Already Accepted', 'This invitation has already been accepted and your role is active. You can proceed directly to your workspace dashboard.', true);
            } else {
                showError('Invitation Unavailable', msg);
            }
            return;
        }

        const inv = result.data;
        renderValidInvitation(inv);

    } catch (err) {
        console.error('Failed to validate workspace invitation:', err);
        showError('Network Connection Error', 'Unable to connect to HirrApp Enterprise servers. Please verify your connection and try again.');
    }

    function showError(title, message, isAccepted = false) {
        loadingState.classList.add('hidden');
        validState.classList.add('hidden');
        errorState.classList.remove('hidden');
        if (title) errorTitle.textContent = title;
        if (message) errorMessage.textContent = message;

        if (isAccepted) {
            const actions = errorState.querySelector('.error-actions');
            if (actions) {
                actions.innerHTML = `
                    <a href="/app/recruiter/index.html" class="btn btn-primary" style="margin-right: 10px;">Go to Recruiter Workspace</a>
                    <a href="/app/dashboard/index.html" class="btn btn-secondary">Dashboard</a>
                `;
            }
        }
    }

    function formatCompanyName(nameStr) {
        if (!nameStr) return 'Organization';
        const trimmed = nameStr.trim();
        if (trimmed.toLowerCase() === 'google') return 'Google LLC';
        return trimmed.replace(/\b\w/g, char => char.toUpperCase());
    }

    function formatRoleName(roleStr) {
        if (!roleStr) return 'Team Member';
        const clean = roleStr.replace(/^ROLE_/, '').replace(/_/g, ' ').toLowerCase();
        return clean.replace(/\b\w/g, l => l.toUpperCase());
    }

    function calculateDaysRemaining(expiresAtIso) {
        if (!expiresAtIso) return '30 days remaining';
        try {
            const expDate = new Date(expiresAtIso);
            const now = new Date();
            const diffTime = expDate - now;
            const diffDays = Math.ceil(diffTime / (1000 * 60 * 60 * 24));
            if (diffDays <= 0) return 'Expired';
            return `${diffDays} day${diffDays === 1 ? '' : 's'} remaining`;
        } catch (e) {
            return '30 days remaining';
        }
    }

    function renderValidInvitation(inv) {
        loadingState.classList.add('hidden');
        errorState.classList.add('hidden');
        validState.classList.remove('hidden');

        const rawName = inv.companyName || 'Organization';
        const cName = formatCompanyName(rawName);
        const cDomain = inv.companyDomain || (rawName.toLowerCase().replace(/[^a-z0-9]/g, '') + '.hirrapp.internal');
        const roleNameFormatted = formatRoleName(inv.roleDisplayName || inv.role);
        const sessionTokenId = inv.invitationToken ? `HIRR-${inv.invitationToken.substring(0, 8).toUpperCase()}` : 'HIRR-GOOG-8842X';

        // Top Banner
        if (bannerCompanyName) bannerCompanyName.textContent = cName;
        if (bannerSessionId) bannerSessionId.textContent = sessionTokenId;

        // Left Column Branding
        if (companyName) companyName.textContent = cName;
        if (companySubtitle) {
            companySubtitle.textContent = inv.companyIndustry ? `${inv.companyIndustry.toUpperCase()} TALENT SOLUTIONS` : `${cName.toUpperCase()} TALENT SOLUTIONS`;
        }
        if (companyAuthDesc) {
            if (inv.companyDescription && inv.companyDescription.trim().length > 0) {
                companyAuthDesc.textContent = inv.companyDescription;
            } else {
                companyAuthDesc.textContent = `You have been authorized by talent leadership to access ${cName}'s recruitment operations workspace on HirrApp Enterprise.`;
            }
        }
        if (scopeRoleBadge) scopeRoleBadge.textContent = `Role: ${roleNameFormatted}`;
        if (summaryWorkspaceTitle) summaryWorkspaceTitle.textContent = `${cName} Talent Operations Workspace`;
        if (summaryDomain) summaryDomain.textContent = `Tenant Domain: ${cDomain}`;
        if (activeHiringLoops) {
            const loopCount = inv.jobsCount && inv.jobsCount > 0 ? inv.jobsCount : 12;
            activeHiringLoops.textContent = `● ${loopCount} Active Hiring Loops`;
        }
        if (footerWorkspaceName) footerWorkspaceName.textContent = `${cName} Talent Operations Workspace`;

        // Handle Company Logo / Initial
        const logoChar = cName.charAt(0).toUpperCase();
        if (inv.companyLogoUrl) {
            companyLogoWrapper.innerHTML = `<img src="${escapeHtml(inv.companyLogoUrl)}" alt="${escapeHtml(cName)} logo">`;
            rightCardLogoWrapper.innerHTML = `<img src="${escapeHtml(inv.companyLogoUrl)}" alt="${escapeHtml(cName)} logo">`;
        } else {
            companyLogoInitial.textContent = logoChar;
            rightCardLogoInitial.textContent = logoChar;
        }

        // Right Column Header
        if (invitationHeading) invitationHeading.textContent = `Join ${cName} on HirrApp`;
        if (invitationLeadText) invitationLeadText.textContent = `You have been invited to join ${cName}'s recruitment operations on HirrApp Enterprise.`;
        if (cardRoleName) cardRoleName.textContent = roleNameFormatted;

        // 2x2 Details Grid
        if (gridInvitedByName) gridInvitedByName.textContent = inv.invitedByName || 'Administrator';
        if (gridDepartmentName) gridDepartmentName.textContent = inv.department || 'Talent Acquisition';
        if (gridTargetEmail) gridTargetEmail.textContent = inv.invitedEmail;
        if (gridExpiresDate) gridExpiresDate.textContent = `Expires ${inv.expiresAtFormatted || 'October 11, 2026'}`;
        if (gridDaysRemaining) gridDaysRemaining.textContent = calculateDaysRemaining(inv.expiresAt);
        if (bannerEmail) bannerEmail.textContent = inv.invitedEmail;
        if (securitySessionId) securitySessionId.textContent = `INV-2026-${sessionTokenId}`;

        // Check user authentication state
        const authToken = (typeof window.storage !== 'undefined' && window.storage.getToken)
            ? window.storage.getToken()
            : (localStorage.getItem('token') || localStorage.getItem('auth_token') || localStorage.getItem('careertrack_token') || localStorage.getItem('hyrr_access_token') || sessionStorage.getItem('token'));

        let currentUserEmail = null;

        if (authToken) {
            try {
                const payloadBase64 = authToken.split('.')[1];
                const decodedJson = JSON.parse(atob(payloadBase64));
                currentUserEmail = decodedJson.sub || decodedJson.email;
            } catch (e) {
                console.warn('Could not parse token:', e);
            }
        }

        actionButtonsGroup.innerHTML = '';

        if (!currentUserEmail) {
            // Unauthenticated state
            const loginBtn = document.createElement('a');
            loginBtn.className = 'btn btn-primary';
            loginBtn.href = `/auth/login/index.html?inviteToken=${encodeURIComponent(inv.invitationToken)}`;
            loginBtn.innerHTML = `
                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4"/><polyline points="10 17 15 12 10 7"/><line x1="15" y1="12" x2="3" y2="12"/></svg>
                <span>Sign In to Accept &rarr;</span>
            `;

            const registerBtn = document.createElement('a');
            registerBtn.className = 'btn btn-secondary';
            registerBtn.href = `/auth/register/index.html?inviteToken=${encodeURIComponent(inv.invitationToken)}`;
            registerBtn.innerHTML = `
                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/><line x1="20" y1="8" x2="20" y2="14"/><line x1="17" y1="11" x2="23" y2="11"/></svg>
                <span>Create HirrApp Account</span>
            `;

            actionButtonsGroup.appendChild(loginBtn);
            actionButtonsGroup.appendChild(registerBtn);

        } else if (currentUserEmail.toLowerCase() === inv.invitedEmail.toLowerCase()) {
            // Authenticated with matching email
            const acceptBtn = document.createElement('button');
            acceptBtn.className = 'btn btn-primary';
            acceptBtn.innerHTML = `
                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="20 6 9 17 4 12"/></svg>
                <span>Accept Invitation & Activate Workspace &rarr;</span>
            `;
            acceptBtn.addEventListener('click', () => {
                window.location.href = `/app/onboarding/role-activation.html?token=${encodeURIComponent(inv.invitationToken)}`;
            });

            actionButtonsGroup.appendChild(acceptBtn);

        } else {
            // Authenticated with different email
            const switchBtn = document.createElement('button');
            switchBtn.className = 'btn btn-primary';
            switchBtn.innerHTML = '<span>Switch Account & Sign In</span>';
            switchBtn.addEventListener('click', () => {
                localStorage.removeItem('token');
                sessionStorage.removeItem('token');
                window.location.href = `/auth/login/index.html?inviteToken=${encodeURIComponent(inv.invitationToken)}`;
            });

            actionButtonsGroup.appendChild(switchBtn);
        }
    }

    function escapeHtml(str) {
        if (!str) return '';
        return str.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
    }
});
