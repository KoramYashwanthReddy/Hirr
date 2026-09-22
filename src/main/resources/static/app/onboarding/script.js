import { storage } from '/js/core/storage.js';
import { onboardingApi, authApi } from './api.js';
import '/js/core/logout-guard.js';

let state = {
    currentStep: 1,
    maxCompletedStep: 0,
    status: 'NOT_STARTED',
    selectedSkills: new Set(),
    desiredJobTitles: new Set(),
    workModes: new Set(['Remote', 'Hybrid']),
    preferredLocations: new Set(['Hyderabad', 'Bangalore', 'Remote']),
    employmentTypes: new Set(['Full-time']),
    careerGoals: new Set(['Find a better job', 'Find remote opportunities']),
    selectedStatus: 'Currently Looking for a Job',
    selectedExpLevel: '1–3 years',
    isSaving: false
};

const STEP_TITLES = [
    'About You',
    'Experience',
    'Skills',
    'Preferences',
    'Goals'
];

async function initOnboardingModule() {
    checkAuth();
    setupEventListeners();
    await loadInitialState();
});

function checkAuth() {
    const token = storage.getToken();
    const user = storage.getUser();

    if (!token || !user) {
        try { storage.clearAuth(); } catch(e) {}
        // window.location.replace('/auth/login/');
        window.location.replace('/auth/login/');
        return false;
    }
    return true;
}

window.addEventListener('pageshow', (event) => {
    if (event.persisted || !storage.getToken()) {
        checkAuth();
    }
});

    const emailEl = document.getElementById('nav-user-email');
    if (emailEl) emailEl.textContent = user.email || 'seminar.ncs@gmail.com';

    const initialsEl = document.getElementById('nav-user-initials');
    if (initialsEl) {
        const name = (user.firstName || user.name || 'Yashwanth Koram').trim();
        const parts = name.split(' ');
        if (parts.length >= 2) {
            initialsEl.textContent = (parts[0][0] + parts[1][0]).toUpperCase();
        } else if (parts.length === 1 && parts[0].length > 0) {
            initialsEl.textContent = parts[0].slice(0, 2).toUpperCase();
        } else {
            initialsEl.textContent = 'KR';
        }
    }
}

async function loadInitialState() {
    showLoading(true);
    try {
        const res = await onboardingApi.getStatus();
        if (res && res.data) {
            const data = res.data;
            state.status = data.status;

            if (data.status === 'COMPLETED') {
                showStep(6);
                updateCompletionScreen(data.profileCompletionPercentage || 52);
                showLoading(false);
                return;
            }

            // Restore Step 1 data
            if (data.aboutYou) {
                const ay = data.aboutYou;
                if (ay.firstName) document.getElementById('input-first-name').value = ay.firstName;
                if (ay.lastName) document.getElementById('input-last-name').value = ay.lastName;
                if (ay.country) document.getElementById('select-country').value = ay.country;
                if (ay.state) document.getElementById('input-state').value = ay.state;
                if (ay.city) document.getElementById('input-city').value = ay.city;
                if (ay.currentStatus) {
                    state.selectedStatus = ay.currentStatus;
                    selectStatusCard(ay.currentStatus);
                }
                if (ay.headline) {
                    document.getElementById('input-headline').value = ay.headline;
                    updateHeadlineCharCount(ay.headline);
                }
                if (ay.profilePhotoUrl) {
                    showAvatarPreview(ay.profilePhotoUrl);
                }
            } else {
                const user = storage.getUser();
                if (user) {
                    if (user.firstName) document.getElementById('input-first-name').value = user.firstName;
                    if (user.lastName) document.getElementById('input-last-name').value = user.lastName;
                }
            }

            // Restore Step 2 data
            if (data.experience) {
                const exp = data.experience;
                if (exp.experienceLevel) {
                    state.selectedExpLevel = exp.experienceLevel;
                    selectExperienceLevelCard(exp.experienceLevel);
                }
                if (exp.currentJobTitle) document.getElementById('input-current-job-title').value = exp.currentJobTitle;
                if (exp.currentCompany) document.getElementById('input-current-company').value = exp.currentCompany;
            }

            // Restore Step 3 data
            if (data.skills && data.skills.length > 0) {
                data.skills.forEach(s => state.selectedSkills.add(s));
                renderSelectedSkills();
            }

            // Restore Step 4 data
            if (data.jobPreferences) {
                const jp = data.jobPreferences;
                if (jp.jobCategory) document.getElementById('select-job-category').value = jp.jobCategory;
                if (jp.desiredJobTitles && jp.desiredJobTitles.length > 0) {
                    state.desiredJobTitles = new Set(jp.desiredJobTitles);
                    renderDesiredJobTitles();
                }
                if (jp.workModes && jp.workModes.length > 0) {
                    state.workModes = new Set(jp.workModes);
                    syncWorkModesUI();
                }
                if (jp.preferredLocations && jp.preferredLocations.length > 0) {
                    state.preferredLocations = new Set(jp.preferredLocations);
                    syncLocationsUI();
                }
                if (jp.employmentTypes && jp.employmentTypes.length > 0) {
                    state.employmentTypes = new Set(jp.employmentTypes);
                    syncEmploymentTypesUI();
                }
                if (jp.salaryCurrency) document.getElementById('select-salary-currency').value = jp.salaryCurrency;
                if (jp.salaryMin != null) document.getElementById('input-salary-min').value = jp.salaryMin;
                if (jp.salaryMax != null) document.getElementById('input-salary-max').value = jp.salaryMax;
                if (jp.preferNotToSpecifySalary) {
                    document.getElementById('chk-salary-not-specified').checked = true;
                    toggleSalaryInputs(true);
                }
            } else {
                state.desiredJobTitles.add('Software Engineer');
                renderDesiredJobTitles();
            }

            // Restore Step 5 data
            if (data.careerGoals && data.careerGoals.length > 0) {
                state.careerGoals = new Set(data.careerGoals);
                syncCareerGoalsUI();
            }

            const resumeStep = Math.min(5, Math.max(1, data.currentStep || 1));
            showStep(resumeStep);
        }
    } catch (err) {
        showError('Unable to load onboarding progress. Please refresh or try again.');
    } finally {
        showLoading(false);
    }
}

function setupEventListeners() {
    // 1. Headline char counter & Suggestions
    const headlineInput = document.getElementById('input-headline');
    headlineInput?.addEventListener('input', (e) => {
        updateHeadlineCharCount(e.target.value);
    });

    document.querySelectorAll('.chip-suggestion').forEach(chip => {
        chip.addEventListener('click', () => {
            const tagText = chip.getAttribute('data-text');
            if (tagText && headlineInput) {
                let current = headlineInput.value.trim();
                if (current.length > 0) {
                    headlineInput.value = `${current} | ${tagText}`.slice(0, 120);
                } else {
                    headlineInput.value = tagText.slice(0, 120);
                }
                updateHeadlineCharCount(headlineInput.value);
            }
        });
    });

    // 2. Current Status Cards
    const statusCards = document.querySelectorAll('#current-status-grid .stage-card');
    statusCards.forEach(card => {
        card.addEventListener('click', () => {
            statusCards.forEach(c => {
                c.classList.remove('selected');
                const r = c.querySelector('.stage-radio');
                if (r) r.textContent = '';
            });
            card.classList.add('selected');
            const radio = card.querySelector('.stage-radio');
            if (radio) radio.textContent = '✓';
            state.selectedStatus = card.getAttribute('data-status');
        });
    });

    // 3. Avatar Upload & Remove
    const avatarInput = document.getElementById('avatar-file-input');
    avatarInput?.addEventListener('change', (e) => {
        const file = e.target.files[0];
        if (file) {
            const reader = new FileReader();
            reader.onload = (evt) => {
                showAvatarPreview(evt.target.result);
            };
            reader.readAsDataURL(file);
        }
    });

    document.getElementById('btn-skip-avatar')?.addEventListener('click', () => {
        const img = document.getElementById('avatar-preview-img');
        const text = document.getElementById('avatar-placeholder-letter');
        if (img) img.style.display = 'none';
        if (text) text.style.display = 'block';
    });

    // 4. Experience Level Cards
    const expCards = document.querySelectorAll('#experience-level-grid .stage-card');
    expCards.forEach(card => {
        card.addEventListener('click', () => {
            expCards.forEach(c => {
                c.classList.remove('selected');
                const r = c.querySelector('.stage-radio');
                if (r) r.textContent = '';
            });
            card.classList.add('selected');
            const radio = card.querySelector('.stage-radio');
            if (radio) radio.textContent = '✓';
            const level = card.getAttribute('data-level');
            state.selectedExpLevel = level;
            updateConditionalExperienceUI(level);
        });
    });

    // 5. Skills Search & Autocomplete
    const skillSearchInput = document.getElementById('input-skill-search');
    let searchTimeout = null;

    skillSearchInput?.addEventListener('input', (e) => {
        clearTimeout(searchTimeout);
        const query = e.target.value.trim();
        if (query.length < 1) {
            closeSkillDropdown();
            return;
        }

        searchTimeout = setTimeout(async () => {
            try {
                const res = await onboardingApi.searchSkills(query);
                if (res && res.data) {
                    renderSkillDropdown(res.data);
                }
            } catch (err) {
                // Quiet handle
            }
        }, 200);
    });

    skillSearchInput?.addEventListener('keydown', (e) => {
        if (e.key === 'Enter') {
            e.preventDefault();
            const val = skillSearchInput.value.trim();
            if (val) {
                addSkill(val);
                skillSearchInput.value = '';
                closeSkillDropdown();
            }
        }
    });

    document.addEventListener('click', (e) => {
        if (!e.target.closest('.search-input-wrapper')) {
            closeSkillDropdown();
        }
    });

    document.querySelectorAll('#popular-skills-chips .selectable-chip').forEach(chip => {
        chip.addEventListener('click', () => {
            const skill = chip.getAttribute('data-skill');
            if (skill) {
                addSkill(skill);
            }
        });
    });

    // 6. Job Preferences (Titles, Locations, Modes)
    const titleInput = document.getElementById('input-job-title');
    document.getElementById('btn-add-title')?.addEventListener('click', () => {
        const val = titleInput.value.trim();
        if (val) {
            if (state.desiredJobTitles.size >= 5) {
                showError('You can select up to 5 desired job titles');
                return;
            }
            state.desiredJobTitles.add(val);
            titleInput.value = '';
            renderDesiredJobTitles();
        }
    });

    titleInput?.addEventListener('keydown', (e) => {
        if (e.key === 'Enter') {
            e.preventDefault();
            document.getElementById('btn-add-title')?.click();
        }
    });

    document.querySelectorAll('#work-mode-chips .selectable-chip').forEach(chip => {
        chip.addEventListener('click', () => {
            const mode = chip.getAttribute('data-mode');
            if (state.workModes.has(mode)) {
                if (state.workModes.size > 1) {
                    state.workModes.delete(mode);
                    chip.classList.remove('selected');
                    chip.innerHTML = mode;
                } else {
                    showError('At least one work mode must be selected');
                }
            } else {
                state.workModes.add(mode);
                chip.classList.add('selected');
                chip.innerHTML = `&#10003; ${mode}`;
            }
        });
    });

    document.querySelectorAll('#location-chips .selectable-chip').forEach(chip => {
        chip.addEventListener('click', () => {
            const loc = chip.getAttribute('data-location');
            if (state.preferredLocations.has(loc)) {
                if (state.preferredLocations.size > 1) {
                    state.preferredLocations.delete(loc);
                    chip.classList.remove('selected');
                    chip.innerHTML = loc;
                } else {
                    showError('At least one preferred location must be selected');
                }
            } else {
                state.preferredLocations.add(loc);
                chip.classList.add('selected');
                chip.innerHTML = `&#10003; ${loc}`;
            }
        });
    });

    const customLocInput = document.getElementById('input-custom-location');
    document.getElementById('btn-add-location')?.addEventListener('click', () => {
        const val = customLocInput.value.trim();
        if (val) {
            state.preferredLocations.add(val);
            addLocationChipToUI(val);
            customLocInput.value = '';
        }
    });

    customLocInput?.addEventListener('keydown', (e) => {
        if (e.key === 'Enter') {
            e.preventDefault();
            document.getElementById('btn-add-location')?.click();
        }
    });

    document.querySelectorAll('#employment-type-chips .selectable-chip').forEach(chip => {
        chip.addEventListener('click', () => {
            const emp = chip.getAttribute('data-emp');
            if (state.employmentTypes.has(emp)) {
                if (state.employmentTypes.size > 1) {
                    state.employmentTypes.delete(emp);
                    chip.classList.remove('selected');
                    chip.innerHTML = emp;
                } else {
                    showError('At least one employment type must be selected');
                }
            } else {
                state.employmentTypes.add(emp);
                chip.classList.add('selected');
                chip.innerHTML = `&#10003; ${emp}`;
            }
        });
    });

    const chkSalary = document.getElementById('chk-salary-not-specified');
    chkSalary?.addEventListener('change', (e) => {
        toggleSalaryInputs(e.target.checked);
    });

    // 7. Career Goals Grid
    document.querySelectorAll('#career-goals-grid .stage-card').forEach(card => {
        card.addEventListener('click', () => {
            const goal = card.getAttribute('data-goal');
            const radio = card.querySelector('.stage-radio');
            if (state.careerGoals.has(goal)) {
                if (state.careerGoals.size > 1) {
                    state.careerGoals.delete(goal);
                    card.classList.remove('selected');
                    if (radio) radio.textContent = '';
                } else {
                    showError('Please keep at least one career goal selected');
                }
            } else {
                state.careerGoals.add(goal);
                card.classList.add('selected');
                if (radio) radio.textContent = '✓';
            }
        });
    });

    // 8. Navigation Footer (Save Draft & Continue & Keyboard Shortcut)
    document.getElementById('btn-save-draft')?.addEventListener('click', handleSaveDraft);
    document.getElementById('btn-onboarding-continue')?.addEventListener('click', handleContinue);

    document.addEventListener('keydown', (e) => {
        if ((e.metaKey || e.ctrlKey) && e.key === 'Enter') {
            e.preventDefault();
            handleContinue();
        }
    });

    // 9. Completion Actions
    document.getElementById('btn-go-to-dashboard')?.addEventListener('click', () => {
        window.location.href = 'dashboard.html';
    });
}

function updateHeadlineCharCount(text) {
    const el = document.getElementById('headline-char-count');
    if (el) {
        const val = text || '';
        el.textContent = `${val} (${val.length} / 120)`;
    }
}

function showStep(stepNum) {
    hideError();
    state.currentStep = stepNum;

    document.querySelectorAll('.step-view').forEach(v => v.style.display = 'none');

    const target = stepNum === 6 ? document.getElementById('step-view-complete') : document.getElementById(`step-view-${stepNum}`);
    if (target) target.style.display = 'block';

    const footer = document.getElementById('onboarding-nav-footer');
    const stepperBox = document.getElementById('stepper-progress-box');

    if (stepNum === 6) {
        if (footer) footer.style.display = 'none';
        if (stepperBox) stepperBox.style.display = 'none';
        return;
    }

    if (footer) footer.style.display = 'flex';
    if (stepperBox) stepperBox.style.display = 'block';

    const pct = stepNum * 20;
    const stepCountText = document.getElementById('step-counter-text');
    if (stepCountText) stepCountText.textContent = `STEP 0${stepNum} / 05`;

    const stepPctText = document.getElementById('step-pct-text');
    if (stepPctText) stepPctText.textContent = `${pct}% COMPLETED`;

    const continueBtn = document.getElementById('btn-onboarding-continue');
    if (continueBtn) {
        if (stepNum === 5) {
            continueBtn.innerHTML = 'Complete Foundation <span class="arrow-icon">&#10003;</span>';
        } else {
            const nextTitle = STEP_TITLES[stepNum] || 'Next';
            continueBtn.innerHTML = `Continue to ${nextTitle} <span class="arrow-icon">&rarr;</span>`;
        }
    }

    for (let i = 1; i <= 5; i++) {
        const node = document.getElementById(`node-step-${i}`);
        const connector = document.getElementById(`connector-${i}`);

        if (node) {
            node.classList.remove('active', 'completed');
            if (i < stepNum) {
                node.classList.add('completed');
            } else if (i === stepNum) {
                node.classList.add('active');
            }
        }

        if (connector) {
            connector.classList.toggle('completed', i < stepNum);
        }
    }

    window.scrollTo({ top: 0, behavior: 'smooth' });
}

async function handleSaveDraft() {
    hideError();
    const saveBtn = document.getElementById('btn-save-draft');
    if (saveBtn) saveBtn.disabled = true;

    try {
        if (state.currentStep === 1) await saveStep1Data();
        else if (state.currentStep === 2) await saveStep2Data();
        else if (state.currentStep === 3) await saveStep3Data();
        else if (state.currentStep === 4) await saveStep4Data();
        else if (state.currentStep === 5) await saveStep5Data();
    } catch (err) {
        showError(err.message || 'Draft save failed');
    } finally {
        if (saveBtn) saveBtn.disabled = false;
    }
}

async function handleContinue() {
    hideError();

    if (state.currentStep === 1) {
        const ok = await saveStep1Data();
        if (ok) showStep(2);
    } else if (state.currentStep === 2) {
        const ok = await saveStep2Data();
        if (ok) showStep(3);
    } else if (state.currentStep === 3) {
        const ok = await saveStep3Data();
        if (ok) showStep(4);
    } else if (state.currentStep === 4) {
        const ok = await saveStep4Data();
        if (ok) showStep(5);
    } else if (state.currentStep === 5) {
        const ok = await saveStep5Data();
        if (ok) {
            setButtonLoading(true);
            try {
                await onboardingApi.complete();
                const profileCompletion = await onboardingApi.getProfileCompletion();
                const pct = (profileCompletion && profileCompletion.data && profileCompletion.data.totalPercentage) || 52;
                updateCompletionScreen(pct);
                showStep(6);
            } catch (err) {
                showError(err.message || 'Could not complete onboarding.');
            } finally {
                setButtonLoading(false);
            }
        }
    }
}

async function saveStep1Data() {
    const firstName = document.getElementById('input-first-name').value.trim();
    const lastName = document.getElementById('input-last-name').value.trim();
    const country = document.getElementById('select-country').value.trim();
    const stateVal = document.getElementById('input-state').value.trim();
    const city = document.getElementById('input-city').value.trim();
    const headline = document.getElementById('input-headline').value.trim();
    const photoImg = document.getElementById('avatar-preview-img');
    const photoUrl = (photoImg && photoImg.style.display !== 'none') ? photoImg.src : null;

    if (!firstName) { showError('Please enter your first name'); return false; }
    if (!lastName) { showError('Please enter your last name'); return false; }
    if (!country) { showError('Please select your country'); return false; }
    if (!stateVal) { showError('Please enter your state or province'); return false; }
    if (!city) { showError('Please enter your city'); return false; }
    if (!state.selectedStatus) { showError('Please select your current status'); return false; }

    setButtonLoading(true);
    try {
        await onboardingApi.saveAbout({
            firstName,
            lastName,
            country,
            state: stateVal,
            city,
            currentStatus: state.selectedStatus,
            headline: headline || null,
            profilePhotoUrl: photoUrl
        });

        const u = storage.getUser() || {};
        u.firstName = firstName;
        u.lastName = lastName;
        u.name = `${firstName} ${lastName}`;
        storage.setUser(u);

        return true;
    } catch (err) {
        showError(err.message || 'Could not save personal information.');
        return false;
    } finally {
        setButtonLoading(false);
    }
}

async function saveStep2Data() {
    if (!state.selectedExpLevel) {
        showError('Please select your experience level');
        return false;
    }

    const isWorking = !['Student', 'Fresher'].includes(state.selectedExpLevel);
    const title = isWorking ? document.getElementById('input-current-job-title').value.trim() : null;
    const company = isWorking ? document.getElementById('input-current-company').value.trim() : null;

    setButtonLoading(true);
    try {
        await onboardingApi.saveExperience({
            experienceLevel: state.selectedExpLevel,
            currentJobTitle: title || null,
            currentCompany: company || null
        });

        return true;
    } catch (err) {
        showError(err.message || 'Could not save career experience.');
        return false;
    } finally {
        setButtonLoading(false);
    }
}

async function saveStep3Data() {
    if (state.selectedSkills.size === 0) {
        showError('Please select at least 1 primary skill');
        return false;
    }

    setButtonLoading(true);
    try {
        await onboardingApi.saveSkills({
            skills: Array.from(state.selectedSkills)
        });

        return true;
    } catch (err) {
        showError(err.message || 'Could not save skills.');
        return false;
    } finally {
        setButtonLoading(false);
    }
}

async function saveStep4Data() {
    const category = document.getElementById('select-job-category').value;
    if (state.desiredJobTitles.size === 0) {
        showError('Please add at least 1 desired job title');
        return false;
    }
    if (!category) {
        showError('Please select a job category');
        return false;
    }
    if (state.workModes.size === 0) {
        showError('Please select at least one work mode');
        return false;
    }
    if (state.preferredLocations.size === 0) {
        showError('Please select at least one preferred location');
        return false;
    }
    if (state.employmentTypes.size === 0) {
        showError('Please select at least one employment type');
        return false;
    }

    const notSpecified = document.getElementById('chk-salary-not-specified').checked;
    let minSalary = null;
    let maxSalary = null;
    let currency = null;

    if (!notSpecified) {
        const minVal = document.getElementById('input-salary-min').value;
        const maxVal = document.getElementById('input-salary-max').value;
        currency = document.getElementById('select-salary-currency').value;

        if (minVal) minSalary = parseFloat(minVal);
        if (maxVal) maxSalary = parseFloat(maxVal);

        if (minSalary != null && minSalary < 0) {
            showError('Minimum salary cannot be negative');
            return false;
        }
        if (maxSalary != null && maxSalary < 0) {
            showError('Maximum salary cannot be negative');
            return false;
        }
        if (minSalary != null && maxSalary != null && minSalary > maxSalary) {
            showError('Minimum salary cannot exceed maximum salary');
            return false;
        }
    }

    setButtonLoading(true);
    try {
        await onboardingApi.saveJobPreferences({
            desiredJobTitles: Array.from(state.desiredJobTitles),
            jobCategory: category,
            workModes: Array.from(state.workModes),
            preferredLocations: Array.from(state.preferredLocations),
            employmentTypes: Array.from(state.employmentTypes),
            salaryMin: minSalary,
            salaryMax: maxSalary,
            salaryCurrency: currency,
            preferNotToSpecifySalary: notSpecified
        });

        return true;
    } catch (err) {
        showError(err.message || 'Could not save job preferences.');
        return false;
    } finally {
        setButtonLoading(false);
    }
}

async function saveStep5Data() {
    if (state.careerGoals.size === 0) {
        showError('Please select at least one career goal');
        return false;
    }

    setButtonLoading(true);
    try {
        await onboardingApi.saveCareerGoals({
            goals: Array.from(state.careerGoals)
        });

        return true;
    } catch (err) {
        showError(err.message || 'Could not save career goals.');
        return false;
    } finally {
        setButtonLoading(false);
    }
}

function updateCompletionScreen(pct) {
    const textEl = document.getElementById('final-completion-pct-text');
    if (textEl) {
        textEl.textContent = `Profile foundation complete • ~${pct}%`;
    }
}

function selectStatusCard(status) {
    document.querySelectorAll('#current-status-grid .stage-card').forEach(c => {
        const match = c.getAttribute('data-status')?.toLowerCase() === status.toLowerCase();
        c.classList.toggle('selected', match);
        const radio = c.querySelector('.stage-radio');
        if (radio) radio.textContent = match ? '✓' : '';
    });
}

function selectExperienceLevelCard(level) {
    document.querySelectorAll('#experience-level-grid .stage-card').forEach(c => {
        const match = c.getAttribute('data-level')?.toLowerCase() === level.toLowerCase();
        c.classList.toggle('selected', match);
        const radio = c.querySelector('.stage-radio');
        if (radio) radio.textContent = match ? '✓' : '';
    });
    updateConditionalExperienceUI(level);
}

function updateConditionalExperienceUI(level) {
    const isWorking = !['Student', 'Fresher'].includes(level);
    const box = document.getElementById('conditional-work-experience-box');
    if (box) box.style.display = isWorking ? 'block' : 'none';
}

function showAvatarPreview(url) {
    const img = document.getElementById('avatar-preview-img');
    const text = document.getElementById('avatar-placeholder-letter');
    if (img && text) {
        img.src = url;
        img.style.display = 'block';
        text.style.display = 'none';
    }
}

// SKILLS UI
function addSkill(skillName) {
    if (!skillName) return;
    const clean = skillName.trim();
    if (clean.length === 0) return;

    for (const s of state.selectedSkills) {
        if (s.toLowerCase() === clean.toLowerCase()) {
            return;
        }
    }

    state.selectedSkills.add(clean);
    renderSelectedSkills();
}

function removeSkill(skillName) {
    state.selectedSkills.delete(skillName);
    renderSelectedSkills();
}

function renderSelectedSkills() {
    const container = document.getElementById('selected-skills-box');
    const countText = document.getElementById('skills-count-text');
    if (!container) return;

    if (state.selectedSkills.size === 0) {
        container.innerHTML = '<span style="color: var(--color-text-muted); font-size: 0.875rem;" id="no-skills-prompt">No skills selected yet. Choose from popular tags below or search above.</span>';
        if (countText) countText.textContent = '0 skills selected';
        return;
    }

    container.innerHTML = '';
    state.selectedSkills.forEach(skill => {
        const tag = document.createElement('span');
        tag.className = 'selected-skill-tag';
        tag.innerHTML = `${escapeHtml(skill)} <button type="button" class="tag-remove-btn" aria-label="Remove skill">&times;</button>`;
        tag.querySelector('.tag-remove-btn').addEventListener('click', (e) => {
            e.stopPropagation();
            removeSkill(skill);
        });
        container.appendChild(tag);
    });

    if (countText) {
        const count = state.selectedSkills.size;
        countText.textContent = `${count} skill${count === 1 ? '' : 's'} selected ${count < 3 ? '(3–8 recommended)' : ''}`;
    }
}

function renderSkillDropdown(skills) {
    const dropdown = document.getElementById('skill-autocomplete-dropdown');
    if (!dropdown) return;

    if (!skills || skills.length === 0) {
        dropdown.classList.remove('show');
        return;
    }

    dropdown.innerHTML = '';
    skills.forEach(item => {
        const div = document.createElement('div');
        div.className = 'autocomplete-item';
        div.innerHTML = `<span>${escapeHtml(item.name)}</span> <span style="font-size: 0.75rem; color: var(--color-text-muted);">${escapeHtml(item.category || '')}</span>`;
        div.addEventListener('click', () => {
            addSkill(item.name);
            document.getElementById('input-skill-search').value = '';
            closeSkillDropdown();
        });
        dropdown.appendChild(div);
    });

    dropdown.classList.add('show');
}

function closeSkillDropdown() {
    const dropdown = document.getElementById('skill-autocomplete-dropdown');
    if (dropdown) dropdown.classList.remove('show');
}

function renderDesiredJobTitles() {
    const container = document.getElementById('desired-titles-chips');
    if (!container) return;
    container.innerHTML = '';

    state.desiredJobTitles.forEach(title => {
        const tag = document.createElement('span');
        tag.className = 'selected-skill-tag';
        tag.innerHTML = `${escapeHtml(title)} <button type="button" class="tag-remove-btn" aria-label="Remove title">&times;</button>`;
        tag.querySelector('.tag-remove-btn').addEventListener('click', () => {
            state.desiredJobTitles.delete(title);
            renderDesiredJobTitles();
        });
        container.appendChild(tag);
    });
}

function syncWorkModesUI() {
    document.querySelectorAll('#work-mode-chips .selectable-chip').forEach(chip => {
        const mode = chip.getAttribute('data-mode');
        const selected = state.workModes.has(mode);
        chip.classList.toggle('selected', selected);
        chip.innerHTML = selected ? `&#10003; ${mode}` : mode;
    });
}

function syncLocationsUI() {
    document.querySelectorAll('#location-chips .selectable-chip').forEach(chip => {
        const loc = chip.getAttribute('data-location');
        const selected = state.preferredLocations.has(loc);
        chip.classList.toggle('selected', selected);
        chip.innerHTML = selected ? `&#10003; ${loc}` : loc;
    });
}

function addLocationChipToUI(loc) {
    const container = document.getElementById('location-chips');
    if (!container) return;

    const chip = document.createElement('span');
    chip.className = 'selectable-chip selected';
    chip.setAttribute('data-location', loc);
    chip.innerHTML = `&#10003; ${escapeHtml(loc)}`;
    chip.addEventListener('click', () => {
        if (state.preferredLocations.has(loc)) {
            if (state.preferredLocations.size > 1) {
                state.preferredLocations.delete(loc);
                chip.classList.remove('selected');
                chip.innerHTML = loc;
            } else {
                showError('At least one preferred location must be selected');
            }
        } else {
            state.preferredLocations.add(loc);
            chip.classList.add('selected');
            chip.innerHTML = `&#10003; ${loc}`;
        }
    });
    container.appendChild(chip);
}

function syncEmploymentTypesUI() {
    document.querySelectorAll('#employment-type-chips .selectable-chip').forEach(chip => {
        const emp = chip.getAttribute('data-emp');
        const selected = state.employmentTypes.has(emp);
        chip.classList.toggle('selected', selected);
        chip.innerHTML = selected ? `&#10003; ${emp}` : emp;
    });
}

function syncCareerGoalsUI() {
    document.querySelectorAll('#career-goals-grid .stage-card').forEach(card => {
        const goal = card.getAttribute('data-goal');
        const selected = state.careerGoals.has(goal);
        card.classList.toggle('selected', selected);
        const radio = card.querySelector('.stage-radio');
        if (radio) radio.textContent = selected ? '✓' : '';
    });
}

function toggleSalaryInputs(disabled) {
    const minInput = document.getElementById('input-salary-min');
    const maxInput = document.getElementById('input-salary-max');
    const currSelect = document.getElementById('select-salary-currency');
    const row = document.getElementById('salary-fields-row');

    if (minInput) minInput.disabled = disabled;
    if (maxInput) maxInput.disabled = disabled;
    if (currSelect) currSelect.disabled = disabled;
    if (row) row.style.opacity = disabled ? '0.4' : '1';
}

function showError(msg) {
    const banner = document.getElementById('onboarding-error-banner');
    const text = document.getElementById('onboarding-error-message');
    if (banner && text) {
        text.textContent = msg;
        banner.classList.add('show');
        window.scrollTo({ top: 0, behavior: 'smooth' };

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initOnboardingModule);
} else {
    initOnboardingModule();
}

    }
}

function hideError() {
    const banner = document.getElementById('onboarding-error-banner');
    if (banner) banner.classList.remove('show');
}

function setButtonLoading(loading) {
    state.isSaving = loading;
    const btn = document.getElementById('btn-onboarding-continue');
    if (btn) {
        btn.disabled = loading;
        if (loading) {
            btn.innerHTML = 'Saving...';
        } else {
            if (state.currentStep === 5) {
                btn.innerHTML = 'Complete Foundation <span class="arrow-icon">&#10003;</span>';
            } else {
                const nextTitle = STEP_TITLES[state.currentStep] || 'Next';
                btn.innerHTML = `Continue to ${nextTitle} <span class="arrow-icon">&rarr;</span>`;
            }
        }
    }
}

function showLoading(show) {
    const card = document.querySelector('.onboarding-card');
    if (card) card.style.opacity = show ? '0.6' : '1';
}

function escapeHtml(str) {
    if (!str) return '';
    return str.replace(/&/g, '&amp;')
              .replace(/</g, '&lt;')
              .replace(/>/g, '&gt;')
              .replace(/"/g, '&quot;')
              .replace(/'/g, '&#039;');
}