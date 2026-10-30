import { apiClient } from '/js/core/api-client.js';

let isInitialized = false;

export async function initPublicProfileSettingsForm() {
    const backBtn = document.getElementById('btn-back-public-profile');
    const cancelBtn = document.getElementById('btn-cancel-privacy-settings');
    const saveBtn = document.getElementById('btn-save-privacy-settings');
    const contactMaster = document.getElementById('pps_show_contact_info');

    if (backBtn && !backBtn.dataset.bound) {
        backBtn.dataset.bound = 'true';
        backBtn.addEventListener('click', () => hidePrivacySubView());
    }

    if (cancelBtn && !cancelBtn.dataset.bound) {
        cancelBtn.dataset.bound = 'true';
        cancelBtn.addEventListener('click', () => hidePrivacySubView());
    }

    if (contactMaster && !contactMaster.dataset.bound) {
        contactMaster.dataset.bound = 'true';
        contactMaster.addEventListener('change', () => {
            const container = document.getElementById('pps-contact-subtoggles');
            if (container) {
                container.style.opacity = contactMaster.checked ? '1' : '0.4';
                container.style.pointerEvents = contactMaster.checked ? 'auto' : 'none';
            }
        });
    }

    if (saveBtn && !saveBtn.dataset.bound) {
        saveBtn.dataset.bound = 'true';
        saveBtn.addEventListener('click', () => savePrivacySettings());
    }

    await loadPrivacySettings();
    isInitialized = true;
}

export async function loadPrivacySettings() {
    try {
        const res = await apiClient.request('/api/profile/privacy', { method: 'GET' });
        const data = (res && res.data) ? res.data : res;
        if (!data) return;

        // 1. Overall Visibility Mode
        const mode = data.visibilityMode || 'PUBLIC';
        const radio = document.querySelector(`input[name="pps_visibility_mode"][value="${mode}"]`);
        if (radio) radio.checked = true;

        // 2. Contact Privacy
        setCheck('pps_show_contact_info', data.showContactInfo);
        setCheck('pps_show_email', data.showEmail);
        setCheck('pps_show_phone', data.showPhone);
        setCheck('pps_show_address', data.showAddress);
        setCheck('pps_show_birthday', data.showBirthday);
        setCheck('pps_show_instant_messaging', data.showInstantMessaging);

        const contactContainer = document.getElementById('pps-contact-subtoggles');
        if (contactContainer) {
            contactContainer.style.opacity = data.showContactInfo ? '1' : '0.4';
            contactContainer.style.pointerEvents = data.showContactInfo ? 'auto' : 'none';
        }

        // 3. Section-Level Visibility
        setCheck('pps_show_headline', data.showHeadline ?? true);
        setCheck('pps_show_summary', data.showSummary ?? true);
        setCheck('pps_show_experience', data.showExperience ?? true);
        setCheck('pps_show_education', data.showEducation ?? true);
        setCheck('pps_show_skills', data.showSkills ?? true);
        setCheck('pps_show_projects', data.showProjects ?? true);
        setCheck('pps_show_certifications', data.showCertifications ?? true);
        setCheck('pps_show_honors', data.showHonors ?? true);
        setCheck('pps_show_publications', data.showPublications ?? true);
        setCheck('pps_show_patents', data.showPatents ?? true);
        setCheck('pps_show_courses', data.showCourses ?? true);
        setCheck('pps_show_volunteer', data.showVolunteer ?? true);
        setCheck('pps_show_test_scores', data.showTestScores ?? true);
        setCheck('pps_show_organizations', data.showOrganizations ?? true);
        setCheck('pps_show_causes', data.showCauses ?? true);
        setCheck('pps_show_career_breaks', data.showCareerBreaks ?? true);

        // 4. Documents & Preferences
        setCheck('pps_show_resumes', data.showResumes ?? false);
        setCheck('pps_show_job_preferences', data.showJobPreferences ?? false);
        setCheck('pps_recruiter_signal', data.recruiterSignal ?? true);
        setCheck('pps_share_updates', data.shareUpdates ?? true);

        // Update status text on visibility row in main settings if element exists
        const valElem = document.querySelector('[data-action="public-profile-settings"] .st-row-val');
        if (valElem) {
            valElem.textContent = mode === 'PUBLIC' ? 'Public' : (mode === 'AUTHENTICATED' ? 'Members only' : 'Private');
        }
    } catch (err) {
        console.warn('[PublicProfileSettings] Failed to load privacy settings:', err);
    }
}

async function savePrivacySettings() {
    const feedback = document.getElementById('pps-feedback');
    const saveBtn = document.getElementById('btn-save-privacy-settings');
    const origBtnText = saveBtn ? saveBtn.textContent : 'Save';

    if (feedback) {
        feedback.style.display = 'none';
        feedback.className = 'st-alert-box';
    }

    if (saveBtn) {
        saveBtn.disabled = true;
        saveBtn.textContent = 'Saving changes...';
    }

    try {
        const selectedModeRadio = document.querySelector('input[name="pps_visibility_mode"]:checked');
        const visibilityMode = selectedModeRadio ? selectedModeRadio.value : 'PUBLIC';

        const payload = {
            visibilityMode: visibilityMode,
            showContactInfo: getCheck('pps_show_contact_info'),
            showEmail: getCheck('pps_show_email'),
            showPhone: getCheck('pps_show_phone'),
            showAddress: getCheck('pps_show_address'),
            showBirthday: getCheck('pps_show_birthday'),
            showInstantMessaging: getCheck('pps_show_instant_messaging'),
            showHeadline: getCheck('pps_show_headline'),
            showSummary: getCheck('pps_show_summary'),
            showExperience: getCheck('pps_show_experience'),
            showEducation: getCheck('pps_show_education'),
            showSkills: getCheck('pps_show_skills'),
            showProjects: getCheck('pps_show_projects'),
            showCertifications: getCheck('pps_show_certifications'),
            showHonors: getCheck('pps_show_honors'),
            showPublications: getCheck('pps_show_publications'),
            showPatents: getCheck('pps_show_patents'),
            showCourses: getCheck('pps_show_courses'),
            showVolunteer: getCheck('pps_show_volunteer'),
            showTestScores: getCheck('pps_show_test_scores'),
            showOrganizations: getCheck('pps_show_organizations'),
            showCauses: getCheck('pps_show_causes'),
            showCareerBreaks: getCheck('pps_show_career_breaks'),
            showJobPreferences: getCheck('pps_show_job_preferences'),
            showResumes: getCheck('pps_show_resumes'),
            showNetwork: true,
            recruiterSignal: getCheck('pps_recruiter_signal'),
            shareUpdates: getCheck('pps_share_updates')
        };

        const res = await apiClient.request('/api/profile/privacy', {
            method: 'PUT',
            body: payload
        });

        if (feedback) {
            feedback.style.display = 'block';
            feedback.style.backgroundColor = '#ECFDF5';
            feedback.style.color = '#065F46';
            feedback.style.border = '1px solid #A7F3D0';
            feedback.style.padding = '12px 16px';
            feedback.style.borderRadius = '8px';
            feedback.style.marginBottom = '16px';
            feedback.textContent = '✓ Privacy preferences successfully updated across all profile views and discovery channels.';
        }

        // Update row indicator in main settings list
        const valElem = document.querySelector('[data-action="public-profile-settings"] .st-row-val');
        if (valElem) {
            valElem.textContent = visibilityMode === 'PUBLIC' ? 'Public' : (visibilityMode === 'AUTHENTICATED' ? 'Members only' : 'Private');
        }

        setTimeout(() => {
            if (feedback) feedback.style.display = 'none';
        }, 4000);
    } catch (err) {
        console.error('[PublicProfileSettings] Error updating privacy settings:', err);
        if (feedback) {
            feedback.style.display = 'block';
            feedback.style.backgroundColor = '#FEF2F2';
            feedback.style.color = '#991B1B';
            feedback.style.border = '1px solid #FECACA';
            feedback.style.padding = '12px 16px';
            feedback.style.borderRadius = '8px';
            feedback.style.marginBottom = '16px';
            feedback.textContent = 'Failed to update privacy settings: ' + (err.message || 'Server error. Please try again.');
        }
    } finally {
        if (saveBtn) {
            saveBtn.disabled = false;
            saveBtn.textContent = origBtnText;
        }
    }
}

function setCheck(id, val) {
    const el = document.getElementById(id);
    if (el) el.checked = Boolean(val);
}

function getCheck(id) {
    const el = document.getElementById(id);
    return el ? el.checked : false;
}

function hidePrivacySubView() {
    const subview = document.getElementById('subview-public-profile-settings');
    if (subview) subview.style.display = 'none';

    // Show main visibility section
    const visSec = document.getElementById('sec-visibility');
    if (visSec) visSec.style.display = 'block';
}
