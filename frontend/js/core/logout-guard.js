import { storage } from './storage.js';

export function showLogoutModal(onConfirm) {
    let modal = document.getElementById('global-logout-guard-modal');
    if (!modal) {
        modal = document.createElement('div');
        modal.id = 'global-logout-guard-modal';
        modal.innerHTML = `
            <div class="lg-backdrop">
                <div class="lg-card">
                    <div class="lg-icon-circle">
                        <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="#D97706" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                            <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"></path>
                            <polyline points="16 17 21 12 16 7"></polyline>
                            <line x1="21" y1="12" x2="9" y2="12"></line>
                        </svg>
                    </div>
                    <h3 class="lg-title">Do you want to log out?</h3>
                    <p class="lg-desc">Are you sure you want to sign out of your session?</p>
                    <div class="lg-actions">
                        <button type="button" class="lg-btn-logout" id="lg-btn-confirm-logout">Log Out & Exit</button>
                        <button type="button" class="lg-btn-cancel" id="lg-btn-cancel-logout">Stay in Workspace</button>
                    </div>
                </div>
            </div>
        `;

        const style = document.createElement('style');
        style.id = 'lg-modal-styles';
        style.textContent = `
            .lg-backdrop {
                position: fixed; top: 0; left: 0; width: 100vw; height: 100vh;
                background: rgba(15, 23, 42, 0.65);
                backdrop-filter: blur(8px); -webkit-backdrop-filter: blur(8px);
                z-index: 999999;
                display: flex; align-items: center; justify-content: center;
                padding: 20px;
                animation: lgFadeIn 0.25s ease-out forwards;
            }
            @keyframes lgFadeIn { from { opacity: 0; } to { opacity: 1; } }
            .lg-card {
                background: #FFFFFF; border: 1px solid rgba(226, 232, 240, 0.9);
                border-radius: 24px;
                box-shadow: 0 25px 50px -12px rgba(0, 0, 0, 0.25);
                max-width: 420px; width: 100%; padding: 36px 28px 30px;
                text-align: center;
                transform: scale(0.94) translateY(8px);
                animation: lgPopIn 0.3s cubic-bezier(0.16, 1, 0.3, 1) forwards;
            }
            @keyframes lgPopIn { to { transform: scale(1) translateY(0); } }
            .lg-icon-circle {
                width: 60px; height: 60px; background: #FEF3C7; border: 1.5px solid #FDE68A;
                border-radius: 50%; display: flex; align-items: center; justify-content: center;
                margin: 0 auto 18px; box-shadow: 0 0 20px rgba(245, 158, 11, 0.2);
            }
            .lg-title { font-size: 1.4rem; font-weight: 700; color: #111827; margin-bottom: 10px; }
            .lg-desc { font-size: 0.875rem; color: #4B5563; line-height: 1.5; margin-bottom: 24px; }
            .lg-actions { display: flex; flex-direction: column; gap: 10px; }
            .lg-btn-logout {
                width: 100%; height: 46px; background: #DC2626; color: #FFFFFF;
                border: none; border-radius: 12px; font-weight: 600; font-size: 0.875rem;
                cursor: pointer; transition: background 0.15s ease, transform 0.1s ease;
            }
            .lg-btn-logout:hover { background: #B91C1C; transform: translateY(-1px); }
            .lg-btn-cancel {
                width: 100%; height: 46px; background: #F3F4F6; color: #374151;
                border: 1px solid #E5E7EB; border-radius: 12px; font-weight: 600; font-size: 0.875rem;
                cursor: pointer; transition: background 0.15s ease, color 0.15s ease;
            }
            .lg-btn-cancel:hover { background: #E5E7EB; color: #111827; }
        `;
        if (!document.getElementById('lg-modal-styles')) {
            document.head.appendChild(style);
        }
        document.body.appendChild(modal);

        modal.querySelector('#lg-btn-cancel-logout').addEventListener('click', () => {
            modal.style.display = 'none';
        });
    }

    const oldBtn = modal.querySelector('#lg-btn-confirm-logout');
    const newBtn = oldBtn.cloneNode(true);
    oldBtn.parentNode.replaceChild(newBtn, oldBtn);

    newBtn.addEventListener('click', async () => {
        modal.style.display = 'none';
        if (typeof onConfirm === 'function') {
            await onConfirm();
        } else {
            try {
                if (window.authApi && typeof window.authApi.logout === 'function') {
                    await window.authApi.logout();
                } else if (window.HIRR_AUTH_MANAGER && typeof window.HIRR_AUTH_MANAGER.logout === 'function') {
                    await window.HIRR_AUTH_MANAGER.logout();
                } else {
                    let csrfToken = null;
                    try {
                        const csrfRes = await fetch('/api/auth/csrf', { method: 'GET', headers: { 'Accept': 'application/json' }, credentials: 'include' });
                        if (csrfRes.ok) {
                            const d = await csrfRes.json().catch(() => null);
                            csrfToken = d?.data?.token || d?.token;
                        }
                    } catch (e) {}
                    const headers = { 'Accept': 'application/json' };
                    if (csrfToken) {
                        headers['X-XSRF-TOKEN'] = csrfToken;
                        headers['X-CSRF-TOKEN'] = csrfToken;
                    }
                    const token = storage.getToken() || localStorage.getItem('hyrr_access_token');
                    if (token) headers['Authorization'] = `Bearer ${token}`;
                    await fetch('/api/auth/logout', { method: 'POST', headers, credentials: 'include' }).catch(() => null);
                }
            } catch (e) {}
            storage.clearAuth();
            const KEYS = ['hyrr_user_data', 'user', 'hyrr_user', 'user_info', 'hyrr_access_token', 'auth_token', 'token', 'jwt', 'hyrr_refresh_token', 'refresh_token'];
            KEYS.forEach(k => {
                try { localStorage.removeItem(k); } catch (e) {}
            });
            try { sessionStorage.clear(); } catch (e) {}
            window.location.replace('/auth/login/');
        }
    });

    modal.style.display = 'flex';
}

if (typeof window !== 'undefined') {
    window.showLogoutModal = showLogoutModal;
}

export function initLogoutGuard() {
    if (!window.location.pathname.startsWith('/app/')) return;
    if (!storage.getToken()) return;

    // Attach click handler for explicit logout buttons
    document.addEventListener('click', (e) => {
        const logoutTrigger = e.target.closest('#btn-logout, #btn-signout, #btn-admin-logout, #btn-sa-signout, #popover-item-logout, .co-popover-item-logout, .sa-btn-signout, .sa-sidebar-signout-btn, .topbar-signout-btn, [data-action="logout"]');
        if (logoutTrigger) {
            e.preventDefault();
            e.stopPropagation();
            showLogoutModal();
        }
    }, true);
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initLogoutGuard);
} else {
    initLogoutGuard();
}

