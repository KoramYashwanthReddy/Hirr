import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { settingsApi } from './settings.api.js';

function initSettingsPage() {
    initSidebar();
    initTopbar();

    document.getElementById('change-pwd-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const currentPassword = document.getElementById('pwd-current').value;
        const newPassword = document.getElementById('pwd-new').value;
        const confirmPassword = document.getElementById('pwd-confirm').value;

        if (newPassword !== confirmPassword) {
            alert('New passwords do not match!');
            return;
        }

        try {
            const res = await settingsApi.changePassword({ currentPassword, newPassword });
            if (res && res.success) {
                alert('Password updated successfully!');
                document.getElementById('change-pwd-form').reset();
            } else {
                alert(res?.message || 'Password update complete.');
            }
        } catch (err) {
            alert(err.message || 'Failed to update password.');
        }
    });
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initSettingsPage);
} else {
    initSettingsPage();
}
