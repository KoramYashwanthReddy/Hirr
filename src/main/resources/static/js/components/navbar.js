import { storage } from '../core/storage.js';
import { authApi } from '../api/auth-api.js';

export function initNavbar() {
    const navbar = document.querySelector('.navbar');
    if (!navbar) return;

    window.addEventListener('scroll', () => {
        if (window.scrollY > 20) {
            navbar.classList.add('scrolled');
        } else {
            navbar.classList.remove('scrolled');
        }
    });

    updateAuthNav();
}

export async function updateAuthNav() {
    const navActions = document.querySelector('.nav-actions');
    const mobileActions = document.querySelector('.mobile-nav-actions');
    if (!navActions) return;

    const token = storage.getToken();
    let currentUser = storage.getUser();

    if (token && !currentUser) {
        try {
            const res = await authApi.getCurrentUser();
            if (res && res.data) {
                currentUser = res.data;
            }
        } catch {
            storage.clearAuth();
        }
    }

    if (token && currentUser) {
        const authHtml = `
            <span style="font-size: 0.875rem; color: var(--color-text-secondary);">Welcome, <strong>${escapeHtml(currentUser.firstName || currentUser.name)}</strong></span>
            <button id="btn-signout" class="btn btn-secondary btn-sm">Sign Out</button>
        `;
        navActions.innerHTML = authHtml;
        if (mobileActions) mobileActions.innerHTML = authHtml;

        document.querySelectorAll('#btn-signout').forEach(btn => {
            btn.addEventListener('click', () => {
                authApi.logout();
                updateAuthNav();
            });
        });
    } else {
        const unauthHtml = `
            <a href="login.html" class="btn btn-ghost btn-sm">Log In</a>
            <a href="register.html" class="btn btn-primary btn-sm">Get Started</a>
        `;
        navActions.innerHTML = unauthHtml;
        if (mobileActions) mobileActions.innerHTML = unauthHtml;
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return str.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
}