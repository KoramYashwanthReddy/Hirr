/* ==========================================================================
   SECURITY CENTER VIEW MODULE (.sc-*)
   ========================================================================== */
import { adminSecurityApi } from './api.js';

/* ==========================================
   SECURITY CENTER VIEW (.sc-*) LOGIC & CHARTS
   ========================================== */
let scLoginChart = null;

export async function loadSecurityView() {
    const viewContainer = document.getElementById('view-security');
    if (!viewContainer) return;
    if (!viewContainer.children || viewContainer.children.length === 0) {
        const paths = [
            'security/index.html',
            './security/index.html',
            'admin/security/index.html',
            '/app/admin/security/index.html',
            'security/security.html',
            './security/security.html',
            'admin/security/security.html',
            '/app/admin/security/security.html'
        ];
        for (const p of paths) {
            try {
                const res = await fetch(p).catch(() => null);
                if (res && res.ok) {
                    const html = await res.text();
                    if (html && html.trim().length > 0) {
                        const parser = new DOMParser();
                        const doc = parser.parseFromString(html, 'text/html');
                        const targetEl = doc.querySelector('#view-security');
                        viewContainer.innerHTML = targetEl ? targetEl.innerHTML : html;
                        break;
                    }
                }
            } catch(e) {}
        }
    }
    if (typeof initSecurityViewContent === 'function') {
        try { initSecurityViewContent(); } catch(e) { console.warn('security init error:', e); }
    }
}
window.loadSecurityView = loadSecurityView;
window.loadSecurityView = loadSecurityView;

function initSecurityViewContent() {
    const canvas = document.getElementById('sc-login-chart');
    if (!canvas || typeof Chart === 'undefined') return;

    try {
        if (scLoginChart && typeof scLoginChart.destroy === 'function') {
            scLoginChart.destroy();
        }

        const ctx = canvas.getContext('2d');
        const gradGreen = ctx.createLinearGradient(0, 0, 0, 180);
        gradGreen.addColorStop(0, 'rgba(16, 185, 129, 0.25)');
        gradGreen.addColorStop(1, 'rgba(16, 185, 129, 0.0)');

        const gradRed = ctx.createLinearGradient(0, 0, 0, 180);
        gradRed.addColorStop(0, 'rgba(239, 68, 68, 0.25)');
        gradRed.addColorStop(1, 'rgba(239, 68, 68, 0.0)');

        scLoginChart = new Chart(canvas, {
            type: 'line',
            data: {
                labels: ['Oct 10', 'Oct 11', 'Oct 12', 'Oct 13', 'Oct 14', 'Oct 15', 'Oct 16'],
                datasets: [
                    {
                        label: 'Successful Logins',
                        data: [120, 140, 130, 160, 180, 150, 190],
                        borderColor: '#10B981',
                        backgroundColor: gradGreen,
                        fill: true,
                        tension: 0.35,
                        borderWidth: 2,
                        pointRadius: 3,
                        pointHoverRadius: 6
                    },
                    {
                        label: 'Failed Logins',
                        data: [5, 8, 3, 12, 6, 9, 4],
                        borderColor: '#EF4444',
                        backgroundColor: gradRed,
                        fill: true,
                        tension: 0.35,
                        borderWidth: 2,
                        pointRadius: 3,
                        pointHoverRadius: 6
                    }
                ]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: {
                    legend: {
                        display: true,
                        position: 'top',
                        align: 'end',
                        labels: {
                            usePointStyle: true,
                            boxWidth: 8,
                            padding: 12,
                            font: { size: 11, weight: '600' }
                        }
                    },
                    tooltip: {
                        mode: 'index',
                        intersect: false,
                        backgroundColor: '#0F172A',
                        borderRadius: 8
                    }
                },
                scales: {
                    x: {
                        grid: { display: false },
                        ticks: { font: { size: 10, weight: '600' }, color: '#64748B' }
                    },
                    y: {
                        min: 0,
                        ticks: { font: { size: 10, weight: '600' }, color: '#64748B' },
                        grid: { color: 'rgba(241, 245, 249, 0.8)' }
                    }
                }
            }
        });
    } catch (e) {
        console.warn('Error initializing Security Center login chart:', e);
    }
};

window.switchScTab = function(btn, tabName) {
    const tabs = document.querySelectorAll('.sc-tabs-bar .sc-tab');
    tabs.forEach(t => t.classList.remove('active'));
    if (btn) btn.classList.add('active');

    if (window.showToast) window.showToast(`Switched Security tab to: ${tabName}`);
    else if (window.showAlToast) window.showAlToast(`Switched Security tab to: ${tabName}`);
};

window.exportScReport = function() {
    if (window.showToast) window.showToast("Exporting Security Audit & Compliance Report (PDF/CSV)...");
    else alert("Exporting Security Audit & Compliance Report (PDF/CSV)...");
};

window.openScSettingsModal = function() {
    if (window.showToast) window.showToast("Opening Security Center Configuration Settings...");
    else alert("Opening Security Center Configuration Settings...");
};

window.runScSecurityScan = function() {
    if (window.showToast) window.showToast("Initiating comprehensive automated Security Scan...", "info");
    else alert("Initiating comprehensive automated Security Scan...");
};

window.openScManageAccess = function() {
    if (window.switchAdminView) window.switchAdminView('roles-permissions');
    else if (window.showToast) window.showToast("Navigating to Access Control & Roles...");
};

window.openScViewAuditLogs = function() {
    if (window.switchAdminView) window.switchAdminView('audit-logs');
    else if (window.showToast) window.showToast("Navigating to System Audit Logs...");
};

window.runScVulnerabilityScan = function() {
    if (window.showToast) window.showToast("Running vulnerability dependency and endpoint scan...", "info");
    else alert("Running vulnerability dependency and endpoint scan...");
};

window.viewAllScRecommendations = function() {
    if (window.showToast) window.showToast("Opening all 12 Security Recommendations & Hardening Guides...");
    else alert("Opening all 12 Security Recommendations & Hardening Guides...");
};
if (typeof window.loadSecurityView === 'function') {
    window.ensureSecurityViewLoaded = window.loadSecurityView;
}