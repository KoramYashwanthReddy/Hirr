// ==================================================
// COMPANY OWNER RECRUITMENT - CANDIDATES COMMAND JS
// Location: company-owner/recruitment/candidates/candidates.js
// ==================================================

import { candidatesApi } from './candidates.api.js';

let currentTabFilter = 'all';

// ==================================================
// INITIALIZATION
// ==================================================
export async function initCandidates() {
    setupEventListeners();
    setupCandMoreFiltersPopover();
    setupCandidateProfileView();
    await loadCandidates();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initCandidates);
} else {
    initCandidates();
}

// ==================================================
// CANDIDATE FULL PROFILE INLINE SECTION SYSTEM
// ==================================================
function setupCandidateProfileView() {
    const listView = document.getElementById('co-candidates-list-view');
    const profileView = document.getElementById('co-candidate-profile-view');
    const btnBack = document.getElementById('co-btn-back-candidates');

    const openProfileView = (candCard) => {
        if (!profileView || !listView) return;

        // Default active tab to Candidate Profile
        const profileTab = document.querySelector('.co-cp-tab-btn[data-tab="profile"]');
        const allTabs = document.querySelectorAll('.co-cp-tab-btn');
        const allPanes = document.querySelectorAll('.co-cp-tab-pane');

        allTabs.forEach(t => t.classList.remove('active'));
        if (profileTab) profileTab.classList.add('active');

        allPanes.forEach(p => {
            if (p.id === 'cp-pane-profile') {
                p.style.display = 'block';
                p.classList.add('active');
            } else {
                p.style.display = 'none';
                p.classList.remove('active');
            }
        });

        if (candCard) {
            const nameEl = candCard.querySelector('.co-cc-name');
            const headlineEl = candCard.querySelector('.co-cc-headline');
            const locEl = candCard.querySelector('.co-cc-location');

            const modalName = document.getElementById('co-cp-modal-name');
            const modalTitle = document.getElementById('co-cp-modal-title');
            const modalLoc = document.getElementById('co-cp-modal-location');
            const breadcrumbName = document.getElementById('co-cp-breadcrumb-name');

            let finalName = 'Alex John Mathew';
            if (nameEl) {
                const rawName = nameEl.textContent.trim();
                finalName = rawName === 'Alex Johnson' ? 'Alex John Mathew' : rawName;
            }

            if (modalName) modalName.textContent = finalName;
            if (breadcrumbName) breadcrumbName.textContent = finalName;

            if (headlineEl && modalTitle) {
                modalTitle.textContent = headlineEl.textContent.split('•')[0]?.trim() || headlineEl.textContent.trim();
            }
            if (locEl && modalLoc) {
                modalLoc.textContent = locEl.textContent.split('•')[0]?.trim() || locEl.textContent.trim();
            }
        }

        listView.style.display = 'none';
        profileView.style.display = 'block';
        window.scrollTo({ top: 0, behavior: 'smooth' });
    };

    const closeProfileView = () => {
        if (!profileView || !listView) return;
        profileView.style.display = 'none';
        listView.style.display = 'block';
        window.scrollTo({ top: 0, behavior: 'smooth' });
    };

    // Event Delegation for View Details button
    document.addEventListener('click', (e) => {
        const btnView = e.target.closest('.btn-view-details') || e.target.closest('.co-btn-cand-primary');
        if (btnView) {
            const card = e.target.closest('.co-cand-card');
            openProfileView(card);
        }
    });

    if (btnBack) {
        btnBack.addEventListener('click', closeProfileView);
    }

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && profileView && profileView.style.display !== 'none') {
            closeProfileView();
        }
    });

    // Sub-Nav Tabs inside candidate profile section
    const modalTabs = document.querySelectorAll('.co-cp-tab-btn');
    const tabPanes = document.querySelectorAll('.co-cp-tab-pane');

    modalTabs.forEach(tab => {
        tab.addEventListener('click', () => {
            const targetTab = tab.getAttribute('data-tab');
            modalTabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');

            tabPanes.forEach(pane => {
                if (pane.id === `cp-pane-${targetTab}`) {
                    pane.style.display = 'block';
                    pane.classList.add('active');
                } else {
                    pane.style.display = 'none';
                    pane.classList.remove('active');
                }
            });
        });
    });
}


// ==================================================
// EVENT LISTENERS & DROPDOWN ACTIONS
// ==================================================
function setupEventListeners() {
    const searchInput = document.getElementById('co-candidate-search');
    if (searchInput) {
        searchInput.addEventListener('input', () => {
            filterCandidates();
        });
    }

    const tabs = document.querySelectorAll('.co-cmd-tab');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
            currentTabFilter = tab.getAttribute('data-filter') || 'all';
            filterCandidates();
        });
    });

    const expFilter = document.getElementById('co-filter-exp');
    if (expFilter) expFilter.addEventListener('change', filterCandidates);

    const locFilter = document.getElementById('co-filter-loc');
    if (locFilter) locFilter.addEventListener('change', filterCandidates);

    const tierFilter = document.getElementById('co-filter-tier');
    if (tierFilter) tierFilter.addEventListener('change', filterCandidates);

    const skillFilter = document.getElementById('co-filter-skill');
    if (skillFilter) skillFilter.addEventListener('input', filterCandidates);

    setupDropdownListeners();
}

// More Filters Floating Popover for Candidate Directory
function setupCandMoreFiltersPopover() {
    const btnMoreFilters = document.getElementById('co-btn-cand-more-filters');
    const popover = document.getElementById('co-cand-more-filters-popover');
    const btnClose = document.getElementById('co-cand-mf-close');
    const btnApply = document.getElementById('co-cand-mf-apply');
    const btnReset = document.getElementById('co-cand-mf-reset');
    const countBadge = document.getElementById('co-filter-count');

    if (!btnMoreFilters || !popover) return;

    btnMoreFilters.addEventListener('click', (e) => {
        e.stopPropagation();
        popover.classList.toggle('open');
    });

    if (btnClose) {
        btnClose.addEventListener('click', () => popover.classList.remove('open'));
    }

    if (btnApply) {
        btnApply.addEventListener('click', () => {
            popover.classList.remove('open');
            updateFilterCount();
            filterCandidates();
        });
    }

    if (btnReset) {
        btnReset.addEventListener('click', () => {
            const exp = document.getElementById('co-filter-exp');
            const loc = document.getElementById('co-filter-loc');
            const tier = document.getElementById('co-filter-tier');
            const skill = document.getElementById('co-filter-skill');
            if (exp) exp.value = '';
            if (loc) loc.value = '';
            if (tier) tier.value = '';
            if (skill) skill.value = '';
            updateFilterCount();
            filterCandidates();
        });
    }

    function updateFilterCount() {
        if (!countBadge) return;
        let count = 0;
        const exp = document.getElementById('co-filter-exp')?.value;
        const loc = document.getElementById('co-filter-loc')?.value;
        const tier = document.getElementById('co-filter-tier')?.value;
        const skill = document.getElementById('co-filter-skill')?.value;

        if (exp) count++;
        if (loc) count++;
        if (tier) count++;
        if (skill) count++;

        if (count > 0) {
            countBadge.textContent = count;
            countBadge.classList.remove('hidden');
        } else {
            countBadge.classList.add('hidden');
        }
    }

    document.addEventListener('click', (e) => {
        if (!e.target.closest('.co-more-filters-wrap')) {
            popover.classList.remove('open');
        }
    });
}

// Dropdown Menu & Card Action Delegation
function setupDropdownListeners() {
    document.addEventListener('click', (e) => {
        const menuBtn = e.target.closest('.co-cc-menu-btn');
        const dropdownItem = e.target.closest('.co-cc-dropdown-item');
        const btnConnect = e.target.closest('.btn-connect');
        const btnMessage = e.target.closest('.btn-message');

        // Handle + Connect action button
        if (btnConnect) {
            e.stopPropagation();
            const card = btnConnect.closest('.co-cand-card');
            const candName = card ? (card.querySelector('.co-cc-name')?.innerText || 'Candidate') : 'Candidate';
            showToast(`Connection request sent to ${candName}!`, 'success');
            return;
        }

        // Handle Message action button
        if (btnMessage) {
            e.stopPropagation();
            const card = btnMessage.closest('.co-cand-card');
            const candName = card ? (card.querySelector('.co-cc-name')?.innerText || 'Candidate') : 'Candidate';
            showToast(`Direct message window opened for ${candName}`, 'info');
            return;
        }

        // Toggle dropdown menu on 3-dots click
        if (menuBtn) {
            e.stopPropagation();
            const wrapper = menuBtn.closest('.co-cc-menu-wrapper');
            const dropdown = wrapper ? wrapper.querySelector('.co-cc-dropdown-menu') : null;

            // Close all other open dropdown menus first
            document.querySelectorAll('.co-cc-dropdown-menu.show').forEach(menu => {
                if (menu !== dropdown) {
                    menu.classList.remove('show');
                    const otherBtn = menu.closest('.co-cc-menu-wrapper')?.querySelector('.co-cc-menu-btn');
                    if (otherBtn) otherBtn.classList.remove('active');
                }
            });

            if (dropdown) {
                const isOpen = dropdown.classList.contains('show');
                if (isOpen) {
                    dropdown.classList.remove('show');
                    menuBtn.classList.remove('active');
                } else {
                    dropdown.classList.add('show');
                    menuBtn.classList.add('active');
                }
            }
            return;
        }

        // Handle dropdown item action click
        if (dropdownItem) {
            e.stopPropagation();
            const card = dropdownItem.closest('.co-cand-card');
            const candName = card ? (card.querySelector('.co-cc-name')?.innerText || 'Candidate') : 'Candidate';
            
            // Close active dropdown menu
            const dropdownMenu = dropdownItem.closest('.co-cc-dropdown-menu');
            if (dropdownMenu) {
                dropdownMenu.classList.remove('show');
                const btn = dropdownMenu.closest('.co-cc-menu-wrapper')?.querySelector('.co-cc-menu-btn');
                if (btn) btn.classList.remove('active');
            }

            if (dropdownItem.classList.contains('action-save')) {
                showToast(`Saved ${candName} to enterprise talent pool`, 'success');
            } else if (dropdownItem.classList.contains('action-export')) {
                showToast(`Exporting verified candidate profile PDF for ${candName}...`, 'info');
            } else if (dropdownItem.classList.contains('action-inmail')) {
                showToast(`InMail compose window opened for ${candName}`, 'info');
            } else if (dropdownItem.classList.contains('action-invite')) {
                showToast(`Job invitation modal opened for ${candName}`, 'info');
            } else if (dropdownItem.classList.contains('action-pipeline')) {
                showToast(`Synced ${candName} to recruitment pipeline`, 'success');
            } else if (dropdownItem.classList.contains('action-archive')) {
                if (confirm(`Are you sure you want to archive candidate ${candName}?`)) {
                    if (card) {
                        card.style.opacity = '0.45';
                        card.style.pointerEvents = 'none';
                    }
                    showToast(`${candName} archived from directory.`, 'warning');
                }
            }
            return;
        }

        // Clicked outside — close all open dropdown menus
        document.querySelectorAll('.co-cc-dropdown-menu.show').forEach(menu => {
            menu.classList.remove('show');
            const btn = menu.closest('.co-cc-menu-wrapper')?.querySelector('.co-cc-menu-btn');
            if (btn) btn.classList.remove('active');
        });
    });
}

function showToast(message, type = 'info') {
    let container = document.querySelector('.co-toast-container');
    if (!container) {
        container = document.createElement('div');
        container.className = 'co-toast-container';
        document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    toast.className = `co-toast ${type}`;
    let iconSvg = '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>';
    if (type === 'success') {
        iconSvg = '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>';
    } else if (type === 'warning') {
        iconSvg = '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>';
    }

    toast.innerHTML = `${iconSvg}<span>${message}</span>`;
    container.appendChild(toast);

    setTimeout(() => {
        toast.style.animation = 'coToastOut 0.2s cubic-bezier(0.16, 1, 0.3, 1) forwards';
        setTimeout(() => toast.remove(), 200);
    }, 3200);
}

// ==================================================
// FILTERING & SEARCH
// ==================================================
function filterCandidates() {
    const query = (document.getElementById('co-candidate-search')?.value || '').toLowerCase();
    const loc = (document.getElementById('co-filter-loc')?.value || '').toLowerCase();

    const cards = document.querySelectorAll('.co-cand-card');
    cards.forEach(card => {
        const text = card.innerText.toLowerCase();
        let matchesQuery = !query || text.includes(query);
        let matchesLoc = !loc || text.includes(loc);
        let matchesTab = true;

        if (currentTabFilter === 'opentowork' && !text.includes('open to work')) {
            matchesTab = false;
        } else if (currentTabFilter === '1st' && !text.includes('1st')) {
            matchesTab = false;
        } else if (currentTabFilter === '2nd' && !text.includes('2nd')) {
            matchesTab = false;
        }

        card.style.display = (matchesQuery && matchesLoc && matchesTab) ? 'flex' : 'none';
    });
}

// ==================================================
// UI RENDERING & DATA FETCH
// ==================================================
async function loadCandidates() {
    try {
        const res = await candidatesApi.getCandidates();
        if (res && res.data && res.data.length > 0) {
            console.log('Candidates directory loaded from API:', res.data);
        }
    } catch (e) {
        console.warn('Candidates loaded with Stitch standard talent directory.');
    }
}
