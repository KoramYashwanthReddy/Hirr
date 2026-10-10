import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { storage } from '/js/core/storage.js';

function startHelpPage() {
    try {
        initTopbar();
        initFooter();
    } catch (e) {
        console.warn('Topbar/Footer render error:', e);
    }

    const user = storage.getUser();
    const userNameEl = document.getElementById('hlp-user-name');
    const userInlines = document.querySelectorAll('.hlp-user-name-inline');

    const name = user ? (user.fullName || user.username || 'Candidate') : 'Candidate';
    const firstName = name.split(' ')[0];

    if (userNameEl) userNameEl.textContent = firstName;
    userInlines.forEach(el => el.textContent = name);

    renderFAQs();
    renderTickets();
    setupEventListeners();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', startHelpPage);
} else {
    startHelpPage();
}

const faqs = [
    {
        id: 1,
        question: 'How do recruiters view my profile when "Open to Work" is active?',
        category: 'profile',
        tag: 'Privacy Settings',
        answer: `When you activate 'Open to Work' on HirrApp, you can choose between two strict visibility levels:<br>
        &bull; <strong>Recruiters Only:</strong> Your current employer (e.g. your documented current company) and associated subsidiaries are cryptographically filtered from seeing your open status. Only authenticated recruiters with verified corporate seats can discover your availability.<br>
        &bull; <strong>All HirrApp Members:</strong> Adds the distinctive green career banner to your avatar and surfaces your profile to peer referrals and hiring managers.<br><br>
        You can inspect your active exclusion list under <em>Settings > Privacy > Job Seeking Preferences</em>.`,
        views: '14.2k views',
        votes: '98% Found helpful'
    },
    {
        id: 2,
        question: 'Troubleshooting live Google Meet / Zoom interview links in Application Tracker',
        category: 'applications',
        tag: 'Interviews',
        answer: 'Live interview links activate 10 minutes prior to scheduled start time inside your Candidates Dashboard under the Interviews tab. If a link fails to render, click "Refresh OAuth Sync" or contact your recruiter directly via InMail.',
        views: '9.8k views',
        votes: '94% Found helpful'
    },
    {
        id: 3,
        question: 'Why is my ATS score 84/100 and how can I reach 100?',
        category: 'applications',
        tag: 'ATS Optimization',
        answer: 'Your ATS Vector Score is calculated by comparing your profile skills against target job descriptions. Adding verified project credentials, GitHub repositories, and completing technical skill badges boosts your score to 90+.',
        views: '21.5k views',
        votes: '99% Found helpful'
    },
    {
        id: 4,
        question: 'Difference between "Add Friend" and "Follow" on HirrApp',
        category: 'messaging',
        tag: 'Network Architecture',
        answer: '"Add Friend" requires mutual consent and opens direct candidate messaging. "Follow" subscribes you to a tech lead or recruiter\'s public career posts without requiring reciprocal approval.',
        views: '32.1k views',
        votes: '97% Found helpful'
    },
    {
        id: 5,
        question: 'How to safely withdraw a submitted application without notifying mutual connections',
        category: 'applications',
        tag: 'Career Safeguards',
        answer: 'Open My Applications, select the targeted job card, click the options dropdown, and choose "Withdraw Application". This instantly purges your candidate vector from the employer\'s active funnel.',
        views: '6.4k views',
        votes: '93% Found helpful'
    }
];

let userTickets = [
    {
        id: 'TICK-89028',
        subject: 'ATS Resume parse error on .docx format (Google L6 Application)',
        category: 'Resume Engine',
        status: 'RESOLVED',
        time: 'Last reply 2 days ago',
        note: 'Agent Priya S. successfully regenerated your cloud vector embed. System score recalibrated to 94/100.',
        linkText: 'View Thread >'
    },
    {
        id: 'TICK-84043',
        subject: 'Recruiter interview reschedule notification delay for Uber Tech Lead role',
        category: 'Interview Scheduling',
        status: 'IN PROGRESS',
        time: 'Last update 42 mins ago',
        note: 'Assigned to Priority Engineering Support Team. Calendar webhook handshake being verified.',
        linkText: 'Add Note >'
    }
];

function renderFAQs(filterQuery = '') {
    const container = document.getElementById('hlp-faq-container');
    if (!container) return;

    const filtered = faqs.filter(faq => 
        faq.question.toLowerCase().includes(filterQuery.toLowerCase()) ||
        faq.answer.toLowerCase().includes(filterQuery.toLowerCase()) ||
        faq.tag.toLowerCase().includes(filterQuery.toLowerCase())
    );

    if (filtered.length === 0) {
        container.innerHTML = '<div style="padding:20px; text-align:center; color:#64748B;">No matching articles found. Try searching another keyword or submit a ticket below.</div>';
        return;
    }

    container.innerHTML = filtered.map((faq, index) => `
        <div class="hlp-faq-acc-item ${index === 0 ? 'open' : ''}">
            <button class="hlp-faq-head-btn">
                <span>&#10067; ${faq.question}</span>
                <span class="hlp-faq-arrow">&#9660;</span>
            </button>
            <div class="hlp-faq-body-content">
                <p>${faq.answer}</p>
                <div class="hlp-faq-meta-row">
                    <span>&#128065; ${faq.views}</span>
                    <span>&#128077; ${faq.votes}</span>
                    <span class="hlp-tag-badge">${faq.tag}</span>
                </div>
            </div>
        </div>
    `).join('');

    container.querySelectorAll('.hlp-faq-head-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            const item = btn.closest('.hlp-faq-acc-item');
            const isOpen = item.classList.contains('open');
            container.querySelectorAll('.hlp-faq-acc-item').forEach(i => i.classList.remove('open'));
            if (!isOpen) item.classList.add('open');
        });
    });
}

function renderTickets() {
    const container = document.getElementById('hlp-tickets-container');
    if (!container) return;

    if (userTickets.length === 0) {
        container.innerHTML = '<div style="padding:16px; text-align:center; color:#888;">You have no active support tickets.</div>';
        return;
    }

    container.innerHTML = userTickets.map(t => `
        <div class="hlp-ticket-item-card">
            <div class="hlp-ticket-left">
                <div class="hlp-ticket-meta">
                    <strong>${t.id}</strong> &bull; 
                    <span class="hlp-badge-status ${t.status.toLowerCase().replace(' ', '')}">${t.status}</span> &bull; 
                    <span>Category: ${t.category}</span>
                </div>
                <h4>${t.subject}</h4>
                <div class="hlp-ticket-note">${t.note}</div>
            </div>
            <div class="hlp-ticket-right">
                <span class="hlp-ticket-time">${t.time}</span>
                <a href="#" class="hlp-ticket-thread-link">${t.linkText}</a>
            </div>
        </div>
    `).join('');
}

function setupEventListeners() {
    const searchInput = document.getElementById('hlp-search-input');
    const searchBtn = document.getElementById('hlp-search-btn');

    if (searchInput) {
        searchInput.addEventListener('input', (e) => {
            renderFAQs(e.target.value);
        });
    }

    if (searchBtn && searchInput) {
        searchBtn.addEventListener('click', () => {
            renderFAQs(searchInput.value);
        });
    }

    document.querySelectorAll('.hlp-pop-pill').forEach(btn => {
        btn.addEventListener('click', () => {
            const query = btn.getAttribute('data-query');
            if (searchInput) {
                searchInput.value = query;
                renderFAQs(query);
                const faqSec = document.getElementById('faqs');
                if (faqSec) faqSec.scrollIntoView({ behavior: 'smooth' });
            }
        });
    });

    document.querySelectorAll('.hlp-card-item').forEach(card => {
        card.addEventListener('click', () => {
            const cat = card.getAttribute('data-cat');
            renderFAQs(cat);
            const faqSec = document.getElementById('faqs');
            if (faqSec) faqSec.scrollIntoView({ behavior: 'smooth' });
        });
    });

    const modal = document.getElementById('hlp-ticket-modal');
    const openBtn = document.getElementById('hlp-open-ticket-btn');
    const closeBtn = document.getElementById('hlp-close-modal-btn');
    const cancelBtn = document.getElementById('hlp-cancel-modal-btn');
    const form = document.getElementById('hlp-ticket-form');

    if (openBtn && modal) {
        openBtn.addEventListener('click', () => {
            modal.classList.add('active');
        });
    }

    const closeModal = () => {
        if (modal) modal.classList.remove('active');
    };

    if (closeBtn) closeBtn.addEventListener('click', closeModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeModal);

    if (form) {
        form.addEventListener('submit', (e) => {
            e.preventDefault();
            const subject = document.getElementById('t-subject').value;
            const category = document.getElementById('t-cat').value;
            const newId = 'TICK-' + Math.floor(80000 + Math.random() * 10000);

            userTickets.unshift({
                id: newId,
                subject: subject,
                category: category,
                status: 'IN PROGRESS',
                time: 'Just now',
                note: 'Ticket submitted successfully. Assigned to Priority Support Team.',
                linkText: 'View Thread >'
            });

            renderTickets();
            form.reset();
            closeModal();
            alert('Your ticket ' + newId + ' has been created! Support team will respond shortly.');
        });
    }

    const liveChatBtn = document.getElementById('btn-start-live-chat');
    if (liveChatBtn) {
        liveChatBtn.addEventListener('click', () => {
            alert('🟢 Live Support Desk initialized. Connecting to active candidate specialist...');
        });
    }

    const fbYes = document.getElementById('btn-fb-yes');
    const fbNo = document.getElementById('btn-fb-no');
    if (fbYes) fbYes.addEventListener('click', () => alert('Thank you for rating our candidate support!'));
    if (fbNo) fbNo.addEventListener('click', () => {
        if (openBtn) openBtn.click();
    });
}
