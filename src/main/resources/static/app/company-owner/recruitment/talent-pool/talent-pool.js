// ==================================================
// COMPANY OWNER RECRUITMENT - TALENT POOL JS
// Location: company-owner/recruitment/talent-pool/talent-pool.js
// ==================================================

import { talentPoolApi } from './talent-pool.api.js';

// ==================================================
// INITIALIZATION
// ==================================================
export async function initTalentPool() {
    setupEventListeners();
    await loadTalentPool();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initTalentPool);
} else {
    initTalentPool();
}

// ==================================================
// EVENT LISTENERS
// ==================================================
function setupEventListeners() {
    // Add to pool button
    const addBtn = document.getElementById('co-btn-add-talent');
    if (addBtn) {
        addBtn.addEventListener('click', () => {
            alert('Add to Talent Pool modal will be implemented in the detailed phase.');
        });
    }

    // Community filter pills
    const pills = document.querySelectorAll('.co-pool-pill');
    pills.forEach(pill => {
        pill.addEventListener('click', () => {
            pills.forEach(p => p.classList.remove('active'));
            pill.classList.add('active');
            filterTalent();
        });
    });

    // Search input
    const searchInput = document.getElementById('co-talent-search-input');
    if (searchInput) {
        searchInput.addEventListener('input', () => {
            filterTalent();
        });
    }
}

// ==================================================
// FILTERING & SEARCH
// ==================================================
function filterTalent() {
    const activePill = document.querySelector('.co-pool-pill.active');
    const pool = activePill ? activePill.getAttribute('data-pool') : 'all';
    const query = (document.getElementById('co-talent-search-input')?.value || '').toLowerCase();

    const rows = document.querySelectorAll('#co-talent-tbody tr');
    rows.forEach(row => {
        const text = row.innerText.toLowerCase();
        const matchesQuery = !query || text.includes(query);
        const matchesPool = pool === 'all' || text.includes(pool.toLowerCase());

        row.style.display = (matchesQuery && matchesPool) ? '' : 'none';
    });
}

// ==================================================
// UI RENDERING & DATA FETCH
// ==================================================
async function loadTalentPool() {
    try {
        const res = await talentPoolApi.getTalentPool();
        if (res && res.data && res.data.length > 0) {
            renderTalentRows(res.data);
        }
    } catch (e) {
        console.warn('Talent pool initialized with sample communities.');
    }
}

function renderTalentRows(talentList) {
    const tbody = document.getElementById('co-talent-tbody');
    if (!tbody || !talentList || talentList.length === 0) return;

    tbody.innerHTML = talentList.map(t => `
        <tr>
            <td>
                <div class="co-cand-meta">
                    <div class="co-cand-avatar">${(t.name || 'Candidate').substring(0, 2).toUpperCase()}</div>
                    <div>
                        <div class="co-cand-name">${t.name || 'Candidate'}</div>
                        <div class="co-cand-email">${t.email || 'email@example.com'}</div>
                    </div>
                </div>
            </td>
            <td>${t.skills || 'Engineering'}</td>
            <td><span class="co-pool-badge purple">${t.tag || 'Talent Pool'}</span></td>
            <td>${t.addedAt ? new Date(t.addedAt).toLocaleDateString('en-GB') : 'Recent'}</td>
            <td><span class="co-badge-status green">${t.status || 'Available'}</span></td>
            <td style="text-align: right;">
                <button class="co-btn-xs">Engage</button>
            </td>
        </tr>
    `).join('');
}
