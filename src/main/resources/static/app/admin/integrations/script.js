/* ==========================================================================
   INTEGRATIONS VIEW ES MODULE (.it-*)
   ========================================================================== */
import { adminIntegrationsApi } from './api.js';

let isIntegrationsTemplateLoaded = false;

export async function ensureIntegrationsViewLoaded() {
    const viewContainer = document.getElementById('view-integrations');
    if (!viewContainer) return;
    if (!viewContainer.children || viewContainer.children.length === 0) {
        const paths = [
            'integrations/index.html',
            './integrations/index.html',
            'admin/integrations/index.html',
            '/app/admin/integrations/index.html',
            'integrations/integrations.html',
            './integrations/integrations.html',
            'admin/integrations/integrations.html',
            '/integrations/integrations.html',
            '/app/admin/integrations/integrations.html'
        ];
        for (const p of paths) {
            try {
                const res = await fetch(p).catch(() => null);
                if (res && res.ok) {
                    const html = await res.text();
                    if (html && html.trim().length > 0) {
                        const parser = new DOMParser();
                        const doc = parser.parseFromString(html, 'text/html');
                        const targetEl = doc.querySelector('#view-integrations');
                        viewContainer.innerHTML = targetEl ? targetEl.innerHTML : html;
                        break;
                    }
                }
            } catch(e) {}
        }
    }
    if (typeof initIntegrationsViewContent === 'function') { try { initIntegrationsViewContent(); } catch(e) { console.warn('integrations init error:', e); } }

}
window.ensureIntegrationsViewLoaded = ensureIntegrationsViewLoaded;

export function loadIntegrationsView() {
    ensureIntegrationsViewLoaded().then(() => {
        const modal = document.getElementById('it-modal-view-integration');
        if (modal) modal.style.display = 'none';
    });
}

window.loadIntegrationsView = loadIntegrationsView;
window.ensureIntegrationsViewLoaded = ensureIntegrationsViewLoaded;

/* INTEGRATIONS VIEW (.it-*) LOGIC
   ========================================== */
const sampleItIntegrations = [
    {
        id: "slack",
        name: "Slack",
        sub: "Team communication and notifications",
        description: "Send notifications to your team channels for important events and updates.",
        category: "communication",
        status: "connected",
        statusLabel: "Connected",
        connectedOn: "Aug 12, 2024, 10:30 AM",
        lastSynced: "Oct 16, 2024, 2:15 PM",
        connectedBy: "Koram Charanya",
        workspace: "Hyrr Workspace",
        features: [
            "Send application notifications",
            "Interview reminders",
            "User activity alerts",
            "Custom channel mappings"
        ],
        iconSvg: `<svg width="28" height="28" viewBox="0 0 24 24" fill="none"><path d="M6 15a2.5 2.5 0 1 0 2.5 2.5V15H6zM6 8.5a2.5 2.5 0 1 0 0 5H8.5V8.5H6zM15.5 6a2.5 2.5 0 1 0-2.5 2.5H15.5V6zM8.5 6a2.5 2.5 0 1 0-5 0V8.5H8.5V6zM18 9.5a2.5 2.5 0 1 0 0-5H15.5v5H18zM18 15.5a2.5 2.5 0 1 0 2.5-2.5H18v2.5zM9.5 18a2.5 2.5 0 1 0 2.5-2.5V18H9.5zM15.5 18a2.5 2.5 0 1 0 5 0v-2.5H15.5V18z" fill="#E01E5A"/></svg>`
    },
    {
        id: "gmail",
        name: "Gmail",
        sub: "Send emails and notifications",
        description: "Dispatch transactional emails, candidate invites, and stage update notifications via Google Workspace.",
        category: "communication",
        status: "connected",
        statusLabel: "Connected",
        connectedOn: "Jul 20, 2024, 09:15 AM",
        lastSynced: "Oct 16, 2024, 01:40 PM",
        connectedBy: "Koram Charanya",
        workspace: "Hyrr Workspace",
        features: [
            "Automated email dispatch",
            "Custom sender signatures",
            "Delivery tracking",
            "BCC archive audit"
        ],
        iconSvg: `<svg width="28" height="28" viewBox="0 0 24 24" fill="none"><path d="M20 4H4c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2z" fill="#EA4335"/><path d="M20 6l-8 5-8-5" stroke="#FFFFFF" stroke-width="2"/></svg>`
    },
    {
        id: "gcal",
        name: "Google Calendar",
        sub: "Sync interviews and events",
        description: "Automatically schedule and create Google Meet links for candidate interviews.",
        category: "calendar",
        status: "connected",
        statusLabel: "Connected",
        connectedOn: "Jun 15, 2024, 11:00 AM",
        lastSynced: "Oct 16, 2024, 02:00 PM",
        connectedBy: "Koram Charanya",
        workspace: "Hyrr Workspace",
        features: [
            "2-way calendar sync",
            "Auto Google Meet link generation",
            "Conflict resolution",
            "Timezone conversion"
        ],
        iconSvg: `<svg width="28" height="28" viewBox="0 0 24 24" fill="none"><rect x="3" y="4" width="18" height="18" rx="2" fill="#4285F4"/><path d="M16 2v4M8 2v4M3 10h18" stroke="#FFFFFF" stroke-width="2"/><text x="8" y="18" fill="#FFFFFF" font-size="9" font-weight="bold">31</text></svg>`
    },
    {
        id: "teams",
        name: "Microsoft Teams",
        sub: "Collaboration and meeting integration",
        description: "Integrate Microsoft Teams meetings for interviews and channel notifications.",
        category: "communication",
        status: "connected",
        statusLabel: "Connected",
        connectedOn: "Aug 01, 2024, 02:30 PM",
        lastSynced: "Oct 15, 2024, 04:20 PM",
        connectedBy: "Koram Charanya",
        workspace: "Hyrr Workspace",
        features: [
            "Teams Video Meetings",
            "Channel event webhooks",
            "Adaptive Cards integration"
        ],
        iconSvg: `<svg width="28" height="28" viewBox="0 0 24 24" fill="none"><rect width="24" height="24" rx="4" fill="#6264A7"/><path d="M12.5 12h7a1.5 1.5 0 0 0 1.5-1.5v-4A1.5 1.5 0 0 0 19.5 5h-7A1.5 1.5 0 0 0 11 6.5v4a1.5 1.5 0 0 0 1.5 1.5z" fill="#FFFFFF"/><path d="M5.5 19h7a1.5 1.5 0 0 0 1.5-1.5v-6A1.5 1.5 0 0 0 12.5 10h-7A1.5 1.5 0 0 0 4 11.5v6A1.5 1.5 0 0 0 5.5 19z" fill="#FFFFFF"/></svg>`
    },
    {
        id: "zoom",
        name: "Zoom",
        sub: "Video interviews and meetings",
        description: "Generate Zoom meeting rooms automatically when interviews are confirmed.",
        category: "communication",
        status: "connected",
        statusLabel: "Connected",
        connectedOn: "May 10, 2024, 03:00 PM",
        lastSynced: "Oct 16, 2024, 11:10 AM",
        connectedBy: "Koram Charanya",
        workspace: "Hyrr Workspace",
        features: [
            "Auto Zoom Link Creation",
            "Cloud Recording Links",
            "Waiting Room Enforcer"
        ],
        iconSvg: `<svg width="28" height="28" viewBox="0 0 24 24" fill="none"><rect width="24" height="24" rx="4" fill="#2D8CFF"/><path d="M4.5 7.5h9a1.5 1.5 0 0 1 1.5 1.5v6a1.5 1.5 0 0 1-1.5 1.5h-9A1.5 1.5 0 0 1 3 15V9a1.5 1.5 0 0 1 1.5-1.5z" fill="#FFFFFF"/><path d="M16.5 10.5l4-2.5v8l-4-2.5v-3z" fill="#FFFFFF"/></svg>`
    },
    {
        id: "jira",
        name: "Jira",
        sub: "Issue tracking and project management",
        description: "Link hiring tasks, bug reports, and candidate evaluations with Jira tickets.",
        category: "productivity",
        status: "disconnected",
        statusLabel: "Not Connected",
        connectedOn: "—",
        lastSynced: "—",
        connectedBy: "—",
        workspace: "—",
        features: [
            "2-way ticket syncing",
            "Custom field mapping",
            "Sprint tracking"
        ],
        iconSvg: `<svg width="28" height="28" viewBox="0 0 24 24" fill="none"><path d="M11.53 2L2 11.53l9.53 9.53 9.53-9.53L11.53 2z" fill="#0052CC"/></svg>`
    },
    {
        id: "salesforce",
        name: "Salesforce",
        sub: "CRM and customer data sync",
        description: "Synchronize client and candidate contact details directly with Salesforce CRM.",
        category: "crm",
        status: "disconnected",
        statusLabel: "Not Connected",
        connectedOn: "—",
        lastSynced: "—",
        connectedBy: "—",
        workspace: "—",
        features: [
            "Lead generation mapping",
            "Contact & Account sync",
            "Pipeline stage triggers"
        ],
        iconSvg: `<svg width="28" height="28" viewBox="0 0 24 24" fill="none"><path d="M19.35 10.04A7.49 7.49 0 0 0 12 4C9.11 4 6.6 5.64 5.35 8.04A5.994 5.994 0 0 0 0 14c0 3.31 2.69 6 6 6h13c2.76 0 5-2.24 5-5 0-2.64-2.05-4.78-4.65-4.96z" fill="#00A1E0"/></svg>`
    },
    {
        id: "workday",
        name: "Workday",
        sub: "HR and employee data",
        description: "Sync HR workforce data, employee onboarding, and payroll details with Workday.",
        category: "hr",
        status: "disconnected",
        statusLabel: "Not Connected",
        connectedOn: "—",
        lastSynced: "—",
        connectedBy: "—",
        workspace: "—",
        features: [
            "Employee master sync",
            "Onboarding data transfer",
            "Compensation record export"
        ],
        iconSvg: `<svg width="28" height="28" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="#0855A2" stroke-width="2.5"/><path d="M6 15l3-6 3 6 3-6 3 6" stroke="#E28628" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>`
    },
    {
        id: "zapier",
        name: "Zapier",
        sub: "Automate workflows",
        description: "Connect Hyrr to 5,000+ apps via automated Zapier triggers and actions.",
        category: "automation",
        status: "connected",
        statusLabel: "Connected",
        connectedOn: "Sep 01, 2024, 04:15 PM",
        lastSynced: "Oct 16, 2024, 01:00 PM",
        connectedBy: "Koram Charanya",
        workspace: "Hyrr Workspace",
        features: [
            "Multi-step Zaps",
            "Webhook triggers",
            "Custom payload mapper"
        ],
        iconSvg: `<svg width="28" height="28" viewBox="0 0 24 24" fill="none"><path d="M12 2v20M2 12h20M4.93 4.93l14.14 14.14M4.93 19.07L19.07 4.93" stroke="#FF4F00" stroke-width="3" stroke-linecap="round"/></svg>`
    },
    {
        id: "webhooks",
        name: "Webhooks",
        sub: "Custom API webhooks",
        description: "Configure custom HTTP POST webhook endpoints for real-time recruitment event notifications.",
        category: "developer",
        status: "connected",
        statusLabel: "Connected",
        connectedOn: "Aug 25, 2024, 01:20 PM",
        lastSynced: "Oct 16, 2024, 02:10 PM",
        connectedBy: "Koram Charanya",
        workspace: "Hyrr Workspace",
        features: [
            "HMAC SHA-256 Signature verification",
            "Retry policy configuration",
            "Event payload log"
        ],
        iconSvg: `<svg width="28" height="28" viewBox="0 0 24 24" fill="none"><circle cx="18" cy="5" r="3" fill="#E11D48"/><circle cx="6" cy="12" r="3" fill="#E11D48"/><circle cx="18" cy="19" r="3" fill="#E11D48"/><line x1="8.59" y1="13.51" x2="15.42" y2="17.49" stroke="#E11D48" stroke-width="2"/><line x1="15.41" y1="6.51" x2="8.59" y2="10.49" stroke="#E11D48" stroke-width="2"/></svg>`
    },
    {
        id: "openai",
        name: "OpenAI",
        sub: "AI-powered capabilities",
        description: "Power AI candidate resume screening, automated feedback generation, and interview question suggestions.",
        category: "developer",
        status: "disconnected",
        statusLabel: "Not Connected",
        connectedOn: "—",
        lastSynced: "—",
        connectedBy: "—",
        workspace: "—",
        features: [
            "GPT-4o API integration",
            "Custom prompt templates",
            "Token usage analytics"
        ],
        iconSvg: `<svg width="28" height="28" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="9" stroke="#10A37F" stroke-width="2"/><path d="M12 6v12M6 12h12" stroke="#10A37F" stroke-width="2"/></svg>`
    },
    {
        id: "custom-api",
        name: "Custom API",
        sub: "Build custom integrations",
        description: "Build internal enterprise integrations using Hyrr REST API and OAuth 2.0 Client Credentials.",
        category: "developer",
        status: "disconnected",
        statusLabel: "Not Connected",
        connectedOn: "—",
        lastSynced: "—",
        connectedBy: "—",
        workspace: "—",
        features: [
            "OAuth 2.0 authentication",
            "Rate limit customization",
            "Full API endpoint access"
        ],
        iconSvg: `<svg width="28" height="28" viewBox="0 0 24 24" fill="none"><polyline points="16 18 22 12 16 6" stroke="#2563EB" stroke-width="2"/><polyline points="8 6 2 12 8 18" stroke="#2563EB" stroke-width="2"/></svg>`
    }
];

let activeItId = "slack";

window.loadIntegrationsView = function() {
    const modal = document.getElementById('it-modal-view-integration');
    if (modal) modal.style.display = 'none';
};

window.selectItCard = function(id) {
    if (id) activeItId = id;
    const cards = document.querySelectorAll('#it-cards-container .it-card');
    cards.forEach(c => {
        if (c.getAttribute('data-id') === id) {
            c.classList.add('active');
        } else {
            c.classList.remove('active');
        }
    });
};

window.openItViewIntegrationModal = function(id) {
    if (!id) id = activeItId;
    activeItId = id;

    const cards = document.querySelectorAll('#it-cards-container .it-card');
    cards.forEach(c => {
        if (c.getAttribute('data-id') === id) {
            c.classList.add('active');
        } else {
            c.classList.remove('active');
        }
    });

    const item = sampleItIntegrations.find(i => i.id === id);
    if (!item) return;

    // Update Modal Header
    const iconEl = document.getElementById('pop-it-icon');
    if (iconEl) iconEl.innerHTML = item.iconSvg;

    const titleEl = document.getElementById('pop-it-title');
    if (titleEl) titleEl.textContent = item.name;

    const subEl = document.getElementById('pop-it-sub');
    if (subEl) subEl.textContent = item.sub;

    const statusPill = document.getElementById('pop-it-status-pill');
    if (statusPill) {
        statusPill.className = `it-status-pill ${item.status}`;
        statusPill.innerHTML = `<span class="it-status-dot"></span>${item.statusLabel}`;
    }

    // Update Info Table
    const nameVal = document.getElementById('pop-it-name');
    if (nameVal) nameVal.textContent = item.name;

    const descVal = document.getElementById('pop-it-desc');
    if (descVal) descVal.textContent = item.description;

    const catVal = document.getElementById('pop-it-cat');
    if (catVal) catVal.textContent = item.category.toUpperCase();

    const statusVal = document.getElementById('pop-it-status-val');
    if (statusVal) {
        statusVal.textContent = item.statusLabel;
        statusVal.className = `val bold ${item.status === 'connected' ? 'green' : ''}`;
    }

    const connOnVal = document.getElementById('pop-it-connected-on');
    if (connOnVal) connOnVal.textContent = item.connectedOn;

    const syncVal = document.getElementById('pop-it-last-synced');
    if (syncVal) syncVal.textContent = item.lastSynced;

    const connByVal = document.getElementById('pop-it-connected-by');
    if (connByVal) connByVal.textContent = item.connectedBy;

    const wsVal = document.getElementById('pop-it-workspace');
    if (wsVal) wsVal.textContent = item.workspace;

    // Update Features List
    const featContainer = document.getElementById('pop-it-features');
    if (featContainer && item.features) {
        featContainer.innerHTML = item.features.map(f => `
            <div class="it-feat-item">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#10B981" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                <span>${f}</span>
            </div>
        `).join('');
    }

    // Update Action Buttons State
    const disconnectBtn = document.getElementById('pop-btn-it-disconnect');
    if (disconnectBtn) {
        disconnectBtn.onclick = () => window.disconnectIt(item.id);
        if (item.status === 'disconnected') {
            disconnectBtn.style.display = 'none';
        } else {
            disconnectBtn.style.display = 'inline-flex';
        }
    }

    const configBtn = document.getElementById('pop-btn-it-reconfigure');
    if (configBtn) {
        configBtn.onclick = () => item.status === 'connected' ? window.openItConfig(item.id) : window.connectIt(item.id);
        configBtn.innerHTML = item.status === 'connected' ? 
            `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg> Reconfigure` :
            `Connect ${item.name}`;
    }

    const modal = document.getElementById('it-modal-view-integration');
    if (modal) modal.style.display = 'flex';
};

window.closeItViewIntegrationModal = function() {
    const modal = document.getElementById('it-modal-view-integration');
    if (modal) modal.style.display = 'none';
};

window.switchItTab = function(btn, tabType) {
    const tabs = document.querySelectorAll('.it-tabs-bar .it-tab');
    tabs.forEach(t => t.classList.remove('active'));
    if (btn) btn.classList.add('active');

    const cards = document.querySelectorAll('#it-cards-container .it-card');
    cards.forEach(c => {
        const st = c.getAttribute('data-status');
        if (tabType === 'all') {
            c.style.display = 'flex';
        } else if (tabType === 'connected') {
            c.style.display = st === 'connected' ? 'flex' : 'none';
        } else if (tabType === 'available') {
            c.style.display = st === 'disconnected' ? 'flex' : 'none';
        } else {
            c.style.display = 'flex';
        }
    });

    if (window.showToast) window.showToast(`Showing ${tabType} integrations`);
};

window.switchItSubTab = function(btn, subTabName) {
    const subTabs = document.querySelectorAll('.it-sub-tabs .it-sub-tab');
    subTabs.forEach(t => t.classList.remove('active'));
    if (btn) btn.classList.add('active');

    if (window.showToast) window.showToast(`Viewing ${subTabName} section`);
};

window.filterItGrid = function() {
    const searchVal = (document.getElementById('it-search-input')?.value || '').toLowerCase();
    const catVal = (document.getElementById('it-filter-category')?.value || 'all').toLowerCase();

    const cards = document.querySelectorAll('#it-cards-container .it-card');
    cards.forEach(c => {
        const id = c.getAttribute('data-id');
        const cat = c.getAttribute('data-category');
        const item = sampleItIntegrations.find(i => i.id === id);

        const matchesSearch = !searchVal || 
            (item && (item.name.toLowerCase().includes(searchVal) || item.sub.toLowerCase().includes(searchVal)));
        const matchesCat = catVal === 'all' || cat === catVal;

        if (matchesSearch && matchesCat) {
            c.style.display = 'flex';
        } else {
            c.style.display = 'none';
        }
    });
};

window.openItApiKeysModal = function() {
    if (window.showToast) window.showToast("Opening API Keys management modal...");
    else alert("Opening API Keys management modal...");
};

window.openItAddModal = function() {
    if (window.showToast) window.showToast("Opening Add New Integration gallery...");
    else alert("Opening Add New Integration gallery...");
};

window.connectIt = function(id) {
    const item = sampleItIntegrations.find(i => i.id === id);
    if (item) {
        item.status = "connected";
        item.statusLabel = "Connected";
        item.connectedOn = new Date().toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
        item.lastSynced = "Just now";
        item.connectedBy = "Koram Charanya";
        item.workspace = "Hyrr Workspace";

        const card = document.querySelector(`.it-card[data-id="${id}"]`);
        if (card) {
            card.setAttribute('data-status', 'connected');
            const footer = card.querySelector('.it-card-footer');
            if (footer) {
                footer.innerHTML = `
                    <span class="it-status-pill connected"><span class="it-status-dot"></span>Connected</span>
                    <button type="button" class="it-card-action-btn" onclick="event.stopPropagation(); window.openItConfig('${id}')">
                        <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
                        Configure
                    </button>
                `;
            }
        }
        window.selectItCard(id);
    }
    if (window.showToast) window.showToast(`Successfully connected ${item ? item.name : id}!`, "success");
};

window.disconnectIt = function(id) {
    const item = sampleItIntegrations.find(i => i.id === id);
    if (item) {
        item.status = "disconnected";
        item.statusLabel = "Not Connected";
        item.connectedOn = "—";
        item.lastSynced = "—";
        item.connectedBy = "—";
        item.workspace = "—";

        const card = document.querySelector(`.it-card[data-id="${id}"]`);
        if (card) {
            card.setAttribute('data-status', 'disconnected');
            const footer = card.querySelector('.it-card-footer');
            if (footer) {
                footer.innerHTML = `
                    <span class="it-status-pill disconnected"><span class="it-status-dot"></span>Not Connected</span>
                    <button type="button" class="it-card-connect-btn" onclick="event.stopPropagation(); window.connectIt('${id}')">Connect</button>
                `;
            }
        }
        window.selectItCard(id);
    }
    if (window.showToast) window.showToast(`Disconnected ${item ? item.name : id}.`, "info");
};

window.openItConfig = function(id) {
    const item = sampleItIntegrations.find(i => i.id === id);
    if (window.showToast) window.showToast(`Opening configuration settings for ${item ? item.name : id}...`);
};

window.openItMenu = function(id, event) {
    if (event) event.stopPropagation();
    if (window.showToast) window.showToast(`Opening action menu for ${id}...`);
};