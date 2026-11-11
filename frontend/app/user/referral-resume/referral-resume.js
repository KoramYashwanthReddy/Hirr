// Referral Resume Intelligence Controller (Module 28)
document.addEventListener('DOMContentLoaded', () => {
    const urlParams = new URLSearchParams(window.location.search);
    const submissionId = urlParams.get('submissionId') || '1';

    const statusBadge = document.getElementById('rri-status-badge');
    const stageName = document.getElementById('rri-stage-name');
    const progressFill = document.getElementById('rri-progress-fill');
    const progressText = document.getElementById('rri-progress-text');
    const versionText = document.getElementById('rri-version-text');
    const candidateName = document.getElementById('rri-candidate-name');
    const candidateEmail = document.getElementById('rri-candidate-email');
    const candidatePhone = document.getElementById('rri-candidate-phone');
    const candidateLocation = document.getElementById('rri-candidate-location');
    const skillsContainer = document.getElementById('rri-skills-container');
    const skillsCount = document.getElementById('rri-skills-count');
    const scoreCircle = document.getElementById('rri-score-circle');
    const qualityVerdict = document.getElementById('rri-quality-verdict');
    const issuesCount = document.getElementById('rri-issues-count');
    const issuesList = document.getElementById('rri-issues-list');
    const btnReprocess = document.getElementById('rri-btn-reprocess');
    const btnRefresh = document.getElementById('rri-btn-refresh');
    const errorBanner = document.getElementById('rri-error-banner');

    function showError(msg) {
        if (!errorBanner) return;
        errorBanner.textContent = msg;
        errorBanner.style.display = 'block';
    }

    function clearError() {
        if (!errorBanner) return;
        errorBanner.style.display = 'none';
    }

    async function loadStatus() {
        clearError();
        try {
            const status = await ReferralResumeApi.getStatus(submissionId);
            if (!status) return;

            statusBadge.className = `rri-badge status-${(status.status || 'pending').toLowerCase()}`;
            statusBadge.textContent = status.status || 'PENDING';

            stageName.textContent = status.currentStage || 'PROCESSING';
            const progress = status.progressPercentage || (status.status === 'COMPLETED' ? 100 : 25);
            progressFill.style.width = `${progress}%`;
            progressText.textContent = `${progress}% Complete`;
            versionText.textContent = `Resume Version ${status.resumeVersion || 1}`;

            btnReprocess.disabled = !status.canRetry;
        } catch (err) {
            showError(`Failed to load status: ${err.message}`);
        }
    }

    async function loadProfile() {
        try {
            const profile = await ReferralResumeApi.getProfile(submissionId);
            if (!profile) return;

            candidateName.textContent = profile.fullName || 'Not Extracted';
            candidateEmail.textContent = profile.email || 'Not Extracted';
            candidatePhone.textContent = profile.phone || 'Not Extracted';
            candidateLocation.textContent = profile.location || 'Not Extracted';

            if (profile.qualityScore !== null && profile.qualityScore !== undefined) {
                const score = Math.round(profile.qualityScore);
                scoreCircle.textContent = score;
                qualityVerdict.textContent = score >= 80 ? 'Excellent' : (score >= 60 ? 'Satisfactory' : 'Needs Review');
            }

            const issues = profile.qualityIssues || [];
            issuesCount.textContent = `${issues.length} issue(s) detected`;
            issuesList.innerHTML = issues.map(i => `<div style="margin-bottom: 4px;">• ${i}</div>`).join('');
        } catch (err) {
            // Profile may still be extracting
            console.warn('Profile not yet ready:', err.message);
        }
    }

    async function loadSkills() {
        try {
            const skills = await ReferralResumeApi.getSkills(submissionId);
            if (!skills || skills.length === 0) {
                skillsContainer.innerHTML = '<span style="font-size: 13px; color: var(--rri-text-muted);">No canonical skills matched.</span>';
                skillsCount.textContent = '0 Skills';
                return;
            }

            skillsCount.textContent = `${skills.length} Skills`;
            skillsContainer.innerHTML = skills.map(skill => `
                <div class="rri-skill-pill">
                    <span>${skill.name}</span>
                    <span class="cat-tag">${skill.category || 'GENERAL'}</span>
                </div>
            `).join('');
        } catch (err) {
            console.warn('Skills not yet ready:', err.message);
        }
    }

    async function handleReprocess() {
        btnReprocess.disabled = true;
        btnReprocess.textContent = 'Scheduling...';
        try {
            await ReferralResumeApi.reprocess(submissionId, 'Manual recruiter retry');
            await loadStatus();
            await loadProfile();
            await loadSkills();
        } catch (err) {
            showError(`Reprocess failed: ${err.message}`);
        } finally {
            btnReprocess.textContent = 'Reprocess Resume';
        }
    }

    btnRefresh.addEventListener('click', () => {
        loadStatus();
        loadProfile();
        loadSkills();
    });

    btnReprocess.addEventListener('click', handleReprocess);

    // Initial load
    loadStatus();
    loadProfile();
    loadSkills();
});

