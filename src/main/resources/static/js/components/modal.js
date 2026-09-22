import { authApi } from '/auth/login/api.js';
import { updateAuthNav } from './navbar.js';

export function initAuthModal() {
    const modalOverlay = document.querySelector('.modal-overlay');
    const modalClose = document.querySelector('.modal-close');
    const formLogin = document.getElementById('form-login');
    const formRegister = document.getElementById('form-register');
    const tabLogin = document.getElementById('tab-login');
    const tabRegister = document.getElementById('tab-register');
    const formError = document.querySelector('.form-error');

    document.addEventListener('click', (e) => {
        const actionBtn = e.target.closest('[data-action]');
        if (actionBtn) {
            const action = actionBtn.getAttribute('data-action');
            if (action === 'open-login') {
                if (modalOverlay) {
                    openModal('login');
                } else {
                    window.location.href = '/auth/login/';
                }
            } else if (action === 'open-register') {
                if (modalOverlay) {
                    openModal('register');
                } else {
                    window.location.href = '/auth/register/';
                }
            }
        }
    });

    if (!modalOverlay) return;

    if (modalClose) {
        modalClose.addEventListener('click', closeModal);
    }

    modalOverlay.addEventListener('click', (e) => {
        if (e.target === modalOverlay) closeModal();
    });

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && modalOverlay.classList.contains('active')) {
            closeModal();
        }
    });

    if (tabLogin && tabRegister) {
        tabLogin.addEventListener('click', () => switchTab('login'));
        tabRegister.addEventListener('click', () => switchTab('register'));
    }

    if (formLogin) {
        formLogin.addEventListener('submit', async (e) => {
            e.preventDefault();
            hideError();

            const email = document.getElementById('login-email')?.value.trim();
            const password = document.getElementById('login-password')?.value;

            const submitBtn = formLogin.querySelector('button[type="submit"]');
            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.textContent = 'Signing in...';
            }

            try {
                await authApi.login(email, password);
                closeModal();
                updateAuthNav();
            } catch (err) {
                showError(err.message || 'Login failed. Please check credentials.');
            } finally {
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.textContent = 'Sign In';
                }
            }
        });
    }

    if (formRegister) {
        formRegister.addEventListener('submit', async (e) => {
            e.preventDefault();
            hideError();

            const firstName = document.getElementById('reg-firstname')?.value.trim();
            const lastName = document.getElementById('reg-lastname')?.value.trim();
            const email = document.getElementById('reg-email')?.value.trim();
            const password = document.getElementById('reg-password')?.value;

            const submitBtn = formRegister.querySelector('button[type="submit"]');
            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.textContent = 'Creating Account...';
            }

            try {
                await authApi.register(firstName, lastName, email, password);
                switchTab('login');
            } catch (err) {
                showError(err.message || 'Registration failed. Please try again.');
            } finally {
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.textContent = 'Create Account';
                }
            }
        });
    }

    function openModal(mode) {
        modalOverlay.classList.add('active');
        document.body.style.overflow = 'hidden';
        switchTab(mode);
    }

    function closeModal() {
        modalOverlay.classList.remove('active');
        document.body.style.overflow = '';
        hideError();
    }

    function switchTab(mode) {
        hideError();
        if (mode === 'login' && tabLogin && tabRegister && formLogin && formRegister) {
            tabLogin.classList.add('active');
            tabRegister.classList.remove('active');
            formLogin.style.display = 'block';
            formRegister.style.display = 'none';
        } else if (tabRegister && tabLogin && formRegister && formLogin) {
            tabRegister.classList.add('active');
            tabLogin.classList.remove('active');
            formRegister.style.display = 'block';
            formLogin.style.display = 'none';
        }
    }

    function showError(msg) {
        if (formError) {
            formError.textContent = msg;
            formError.style.display = 'block';
        }
    }

    function hideError() {
        if (formError) {
            formError.style.display = 'none';
        }
    }
}
