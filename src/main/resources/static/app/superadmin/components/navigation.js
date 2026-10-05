/**
 * HYRR Super Admin - Navigation Component Loader & Dual SPA/MPA Handler
 * Location: static/app/superadmin/components/navigation.js
 */
(function() {
    function initNavigation() {
        // 1. Ensure Mobile Backdrop exists
        let backdropEl = document.getElementById('sa-sidebar-backdrop');
        if (!backdropEl) {
            backdropEl = document.createElement('div');
            backdropEl.id = 'sa-sidebar-backdrop';
            backdropEl.className = 'sa-sidebar-backdrop';
            document.body.appendChild(backdropEl);
        }

        // 2. Render Sidebar & Topbar
        if (window.SuperAdminSidebar) {
            window.SuperAdminSidebar.render();
        }
        if (window.SuperAdminTopbar) {
            window.SuperAdminTopbar.render();
        }

        // 3. Mobile Sidebar Toggle Listeners
        const toggleBtn = document.getElementById('btn-sa-sidebar-toggle');
        const sidebarEl = document.querySelector('.sa-sidebar');

        if (toggleBtn && sidebarEl) {
            toggleBtn.addEventListener('click', (e) => {
                e.stopPropagation();
                sidebarEl.classList.toggle('mobile-open');
                if (backdropEl) backdropEl.classList.toggle('active');
            });
        }

        if (backdropEl && sidebarEl) {
            backdropEl.addEventListener('click', () => {
                sidebarEl.classList.remove('mobile-open');
                backdropEl.classList.remove('active');
            });
        }

        // 4. Smart SPA vs MPA Link Navigation Handler
        document.addEventListener('click', (e) => {
            const navLink = e.target.closest('.sa-nav-item');
            if (!navLink) return;

            const viewName = navLink.getAttribute('data-view');
            const targetViewEl = viewName ? document.getElementById(`view-${viewName}`) : null;

            // If SPA mode is active and target view element exists on current page, switch view seamlessly
            if (viewName && targetViewEl && typeof window.switchView === 'function') {
                e.preventDefault();
                window.switchView(viewName);

                // Close mobile sidebar if open
                if (sidebarEl) sidebarEl.classList.remove('mobile-open');
                if (backdropEl) backdropEl.classList.remove('active');
            }
        });
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', initNavigation);
    } else {
        initNavigation();
    }
})();
