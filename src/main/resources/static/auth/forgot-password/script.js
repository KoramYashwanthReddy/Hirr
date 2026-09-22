import { authApi } from './api.js';

        const form       = document.getElementById('forgot-password-form');
        const errBanner  = document.getElementById('forgot-error-banner');
        const emailInput = document.getElementById('forgot-email-input');
        const submitBtn  = document.getElementById('btn-forgot-submit');
        const msgEmail   = document.getElementById('msgEmail');

        // ── Live email validation ──
        function validateEmail(showMsg) {
            const v = emailInput.value.trim();
            if (!v) { setInputState(emailInput, null); clearMsg(msgEmail); return false; }
            const valid = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(v);
            setInputState(emailInput, valid ? 'success' : 'error');
            if (showMsg) setMsg(msgEmail, valid ? '' : 'Please enter a valid email address.', valid ? '' : 'error');
            return valid;
        }
        emailInput.addEventListener('input', () => validateEmail(false));
        emailInput.addEventListener('blur',  () => validateEmail(true));

        // ── Form submit → authApi.forgotPassword ──
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            errBanner.style.display = 'none';

            if (!validateEmail(true)) return;

            const email = emailInput.value.trim();
            setLoading(submitBtn, true);

            try {
                await authApi.forgotPassword(email);

                // Show success view with the email address displayed
                document.getElementById('sent-email-display').textContent = email;
                document.getElementById('view-form').style.display = 'none';
                document.getElementById('view-success').style.display = 'block';

            } catch (err) {
                // Show a user-friendly message — never expose token info
                errBanner.textContent = err.message || 'Unable to send reset link. Please check the email and try again.';
                errBanner.style.display = 'block';
            } finally {
                setLoading(submitBtn, false);
            }
        });

        // ── "Try a different email" button ──
        document.getElementById('btn-try-again').addEventListener('click', () => {
            document.getElementById('view-success').style.display = 'none';
            document.getElementById('view-form').style.display = 'block';
            emailInput.value = '';
            setInputState(emailInput, null);
            clearMsg(msgEmail);
            emailInput.focus();
        });

        // ── Helpers ──
        function setInputState(input, state) {
            input.classList.remove('has-error', 'has-success');
            if (state) input.classList.add('has-' + state);
        }
        function setMsg(el, text, cls) {
            el.textContent = text;
            el.className = 'field-msg' + (cls ? ' ' + cls : '');
        }
        function clearMsg(el) { setMsg(el, '', ''); }
        function setLoading(btn, on) {
            btn.disabled = on;
            btn.classList.toggle('loading', on);
        }