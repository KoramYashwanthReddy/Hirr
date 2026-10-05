/* ==========================================================================
   HELP & SUPPORT VIEW ES MODULE (.hs-*)
   ========================================================================== */
import { adminSupportApi } from './api.js';

let isSupportTemplateLoaded = false;

export async function initSupportViewContent() {
    try {
        if (adminSupportApi && typeof adminSupportApi.getSupportTickets === 'function') {
            const apiRes = await adminSupportApi.getSupportTickets();
            if (apiRes && (Array.isArray(apiRes) || apiRes.data)) {
                const rawList = Array.isArray(apiRes) ? apiRes : apiRes.data;
                if (Array.isArray(rawList) && rawList.length > 0) {
                    hsTicketsData = rawList.map((t, index) => ({
                        id: t.id ? (String(t.id).startsWith('#') ? t.id : `#${t.id}`) : `#${1001 - index}`,
                        num: t.num || t.id || (1001 - index),
                        subject: t.subject || t.title || 'Support Ticket Request',
                        category: t.category || 'General',
                        priority: t.priority || 'Medium',
                        status: t.status || 'Open',
                        createdOn: t.createdOn || t.createdAt || '4 Sept 2026',
                        author: t.author || t.userName || 'User',
                        desc: t.description || t.desc || ''
                    }));
                }
            }
        }
    } catch (e) {
        console.warn('Could not fetch support tickets from API:', e);
    }
    if (typeof window.renderHsTicketsTable === 'function') {
        window.renderHsTicketsTable();
    }
}
window.initSupportViewContent = initSupportViewContent;

export async function ensureSupportViewLoaded() {
    const viewContainer = document.getElementById('view-support');
    if (!viewContainer) return;
    if (!viewContainer.children || viewContainer.children.length === 0) {
        const paths = [
            'support/index.html',
            './support/index.html',
            'admin/support/index.html',
            '/app/admin/support/index.html',
            'support/support.html',
            './support/support.html',
            'admin/support/support.html',
            '/support/support.html',
            '/app/admin/support/support.html'
        ];
        for (const p of paths) {
            try {
                const res = await fetch(p).catch(() => null);
                if (res && res.ok) {
                    const html = await res.text();
                    if (html && html.trim().length > 0) {
                        const parser = new DOMParser();
                        const doc = parser.parseFromString(html, 'text/html');
                        const targetEl = doc.querySelector('#view-support');
                        viewContainer.innerHTML = targetEl ? targetEl.innerHTML : html;
                        break;
                    }
                }
            } catch(e) {}
        }
    }
    await initSupportViewContent();
}
window.ensureSupportViewLoaded = ensureSupportViewLoaded;

export async function loadSupportView() {
    await ensureSupportViewLoaded();
    if (typeof window.renderHsTicketsTable === 'function') {
        window.renderHsTicketsTable();
    }
}

window.loadSupportView = loadSupportView;

/* ==========================================================================
   HELP & SUPPORT VIEW LOGIC
   ========================================================================== */
let hsTicketsData = [
    {
        id: '#1001',
        num: 1001,
        subject: 'Unable to schedule interview',
        category: 'Interviews',
        priority: 'High',
        status: 'Open',
        createdOn: '4 Sept 2026 02:15 PM',
        author: 'Priya Patel',
        desc: 'Candidate evaluation link generation failing during interview setup.'
    },
    {
        id: '#1000',
        num: 1000,
        subject: 'API authentication issue',
        category: 'API & Integration',
        priority: 'Medium',
        status: 'In Progress',
        createdOn: '3 Sept 2026 11:40 AM',
        author: 'Rahul Verma',
        desc: 'Bearer token returning 401 Unauthorized for custom webhook endpoint.'
    },
    {
        id: '#0998',
        num: 998,
        subject: 'Role permission update',
        category: 'User Management',
        priority: 'Low',
        status: 'Resolved',
        createdOn: '2 Sept 2026 04:20 PM',
        author: 'Anita Roy',
        desc: 'Need role permission modification for recruiter team member.'
    },
    {
        id: '#0996',
        num: 996,
        subject: 'Automation rule not executing',
        category: 'Automation',
        priority: 'High',
        status: 'Closed',
        createdOn: '1 Sept 2026 09:10 AM',
        author: 'Vikram Singh',
        desc: 'Rule #R-004 trigger event INACTIVITY not firing after 24h.'
    },
    {
        id: '#0995',
        num: 995,
        subject: 'How to import users?',
        category: 'Account & Settings',
        priority: 'Low',
        status: 'Resolved',
        createdOn: '31 Aug 2026 05:30 PM',
        author: 'Koram Charanya',
        desc: 'Guidance requested for CSV batch importing recruiter users.'
    }
];

let hsActiveTicket = null;

window.loadSupportView = loadSupportView;

window.renderHsTicketsTable = function(dataArr) {
    const tbody = document.getElementById('hs-tickets-table-body');
    if (!tbody) return;

    const tickets = dataArr || hsTicketsData;

    if (!tickets || tickets.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="7" style="text-align: center; padding: 24px; color: #94a3b8;">
                    No support tickets found.
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = tickets.map(t => {
        let prioClass = 'medium';
        if (t.priority.toLowerCase() === 'high') prioClass = 'high';
        else if (t.priority.toLowerCase() === 'low') prioClass = 'low';

        let statusClass = 'open';
        const stLower = t.status.toLowerCase();
        if (stLower.includes('progress')) statusClass = 'progress';
        else if (stLower.includes('resolved')) statusClass = 'resolved';
        else if (stLower.includes('closed')) statusClass = 'closed';

        return `
            <tr>
                <td style="font-weight: 700; color: #0f172a;">${t.id}</td>
                <td><strong style="color: #0f172a;">${t.subject}</strong></td>
                <td style="color: #475569;">${t.category}</td>
                <td><span class="hs-p-badge ${prioClass}">${t.priority}</span></td>
                <td><span class="hs-s-badge ${statusClass}">${t.status}</span></td>
                <td style="color: #64748b; font-size: 12px;">${t.createdOn}</td>
                <td style="text-align: right;">
                    <div style="display: flex; align-items: center; justify-content: flex-end; gap: 6px;">
                        <button type="button" class="hs-btn-view-ticket" onclick="window.openHsViewTicketModal(${t.num})">
                            <span>View</span>
                            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="6 9 12 15 18 9"/></svg>
                        </button>
                        <button type="button" class="hs-btn-dots-ticket" onclick="window.openHsViewTicketModal(${t.num})" title="More Options">&vellip;</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
};

window.openHsCreateTicketModal = function() {
    const setVal = (id, v) => { const el = document.getElementById(id); if (el) el.value = v; };
    setVal('hs-ticket-subject', '');
    setVal('hs-ticket-desc', '');
    window.openUmModal('hs-modal-create-ticket');
};

window.submitHsSupportTicket = function() {
    const subject = document.getElementById('hs-ticket-subject')?.value.trim();
    const category = document.getElementById('hs-ticket-category')?.value || 'Interviews';
    const priority = document.getElementById('hs-ticket-priority')?.value || 'Medium';
    const desc = document.getElementById('hs-ticket-desc')?.value.trim();

    if (!subject || !desc) {
        alert('Please complete all required ticket fields.');
        return;
    }

    const newNum = 1000 + hsTicketsData.length + 1;
    const now = new Date();
    const formattedDate = `${now.getDate()} Sept 2026 ${now.toLocaleTimeString([], {hour: '2-digit', minute:'2-digit'})}`;

    const newTicket = {
        id: `#${newNum}`,
        num: newNum,
        subject,
        category,
        priority,
        status: 'Open',
        createdOn: formattedDate,
        author: 'Super Admin',
        desc
    };

    hsTicketsData.unshift(newTicket);
    window.renderHsTicketsTable();
    window.closeUmModal('hs-modal-create-ticket');

    if (typeof window.aeShowToast === 'function') {
        window.aeShowToast(`Support Ticket ${newTicket.id} submitted successfully!`, 'success');
    } else {
        alert(`Support Ticket ${newTicket.id} submitted!`);
    }
};

window.openHsViewTicketModal = function(ticketNum) {
    const ticket = hsTicketsData.find(t => t.num === ticketNum || String(t.num) === String(ticketNum));
    if (!ticket) return;

    hsActiveTicket = ticket;

    const setTxt = (id, txt) => { const el = document.getElementById(id); if (el) el.textContent = txt; };
    setTxt('hs-view-ticket-id', `Ticket ${ticket.id}`);
    setTxt('hs-view-ticket-subject', ticket.subject);
    setTxt('hs-view-ticket-cat', ticket.category);
    setTxt('hs-view-ticket-date', ticket.createdOn);

    const prioEl = document.getElementById('hs-view-ticket-prio');
    if (prioEl) {
        prioEl.textContent = ticket.priority;
        prioEl.className = `hs-p-badge ${ticket.priority.toLowerCase()}`;
    }

    const statusEl = document.getElementById('hs-view-ticket-status');
    if (statusEl) {
        statusEl.textContent = ticket.status;
        let stClass = 'open';
        if (ticket.status.toLowerCase().includes('progress')) stClass = 'progress';
        else if (ticket.status.toLowerCase().includes('resolved')) stClass = 'resolved';
        else if (ticket.status.toLowerCase().includes('closed')) stClass = 'closed';
        statusEl.className = `hs-s-badge ${stClass}`;
    }

    const timeline = document.getElementById('hs-view-ticket-timeline');
    if (timeline) {
        timeline.innerHTML = `
            <div class="hs-timeline-msg">
                <div class="hs-msg-author">${ticket.author || 'User'} &bull; ${ticket.createdOn}</div>
                <div class="hs-msg-text">${ticket.desc || 'No additional description provided.'}</div>
            </div>
        `;
    }

    const replyInput = document.getElementById('hs-reply-text');
    if (replyInput) replyInput.value = '';

    window.openUmModal('hs-modal-view-ticket');
};

window.sendHsTicketReply = function() {
    const input = document.getElementById('hs-reply-text');
    const msg = input ? input.value.trim() : '';
    if (!msg) {
        alert('Please type a message before replying.');
        return;
    }

    const timeline = document.getElementById('hs-view-ticket-timeline');
    if (timeline) {
        const msgDiv = document.createElement('div');
        msgDiv.className = 'hs-timeline-msg';
        msgDiv.style.background = '#e0f2fe';
        msgDiv.innerHTML = `
            <div class="hs-msg-author" style="color: #0284c7;">Support Agent (Hyrr Team) &bull; Just now</div>
            <div class="hs-msg-text">${msg}</div>
        `;
        timeline.appendChild(msgDiv);
    }

    if (input) input.value = '';

    if (typeof window.aeShowToast === 'function') {
        window.aeShowToast('Reply sent to user and support team.', 'success');
    }
};

const HS_KNOWLEDGE_BASE_ARTICLES = [
    { title: 'Platform Onboarding & First-Time Setup', category: 'Getting Started', readTime: '3 min read', desc: 'Learn how to invite team members, setup company branding, and configure initial workspace settings.' },
    { title: 'Configuring SSO & OAuth 2.0 Security', category: 'Security & Roles', readTime: '5 min read', desc: 'Step-by-step guide to connecting Google Workspace, SAML 2.0, and Azure AD for user single sign-on.' },
    { title: 'Creating & Managing Job Applications', category: 'Applications', readTime: '4 min read', desc: 'How to build customized application forms, parse candidate resumes, and manage recruitment pipeline stages.' },
    { title: 'Automated Interview Scheduling Guide', category: 'Interviews', readTime: '6 min read', desc: 'Set up calendar integrations, automated email invitations, and interviewer evaluation scorecards.' },
    { title: 'Setting Up Automation Engine Rules', category: 'Automation', readTime: '7 min read', desc: 'Configure instant trigger events, execution scopes, AND/OR condition rules, and automated outbox dispatches.' },
    { title: 'REST API Authentication & Webhooks', category: 'API & Integration', readTime: '8 min read', desc: 'Generate high-throughput API keys, register HTTP webhook listeners, and audit endpoint rate limits.' },
    { title: 'Managing Admin Roles & Access Control', category: 'User Management', readTime: '4 min read', desc: 'Assign fine-grained permissions for Super Admin, Hiring Manager, Recruiter, and Interviewer roles.' },
    { title: 'Managing Subscription & Billing Settings', category: 'Account & Settings', readTime: '3 min read', desc: 'Update credit card billing details, view past invoices, and upgrade workspace tier plans.' }
];

const HS_FAQS_LIST = [
    { q: 'How do I add new recruiters or interviewers to my company team?', a: 'Go to User Management -> Click "+ Add User" -> Enter email, select user role (Recruiter/Interviewer), and click Send Invitation.' },
    { q: 'Can I integrate Google Calendar or Microsoft Outlook for automated scheduling?', a: 'Yes! Navigate to Automation Engine -> Click "Manage Integrations" -> Connect your Google Workspace or Outlook 365 OAuth account.' },
    { q: 'What happens when an automation rule execution fails?', a: 'Failed executions are caught by outbox resilience retry queues. You can inspect failure reason and click "Retry" in Execution History Logs.' },
    { q: 'How do I generate API keys for custom backend webhooks?', a: 'Go to API Documentation -> Click "API & Integrations Settings" -> Generate Secret Key with custom scope permissions.' },
    { q: 'Is candidate resume data encrypted at rest and in transit?', a: 'All uploaded documents and candidate data are encrypted using AES-256 at rest and TLS 1.3 in transit with SOC2 compliance.' }
];

const HS_SERVICES_STATUS = [
    { name: 'Authentication & OAuth Service', status: 'Operational', uptime: '100%', latency: '42 ms' },
    { name: 'User Management & RBAC Service', status: 'Operational', uptime: '99.99%', latency: '58 ms' },
    { name: 'Applications & Resume Processor', status: 'Operational', uptime: '99.97%', latency: '84 ms' },
    { name: 'Interview Engine & Calendar Sync', status: 'Operational', uptime: '99.99%', latency: '65 ms' },
    { name: 'Automation Engine & Outbox Queue', status: 'Operational', uptime: '99.98%', latency: '72 ms' },
    { name: 'Notification Service (Email / SMS)', status: 'Operational', uptime: '99.95%', latency: '110 ms' }
];

window.startHsLiveChat = function() {
    window.openUmModal('hs-modal-live-chat');
};

window.sendHsChatMessage = function() {
    const input = document.getElementById('hs-chat-input');
    const msg = input ? input.value.trim() : '';
    if (!msg) return;

    const thread = document.getElementById('hs-chat-thread');
    if (thread) {
        const userMsg = document.createElement('div');
        userMsg.className = 'hs-chat-msg user';
        userMsg.style.cssText = 'align-self: flex-end; background: #2563eb; color: #ffffff; padding: 10px 14px; border-radius: 12px 12px 2px 12px; max-width: 85%; font-size: 13px;';
        userMsg.textContent = msg;
        thread.appendChild(userMsg);
        thread.scrollTop = thread.scrollHeight;
    }

    if (input) input.value = '';

    setTimeout(() => {
        if (thread) {
            const agentMsg = document.createElement('div');
            agentMsg.className = 'hs-chat-msg agent';
            agentMsg.style.cssText = 'align-self: flex-start; background: #ffffff; border: 1px solid #e2e8f0; padding: 10px 14px; border-radius: 12px 12px 12px 2px; max-width: 85%; font-size: 13px; color: #0f172a;';
            agentMsg.innerHTML = `Thanks for reaching out! A Hyrr support specialist is reviewing your inquiry: <em>"${msg.length > 30 ? msg.substring(0,30) + '...' : msg}"</em>. We will assist you shortly.`;
            thread.appendChild(agentMsg);
            thread.scrollTop = thread.scrollHeight;
        }
    }, 700);
};

window.renderHsArticlesGrid = function(articlesList) {
    const container = document.getElementById('hs-articles-grid');
    if (!container) return;

    const articles = articlesList || HS_KNOWLEDGE_BASE_ARTICLES;

    container.innerHTML = articles.map(a => `
        <div style="background: #ffffff; border: 1px solid #e2e8f0; border-radius: 10px; padding: 16px; transition: all 0.2s; display: flex; justify-content: space-between; align-items: center; cursor: pointer;" onclick="window.aeShowToast('Opening article: ${a.title}...', 'info')">
            <div>
                <div style="display: flex; align-items: center; gap: 8px; margin-bottom: 4px;">
                    <span style="font-size: 11px; font-weight: 700; color: #2563eb; background: #eff6ff; padding: 2px 8px; border-radius: 4px;">${a.category}</span>
                    <span style="font-size: 11px; color: #94a3b8;">${a.readTime}</span>
                </div>
                <h4 style="font-size: 14px; font-weight: 700; color: #0f172a; margin: 0 0 4px 0;">${a.title}</h4>
                <p style="font-size: 12px; color: #64748b; margin: 0;">${a.desc}</p>
            </div>
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563eb" stroke-width="2"><polyline points="9 18 15 12 9 6"/></svg>
        </div>
    `).join('');
};

window.filterHsArticlesModal = function() {
    const term = (document.getElementById('hs-articles-search')?.value || '').toLowerCase().trim();
    if (!term) {
        window.renderHsArticlesGrid();
        return;
    }

    const filtered = HS_KNOWLEDGE_BASE_ARTICLES.filter(a => 
        a.title.toLowerCase().includes(term) || 
        a.category.toLowerCase().includes(term) || 
        a.desc.toLowerCase().includes(term)
    );
    window.renderHsArticlesGrid(filtered);
};

window.openHsAllTopicsModal = function() {
    window.renderHsArticlesGrid();
    window.openUmModal('hs-modal-all-articles');
};

window.openHsTopicCategory = function(catName) {
    const filtered = HS_KNOWLEDGE_BASE_ARTICLES.filter(a => a.category.toLowerCase() === catName.toLowerCase());
    window.renderHsArticlesGrid(filtered.length > 0 ? filtered : HS_KNOWLEDGE_BASE_ARTICLES);
    window.openUmModal('hs-modal-all-articles');
    if (typeof window.aeShowToast === 'function') {
        window.aeShowToast(`Filtered articles for category: ${catName}`, 'info');
    }
};

window.openHsResource = function(resTitle) {
    if (resTitle === 'FAQs') {
        window.openHsFaqsModal();
    } else if (resTitle === 'System Status') {
        window.openHsSystemStatusModal();
    } else if (resTitle === 'Feature Requests') {
        window.openHsCreateTicketModal();
        const setVal = (id, v) => { const el = document.getElementById(id); if (el) el.value = v; };
        setVal('hs-ticket-subject', '[Feature Request] ');
    } else if (resTitle === 'Report an Issue') {
        window.openHsCreateTicketModal();
        const setVal = (id, v) => { const el = document.getElementById(id); if (el) el.value = v; };
        setVal('hs-ticket-subject', '[Issue Report] ');
    } else {
        window.openHsAllTopicsModal();
    }
};

window.openHsFaqsModal = function() {
    const list = document.getElementById('hs-faq-accordion-list');
    if (list) {
        list.innerHTML = HS_FAQS_LIST.map((item, idx) => `
            <div style="background: #ffffff; border: 1px solid #e2e8f0; border-radius: 8px; overflow: hidden;">
                <div style="padding: 14px 16px; font-weight: 700; font-size: 13px; color: #0f172a; cursor: pointer; display: flex; justify-content: space-between; align-items: center; background: #f8fafc;" onclick="const ans = this.nextElementSibling; ans.style.display = ans.style.display === 'none' ? 'block' : 'none';">
                    <span>Q${idx + 1}: ${item.q}</span>
                    <span style="color: #64748b;">+</span>
                </div>
                <div style="padding: 14px 16px; font-size: 13px; color: #475569; border-top: 1px solid #f1f5f9; display: none;">
                    ${item.a}
                </div>
            </div>
        `).join('');
    }
    window.openUmModal('hs-modal-faqs');
};

window.openHsSystemStatusModal = function() {
    const list = document.getElementById('hs-status-services-list');
    if (list) {
        list.innerHTML = HS_SERVICES_STATUS.map(s => `
            <div style="display: flex; justify-content: space-between; align-items: center; padding: 12px 16px; background: #ffffff; border: 1px solid #e2e8f0; border-radius: 8px;">
                <div>
                    <strong style="font-size: 13px; color: #0f172a;">${s.name}</strong>
                    <div style="font-size: 11px; color: #64748b;">Latency: ${s.latency} &bull; Uptime: ${s.uptime}</div>
                </div>
                <span class="hs-s-badge resolved">${s.status}</span>
            </div>
        `).join('');
    }
    window.openUmModal('hs-modal-system-status');
};

window.filterHsKnowledgeBase = function() {
    const query = (document.getElementById('hs-kb-search-input')?.value || '').toLowerCase().trim();
    if (!query) {
        window.renderHsTicketsTable();
        return;
    }

    const filtered = hsTicketsData.filter(t => 
        t.subject.toLowerCase().includes(query) || 
        t.category.toLowerCase().includes(query) ||
        t.id.toLowerCase().includes(query)
    );
    window.renderHsTicketsTable(filtered);
};

window.openHsAllTicketsModal = function() {
    window.renderHsTicketsTable(hsTicketsData);
    if (typeof window.aeShowToast === 'function') {
        window.aeShowToast('Showing all support tickets.', 'info');
    }
};

setTimeout(() => {
    if (document.getElementById('hs-tickets-table-body')) {
        window.renderHsTicketsTable();
    }
}, 50);