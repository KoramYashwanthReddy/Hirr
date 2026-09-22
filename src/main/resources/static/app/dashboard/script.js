import { storage } from '/js/core/storage.js';
import { dashboardApi, onboardingApi, authApi } from './api.js';
import '/js/core/logout-guard.js';

// Auth Guard & BFCache Defense
function verifyDashboardAuth() {
    const token = storage.getToken();
    if (!token) {
        try { storage.clearAuth(); } catch(e) {}
        // window.location.replace('/auth/login/');
        window.location.replace('/auth/login/');
        return false;
    }
    return true;
}

if (!verifyDashboardAuth()) {
    throw new Error("Unauthenticated: redirecting to login");
}

window.addEventListener('pageshow', (event) => {
    if (event.persisted || !storage.getToken()) {
        verifyDashboardAuth();
    }
});

async function initDashboardModule() {
    if (!verifyDashboardAuth()) return;
    checkOnboardingGuard();
    initUserMetaData();
    initDarkMode();
    initDropdowns();
    initUpgradePlanModal();
    initSettingsModal();
    initModals();
    initBookmarks();
    initKeyboardShortcuts();
    initSectionRouter();
    initApplicationsTableFilters();
    initExportModal();
    initTableFiltersModal();
    initTableSorting();
    initTableRowActions();
    initConfirmDeleteModal();
    initApplicationDetailsView();
    initApplicationSubNavTabs();
    initEditApplicationModal();
    initUploadDocumentModal();
    initAddNoteModal();
    initScheduleInterviewModal();
    initTopStatusPillDropdown();
    initAddTimelineEventModal();
    initAddLinkModal();
    initAddReminderModal();
    initManageTagsModal();
    initNextStepModal();
    initAnalyticsTab();
    initViewAnalysisModal();
    initShareAndMoreDropdowns();
    initQuickActionsAndButtons();
    initPipelineKanban();
    initInterviewsSection();
    initCalendarSection();
    initSavedJobsSection();
    initAnalyticsSection();
    initProfileSection();
    initProfileCompletionWidget();
    initHelpSection();
    fetchDashboardData();
});

// Guard: Redirect normal users to onboarding if not yet completed
async function checkOnboardingGuard() {
    if (!verifyDashboardAuth()) return;
    const user = storage.getUser();
    if (!user || user.role === 'USER') {
        try {
            const res = await onboardingApi.getStatus();
            if (res && res.data && res.data.status !== 'COMPLETED') {
                window.location.replace('onboarding.html');
            }
        } catch (e) {
            // Keep safe in offline/dev
        }
    }
}

// Profile Completion Widget initialization
async function initProfileCompletionWidget() {
    try {
        const res = await onboardingApi.getProfileCompletion();
        if (res && res.data) {
            renderProfileCompletionWidget(res.data);
        }
    } catch (e) {
        // Fallback gracefully
    }
}

function renderProfileCompletionWidget(data) {
    const pctLabel = document.getElementById('profile-completion-pct-label');
    const progressBar = document.getElementById('profile-completion-progress-bar');
    const missingContainer = document.getElementById('profile-missing-items-container');

    const pct = data.totalPercentage != null ? data.totalPercentage : 52;
    if (pctLabel) pctLabel.textContent = `${pct}%`;
    if (progressBar) progressBar.style.width = `${pct}%`;

    if (missingContainer && data.missingSections && data.missingSections.length > 0) {
        missingContainer.innerHTML = '<span style="font-size: 0.75rem; font-weight: 700; color: #64748B; text-transform: uppercase; letter-spacing: 0.05em;">Missing:</span>';
        data.missingSections.forEach(sec => {
            const badge = document.createElement('a');
            badge.href = '#profile';
            badge.className = 'missing-section-badge btn-profile-subtab-link';
            badge.setAttribute('data-tab', sec.tab || 'overview');
            badge.style.cssText = 'font-size: 0.78125rem; padding: 4px 10px; border-radius: 9999px; background: #F1F5F9; color: #2563EB; font-weight: 600; text-decoration: none; border: 1px solid #E2E8F0; display: inline-flex; align-items: center; gap: 4px;';
            badge.textContent = `+ ${sec.title}`;
            badge.addEventListener('click', (e) => {
                e.preventDefault();
                window.location.hash = '#profile';
                const tabBtn = document.querySelector(`#profile-sub-tabs .profile-tab-btn[data-tab="${sec.tab}"]`);
                if (tabBtn) tabBtn.click();
            });
            missingContainer.appendChild(badge);
        });
    }
}

// 1. Initialize User Information & Dynamic Greeting
function initUserMetaData() {
    const user = storage.getUser() || {
        username: 'koramyashwanthr',
        email: 'user@careertrack.io',
        role: 'USER'
    };

    const displayName = user.username || user.name || 'koramyashwanthr';
    const role = user.role || 'USER';
    const initial = displayName.charAt(0).toUpperCase();

    const hour = new Date().getHours();
    let greetingPrefix = 'Good morning';
    if (hour >= 12 && hour < 17) {
        greetingPrefix = 'Good afternoon';
    } else if (hour >= 17) {
        greetingPrefix = 'Good evening';
    }

    const greetingElement = document.querySelector('.greeting-title');
    if (greetingElement && greetingElement.innerHTML.includes('👋')) {
        greetingElement.innerHTML = `${greetingPrefix}, <span id="dynamic-user-name">${displayName}</span>! 👋`;
    }

    const userDisplayName = document.getElementById('user-display-name');
    if (userDisplayName) userDisplayName.textContent = displayName;

    const userDisplayRole = document.getElementById('user-display-role');
    if (userDisplayRole) userDisplayRole.textContent = role;

    const userAvatarInitial = document.getElementById('user-avatar-initial');
    if (userAvatarInitial) userAvatarInitial.textContent = initial;

    const dropdownUserFullname = document.getElementById('dropdown-user-fullname');
    if (dropdownUserFullname) dropdownUserFullname.textContent = displayName;

    const dropdownUserEmail = document.getElementById('dropdown-user-email');
    if (dropdownUserEmail) dropdownUserEmail.textContent = user.email || `${displayName}@careertrack.io`;

    const saNavItem = document.getElementById('nav-item-super-admin');
    if (saNavItem && role === 'SUPER_ADMIN') {
        saNavItem.style.display = 'block';
    }
}

// 2. Dark Mode Toggle & Persistence
function initDarkMode() {
    const darkModeCheckbox = document.getElementById('dark-mode-checkbox');
    const isDarkModeSaved = localStorage.getItem('hyrr_dark_mode') === 'true';

    if (isDarkModeSaved) {
        document.body.classList.add('dark-mode');
        if (darkModeCheckbox) darkModeCheckbox.checked = true;
    }

    if (darkModeCheckbox) {
        darkModeCheckbox.addEventListener('change', (e) => {
            const isChecked = e.target.checked;
            document.body.classList.toggle('dark-mode', isChecked);
            localStorage.setItem('hyrr_dark_mode', isChecked);
        });
    }
}

// 3. Dropdowns (Notifications, User Profile, Sign Out)
function initDropdowns() {
    const btnNotifications = document.getElementById('btn-notifications');
    const notificationDropdown = document.getElementById('notification-dropdown');
    const btnUserProfile = document.getElementById('btn-user-profile');
    const profileDropdown = document.getElementById('profile-dropdown');
    const btnLogout = document.getElementById('btn-logout');
    const btnMarkAllRead = document.getElementById('btn-mark-all-read');
    const notifBadge = document.getElementById('notification-badge-count');

    if (btnNotifications && notificationDropdown) {
        btnNotifications.addEventListener('click', (e) => {
            e.stopPropagation();
            closeAllDropdowns();
            notificationDropdown.classList.toggle('show');
        });
    }

    if (btnUserProfile && profileDropdown) {
        btnUserProfile.addEventListener('click', (e) => {
            e.stopPropagation();
            closeAllDropdowns();
            profileDropdown.classList.toggle('show');
        });
    }

    document.addEventListener('click', () => {
        closeAllDropdowns();
    });

    if (btnMarkAllRead) {
        btnMarkAllRead.addEventListener('click', async () => {
            document.querySelectorAll('.notification-item.unread').forEach(item => {
                item.classList.remove('unread');
            });
            if (notifBadge) {
                notifBadge.style.display = 'none';
            }
            showToast('All notifications marked as read');
        });
    }

    if (btnLogout) {
        btnLogout.addEventListener('click', async () => {
            try {
                if (typeof authApi !== 'undefined' && typeof authApi.logout === 'function') {
                    await authApi.logout();
                } else {
                    storage.clearAuth();
                    window.location.replace('/auth/login/');
                }
            } catch (e) {
                storage.clearAuth();
                window.location.replace('/auth/login/');
            }
        });
    }

    // Upgrade Plan modal trigger
    const btnUpgradePlan = document.getElementById('btn-upgrade-plan');
    if (btnUpgradePlan) {
        btnUpgradePlan.addEventListener('click', (e) => {
            e.stopPropagation();
            closeAllDropdowns();
            const backdrop = document.getElementById('modal-upgrade-plan-backdrop');
            if (backdrop) {
                backdrop.classList.add('show');
                document.body.style.overflow = 'hidden';
            }
        });
    }
}

function closeAllDropdowns() {
    document.querySelectorAll('.dropdown-menu').forEach(menu => {
        menu.classList.remove('show');
        if (menu.style.display === 'block') menu.style.display = 'none';
    });
}

// Upgrade Plan Modal open/close handlers
function initUpgradePlanModal() {
    const backdrop = document.getElementById('modal-upgrade-plan-backdrop');
    const btnClose = document.getElementById('btn-close-upgrade-plan');
    const btnConfirm = document.getElementById('btn-confirm-upgrade');

    function closeUpgradeModal() {
        if (backdrop) {
            backdrop.classList.remove('show');
            document.body.style.overflow = '';
        }
    }

    if (btnClose) {
        btnClose.addEventListener('click', closeUpgradeModal);
    }

    if (backdrop) {
        backdrop.addEventListener('click', (e) => {
            if (e.target === backdrop) closeUpgradeModal();
        });
    }

    if (btnConfirm) {
        btnConfirm.addEventListener('click', () => {
            if (btnConfirm) {
                btnConfirm.textContent = '✅ Processing…';
                btnConfirm.disabled = true;
            }
            setTimeout(() => {
                closeUpgradeModal();
                if (btnConfirm) {
                    btnConfirm.textContent = 'Upgrade to Pro →';
                    btnConfirm.disabled = false;
                }
            }, 1400);
        });
    }

    // ESC key closes modal
    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && backdrop && backdrop.classList.contains('show')) {
            closeUpgradeModal();
        }
    });
}

// Settings Modal popup open/close & tab management
function initSettingsModal() {
    const backdrop = document.getElementById('modal-settings-backdrop');
    const btnClose = document.getElementById('btn-close-settings');
    const btnCancel = document.getElementById('btn-settings-cancel');
    const btnSave = document.getElementById('btn-settings-save');
    const btnUpgradeInSettings = document.getElementById('btn-settings-upgrade');
    const navItems = document.querySelectorAll('.settings-nav-item');
    const panels = document.querySelectorAll('.settings-panel');

    function openSettings(panelId = 'general') {
        closeAllDropdowns();
        if (backdrop) {
            backdrop.classList.add('show');
            document.body.style.overflow = 'hidden';
            if (panelId) switchPanel(panelId);
        }
    }

    function closeSettings() {
        if (backdrop) {
            backdrop.classList.remove('show');
            document.body.style.overflow = '';
        }
    }

    function switchPanel(panelId) {
        navItems.forEach(item => {
            item.classList.toggle('active', item.getAttribute('data-panel') === panelId);
        });
        panels.forEach(panel => {
            panel.classList.toggle('active', panel.id === `panel-${panelId}`);
        });
    }

    // Attach click listeners to all Settings links (href="#settings")
    document.querySelectorAll('a[href="#settings"]').forEach(link => {
        link.addEventListener('click', (e) => {
            e.preventDefault();
            e.stopPropagation();
            openSettings('general');
        });
    });

    // Nav tab switching
    navItems.forEach(btn => {
        btn.addEventListener('click', () => {
            const panelId = btn.getAttribute('data-panel');
            switchPanel(panelId);
        });
    });

    if (btnClose) btnClose.addEventListener('click', closeSettings);
    if (btnCancel) btnCancel.addEventListener('click', closeSettings);

    if (backdrop) {
        backdrop.addEventListener('click', (e) => {
            if (e.target === backdrop) closeSettings();
        });
    }

    if (btnSave) {
        btnSave.addEventListener('click', () => {
            const origHtml = btnSave.innerHTML;
            btnSave.innerHTML = '✓ Saved!';
            btnSave.disabled = true;
            setTimeout(() => {
                closeSettings();
                btnSave.innerHTML = origHtml;
                btnSave.disabled = false;
            }, 800);
        });
    }

    if (btnUpgradeInSettings) {
        btnUpgradeInSettings.addEventListener('click', () => {
            closeSettings();
            const upgradeBackdrop = document.getElementById('modal-upgrade-plan-backdrop');
            if (upgradeBackdrop) {
                upgradeBackdrop.classList.add('show');
                document.body.style.overflow = 'hidden';
            }
        });
    }

    // ESC key closes settings modal
    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && backdrop && backdrop.classList.contains('show')) {
            closeSettings();
        }
    });
}

// 4. Section Router
function initSectionRouter() {
    const handleHashChange = () => {
        const hash = window.location.hash || '#overview';

        // 1. Remove active class & inline display from all view sections
        document.querySelectorAll('.view-section').forEach(sec => {
            sec.classList.remove('active');
            sec.style.display = '';
        });

        // 2. Dynamic sidebar nav item active state sync
        document.querySelectorAll('.sidebar-nav .nav-item').forEach(item => {
            item.classList.remove('active');
            const link = item.querySelector('a');
            if (link) {
                const href = link.getAttribute('href');
                if (href === hash || 
                   (hash.startsWith('#interview') && href === '#interviews') || 
                   (hash.startsWith('#application') && href === '#applications') ||
                   ((hash === '#saved-jobs' || hash === '#saved') && (href === '#saved-jobs' || href === '#saved'))) {
                    item.classList.add('active');
                }
            }
        });

        // 3. Activate corresponding section based on hash
        const sectionOverview = document.getElementById('section-overview');
        const sectionApplications = document.getElementById('section-applications');
        const sectionPipeline = document.getElementById('section-pipeline');
        const sectionInterviews = document.getElementById('section-interviews');
        const sectionCalendar = document.getElementById('section-calendar');
        const sectionSavedJobs = document.getElementById('section-saved-jobs');
        const sectionAnalytics = document.getElementById('section-analytics');
        const sectionProfile = document.getElementById('section-profile');
        const sectionHelp = document.getElementById('section-help');
        const sectionAppDetails = document.getElementById('section-app-details');
        const sectionInterviewDetails = document.getElementById('section-interview-details');

        if (hash === '#interview-details' || hash.startsWith('#interview/')) {
            sectionInterviewDetails?.classList.add('active');
            document.title = 'Interview Details — Hyrr';
            window.scrollTo(0, 0);
        } else if (hash === '#app-details' || hash.startsWith('#application/')) {
            sectionAppDetails?.classList.add('active');
            document.title = 'Application Details — Hyrr';
            window.scrollTo(0, 0);
        } else if (hash === '#applications') {
            sectionApplications?.classList.add('active');
            document.title = 'My Applications — Hyrr';
        } else if (hash === '#pipeline') {
            sectionPipeline?.classList.add('active');
            document.title = 'Pipeline (Kanban) — Hyrr';
            window.scrollTo(0, 0);
        } else if (hash === '#interviews') {
            sectionInterviews?.classList.add('active');
            document.title = 'My Interviews — Hyrr';
            window.scrollTo(0, 0);
        } else if (hash === '#calendar') {
            sectionCalendar?.classList.add('active');
            document.title = 'Calendar — Hyrr';
            window.scrollTo(0, 0);
        } else if (hash === '#saved-jobs' || hash === '#saved') {
            if (sectionSavedJobs) {
                sectionSavedJobs.classList.add('active');
                sectionSavedJobs.style.display = 'block';
            }
            document.title = 'Saved Jobs ✩ — Hyrr';
            window.scrollTo(0, 0);
        } else if (hash === '#analytics') {
            if (sectionAnalytics) {
                sectionAnalytics.classList.add('active');
                sectionAnalytics.style.display = 'block';
            }
            document.title = 'Analytics — Hyrr Job Search Dashboard';
            window.scrollTo(0, 0);
            renderAnalyticsCharts();
        } else if (hash === '#profile') {
            if (sectionProfile) {
                sectionProfile.classList.add('active');
                sectionProfile.style.display = 'block';
            }
            document.title = 'My Profile — Hyrr Job Search Dashboard';
            window.scrollTo(0, 0);
        } else if (hash === '#help' || hash === '#help-support' || hash === '#support') {
            if (sectionHelp) {
                sectionHelp.classList.add('active');
                sectionHelp.style.display = 'block';
            }
            document.title = 'Help & Support — Hyrr Job Search Dashboard';
            window.scrollTo(0, 0);
        } else {
            sectionOverview?.classList.add('active');
            document.title = 'Overview — Hyrr Job Search Dashboard';
        }
    };

    window.addEventListener('hashchange', handleHashChange);
    handleHashChange();

    // Fallback click listener for sidebar nav links
    document.querySelectorAll('.sidebar-nav a').forEach(link => {
        link.addEventListener('click', (e) => {
            const href = link.getAttribute('href');
            if (href && href.startsWith('#')) {
                if (window.location.hash === href) {
                    handleHashChange();
                }
            }
        });
    });
}

// 5. Applications Table Tab Filters & Search
function initApplicationsTableFilters() {
    const filterTabs = document.querySelectorAll('.app-tab-btn');
    const tableRows = document.querySelectorAll('#apps-table-body tr');
    const searchInput = document.getElementById('app-table-filter-input');
    const paginationInfo = document.getElementById('pagination-info-text');

    let activeFilter = 'all';

    const filterRows = () => {
        const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
        let visibleCount = 0;

        tableRows.forEach(row => {
            const status = row.getAttribute('data-status');
            const rowText = row.textContent.toLowerCase();

            const matchesFilter = (activeFilter === 'all') || (status === activeFilter);
            const matchesQuery = !query || rowText.includes(query);

            if (matchesFilter && matchesQuery) {
                row.style.display = '';
                visibleCount++;
            } else {
                row.style.display = 'none';
            }
        });

        if (paginationInfo) {
            paginationInfo.textContent = `Showing 1 to ${visibleCount} of 24 applications`;
        }
    };

    filterTabs.forEach(tab => {
        tab.addEventListener('click', () => {
            filterTabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
            activeFilter = tab.getAttribute('data-filter');
            filterRows();
        });
    });

    if (searchInput) {
        searchInput.addEventListener('input', filterRows);
    }
}

// 5a. Export Applications Pop-Up Hover Modal
function initExportModal() {
    const modalExport = document.getElementById('modal-export-apps');
    const btnOpenExport = document.getElementById('btn-export-apps');
    const btnCloseExport = document.getElementById('btn-close-export-modal');
    const btnCancelExport = document.getElementById('btn-cancel-export-modal');
    const formExport = document.getElementById('form-export-apps');

    const openExportModal = () => modalExport?.classList.add('show');
    const closeExportModal = () => modalExport?.classList.remove('show');

    if (btnOpenExport) {
        btnOpenExport.addEventListener('click', (e) => {
            e.preventDefault();
            openExportModal();
        });
    }

    btnCloseExport?.addEventListener('click', closeExportModal);
    btnCancelExport?.addEventListener('click', closeExportModal);

    modalExport?.addEventListener('click', (e) => {
        if (e.target === modalExport) closeExportModal();
    });

    // Format radio cards visual toggle
    const radioCards = document.querySelectorAll('#form-export-apps .radio-option-card');
    radioCards.forEach(card => {
        card.addEventListener('click', () => {
            radioCards.forEach(c => {
                c.classList.remove('active');
                c.style.border = '1px solid #E2E8F0';
                c.style.background = '#FFFFFF';
            });
            card.classList.add('active');
            card.style.border = '1px solid #2563EB';
            card.style.background = '#EFF6FF';
            const radio = card.querySelector('input[type="radio"]');
            if (radio) radio.checked = true;
        });
    });

    formExport?.addEventListener('submit', (e) => {
        e.preventDefault();
        const selectedRadio = document.querySelector('input[name="exportFormat"]:checked');
        const format = selectedRadio ? selectedRadio.value : 'CSV';
        closeExportModal();
        showToast(`Exporting applications data as ${format}... 📄`);
    });
}

// 5b. Table Filters Pop-Up Hover Modal
function initTableFiltersModal() {
    const modalFilters = document.getElementById('modal-table-filters');
    const btnOpenFilters = document.getElementById('btn-open-table-filters');
    const btnCloseFilters = document.getElementById('btn-close-filters-modal');
    const btnCancelFilters = document.getElementById('btn-cancel-filters-modal');
    const btnResetFilters = document.getElementById('btn-reset-filters');
    const formFilters = document.getElementById('form-table-filters');

    const openFiltersModal = () => modalFilters?.classList.add('show');
    const closeFiltersModal = () => modalFilters?.classList.remove('show');

    if (btnOpenFilters) {
        btnOpenFilters.addEventListener('click', (e) => {
            e.preventDefault();
            openFiltersModal();
        });
    }

    btnCloseFilters?.addEventListener('click', closeFiltersModal);
    btnCancelFilters?.addEventListener('click', closeFiltersModal);

    modalFilters?.addEventListener('click', (e) => {
        if (e.target === modalFilters) closeFiltersModal();
    });

    btnResetFilters?.addEventListener('click', () => {
        document.querySelectorAll('.chk-filter-status').forEach(chk => chk.checked = true);
        const locSelect = document.getElementById('filter-location-select');
        const empSelect = document.getElementById('filter-emp-type-select');
        if (locSelect) locSelect.value = 'all';
        if (empSelect) empSelect.value = 'all';
    });

    formFilters?.addEventListener('submit', (e) => {
        e.preventDefault();
        const checkedStatuses = Array.from(document.querySelectorAll('.chk-filter-status:checked')).map(chk => chk.value);
        const selectedLocation = document.getElementById('filter-location-select')?.value || 'all';
        const selectedEmpType = document.getElementById('filter-emp-type-select')?.value || 'all';

        const tableRows = document.querySelectorAll('#apps-table-body tr');
        let visibleCount = 0;

        tableRows.forEach(row => {
            const status = row.getAttribute('data-status');
            const rowText = row.textContent;

            const matchesStatus = checkedStatuses.includes(status);
            const matchesLocation = selectedLocation === 'all' || rowText.toLowerCase().includes(selectedLocation.toLowerCase());
            const matchesEmpType = selectedEmpType === 'all' || rowText.toLowerCase().includes(selectedEmpType.toLowerCase());

            if (matchesStatus && matchesLocation && matchesEmpType) {
                row.style.display = '';
                visibleCount++;
            } else {
                row.style.display = 'none';
            }
        });

        const paginationInfo = document.getElementById('pagination-info-text');
        if (paginationInfo) {
            paginationInfo.textContent = `Showing 1 to ${visibleCount} of 24 applications`;
        }

        closeFiltersModal();
        showToast('Table filters applied successfully! 🎯');
    });
}

// 5c. Table Sorting Dropdown Handler
function initTableSorting() {
    const btnSort = document.getElementById('btn-table-sort');
    const sortDropdown = document.getElementById('sort-dropdown-menu');

    if (btnSort && sortDropdown) {
        btnSort.addEventListener('click', (e) => {
            e.stopPropagation();
            closeAllDropdowns();
            sortDropdown.classList.toggle('show');
        });

        document.querySelectorAll('.sort-opt-btn').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                const sortKey = btn.getAttribute('data-sort');
                sortApplicationsTable(sortKey);
                sortDropdown.classList.remove('show');
            });
        });
    }
}

function sortApplicationsTable(sortKey) {
    const tableBody = document.getElementById('apps-table-body');
    if (!tableBody) return;

    const rows = Array.from(tableBody.querySelectorAll('tr'));
    
    rows.sort((a, b) => {
        const companyA = a.querySelector('.company-cell-name')?.textContent.trim() || '';
        const companyB = b.querySelector('.company-cell-name')?.textContent.trim() || '';
        
        const roleA = a.querySelector('.job-role-name')?.textContent.trim() || '';
        const roleB = b.querySelector('.job-role-name')?.textContent.trim() || '';

        const statusA = a.getAttribute('data-status') || '';
        const statusB = b.getAttribute('data-status') || '';

        const dateA = a.querySelectorAll('.date-cell')[0]?.textContent.trim() || '';
        const dateB = b.querySelectorAll('.date-cell')[0]?.textContent.trim() || '';

        if (sortKey === 'company-asc') {
            return companyA.localeCompare(companyB);
        } else if (sortKey === 'role-asc') {
            return roleA.localeCompare(roleB);
        } else if (sortKey === 'status') {
            const priorityMap = { 'Offer': 1, 'Interview': 2, 'Under Review': 3, 'No Response': 4, 'Rejected': 5 };
            return (priorityMap[statusA] || 99) - (priorityMap[statusB] || 99);
        } else if (sortKey === 'date-asc') {
            return new Date(dateA) - new Date(dateB);
        } else { // date-desc (default)
            return new Date(dateB) - new Date(dateA);
        }
    });

    rows.forEach(row => tableBody.appendChild(row));

    let label = 'Date Applied (Newest First)';
    if (sortKey === 'company-asc') label = 'Company Name (A-Z)';
    else if (sortKey === 'role-asc') label = 'Job Title (A-Z)';
    else if (sortKey === 'status') label = 'Status Priority';
    else if (sortKey === 'date-asc') label = 'Date Applied (Oldest First)';

    showToast(`Sorted by ${label} 📶`);
}

let pendingDeleteContext = null;

function initConfirmDeleteModal() {
    const modalDelete = document.getElementById('modal-confirm-delete');
    const btnCloseDelete = document.getElementById('btn-close-delete-modal');
    const btnCancelDelete = document.getElementById('btn-cancel-delete-modal');
    const btnConfirmSubmit = document.getElementById('btn-confirm-delete-submit');

    const closeDeleteModal = () => {
        modalDelete?.classList.remove('show');
        pendingDeleteContext = null;
    };

    btnCloseDelete?.addEventListener('click', closeDeleteModal);
    btnCancelDelete?.addEventListener('click', closeDeleteModal);

    modalDelete?.addEventListener('click', (e) => {
        if (e.target === modalDelete) closeDeleteModal();
    });

    btnConfirmSubmit?.addEventListener('click', () => {
        if (!pendingDeleteContext) return;

        const { row, companyName, isFromHero } = pendingDeleteContext;

        if (row) {
            row.style.transition = 'all 0.3s ease';
            row.style.opacity = '0';
            row.style.transform = 'scale(0.95)';
            setTimeout(() => {
                row.remove();
                // Update visible count text
                const visibleCount = document.querySelectorAll('#apps-table-body tr').length;
                const paginationInfo = document.getElementById('pagination-info-text');
                if (paginationInfo) {
                    paginationInfo.textContent = `Showing 1 to ${visibleCount} of 24 applications`;
                }
            }, 300);
        }

        if (isFromHero) {
            if (activeApplicationRow) activeApplicationRow.remove();
            window.location.hash = '#applications';
        }

        showToast(`Application for ${companyName || 'job'} deleted 🗑️`);
        closeDeleteModal();
    });
}

function openConfirmDeleteHoverModal(companyName, roleName, row = null, isFromHero = false) {
    pendingDeleteContext = { companyName, roleName, row, isFromHero };

    const targetCompanyElem = document.getElementById('delete-target-company');
    const targetRoleElem = document.getElementById('delete-target-role');

    if (targetCompanyElem) targetCompanyElem.textContent = companyName || 'Company';
    if (targetRoleElem) targetRoleElem.textContent = roleName || 'Position';

    const modalDelete = document.getElementById('modal-confirm-delete');
    modalDelete?.classList.add('show');
}

// 5d. Table Row Three-Dots Actions Menu
function initTableRowActions() {
    document.addEventListener('click', (e) => {
        // Toggle row dropdown menu
        const btnMore = e.target.closest('.btn-row-more-trigger');
        if (btnMore) {
            e.stopPropagation();
            const parentCell = btnMore.closest('.table-action-btns');
            const dropdown = parentCell?.querySelector('.row-actions-dropdown');
            const isShown = dropdown?.classList.contains('show');
            closeAllDropdowns();
            if (!isShown) dropdown?.classList.add('show');
            return;
        }

        // View details row option
        const btnViewDetails = e.target.closest('.btn-row-view-details');
        if (btnViewDetails) {
            e.preventDefault();
            e.stopPropagation();
            const row = btnViewDetails.closest('tr');
            if (row) {
                activeApplicationRow = row;
                populateAppDetailsFromRow(row);
                window.location.hash = '#app-details';
            }
            closeAllDropdowns();
            return;
        }

        // Edit application row option
        const btnEditApp = e.target.closest('.btn-row-edit-app');
        if (btnEditApp) {
            e.preventDefault();
            const row = btnEditApp.closest('tr');
            if (row) populateAppDetailsFromRow(row);
            document.getElementById('modal-edit-app')?.classList.add('show');
            closeAllDropdowns();
            return;
        }

        // Schedule interview row option
        const btnSchedule = e.target.closest('.btn-row-schedule-interview');
        if (btnSchedule) {
            e.preventDefault();
            const row = btnSchedule.closest('tr');
            if (row) {
                const companyName = row.querySelector('.company-cell-name')?.textContent.trim();
                const titleInput = document.getElementById('interview-title-input');
                if (companyName && titleInput) titleInput.value = 'Technical Interview';
            }
            document.getElementById('modal-schedule-interview')?.classList.add('show');
            closeAllDropdowns();
            return;
        }

        // Archive application row option
        const btnArchive = e.target.closest('.btn-row-archive');
        if (btnArchive) {
            e.preventDefault();
            const row = btnArchive.closest('tr');
            const companyName = row?.querySelector('.company-cell-name')?.textContent.trim() || 'Google';
            const statusPill = row?.querySelector('.status-pill');

            if (row?.getAttribute('data-archived') === 'true') {
                row.removeAttribute('data-archived');
                row.classList.remove('archived-row');
                row.style.opacity = '';
                if (statusPill) {
                    const origStatus = row.getAttribute('data-status') || 'Under Review';
                    statusPill.textContent = origStatus;
                    statusPill.className = `status-pill ${origStatus.toLowerCase().replace(' ', '-')}`;
                }
                showToast(`Application for ${companyName} unarchived 📦`);
            } else {
                row?.setAttribute('data-archived', 'true');
                row?.classList.add('archived-row');
                row.style.opacity = '';
                if (statusPill) {
                    statusPill.textContent = 'Archived';
                    statusPill.className = 'status-pill no-response';
                }
                showToast(`Application for ${companyName} archived 📦`);
            }

            closeAllDropdowns();
            return;
        }

        // Delete application row option (Triggers Pop Up Hover Modal)
        const btnDelete = e.target.closest('.btn-row-delete');
        if (btnDelete) {
            e.preventDefault();
            const row = btnDelete.closest('tr');
            const companyName = row?.querySelector('.company-cell-name')?.textContent.trim() || 'Google';
            const roleName = row?.querySelector('.job-role-name')?.textContent.trim() || 'Software Engineer';
            
            openConfirmDeleteHoverModal(companyName, roleName, row, false);
            closeAllDropdowns();
            return;
        }
    });
}

// 6. Application Details Sub-Nav Tabs (Overview, Timeline, Documents, Interviews, Notes, Reminders, Links, Next Step, Analytics, Activity)
function initApplicationSubNavTabs() {
    const tabButtons = document.querySelectorAll('#app-details-tabs .details-tab-btn');
    const tabPanes = document.querySelectorAll('#details-tab-contents .details-pane');

    const switchTab = (tabName) => {
        tabButtons.forEach(btn => {
            if (btn.getAttribute('data-tab') === tabName) {
                btn.classList.add('active');
            } else {
                btn.classList.remove('active');
            }
        });

        tabPanes.forEach(pane => {
            if (pane.id === `tab-pane-${tabName}`) {
                pane.classList.add('active');
            } else {
                pane.classList.remove('active');
            }
        });
    };

    window.switchAppDetailsSubTab = switchTab;

    tabButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            const targetTab = btn.getAttribute('data-tab');
            switchTab(targetTab);
        });
    });

    // Handle cross-link triggers
    document.addEventListener('click', (e) => {
        const trigger = e.target.closest('.btn-pane-tab-trigger');
        if (trigger) {
            e.preventDefault();
            const targetTab = trigger.getAttribute('data-tab-target');
            if (targetTab) switchTab(targetTab);
        }
    });
}

// 7. Dynamic Data Extraction & Details View
let activeApplicationRow = null;

function initApplicationDetailsView() {
    document.addEventListener('click', (e) => {
        // 1. Eye Button Click (.btn-view-app-details)
        const btnView = e.target.closest('.btn-view-app-details');
        if (btnView) {
            e.preventDefault();
            e.stopPropagation();
            const row = btnView.closest('tr');
            if (row) {
                activeApplicationRow = row;
                populateAppDetailsFromRow(row);
                window.location.hash = '#app-details';
            }
            return;
        }

        // 2. View Details Dropdown Button Click (.btn-row-view-details)
        const btnViewDetails = e.target.closest('.btn-row-view-details');
        if (btnViewDetails) {
            e.preventDefault();
            e.stopPropagation();
            const row = btnViewDetails.closest('tr');
            if (row) {
                activeApplicationRow = row;
                populateAppDetailsFromRow(row);
                window.location.hash = '#app-details';
            }
            closeAllDropdowns();
            return;
        }

        // 3. Table Row Click in #apps-table-body (excluding action buttons & dropdowns)
        const appRow = e.target.closest('#apps-table-body tr');
        if (appRow && !e.target.closest('.table-action-btns') && !e.target.closest('button') && !e.target.closest('a') && !e.target.closest('input')) {
            activeApplicationRow = appRow;
            populateAppDetailsFromRow(appRow);
            window.location.hash = '#app-details';
        }
    });
}

function populateAppDetailsFromRow(row) {
    const companyName = row.querySelector('.company-cell-name')?.textContent.trim() || 'Google';
    const roleName = row.querySelector('.job-role-name')?.textContent.trim() || 'Software Engineer';
    const locationMeta = row.querySelector('.job-meta-sub')?.textContent.trim() || 'Bangalore, India • Full-time';
    const statusPill = row.querySelector('.status-pill')?.textContent.trim() || 'Interview';
    const appliedDate = row.querySelectorAll('.date-cell')[0]?.textContent.trim() || 'May 28, 2025';

    const locationOnly = locationMeta.split('•')[0]?.trim() || 'Bangalore, India';
    const empTypeOnly = locationMeta.split('•')[1]?.trim() || 'Full-time';

    // Hero Banner updates
    document.getElementById('detail-job-title').textContent = roleName;
    document.getElementById('detail-company-name').textContent = companyName;
    document.getElementById('detail-location').textContent = locationOnly;
    document.getElementById('detail-emp-type').textContent = empTypeOnly;
    document.getElementById('detail-applied-date').textContent = appliedDate;

    const heroStatusPill = document.getElementById('detail-status-pill');
    if (heroStatusPill) {
        heroStatusPill.textContent = `${statusPill} ▾`;
        heroStatusPill.className = `status-pill lg ${statusPill.toLowerCase().replace(' ', '-')}`;
    }

    // Hero Logo
    const heroLogo = document.querySelector('.hero-logo-box');
    if (heroLogo) {
        heroLogo.textContent = companyName.charAt(0).toUpperCase();
        if (companyName.toLowerCase().includes('google')) heroLogo.className = 'hero-logo-box google-logo';
        else if (companyName.toLowerCase().includes('microsoft')) heroLogo.className = 'hero-logo-box microsoft-logo';
        else if (companyName.toLowerCase().includes('amazon')) heroLogo.className = 'hero-logo-box amazon-logo';
        else if (companyName.toLowerCase().includes('deloitte')) heroLogo.className = 'hero-logo-box deloitte-logo';
        else heroLogo.className = 'hero-logo-box infosys-logo';
    }

    // Spec card updates
    document.getElementById('spec-company').textContent = companyName;
    document.getElementById('spec-role').textContent = roleName;
    document.getElementById('spec-location').textContent = locationOnly;
    document.getElementById('spec-emp-type').textContent = empTypeOnly;
    document.getElementById('spec-applied-date').textContent = appliedDate;
    
    const specStatus = document.getElementById('spec-status');
    if (specStatus) {
        specStatus.textContent = statusPill;
        specStatus.className = `status-pill ${statusPill.toLowerCase().replace(' ', '-')}`;
    }

    // Prefill Edit Modal Inputs
    document.getElementById('edit-app-company').value = companyName;
    document.getElementById('edit-app-role').value = roleName;
    document.getElementById('edit-app-location').value = locationOnly;
    document.getElementById('edit-app-emp-type').value = empTypeOnly;
    document.getElementById('edit-app-status').value = statusPill;
    document.getElementById('edit-app-applied-date').value = appliedDate;
}

// 8. Top Status Pill Interactive Dropdown
function initTopStatusPillDropdown() {
    const statusPillBtn = document.getElementById('detail-status-pill');
    const statusDropdown = document.getElementById('status-change-dropdown');

    if (statusPillBtn && statusDropdown) {
        statusPillBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            closeAllDropdowns();
            statusDropdown.classList.toggle('show');
        });

        document.querySelectorAll('.status-opt-btn').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                const newStatus = btn.getAttribute('data-status-val');
                if (newStatus) {
                    updateApplicationStatus(newStatus);
                }
                statusDropdown.classList.remove('show');
            });
        });
    }
}

function updateApplicationStatus(newStatus) {
    const heroStatusPill = document.getElementById('detail-status-pill');
    const specStatusPill = document.getElementById('spec-status');

    const statusClass = newStatus.toLowerCase().replace(' ', '-');

    if (heroStatusPill) {
        heroStatusPill.textContent = `${newStatus} ▾`;
        heroStatusPill.className = `status-pill lg ${statusClass}`;
    }

    if (specStatusPill) {
        specStatusPill.textContent = newStatus;
        specStatusPill.className = `status-pill ${statusClass}`;
    }

    if (activeApplicationRow) {
        const tableStatus = activeApplicationRow.querySelector('.status-pill');
        if (tableStatus) {
            tableStatus.textContent = newStatus;
            tableStatus.className = `status-pill ${statusClass}`;
        }
        activeApplicationRow.setAttribute('data-status', newStatus);
    }

    // Add to Status History
    const historyContainer = document.getElementById('status-history-container');
    if (historyContainer) {
        const item = document.createElement('div');
        item.className = 'status-hist-item';
        let dotColor = 'blue';
        if (newStatus === 'Offer') dotColor = 'green';
        else if (newStatus === 'Under Review' || newStatus === 'Interview') dotColor = 'orange';

        item.innerHTML = `
            <span class="status-dot ${dotColor}"></span>
            <div class="hist-details">
                <strong>${newStatus}</strong>
                <span>Just now</span>
            </div>
        `;
        historyContainer.insertBefore(item, historyContainer.firstChild);
    }

    // Add event entry to Timeline
    const timelineList = document.getElementById('timeline-events-full-list');
    if (timelineList) {
        const row = document.createElement('div');
        row.className = 'timeline-event-row';
        row.innerHTML = `
            <div class="timeline-node purple-bg">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#8B5CF6" stroke-width="2"><polyline points="20 6 9 17 4 12"/></svg>
            </div>
            <div class="timeline-event-content">
                <div class="event-title-row">
                    <strong>Status Updated to ${newStatus}</strong>
                    <span class="event-meta-time">Just now &bull; by You</span>
                </div>
                <p class="event-desc">Application status changed to ${newStatus}.</p>
            </div>
        `;
        timelineList.insertBefore(row, timelineList.firstChild);
    }

    showToast(`Status updated to ${newStatus}! 🎯`);
}

// 9. Add Timeline Event Modal Handlers
function initAddTimelineEventModal() {
    const modalTimeline = document.getElementById('modal-add-timeline-event');
    const btnCloseTimeline = document.getElementById('btn-close-timeline-modal');
    const btnCancelTimeline = document.getElementById('btn-cancel-timeline-modal');
    const formTimeline = document.getElementById('form-add-timeline-event');

    const openTimelineModal = () => modalTimeline?.classList.add('show');
    const closeTimelineModal = () => {
        modalTimeline?.classList.remove('show');
        formTimeline?.reset();
    };

    document.querySelectorAll('.btn-add-update-trigger').forEach(btn => {
        btn.addEventListener('click', openTimelineModal);
    });

    btnCloseTimeline?.addEventListener('click', closeTimelineModal);
    btnCancelTimeline?.addEventListener('click', closeTimelineModal);

    modalTimeline?.addEventListener('click', (e) => {
        if (e.target === modalTimeline) closeTimelineModal();
    });

    formTimeline?.addEventListener('submit', (e) => {
        e.preventDefault();
        const title = document.getElementById('timeline-event-title-input').value.trim();
        const category = document.getElementById('timeline-event-category').value;
        const author = document.getElementById('timeline-event-author').value.trim() || 'You';
        const description = document.getElementById('timeline-event-desc-textarea').value.trim();

        if (!title || !description) return;

        addTimelineEventToUI(title, category, author, description);
        closeTimelineModal();
        showToast(`Timeline update "${title}" added! 📌`);
    });
}

function addTimelineEventToUI(title, category, author, description) {
    const timelineList = document.getElementById('timeline-events-full-list');
    if (!timelineList) return;

    const row = document.createElement('div');
    row.className = 'timeline-event-row';

    let bgClass = 'purple-bg';
    if (category === 'green') bgClass = 'green-bg';
    else if (category === 'blue') bgClass = 'blue-bg';
    else if (category === 'orange') bgClass = 'orange-light-bg';

    row.innerHTML = `
        <div class="timeline-node ${bgClass}">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
        </div>
        <div class="timeline-event-content">
            <div class="event-title-row">
                <strong>${title}</strong>
                <span class="event-meta-time">Just now &bull; by ${author}</span>
            </div>
            <p class="event-desc">${description}</p>
        </div>
    `;

    timelineList.insertBefore(row, timelineList.firstChild);
}

// 10. Add Link Modal Handlers
function initAddLinkModal() {
    const modalLink = document.getElementById('modal-add-link');
    const btnCloseLink = document.getElementById('btn-close-link-modal');
    const btnCancelLink = document.getElementById('btn-cancel-link-modal');
    const formLink = document.getElementById('form-add-link');

    const openLinkModal = () => modalLink?.classList.add('show');
    const closeLinkModal = () => {
        modalLink?.classList.remove('show');
        formLink?.reset();
    };

    document.querySelectorAll('.btn-add-link-trigger').forEach(btn => {
        btn.addEventListener('click', openLinkModal);
    });

    btnCloseLink?.addEventListener('click', closeLinkModal);
    btnCancelLink?.addEventListener('click', closeLinkModal);

    modalLink?.addEventListener('click', (e) => {
        if (e.target === modalLink) closeLinkModal();
    });

    formLink?.addEventListener('submit', (e) => {
        e.preventDefault();
        const title = document.getElementById('link-title-input').value.trim();
        const category = document.getElementById('link-category-select').value;
        const source = document.getElementById('link-source-input').value.trim() || 'Recruiter';
        const url = document.getElementById('link-url-input').value.trim();

        if (!title || !url) return;

        addLinkToUI(title, category, source, url);
        closeLinkModal();
        showToast(`Link "${title}" added successfully! 🔗`);
    });

    document.addEventListener('click', (e) => {
        const btnCopyLink = e.target.closest('.btn-copy-card-link');
        if (btnCopyLink) {
            const urlToCopy = btnCopyLink.getAttribute('data-url');
            if (urlToCopy) {
                navigator.clipboard.writeText(urlToCopy);
                showToast('Link copied to clipboard! 📋');
            }
        }
    });
}

function addLinkToUI(title, category, source, url) {
    const linksGrid = document.getElementById('links-grid-container');
    if (!linksGrid) return;

    let tagClass = 'tag-purple';
    if (category === 'Job Post') tagClass = 'tag-blue';
    else if (category === 'Assessment') tagClass = 'tag-orange';
    else if (category === 'Recruiter Link') tagClass = 'tag-green';

    const card = document.createElement('div');
    card.className = 'doc-card-box';
    card.innerHTML = `
        <div class="doc-file-type-icon blue-txt">
            <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71"/><path d="M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71"/></svg>
        </div>
        <div class="doc-box-meta">
            <div class="doc-title-row">
                <h4>${title}</h4>
                <span class="doc-category-tag ${tagClass}">${category}</span>
            </div>
            <p class="doc-file-subinfo">Shared by ${source} &bull; Added Just now</p>
        </div>
        <div class="doc-box-actions">
            <a href="${url}" target="_blank" class="btn-outline-action btn-sm" style="text-decoration: none;">Open Link</a>
            <button type="button" class="btn-action-icon btn-copy-card-link" data-url="${url}" title="Copy Link">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>
            </button>
        </div>
    `;

    linksGrid.insertBefore(card, linksGrid.firstChild);

    // Update link counters
    const countElem = document.getElementById('links-count-num');
    const tabCountElem = document.getElementById('tab-links-count');
    if (countElem) {
        const count = parseInt(countElem.textContent) + 1;
        countElem.textContent = count;
        if (tabCountElem) tabCountElem.textContent = count;
    }
}

// 11. Add Reminder Modal Handlers
function initAddReminderModal() {
    const modalReminder = document.getElementById('modal-add-reminder');
    const btnCloseReminder = document.getElementById('btn-close-reminder-modal');
    const btnCancelReminder = document.getElementById('btn-cancel-reminder-modal');
    const formReminder = document.getElementById('form-add-reminder');

    const openReminderModal = () => modalReminder?.classList.add('show');
    const closeReminderModal = () => {
        modalReminder?.classList.remove('show');
        formReminder?.reset();
    };

    document.querySelectorAll('.btn-add-reminder-trigger').forEach(btn => {
        btn.addEventListener('click', openReminderModal);
    });

    btnCloseReminder?.addEventListener('click', closeReminderModal);
    btnCancelReminder?.addEventListener('click', closeReminderModal);

    modalReminder?.addEventListener('click', (e) => {
        if (e.target === modalReminder) closeReminderModal();
    });

    formReminder?.addEventListener('submit', (e) => {
        e.preventDefault();
        const title = document.getElementById('reminder-title-input').value.trim();
        const datetime = document.getElementById('reminder-datetime-input').value.trim();
        const priority = document.getElementById('reminder-priority-select').value;
        const notes = document.getElementById('reminder-notes-textarea').value.trim();

        if (!title || !datetime) return;

        addReminderToUI(title, datetime, priority, notes);
        closeReminderModal();
        showToast(`Reminder "${title}" set for ${datetime}! ⏰`);
    });
}

function addReminderToUI(title, datetime, priority, notes) {
    const remindersContainer = document.getElementById('reminders-list-container');
    if (remindersContainer) {
        let borderColor = '#F59E0B';
        let strokeColor = '#B45309';
        if (priority.includes('Normal')) {
            borderColor = '#2563EB';
            strokeColor = '#2563EB';
        } else if (priority.includes('Urgent')) {
            borderColor = '#EF4444';
            strokeColor = '#EF4444';
        }

        const item = document.createElement('div');
        item.className = 'note-feed-item';
        item.style.borderLeft = `4px solid ${borderColor}`;
        item.innerHTML = `
            <div class="note-feed-header">
                <strong style="display: flex; align-items: center; gap: 8px;">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="${strokeColor}" stroke-width="2"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>
                    ${title}
                </strong>
                <span class="note-time" style="color: ${strokeColor}; font-weight: 600;">${datetime}</span>
            </div>
            ${notes ? `<p>${notes}</p>` : `<p>Reminder set for ${datetime}.</p>`}
        `;

        remindersContainer.insertBefore(item, remindersContainer.firstChild);

        // Update reminder counters
        const countElem = document.getElementById('reminders-count-num');
        const tabCountElem = document.getElementById('tab-reminders-count');
        if (countElem) {
            const count = parseInt(countElem.textContent) + 1;
            countElem.textContent = count;
            if (tabCountElem) tabCountElem.textContent = count;
        }
    }
}

// 12. Manage Tags Modal Handlers (Pop Up Hover & Top Sync)
function initManageTagsModal() {
    const modalTags = document.getElementById('modal-manage-tags');
    const btnCloseTags = document.getElementById('btn-close-tags-modal');
    const btnCloseTagsFooter = document.getElementById('btn-close-tags-modal-footer');
    const formAddTag = document.getElementById('form-add-new-tag');

    const openTagsModal = () => modalTags?.classList.add('show');
    const closeTagsModal = () => {
        modalTags?.classList.remove('show');
        formAddTag?.reset();
    };

    document.querySelectorAll('.btn-manage-tags-trigger').forEach(btn => {
        btn.addEventListener('click', openTagsModal);
    });

    btnCloseTags?.addEventListener('click', closeTagsModal);
    btnCloseTagsFooter?.addEventListener('click', closeTagsModal);

    modalTags?.addEventListener('click', (e) => {
        if (e.target === modalTags) closeTagsModal();
    });

    formAddTag?.addEventListener('submit', (e) => {
        e.preventDefault();
        const tagName = document.getElementById('new-tag-name-input').value.trim();
        const tagColor = document.getElementById('new-tag-color-select').value;

        if (!tagName) return;

        addTagToUI(tagName, tagColor);
        formAddTag.reset();
        showToast(`Tag "${tagName}" added! 🏷️`);
    });

    document.addEventListener('click', (e) => {
        const btnRemove = e.target.closest('.btn-remove-tag');
        if (btnRemove) {
            const nameToRemove = btnRemove.getAttribute('data-tag-name');
            btnRemove.parentElement?.remove();
            
            // Remove from top hero banner
            document.querySelectorAll('#hero-app-tags-container .tag-pill').forEach(pill => {
                if (pill.textContent.trim() === nameToRemove) pill.remove();
            });

            showToast('Tag removed');
        }
    });
}

function addTagToUI(tagName, tagColor) {
    const modalTagList = document.getElementById('modal-active-tags-list');
    const heroTagsContainer = document.getElementById('hero-app-tags-container');

    if (modalTagList) {
        const modalPill = document.createElement('span');
        modalPill.className = `tag-pill ${tagColor}`;
        modalPill.style.display = 'inline-flex';
        modalPill.style.alignItems = 'center';
        modalPill.style.gap = '6px';
        modalPill.innerHTML = `${tagName} <button type="button" class="btn-remove-tag" data-tag-name="${tagName}" style="background: none; border: none; color: inherit; cursor: pointer; font-size: 14px; font-weight: bold; line-height: 1;">&times;</button>`;
        modalTagList.appendChild(modalPill);
    }

    if (heroTagsContainer) {
        const heroPill = document.createElement('span');
        heroPill.className = `tag-pill ${tagColor} hero-tag-item`;
        heroPill.textContent = tagName;
        heroTagsContainer.appendChild(heroPill);
    }
}

// 13. Next Step Tab & Modal Handlers
function initNextStepModal() {
    const modalNextStep = document.getElementById('modal-add-next-step');
    const btnCloseNextStep = document.getElementById('btn-close-next-step-modal');
    const btnCancelNextStep = document.getElementById('btn-cancel-next-step-modal');
    const formNextStep = document.getElementById('form-add-next-step');
    const btnMarkComplete = document.getElementById('btn-mark-next-step-complete');

    const openNextStepModal = () => modalNextStep?.classList.add('show');
    const closeNextStepModal = () => modalNextStep?.classList.remove('show');

    document.querySelectorAll('.btn-update-next-step-trigger').forEach(btn => {
        btn.addEventListener('click', openNextStepModal);
    });

    btnCloseNextStep?.addEventListener('click', closeNextStepModal);
    btnCancelNextStep?.addEventListener('click', closeNextStepModal);

    modalNextStep?.addEventListener('click', (e) => {
        if (e.target === modalNextStep) closeNextStepModal();
    });

    formNextStep?.addEventListener('submit', (e) => {
        e.preventDefault();
        const title = document.getElementById('next-step-title-input').value.trim();
        const datetime = document.getElementById('next-step-datetime-input').value.trim();
        const platform = document.getElementById('next-step-platform-input').value.trim();
        const plan = document.getElementById('next-step-plan-textarea').value.trim();

        if (!title || !datetime) return;

        const paneTitle = document.getElementById('pane-next-step-title');
        const paneDatetime = document.getElementById('pane-next-step-datetime');
        const paneStatus = document.getElementById('pane-next-step-status');

        if (paneTitle) paneTitle.textContent = title;
        if (paneDatetime) paneDatetime.textContent = datetime;
        if (paneStatus) {
            paneStatus.textContent = 'Scheduled';
            paneStatus.className = 'status-pill interview';
        }

        // Add entry to timeline
        const timelineList = document.getElementById('timeline-events-full-list');
        if (timelineList) {
            const row = document.createElement('div');
            row.className = 'timeline-event-row';
            row.innerHTML = `
                <div class="timeline-node purple-bg"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#8B5CF6" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg></div>
                <div class="timeline-event-content">
                    <div class="event-title-row">
                        <strong>Next Step Updated: ${title}</strong>
                        <span class="event-meta-time">${datetime} &bull; by You</span>
                    </div>
                    <p class="event-desc">Platform: ${platform || 'N/A'}. ${plan ? plan : ''}</p>
                </div>
            `;
            timelineList.insertBefore(row, timelineList.firstChild);
        }

        closeNextStepModal();
        showToast(`Next step updated to "${title}"! 🚀`);
    });

    if (btnMarkComplete) {
        btnMarkComplete.addEventListener('click', () => {
            const paneStatus = document.getElementById('pane-next-step-status');
            if (paneStatus) {
                paneStatus.textContent = 'Completed';
                paneStatus.className = 'status-pill offer';
            }
            showToast('Next step marked as completed! 🎉');
        });
    }
}

// 14. Analytics Sub-Nav Tab Handlers
function initAnalyticsTab() {
    const btnRefresh = document.getElementById('btn-refresh-tab-analytics');
    const btnExport = document.getElementById('btn-export-tab-analytics');

    if (btnRefresh) {
        btnRefresh.addEventListener('click', () => {
            showToast('AI Analytics refreshed! 📈');
        });
    }

    if (btnExport) {
        btnExport.addEventListener('click', () => {
            showToast('Exporting Analytics Report (PDF)... 📄');
        });
    }
}

window.analyticsCharts = window.analyticsCharts || {};

function renderAnalyticsCharts(activeTab = 'overview') {
    if (typeof Chart === 'undefined') return;

    const safeCreateChart = (key, canvasId, configSupplier) => {
        const canvas = document.getElementById(canvasId);
        if (!canvas) return;
        if (window.analyticsCharts[key]) {
            window.analyticsCharts[key].destroy();
        }
        window.analyticsCharts[key] = new Chart(canvas, configSupplier(canvas));
    };

    if (activeTab === 'overview') {
        safeCreateChart('trend', 'chart-application-trend', (canvas) => {
            const ctx2d = canvas.getContext('2d');
            const gradient = ctx2d.createLinearGradient(0, 0, 0, 240);
            gradient.addColorStop(0, 'rgba(37, 99, 235, 0.25)');
            gradient.addColorStop(1, 'rgba(37, 99, 235, 0.0)');
            return {
                type: 'line',
                data: {
                    labels: ['Apr 30', 'May 5', 'May 10', 'May 15', 'May 20', 'May 25', 'May 29'],
                    datasets: [{
                        label: 'Applications',
                        data: [5, 8, 10, 12, 16, 21, 24],
                        borderColor: '#2563EB',
                        borderWidth: 2.5,
                        backgroundColor: gradient,
                        fill: true,
                        tension: 0.4,
                        pointBackgroundColor: '#2563EB',
                        pointBorderColor: '#FFFFFF',
                        pointBorderWidth: 2,
                        pointRadius: 4,
                        pointHoverRadius: 6
                    }]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    animation: { duration: 1000, easing: 'easeOutQuart' },
                    plugins: { legend: { display: false } },
                    scales: {
                        x: { grid: { display: false }, ticks: { font: { size: 11 }, color: '#64748B' } },
                        y: { min: 0, max: 30, ticks: { stepSize: 5, font: { size: 11 }, color: '#64748B' }, grid: { color: '#F1F5F9' } }
                    }
                }
            };
        });

        safeCreateChart('status', 'chart-applications-status', () => ({
            type: 'doughnut',
            data: {
                labels: ['Applied', 'Under Review', 'Interview', 'Offer', 'Rejected', 'No Response'],
                datasets: [{
                    data: [8, 8, 5, 2, 4, 5],
                    backgroundColor: ['#2563EB', '#F59E0B', '#8B5CF6', '#10B981', '#EF4444', '#94A3B8'],
                    borderWidth: 2,
                    borderColor: '#FFFFFF'
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                cutout: '72%',
                animation: { animateRotate: true, duration: 1000 },
                plugins: { legend: { display: false } }
            }
        }));

        safeCreateChart('company', 'chart-applications-company', () => ({
            type: 'bar',
            data: {
                labels: ['Google', 'Microsoft', 'Amazon', 'Deloitte', 'Zoho', 'Others'],
                datasets: [{
                    label: 'Applications',
                    data: [5, 4, 3, 2, 2, 8],
                    backgroundColor: '#2563EB',
                    borderRadius: 6,
                    barThickness: 12
                }]
            },
            options: {
                indexAxis: 'y',
                responsive: true,
                maintainAspectRatio: false,
                animation: { duration: 1000 },
                plugins: { legend: { display: false } },
                scales: {
                    x: { min: 0, max: 10, ticks: { stepSize: 2, font: { size: 11 } }, grid: { color: '#F1F5F9' } },
                    y: { grid: { display: false }, ticks: { font: { size: 11, weight: 'bold' } } }
                }
            }
        }));

        safeCreateChart('source', 'chart-applications-source', () => ({
            type: 'doughnut',
            data: {
                labels: ['LinkedIn', 'Company Website', 'Naukri', 'Referral', 'Others'],
                datasets: [{
                    data: [10, 6, 4, 2, 2],
                    backgroundColor: ['#2563EB', '#F59E0B', '#8B5CF6', '#10B981', '#94A3B8'],
                    borderWidth: 2,
                    borderColor: '#FFFFFF'
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                cutout: '72%',
                animation: { animateRotate: true, duration: 1000 },
                plugins: { legend: { display: false } }
            }
        }));

        document.querySelectorAll('#section-analytics .skill-bar-fill').forEach(bar => {
            const targetWidth = bar.style.width;
            bar.style.width = '0%';
            setTimeout(() => { bar.style.width = targetWidth; }, 100);
        });

    } else if (activeTab === 'applications') {
        safeCreateChart('subAppVolume', 'chart-subpane-app-volume', (canvas) => {
            const ctx2d = canvas.getContext('2d');
            const gradient = ctx2d.createLinearGradient(0, 0, 0, 200);
            gradient.addColorStop(0, 'rgba(37, 99, 235, 0.3)');
            gradient.addColorStop(1, 'rgba(37, 99, 235, 0.0)');
            return {
                type: 'line',
                data: {
                    labels: ['W1', 'W2', 'W3', 'W4', 'W5', 'W6'],
                    datasets: [{
                        label: 'Weekly Applications',
                        data: [3, 5, 4, 7, 8, 6],
                        borderColor: '#2563EB',
                        backgroundColor: gradient,
                        fill: true,
                        tension: 0.3,
                        borderWidth: 2.5
                    }]
                },
                options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } } }
            };
        });

        safeCreateChart('subAppStatus', 'chart-subpane-app-status', () => ({
            type: 'pie',
            data: {
                labels: ['Active Review', 'Interviews', 'Rejected', 'Offers'],
                datasets: [{
                    data: [8, 5, 4, 2],
                    backgroundColor: ['#F59E0B', '#8B5CF6', '#EF4444', '#10B981']
                }]
            },
            options: { responsive: true, maintainAspectRatio: false }
        }));

    } else if (activeTab === 'interviews') {
        safeCreateChart('subInterviewFunnel', 'chart-subpane-interview-funnel', () => ({
            type: 'bar',
            data: {
                labels: ['Screening', 'Technical Round 1', 'Technical Round 2', 'HR / Managerial'],
                datasets: [{
                    label: 'Candidates / Stage',
                    data: [6, 5, 4, 2],
                    backgroundColor: '#8B5CF6',
                    borderRadius: 6
                }]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } } }
        }));

        safeCreateChart('subInterviewCompany', 'chart-subpane-interview-company', () => ({
            type: 'bar',
            data: {
                labels: ['Google', 'Microsoft', 'Amazon', 'Deloitte'],
                datasets: [{
                    label: 'Rounds Held',
                    data: [3, 2, 1, 1],
                    backgroundColor: '#2563EB',
                    borderRadius: 6
                }]
            },
            options: { indexAxis: 'y', responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } } }
        }));

    } else if (activeTab === 'companies') {
        safeCreateChart('subCompanyResponse', 'chart-subpane-company-response', () => ({
            type: 'bar',
            data: {
                labels: ['Google', 'Microsoft', 'Amazon', 'Deloitte', 'Zoho'],
                datasets: [{
                    label: 'Response Rate (%)',
                    data: [80, 75, 60, 50, 40],
                    backgroundColor: '#10B981',
                    borderRadius: 6
                }]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } } }
        }));

        safeCreateChart('subCompanySalary', 'chart-subpane-company-salary', () => ({
            type: 'bar',
            data: {
                labels: ['Google', 'Microsoft', 'Amazon', 'Deloitte', 'Zoho'],
                datasets: [{
                    label: 'Max Salary (LPA)',
                    data: [32, 26, 25, 18, 14],
                    backgroundColor: '#2563EB',
                    borderRadius: 6
                }]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } } }
        }));

    } else if (activeTab === 'performance') {
        safeCreateChart('subPerfVelocity', 'chart-subpane-perf-velocity', (canvas) => {
            const ctx2d = canvas.getContext('2d');
            const gradient = ctx2d.createLinearGradient(0, 0, 0, 200);
            gradient.addColorStop(0, 'rgba(147, 51, 234, 0.3)');
            gradient.addColorStop(1, 'rgba(147, 51, 234, 0.0)');
            return {
                type: 'line',
                data: {
                    labels: ['Week 1', 'Week 2', 'Week 3', 'Week 4'],
                    datasets: [{
                        label: 'Velocity Rating',
                        data: [72, 80, 84, 88],
                        borderColor: '#9333EA',
                        backgroundColor: gradient,
                        fill: true,
                        tension: 0.3
                    }]
                },
                options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } } }
            };
        });

        safeCreateChart('subPerfSkills', 'chart-subpane-perf-skills', () => ({
            type: 'bar',
            data: {
                labels: ['Java', 'Spring Boot', 'AWS', 'System Design', 'React.js'],
                datasets: [{
                    label: 'Role Fit Match (%)',
                    data: [92, 88, 78, 85, 70],
                    backgroundColor: '#2563EB',
                    borderRadius: 6
                }]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } } }
        }));

    } else if (activeTab === 'trends') {
        safeCreateChart('subTrendsMonthly', 'chart-subpane-trends-monthly', (canvas) => {
            const ctx2d = canvas.getContext('2d');
            const gradient = ctx2d.createLinearGradient(0, 0, 0, 200);
            gradient.addColorStop(0, 'rgba(16, 185, 129, 0.3)');
            gradient.addColorStop(1, 'rgba(16, 185, 129, 0.0)');
            return {
                type: 'line',
                data: {
                    labels: ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun'],
                    datasets: [{
                        label: 'Hiring Index',
                        data: [40, 52, 65, 78, 90, 95],
                        borderColor: '#10B981',
                        backgroundColor: gradient,
                        fill: true,
                        tension: 0.3
                    }]
                },
                options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } } }
            };
        });

        safeCreateChart('subTrendsSkills', 'chart-subpane-trends-skills', () => ({
            type: 'bar',
            data: {
                labels: ['Spring Boot', 'AWS', 'Kubernetes', 'Microservices', 'Kafka'],
                datasets: [{
                    label: 'YoY Growth (%)',
                    data: [45, 38, 32, 29, 24],
                    backgroundColor: '#F59E0B',
                    borderRadius: 6
                }]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } } }
        }));
    }
}

function initAnalyticsSection() {
    const subTabBtns = document.querySelectorAll('#analytics-sub-tabs .analytics-tab-btn');
    const subPanes = document.querySelectorAll('#section-analytics .analytics-sub-pane');

    subTabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            const tabName = btn.getAttribute('data-tab') || 'overview';

            subTabBtns.forEach(b => {
                b.classList.remove('active');
                b.style.color = '#64748B';
                b.style.fontWeight = '600';
                b.style.borderBottomColor = 'transparent';
            });
            btn.classList.add('active');
            btn.style.color = '#2563EB';
            btn.style.fontWeight = '700';
            btn.style.borderBottomColor = '#2563EB';

            subPanes.forEach(pane => {
                pane.classList.remove('active');
                pane.style.display = 'none';
            });
            const targetPane = document.getElementById(`analytics-pane-${tabName}`);
            if (targetPane) {
                targetPane.classList.add('active');
                targetPane.style.display = 'block';
            }

            showToast(`Showing ${btn.textContent.trim()} analytics`);
            renderAnalyticsCharts(tabName);
        });
    });

    const selectTimeframe = document.getElementById('select-trend-timeframe');
    if (selectTimeframe) {
        selectTimeframe.addEventListener('change', () => {
            const selectedText = selectTimeframe.options[selectTimeframe.selectedIndex].text;
            showToast(`Updated trend timeframe to ${selectedText}`);
            renderAnalyticsCharts('overview');
        });
    }

    // Modal: Export Analytics Report
    const modalExport = document.getElementById('modal-analytics-export-report');
    const btnExport = document.getElementById('btn-export-analytics-report');
    const btnCloseExport = document.getElementById('btn-close-export-analytics-modal');
    const btnCancelExport = document.getElementById('btn-cancel-export-analytics-modal');
    const btnConfirmExport = document.getElementById('btn-confirm-export-analytics');

    const openExportModal = () => {
        if (modalExport) {
            modalExport.classList.add('show', 'active');
            modalExport.style.display = 'flex';
        }
    };
    const closeExportModal = () => {
        if (modalExport) {
            modalExport.classList.remove('show', 'active');
            modalExport.style.display = 'none';
        }
    };

    if (btnExport) {
        btnExport.addEventListener('click', openExportModal);
    }
    if (btnCloseExport) btnCloseExport.addEventListener('click', closeExportModal);
    if (btnCancelExport) btnCancelExport.addEventListener('click', closeExportModal);
    if (modalExport) {
        modalExport.addEventListener('click', (e) => {
            if (e.target === modalExport) closeExportModal();
        });
    }

    // Format selection buttons inside export modal
    const exportFmtBtns = document.querySelectorAll('#modal-analytics-export-report .export-fmt-btn');
    let selectedExportFmt = 'pdf';
    exportFmtBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            exportFmtBtns.forEach(b => {
                b.classList.remove('active');
                b.style.border = '1px solid #CBD5E1';
                b.style.background = '#FFFFFF';
                const labelSpan = b.querySelector('span');
                if (labelSpan) {
                    labelSpan.style.color = '#334155';
                    labelSpan.style.fontWeight = '600';
                }
            });
            btn.classList.add('active');
            btn.style.border = '2px solid #2563EB';
            btn.style.background = '#EFF6FF';
            const labelSpan = btn.querySelector('span');
            if (labelSpan) {
                labelSpan.style.color = '#2563EB';
                labelSpan.style.fontWeight = '700';
            }
            selectedExportFmt = btn.getAttribute('data-fmt') || 'pdf';
        });
    });

    if (btnConfirmExport) {
        btnConfirmExport.addEventListener('click', () => {
            const fmtNameMap = { 'pdf': 'PDF Report', 'csv': 'CSV Sheet', 'xlsx': 'Excel Workbook' };
            const fmtName = fmtNameMap[selectedExportFmt] || 'Report';
            showToast(`Generating and downloading ${fmtName}... Check your downloads folder.`);
            closeExportModal();
        });
    }

    // Modal: Analytics Date Range Selection
    const modalDateRange = document.getElementById('modal-analytics-date-range');
    const btnDateRange = document.getElementById('btn-analytics-date-range');
    const btnCloseDate = document.getElementById('btn-close-analytics-date-modal');
    const btnCancelDate = document.getElementById('btn-cancel-analytics-date-modal');
    const btnApplyDate = document.getElementById('btn-apply-analytics-date');

    const openDateModal = () => {
        if (modalDateRange) {
            modalDateRange.classList.add('show', 'active');
            modalDateRange.style.display = 'flex';
        }
    };
    const closeDateModal = () => {
        if (modalDateRange) {
            modalDateRange.classList.remove('show', 'active');
            modalDateRange.style.display = 'none';
        }
    };

    if (btnDateRange) {
        btnDateRange.addEventListener('click', openDateModal);
    }
    if (btnCloseDate) btnCloseDate.addEventListener('click', closeDateModal);
    if (btnCancelDate) btnCancelDate.addEventListener('click', closeDateModal);
    if (modalDateRange) {
        modalDateRange.addEventListener('click', (e) => {
            if (e.target === modalDateRange) closeDateModal();
        });
    }

    // Quick Presets inside date modal
    const presetBtns = document.querySelectorAll('#analytics-date-presets .btn-preset-date');
    const startDateInput = document.getElementById('analytics-date-start');
    const endDateInput = document.getElementById('analytics-date-end');

    const formatDateISO = (d) => d.toISOString().split('T')[0];

    const formatDateDisplay = (dateStr) => {
        if (!dateStr) return '';
        const parts = dateStr.split('-');
        if (parts.length < 3) return dateStr;
        const year = parts[0];
        const monthIndex = parseInt(parts[1], 10) - 1;
        const day = parseInt(parts[2], 10);
        const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
        return `${months[monthIndex]} ${day}, ${year}`;
    };

    presetBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            presetBtns.forEach(b => {
                b.classList.remove('active');
                b.style.border = '1px solid #CBD5E1';
                b.style.background = '#FFFFFF';
                b.style.color = '#475569';
                b.style.fontWeight = '600';
            });
            btn.classList.add('active');
            btn.style.border = '1px solid #2563EB';
            btn.style.background = '#EFF6FF';
            btn.style.color = '#2563EB';
            btn.style.fontWeight = '700';

            const days = btn.getAttribute('data-days');
            const preset = btn.getAttribute('data-preset');
            const now = new Date();

            if (days) {
                const start = new Date();
                start.setDate(now.getDate() - parseInt(days, 10));
                if (startDateInput) startDateInput.value = formatDateISO(start);
                if (endDateInput) endDateInput.value = formatDateISO(now);
            } else if (preset === 'ytd') {
                const start = new Date(now.getFullYear(), 0, 1);
                if (startDateInput) startDateInput.value = formatDateISO(start);
                if (endDateInput) endDateInput.value = formatDateISO(now);
            } else if (preset === 'all') {
                if (startDateInput) startDateInput.value = '2024-01-01';
                if (endDateInput) endDateInput.value = formatDateISO(now);
            }
        });
    });

    if (btnApplyDate) {
        btnApplyDate.addEventListener('click', () => {
            const startVal = startDateInput ? startDateInput.value : '';
            const endVal = endDateInput ? endDateInput.value : '';

            let rangeLabel = 'Apr 30 – May 29, 2025';
            if (startVal && endVal) {
                const sDisp = formatDateDisplay(startVal);
                const eDisp = formatDateDisplay(endVal);
                rangeLabel = `${sDisp} – ${eDisp}`;
            }

            // Update main button label
            if (btnDateRange) {
                const span = btnDateRange.querySelector('span');
                if (span) {
                    span.textContent = rangeLabel;
                }
            }

            // Update export modal date scope label
            const exportDateLabel = document.getElementById('export-modal-date-label');
            if (exportDateLabel) {
                exportDateLabel.textContent = rangeLabel;
            }

            showToast(`Analytics date range updated to ${rangeLabel}`);
            closeDateModal();

            // Re-render active tab charts
            const activeTabBtn = document.querySelector('#analytics-sub-tabs .analytics-tab-btn.active');
            const activeTab = activeTabBtn ? (activeTabBtn.getAttribute('data-tab') || 'overview') : 'overview';
            renderAnalyticsCharts(activeTab);
        });
    }
}

function initProfileSection() {
    const subTabBtns = document.querySelectorAll('#profile-sub-tabs .profile-tab-btn');
    const subPanes = document.querySelectorAll('#section-profile .profile-sub-pane');

    const switchProfileTab = (tabName) => {
        const cleanTabName = (tabName || 'overview').toLowerCase();

        subTabBtns.forEach(b => {
            b.classList.remove('active');
            b.style.color = '#64748B';
            b.style.fontWeight = '600';
            b.style.borderBottomColor = 'transparent';
        });

        const activeBtn = Array.from(subTabBtns).find(b => (b.getAttribute('data-tab') || 'overview').toLowerCase() === cleanTabName);
        if (activeBtn) {
            activeBtn.classList.add('active');
            activeBtn.style.color = '#2563EB';
            activeBtn.style.fontWeight = '700';
            activeBtn.style.borderBottomColor = '#2563EB';
        }

        subPanes.forEach(pane => {
            pane.classList.remove('active');
            pane.style.setProperty('display', 'none', 'important');
        });

        const targetPane = document.getElementById(`profile-pane-${cleanTabName}`);
        if (targetPane) {
            targetPane.classList.add('active');
            targetPane.style.setProperty('display', 'block', 'important');
            const secProfile = document.getElementById('section-profile');
            if (secProfile) secProfile.scrollIntoView({ behavior: 'smooth', block: 'start' });
        }
    };

    subTabBtns.forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            const tabName = btn.getAttribute('data-tab') || 'overview';
            switchProfileTab(tabName);
            showToast(`Showing ${btn.textContent.trim()} section`);
        });
    });

    // Sub-tab links inside overview cards (View All Experience, View All Education, View All Certificates)
    document.querySelectorAll('.btn-profile-subtab-link').forEach(link => {
        link.addEventListener('click', (e) => {
            e.preventDefault();
            const tabName = link.getAttribute('data-tab');
            if (tabName) {
                switchProfileTab(tabName);
                showToast(`Opened ${link.textContent.replace('→', '').trim()}`);
            }
        });
    });

    // Files & Documents Sub-Pane Logic
    document.getElementById('btn-profile-upload-file')?.addEventListener('click', () => {
        document.getElementById('modal-upload-doc')?.classList.add('show');
    });

    const fileFilterBtns = document.querySelectorAll('.profile-file-tab-filter');
    fileFilterBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            fileFilterBtns.forEach(b => {
                b.classList.remove('active');
                b.style.background = '#FFFFFF';
                b.style.color = '#64748B';
                b.style.borderColor = '#E2E8F0';
                b.style.fontWeight = '600';
            });
            btn.classList.add('active');
            btn.style.background = '#EFF6FF';
            btn.style.color = '#2563EB';
            btn.style.borderColor = '#2563EB';
            btn.style.fontWeight = '700';

            const filterVal = btn.getAttribute('data-filter');
            const rows = document.querySelectorAll('#profile-files-table-body tr');
            let count = 0;

            rows.forEach(row => {
                const cat = row.getAttribute('data-category');
                if (filterVal === 'all' || cat === filterVal) {
                    row.style.display = '';
                    count++;
                } else {
                    row.style.display = 'none';
                }
            });
            showToast(`Filtering by ${btn.textContent.trim()}`);
        });
    });

    const filesSearchInput = document.getElementById('profile-files-search-input');
    filesSearchInput?.addEventListener('input', () => {
        const query = filesSearchInput.value.toLowerCase().trim();
        const rows = document.querySelectorAll('#profile-files-table-body tr');
        rows.forEach(row => {
            const text = row.textContent.toLowerCase();
            row.style.display = text.includes(query) ? '' : 'none';
        });
    });

    document.addEventListener('click', (e) => {
        const btnView = e.target.closest('.btn-file-action-view');
        if (btnView) {
            const fileName = btnView.getAttribute('data-file') || 'Document';
            showToast(`Opening preview for ${fileName} 📄`);
            return;
        }

        const btnDownload = e.target.closest('.btn-file-action-download');
        if (btnDownload) {
            const fileName = btnDownload.getAttribute('data-file') || 'Document';
            showToast(`Downloading ${fileName}... 📥`);
            return;
        }

        const btnPrimary = e.target.closest('.btn-file-action-primary');
        if (btnPrimary) {
            const fileName = btnPrimary.getAttribute('data-file') || 'Resume';
            document.querySelectorAll('.badge-primary-resume').forEach(b => b.remove());
            
            const tr = btnPrimary.closest('tr');
            const titleContainer = tr?.querySelector('.file-title-text')?.parentElement;
            if (titleContainer) {
                const badge = document.createElement('span');
                badge.className = 'badge-primary-resume';
                badge.style.cssText = 'padding: 2px 8px; background: #F0FDF4; border: 1px solid #BBF7D0; color: #166534; font-size: 0.6875rem; font-weight: 700; border-radius: 9999px;';
                badge.textContent = 'Primary Resume';
                titleContainer.appendChild(badge);
            }

            const primaryStatName = document.getElementById('profile-files-primary-name');
            if (primaryStatName) primaryStatName.textContent = fileName;

            showToast(`Set "${fileName}" as Primary Resume ⭐️`);
            return;
        }

        const btnDelete = e.target.closest('.btn-file-action-delete');
        if (btnDelete) {
            const tr = btnDelete.closest('tr');
            const fileName = btnDelete.getAttribute('data-file') || 'Document';
            if (tr) {
                tr.style.transition = 'all 0.3s ease';
                tr.style.opacity = '0';
                tr.style.transform = 'scale(0.95)';
                setTimeout(() => {
                    tr.remove();
                    const remaining = document.querySelectorAll('#profile-files-table-body tr').length;
                    const statEl = document.getElementById('profile-files-count-stat');
                    if (statEl) statEl.textContent = `${remaining} Documents`;
                    showToast(`Deleted "${fileName}" from document vault 🗑️`);
                }, 300);
            }
            return;
        }
    });

    // Modal Edit Profile Logic
    const modalEditProfile = document.getElementById('modal-edit-profile');
    const openEditProfileModal = () => {
        const fullnameVal = document.getElementById('display-personal-fullname')?.textContent?.trim() || '';
        const headlineVal = document.getElementById('display-personal-headline')?.textContent?.trim() || '';
        const emailVal = document.getElementById('display-personal-email')?.textContent?.trim() || '';
        const phoneVal = document.getElementById('display-personal-phone')?.textContent?.trim() || '';
        const locationVal = document.getElementById('display-personal-location')?.textContent?.trim() || '';
        const websiteVal = (document.getElementById('display-personal-website')?.textContent?.replace('↗', '')?.trim()) || '';
        const summaryVal = document.getElementById('display-personal-summary')?.textContent?.trim() || '';
        const avatarImgSrc = document.getElementById('display-personal-avatar-img')?.getAttribute('src') || '';

        const inputFullname = document.getElementById('input-edit-profile-fullname');
        const inputHeadline = document.getElementById('input-edit-profile-headline');
        const inputEmail = document.getElementById('input-edit-profile-email');
        const inputPhone = document.getElementById('input-edit-profile-phone');
        const inputLocation = document.getElementById('input-edit-profile-location');
        const inputWebsite = document.getElementById('input-edit-profile-website');
        const inputSummary = document.getElementById('input-edit-profile-summary');
        const inputAvatarUrl = document.getElementById('input-edit-profile-avatar-url');
        const inputBgUrl = document.getElementById('input-edit-profile-bg-url');

        if (inputFullname) inputFullname.value = fullnameVal;
        if (inputHeadline) inputHeadline.value = headlineVal;
        if (inputEmail) inputEmail.value = emailVal;
        if (inputPhone) inputPhone.value = phoneVal;
        if (inputLocation) inputLocation.value = locationVal;
        if (inputWebsite) inputWebsite.value = websiteVal;
        if (inputSummary) inputSummary.value = summaryVal;
        if (inputAvatarUrl) inputAvatarUrl.value = avatarImgSrc;

        if (modalEditProfile) {
            modalEditProfile.classList.add('show', 'active');
            modalEditProfile.style.display = 'flex';
        }
    };

    const closeEditProfileModal = () => {
        if (modalEditProfile) {
            modalEditProfile.classList.remove('show', 'active');
            modalEditProfile.style.display = 'none';
        }
    };

    const btnCloseModal = document.getElementById('btn-close-edit-profile-modal');
    const btnCancelModal = document.getElementById('btn-cancel-edit-profile-modal');
    if (btnCloseModal) btnCloseModal.addEventListener('click', closeEditProfileModal);
    if (btnCancelModal) btnCancelModal.addEventListener('click', closeEditProfileModal);
    if (modalEditProfile) {
        modalEditProfile.addEventListener('click', (e) => {
            if (e.target === modalEditProfile) closeEditProfileModal();
        });
    }

    const btnSaveModal = document.getElementById('btn-save-edit-profile-modal');
    if (btnSaveModal) {
        btnSaveModal.addEventListener('click', (e) => {
            e.preventDefault();
            const fullname = document.getElementById('input-edit-profile-fullname')?.value?.trim();
            const headline = document.getElementById('input-edit-profile-headline')?.value?.trim();
            const email = document.getElementById('input-edit-profile-email')?.value?.trim();
            const phone = document.getElementById('input-edit-profile-phone')?.value?.trim();
            const location = document.getElementById('input-edit-profile-location')?.value?.trim();
            const website = document.getElementById('input-edit-profile-website')?.value?.trim();
            const summary = document.getElementById('input-edit-profile-summary')?.value?.trim();
            const avatarUrl = document.getElementById('input-edit-profile-avatar-url')?.value?.trim();
            const bgUrl = document.getElementById('input-edit-profile-bg-url')?.value?.trim();

            if (fullname) {
                const displayFn = document.getElementById('display-personal-fullname');
                if (displayFn) displayFn.textContent = fullname;
                const displayFnH = document.getElementById('display-personal-fullname-header');
                if (displayFnH) displayFnH.textContent = fullname;
                const profileHeaderName = document.getElementById('profile-user-name');
                if (profileHeaderName) profileHeaderName.textContent = fullname;
            }
            if (headline) {
                const displayHl = document.getElementById('display-personal-headline');
                if (displayHl) displayHl.textContent = headline;
                const displayHlH = document.getElementById('display-personal-headline-header');
                if (displayHlH) displayHlH.textContent = headline;
                const profileHeaderHl = document.getElementById('profile-user-headline');
                if (profileHeaderHl) profileHeaderHl.textContent = headline;
            }
            if (email) {
                const displayEm = document.getElementById('display-personal-email');
                if (displayEm) displayEm.textContent = email;
                const displayEmH = document.getElementById('display-personal-email-header');
                if (displayEmH) displayEmH.textContent = email;
                const profileHeaderEm = document.getElementById('profile-overview-email');
                if (profileHeaderEm) profileHeaderEm.textContent = email;
            }
            if (phone) {
                const displayPh = document.getElementById('display-personal-phone');
                if (displayPh) displayPh.textContent = phone;
                const displayPhH = document.getElementById('display-personal-phone-header');
                if (displayPhH) displayPhH.textContent = phone;
                const profileHeaderPh = document.getElementById('profile-overview-phone');
                if (profileHeaderPh) profileHeaderPh.textContent = phone;
            }
            if (location) {
                const displayLoc = document.getElementById('display-personal-location');
                if (displayLoc) displayLoc.textContent = location;
                const displayLocH = document.getElementById('display-personal-location-header');
                if (displayLocH) displayLocH.textContent = location;
                const profileHeaderLoc = document.getElementById('profile-overview-location');
                if (profileHeaderLoc) profileHeaderLoc.textContent = location;
            }
            if (website) {
                const displayWeb = document.getElementById('display-personal-website');
                if (displayWeb) {
                    displayWeb.textContent = website + (website.endsWith('↗') ? '' : ' ↗');
                    displayWeb.setAttribute('href', website);
                }
            }
            if (summary) {
                const displaySum = document.getElementById('display-personal-summary');
                if (displaySum) displaySum.textContent = summary;
                const profileHeaderSum = document.getElementById('profile-overview-summary');
                if (profileHeaderSum) profileHeaderSum.textContent = summary;
            }
            if (avatarUrl) {
                const avatarImg = document.getElementById('display-personal-avatar-img');
                const avatarInitial = document.getElementById('display-personal-avatar-initial');
                if (avatarImg) {
                    avatarImg.src = avatarUrl;
                    avatarImg.style.display = 'block';
                }
                if (avatarInitial) avatarInitial.style.display = 'none';
            }
            if (bgUrl) {
                const bgBanner = document.getElementById('display-personal-bg-banner');
                if (bgBanner) {
                    bgBanner.style.backgroundImage = `url('${bgUrl}')`;
                }
            }

            closeEditProfileModal();
            showToast('Profile information updated successfully!');
        });
    }

    // Modal Upload Profile Media (Avatar / Cover Photo) Logic
    const modalMedia = document.getElementById('modal-upload-profile-media');
    const mediaDropzone = document.getElementById('profile-media-dropzone');
    const mediaFileInput = document.getElementById('input-profile-media-file');
    const mediaUrlInput = document.getElementById('input-profile-media-url');
    const mediaFilename = document.getElementById('profile-media-filename');
    const mediaPreviewBox = document.getElementById('profile-media-preview-container');
    const mediaPreviewImg = document.getElementById('profile-media-preview-img');
    const modalMediaTitle = document.getElementById('modal-profile-media-title');
    const modalMediaSubtitle = document.getElementById('modal-profile-media-subtitle');

    let currentMediaTarget = 'avatar'; // 'avatar' or 'cover'
    let selectedImageDataUrl = '';

    const openMediaModal = (targetType) => {
        currentMediaTarget = targetType;
        selectedImageDataUrl = '';

        if (modalMediaTitle) {
            modalMediaTitle.textContent = targetType === 'cover' ? 'Upload Cover Image' : 'Upload Profile Picture';
        }
        if (modalMediaSubtitle) {
            modalMediaSubtitle.textContent = targetType === 'cover' 
                ? 'Drag & drop or paste URL to update your profile cover banner.' 
                : 'Drag & drop or paste URL to update your profile picture.';
        }
        if (mediaFileInput) mediaFileInput.value = '';
        if (mediaUrlInput) mediaUrlInput.value = '';
        if (mediaFilename) { mediaFilename.textContent = ''; mediaFilename.style.display = 'none'; }
        if (mediaPreviewBox) mediaPreviewBox.style.display = 'none';
        if (mediaPreviewImg) mediaPreviewImg.src = '';

        if (modalMedia) {
            modalMedia.classList.add('show', 'active');
            modalMedia.style.display = 'flex';
        }
    };

    const closeMediaModal = () => {
        if (modalMedia) {
            modalMedia.classList.remove('show', 'active');
            modalMedia.style.display = 'none';
        }
    };

    const btnChangeProfilePhoto = document.getElementById('btn-change-profile-photo');
    const btnChangeCoverPhoto = document.getElementById('btn-change-cover-photo');

    if (btnChangeProfilePhoto) {
        btnChangeProfilePhoto.addEventListener('click', (e) => {
            e.stopPropagation();
            openMediaModal('avatar');
        });
    }

    if (btnChangeCoverPhoto) {
        btnChangeCoverPhoto.addEventListener('click', (e) => {
            e.stopPropagation();
            openMediaModal('cover');
        });
    }

    const btnCloseMediaModal = document.getElementById('btn-close-profile-media-modal');
    const btnCancelMediaModal = document.getElementById('btn-cancel-profile-media-modal');
    if (btnCloseMediaModal) btnCloseMediaModal.addEventListener('click', closeMediaModal);
    if (btnCancelMediaModal) btnCancelMediaModal.addEventListener('click', closeMediaModal);

    if (modalMedia) {
        modalMedia.addEventListener('click', (e) => {
            if (e.target === modalMedia) closeMediaModal();
        });
    }

    // Drag & Drop handlers
    if (mediaDropzone) {
        mediaDropzone.addEventListener('click', () => {
            if (mediaFileInput) mediaFileInput.click();
        });

        ['dragenter', 'dragover'].forEach(eventName => {
            mediaDropzone.addEventListener(eventName, (e) => {
                e.preventDefault();
                e.stopPropagation();
                mediaDropzone.style.borderColor = '#2563EB';
                mediaDropzone.style.background = '#EFF6FF';
            });
        });

        ['dragleave', 'drop'].forEach(eventName => {
            mediaDropzone.addEventListener(eventName, (e) => {
                e.preventDefault();
                e.stopPropagation();
                mediaDropzone.style.borderColor = '#CBD5E1';
                mediaDropzone.style.background = '#F8FAFC';
            });
        });

        mediaDropzone.addEventListener('drop', (e) => {
            const dt = e.dataTransfer;
            const files = dt.files;
            if (files && files.length > 0) {
                handleFileSelect(files[0]);
            }
        });
    }

    if (mediaFileInput) {
        mediaFileInput.addEventListener('change', (e) => {
            if (e.target.files && e.target.files.length > 0) {
                handleFileSelect(e.target.files[0]);
            }
        });
    }

    const handleFileSelect = (file) => {
        if (!file.type.startsWith('image/')) {
            showToast('Please select a valid image file (PNG, JPG, WEBP, GIF).');
            return;
        }
        if (file.size > 5 * 1024 * 1024) {
            showToast('File size exceeds 5MB limit.');
            return;
        }

        const reader = new FileReader();
        reader.onload = (e) => {
            selectedImageDataUrl = e.target.result;
            if (mediaPreviewImg) mediaPreviewImg.src = selectedImageDataUrl;
            if (mediaPreviewBox) mediaPreviewBox.style.display = 'block';
            if (mediaFilename) {
                mediaFilename.textContent = `Selected: ${file.name} (${(file.size / 1024).toFixed(1)} KB)`;
                mediaFilename.style.display = 'block';
            }
        };
        reader.readAsDataURL(file);
    };

    if (mediaUrlInput) {
        mediaUrlInput.addEventListener('input', () => {
            const urlVal = mediaUrlInput.value.trim();
            if (urlVal) {
                selectedImageDataUrl = urlVal;
                if (mediaPreviewImg) mediaPreviewImg.src = urlVal;
                if (mediaPreviewBox) mediaPreviewBox.style.display = 'block';
            } else if (!mediaFileInput?.files?.length) {
                selectedImageDataUrl = '';
                if (mediaPreviewBox) mediaPreviewBox.style.display = 'none';
            }
        });
    }

    const btnSaveMediaModal = document.getElementById('btn-save-profile-media-modal');
    if (btnSaveMediaModal) {
        btnSaveMediaModal.addEventListener('click', () => {
            const urlVal = mediaUrlInput?.value?.trim();
            const finalImg = selectedImageDataUrl || urlVal;

            if (!finalImg) {
                showToast('Please upload an image file or paste an image URL.');
                return;
            }

            if (currentMediaTarget === 'avatar') {
                const avatarImg = document.getElementById('display-personal-avatar-img');
                const avatarInitial = document.getElementById('display-personal-avatar-initial');
                if (avatarImg) {
                    avatarImg.src = finalImg;
                    avatarImg.style.display = 'block';
                }
                if (avatarInitial) avatarInitial.style.display = 'none';
                showToast('Profile picture updated successfully!');
            } else if (currentMediaTarget === 'cover') {
                const bgBanner = document.getElementById('display-personal-bg-banner');
                if (bgBanner) {
                    bgBanner.style.backgroundImage = `url('${finalImg}')`;
                }
                showToast('Cover image updated successfully!');
            }

            closeMediaModal();
        });
    }

    // Action buttons
    const btnEdit = document.getElementById('btn-edit-profile');
    if (btnEdit) {
        btnEdit.addEventListener('click', () => {
            openEditProfileModal();
        });
    }

    document.querySelectorAll('.btn-trigger-edit-profile-modal').forEach(btn => {
        btn.addEventListener('click', () => {
            openEditProfileModal();
        });
    });

    const btnAddSkill = document.getElementById('btn-add-profile-skill');
    const btnManageSkills = document.getElementById('btn-manage-profile-skills');
    if (btnAddSkill) {
        btnAddSkill.addEventListener('click', () => {
            switchProfileTab('skills');
            showToast('Opening Skill Management');
        });
    }
    if (btnManageSkills) {
        btnManageSkills.addEventListener('click', () => {
            switchProfileTab('skills');
            showToast('Opening Skill Management');
        });
    }

    // Modal Edit Experience Logic
    const modalExp = document.getElementById('modal-edit-experience');
    const modalExpTitle = document.getElementById('modal-experience-title');
    const formExp = document.getElementById('form-edit-experience');
    let editingExpCard = null;

    const openExperienceModal = (cardToEdit = null) => {
        editingExpCard = cardToEdit;
        if (modalExpTitle) {
            modalExpTitle.textContent = cardToEdit ? 'Edit Work Experience' : 'Add Work Experience';
        }
        if (cardToEdit) {
            const titleText = cardToEdit.querySelector('.exp-item-title')?.textContent?.trim() || '';
            const companyType = cardToEdit.querySelector('.exp-item-company-type')?.textContent?.trim() || '';
            const dateLoc = cardToEdit.querySelector('.exp-item-date-loc')?.textContent?.trim() || '';
            const bullets = Array.from(cardToEdit.querySelectorAll('.exp-item-bullets li')).map(li => li.textContent.trim()).join('\n');

            const [company, type] = companyType.split('•').map(s => s.trim());
            const [dates, location] = dateLoc.split('|').map(s => s.trim());
            const [startEnd] = (dates || '').split('•').map(s => s.trim());
            const [start, end] = (startEnd || '').split('-').map(s => s.trim());

            if (document.getElementById('input-exp-title')) document.getElementById('input-exp-title').value = titleText;
            if (document.getElementById('input-exp-company')) document.getElementById('input-exp-company').value = company || '';
            if (type && document.getElementById('input-exp-type')) document.getElementById('input-exp-type').value = type;
            if (document.getElementById('input-exp-location')) document.getElementById('input-exp-location').value = location || '';
            if (document.getElementById('input-exp-start')) document.getElementById('input-exp-start').value = start || '';
            if (document.getElementById('input-exp-end')) document.getElementById('input-exp-end').value = end || '';
            if (document.getElementById('input-exp-desc')) document.getElementById('input-exp-desc').value = bullets || '';
        } else {
            if (formExp) formExp.reset();
        }

        if (modalExp) {
            modalExp.classList.add('show', 'active');
            modalExp.style.display = 'flex';
        }
    };

    const closeExperienceModal = () => {
        if (modalExp) {
            modalExp.classList.remove('show', 'active');
            modalExp.style.display = 'none';
        }
        editingExpCard = null;
    };

    const btnCloseExp = document.getElementById('btn-close-experience-modal');
    const btnCancelExp = document.getElementById('btn-cancel-experience-modal');
    if (btnCloseExp) btnCloseExp.addEventListener('click', closeExperienceModal);
    if (btnCancelExp) btnCancelExp.addEventListener('click', closeExperienceModal);
    if (modalExp) {
        modalExp.addEventListener('click', (e) => {
            if (e.target === modalExp) closeExperienceModal();
        });
    }

    document.querySelectorAll('.btn-add-experience-sub, #btn-add-profile-experience, #btn-trigger-add-experience').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            openExperienceModal(null);
        });
    });

    document.addEventListener('click', (e) => {
        if (e.target && e.target.classList.contains('btn-edit-experience-item')) {
            e.preventDefault();
            const card = e.target.closest('.experience-card-item');
            if (card) openExperienceModal(card);
        }
    });

    if (formExp) {
        formExp.addEventListener('submit', (e) => {
            e.preventDefault();
            const title = document.getElementById('input-exp-title')?.value?.trim();
            const company = document.getElementById('input-exp-company')?.value?.trim();
            const type = document.getElementById('input-exp-type')?.value?.trim() || 'Full-time';
            const location = document.getElementById('input-exp-location')?.value?.trim() || 'Hyderabad, India';
            const start = document.getElementById('input-exp-start')?.value?.trim() || '2023';
            const end = document.getElementById('input-exp-end')?.value?.trim() || 'Present';
            const desc = document.getElementById('input-exp-desc')?.value?.trim() || '';

            const bulletsHtml = desc.split('\n').filter(b => b.trim()).map(b => `<li>${b.trim()}</li>`).join('');

            if (editingExpCard) {
                const titleEl = editingExpCard.querySelector('.exp-item-title');
                const companyTypeEl = editingExpCard.querySelector('.exp-item-company-type');
                const dateLocEl = editingExpCard.querySelector('.exp-item-date-loc');
                const bulletsEl = editingExpCard.querySelector('.exp-item-bullets');

                if (titleEl) titleEl.textContent = title;
                if (companyTypeEl) companyTypeEl.textContent = `${company} • ${type}`;
                if (dateLocEl) dateLocEl.textContent = `${start} - ${end} | ${location}`;
                if (bulletsEl && bulletsHtml) bulletsEl.innerHTML = bulletsHtml;

                showToast('Work position updated successfully!');
            } else {
                const expListContainer = document.getElementById('experience-list-container');
                if (expListContainer) {
                    const firstChar = company ? company.charAt(0).toUpperCase() : 'C';
                    const newCard = document.createElement('div');
                    newCard.className = 'experience-card-item';
                    newCard.style.cssText = 'padding: 16px; border: 1px solid #E2E8F0; border-radius: 12px; background: #F8FAFC;';
                    newCard.innerHTML = `
                        <div style="display: flex; justify-content: space-between; align-items: flex-start;">
                            <div style="display: flex; gap: 12px;">
                                <div style="width: 40px; height: 40px; border-radius: 50%; background: #2563EB; color: #FFFFFF; display: flex; align-items: center; justify-content: center; font-weight: 800; flex-shrink: 0;">${firstChar}</div>
                                <div>
                                    <h4 class="exp-item-title" style="font-size: 0.9375rem; font-weight: 700; color: #0F172A; margin: 0;">${title}</h4>
                                    <div class="exp-item-company-type" style="font-size: 0.8125rem; font-weight: 600; color: #2563EB;">${company} • ${type}</div>
                                    <div class="exp-item-date-loc" style="font-size: 0.71875rem; color: #64748B; margin-top: 2px;">${start} - ${end} | ${location}</div>
                                </div>
                            </div>
                            <button type="button" class="btn-edit-experience-item" style="border: 1px solid #CBD5E1; background: #FFFFFF; padding: 4px 10px; border-radius: 6px; font-size: 0.75rem; font-weight: 600; color: #475569; cursor: pointer;">Edit</button>
                        </div>
                        <ul class="exp-item-bullets" style="margin: 12px 0 0 0; padding-left: 20px; font-size: 0.78125rem; color: #475569; display: flex; flex-direction: column; gap: 4px;">
                            ${bulletsHtml || '<li>Developed and maintained core backend software modules.</li>'}
                        </ul>
                    `;
                    expListContainer.prepend(newCard);
                }
                showToast('New work position added successfully!');
            }

            closeExperienceModal();
        });
    }

    // Modal Edit Education Logic
    const modalEdu = document.getElementById('modal-edit-education');
    const modalEduTitle = document.getElementById('modal-education-title');
    const formEdu = document.getElementById('form-edit-education');
    let editingEduCard = null;

    const openEducationModal = (cardToEdit = null) => {
        editingEduCard = cardToEdit;
        if (modalEduTitle) {
            modalEduTitle.textContent = cardToEdit ? 'Edit Education' : 'Add Education';
        }
        if (cardToEdit) {
            const degreeText = cardToEdit.querySelector('.edu-item-degree')?.textContent?.trim() || '';
            const schoolText = cardToEdit.querySelector('.edu-item-school')?.textContent?.trim() || '';
            const datesText = cardToEdit.querySelector('.edu-item-dates')?.textContent?.trim() || '';
            const gradeText = cardToEdit.querySelector('.edu-item-grade')?.textContent?.trim() || '';

            const [startEnd, status] = datesText.split('•').map(s => s.trim());
            const [start, end] = (startEnd || '').split('-').map(s => s.trim());

            if (document.getElementById('input-edu-degree')) document.getElementById('input-edu-degree').value = degreeText;
            if (document.getElementById('input-edu-school')) document.getElementById('input-edu-school').value = schoolText;
            if (document.getElementById('input-edu-start')) document.getElementById('input-edu-start').value = start || '';
            if (document.getElementById('input-edu-end')) document.getElementById('input-edu-end').value = (end && status ? `${end} • ${status}` : end || status || '');
            if (document.getElementById('input-edu-grade')) document.getElementById('input-edu-grade').value = gradeText;
        } else {
            if (formEdu) formEdu.reset();
        }

        if (modalEdu) {
            modalEdu.classList.add('show', 'active');
            modalEdu.style.display = 'flex';
        }
    };

    const closeEducationModal = () => {
        if (modalEdu) {
            modalEdu.classList.remove('show', 'active');
            modalEdu.style.display = 'none';
        }
        editingEduCard = null;
    };

    const btnCloseEdu = document.getElementById('btn-close-education-modal');
    const btnCancelEdu = document.getElementById('btn-cancel-education-modal');
    if (btnCloseEdu) btnCloseEdu.addEventListener('click', closeEducationModal);
    if (btnCancelEdu) btnCancelEdu.addEventListener('click', closeEducationModal);
    if (modalEdu) {
        modalEdu.addEventListener('click', (e) => {
            if (e.target === modalEdu) closeEducationModal();
        });
    }

    document.querySelectorAll('.btn-add-education-sub, #btn-add-profile-education, #btn-trigger-add-education').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            openEducationModal(null);
        });
    });

    document.addEventListener('click', (e) => {
        if (e.target && e.target.classList.contains('btn-edit-education-item')) {
            e.preventDefault();
            const card = e.target.closest('.education-card-item');
            if (card) openEducationModal(card);
        }
    });

    if (formEdu) {
        formEdu.addEventListener('submit', (e) => {
            e.preventDefault();
            const degree = document.getElementById('input-edu-degree')?.value?.trim();
            const school = document.getElementById('input-edu-school')?.value?.trim();
            const start = document.getElementById('input-edu-start')?.value?.trim() || '2018';
            const end = document.getElementById('input-edu-end')?.value?.trim() || '2022 • Graduated';
            const grade = document.getElementById('input-edu-grade')?.value?.trim() || '8.0 CGPA';

            if (editingEduCard) {
                const degreeEl = editingEduCard.querySelector('.edu-item-degree');
                const schoolEl = editingEduCard.querySelector('.edu-item-school');
                const datesEl = editingEduCard.querySelector('.edu-item-dates');
                const gradeEl = editingEduCard.querySelector('.edu-item-grade');

                if (degreeEl) degreeEl.textContent = degree;
                if (schoolEl) schoolEl.textContent = school;
                if (datesEl) datesEl.textContent = `${start} - ${end}`;
                if (gradeEl) gradeEl.textContent = grade;

                showToast('Education details updated successfully!');
            } else {
                const eduListContainer = document.getElementById('education-list-container');
                if (eduListContainer) {
                    const newCard = document.createElement('div');
                    newCard.className = 'education-card-item';
                    newCard.style.cssText = 'padding: 16px; border: 1px solid #E2E8F0; border-radius: 12px; background: #F8FAFC; display: flex; justify-content: space-between; align-items: flex-start;';
                    newCard.innerHTML = `
                        <div style="display: flex; gap: 12px;">
                            <div style="width: 40px; height: 40px; border-radius: 10px; background: #EFF6FF; color: #2563EB; display: flex; align-items: center; justify-content: center; flex-shrink: 0;"><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 10v6M2 10l10-5 10 5-10 5z"/><path d="M6 12v5c3 3 9 3 12 0v-5"/></svg></div>
                            <div>
                                <h4 class="edu-item-degree" style="font-size: 0.9375rem; font-weight: 700; color: #0F172A; margin: 0;">${degree}</h4>
                                <div class="edu-item-school" style="font-size: 0.8125rem; color: #475569; margin-top: 2px;">${school}</div>
                                <div class="edu-item-dates" style="font-size: 0.71875rem; color: #64748B; margin-top: 2px;">${start} - ${end}</div>
                            </div>
                        </div>
                        <div style="display: flex; align-items: center; gap: 10px;">
                            <span class="edu-item-grade" style="font-size: 0.78125rem; font-weight: 700; color: #16A34A; background: #DCFCE7; padding: 4px 10px; border-radius: 6px;">${grade}</span>
                            <button type="button" class="btn-edit-education-item" style="border: 1px solid #CBD5E1; background: #FFFFFF; padding: 4px 10px; border-radius: 6px; font-size: 0.75rem; font-weight: 600; color: #475569; cursor: pointer;">Edit</button>
                        </div>
                    `;
                    eduListContainer.prepend(newCard);
                }
                showToast('New education entry added successfully!');
            }

            closeEducationModal();
        });
    }

    // Modal Edit Skill Logic
    const modalSkill = document.getElementById('modal-edit-skill');
    const modalSkillTitle = document.getElementById('modal-skill-title');
    const formSkill = document.getElementById('form-edit-skill');
    let editingSkillChip = null;

    const openSkillModal = (chipToEdit = null) => {
        editingSkillChip = chipToEdit;
        if (modalSkillTitle) {
            modalSkillTitle.textContent = chipToEdit ? 'Edit Skill' : 'Add New Skill';
        }
        if (chipToEdit) {
            const skillName = chipToEdit.querySelector('.skill-item-name')?.textContent?.trim() || '';
            const skillLevel = chipToEdit.querySelector('.skill-item-level')?.textContent?.trim() || 'Expert';

            if (document.getElementById('input-skill-name')) document.getElementById('input-skill-name').value = skillName;
            if (document.getElementById('input-skill-level')) document.getElementById('input-skill-level').value = skillLevel;
        } else {
            if (formSkill) formSkill.reset();
        }

        if (modalSkill) {
            modalSkill.classList.add('show', 'active');
            modalSkill.style.display = 'flex';
        }
    };

    const closeSkillModal = () => {
        if (modalSkill) {
            modalSkill.classList.remove('show', 'active');
            modalSkill.style.display = 'none';
        }
        editingSkillChip = null;
    };

    const btnCloseSkill = document.getElementById('btn-close-skill-modal');
    const btnCancelSkill = document.getElementById('btn-cancel-skill-modal');
    if (btnCloseSkill) btnCloseSkill.addEventListener('click', closeSkillModal);
    if (btnCancelSkill) btnCancelSkill.addEventListener('click', closeSkillModal);
    if (modalSkill) {
        modalSkill.addEventListener('click', (e) => {
            if (e.target === modalSkill) closeSkillModal();
        });
    }

    document.querySelectorAll('.btn-add-skill-sub, #btn-trigger-add-skill').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            openSkillModal(null);
        });
    });

    document.addEventListener('click', (e) => {
        if (e.target && e.target.classList.contains('btn-edit-skill-item')) {
            e.preventDefault();
            const chip = e.target.closest('.skill-card-item');
            if (chip) openSkillModal(chip);
        }
    });

    if (formSkill) {
        formSkill.addEventListener('submit', (e) => {
            e.preventDefault();
            const name = document.getElementById('input-skill-name')?.value?.trim();
            const level = document.getElementById('input-skill-level')?.value?.trim() || 'Expert';

            let badgeStyle = 'font-size: 0.6875rem; color: #16A34A; background: #DCFCE7; padding: 2px 6px; border-radius: 4px; font-weight: 700;';
            if (level === 'Advanced') {
                badgeStyle = 'font-size: 0.6875rem; color: #D97706; background: #FEF3C7; padding: 2px 6px; border-radius: 4px; font-weight: 700;';
            } else if (level === 'Intermediate' || level === 'Beginner') {
                badgeStyle = 'font-size: 0.6875rem; color: #2563EB; background: #EFF6FF; padding: 2px 6px; border-radius: 4px; font-weight: 700;';
            }

            if (editingSkillChip) {
                const nameEl = editingSkillChip.querySelector('.skill-item-name');
                const levelEl = editingSkillChip.querySelector('.skill-item-level');

                if (nameEl) nameEl.textContent = name;
                if (levelEl) {
                    levelEl.textContent = level;
                    levelEl.style.cssText = badgeStyle;
                }

                showToast('Skill updated successfully!');
            } else {
                const skillsListContainer = document.getElementById('skills-list-container');
                if (skillsListContainer) {
                    const newChip = document.createElement('div');
                    newChip.className = 'skill-card-item';
                    newChip.style.cssText = 'display: flex; align-items: center; gap: 8px; padding: 8px 12px; background: #F8FAFC; border: 1px solid #CBD5E1; border-radius: 8px; font-size: 0.8125rem; font-weight: 600; color: #0F172A;';
                    newChip.innerHTML = `
                        <span class="skill-item-name">${name}</span>
                        <span class="skill-item-level" style="${badgeStyle}">${level}</span>
                        <button type="button" class="btn-edit-skill-item" style="border: none; background: none; color: #64748B; cursor: pointer; font-size: 0.75rem; padding: 0 0 0 4px;" title="Edit Skill">Edit</button>
                    `;
                    skillsListContainer.prepend(newChip);
                }
                showToast('New skill added successfully!');
            }

            closeSkillModal();
        });
    }

    // Modal Edit Project Logic
    const modalProj = document.getElementById('modal-edit-project');
    const modalProjTitle = document.getElementById('modal-project-title');
    const formProj = document.getElementById('form-edit-project');
    let editingProjCard = null;

    const openProjectModal = (cardToEdit = null) => {
        editingProjCard = cardToEdit;
        if (modalProjTitle) {
            modalProjTitle.textContent = cardToEdit ? 'Edit Project' : 'Add Project';
        }
        if (cardToEdit) {
            const titleText = cardToEdit.querySelector('.project-item-title')?.textContent?.trim() || '';
            const descText = cardToEdit.querySelector('.project-item-desc')?.textContent?.trim() || '';
            const techsText = Array.from(cardToEdit.querySelectorAll('.project-item-techs span')).map(s => s.textContent.trim()).join(', ');

            if (document.getElementById('input-project-title')) document.getElementById('input-project-title').value = titleText;
            if (document.getElementById('input-project-desc')) document.getElementById('input-project-desc').value = descText;
            if (document.getElementById('input-project-techs')) document.getElementById('input-project-techs').value = techsText;
        } else {
            if (formProj) formProj.reset();
        }

        if (modalProj) {
            modalProj.classList.add('show', 'active');
            modalProj.style.display = 'flex';
        }
    };

    const closeProjectModal = () => {
        if (modalProj) {
            modalProj.classList.remove('show', 'active');
            modalProj.style.display = 'none';
        }
        editingProjCard = null;
    };

    const btnCloseProj = document.getElementById('btn-close-project-modal');
    const btnCancelProj = document.getElementById('btn-cancel-project-modal');
    if (btnCloseProj) btnCloseProj.addEventListener('click', closeProjectModal);
    if (btnCancelProj) btnCancelProj.addEventListener('click', closeProjectModal);
    if (modalProj) {
        modalProj.addEventListener('click', (e) => {
            if (e.target === modalProj) closeProjectModal();
        });
    }

    document.querySelectorAll('.btn-add-project-sub, #btn-trigger-add-project').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            openProjectModal(null);
        });
    });

    document.addEventListener('click', (e) => {
        if (e.target && e.target.classList.contains('btn-edit-project-item')) {
            e.preventDefault();
            const card = e.target.closest('.project-card-item');
            if (card) openProjectModal(card);
        }
    });

    if (formProj) {
        formProj.addEventListener('submit', (e) => {
            e.preventDefault();
            const title = document.getElementById('input-project-title')?.value?.trim();
            const desc = document.getElementById('input-project-desc')?.value?.trim() || '';
            const techsRaw = document.getElementById('input-project-techs')?.value?.trim() || '';

            const techSpans = techsRaw.split(',').filter(t => t.trim()).map(t => `<span style="background: #EFF6FF; padding: 3px 8px; border-radius: 4px;">${t.trim()}</span>`).join('');

            if (editingProjCard) {
                const titleEl = editingProjCard.querySelector('.project-item-title');
                const descEl = editingProjCard.querySelector('.project-item-desc');
                const techsEl = editingProjCard.querySelector('.project-item-techs');

                if (titleEl) titleEl.textContent = title;
                if (descEl) descEl.textContent = desc;
                if (techsEl && techSpans) techsEl.innerHTML = techSpans;

                showToast('Project updated successfully!');
            } else {
                const projectsListContainer = document.getElementById('projects-list-container');
                if (projectsListContainer) {
                    const newCard = document.createElement('div');
                    newCard.className = 'project-card-item';
                    newCard.style.cssText = 'padding: 16px; border: 1px solid #E2E8F0; border-radius: 12px; background: #F8FAFC;';
                    newCard.innerHTML = `
                        <div style="display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 6px;">
                            <h4 class="project-item-title" style="font-size: 0.9375rem; font-weight: 700; color: #0F172A; margin: 0;">${title}</h4>
                            <button type="button" class="btn-edit-project-item" style="border: 1px solid #CBD5E1; background: #FFFFFF; padding: 4px 10px; border-radius: 6px; font-size: 0.75rem; font-weight: 600; color: #475569; cursor: pointer;">Edit</button>
                        </div>
                        <p class="project-item-desc" style="font-size: 0.78125rem; color: #475569; margin: 0 0 10px 0;">${desc}</p>
                        <div class="project-item-techs" style="display: flex; gap: 6px; font-size: 0.6875rem; font-weight: 600; color: #2563EB; flex-wrap: wrap;">
                            ${techSpans || '<span style="background: #EFF6FF; padding: 3px 8px; border-radius: 4px;">Java</span>'}
                        </div>
                    `;
                    projectsListContainer.prepend(newCard);
                }
                showToast('New project added successfully!');
            }

            closeProjectModal();
        });
    }

    // Modal Edit Certificate Logic
    const modalCert = document.getElementById('modal-edit-certificate');
    const modalCertTitle = document.getElementById('modal-certificate-title');
    const formCert = document.getElementById('form-edit-certificate');
    let editingCertCard = null;

    const openCertificateModal = (cardToEdit = null) => {
        editingCertCard = cardToEdit;
        if (modalCertTitle) {
            modalCertTitle.textContent = cardToEdit ? 'Edit Certification' : 'Add Certification';
        }
        if (cardToEdit) {
            const titleText = cardToEdit.querySelector('.cert-item-title')?.textContent?.trim() || '';
            const orgText = cardToEdit.querySelector('.cert-item-org')?.textContent?.trim() || '';
            const datesIdText = cardToEdit.querySelector('.cert-item-dates-id')?.textContent?.trim() || '';

            const [dates, credId] = datesIdText.split('|').map(s => s.trim());
            const [issued, expiry] = (dates || '').split('•').map(s => s.trim());

            if (document.getElementById('input-cert-title')) document.getElementById('input-cert-title').value = titleText;
            if (document.getElementById('input-cert-org')) document.getElementById('input-cert-org').value = orgText;
            if (document.getElementById('input-cert-issued')) document.getElementById('input-cert-issued').value = (issued || '').replace('Issued:', '').trim();
            if (document.getElementById('input-cert-expiry')) document.getElementById('input-cert-expiry').value = (expiry || '').replace('Expires:', '').trim();
            if (document.getElementById('input-cert-id')) document.getElementById('input-cert-id').value = (credId || '').replace('Credential ID:', '').trim();
        } else {
            if (formCert) formCert.reset();
        }

        if (modalCert) {
            modalCert.classList.add('show', 'active');
            modalCert.style.display = 'flex';
        }
    };

    const closeCertificateModal = () => {
        if (modalCert) {
            modalCert.classList.remove('show', 'active');
            modalCert.style.display = 'none';
        }
        editingCertCard = null;
    };

    const btnCloseCert = document.getElementById('btn-close-certificate-modal');
    const btnCancelCert = document.getElementById('btn-cancel-certificate-modal');
    if (btnCloseCert) btnCloseCert.addEventListener('click', closeCertificateModal);
    if (btnCancelCert) btnCancelCert.addEventListener('click', closeCertificateModal);
    if (modalCert) {
        modalCert.addEventListener('click', (e) => {
            if (e.target === modalCert) closeCertificateModal();
        });
    }

    document.querySelectorAll('.btn-add-certificate-sub, #btn-trigger-add-certificate').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            openCertificateModal(null);
        });
    });

    document.addEventListener('click', (e) => {
        if (e.target && e.target.classList.contains('btn-edit-certificate-item')) {
            e.preventDefault();
            const card = e.target.closest('.certificate-card-item');
            if (card) openCertificateModal(card);
        }
    });

    if (formCert) {
        formCert.addEventListener('submit', (e) => {
            e.preventDefault();
            const title = document.getElementById('input-cert-title')?.value?.trim();
            const org = document.getElementById('input-cert-org')?.value?.trim();
            const issued = document.getElementById('input-cert-issued')?.value?.trim() || 'Mar 2024';
            const expiry = document.getElementById('input-cert-expiry')?.value?.trim() || 'No Expiry';
            const id = document.getElementById('input-cert-id')?.value?.trim() || '';

            const dateStr = `Issued: ${issued} • ${expiry.startsWith('Expires') ? expiry : 'Expires: ' + expiry}${id ? ' | Credential ID: ' + id : ''}`;

            if (editingCertCard) {
                const titleEl = editingCertCard.querySelector('.cert-item-title');
                const orgEl = editingCertCard.querySelector('.cert-item-org');
                const datesIdEl = editingCertCard.querySelector('.cert-item-dates-id');

                if (titleEl) titleEl.textContent = title;
                if (orgEl) orgEl.textContent = org;
                if (datesIdEl) datesIdEl.textContent = dateStr;

                showToast('Certification details updated successfully!');
            } else {
                const certListContainer = document.getElementById('certificates-list-container');
                if (certListContainer) {
                    const firstChar = org ? org.charAt(0).toLowerCase() : 'c';
                    const newCard = document.createElement('div');
                    newCard.className = 'certificate-card-item';
                    newCard.style.cssText = 'padding: 16px; border: 1px solid #E2E8F0; border-radius: 12px; background: #F8FAFC; display: flex; justify-content: space-between; align-items: center;';
                    newCard.innerHTML = `
                        <div style="display: flex; align-items: center; gap: 16px;">
                            <div style="width: 44px; height: 44px; border-radius: 10px; background: #EFF6FF; border: 1px solid #BFDBFE; color: #2563EB; display: flex; align-items: center; justify-content: center; font-size: 0.75rem; font-weight: 800; flex-shrink: 0;">${firstChar}</div>
                            <div>
                                <h4 class="cert-item-title" style="font-size: 0.9375rem; font-weight: 700; color: #0F172A; margin: 0;">${title}</h4>
                                <div class="cert-item-org" style="font-size: 0.8125rem; font-weight: 600; color: #334155; margin-top: 2px;">${org}</div>
                                <div class="cert-item-dates-id" style="font-size: 0.71875rem; color: #64748B; margin-top: 2px;">${dateStr}</div>
                            </div>
                        </div>
                        <button type="button" class="btn-edit-certificate-item" style="border: 1px solid #CBD5E1; background: #FFFFFF; padding: 4px 10px; border-radius: 6px; font-size: 0.75rem; font-weight: 600; color: #475569; cursor: pointer;">Edit</button>
                    `;
                    certListContainer.prepend(newCard);
                }
                showToast('New certification entry added successfully!');
            }

            closeCertificateModal();
        });
    }

    // Modal Edit Social Links Logic
    const modalSocial = document.getElementById('modal-edit-social');
    const formSocial = document.getElementById('form-edit-social');

    const openSocialModal = () => {
        const linkedinVal = (document.getElementById('display-social-linkedin')?.textContent?.replace('↗', '')?.trim()) || '';
        const githubVal = (document.getElementById('display-social-github')?.textContent?.replace('↗', '')?.trim()) || '';
        const leetcodeVal = (document.getElementById('display-social-leetcode')?.textContent?.replace('↗', '')?.trim()) || '';
        const twitterVal = document.getElementById('display-social-twitter')?.textContent?.trim() || '';

        if (document.getElementById('input-social-linkedin')) document.getElementById('input-social-linkedin').value = linkedinVal;
        if (document.getElementById('input-social-github')) document.getElementById('input-social-github').value = githubVal;
        if (document.getElementById('input-social-leetcode')) document.getElementById('input-social-leetcode').value = leetcodeVal;
        if (document.getElementById('input-social-twitter')) document.getElementById('input-social-twitter').value = twitterVal;

        if (modalSocial) {
            modalSocial.classList.add('show', 'active');
            modalSocial.style.display = 'flex';
        }
    };

    const closeSocialModal = () => {
        if (modalSocial) {
            modalSocial.classList.remove('show', 'active');
            modalSocial.style.display = 'none';
        }
    };

    const btnCloseSocial = document.getElementById('btn-close-social-modal');
    const btnCancelSocial = document.getElementById('btn-cancel-social-modal');
    if (btnCloseSocial) btnCloseSocial.addEventListener('click', closeSocialModal);
    if (btnCancelSocial) btnCancelSocial.addEventListener('click', closeSocialModal);
    if (modalSocial) {
        modalSocial.addEventListener('click', (e) => {
            if (e.target === modalSocial) closeSocialModal();
        });
    }

    const btnTriggerEditSocial = document.getElementById('btn-trigger-edit-social');
    if (btnTriggerEditSocial) {
        btnTriggerEditSocial.addEventListener('click', (e) => {
            e.preventDefault();
            openSocialModal();
        });
    }

    if (formSocial) {
        formSocial.addEventListener('submit', (e) => {
            e.preventDefault();
            const linkedin = document.getElementById('input-social-linkedin')?.value?.trim();
            const github = document.getElementById('input-social-github')?.value?.trim();
            const leetcode = document.getElementById('input-social-leetcode')?.value?.trim();
            const twitter = document.getElementById('input-social-twitter')?.value?.trim();

            if (linkedin) {
                const el = document.getElementById('display-social-linkedin');
                if (el) {
                    el.textContent = `${linkedin} ↗`;
                    el.setAttribute('href', linkedin);
                }
            }
            if (github) {
                const el = document.getElementById('display-social-github');
                if (el) {
                    el.textContent = `${github} ↗`;
                    el.setAttribute('href', github);
                }
            }
            if (leetcode) {
                const el = document.getElementById('display-social-leetcode');
                if (el) {
                    el.textContent = `${leetcode} ↗`;
                    el.setAttribute('href', leetcode);
                }
            }
            if (twitter) {
                const el = document.getElementById('display-social-twitter');
                if (el) el.textContent = twitter;
            }

            closeSocialModal();
            showToast('Social links updated successfully!');
        });
    }

    // Modal Edit Job Preferences Logic
    const modalPreferences = document.getElementById('modal-edit-preferences');
    const formPreferences = document.getElementById('form-edit-preferences');

    const openPreferencesModal = () => {
        const titlesVal = document.getElementById('display-pref-titles')?.textContent?.trim() || '';
        const locationsVal = document.getElementById('display-pref-locations')?.textContent?.trim() || '';
        const salaryVal = document.getElementById('display-pref-salary')?.textContent?.trim() || '';
        const noticeVal = document.getElementById('display-pref-notice')?.textContent?.trim() || '';

        if (document.getElementById('input-pref-titles')) document.getElementById('input-pref-titles').value = titlesVal;
        if (document.getElementById('input-pref-locations')) document.getElementById('input-pref-locations').value = locationsVal;
        if (document.getElementById('input-pref-salary')) document.getElementById('input-pref-salary').value = salaryVal;
        if (document.getElementById('input-pref-notice')) document.getElementById('input-pref-notice').value = noticeVal;

        if (modalPreferences) {
            modalPreferences.classList.add('show', 'active');
            modalPreferences.style.display = 'flex';
        }
    };

    const closePreferencesModal = () => {
        if (modalPreferences) {
            modalPreferences.classList.remove('show', 'active');
            modalPreferences.style.display = 'none';
        }
    };

    const btnClosePref = document.getElementById('btn-close-preferences-modal');
    const btnCancelPref = document.getElementById('btn-cancel-preferences-modal');
    if (btnClosePref) btnClosePref.addEventListener('click', closePreferencesModal);
    if (btnCancelPref) btnCancelPref.addEventListener('click', closePreferencesModal);
    if (modalPreferences) {
        modalPreferences.addEventListener('click', (e) => {
            if (e.target === modalPreferences) closePreferencesModal();
        });
    }

    const btnTriggerEditPreferences = document.getElementById('btn-trigger-edit-preferences');
    if (btnTriggerEditPreferences) {
        btnTriggerEditPreferences.addEventListener('click', (e) => {
            e.preventDefault();
            openPreferencesModal();
        });
    }

    if (formPreferences) {
        formPreferences.addEventListener('submit', (e) => {
            e.preventDefault();
            const titles = document.getElementById('input-pref-titles')?.value?.trim();
            const locations = document.getElementById('input-pref-locations')?.value?.trim();
            const salary = document.getElementById('input-pref-salary')?.value?.trim();
            const notice = document.getElementById('input-pref-notice')?.value?.trim();

            if (titles) {
                const el = document.getElementById('display-pref-titles');
                if (el) el.textContent = titles;
            }
            if (locations) {
                const el = document.getElementById('display-pref-locations');
                if (el) el.textContent = locations;
            }
            if (salary) {
                const el = document.getElementById('display-pref-salary');
                if (el) el.textContent = salary;
            }
            if (notice) {
                const el = document.getElementById('display-pref-notice');
                if (el) el.textContent = notice;
            }

            closePreferencesModal();
            showToast('Job search preferences updated successfully!');
        });
    }
}
function initViewAnalysisModal() {
    const btnViewAnalysis = document.getElementById('btn-view-analysis');
    const modalAnalysis = document.getElementById('modal-view-analysis');
    const btnCloseAnalysis = document.getElementById('btn-close-analysis-modal');
    const btnCloseAnalysisFooter = document.getElementById('btn-close-analysis-modal-footer');
    const btnRerunAnalysis = document.getElementById('btn-rerun-analysis');
    const btnExportAnalysisPdf = document.getElementById('btn-export-analysis-pdf');

    const openAnalysisModal = () => modalAnalysis?.classList.add('show');
    const closeAnalysisModal = () => modalAnalysis?.classList.remove('show');

    if (btnViewAnalysis) {
        btnViewAnalysis.addEventListener('click', (e) => {
            e.preventDefault();
            openAnalysisModal();
        });
    }

    btnCloseAnalysis?.addEventListener('click', closeAnalysisModal);
    btnCloseAnalysisFooter?.addEventListener('click', closeAnalysisModal);

    modalAnalysis?.addEventListener('click', (e) => {
        if (e.target === modalAnalysis) closeAnalysisModal();
    });

    if (btnRerunAnalysis) {
        btnRerunAnalysis.addEventListener('click', () => {
            showToast('AI Analysis re-calculated! 📊');
        });
    }

    if (btnExportAnalysisPdf) {
        btnExportAnalysisPdf.addEventListener('click', () => {
            showToast('Analysis Report downloaded as PDF! 📄');
        });
    }
}

// 16. Edit Application Modal Handlers
function initEditApplicationModal() {
    const modalEdit = document.getElementById('modal-edit-app');
    const btnCloseEdit = document.getElementById('btn-close-edit-modal');
    const btnCancelEdit = document.getElementById('btn-cancel-edit-modal');
    const formEdit = document.getElementById('form-edit-application');

    const openEditModal = () => modalEdit?.classList.add('show');
    const closeEditModal = () => modalEdit?.classList.remove('show');

    document.querySelectorAll('.btn-edit-app-trigger').forEach(btn => {
        btn.addEventListener('click', openEditModal);
    });

    btnCloseEdit?.addEventListener('click', closeEditModal);
    btnCancelEdit?.addEventListener('click', closeEditModal);

    modalEdit?.addEventListener('click', (e) => {
        if (e.target === modalEdit) closeEditModal();
    });

    formEdit?.addEventListener('submit', (e) => {
        e.preventDefault();
        const company = document.getElementById('edit-app-company').value.trim();
        const role = document.getElementById('edit-app-role').value.trim();
        const location = document.getElementById('edit-app-location').value.trim();
        const empType = document.getElementById('edit-app-emp-type').value;
        const status = document.getElementById('edit-app-status').value;
        const appliedDate = document.getElementById('edit-app-applied-date').value.trim();

        // Live update view elements
        document.getElementById('detail-company-name').textContent = company;
        document.getElementById('detail-job-title').textContent = role;
        document.getElementById('detail-location').textContent = location;
        document.getElementById('detail-emp-type').textContent = empType;
        document.getElementById('detail-applied-date').textContent = appliedDate;

        const heroStatusPill = document.getElementById('detail-status-pill');
        if (heroStatusPill) {
            heroStatusPill.textContent = `${status} ▾`;
            heroStatusPill.className = `status-pill lg ${status.toLowerCase().replace(' ', '-')}`;
        }

        document.getElementById('spec-company').textContent = company;
        document.getElementById('spec-role').textContent = role;
        document.getElementById('spec-location').textContent = location;
        document.getElementById('spec-emp-type').textContent = empType;
        document.getElementById('spec-applied-date').textContent = appliedDate;

        const specStatus = document.getElementById('spec-status');
        if (specStatus) {
            specStatus.textContent = status;
            specStatus.className = `status-pill ${status.toLowerCase().replace(' ', '-')}`;
        }

        // Update active table row if applicable
        if (activeApplicationRow) {
            activeApplicationRow.querySelector('.company-cell-name').textContent = company;
            activeApplicationRow.querySelector('.job-role-name').textContent = role;
            activeApplicationRow.querySelector('.job-meta-sub').textContent = `${location} • ${empType}`;
            
            const tableStatus = activeApplicationRow.querySelector('.status-pill');
            if (tableStatus) {
                tableStatus.textContent = status;
                tableStatus.className = `status-pill ${status.toLowerCase().replace(' ', '-')}`;
            }
            activeApplicationRow.setAttribute('data-status', status);
        }

        closeEditModal();
        showToast('Application updated successfully! ✨');
    });
}

// 17. Upload Document Drag-and-Drop Modal Handlers
let selectedUploadFile = null;

function initUploadDocumentModal() {
    const modalUpload = document.getElementById('modal-upload-doc');
    const btnCloseUpload = document.getElementById('btn-close-upload-modal');
    const btnCancelUpload = document.getElementById('btn-cancel-upload-modal');
    const formUpload = document.getElementById('form-upload-doc');

    const dropZone = document.getElementById('drop-zone-box');
    const fileInput = document.getElementById('file-upload-input');
    const btnBrowse = document.getElementById('btn-trigger-file-browse');

    const previewBox = document.getElementById('selected-file-preview-box');
    const previewName = document.getElementById('preview-file-name');
    const previewSize = document.getElementById('preview-file-size');
    const btnRemoveFile = document.getElementById('btn-remove-file');

    const openUploadModal = () => modalUpload?.classList.add('show');
    const closeUploadModal = () => {
        modalUpload?.classList.remove('show');
        resetUploadForm();
    };

    const resetUploadForm = () => {
        formUpload?.reset();
        selectedUploadFile = null;
        if (previewBox) previewBox.style.display = 'none';
        if (dropZone) dropZone.classList.remove('drag-over');
    };

    document.querySelectorAll('.btn-upload-doc-trigger').forEach(btn => {
        btn.addEventListener('click', openUploadModal);
    });

    btnCloseUpload?.addEventListener('click', closeUploadModal);
    btnCancelUpload?.addEventListener('click', closeUploadModal);

    modalUpload?.addEventListener('click', (e) => {
        if (e.target === modalUpload) closeUploadModal();
    });

    if (btnBrowse && fileInput) {
        btnBrowse.addEventListener('click', () => fileInput.click());
    }

    if (fileInput) {
        fileInput.addEventListener('change', (e) => {
            if (e.target.files && e.target.files[0]) {
                handleFileSelection(e.target.files[0]);
            }
        });
    }

    if (dropZone) {
        ['dragenter', 'dragover'].forEach(eventName => {
            dropZone.addEventListener(eventName, (e) => {
                e.preventDefault();
                e.stopPropagation();
                dropZone.classList.add('drag-over');
            });
        });

        ['dragleave', 'drop'].forEach(eventName => {
            dropZone.addEventListener(eventName, (e) => {
                e.preventDefault();
                e.stopPropagation();
                dropZone.classList.remove('drag-over');
            });
        });

        dropZone.addEventListener('drop', (e) => {
            const dt = e.dataTransfer;
            if (dt && dt.files && dt.files[0]) {
                handleFileSelection(dt.files[0]);
            }
        });

        dropZone.addEventListener('click', (e) => {
            if (e.target !== btnBrowse) {
                fileInput?.click();
            }
        });
    }

    function handleFileSelection(file) {
        selectedUploadFile = file;
        if (previewName) previewName.textContent = file.name;
        if (previewSize) {
            const sizeInKb = Math.round(file.size / 1024);
            const sizeText = sizeInKb > 1024 ? `${(sizeInKb / 1024).toFixed(1)} MB` : `${sizeInKb} KB`;
            previewSize.textContent = `${sizeText} • Ready to upload`;
        }
        if (previewBox) previewBox.style.display = 'flex';
    }

    if (btnRemoveFile) {
        btnRemoveFile.addEventListener('click', (e) => {
            e.stopPropagation();
            selectedUploadFile = null;
            if (fileInput) fileInput.value = '';
            if (previewBox) previewBox.style.display = 'none';
        });
    }

    formUpload?.addEventListener('submit', (e) => {
        e.preventDefault();
        const category = document.getElementById('doc-type-select').value;
        const fileName = selectedUploadFile ? selectedUploadFile.name : `Document_${Date.now()}.pdf`;
        const fileSize = selectedUploadFile ? `${Math.round(selectedUploadFile.size / 1024)} KB` : '320 KB';

        addDocumentToUI(fileName, category, fileSize);
        closeUploadModal();
        showToast(`Document "${fileName}" uploaded successfully! 📄`);
    });
}

function addDocumentToUI(fileName, category, fileSize) {
    const docsGrid = document.getElementById('docs-grid-container');
    if (!docsGrid) return;

    let tagClass = 'tag-blue';
    if (category === 'Cover Letter') tagClass = 'tag-purple';
    else if (category === 'Transcript') tagClass = 'tag-orange';
    else if (category === 'Portfolio') tagClass = 'tag-green';

    const card = document.createElement('div');
    card.className = 'doc-card-box';
    card.innerHTML = `
        <div class="doc-file-type-icon red-pdf">
            <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#E11D48" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
        </div>
        <div class="doc-box-meta">
            <div class="doc-title-row">
                <h4>${fileName}</h4>
                <span class="doc-category-tag ${tagClass}">${category}</span>
            </div>
            <p class="doc-file-subinfo">PDF Document &bull; ${fileSize} &bull; Uploaded Just now</p>
        </div>
        <div class="doc-box-actions">
            <button type="button" class="btn-outline-action btn-sm btn-preview-doc" title="Preview Document">Preview</button>
            <button type="button" class="btn-action-icon btn-download-doc" title="Download File">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
            </button>
        </div>
    `;

    docsGrid.insertBefore(card, docsGrid.firstChild);

    // Update document counters
    const currentCountElem = document.getElementById('doc-count-num');
    const tabCountElem = document.getElementById('tab-doc-count');
    if (currentCountElem) {
        const count = parseInt(currentCountElem.textContent) + 1;
        currentCountElem.textContent = count;
        if (tabCountElem) tabCountElem.textContent = count;
    }
}

// 18. Add Note Modal Handlers
function initAddNoteModal() {
    const modalNote = document.getElementById('modal-add-note');
    const btnCloseNote = document.getElementById('btn-close-note-modal');
    const btnCancelNote = document.getElementById('btn-cancel-note-modal');
    const formNote = document.getElementById('form-add-note');

    const openNoteModal = () => modalNote?.classList.add('show');
    const closeNoteModal = () => {
        modalNote?.classList.remove('show');
        formNote?.reset();
    };

    document.querySelectorAll('.btn-add-note-trigger').forEach(btn => {
        btn.addEventListener('click', openNoteModal);
    });

    btnCloseNote?.addEventListener('click', closeNoteModal);
    btnCancelNote?.addEventListener('click', closeNoteModal);

    modalNote?.addEventListener('click', (e) => {
        if (e.target === modalNote) closeNoteModal();
    });

    formNote?.addEventListener('submit', (e) => {
        e.preventDefault();
        const title = document.getElementById('note-title-input').value.trim();
        const category = document.getElementById('note-category-select').value;
        const details = document.getElementById('note-body-textarea').value.trim();

        if (!title || !details) return;

        addNoteToUI(title, category, details);
        closeNoteModal();
        showToast(`Note "${title}" saved successfully! 📝`);
    });
}

function addNoteToUI(title, category, details) {
    const notesContainer = document.getElementById('notes-list-container');
    if (!notesContainer) return;

    const todayStr = 'Just now';

    const item = document.createElement('div');
    item.className = 'note-feed-item';
    item.innerHTML = `
        <div class="note-feed-header">
            <strong>${title}</strong>
            <span class="note-time">${todayStr}</span>
        </div>
        <p>${details}</p>
    `;

    notesContainer.insertBefore(item, notesContainer.firstChild);

    // Update note counters
    const countElem = document.getElementById('notes-count-num');
    const tabCountElem = document.getElementById('tab-notes-count');
    if (countElem) {
        const count = parseInt(countElem.textContent) + 1;
        countElem.textContent = count;
        if (tabCountElem) tabCountElem.textContent = count;
    }
}

// 19. Schedule Interview Modal Handlers
function initScheduleInterviewModal() {
    const modalInterview = document.getElementById('modal-schedule-interview');
    const btnCloseInterview = document.getElementById('btn-close-interview-modal');
    const btnCancelInterview = document.getElementById('btn-cancel-interview-modal');
    const formInterview = document.getElementById('form-schedule-interview');

    const openInterviewModal = () => modalInterview?.classList.add('show');
    const closeInterviewModal = () => {
        modalInterview?.classList.remove('show');
        formInterview?.reset();
    };

    document.querySelectorAll('.btn-schedule-interview-trigger').forEach(btn => {
        btn.addEventListener('click', openInterviewModal);
    });

    btnCloseInterview?.addEventListener('click', closeInterviewModal);
    btnCancelInterview?.addEventListener('click', closeInterviewModal);

    modalInterview?.addEventListener('click', (e) => {
        if (e.target === modalInterview) closeInterviewModal();
    });

    formInterview?.addEventListener('submit', (e) => {
        e.preventDefault();
        const stage = document.getElementById('interview-title-input').value;
        const datetime = document.getElementById('interview-datetime-input').value.trim();
        const platform = document.getElementById('interview-platform-select').value;
        const interviewer = document.getElementById('interview-interviewer-input').value.trim();
        const meetUrl = document.getElementById('interview-meet-url').value.trim();
        const checklist = document.getElementById('interview-checklist-textarea').value.trim();

        addInterviewToUI(stage, datetime, platform, interviewer, meetUrl, checklist);
        closeInterviewModal();
        showToast(`Interview scheduled for ${datetime}! 📅`);
    });
}

function addInterviewToUI(stage, datetime, platform, interviewer, meetUrl, checklist) {
    const interviewsContainer = document.getElementById('interviews-list-container');
    const companyName = document.getElementById('detail-company-name')?.textContent.trim() || 'Google';

    if (interviewsContainer) {
        const card = document.createElement('div');
        card.className = 'interview-full-card margin-bottom-lg';
        
        let checklistHtml = '';
        if (checklist) {
            const bulletItems = checklist.split('\n').map(line => `<li>${line.trim()}</li>`).join('');
            checklistHtml = `
                <div class="interview-prep-notes">
                    <strong>Preparation Checklist & Notes:</strong>
                    <ul>${bulletItems}</ul>
                </div>
            `;
        }

        card.innerHTML = `
            <div class="interview-status-badge">Upcoming</div>
            <h3>${stage} — ${companyName}</h3>
            <p class="interview-datetime">📅 ${datetime}</p>
            <p class="interview-location">💻 Platform: ${platform} ${meetUrl ? `(<a href="${meetUrl}" target="_blank" style="color: #2563EB;">Meeting Link</a>)` : ''}</p>
            ${interviewer ? `<p class="interview-location" style="margin-top: 4px;">👤 Interviewer: ${interviewer}</p>` : ''}
            ${checklistHtml}
        `;

        interviewsContainer.insertBefore(card, interviewsContainer.firstChild);

        // Update interview counters
        const countElem = document.getElementById('interview-count-num');
        const tabCountElem = document.getElementById('tab-interview-count');
        if (countElem) {
            const count = parseInt(countElem.textContent) + 1;
            countElem.textContent = count;
            if (tabCountElem) tabCountElem.textContent = count;
        }
    }

    // Add Timeline Event entry
    const timelineList = document.getElementById('timeline-events-full-list');
    if (timelineList) {
        const row = document.createElement('div');
        row.className = 'timeline-event-row';
        row.innerHTML = `
            <div class="timeline-node purple-bg"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#8B5CF6" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg></div>
            <div class="timeline-event-content">
                <div class="event-title-row">
                    <strong>${stage} Scheduled</strong>
                    <span class="event-meta-time">${datetime} &bull; ${interviewer || 'by Hiring Team'}</span>
                </div>
                <p class="event-desc">${stage} scheduled via ${platform}. ${checklist ? checklist : ''}</p>
            </div>
        `;
        timelineList.insertBefore(row, timelineList.firstChild);
    }
}

// 20. Share Pop-up Dropdown & More Menu
function initShareAndMoreDropdowns() {
    const btnShare = document.getElementById('btn-share-app');
    const shareDropdown = document.getElementById('share-dropdown-menu');
    const btnCopyShareUrl = document.getElementById('btn-copy-share-url');

    const btnMore = document.getElementById('btn-more-options');
    const moreDropdown = document.getElementById('more-dropdown-menu');

    if (btnShare && shareDropdown) {
        btnShare.addEventListener('click', (e) => {
            e.stopPropagation();
            closeAllDropdowns();
            shareDropdown.classList.toggle('show');
        });
    }

    if (btnCopyShareUrl) {
        btnCopyShareUrl.addEventListener('click', (e) => {
            e.stopPropagation();
            const shareUrlInput = document.getElementById('share-link-url');
            if (shareUrlInput) {
                navigator.clipboard.writeText(shareUrlInput.value);
                showToast('Link copied to clipboard! 📋');
            }
        });
    }

    document.getElementById('share-email-link')?.addEventListener('click', (e) => {
        e.preventDefault();
        window.location.href = 'mailto:?subject=Job%20Application%20Record&body=Check%20out%20my%20application%20record%20on%20Hyrr.';
        showToast('Opening email client...');
    });

    document.getElementById('share-linkedin-link')?.addEventListener('click', (e) => {
        e.preventDefault();
        window.open('https://www.linkedin.com', '_blank');
        showToast('Redirecting to LinkedIn...');
    });

    document.getElementById('share-export-pdf')?.addEventListener('click', (e) => {
        e.preventDefault();
        showToast('Exporting PDF summary...');
    });

    // More Options Menu
    if (btnMore && moreDropdown) {
        btnMore.addEventListener('click', (e) => {
            e.stopPropagation();
            closeAllDropdowns();
            moreDropdown.classList.toggle('show');
        });
    }

    document.getElementById('opt-archive-app')?.addEventListener('click', () => {
        const companyName = document.getElementById('detail-company-name')?.textContent.trim() || 'Google';
        updateApplicationStatus('Archived');
        showToast(`Application for ${companyName} archived 📦`);
        closeAllDropdowns();
    });

    document.getElementById('opt-print-app')?.addEventListener('click', () => {
        window.print();
        closeAllDropdowns();
    });

    document.getElementById('opt-delete-app')?.addEventListener('click', () => {
        const companyName = document.getElementById('detail-company-name')?.textContent.trim() || 'Google';
        const roleName = document.getElementById('detail-job-title')?.textContent.trim() || 'Software Engineer';
        
        openConfirmDeleteHoverModal(companyName, roleName, null, true);
        closeAllDropdowns();
    });
}

// 21. Quick Actions & Element Interactivity
function initQuickActionsAndButtons() {
    document.getElementById('btn-move-to-pipeline')?.addEventListener('click', () => {
        showToast('Application moved to Pipeline');
    });

    document.addEventListener('click', (e) => {
        if (e.target.closest('.btn-download-doc')) {
            showToast('Downloading file...');
        }
        if (e.target.closest('.btn-preview-doc')) {
            showToast('Opening document preview...');
        }
    });
}

// 22. Modals (Add Application, Search)
function initModals() {
    const modalAddApp = document.getElementById('modal-add-app');
    const btnCloseAppModal = document.getElementById('btn-close-app-modal');
    const btnCancelAppModal = document.getElementById('btn-cancel-app-modal');
    const formAddApplication = document.getElementById('form-add-application');

    const tabQuickAdd = document.getElementById('tab-quick-add');
    const tabImportJob = document.getElementById('tab-import-job');

    const appNotes = document.getElementById('app-notes');
    const notesCharCount = document.getElementById('notes-char-count');
    const btnClearNextStep = document.getElementById('btn-clear-next-step');
    const appNextStep = document.getElementById('app-next-step');

    const globalSearchBtn = document.getElementById('global-search-btn');
    const modalSearch = document.getElementById('modal-search');
    const btnCloseSearchModal = document.getElementById('btn-close-search-modal');
    const searchModalInput = document.getElementById('search-modal-input');

    const openAddModal = () => modalAddApp?.classList.add('show');
    const closeAddModal = () => modalAddApp?.classList.remove('show');

    document.querySelectorAll('.btn-add-app-trigger').forEach(btn => {
        btn.addEventListener('click', openAddModal);
    });

    btnCloseAppModal?.addEventListener('click', closeAddModal);
    btnCancelAppModal?.addEventListener('click', closeAddModal);

    modalAddApp?.addEventListener('click', (e) => {
        if (e.target === modalAddApp) closeAddModal();
    });

    if (tabQuickAdd && tabImportJob) {
        tabQuickAdd.addEventListener('click', () => {
            tabQuickAdd.classList.add('active');
            tabImportJob.classList.remove('active');
        });
        tabImportJob.addEventListener('click', () => {
            tabImportJob.classList.add('active');
            tabQuickAdd.classList.remove('active');
            const urlInput = document.getElementById('app-url');
            if (urlInput) urlInput.focus();
        });
    }

    if (appNotes && notesCharCount) {
        appNotes.addEventListener('input', () => {
            const count = appNotes.value.length;
            notesCharCount.textContent = `${count}/500`;
        });
    }

    if (btnClearNextStep && appNextStep) {
        btnClearNextStep.addEventListener('click', () => {
            appNextStep.value = '';
        });
    }

    formAddApplication?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const company = document.getElementById('app-company').value.trim();
        const role = document.getElementById('app-role').value.trim();
        const status = document.getElementById('app-status').value;
        const location = document.getElementById('app-location').value.trim() || 'Remote';
        const appliedDate = document.getElementById('app-applied-date').value.trim() || 'Today';
        const nextStep = document.getElementById('app-next-step').value.trim();

        if (!company || !role) return;

        const btnSubmit = document.getElementById('btn-submit-app');
        btnSubmit.disabled = true;
        btnSubmit.innerHTML = 'Saving...';

        try {
            await dashboardApi.createApplication({
                companyName: company,
                jobTitle: role,
                status: status,
                location: location,
                appliedDate: appliedDate
            });
        } catch {
            // Silently handled
        }

        addCompanyToTableUI(company, role, status, location, appliedDate, nextStep);

        const chkAddAnother = document.getElementById('chk-add-another');
        const shouldAddAnother = chkAddAnother ? chkAddAnother.checked : false;

        btnSubmit.disabled = false;
        btnSubmit.innerHTML = `
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
            <span>Save Application</span>
        `;

        showToast(`Application for ${company} saved!`);

        if (shouldAddAnother) {
            formAddApplication.reset();
            document.getElementById('app-company').focus();
        } else {
            closeAddModal();
        }
    });

    const openSearchModal = () => {
        modalSearch?.classList.add('show');
        setTimeout(() => searchModalInput?.focus(), 50);
    };
    const closeSearchModal = () => modalSearch?.classList.remove('show');

    globalSearchBtn?.addEventListener('click', openSearchModal);
    btnCloseSearchModal?.addEventListener('click', closeSearchModal);

    modalSearch?.addEventListener('click', (e) => {
        if (e.target === modalSearch) closeSearchModal();
    });
}

function addCompanyToTableUI(company, role, status, location, appliedDate, nextStep) {
    const tableBody = document.getElementById('apps-table-body');
    if (!tableBody) return;

    const initial = company.charAt(0).toUpperCase();
    let statusClass = 'under-review';
    if (status === 'Interview') statusClass = 'interview';
    else if (status === 'Offer') statusClass = 'offer';
    else if (status === 'Rejected') statusClass = 'rejected';
    else if (status === 'No Response') statusClass = 'no-response';

    const nextStepHtml = nextStep ? `
        <div class="next-step-cell flex-align-center">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2" class="margin-right-xs"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
            <div class="step-meta">
                <strong>${nextStep}</strong>
            </div>
        </div>
    ` : `<span class="text-muted">-</span>`;

    const tr = document.createElement('tr');
    tr.setAttribute('data-status', status);
    tr.innerHTML = `
        <td>
            <div class="company-cell-flex">
                <div class="app-company-logo google-logo">${initial}</div>
                <strong class="company-cell-name">${company}</strong>
            </div>
        </td>
        <td>
            <div class="position-cell-flex">
                <span class="job-role-name">${role}</span>
                <span class="job-meta-sub">${location} &bull; Full-time</span>
            </div>
        </td>
        <td>
            <span class="status-pill ${statusClass}">${status}</span>
        </td>
        <td class="date-cell">${appliedDate}</td>
        <td>${nextStepHtml}</td>
        <td class="date-cell">Just now</td>
        <td class="text-right">
            <div class="table-action-btns" style="position: relative;">
                <button type="button" class="btn-action-icon btn-view-app-details" title="View Application">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                </button>
                <button type="button" class="btn-action-icon btn-row-more-trigger" title="More options">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="1"/><circle cx="12" cy="5" r="1"/><circle cx="12" cy="19" r="1"/></svg>
                </button>
                <div class="dropdown-menu row-actions-dropdown" style="right: 0; top: calc(100% + 4px); width: 190px;">
                    <button type="button" class="dropdown-item btn-row-view-details">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                        <span>View Details</span>
                    </button>
                    <button type="button" class="dropdown-item btn-row-edit-app">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                        <span>Edit Application</span>
                    </button>
                    <button type="button" class="dropdown-item btn-row-schedule-interview">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                        <span>Schedule Interview</span>
                    </button>
                    <button type="button" class="dropdown-item btn-row-archive">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="4" width="20" height="5" rx="2"/><path d="M4 9v9a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9"/><path d="M10 13h4"/></svg>
                        <span>Archive Record</span>
                    </button>
                    <div class="dropdown-divider"></div>
                    <button type="button" class="dropdown-item logout-btn btn-row-delete">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/><line x1="10" y1="11" x2="10" y2="17"/><line x1="14" y1="11" x2="14" y2="17"/></svg>
                        <span>Delete Application</span>
                    </button>
                </div>
            </div>
        </td>
    `;

    tableBody.insertBefore(tr, tableBody.firstChild);
}

// 23. Bookmarks
function initBookmarks() {
    document.querySelectorAll('.btn-bookmark').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            btn.classList.toggle('active');
            const svgPath = btn.querySelector('path');
            if (btn.classList.contains('active')) {
                svgPath.setAttribute('fill', 'currentColor');
                showToast('Job saved to bookmarks');
            } else {
                svgPath.setAttribute('fill', 'none');
                showToast('Job removed from bookmarks');
            }
        });
    });
}

// 24. Keyboard Shortcuts
function initKeyboardShortcuts() {
    document.addEventListener('keydown', (e) => {
        if ((e.metaKey || e.ctrlKey) && e.key === 'k') {
            e.preventDefault();
            const modalSearch = document.getElementById('modal-search');
            if (modalSearch?.classList.contains('show')) {
                modalSearch.classList.remove('show');
            } else {
                modalSearch?.classList.add('show');
                setTimeout(() => document.getElementById('search-modal-input')?.focus(), 50);
            }
        }
        if (e.key === 'Escape') {
            document.querySelectorAll('.modal-backdrop.show').forEach(modal => {
                modal.classList.remove('show');
            });
            closeAllDropdowns();
        }
    });
}

// 25. Toast Helper
function showToast(message) {
    const container = document.getElementById('toast-container');
    if (!container) return;

    const toast = document.createElement('div');
    toast.className = 'toast-item';
    toast.innerHTML = `<span>${message}</span>`;

    container.appendChild(toast);

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateY(12px)';
        toast.style.transition = 'all 0.25s ease';
        setTimeout(() => toast.remove(), 250);
    }, 3000);
}

// 26. Live Data Fetching
async function fetchDashboardData() {
    try {
        const overview = await dashboardApi.getOverview();
        if (overview && overview.data) {
            const data = overview.data;
            if (data.summary) {
                if (data.summary.totalApplications !== undefined) {
                    const totalElem = document.getElementById('val-total-apps');
                    if (totalElem) totalElem.textContent = data.summary.totalApplications;
                }
                if (data.summary.activeInterviews !== undefined) {
                    const activeElem = document.getElementById('val-active-interviews');
                    if (activeElem) activeElem.textContent = data.summary.activeInterviews;
                }
                if (data.summary.responseRate !== undefined) {
                    const respElem = document.getElementById('val-response-rate');
                    if (respElem) respElem.textContent = `${Math.round(data.summary.responseRate)}%`;
                }
                if (data.summary.offersReceived !== undefined) {
                    const offerElem = document.getElementById('val-offers-received');
                    if (offerElem) offerElem.textContent = data.summary.offersReceived;
                }
            }
        }
    } catch {
        // Fallback state loaded natively
    }
}

// Application Detail Modal Data & Functions
let currentModalAppList = [
    { company: 'Google', role: 'Software Engineer', location: 'Bangalore, India', status: 'Applied', timeAgo: '2 days ago', date: 'May 28, 2025', source: 'Company Website', link: 'https://careers.google.com/jobs/123456', desc: 'Build for everyone. At Google, we solve real-world problems at scale. As a Software Engineer, you will work with a talented team to design, build, and improve products used by billions of people worldwide.' },
    { company: 'Microsoft', role: 'Backend Developer', location: 'Hyderabad, India', status: 'Screening', timeAgo: '5 days ago', date: 'May 24, 2025', source: 'LinkedIn', link: 'https://careers.microsoft.com/jobs/7890', desc: 'Join Microsoft Cloud & AI team. Architect and build scalable cloud backends, microservices, and distributed real-time platforms.' },
    { company: 'Amazon', role: 'SDE II', location: 'Bangalore, India', status: 'Interview', timeAgo: '7 days ago', date: 'May 22, 2025', source: 'Company Website', link: 'https://amazon.jobs/1010', desc: 'Amazon Consumer Technology team is hiring SDE II. Drive end-to-end service design, high-availability architecture, and automated deployments.' },
    { company: 'Deloitte', role: 'Consultant', location: 'Gurgaon, India', status: 'Screening', timeAgo: '3 days in stage', date: 'May 20, 2025', source: 'Naukri', link: 'https://deloitte.com/careers', desc: 'Technology Consulting practice. Work with global enterprise clients to digitally transform IT strategies and enterprise architectures.' },
    { company: 'Infosys', role: 'System Engineer', location: 'Mysore, India', status: 'Screening', timeAgo: '5 days in stage', date: 'May 18, 2025', source: 'Naukri', link: 'https://infosys.com/careers', desc: 'Engage in enterprise software development, testing automation, and cloud migration initiatives.' },
    { company: 'Zoho', role: 'Full Stack Developer', location: 'Chennai, India', status: 'Screening', timeAgo: '6 days in stage', date: 'May 17, 2025', source: 'Company Website', link: 'https://zoho.com/careers', desc: 'Build SaaS products for millions of businesses worldwide using Java, JS, and modern frontend frameworks.' }
];

let currentModalAppIndex = 0;

function openAppDetailsModalByData(appObj) {
    const modal = document.getElementById('modal-view-app-details');
    if (!modal) return;

    if (appObj && appObj.company) {
        const foundIdx = currentModalAppList.findIndex(a => a.company.toLowerCase() === appObj.company.toLowerCase());
        if (foundIdx !== -1) {
            currentModalAppIndex = foundIdx;
            currentModalAppList[foundIdx] = { ...currentModalAppList[foundIdx], ...appObj };
            appObj = currentModalAppList[foundIdx];
        } else {
            currentModalAppList.push(appObj);
            currentModalAppIndex = currentModalAppList.length - 1;
        }
    }

    renderAppDetailsModalContent(appObj || currentModalAppList[currentModalAppIndex]);
    modal.classList.add('show');
}

function renderAppDetailsModalContent(appObj) {
    if (!appObj) return;

    const company = appObj.company || 'Google';
    const role = appObj.role || 'Software Engineer';
    const location = appObj.location || 'Bangalore, India';
    const status = appObj.status || 'Applied';
    const timeAgo = appObj.timeAgo || '2 days ago';
    const rawDate = appObj.date || 'May 28, 2025';
    const source = appObj.source || 'Company Website';
    const link = appObj.link || `https://careers.${company.toLowerCase().replace(/\s+/g, '')}.com/jobs/123456`;
    const desc = appObj.desc || `Build for everyone. At ${company}, we solve real-world problems at scale. As a ${role}, you will work with a talented team to design, build, and improve products.`;

    // Clean duplicate prefixes from date string
    const cleanDate = rawDate.replace(/^(Applied on|Offered on|Screening on|Interview on|Hired on)\s*/i, '').trim();

    const companyEl = document.getElementById('modal-app-company');
    const roleEl = document.getElementById('modal-app-role');
    const statusTextEl = document.getElementById('modal-app-status-text');
    const statusTimeEl = document.getElementById('modal-app-status-time');
    const statusPill = document.getElementById('modal-app-status-pill');
    const appliedDateEl = document.getElementById('modal-app-applied-date');
    const locationEl = document.getElementById('modal-app-location');
    const sourceLinkEl = document.getElementById('modal-app-source-link');
    const linkedinLinkEl = document.getElementById('modal-app-linkedin-link');
    const logoBox = document.getElementById('modal-app-logo-box');

    const detailsPos = document.getElementById('modal-app-details-position');
    const detailsLoc = document.getElementById('modal-app-details-location');
    const detailsSrc = document.getElementById('modal-app-details-source');
    const detailsApp = document.getElementById('modal-app-details-applied');
    const detailsLink = document.getElementById('modal-app-details-joblink');
    const detailsDesc = document.getElementById('modal-app-details-desc');
    const btnViewJobDesc = document.getElementById('btn-modal-view-job-desc');

    const sidebarLogo = document.getElementById('sidebar-company-logo-icon');
    const sidebarCompName = document.getElementById('sidebar-company-name');
    const sidebarCompUrl = document.getElementById('sidebar-company-url');
    const sidebarCompTagline = document.getElementById('sidebar-company-tagline');
    const sidebarCompLinkedin = document.getElementById('sidebar-company-linkedin');

    if (companyEl) companyEl.textContent = company;
    if (roleEl) roleEl.textContent = role;
    if (statusTextEl) statusTextEl.textContent = status;
    if (statusTimeEl) statusTimeEl.textContent = timeAgo;

    // Status colors
    if (statusPill) {
        const sLower = status.toLowerCase();
        let bg = '#EFF6FF', textCol = '#2563EB', dotCol = '#2563EB';
        if (sLower.includes('offer')) { bg = '#DCFCE7'; textCol = '#15803D'; dotCol = '#15803D'; }
        else if (sLower.includes('interview')) { bg = '#F3E8FF'; textCol = '#7C3AED'; dotCol = '#7C3AED'; }
        else if (sLower.includes('screen')) { bg = '#FEF3C7'; textCol = '#D97706'; dotCol = '#D97706'; }
        else if (sLower.includes('hire')) { bg = '#D1FAE5'; textCol = '#059669'; dotCol = '#059669'; }
        else if (sLower.includes('reject')) { bg = '#FEE2E2'; textCol = '#DC2626'; dotCol = '#DC2626'; }

        statusPill.style.background = bg;
        statusPill.style.color = textCol;
        const dot = statusPill.querySelector('span');
        if (dot) dot.style.background = dotCol;
    }

    if (appliedDateEl) appliedDateEl.textContent = `📅 Applied on ${cleanDate}`;
    if (locationEl) locationEl.textContent = `📍 ${location}`;
    if (sourceLinkEl) {
        sourceLinkEl.textContent = `🌐 ${source}`;
        sourceLinkEl.href = link;
    }
    if (linkedinLinkEl) {
        linkedinLinkEl.href = `https://linkedin.com/company/${company.toLowerCase().replace(/\s+/g, '')}`;
        linkedinLinkEl.textContent = `in LinkedIn`;
    }

    const cLower = company.toLowerCase();
    let bgCol = '#2563EB';
    if (cLower.includes('google')) bgCol = '#EA4335';
    else if (cLower.includes('microsoft')) bgCol = '#00A4EF';
    else if (cLower.includes('amazon')) bgCol = '#FF9900';
    else if (cLower.includes('deloitte')) bgCol = '#86BC25';

    if (logoBox) {
        logoBox.textContent = company.charAt(0).toUpperCase();
        logoBox.style.background = bgCol;
    }
    if (sidebarLogo) {
        sidebarLogo.textContent = company.charAt(0).toUpperCase();
        sidebarLogo.style.background = bgCol;
    }

    if (detailsPos) detailsPos.textContent = role;
    if (detailsLoc) detailsLoc.textContent = `📍 ${location}`;
    if (detailsSrc) detailsSrc.textContent = `🌐 ${source}`;
    if (detailsApp) detailsApp.innerHTML = `${cleanDate} <small style="color:#64748B;">(${timeAgo})</small>`;
    if (detailsLink) {
        detailsLink.textContent = `${link} ↗`;
        detailsLink.href = link;
    }
    if (detailsDesc) detailsDesc.textContent = desc;
    if (btnViewJobDesc) btnViewJobDesc.href = link;

    const stageBadge = document.getElementById('modal-app-stage-badge');
    if (stageBadge) {
        stageBadge.textContent = `Current Stage: ${status}`;
    }

    // Dynamic Stepper progress logic
    const sLower = status.toLowerCase();
    let activeIdx = 0;
    if (sLower.includes('screen')) activeIdx = 1;
    else if (sLower.includes('interview')) activeIdx = 2;
    else if (sLower.includes('offer')) activeIdx = 3;
    else if (sLower.includes('hire')) activeIdx = 4;

    const fillLine = document.getElementById('modal-app-stepper-line-fill');
    if (fillLine) {
        const pct = (activeIdx / 4) * 82;
        fillLine.style.width = `${pct}%`;
    }

    const stepElements = document.querySelectorAll('#modal-app-stepper-container .stepper-step');
    stepElements.forEach((stepEl, idx) => {
        const node = stepEl.querySelector('.step-node');
        const label = stepEl.querySelector('.step-label');
        if (!node) return;

        if (idx <= activeIdx) {
            node.style.background = '#2563EB';
            node.style.border = 'none';
            node.style.color = '#FFFFFF';
            node.textContent = '✓';
            if (idx === activeIdx) {
                node.style.boxShadow = '0 0 0 3px rgba(37, 99, 235, 0.25)';
            } else {
                node.style.boxShadow = 'none';
            }
            if (label) {
                label.style.fontWeight = '700';
                label.style.color = '#0F172A';
            }
        } else {
            node.style.background = '#F1F5F9';
            node.style.border = '2px solid #CBD5E1';
            node.style.color = '#94A3B8';
            node.style.boxShadow = 'none';
            node.textContent = `${idx + 1}`;
            if (label) {
                label.style.fontWeight = '500';
                label.style.color = '#64748B';
            }
        }
    });

    if (sidebarCompName) sidebarCompName.textContent = company;
    if (sidebarCompTagline) {
        const taglines = {
            google: "Organize the world's information and make it universally accessible.",
            microsoft: "Empower every person and every organization on the planet to achieve more.",
            amazon: "Earth's most customer-centric company and leading cloud provider.",
            deloitte: "Global leader in professional services and technology consulting.",
            infosys: "Navigate your next with agile digital & cloud solutions.",
            zoho: "Your life's work powered by enterprise cloud software."
        };
        const key = company.toLowerCase().split(' ')[0];
        sidebarCompTagline.textContent = taglines[key] || `${company} — Leading enterprise organization.`;
    }
    if (sidebarCompUrl) {
        const domain = company.toLowerCase().replace(/\s+/g, '');
        sidebarCompUrl.textContent = `🌐 https://www.${domain}.com`;
        sidebarCompUrl.href = `https://www.${domain}.com`;
    }
    if (sidebarCompLinkedin) {
        const domain = company.toLowerCase().replace(/\s+/g, '');
        sidebarCompLinkedin.href = `https://linkedin.com/company/${domain}`;
        sidebarCompLinkedin.textContent = `in https://linkedin.com/company/${domain}`;
    }
}

// 27. Pipeline (Kanban) Board Handlers & Interactivity
function initPipelineKanban() {
    // Top Filter & Customize Buttons
    const btnPipelineFilters = document.getElementById('btn-pipeline-filters');
    const btnPipelineCustomize = document.getElementById('btn-pipeline-customize');

    if (btnPipelineFilters) {
        btnPipelineFilters.addEventListener('click', () => {
            document.getElementById('modal-table-filters')?.classList.add('show');
        });
    }

    if (btnPipelineCustomize) {
        btnPipelineCustomize.addEventListener('click', (e) => {
            e.stopPropagation();
            document.getElementById('modal-customize-pipeline')?.classList.add('show');
        });
    }

    const modalCustomize = document.getElementById('modal-customize-pipeline');
    const btnCloseCustomize = document.getElementById('btn-close-customize-modal');
    const btnResetCustomize = document.getElementById('btn-reset-customize');
    const btnSaveCustomize = document.getElementById('btn-save-customize');

    const closeCustomizeModal = () => modalCustomize?.classList.remove('show');

    btnCloseCustomize?.addEventListener('click', closeCustomizeModal);

    // View Options Switcher
    const optKanban = document.getElementById('opt-view-kanban');
    const optList = document.getElementById('opt-view-list');

    if (optKanban && optList) {
        optKanban.addEventListener('click', () => {
            optKanban.style.background = '#EFF6FF';
            optKanban.style.borderColor = '#2563EB';
            optList.style.background = '#FFFFFF';
            optList.style.borderColor = '#E2E8F0';
            showToast('Switched view mode to Kanban Board 📌');
        });

        optList.addEventListener('click', () => {
            optList.style.background = '#EFF6FF';
            optList.style.borderColor = '#2563EB';
            optKanban.style.background = '#FFFFFF';
            optKanban.style.borderColor = '#E2E8F0';
            closeCustomizeModal();
            window.location.hash = '#applications';
            showToast('Switched view mode to Applications List 📋');
        });
    }

    // Stage Visibility Checkboxes (Live Toggle Columns)
    document.querySelectorAll('#modal-customize-pipeline .stage-toggle-input').forEach(chk => {
        chk.addEventListener('change', () => {
            const stageName = chk.getAttribute('data-stage-name');
            const columns = document.querySelectorAll('#section-pipeline .kanban-column');
            columns.forEach(col => {
                const title = col.querySelector('h3')?.textContent.trim();
                if (title === stageName) {
                    col.style.display = chk.checked ? '' : 'none';
                }
            });
            showToast(`${stageName} stage ${chk.checked ? 'shown' : 'hidden'} 🎯`);
        });
    });

    // Modal: Add New Stage UI & Functional Column Creation
    const modalAddStage = document.getElementById('modal-add-stage');
    const btnCloseAddStage = document.getElementById('btn-close-add-stage-modal');
    const btnCancelAddStage = document.getElementById('btn-cancel-add-stage');
    const formAddStage = document.getElementById('form-add-new-stage');

    const closeAddStageModal = () => {
        modalAddStage?.classList.remove('show');
        if (formAddStage) formAddStage.reset();
    };

    btnCloseAddStage?.addEventListener('click', closeAddStageModal);
    btnCancelAddStage?.addEventListener('click', closeAddStageModal);

    let selectedEmoji = '💻';
    document.querySelectorAll('#emoji-picker-container .btn-emoji-opt').forEach(btn => {
        btn.addEventListener('click', () => {
            document.querySelectorAll('#emoji-picker-container .btn-emoji-opt').forEach(b => {
                b.style.border = '1px solid #E2E8F0';
                b.style.background = '#FFFFFF';
            });
            btn.style.border = '1.5px solid #2563EB';
            btn.style.background = '#EFF6FF';
            selectedEmoji = btn.getAttribute('data-emoji') || '💻';
        });
    });

    const btnAddNewStage = document.getElementById('btn-add-new-stage');
    btnAddNewStage?.addEventListener('click', (e) => {
        e.stopPropagation();
        modalAddStage?.classList.add('show');
    });

    formAddStage?.addEventListener('submit', (e) => {
        e.preventDefault();
        const stageNameInput = document.getElementById('new-stage-name-input');
        const stageName = stageNameInput?.value.trim();

        if (!stageName) return;

        // 1. Create stage row in Manage Stages list inside Customize Pipeline modal
        const stageListContainers = document.querySelectorAll('#modal-customize-pipeline div');
        let stageListContainer = null;
        stageListContainers.forEach(div => {
            if (div.children.length > 3 && div.querySelector('.stage-toggle-input')) {
                stageListContainer = div;
            }
        });

        if (stageListContainer) {
            const newRow = document.createElement('div');
            newRow.style.cssText = 'display: flex; align-items: center; justify-content: space-between; padding: 8px 10px; background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px; margin-top: 8px;';
            newRow.innerHTML = `
                <div style="display: flex; align-items: center; gap: 8px;">
                    <span style="color: #94A3B8; cursor: grab; font-size: 14px;">:::</span>
                    <span style="font-size: 14px;">${selectedEmoji}</span>
                    <span style="font-size: 0.8125rem; font-weight: 600; color: #0F172A;">${stageName}</span>
                </div>
                <div style="display: flex; align-items: center; gap: 10px;">
                    <span style="font-size: 0.75rem; color: #64748B;">0</span>
                    <input type="checkbox" class="stage-toggle-input" data-stage-name="${stageName}" checked style="accent-color: #2563EB;">
                    <span style="color: #94A3B8; cursor: pointer; font-size: 14px;">⋮</span>
                </div>
            `;
            stageListContainer.appendChild(newRow);

            newRow.querySelector('.stage-toggle-input').addEventListener('change', (ev) => {
                const col = document.querySelector(`.kanban-column[data-stage="${stageName}"]`);
                if (col) col.style.display = ev.target.checked ? '' : 'none';
            });
        }

        // 2. Insert new column into Kanban Board Grid
        const kanbanGrid = document.querySelector('.kanban-board-grid');
        if (kanbanGrid) {
            const newCol = document.createElement('div');
            newCol.className = 'kanban-column';
            newCol.setAttribute('data-stage', stageName);
            newCol.style.cssText = 'position: relative; overflow: visible !important;';
            newCol.innerHTML = `
                <div class="kanban-column-header">
                    <div class="column-header-left">
                        <span class="column-stage-dot" style="background:#3B82F6;"></span>
                        <h3>${stageName}</h3>
                        <span class="column-count-badge">0</span>
                    </div>
                    <button type="button" class="btn-action-icon" title="Stage options">⋮</button>
                </div>
                <button type="button" class="btn-kanban-add-app" data-default-status="${stageName}">+ Add Application</button>
                <div class="kanban-cards-stack">
                    <div style="border: 2px dashed #E2E8F0; border-radius: 10px; padding: 24px; text-align: center; color: #94A3B8; font-size: 0.78125rem;">
                        No applications yet in this stage
                    </div>
                </div>
            `;
            kanbanGrid.appendChild(newCol);

            // Wire up + Add Application button inside the new column
            newCol.querySelector('.btn-kanban-add-app')?.addEventListener('click', (ev) => {
                ev.stopPropagation();
                const statusSelect = document.getElementById('app-status');
                if (statusSelect) statusSelect.value = stageName;
                document.getElementById('modal-add-app')?.classList.add('show');
            });
        }

        closeAddStageModal();
        showToast(`New stage "${stageName}" added to your pipeline! 🚀`);
    });

    // Card Info Checkboxes (Live Toggle Card Elements)
    const chkLogo = document.getElementById('chk-card-logo');
    const chkRole = document.getElementById('chk-card-role');
    const chkDate = document.getElementById('chk-card-date');
    const chkTime = document.getElementById('chk-card-time');
    const chkNext = document.getElementById('chk-card-next');
    const chkCount = document.getElementById('chk-setting-count');

    chkLogo?.addEventListener('change', () => {
        document.querySelectorAll('.app-company-logo').forEach(el => el.style.display = chkLogo.checked ? '' : 'none');
    });
    chkRole?.addEventListener('change', () => {
        document.querySelectorAll('.kanban-role-title').forEach(el => el.style.display = chkRole.checked ? '' : 'none');
    });
    chkDate?.addEventListener('change', () => {
        document.querySelectorAll('.kanban-card-meta').forEach(el => el.style.display = chkDate.checked ? '' : 'none');
    });
    chkTime?.addEventListener('change', () => {
        document.querySelectorAll('.kanban-time-pill').forEach(el => el.style.display = chkTime.checked ? '' : 'none');
    });
    chkNext?.addEventListener('change', () => {
        document.querySelectorAll('.kanban-card-next-step').forEach(el => el.style.display = chkNext.checked ? '' : 'none');
    });
    chkCount?.addEventListener('change', () => {
        document.querySelectorAll('.column-count-badge').forEach(el => el.style.display = chkCount.checked ? '' : 'none');
    });

    // Save & Reset Buttons
    btnResetCustomize?.addEventListener('click', () => {
        document.querySelectorAll('#modal-customize-pipeline input[type="checkbox"]').forEach(c => {
            c.checked = true;
            c.dispatchEvent(new Event('change'));
        });
        showToast('Pipeline layout reset to default settings 🔄');
        closeCustomizeModal();
    });

    btnSaveCustomize?.addEventListener('click', () => {
        showToast('Pipeline customization saved successfully! ⚙️');
        closeCustomizeModal();
    });

    // ==========================================
    // KANBAN DRAG & DROP WITH CONFIRMATION MODAL
    // ==========================================
    let draggedCard = null;
    let sourceColumn = null;
    let targetColumn = null;

    const modalMoveStage = document.getElementById('modal-confirm-move-stage');
    const btnCloseMoveStage = document.getElementById('btn-close-move-stage-modal');
    const btnCancelMoveStage = document.getElementById('btn-cancel-move-stage');
    const btnConfirmMoveStage = document.getElementById('btn-confirm-move-stage');

    const closeMoveStageModal = () => {
        modalMoveStage?.classList.remove('show');
        if (draggedCard) draggedCard.classList.remove('dragging');
        draggedCard = null;
        sourceColumn = null;
        targetColumn = null;
    };

    btnCloseMoveStage?.addEventListener('click', closeMoveStageModal);
    btnCancelMoveStage?.addEventListener('click', closeMoveStageModal);

    btnConfirmMoveStage?.addEventListener('click', () => {
        if (!draggedCard || !sourceColumn || !targetColumn) return;

        const targetStack = targetColumn.querySelector('.kanban-cards-stack');
        if (targetStack) {
            const emptyPlaceholder = targetStack.querySelector('div[style*="border: 2px dashed"]');
            if (emptyPlaceholder) emptyPlaceholder.remove();

            targetStack.appendChild(draggedCard);

            const srcBadge = sourceColumn.querySelector('.column-count-badge');
            if (srcBadge) {
                const count = Math.max(0, (parseInt(srcBadge.textContent) || 1) - 1);
                srcBadge.textContent = count;
            }

            const targetBadge = targetColumn.querySelector('.column-count-badge');
            if (targetBadge) {
                const count = (parseInt(targetBadge.textContent) || 0) + 1;
                targetBadge.textContent = count;
            }

            const companyName = draggedCard.querySelector('.company-cell-name')?.textContent.trim() || 'Application';
            const toStageName = targetColumn.querySelector('h3')?.textContent.trim() || 'target stage';
            const toStageLower = toStageName.toLowerCase();

            closeMoveStageModal();

            // Trigger Celebration vs Motivation Popups based on stage type
            setTimeout(() => {
                if (toStageLower.includes('reject') || toStageLower.includes('no response') || toStageLower.includes('not a fit')) {
                    openMotivationModal(companyName, toStageName);
                } else {
                    openCelebrationModal(companyName, toStageName);
                }
            }, 200);
        } else {
            closeMoveStageModal();
        }
    });

    // Celebration & Motivation Popups
    function openCelebrationModal(companyName, stageName) {
        const modal = document.getElementById('modal-move-celebration');
        const titleEl = document.getElementById('celebration-title');
        const msgEl = document.getElementById('celebration-message');

        if (titleEl) titleEl.textContent = `Congrats! ${companyName} Moved Forward! 🚀`;
        if (msgEl) msgEl.textContent = `Your application for ${companyName} is now in the ${stageName} stage. Keep up the momentum!`;

        if (modal) {
            modal.classList.add('show');
            document.body.style.overflow = 'hidden';
        }
    }

    function openMotivationModal(companyName, stageName) {
        const modal = document.getElementById('modal-move-motivation');
        const titleEl = document.getElementById('motivation-title');
        const msgEl = document.getElementById('motivation-message');
        const quoteEl = document.getElementById('motivation-quote');

        const quotes = [
            `"Failure is simply the opportunity to begin again, this time more intelligently." — Henry Ford`,
            `"Every 'No' brings you one step closer to the right 'Yes!' Keep applying!"`,
            `"Your dream job is out there waiting for you. Stay persistent and stay positive!"`,
            `"Success is not final, failure is not fatal: it is the courage to continue that counts." — Winston Churchill`
        ];
        const randomQuote = quotes[Math.floor(Math.random() * quotes.length)];

        if (titleEl) titleEl.textContent = `Keep Going! The Right Fit is Ahead! 💪`;
        if (msgEl) msgEl.textContent = `Moving ${companyName} to ${stageName} is part of the process. Every application gives you clarity and experience.`;
        if (quoteEl) quoteEl.textContent = randomQuote;

        if (modal) {
            modal.classList.add('show');
            document.body.style.overflow = 'hidden';
        }
    }

    // Modal Close Triggers
    const modalCeleb = document.getElementById('modal-move-celebration');
    const modalMotiv = document.getElementById('modal-move-motivation');

    document.getElementById('btn-close-celebration')?.addEventListener('click', () => {
        modalCeleb?.classList.remove('show');
        document.body.style.overflow = '';
    });

    document.getElementById('btn-close-motivation')?.addEventListener('click', () => {
        modalMotiv?.classList.remove('show');
        document.body.style.overflow = '';
    });

    modalCeleb?.addEventListener('click', (e) => {
        if (e.target === modalCeleb) {
            modalCeleb.classList.remove('show');
            document.body.style.overflow = '';
        }
    });

    modalMotiv?.addEventListener('click', (e) => {
        if (e.target === modalMotiv) {
            modalMotiv.classList.remove('show');
            document.body.style.overflow = '';
        }
    });

    function initKanbanDragAndDrop() {
        const cards = document.querySelectorAll('#section-pipeline .kanban-card-box');
        const columns = document.querySelectorAll('#section-pipeline .kanban-column');

        cards.forEach(card => {
            card.setAttribute('draggable', 'true');

            card.addEventListener('dragstart', (e) => {
                draggedCard = card;
                sourceColumn = card.closest('.kanban-column');
                card.classList.add('dragging');
                e.dataTransfer.setData('text/plain', '');
                e.dataTransfer.effectAllowed = 'move';
            });

            card.addEventListener('dragend', () => {
                card.classList.remove('dragging');
                document.querySelectorAll('.kanban-cards-stack').forEach(s => s.classList.remove('drag-over'));
            });
        });

        columns.forEach(col => {
            const stack = col.querySelector('.kanban-cards-stack');
            if (!stack) return;

            stack.addEventListener('dragover', (e) => {
                e.preventDefault();
                e.dataTransfer.dropEffect = 'move';
                stack.classList.add('drag-over');
            });

            stack.addEventListener('dragleave', () => {
                stack.classList.remove('drag-over');
            });

            stack.addEventListener('drop', (e) => {
                e.preventDefault();
                stack.classList.remove('drag-over');

                if (!draggedCard) return;

                targetColumn = col;

                if (sourceColumn === targetColumn) {
                    return;
                }

                const companyName = draggedCard.querySelector('.company-cell-name')?.textContent.trim() || 'Application';
                const roleName = draggedCard.querySelector('.kanban-role-title')?.textContent.trim() || 'Position';
                const fromStageName = sourceColumn?.querySelector('h3')?.textContent.trim() || 'Current Stage';
                const toStageName = targetColumn?.querySelector('h3')?.textContent.trim() || 'Target Stage';

                const companyEl = document.getElementById('move-card-company');
                const roleEl = document.getElementById('move-card-role');
                const fromEl = document.getElementById('move-card-from-stage');
                const toEl = document.getElementById('move-card-to-stage');

                if (companyEl) companyEl.textContent = companyName;
                if (roleEl) roleEl.textContent = roleName;
                if (fromEl) fromEl.textContent = fromStageName;
                if (toEl) toEl.textContent = toStageName;

                modalMoveStage?.classList.add('show');
            });
        });
    }

    initKanbanDragAndDrop();

    // Add application buttons in kanban columns with default status prefill
    document.querySelectorAll('.btn-kanban-add-app').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const defaultStatus = btn.getAttribute('data-default-status');
            const statusSelect = document.getElementById('app-status');
            if (statusSelect && defaultStatus) {
                statusSelect.value = defaultStatus;
            }
            document.getElementById('modal-add-app')?.classList.add('show');
        });
    });

    // Modal: Stage More Applications Pop-up Hover
    const modalMoreApps = document.getElementById('modal-more-applications');
    const btnCloseMoreApps = document.getElementById('btn-close-more-apps-modal');
    const btnCloseMoreAppsBanner = document.getElementById('btn-close-more-apps-banner');

    const closeMoreAppsModal = () => modalMoreApps?.classList.remove('show');

    btnCloseMoreApps?.addEventListener('click', closeMoreAppsModal);
    btnCloseMoreAppsBanner?.addEventListener('click', closeMoreAppsModal);

    // Load more applications buttons in columns
    document.querySelectorAll('.btn-kanban-more-apps').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const col = btn.closest('.kanban-column');
            const colTitle = col?.querySelector('h3')?.textContent.trim() || 'Applied';
            const colBadge = col?.querySelector('.column-count-badge')?.textContent.trim() || '12';

            const titleEl = document.getElementById('more-apps-modal-title');
            const countEl = document.getElementById('more-apps-modal-count');
            const subtitleEl = document.getElementById('more-apps-modal-subtitle');
            const paginationEl = document.getElementById('more-apps-pagination-text');

            if (titleEl && titleEl.firstChild) titleEl.firstChild.textContent = `${colTitle} Applications `;
            if (countEl) countEl.textContent = `(${colBadge})`;
            if (subtitleEl) subtitleEl.textContent = `All applications in the ${colTitle} stage`;
            if (paginationEl) paginationEl.textContent = `Showing 1 to ${Math.min(parseInt(colBadge) || 10, 10)} of ${colBadge} applications`;

            modalMoreApps?.classList.add('show');
        });
    });

    // Pipeline Insights "View now →" Button Handler for At-Risk Applications
    document.getElementById('btn-pipeline-view-at-risk')?.addEventListener('click', (e) => {
        e.preventDefault();
        e.stopPropagation();

        const titleEl = document.getElementById('more-apps-modal-title');
        const countEl = document.getElementById('more-apps-modal-count');
        const subtitleEl = document.getElementById('more-apps-modal-subtitle');
        const paginationEl = document.getElementById('more-apps-pagination-text');

        if (titleEl && titleEl.firstChild) titleEl.firstChild.textContent = 'At Risk Applications ';
        if (countEl) countEl.textContent = '(3)';
        if (subtitleEl) subtitleEl.textContent = 'Applications with no updates or response for 14+ days';
        if (paginationEl) paginationEl.textContent = 'Showing 1 to 3 of 3 applications';

        modalMoreApps?.classList.add('show');
    });

    // Table row three-dots dropdown action listener for More Applications modal
    document.addEventListener('click', (e) => {
        const btnThreeDots = e.target.closest('.btn-more-app-row-three-dots');
        if (btnThreeDots) {
            e.preventDefault();
            e.stopPropagation();

            const tr = btnThreeDots.closest('tr');
            const companyName = tr?.querySelector('strong')?.textContent.trim() || btnThreeDots.getAttribute('data-company') || 'Google';
            const roleName = tr?.querySelector('span')?.textContent.trim() || 'Software Engineer';
            const container = btnThreeDots.parentElement;

            // Remove existing menus
            document.querySelectorAll('.more-app-row-dropdown-menu').forEach(m => m.remove());

            const menu = document.createElement('div');
            menu.className = 'row-actions-dropdown more-app-row-dropdown-menu';
            menu.style.position = 'absolute';
            menu.style.right = '0';
            menu.style.top = '34px';
            menu.style.zIndex = '99999';
            menu.style.background = '#FFFFFF';
            menu.style.border = '1px solid #E2E8F0';
            menu.style.borderRadius = '10px';
            menu.style.boxShadow = '0 12px 30px rgba(15,23,42,0.18)';
            menu.style.width = '175px';
            menu.style.padding = '6px';

            menu.innerHTML = `
                <button type="button" class="opt-row-view-details" style="width:100%; text-align:left; padding:8px 10px; background:none; border:none; border-radius:6px; font-size:12px; font-weight:600; color:#334155; cursor:pointer; display:flex; align-items:center; gap:8px;">👁️ View Details</button>
                <button type="button" class="opt-row-edit" style="width:100%; text-align:left; padding:8px 10px; background:none; border:none; border-radius:6px; font-size:12px; font-weight:600; color:#334155; cursor:pointer; display:flex; align-items:center; gap:8px;">✏️ Edit Application</button>
                <button type="button" class="opt-row-schedule" style="width:100%; text-align:left; padding:8px 10px; background:none; border:none; border-radius:6px; font-size:12px; font-weight:600; color:#334155; cursor:pointer; display:flex; align-items:center; gap:8px;">📅 Schedule Interview</button>
                <button type="button" class="opt-row-note" style="width:100%; text-align:left; padding:8px 10px; background:none; border:none; border-radius:6px; font-size:12px; font-weight:600; color:#334155; cursor:pointer; display:flex; align-items:center; gap:8px;">📝 Add Note</button>
                <button type="button" class="opt-row-doc" style="width:100%; text-align:left; padding:8px 10px; background:none; border:none; border-radius:6px; font-size:12px; font-weight:600; color:#334155; cursor:pointer; display:flex; align-items:center; gap:8px;">📁 Upload Doc</button>
                <div style="border-top:1px solid #F1F5F9; margin:4px 0;"></div>
                <button type="button" class="opt-row-delete" style="width:100%; text-align:left; padding:8px 10px; background:none; border:none; border-radius:6px; font-size:12px; font-weight:700; color:#DC2626; cursor:pointer; display:flex; align-items:center; gap:8px;">🗑️ Delete App</button>
            `;

            if (container) {
                container.style.position = 'relative';
                container.appendChild(menu);
            }

            menu.querySelector('.opt-row-view-details')?.addEventListener('click', (ev) => {
                ev.stopPropagation();
                menu.remove();
                closeMoreAppsModal();
                openAppDetailsModalByData({ company: companyName, role: roleName, location: 'Bangalore, India', status: 'Applied', timeAgo: '2 days ago', date: 'May 28, 2025', source: 'Company Website' });
            });

            menu.querySelector('.opt-row-edit')?.addEventListener('click', (ev) => {
                ev.stopPropagation();
                menu.remove();
                document.getElementById('modal-edit-app')?.classList.add('show');
            });

            menu.querySelector('.opt-row-schedule')?.addEventListener('click', (ev) => {
                ev.stopPropagation();
                menu.remove();
                document.getElementById('modal-schedule-interview')?.classList.add('show');
            });

            menu.querySelector('.opt-row-note')?.addEventListener('click', (ev) => {
                ev.stopPropagation();
                menu.remove();
                document.getElementById('modal-add-note')?.classList.add('show');
            });

            menu.querySelector('.opt-row-doc')?.addEventListener('click', (ev) => {
                ev.stopPropagation();
                menu.remove();
                document.getElementById('modal-upload-doc')?.classList.add('show');
            });

            menu.querySelector('.opt-row-delete')?.addEventListener('click', (ev) => {
                ev.stopPropagation();
                menu.remove();
                const targetComp = document.getElementById('delete-target-company');
                if (targetComp) targetComp.textContent = companyName;
                document.getElementById('modal-confirm-delete')?.classList.add('show');
            });
            return;
        }
    });

    // Search Filter for More Applications Modal Table
    const moreAppsSearch = document.getElementById('more-apps-search-input');
    const moreAppsSort = document.getElementById('more-apps-sort-select');
    const btnMoreAppsFilter = document.getElementById('btn-more-apps-filter');

    if (moreAppsSearch) {
        moreAppsSearch.addEventListener('input', () => {
            const query = moreAppsSearch.value.toLowerCase().trim();
            const rows = document.querySelectorAll('#more-apps-table-body tr');
            let visibleCount = 0;

            rows.forEach(row => {
                const text = row.textContent.toLowerCase();
                if (text.includes(query)) {
                    row.style.display = '';
                    visibleCount++;
                } else {
                    row.style.display = 'none';
                }
            });

            const paginationText = document.getElementById('more-apps-pagination-text');
            if (paginationText) {
                paginationText.textContent = `Showing 1 to ${visibleCount} of ${rows.length} applications`;
            }
        });
    }

    if (moreAppsSort) {
        moreAppsSort.addEventListener('change', () => {
            const sortVal = moreAppsSort.value;
            const tableBody = document.getElementById('more-apps-table-body');
            if (!tableBody) return;

            const rows = Array.from(tableBody.querySelectorAll('tr'));
            rows.sort((a, b) => {
                const companyA = a.querySelector('strong')?.textContent.trim() || '';
                const companyB = b.querySelector('strong')?.textContent.trim() || '';
                const dateA = a.querySelectorAll('td')[1]?.querySelector('div')?.textContent.trim() || '';
                const dateB = b.querySelectorAll('td')[1]?.querySelector('div')?.textContent.trim() || '';

                if (sortVal === 'company') {
                    return companyA.localeCompare(companyB);
                } else if (sortVal === 'oldest') {
                    return new Date(dateA) - new Date(dateB);
                } else { // newest
                    return new Date(dateB) - new Date(dateA);
                }
            });

            rows.forEach(row => tableBody.appendChild(row));
            showToast(`Applications sorted by ${moreAppsSort.options[moreAppsSort.selectedIndex].text} 📶`);
        });
    }

    if (btnMoreAppsFilter) {
        btnMoreAppsFilter.addEventListener('click', (e) => {
            e.stopPropagation();
            document.getElementById('modal-table-filters')?.classList.add('show');
        });
    }

    // Column header 3-dots actions
    document.querySelectorAll('.kanban-column-header .btn-action-icon').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const col = btn.closest('.kanban-column');
            const colName = col?.querySelector('h3')?.textContent.trim() || 'Stage';
            showToast(`${colName} stage options: Add, Sort, Collapse ⚙️`);
        });
    });

    // Card 3-dots actions dropdown
    document.querySelectorAll('.kanban-card-box .btn-action-icon').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const card = btn.closest('.kanban-card-box');
            const companyName = card?.querySelector('.company-cell-name')?.textContent.trim() || 'Application';
            
            // Remove existing menus
            document.querySelectorAll('.kanban-card-dropdown-menu').forEach(m => m.remove());

            const menu = document.createElement('div');
            menu.className = 'row-actions-dropdown kanban-card-dropdown-menu';
            menu.style.position = 'absolute';
            menu.style.right = '10px';
            menu.style.top = '36px';
            menu.style.zIndex = '1000';
            menu.style.background = '#FFFFFF';
            menu.style.border = '1px solid #E2E8F0';
            menu.style.borderRadius = '8px';
            menu.style.boxShadow = '0 10px 25px rgba(0,0,0,0.15)';
            menu.style.width = '150px';
            menu.style.padding = '4px 0';

            menu.innerHTML = `
                <button type="button" class="dropdown-item opt-view-card-app" style="width:100%; text-align:left; padding:6px 12px; background:none; border:none; font-size:12px; cursor:pointer; display:flex; align-items:center; gap:6px;">👁️ View Details</button>
                <button type="button" class="dropdown-item opt-edit-card-app" style="width:100%; text-align:left; padding:6px 12px; background:none; border:none; font-size:12px; cursor:pointer; display:flex; align-items:center; gap:6px;">✏️ Edit</button>
                <button type="button" class="dropdown-item opt-schedule-card-app" style="width:100%; text-align:left; padding:6px 12px; background:none; border:none; font-size:12px; cursor:pointer; display:flex; align-items:center; gap:6px;">📅 Schedule</button>
                <button type="button" class="dropdown-item opt-delete-card-app" style="width:100%; text-align:left; padding:6px 12px; background:none; border:none; font-size:12px; color:#EF4444; cursor:pointer; display:flex; align-items:center; gap:6px;">🗑️ Delete</button>
            `;

            card.style.position = 'relative';
            card.appendChild(menu);

            menu.querySelector('.opt-view-card-app').addEventListener('click', (ev) => {
                ev.stopPropagation();
                menu.remove();
                openAppDetailsModalByData({
                    company: companyName,
                    role: card?.querySelector('.kanban-role-title')?.textContent.trim() || 'Software Engineer',
                    location: 'Bangalore, India',
                    status: card?.closest('.kanban-column')?.querySelector('h3')?.textContent.trim() || 'Applied',
                    timeAgo: card?.querySelector('.kanban-time-pill')?.textContent.trim() || '2 days ago',
                    date: 'May 28, 2025',
                    source: 'Company Website'
                });
            });
            menu.querySelector('.opt-edit-card-app').addEventListener('click', (ev) => {
                ev.stopPropagation();
                menu.remove();
                document.getElementById('modal-edit-app')?.classList.add('show');
            });
            menu.querySelector('.opt-schedule-card-app').addEventListener('click', (ev) => {
                ev.stopPropagation();
                menu.remove();
                document.getElementById('modal-schedule-interview')?.classList.add('show');
            });
            menu.querySelector('.opt-delete-card-app').addEventListener('click', (ev) => {
                ev.stopPropagation();
                menu.remove();
                const targetComp = document.getElementById('delete-target-company');
                if (targetComp) targetComp.textContent = companyName;
                document.getElementById('modal-confirm-delete')?.classList.add('show');
            });
        });
    });

    document.addEventListener('click', (e) => {
        if (!e.target.closest('.row-actions-dropdown') && !e.target.closest('.btn-action-icon') && !e.target.closest('#btn-modal-more-app-header')) {
            document.querySelectorAll('.row-actions-dropdown').forEach(m => m.remove());
        }
    });

    // Click on kanban cards to view app details popup modal
    document.addEventListener('click', (e) => {
        const kanbanCard = e.target.closest('#section-pipeline .kanban-card-box');
        if (kanbanCard && !e.target.closest('.btn-bookmark') && !e.target.closest('.btn-action-icon') && !e.target.closest('.row-actions-dropdown')) {
            const companyName = kanbanCard.querySelector('.company-cell-name')?.textContent.trim() || 'Google';
            const roleName = kanbanCard.querySelector('.kanban-role-title')?.textContent.trim() || 'Software Engineer';
            const dateMeta = kanbanCard.querySelector('.kanban-card-meta')?.textContent.trim() || 'Applied on May 28, 2025';
            const statusPill = kanbanCard.closest('.kanban-column')?.querySelector('h3')?.textContent.trim() || 'Applied';
            const timePill = kanbanCard.querySelector('.kanban-time-pill')?.textContent.trim() || '2 days ago';

            openAppDetailsModalByData({
                company: companyName,
                role: roleName,
                location: 'Bangalore, India',
                status: statusPill,
                timeAgo: timePill,
                date: dateMeta.replace('Applied on ', '').replace('Moved on ', ''),
                source: 'Company Website'
            });
        }
    });

    // View button inside More Applications table popup
    document.addEventListener('click', (e) => {
        const btnView = e.target.closest('.btn-more-app-view');
        if (btnView) {
            e.stopPropagation();
            const tr = btnView.closest('tr');
            const companyName = tr?.querySelector('strong')?.textContent.trim() || 'Google';
            const roleName = tr?.querySelector('span')?.textContent.trim() || 'Software Engineer';
            const dateVal = tr?.querySelectorAll('td')[1]?.querySelector('div')?.textContent.trim() || 'May 28, 2025';
            const timeAgoVal = tr?.querySelectorAll('td')[1]?.querySelectorAll('div')[1]?.textContent.trim() || '2 days ago';
            const locVal = tr?.querySelectorAll('td')[2]?.textContent.trim().replace('📍 ', '') || 'Bangalore, India';
            const srcVal = tr?.querySelectorAll('td')[3]?.textContent.trim().replace('🌐 ', '') || 'Company Website';

            document.getElementById('modal-more-applications')?.classList.remove('show');
            openAppDetailsModalByData({
                company: companyName,
                role: roleName,
                location: locVal,
                status: 'Applied',
                timeAgo: timeAgoVal,
                date: dateVal,
                source: srcVal
            });
        }
    });

    // Modal navigation buttons & tabs initialization for #modal-view-app-details
    const modalViewDetails = document.getElementById('modal-view-app-details');
    document.getElementById('btn-close-app-details-modal')?.addEventListener('click', () => {
        modalViewDetails?.classList.remove('show');
    });

    document.getElementById('btn-modal-app-prev')?.addEventListener('click', () => {
        if (currentModalAppList.length === 0) return;
        currentModalAppIndex = (currentModalAppIndex - 1 + currentModalAppList.length) % currentModalAppList.length;
        renderAppDetailsModalContent(currentModalAppList[currentModalAppIndex]);
    });

    document.getElementById('btn-modal-app-next')?.addEventListener('click', () => {
        if (currentModalAppList.length === 0) return;
        currentModalAppIndex = (currentModalAppIndex + 1) % currentModalAppList.length;
        renderAppDetailsModalContent(currentModalAppList[currentModalAppIndex]);
    });

    document.querySelectorAll('#modal-view-app-details .app-modal-tab-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            const tabKey = btn.getAttribute('data-tab');
            document.querySelectorAll('#modal-view-app-details .app-modal-tab-btn').forEach(b => {
                b.classList.remove('active');
                b.style.background = 'transparent';
                b.style.color = '#64748B';
                b.style.fontWeight = '600';
            });
            btn.classList.add('active');
            btn.style.background = '#EFF6FF';
            btn.style.color = '#2563EB';
            btn.style.fontWeight = '700';

            document.querySelectorAll('#modal-view-app-details .app-modal-pane').forEach(pane => {
                pane.style.display = 'none';
            });
            const targetPane = document.getElementById(`app-modal-pane-${tabKey}`);
            if (targetPane) targetPane.style.display = 'flex';
        });
    });

    // Sidebar & Header Action buttons in #modal-view-app-details
    document.getElementById('btn-modal-edit-app-header')?.addEventListener('click', () => {
        modalViewDetails?.classList.remove('show');
        document.getElementById('modal-edit-app')?.classList.add('show');
    });

    document.getElementById('btn-sidebar-delete-app')?.addEventListener('click', () => {
        modalViewDetails?.classList.remove('show');
        const curApp = currentModalAppList[currentModalAppIndex];
        const targetComp = document.getElementById('delete-target-company');
        if (targetComp && curApp) targetComp.textContent = curApp.company;
        document.getElementById('modal-confirm-delete')?.classList.add('show');
    });

    document.getElementById('btn-sidebar-move-stage')?.addEventListener('click', () => {
        modalViewDetails?.classList.remove('show');
        document.getElementById('modal-confirm-move-stage')?.classList.add('show');
    });

    document.getElementById('btn-sidebar-copy-joblink')?.addEventListener('click', () => {
        const curApp = currentModalAppList[currentModalAppIndex];
        navigator.clipboard?.writeText(curApp?.link || 'https://careers.google.com/jobs/123456');
        showToast('Job link copied to clipboard! 📋');
    });

    document.getElementById('btn-sidebar-add-tag')?.addEventListener('click', () => {
        document.getElementById('modal-manage-tags')?.classList.add('show');
    });

    document.getElementById('btn-modal-add-note-trigger')?.addEventListener('click', () => {
        document.getElementById('modal-add-note')?.classList.add('show');
    });

    // Three Dots (⋮) Header Dropdown Toggle & Actions in #modal-view-app-details
    const btnMoreHeader = document.getElementById('btn-modal-more-app-header');
    const moreDropdown = document.getElementById('modal-app-more-dropdown');

    if (btnMoreHeader && moreDropdown) {
        btnMoreHeader.addEventListener('click', (e) => {
            e.stopPropagation();
            const isShown = moreDropdown.style.display === 'block';
            closeAllDropdowns();
            moreDropdown.style.display = isShown ? 'none' : 'block';
        });
    }

    document.getElementById('btn-dropdown-schedule-interview')?.addEventListener('click', () => {
        if (moreDropdown) moreDropdown.style.display = 'none';
        document.getElementById('modal-schedule-interview')?.classList.add('show');
    });

    document.getElementById('btn-dropdown-add-note')?.addEventListener('click', () => {
        if (moreDropdown) moreDropdown.style.display = 'none';
        document.getElementById('modal-add-note')?.classList.add('show');
    });

    document.getElementById('btn-dropdown-upload-doc')?.addEventListener('click', () => {
        if (moreDropdown) moreDropdown.style.display = 'none';
        document.getElementById('modal-upload-document')?.classList.add('show');
    });

    document.getElementById('btn-dropdown-add-timeline')?.addEventListener('click', () => {
        if (moreDropdown) moreDropdown.style.display = 'none';
        document.getElementById('modal-add-timeline-event')?.classList.add('show');
    });

    document.getElementById('btn-dropdown-copy-link')?.addEventListener('click', () => {
        if (moreDropdown) moreDropdown.style.display = 'none';
        const curApp = currentModalAppList[currentModalAppIndex];
        const linkStr = curApp?.link || window.location.href;
        navigator.clipboard.writeText(linkStr).catch(() => {});
        const btn = document.getElementById('btn-dropdown-copy-link');
        if (btn) {
            const origHtml = btn.innerHTML;
            btn.innerHTML = '✓ Link Copied!';
            setTimeout(() => { btn.innerHTML = origHtml; }, 1200);
        }
    });

    document.getElementById('btn-dropdown-archive-app')?.addEventListener('click', () => {
        if (moreDropdown) moreDropdown.style.display = 'none';
        const curApp = currentModalAppList[currentModalAppIndex];
        const btn = document.getElementById('btn-dropdown-archive-app');
        if (btn && curApp) {
            curApp.isArchived = !curApp.isArchived;
            btn.innerHTML = curApp.isArchived ? '📦 Unarchive Application' : '📦 Archive Application';
        }
    });

    document.getElementById('btn-dropdown-delete-app')?.addEventListener('click', () => {
        if (moreDropdown) moreDropdown.style.display = 'none';
        document.getElementById('modal-confirm-delete')?.classList.add('show');
    });
}

function initInterviewsSection() {
    // ----------------------------------------------------
    // 1. TOP ACTION TRIGGERS & MODAL HANDLERS
    // ----------------------------------------------------

    // Add Interview Trigger
    document.getElementById('btn-add-interview-trigger')?.addEventListener('click', () => {
        document.getElementById('modal-schedule-interview')?.classList.add('show');
    });

    // Export Modal Triggers
    const modalExport = document.getElementById('modal-export-interviews');
    document.getElementById('btn-export-interviews')?.addEventListener('click', () => {
        modalExport?.classList.add('show');
    });

    document.getElementById('btn-close-export-interviews-modal')?.addEventListener('click', () => {
        modalExport?.classList.remove('show');
    });

    document.getElementById('btn-cancel-export-interviews-modal')?.addEventListener('click', () => {
        modalExport?.classList.remove('show');
    });

    modalExport?.addEventListener('click', (e) => {
        if (e.target === modalExport) modalExport.classList.remove('show');
    });

    // Format selection visual toggle in Export modal
    document.querySelectorAll('.export-fmt-opt').forEach(label => {
        label.addEventListener('click', () => {
            document.querySelectorAll('.export-fmt-opt').forEach(l => {
                l.style.border = '1px solid #CBD5E1';
                l.style.background = '#FFFFFF';
                const txt = l.querySelector('span:last-child');
                if (txt) { txt.style.color = '#475569'; txt.style.fontWeight = '600'; }
            });
            label.style.border = '1.5px solid #2563EB';
            label.style.background = '#EFF6FF';
            const curTxt = label.querySelector('span:last-child');
            if (curTxt) { curTxt.style.color = '#1E40AF'; curTxt.style.fontWeight = '700'; }
            const radio = label.querySelector('input[type="radio"]');
            if (radio) radio.checked = true;
        });
    });

    // Form submission for Export
    document.getElementById('form-export-interviews')?.addEventListener('submit', (e) => {
        e.preventDefault();
        const selectedFormat = document.querySelector('input[name="exportFormat"]:checked')?.value || 'csv';
        const scope = document.getElementById('export-scope-select')?.value || 'all';

        // Extract active interview card data
        const cardElements = document.querySelectorAll('#interviews-cards-list .interview-card-box');
        const rows = [];
        cardElements.forEach(card => {
            const company = card.querySelector('strong')?.textContent.trim() || '';
            const badge = card.querySelector('span[style*="border-radius"]')?.textContent.trim() || '';
            const role = card.querySelector('div[style*="font-size: 0.84375rem"]')?.textContent.trim() || '';
            const interviewerText = card.querySelector('div[style*="margin-top: 6px"]')?.textContent.trim() || '';
            const dateStr = card.getAttribute('data-date') || '';
            rows.push({ company, role, roundType: badge, interviewerInfo: interviewerText, date: dateStr });
        });

        let fileData = '';
        let mimeType = 'text/plain';
        let fileExt = selectedFormat;

        if (selectedFormat === 'json') {
            fileData = JSON.stringify(rows, null, 2);
            mimeType = 'application/json';
        } else {
            // Default CSV / Text export
            const headers = ['Company', 'Role', 'Round Type', 'Interviewer & Meeting', 'Scheduled Date'];
            const csvRows = [headers.join(',')];
            rows.forEach(r => {
                csvRows.push(`"${r.company}","${r.role}","${r.roundType}","${r.interviewerInfo.replace(/"/g, '""')}","${r.date}"`);
            });
            fileData = csvRows.join('\n');
            mimeType = 'text/csv';
            fileExt = 'csv';
        }

        // Trigger file download in browser
        const blob = new Blob([fileData], { type: mimeType });
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `interviews_export_${scope}_${new Date().toISOString().slice(0, 10)}.${fileExt}`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        URL.revokeObjectURL(url);

        modalExport?.classList.remove('show');
        showToast(`Interviews data exported as ${selectedFormat.toUpperCase()}! 📥`);
    });

    // Preparation Tips Modal Triggers
    const modalPrep = document.getElementById('modal-prep-tips');
    document.getElementById('btn-prep-tips')?.addEventListener('click', () => {
        modalPrep?.classList.add('show');
    });

    document.getElementById('btn-close-prep-tips-modal')?.addEventListener('click', () => {
        modalPrep?.classList.remove('show');
    });

    document.getElementById('btn-done-prep-tips')?.addEventListener('click', () => {
        modalPrep?.classList.remove('show');
        showToast('Preparation tips saved! Good luck on your interviews! 🎯');
    });

    modalPrep?.addEventListener('click', (e) => {
        if (e.target === modalPrep) modalPrep.classList.remove('show');
    });

    // ----------------------------------------------------
    // 2. TAB SWITCHING & SEARCH FILTERING
    // ----------------------------------------------------

    document.querySelectorAll('#section-interviews .interview-tab').forEach(tabBtn => {
        tabBtn.addEventListener('click', () => {
            document.querySelectorAll('#section-interviews .interview-tab').forEach(t => {
                t.style.color = '#64748B';
                t.style.fontWeight = '600';
                t.style.borderBottom = 'none';
                t.classList.remove('active');
            });
            tabBtn.style.color = '#2563EB';
            tabBtn.style.fontWeight = '700';
            tabBtn.style.borderBottom = '2px solid #2563EB';
            tabBtn.classList.add('active');

            // Reset calendar date selection on tab switch
            selectedCalDateStr = null;
            const banner = document.getElementById('interviews-date-filter-banner');
            if (banner) banner.style.display = 'none';
            renderInterviewsCalendar();
            applyCardFilters();

            showToast(`Filtered interviews by ${tabBtn.textContent.trim()} 🗓️`);
        });
    });

    const searchInput = document.getElementById('interviews-search-input');
    if (searchInput) {
        searchInput.addEventListener('input', () => {
            applyCardFilters();
        });
    }

    document.getElementById('btn-interviews-filters')?.addEventListener('click', () => {
        document.getElementById('modal-table-filters')?.classList.add('show');
    });

    // ----------------------------------------------------
    // SORT DROPDOWN FUNCTIONALITY
    // ----------------------------------------------------
    const btnSort = document.getElementById('btn-interviews-sort');
    let sortDropdownEl = null;

    if (btnSort) {
        btnSort.addEventListener('click', (e) => {
            e.stopPropagation();

            // Toggle existing sort dropdown
            if (sortDropdownEl) {
                sortDropdownEl.remove();
                sortDropdownEl = null;
                return;
            }

            // Remove any other open popups
            document.querySelectorAll('.interviews-popup-menu').forEach(el => el.remove());

            // Create Sort Dropdown Menu
            sortDropdownEl = document.createElement('div');
            sortDropdownEl.className = 'interviews-popup-menu';
            sortDropdownEl.style.cssText = 'position: absolute; right: 0; top: 100%; margin-top: 6px; background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 10px; box-shadow: 0 10px 15px -3px rgba(0,0,0,0.1); width: 210px; z-index: 1000; overflow: hidden; padding: 6px 0; font-size: 0.8125rem;';

            const options = [
                { label: 'Date: Earliest First', val: 'date-asc' },
                { label: 'Date: Latest First', val: 'date-desc' },
                { label: 'Company (A to Z)', val: 'company-asc' },
                { label: 'Job Role (A to Z)', val: 'role-asc' }
            ];

            options.forEach(opt => {
                const item = document.createElement('div');
                item.style.cssText = 'padding: 8px 14px; color: #0F172A; cursor: pointer; display: flex; align-items: center; transition: background 0.15s ease;';
                item.textContent = opt.label;
                item.addEventListener('mouseenter', () => item.style.background = '#F1F5F9');
                item.addEventListener('mouseleave', () => item.style.background = 'transparent');
                item.addEventListener('click', (evt) => {
                    evt.stopPropagation();
                    sortInterviewsList(opt.val, opt.label);
                    sortDropdownEl.remove();
                    sortDropdownEl = null;
                });
                sortDropdownEl.appendChild(item);
            });

            btnSort.style.position = 'relative';
            btnSort.appendChild(sortDropdownEl);
        });
    }

    function sortInterviewsList(sortKey, labelText) {
        const container = document.getElementById('interviews-cards-list');
        if (!container) return;

        const cardsArray = Array.from(container.querySelectorAll('.interview-card-box'));

        cardsArray.sort((a, b) => {
            const dateA = a.getAttribute('data-date') || '';
            const dateB = b.getAttribute('data-date') || '';
            const compA = (a.querySelector('strong')?.textContent || '').toLowerCase();
            const compB = (b.querySelector('strong')?.textContent || '').toLowerCase();
            const roleA = (a.querySelector('div[style*="font-size: 0.84375rem"]')?.textContent || '').toLowerCase();
            const roleB = (b.querySelector('div[style*="font-size: 0.84375rem"]')?.textContent || '').toLowerCase();

            if (sortKey === 'date-asc') return dateA.localeCompare(dateB);
            if (sortKey === 'date-desc') return dateB.localeCompare(dateA);
            if (sortKey === 'company-asc') return compA.localeCompare(compB);
            if (sortKey === 'role-asc') return roleA.localeCompare(roleB);
            return 0;
        });

        // Re-append cards in sorted order
        cardsArray.forEach(card => container.appendChild(card));

        // Update Sort button label
        const btnLabel = btnSort?.querySelector('span');
        if (btnLabel) btnLabel.textContent = `Sort: ${labelText.split(' ')[0] || 'Sort'} ∨`;

        showToast(`Sorted interviews by ${labelText}`);
    }

    // ----------------------------------------------------
    // THREE DOTS (⋮) ACTION CONTEXT MENU
    // ----------------------------------------------------
    let activeCardMenuEl = null;

    function initThreeDotsActionMenus() {
        document.querySelectorAll('#interviews-cards-list .btn-action-icon').forEach(dotsBtn => {
            dotsBtn.addEventListener('click', (e) => {
                e.stopPropagation();

                // Close existing context menu if open
                if (activeCardMenuEl) {
                    activeCardMenuEl.remove();
                    activeCardMenuEl = null;
                }

                document.querySelectorAll('.interviews-popup-menu').forEach(el => el.remove());

                const cardBox = dotsBtn.closest('.interview-card-box');
                const companyName = cardBox?.querySelector('strong')?.textContent.trim() || 'Company';

                // Create Context Menu
                activeCardMenuEl = document.createElement('div');
                activeCardMenuEl.className = 'interviews-popup-menu';
                activeCardMenuEl.style.cssText = 'position: absolute; right: 20px; top: 40px; background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 10px; box-shadow: 0 10px 15px -3px rgba(0,0,0,0.1); width: 190px; z-index: 1000; overflow: hidden; padding: 6px 0; font-size: 0.8125rem;';

                const actions = [
                    { svg: `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>`, label: 'View / Edit Details', action: 'view' },
                    { svg: `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>`, label: 'Copy Meeting Link', action: 'copy' },
                    { svg: `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>`, label: 'Reschedule Interview', action: 'reschedule' },
                    { svg: `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>`, label: 'Cancel Interview', action: 'cancel', danger: true }
                ];

                actions.forEach(act => {
                    const item = document.createElement('div');
                    item.style.cssText = `padding: 8px 14px; color: ${act.danger ? '#EF4444' : '#0F172A'}; cursor: pointer; display: flex; align-items: center; gap: 8px; transition: background 0.15s ease; font-weight: ${act.danger ? '600' : '400'}; font-size: 0.8125rem;`;
                    item.innerHTML = `<span style="display: flex; align-items: center; color: ${act.danger ? '#EF4444' : '#64748B'};">${act.svg}</span><span>${act.label}</span>`;

                    item.addEventListener('mouseenter', () => item.style.background = act.danger ? '#FEF2F2' : '#F1F5F9');
                    item.addEventListener('mouseleave', () => item.style.background = 'transparent');

                    item.addEventListener('click', (evt) => {
                        evt.stopPropagation();
                        activeCardMenuEl?.remove();
                        activeCardMenuEl = null;

                        if (act.action === 'view') {
                            openInterviewDetailsFromCard(cardBox);
                        } else if (act.action === 'copy') {
                            const meetingSpan = cardBox?.querySelector('span[style*="color: #2563EB"]')?.textContent.trim() || 'Meeting Link';
                            navigator.clipboard?.writeText(meetingSpan);
                            showToast(`Copied ${companyName} meeting link to clipboard!`);
                        } else if (act.action === 'reschedule') {
                            document.getElementById('modal-schedule-interview')?.classList.add('show');
                            showToast(`Rescheduling interview for ${companyName}`);
                        } else if (act.action === 'cancel') {
                            cardBox.setAttribute('data-status', 'cancelled');
                            const badge = cardBox.querySelector('span[style*="border-radius"]');
                            if (badge) {
                                badge.textContent = 'Cancelled';
                                badge.style.background = '#FEE2E2';
                                badge.style.color = '#DC2626';
                            }
                            applyCardFilters();
                            showToast(`Interview with ${companyName} marked as Cancelled`);
                        }
                    });

                    activeCardMenuEl.appendChild(item);
                });

                cardBox.style.position = 'relative';
                cardBox.appendChild(activeCardMenuEl);
            });
        });
    }

    // Dynamic Interview Details populator function
    function openInterviewDetailsFromCard(cardBox) {
        if (!cardBox) return;

        const companyName = cardBox.querySelector('strong')?.textContent.trim() || 'Google';
        const badgeText = cardBox.querySelector('span[style*="border-radius"]')?.textContent.trim() || 'Technical Interview';
        const roleName = cardBox.querySelector('div[style*="font-size: 0.84375rem"]')?.textContent.trim() || 'Software Engineer';
        const interviewerSpan = cardBox.querySelector('div[style*="margin-top: 6px"] strong')?.textContent.trim() || 'Rahul Sharma';
        const platformSpan = cardBox.querySelector('span[style*="color: #2563EB"]')?.textContent.trim() || 'Google Meet';
        const dateText = cardBox.querySelector('div[style*="text-align: right"] span:first-child')?.textContent.replace('📅', '').trim() || 'May 30, 2025';
        const timeText = cardBox.querySelector('div[style*="text-align: right"] span:last-child')?.textContent.replace('🕒', '').trim() || '10:00 AM – 11:00 AM';

        const logoEl = cardBox.querySelector('.app-company-logo');
        const logoBg = logoEl ? getComputedStyle(logoEl).backgroundColor : '#EA4335';
        const logoLetter = logoEl ? logoEl.textContent.trim() : companyName.charAt(0);

        // Update Breadcrumb & Header
        const bTitle = document.getElementById('breadcrumb-interview-title');
        if (bTitle) bTitle.textContent = `${companyName} - ${roleName} - ${badgeText}`;

        const cLogo = document.getElementById('detail-company-logo');
        if (cLogo) {
            cLogo.textContent = logoLetter;
            cLogo.style.background = logoBg;
        }

        const cName = document.getElementById('detail-company-name');
        if (cName) cName.textContent = companyName;

        const cRole = document.getElementById('detail-job-role');
        if (cRole) cRole.textContent = roleName;

        const cBadge = document.getElementById('detail-round-type');
        if (cBadge) cBadge.textContent = badgeText;

        const hDate = document.getElementById('detail-header-date');
        if (hDate) hDate.textContent = dateText;

        const hTime = document.getElementById('detail-header-time');
        if (hTime) hTime.textContent = timeText;

        const hPlat = document.getElementById('detail-header-platform');
        if (hPlat) hPlat.textContent = platformSpan.replace('📹', '').replace('💼', '').trim();

        const hInter = document.getElementById('detail-header-interviewer');
        if (hInter) hInter.textContent = interviewerSpan;

        // Information Grid
        const cdDate = document.getElementById('card-detail-date');
        if (cdDate) cdDate.textContent = dateText;

        const cdTime = document.getElementById('card-detail-time');
        if (cdTime) cdTime.textContent = timeText;

        const cdMode = document.getElementById('card-detail-mode');
        if (cdMode) cdMode.textContent = platformSpan.replace('📹', '').replace('💼', '').trim();

        const cdInter = document.getElementById('card-detail-interviewer');
        if (cdInter) cdInter.textContent = interviewerSpan;

        const cdType = document.getElementById('card-detail-type');
        if (cdType) cdType.textContent = badgeText;

        // Related Application Card
        const rComp = document.getElementById('related-app-company');
        if (rComp) rComp.textContent = companyName;

        const rRole = document.getElementById('related-app-role');
        if (rRole) rRole.textContent = roleName;

        const rLogo = document.getElementById('related-app-logo');
        if (rLogo) {
            rLogo.textContent = logoLetter;
            rLogo.style.background = logoBg;
        }

        const frComp = document.getElementById('full-related-company');
        if (frComp) frComp.textContent = companyName;

        const frRole = document.getElementById('full-related-role');
        if (frRole) frRole.textContent = roleName;

        const frLogo = document.getElementById('full-related-logo');
        if (frLogo) {
            frLogo.textContent = logoLetter;
            frLogo.style.background = logoBg;
        }

        // Reset subtab to Overview when opening card details
        const overviewTabBtn = document.querySelector('.interview-sub-tab[data-subtab="overview"]');
        if (overviewTabBtn) overviewTabBtn.click();

        window.location.hash = '#interview-details';
    }

    // Dismiss popups when clicking outside
    let headerDotsMenuEl = null;
    let statusPickerEl = null;

    // Confirmation Modal Handlers
    let pendingDownloadAction = null;
    let pendingDeleteAction = null;

    function requestDownloadConfirmation(filename, callback) {
        const modal = document.getElementById('modal-download-confirm');
        const msg = document.getElementById('download-confirm-msg');
        if (msg) {
            msg.innerHTML = `Are you sure you want to download <strong>${filename}</strong>?`;
        }
        pendingDownloadAction = () => {
            if (callback) {
                callback();
            } else {
                const a = document.createElement('a');
                a.href = '#';
                a.download = filename;
                showToast(`Downloaded ${filename}!`);
            }
        };
        modal?.classList.add('show');
    }

    document.getElementById('btn-cancel-download')?.addEventListener('click', () => {
        document.getElementById('modal-download-confirm')?.classList.remove('show');
        pendingDownloadAction = null;
    });

    document.getElementById('btn-proceed-download')?.addEventListener('click', () => {
        document.getElementById('modal-download-confirm')?.classList.remove('show');
        if (pendingDownloadAction) {
            pendingDownloadAction();
            pendingDownloadAction = null;
        }
    });

    document.getElementById('modal-download-confirm')?.addEventListener('click', (e) => {
        if (e.target.id === 'modal-download-confirm') {
            document.getElementById('modal-download-confirm')?.classList.remove('show');
            pendingDownloadAction = null;
        }
    });

    function requestDeleteConfirmation(itemTitle, callback) {
        const modal = document.getElementById('modal-delete-confirm');
        const msg = document.getElementById('delete-confirm-msg');
        if (msg) {
            msg.innerHTML = `Are you sure you want to delete <strong>${itemTitle}</strong>? This action cannot be undone.`;
        }
        pendingDeleteAction = callback;
        modal?.classList.add('show');
    }

    document.getElementById('btn-cancel-delete')?.addEventListener('click', () => {
        document.getElementById('modal-delete-confirm')?.classList.remove('show');
        pendingDeleteAction = null;
    });

    document.getElementById('btn-proceed-delete')?.addEventListener('click', () => {
        document.getElementById('modal-delete-confirm')?.classList.remove('show');
        if (pendingDeleteAction) {
            pendingDeleteAction();
            pendingDeleteAction = null;
        }
    });

    document.getElementById('modal-delete-confirm')?.addEventListener('click', (e) => {
        if (e.target.id === 'modal-delete-confirm') {
            document.getElementById('modal-delete-confirm')?.classList.remove('show');
            pendingDeleteAction = null;
        }
    });

    // 100% STATUS SYNCHRONIZATION FUNCTION
    function updateInterviewStatus(newStatus) {
        const badge = document.getElementById('detail-header-status-badge');
        const select = document.getElementById('detail-status-select');
        const statusBox = select?.closest('div[style*="background: #F8FAFC"]');

        let bg = '#DCFCE7';
        let color = '#15803D';
        let dotColor = '#15803D';
        let valKey = 'Upcoming';
        let label = 'Upcoming';

        const lowerVal = String(newStatus).toLowerCase();
        if (lowerVal === 'completed') {
            bg = '#DBEAFE';
            color = '#1D4ED8';
            dotColor = '#1D4ED8';
            valKey = 'Completed';
            label = 'Completed';
        } else if (lowerVal === 'cancelled') {
            bg = '#FEE2E2';
            color = '#DC2626';
            dotColor = '#DC2626';
            valKey = 'Cancelled';
            label = 'Cancelled';
        } else {
            bg = '#DCFCE7';
            color = '#15803D';
            dotColor = '#15803D';
            valKey = 'Upcoming';
            label = 'Upcoming';
        }

        // 1. Update Header Status Badge
        if (badge) {
            badge.style.background = bg;
            badge.style.color = color;
            badge.innerHTML = `
                <span style="width: 6px; height: 6px; border-radius: 50%; background: ${dotColor};"></span>
                <span>${label}</span>
            `;
        }

        // 2. Update Lower Information Card Status Dropdown
        if (select) {
            select.value = valKey;
            select.style.background = bg;
            select.style.color = color;
            select.style.borderColor = color;
        }

        // 3. Update Status Card Icon Box
        if (statusBox) {
            const iconContainer = statusBox.querySelector('div[style*="border-radius: 10px"]');
            if (iconContainer) {
                iconContainer.style.background = bg;
                iconContainer.style.color = color;
                const dotSpan = iconContainer.querySelector('span');
                if (dotSpan) dotSpan.style.background = dotColor;
            }
        }

        showToast(`Interview status updated to ${label}`);
    }

    document.getElementById('detail-status-select')?.addEventListener('change', (e) => {
        updateInterviewStatus(e.target.value);
    });

    function showStatusPicker(anchorElement) {
        if (!anchorElement) return;
        if (statusPickerEl) {
            statusPickerEl.remove();
            statusPickerEl = null;
            return;
        }
        document.querySelectorAll('.interviews-popup-menu').forEach(el => el.remove());

        statusPickerEl = document.createElement('div');
        statusPickerEl.className = 'interviews-popup-menu';
        statusPickerEl.style.cssText = 'position: absolute; top: 100%; right: 0; margin-top: 6px; background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 10px; box-shadow: 0 10px 25px rgba(0,0,0,0.1); width: 170px; z-index: 1000; padding: 6px 0; overflow: hidden;';

        const statusOpts = [
            { label: 'Upcoming', value: 'Upcoming', dotColor: '#15803D' },
            { label: 'Completed', value: 'Completed', dotColor: '#1D4ED8' },
            { label: 'Cancelled', value: 'Cancelled', dotColor: '#DC2626' }
        ];

        statusOpts.forEach(opt => {
            const item = document.createElement('div');
            item.style.cssText = 'padding: 9px 14px; font-size: 0.8125rem; font-weight: 600; display: flex; align-items: center; gap: 8px; cursor: pointer; color: #0F172A; transition: background 0.15s ease;';
            item.innerHTML = `<span style="width: 8px; height: 8px; border-radius: 50%; background: ${opt.dotColor};"></span><span>${opt.label}</span>`;
            item.addEventListener('mouseenter', () => item.style.background = '#F8FAFC');
            item.addEventListener('mouseleave', () => item.style.background = 'transparent');
            item.addEventListener('click', (evt) => {
                evt.stopPropagation();
                updateInterviewStatus(opt.value);
                statusPickerEl?.remove();
                statusPickerEl = null;
            });
            statusPickerEl.appendChild(item);
        });

        anchorElement.style.position = 'relative';
        anchorElement.appendChild(statusPickerEl);
    }

    const detailHeaderBadge = document.getElementById('detail-header-status-badge');
    if (detailHeaderBadge) {
        detailHeaderBadge.style.cursor = 'pointer';
        detailHeaderBadge.title = 'Click to update status';
        detailHeaderBadge.addEventListener('click', (e) => {
            e.stopPropagation();
            showStatusPicker(detailHeaderBadge);
        });
    }

    document.addEventListener('click', () => {
        if (sortDropdownEl) { sortDropdownEl.remove(); sortDropdownEl = null; }
        if (activeCardMenuEl) { activeCardMenuEl.remove(); activeCardMenuEl = null; }
        if (headerDotsMenuEl) { headerDotsMenuEl.remove(); headerDotsMenuEl = null; }
        if (statusPickerEl) { statusPickerEl.remove(); statusPickerEl = null; }
        document.querySelectorAll('.interviews-popup-menu').forEach(el => el.remove());
    });

    // Header Three-Dots Context Menu Listener
    const btnHeaderDots = document.getElementById('btn-interview-header-dots');
    if (btnHeaderDots) {
        btnHeaderDots.addEventListener('click', (e) => {
            e.stopPropagation();
            if (headerDotsMenuEl) {
                headerDotsMenuEl.remove();
                headerDotsMenuEl = null;
                return;
            }
            document.querySelectorAll('.interviews-popup-menu').forEach(el => el.remove());

            headerDotsMenuEl = document.createElement('div');
            headerDotsMenuEl.className = 'interviews-popup-menu';
            headerDotsMenuEl.style.cssText = 'position: absolute; top: 40px; right: 0; background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 10px; box-shadow: 0 10px 25px rgba(0,0,0,0.1); width: 200px; z-index: 1000; padding: 6px 0; overflow: hidden;';

            const actions = [
                { svg: `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>`, text: 'Copy Meeting Link', action: 'copy' },
                { svg: `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>`, text: 'Reschedule', action: 'reschedule' },
                { svg: `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>`, text: 'Edit Details', action: 'edit' },
                { svg: `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 4 23 10 17 10"/><polyline points="1 20 1 14 7 14"/><path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15"/></svg>`, text: 'Update Status', action: 'status' },
                { svg: `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>`, text: 'Delete Interview', action: 'delete', danger: true }
            ];

            actions.forEach(act => {
                const item = document.createElement('div');
                item.style.cssText = `padding: 9px 14px; font-size: 0.8125rem; font-weight: 500; display: flex; align-items: center; gap: 8px; cursor: pointer; color: ${act.danger ? '#EF4444' : '#0F172A'}; transition: background 0.15s ease;`;
                item.innerHTML = `<span style="display: flex; align-items: center; color: ${act.danger ? '#EF4444' : '#64748B'};">${act.svg}</span> <span>${act.text}</span>`;
                item.addEventListener('mouseenter', () => item.style.background = act.danger ? '#FEF2F2' : '#F8FAFC');
                item.addEventListener('mouseleave', () => item.style.background = 'transparent');
                item.addEventListener('click', (e) => {
                    e.stopPropagation();
                    headerDotsMenuEl.remove();
                    headerDotsMenuEl = null;

                    if (act.action === 'copy') {
                        const link = document.getElementById('sidebar-meet-url')?.textContent.trim() || 'Meeting Link';
                        navigator.clipboard?.writeText(link);
                        showToast('Meeting link copied to clipboard!');
                    } else if (act.action === 'reschedule') {
                        document.getElementById('modal-schedule-interview')?.classList.add('show');
                    } else if (act.action === 'edit') {
                        document.getElementById('modal-schedule-interview')?.classList.add('show');
                        showToast('Opening edit interview modal');
                    } else if (act.action === 'status') {
                        const statusBadge = document.getElementById('detail-header-status-badge');
                        if (statusBadge) {
                            showStatusPicker(statusBadge);
                        }
                    } else if (act.action === 'delete') {
                        const companyName = document.getElementById('detail-company-name')?.textContent.trim() || 'this interview';
                        requestDeleteConfirmation(`Interview with ${companyName}`, () => {
                            window.location.hash = '#interviews';
                            showToast('Interview deleted');
                        });
                    }
                });
                headerDotsMenuEl.appendChild(item);
            });

            btnHeaderDots.parentElement.style.position = 'relative';
            btnHeaderDots.parentElement.appendChild(headerDotsMenuEl);
        });
    }

    // Initialize Three-Dots Action Menus
    initThreeDotsActionMenus();

    // Document Download Button Click Listeners
    document.querySelectorAll('.btn-doc-download').forEach(btn => {
        btn.addEventListener('click', () => {
            const filename = btn.getAttribute('data-filename') || 'Document.pdf';
            requestDownloadConfirmation(filename);
        });
    });

    // View Details Buttons inside Interviews List
    document.querySelectorAll('#section-interviews .btn-interview-view-details').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const cardBox = btn.closest('.interview-card-box');
            openInterviewDetailsFromCard(cardBox);
        });
    });

    // ----------------------------------------------------
    // INTERVIEW DETAILS SUB-PAGE INTERACTIVE LISTENERS
    // ----------------------------------------------------
    document.querySelectorAll('.interview-sub-tab').forEach(tabBtn => {
        tabBtn.addEventListener('click', () => {
            document.querySelectorAll('.interview-sub-tab').forEach(t => {
                t.style.color = '#64748B';
                t.style.fontWeight = '600';
                t.style.borderBottom = 'none';
                t.classList.remove('active');
            });
            tabBtn.style.color = '#2563EB';
            tabBtn.style.fontWeight = '700';
            tabBtn.style.borderBottom = '2px solid #2563EB';
            tabBtn.classList.add('active');

            const targetTab = tabBtn.getAttribute('data-subtab');
            const mainGrid = document.getElementById('interview-details-main-grid');
            const rightSidebar = document.getElementById('interview-details-right-sidebar');

            const cardInfo = document.getElementById('detail-card-info');
            const cardPrep = document.getElementById('detail-card-prep');
            const cardNotes = document.getElementById('detail-card-notes');
            const cardLinks = document.getElementById('detail-card-links');
            const cardFeedback = document.getElementById('detail-card-feedback');
            const cardDocs = document.getElementById('detail-card-documents');

            if (cardInfo) cardInfo.style.display = (targetTab === 'overview') ? 'block' : 'none';
            if (cardPrep) cardPrep.style.display = (targetTab === 'preparation') ? 'block' : 'none';
            if (cardNotes) cardNotes.style.display = (targetTab === 'notes') ? 'block' : 'none';
            if (cardLinks) cardLinks.style.display = (targetTab === 'links') ? 'block' : 'none';
            if (cardFeedback) cardFeedback.style.display = (targetTab === 'feedback') ? 'block' : 'none';
            if (cardDocs) cardDocs.style.display = (targetTab === 'documents') ? 'block' : 'none';

            if (targetTab === 'overview') {
                if (rightSidebar) rightSidebar.style.display = 'flex';
                if (mainGrid) mainGrid.style.gridTemplateColumns = '1fr 340px';
            } else {
                if (rightSidebar) rightSidebar.style.display = 'none';
                if (mainGrid) mainGrid.style.gridTemplateColumns = '1fr';
            }

            showToast(`Switched view to ${tabBtn.textContent.trim()}`);
        });
    });

    // ----------------------------------------------------
    // LINKS & RESOURCES INTERACTIVE STATE MANAGER
    // ----------------------------------------------------
    let linksState = [
        { id: 1, title: 'Google Meet Video Call', url: 'https://meet.google.com/abc-defg', type: 'Meet', badgeColor: '#EFF6FF', textColor: '#2563EB' },
        { id: 2, title: 'CoderPad Coding Environment', url: 'https://coderpad.io/interview/hyrr-tech-101', type: 'Code', badgeColor: '#F3E8FF', textColor: '#7E22CE' },
        { id: 3, title: 'Miro System Design Whiteboard', url: 'https://miro.com/app/board/uXjVO12345=', type: 'Miro', badgeColor: '#FEF3C7', textColor: '#D97706' },
        { id: 4, title: 'Official Job Posting', url: 'https://careers.google.com/jobs/results/12345', type: 'Job', badgeColor: '#DCFCE7', textColor: '#16A34A' }
    ];

    function renderLinksList() {
        const container = document.getElementById('links-items-container');
        if (!container) return;

        container.innerHTML = '';

        linksState.forEach((item, index) => {
            const row = document.createElement('div');
            row.style.cssText = 'background: #F8FAFC; border: 1px solid #F1F5F9; border-radius: 12px; padding: 14px; display: flex; justify-content: space-between; align-items: center; font-size: 0.8125rem; flex-wrap: wrap; gap: 10px;';

            row.innerHTML = `
                <div style="display: flex; align-items: center; gap: 12px; flex: 1; min-width: 240px;">
                    <div style="width: 38px; height: 38px; border-radius: 10px; background: ${item.badgeColor || '#EFF6FF'}; color: ${item.textColor || '#2563EB'}; display: flex; align-items: center; justify-content: center; font-size: 0.75rem; font-weight: 800; flex-shrink: 0;">${item.type || 'Link'}</div>
                    <div style="overflow: hidden;">
                        <strong style="color: #0F172A; display: block; font-size: 0.84375rem; text-overflow: ellipsis; white-space: nowrap; overflow: hidden;">${item.title}</strong>
                        <a href="${item.url}" target="_blank" style="color: #2563EB; text-decoration: none; word-break: break-all; font-size: 0.75rem;">${item.url} ↗</a>
                    </div>
                </div>
                <div style="display: flex; gap: 8px; align-items: center;">
                    <button type="button" class="btn-outline-action btn-copy-link-item" data-url="${item.url}" data-title="${item.title}" style="padding: 5px 12px; font-size: 0.75rem; border-radius: 6px;">Copy</button>
                    <a href="${item.url}" target="_blank" class="btn-outline-action" style="padding: 5px 12px; font-size: 0.75rem; border-radius: 6px; background: #2563EB; color: #FFF; border-color: #2563EB; text-decoration: none; font-weight: 600;">Open ↗</a>
                    <button type="button" class="btn-delete-link-item" data-index="${index}" style="background: #FEF2F2; color: #DC2626; border: 1px solid #FCA5A5; border-radius: 6px; padding: 5px 10px; font-size: 0.75rem; cursor: pointer; font-weight: 600;">Delete</button>
                </div>
            `;

            container.appendChild(row);
        });

        container.querySelectorAll('.btn-copy-link-item').forEach(btn => {
            btn.addEventListener('click', () => {
                const url = btn.getAttribute('data-url');
                const title = btn.getAttribute('data-title');
                if (url) navigator.clipboard?.writeText(url);
                showToast(`Copied ${title} link to clipboard!`);
            });
        });

        container.querySelectorAll('.btn-delete-link-item').forEach(btn => {
            btn.addEventListener('click', () => {
                const idx = parseInt(btn.getAttribute('data-index'));
                const removedTitle = linksState[idx]?.title || 'Resource Link';
                requestDeleteConfirmation(removedTitle, () => {
                    linksState.splice(idx, 1);
                    renderLinksList();
                    showToast(`Deleted ${removedTitle} resource`);
                });
            });
        });
    }

    const modalAddLink = document.getElementById('modal-add-link');
    document.getElementById('btn-add-custom-link')?.addEventListener('click', () => {
        if (modalAddLink) modalAddLink.classList.add('show');
    });

    document.getElementById('btn-close-link-modal')?.addEventListener('click', () => {
        if (modalAddLink) modalAddLink.classList.remove('show');
    });

    document.getElementById('btn-cancel-link-modal')?.addEventListener('click', () => {
        if (modalAddLink) modalAddLink.classList.remove('show');
    });

    document.getElementById('form-add-link')?.addEventListener('submit', (e) => {
        e.preventDefault();
        const titleInput = document.getElementById('link-title-input');
        const urlInput = document.getElementById('link-url-input');
        const catSelect = document.getElementById('link-category-select');

        const title = titleInput ? titleInput.value.trim() : '';
        let url = urlInput ? urlInput.value.trim() : '';
        const cat = catSelect ? catSelect.value : 'Link';

        if (!url.startsWith('http://') && !url.startsWith('https://')) {
            url = 'https://' + url;
        }

        if (title && url) {
            let bColor = '#EFF6FF', tColor = '#2563EB';
            if (cat === 'Code') { bColor = '#F3E8FF'; tColor = '#7E22CE'; }
            else if (cat === 'Design') { bColor = '#FEF3C7'; tColor = '#D97706'; }
            else if (cat === 'Job') { bColor = '#DCFCE7'; tColor = '#16A34A'; }
            else if (cat === 'Doc') { bColor = '#FEE2E2'; tColor = '#DC2626'; }

            linksState.push({
                id: Date.now(),
                title: title,
                url: url,
                type: cat,
                badgeColor: bColor,
                textColor: tColor
            });

            if (titleInput) titleInput.value = '';
            if (urlInput) urlInput.value = '';

            renderLinksList();
            if (modalAddLink) modalAddLink.classList.remove('show');
            showToast(`Added ${title} to Links & Resources!`);
        }
    });

    renderLinksList();

    // ----------------------------------------------------
    // PREPARATION CHECKLIST INTERACTIVE STATE MANAGER
    // ----------------------------------------------------
    let prepChecklistState = [
        { id: 1, title: 'Revise Data Structures & Algorithms', desc: 'Arrays, Linked Lists, Trees, Graphs, DP', completed: true, tag: 'Technical' },
        { id: 2, title: 'Practice 2–3 medium problems', desc: 'LeetCode / GeeksforGeeks', completed: true, tag: 'Coding' },
        { id: 3, title: 'Revise System Design basics', desc: 'Scalability, high-level design, trade-offs', completed: false, tag: 'System Design' },
        { id: 4, title: 'Review past projects', desc: 'Be ready to discuss your resume and projects', completed: false, tag: 'Resume' },
        { id: 5, title: 'Prepare questions to ask', desc: 'Show interest and curiosity', completed: false, tag: 'Behavioral' }
    ];

    let isEditingPrepChecklist = false;
    let hasTriggered100PercentBlast = false;

    function triggerCelebrationBlastAnimation() {
        let canvas = document.getElementById('prep-confetti-canvas');
        if (!canvas) {
            canvas = document.createElement('canvas');
            canvas.id = 'prep-confetti-canvas';
            canvas.style.cssText = 'position: fixed; top: 0; left: 0; width: 100vw; height: 100vh; pointer-events: none; z-index: 999999;';
            document.body.appendChild(canvas);
        }

        const ctx = canvas.getContext('2d');
        canvas.width = window.innerWidth;
        canvas.height = window.innerHeight;

        const colors = ['#2563EB', '#16A34A', '#F59E0B', '#EC4899', '#8B5CF6', '#06B6D4', '#E11D48'];
        const particleCount = 140;
        const particles = [];

        const centerX = window.innerWidth / 2;
        const centerY = window.innerHeight / 2 - 40;

        for (let i = 0; i < particleCount; i++) {
            const angle = Math.random() * Math.PI * 2;
            const velocity = 8 + Math.random() * 14;
            particles.push({
                x: centerX,
                y: centerY,
                vx: Math.cos(angle) * velocity,
                vy: Math.sin(angle) * velocity - 5,
                size: 6 + Math.random() * 9,
                color: colors[Math.floor(Math.random() * colors.length)],
                rotation: Math.random() * 360,
                rotationSpeed: (Math.random() - 0.5) * 12,
                opacity: 1,
                gravity: 0.25 + Math.random() * 0.15,
                drag: 0.96
            });
        }

        let startTime = performance.now();
        function animate(now) {
            const elapsed = now - startTime;
            ctx.clearRect(0, 0, canvas.width, canvas.height);

            let activeCount = 0;
            particles.forEach(p => {
                if (p.opacity <= 0) return;
                activeCount++;

                p.x += p.vx;
                p.y += p.vy;
                p.vx *= p.drag;
                p.vy *= p.drag;
                p.vy += p.gravity;
                p.rotation += p.rotationSpeed;
                if (elapsed > 1400) {
                    p.opacity -= 0.02;
                }

                ctx.save();
                ctx.globalAlpha = Math.max(0, p.opacity);
                ctx.translate(p.x, p.y);
                ctx.rotate((p.rotation * Math.PI) / 180);
                ctx.fillStyle = p.color;
                ctx.fillRect(-p.size / 2, -p.size / 2, p.size, p.size * 0.6);
                ctx.restore();
            });

            if (activeCount > 0 && elapsed < 3500) {
                requestAnimationFrame(animate);
            } else {
                ctx.clearRect(0, 0, canvas.width, canvas.height);
            }
        }

        requestAnimationFrame(animate);
    }

    document.getElementById('btn-close-prep-completed')?.addEventListener('click', () => {
        document.getElementById('modal-prep-completed')?.classList.remove('show');
    });

    document.getElementById('modal-prep-completed')?.addEventListener('click', (e) => {
        if (e.target.id === 'modal-prep-completed') {
            document.getElementById('modal-prep-completed')?.classList.remove('show');
        }
    });

    function renderPrepChecklist() {
        const container = document.getElementById('prep-checklist-items');
        const badge = document.getElementById('prep-progress-badge');
        const progressBar = document.getElementById('prep-progress-bar');
        const btnEdit = document.getElementById('btn-edit-checklist');

        if (!container) return;

        const total = prepChecklistState.length;
        const completed = prepChecklistState.filter(item => item.completed).length;
        const percent = total > 0 ? Math.round((completed / total) * 100) : 0;

        if (badge) badge.textContent = `${completed} of ${total} Completed (${percent}%)`;
        if (progressBar) progressBar.style.width = `${percent}%`;
        if (btnEdit) {
            btnEdit.textContent = isEditingPrepChecklist ? 'Done Editing' : 'Edit Checklist';
            btnEdit.style.background = isEditingPrepChecklist ? '#2563EB' : 'transparent';
            btnEdit.style.color = isEditingPrepChecklist ? '#FFFFFF' : '#2563EB';
        }

        if (percent === 100 && total > 0 && !hasTriggered100PercentBlast) {
            hasTriggered100PercentBlast = true;
            setTimeout(() => {
                triggerCelebrationBlastAnimation();
                document.getElementById('modal-prep-completed')?.classList.add('show');
            }, 250);
        } else if (percent < 100) {
            hasTriggered100PercentBlast = false;
        }

        container.innerHTML = '';

        prepChecklistState.forEach((item, index) => {
            const itemRow = document.createElement('div');
            itemRow.style.cssText = 'background: #F8FAFC; border: 1px solid #F1F5F9; border-radius: 12px; padding: 12px 16px; display: flex; align-items: center; justify-content: space-between; transition: all 0.15s ease;';

            if (isEditingPrepChecklist) {
                itemRow.innerHTML = `
                    <div style="display: flex; align-items: center; gap: 10px; flex: 1; margin-right: 12px;">
                        <input type="text" class="edit-prep-title-input" data-index="${index}" value="${item.title}" style="flex: 1; padding: 6px 10px; border: 1px solid #CBD5E1; border-radius: 6px; font-size: 0.84375rem; font-weight: 600;">
                        <input type="text" class="edit-prep-desc-input" data-index="${index}" value="${item.desc || ''}" placeholder="Category / Subtext" style="flex: 1; padding: 6px 10px; border: 1px solid #CBD5E1; border-radius: 6px; font-size: 0.75rem;">
                    </div>
                    <button type="button" class="btn-delete-prep-item" data-index="${index}" style="background: #FEF2F2; color: #DC2626; border: 1px solid #FCA5A5; border-radius: 6px; padding: 4px 10px; font-size: 0.75rem; cursor: pointer; font-weight: 600;">Delete</button>
                `;
            } else {
                itemRow.innerHTML = `
                    <label style="display: flex; align-items: flex-start; gap: 12px; cursor: pointer; flex: 1;">
                        <input type="checkbox" class="prep-item-checkbox" data-index="${index}" ${item.completed ? 'checked' : ''} style="accent-color: #2563EB; width: 18px; height: 18px; margin-top: 2px;">
                        <div>
                            <strong style="color: #0F172A; font-size: 0.875rem; display: block; text-decoration: ${item.completed ? 'line-through' : 'none'}; opacity: ${item.completed ? '0.7' : '1'};">${item.title}</strong>
                            ${item.desc ? `<span style="font-size: 0.75rem; color: #64748B; display: block; text-decoration: ${item.completed ? 'line-through' : 'none'}; opacity: ${item.completed ? '0.7' : '1'};">${item.desc}</span>` : ''}
                        </div>
                    </label>
                    <span style="background: #F1F5F9; color: #475569; font-size: 0.71875rem; font-weight: 600; padding: 2px 8px; border-radius: 6px;">${item.tag || 'Prep'}</span>
                `;
            }

            container.appendChild(itemRow);
        });

        if (isEditingPrepChecklist) {
            container.querySelectorAll('.edit-prep-title-input').forEach(input => {
                input.addEventListener('change', (e) => {
                    const idx = parseInt(e.target.getAttribute('data-index'));
                    prepChecklistState[idx].title = e.target.value;
                });
            });
            container.querySelectorAll('.edit-prep-desc-input').forEach(input => {
                input.addEventListener('change', (e) => {
                    const idx = parseInt(e.target.getAttribute('data-index'));
                    prepChecklistState[idx].desc = e.target.value;
                });
            });
            container.querySelectorAll('.btn-delete-prep-item').forEach(btn => {
                btn.addEventListener('click', (e) => {
                    const idx = parseInt(e.target.getAttribute('data-index'));
                    const removedTitle = prepChecklistState[idx]?.title || 'Checklist Item';
                    requestDeleteConfirmation(removedTitle, () => {
                        prepChecklistState.splice(idx, 1);
                        renderPrepChecklist();
                        showToast('Item removed from checklist');
                    });
                });
            });
        } else {
            container.querySelectorAll('.prep-item-checkbox').forEach(chk => {
                chk.addEventListener('change', (e) => {
                    const idx = parseInt(e.target.getAttribute('data-index'));
                    prepChecklistState[idx].completed = e.target.checked;
                    renderPrepChecklist();
                    showToast(e.target.checked ? 'Task completed!' : 'Task updated');
                });
            });
        }
    }

    document.getElementById('btn-edit-checklist')?.addEventListener('click', () => {
        isEditingPrepChecklist = !isEditingPrepChecklist;
        renderPrepChecklist();
        showToast(isEditingPrepChecklist ? 'Entered edit mode for preparation checklist' : 'Checklist saved successfully');
    });

    document.getElementById('btn-add-prep-item')?.addEventListener('click', () => {
        const input = document.getElementById('input-new-prep-title');
        const title = input ? input.value.trim() : '';
        if (title) {
            prepChecklistState.push({
                id: Date.now(),
                title: title,
                desc: 'Custom Task',
                completed: false,
                tag: 'Task'
            });
            input.value = '';
            renderPrepChecklist();
            showToast('New preparation item added!');
        }
    });

    renderPrepChecklist();

    document.getElementById('btn-reschedule-interview')?.addEventListener('click', () => {
        document.getElementById('modal-schedule-interview')?.classList.add('show');
    });

    document.getElementById('btn-sidebar-copy-link')?.addEventListener('click', () => {
        const link = document.getElementById('sidebar-meet-url')?.textContent.trim();
        if (link) navigator.clipboard?.writeText(link);
        showToast('Meeting link copied to clipboard! 📋');
    });

    document.querySelectorAll('.btn-add-cal-gcal, .btn-add-cal-outlook, .btn-add-cal-apple').forEach(btn => {
        btn.addEventListener('click', () => {
            showToast(`Added interview to ${btn.textContent.trim()} 📅`);
        });
    });

    document.getElementById('btn-quick-add-note')?.addEventListener('click', () => {
        document.getElementById('modal-add-note')?.classList.add('show');
    });

    document.getElementById('btn-add-note-detail')?.addEventListener('click', () => {
        document.getElementById('modal-add-note')?.classList.add('show');
    });

    document.getElementById('btn-quick-upload-doc')?.addEventListener('click', () => {
        document.getElementById('modal-upload-doc')?.classList.add('show');
    });

    document.getElementById('btn-upload-doc-tab')?.addEventListener('click', () => {
        document.getElementById('modal-upload-doc')?.classList.add('show');
    });

    document.getElementById('btn-quick-delete-interview')?.addEventListener('click', () => {
        if (confirm('Are you sure you want to delete this interview?')) {
            window.location.hash = '#interviews';
            showToast('Interview deleted 🗑️');
        }
    });

    // ----------------------------------------------------
    // 3. 100% CALENDAR WIDGET FUNCTIONALITY
    // ----------------------------------------------------

    // Calendar state
    let calYear = 2025;
    let calMonth = 4; // 0 = Jan, 4 = May
    let selectedCalDateStr = null; // e.g. "2025-05-30"

    const monthNames = [
        'January', 'February', 'March', 'April', 'May', 'June',
        'July', 'August', 'September', 'October', 'November', 'December'
    ];

    // Events dataset mapping dates to event indicators
    const calendarEventsMap = {
        '2025-05-29': { type: 'interview', dotColor: '#8B5CF6' },
        '2025-05-30': { type: 'followup', dotColor: '#10B981' },
        '2025-06-03': { type: 'interview', dotColor: '#8B5CF6' },
        '2025-06-05': { type: 'interview', dotColor: '#8B5CF6' },
        '2025-06-07': { type: 'followup', dotColor: '#10B981' },
        '2025-06-15': { type: 'deadline', dotColor: '#EF4444' }
    };

    function renderInterviewsCalendar() {
        const monthTitleEl = document.getElementById('interviews-cal-month-title');
        const gridEl = document.getElementById('interviews-cal-days-grid');
        if (!monthTitleEl || !gridEl) return;

        monthTitleEl.textContent = `${monthNames[calMonth]} ${calYear}`;
        gridEl.innerHTML = '';

        // First day index of month (0 = Mon, ..., 6 = Sun)
        const firstDate = new Date(calYear, calMonth, 1);
        let dayOfWeek = firstDate.getDay(); // 0 = Sun, 1 = Mon
        let firstDayIndex = (dayOfWeek + 6) % 7; // Convert to Mon-first

        // Total days in month
        const totalDays = new Date(calYear, calMonth + 1, 0).getDate();
        // Previous month's total days
        const prevMonthTotalDays = new Date(calYear, calMonth, 0).getDate();

        // 1. Render previous month padding days
        for (let i = firstDayIndex - 1; i >= 0; i--) {
            const dayNum = prevMonthTotalDays - i;
            const cell = document.createElement('div');
            cell.style.cssText = 'color: #CBD5E1; padding: 4px 0; height: 32px; display: flex; align-items: center; justify-content: center; font-size: 0.75rem;';
            cell.textContent = dayNum;
            gridEl.appendChild(cell);
        }

        // 2. Render current month days
        for (let day = 1; day <= totalDays; day++) {
            const cell = document.createElement('div');
            cell.style.cssText = 'position: relative; padding: 4px 0; height: 32px; display: flex; flex-direction: column; align-items: center; justify-content: center; font-size: 0.75rem; cursor: pointer; border-radius: 50%; width: 28px; margin: 0 auto; transition: all 0.15s ease;';

            const mStr = String(calMonth + 1).padStart(2, '0');
            const dStr = String(day).padStart(2, '0');
            const dateStr = `${calYear}-${mStr}-${dStr}`;

            const isSelected = selectedCalDateStr === dateStr;
            const eventInfo = calendarEventsMap[dateStr];

            if (isSelected) {
                cell.style.background = '#2563EB';
                cell.style.color = '#FFFFFF';
                cell.style.fontWeight = '700';
            } else if (dateStr === '2025-05-29') { // Mock Today highlight
                cell.style.background = '#EFF6FF';
                cell.style.color = '#2563EB';
                cell.style.fontWeight = '700';
                cell.style.border = '1px solid #BFDBFE';
            } else {
                cell.style.color = '#0F172A';
                cell.style.fontWeight = '500';
            }

            // Hover styling
            cell.addEventListener('mouseenter', () => {
                if (!isSelected) cell.style.background = '#F1F5F9';
            });
            cell.addEventListener('mouseleave', () => {
                if (!isSelected && dateStr !== '2025-05-29') cell.style.background = 'transparent';
                else if (dateStr === '2025-05-29' && !isSelected) cell.style.background = '#EFF6FF';
            });

            // Day number label
            const numLabel = document.createElement('span');
            numLabel.textContent = day;
            cell.appendChild(numLabel);

            // Render event indicator dot if event exists
            if (eventInfo) {
                const dot = document.createElement('span');
                dot.style.cssText = `width: 4px; height: 4px; border-radius: 50%; background: ${isSelected ? '#FFFFFF' : eventInfo.dotColor}; margin-top: 1px; flex-shrink: 0;`;
                cell.appendChild(dot);
            }

            // Date cell click event handler
            cell.addEventListener('click', () => {
                if (selectedCalDateStr === dateStr) {
                    selectedCalDateStr = null; // Unselect if clicked again
                } else {
                    selectedCalCalDate(dateStr, day);
                }
                renderInterviewsCalendar();
                applyCardFilters();
            });

            gridEl.appendChild(cell);
        }

        // 3. Render next month padding days to complete grid (42 cells total)
        const filledCells = firstDayIndex + totalDays;
        const remainingCells = (42 - filledCells) % 7;
        for (let day = 1; day <= remainingCells; day++) {
            const cell = document.createElement('div');
            cell.style.cssText = 'color: #CBD5E1; padding: 4px 0; height: 32px; display: flex; align-items: center; justify-content: center; font-size: 0.75rem;';
            cell.textContent = day;
            gridEl.appendChild(cell);
        }
    }

    function selectedCalCalDate(dateStr, dayNum) {
        selectedCalDateStr = dateStr;
        const banner = document.getElementById('interviews-date-filter-banner');
        const label = document.getElementById('interviews-selected-date-label');
        if (banner && label) {
            banner.style.display = 'flex';
            label.textContent = `${monthNames[calMonth]} ${dayNum}, ${calYear}`;
        }
        showToast(`Filtered interviews for ${monthNames[calMonth]} ${dayNum}, ${calYear} 📅`);
    }

    // Month Navigation Controls
    document.getElementById('btn-cal-prev-month')?.addEventListener('click', () => {
        calMonth--;
        if (calMonth < 0) {
            calMonth = 11;
            calYear--;
        }
        renderInterviewsCalendar();
    });

    document.getElementById('btn-cal-next-month')?.addEventListener('click', () => {
        calMonth++;
        if (calMonth > 11) {
            calMonth = 0;
            calYear++;
        }
        renderInterviewsCalendar();
    });

    // Clear Date Filter button
    document.getElementById('btn-clear-date-filter')?.addEventListener('click', () => {
        selectedCalDateStr = null;
        const banner = document.getElementById('interviews-date-filter-banner');
        if (banner) banner.style.display = 'none';
        renderInterviewsCalendar();
        applyCardFilters();
        showToast('Cleared date filter — showing all interviews 🗓️');
    });

    // Unified Card Filtering function (Tab + Search + Calendar Date)
    function applyCardFilters() {
        const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
        const activeTabEl = document.querySelector('#section-interviews .interview-tab.active');
        const activeTab = activeTabEl ? activeTabEl.getAttribute('data-tab') : 'all';

        const cards = document.querySelectorAll('#interviews-cards-list .interview-card-box');
        let visibleCount = 0;

        cards.forEach(card => {
            const cardDate = card.getAttribute('data-date');
            const cardStatus = card.getAttribute('data-status') || 'upcoming';
            const cardText = card.textContent.toLowerCase();

            let matchTab = (activeTab === 'all') || (cardStatus === activeTab);
            let matchSearch = !query || cardText.includes(query);
            let matchDate = !selectedCalDateStr || (cardDate === selectedCalDateStr);

            if (matchTab && matchSearch && matchDate) {
                card.style.display = 'flex';
                visibleCount++;
            } else {
                card.style.display = 'none';
            }
        });
    }

    // Initial calendar render & filter application
    renderInterviewsCalendar();
    applyCardFilters();
}

// --- MAIN CALENDAR SECTION DYNAMIC STATE & RENDER ENGINE ---
const mainMonthNames = [
    'January', 'February', 'March', 'April', 'May', 'June',
    'July', 'August', 'September', 'October', 'November', 'December'
];

const mainCalendarEvents = [
    { id: 1, title: 'Google Technical Interview', company: 'Google', dateStr: '2025-05-29', timeStr: '10:00 AM', endTimeStr: '11:30 AM', type: 'interview', badgeColor: '#8B5CF6', badgeBg: '#F3E8FF', badgeText: '#7E22CE', details: 'System Design & Algorithms • Google Meet Video Call', link: 'https://meet.google.com/abc-defg', interviewer: 'Rahul Sharma' },
    { id: 2, title: 'Microsoft HR Round Follow-up', company: 'Microsoft', dateStr: '2025-05-29', timeStr: '03:30 PM', endTimeStr: '04:15 PM', type: 'followup', badgeColor: '#F59E0B', badgeBg: '#FFFBEB', badgeText: '#B45309', details: 'Check-in with Arjun Rao regarding offer timeline', notes: 'Prepare questions about team structure.' },
    { id: 3, title: 'Deloitte HR Round', company: 'Deloitte', dateStr: '2025-05-02', timeStr: '02:00 PM', endTimeStr: '03:00 PM', type: 'interview', badgeColor: '#10B981', badgeBg: '#ECFDF5', badgeText: '#047857', details: 'Behavioral & Culture Fit Discussion' },
    { id: 4, title: 'Amazon Technical Round 2', company: 'Amazon', dateStr: '2025-05-06', timeStr: '11:00 AM', endTimeStr: '12:30 PM', type: 'interview', badgeColor: '#F59E0B', badgeBg: '#FFFBEB', badgeText: '#B45309', details: 'Data Structures & System Coding' },
    { id: 5, title: 'Cisco Technical Interview', company: 'Cisco', dateStr: '2025-05-08', timeStr: '03:00 PM', endTimeStr: '04:00 PM', type: 'interview', badgeColor: '#8B5CF6', badgeBg: '#F3E8FF', badgeText: '#7E22CE', details: 'Networking & Backend Architecture' },
    { id: 6, title: 'Microsoft HR Round', company: 'Microsoft', dateStr: '2025-05-13', timeStr: '02:30 PM', endTimeStr: '03:15 PM', type: 'interview', badgeColor: '#2563EB', badgeBg: '#EFF6FF', badgeText: '#1E40AF', details: 'Compensation & Team Alignment' },
    { id: 7, title: 'Resume Review Reminder', company: 'Hyrr', dateStr: '2025-05-15', timeStr: '05:00 PM', endTimeStr: '05:30 PM', type: 'deadline', badgeColor: '#EF4444', badgeBg: '#FEF2F2', badgeText: '#B91C1C', details: 'Update resume with recent project achievements' },
    { id: 8, title: 'Infosys Technical Interview', company: 'Infosys', dateStr: '2025-05-20', timeStr: '10:30 AM', endTimeStr: '11:30 AM', type: 'interview', badgeColor: '#F59E0B', badgeBg: '#FFFBEB', badgeText: '#B45309', details: 'Java Spring Boot Coding Assessment' },
    { id: 9, title: 'Zoho Technical Round', company: 'Zoho', dateStr: '2025-05-27', timeStr: '12:00 PM', endTimeStr: '01:00 PM', type: 'interview', badgeColor: '#2563EB', badgeBg: '#EFF6FF', badgeText: '#1E40AF', details: 'Full Stack Problem Solving' },
    { id: 10, title: 'TCS HR Round', company: 'TCS', dateStr: '2025-05-30', timeStr: '11:30 AM', endTimeStr: '12:15 PM', type: 'interview', badgeColor: '#10B981', badgeBg: '#ECFDF5', badgeText: '#047857', details: 'Document Verification & Offer Finalization' },
    { id: 11, title: 'Google Onsite Technical Interview', company: 'Google', dateStr: '2025-06-03', timeStr: '10:00 AM', endTimeStr: '11:30 AM', type: 'interview', badgeColor: '#8B5CF6', badgeBg: '#F3E8FF', badgeText: '#7E22CE', details: 'System Design & Distributed Systems' },
    { id: 12, title: 'Meta Senior Engineer Screening', company: 'Meta', dateStr: '2025-06-12', timeStr: '04:00 PM', endTimeStr: '05:00 PM', type: 'interview', badgeColor: '#2563EB', badgeBg: '#EFF6FF', badgeText: '#1E40AF', details: 'Algorithms & Dynamic Programming' }
];

let mainCalState = {
    currentDate: new Date(2025, 4, 29), // Baseline active date: May 29, 2025
    todayDate: new Date(2025, 4, 29),   // Today highlight reference
    activeView: 'month',                // 'month' | 'week' | 'day' | 'agenda'
    events: [...mainCalendarEvents],
    filters: ['interview', 'followup', 'deadline', 'review', 'other'],
    agendaPage: 1,
    agendaPerPage: 4
};

function getFilteredEvents() {
    return mainCalState.events.filter(evt => {
        const cat = evt.type || 'interview';
        return mainCalState.filters.includes(cat);
    });
}

function formatDateToYYYYMMDD(date) {
    const y = date.getFullYear();
    const m = String(date.getMonth() + 1).padStart(2, '0');
    const d = String(date.getDate()).padStart(2, '0');
    return `${y}-${m}-${d}`;
}

function initCalendarSection() {
    // Add Event Button
    document.getElementById('btn-add-calendar-event')?.addEventListener('click', (e) => {
        e.preventDefault();
        document.getElementById('modal-calendar-add-event')?.classList.add('show');
    });

    // View Selector Buttons (Month, Week, Day, Agenda)
    document.querySelectorAll('.cal-view-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            const targetView = btn.getAttribute('data-view');
            switchCalendarView(targetView);
            showToast(`Switched calendar view to ${btn.textContent.trim()} 🗓️`);
        });
    });

    // View Full Agenda & View All links in right sidebar
    document.getElementById('btn-view-full-agenda')?.addEventListener('click', (e) => {
        e.preventDefault();
        switchCalendarView('agenda');
        document.getElementById('cal-view-agenda')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
        showToast('Switched to full Agenda view 📅');
    });

    document.getElementById('btn-upcoming-view-all')?.addEventListener('click', (e) => {
        e.preventDefault();
        switchCalendarView('agenda');
        document.getElementById('cal-view-agenda')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
        showToast('Switched to full Agenda view 📅');
    });

    // Calendars Card Filter Checkboxes
    document.querySelectorAll('.cal-filter-cb').forEach(cb => {
        cb.addEventListener('change', () => {
            const activeFilters = [];
            document.querySelectorAll('.cal-filter-cb:checked').forEach(checkedCb => {
                const cat = checkedCb.getAttribute('data-type');
                if (cat) activeFilters.push(cat);
            });
            mainCalState.filters = activeFilters;
            mainCalState.agendaPage = 1;
            renderMainCalendar();
            showToast(`Updated calendar filters (${activeFilters.length} categories active) 🔍`);
        });
    });

    // Calendars Card "Manage" Button
    document.getElementById('btn-cal-filter-manage')?.addEventListener('click', () => {
        const cbs = document.querySelectorAll('.cal-filter-cb');
        const allChecked = Array.from(cbs).every(c => c.checked);
        cbs.forEach(c => c.checked = !allChecked);

        const newActive = [];
        if (!allChecked) {
            document.querySelectorAll('.cal-filter-cb').forEach(c => {
                const cat = c.getAttribute('data-type');
                if (cat) newActive.push(cat);
            });
        }
        mainCalState.filters = newActive;
        mainCalState.agendaPage = 1;
        renderMainCalendar();
        showToast(!allChecked ? 'All calendar categories selected ✅' : 'All calendar categories deselected');
    });

    // Today Button
    document.getElementById('btn-cal-today')?.addEventListener('click', () => {
        mainCalState.currentDate = new Date(mainCalState.todayDate);
        renderMainCalendar();
        showToast('Jumped to Today\'s Schedule (May 29, 2025) 📍');
    });

    // Navigation Controls (< Previous, > Next)
    document.getElementById('btn-cal-prev')?.addEventListener('click', () => {
        navigateCalendar(-1);
    });

    document.getElementById('btn-cal-next')?.addEventListener('click', () => {
        navigateCalendar(1);
    });

    // Month Select Dropdown
    const monthSelectEl = document.getElementById('cal-month-select');
    monthSelectEl?.addEventListener('change', (e) => {
        const val = e.target.value;
        const parts = val.split(' ');
        if (parts.length === 2) {
            const monthIdx = mainMonthNames.indexOf(parts[0]);
            const yearNum = parseInt(parts[1], 10);
            if (monthIdx !== -1 && !isNaN(yearNum)) {
                mainCalState.currentDate.setFullYear(yearNum);
                mainCalState.currentDate.setMonth(monthIdx);
                mainCalState.currentDate.setDate(1);
                renderMainCalendar();
            }
        }
    });

    // Sync Calendar Button
    document.getElementById('btn-sync-calendar')?.addEventListener('click', () => {
        showToast('Syncing with Google Calendar & Outlook... 🔄');
        setTimeout(() => {
            showToast('Calendar synchronized successfully! ✅');
        }, 1200);
    });

    // Filters Button
    document.getElementById('btn-cal-filters')?.addEventListener('click', () => {
        document.getElementById('modal-table-filters')?.classList.add('show');
    });

    // Initialize calendar modals
    initCalendarModals();

    // Initial render of main calendar
    renderMainCalendar();
}

function switchCalendarView(viewName) {
    mainCalState.activeView = viewName;
    document.querySelectorAll('.cal-view-btn').forEach(b => {
        const isMatch = b.getAttribute('data-view') === viewName;
        b.style.background = isMatch ? '#2563EB' : 'none';
        b.style.color = isMatch ? '#FFFFFF' : '#64748B';
        b.classList.toggle('active', isMatch);
    });

    const views = ['month', 'week', 'day', 'agenda'];
    views.forEach(v => {
        const el = document.getElementById(`cal-view-${v}`);
        if (el) {
            el.style.display = (v === viewName) ? 'block' : 'none';
        }
    });

    renderMainCalendar();
}

function navigateCalendar(direction) {
    const cur = mainCalState.currentDate;
    if (mainCalState.activeView === 'month' || mainCalState.activeView === 'agenda') {
        cur.setMonth(cur.getMonth() + direction);
    } else if (mainCalState.activeView === 'week') {
        cur.setDate(cur.getDate() + (direction * 7));
    } else if (mainCalState.activeView === 'day') {
        cur.setDate(cur.getDate() + direction);
    }
    renderMainCalendar();
}

function updateCalendarOverviewMetrics() {
    const activeEvts = getFilteredEvents();
    const totalEl = document.getElementById('cal-metric-total');
    const interviewsEl = document.getElementById('cal-metric-interviews');
    const followupsEl = document.getElementById('cal-metric-followups');
    const deadlinesEl = document.getElementById('cal-metric-deadlines');

    if (totalEl) totalEl.textContent = activeEvts.length;
    if (interviewsEl) interviewsEl.textContent = activeEvts.filter(e => (e.type || 'interview') === 'interview').length;
    if (followupsEl) followupsEl.textContent = activeEvts.filter(e => (e.type || '') === 'followup').length;
    if (deadlinesEl) deadlinesEl.textContent = activeEvts.filter(e => (e.type || '') === 'deadline').length;
}

function renderMainCalendar() {
    updateCalendarSelect();
    updateCalendarOverviewMetrics();

    if (mainCalState.activeView === 'month') {
        renderMainMonthView();
    } else if (mainCalState.activeView === 'week') {
        renderMainWeekView();
    } else if (mainCalState.activeView === 'day') {
        renderMainDayView();
    } else if (mainCalState.activeView === 'agenda') {
        renderMainAgendaView();
    }
}

function updateCalendarSelect() {
    const selectEl = document.getElementById('cal-month-select');
    if (!selectEl) return;
    const curMonth = mainMonthNames[mainCalState.currentDate.getMonth()];
    const curYear = mainCalState.currentDate.getFullYear();
    const valStr = `${curMonth} ${curYear}`;

    let exists = Array.from(selectEl.options).some(opt => opt.value === valStr);
    if (!exists) {
        const opt = document.createElement('option');
        opt.value = valStr;
        opt.textContent = valStr;
        selectEl.appendChild(opt);
    }
    selectEl.value = valStr;
}

// 1. MONTH VIEW RENDERER
function renderMainMonthView() {
    const gridEl = document.getElementById('cal-month-days-grid');
    if (!gridEl) return;
    gridEl.innerHTML = '';

    const year = mainCalState.currentDate.getFullYear();
    const month = mainCalState.currentDate.getMonth();

    const firstDate = new Date(year, month, 1);
    const dayOfWeek = firstDate.getDay(); // 0 = Sun
    const firstDayIndex = (dayOfWeek + 6) % 7; // Mon = 0

    const totalDays = new Date(year, month + 1, 0).getDate();
    const prevMonthTotalDays = new Date(year, month, 0).getDate();

    const todayStr = formatDateToYYYYMMDD(mainCalState.todayDate);
    const activeDateStr = formatDateToYYYYMMDD(mainCalState.currentDate);
    const filteredEvents = getFilteredEvents();

    // Render Previous Month Padding Days
    for (let i = firstDayIndex - 1; i >= 0; i--) {
        const dayNum = prevMonthTotalDays - i;
        const cell = document.createElement('div');
        cell.style.cssText = 'min-height: 85px; background: #F8FAFC; border: 1px solid #F1F5F9; border-radius: 8px; padding: 6px; color: #94A3B8; font-size: 0.75rem;';
        cell.innerHTML = `<div>${dayNum}</div>`;
        gridEl.appendChild(cell);
    }

    // Render Current Month Days
    for (let day = 1; day <= totalDays; day++) {
        const cellDate = new Date(year, month, day);
        const dateStr = formatDateToYYYYMMDD(cellDate);
        const isToday = (dateStr === todayStr);
        const isSelectedDate = (dateStr === activeDateStr);

        const dayEvents = filteredEvents.filter(e => e.dateStr === dateStr);

        const cell = document.createElement('div');
        let bgStyle = isSelectedDate ? '#F0F9FF' : '#FFFFFF';
        let borderStyle = isToday ? '1.5px solid #2563EB' : '1px solid #E2E8F0';

        cell.style.cssText = `min-height: 85px; background: ${bgStyle}; border: ${borderStyle}; border-radius: 8px; padding: 6px; font-size: 0.75rem; cursor: pointer; transition: all 0.15s ease;`;

        // Cell Header
        let dayNumHtml = isToday
            ? `<span style="background: #2563EB; color: #FFFFFF; border-radius: 50%; width: 22px; height: 22px; display: inline-flex; align-items: center; justify-content: center; font-weight: 700;">${day}</span>`
            : `<span style="font-weight: 700; color: #0F172A;">${day}</span>`;

        let dotHtml = dayEvents.length > 0 ? `<span style="color: ${dayEvents[0].badgeColor || '#2563EB'};">•</span>` : '';

        cell.innerHTML = `<div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">${dayNumHtml}${dotHtml}</div>`;

        // Render Event Pills
        dayEvents.slice(0, 2).forEach(evt => {
            const pill = document.createElement('div');
            pill.style.cssText = `background: ${evt.badgeBg || '#F3E8FF'}; border-left: 3px solid ${evt.badgeColor || '#8B5CF6'}; padding: 3px 5px; border-radius: 4px; font-size: 0.6875rem; margin-bottom: 4px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; cursor: pointer;`;
            pill.innerHTML = `<div style="font-weight: 700; color: ${evt.badgeText || '#7E22CE'};">${evt.timeStr}</div><div style="color: ${evt.badgeText || '#6B21A8'}; font-weight: 600;">${evt.company} <span style="font-weight: 400;">${evt.type}</span></div>`;

            pill.addEventListener('click', (e) => {
                e.stopPropagation();
                openCalendarEventDetailsModal(evt.id);
            });

            cell.appendChild(pill);
        });

        if (dayEvents.length > 2) {
            const overflow = document.createElement('div');
            overflow.style.cssText = 'font-size: 0.65rem; color: #2563EB; font-weight: 700; margin-top: 2px;';
            overflow.textContent = `+${dayEvents.length - 2} more`;
            cell.appendChild(overflow);
        }

        cell.addEventListener('click', () => {
            mainCalState.currentDate = cellDate;
            switchCalendarView('day');
        });

        gridEl.appendChild(cell);
    }

    // Render Next Month Padding Days
    const totalFilled = firstDayIndex + totalDays;
    const remaining = (35 - (totalFilled % 35)) % 35;
    for (let day = 1; day <= remaining; day++) {
        const cell = document.createElement('div');
        cell.style.cssText = 'min-height: 85px; background: #F8FAFC; border: 1px solid #F1F5F9; border-radius: 8px; padding: 6px; color: #94A3B8; font-size: 0.75rem;';
        cell.innerHTML = `<div>${day}</div>`;
        gridEl.appendChild(cell);
    }
}

// 2. WEEK VIEW RENDERER
function renderMainWeekView() {
    const containerEl = document.getElementById('cal-week-days-container');
    if (!containerEl) return;

    // Find Monday of the week for currentDate
    const cur = new Date(mainCalState.currentDate);
    const dayOfWeek = (cur.getDay() + 6) % 7; // Mon = 0
    const monDate = new Date(cur);
    monDate.setDate(cur.getDate() - dayOfWeek);

    const weekDays = [];
    for (let i = 0; i < 7; i++) {
        const d = new Date(monDate);
        d.setDate(monDate.getDate() + i);
        weekDays.push(d);
    }

    const dayNamesShort = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
    const todayStr = formatDateToYYYYMMDD(mainCalState.todayDate);
    const filteredEvents = getFilteredEvents();

    // Build Header HTML
    let headerHtml = `<div style="display: grid; grid-template-columns: repeat(7, 1fr); text-align: center; font-weight: 700; font-size: 0.8125rem; color: #475569; border-bottom: 1px solid #E2E8F0; padding-bottom: 10px; margin-bottom: 12px;">`;
    weekDays.forEach((d, idx) => {
        const dateNum = d.getDate();
        const dStr = formatDateToYYYYMMDD(d);
        const isToday = (dStr === todayStr);

        if (isToday) {
            headerHtml += `<div style="color: #2563EB; cursor: pointer;">${dayNamesShort[idx]} <span style="font-weight: 700; background: #2563EB; color: #FFF; padding: 2px 6px; border-radius: 50%;">${dateNum}</span></div>`;
        } else {
            headerHtml += `<div style="cursor: pointer;">${dayNamesShort[idx]} <span style="font-weight: 400; color: #94A3B8;">${dateNum}</span></div>`;
        }
    });
    headerHtml += `</div>`;

    containerEl.innerHTML = headerHtml;

    // Build Columns Container
    const gridDiv = document.createElement('div');
    gridDiv.style.cssText = 'display: grid; grid-template-columns: repeat(7, 1fr); gap: 10px; min-height: 380px;';

    weekDays.forEach(d => {
        const dStr = formatDateToYYYYMMDD(d);
        const dayEvts = filteredEvents.filter(e => e.dateStr === dStr);
        const isToday = (dStr === todayStr);

        const colBg = isToday ? '#EFF6FF' : '#FFFFFF';
        const colBorder = isToday ? '1.5px solid #BFDBFE' : '1px solid #E2E8F0';

        const colEl = document.createElement('div');
        colEl.style.cssText = `background: ${colBg}; border: ${colBorder}; border-radius: 10px; padding: 10px; font-size: 0.75rem; cursor: pointer;`;

        if (dayEvts.length === 0) {
            colEl.innerHTML = `<div style="color: #94A3B8; text-align: center; margin-top: 20px;">No Events</div>`;
        } else {
            dayEvts.forEach(evt => {
                const card = document.createElement('div');
                card.style.cssText = `background: ${evt.badgeBg || '#EFF6FF'}; border-left: 3px solid ${evt.badgeColor || '#2563EB'}; padding: 8px; border-radius: 6px; margin-bottom: 8px; cursor: pointer;`;
                card.innerHTML = `
                    <div style="font-weight: 700; color: ${evt.badgeText || '#1E40AF'};">${evt.timeStr}</div>
                    <strong style="color: ${evt.badgeText || '#1D4ED8'}; display: block; margin-top: 2px;">${evt.title}</strong>
                    <span style="font-size: 0.6875rem; color: #64748B;">${evt.company}</span>
                `;
                card.addEventListener('click', (e) => {
                    e.stopPropagation();
                    openCalendarEventDetailsModal(evt.id);
                });
                colEl.appendChild(card);
            });
        }

        colEl.addEventListener('click', (e) => {
            if (e.target === colEl || e.target.textContent === 'No Events') {
                mainCalState.currentDate = new Date(dStr + 'T00:00:00');
                switchCalendarView('day');
            }
        });

        gridDiv.appendChild(colEl);
    });

    containerEl.appendChild(gridDiv);
}

// 3. DAY VIEW RENDERER
function renderMainDayView() {
    const containerEl = document.getElementById('cal-day-timeline-container');
    if (!containerEl) return;

    const cur = mainCalState.currentDate;
    const dateStr = formatDateToYYYYMMDD(cur);
    const dayName = cur.toLocaleDateString('en-US', { weekday: 'long' });
    const monthName = mainMonthNames[cur.getMonth()];
    const dateNum = cur.getDate();
    const year = cur.getFullYear();

    const formattedTitle = `${dayName}, ${monthName} ${dateNum}, ${year}`;
    const filteredEvents = getFilteredEvents();
    const dayEvts = filteredEvents.filter(e => e.dateStr === dateStr);

    containerEl.innerHTML = `
        <div style="background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 12px; padding: 14px 18px; margin-bottom: 16px; display: flex; justify-content: space-between; align-items: center;">
            <div>
                <h4 style="font-size: 1rem; font-weight: 800; color: #0F172A; margin: 0;">${formattedTitle}</h4>
                <span style="font-size: 0.75rem; color: #2563EB; font-weight: 600;">Daily Schedule • ${dayEvts.length} Event(s) Planned</span>
            </div>
            <span style="background: #DCFCE7; color: #15803D; font-size: 0.75rem; font-weight: 700; padding: 4px 12px; border-radius: 20px;">Active Day</span>
        </div>
    `;

    if (dayEvts.length === 0) {
        const emptyDiv = document.createElement('div');
        emptyDiv.style.cssText = 'background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 12px; padding: 40px 20px; text-align: center; color: #64748B;';
        emptyDiv.innerHTML = `
            <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#CBD5E1" stroke-width="1.5" style="margin-bottom: 12px;"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
            <h5 style="font-size: 0.9375rem; font-weight: 700; color: #0F172A; margin: 0 0 6px 0;">No Events Scheduled</h5>
            <p style="font-size: 0.8125rem; color: #64748B; margin: 0;">There are no interviews or deadlines scheduled for this day.</p>
        `;
        containerEl.appendChild(emptyDiv);
    } else {
        const listDiv = document.createElement('div');
        listDiv.style.cssText = 'display: flex; flex-direction: column; gap: 12px;';

        dayEvts.forEach(evt => {
            const itemRow = document.createElement('div');
            itemRow.style.cssText = 'display: flex; gap: 16px; align-items: flex-start;';

            const timeSpan = document.createElement('span');
            timeSpan.style.cssText = `width: 70px; font-size: 0.75rem; font-weight: 700; color: ${evt.badgeColor || '#2563EB'}; padding-top: 6px;`;
            timeSpan.textContent = evt.timeStr;

            const card = document.createElement('div');
            card.style.cssText = `flex: 1; background: ${evt.badgeBg || '#F3E8FF'}; border-left: 4px solid ${evt.badgeColor || '#8B5CF6'}; border-radius: 10px; padding: 14px 16px; display: flex; justify-content: space-between; align-items: center; cursor: pointer;`;

            card.innerHTML = `
                <div>
                    <div style="display: flex; align-items: center; gap: 8px;">
                        <strong style="font-size: 0.9375rem; color: ${evt.badgeText || '#7E22CE'};">${evt.company} — ${evt.title}</strong>
                        <span style="background: rgba(255,255,255,0.7); color: ${evt.badgeText || '#6B21A8'}; font-size: 0.71875rem; font-weight: 700; padding: 2px 8px; border-radius: 6px;">${evt.type}</span>
                    </div>
                    <p style="font-size: 0.8125rem; color: ${evt.badgeText || '#6B21A8'}; margin: 4px 0 0 0;">${evt.details || ''}</p>
                </div>
                <button type="button" class="btn-details-view" style="background: ${evt.badgeColor || '#2563EB'}; color: #FFF; border: none; padding: 6px 14px; border-radius: 8px; font-size: 0.75rem; font-weight: 700; cursor: pointer;">View Details</button>
            `;

            card.addEventListener('click', () => {
                openCalendarEventDetailsModal(evt.id);
            });

            itemRow.appendChild(timeSpan);
            itemRow.appendChild(card);
            listDiv.appendChild(itemRow);
        });

        containerEl.appendChild(listDiv);
    }
}

// 4. AGENDA VIEW RENDERER WITH PAGINATION
function renderMainAgendaView() {
    const containerEl = document.getElementById('cal-agenda-list-container');
    if (!containerEl) return;

    const filteredEvents = getFilteredEvents();
    const sortedEvts = [...filteredEvents].sort((a, b) => a.dateStr.localeCompare(b.dateStr));

    if (sortedEvts.length === 0) {
        containerEl.innerHTML = `
            <div style="padding: 40px 20px; text-align: center; color: #64748B; background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 12px;">
                <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#CBD5E1" stroke-width="1.5" style="margin-bottom: 12px;"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                <h5 style="font-size: 0.9375rem; font-weight: 700; color: #0F172A; margin: 0 0 6px 0;">No Agenda Items Found</h5>
                <p style="font-size: 0.8125rem; color: #64748B; margin: 0;">Try enabling more categories in the Calendars filter card on the right.</p>
            </div>
        `;
        return;
    }

    const grouped = {};
    sortedEvts.forEach(evt => {
        if (!grouped[evt.dateStr]) grouped[evt.dateStr] = [];
        grouped[evt.dateStr].push(evt);
    });

    const dateKeys = Object.keys(grouped);
    const totalGroups = dateKeys.length;
    const perPage = mainCalState.agendaPerPage || 4;
    const totalPages = Math.ceil(totalGroups / perPage) || 1;

    if (mainCalState.agendaPage > totalPages) mainCalState.agendaPage = totalPages;
    if (mainCalState.agendaPage < 1) mainCalState.agendaPage = 1;

    const currentPage = mainCalState.agendaPage;
    const pageKeys = dateKeys.slice((currentPage - 1) * perPage, currentPage * perPage);

    containerEl.innerHTML = '';
    const mainListDiv = document.createElement('div');
    mainListDiv.style.cssText = 'display: flex; flex-direction: column; gap: 16px;';

    const todayStr = formatDateToYYYYMMDD(mainCalState.todayDate);

    pageKeys.forEach(dateStr => {
        const dObj = new Date(dateStr + 'T00:00:00');
        const dayName = dObj.toLocaleDateString('en-US', { weekday: 'long' });
        const monthName = mainMonthNames[dObj.getMonth()];
        const dateNum = dObj.getDate();
        const year = dObj.getFullYear();

        const isToday = (dateStr === todayStr);
        const headerTitle = `📅 ${dayName}, ${monthName} ${dateNum}, ${year}` + (isToday ? ' (Today)' : '');

        const groupDiv = document.createElement('div');
        groupDiv.innerHTML = `
            <div style="font-size: 0.8125rem; font-weight: 800; color: ${isToday ? '#2563EB' : '#475569'}; margin-bottom: 8px;">
                <span>${headerTitle}</span>
            </div>
        `;

        grouped[dateStr].forEach(evt => {
            const initial = evt.company ? evt.company.charAt(0).toUpperCase() : 'E';
            const card = document.createElement('div');
            card.style.cssText = 'background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 12px; padding: 14px 18px; display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; cursor: pointer; transition: all 0.15s ease;';
            card.innerHTML = `
                <div style="display: flex; align-items: center; gap: 14px;">
                    <div style="width: 42px; height: 42px; border-radius: 10px; background: ${evt.badgeColor || '#2563EB'}; color: #FFF; font-weight: 800; display: flex; align-items: center; justify-content: center; font-size: 1.125rem;">${initial}</div>
                    <div>
                        <strong style="color: #0F172A; font-size: 0.9375rem; display: block;">${evt.company} — ${evt.title}</strong>
                        <span style="font-size: 0.75rem; color: #64748B;">${evt.timeStr} – ${evt.endTimeStr || ''} • ${evt.details || ''}</span>
                    </div>
                </div>
                <button type="button" class="btn-outline-action" style="padding: 6px 14px; font-size: 0.75rem; font-weight: 600;">View Details</button>
            `;
            card.addEventListener('click', () => {
                openCalendarEventDetailsModal(evt.id);
            });
            groupDiv.appendChild(card);
        });

        mainListDiv.appendChild(groupDiv);
    });

    containerEl.appendChild(mainListDiv);

    // Append Pagination Bar
    if (totalPages > 1) {
        const pagDiv = document.createElement('div');
        pagDiv.style.cssText = 'display: flex; justify-content: space-between; align-items: center; margin-top: 20px; padding: 14px 18px; background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 12px; font-size: 0.8125rem; color: #64748B;';

        let pageBtnsHtml = '';
        for (let p = 1; p <= totalPages; p++) {
            const isActive = (p === currentPage);
            pageBtnsHtml += `<button type="button" class="agenda-page-btn" data-page="${p}" style="padding: 5px 11px; border-radius: 8px; border: ${isActive ? 'none' : '1px solid #CBD5E1'}; background: ${isActive ? '#2563EB' : '#FFFFFF'}; color: ${isActive ? '#FFFFFF' : '#475569'}; font-weight: ${isActive ? '700' : '500'}; font-size: 0.78125rem; cursor: pointer;">${p}</button>`;
        }

        pagDiv.innerHTML = `
            <div>
                Page <strong style="color: #0F172A;">${currentPage}</strong> of <strong style="color: #0F172A;">${totalPages}</strong> (${sortedEvts.length} events)
            </div>
            <div style="display: flex; gap: 8px; align-items: center;">
                <button type="button" id="btn-agenda-prev" class="btn-outline-action" style="padding: 6px 12px; font-size: 0.78125rem; font-weight: 600; ${currentPage <= 1 ? 'opacity: 0.4; cursor: not-allowed;' : ''}">← Previous</button>
                <div style="display: flex; gap: 4px;">${pageBtnsHtml}</div>
                <button type="button" id="btn-agenda-next" class="btn-outline-action" style="padding: 6px 12px; font-size: 0.78125rem; font-weight: 600; ${currentPage >= totalPages ? 'opacity: 0.4; cursor: not-allowed;' : ''}">Next →</button>
            </div>
        `;

        containerEl.appendChild(pagDiv);

        // Attach listeners for Agenda Pagination
        document.getElementById('btn-agenda-prev')?.addEventListener('click', () => {
            if (mainCalState.agendaPage > 1) {
                mainCalState.agendaPage--;
                renderMainAgendaView();
            }
        });

        document.getElementById('btn-agenda-next')?.addEventListener('click', () => {
            if (mainCalState.agendaPage < totalPages) {
                mainCalState.agendaPage++;
                renderMainAgendaView();
            }
        });

        document.querySelectorAll('.agenda-page-btn').forEach(b => {
            b.addEventListener('click', () => {
                const targetP = parseInt(b.getAttribute('data-page'), 10);
                if (!isNaN(targetP)) {
                    mainCalState.agendaPage = targetP;
                    renderMainAgendaView();
                }
            });
        });
    }
}

// --- EVENT DETAILS MODAL & ADD EVENT MODAL LOGIC ---
// --- EVENT DETAILS MODAL & ADD EVENT MODAL LOGIC ---
let activeCalendarEventId = null;
let editingCalendarEventId = null;

function openCalendarEventDetailsModal(evtId) {
    const evt = mainCalState.events.find(e => e.id == evtId) || mainCalState.events[0];
    if (!evt) return;
    activeCalendarEventId = evt.id;

    // Reset Tabs to Details
    document.querySelectorAll('#cal-details-tabs .cal-tab-btn').forEach(b => {
        b.style.background = 'transparent';
        b.style.color = '#64748B';
        b.style.fontWeight = '600';
        b.classList.remove('active');
    });
    const firstTab = document.querySelector('#cal-details-tabs .cal-tab-btn[data-tab="details"]');
    if (firstTab) {
        firstTab.style.background = '#EFF6FF';
        firstTab.style.color = '#2563EB';
        firstTab.style.fontWeight = '700';
        firstTab.classList.add('active');
    }
    document.querySelectorAll('#cal-details-tab-content .cal-tab-pane').forEach(pane => {
        pane.style.display = 'none';
    });
    const detailsPane = document.getElementById('cal-tab-pane-details');
    if (detailsPane) detailsPane.style.display = 'block';

    // Reset Notes Input
    const notesInput = document.getElementById('cal-evt-notes-input');
    if (notesInput) notesInput.value = evt.notes || '';

    // Populate Header
    const titleEl = document.getElementById('cal-details-title');
    const subtitleEl = document.getElementById('cal-details-subtitle');
    const badgeEl = document.getElementById('cal-details-badge');
    const iconBoxEl = document.getElementById('cal-details-icon-box');

    if (titleEl) titleEl.textContent = `${evt.company} - ${evt.title}`;
    if (subtitleEl) subtitleEl.textContent = `${evt.role || 'Software Engineer'} • ${evt.company}`;
    if (badgeEl) {
        badgeEl.textContent = evt.type ? (evt.type.charAt(0).toUpperCase() + evt.type.slice(1)) : 'Interview';
        badgeEl.style.background = evt.badgeBg || '#F3E8FF';
        badgeEl.style.color = evt.badgeText || '#7E22CE';
    }
    if (iconBoxEl) {
        iconBoxEl.style.background = evt.badgeBg || '#F3E8FF';
        iconBoxEl.style.color = evt.badgeColor || '#8B5CF6';
    }

    // Populate Meta Strip
    const metaDate = document.getElementById('cal-details-meta-date');
    const metaTime = document.getElementById('cal-details-meta-time');
    const metaLoc = document.getElementById('cal-details-meta-location');

    if (metaDate) {
        const dObj = new Date(evt.dateStr + 'T00:00:00');
        const dStr = dObj.toLocaleDateString('en-US', { weekday: 'short', month: 'short', day: 'numeric', year: 'numeric' });
        metaDate.textContent = `📅 ${dStr}`;
    }
    if (metaTime) metaTime.textContent = `⏰ ${evt.timeStr} – ${evt.endTimeStr || '11:00 AM'} (1 hour)`;
    if (metaLoc) metaLoc.textContent = `📍 ${evt.platform || 'Google Meet'}`;

    // Description & Links
    const descEl = document.getElementById('cal-details-desc');
    const linkUrl = document.getElementById('cal-details-link-url');
    const joinBtn = document.getElementById('cal-details-join-btn');
    const quickJoinBtn = document.getElementById('btn-quick-join');

    if (descEl) descEl.textContent = evt.details || 'Technical interview round focusing on Data Structures, Algorithms and System Design.';
    if (linkUrl) {
        linkUrl.href = evt.link || 'https://meet.google.com/abc-defg';
        linkUrl.textContent = `${(evt.link || 'meet.google.com/abc-defg').replace('https://', '')} ↗`;
    }
    if (joinBtn) joinBtn.href = evt.link || 'https://meet.google.com/abc-defg';
    if (quickJoinBtn) quickJoinBtn.href = evt.link || 'https://meet.google.com/abc-defg';

    // Details Table
    const typeEl = document.getElementById('cal-details-type');
    const interviewerEl = document.getElementById('cal-details-interviewer');
    const durationEl = document.getElementById('cal-details-duration');

    if (typeEl) typeEl.textContent = evt.title;
    if (interviewerEl) interviewerEl.textContent = evt.interviewer || 'Rahul Sharma';
    if (durationEl) durationEl.textContent = '1 hour';

    // Hide dropdown menus if open
    document.getElementById('cal-details-more-menu').style.display = 'none';
    document.getElementById('cal-reminder-menu').style.display = 'none';

    // Open Modal
    document.getElementById('modal-calendar-event-details')?.classList.add('show');
}

function openEditCalendarEventModal(evtId) {
    const evt = mainCalState.events.find(e => e.id == evtId);
    if (!evt) return;
    editingCalendarEventId = evt.id;

    // Reset Top Tabs to Details
    document.querySelectorAll('#add-evt-tabs .add-tab-btn').forEach(b => {
        b.style.background = 'transparent';
        b.style.color = '#64748B';
        b.style.fontWeight = '600';
        b.classList.remove('active');
    });
    const firstTab = document.querySelector('#add-evt-tabs .add-tab-btn[data-tab="details"]');
    if (firstTab) {
        firstTab.style.background = '#EFF6FF';
        firstTab.style.color = '#2563EB';
        firstTab.style.fontWeight = '700';
        firstTab.classList.add('active');
    }
    document.querySelectorAll('#form-cal-add-event .add-tab-pane').forEach(p => p.style.display = 'none');
    const detailsPane = document.getElementById('add-tab-pane-details');
    if (detailsPane) detailsPane.style.display = 'flex';

    // Set Modal Titles
    const modalTitle = document.getElementById('add-modal-title');
    const submitText = document.getElementById('btn-submit-add-text');
    if (modalTitle) modalTitle.textContent = 'Edit Event';
    if (submitText) submitText.textContent = 'Save Changes';

    // Pre-populate fields in Add/Edit modal
    const titleInput = document.getElementById('add-evt-title');
    const companyInput = document.getElementById('add-evt-company');
    const roleInput = document.getElementById('add-evt-role');
    const dateInput = document.getElementById('add-evt-date');
    const startTimeInput = document.getElementById('add-evt-start-time');
    const endTimeInput = document.getElementById('add-evt-end-time');
    const platformInput = document.getElementById('add-evt-platform');
    const linkInput = document.getElementById('add-evt-link');
    const descInput = document.getElementById('add-evt-desc');

    if (titleInput) titleInput.value = evt.title || '';
    if (companyInput) companyInput.value = evt.company || '';
    if (roleInput) roleInput.value = evt.role || '';
    if (dateInput) dateInput.value = evt.dateStr || '2025-05-29';
    if (startTimeInput) startTimeInput.value = evt.timeStr || '10:00 AM';
    if (endTimeInput) endTimeInput.value = evt.endTimeStr || '11:00 AM';
    if (platformInput) platformInput.value = evt.platform || 'Google Meet';
    if (linkInput) linkInput.value = evt.link || 'https://meet.google.com/abc-defg';
    if (descInput) descInput.value = evt.details || '';

    // Set correct type pill active
    document.querySelectorAll('#add-evt-type-pills .evt-type-pill').forEach(p => {
        p.style.border = '1px solid #E2E8F0';
        p.classList.remove('active');
        if (p.getAttribute('data-type') === (evt.type || 'interview')) {
            p.style.border = '1.5px solid #8B5CF6';
            p.classList.add('active');
        }
    });

    // Close Details modal & Open Add/Edit modal
    document.getElementById('modal-calendar-event-details')?.classList.remove('show');
    document.getElementById('modal-calendar-add-event')?.classList.add('show');
}

function initCalendarModals() {
    // 1. Close Event Details Modal
    document.getElementById('btn-close-cal-details')?.addEventListener('click', () => {
        document.getElementById('modal-calendar-event-details')?.classList.remove('show');
    });

    document.getElementById('modal-calendar-event-details')?.addEventListener('click', (e) => {
        if (e.target.id === 'modal-calendar-event-details') {
            document.getElementById('modal-calendar-event-details')?.classList.remove('show');
        }
    });

    // Event Details Nav Tabs Switcher (5 Tabs)
    document.querySelectorAll('#cal-details-tabs .cal-tab-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            const tabTarget = btn.getAttribute('data-tab');
            document.querySelectorAll('#cal-details-tabs .cal-tab-btn').forEach(b => {
                b.style.background = 'transparent';
                b.style.color = '#64748B';
                b.style.fontWeight = '600';
                b.classList.remove('active');
            });
            btn.style.background = '#EFF6FF';
            btn.style.color = '#2563EB';
            btn.style.fontWeight = '700';
            btn.classList.add('active');

            document.querySelectorAll('#cal-details-tab-content .cal-tab-pane').forEach(pane => {
                pane.style.display = 'none';
            });
            const targetPane = document.getElementById(`cal-tab-pane-${tabTarget}`);
            if (targetPane) targetPane.style.display = 'block';
        });
    });

    // Save Notes Button inside Notes Tab Pane
    document.getElementById('btn-save-cal-notes')?.addEventListener('click', () => {
        const notesVal = document.getElementById('cal-evt-notes-input')?.value || '';
        const evt = mainCalState.events.find(e => e.id == activeCalendarEventId);
        if (evt) {
            evt.notes = notesVal;
        }
        showToast('Event notes saved successfully! 📝');
    });

    // Header Action: Edit Event Buttons
    document.getElementById('btn-cal-details-edit')?.addEventListener('click', () => {
        if (activeCalendarEventId) openEditCalendarEventModal(activeCalendarEventId);
    });

    // Header Action: Three Dots Dropdown Toggle & Items
    const moreBtn = document.getElementById('btn-cal-details-more');
    const moreMenu = document.getElementById('cal-details-more-menu');

    moreBtn?.addEventListener('click', (e) => {
        e.stopPropagation();
        if (moreMenu) {
            moreMenu.style.display = moreMenu.style.display === 'none' || !moreMenu.style.display ? 'block' : 'none';
        }
    });

    document.addEventListener('click', (e) => {
        if (moreMenu && !moreMenu.contains(e.target) && e.target !== moreBtn) {
            moreMenu.style.display = 'none';
        }
        const remMenu = document.getElementById('cal-reminder-menu');
        const remBtn = document.getElementById('btn-cal-change-reminder');
        if (remMenu && !remMenu.contains(e.target) && e.target !== remBtn) {
            remMenu.style.display = 'none';
        }
    });

    document.getElementById('menu-item-edit-evt')?.addEventListener('click', () => {
        moreMenu.style.display = 'none';
        if (activeCalendarEventId) openEditCalendarEventModal(activeCalendarEventId);
    });

    document.getElementById('menu-item-dup-evt')?.addEventListener('click', () => {
        moreMenu.style.display = 'none';
        const evt = mainCalState.events.find(e => e.id == activeCalendarEventId);
        if (evt) {
            const dupEvt = { ...evt, id: Date.now(), title: `${evt.title} (Copy)` };
            mainCalState.events.push(dupEvt);
            renderMainCalendar();
            document.getElementById('modal-calendar-event-details')?.classList.remove('show');
            showToast(`Event duplicated: "${dupEvt.title}" 📋`);
        }
    });

    document.getElementById('menu-item-export-ical')?.addEventListener('click', () => {
        moreMenu.style.display = 'none';
        showToast('Exported event as iCal (.ics) file! 📅');
    });

    document.getElementById('menu-item-copy-link')?.addEventListener('click', () => {
        moreMenu.style.display = 'none';
        const evt = mainCalState.events.find(e => e.id == activeCalendarEventId);
        if (evt && evt.link) {
            navigator.clipboard?.writeText(evt.link);
            showToast('Meeting link copied to clipboard! 🔗');
        } else {
            showToast('Meeting link copied! 🔗');
        }
    });

    document.getElementById('menu-item-del-evt')?.addEventListener('click', () => {
        moreMenu.style.display = 'none';
        if (activeCalendarEventId) {
            mainCalState.events = mainCalState.events.filter(e => e.id != activeCalendarEventId);
            renderMainCalendar();
            document.getElementById('modal-calendar-event-details')?.classList.remove('show');
            showToast('Event deleted successfully 🗑️');
        }
    });

    // Reminder Banner "Change ∨" Dropdown Menu
    const changeRemBtn = document.getElementById('btn-cal-change-reminder');
    const remMenu = document.getElementById('cal-reminder-menu');

    changeRemBtn?.addEventListener('click', (e) => {
        e.stopPropagation();
        if (remMenu) {
            remMenu.style.display = remMenu.style.display === 'none' || !remMenu.style.display ? 'block' : 'none';
        }
    });

    document.querySelectorAll('.cal-reminder-opt').forEach(opt => {
        opt.addEventListener('click', () => {
            const timeLabel = opt.getAttribute('data-time') || '30 mins';
            const remText = document.getElementById('cal-reminder-text');
            if (remText) {
                remText.textContent = `You will be reminded ${timeLabel} before this event.`;
            }
            if (remMenu) remMenu.style.display = 'none';
            showToast(`Reminder set for ${timeLabel} before event! 🔔`);
        });
    });

    // Preparation Checklist checkboxes
    document.querySelectorAll('.cal-checklist-cb').forEach(cb => {
        cb.addEventListener('change', () => {
            updateChecklistProgress();
        });
    });

    // Delete Event Button in Quick Actions
    document.getElementById('btn-delete-event')?.addEventListener('click', () => {
        if (activeCalendarEventId) {
            mainCalState.events = mainCalState.events.filter(e => e.id != activeCalendarEventId);
            renderMainCalendar();
            document.getElementById('modal-calendar-event-details')?.classList.remove('show');
            showToast('Event deleted successfully 🗑️');
        }
    });

    // Quick Action Toast Buttons
    document.getElementById('btn-add-gcal')?.addEventListener('click', () => showToast('Added to Google Calendar! 📅'));
    document.getElementById('btn-add-outlook')?.addEventListener('click', () => showToast('Added to Outlook Calendar! 🗓️'));
    document.getElementById('btn-set-reminder')?.addEventListener('click', () => showToast('Reminder set for 30 minutes before 🔔'));
    document.getElementById('btn-mark-completed')?.addEventListener('click', () => showToast('Marked event as completed! ✓'));

    // 2. Add Event Modal logic
    const addModal = document.getElementById('modal-calendar-add-event');

    // Add Event Modal 3 Top Tabs Switcher
    document.querySelectorAll('#add-evt-tabs .add-tab-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            const targetTab = btn.getAttribute('data-tab');
            document.querySelectorAll('#add-evt-tabs .add-tab-btn').forEach(b => {
                b.style.background = 'transparent';
                b.style.color = '#64748B';
                b.style.fontWeight = '600';
                b.classList.remove('active');
            });
            btn.style.background = '#EFF6FF';
            btn.style.color = '#2563EB';
            btn.style.fontWeight = '700';
            btn.classList.add('active');

            document.querySelectorAll('#form-cal-add-event .add-tab-pane').forEach(pane => {
                pane.style.display = 'none';
            });
            const targetPane = document.getElementById(`add-tab-pane-${targetTab}`);
            if (targetPane) targetPane.style.display = 'flex';
        });
    });

    // Trigger "+ Add Event" from section top button
    document.getElementById('btn-cal-add-event')?.addEventListener('click', () => {
        editingCalendarEventId = null;
        const form = document.getElementById('form-cal-add-event');
        if (form) form.reset();

        const modalTitle = document.getElementById('add-modal-title');
        const submitText = document.getElementById('btn-submit-add-text');
        if (modalTitle) modalTitle.textContent = 'Add Event';
        if (submitText) submitText.textContent = 'Create Event';

        // Reset Top Tabs to Details
        document.querySelectorAll('#add-evt-tabs .add-tab-btn').forEach(b => {
            b.style.background = 'transparent';
            b.style.color = '#64748B';
            b.style.fontWeight = '600';
            b.classList.remove('active');
        });
        const firstTab = document.querySelector('#add-evt-tabs .add-tab-btn[data-tab="details"]');
        if (firstTab) {
            firstTab.style.background = '#EFF6FF';
            firstTab.style.color = '#2563EB';
            firstTab.style.fontWeight = '700';
            firstTab.classList.add('active');
        }
        document.querySelectorAll('#form-cal-add-event .add-tab-pane').forEach(p => p.style.display = 'none');
        const detailsPane = document.getElementById('add-tab-pane-details');
        if (detailsPane) detailsPane.style.display = 'flex';

        addModal?.classList.add('show');
    });

    document.getElementById('btn-close-cal-add')?.addEventListener('click', () => {
        addModal?.classList.remove('show');
    });

    document.getElementById('btn-cancel-cal-add')?.addEventListener('click', () => {
        addModal?.classList.remove('show');
    });

    addModal?.addEventListener('click', (e) => {
        if (e.target.id === 'modal-calendar-add-event') {
            addModal.classList.remove('show');
        }
    });

    // Event Type Pills Selector in Add Modal
    let selectedAddType = 'interview';
    document.querySelectorAll('#add-evt-type-pills .evt-type-pill').forEach(pill => {
        pill.addEventListener('click', () => {
            document.querySelectorAll('#add-evt-type-pills .evt-type-pill').forEach(p => {
                p.style.border = '1px solid #E2E8F0';
                p.classList.remove('active');
            });
            pill.style.border = '1.5px solid #8B5CF6';
            pill.classList.add('active');
            selectedAddType = pill.getAttribute('data-type') || 'interview';
            updateAddEventPreview(selectedAddType);
        });
    });

    // Live Event Preview Update
    const titleInput = document.getElementById('add-evt-title');
    const dateInput = document.getElementById('add-evt-date');
    const startTimeInput = document.getElementById('add-evt-start-time');
    const endTimeInput = document.getElementById('add-evt-end-time');
    const platformInput = document.getElementById('add-evt-platform');
    const descInput = document.getElementById('add-evt-desc');

    [titleInput, dateInput, startTimeInput, endTimeInput, platformInput].forEach(input => {
        input?.addEventListener('input', () => updateAddEventPreview(selectedAddType));
        input?.addEventListener('change', () => updateAddEventPreview(selectedAddType));
    });

    descInput?.addEventListener('input', (e) => {
        const len = e.target.value.length;
        const countEl = document.getElementById('add-evt-char-count');
        if (countEl) countEl.textContent = `${len}/500`;
    });

    function updateAddEventPreview(type) {
        const titleVal = titleInput?.value.trim() || 'Google - Technical Interview';
        const dateVal = dateInput?.value || '2025-05-29';
        const startVal = startTimeInput?.value || '10:00 AM';
        const endVal = endTimeInput?.value || '11:00 AM';
        const platformVal = platformInput?.value || 'Google Meet';

        const prevTitle = document.getElementById('preview-title');
        const prevDate = document.getElementById('preview-date');
        const prevTime = document.getElementById('preview-time');
        const prevLoc = document.getElementById('preview-location');
        const prevBadge = document.getElementById('preview-badge');

        if (prevTitle) prevTitle.textContent = titleVal;
        if (prevTime) prevTime.textContent = `⏰ ${startVal} – ${endVal}`;
        if (prevLoc) prevLoc.textContent = `📍 ${platformVal} ↗`;
        if (prevBadge) prevBadge.textContent = type.charAt(0).toUpperCase() + type.slice(1);

        if (prevDate) {
            const dObj = new Date(dateVal + 'T00:00:00');
            const dStr = dObj.toLocaleDateString('en-US', { weekday: 'short', month: 'short', day: 'numeric', year: 'numeric' });
            prevDate.textContent = `📅 ${dStr}`;
        }
    }

    // Submit Add / Edit Event Form
    document.getElementById('form-cal-add-event')?.addEventListener('submit', (e) => {
        e.preventDefault();
        const titleVal = titleInput?.value.trim() || 'New Event';
        const companyVal = document.getElementById('add-evt-company')?.value.trim() || 'Hyrr';
        const roleVal = document.getElementById('add-evt-role')?.value.trim() || 'Candidate';
        const dateVal = dateInput?.value || '2025-05-29';
        const startVal = startTimeInput?.value || '10:00 AM';
        const endVal = endTimeInput?.value || '11:00 AM';
        const platformVal = platformInput?.value || 'Google Meet';
        const linkVal = document.getElementById('add-evt-link')?.value || 'https://meet.google.com/abc-defg';
        const descVal = descInput?.value || '';

        const colorsMap = {
            interview: { badgeColor: '#8B5CF6', badgeBg: '#F3E8FF', badgeText: '#7E22CE' },
            followup: { badgeColor: '#F59E0B', badgeBg: '#FFFBEB', badgeText: '#B45309' },
            deadline: { badgeColor: '#EF4444', badgeBg: '#FEF2F2', badgeText: '#B91C1C' },
            review: { badgeColor: '#2563EB', badgeBg: '#EFF6FF', badgeText: '#1E40AF' },
            other: { badgeColor: '#10B981', badgeBg: '#ECFDF5', badgeText: '#047857' }
        };

        const colors = colorsMap[selectedAddType] || colorsMap.interview;

        if (editingCalendarEventId) {
            // Update Existing Event
            const existingEvt = mainCalState.events.find(evt => evt.id == editingCalendarEventId);
            if (existingEvt) {
                existingEvt.title = titleVal;
                existingEvt.company = companyVal;
                existingEvt.role = roleVal;
                existingEvt.dateStr = dateVal;
                existingEvt.timeStr = startVal;
                existingEvt.endTimeStr = endVal;
                existingEvt.type = selectedAddType;
                existingEvt.platform = platformVal;
                existingEvt.link = linkVal;
                existingEvt.details = descVal;
                Object.assign(existingEvt, colors);
            }
            editingCalendarEventId = null;
            renderMainCalendar();
            addModal?.classList.remove('show');
            showToast(`Event "${titleVal}" updated successfully! ✏️`);
        } else {
            // Create New Event
            const newEvt = {
                id: Date.now(),
                title: titleVal,
                company: companyVal,
                role: roleVal,
                dateStr: dateVal,
                timeStr: startVal,
                endTimeStr: endVal,
                type: selectedAddType,
                platform: platformVal,
                link: linkVal,
                details: descVal || `${selectedAddType} with ${companyVal}`,
                ...colors
            };

            mainCalState.events.push(newEvt);
            renderMainCalendar();
            addModal?.classList.remove('show');
            showToast(`Event "${titleVal}" added to calendar! 📅`);
        }
    });
}

function updateChecklistProgress() {
    const cbs = document.querySelectorAll('.cal-checklist-cb');
    let checked = 0;
    cbs.forEach(cb => {
        const textSpan = cb.nextElementSibling;
        if (cb.checked) {
            checked++;
            if (textSpan) {
                textSpan.style.textDecoration = 'line-through';
                textSpan.style.color = '#94A3B8';
            }
        } else {
            if (textSpan) {
                textSpan.style.textDecoration = 'none';
                textSpan.style.color = '#0F172A';
            }
        }
    });

    const total = cbs.length || 5;
    const countEl = document.getElementById('cal-prep-count');
    const barEl = document.getElementById('cal-prep-bar');

    if (countEl) countEl.textContent = `${checked} of ${total} completed`;
    if (barEl) barEl.style.width = `${(checked / total) * 100}%`;

    if (checked === total) {
        document.getElementById('modal-prep-completed')?.classList.add('show');
    }
}

// 38. Initialize Saved Jobs Section
function initSavedJobsSection() {
    const savedTabs = document.querySelectorAll('.saved-tab-btn');
    const searchInput = document.getElementById('saved-jobs-search-input');
    const sortSelect = document.getElementById('saved-jobs-sort-select');
    const paginationInfo = document.getElementById('saved-jobs-pagination-info');

    // Pop-up Hover Filter Modal Elements
    const modalSavedFilters = document.getElementById('modal-saved-filters');
    const btnSavedFilterToggle = document.getElementById('btn-saved-filter-toggle');
    const btnCloseSavedFilterModal = document.getElementById('btn-close-saved-filter-modal');
    const btnCancelSavedFilters = document.getElementById('btn-cancel-saved-filters');
    const btnApplySavedFilters = document.getElementById('btn-apply-saved-filters');
    const btnClearSavedFilters = document.getElementById('btn-clear-saved-filters');

    let currentTab = 'all';

    // 1. Pop-Up Hover Filter Modal Open / Close Logic
    const openSavedFilterModal = () => modalSavedFilters?.classList.add('show');
    const closeSavedFilterModal = () => modalSavedFilters?.classList.remove('show');

    if (btnSavedFilterToggle) {
        btnSavedFilterToggle.addEventListener('click', (e) => {
            e.preventDefault();
            e.stopPropagation();
            openSavedFilterModal();
        });
    }

    btnCloseSavedFilterModal?.addEventListener('click', closeSavedFilterModal);
    btnCancelSavedFilters?.addEventListener('click', closeSavedFilterModal);

    modalSavedFilters?.addEventListener('click', (e) => {
        if (e.target === modalSavedFilters) closeSavedFilterModal();
    });

    // 2. Filter Tabs Switching
    savedTabs.forEach(tab => {
        tab.addEventListener('click', () => {
            savedTabs.forEach(t => {
                t.classList.remove('active');
                t.style.color = '#64748B';
                t.style.fontWeight = '600';
                t.style.borderBottom = 'none';
            });
            tab.classList.add('active');
            tab.style.color = '#2563EB';
            tab.style.fontWeight = '700';
            tab.style.borderBottom = '2px solid #2563EB';

            currentTab = tab.getAttribute('data-tab') || 'all';
            filterSavedJobs();
        });
    });

    // 3. Search Input Live Filtering
    if (searchInput) {
        searchInput.addEventListener('input', filterSavedJobs);
    }

    // 4. Main Filter Function
    function filterSavedJobs() {
        const jobCards = document.querySelectorAll('#saved-jobs-list-container .saved-job-card-item');
        const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
        const keywordFilter = document.getElementById('filter-saved-keyword')?.value.toLowerCase().trim() || '';
        const locationFilter = document.getElementById('filter-saved-location')?.value.toLowerCase() || '';
        const jobTypeFilter = document.getElementById('filter-saved-jobtype')?.value.toLowerCase() || '';
        const expiringOnly = document.getElementById('filter-saved-expiring')?.checked || false;

        let visibleCount = 0;

        jobCards.forEach((card, idx) => {
            const cardText = card.textContent.toLowerCase();

            // Tab filter
            let tabMatch = true;
            if (currentTab === 'recent') {
                tabMatch = idx < 3;
            } else if (currentTab === 'expiring') {
                tabMatch = idx % 2 === 0;
            }

            // Search query match
            const searchMatch = !query || cardText.includes(query);

            // Modal filters match
            const keywordMatch = !keywordFilter || cardText.includes(keywordFilter);
            const locationMatch = !locationFilter || cardText.includes(locationFilter);
            const jobTypeMatch = !jobTypeFilter || cardText.includes(jobTypeFilter);
            const expiringMatch = !expiringOnly || (idx % 2 === 0);

            if (tabMatch && searchMatch && keywordMatch && locationMatch && jobTypeMatch && expiringMatch) {
                card.style.display = 'flex';
                visibleCount++;
            } else {
                card.style.display = 'none';
            }
        });

        if (paginationInfo) {
            paginationInfo.textContent = `Showing 1 to ${visibleCount} of ${jobCards.length} saved jobs`;
        }
    }

    // 5. Apply & Clear Saved Filters
    btnApplySavedFilters?.addEventListener('click', () => {
        filterSavedJobs();
        closeSavedFilterModal();
        showToast('Saved jobs filters applied successfully');
    });

    btnClearSavedFilters?.addEventListener('click', () => {
        const kw = document.getElementById('filter-saved-keyword');
        const loc = document.getElementById('filter-saved-location');
        const jt = document.getElementById('filter-saved-jobtype');
        const exp = document.getElementById('filter-saved-exp');
        const smin = document.getElementById('filter-saved-sal-min');
        const smax = document.getElementById('filter-saved-sal-max');
        const expOnly = document.getElementById('filter-saved-expiring');

        if (kw) kw.value = '';
        if (loc) loc.value = '';
        if (jt) jt.value = '';
        if (exp) exp.value = '';
        if (smin) smin.value = '';
        if (smax) smax.value = '';
        if (expOnly) expOnly.checked = false;

        filterSavedJobs();
        showToast('All saved job filters reset');
    });

    // 6. Sort Selector
    if (sortSelect) {
        sortSelect.addEventListener('change', () => {
            const container = document.getElementById('saved-jobs-list-container');
            if (!container) return;
            const jobCards = Array.from(container.querySelectorAll('.saved-job-card-item'));

            const sortVal = sortSelect.value;
            if (sortVal === 'oldest') {
                jobCards.reverse();
            }
            jobCards.forEach(card => container.appendChild(card));
            showToast(`Jobs sorted by ${sortSelect.options[sortSelect.selectedIndex].text}`);
        });
    }

    // 7. Update KPI Count Helper
    function updateSavedKPICount() {
        const activeBookmarks = document.querySelectorAll('.saved-job-card-item .btn-toggle-bookmark.active').length;
        const totalCards = document.querySelectorAll('.saved-job-card-item').length;
        const kpiElem = document.getElementById('kpi-saved-jobs-count');
        if (kpiElem) {
            kpiElem.textContent = totalCards > 0 ? activeBookmarks : 0;
        }
    }

    // 8. View Job Details Modal Control & Dynamic Population
    const viewJobModal = document.getElementById('modal-view-job-details');
    const btnCloseViewJobModal = document.getElementById('btn-close-view-job-modal');

    const closeViewJobModal = () => viewJobModal?.classList.remove('show');

    btnCloseViewJobModal?.addEventListener('click', closeViewJobModal);

    viewJobModal?.addEventListener('click', (e) => {
        if (e.target === viewJobModal) closeViewJobModal();
    });

    // Sub-tab switching inside View Job Details Modal
    document.querySelectorAll('#modal-view-job-details .vjd-sub-tab').forEach(tabBtn => {
        tabBtn.addEventListener('click', () => {
            document.querySelectorAll('#modal-view-job-details .vjd-sub-tab').forEach(b => {
                b.classList.remove('active');
                b.style.background = 'transparent';
                b.style.color = '#64748B';
                b.style.fontWeight = '600';
            });
            tabBtn.classList.add('active');
            tabBtn.style.background = '#EFF6FF';
            tabBtn.style.color = '#2563EB';
            tabBtn.style.fontWeight = '700';

            const targetPane = tabBtn.getAttribute('data-tab');
            document.querySelectorAll('#modal-view-job-details .vjd-pane').forEach(pane => {
                pane.style.display = 'none';
                pane.classList.remove('active');
            });
            const activePane = document.getElementById(`vjd-pane-${targetPane}`);
            if (activePane) {
                activePane.style.display = 'flex';
                activePane.classList.add('active');
            }
        });
    });

    // Dynamic Job Data Presets for Modal
    const companyDataMap = {
        Google: {
            logoClass: 'google-logo', logoText: 'G', logoBg: '#EA4335',
            title: 'Senior Software Engineer', location: 'Bangalore, India', jobType: 'Full-time', dept: 'Software Engineering',
            salary: '₹18 - ₹32 LPA', posted: 'Posted 5 days ago', views: '12,432 views', savedDate: 'Saved on May 29, 2025',
            website: 'https://www.google.com', hq: 'Mountain View, CA, USA', size: '100,000+ employees', industry: 'Technology',
            linkedin: 'https://www.linkedin.com/company/google', tagline: "Organize the world's information and make it universally accessible."
        },
        Microsoft: {
            logoClass: 'microsoft-logo', logoText: 'M', logoBg: '#00A4EF',
            title: 'Backend Developer', location: 'Hyderabad, India', jobType: 'Full-time', dept: 'Cloud & AI Platform',
            salary: '₹14 - ₹24 LPA', posted: 'Posted 11 days ago', views: '8,920 views', savedDate: 'Saved on May 24, 2025',
            website: 'https://www.microsoft.com', hq: 'Redmond, WA, USA', size: '220,000+ employees', industry: 'Software & Cloud',
            linkedin: 'https://www.linkedin.com/company/microsoft', tagline: 'Empower every person and every organization on the planet to achieve more.'
        },
        Amazon: {
            logoClass: 'amazon-logo', logoText: 'a', logoBg: '#FF9900',
            title: 'Software Development Engineer II', location: 'Pune, India', jobType: 'Full-time', dept: 'AWS Infrastructure',
            salary: '₹20 - ₹35 LPA', posted: 'Posted 17 days ago', views: '15,640 views', savedDate: 'Saved on May 18, 2025',
            website: 'https://www.amazon.com', hq: 'Seattle, WA, USA', size: '1,500,000+ employees', industry: 'E-Commerce & Cloud',
            linkedin: 'https://www.linkedin.com/company/amazon', tagline: "Earth's most customer-centric company."
        },
        Deloitte: {
            logoClass: 'deloitte-logo', logoText: 'D.', logoBg: '#86BC25',
            title: 'Consultant - Technology', location: 'Bangalore, India', jobType: 'Full-time', dept: 'Technology Consulting',
            salary: '₹10 - ₹16 LPA', posted: 'Posted 25 days ago', views: '6,410 views', savedDate: 'Saved on May 10, 2025',
            website: 'https://www.deloitte.com', hq: 'New York, NY, USA', size: '450,000+ employees', industry: 'Professional Services',
            linkedin: 'https://www.linkedin.com/company/deloitte', tagline: 'Making an impact that matters.'
        },
        Zoho: {
            logoClass: 'infosys-logo', logoText: 'Z', logoBg: '#EC4899',
            title: 'Full Stack Developer', location: 'Chennai, India', jobType: 'Full-time', dept: 'Web Applications',
            salary: '₹8 - ₹14 LPA', posted: 'Posted 28 days ago', views: '4,150 views', savedDate: 'Saved on May 07, 2025',
            website: 'https://www.zoho.com', hq: 'Chennai, India', size: '15,000+ employees', industry: 'SaaS Solutions',
            linkedin: 'https://www.linkedin.com/company/zoho', tagline: 'Your Life Work, Powered By Our Cloud.'
        },
        Cisco: {
            logoClass: 'infosys-logo', logoText: 'C', logoBg: '#00BCEB',
            title: 'Network Engineer', location: 'Bangalore, India', jobType: 'Full-time', dept: 'Enterprise Networking',
            salary: '₹9 - ₹15 LPA', posted: 'Posted 33 days ago', views: '3,800 views', savedDate: 'Saved on May 02, 2025',
            website: 'https://www.cisco.com', hq: 'San Jose, CA, USA', size: '80,000+ employees', industry: 'Networking & Cybersecurity',
            linkedin: 'https://www.linkedin.com/company/cisco', tagline: 'Connecting people, process, data, and things.'
        }
    };

    let currentModalJobIndex = 0;

    function openViewJobModalByCompany(companyName, jobTitleFromCard = null) {
        const key = Object.keys(companyDataMap).find(k => k.toLowerCase() === companyName.toLowerCase()) || 'Google';
        const data = companyDataMap[key];

        const logoElem = document.getElementById('vjd-modal-logo');
        if (logoElem) {
            logoElem.className = `app-company-logo ${data.logoClass}`;
            logoElem.textContent = data.logoText;
            logoElem.style.background = data.logoBg;
        }

        const infoLogo = document.getElementById('vjd-info-logo');
        if (infoLogo) {
            infoLogo.className = `app-company-logo ${data.logoClass}`;
            infoLogo.textContent = data.logoText;
            infoLogo.style.background = data.logoBg;
        }

        const titleElem = document.getElementById('vjd-modal-title');
        if (titleElem) titleElem.textContent = jobTitleFromCard || data.title;

        const compElem = document.getElementById('vjd-modal-company');
        if (compElem) compElem.textContent = key;

        const infoCompName = document.getElementById('vjd-info-company-name');
        if (infoCompName) infoCompName.textContent = key;

        const compPaneName = document.getElementById('vjd-company-pane-name');
        if (compPaneName) compPaneName.textContent = key;

        const locElem = document.getElementById('vjd-modal-location');
        if (locElem) locElem.textContent = data.location;

        const jtElem = document.getElementById('vjd-modal-jobtype');
        if (jtElem) jtElem.textContent = data.jobType;

        const deptElem = document.getElementById('vjd-modal-dept');
        if (deptElem) deptElem.textContent = data.dept;

        const postedElem = document.getElementById('vjd-modal-posted');
        if (postedElem) postedElem.textContent = data.posted;

        const viewsElem = document.getElementById('vjd-modal-views');
        if (viewsElem) viewsElem.textContent = data.views;

        const savedDateElem = document.getElementById('vjd-saved-date-str');
        if (savedDateElem) savedDateElem.textContent = data.savedDate;

        const salaryElem = document.getElementById('vjd-spec-salary');
        if (salaryElem) salaryElem.textContent = data.salary;

        const websiteElem = document.getElementById('vjd-info-website');
        if (websiteElem) {
            websiteElem.textContent = `${data.website} ↗`;
            websiteElem.href = data.website;
        }

        const hqElem = document.getElementById('vjd-info-hq');
        if (hqElem) hqElem.textContent = data.hq;

        const sizeElem = document.getElementById('vjd-info-size');
        if (sizeElem) sizeElem.textContent = data.size;

        const industryElem = document.getElementById('vjd-info-industry');
        if (industryElem) industryElem.textContent = data.industry;

        const linkedinElem = document.getElementById('vjd-info-linkedin');
        if (linkedinElem) {
            linkedinElem.textContent = `${data.linkedin} ↗`;
            linkedinElem.href = data.linkedin;
        }

        // Reset to Overview sub-tab
        document.querySelectorAll('#modal-view-job-details .vjd-sub-tab').forEach(btn => {
            if (btn.getAttribute('data-tab') === 'overview') btn.click();
        });

        viewJobModal?.classList.add('show');
    }

    // 9. Event Delegation for Job Card Actions
    document.addEventListener('click', (e) => {
        // View Job Button Click (Pop Up Hover Modal matching Image 1)
        const btnView = e.target.closest('.btn-view-saved-job-details');
        if (btnView) {
            e.preventDefault();
            e.stopPropagation();
            const card = btnView.closest('.saved-job-card-item');
            const companyName = card?.querySelector('.job-card-company-name')?.textContent.trim() || btnView.getAttribute('data-company') || 'Google';
            const jobTitle = card?.querySelector('h3')?.textContent.trim() || 'Senior Software Engineer';
            openViewJobModalByCompany(companyName, jobTitle);
            return;
        }

        // Bookmark Toggle Button Click
        const btnBookmark = e.target.closest('.btn-toggle-bookmark');
        if (btnBookmark) {
            e.preventDefault();
            e.stopPropagation();
            const card = btnBookmark.closest('.saved-job-card-item');
            const companyName = card?.querySelector('.job-card-company-name')?.textContent.trim() || 'Job';
            const svgIcon = btnBookmark.querySelector('.bookmark-svg-icon');

            if (btnBookmark.classList.contains('active')) {
                btnBookmark.classList.remove('active');
                if (svgIcon) {
                    svgIcon.setAttribute('fill', 'none');
                    svgIcon.setAttribute('stroke', '#94A3B8');
                }
                showToast(`Removed "${companyName}" from saved jobs`);
            } else {
                btnBookmark.classList.add('active');
                if (svgIcon) {
                    svgIcon.setAttribute('fill', '#DC2626');
                    svgIcon.setAttribute('stroke', '#DC2626');
                }
                showToast(`Saved "${companyName}" to bookmarks`);
            }
            updateSavedKPICount();
            return;
        }

        // 3-Dots Dropdown Trigger Button Click
        const btnMore = e.target.closest('.btn-saved-job-more');
        if (btnMore) {
            e.preventDefault();
            e.stopPropagation();
            const dropdown = btnMore.nextElementSibling;
            const isShown = dropdown?.classList.contains('show');
            closeAllDropdowns();
            if (!isShown) dropdown?.classList.add('show');
            return;
        }

        // Option 1: View Details from Dropdown (Opens Pop-up Modal)
        const optViewDetails = e.target.closest('.opt-saved-view-details');
        if (optViewDetails) {
            e.preventDefault();
            e.stopPropagation();
            const card = optViewDetails.closest('.saved-job-card-item');
            const companyName = card?.querySelector('.job-card-company-name')?.textContent.trim() || 'Google';
            const jobTitle = card?.querySelector('h3')?.textContent.trim() || 'Senior Software Engineer';
            closeAllDropdowns();
            openViewJobModalByCompany(companyName, jobTitle);
            return;
        }

        // Option 2: Apply Now from Dropdown
        const optApply = e.target.closest('.opt-saved-apply');
        if (optApply) {
            e.preventDefault();
            e.stopPropagation();
            const card = optApply.closest('.saved-job-card-item');
            const companyName = card?.querySelector('.job-card-company-name')?.textContent.trim() || 'Company';
            closeAllDropdowns();
            showToast(`Application initiated for ${companyName}`);
            return;
        }

        // Option 3: Copy Job Link from Dropdown
        const optCopyLink = e.target.closest('.opt-saved-copy-link');
        if (optCopyLink) {
            e.preventDefault();
            e.stopPropagation();
            const card = optCopyLink.closest('.saved-job-card-item');
            const companyName = card?.querySelector('.job-card-company-name')?.textContent.trim() || 'Job';
            const dummyUrl = `https://careertrack.io/jobs/${companyName.toLowerCase().replace(/\s+/g, '-')}`;
            navigator.clipboard.writeText(dummyUrl).then(() => {
                showToast(`Job link for ${companyName} copied to clipboard`);
            }).catch(() => {
                showToast(`Copied job link: ${dummyUrl}`);
            });
            closeAllDropdowns();
            return;
        }

        // Option 4: Remove Job from Dropdown
        const optRemove = e.target.closest('.opt-saved-remove');
        if (optRemove) {
            e.preventDefault();
            e.stopPropagation();
            const card = optRemove.closest('.saved-job-card-item');
            closeAllDropdowns();
            triggerSingleRemoveConfirmation(card);
            return;
        }
    });

    // Read More Expand / Collapse Toggle inside Overview Pane
    const btnVjdReadMore = document.getElementById('vjd-read-more-btn');
    const vjdMoreContent = document.getElementById('vjd-desc-more-content');
    const vjdReadMoreArrow = document.getElementById('vjd-read-more-arrow');

    btnVjdReadMore?.addEventListener('click', () => {
        const isExpanded = btnVjdReadMore.getAttribute('data-expanded') === 'true';
        if (isExpanded) {
            btnVjdReadMore.setAttribute('data-expanded', 'false');
            if (vjdMoreContent) vjdMoreContent.style.display = 'none';
            if (vjdReadMoreArrow) vjdReadMoreArrow.style.transform = 'rotate(0deg)';
            btnVjdReadMore.childNodes[0].textContent = 'Read more ';
        } else {
            btnVjdReadMore.setAttribute('data-expanded', 'true');
            if (vjdMoreContent) vjdMoreContent.style.display = 'block';
            if (vjdReadMoreArrow) vjdReadMoreArrow.style.transform = 'rotate(180deg)';
            btnVjdReadMore.childNodes[0].textContent = 'Read less ';
        }
    });

    // Save Notes Button inside View Job Details Notes Tab
    document.getElementById('btn-save-vjd-notes')?.addEventListener('click', () => {
        const comp = document.getElementById('vjd-modal-company')?.textContent || 'Job';
        showToast(`Notes saved for ${comp} opportunity! 📝`);
    });

    // Three Dots Header Button & Dropdown inside View Job Details Modal
    const vjdMoreBtn = document.getElementById('vjd-modal-more-btn');
    const vjdMoreDropdown = document.getElementById('vjd-more-dropdown');

    vjdMoreBtn?.addEventListener('click', (e) => {
        e.stopPropagation();
        if (vjdMoreDropdown) {
            const isVisible = vjdMoreDropdown.style.display === 'block';
            vjdMoreDropdown.style.display = isVisible ? 'none' : 'block';
        }
    });

    document.addEventListener('click', (e) => {
        if (vjdMoreDropdown && !vjdMoreDropdown.contains(e.target) && e.target !== vjdMoreBtn) {
            vjdMoreDropdown.style.display = 'none';
        }
    });

    // Three-Dots Dropdown Item Actions
    document.getElementById('vjd-more-opt-share')?.addEventListener('click', () => {
        if (vjdMoreDropdown) vjdMoreDropdown.style.display = 'none';
        openShareJobModal();
    });

    document.getElementById('vjd-more-opt-copy')?.addEventListener('click', () => {
        if (vjdMoreDropdown) vjdMoreDropdown.style.display = 'none';
        const comp = document.getElementById('vjd-modal-company')?.textContent || 'Google';
        const url = `https://careertrack.io/jobs/${comp.toLowerCase().replace(/\s+/g, '-')}`;
        navigator.clipboard?.writeText(url).then(() => showToast('Job link copied to clipboard 📋'));
    });

    document.getElementById('vjd-more-opt-apply')?.addEventListener('click', () => {
        if (vjdMoreDropdown) vjdMoreDropdown.style.display = 'none';
        const comp = document.getElementById('vjd-modal-company')?.textContent || 'Google';
        window.open('https://careers.google.com', '_blank');
        showToast(`Redirecting to ${comp} application page 🚀`);
    });

    document.getElementById('vjd-more-opt-report')?.addEventListener('click', () => {
        if (vjdMoreDropdown) vjdMoreDropdown.style.display = 'none';
        openReportJobModal();
    });

    document.getElementById('vjd-more-opt-remove')?.addEventListener('click', () => {
        if (vjdMoreDropdown) vjdMoreDropdown.style.display = 'none';
        triggerSingleRemoveConfirmation();
    });

    // Single Saved Job Remove Confirmation Popup Flow
    const modalSingleRemove = document.getElementById('modal-confirm-remove-single-saved');
    const btnCancelSingleRemove = document.getElementById('btn-cancel-remove-single-saved');
    const btnConfirmSingleRemoveSubmit = document.getElementById('btn-confirm-remove-single-saved-submit');
    let pendingRemoveTargetCard = null;

    function triggerSingleRemoveConfirmation(cardItem = null) {
        const comp = document.getElementById('vjd-modal-company')?.textContent || 'Google';
        const title = document.getElementById('vjd-modal-title')?.textContent || 'Senior Software Engineer';

        const elemTitle = document.getElementById('confirm-single-saved-job-title');
        const elemComp = document.getElementById('confirm-single-saved-company-name');

        if (elemTitle) elemTitle.textContent = cardItem ? (cardItem.querySelector('h3')?.textContent.trim() || title) : title;
        if (elemComp) elemComp.textContent = cardItem ? (cardItem.querySelector('.job-card-company-name')?.textContent.trim() || comp) : comp;

        pendingRemoveTargetCard = cardItem;
        modalSingleRemove?.classList.add('show');
    }

    btnCancelSingleRemove?.addEventListener('click', () => {
        modalSingleRemove?.classList.remove('show');
        pendingRemoveTargetCard = null;
    });

    modalSingleRemove?.addEventListener('click', (e) => {
        if (e.target === modalSingleRemove) {
            modalSingleRemove.classList.remove('show');
            pendingRemoveTargetCard = null;
        }
    });

    btnConfirmSingleRemoveSubmit?.addEventListener('click', () => {
        const comp = document.getElementById('confirm-single-saved-company-name')?.textContent || 'Job';
        modalSingleRemove?.classList.remove('show');
        closeViewJobModal();

        if (pendingRemoveTargetCard) {
            pendingRemoveTargetCard.style.transition = 'all 0.3s ease';
            pendingRemoveTargetCard.style.opacity = '0';
            pendingRemoveTargetCard.style.transform = 'scale(0.95)';
            setTimeout(() => {
                pendingRemoveTargetCard.remove();
                updateSavedKPICount();
                filterSavedJobs();
                showToast(`"${comp}" removed from saved jobs`);
                pendingRemoveTargetCard = null;
            }, 300);
        } else {
            // Remove matching card from saved list if removed via modal
            const cards = document.querySelectorAll('.saved-job-card-item');
            cards.forEach(c => {
                const cName = c.querySelector('.job-card-company-name')?.textContent.trim();
                if (cName && cName.toLowerCase() === comp.toLowerCase()) {
                    c.style.transition = 'all 0.3s ease';
                    c.style.opacity = '0';
                    c.style.transform = 'scale(0.95)';
                    setTimeout(() => {
                        c.remove();
                        updateSavedKPICount();
                        filterSavedJobs();
                    }, 300);
                }
            });
            showToast(`"${comp}" removed from saved jobs`);
        }
    });

    // 10. Action Handlers inside View Job Details Modal
    document.getElementById('btn-vjd-view-linkedin')?.addEventListener('click', () => {
        const comp = document.getElementById('vjd-modal-company')?.textContent || 'Company';
        window.open(`https://www.linkedin.com/company/${comp.toLowerCase()}`, '_blank');
        showToast(`Opening ${comp} on LinkedIn`);
    });

    document.getElementById('btn-vjd-copy-link')?.addEventListener('click', () => {
        const comp = document.getElementById('vjd-modal-company')?.textContent || 'Job';
        const url = `https://careertrack.io/jobs/${comp.toLowerCase().replace(/\s+/g, '-')}`;
        navigator.clipboard.writeText(url).then(() => showToast('Job link copied to clipboard'));
    });

    document.getElementById('vjd-share-label')?.addEventListener('click', openShareJobModal);

    // Share Job Modal Control & Logic
    const modalShareJob = document.getElementById('modal-share-job');
    const btnCloseShareJobModal = document.getElementById('btn-close-share-job-modal');
    const btnShareModalCopyLink = document.getElementById('btn-share-modal-copy-link');

    function openShareJobModal() {
        const comp = document.getElementById('vjd-modal-company')?.textContent || 'Google';
        const title = document.getElementById('vjd-modal-title')?.textContent || 'Senior Software Engineer';
        const subtitle = document.getElementById('share-job-modal-subtitle');
        const urlInput = document.getElementById('share-job-url-input');

        if (subtitle) subtitle.textContent = `${title} at ${comp}`;
        if (urlInput) urlInput.value = `https://careertrack.io/jobs/${comp.toLowerCase().replace(/\s+/g, '-')}-${title.toLowerCase().replace(/\s+/g, '-')}`;

        modalShareJob?.classList.add('show');
    }

    btnCloseShareJobModal?.addEventListener('click', () => modalShareJob?.classList.remove('show'));

    modalShareJob?.addEventListener('click', (e) => {
        if (e.target === modalShareJob) modalShareJob.classList.remove('show');
    });

    btnShareModalCopyLink?.addEventListener('click', () => {
        const urlInput = document.getElementById('share-job-url-input');
        if (urlInput) {
            navigator.clipboard?.writeText(urlInput.value).then(() => {
                showToast('Job link copied to clipboard! 📋');
                btnShareModalCopyLink.style.background = '#10B981';
                btnShareModalCopyLink.querySelector('span').textContent = 'Copied! ✓';
                setTimeout(() => {
                    btnShareModalCopyLink.style.background = '#2563EB';
                    btnShareModalCopyLink.querySelector('span').textContent = 'Copy';
                }, 2000);
            });
        }
    });

    document.querySelectorAll('.share-social-item').forEach(item => {
        item.addEventListener('click', () => {
            const platform = item.getAttribute('data-social');
            const comp = document.getElementById('vjd-modal-company')?.textContent || 'Google';
            modalShareJob?.classList.remove('show');
            showToast(`Sharing ${comp} position on ${platform.toUpperCase()} 🚀`);
        });
    });

    // Report Job Modal Control & Logic
    const modalReportJob = document.getElementById('modal-report-job');
    const btnCloseReportJobModal = document.getElementById('btn-close-report-job-modal');
    const btnCancelReportJobModal = document.getElementById('btn-cancel-report-job-modal');
    const formReportJobModal = document.getElementById('form-report-job-modal');

    function openReportJobModal() {
        const comp = document.getElementById('vjd-modal-company')?.textContent || 'Google';
        const title = document.getElementById('vjd-modal-title')?.textContent || 'Senior Software Engineer';
        const subtitle = document.getElementById('report-job-modal-subtitle');

        if (subtitle) subtitle.textContent = `Reporting ${title} position at ${comp}`;
        modalReportJob?.classList.add('show');
    }

    btnCloseReportJobModal?.addEventListener('click', () => modalReportJob?.classList.remove('show'));
    btnCancelReportJobModal?.addEventListener('click', () => modalReportJob?.classList.remove('show'));

    modalReportJob?.addEventListener('click', (e) => {
        if (e.target === modalReportJob) modalReportJob.classList.remove('show');
    });

    formReportJobModal?.addEventListener('submit', (e) => {
        e.preventDefault();
        const details = document.getElementById('report-job-details-textarea')?.value || '';
        formReportJobModal.reset();
        modalReportJob?.classList.remove('show');
        showToast('Thank you! Your report has been submitted to our moderation team ⚠️');
    });

    // Bottom Footer Share Icons Interactive Animations & Actions
    document.querySelectorAll('#modal-view-job-details .vjd-share-btn').forEach(btn => {
        btn.addEventListener('click', (e) => {
            btn.classList.add('copied-anim');
            setTimeout(() => btn.classList.remove('copied-anim'), 600);

            const shareType = btn.getAttribute('data-share');
            const comp = document.getElementById('vjd-modal-company')?.textContent || 'Google';

            if (shareType === 'linkedin') {
                window.open(`https://www.linkedin.com/sharing/share-offsite/?url=https://careertrack.io/jobs/${comp.toLowerCase()}`, '_blank');
                showToast(`Opening LinkedIn share for ${comp} 🚀`);
            } else if (shareType === 'x') {
                window.open(`https://twitter.com/intent/tweet?text=Check%20out%20this%20job%20at%20${comp}`, '_blank');
                showToast(`Opening X/Twitter share for ${comp} 🐦`);
            } else if (shareType === 'whatsapp') {
                window.open(`https://api.whatsapp.com/send?text=Check%20out%20this%20job%20at%20${comp}`, '_blank');
                showToast(`Opening WhatsApp share for ${comp} 💬`);
            }
        });
    });

    document.getElementById('btn-vjd-share-copy')?.addEventListener('click', (e) => {
        const comp = document.getElementById('vjd-modal-company')?.textContent || 'Job';
        const url = `https://careertrack.io/jobs/${comp.toLowerCase().replace(/\s+/g, '-')}`;
        navigator.clipboard.writeText(url).then(() => showToast('Share link copied to clipboard 📋'));
    });

    document.getElementById('btn-vjd-remove-saved')?.addEventListener('click', () => {
        triggerSingleRemoveConfirmation();
    });

    // Prev / Next Job Navigation inside View Job Details Modal
    const companyKeysList = Object.keys(companyDataMap);
    document.getElementById('btn-vjd-prev-job')?.addEventListener('click', () => {
        const currentComp = document.getElementById('vjd-modal-company')?.textContent || 'Google';
        let idx = companyKeysList.findIndex(k => k.toLowerCase() === currentComp.toLowerCase());
        if (idx <= 0) idx = companyKeysList.length - 1;
        else idx--;
        openViewJobModalByCompany(companyKeysList[idx]);
    });

    document.getElementById('btn-vjd-next-job')?.addEventListener('click', () => {
        const currentComp = document.getElementById('vjd-modal-company')?.textContent || 'Google';
        let idx = companyKeysList.findIndex(k => k.toLowerCase() === currentComp.toLowerCase());
        if (idx >= companyKeysList.length - 1) idx = 0;
        else idx++;
        openViewJobModalByCompany(companyKeysList[idx]);
    });

    // 11. Header Quick Action Buttons & Remove Button Handler
    document.getElementById('btn-export-saved-jobs')?.addEventListener('click', () => {
        const exportModal = document.getElementById('modal-export-apps');
        if (exportModal) {
            exportModal.classList.add('show');
        } else {
            showToast('Exporting saved jobs list as CSV');
        }
    });

    const btnRemoveSavedJobs = document.getElementById('btn-remove-saved-jobs');
    const modalConfirmRemoveSaved = document.getElementById('modal-confirm-remove-saved-jobs');
    const btnCancelRemoveSavedModal = document.getElementById('btn-cancel-remove-saved-modal');
    const btnConfirmRemoveSavedSubmit = document.getElementById('btn-confirm-remove-saved-submit');

    let selectionModeActive = false;

    function resetRemoveButtonState() {
        selectionModeActive = false;
        if (btnRemoveSavedJobs) {
            btnRemoveSavedJobs.style.background = '#FFFFFF';
            btnRemoveSavedJobs.style.borderColor = '#E2E8F0';
            btnRemoveSavedJobs.style.color = '#64748B';
            btnRemoveSavedJobs.innerHTML = `
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                Remove
            `;
        }
        document.querySelectorAll('#saved-jobs-list-container .saved-job-chk').forEach(chk => {
            chk.style.display = 'none';
            chk.checked = false;
        });
    }

    if (btnRemoveSavedJobs) {
        btnRemoveSavedJobs.addEventListener('click', (e) => {
            e.preventDefault();
            e.stopPropagation();

            const checkedBoxes = document.querySelectorAll('#saved-jobs-list-container .saved-job-chk:checked');
            
            if (checkedBoxes.length > 0) {
                // If cards are selected, open remove confirmation modal
                const countText = document.getElementById('confirm-remove-saved-count-text');
                if (countText) countText.textContent = `${checkedBoxes.length} selected job${checkedBoxes.length > 1 ? 's' : ''}`;
                modalConfirmRemoveSaved?.classList.add('show');
            } else {
                // Toggle selection mode (show/hide checkboxes)
                selectionModeActive = !selectionModeActive;
                document.querySelectorAll('#saved-jobs-list-container .saved-job-chk').forEach(chk => {
                    chk.style.display = selectionModeActive ? 'inline-block' : 'none';
                    chk.checked = false;
                });

                if (selectionModeActive) {
                    btnRemoveSavedJobs.style.background = '#FEF2F2';
                    btnRemoveSavedJobs.style.borderColor = '#FCA5A5';
                    btnRemoveSavedJobs.style.color = '#DC2626';
                    btnRemoveSavedJobs.innerHTML = `
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                        Remove Selected (0)
                    `;
                    showToast('Select jobs to remove using checkboxes');
                } else {
                    resetRemoveButtonState();
                    showToast('Selection mode closed');
                }
            }
        });
    }

    // Update remove button counter on checkbox change
    document.addEventListener('change', (e) => {
        if (e.target.classList.contains('saved-job-chk')) {
            const count = document.querySelectorAll('#saved-jobs-list-container .saved-job-chk:checked').length;
            if (btnRemoveSavedJobs && selectionModeActive) {
                btnRemoveSavedJobs.innerHTML = `
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                    Remove Selected (${count})
                `;
            }
        }
    });

    btnCancelRemoveSavedModal?.addEventListener('click', () => modalConfirmRemoveSaved?.classList.remove('show'));

    modalConfirmRemoveSaved?.addEventListener('click', (e) => {
        if (e.target === modalConfirmRemoveSaved) modalConfirmRemoveSaved.classList.remove('show');
    });

    // Confirm Remove submit handler
    btnConfirmRemoveSavedSubmit?.addEventListener('click', () => {
        const checkedBoxes = document.querySelectorAll('#saved-jobs-list-container .saved-job-chk:checked');
        const count = checkedBoxes.length;

        checkedBoxes.forEach(chk => {
            const card = chk.closest('.saved-job-card-item');
            if (card) {
                card.style.transition = 'all 0.3s ease';
                card.style.opacity = '0';
                card.style.transform = 'scale(0.95)';
                setTimeout(() => card.remove(), 300);
            }
        });

        setTimeout(() => {
            updateSavedKPICount();
            filterSavedJobs();
            resetRemoveButtonState();
            modalConfirmRemoveSaved?.classList.remove('show');
            showToast(`Removed ${count} job${count > 1 ? 's' : ''} from saved list`);
        }, 320);
    });

    // 11. Add Job Manually Pop-up Modal Control
    const modalAddJobManually = document.getElementById('modal-add-job-manually');
    const btnOpenAddJobManually = document.getElementById('btn-add-job-manually');
    const btnCloseAddJobManualModal = document.getElementById('btn-close-add-job-manual-modal');
    const btnCancelAddJobManual = document.getElementById('btn-cancel-add-job-manual');
    const formAddJobManually = document.getElementById('form-add-job-manually');

    const openAddJobManualModal = () => modalAddJobManually?.classList.add('show');
    const closeAddJobManualModal = () => modalAddJobManually?.classList.remove('show');

    if (btnOpenAddJobManually) {
        btnOpenAddJobManually.addEventListener('click', (e) => {
            e.preventDefault();
            e.stopPropagation();
            openAddJobManualModal();
        });
    }

    btnCloseAddJobManualModal?.addEventListener('click', closeAddJobManualModal);
    btnCancelAddJobManual?.addEventListener('click', closeAddJobManualModal);

    modalAddJobManually?.addEventListener('click', (e) => {
        if (e.target === modalAddJobManually) closeAddJobManualModal();
    });

    // Character counter for description text area
    const descTextarea = document.getElementById('manual-job-desc');
    descTextarea?.addEventListener('input', (e) => {
        const len = e.target.value.length;
        const countElem = document.getElementById('manual-job-desc-count');
        if (countElem) countElem.textContent = `${len}/1000`;
    });

    // Interactive tag addition & removal
    const handleTagPillAddition = (inputElem, containerElem, bg, color) => {
        if (!inputElem || !containerElem) return;
        inputElem.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') {
                e.preventDefault();
                const val = inputElem.value.trim();
                if (val) {
                    const tagSpan = document.createElement('span');
                    tagSpan.style.cssText = `padding: 4px 10px; background: ${bg}; color: ${color}; border-radius: 6px; font-size: 0.75rem; font-weight: 600; display: inline-flex; align-items: center; gap: 6px;`;
                    tagSpan.innerHTML = `${val} <span class="remove-tag" style="cursor: pointer;">&times;</span>`;
                    containerElem.appendChild(tagSpan);
                    inputElem.value = '';
                }
            }
        });
    };

    handleTagPillAddition(document.getElementById('manual-job-skills-input'), document.getElementById('manual-job-skills-tags'), '#EFF6FF', '#2563EB');
    handleTagPillAddition(document.getElementById('manual-job-tags-input'), document.getElementById('manual-job-custom-tags'), '#DCFCE7', '#15803D');

    // Remove tag & Common Tag clicks event delegation
    document.addEventListener('click', (e) => {
        if (e.target.classList.contains('remove-tag')) {
            e.target.closest('span')?.remove();
            return;
        }

        // Click Common Tag Pill in Sidebar
        const tagPill = e.target.closest('.tag-pill-item');
        if (tagPill) {
            const tagName = tagPill.getAttribute('data-tag') || tagPill.textContent.trim();
            const customTagsContainer = document.getElementById('manual-job-custom-tags');
            if (customTagsContainer) {
                const tagSpan = document.createElement('span');
                tagSpan.style.cssText = 'padding: 4px 10px; background: #F3E8FF; color: #7E22CE; border-radius: 6px; font-size: 0.75rem; font-weight: 600; display: inline-flex; align-items: center; gap: 6px;';
                tagSpan.innerHTML = `${tagName} <span class="remove-tag" style="cursor: pointer;">&times;</span>`;
                customTagsContainer.appendChild(tagSpan);
                showToast(`Added tag "${tagName}"`);
            }
            return;
        }

        // Add New Tag button click
        const btnAddNewTag = e.target.closest('#btn-add-new-tag-pill');
        if (btnAddNewTag) {
            const newTagName = prompt('Enter new tag name:');
            if (newTagName && newTagName.trim()) {
                const commonTagsList = document.getElementById('common-tags-list');
                if (commonTagsList) {
                    const newPill = document.createElement('span');
                    newPill.className = 'tag-pill-item';
                    newPill.setAttribute('data-tag', newTagName.trim());
                    newPill.style.cssText = 'padding: 4px 10px; background: #EFF6FF; color: #1D4ED8; border-radius: 14px; font-size: 0.75rem; font-weight: 600; cursor: pointer;';
                    newPill.textContent = newTagName.trim();
                    commonTagsList.appendChild(newPill);
                    showToast(`Tag "${newTagName.trim()}" created`);
                }
            }
            return;
        }
    });

    // Form Submit Handler: Add New Job Card to Saved Jobs List
    formAddJobManually?.addEventListener('submit', (e) => {
        e.preventDefault();
        const company = document.getElementById('manual-job-company')?.value.trim() || 'Hyrr Partner';
        const title = document.getElementById('manual-job-title')?.value.trim() || 'Software Developer';
        const location = document.getElementById('manual-job-location')?.value.trim() || 'Bangalore, India';
        const jobType = document.getElementById('manual-job-type')?.value || 'Full-time';
        const salMin = document.getElementById('manual-job-sal-min')?.value.trim();
        const salMax = document.getElementById('manual-job-sal-max')?.value.trim();

        const salaryStr = (salMin && salMax) ? `₹${salMin} - ₹${salMax} LPA` : '₹12 - ₹20 LPA';

        const container = document.getElementById('saved-jobs-list-container');
        if (container) {
            const firstLetter = company.charAt(0).toUpperCase();
            const colors = ['#EA4335', '#00A4EF', '#FF9900', '#86BC25', '#EC4899', '#2563EB'];
            const randomColor = colors[Math.floor(Math.random() * colors.length)];

            const newCard = document.createElement('div');
            newCard.className = 'saved-job-card-item';
            newCard.style.cssText = 'background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 12px; padding: 18px; display: flex; justify-content: space-between; align-items: center; position: relative; opacity: 0; transform: translateY(-10px); transition: all 0.3s ease;';
            newCard.innerHTML = `
                <div style="display: flex; align-items: flex-start; gap: 14px;">
                    <div class="app-company-logo" style="width: 44px; height: 44px; border-radius: 10px; font-size: 1.25rem; font-weight: 800; background: ${randomColor}; color: #FFFFFF; display: flex; align-items: center; justify-content: center; flex-shrink: 0;">${firstLetter}</div>
                    <div>
                        <h3 style="font-size: 1rem; font-weight: 700; color: #0F172A; margin: 0 0 2px 0;">${title}</h3>
                        <div style="font-size: 0.8125rem; color: #64748B; margin-bottom: 8px;">
                            <strong class="job-card-company-name">${company}</strong> &bull; ${location} &bull; ${jobType}
                        </div>
                        <div style="display: flex; gap: 6px; flex-wrap: wrap;">
                            <span style="padding: 3px 8px; background: #F1F5F9; color: #475569; font-size: 0.6875rem; font-weight: 600; border-radius: 6px;">Java</span>
                            <span style="padding: 3px 8px; background: #F1F5F9; color: #475569; font-size: 0.6875rem; font-weight: 600; border-radius: 6px;">Spring Boot</span>
                            <span style="padding: 3px 8px; background: #DCFCE7; color: #15803D; font-size: 0.6875rem; font-weight: 600; border-radius: 6px;">Manually Added</span>
                        </div>
                    </div>
                </div>
                <div style="display: flex; align-items: center; gap: 20px;">
                    <div style="text-align: right;">
                        <div style="font-size: 0.875rem; font-weight: 700; color: #10B981;">${salaryStr}</div>
                        <div style="font-size: 0.71875rem; color: #94A3B8; margin-top: 2px;">Saved Today</div>
                    </div>
                    <div style="display: flex; align-items: center; gap: 8px; position: relative;">
                        <button type="button" class="btn-view-saved-job-details" data-company="${company}" style="padding: 6px 14px; border: 1px solid #CBD5E1; border-radius: 8px; background: #FFFFFF; font-size: 0.75rem; font-weight: 600; color: #2563EB; cursor: pointer;">View Job</button>
                        <button type="button" class="btn-toggle-bookmark active" style="border: none; background: none; cursor: pointer; padding: 4px; display: flex; align-items: center;" title="Toggle Saved">
                            <svg class="bookmark-svg-icon" width="16" height="16" viewBox="0 0 24 24" fill="#DC2626" stroke="#DC2626" stroke-width="1.5"><path d="M20.59 13.41l-7.17 7.17a2 2 0 0 1-2.83 0L2 12V2h10l8.59 8.59a2 2 0 0 1 0 2.82z"/><line x1="7" y1="7" x2="7.01" y2="7"/></svg>
                        </button>
                        <div style="position: relative;">
                            <button type="button" class="btn-saved-job-more" style="border: none; background: none; cursor: pointer; color: #94A3B8; font-size: 1.125rem; padding: 4px 8px;">⋮</button>
                            <div class="dropdown-menu saved-job-more-menu" style="right: 0; top: calc(100% + 4px); width: 180px;">
                                <button type="button" class="dropdown-item opt-saved-view-details">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                                    View Details
                                </button>
                                <button type="button" class="dropdown-item opt-saved-apply">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                                    Apply Now
                                </button>
                                <button type="button" class="dropdown-item opt-saved-copy-link">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>
                                    Copy Job Link
                                </button>
                                <div class="dropdown-divider"></div>
                                <button type="button" class="dropdown-item opt-saved-remove logout-btn">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                                    Remove Job
                                </button>
                            </div>
                        </div>
                    </div>
                </div>
            `;
            container.insertBefore(newCard, container.firstChild);
            setTimeout(() => {
                newCard.style.opacity = '1';
                newCard.style.transform = 'translateY(0)';
            }, 50);
        }

        updateSavedKPICount();
        filterSavedJobs();
        showToast(`Job "${title}" at ${company} saved successfully!`);

        const chkAddAnother = document.getElementById('chk-add-another-job');
        if (chkAddAnother && chkAddAnother.checked) {
            formAddJobManually.reset();
        } else {
            closeAddJobManualModal();
            formAddJobManually.reset();
        }
    });

    // 12. Pagination Buttons State Toggle
    document.querySelectorAll('.saved-page-btn').forEach(pBtn => {
        pBtn.addEventListener('click', () => {
            document.querySelectorAll('.saved-page-btn').forEach(b => {
                b.classList.remove('active');
                b.style.background = '#FFFFFF';
                b.style.color = '#64748B';
                b.style.border = '1px solid #E2E8F0';
                b.style.fontWeight = 'normal';
            });
            pBtn.classList.add('active');
            pBtn.style.background = '#2563EB';
            pBtn.style.color = '#FFFFFF';
            pBtn.style.border = '1px solid #2563EB';
            pBtn.style.fontWeight = '700';
        });
    });
}

// Help & Support Section Functionality
function initHelpSection() {
    // Topic Articles Data Registry
    const helpTopicArticles = {
        'Getting Started': {
            subtitle: '12 articles available in this topic',
            iconBg: '#F3E8FF',
            iconColor: '#9333EA',
            iconSvg: '<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M2 3h6a4 4 0 0 1 4 4v14a3 3 0 0 0-3-3H2z"/><path d="M22 3h-6a4 4 0 0 0-4 4v14a3 3 0 0 1 3-3h7z"/></svg>',
            articles: [
                { id: 'gs-1', title: 'Setting up your Hyrr Candidate Profile', readTime: '4 min read', summary: 'Learn how to complete your personal info, avatar, social links, and job preferences.' },
                { id: 'gs-2', title: 'Navigating the Hyrr Dashboard Overview', readTime: '3 min read', summary: 'Understand the Kanban pipeline, application tables, analytics widgets, and sidebar options.' },
                { id: 'gs-3', title: 'Quick Start Guide for New Job Seekers', readTime: '5 min read', summary: 'Essential steps to optimize your job application workflow and track interviews efficiently.' },
                { id: 'gs-4', title: 'Importing Applications from LinkedIn & Glassdoor', readTime: '4 min read', summary: 'How to use automatic import tools and manual additions to keep your pipeline up-to-date.' }
            ]
        },
        'Applications': {
            subtitle: '18 articles available in this topic',
            iconBg: '#DCFCE7',
            iconColor: '#16A34A',
            iconSvg: '<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z"/></svg>',
            articles: [
                { id: 'app-1', title: 'Tracking Application Status & Milestones', readTime: '4 min read', summary: 'Master the Kanban board columns: Applied, Screening, Interviewing, Offered, Rejected.' },
                { id: 'app-2', title: 'Adding & Updating Application Notes', readTime: '3 min read', summary: 'Keep organized notes on recruiters, salary offers, and follow-up tasks per job.' },
                { id: 'app-3', title: 'Managing Document Attachments for Applications', readTime: '4 min read', summary: 'Upload customized resumes, portfolios, and cover letters per application.' },
                { id: 'app-4', title: 'Archiving and Deleting Old Applications', readTime: '2 min read', summary: 'Keep your dashboard clean by archiving inactive job search entries.' }
            ]
        },
        'Resumes & Documents': {
            subtitle: '15 articles available in this topic',
            iconBg: '#EFF6FF',
            iconColor: '#2563EB',
            iconSvg: '<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>',
            articles: [
                { id: 'res-1', title: 'Building an ATS-Friendly Resume in Hyrr', readTime: '6 min read', summary: 'Step-by-step instructions on structuring skills, experience, and education for ATS scanners.' },
                { id: 'res-2', title: 'Customizing Cover Letters for Target Roles', readTime: '4 min read', summary: 'Tips for drafting impact-driven cover letters tailored to tech company specs.' },
                { id: 'res-3', title: 'Managing Document Storage & Permissions', readTime: '3 min read', summary: 'Organize your uploaded PDF resumes, certificates, and portfolio links securely.' },
                { id: 'res-4', title: 'Exporting and Printing Professional PDF Resumes', readTime: '3 min read', summary: 'Export your finalized resume layout with one click into high-resolution PDF.' }
            ]
        },
        'Interviews': {
            subtitle: '14 articles available in this topic',
            iconBg: '#FFEDD5',
            iconColor: '#EA580C',
            iconSvg: '<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>',
            articles: [
                { id: 'int-1', title: 'Scheduling and Managing Upcoming Interviews', readTime: '5 min read', summary: 'How to add interview events, dates, interviewers, and link calendar invites.' },
                { id: 'int-2', title: 'Preparing for Technical & Behavioral Interviews', readTime: '7 min read', summary: 'Framework for answering STAR questions and organizing technical prep notes.' },
                { id: 'int-3', title: 'Setting Interview Reminders & Alerts', readTime: '3 min read', summary: 'Configure automated email and toast reminders prior to scheduled interviews.' },
                { id: 'int-4', title: 'Post-Interview Follow-Up Strategies', readTime: '4 min read', summary: 'Best practices for sending thank-you notes and following up with recruiters.' }
            ]
        },
        'Account & Settings': {
            subtitle: '10 articles available in this topic',
            iconBg: '#F3E8FF',
            iconColor: '#9333EA',
            iconSvg: '<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>',
            articles: [
                { id: 'acc-1', title: 'Updating Password & Security Preferences', readTime: '3 min read', summary: 'Manage account security, multi-factor authentication, and active sessions.' },
                { id: 'acc-2', title: 'Configuring Email Notifications & Digest Alerts', readTime: '3 min read', summary: 'Personalize your alert preferences for interview reminders and application updates.' },
                { id: 'acc-3', title: 'Dark Mode & Display Preferences', readTime: '2 min read', summary: 'Customizing theme preferences and dashboard grid layouts.' },
                { id: 'acc-4', title: 'Data Privacy & Profile Visibility', readTime: '4 min read', summary: 'Controlling who can view your profile data and uploaded documents.' }
            ]
        },
        'Billing & Subscription': {
            subtitle: '8 articles available in this topic',
            iconBg: '#FEF3C7',
            iconColor: '#D97706',
            iconSvg: '<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="1" y="4" width="22" height="16" rx="2" ry="2"/><line x1="1" y1="10" x2="23" y2="10"/></svg>',
            articles: [
                { id: 'bill-1', title: 'Understanding Hyrr Subscription Plans', readTime: '4 min read', summary: 'Breakdown of Free Candidate tier vs. Pro Job Seeker features and benefits.' },
                { id: 'bill-2', title: 'Managing Payment Methods & Invoices', readTime: '3 min read', summary: 'Update credit cards, view billing history, and download PDF tax invoices.' },
                { id: 'bill-3', title: 'Canceling or Changing Subscription', readTime: '3 min read', summary: 'Steps to downgrade or upgrade your account tier seamlessly anytime.' },
                { id: 'bill-4', title: 'Refund Policy & Support Inquiries', readTime: '3 min read', summary: 'Frequently asked billing questions and support ticket resolution terms.' }
            ]
        }
    };

    // Full Guide Content Registry
    const helpGuides = {
        'Hyrr User Guide': {
            badge: 'Product Guide',
            readTime: '5 min read',
            title: 'Hyrr Candidate User Guide',
            body: `
                <p>Welcome to Hyrr! This guide will walk you through the core tools designed to help you organize, track, and accelerate your job search.</p>
                
                <h4 style="font-size: 1rem; font-weight: 700; color: #0F172A; margin: 16px 0 8px 0;">1. Completing Your Profile</h4>
                <p>Start by filling in your <strong>Work Experience</strong>, <strong>Education</strong>, <strong>Skills</strong>, <strong>Projects</strong>, and <strong>Certifications</strong>. Having a 100% complete profile allows Hyrr's AI tools to tailor recommendations specifically to your career background.</p>

                <h4 style="font-size: 1rem; font-weight: 700; color: #0F172A; margin: 16px 0 8px 0;">2. Managing the Applications Pipeline</h4>
                <p>Navigate to the <strong>Pipeline (Kanban)</strong> section to visually manage your applications through key hiring stages:</p>
                <ul style="margin: 4px 0 12px 20px; padding: 0; font-size: 0.84375rem; color: #475569;">
                    <li><strong>Applied</strong>: Fresh applications submitted to recruiters.</li>
                    <li><strong>Screening</strong>: Initial recruiter screening or HR phone calls scheduled.</li>
                    <li><strong>Interviewing</strong>: Active technical or manager rounds in progress.</li>
                    <li><strong>Offered</strong>: Job offer received — congratulations!</li>
                </ul>

                <h4 style="font-size: 1rem; font-weight: 700; color: #0F172A; margin: 16px 0 8px 0;">3. Calendar & Interview Scheduling</h4>
                <p>Log all scheduled interview slots in the <strong>Interviews</strong> tab. You will receive automatic reminders prior to your interview time.</p>
            `
        },
        'Resume Writing Tips': {
            badge: 'Career Tips',
            readTime: '4 min read',
            title: 'Expert Resume Writing Tips & ATS Optimization',
            body: `
                <p>Creating an ATS-compliant resume increases your callback rates by up to 3x. Follow these proven recommendations when constructing your resume inside Hyrr:</p>

                <h4 style="font-size: 1rem; font-weight: 700; color: #0F172A; margin: 16px 0 8px 0;">1. Use Impact-Driven Action Verbs</h4>
                <p>Start every bullet point in your Experience section with a strong action verb (e.g., <em>Engineered, Architected, Spearheaded, Accelerated, Reduced</em>).</p>

                <h4 style="font-size: 1rem; font-weight: 700; color: #0F172A; margin: 16px 0 8px 0;">2. Quantify Achievements with Metrics</h4>
                <p>Whenever possible, include concrete metrics to highlight impact:</p>
                <div style="background: #F1F5F9; border-left: 4px solid #2563EB; padding: 12px 16px; border-radius: 6px; font-size: 0.8125rem; color: #1E293B; margin: 8px 0;">
                    <strong>Before:</strong> Worked on microservices to improve server response.<br>
                    <strong>After:</strong> Optimized 12 Spring Boot microservices, reducing API response latency by 38% for 500k monthly active users.
                </div>

                <h4 style="font-size: 1rem; font-weight: 700; color: #0F172A; margin: 16px 0 8px 0;">3. Maintain ATS Formatting Standards</h4>
                <p>Avoid multi-column tables, complex graphics, or text boxes that confuse Applicant Tracking System parsers. Use clean hierarchy with PDF exports.</p>
            `
        },
        'Interview Preparation': {
            badge: 'Interview Guide',
            readTime: '6 min read',
            title: 'Ultimate Technical & Behavioral Interview Playbook',
            body: `
                <p>Proper preparation is key to turning interview invitations into job offers. Follow this checklist for both behavioral and technical rounds:</p>

                <h4 style="font-size: 1rem; font-weight: 700; color: #0F172A; margin: 16px 0 8px 0;">1. Master the STAR Method for Behavioral Questions</h4>
                <p>Structure your responses using <strong>STAR</strong>:</p>
                <ul style="margin: 4px 0 12px 20px; padding: 0; font-size: 0.84375rem; color: #475569;">
                    <li><strong>Situation</strong>: Set the context of the project or scenario.</li>
                    <li><strong>Task</strong>: Explain the specific challenge or goal you needed to address.</li>
                    <li><strong>Action</strong>: Describe the exact engineering steps you took.</li>
                    <li><strong>Result</strong>: Highlight the positive outcome and what you learned.</li>
                </ul>

                <h4 style="font-size: 1rem; font-weight: 700; color: #0F172A; margin: 16px 0 8px 0;">2. Technical Round System Design Prep</h4>
                <p>Review core architectural principles: Scalability, Caching (Redis), Load Balancing, Database Sharding, and Async Messaging queues (Kafka/RabbitMQ).</p>
            `
        },
        'Job Search Strategy': {
            badge: 'Strategy Guide',
            readTime: '5 min read',
            title: 'High-Impact Job Search & Networking Strategy',
            body: `
                <p>A strategic job search produces faster results than blind application spamming. Apply these targeted principles to land top tech interviews:</p>

                <h4 style="font-size: 1rem; font-weight: 700; color: #0F172A; margin: 16px 0 8px 0;">1. Focus on Target Companies</h4>
                <p>Identify 20-30 companies that align with your technical skills and career goals. Research their active tech stacks and current hiring openings.</p>

                <h4 style="font-size: 1rem; font-weight: 700; color: #0F172A; margin: 16px 0 8px 0;">2. Leverage Professional Referrals</h4>
                <p>Applications with employee referrals get reviewed 4x faster. Connect with alumni and engineering peers on LinkedIn before submitting applications.</p>

                <h4 style="font-size: 1rem; font-weight: 700; color: #0F172A; margin: 16px 0 8px 0;">3. Track Weekly Conversion Metrics</h4>
                <p>Use Hyrr's <strong>Analytics</strong> tab to review application-to-interview conversion rates and optimize your resume keywords continuously.</p>
            `
        }
    };

    // 1. FAQ Accordion Toggle
    const faqAccordion = document.getElementById('help-faq-accordion');
    if (faqAccordion) {
        const faqItems = faqAccordion.querySelectorAll('.faq-item');
        faqItems.forEach(item => {
            const questionEl = item.querySelector('.faq-question');
            const answerEl = item.querySelector('.faq-answer');
            const iconEl = item.querySelector('.faq-toggle-icon');

            if (questionEl && answerEl) {
                questionEl.addEventListener('click', () => {
                    const isOpen = answerEl.style.display === 'block';

                    if (isOpen) {
                        answerEl.style.display = 'none';
                        if (iconEl) iconEl.textContent = '+';
                    } else {
                        faqItems.forEach(otherItem => {
                            const otherAns = otherItem.querySelector('.faq-answer');
                            const otherIcon = otherItem.querySelector('.faq-toggle-icon');
                            if (otherAns) otherAns.style.display = 'none';
                            if (otherIcon) otherIcon.textContent = '+';
                        });

                        answerEl.style.display = 'block';
                        if (iconEl) iconEl.textContent = '−';
                    }
                });
            }
        });
    }

    // 2. Main Help Search Functionality
    const searchInput = document.getElementById('input-help-search');
    const searchBtn = document.getElementById('btn-help-search');

    const performHelpSearch = () => {
        const query = searchInput ? searchInput.value.trim() : '';
        if (!query) {
            showToast('Please enter a search term');
            return;
        }

        let matchCount = 0;
        if (faqAccordion) {
            const faqItems = faqAccordion.querySelectorAll('.faq-item');
            faqItems.forEach(item => {
                const text = item.textContent.toLowerCase();
                if (text.includes(query.toLowerCase())) {
                    item.style.display = 'block';
                    matchCount++;
                } else {
                    item.style.display = 'none';
                }
            });
        }

        if (matchCount > 0) {
            showToast(`Found ${matchCount} matching FAQ topic(s)`);
        } else {
            // Open default topic modal for search query
            openTopicArticlesModal('Getting Started', query);
        }
    };

    if (searchBtn) {
        searchBtn.addEventListener('click', (e) => {
            e.preventDefault();
            performHelpSearch();
        });
    }

    if (searchInput) {
        searchInput.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') {
                e.preventDefault();
                performHelpSearch();
            }
        });
    }

    // 3. Topic Articles Modal Controls
    const modalTopicArticles = document.getElementById('modal-help-topic-articles');
    const modalTopicTitle = document.getElementById('modal-topic-title');
    const modalTopicSubtitle = document.getElementById('modal-topic-subtitle');
    const modalTopicIconContainer = document.getElementById('modal-topic-icon-container');
    const modalTopicArticlesList = document.getElementById('modal-topic-articles-list');
    const inputTopicFilter = document.getElementById('input-topic-article-filter');

    let currentTopicData = null;

    const openTopicArticlesModal = (topicName, initialFilter = '') => {
        const data = helpTopicArticles[topicName] || helpTopicArticles['Getting Started'];
        currentTopicData = data;

        if (modalTopicTitle) modalTopicTitle.textContent = `${topicName} Articles`;
        if (modalTopicSubtitle) modalTopicSubtitle.textContent = data.subtitle;
        if (modalTopicIconContainer) {
            modalTopicIconContainer.style.background = data.iconBg;
            modalTopicIconContainer.style.color = data.iconColor;
            modalTopicIconContainer.innerHTML = data.iconSvg;
        }

        if (inputTopicFilter) {
            inputTopicFilter.value = initialFilter;
        }

        renderTopicArticlesList(data.articles, initialFilter);

        if (modalTopicArticles) {
            modalTopicArticles.classList.add('show', 'active');
            modalTopicArticles.style.display = 'flex';
        }
    };

    const closeTopicArticlesModal = () => {
        if (modalTopicArticles) {
            modalTopicArticles.classList.remove('show', 'active');
            modalTopicArticles.style.display = 'none';
        }
        currentTopicData = null;
    };

    const renderTopicArticlesList = (articles, filterQuery = '') => {
        if (!modalTopicArticlesList) return;
        modalTopicArticlesList.innerHTML = '';

        const filtered = articles.filter(art => {
            if (!filterQuery) return true;
            const q = filterQuery.toLowerCase();
            return art.title.toLowerCase().includes(q) || art.summary.toLowerCase().includes(q);
        });

        if (filtered.length === 0) {
            modalTopicArticlesList.innerHTML = `
                <div style="text-align: center; padding: 24px; color: #64748B; font-size: 0.8125rem;">
                    No articles found matching "${filterQuery}"
                </div>
            `;
            return;
        }

        filtered.forEach(art => {
            const itemCard = document.createElement('div');
            itemCard.className = 'topic-article-item-card';
            itemCard.style.cssText = 'padding: 14px 16px; border: 1px solid #E2E8F0; border-radius: 12px; background: #F8FAFC; display: flex; justify-content: space-between; align-items: center; gap: 14px; transition: all 0.2s;';
            itemCard.innerHTML = `
                <div>
                    <h4 style="font-size: 0.875rem; font-weight: 700; color: #0F172A; margin: 0 0 4px 0;">${art.title}</h4>
                    <p style="font-size: 0.78125rem; color: #64748B; margin: 0 0 6px 0; line-height: 1.4;">${art.summary}</p>
                    <span style="font-size: 0.71875rem; color: #94A3B8; font-weight: 600;">⏱️ ${art.readTime}</span>
                </div>
                <button type="button" class="btn-read-article-item" data-title="${art.title}" data-summary="${art.summary}" data-time="${art.readTime}" style="padding: 6px 14px; border: 1px solid #CBD5E1; background: #FFFFFF; color: #2563EB; border-radius: 6px; font-size: 0.75rem; font-weight: 700; cursor: pointer; flex-shrink: 0;">Read Article</button>
            `;
            modalTopicArticlesList.appendChild(itemCard);
        });
    };

    if (inputTopicFilter) {
        inputTopicFilter.addEventListener('input', (e) => {
            if (currentTopicData) {
                renderTopicArticlesList(currentTopicData.articles, e.target.value.trim());
            }
        });
    }

    const btnCloseTopic = document.getElementById('btn-close-topic-articles-modal');
    const btnCancelTopic = document.getElementById('btn-cancel-topic-articles-modal');
    if (btnCloseTopic) btnCloseTopic.addEventListener('click', closeTopicArticlesModal);
    if (btnCancelTopic) btnCancelTopic.addEventListener('click', closeTopicArticlesModal);

    if (modalTopicArticles) {
        modalTopicArticles.addEventListener('click', (e) => {
            if (e.target === modalTopicArticles) closeTopicArticlesModal();
        });
    }

    // Bind Topic Cards Click
    document.querySelectorAll('#section-help .help-topic-card').forEach(card => {
        card.addEventListener('click', () => {
            const title = card.querySelector('h4')?.textContent?.trim() || 'Getting Started';
            openTopicArticlesModal(title);
        });
    });

    document.querySelectorAll('#section-help .btn-help-view-all').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            openTopicArticlesModal('Getting Started');
        });
    });

    // 4. Guide Reader Modal Controls
    const modalGuideReader = document.getElementById('modal-help-guide-reader');
    const readerBadge = document.getElementById('reader-category-badge');
    const readerReadTime = document.getElementById('reader-read-time');
    const readerTitle = document.getElementById('reader-article-title');
    const readerBody = document.getElementById('reader-article-body');

    const openGuideReaderModal = (guideKey, customArticleData = null) => {
        if (customArticleData) {
            if (readerBadge) readerBadge.textContent = 'Help Article';
            if (readerReadTime) readerReadTime.textContent = customArticleData.time || '4 min read';
            if (readerTitle) readerTitle.textContent = customArticleData.title;
            if (readerBody) {
                readerBody.innerHTML = `
                    <p style="font-size: 0.9375rem; color: #334155; line-height: 1.6;">${customArticleData.summary}</p>
                    <h4 style="font-size: 1rem; font-weight: 700; color: #0F172A; margin: 16px 0 8px 0;">Detailed Guidance</h4>
                    <p style="font-size: 0.875rem; color: #475569; line-height: 1.6;">Follow the step-by-step documentation provided in this guide to optimize your job application workflow and configuration in Hyrr.</p>
                    <div style="background: #EFF6FF; border: 1px solid #BFDBFE; padding: 14px 18px; border-radius: 8px; font-size: 0.8125rem; color: #1E40AF; margin-top: 12px;">
                        💡 <strong>Pro Tip:</strong> You can bookmark applications or update notes anytime from the Applications dashboard table.
                    </div>
                `;
            }
        } else {
            const guide = helpGuides[guideKey] || helpGuides['Hyrr User Guide'];
            if (readerBadge) readerBadge.textContent = guide.badge;
            if (readerReadTime) readerReadTime.textContent = guide.readTime;
            if (readerTitle) readerTitle.textContent = guide.title;
            if (readerBody) readerBody.innerHTML = guide.body;
        }

        if (modalGuideReader) {
            modalGuideReader.classList.add('show', 'active');
            modalGuideReader.style.display = 'flex';
        }
    };

    const closeGuideReaderModal = () => {
        if (modalGuideReader) {
            modalGuideReader.classList.remove('show', 'active');
            modalGuideReader.style.display = 'none';
        }
    };

    const btnCloseReader = document.getElementById('btn-close-guide-reader-modal');
    const btnCancelReader = document.getElementById('btn-cancel-guide-reader-modal');
    if (btnCloseReader) btnCloseReader.addEventListener('click', closeGuideReaderModal);
    if (btnCancelReader) btnCancelReader.addEventListener('click', closeGuideReaderModal);

    if (modalGuideReader) {
        modalGuideReader.addEventListener('click', (e) => {
            if (e.target === modalGuideReader) closeGuideReaderModal();
        });
    }

    // Helpful feedback buttons
    document.querySelectorAll('.btn-guide-helpful').forEach(btn => {
        btn.addEventListener('click', () => {
            const type = btn.getAttribute('data-helpful');
            if (type === 'yes') {
                showToast('Thank you for your feedback! 👍');
            } else {
                showToast('Thanks for feedback! We will improve this guide.');
            }
        });
    });

    // Delegate Read Article button click inside Topic Articles Modal
    document.addEventListener('click', (e) => {
        if (e.target && e.target.classList.contains('btn-read-article-item')) {
            const title = e.target.getAttribute('data-title');
            const summary = e.target.getAttribute('data-summary');
            const time = e.target.getAttribute('data-time');
            
            closeTopicArticlesModal();
            openGuideReaderModal(null, { title, summary, time });
        }
    });

    // Guide Buttons Click Handlers
    document.querySelectorAll('#section-help .btn-help-guide').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const guideTitle = btn.closest('div')?.querySelector('h4')?.textContent?.trim() || 'Hyrr User Guide';
            openGuideReaderModal(guideTitle);
        });
    });

    // 5. Support Channels
    // 5. Support Channels Modal Triggers & FAQ Data
    const allFaqsData = [
        { q: 'How do I apply for a job?', a: 'Browse available job opportunities, select a target position, click Apply Now, and submit your tailored resume and cover letter.', cat: 'General' },
        { q: 'How can I track my application status?', a: 'Navigate to the Applications or Kanban Pipeline section in your dashboard to view real-time application stages and updates.', cat: 'Applications' },
        { q: 'How do I create a professional resume?', a: 'Use our built-in AI Resume Builder to choose a template, fill in your profile details, and generate ATS-friendly resumes in PDF format.', cat: 'Resumes' },
        { q: 'Can I edit my application after submitting?', a: 'Yes, you can edit application notes, status updates, and uploaded files anytime directly from the Application Details page.', cat: 'Applications' },
        { q: 'How do I schedule an interview?', a: 'Go to the Interviews tab, click Add Interview or sync with your calendar to set date, time, interviewer details, and reminder alerts.', cat: 'Interviews' },
        { q: 'How do I upgrade to Pro subscription?', a: 'Click on Billing & Subscription or upgrade prompts to select monthly/annual plan options with instant credit card processing.', cat: 'Billing' },
        { q: 'Is my candidate data secure?', a: 'Yes, Hyrr encrypts all uploaded documents, candidate profile data, and notes using AES-256 and SSL/TLS security protocols.', cat: 'General' },
        { q: 'How do I reset my password?', a: 'Go to Account & Settings or click Forgot Password on the login page to receive a secure password reset link via email.', cat: 'General' }
    ];

    const modalLiveChat = document.getElementById('modal-help-live-chat');
    const modalEmailSupport = document.getElementById('modal-help-email-support');
    const modalCommunityForum = document.getElementById('modal-help-community-forum');
    const modalFeedback = document.getElementById('modal-help-feedback');
    const modalAllFaqs = document.getElementById('modal-help-all-faqs');
    const modalSystemStatus = document.getElementById('modal-help-system-status');

    // Channel item click listeners
    document.querySelectorAll('#section-help .support-channel-item').forEach(item => {
        item.addEventListener('click', () => {
            const channel = item.getAttribute('data-channel');
            if (channel === 'live-chat') {
                if (modalLiveChat) {
                    modalLiveChat.classList.add('show', 'active');
                    modalLiveChat.style.display = 'flex';
                }
            } else if (channel === 'email-support') {
                if (modalEmailSupport) {
                    modalEmailSupport.classList.add('show', 'active');
                    modalEmailSupport.style.display = 'flex';
                }
            } else if (channel === 'community-forum') {
                if (modalCommunityForum) {
                    modalCommunityForum.classList.add('show', 'active');
                    modalCommunityForum.style.display = 'flex';
                }
            } else if (channel === 'feedback') {
                if (modalFeedback) {
                    modalFeedback.classList.add('show', 'active');
                    modalFeedback.style.display = 'flex';
                }
            }
        });
    });

    // 5a. Live Chat Modal Logic
    const btnCloseLiveChat = document.getElementById('btn-close-live-chat-modal');
    const inputChatMessage = document.getElementById('input-chat-message');
    const btnSendChatMessage = document.getElementById('btn-send-chat-message');
    const chatMessagesContainer = document.getElementById('chat-messages-container');

    const closeLiveChatModal = () => {
        if (modalLiveChat) {
            modalLiveChat.classList.remove('show', 'active');
            modalLiveChat.style.display = 'none';
        }
    };

    if (btnCloseLiveChat) btnCloseLiveChat.addEventListener('click', closeLiveChatModal);
    if (modalLiveChat) {
        modalLiveChat.addEventListener('click', (e) => {
            if (e.target === modalLiveChat) closeLiveChatModal();
        });
    }

    const sendChatMessage = () => {
        const text = inputChatMessage ? inputChatMessage.value.trim() : '';
        if (!text) return;

        const userBubble = document.createElement('div');
        userBubble.style.cssText = 'align-self: flex-end; max-width: 82%; background: #2563EB; color: #FFFFFF; padding: 10px 14px; border-radius: 12px 12px 2px 12px; font-size: 0.8125rem; line-height: 1.4; box-shadow: 0 1px 2px rgba(0,0,0,0.1);';
        userBubble.innerHTML = `${text}<div style="font-size: 0.65rem; color: #93C5FD; margin-top: 4px; text-align: right;">Just now</div>`;
        if (chatMessagesContainer) {
            chatMessagesContainer.appendChild(userBubble);
            inputChatMessage.value = '';
            chatMessagesContainer.scrollTop = chatMessagesContainer.scrollHeight;

            setTimeout(() => {
                const agentBubble = document.createElement('div');
                agentBubble.style.cssText = 'align-self: flex-start; max-width: 82%; background: #FFFFFF; border: 1px solid #E2E8F0; padding: 12px 16px; border-radius: 12px 12px 12px 2px; font-size: 0.8125rem; color: #0F172A; line-height: 1.4; box-shadow: 0 1px 2px rgba(0,0,0,0.05);';
                agentBubble.innerHTML = `Thanks for reaching out! Our support team has received your query regarding "${text.substring(0, 30)}..." and an agent will assist you directly.`;
                chatMessagesContainer.appendChild(agentBubble);
                chatMessagesContainer.scrollTop = chatMessagesContainer.scrollHeight;
            }, 800);
        }
    };

    if (btnSendChatMessage) btnSendChatMessage.addEventListener('click', sendChatMessage);
    if (inputChatMessage) {
        inputChatMessage.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') {
                e.preventDefault();
                sendChatMessage();
            }
        });
    }

    // 5b. Email Support Ticket Form Logic
    const btnCloseEmailSupport = document.getElementById('btn-close-email-support-modal');
    const btnCancelEmailSupport = document.getElementById('btn-cancel-email-support-modal');
    const formEmailSupportTicket = document.getElementById('form-email-support-ticket');
    const inputEmailSupportFiles = document.getElementById('input-email-support-files');
    const btnAttachEmailSupport = document.getElementById('btn-attach-email-support');
    const emailSupportFilesPreview = document.getElementById('email-support-files-preview');

    let attachedEmailFiles = [];

    if (btnAttachEmailSupport && inputEmailSupportFiles) {
        btnAttachEmailSupport.addEventListener('click', () => inputEmailSupportFiles.click());
        inputEmailSupportFiles.addEventListener('change', () => {
            handleFileUploadSelect(inputEmailSupportFiles, attachedEmailFiles, emailSupportFilesPreview);
        });
    }

    const closeEmailSupportModal = () => {
        if (modalEmailSupport) {
            modalEmailSupport.classList.remove('show', 'active');
            modalEmailSupport.style.display = 'none';
        }
        if (formEmailSupportTicket) formEmailSupportTicket.reset();
        attachedEmailFiles = [];
        if (emailSupportFilesPreview) emailSupportFilesPreview.innerHTML = '';
    };

    if (btnCloseEmailSupport) btnCloseEmailSupport.addEventListener('click', closeEmailSupportModal);
    if (btnCancelEmailSupport) btnCancelEmailSupport.addEventListener('click', closeEmailSupportModal);
    if (modalEmailSupport) {
        modalEmailSupport.addEventListener('click', (e) => {
            if (e.target === modalEmailSupport) closeEmailSupportModal();
        });
    }

    if (formEmailSupportTicket) {
        formEmailSupportTicket.addEventListener('submit', (e) => {
            e.preventDefault();
            const subject = document.getElementById('input-email-ticket-subject')?.value?.trim();
            const priority = document.getElementById('input-email-ticket-priority')?.value || 'Normal';
            const description = document.getElementById('input-email-ticket-message')?.value?.trim();

            pushNewSupportTicket(subject || 'Email Support Inquiry', 'Email Support', priority, description, attachedEmailFiles);
            showToast(`Email ticket "${subject}" submitted with ${attachedEmailFiles.length} attachment(s)!`);
            closeEmailSupportModal();
        });
    }

    // 5c. Community Forum & Discussion Thread Reader Logic
    const modalStartDiscussion = document.getElementById('modal-help-start-discussion');
    const formStartDiscussion = document.getElementById('form-start-discussion');
    const modalForumThreadReader = document.getElementById('modal-help-forum-thread-reader');
    const threadTagBadge = document.getElementById('forum-thread-tag-badge');
    const threadRepliesCount = document.getElementById('forum-thread-replies-count');
    const threadTitleEl = document.getElementById('forum-thread-title');
    const threadAuthorMeta = document.getElementById('forum-thread-author-meta');
    const threadContentBody = document.getElementById('forum-thread-content-body');
    const threadRepliesList = document.getElementById('forum-thread-replies-list');
    const inputThreadReply = document.getElementById('input-thread-reply');
    const btnPostThreadReply = document.getElementById('btn-post-thread-reply');

    const btnCloseForum = document.getElementById('btn-close-community-forum-modal');
    const btnCancelForum = document.getElementById('btn-cancel-community-forum-modal');
    const btnStartForumThread = document.getElementById('btn-start-forum-thread');

    let currentRepliesCount = 24;

    const defaultReplies = [
        { author: 'Sarah K. (Tech Lead)', time: '8 mins ago', text: 'For Spring Boot roles, make sure to review Spring Security filter chains, @Transactional propagation behaviors, and Redis multi-level caching strategies.' },
        { author: 'Rahul M. (Sr. Backend Dev)', time: '5 mins ago', text: 'Also brush up on Kafka partition assignment strategies and dead letter queue (DLQ) implementations.' }
    ];

    const closeCommunityForumModal = () => {
        if (modalCommunityForum) {
            modalCommunityForum.classList.remove('show', 'active');
            modalCommunityForum.style.display = 'none';
        }
    };

    if (btnCloseForum) btnCloseForum.addEventListener('click', closeCommunityForumModal);
    if (btnCancelForum) btnCancelForum.addEventListener('click', closeCommunityForumModal);
    if (modalCommunityForum) {
        modalCommunityForum.addEventListener('click', (e) => {
            if (e.target === modalCommunityForum) closeCommunityForumModal();
        });
    }

    const openStartDiscussionModal = () => {
        if (modalStartDiscussion) {
            modalStartDiscussion.classList.add('show', 'active');
            modalStartDiscussion.style.display = 'flex';
        }
    };

    const closeStartDiscussionModal = () => {
        if (modalStartDiscussion) {
            modalStartDiscussion.classList.remove('show', 'active');
            modalStartDiscussion.style.display = 'none';
        }
        if (formStartDiscussion) formStartDiscussion.reset();
    };

    if (btnStartForumThread) {
        btnStartForumThread.addEventListener('click', () => {
            openStartDiscussionModal();
        });
    }

    const btnCloseStartDisc = document.getElementById('btn-close-start-discussion-modal');
    const btnCancelStartDisc = document.getElementById('btn-cancel-start-discussion-modal');
    if (btnCloseStartDisc) btnCloseStartDisc.addEventListener('click', closeStartDiscussionModal);
    if (btnCancelStartDisc) btnCancelStartDisc.addEventListener('click', closeStartDiscussionModal);
    if (modalStartDiscussion) {
        modalStartDiscussion.addEventListener('click', (e) => {
            if (e.target === modalStartDiscussion) closeStartDiscussionModal();
        });
    }

    if (formStartDiscussion) {
        formStartDiscussion.addEventListener('submit', (e) => {
            e.preventDefault();
            const title = document.getElementById('input-discussion-title')?.value?.trim();
            const category = document.getElementById('input-discussion-category')?.value || 'Interview Prep';
            const content = document.getElementById('input-discussion-content')?.value?.trim();

            if (title) {
                const forumList = modalCommunityForum?.querySelector('.modal-card > div:nth-child(2)');
                if (forumList) {
                    const newThread = document.createElement('div');
                    newThread.className = 'forum-thread-item';
                    newThread.style.cssText = 'padding: 14px 16px; border: 1px solid #E2E8F0; border-radius: 12px; background: #F8FAFC; cursor: pointer;';
                    newThread.setAttribute('data-category', category);
                    newThread.setAttribute('data-body', content || '');
                    newThread.innerHTML = `
                        <div style="display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 4px;">
                            <h4 style="font-size: 0.875rem; font-weight: 700; color: #0F172A; margin: 0;">${title}</h4>
                            <span style="padding: 2px 8px; background: #EFF6FF; color: #2563EB; border-radius: 6px; font-size: 0.6875rem; font-weight: 700;">1 reply</span>
                        </div>
                        <p style="font-size: 0.78125rem; color: #64748B; margin: 0;">Started by koramyashwanthr &bull; Active Just now</p>
                    `;
                    forumList.prepend(newThread);
                    bindForumThreadClick(newThread);
                }

                showToast(`Discussion "${title}" published to Community Forum!`);
                closeStartDiscussionModal();
            }
        });
    }

    const openForumThreadReader = (threadCard) => {
        const title = threadCard.querySelector('h4')?.textContent?.trim() || 'Community Discussion';
        const meta = threadCard.querySelector('p')?.textContent?.trim() || 'Started by Alex M.';
        const category = threadCard.getAttribute('data-category') || 'Interview Prep';
        const customBody = threadCard.getAttribute('data-body');

        if (threadTitleEl) threadTitleEl.textContent = title;
        if (threadAuthorMeta) threadAuthorMeta.innerHTML = meta;
        if (threadTagBadge) threadTagBadge.textContent = category;
        if (threadContentBody) {
            threadContentBody.textContent = customBody || 'What are the most common system design questions being asked for Senior Java / Spring Boot roles recently? Looking for tips on microservice architecture, Redis caching patterns, and database sharding explanations.';
        }

        renderThreadReplies(defaultReplies);

        if (modalForumThreadReader) {
            modalForumThreadReader.classList.add('show', 'active');
            modalForumThreadReader.style.display = 'flex';
        }
    };

    const renderThreadReplies = (replies) => {
        if (!threadRepliesList) return;
        threadRepliesList.innerHTML = '';
        currentRepliesCount = replies.length;
        if (threadRepliesCount) threadRepliesCount.textContent = `${currentRepliesCount} replies`;

        replies.forEach(r => {
            const card = document.createElement('div');
            card.style.cssText = 'padding: 12px 14px; border: 1px solid #E2E8F0; border-radius: 10px; background: #F8FAFC;';
            card.innerHTML = `
                <div style="display: flex; justify-content: space-between; font-size: 0.75rem; color: #64748B; margin-bottom: 4px;">
                    <strong style="color: #0F172A;">${r.author}</strong>
                    <span>${r.time}</span>
                </div>
                <div style="font-size: 0.8125rem; color: #334155; line-height: 1.4;">${r.text}</div>
            `;
            threadRepliesList.appendChild(card);
        });
    };

    const closeForumThreadReader = () => {
        if (modalForumThreadReader) {
            modalForumThreadReader.classList.remove('show', 'active');
            modalForumThreadReader.style.display = 'none';
        }
        if (inputThreadReply) inputThreadReply.value = '';
    };

    const btnCloseThreadReader = document.getElementById('btn-close-forum-thread-reader-modal');
    const btnCancelThreadReader = document.getElementById('btn-cancel-forum-thread-reader-modal');
    if (btnCloseThreadReader) btnCloseThreadReader.addEventListener('click', closeForumThreadReader);
    if (btnCancelThreadReader) btnCancelThreadReader.addEventListener('click', closeForumThreadReader);
    if (modalForumThreadReader) {
        modalForumThreadReader.addEventListener('click', (e) => {
            if (e.target === modalForumThreadReader) closeForumThreadReader();
        });
    }

    const bindForumThreadClick = (elem) => {
        elem.addEventListener('click', () => {
            openForumThreadReader(elem);
        });
    };

    document.querySelectorAll('.forum-thread-item').forEach(thread => bindForumThreadClick(thread));

    if (btnPostThreadReply) {
        btnPostThreadReply.addEventListener('click', () => {
            const text = inputThreadReply ? inputThreadReply.value.trim() : '';
            if (text) {
                const newReplyCard = document.createElement('div');
                newReplyCard.style.cssText = 'padding: 12px 14px; border: 1px solid #E2E8F0; border-radius: 10px; background: #F8FAFC;';
                newReplyCard.innerHTML = `
                    <div style="display: flex; justify-content: space-between; font-size: 0.75rem; color: #64748B; margin-bottom: 4px;">
                        <strong style="color: #0F172A;">koramyashwanthr (You)</strong>
                        <span>Just now</span>
                    </div>
                    <div style="font-size: 0.8125rem; color: #334155; line-height: 1.4;">${text}</div>
                `;
                threadRepliesList?.appendChild(newReplyCard);
                inputThreadReply.value = '';
                currentRepliesCount++;
                if (threadRepliesCount) threadRepliesCount.textContent = `${currentRepliesCount} replies`;
                showToast('Reply posted to discussion thread!');
            }
        });
    }

    // 5d. Feedback & Suggestions Modal Logic
    const btnCloseFeedback = document.getElementById('btn-close-feedback-modal');
    const btnCancelFeedback = document.getElementById('btn-cancel-feedback-modal');
    const formHelpFeedback = document.getElementById('form-help-feedback-submit');
    const starItems = document.querySelectorAll('.star-rating-item');
    let selectedRating = 5;

    const closeFeedbackModal = () => {
        if (modalFeedback) {
            modalFeedback.classList.remove('show', 'active');
            modalFeedback.style.display = 'none';
        }
        if (formHelpFeedback) formHelpFeedback.reset();
        updateStarDisplay(5);
    };

    const updateStarDisplay = (rating) => {
        starItems.forEach(star => {
            const val = parseInt(star.getAttribute('data-value'), 10);
            if (val <= rating) {
                star.style.color = '#F59E0B';
            } else {
                star.style.color = '#CBD5E1';
            }
        });
    };
    updateStarDisplay(5);

    starItems.forEach(star => {
        star.addEventListener('click', () => {
            selectedRating = parseInt(star.getAttribute('data-value'), 10);
            updateStarDisplay(selectedRating);
        });
    });

    if (btnCloseFeedback) btnCloseFeedback.addEventListener('click', closeFeedbackModal);
    if (btnCancelFeedback) btnCancelFeedback.addEventListener('click', closeFeedbackModal);
    if (modalFeedback) {
        modalFeedback.addEventListener('click', (e) => {
            if (e.target === modalFeedback) closeFeedbackModal();
        });
    }

    if (formHelpFeedback) {
        formHelpFeedback.addEventListener('submit', (e) => {
            e.preventDefault();
            showToast(`Thank you! Your ${selectedRating}-star feedback was submitted to the product team.`);
            closeFeedbackModal();
        });
    }

    // 5e. Full FAQs Library Modal Logic
    const btnCloseAllFaqs = document.getElementById('btn-close-all-faqs-modal');
    const btnCancelAllFaqs = document.getElementById('btn-cancel-all-faqs-modal');
    const inputAllFaqsFilter = document.getElementById('input-all-faqs-filter');
    const allFaqsAccordionList = document.getElementById('all-faqs-accordion-list');

    const openAllFaqsModal = () => {
        renderAllFaqsList('');
        if (modalAllFaqs) {
            modalAllFaqs.classList.add('show', 'active');
            modalAllFaqs.style.display = 'flex';
        }
    };

    const closeAllFaqsModal = () => {
        if (modalAllFaqs) {
            modalAllFaqs.classList.remove('show', 'active');
            modalAllFaqs.style.display = 'none';
        }
        if (inputAllFaqsFilter) inputAllFaqsFilter.value = '';
    };

    const renderAllFaqsList = (filterQuery = '') => {
        if (!allFaqsAccordionList) return;
        allFaqsAccordionList.innerHTML = '';

        const filtered = allFaqsData.filter(item => {
            if (!filterQuery) return true;
            const q = filterQuery.toLowerCase();
            return item.q.toLowerCase().includes(q) || item.a.toLowerCase().includes(q) || item.cat.toLowerCase().includes(q);
        });

        if (filtered.length === 0) {
            allFaqsAccordionList.innerHTML = `<div style="text-align: center; padding: 24px; color: #64748B; font-size: 0.8125rem;">No FAQs found matching "${filterQuery}"</div>`;
            return;
        }

        filtered.forEach(faq => {
            const itemDiv = document.createElement('div');
            itemDiv.className = 'full-faq-item';
            itemDiv.style.cssText = 'border-bottom: 1px solid #F1F5F9; padding-bottom: 10px; margin-bottom: 4px;';
            itemDiv.innerHTML = `
                <div class="full-faq-question" style="display: flex; justify-content: space-between; align-items: center; cursor: pointer; font-size: 0.84375rem; font-weight: 700; color: #0F172A; padding: 6px 0;">
                    <span><span style="padding: 2px 6px; background: #EFF6FF; color: #2563EB; border-radius: 4px; font-size: 0.6875rem; font-weight: 700; margin-right: 8px;">${faq.cat}</span> ${faq.q}</span>
                    <span class="full-faq-toggle-icon" style="color: #2563EB; font-weight: 700; font-size: 1.1rem;">+</span>
                </div>
                <div class="full-faq-answer" style="display: none; font-size: 0.78125rem; color: #64748B; margin-top: 4px; line-height: 1.5; padding-left: 4px;">
                    ${faq.a}
                </div>
            `;

            const qElem = itemDiv.querySelector('.full-faq-question');
            const aElem = itemDiv.querySelector('.full-faq-answer');
            const iElem = itemDiv.querySelector('.full-faq-toggle-icon');

            qElem.addEventListener('click', () => {
                const isOpen = aElem.style.display === 'block';
                aElem.style.display = isOpen ? 'none' : 'block';
                iElem.textContent = isOpen ? '+' : '−';
            });

            allFaqsAccordionList.appendChild(itemDiv);
        });
    };

    if (inputAllFaqsFilter) {
        inputAllFaqsFilter.addEventListener('input', (e) => {
            renderAllFaqsList(e.target.value.trim());
        });
    }

    if (btnCloseAllFaqs) btnCloseAllFaqs.addEventListener('click', closeAllFaqsModal);
    if (btnCancelAllFaqs) btnCancelAllFaqs.addEventListener('click', closeAllFaqsModal);
    if (modalAllFaqs) {
        modalAllFaqs.addEventListener('click', (e) => {
            if (e.target === modalAllFaqs) closeAllFaqsModal();
        });
    }

    document.querySelectorAll('#section-help .btn-help-view-all-faqs').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            openAllFaqsModal();
        });
    });

    // 5f. System Status Page Modal Logic
    const btnCloseSystemStatus = document.getElementById('btn-close-system-status-modal');
    const btnCancelSystemStatus = document.getElementById('btn-cancel-system-status-modal');

    const openSystemStatusModal = () => {
        if (modalSystemStatus) {
            modalSystemStatus.classList.add('show', 'active');
            modalSystemStatus.style.display = 'flex';
        }
    };

    const closeSystemStatusModal = () => {
        if (modalSystemStatus) {
            modalSystemStatus.classList.remove('show', 'active');
            modalSystemStatus.style.display = 'none';
        }
    };

    if (btnCloseSystemStatus) btnCloseSystemStatus.addEventListener('click', closeSystemStatusModal);
    if (btnCancelSystemStatus) btnCancelSystemStatus.addEventListener('click', closeSystemStatusModal);
    if (modalSystemStatus) {
        modalSystemStatus.addEventListener('click', (e) => {
            if (e.target === modalSystemStatus) closeSystemStatusModal();
        });
    }

    const btnStatus = document.getElementById('btn-help-system-status');
    if (btnStatus) {
        btnStatus.addEventListener('click', (e) => {
            e.preventDefault();
            openSystemStatusModal();
        });
    }

    // Helper for File & Image Upload Management
    const handleFileUploadSelect = (filesInput, targetArray, previewContainer, maxMb = 10) => {
        if (!filesInput || !filesInput.files || filesInput.files.length === 0) return;
        Array.from(filesInput.files).forEach(file => {
            if (file.size > maxMb * 1024 * 1024) {
                if (typeof showToast === 'function') showToast(`File ${file.name} exceeds ${maxMb}MB size limit!`);
                return;
            }
            const isImage = file.type.startsWith('image/');
            const fileObj = {
                file: file,
                name: file.name,
                size: (file.size / 1024).toFixed(1) + ' KB',
                isImage: isImage,
                url: isImage ? URL.createObjectURL(file) : null
            };
            targetArray.push(fileObj);
        });
        renderFileChips(targetArray, previewContainer);
        filesInput.value = '';
    };

    const renderFileChips = (targetArray, previewContainer) => {
        if (!previewContainer) return;
        previewContainer.innerHTML = '';
        targetArray.forEach((item, index) => {
            const chip = document.createElement('div');
            chip.style.cssText = 'display: inline-flex; align-items: center; gap: 6px; padding: 4px 10px; background: #EFF6FF; border: 1px solid #BFDBFE; border-radius: 8px; font-size: 0.75rem; color: #1E40AF; max-width: 100%;';
            chip.innerHTML = `
                ${item.isImage ? `<img src="${item.url}" style="width: 20px; height: 20px; border-radius: 4px; object-fit: cover;">` : '📄'}
                <span style="font-weight: 600; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; max-width: 140px;" title="${item.name}">${item.name}</span>
                <span style="font-size: 0.6875rem; color: #64748B;">(${item.size})</span>
                <button type="button" class="btn-remove-chip" style="border: none; background: none; color: #EF4444; font-weight: bold; cursor: pointer; padding: 0 2px; line-height: 1; font-size: 0.875rem;" title="Remove file">&times;</button>
            `;
            const removeBtn = chip.querySelector('.btn-remove-chip');
            if (removeBtn) {
                removeBtn.addEventListener('click', (e) => {
                    e.stopPropagation();
                    if (item.url) URL.revokeObjectURL(item.url);
                    targetArray.splice(index, 1);
                    renderFileChips(targetArray, previewContainer);
                });
            }
            previewContainer.appendChild(chip);
        });
    };

    // 6. Contact Support Modal Logic & Ticket Creation
    const modalContactSupport = document.getElementById('modal-contact-support');
    const formContactSupport = document.getElementById('form-contact-support');
    const inputContactSupportFiles = document.getElementById('input-contact-support-files');
    const btnAttachContactSupport = document.getElementById('btn-attach-contact-support');
    const contactSupportFilesPreview = document.getElementById('contact-support-files-preview');

    let attachedContactFiles = [];

    if (btnAttachContactSupport && inputContactSupportFiles) {
        btnAttachContactSupport.addEventListener('click', () => inputContactSupportFiles.click());
        inputContactSupportFiles.addEventListener('change', () => {
            handleFileUploadSelect(inputContactSupportFiles, attachedContactFiles, contactSupportFilesPreview);
        });
    }

    const openContactSupportModal = () => {
        if (modalContactSupport) {
            modalContactSupport.classList.add('show', 'active');
            modalContactSupport.style.display = 'flex';
        }
    };

    const closeContactSupportModal = () => {
        if (modalContactSupport) {
            modalContactSupport.classList.remove('show', 'active');
            modalContactSupport.style.display = 'none';
        }
        if (formContactSupport) formContactSupport.reset();
        attachedContactFiles = [];
        if (contactSupportFilesPreview) contactSupportFilesPreview.innerHTML = '';
    };

    document.querySelectorAll('.btn-contact-support-trigger').forEach(trigger => {
        trigger.addEventListener('click', (e) => {
            e.preventDefault();
            openContactSupportModal();
        });
    });

    const btnCloseSupport = document.getElementById('btn-close-contact-support-modal');
    const btnCancelSupport = document.getElementById('btn-cancel-contact-support-modal');
    if (btnCloseSupport) btnCloseSupport.addEventListener('click', closeContactSupportModal);
    if (btnCancelSupport) btnCancelSupport.addEventListener('click', closeContactSupportModal);

    if (modalContactSupport) {
        modalContactSupport.addEventListener('click', (e) => {
            if (e.target === modalContactSupport) closeContactSupportModal();
        });
    }

    if (formContactSupport) {
        formContactSupport.addEventListener('submit', (e) => {
            e.preventDefault();
            const subject = document.getElementById('input-support-subject')?.value?.trim();
            const category = document.getElementById('input-support-category')?.value;
            const message = document.getElementById('input-support-message')?.value?.trim();

            pushNewSupportTicket(subject || 'General Query', category || 'General Query', 'Normal Priority', message, attachedContactFiles);
            showToast(`Support ticket "${subject || category}" submitted with ${attachedContactFiles.length} file(s)!`);
            closeContactSupportModal();
        });
    }

    // 7. My Support Tickets Data Registry & Details Modal Logic
    const userTicketsData = {
        'TICK-8492': {
            id: '#TICK-8492',
            subject: 'Issue with Resume Builder PDF Export',
            category: 'Technical Issue',
            status: '🟡 In Progress',
            statusBg: '#FEF3C7',
            statusColor: '#D97706',
            priority: 'High Priority',
            updated: '2 hours ago',
            messages: [
                { 
                    sender: 'koramyashwanthr (You)', 
                    time: 'Yesterday 4:15 PM', 
                    text: 'When exporting my resume layout as PDF, the skills section margins overlap slightly on multi-page exports.',
                    attachments: [
                        { name: 'resume_overlap_error.png', size: '245.2 KB', isImage: true, url: 'https://images.unsplash.com/photo-1586281380349-632531db7ed4?w=400&q=80' }
                    ]
                },
                { 
                    sender: 'Support Agent (Hyrr Care)', 
                    time: '2 hours ago', 
                    text: 'Thank you for reporting this issue! Our frontend team has identified a CSS line-height fix. A hotfix patch will be deployed shortly.' 
                }
            ]
        },
        'TICK-8480': {
            id: '#TICK-8480',
            subject: 'Question regarding Pro Subscription Plan',
            category: 'Billing & Subscription',
            status: '🟢 Resolved',
            statusBg: '#DCFCE7',
            statusColor: '#16A34A',
            priority: 'Normal Priority',
            updated: 'Yesterday',
            messages: [
                { sender: 'koramyashwanthr (You)', time: '3 days ago', text: 'Can I switch from monthly to annual billing without losing active saved applications?' },
                { sender: 'Support Agent (Hyrr Care)', time: 'Yesterday', text: 'Yes, upgrading to annual billing preserves 100% of your saved applications, notes, and documents. Pro features unlock instantly.' }
            ]
        }
    };

    const modalTicketDetails = document.getElementById('modal-help-ticket-details');
    const ticketModalId = document.getElementById('ticket-modal-id');
    const ticketModalStatusBadge = document.getElementById('ticket-modal-status-badge');
    const ticketModalPriorityBadge = document.getElementById('ticket-modal-priority-badge');
    const ticketModalSubject = document.getElementById('ticket-modal-subject');
    const ticketModalTimeline = document.getElementById('ticket-modal-timeline');
    const inputTicketReplyMsg = document.getElementById('input-ticket-reply-msg');
    const btnSendTicketReply = document.getElementById('btn-send-ticket-reply');
    const inputTicketReplyFiles = document.getElementById('input-ticket-reply-files');
    const btnAttachTicketReply = document.getElementById('btn-attach-ticket-reply');
    const ticketReplyFilesPreview = document.getElementById('ticket-reply-files-preview');

    let attachedReplyFiles = [];
    let currentOpenTicketId = null;

    if (btnAttachTicketReply && inputTicketReplyFiles) {
        btnAttachTicketReply.addEventListener('click', () => inputTicketReplyFiles.click());
        inputTicketReplyFiles.addEventListener('change', () => {
            handleFileUploadSelect(inputTicketReplyFiles, attachedReplyFiles, ticketReplyFilesPreview);
        });
    }

    const openTicketDetailsModal = (ticketId) => {
        const ticket = userTicketsData[ticketId] || userTicketsData['TICK-8492'];
        currentOpenTicketId = ticketId;

        if (ticketModalId) ticketModalId.textContent = ticket.id;
        if (ticketModalSubject) ticketModalSubject.textContent = ticket.subject;
        if (ticketModalStatusBadge) {
            ticketModalStatusBadge.textContent = ticket.status;
            ticketModalStatusBadge.style.background = ticket.statusBg;
            ticketModalStatusBadge.style.color = ticket.statusColor;
        }
        if (ticketModalPriorityBadge) ticketModalPriorityBadge.textContent = ticket.priority;

        renderTicketTimeline(ticket.messages);

        if (modalTicketDetails) {
            modalTicketDetails.classList.add('show', 'active');
            modalTicketDetails.style.display = 'flex';
        }
    };

    const closeTicketDetailsModal = () => {
        if (modalTicketDetails) {
            modalTicketDetails.classList.remove('show', 'active');
            modalTicketDetails.style.display = 'none';
        }
        if (inputTicketReplyMsg) inputTicketReplyMsg.value = '';
        attachedReplyFiles = [];
        if (ticketReplyFilesPreview) ticketReplyFilesPreview.innerHTML = '';
    };

    const renderTicketTimeline = (messages) => {
        if (!ticketModalTimeline) return;
        ticketModalTimeline.innerHTML = '';

        messages.forEach(msg => {
            const isUser = msg.sender.startsWith('koramyashwanthr');
            const bubble = document.createElement('div');
            bubble.style.cssText = `padding: 14px 16px; border-radius: 12px; background: ${isUser ? '#EFF6FF' : '#F8FAFC'}; border: 1px solid ${isUser ? '#BFDBFE' : '#E2E8F0'}; align-self: ${isUser ? 'flex-end' : 'flex-start'}; max-width: 88%; box-shadow: 0 1px 2px rgba(0,0,0,0.03);`;
            
            let attachmentsHtml = '';
            if (msg.attachments && msg.attachments.length > 0) {
                attachmentsHtml = `
                    <div style="display: flex; flex-wrap: wrap; gap: 8px; margin-top: 10px; padding-top: 8px; border-top: 1px dashed ${isUser ? '#BFDBFE' : '#CBD5E1'};">
                        ${msg.attachments.map(att => {
                            if (att.isImage) {
                                return `
                                    <div style="display: flex; flex-direction: column; gap: 4px; background: #FFFFFF; padding: 6px; border-radius: 8px; border: 1px solid ${isUser ? '#BFDBFE' : '#E2E8F0'}; box-shadow: 0 1px 3px rgba(0,0,0,0.03);">
                                        <img src="${att.url}" alt="${att.name}" style="max-height: 150px; max-width: 250px; border-radius: 6px; object-fit: cover; border: 1px solid #CBD5E1; cursor: pointer;" title="Click to view full image" onclick="window.open('${att.url}', '_blank')">
                                        <div style="display: flex; align-items: center; justify-content: space-between; gap: 6px; font-size: 0.6875rem; color: #475569; font-weight: 600; padding: 2px 2px 0 2px;">
                                            <span style="display: flex; align-items: center; gap: 4px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; max-width: 160px;">🖼️ <strong>${att.name}</strong></span>
                                            <span style="color: #64748B;">${att.size}</span>
                                        </div>
                                    </div>
                                `;
                            } else {
                                return `
                                    <div style="display: inline-flex; align-items: center; gap: 6px; padding: 6px 10px; background: #FFFFFF; border: 1px solid #CBD5E1; border-radius: 8px; font-size: 0.75rem; font-weight: 600; color: #2563EB; box-shadow: 0 1px 2px rgba(0,0,0,0.03);">
                                        <span style="font-size: 0.9375rem;">📄</span>
                                        <div style="display: flex; flex-direction: column;">
                                            <span>${att.name}</span>
                                            <span style="font-size: 0.65rem; color: #64748B;">${att.size}</span>
                                        </div>
                                    </div>
                                `;
                            }
                        }).join('')}
                    </div>
                `;
            }

            bubble.innerHTML = `
                <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px; font-size: 0.75rem;">
                    <strong style="color: ${isUser ? '#1E40AF' : '#0F172A'}; font-weight: 800;">${msg.sender}</strong>
                    <span style="color: #64748B;">${msg.time}</span>
                </div>
                <div style="font-size: 0.8125rem; color: #334155; line-height: 1.5;">${msg.text || ''}</div>
                ${attachmentsHtml}
            `;
            ticketModalTimeline.appendChild(bubble);
        });
    };

    const btnCloseTicket = document.getElementById('btn-close-ticket-details-modal');
    const btnCancelTicket = document.getElementById('btn-cancel-ticket-details-modal');
    if (btnCloseTicket) btnCloseTicket.addEventListener('click', closeTicketDetailsModal);
    if (btnCancelTicket) btnCancelTicket.addEventListener('click', closeTicketDetailsModal);
    if (modalTicketDetails) {
        modalTicketDetails.addEventListener('click', (e) => {
            if (e.target === modalTicketDetails) closeTicketDetailsModal();
        });
    }

    const bindUserTicketClick = (item) => {
        item.addEventListener('click', () => {
            const ticketId = item.getAttribute('data-id');
            openTicketDetailsModal(ticketId);
        });
    };

    document.querySelectorAll('.user-support-ticket-item').forEach(item => bindUserTicketClick(item));

    if (btnSendTicketReply) {
        btnSendTicketReply.addEventListener('click', () => {
            const replyText = inputTicketReplyMsg ? inputTicketReplyMsg.value.trim() : '';
            if ((replyText || attachedReplyFiles.length > 0) && currentOpenTicketId && userTicketsData[currentOpenTicketId]) {
                const ticket = userTicketsData[currentOpenTicketId];
                ticket.messages.push({
                    sender: 'koramyashwanthr (You)',
                    time: 'Just now',
                    text: replyText || (attachedReplyFiles.length > 0 ? 'Uploaded attachment(s):' : ''),
                    attachments: [...attachedReplyFiles]
                });
                renderTicketTimeline(ticket.messages);
                inputTicketReplyMsg.value = '';
                attachedReplyFiles = [];
                if (ticketReplyFilesPreview) ticketReplyFilesPreview.innerHTML = '';
                showToast('Follow-up reply sent to support agent!');
            } else if (!replyText && attachedReplyFiles.length === 0) {
                showToast('Please type a reply or attach a file before sending.');
            }
        };

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initDashboardModule);
} else {
    initDashboardModule();
}

    }

    // Function to push a newly submitted ticket to My Support Tickets card
    const pushNewSupportTicket = (subject, category, priority = 'Normal Priority', messageText = '', attachments = []) => {
        const randId = `TICK-${Math.floor(1000 + Math.random() * 9000)}`;
        const initialText = messageText || `Submitted support ticket regarding "${subject}". Support team has been notified.`;
        const newTicketData = {
            id: `#${randId}`,
            subject: subject || 'Support Ticket Inquiry',
            category: category || 'General Inquiry',
            status: '🟡 Under Review',
            statusBg: '#FEF3C7',
            statusColor: '#D97706',
            priority: priority.includes('Priority') ? priority : `${priority} Priority`,
            updated: 'Just now',
            messages: [
                { 
                    sender: 'koramyashwanthr (You)', 
                    time: 'Just now', 
                    text: initialText,
                    attachments: [...attachments]
                }
            ]
        };

        userTicketsData[randId] = newTicketData;

        const ticketsList = document.getElementById('help-support-tickets-list');
        if (ticketsList) {
            const ticketDiv = document.createElement('div');
            ticketDiv.className = 'user-support-ticket-item';
            ticketDiv.setAttribute('data-id', randId);
            ticketDiv.style.cssText = 'padding: 12px 14px; border: 1px solid #E2E8F0; border-radius: 10px; background: #F8FAFC; cursor: pointer; transition: all 0.2s;';
            ticketDiv.innerHTML = `
                <div style="display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 4px;">
                    <span style="font-size: 0.71875rem; font-weight: 700; color: #2563EB;">#${randId}</span>
                    <span style="padding: 2px 6px; background: #FEF3C7; color: #D97706; border-radius: 4px; font-size: 0.65rem; font-weight: 700;">🟡 Under Review</span>
                </div>
                <h4 style="font-size: 0.8125rem; font-weight: 700; color: #0F172A; margin: 0 0 2px 0;">${subject}</h4>
                <div style="font-size: 0.71875rem; color: #64748B;">${category} &bull; Updated Just now</div>
            `;
            ticketsList.prepend(ticketDiv);
            bindUserTicketClick(ticketDiv);

            const badge = document.getElementById('help-tickets-count-badge');
            if (badge) {
                const currentCount = ticketsList.children.length;
                badge.textContent = `${currentCount} Active`;
            }
        }
    };
}










