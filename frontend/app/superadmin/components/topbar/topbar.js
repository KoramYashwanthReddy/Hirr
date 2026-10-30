/**
 * HYRR Super Admin - Shared Top Navigation Bar Component
 * Location: static/app/superadmin/components/topbar/topbar.js
 */
window.SuperAdminTopbar = {
    render(placeholderText = 'Search users, companies, logs, or anything') {
        let userName = 'System Super Admin';
        let userEmail = 'superadmin@hyrrapp.com';
        let userInitials = 'SA';

        try {
            const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
            if (userStr) {
                const user = JSON.parse(userStr);
                if (user.fullName) userName = user.fullName;
                if (user.email) userEmail = user.email;
                if (user.fullName || user.username) {
                    userInitials = (user.fullName || user.username).split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
                }
            }
        } catch (e) { }

        const html = `
            <div class="sa-topbar-left">
                <button id="btn-sa-sidebar-toggle" class="sa-icon-btn sa-sidebar-toggle-btn" title="Toggle Navigation Menu">
                    <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><line x1="3" y1="12" x2="21" y2="12"/><line x1="3" y1="6" x2="21" y2="6"/><line x1="3" y1="18" x2="21" y2="18"/></svg>
                </button>
                <div class="sa-search-box">
                    <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                    <input type="text" id="global-search-input" class="sa-search-input" placeholder="${placeholderText}">
                    <span class="sa-search-kbd">Ctrl K</span>
                </div>
            </div>

            <div class="sa-topbar-right">
                <button class="sa-icon-btn" id="btn-sa-notif-toggle" title="Notifications">
                    <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>
                    <span class="sa-notif-dot"></span>
                </button>

                <!-- Notification Dropdown -->
                <div id="sa-notif-dropdown" class="sa-notif-dropdown" style="display:none; position:absolute; top:calc(100% + 12px); right:20px; width:320px; background:#FFFFFF; border:1px solid #E2E8F0; border-radius:12px; box-shadow:0 10px 25px -5px rgba(0,0,0,0.1); z-index:1000; padding:14px;">
                    <div style="display:flex; justify-content:space-between; align-items:center; padding-bottom:8px; border-bottom:1px solid #F1F5F9; margin-bottom:10px;">
                        <span style="font-weight:600; font-size:0.85rem; color:#0F172A;">Notifications</span>
                        <span style="background:#EFF6FF; color:#2563EB; font-size:0.68rem; font-weight:600; padding:2px 8px; border-radius:9999px;">3 New</span>
                    </div>
                    <div style="display:flex; flex-direction:column; gap:8px; max-height:260px; overflow-y:auto;">
                        <div style="padding:10px; background:#F8FAFC; border-radius:8px; display:flex; gap:10px; align-items:flex-start;">
                            <div style="width:8px; height:8px; border-radius:50%; background:#2563EB; margin-top:5px; flex-shrink:0;"></div>
                            <div>
                                <div style="font-size:0.78rem; font-weight:600; color:#1E293B;">New Company Verification</div>
                                <div style="font-size:0.72rem; color:#64748B;">TechNova Corp submitted verification documents.</div>
                                <div style="font-size:0.65rem; color:#94A3B8; margin-top:2px;">10 mins ago</div>
                            </div>
                        </div>
                        <div style="padding:10px; background:#F8FAFC; border-radius:8px; display:flex; gap:10px; align-items:flex-start;">
                            <div style="width:8px; height:8px; border-radius:50%; background:#DC2626; margin-top:5px; flex-shrink:0;"></div>
                            <div>
                                <div style="font-size:0.78rem; font-weight:600; color:#1E293B;">Suspended User Alert</div>
                                <div style="font-size:0.72rem; color:#64748B;">8 users currently flagged for policy review.</div>
                                <div style="font-size:0.65rem; color:#94A3B8; margin-top:2px;">1 hour ago</div>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        `;

        let topbarEl = document.querySelector('.sa-topbar');
        if (topbarEl) {
            topbarEl.innerHTML = html;
            this.bindEvents();
        }
    },

    bindEvents() {
        // 1. Notifications Toggle
        const notifBtn = document.getElementById('btn-sa-notif-toggle');
        const notifDropdown = document.getElementById('sa-notif-dropdown');
        if (notifBtn && notifDropdown) {
            notifBtn.addEventListener('click', (e) => {
                e.stopPropagation();
                const isHidden = notifDropdown.style.display === 'none';
                notifDropdown.style.display = isHidden ? 'block' : 'none';
            });
            document.addEventListener('click', (e) => {
                if (notifDropdown && !notifDropdown.contains(e.target) && e.target !== notifBtn) {
                    notifDropdown.style.display = 'none';
                }
            });
        }

        // 3. Global Search Input Sync & Relay
        const globalSearchInput = document.getElementById('global-search-input');
        if (globalSearchInput) {
            globalSearchInput.addEventListener('input', (e) => {
                const query = e.target.value;
                const pageInputs = document.querySelectorAll('#filter-search, #user-search-input, #suspended-search-input, #admin-search-input, #audit-search-input, #sys-events-search, #et-search-input, #vc-search-input, #companies-search-input, #jobs-search-input');
                pageInputs.forEach(input => {
                    if (input && input !== globalSearchInput) {
                        input.value = query;
                        input.dispatchEvent(new Event('input', { bubbles: true }));
                    }
                });
            });
        }

        // 4. Ctrl + K Keyboard Shortcut
        if (!window._saCtrlKBound) {
            window._saCtrlKBound = true;
            document.addEventListener('keydown', (e) => {
                if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
                    e.preventDefault();
                    const input = document.getElementById('global-search-input');
                    if (input) input.focus();
                }
            });
        }
    }
};
