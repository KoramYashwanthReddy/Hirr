// ==================================================
// COMPANY OWNER SUPPORT TICKETS JS — STITCH SAAS
// Location: company-owner/tickets/tickets.js
// ==================================================

import { ticketsApi } from './tickets.api.js';

// Pre-configured rich ticket details map for 6 rows
const TICKETS_DATA_MAP = {
    "1": {
        code: "TCK-8921",
        status: "● In Progress",
        statusColor: "blue",
        title: "Domain DNS verification assistance",
        sub: "Configuring CNAME & SSL cert for careers.hirrapp.com",
        category: "Verification",
        catColor: "blue",
        priority: "↑ High Priority",
        prioColor: "red",
        reqAvatar: "AR",
        reqAvatarColor: "blue",
        reqName: "Ananya Rao",
        reqRole: "VP Engineering",
        suppAvatar: "SE",
        suppAvatarColor: "green",
        suppName: "Support Tier-3",
        suppRole: "Assigned · L3 Lead",
        slaSub: "3h 42m remaining · 98% resolution velocity",
        slaTag: "ON TRACK",
        slaTagColor: "green",
        desc: "“We are in the process of pointing our custom subdomain <code>careers.hirrapp.com</code> to the HirrApp production cluster. We have added the initial CNAME records but are seeing intermittent SSL handshake failures on European edge points. Need verification of TXT records for cert issuance.”",
        timeline: [
            { avatar: "AR", avatarColor: "blue", title: "Ananya Rao created this ticket", time: "10:14 AM", sub: "Ticket initiated via Acme Global HQ portal" },
            { avatar: "SE", avatarColor: "green", title: "Support Engineering acknowledged", time: "10:28 AM", sub: "Escalated to Tier-3 Cloud Operations team" },
            { avatar: "RS", avatarColor: "dark", title: "Rohit Singh commented", time: "11:02 AM", comment: "“CNAME propagation has been verified from our Frankfurt & Singapore nameservers. Ready for validation.”" },
            { avatar: "SE", avatarColor: "green", title: "Support attached configuration guide", time: "11:45 AM", file: "dns_records_template_v2.pdf", size: "240 KB" }
        ]
    },
    "2": {
        code: "TCK-8910",
        status: "Open",
        statusColor: "gray",
        title: "Invoice tax credit adjustment",
        sub: "Requesting tax credit adjustment for Q3 billing cycle invoice",
        category: "Billing",
        catColor: "gray",
        priority: "Medium Priority",
        prioColor: "yellow",
        reqAvatar: "BR",
        reqAvatarColor: "dark",
        reqName: "Bhopal R.",
        reqRole: "Company Owner",
        suppAvatar: "BS",
        suppAvatarColor: "blue",
        suppName: "Billing Specialist",
        suppRole: "Assigned · Finance Team",
        slaSub: "12h 10m remaining · Standard SLA",
        slaTag: "ON TRACK",
        slaTagColor: "green",
        desc: "“Requesting a tax exemption certificate adjustment for our annual Enterprise Pro subscription renewal invoice #INV-9021. Please issue updated tax credit statement.”",
        timeline: [
            { avatar: "BR", avatarColor: "dark", title: "Bhopal R. created this ticket", time: "09:30 AM", sub: "Submitted via Billing portal" },
            { avatar: "BS", avatarColor: "blue", title: "Billing Support assigned", time: "09:45 AM", sub: "Reviewing tax exemption tax ID submission" }
        ]
    },
    "3": {
        code: "TCK-8904",
        status: "Open",
        statusColor: "gray",
        title: "Add new hiring manager permissions",
        sub: "Request to add hiring manager role for new Engineering directors",
        category: "Account & Access",
        catColor: "dark",
        priority: "Low Priority",
        prioColor: "gray",
        reqAvatar: "SJ",
        reqAvatarColor: "purple",
        reqName: "Sarah Jenkins",
        reqRole: "Recruiter",
        suppAvatar: "AS",
        suppAvatarColor: "blue",
        suppName: "Access Support",
        suppRole: "Assigned · Admin Team",
        slaSub: "24h 00m remaining",
        slaTag: "ON TRACK",
        slaTagColor: "green",
        desc: "“Please grant hiring manager access to candidate pipelines for our 2 new engineering directors (m.chang@company.com and r.verma@company.com).”",
        timeline: [
            { avatar: "SJ", avatarColor: "purple", title: "Sarah Jenkins submitted request", time: "08:15 AM", sub: "Access permissions request" }
        ]
    },
    "4": {
        code: "TCK-8898",
        status: "● In Progress",
        statusColor: "blue",
        title: "SSO configuration issue (Okta / SAML)",
        sub: "Unable to login via SSO for some Austin engineering members",
        category: "Technical",
        catColor: "purple",
        priority: "↑ High Priority",
        prioColor: "red",
        reqAvatar: "MC",
        reqAvatarColor: "blue",
        reqName: "Michael Chang",
        reqRole: "Hiring Manager",
        suppAvatar: "SE",
        suppAvatarColor: "green",
        suppName: "Support Tier-3",
        suppRole: "Assigned · Identity Team",
        slaSub: "1h 15m remaining · High Priority SLA",
        slaTag: "ATTENTION",
        slaTagColor: "red",
        desc: "“SAML assertion attributes mapping error occurring during Okta SSO authentication for remote Austin engineers.”",
        timeline: [
            { avatar: "MC", avatarColor: "blue", title: "Michael Chang reported SSO failure", time: "Yesterday", sub: "Okta SAML 2.0 gateway error" }
        ]
    },
    "5": {
        code: "TCK-8887",
        status: "Open",
        statusColor: "gray",
        title: "Increase concurrent job posting limit",
        sub: "Need to increase concurrent active job limits to 35 for upcoming hiring sprint",
        category: "Subscription",
        catColor: "orange",
        priority: "Medium Priority",
        prioColor: "yellow",
        reqAvatar: "BR",
        reqAvatarColor: "dark",
        reqName: "Bhopal R.",
        reqRole: "Company Owner",
        suppAvatar: "AM",
        suppAvatarColor: "purple",
        suppName: "Account Mgr",
        suppRole: "Assigned · Success Lead",
        slaSub: "6h 30m remaining",
        slaTag: "ON TRACK",
        slaTagColor: "green",
        desc: "“Our current active job quota is 25. We are expanding hiring across 3 departments and need temporary quota elevation to 35 active jobs.”",
        timeline: [
            { avatar: "BR", avatarColor: "dark", title: "Bhopal R. requested quota upgrade", time: "Sep 25", sub: "Enterprise quota extension" }
        ]
    },
    "6": {
        code: "TCK-8875",
        status: "✓ Resolved",
        statusColor: "green",
        title: "Analytics raw data export request",
        sub: "Need monthly candidate velocity dataset for executive reporting",
        category: "Analytics",
        catColor: "green",
        priority: "Low Priority",
        prioColor: "gray",
        reqAvatar: "AV",
        reqAvatarColor: "dark",
        reqName: "Amit Verma",
        reqRole: "Data Director",
        suppAvatar: "DA",
        suppAvatarColor: "green",
        suppName: "Data Analytics",
        suppRole: "Resolved · Data Team",
        slaSub: "Completed in 42m",
        slaTag: "RESOLVED",
        slaTagColor: "green",
        desc: "“Raw CSV export of hiring velocity metrics generated and sent to executive data warehouse.”",
        timeline: [
            { avatar: "AV", avatarColor: "dark", title: "Amit Verma requested data export", time: "Sep 24", sub: "Completed and delivered" }
        ]
    }
};

// ==================================================
// INITIALIZATION
// ==================================================
export async function initTickets() {
    setupStatusTabs();
    setupEventListeners();
    bindTicketRowClicks();
    bindReplySubmit();
    await loadTickets();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initTickets);
} else {
    initTickets();
}

// ==================================================
// STATUS TABS & FILTERING
// ==================================================
function setupStatusTabs() {
    const tabs = document.querySelectorAll('#co-ticket-tabs .co-tab-btn');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
            filterTickets();
        });
    });
}

function setupEventListeners() {
    // Search input
    const searchInput = document.getElementById('co-ticket-search');
    if (searchInput) searchInput.addEventListener('input', filterTickets);

    // Dropdowns
    const catFilter = document.getElementById('co-filter-category');
    if (catFilter) catFilter.addEventListener('change', filterTickets);

    const statusFilter = document.getElementById('co-filter-status');
    if (statusFilter) statusFilter.addEventListener('change', filterTickets);

    const prioFilter = document.getElementById('co-filter-priority');
    if (prioFilter) prioFilter.addEventListener('change', filterTickets);

    // Close panel button
    const closeBtn = document.getElementById('co-btn-close-ticket-panel');
    if (closeBtn) {
        closeBtn.addEventListener('click', () => {
            const panel = document.getElementById('co-ticket-details-panel');
            if (panel) panel.classList.add('hidden');
            document.querySelectorAll('.co-ticket-row').forEach(r => r.classList.remove('active'));
        });
    }

    // Open new ticket button
    const createBtn = document.getElementById('co-btn-create-ticket');
    if (createBtn) {
        createBtn.addEventListener('click', () => {
            const subject = prompt('Enter ticket subject:');
            if (subject) {
                alert(`Ticket "${subject}" created successfully! Support team assigned.`);
            }
        });
    }
}

function filterTickets() {
    const query = (document.getElementById('co-ticket-search')?.value || '').toLowerCase().trim();
    const catVal = (document.getElementById('co-filter-category')?.value || '').toLowerCase().trim();
    const statusVal = (document.getElementById('co-filter-status')?.value || '').toLowerCase().trim();
    const prioVal = (document.getElementById('co-filter-priority')?.value || '').toLowerCase().trim();

    const activeTab = document.querySelector('#co-ticket-tabs .co-tab-btn.active')?.getAttribute('data-tab') || 'all';

    const rows = document.querySelectorAll('#co-tickets-tbody tr');
    let visibleCount = 0;

    rows.forEach(row => {
        const text = row.innerText.toLowerCase();

        const matchesQuery = !query || text.includes(query);
        const matchesCat = !catVal || text.includes(catVal);
        const matchesStatus = !statusVal || text.includes(statusVal);
        const matchesPrio = !prioVal || text.includes(prioVal);

        let matchesTab = true;
        if (activeTab === 'open') matchesTab = text.includes('open') || text.includes('in progress');
        else if (activeTab === 'waiting') matchesTab = text.includes('waiting');
        else if (activeTab === 'resolved') matchesTab = text.includes('resolved');
        else if (activeTab === 'closed') matchesTab = text.includes('closed');

        if (matchesQuery && matchesCat && matchesStatus && matchesPrio && matchesTab) {
            row.style.display = '';
            visibleCount++;
        } else {
            row.style.display = 'none';
        }
    });

    const pagInfo = document.querySelector('.co-pag-info');
    if (pagInfo) {
        pagInfo.innerHTML = `Showing <span class="co-pag-highlight">1–${visibleCount}</span> of <span class="co-pag-highlight">24</span> tickets`;
    }
}

// ==================================================
// ROW SELECTION & PANEL POPULATION
// ==================================================
function bindTicketRowClicks() {
    const tbody = document.getElementById('co-tickets-tbody');
    if (!tbody) return;

    tbody.addEventListener('click', (e) => {
        const row = e.target.closest('.co-ticket-row');
        if (!row) return;

        const ticketId = row.getAttribute('data-ticket-id');
        selectTicketRow(row, ticketId);
    });
}

function selectTicketRow(row, ticketId) {
    document.querySelectorAll('.co-ticket-row').forEach(r => r.classList.remove('active'));
    if (row) row.classList.add('active');

    const panel = document.getElementById('co-ticket-details-panel');
    if (panel) panel.classList.remove('hidden');

    const data = TICKETS_DATA_MAP[ticketId];
    if (!data) return;

    // Code & Status
    const codeEl = document.getElementById('co-td-code');
    if (codeEl) codeEl.innerText = data.code;

    const statusEl = document.getElementById('co-td-status');
    if (statusEl) {
        statusEl.className = `co-status-pill ${data.statusColor}`;
        statusEl.innerText = data.status;
    }

    // Title & Subtitle
    const titleEl = document.getElementById('co-td-title');
    if (titleEl) titleEl.innerText = data.title;

    const subEl = document.getElementById('co-td-sub');
    if (subEl) subEl.innerText = data.sub;

    // Category & Priority
    const catEl = document.getElementById('co-td-cat');
    if (catEl) {
        catEl.className = `co-cat-badge ${data.catColor}`;
        catEl.innerText = data.category;
    }

    const prioEl = document.getElementById('co-td-prio');
    if (prioEl) {
        prioEl.className = `co-prio-badge ${data.prioColor}`;
        prioEl.innerText = data.priority;
    }

    // Requester & Support
    const reqAvatar = document.getElementById('co-td-req-avatar');
    if (reqAvatar) {
        reqAvatar.className = `co-avatar ${data.reqAvatarColor}`;
        reqAvatar.innerText = data.reqAvatar;
    }
    const reqName = document.getElementById('co-td-req-name');
    if (reqName) reqName.innerText = data.reqName;
    const reqRole = document.getElementById('co-td-req-role');
    if (reqRole) reqRole.innerText = data.reqRole;

    const suppAvatar = document.getElementById('co-td-supp-avatar');
    if (suppAvatar) {
        suppAvatar.className = `co-avatar ${data.suppAvatarColor}`;
        suppAvatar.innerText = data.suppAvatar;
    }
    const suppName = document.getElementById('co-td-supp-name');
    if (suppName) suppName.innerText = data.suppName;
    const suppRole = document.getElementById('co-td-supp-role');
    if (suppRole) suppRole.innerText = data.suppRole;

    // SLA & Description
    const slaSub = document.getElementById('co-td-sla-sub');
    if (slaSub) slaSub.innerText = data.slaSub;

    const descBox = document.getElementById('co-td-desc-box');
    if (descBox) descBox.innerHTML = data.desc;

    // Activity Timeline Feed
    renderTimelineFeed(data.timeline);
}

function renderTimelineFeed(timeline) {
    const feed = document.getElementById('co-act-timeline');
    if (!feed || !timeline) return;

    feed.innerHTML = timeline.map(item => `
        <div class="co-act-item">
            <div class="co-avatar ${item.avatarColor}">${item.avatar}</div>
            <div class="co-act-content">
                <div class="co-act-top">
                    <span class="title">${item.title}</span>
                    <span class="time">${item.time}</span>
                </div>
                ${item.sub ? `<span class="sub">${item.sub}</span>` : ''}
                ${item.comment ? `<div class="co-act-comment-box">${item.comment}</div>` : ''}
                ${item.file ? `
                    <div class="co-file-card">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                        <span class="filename">${item.file}</span>
                        <span class="size">${item.size}</span>
                        <button type="button" class="co-btn-file-dl">
                            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                        </button>
                    </div>
                ` : ''}
            </div>
        </div>
    `).join('');
}

// ==================================================
// REPLY / COMMENT SUBMISSION
// ==================================================
function bindReplySubmit() {
    const sendBtn = document.getElementById('co-btn-send-reply');
    const replyInput = document.getElementById('co-reply-input');

    const handleSend = () => {
        const val = replyInput?.value.trim();
        if (!val) return;

        const feed = document.getElementById('co-act-timeline');
        if (feed) {
            const newItem = document.createElement('div');
            newItem.className = 'co-act-item';
            newItem.innerHTML = `
                <div class="co-avatar dark">BR</div>
                <div class="co-act-content">
                    <div class="co-act-top">
                        <span class="title">Bhopal R. (Company Owner)</span>
                        <span class="time">Just now</span>
                    </div>
                    <div class="co-act-comment-box">${val}</div>
                </div>
            `;
            feed.appendChild(newItem);
        }

        if (replyInput) replyInput.value = '';
    };

    if (sendBtn) sendBtn.addEventListener('click', handleSend);
    if (replyInput) {
        replyInput.addEventListener('keydown', (e) => {
            if (e.key === 'Enter' && (e.ctrlKey || e.metaKey)) {
                handleSend();
            }
        });
    }
}

// ==================================================
// BACKEND API INTEGRATION
// ==================================================
async function loadTickets() {
    try {
        const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        let companyId = null;
        if (userStr) {
            const user = JSON.parse(userStr);
            companyId = user.companyId || user.company_id;
        }

        if (companyId) {
            const res = await ticketsApi.getTickets(companyId);
            if (res && res.data && res.data.length > 0) {
                console.log('Loaded backend support tickets:', res.data.length);
            }
        }
    } catch (e) {
        console.warn('Using standard system tickets timeline.');
    }
}
