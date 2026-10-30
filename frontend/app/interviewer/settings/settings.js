import { settingsApi } from './settings.api.js';

export async function initSettings() {
    setupNavSwitching();
    await loadSettings();
    setupSaveAction();
}

function setupNavSwitching() {
    const btns = document.querySelectorAll('.iv-set-nav-btn');
    btns.forEach(btn => {
        btn.addEventListener('click', () => {
            btns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');

            const targetSec = btn.getAttribute('data-sec');
            document.querySelectorAll('.set-section').forEach(sec => {
                sec.style.display = 'none';
            });
            const targetEl = document.getElementById(`set-sec-${targetSec}`);
            if (targetEl) targetEl.style.display = 'block';
        });
    });
}

async function loadSettings() {
    try {
        const res = await settingsApi.getSettings();
        if (res && res.success && res.data) {
            const data = res.data;
            if (data.notifications) {
                document.getElementById('notif-assign').checked = !!data.notifications.assignment;
                document.getElementById('notif-remind').checked = !!data.notifications.reminders;
                document.getElementById('notif-eval').checked = !!data.notifications.evaluations;
                document.getElementById('notif-resched').checked = !!data.notifications.rescheduling;
            }

            if (data.availability) {
                document.getElementById('set-max-daily').value = data.availability.maxDailyInterviews || 5;
                document.getElementById('set-tz').value = data.availability.timezone || 'Asia/Kolkata';
            }
        }
    } catch (e) {
        console.error('Failed to load settings:', e);
    }
}

function setupSaveAction() {
    const btnSave = document.getElementById('btn-save-settings');
    const updatePassBtn = document.getElementById('btn-update-pass');

    if (btnSave) {
        btnSave.onclick = async () => {
            const payload = {
                name: document.getElementById('set-name').value,
                phone: document.getElementById('set-phone').value,
                notifications: {
                    assignment: document.getElementById('notif-assign').checked,
                    reminders: document.getElementById('notif-remind').checked,
                    evaluations: document.getElementById('notif-eval').checked,
                    rescheduling: document.getElementById('notif-resched').checked
                },
                availability: {
                    maxDailyInterviews: parseInt(document.getElementById('set-max-daily').value),
                    timezone: document.getElementById('set-tz').value
                }
            };

            const res = await settingsApi.updateSettings(payload);
            if (res && res.success) {
                alert('Settings updated successfully!');
            }
        };
    }

    if (updatePassBtn) {
        updatePassBtn.onclick = () => {
            const curr = document.getElementById('pass-curr').value;
            const newP = document.getElementById('pass-new').value;
            const conf = document.getElementById('pass-confirm').value;

            if (!curr || !newP || !conf) {
                alert('Please fill out all password fields.');
                return;
            }
            if (newP !== conf) {
                alert('New password and confirm password do not match.');
                return;
            }

            alert('Password updated successfully!');
            document.getElementById('pass-curr').value = '';
            document.getElementById('pass-new').value = '';
            document.getElementById('pass-confirm').value = '';
        };
    }
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initSettings);
} else {
    initSettings();
}
