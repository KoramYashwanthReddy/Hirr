import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { settingsApi } from './settings.api.js';
import { storage } from '/js/core/storage.js';
import { apiClient } from '/js/core/api-client.js';

import { initDemographicInfoForm } from './forms/demographic-info/demographic-info.js';
import { initVerificationsForm } from './forms/verifications/verifications.js';
import { initDarkModeForm } from './forms/dark-mode/dark-mode.js';
import { initShowProfilePhotosForm } from './forms/show-profile-photos/show-profile-photos.js';
import { initSoundEffectsForm } from './forms/sound-effects/sound-effects.js';
import { initPreferredFeedViewForm } from './forms/preferred-feed-view/preferred-feed-view.js';
import { initPeopleUnfollowedForm } from './forms/people-unfollowed/people-unfollowed.js';
import { initSyncContactsForm } from './forms/sync-contacts/sync-contacts.js';
import { initManagePremiumForm } from './forms/manage-premium/manage-premium.js';
import { initHibernateAccountForm } from './forms/hibernate-account/hibernate-account.js';
import { initCloseAccountForm } from './forms/close-account/close-account.js';
import { initEmailAddressesForm } from './forms/email-addresses/email-addresses.js';
import { initPhoneNumbersForm } from './forms/phone-numbers/phone-numbers.js';
import { initChangePasswordForm } from './forms/change-password/change-password.js';
import { initPasskeysForm } from './forms/passkeys/passkeys.js';
import { initActiveSessionsForm } from './forms/active-sessions/active-sessions.js';
import { initRememberedDevicesForm } from './forms/remembered-devices/remembered-devices.js';
import { initTwoFactorForm } from './forms/two-factor/two-factor.js';
import { initRecommendationPreferencesForm } from './forms/recommendation-preferences/recommendation-preferences.js';
import { initPublicProfileSettingsForm } from './forms/public-profile-settings/public-profile-settings.js';
import { initDataPermissionsForm } from './forms/data-permissions/data-permissions.js';
import { initDownloadDataForm } from './forms/download-data/download-data.js';

let currentActiveTabId = 'sec-account';

function initSettingsPage() {
    initTopbar();
    initFooter();
    populateUserSettings();
    setupTabNavigation();
    setupSettingRowInteractions();
    setupFormSubViews();
    setupNotificationPreferences();

    if (window.location.hash === '#recommendation-preferences') {
        showSubView('subview-recommendation-preferences');
    }
}

function populateUserSettings() {
    const user = storage.getUser();
    if (user) {
        const nameVal = document.getElementById('val-profile-name');
        const emailVal = document.getElementById('val-email');
        const phoneVal = document.getElementById('val-phone');
        const avatarImg = document.getElementById('st-nav-avatar');

        if (nameVal && (user.fullName || user.username)) {
            nameVal.textContent = user.fullName || user.username;
        }
        if (emailVal && user.email) {
            emailVal.textContent = user.email;
        }
        if (phoneVal && user.phone) {
            phoneVal.textContent = user.phone;
        }
        if (avatarImg && (user.avatarUrl || user.profilePictureUrl)) {
            avatarImg.src = user.avatarUrl || user.profilePictureUrl;
        } else if (avatarImg && (user.fullName || user.username)) {
            const name = encodeURIComponent(user.fullName || user.username);
            avatarImg.src = `https://ui-avatars.com/api/?name=${name}&background=0A66C2&color=fff`;
        }
    }
}

function setupTabNavigation() {
    const navItems = document.querySelectorAll('.st-nav-item');
    const sections = document.querySelectorAll('.st-section-panel');
    const subviews = document.querySelectorAll('.st-subview-panel');

    navItems.forEach(item => {
        item.addEventListener('click', () => {
            const targetId = item.getAttribute('data-target');
            if (!targetId) return;

            currentActiveTabId = targetId;

            navItems.forEach(i => i.classList.remove('active'));
            item.classList.add('active');

            // Hide all subviews when navigating tabs
            subviews.forEach(sv => sv.style.display = 'none');

            sections.forEach(sec => {
                if (sec.id === targetId) {
                    sec.style.display = 'block';
                } else {
                    sec.style.display = 'none';
                }
            });
            window.scrollTo({ top: 0, behavior: 'smooth' });
        });
    });
}

function showSubView(subViewId) {
    const sections = document.querySelectorAll('.st-section-panel');
    const subviews = document.querySelectorAll('.st-subview-panel');

    sections.forEach(sec => sec.style.display = 'none');
    subviews.forEach(sv => {
        if (sv.id === subViewId) {
            sv.style.display = 'block';
        } else {
            sv.style.display = 'none';
        }
    });
    window.scrollTo({ top: 0, behavior: 'smooth' });
}

function restoreMainAccountSection() {
    const sections = document.querySelectorAll('.st-section-panel');
    const subviews = document.querySelectorAll('.st-subview-panel');

    subviews.forEach(sv => sv.style.display = 'none');
    sections.forEach(sec => {
        if (sec.id === currentActiveTabId) {
            sec.style.display = 'block';
        } else {
            sec.style.display = 'none';
        }
    });
    window.scrollTo({ top: 0, behavior: 'smooth' });
}

function setupFormSubViews() {
    initDemographicInfoForm(() => restoreMainAccountSection());
    initVerificationsForm(() => restoreMainAccountSection());
    initDarkModeForm(() => restoreMainAccountSection());
    initShowProfilePhotosForm(() => restoreMainAccountSection());
    initSoundEffectsForm(() => restoreMainAccountSection());
    initPreferredFeedViewForm(() => restoreMainAccountSection());
    initPeopleUnfollowedForm(() => restoreMainAccountSection());
    initSyncContactsForm(() => restoreMainAccountSection());
    initManagePremiumForm(() => restoreMainAccountSection());
    initHibernateAccountForm(() => restoreMainAccountSection());
    initCloseAccountForm(() => restoreMainAccountSection());
    initEmailAddressesForm(() => restoreMainAccountSection(), () => showSubView('subview-verifications'));
    initPhoneNumbersForm(() => restoreMainAccountSection());
    initChangePasswordForm(() => restoreMainAccountSection());
    initPasskeysForm(() => restoreMainAccountSection());
    initActiveSessionsForm(() => restoreMainAccountSection());
    initRememberedDevicesForm(() => restoreMainAccountSection());
    initTwoFactorForm(() => restoreMainAccountSection());
    initRecommendationPreferencesForm(() => restoreMainAccountSection());
    initPublicProfileSettingsForm();
    initDataPermissionsForm(() => restoreMainAccountSection());
    initDownloadDataForm(() => restoreMainAccountSection());
}

function setupSettingRowInteractions() {
    const rows = document.querySelectorAll('.st-setting-row');
    const modalOverlay = document.getElementById('st-detail-modal');
    const modalTitle = document.getElementById('st-modal-item-title');
    const modalBody = document.getElementById('st-modal-item-body');
    const closeBtn = document.getElementById('btn-close-detail-modal');

    if (closeBtn) {
        closeBtn.addEventListener('click', () => {
            if (modalOverlay) modalOverlay.style.display = 'none';
        });
    }

    if (modalOverlay) {
        modalOverlay.addEventListener('click', (e) => {
            if (e.target === modalOverlay) {
                modalOverlay.style.display = 'none';
            }
        });
    }

    rows.forEach(row => {
        row.addEventListener('click', () => {
            const action = row.getAttribute('data-action');
            const labelText = row.querySelector('.st-row-label')?.textContent?.trim() || 'Edit Setting';
            const currentValElement = row.querySelector('.st-row-val');
            const currentVal = currentValElement ? currentValElement.textContent.trim() : '';

            // Handle redirect to Profile page for Edit Intro & Headline
            if (action === 'edit-profile') {
                window.location.href = '/app/user/profile/profile.html?openModal=editIntro';
                return;
            }

            if (action === 'demographic-info') {
                showSubView('subview-demographic-info');
                return;
            }

            if (action === 'verifications') {
                showSubView('subview-verifications');
                return;
            }

            if (action === 'toggle-theme') {
                showSubView('subview-dark-mode');
                return;
            }

            if (action === 'profile-photo-visibility') {
                showSubView('subview-show-profile-photos');
                return;
            }

            if (action === 'sound-effects') {
                showSubView('subview-sound-effects');
                return;
            }

            if (action === 'feed-view') {
                showSubView('subview-preferred-feed-view');
                return;
            }

            if (action === 'unfollowed-people') {
                showSubView('subview-people-unfollowed');
                return;
            }

            if (action === 'recommendation-preferences') {
                showSubView('subview-recommendation-preferences');
                return;
            }

            if (action === 'sync-contacts') {
                showSubView('subview-sync-contacts');
                return;
            }

            if (action === 'premium-sub') {
                showSubView('subview-manage-premium');
                return;
            }

            if (action === 'hibernate-account') {
                showSubView('subview-hibernate-account');
                return;
            }

            if (action === 'close-account') {
                showSubView('subview-close-account');
                return;
            }

            if (action === 'edit-email') {
                showSubView('subview-email-addresses');
                return;
            }

            if (action === 'edit-phone') {
                showSubView('subview-phone-numbers');
                return;
            }

            if (action === 'change-password') {
                showSubView('subview-change-password');
                return;
            }

            if (action === 'passkeys') {
                showSubView('subview-passkeys');
                return;
            }

            if (action === 'active-sessions') {
                showSubView('subview-active-sessions');
                return;
            }

            if (action === 'remembered-devices') {
                showSubView('subview-remembered-devices');
                return;
            }

            if (action === 'two-factor') {
                showSubView('subview-two-factor');
                return;
            }

            if (action === 'public-profile-settings') {
                showSubView('subview-public-profile-settings');
                return;
            }

            if (action === 'data-permissions') {
                showSubView('subview-data-permissions');
                return;
            }

            if (action === 'download-data') {
                showSubView('subview-download-data');
                return;
            }

            // Fallback generic dynamic setting modal for other options
            if (!modalOverlay || !modalTitle || !modalBody) return;

            modalTitle.textContent = labelText;
            modalBody.innerHTML = '';

            if (action === 'edit-email') {
                modalBody.innerHTML = `
                    <div style="display:flex; flex-direction:column; gap:12px;">
                        <label style="font-size:0.82rem; font-weight:600; color:#334155;">Primary Email Address</label>
                        <input type="email" id="edit-email-input" class="st-modal-input" value="${currentVal}">
                        <button class="st-modal-btn-primary" id="btn-save-email">Save Email</button>
                    </div>
                `;
                document.getElementById('btn-save-email')?.addEventListener('click', () => {
                    const newVal = document.getElementById('edit-email-input').value;
                    if (newVal) {
                        if (currentValElement) currentValElement.textContent = newVal;
                        const user = storage.getUser() || {};
                        user.email = newVal;
                        storage.setUser(user);
                    }
                    modalOverlay.style.display = 'none';
                    alert('✓ Primary email updated successfully!');
                });
            } else if (action === 'change-password') {
                modalBody.innerHTML = `
                    <form id="st-modal-pwd-form" style="display:flex; flex-direction:column; gap:12px;">
                        <label style="font-size:0.82rem; font-weight:600; color:#334155;">Current Password</label>
                        <input type="password" class="st-modal-input" required placeholder="••••••••">
                        <label style="font-size:0.82rem; font-weight:600; color:#334155;">New Password</label>
                        <input type="password" class="st-modal-input" required minlength="8" placeholder="At least 8 characters">
                        <button type="submit" class="st-modal-btn-primary">Update Password</button>
                    </form>
                `;
                document.getElementById('st-modal-pwd-form')?.addEventListener('submit', (e) => {
                    e.preventDefault();
                    modalOverlay.style.display = 'none';
                    alert('🎉 Password updated successfully!');
                });
            } else if (action === 'download-data') {
                modalBody.innerHTML = `
                    <div style="display:flex; flex-direction:column; gap:16px;">
                        <p style="font-size:0.86rem; color:#475569; margin:0;">Export your complete profile data, application history, and stored resumes in a downloadable JSON archive.</p>
                        <button class="st-modal-btn-primary" id="btn-download-archive">Download Data Archive (.ZIP)</button>
                    </div>
                `;
                document.getElementById('btn-download-archive')?.addEventListener('click', () => {
                    modalOverlay.style.display = 'none';
                    alert('📥 Export initiated! Your file download will start shortly.');
                });
            } else {
                const currentStatus = currentVal || 'On';
                modalBody.innerHTML = `
                    <div style="display:flex; flex-direction:column; gap:12px;">
                        <p style="font-size:0.86rem; color:#475569; margin-bottom:4px;">Configure your preference for <strong>${labelText}</strong>.</p>
                        <select id="st-generic-select" class="st-modal-select">
                            <option value="On" ${currentStatus === 'On' || currentStatus === 'Enabled' ? 'selected' : ''}>On / Enabled</option>
                            <option value="Off" ${currentStatus === 'Off' || currentStatus === 'Disabled' ? 'selected' : ''}>Off / Disabled</option>
                        </select>
                        <button class="st-modal-btn-primary" id="btn-save-generic">Save Preference</button>
                    </div>
                `;

                document.getElementById('btn-save-generic')?.addEventListener('click', () => {
                    const sel = document.getElementById('st-generic-select').value;
                    if (currentValElement) currentValElement.textContent = sel;
                    modalOverlay.style.display = 'none';
                    alert(`✓ ${labelText} updated to: ${sel}`);
                });
            }

            modalOverlay.style.display = 'flex';
        });
    });
}

async function setupNotificationPreferences() {
    const emailToggle = document.getElementById('st-pref-email-toggle');
    const digestToggle = document.getElementById('st-pref-digest-toggle');
    const digestFreq = document.getElementById('st-pref-digest-frequency');
    const quietToggle = document.getElementById('st-pref-quiet-toggle');
    const quietStart = document.getElementById('st-pref-quiet-start');
    const quietEnd = document.getElementById('st-pref-quiet-end');
    const timezoneSelect = document.getElementById('st-pref-timezone');
    const saveBtn = document.getElementById('st-btn-save-notification-prefs');
    const msgEl = document.getElementById('st-notif-pref-msg');

    if (!saveBtn) return;

    try {
        const res = await apiClient.request('/api/notifications/preferences');
        if (res && res.data) {
            const prefs = res.data;
            if (emailToggle) emailToggle.checked = prefs.emailNotificationsEnabled ?? true;
            if (digestToggle) digestToggle.checked = prefs.digestEnabled ?? false;
            if (digestFreq && prefs.digestFrequency) digestFreq.value = prefs.digestFrequency;
            if (quietToggle) quietToggle.checked = prefs.quietHoursEnabled ?? false;
            if (quietStart && prefs.quietHoursStart) quietStart.value = prefs.quietHoursStart;
            if (quietEnd && prefs.quietHoursEnd) quietEnd.value = prefs.quietHoursEnd;
            if (timezoneSelect && prefs.timezone) timezoneSelect.value = prefs.timezone;
        }
    } catch (err) {
        console.warn('[Settings] Failed to fetch notification preferences:', err);
    }

    saveBtn.addEventListener('click', async () => {
        try {
            saveBtn.disabled = true;
            saveBtn.textContent = 'Saving...';

            await apiClient.request('/api/notifications/preferences', {
                method: 'PUT',
                body: {
                    enabled: true,
                    generalNotificationsEnabled: true,
                    interviewNotificationsEnabled: true,
                    applicationStatusNotificationsEnabled: true,
                    applicationNotificationsEnabled: true,
                    interviewReminderNotificationsEnabled: true,
                    emailNotificationsEnabled: emailToggle?.checked ?? true,
                    inAppNotificationsEnabled: true,
                    digestEnabled: digestToggle?.checked ?? false,
                    digestFrequency: digestFreq?.value || 'DAILY',
                    quietHoursEnabled: quietToggle?.checked ?? false,
                    quietHoursStart: quietStart?.value || '22:00',
                    quietHoursEnd: quietEnd?.value || '08:00',
                    timezone: timezoneSelect?.value || 'UTC'
                }
            });

            if (msgEl) {
                msgEl.style.color = '#059669';
                msgEl.textContent = 'Preferences saved!';
                msgEl.style.display = 'inline';
                setTimeout(() => { msgEl.style.display = 'none'; }, 3000);
            }
        } catch (err) {
            console.error('[Settings] Failed to save preferences:', err);
            if (msgEl) {
                msgEl.style.color = '#DC2626';
                msgEl.textContent = err.message || 'Save failed';
                msgEl.style.display = 'inline';
            }
        } finally {
            saveBtn.disabled = false;
            saveBtn.textContent = 'Save Notification Preferences';
        }
    });
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initSettingsPage);
} else {
    initSettingsPage();
}

