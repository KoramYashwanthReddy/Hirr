/* ==========================================================================
   Company Jobs Tab Module JS
   File: /app/user/view-company/tabs/jobs/jobs.js
   ========================================================================== */

export function renderJobsTab(company, jobs) {
    if (!company) return;

    const name = company.name || 'Google';
    const titleEl = document.getElementById('co-jobs-tab-title');
    const headerCount = document.getElementById('co-jobs-header-count');

    if (titleEl) titleEl.textContent = `Explore Opportunities at ${name}`;

    const activeJobs = jobs && jobs.length > 0 ? jobs : getFallbackJobs(name);
    if (headerCount) headerCount.textContent = `${activeJobs.length} Open Roles`;

    // Render Spotlight Job
    renderSpotlightJob(company, activeJobs[0]);

    // Setup interactive filter listeners
    initJobsTabListeners();
}

function renderSpotlightJob(company, job) {
    if (!job) return;
    const titleEl = document.getElementById('co-spotlight-job-title');
    const deptEl = document.getElementById('co-spotlight-dept');
    const descEl = document.getElementById('co-spotlight-desc');

    if (titleEl) titleEl.textContent = job.title || 'Senior Staff Software Engineer – Cloud Infrastructure';
    if (deptEl) deptEl.textContent = `${company.name || 'Google'} Cloud &bull; ${job.location || 'Bengaluru / Hyderabad (Hybrid)'}`;
    if (descEl) descEl.textContent = job.description || `Lead architectural design and high-availability zero-downtime microservices scaling across ${company.name || 'Google'}'s core enterprise infrastructure.`;
}

export function initJobsTabListeners() {
    const searchInput = document.getElementById('co-jobs-search-input');
    const locationSelect = document.getElementById('co-jobs-location-select');
    const deptSelect = document.getElementById('co-jobs-dept-select');
    const filterPills = document.getElementById('co-jobs-filter-pills');
    const jobItems = document.querySelectorAll('#co-jobs-full-list .co-job-card-item');

    let currentPillFilter = 'all';

    function filterJobs() {
        const query = (searchInput ? searchInput.value : '').toLowerCase().trim();
        const selectedLoc = (locationSelect ? locationSelect.value : '').toLowerCase();
        const selectedDept = (deptSelect ? deptSelect.value : '').toLowerCase();

        jobItems.forEach(item => {
            const title = (item.querySelector('.co-job-item-title')?.textContent || '').toLowerCase();
            const deptText = (item.querySelector('.co-job-item-dept')?.textContent || '').toLowerCase();
            const tagsText = Array.from(item.querySelectorAll('.co-job-pill')).map(p => p.textContent.toLowerCase()).join(' ');

            const itemDeptAttr = (item.getAttribute('data-dept') || '').toLowerCase();
            const itemLocAttr = (item.getAttribute('data-loc') || '').toLowerCase();

            const matchesQuery = !query || title.includes(query) || deptText.includes(query) || tagsText.includes(query);
            const matchesLoc = !selectedLoc || itemLocAttr.includes(selectedLoc) || deptText.includes(selectedLoc);
            const matchesDept = !selectedDept || itemDeptAttr.includes(selectedDept) || deptText.includes(selectedDept);

            let matchesPill = true;
            if (currentPillFilter !== 'all') {
                const pillLower = currentPillFilter.toLowerCase();
                matchesPill = itemDeptAttr.includes(pillLower) || itemLocAttr.includes(pillLower) || tagsText.includes(pillLower);
            }

            if (matchesQuery && matchesLoc && matchesDept && matchesPill) {
                item.style.display = 'flex';
            } else {
                item.style.display = 'none';
            }
        });
    }

    if (searchInput) searchInput.addEventListener('input', filterJobs);
    if (locationSelect) locationSelect.addEventListener('change', filterJobs);
    if (deptSelect) deptSelect.addEventListener('change', filterJobs);

    if (filterPills) {
        filterPills.addEventListener('click', (e) => {
            const pill = e.target.closest('.co-filter-pill');
            if (!pill) return;
            filterPills.querySelectorAll('.co-filter-pill').forEach(p => p.classList.remove('active'));
            pill.classList.add('active');
            currentPillFilter = pill.getAttribute('data-filter') || 'all';
            filterJobs();
        });
    }
}

function getFallbackJobs(companyName) {
    return [
        { title: 'Senior Staff Software Engineer – Distributed Cloud Infrastructure', location: 'Bengaluru / Hyderabad (Hybrid)' },
        { title: 'Lead DevOps & Site Reliability Architect (SRE)', location: 'Mountain View, CA / Remote' },
        { title: 'Principal AI Research & Vector Indexing Lead', location: 'London / San Francisco' }
    ];
}
