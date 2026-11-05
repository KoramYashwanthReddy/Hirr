import { authApi } from './api.js';

/* ─────────────────────────────────────────────────────────
   COMMON PASSWORDS BLOCKLIST (top-100 most common)
───────────────────────────────────────────────────────── */
const COMMON_PASSWORDS = new Set([
    'password','password1','password123','123456','12345678','123456789',
    '1234567890','qwerty','qwerty123','abc123','iloveyou','admin','letmein',
    'welcome','monkey','dragon','master','sunshine','princess','shadow',
    'superman','michael','jessica','football','baseball','soccer','hockey',
    'batman','starwars','trustno1','hello','login','passw0rd','pass1234',
    'test1234','temp1234','changeme','secret','access','hockey1','baseball1',
    'summer','winter','spring','autumn','january','february','march','april',
    'may2023','june2023','2023pass','2024pass','hyrr1234','mypassword',
    'newpass1','newpassword','azerty','654321','666666','111111','000000',
    '121212','112233','123123','696969','1q2w3e4r','qazwsx','zxcvbn',
]);

/* ─────────────────────────────────────────────────────────
   LANGUAGE SELECTOR
───────────────────────────────────────────────────────── */
const langBtn  = document.getElementById('langBtn');
const langMenu = document.getElementById('langMenu');
const langLabel = document.getElementById('langLabel');

langBtn.addEventListener('click', e => {
    e.stopPropagation();
    const open = langMenu.classList.toggle('open');
    langBtn.setAttribute('aria-expanded', open);
});
document.addEventListener('click', () => { langMenu.classList.remove('open'); langBtn.setAttribute('aria-expanded','false'); });
langMenu.querySelectorAll('.lang-item').forEach(item => {
    item.addEventListener('click', () => { langLabel.textContent = item.dataset.lang; langMenu.classList.remove('open'); });
});

/* ─────────────────────────────────────────────────────────
   STEPPER HELPERS
───────────────────────────────────────────────────────── */
function stepActivate(n) {
    // n = 1 or 2; marks step n active, previous steps done
    [1,2,3].forEach(i => {
        const el = document.getElementById('stp'+i);
        const dot = document.getElementById('stp'+i+'-dot');
        el.classList.remove('active','done');
        if (i < n) {
            el.classList.add('done');
            dot.innerHTML = `<svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="white" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><polyline points="20 6 9 17 4 12"/></svg>`;
        } else if (i === n) {
            el.classList.add('active');
            dot.textContent = i;
        } else {
            dot.textContent = i;
        }
    });
    [1,2].forEach(i => {
        const conn = document.getElementById('conn'+i);
        conn.classList.toggle('done', i < n);
    });
}
function stepComplete() {
    [1,2,3].forEach(i => {
        const el  = document.getElementById('stp'+i);
        const dot = document.getElementById('stp'+i+'-dot');
        el.classList.remove('active');
        el.classList.add('done');
        dot.innerHTML = `<svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="white" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><polyline points="20 6 9 17 4 12"/></svg>`;
    });
    [1,2].forEach(i => document.getElementById('conn'+i).classList.add('done'));
}

/* ─────────────────────────────────────────────────────────
   PASSWORD VALIDATION (STRICT)
───────────────────────────────────────────────────────── */
const RULES = {
    len:     v => v.length >= 12,
    upper:   v => /[A-Z]/.test(v),
    lower:   v => /[a-z]/.test(v),
    num:     v => /[0-9]/.test(v),
    special: v => /[!@#$%^&*()\-_=+\[\]{};:'",.<>?/\\|`~]/.test(v),
    nocommon:v => !COMMON_PASSWORDS.has(v.toLowerCase()),
};

function scorePassword(v) {
    if (!v) return 0;
    let s = 0;
    Object.values(RULES).forEach(fn => { if(fn(v)) s++; });
    return s; // 0-6
}

function strengthMeta(score) {
    if (score <= 1) return { label:'Very Weak',  cls:'weak',   segs:1 };
    if (score <= 2) return { label:'Weak',       cls:'weak',   segs:1 };
    if (score <= 3) return { label:'Fair',       cls:'fair',   segs:2 };
    if (score <= 4) return { label:'Good',       cls:'good',   segs:3 };
    if (score <= 5) return { label:'Strong',     cls:'strong', segs:4 };
    return             { label:'Very Strong', cls:'strong', segs:4 };
}

function updateStrengthUI(val) {
    const score = scorePassword(val);
    const meta  = val ? strengthMeta(score) : null;
    const segs  = document.querySelectorAll('.strength-seg');
    const lbl   = document.getElementById('strengthLabel');

    segs.forEach((seg, i) => {
        seg.className = 'strength-seg';
        if (meta && i < meta.segs) seg.classList.add(meta.cls);
    });
    lbl.className = 'strength-label';
    lbl.textContent = meta ? meta.label : 'Type a password\u2026';
    if (meta) lbl.classList.add(meta.cls);

    // Tick / fail each requirement
    Object.entries(RULES).forEach(([key, fn]) => {
        const el = document.getElementById('rq-' + key);
        if (!el) return;
        el.classList.remove('ok','fail');
        if (val) el.classList.add(fn(val) ? 'ok' : 'fail');
    });

    // Hide requirements box when all 6 rules are satisfied
    if (val && allRulesPass(val)) {
        strengthWrap.classList.remove('visible');
    } else if (val && document.activeElement === passInput) {
        strengthWrap.classList.add('visible');
    }
}

function allRulesPass(v) {
    return Object.values(RULES).every(fn => fn(v));
}

/* ─────────────────────────────────────────────────────────
   FORM ELEMENTS
───────────────────────────────────────────────────────── */
const regForm     = document.getElementById('regForm');
const regError    = document.getElementById('regError');
const emailInput  = document.getElementById('regEmail');
const passInput   = document.getElementById('regPass');
const confInput   = document.getElementById('regConfirm');
const strengthWrap = document.getElementById('strengthWrap');

// Field messages
function setMsg(id, text, type) {
    const el = document.getElementById(id);
    el.textContent = text;
    el.className = 'field-msg' + (type ? ' '+type : '');
}
function clearMsg(id) { setMsg(id, '', ''); }

// Input validation state
function setInputState(input, state) { // state: 'error' | 'success' | null
    input.classList.remove('has-error','has-success');
    if (state) input.classList.add('has-' + state);
}

/* ─────────────────────────────────────────────────────────
   EYE TOGGLES
───────────────────────────────────────────────────────── */
function setupEye(btnId, inputId, showId, hideId) {
    document.getElementById(btnId).addEventListener('click', () => {
        const inp = document.getElementById(inputId);
        const isPass = inp.type === 'password';
        inp.type = isPass ? 'text' : 'password';
        document.getElementById(showId).style.display = isPass ? 'none' : '';
        document.getElementById(hideId).style.display = isPass ? '' : 'none';
    });
}
setupEye('eyePass',    'regPass',    'eyePassShow', 'eyePassHide');
setupEye('eyeConfirm', 'regConfirm', 'eyeConfShow', 'eyeConfHide');

/* ─────────────────────────────────────────────────────────
   LIVE VALIDATION
───────────────────────────────────────────────────────── */
// Email validation
let emailTimer;
emailInput.addEventListener('input', () => {
    clearTimeout(emailTimer);
    emailTimer = setTimeout(() => validateEmail(true), 500);
});
emailInput.addEventListener('blur', () => validateEmail(true));

function validateEmail(showMsg) {
    const v = emailInput.value.trim();
    if (!v) { setInputState(emailInput, null); clearMsg('msgEmail'); return false; }
    const valid = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(v);
    setInputState(emailInput, valid ? 'success' : 'error');
    if (showMsg) setMsg('msgEmail', valid ? '' : 'Please enter a valid email address.', valid ? '' : 'error');
    else clearMsg('msgEmail');
    return valid;
}

// Password — strength meter
passInput.addEventListener('focus', () => {
    if (passInput.value && allRulesPass(passInput.value)) {
        strengthWrap.classList.remove('visible');
    } else {
        strengthWrap.classList.add('visible');
    }
});
passInput.addEventListener('blur',  () => {
    if (!passInput.value || allRulesPass(passInput.value)) {
        strengthWrap.classList.remove('visible');
    }
    validatePassOnBlur();
});

let passTimer;
passInput.addEventListener('input', () => {
    clearTimeout(passTimer);
    updateStrengthUI(passInput.value);
    // Revalidate confirm if already typed
    if (confInput.value) validateConfirm(false);
    passTimer = setTimeout(() => validatePassMsg(), 400);
});

function validatePassMsg() {
    const v = passInput.value;
    if (!v) { setInputState(passInput, null); clearMsg('msgPass'); return false; }
    const pass = allRulesPass(v);
    setInputState(passInput, pass ? 'success' : 'error');
    if (!pass) {
        const score = scorePassword(v);
        const msgs = {
            len:      '12+ characters required.',
            upper:    'Add at least one uppercase letter.',
            lower:    'Add at least one lowercase letter.',
            num:      'Add at least one number.',
            special:  'Add at least one special character.',
            nocommon: 'This password is too common. Choose something unique.',
        };
        const failed = Object.entries(RULES).find(([k,fn]) => !fn(v));
        setMsg('msgPass', failed ? msgs[failed[0]] : 'Password does not meet all requirements.', 'error');
    } else {
        setMsg('msgPass', 'Password looks great!', 'success');
    }
    return pass;
}

function validatePassOnBlur() {
    if (passInput.value) validatePassMsg();
}

// Confirm password
confInput.addEventListener('input', () => validateConfirm(false));
confInput.addEventListener('blur',  () => validateConfirm(true));

function validateConfirm(showMsg) {
    const v = confInput.value;
    if (!v) { setInputState(confInput, null); clearMsg('msgConfirm'); return false; }
    const match = v === passInput.value;
    setInputState(confInput, match ? 'success' : 'error');
    if (showMsg || !match) setMsg('msgConfirm', match ? 'Passwords match.' : 'Passwords do not match.', match ? 'success' : 'error');
    return match;
}

/* ─────────────────────────────────────────────────────────
   FORM SUBMIT  (Step 1 → send OTP → go to Step 2)
───────────────────────────────────────────────────────── */
let pendingData = null;

regForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    regError.style.display = 'none';

    const emailOk   = validateEmail(true);
    const passOk    = validatePassMsg();
    const confirmOk = validateConfirm(true);

    if (!emailOk || !passOk || !confirmOk) return;

    const email    = emailInput.value.trim();
    const password = passInput.value;

    pendingData = { email, password };

    const btn = document.getElementById('btnSubmit');
    setLoading(btn, true);

    try {
        const otpRes = await authApi.sendOtp(email);
        otpBoxes.forEach(b => { b.value = ''; b.classList.remove('filled', 'error'); });
        showStep2(email);
        const otpCode = otpRes?.data?.generatedCode;
        if (otpCode) {
            const otpInfo = document.getElementById('otpInfo');
            if (otpInfo) {
                otpInfo.textContent = 'Verification code: ' + otpCode;
                otpInfo.style.display = 'block';
            }
            String(otpCode).split('').forEach((d, i) => {
                if (otpBoxes[i]) {
                    otpBoxes[i].value = d;
                    otpBoxes[i].classList.add('filled');
                }
            });
        }
        startResendTimer(60);

    } catch (err) {
        showError(regError, err.message || 'Failed to send OTP. Please try again.');
    } finally {
        setLoading(btn, false);
    }
});

/* ─────────────────────────────────────────────────────────
   STEP 2 — OTP BOXES
───────────────────────────────────────────────────────── */
const otpBoxes = Array.from(document.querySelectorAll('.otp-box'));

otpBoxes.forEach((box, idx) => {
    box.addEventListener('keydown', e => {
        if (e.key === 'Backspace') {
            if (!box.value && idx > 0) { otpBoxes[idx-1].focus(); otpBoxes[idx-1].value=''; otpBoxes[idx-1].classList.remove('filled'); }
            else { box.value=''; box.classList.remove('filled'); }
            e.preventDefault();
        }
        if (e.key === 'ArrowLeft' && idx > 0) { otpBoxes[idx-1].focus(); e.preventDefault(); }
        if (e.key === 'ArrowRight' && idx < 5) { otpBoxes[idx+1].focus(); e.preventDefault(); }
    });

    box.addEventListener('input', e => {
        const val = box.value.replace(/\D/g,'').slice(-1);
        box.value = val;
        box.classList.toggle('filled', !!val);
        otpBoxes.forEach(b => b.classList.remove('error'));
        if (val && idx < 5) otpBoxes[idx+1].focus();
    });

    // Paste: distribute digits across boxes
    box.addEventListener('paste', e => {
        e.preventDefault();
        const pasted = (e.clipboardData || window.clipboardData).getData('text').replace(/\D/g,'');
        pasted.split('').slice(0,6).forEach((ch, i) => {
            if (otpBoxes[i]) { otpBoxes[i].value = ch; otpBoxes[i].classList.add('filled'); }
        });
        const next = Math.min(pasted.length, 5);
        otpBoxes[next].focus();
    });
});

// Verify button
document.getElementById('btnVerify').addEventListener('click', verifyAndRegister);

async function verifyAndRegister() {
    const otpError = document.getElementById('otpError');
    const otpInfo  = document.getElementById('otpInfo');
    otpError.style.display = 'none';
    otpInfo.style.display = 'none';

    const code = otpBoxes.map(b => b.value).join('');
    if (code.length !== 6) {
        otpBoxes.forEach(b => b.classList.add('error'));
        showError(otpError, 'Please enter all 6 digits of the verification code.');
        return;
    }

    const btn = document.getElementById('btnVerify');
    setLoading(btn, true);

    try {
        // 1. Verify OTP
        await authApi.verifyOtp(pendingData.email, code);

        // 2. Register account
        await authApi.register('', '', pendingData.email, pendingData.password);

        // 3. Auto-login to establish session token
        try {
            await authApi.login(pendingData.email, pendingData.password);
        } catch(_) { /* if login fails, user can still proceed */ }

        // 4. Mark all 3 steps complete (green checkmarks)
        stepComplete();

        // 5. Display Step 3 Complete View
        showStep3(pendingData.email);

    } catch (err) {
        otpBoxes.forEach(b => { b.value=''; b.classList.remove('filled'); b.classList.add('error'); });
        otpBoxes[0].focus();
        showError(otpError, err.message || 'Invalid verification code. Please try again.');
    } finally {
        setLoading(btn, false);
    }
}

// Back button
document.getElementById('btnBack').addEventListener('click', () => {
    document.getElementById('view-2').style.display = 'none';
    document.getElementById('view-1').style.display = 'block';
    stepActivate(1);
    otpBoxes.forEach(b => { b.value=''; b.classList.remove('filled','error'); });
    clearResendTimer();
});

/* ─────────────────────────────────────────────────────────
   RESEND OTP WITH COUNTDOWN TIMER
───────────────────────────────────────────────────────── */
let resendInterval = null;

function startResendTimer(seconds) {
    const btn   = document.getElementById('btnResend');
    const timer = document.getElementById('resendTimer');
    btn.disabled = true;
    let remaining = seconds;

    function tick() {
        timer.textContent = remaining > 0 ? `(${remaining}s)` : '';
        if (remaining <= 0) {
            clearInterval(resendInterval);
            btn.disabled = false;
            timer.textContent = '';
        }
        remaining--;
    }
    tick();
    resendInterval = setInterval(tick, 1000);
}
function clearResendTimer() {
    clearInterval(resendInterval);
    document.getElementById('btnResend').disabled = true;
    document.getElementById('resendTimer').textContent = '';
}

document.getElementById('btnResend').addEventListener('click', async () => {
    if (!pendingData) return;
    const otpError = document.getElementById('otpError');
    const otpInfo  = document.getElementById('otpInfo');
    otpError.style.display = 'none';
    otpInfo.style.display = 'none';

    const btn = document.getElementById('btnResend');
    btn.disabled = true;
    btn.textContent = 'Sending...';

    try {
        const otpRes = await authApi.sendOtp(pendingData.email);
        otpBoxes.forEach(b => { b.value = ''; b.classList.remove('filled', 'error'); });
        otpBoxes[0].focus();
        const otpCode = otpRes?.data?.generatedCode;
        otpInfo.textContent = 'A new code has been sent to ' + pendingData.email + (otpCode ? ' (Code: ' + otpCode + ')' : '');
        otpInfo.style.display = 'block';
        if (otpCode) {
            String(otpCode).split('').forEach((d, i) => {
                if (otpBoxes[i]) {
                    otpBoxes[i].value = d;
                    otpBoxes[i].classList.add('filled');
                }
            });
        }
        startResendTimer(60);
    } catch(err) {
        showError(otpError, err.message || 'Failed to resend OTP. Try again in a moment.');
        btn.disabled = false;
    } finally {
        btn.textContent = 'Resend code';
    }
});

/* ─────────────────────────────────────────────────────────
   OAUTH SSO HANDLERS
───────────────────────────────────────────────────────── */
let isRegisterSsoSubmitting = false;

async function handleOAuth(provider) {
    if (isRegisterSsoSubmitting) return;
    isRegisterSsoSubmitting = true;

    const ssoBtns = ['btnGoogle', 'btnApple', 'btnMs'].map(id => document.getElementById(id)).filter(Boolean);
    ssoBtns.forEach(b => {
        b.disabled = true;
        b.style.pointerEvents = 'none';
        b.style.opacity = '0.5';
    });

    try {
        if (!authApi || typeof authApi.startOAuth !== 'function') {
            window.location.href = `/api/auth/oauth/${provider}/url`;
            return;
        }
        const res = await authApi.startOAuth(provider);
        if (res && res.data && res.data.authUrl) {
            window.location.href = res.data.authUrl;
        } else if (res && res.authUrl) {
            window.location.href = res.authUrl;
        } else {
            window.location.href = `/api/auth/oauth/${provider}/url`;
        }
    } catch (err) {
        showError(regError, err.message || `Failed to start ${provider} authentication.`);
        isRegisterSsoSubmitting = false;
        ssoBtns.forEach(b => {
            b.disabled = false;
            b.style.pointerEvents = 'auto';
            b.style.opacity = '1';
        });
    }
}
document.getElementById('btnGoogle').addEventListener('click', () => handleOAuth('google'));
document.getElementById('btnApple').addEventListener('click',  () => handleOAuth('apple'));
document.getElementById('btnMs').addEventListener('click',     () => handleOAuth('microsoft'));

/* ─────────────────────────────────────────────────────────
   UTILS
───────────────────────────────────────────────────────── */
function showStep2(email) {
    document.getElementById('view-1').style.display = 'none';
    document.getElementById('view-2').style.display = 'block';
    document.getElementById('view-3').style.display = 'none';
    document.getElementById('otpEmailDisplay').textContent = email;
    otpBoxes.forEach(b => { b.value = ''; b.classList.remove('filled', 'error'); });
    stepActivate(2);
    setTimeout(() => otpBoxes[0].focus(), 100);
}

let redirectCountdown = null;

function showStep3(email) {
    document.getElementById('view-1').style.display = 'none';
    document.getElementById('view-2').style.display = 'none';
    document.getElementById('view-3').style.display = 'block';
    document.getElementById('completeUserEmail').textContent = email;

    stepComplete(); // Step 1, 2, 3 all show green checkmarks!

    let secs = 3;
    const secEl = document.getElementById('redirectSecs');

    function goToWorkspace() {
        clearInterval(redirectCountdown);
        const urlParams = new URLSearchParams(window.location.search);
        const inviteToken = urlParams.get('inviteToken') || urlParams.get('token');
        if (inviteToken) {
            window.location.href = `/app/onboarding/role-activation.html?token=${encodeURIComponent(inviteToken)}`;
        } else {
            window.location.href = '/onboarding';
        }
    }

    const goBtn = document.getElementById('btnGoWorkspace');
    if (goBtn) {
        goBtn.onclick = goToWorkspace;
    }

    redirectCountdown = setInterval(() => {
        secs--;
        if (secEl) secEl.textContent = secs;
        if (secs <= 0) {
            goToWorkspace();
        }
    }, 1000);
}

function showError(el, msg) {
    el.textContent = msg;
    el.style.display = 'block';
}

function setLoading(btn, loading) {
    btn.disabled = loading;
    btn.classList.toggle('loading', loading);
}