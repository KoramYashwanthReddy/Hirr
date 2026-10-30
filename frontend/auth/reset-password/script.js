import { authApi } from './api.js';

        // ── Read URL params ──
        const urlParams = new URLSearchParams(window.location.search);
        const token = urlParams.get('token');
        const email = urlParams.get('email');

        const form      = document.getElementById('reset-password-form');
        const errBanner = document.getElementById('reset-error-banner');
        const passInput = document.getElementById('reset-password-input');
        const confInput = document.getElementById('reset-confirm-input');

        // ── Show invalid token view if params missing ──
        if (!token || !email) {
            document.getElementById('view-reset-form').style.display = 'none';
            document.getElementById('invalid-token-container').style.display = 'block';
        }

        // ── Password rules (strict) ──
        const RULES = {
            len:     v => v.length >= 8,
            upper:   v => /[A-Z]/.test(v),
            lower:   v => /[a-z]/.test(v),
            num:     v => /[0-9]/.test(v),
            special: v => /[!@#$%^&*()\-_=+\[\]{};:'",.<>?/\\|`~]/.test(v),
        };
        function allRulesPass(v) { return Object.values(RULES).every(fn => fn(v)); }

        function scorePassword(v) {
            if (!v) return 0;
            return Object.values(RULES).filter(fn => fn(v)).length;
        }
        function strengthMeta(score) {
            if (score <= 1) return { label: 'Very Weak', cls: 'weak',   segs: 1 };
            if (score <= 2) return { label: 'Weak',      cls: 'weak',   segs: 1 };
            if (score <= 3) return { label: 'Fair',      cls: 'fair',   segs: 2 };
            if (score <= 4) return { label: 'Good',      cls: 'good',   segs: 3 };
            return               { label: 'Strong',    cls: 'strong', segs: 4 };
        }

        // ── Strength meter UI ──
        const strengthWrap = document.getElementById('reset-strength-wrap');

        function updateStrength(val) {
            if (!val) {
                if (strengthWrap) strengthWrap.classList.remove('visible');
                return;
            }
            const score = scorePassword(val);
            const meta  = strengthMeta(score);
            const segs  = [document.getElementById('rs0'),document.getElementById('rs1'),document.getElementById('rs2'),document.getElementById('rs3')];
            const lbl   = document.getElementById('reset-strength-label');
            segs.forEach((seg, i) => { seg.className = 'strength-seg'; if (meta && i < meta.segs) seg.classList.add(meta.cls); });
            lbl.className = 'strength-label ' + (meta ? meta.cls : '');
            lbl.textContent = meta ? meta.label : 'Type a password…';
            
            Object.entries(RULES).forEach(([key, fn]) => {
                const el = document.getElementById('rr-' + key);
                if (!el) return;
                el.classList.remove('ok', 'fail');
                el.classList.add(fn(val) ? 'ok' : 'fail');
            });

            const isAllMatched = allRulesPass(val);
            if (isAllMatched) {
                if (strengthWrap) strengthWrap.classList.remove('visible');
            } else {
                if (strengthWrap) strengthWrap.classList.add('visible');
            }
        }

        passInput.addEventListener('focus', () => {
            if (passInput.value && !allRulesPass(passInput.value)) {
                if (strengthWrap) strengthWrap.classList.add('visible');
            }
        });

        passInput.addEventListener('input', () => {
            updateStrength(passInput.value);
            if (confInput.value) validateConfirm(false);
        });

        passInput.addEventListener('blur', () => {
            if (!passInput.value || allRulesPass(passInput.value)) {
                if (strengthWrap) strengthWrap.classList.remove('visible');
            }
            validatePassMsg();
        });

        // ── Password field validation message ──
        function validatePassMsg() {
            const v = passInput.value;
            if (!v) { setInputState(passInput, null); clearMsg('msgResetPass'); return false; }
            const pass = allRulesPass(v);
            setInputState(passInput, pass ? 'success' : 'error');
            const MSGS = { len:'8+ characters required.', upper:'Add an uppercase letter.', lower:'Add a lowercase letter.', num:'Add a number.', special:'Add a special character.' };
            if (!pass) {
                const failed = Object.entries(RULES).find(([k, fn]) => !fn(v));
                setMsg('msgResetPass', failed ? MSGS[failed[0]] : 'Password does not meet requirements.', 'error');
            } else {
                setMsg('msgResetPass', 'Password looks great!', 'success');
            }
            return pass;
        }

        // ── Confirm password validation ──
        confInput.addEventListener('input', () => validateConfirm(false));
        confInput.addEventListener('blur',  () => validateConfirm(true));

        function validateConfirm(showMsg) {
            const v = confInput.value;
            if (!v) { setInputState(confInput, null); clearMsg('msgResetConfirm'); return false; }
            const match = v === passInput.value;
            setInputState(confInput, match ? 'success' : 'error');
            if (showMsg || !match) setMsg('msgResetConfirm', match ? 'Passwords match.' : 'Passwords do not match.', match ? 'success' : 'error');
            return match;
        }

        // ── Eye toggle buttons ──
        document.querySelectorAll('.toggle-password-btn').forEach(btn => {
            btn.addEventListener('click', () => {
                const targetId = btn.getAttribute('data-target');
                const input = document.getElementById(targetId);
                const isPass = input.type === 'password';
                input.type = isPass ? 'text' : 'password';
                const showIcon = btn.querySelector('[id$="-show"]');
                const hideIcon = btn.querySelector('[id$="-hide"]');
                if (showIcon) showIcon.style.display = isPass ? 'none' : '';
                if (hideIcon) hideIcon.style.display = isPass ? '' : 'none';
            });
        });

        // ── Form submit → authApi.resetPassword ──
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            errBanner.style.display = 'none';

            const passOk    = validatePassMsg();
            const confirmOk = validateConfirm(true);
            if (!passOk || !confirmOk) return;

            const newPassword = passInput.value;
            const submitBtn   = document.getElementById('btn-reset-submit');
            setLoading(submitBtn, true);

            try {
                await authApi.resetPassword(email, token, newPassword);
                document.getElementById('view-reset-form').style.display = 'none';
                document.getElementById('view-reset-success').style.display = 'block';

                const modal = document.getElementById('reset-success-modal');
                if (modal) {
                    modal.style.display = 'flex';

                    let countdown = 5;
                    const countdownEl = document.getElementById('modal-countdown-num');
                    const interval = setInterval(() => {
                        countdown--;
                        if (countdownEl) countdownEl.textContent = countdown;
                        if (countdown <= 0) {
                            clearInterval(interval);
                            window.location.replace('/auth/login/');
                        }
                    }, 1000);
                }
            } catch (err) {
                errBanner.textContent = err.message || 'Password reset failed. The link may have expired — please request a new one.';
                errBanner.style.display = 'block';
            } finally {
                setLoading(submitBtn, false);
            }
        });

        // ── Helpers ──
        function setInputState(input, state) {
            input.classList.remove('has-error', 'has-success');
            if (state) input.classList.add('has-' + state);
        }
        function setMsg(id, text, cls) {
            const el = document.getElementById(id);
            el.textContent = text;
            el.className = 'field-msg' + (cls ? ' ' + cls : '');
        }
        function clearMsg(id) { setMsg(id, '', ''); }
        function setLoading(btn, on) {
            btn.disabled = on;
            btn.classList.toggle('loading', on);
        }