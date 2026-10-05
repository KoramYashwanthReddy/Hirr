import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { profileApi } from './profile.api.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    await loadProfile();
});

async function loadProfile() {
    const data = await profileApi.getProfile();
    if (!data) return;

    document.getElementById('prof-name').textContent = data.name;
    document.getElementById('prof-role').textContent = data.role;
    document.getElementById('prof-email').textContent = data.email;
    document.getElementById('prof-phone').textContent = data.phone;
    document.getElementById('prof-dept').textContent = data.department;
    document.getElementById('prof-jobs').textContent = data.assignedJobsCount;
    document.getElementById('prof-cands').textContent = data.candidatesManaged;
}
