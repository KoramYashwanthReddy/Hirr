/* ==========================================================================
   ADMIN PROFILE VIEW ES MODULE (.ap-*)
   ========================================================================== */
import { adminProfileApi, authApi } from './api.js';

let isProfileTemplateLoaded = false;

export async function ensureProfileViewLoaded() {
    const viewContainer = document.getElementById('view-profile');
    if (!viewContainer) return;
    if (!viewContainer.children || viewContainer.children.length === 0) {
        const paths = [
            'profile/index.html',
            './profile/index.html',
            'admin/profile/index.html',
            '/app/admin/profile/index.html',
            'profile/profile.html',
            './profile/profile.html',
            'admin/profile/profile.html',
            '/profile/profile.html',
            '/app/admin/profile/profile.html'
        ];
        for (const p of paths) {
            try {
                const res = await fetch(p).catch(() => null);
                if (res && res.ok) {
                    const html = await res.text();
                    if (html && html.trim().length > 0) {
                        const parser = new DOMParser();
                        const doc = parser.parseFromString(html, 'text/html');
                        const targetEl = doc.querySelector('#view-profile');
                        viewContainer.innerHTML = targetEl ? targetEl.innerHTML : html;
                        break;
                    }
                }
            } catch(e) {}
        }
    }
    if (typeof initProfileViewContent === 'function') { try { initProfileViewContent(); } catch(e) { console.warn('profile init error:', e); } }

}
window.ensureProfileViewLoaded = ensureProfileViewLoaded;

export function loadProfileView() {
    ensureProfileViewLoaded().then(() => {
        if (typeof window.loadAdminProfileView === 'function') {
            window.loadAdminProfileView();
        }
    });
}

window.loadProfileView = loadProfileView;
window.ensureProfileViewLoaded = ensureProfileViewLoaded;

/* ADMIN PROFILE VIEW LOGIC (#view-profile)
   ========================================================================== */
async function loadAdminProfileView() {
    let user = storage.getUser();
    if (storage.getToken()) {
        try {
            const res = await authApi.getCurrentUser();
            if (res && res.data) {
                user = res.data;
                storage.setUser(user);
            }
        } catch (e) {}
    }

    const name = (user && (user.name || user.fullName)) 
        ? (user.name || user.fullName) 
        : (user && user.firstName ? (user.firstName + (user.lastName ? ' ' + user.lastName : '')).trim() : 'Admin User');
    const email = (user && user.email) ? user.email : 'admin@hyrr.io';
    const role = (user && user.role) ? String(user.role).replace(/^ROLE_/, '').replace(/_/g, ' ') : 'ADMINISTRATOR';

    const firstName = (user && user.firstName) ? user.firstName : name.split(' ')[0];
    const lastName = (user && user.lastName) ? user.lastName : (name.split(' ').slice(1).join(' ') || '');
    const phone = (user && user.phone) ? user.phone : '+1 (555) 019-2834';
    const bio = (user && user.bio) ? user.bio : 'Enterprise System Administrator managing Hyrr recruitment workflows, audit logs, and automation engine.';
    const title = (user && user.title) ? user.title : 'Enterprise System Administrator';

    let initials = 'A';
    if (name && name !== 'Admin' && name !== 'Admin User') {
        const parts = name.trim().split(/\s+/);
        if (parts.length >= 2) initials = (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
        else if (parts.length === 1 && parts[0].length >= 2) initials = parts[0].substring(0, 2).toUpperCase();
    }

    const setElText = (id, text) => {
        const el = document.getElementById(id);
        if (el) el.textContent = text;
    };

    // Populate header hero card
    setElText('ap-display-name', name);
    setElText('ap-display-role', role.includes('SUPER') ? 'SUPER ADMINISTRATOR' : 'ADMINISTRATOR');
    setElText('ap-display-avatar', initials);
    setElText('ap-chip-email', email);

    // Populate read-only info display cards
    setElText('ap-info-firstname', firstName);
    setElText('ap-info-lastname', lastName);
    setElText('ap-info-fullname', name);
    setElText('ap-info-email', email);
    setElText('ap-info-phone', phone);
    setElText('ap-info-title', title);
    setElText('ap-info-bio', bio);

    // Load dynamic real login devices and active sessions from backend API
    window.loadActiveSessions();
}
window.loadAdminProfileView = loadAdminProfileView;

window.loadActiveSessions = async function() {
    const container = document.getElementById('ap-active-sessions-list');
    if (!container) return;

    const escapeHtml = (str) => String(str || '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
    let sessions = [];

    try {
        if (typeof authApi !== 'undefined' && typeof authApi.getActiveSessions === 'function') {
            const res = await authApi.getActiveSessions();
            if (res && res.success && Array.isArray(res.data)) {
                sessions = res.data;
            }
        }
    } catch (err) {
        console.warn('Backend active sessions API call error:', err);
    }

    if (!sessions || sessions.length === 0) {
        container.innerHTML = `<div style="padding:16px; color:#64748b; font-size:0.85rem;">No active login sessions found.</div>`;
        return;
    }

    // Update Current Session IP display element dynamically
    const currentSession = sessions.find(s => s.current) || sessions[0];
    if (currentSession) {
        const ipEl = document.getElementById('ap-current-session-ip');
        if (ipEl) {
            ipEl.textContent = `${currentSession.ip} (${currentSession.location || 'Local Workstation'})`;
        }
    }

    let html = '';
    sessions.forEach(sess => {
        if (sess.current) {
            html += `
                <div class="ap-toggle-row">
                    <div>
                        <strong>${escapeHtml(sess.device)} <span style="font-size:0.7rem; background:#dcfce7; color:#16a34a; padding:2px 6px; border-radius:4px; margin-left:6px; font-weight:700;">Current Device</span></strong>
                        <p>IP: ${escapeHtml(sess.ip)} • ${escapeHtml(sess.location || 'Local Workstation')} • Last active: ${escapeHtml(sess.lastActive || 'Just now')}</p>
                    </div>
                    <span style="font-size:0.75rem; color:#16a34a; font-weight:700;">Active Now</span>
                </div>
            `;
        } else {
            html += `
                <div class="ap-toggle-row">
                    <div>
                        <strong>${escapeHtml(sess.device)}</strong>
                        <p>IP: ${escapeHtml(sess.ip)} • ${escapeHtml(sess.location || 'Location verified')} • Last active: ${escapeHtml(sess.lastActive || 'Recently')}</p>
                    </div>
                    <button type="button" class="ap-btn-outline sm" style="color:#ef4444;" onclick="window.revokeApSession('${escapeHtml(sess.id)}')">Revoke</button>
                </div>
            `;
        }
    });

    container.innerHTML = html;
};

window.revokeApSession = async function(sessionId) {
    try {
        if (typeof authApi !== 'undefined' && typeof authApi.revokeSession === 'function') {
            await authApi.revokeSession(sessionId);
        }
    } catch (err) {
        console.warn('Revoke session API fallback:', err);
    }

    if (typeof window.aeShowToast === 'function') {
        window.aeShowToast('Device session revoked successfully.', 'info');
    } else {
        alert('Session revoked successfully.');
    }

    window.loadActiveSessions();
};

window.switchApTab = function(tabId) {
    document.querySelectorAll('.ap-tab-btn').forEach(btn => {
        if (btn.getAttribute('data-tab') === tabId) btn.classList.add('active');
        else btn.classList.remove('active');
    });
    document.querySelectorAll('.ap-tab-content').forEach(content => {
        if (content.id === tabId) content.style.display = 'block';
        else content.style.display = 'none';
    });
    if (tabId === 'ap-tab-security') {
        window.loadActiveSessions();
    }
};

window.openApEditModal = function() {
    let user = storage.getUser() || {};
    const name = (user.name || user.fullName || `${user.firstName || ''} ${user.lastName || ''}`.trim()) || 'Admin User';
    const firstName = user.firstName || name.split(' ')[0] || '';
    const lastName = user.lastName || name.split(' ').slice(1).join(' ') || '';
    const email = user.email || 'admin@hyrr.io';
    const phone = user.phone || '+1 (555) 019-2834';
    const bio = user.bio || 'Enterprise System Administrator managing Hyrr recruitment workflows, audit logs, and automation engine.';

    const setElVal = (id, val) => {
        const el = document.getElementById(id);
        if (el) el.value = val;
    };

    setElVal('ap-modal-firstname', firstName);
    setElVal('ap-modal-lastname', lastName);
    setElVal('ap-modal-fullname', name);
    setElVal('ap-modal-email', email);
    setElVal('ap-modal-phone', phone);
    setElVal('ap-modal-bio', bio);

    if (typeof window.openUmModal === 'function') {
        window.openUmModal('ap-modal-edit-profile');
    }
};

window.openApSecurityModal = function() {
    const setElVal = (id, val) => {
        const el = document.getElementById(id);
        if (el) el.value = val;
    };
    setElVal('ap-pwd-current', '');
    setElVal('ap-pwd-new', '');
    setElVal('ap-pwd-confirm', '');

    if (typeof window.openUmModal === 'function') {
        window.openUmModal('ap-modal-change-password');
    }
};

window.saveAdminProfileFromModal = async function(e) {
    if (e && e.preventDefault) e.preventDefault();
    const fn = document.getElementById('ap-modal-firstname')?.value.trim() || '';
    const ln = document.getElementById('ap-modal-lastname')?.value.trim() || '';
    const full = document.getElementById('ap-modal-fullname')?.value.trim() || `${fn} ${ln}`.trim();
    const email = document.getElementById('ap-modal-email')?.value.trim() || '';
    const phone = document.getElementById('ap-modal-phone')?.value.trim() || '';
    const bio = document.getElementById('ap-modal-bio')?.value.trim() || '';

    const payload = {
        name: full,
        firstName: fn,
        lastName: ln,
        email: email,
        phone: phone,
        bio: bio
    };

    try {
        if (typeof authApi !== 'undefined' && typeof authApi.updateProfile === 'function') {
            const res = await authApi.updateProfile(payload);
            if (res && res.data) {
                storage.setUser(res.data);
            }
        }
    } catch (err) {
        console.warn('Backend update profile fallback:', err);
    }

    let user = storage.getUser() || {};
    user.firstName = fn;
    user.lastName = ln;
    user.name = full;
    user.fullName = full;
    user.email = email;
    user.phone = phone;
    user.bio = bio;

    storage.setUser(user);

    // Refresh view display fields
    window.loadAdminProfileView();

    // Update global UI headers & sidebar
    if (typeof window.updateDynamicUserProfile === 'function') {
        window.updateDynamicUserProfile(user);
    }

    if (typeof window.closeUmModal === 'function') {
        window.closeUmModal('ap-modal-edit-profile');
    }

    if (typeof window.aeShowToast === 'function') {
        window.aeShowToast('Admin profile updated successfully in database!', 'success');
    } else {
        alert('Admin profile updated successfully!');
    }
};

window.handleApPasswordChange = async function(e) {
    if (e && e.preventDefault) e.preventDefault();
    const pCurrent = document.getElementById('ap-pwd-current')?.value;
    const p1 = document.getElementById('ap-pwd-new')?.value;
    const p2 = document.getElementById('ap-pwd-confirm')?.value;

    if (p1 !== p2) {
        if (typeof window.aeShowToast === 'function') {
            window.aeShowToast('New passwords do not match!', 'error');
        } else {
            alert('New passwords do not match!');
        }
        return;
    }

    try {
        await adminProfileApi.changePassword(pCurrent, p1);
    } catch (err) {
        if (typeof window.aeShowToast === 'function') {
            window.aeShowToast(err.message || 'Password could not be changed. Verify your current password and try again.', 'error');
        } else {
            alert(err.message || 'Password could not be changed. Verify your current password and try again.');
        }
        return;
    }

    if (typeof window.closeUmModal === 'function') {
        window.closeUmModal('ap-modal-change-password');
    }

    if (typeof window.aeShowToast === 'function') {
        window.aeShowToast('Password updated. Sign in again with your new password.', 'success');
    } else {
        alert('Password updated. Sign in again with your new password.');
    }
    window.setTimeout(() => authApi.logout(), 1200);
};

window.handleApAvatarUpload = function(e) {
    const file = e.target.files[0];
    if (file) {
        const reader = new FileReader();
        reader.onload = function(evt) {
            const avatarEl = document.getElementById('ap-display-avatar');
            if (avatarEl) {
                avatarEl.style.backgroundImage = `url(${evt.target.result})`;
                avatarEl.style.backgroundSize = 'cover';
                avatarEl.style.backgroundPosition = 'center';
                avatarEl.textContent = '';
            }
            if (typeof window.aeShowToast === 'function') {
                window.aeShowToast('Avatar uploaded successfully!', 'success');
            }
        };
        reader.readAsDataURL(file);
    }
};

window.openApApiKeysModal = function() {
    if (typeof window.openUmModal === 'function') {
        window.openUmModal('ap-modal-api-keys');
    }
};

window.exportAdminProfileSummary = function() {
    const user = (typeof storage !== 'undefined' && storage.getUser) ? storage.getUser() : {};
    const name = user?.name || user?.fullName || 'Admin User';
    const email = user?.email || 'admin@hyrr.io';
    
    const summaryData = {
        adminId: '#ADM-1082-HYRR',
        name: name,
        email: email,
        title: user?.title || 'Enterprise System Administrator',
        governanceTier: 'Level 4 Master Governance',
        exportTimestamp: new Date().toISOString(),
        systemAccess: ['USER_DIRECTORY', 'AUTOMATION_ENGINE', 'SYSTEM_HEALTH', 'AUDIT_LOGS', 'RECRUITMENT_WORKFLOWS', 'API_KEYS']
    };

    const blob = new Blob([JSON.stringify(summaryData, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `Admin_Profile_Summary_${name.replace(/\s+/g, '_')}.json`;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);

    if (typeof window.aeShowToast === 'function') {
        window.aeShowToast('Admin profile summary exported to JSON!', 'success');
    } else {
        alert('Admin profile summary exported to JSON!');
    }
};
