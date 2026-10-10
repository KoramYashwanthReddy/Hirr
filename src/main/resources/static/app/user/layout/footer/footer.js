export function initFooter() {
    renderAllCompactFooters();
    renderFooter();
}

function renderFooter() {
    const container = document.getElementById('user-footer');
    if (!container) return;

    // If page has a compact sidebar footer, hide the giant bottom page footer
    const hasCompactFooter = document.querySelector('#left-sidebar-footer, #sidebar-footer, .usr-compact-footer-container, [data-compact-footer]');
    if (hasCompactFooter) {
        container.style.display = 'none';
        container.innerHTML = '';
        return;
    }

    container.style.display = 'block';
    if (container.children.length > 0 && container.querySelector('.usr-footer-grid')) {
        return;
    }

    container.innerHTML = `
        <footer class="usr-footer-component">
            <div class="usr-footer-container">
                <div class="usr-footer-grid">
                    <!-- Brand Column -->
                    <div class="usr-footer-brand-col">
                        <a href="/app/user/dashboard/dashboard.html" class="usr-footer-brand-logo">
                            <div class="usr-footer-logo-icon">H</div>
                            <span class="usr-footer-brand-name">Hyrr</span>
                        </a>
                        <p class="usr-footer-brand-desc">
                            Empowering software engineers and technology leaders with 1-Click job matching, ATS optimization, and direct talent messaging.
                        </p>
                    </div>

                    <!-- Column 1: General -->
                    <div>
                        <h4 class="usr-footer-col-title">General</h4>
                        <ul class="usr-footer-links-list">
                            <li><a href="/app/user/profile/profile.html">About HirrApp</a></li>
                            <li><a href="/app/user/jobs/jobs.html">Browse Jobs</a></li>
                            <li><a href="/app/user/profile/profile.html">Careers & Culture</a></li>
                            <li><a href="#">Press & News</a></li>
                            <li><a href="#">Talent Solutions</a></li>
                        </ul>
                    </div>

                    <!-- Column 2: Candidate Tools -->
                    <div>
                        <h4 class="usr-footer-col-title">Candidate Tools</h4>
                        <ul class="usr-footer-links-list">
                            <li><a href="/app/user/jobs/jobs.html">Saved Jobs</a></li>
                            <li><a href="/app/user/profile/profile.html">Skill Assessments</a></li>
                            <li><a href="/app/user/profile/profile.html">ATS Score Checker</a></li>
                            <li><a href="/app/user/interviews/interviews.html">Direct Messaging</a></li>
                        </ul>
                    </div>

                    <!-- Column 3: Directories & Help -->
                    <div>
                        <h4 class="usr-footer-col-title">Community & Help</h4>
                        <ul class="usr-footer-links-list">
                            <li><a href="#">Help Center</a></li>
                            <li><a href="#">Community Guidelines</a></li>
                            <li><a href="#">Engineering Blog</a></li>
                            <li><a href="#">API Documentation</a></li>
                            <li><a href="/app/user/settings/settings.html">Security Center</a></li>
                        </ul>
                    </div>

                    <!-- Column 4: Privacy & Legal -->
                    <div>
                        <h4 class="usr-footer-col-title">Privacy & Legal</h4>
                        <ul class="usr-footer-links-list">
                            <li><a href="#">Privacy Policy</a></li>
                            <li><a href="#">User Agreement</a></li>
                            <li><a href="#">Cookie Policy</a></li>
                            <li><a href="#">Copyright Policy</a></li>
                            <li><a href="#">Ad Choices</a></li>
                        </ul>
                    </div>
                </div>

                <!-- Bottom Copyright Bar -->
                <div class="usr-footer-bottom-row">
                    <div class="usr-footer-copy-text">
                        <span>HirrApp Corporation © 2026. All rights reserved.</span>
                    </div>
                    <div style="display:flex; gap:16px; align-items:center;">
                        <button class="usr-footer-lang-selector" title="Language options">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="2" y1="12" x2="22" y2="12"/><path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/></svg>
                            <span>Language: English ▾</span>
                        </button>
                    </div>
                </div>
            </div>
        </footer>
    `;
}

export function renderCompactFooter(targetContainer) {
    let el = typeof targetContainer === 'string' ? document.getElementById(targetContainer) : targetContainer;
    if (!el) return;
    el.innerHTML = getCompactFooterHTML();
}

export function renderAllCompactFooters() {
    const compactTargets = document.querySelectorAll('#left-sidebar-footer, #right-sidebar-footer, #sidebar-footer, [data-compact-footer], .usr-compact-footer-container');
    compactTargets.forEach(target => {
        target.innerHTML = getCompactFooterHTML();
    });
}

export function getCompactFooterHTML() {
    return `
        <div class="usr-compact-footer">
            <div class="usr-compact-footer-links">
                <a href="/app/user/profile/profile.html">About</a>
                <a href="#">Accessibility</a>
                <a href="/app/user/help/help.html">Help Center</a>
                <a href="#">Privacy &amp; Terms <span class="usr-caret">▾</span></a>
                <a href="#">Ad Choices</a>
                <a href="#">Advertising</a>
                <a href="#">Business Services <span class="usr-caret">▾</span></a>
                <a href="#">Get the Hirr app</a>
                <a href="#">More</a>
            </div>
            <div class="usr-compact-footer-copy">
                <div class="usr-compact-logo">
                    <img src="/assets/logo-light.svg" alt="Hirr Logo" class="usr-compact-logo-full logo-light-mode">
                    <img src="/assets/logo-dark.svg" alt="Hirr Logo" class="usr-compact-logo-full logo-dark-mode">
                </div>
                <span>Corporation © 2026</span>
            </div>
        </div>
    `;
}
