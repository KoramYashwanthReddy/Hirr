import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';

const CONVERSATIONS = {
    'priya-sharma': {
        name: 'Priya Sharma',
        role: 'Senior Technical Recruiter @ Microsoft • Cloud & Enterprise Team',
        avatarBg: '#0F172A',
        avatarText: 'PS',
        context: 'You and Priya both follow <strong>Go & Cloud Architecture</strong>. You have <strong>16 shared connections</strong> in Bengaluru tech ecosystem.',
        messages: [
            {
                id: 1,
                type: 'incoming',
                sender: 'Priya Sharma',
                time: '10:15 AM',
                avatar: 'PS',
                text: 'Hi Yashwanth! Hope you\'re having a productive week. I came across your profile and was really impressed by your 8+ years of expertise in distributed Go microservices and Kubernetes infrastructure at CloudTech.'
            },
            {
                id: 2,
                type: 'incoming',
                time: '10:17 AM',
                text: 'We\'re currently expanding our Azure Distributed Core Systems squad in Bengaluru (Hybrid mode) and looking for a Lead Distributed Systems Engineer.',
                matchCard: {
                    title: '🛡️ Profile Preference Match',
                    pills: ['30 Days Notice', '₹45L - ₹65L CTC Range', 'Bengaluru (Hybrid)']
                }
            },
            {
                id: 3,
                type: 'outgoing',
                time: '10:32 AM',
                text: 'Hi Priya, thank you for reaching out! I\'m very interested in learning more about the technical roadmap for Azure Distributed Core Systems. My current stack aligns closely with high-throughput Go and Kubernetes orchestrations.'
            },
            {
                id: 4,
                type: 'incoming',
                sender: 'Priya Sharma',
                time: '10:45 AM',
                avatar: 'PS',
                text: 'Fantastic! Would you be open for an introductory 30-minute sync this Thursday or Friday afternoon? I\'ve attached the complete position brief below.',
                attachment: {
                    name: 'Job_Description_Lead_Systems_Azure_MS.pdf',
                    meta: '1.4 MB • PDF Document'
                }
            }
        ]
    },
    'david-chen': {
        name: 'David Chen',
        role: 'VP of Engineering at Stripe',
        avatarBg: '#1D4ED8',
        avatarText: 'DC',
        context: 'You and David have <strong>24 shared connections</strong> including Tier 1 tech leaders in APAC.',
        messages: [
            {
                id: 1,
                type: 'incoming',
                sender: 'David Chen',
                time: 'Yesterday',
                avatar: 'DC',
                text: 'Hi Yashwanth, thanks for sending over your GitHub repos and architecture docs for the high-throughput payment pipeline.'
            },
            {
                id: 2,
                type: 'outgoing',
                time: 'Yesterday',
                text: 'Hi David, glad to share them! Let me know if your team would like a deep dive walkthrough on our idempotency logic.'
            }
        ]
    },
    'sarah-jenkins': {
        name: 'Sarah Jenkins',
        role: 'Lead Talent Partner at Uber',
        avatarBg: '#057642',
        avatarText: 'SJ',
        context: 'Sarah is actively recruiting for <strong>Principal Distributed Systems</strong> roles in Bengaluru.',
        messages: [
            {
                id: 1,
                type: 'incoming',
                sender: 'Sarah Jenkins',
                time: 'Oct 12',
                avatar: 'SJ',
                text: 'Hi Yashwanth, regarding the Principal Backend Architect role at Uber, our leadership team reviewed your system design portfolio.'
            }
        ]
    }
};

function initMessagingPage() {
    initTopbar();
    initFooter();
    setupThreadSelection();
    setupQuickReplies();
    setupMessageSending();
    setupSearchFilter();
    setupActionButtons();
}

function setupThreadSelection() {
    const threadItems = document.querySelectorAll('.msg-thread-item');
    threadItems.forEach(item => {
        item.addEventListener('click', () => {
            const threadId = item.getAttribute('data-id');
            if (!threadId) return;

            threadItems.forEach(i => i.classList.remove('active'));
            item.classList.add('active');

            const unreadDot = item.querySelector('.msg-unread-dot, .msg-badge-num');
            if (unreadDot) unreadDot.remove();
            const snippetText = item.querySelector('.msg-snippet-text');
            if (snippetText) snippetText.classList.remove('unread');

            renderActiveThread(threadId);
        });
    });
}

function renderActiveThread(threadId) {
    const data = CONVERSATIONS[threadId];
    if (!data) return;

    const nameEl = document.getElementById('active-chat-name');
    const roleEl = document.getElementById('active-chat-role');
    const avatarEl = document.getElementById('active-chat-avatar');

    if (nameEl) nameEl.textContent = data.name;
    if (roleEl) roleEl.textContent = data.role;
    if (avatarEl) {
        avatarEl.textContent = data.avatarText;
        avatarEl.style.background = data.avatarBg;
    }

    const contextEl = document.querySelector('.msg-context-text');
    if (contextEl && data.context) {
        contextEl.innerHTML = data.context;
    }

    const threadArea = document.getElementById('msg-thread-bubbles');
    if (!threadArea) return;

    threadArea.innerHTML = `
        <div class="msg-date-divider">
            <span>Today • October 18, 2026</span>
        </div>
        ${data.messages.map(msg => renderMessageBubble(msg)).join('')}
    `;
    threadArea.scrollTop = threadArea.scrollHeight;
}

function renderMessageBubble(msg) {
    if (msg.type === 'outgoing') {
        return `
            <div class="msg-bubble-group outgoing">
                <div class="msg-bubble-wrapper">
                    <div class="msg-bubble-content outgoing-blue">${escapeHtml(msg.text)}</div>
                    <div class="msg-bubble-time outgoing-time">✓ Read ${msg.time}</div>
                </div>
            </div>
        `;
    }

    return `
        <div class="msg-bubble-group incoming">
            <div class="msg-bubble-avatar">${msg.avatar || 'PS'}</div>
            <div class="msg-bubble-wrapper">
                ${msg.sender ? `<div class="msg-bubble-meta">${msg.sender} <span>${msg.time}</span></div>` : ''}
                <div class="msg-bubble-content">
                    <p style="margin:0 0 4px 0;">${escapeHtml(msg.text)}</p>
                    ${msg.matchCard ? `
                        <div class="msg-match-card">
                            <div class="msg-match-header">${msg.matchCard.title}</div>
                            <div class="msg-match-pills">
                                ${msg.matchCard.pills.map(p => `<span class="msg-match-pill">${p}</span>`).join('')}
                            </div>
                        </div>
                    ` : ''}
                    ${msg.attachment ? `
                        <div class="msg-attachment-card">
                            <div class="msg-pdf-icon">📄</div>
                            <div class="msg-attachment-info">
                                <div class="msg-attachment-name">${msg.attachment.name}</div>
                                <div class="msg-attachment-meta">${msg.attachment.meta}</div>
                            </div>
                            <div class="msg-attachment-actions">
                                <a href="#" class="msg-attach-action-link" onclick="alert('Opening position brief preview...')">Preview</a>
                                <button class="msg-icon-btn" onclick="alert('Downloading attachment...')">📥</button>
                            </div>
                        </div>
                    ` : ''}
                </div>
                ${!msg.sender ? `<div class="msg-bubble-time">${msg.time}</div>` : ''}
            </div>
        </div>
    `;
}

function setupQuickReplies() {
    const chips = document.querySelectorAll('.msg-qr-chip');
    const input = document.getElementById('input-chat-message');

    chips.forEach(chip => {
        chip.addEventListener('click', () => {
            const reply = chip.getAttribute('data-reply');
            if (input && reply) {
                input.value = reply;
                input.focus();
            }
        });
    });
}

function setupMessageSending() {
    const sendBtn = document.getElementById('btn-send-chat');
    const input = document.getElementById('input-chat-message');

    const handleSend = () => {
        const text = input ? input.value.trim() : '';
        if (!text) return;

        const threadArea = document.getElementById('msg-thread-bubbles');
        if (threadArea) {
            const now = new Date();
            const timeStr = now.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });

            const newBubbleHtml = `
                <div class="msg-bubble-group outgoing">
                    <div class="msg-bubble-wrapper">
                        <div class="msg-bubble-content outgoing-blue">${escapeHtml(text)}</div>
                        <div class="msg-bubble-time outgoing-time">✓ Sent ${timeStr}</div>
                    </div>
                </div>
            `;
            threadArea.insertAdjacentHTML('beforeend', newBubbleHtml);
            threadArea.scrollTop = threadArea.scrollHeight;
        }

        if (input) input.value = '';
    };

    if (sendBtn) sendBtn.addEventListener('click', handleSend);
    if (input) {
        input.addEventListener('keydown', (e) => {
            if (e.key === 'Enter' && !e.shiftKey) {
                e.preventDefault();
                handleSend();
            }
        });
    }
}

function setupSearchFilter() {
    const searchInput = document.getElementById('msg-search-input');
    if (!searchInput) return;

    searchInput.addEventListener('input', (e) => {
        const query = e.target.value.toLowerCase();
        const items = document.querySelectorAll('.msg-thread-item');

        items.forEach(item => {
            const name = item.querySelector('.msg-sender-name')?.textContent.toLowerCase() || '';
            const title = item.querySelector('.msg-sender-title')?.textContent.toLowerCase() || '';
            const snippet = item.querySelector('.msg-snippet-text')?.textContent.toLowerCase() || '';

            if (name.includes(query) || title.includes(query) || snippet.includes(query)) {
                item.style.display = 'flex';
            } else {
                item.style.display = 'none';
            }
        });
    });
}

function setupActionButtons() {
    document.getElementById('btn-view-active-profile')?.addEventListener('click', () => {
        window.location.href = '/app/user/profile/profile.html';
    });

    document.getElementById('btn-compose-msg')?.addEventListener('click', () => {
        const recipient = prompt('Enter candidate or recruiter name to start message:');
        if (recipient) {
            alert(`New conversation window created for ${recipient}!`);
        }
    });

    document.getElementById('btn-msg-pref')?.addEventListener('click', () => {
        alert('Direct Talent Messaging preferences: InMail notifications active, Auto-reply enabled.');
    });
}

function escapeHtml(str) {
    return str.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initMessagingPage);
} else {
    initMessagingPage();
}
