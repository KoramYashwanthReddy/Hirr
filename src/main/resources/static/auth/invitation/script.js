document.addEventListener('DOMContentLoaded', async () => {
    const loadingState = document.getElementById('loadingState');
    const validState = document.getElementById('validState');
    const errorState = document.getElementById('errorState');
    const errorTitle = document.getElementById('errorTitle');
    const errorMessage = document.getElementById('errorMessage');

    const companyAvatar = document.getElementById('companyAvatar');
    const companyName = document.getElementById('companyName');
    const targetRoleBadge = document.getElementById('targetRoleBadge');
    const invitedByName = document.getElementById('invitedByName');
    const departmentName = document.getElementById('departmentName');
    const invitedEmail = document.getElementById('invitedEmail');
    const expiresAtDate = document.getElementById('expiresAtDate');
    const accountNotice = document.getElementById('accountNotice');
    const actionButtons = document.getElementById('actionButtons');

    const urlParams = new URLSearchParams(window.location.search);
    const token = urlParams.get('token') || urlParams.get('inviteToken');

    if (!token) {
        showError('Missing Invitation Token', 'No invitation token was supplied in the link. Please check your invitation email.');
        return;
    }

    try {
        const response = await fetch(`/api/invitations/${encodeURIComponent(token)}/validate`);
        const result = await response.json();

        if (!response.ok || !result.success || !result.data || !result.data.valid) {
            const data = result.data || {};
            showError('Invitation Unavailable', data.statusMessage || result.message || 'This invitation token is invalid or expired.');
            return;
        }

        const inv = result.data;
        renderValidInvitation(inv);

    } catch (err) {
        console.error('Failed to validate invitation:', err);
        showError('Network Error', 'Unable to connect to HirrApp servers. Please check your connection and try again.');
    }

    function showError(title, message) {
        loadingState.classList.add('hidden');
        validState.classList.add('hidden');
        errorState.classList.remove('hidden');
        if (title) errorTitle.textContent = title;
        if (message) errorMessage.textContent = message;
    }

    function renderValidInvitation(inv) {
        loadingState.classList.add('hidden');
        errorState.classList.add('hidden');
        validState.classList.remove('hidden');

        companyName.textContent = inv.companyName || 'Organization';
        companyAvatar.textContent = (inv.companyName || 'C').charAt(0).toUpperCase();
        targetRoleBadge.textContent = inv.roleDisplayName || inv.role || 'MEMBER';
        invitedByName.textContent = inv.invitedByName || 'Administrator';
        departmentName.textContent = inv.department || 'General';
        invitedEmail.textContent = inv.invitedEmail;
        expiresAtDate.textContent = inv.expiresAtFormatted || 'N/A';

        // Check active login state
        const authToken = localStorage.getItem('token') || sessionStorage.getItem('token');
        let currentUserEmail = null;

        if (authToken) {
            try {
                // Decode payload from JWT safely
                const payloadBase64 = authToken.split('.')[1];
                const decodedJson = JSON.parse(atob(payloadBase64));
                currentUserEmail = decodedJson.sub || decodedJson.email;
            } catch (e) {
                console.warn('Could not parse saved token:', e);
            }
        }

        actionButtons.innerHTML = '';

        if (!currentUserEmail) {
            // User not signed in
            accountNotice.className = 'account-notice-box info';
            accountNotice.innerHTML = `This invitation was issued to <strong>${escapeHtml(inv.invitedEmail)}</strong>.<br>Please sign in or create an account to accept this invitation.`;
            accountNotice.classList.remove('hidden');

            const loginBtn = document.createElement('a');
            loginBtn.className = 'btn btn-primary';
            loginBtn.href = `/auth/login/index.html?inviteToken=${encodeURIComponent(inv.invitationToken)}`;
            loginBtn.innerHTML = 'Sign In to Accept &rarr;';

            const registerBtn = document.createElement('a');
            registerBtn.className = 'btn btn-secondary';
            registerBtn.href = `/auth/register/index.html?inviteToken=${encodeURIComponent(inv.invitationToken)}`;
            registerBtn.innerHTML = 'Create Hirr Account';

            actionButtons.appendChild(loginBtn);
            actionButtons.appendChild(registerBtn);

        } else if (currentUserEmail.toLowerCase() === inv.invitedEmail.toLowerCase()) {
            // Authenticated matching email
            accountNotice.className = 'account-notice-box info';
            accountNotice.innerHTML = `✓ You are signed in as <strong>${escapeHtml(currentUserEmail)}</strong> matching this invitation.`;
            accountNotice.classList.remove('hidden');

            const activateBtn = document.createElement('button');
            activateBtn.className = 'btn btn-primary';
            activateBtn.innerHTML = 'Accept Invitation & Start Role Activation &rarr;';
            activateBtn.addEventListener('click', () => {
                window.location.href = `/app/onboarding/role-activation.html?token=${encodeURIComponent(inv.invitationToken)}`;
            });

            actionButtons.appendChild(activateBtn);

        } else {
            // Authenticated email mismatch
            accountNotice.className = 'account-notice-box warn';
            accountNotice.innerHTML = `⚠️ This invitation was sent to <strong>${escapeHtml(inv.invitedEmail)}</strong>.<br>You are currently signed in as <strong>${escapeHtml(currentUserEmail)}</strong>.`;
            accountNotice.classList.remove('hidden');

            const switchBtn = document.createElement('button');
            switchBtn.className = 'btn btn-primary';
            switchBtn.innerHTML = 'Switch Account';
            switchBtn.addEventListener('click', () => {
                localStorage.removeItem('token');
                sessionStorage.removeItem('token');
                window.location.href = `/auth/login/index.html?inviteToken=${encodeURIComponent(inv.invitationToken)}`;
            });

            const cancelBtn = document.createElement('a');
            cancelBtn.className = 'btn btn-secondary';
            cancelBtn.href = '/app/dashboard/index.html';
            cancelBtn.innerHTML = 'Cancel';

            actionButtons.appendChild(switchBtn);
            actionButtons.appendChild(cancelBtn);
        }
    }

    function escapeHtml(str) {
        if (!str) return '';
        return str.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
    }
});
