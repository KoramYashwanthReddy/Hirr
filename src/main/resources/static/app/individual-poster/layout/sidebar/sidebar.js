/**
 * Individual Poster Sidebar Component
 * Module 34 — Complete Role-Based UI Integration
 */

import { individualPosterApi } from '../../api.js';

export function initSidebar() {
    renderSidebar();
    highlightActiveNav();
    loadSidebarData();
    setupEventListeners();
}

function renderSidebar() {
    const container = document.getElementById('individual-poster-sidebar');
    if (!container) return;

    if (container.children.length > 0 && container.querySelector('.ip-sidebar-header')) {
        return;
    }

    container.innerHTML = `
        <aside class="ip-sidebar" id="ip-sidebar-component" aria-label="Individual Poster Navigation">
            <div class="ip-sidebar-header">
                <div class="ip-brand-row">
                    <a href="/app/individual-poster/dashboard/dashboard.html" class="ip-brand-logo">
                        <div class="ip-brand-icon">H</div>
                        <div class="ip-brand-text">
                            <span class="ip-brand-name">HIRRAPP</span>
                            <span class="ip-brand-role">INDIVIDUAL POSTER</span>
                        </div>
                    </a>
                    <button type="button" class="ip-sidebar-toggle-btn" id="ip-sidebar-toggle-btn" aria-label="Toggle Sidebar" title="Collapse / Expand Sidebar">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M15 18l-6-6 6-6"/></svg>
                    </button>
                </div>
            </div>

            <div class="ip-sidebar-scrollable">
                <nav class="ip-sidebar-nav" aria-label="Poster Navigation">
                    
                    <div class="ip-nav-section">
                        <div class="ip-nav-section-title">MAIN</div>
                        <ul class="ip-nav-menu">
                            <li class="ip-nav-item" data-path="/dashboard/">
                                <a href="/app/individual-poster/dashboard/dashboard.html" class="ip-nav-link">
                                    <span class="ip-nav-link-left">
                                        <span class="ip-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="9" rx="1"/><rect x="14" y="3" width="7" height="5" rx="1"/><rect x="14" y="12" width="7" height="9" rx="1"/><rect x="3" y="16" width="7" height="5" rx="1"/></svg></span>
                                        <span class="ip-nav-label">Dashboard</span>
                                    </span>
                                </a>
                            </li>
                            <li class="ip-nav-item" data-path="/jobs/">
                                <a href="/app/individual-poster/jobs/jobs.html" class="ip-nav-link">
                                    <span class="ip-nav-link-left">
                                        <span class="ip-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg></span>
                                        <span class="ip-nav-label">My Job Posts</span>
                                    </span>
                                    <span class="ip-nav-badge primary" id="sb-ip-jobs-badge">0</span>
                                </a>
                            </li>
                            <li class="ip-nav-item">
                                <a href="javascript:void(0)" class="ip-nav-link" id="sb-ip-btn-post-job">
                                    <span class="ip-nav-link-left">
                                        <span class="ip-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg></span>
                                        <span class="ip-nav-label">Post a Job</span>
                                    </span>
                                    <span class="ip-nav-badge success">+</span>
                                </a>
                            </li>
                        </ul>
                    </div>

                    <div class="ip-nav-section">
                        <div class="ip-nav-section-title">POSTER PRIVILEGES</div>
                        <ul class="ip-nav-menu">
                            <li class="ip-nav-item" data-path="/verification/">
                                <a href="/app/individual-poster/verification/verification.html" class="ip-nav-link">
                                    <span class="ip-nav-link-left">
                                        <span class="ip-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><path d="m9 12 2 2 4-4"/></svg></span>
                                        <span class="ip-nav-label">Identity Verification</span>
                                    </span>
                                    <span class="ip-nav-badge warning" id="sb-ip-verif-badge">Check</span>
                                </a>
                            </li>
                            <li class="ip-nav-item">
                                <a href="/app/user/subscription/subscription.html" class="ip-nav-link">
                                    <span class="ip-nav-link-left">
                                        <span class="ip-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/></svg></span>
                                        <span class="ip-nav-label">Plan & Quotas</span>
                                    </span>
                                </a>
                            </li>
                        </ul>
                    </div>

                    <div class="ip-nav-section">
                        <div class="ip-nav-section-title">WORKSPACES</div>
                        <ul class="ip-nav-menu">
                            <li class="ip-nav-item">
                                <a href="/app/user/dashboard/dashboard.html" class="ip-nav-link">
                                    <span class="ip-nav-link-left">
                                        <span class="ip-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/><polyline points="17 11 19 13 23 9"/></svg></span>
                                        <span class="ip-nav-label">Switch to Job Seeker</span>
                                    </span>
                                </a>
                            </li>
                            <li class="ip-nav-item">
                                <a href="/app/user/jobs/jobs.html" class="ip-nav-link">
                                    <span class="ip-nav-link-left">
                                        <span class="ip-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg></span>
                                        <span class="ip-nav-label">Candidate Job Search</span>
                                    </span>
                                </a>
                            </li>
                        </ul>
                    </div>

                </nav>
            </div>

            <div class="ip-sidebar-footer">
                <div class="ip-sidebar-quota-pill">
                    <div class="ip-sq-row">
                        <span class="ip-sq-plan" id="sb-ip-plan-name">FREE PLAN</span>
                        <span class="ip-sq-quota" id="sb-ip-quota-ratio">1 / 1</span>
                    </div>
                    <div class="ip-sq-bar-bg">
                        <div class="ip-sq-bar-fill" id="sb-ip-quota-fill" style="width: 100%;"></div>
                    </div>
                </div>
            </div>
        </aside>
    `;
}

function highlightActiveNav() {
    const currentPath = window.location.pathname;
    const items = document.querySelectorAll('.ip-nav-item');
    items.forEach(item => {
        const pathAttr = item.getAttribute('data-path');
        if (pathAttr && currentPath.includes(pathAttr)) {
            item.classList.add('active');
        } else {
            item.classList.remove('active');
        }
    });
}

async function loadSidebarData() {
    try {
        const [entitlementsRes, eligibilityRes, statsRes] = await Promise.allSettled([
            individualPosterApi.getEntitlements(),
            individualPosterApi.getEligibility(),
            individualPosterApi.getStats()
        ]);

        // Entitlements
        if (entitlementsRes.status === 'fulfilled' && entitlementsRes.value && entitlementsRes.value.data) {
            const ent = entitlementsRes.value.data;
            const planEl = document.getElementById('sb-ip-plan-name');
            const ratioEl = document.getElementById('sb-ip-quota-ratio');
            const fillEl = document.getElementById('sb-ip-quota-fill');

            if (planEl) planEl.textContent = `${ent.planType || 'FREE'} PLAN`;
            const remaining = ent.remainingMonthlyPosts != null ? ent.remainingMonthlyPosts : (ent.remainingLifetimePosts || 0);
            const total = ent.monthlyPostsLimit != null ? ent.monthlyPostsLimit : (ent.lifetimePostsLimit || 1);
            if (ratioEl) ratioEl.textContent = `${remaining} left of ${total}`;
            if (fillEl) {
                const pct = total > 0 ? Math.min(100, Math.max(0, Math.round((remaining / total) * 100))) : 0;
                fillEl.style.width = `${pct}%`;
            }
        }

        // Eligibility / Verification Status
        if (eligibilityRes.status === 'fulfilled' && eligibilityRes.value && eligibilityRes.value.data) {
            const elig = eligibilityRes.value.data;
            const verifBadge = document.getElementById('sb-ip-verif-badge');
            if (verifBadge) {
                verifBadge.textContent = elig.verificationStatus || 'NOT_REQUESTED';
                if (elig.verificationStatus === 'VERIFIED') {
                    verifBadge.className = 'ip-nav-badge success';
                } else if (elig.verificationStatus === 'PENDING_REVIEW') {
                    verifBadge.className = 'ip-nav-badge warning';
                } else {
                    verifBadge.className = 'ip-nav-badge';
                }
            }
        }

        // Job Stats
        if (statsRes.status === 'fulfilled' && statsRes.value && statsRes.value.data) {
            const stats = statsRes.value.data;
            const jobsBadge = document.getElementById('sb-ip-jobs-badge');
            if (jobsBadge) {
                const total = stats.TOTAL || stats.totalJobs || 0;
                jobsBadge.textContent = total;
            }
        }
    } catch (e) {
        console.warn('Could not populate sidebar dynamic indicators:', e);
    }
}

function setupEventListeners() {
    const toggleBtn = document.getElementById('ip-sidebar-toggle-btn');
    const sidebarEl = document.getElementById('ip-sidebar-component');

    if (toggleBtn && sidebarEl) {
        toggleBtn.addEventListener('click', () => {
            sidebarEl.classList.toggle('collapsed');
            const isCollapsed = sidebarEl.classList.contains('collapsed');
            localStorage.setItem('ip_sidebar_collapsed', isCollapsed);
        });

        if (localStorage.getItem('ip_sidebar_collapsed') === 'true') {
            sidebarEl.classList.add('collapsed');
        }
    }

    const postJobBtn = document.getElementById('sb-ip-btn-post-job');
    if (postJobBtn) {
        postJobBtn.addEventListener('click', () => {
            if (typeof window.openJobCreationModal === 'function') {
                window.openJobCreationModal();
            } else {
                window.location.href = '/app/individual-poster/jobs/jobs.html?action=create';
            }
        });
    }
}
