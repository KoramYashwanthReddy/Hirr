import { topbarApi } from './topbar.api.js';
import { storage } from '/js/core/storage.js';
import { initCompanySwitcher } from '/js/components/company-switcher/company-switcher.js';

export function initTopbar() {
    renderTopbar();
    populateUserInfo();
    setupEventListeners();
    initCompanySwitcher('#rc-company-switcher-container');
}

function renderTopbar() {
    const container = document.getElementById('rc-topbar');
    if (!container) return;

    if (container.children.length > 0 && container.querySelector('.rc-topbar-left')) {
        return;
    }

    container.innerHTML = `
        <header class="rc-topbar" id="rc-topbar-component">
            <div class="rc-topbar-left">
                <button class="rc-mobile-toggle-btn" id="rc-mobile-sidebar-toggle" aria-label="Toggle Menu">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="3" y1="12" x2="21" y2="12"/><line x1="3" y1="6" x2="21" y2="6"/><line x1="3" y1="18" x2="21" y2="18"/></svg>
                </button>

                <div class="rc-search-container">
                    <div class="rc-search-wrapper">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" class="rc-search-icon"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                        <input type="text" class="rc-search-input" id="rc-global-search" placeholder="Search candidates, jobs, applications... (Ctrl+K)" autocomplete="off">
                        <kbd class="rc-search-kbd">Ctrl+K</kbd>
                    </div>
                    <div class="rc-search-dropdown" id="rc-search-dropdown" style="display:none;"></div>
                </div>
            </div>

            <div class="rc-topbar-right">
                <div id="rc-company-switcher-container" style="display:inline-flex; align-items:center; margin-right: 8px;"></div>
                <a href="/app/recruiter/notifications/notifications.html" class="rc-topbar-icon-btn" title="Notifications">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>
                    <span class="rc-notification-badge"></span>
                </a>

                <div style="position:relative;">
                    <button class="rc-profile-trigger" id="rc-profile-trigger" aria-haspopup="true">
                        <div class="rc-topbar-avatar" id="topbar-user-avatar">KY</div>
                        <div class="rc-profile-meta">
                            <span class="rc-profile-name" id="topbar-user-name">Koram</span>
                            <span class="rc-profile-sub">Recruiter</span>
                        </div>
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M6 9l6 6 6-6"/></svg>
                    </button>

                    <div class="rc-profile-dropdown" id="rc-profile-dropdown" style="display:none;">
                        <div class="rc-dropdown-header">
                            <div class="rc-dropdown-name" id="dropdown-full-name">Koram Yashwanth Reddy</div>
                            <div class="rc-dropdown-email" id="dropdown-email">koram@hirrapp.com</div>
                        </div>
                        <ul class="rc-dropdown-menu">
                            <li class="rc-dropdown-item"><a href="/app/recruiter/profile/profile.html">View Profile</a></li>
                            <li class="rc-dropdown-item"><a href="/app/recruiter/settings/settings.html">Account Settings</a></li>
                            <li class="rc-dropdown-item" style="border-top:1px solid #F1F5F9; margin-top:4px;">
                                <button id="btn-rc-logout" style="color:#DC2626;">Sign Out</button>
                            </li>
                        </ul>
                    </div>
                </div>
            </div>
        </header>
    `;
}

function populateUserInfo() {
    const name = storage.getUserName() || 'Koram';
    const email = storage.getUserEmail() || 'koram@hirrapp.com';
    
    const avatarEl = document.getElementById('topbar-user-avatar');
    if (avatarEl) {
        const initials = name.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase() || 'KY';
        avatarEl.textContent = initials;
    }

    const nameEl = document.getElementById('topbar-user-name');
    if (nameEl) nameEl.textContent = name.split(' ')[0];

    const fullNameEl = document.getElementById('dropdown-full-name');
    if (fullNameEl) fullNameEl.textContent = name;

    const emailEl = document.getElementById('dropdown-email');
    if (emailEl) emailEl.textContent = email;
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function setupEventListeners() {
    const searchInput = document.getElementById('rc-global-search');
    const searchDropdown = document.getElementById('rc-search-dropdown');

    if (searchInput) {
        document.addEventListener('keydown', (e) => {
            if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
                e.preventDefault();
                searchInput.focus();
                searchInput.select();
            }
        });

        // Redirect to unified search results on Enter
        searchInput.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') {
                e.preventDefault();
                const query = searchInput.value.trim();
                if (query) {
                    if (searchDropdown) searchDropdown.style.display = 'none';
                    window.location.href = `/app/user/search/search.html?q=${encodeURIComponent(query)}`;
                }
            } else if (e.key === 'Escape') {
                if (searchDropdown) searchDropdown.style.display = 'none';
            }
        });

        let timer = null;
        searchInput.addEventListener('input', (e) => {
            clearTimeout(timer);
            const query = e.target.value.trim();
            if (query.length < 2) {
                if (searchDropdown) searchDropdown.style.display = 'none';
                return;
            }

            timer = setTimeout(async () => {
                const results = await topbarApi.globalSearch(query);
                renderSearchDropdown(results, query);
            }, 200);
        });

        // Close dropdown when clicking outside
        document.addEventListener('click', (e) => {
            const container = document.querySelector('.rc-search-container');
            if (container && !container.contains(e.target)) {
                if (searchDropdown) searchDropdown.style.display = 'none';
            }
        });
    }

    const profileTrigger = document.getElementById('rc-profile-trigger');
    const profileDropdown = document.getElementById('rc-profile-dropdown');
    if (profileTrigger && profileDropdown) {
        profileTrigger.addEventListener('click', (e) => {
            e.stopPropagation();
            profileDropdown.style.display = profileDropdown.style.display === 'none' ? 'block' : 'none';
        });

        document.addEventListener('click', (e) => {
            if (!profileDropdown.contains(e.target) && !profileTrigger.contains(e.target)) {
                profileDropdown.style.display = 'none';
            }
        });
    }

    const logoutBtn = document.getElementById('btn-rc-logout');
    if (logoutBtn) {
        logoutBtn.addEventListener('click', () => {
            storage.clearAuth();
            window.location.replace('/auth/login/');
        });
    }

    const mobileToggle = document.getElementById('rc-mobile-sidebar-toggle');
    if (mobileToggle) {
        mobileToggle.addEventListener('click', () => {
            document.body.classList.toggle('rc-sidebar-mobile-open');
        });
    }
}

function renderSearchDropdown(results, query) {
    const dropdown = document.getElementById('rc-search-dropdown');
    if (!dropdown) return;

    let html = '';
    const hasCandidates = results.candidates && results.candidates.length > 0;
    const hasJobs = results.jobs && results.jobs.length > 0;
    const hasCompanies = results.companies && results.companies.length > 0;
    const hasDocuments = results.documents && results.documents.length > 0;
    const hasApps = results.applications && results.applications.length > 0;

    if (hasCandidates) {
        html += `<div class="rc-search-group"><div class="rc-search-group-title">Candidates</div>`;
        results.candidates.slice(0, 4).forEach(c => {
            html += `<a href="/app/recruiter/candidate-profile/candidate-profile.html?id=${encodeURIComponent(c.id)}" class="rc-search-item">
                <span><strong>${escapeHtml(c.name)}</strong> (${escapeHtml(c.role)})</span>
                <span style="font-size:0.75rem; color:#64748B;">${escapeHtml(c.exp)}</span>
            </a>`;
        });
        html += `</div>`;
    }

    if (hasJobs) {
        html += `<div class="rc-search-group"><div class="rc-search-group-title">Jobs &amp; Requisitions</div>`;
        results.jobs.slice(0, 3).forEach(j => {
            html += `<a href="/app/recruiter/job-details/job-details.html?id=${encodeURIComponent(j.id)}" class="rc-search-item">
                <span><strong>${escapeHtml(j.title)}</strong> ${j.dept ? `— ${escapeHtml(j.dept)}` : ''}</span>
                <span style="font-size:0.75rem; color:#64748B;">${escapeHtml(j.loc)}</span>
            </a>`;
        });
        html += `</div>`;
    }

    if (hasCompanies) {
        html += `<div class="rc-search-group"><div class="rc-search-group-title">Companies</div>`;
        results.companies.slice(0, 2).forEach(co => {
            html += `<a href="/app/user/view-company/view-company.html?name=${encodeURIComponent(co.name)}${co.id ? `&companyId=${encodeURIComponent(co.id)}` : ''}" class="rc-search-item">
                <span><strong>${escapeHtml(co.name)}</strong></span>
                <span style="font-size:0.75rem; color:#64748B;">${escapeHtml(co.industry)}</span>
            </a>`;
        });
        html += `</div>`;
    }

    if (hasDocuments) {
        html += `<div class="rc-search-group"><div class="rc-search-group-title">Recruitment Content</div>`;
        results.documents.slice(0, 2).forEach(d => {
            html += `<a href="/app/user/search/search.html?q=${encodeURIComponent(d.title)}&type=DOCUMENT" class="rc-search-item">
                <span><strong>${escapeHtml(d.title)}</strong></span>
                <span style="font-size:0.75rem; color:#64748B;">${escapeHtml(d.category)}</span>
            </a>`;
        });
        html += `</div>`;
    }

    if (hasApps) {
        html += `<div class="rc-search-group"><div class="rc-search-group-title">Applications</div>`;
        results.applications.slice(0, 2).forEach(a => {
            html += `<a href="/app/recruiter/application-details/application-details.html?id=${encodeURIComponent(a.id)}" class="rc-search-item">
                <span><strong>${escapeHtml(a.id)}</strong> — ${escapeHtml(a.name)}</span>
                <span style="font-size:0.75rem; color:#2563EB;">${escapeHtml(a.stage)}</span>
            </a>`;
        });
        html += `</div>`;
    }

    if (!html) {
        html = `<div style="padding:12px; text-align:center; color:#64748B; font-size:0.85rem;">No direct matches found.</div>`;
    }

    if (query) {
        html += `
            <div style="border-top: 1px solid #E2E8F0; padding: 8px 12px; background: #F8FAFC; text-align: center;">
                <a href="/app/user/search/search.html?q=${encodeURIComponent(query)}" style="font-size: 0.82rem; font-weight: 600; color: #0A66C2; text-decoration: none;">
                    View all unified results for &ldquo;${escapeHtml(query)}&rdquo; &rarr;
                </a>
            </div>
        `;
    }

    dropdown.innerHTML = html;
    dropdown.style.display = 'block';
}
