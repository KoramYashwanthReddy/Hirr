import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { initProfileMenu } from '../layout/profile-menu/profile-menu.js';
import { auditApi } from './audit.api.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();
    initProfileMenu();

    try {
        const data = await auditApi.getAuditLogs();
        renderAuditLogs(data.logs || []);
    } catch (e) {
        console.error('Failed to load audit logs:', e);
    }
});

function renderAuditLogs(logs) {
    const container = document.getElementById('ca-audit-logs-container');
    if (!container) return;

    if (!logs || logs.length === 0) {
        container.innerHTML = `<div style="text-align: center; padding: 20px; color: #64748B;">No audit logs available.</div>`;
        return;
    }

    container.innerHTML = logs.map(log => `
        <div class="ca-audit-row">
            <div>
                <strong>${log.user}</strong> ${log.action}
                <div class="ca-audit-meta">IP: ${log.ip} &bull; ${log.time}</div>
            </div>
            <span class="ca-audit-cat" style="background-color: ${log.catBg}; color: ${log.catColor};">${log.category}</span>
        </div>
    `).join('');
}
