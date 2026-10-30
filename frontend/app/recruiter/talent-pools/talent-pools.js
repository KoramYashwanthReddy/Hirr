/**
 * Recruiter Talent Pools & Candidate Rediscovery Workspace Controller
 * HirrApp Module 54
 */
(function() {
    'use strict';

    // State
    const urlParams = new URLSearchParams(window.location.search);
    const companyId = parseInt(urlParams.get('companyId') || '1', 10);

    let activePools = [];
    let savedCohorts = [];
    let currentRediscoveryResults = [];

    // DOM Elements
    const tabBtns = document.querySelectorAll('.tab-btn');
    const tabContents = document.querySelectorAll('.tab-content');
    const poolsGrid = document.getElementById('poolsGrid');
    const candidatesGrid = document.getElementById('candidatesGrid');
    const cohortsGrid = document.getElementById('cohortsGrid');

    // Modals
    const createPoolModal = document.getElementById('createPoolModal');
    const createCohortModal = document.getElementById('createCohortModal');
    const addToPoolModal = document.getElementById('addToPoolModal');
    const poolDetailModal = document.getElementById('poolDetailModal');

    // Init
    document.addEventListener('DOMContentLoaded', () => {
        setupTabs();
        setupModals();
        setupEventListeners();
        loadAllData();
    });

    function setupTabs() {
        tabBtns.forEach(btn => {
            btn.addEventListener('click', () => {
                const targetTab = btn.getAttribute('data-tab');
                tabBtns.forEach(b => {
                    b.classList.remove('active');
                    b.setAttribute('aria-selected', 'false');
                });
                tabContents.forEach(c => c.classList.remove('active'));

                btn.classList.add('active');
                btn.setAttribute('aria-selected', 'true');
                const content = document.getElementById(`tab-${targetTab}`);
                if (content) content.classList.add('active');

                if (targetTab === 'rediscovery' && currentRediscoveryResults.length === 0) {
                    performRediscovery();
                } else if (targetTab === 'cohorts' && savedCohorts.length === 0) {
                    loadCohorts();
                }
            });
        });
    }

    function setupModals() {
        document.getElementById('btnNewPool').addEventListener('click', () => {
            createPoolModal.style.display = 'flex';
        });

        document.getElementById('btnNewCohort').addEventListener('click', () => {
            populateCohortPoolSelect();
            createCohortModal.style.display = 'flex';
        });

        document.querySelectorAll('[data-close]').forEach(btn => {
            btn.addEventListener('click', () => {
                const modalId = btn.getAttribute('data-close');
                const m = document.getElementById(modalId);
                if (m) m.style.display = 'none';
            });
        });

        document.getElementById('newCohortType').addEventListener('change', (e) => {
            const group = document.getElementById('cohortPoolSelectionGroup');
            group.style.display = (e.target.value === 'STATIC') ? 'block' : 'none';
        });
    }

    function setupEventListeners() {
        // Pool creation form
        document.getElementById('createPoolForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            const name = document.getElementById('newPoolName').value.trim();
            const category = document.getElementById('newPoolCategory').value;
            const description = document.getElementById('newPoolDesc').value.trim();

            try {
                await window.TalentPoolsApi.createPool(companyId, { name, category, description });
                createPoolModal.style.display = 'none';
                document.getElementById('createPoolForm').reset();
                loadPools();
            } catch (err) {
                alert(`Failed to create talent pool: ${err.message}`);
            }
        });

        // Cohort creation form
        document.getElementById('createCohortForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            const cohortName = document.getElementById('newCohortName').value.trim();
            const cohortType = document.getElementById('newCohortType').value;
            const description = document.getElementById('cohortDesc').value.trim();
            let poolId = null;
            if (cohortType === 'STATIC') {
                poolId = parseInt(document.getElementById('cohortLinkedPool').value, 10);
            }

            try {
                await window.TalentPoolsApi.createCohort(companyId, {
                    cohortName,
                    cohortType,
                    description,
                    poolId,
                    criteria: { keywords: document.getElementById('rediscoverKeyword').value.trim() }
                });
                createCohortModal.style.display = 'none';
                document.getElementById('createCohortForm').reset();
                loadCohorts();
            } catch (err) {
                alert(`Failed to save cohort: ${err.message}`);
            }
        });

        // Add to pool form
        document.getElementById('addToPoolForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            const candidateUserId = parseInt(document.getElementById('addCandidateUserId').value, 10);
            const poolId = parseInt(document.getElementById('selectTargetPool').value, 10);
            const inclusionReason = document.getElementById('addCandidateReason').value.trim();
            const tagsRaw = document.getElementById('addCandidateTags').value.trim();
            const tags = tagsRaw ? tagsRaw.split(',').map(t => t.trim()).filter(Boolean) : [];

            try {
                await window.TalentPoolsApi.addMember(companyId, poolId, { candidateUserId, inclusionReason, tags });
                addToPoolModal.style.display = 'none';
                document.getElementById('addToPoolForm').reset();
                alert('Candidate added to talent pool!');
                loadPools();
            } catch (err) {
                alert(`Failed to add candidate: ${err.message}`);
            }
        });

        // Rediscovery search button
        document.getElementById('btnSearchRediscovery').addEventListener('click', () => {
            performRediscovery();
        });

        // Pool search and category filter
        document.getElementById('poolSearchInput').addEventListener('input', renderPools);
        document.getElementById('poolCategoryFilter').addEventListener('change', renderPools);
    }

    async function loadAllData() {
        await Promise.all([loadPools(), performRediscovery(), loadCohorts()]);
    }

    async function loadPools() {
        try {
            activePools = await window.TalentPoolsApi.getPools(companyId);
            renderPools();
            updateStats();
        } catch (err) {
            poolsGrid.innerHTML = `<p class="error-msg">Failed to load talent pools: ${err.message}</p>`;
        }
    }

    function renderPools() {
        const query = (document.getElementById('poolSearchInput').value || '').toLowerCase();
        const cat = document.getElementById('poolCategoryFilter').value;

        const filtered = activePools.filter(p => {
            const matchesQuery = p.name.toLowerCase().includes(query) || (p.description && p.description.toLowerCase().includes(query));
            const matchesCat = !cat || p.category === cat;
            return matchesQuery && matchesCat;
        });

        if (filtered.length === 0) {
            poolsGrid.innerHTML = `
                <div style="grid-column: 1 / -1; text-align: center; padding: 40px; color: var(--text-secondary);">
                    <i class="fa-solid fa-folder-open" style="font-size: 36px; margin-bottom: 12px; opacity: 0.5;"></i>
                    <p>No active talent pools match the criteria. Create one using the button above.</p>
                </div>`;
            return;
        }

        poolsGrid.innerHTML = filtered.map(pool => `
            <div class="pool-card">
                <div>
                    <div class="pool-card-header">
                        <span class="pool-category-badge">${escapeHtml(pool.category || 'GENERAL')}</span>
                        <span style="font-size: 12px; color: var(--text-muted);">${escapeHtml(pool.sharingScope)}</span>
                    </div>
                    <h3 class="pool-name">${escapeHtml(pool.name)}</h3>
                    <p class="pool-desc">${escapeHtml(pool.description || 'No description provided.')}</p>
                </div>
                <div>
                    <div class="pool-meta">
                        <span><i class="fa-solid fa-user-group"></i> ${pool.memberCount} candidates</span>
                        <button class="btn btn-outline btn-sm" onclick="window.viewPoolDetail(${pool.id})">
                            View Pool <i class="fa-solid fa-arrow-right"></i>
                        </button>
                    </div>
                </div>
            </div>
        `).join('');
    }

    async function performRediscovery() {
        const keywords = document.getElementById('rediscoverKeyword').value.trim();
        const location = document.getElementById('rediscoverLocation').value.trim();
        const skillsRaw = document.getElementById('rediscoverSkills').value.trim();
        const skills = skillsRaw ? skillsRaw.split(',').map(s => s.trim()).filter(Boolean) : null;
        const pastApplicationStatus = document.getElementById('rediscoverAppStatus').value;

        candidatesGrid.innerHTML = '<p style="grid-column: 1 / -1; text-align: center; color: var(--text-secondary); padding: 40px;">Rediscovering eligible candidates...</p>';

        try {
            currentRediscoveryResults = await window.TalentPoolsApi.rediscoverCandidates(companyId, {
                keywords,
                location,
                skills,
                pastApplicationStatus
            });
            renderRediscovery();
            updateStats();
        } catch (err) {
            candidatesGrid.innerHTML = `<p class="error-msg">Failed to rediscover candidates: ${err.message}</p>`;
        }
    }

    function renderRediscovery() {
        if (currentRediscoveryResults.length === 0) {
            candidatesGrid.innerHTML = `
                <div style="grid-column: 1 / -1; text-align: center; padding: 40px; color: var(--text-secondary);">
                    <i class="fa-solid fa-user-slash" style="font-size: 36px; margin-bottom: 12px; opacity: 0.5;"></i>
                    <p>No redisoverable candidates found matching your search criteria.</p>
                </div>`;
            return;
        }

        candidatesGrid.innerHTML = currentRediscoveryResults.map(c => `
            <div class="candidate-card">
                <div class="candidate-top">
                    <div>
                        <h4 class="candidate-name">${escapeHtml(c.fullName)}</h4>
                        <p class="candidate-headline">${escapeHtml(c.headline || 'Specialist')}</p>
                    </div>
                    <div>
                        ${c.pastApplicationsCount > 0 
                            ? `<span class="badge-applicant"><i class="fa-solid fa-clock-rotate-left"></i> Past Applicant (${c.pastApplicationsCount})</span>`
                            : `<span class="badge-signal"><i class="fa-solid fa-satellite-dish"></i> Open to Work</span>`
                        }
                    </div>
                </div>
                <div style="font-size: 12px; color: var(--text-secondary);">
                    <div><i class="fa-solid fa-location-dot"></i> ${escapeHtml(c.location || 'Not specified')}</div>
                    <div><i class="fa-solid fa-briefcase"></i> Experience: ${c.yearsOfExperience || 0} years (${escapeHtml(c.currentCompany || 'Independent')})</div>
                    ${c.lastAppliedJobTitle ? `<div><i class="fa-solid fa-file-signature"></i> Last applied: ${escapeHtml(c.lastAppliedJobTitle)} (${c.lastApplicationStatus})</div>` : ''}
                </div>
                <div class="candidate-tags">
                    ${(c.skills || []).slice(0, 4).map(s => `<span class="tag-pill">${escapeHtml(s)}</span>`).join('')}
                </div>
                <div style="display: flex; justify-content: space-between; align-items: center; margin-top: 8px; pt: 8px; border-top: 1px solid var(--border-color);">
                    <span style="font-size: 11px; color: var(--text-muted);">${c.contactMasked ? 'Contact info masked' : escapeHtml(c.email || '')}</span>
                    <button class="btn btn-primary btn-sm" onclick="window.openAddToPoolModal(${c.candidateUserId})">
                        <i class="fa-solid fa-plus"></i> Add to Pool
                    </button>
                </div>
            </div>
        `).join('');
    }

    async function loadCohorts() {
        try {
            savedCohorts = await window.TalentPoolsApi.getCohorts(companyId);
            renderCohorts();
            updateStats();
        } catch (err) {
            cohortsGrid.innerHTML = `<p class="error-msg">Failed to load cohorts: ${err.message}</p>`;
        }
    }

    function renderCohorts() {
        if (savedCohorts.length === 0) {
            cohortsGrid.innerHTML = `
                <div style="grid-column: 1 / -1; text-align: center; padding: 40px; color: var(--text-secondary);">
                    <i class="fa-solid fa-layer-group" style="font-size: 36px; margin-bottom: 12px; opacity: 0.5;"></i>
                    <p>No saved cohorts created yet. Save reusable search queries using "New Saved Cohort".</p>
                </div>`;
            return;
        }

        cohortsGrid.innerHTML = savedCohorts.map(cohort => `
            <div class="pool-card">
                <div>
                    <div class="pool-card-header">
                        <span class="pool-category-badge" style="background: #fdf2f8; color: #be185d;">${escapeHtml(cohort.cohortType)}</span>
                        <span style="font-size: 12px; color: var(--text-muted);">${escapeHtml(cohort.sharingScope)}</span>
                    </div>
                    <h3 class="pool-name">${escapeHtml(cohort.cohortName)}</h3>
                    <p class="pool-desc">${escapeHtml(cohort.description || 'No description provided.')}</p>
                </div>
                <div>
                    <div class="pool-meta">
                        <span>${cohort.poolName ? `Linked to: ${escapeHtml(cohort.poolName)}` : 'Dynamic Criteria'}</span>
                        <button class="btn btn-outline btn-sm" onclick="window.executeCohort(${cohort.id})">
                            <i class="fa-solid fa-play"></i> Run Cohort
                        </button>
                    </div>
                </div>
            </div>
        `).join('');
    }

    function updateStats() {
        document.getElementById('statPoolCount').textContent = activePools.length;
        const totalMembers = activePools.reduce((sum, p) => sum + (p.memberCount || 0), 0);
        document.getElementById('statMemberCount').textContent = totalMembers;
        document.getElementById('statCohortCount').textContent = savedCohorts.length;
        document.getElementById('statRediscoverable').textContent = currentRediscoveryResults.length;
    }

    function populateCohortPoolSelect() {
        const select = document.getElementById('cohortLinkedPool');
        select.innerHTML = activePools.map(p => `
            <option value="${p.id}">${escapeHtml(p.name)} (${p.memberCount} members)</option>
        `).join('');
    }

    // Global Handlers
    window.openAddToPoolModal = function(candidateUserId) {
        document.getElementById('addCandidateUserId').value = candidateUserId;
        const select = document.getElementById('selectTargetPool');
        select.innerHTML = activePools.map(p => `
            <option value="${p.id}">${escapeHtml(p.name)}</option>
        `).join('');
        addToPoolModal.style.display = 'flex';
    };

    window.viewPoolDetail = async function(poolId) {
        try {
            const detail = await window.TalentPoolsApi.getPoolDetail(companyId, poolId);
            document.getElementById('modalPoolTitle').textContent = `${detail.pool.name} (${detail.members.length} members)`;
            
            const membersHtml = (detail.members.length === 0) 
                ? '<p style="color: var(--text-secondary); text-align: center; padding: 20px;">No candidates in this pool yet.</p>'
                : detail.members.map(m => `
                    <div style="border-bottom: 1px solid var(--border-color); padding: 12px 0; display: flex; justify-content: space-between; align-items: center;">
                        <div>
                            <strong>${escapeHtml(m.candidateName)}</strong>
                            <div style="font-size: 12px; color: var(--text-secondary);">${escapeHtml(m.candidateHeadline || '')}</div>
                            <div style="font-size: 11px; color: var(--text-muted); margin-top: 4px;">
                                Added via ${escapeHtml(m.source)} | ${m.inclusionReason ? escapeHtml(m.inclusionReason) : 'No reason specified'}
                            </div>
                            <div style="display: flex; gap: 4px; margin-top: 6px;">
                                ${(m.tags || []).map(t => `<span class="tag-pill">${escapeHtml(t)}</span>`).join('')}
                            </div>
                        </div>
                        <div>
                            <button class="btn btn-outline btn-sm" style="color: var(--danger-text);" onclick="window.removeMemberFromPool(${poolId}, ${m.candidateUserId})">
                                <i class="fa-solid fa-trash"></i>
                            </button>
                        </div>
                    </div>
                `).join('');

            document.getElementById('poolDetailContent').innerHTML = `
                <div style="margin-bottom: 16px;">
                    <p style="font-size: 14px; color: var(--text-secondary);">${escapeHtml(detail.pool.description || '')}</p>
                </div>
                <h4 style="font-size: 14px; margin: 16px 0 8px 0;">Members</h4>
                ${membersHtml}
            `;
            poolDetailModal.style.display = 'flex';
        } catch (err) {
            alert(`Failed to load pool detail: ${err.message}`);
        }
    };

    window.removeMemberFromPool = async function(poolId, candidateUserId) {
        if (!confirm('Are you sure you want to remove this candidate from the talent pool?')) return;
        try {
            await window.TalentPoolsApi.removeMember(companyId, poolId, candidateUserId);
            window.viewPoolDetail(poolId);
            loadPools();
        } catch (err) {
            alert(`Failed to remove member: ${err.message}`);
        }
    };

    window.executeCohort = async function(cohortId) {
        try {
            const result = await window.TalentPoolsApi.executeCohort(companyId, cohortId);
            alert(`Cohort "${result.cohortName}" matched ${result.matchedCount} candidates!`);
            currentRediscoveryResults = result.candidates;
            document.querySelector('.tab-btn[data-tab="rediscovery"]').click();
            renderRediscovery();
        } catch (err) {
            alert(`Failed to execute cohort: ${err.message}`);
        }
    };

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }
})();

