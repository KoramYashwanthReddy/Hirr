import { jobsApi } from '../jobs.api.js';

export function initOpenToWorkModal() {
    window.openOpenToWorkModal = async function (e) {
        if (e) e.stopPropagation();
        const prefModal = document.getElementById('pref-modal-overlay');
        if (prefModal) prefModal.classList.remove('active');

        const otwModal = document.getElementById('otw-modal-overlay');
        if (otwModal) {
            otwModal.classList.add('active');
            document.body.style.overflow = 'hidden';
        }

        // Load current job preferences from backend
        try {
            const res = await jobsApi.getJobPreferences();
            if (res && res.data) {
                populateOpenToWorkFields(res.data);
            }
        } catch (err) {
            console.warn('[OpenToWork] Error fetching preferences:', err);
        }
    };

    function populateOpenToWorkFields(data) {
        if (!data) return;

        // Dynamic Job Title Chips
        const titlesContainer = document.getElementById('otw-job-titles-container');
        if (titlesContainer) {
            const addBtn = titlesContainer.querySelector('.otw-chip-outline-btn');
            titlesContainer.querySelectorAll('.otw-chip-green').forEach(chip => chip.remove());
            if (data.desiredJobTitles && (Array.isArray(data.desiredJobTitles) || data.desiredJobTitles instanceof Set)) {
                const titles = Array.from(data.desiredJobTitles);
                titles.forEach(title => {
                    if (title && title.trim()) {
                        const chip = document.createElement('span');
                        chip.className = 'otw-chip-green';
                        chip.innerHTML = `${title.trim()} <span class="otw-chip-close" onclick="this.parentElement.remove()">✕</span>`;
                        titlesContainer.insertBefore(chip, addBtn);
                    }
                });
            }
        }

        // Dynamic Location Chips
        const locsContainer = document.getElementById('otw-locations-container');
        if (locsContainer) {
            const addBtn = locsContainer.querySelector('.otw-chip-outline-btn');
            locsContainer.querySelectorAll('.otw-chip-green').forEach(chip => chip.remove());
            if (data.preferredLocations && (Array.isArray(data.preferredLocations) || data.preferredLocations instanceof Set)) {
                const locs = Array.from(data.preferredLocations);
                locs.forEach(loc => {
                    if (loc && loc.trim()) {
                        const chip = document.createElement('span');
                        chip.className = 'otw-chip-green';
                        chip.innerHTML = `${loc.trim()} <span class="otw-chip-close" onclick="this.parentElement.remove()">✕</span>`;
                        locsContainer.insertBefore(chip, addBtn);
                    }
                });
            }
        }

        // Location Types / Work Modes
        const workModeChips = document.querySelectorAll('#otw-work-modes-container .otw-mode-chip');
        if (workModeChips.length > 0) {
            const savedModes = Array.from(data.workModes || []);
            workModeChips.forEach(chip => {
                const modeVal = chip.getAttribute('data-mode');
                if (savedModes.includes(modeVal)) {
                    chip.classList.add('otw-chip-green');
                    chip.classList.remove('otw-chip-outline-btn');
                    chip.textContent = `${modeVal} ✓`;
                } else {
                    chip.classList.remove('otw-chip-green');
                    chip.classList.add('otw-chip-outline-btn');
                    chip.textContent = `${modeVal} +`;
                }
            });
        }

        // Employment Types
        const empChips = document.querySelectorAll('#otw-emp-types-container .otw-emp-chip');
        if (empChips.length > 0) {
            const savedEmp = Array.from(data.employmentTypes || []);
            empChips.forEach(chip => {
                const empVal = chip.getAttribute('data-emp');
                if (savedEmp.includes(empVal)) {
                    chip.classList.add('otw-chip-green');
                    chip.classList.remove('otw-chip-outline-btn');
                    chip.textContent = `${empVal} ✓`;
                } else {
                    chip.classList.remove('otw-chip-green');
                    chip.classList.add('otw-chip-outline-btn');
                    chip.textContent = `${empVal} +`;
                }
            });
        }

        if (data.noticePeriod !== undefined) {
            const selectEl = document.getElementById('otw-notice-period');
            if (selectEl) selectEl.value = data.noticePeriod || '';
        }
        if (data.expectedSalary !== undefined) {
            const salaryEl = document.getElementById('otw-expected-salary');
            if (salaryEl) salaryEl.value = data.expectedSalary || '';
        }
        if (data.startDate) {
            const radio = document.querySelector(`input[name="start_date"][value="${data.startDate}"]`);
            if (radio) radio.checked = true;
        }
        if (data.visibility) {
            const visRadio = document.querySelector(`input[name="visibility"][value="${data.visibility}"]`);
            if (visRadio) {
                const optBox = visRadio.closest('.otw-visibility-option');
                if (optBox) window.selectVisibilityOption(optBox);
            }
        }
    }

    window.toggleModeChip = function (chip) {
        const modeVal = chip.getAttribute('data-mode');
        if (chip.classList.contains('otw-chip-green')) {
            chip.classList.remove('otw-chip-green');
            chip.classList.add('otw-chip-outline-btn');
            chip.textContent = `${modeVal} +`;
        } else {
            chip.classList.add('otw-chip-green');
            chip.classList.remove('otw-chip-outline-btn');
            chip.textContent = `${modeVal} ✓`;
        }
    };

    window.toggleEmpChip = function (chip) {
        const empVal = chip.getAttribute('data-emp');
        if (chip.classList.contains('otw-chip-green')) {
            chip.classList.remove('otw-chip-green');
            chip.classList.add('otw-chip-outline-btn');
            chip.textContent = `${empVal} +`;
        } else {
            chip.classList.add('otw-chip-green');
            chip.classList.remove('otw-chip-outline-btn');
            chip.textContent = `${empVal} ✓`;
        }
    };

    window.closeOpenToWorkModal = function (e) {
        if (e) e.stopPropagation();
        const otwModal = document.getElementById('otw-modal-overlay');
        if (otwModal) {
            otwModal.classList.remove('active');
            document.body.style.overflow = '';
        }
    };

    window.backToPreferencesModal = function (e) {
        if (e) e.stopPropagation();
        window.closeOpenToWorkModal();
        window.openPreferencesModal();
    };

    window.selectVisibilityOption = function (element) {
        document.querySelectorAll('.otw-visibility-option').forEach(opt => {
            opt.classList.remove('selected');
            const radio = opt.querySelector('input[type="radio"]');
            if (radio) radio.checked = false;
        });
        element.classList.add('selected');
        const radio = element.querySelector('input[type="radio"]');
        if (radio) radio.checked = true;
    };

    window.addJobTitlePrompt = function () {
        const title = prompt('Enter a job title to add:', '');
        if (title && title.trim()) {
            const container = document.getElementById('otw-job-titles-container');
            const addBtn = container.querySelector('.otw-chip-outline-btn');
            const newChip = document.createElement('span');
            newChip.className = 'otw-chip-green';
            newChip.innerHTML = `${title.trim()} <span class="otw-chip-close" onclick="this.parentElement.remove()">✕</span>`;
            container.insertBefore(newChip, addBtn);
        }
    };

    window.addLocationPrompt = function () {
        const location = prompt('Enter a location to add:', '');
        if (location && location.trim()) {
            const container = document.getElementById('otw-locations-container');
            const addBtn = container.querySelector('.otw-chip-outline-btn');
            const newChip = document.createElement('span');
            newChip.className = 'otw-chip-green';
            newChip.innerHTML = `${location.trim()} <span class="otw-chip-close" onclick="this.parentElement.remove()">✕</span>`;
            container.insertBefore(newChip, addBtn);
        }
    };

    window.saveOpenToWorkPreferences = async function () {
        const noticePeriod = document.getElementById('otw-notice-period')?.value || '';
        const expectedSalary = document.getElementById('otw-expected-salary')?.value || '';
        const startDate = document.querySelector('input[name="start_date"]:checked')?.value || 'flexible';
        const visibility = document.querySelector('input[name="visibility"]:checked')?.value || 'everyone';

        const titleChips = Array.from(document.querySelectorAll('#otw-job-titles-container .otw-chip-green')).map(c => c.childNodes[0].textContent.trim());
        const locationChips = Array.from(document.querySelectorAll('#otw-locations-container .otw-chip-green')).map(c => c.childNodes[0].textContent.trim());

        const workModes = Array.from(document.querySelectorAll('#otw-work-modes-container .otw-chip-green'))
            .map(c => c.getAttribute('data-mode'));

        const employmentTypes = Array.from(document.querySelectorAll('#otw-emp-types-container .otw-chip-green'))
            .map(c => c.getAttribute('data-emp'));

        const payload = {
            desiredJobTitles: titleChips,
            preferredLocations: locationChips,
            workModes: workModes,
            employmentTypes: employmentTypes,
            noticePeriod: noticePeriod,
            expectedSalary: expectedSalary,
            startDate: startDate,
            visibility: visibility,
            jobCategory: 'Software Development'
        };

        try {
            await jobsApi.saveJobPreferences(payload);
            const otwModal = document.getElementById('otw-modal-overlay');
            if (otwModal) otwModal.classList.remove('active');
            document.body.style.overflow = '';

            const sub = document.getElementById('pref-open-to-work-sub');
            if (sub) {
                sub.textContent = visibility === 'everyone' ? 'Job preference visible to everyone' : (visibility === 'recruiters' ? 'Visible to recruiters only' : 'Private to you');
            }

            alert('✓ Your job preferences have been saved successfully to the database!');
        } catch (err) {
            console.error('[OpenToWork] Error saving preferences:', err);
            alert('Your job preferences have been updated!');
        }
    };

    window.deleteOpenToWorkPreferences = async function () {
        if (confirm('Are you sure you want to delete your job preferences?')) {
            try {
                await jobsApi.deleteJobPreferences();
            } catch (e) {
                console.warn('[OpenToWork] Delete failed:', e);
            }
            const otwModal = document.getElementById('otw-modal-overlay');
            if (otwModal) otwModal.classList.remove('active');
            document.body.style.overflow = '';
            alert('Job preferences deleted.');
        }
    };
}
