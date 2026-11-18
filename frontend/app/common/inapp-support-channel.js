/**
 * In-App Customer Support Channel Controller
 * Module 41: In-App Support Channel & Customer Communication Integration
 */
import { storage } from '../../js/core/storage.js';

let channelState = {
    isOpen: false,
    initialized: false,
    recentTickets: []
};

export function getSupportChannelState() {
    return { ...channelState };
}

export function initInAppSupportChannel() {
    if (typeof window === 'undefined' || typeof document === 'undefined') return;
    if (channelState.initialized) return;
    if (window.location.pathname.includes('/app/user/help/')) return;

    ensureStylesheetLoaded();
    injectLauncherMarkup();
    bindChannelEvents();
    bindLiveChatEvents();
    loadRecentTicketsPreview();
    checkLiveChatAvailability();

    channelState.initialized = true;
}

function ensureStylesheetLoaded() {
    if (!document.querySelector('link[href*="inapp-support-channel.css"]')) {
        const link = document.createElement('link');
        link.rel = 'stylesheet';
        link.href = '/app/common/inapp-support-channel.css';
        document.head.appendChild(link);
    }
}

function injectLauncherMarkup() {
    if (document.getElementById('inapp-support-channel')) return;

    const root = document.createElement('div');
    root.id = 'inapp-support-channel';
    root.className = 'inapp-support-channel-root';

    root.innerHTML = `
        <button id="btn-inapp-support-launcher" class="inapp-support-launcher" aria-label="Open In-App Support Channel" aria-expanded="false" title="Need Help? HirrApp Support">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
                <circle cx="12" cy="12" r="10"></circle>
                <path d="M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3"></path>
                <line x1="12" y1="17" x2="12.01" y2="17"></line>
            </svg>
            <span>Support</span>
        </button>

        <div id="inapp-support-flyout" class="inapp-support-flyout" style="display: none;" role="region" aria-label="Customer Support Quick Actions">
            <div class="inapp-support-flyout-header">
                <div class="inapp-support-flyout-title">
                    <span class="inapp-support-flyout-dot"></span> HirrApp Support Channel
                </div>
                <button type="button" id="btn-close-inapp-support" class="inapp-support-close" aria-label="Close support menu">&times;</button>
            </div>
            <div class="inapp-support-flyout-body">
                <p class="inapp-support-tagline">How can our support team assist your career journey?</p>
                <div class="inapp-support-actions">
                    <button type="button" class="inapp-support-action-card" id="btn-inapp-live-chat" style="width: 100%; text-align: left; background: none; border: 1px solid #e2e8f0; cursor: pointer; padding: 10px; border-radius: 8px;">
                        <div class="inapp-support-action-icon" style="background: rgba(139, 92, 246, 0.15); color: #7c3aed;">💬</div>
                        <div style="flex: 1;">
                            <div style="display: flex; justify-content: space-between; align-items: center;">
                                <strong style="color: #0f172a;">Live Chat Support</strong>
                                <span id="inapp-chat-status-pill" style="font-size: 10px; background: #ecfdf5; color: #059669; padding: 1px 6px; border-radius: 9999px; font-weight: 600;">ONLINE</span>
                            </div>
                            <span style="color: #64748b; font-size: 11px;">Chat real-time with an active support agent</span>
                        </div>
                    </button>
                    <a href="/app/user/help/help.html#create-ticket" class="inapp-support-action-card" id="link-inapp-new-ticket">
                        <div class="inapp-support-action-icon" style="background: rgba(14, 165, 233, 0.15); color: #0284c7;">✉</div>
                        <div>
                            <strong>Submit Support Request</strong>
                            <span>Open a ticket for platform or account inquiries</span>
                        </div>
                    </a>
                    <a href="/app/user/help/help.html#my-tickets" class="inapp-support-action-card" id="link-inapp-my-tickets">
                        <div class="inapp-support-action-icon" style="background: rgba(16, 185, 129, 0.15); color: #059669;">📋</div>
                        <div>
                            <strong>My Support Tickets</strong>
                            <span>Track ongoing cases, replies & conversation history</span>
                        </div>
                    </a>
                    <a href="/app/user/help/help.html" class="inapp-support-action-card" id="link-inapp-help-hub">
                        <div class="inapp-support-action-icon" style="background: rgba(99, 102, 241, 0.15); color: #4f46e5;">💡</div>
                        <div>
                            <strong>Help Hub & FAQs</strong>
                            <span>Search knowledge base, ATS guides & tutorials</span>
                        </div>
                    </a>
                </div>
                <div id="inapp-support-recent-preview" class="inapp-support-recent-preview" style="display: none;">
                    <div class="inapp-support-recent-title">Recent Tickets</div>
                    <div id="inapp-support-recent-list"></div>
                </div>
            </div>
            <div class="inapp-support-flyout-footer">
                <span>Priority Care &bull; Level 2 Active</span>
                <a href="/app/user/help/help.html">Open Full Portal &rarr;</a>
            </div>
        </div>

        <!-- Live Chat Customer Modal (Module 43) -->
        <div id="inapp-chat-window" class="inapp-chat-window" style="display: none;" role="dialog" aria-label="Live Chat Support Session">
            <div class="inapp-chat-header" style="background: #0f172a; color: #fff; padding: 12px 14px; border-radius: 8px 8px 0 0; display: flex; justify-content: space-between; align-items: center;">
                <div>
                    <div style="font-size: 13px; font-weight: 700; color: #f8fafc; display: flex; align-items: center; gap: 6px;">
                        <span style="display: inline-block; width: 8px; height: 8px; border-radius: 50%; background: #10b981;"></span> Live Support Chat
                    </div>
                    <span id="inapp-chat-session-badge" style="font-size: 10px; color: #94a3b8;">Not connected</span>
                </div>
                <div style="display: flex; align-items: center; gap: 6px;">
                    <button type="button" id="btn-inapp-chat-convert" class="ticket-btn" style="font-size: 10px; padding: 2px 8px; background: rgba(56, 189, 248, 0.2); color: #38bdf8; border: 1px solid #0284c7; border-radius: 4px; cursor: pointer; display: none;">Create Ticket</button>
                    <button type="button" id="btn-inapp-chat-end" class="ticket-btn" style="font-size: 10px; padding: 2px 8px; background: rgba(239, 68, 68, 0.2); color: #f87171; border: 1px solid #dc2626; border-radius: 4px; cursor: pointer; display: none;">End</button>
                    <button type="button" id="btn-close-inapp-chat" style="background: transparent; border: none; color: #94a3b8; font-size: 18px; cursor: pointer; line-height: 1;">&times;</button>
                </div>
            </div>

            <!-- Pre-chat Intake Form -->
            <div id="inapp-chat-intake-form" style="padding: 16px; background: #fff;">
                <p style="font-size: 12px; color: #64748b; margin: 0 0 12px 0;">Need immediate assistance? Start a live chat session with our Enterprise Support team.</p>
                <form id="form-start-live-chat" style="display: flex; flex-direction: column; gap: 10px;">
                    <div>
                        <label for="input-live-chat-subject" style="display: block; font-size: 11px; font-weight: 600; color: #334155; margin-bottom: 4px;">Inquiry Topic *</label>
                        <input type="text" id="input-live-chat-subject" placeholder="Brief summary of your question..." required style="width: 100%; box-sizing: border-box; padding: 7px 10px; font-size: 12px; border: 1px solid #cbd5e1; border-radius: 6px;">
                    </div>
                    <div>
                        <label for="input-live-chat-initial-message" style="display: block; font-size: 11px; font-weight: 600; color: #334155; margin-bottom: 4px;">Initial Message *</label>
                        <textarea id="input-live-chat-initial-message" rows="3" placeholder="Describe your question or issue in detail..." required style="width: 100%; box-sizing: border-box; padding: 7px 10px; font-size: 12px; border: 1px solid #cbd5e1; border-radius: 6px;"></textarea>
                    </div>
                    <button type="submit" id="btn-submit-start-chat" style="background: #0284c7; color: #fff; font-size: 12px; font-weight: 600; padding: 8px 14px; border: none; border-radius: 6px; cursor: pointer;">Start Live Chat</button>
                </form>
                <div id="inapp-chat-start-feedback" style="margin-top: 8px; font-size: 11px; display: none;"></div>
            </div>

            <!-- Active Conversation Stream -->
            <div id="inapp-chat-active-view" style="display: none; flex-direction: column; height: 320px; background: #fff;">
                <div id="inapp-chat-messages-container" style="flex: 1; overflow-y: auto; padding: 12px; display: flex; flex-direction: column; gap: 8px; background: #f8fafc;">
                    <!-- Messages will be injected here -->
                </div>
                <div id="inapp-chat-conversion-banner" style="display: none; background: #ecfdf5; border-top: 1px solid #a7f3d0; padding: 6px 12px; font-size: 11px; color: #065f46;">
                    ✓ Converted to Ticket <strong id="inapp-chat-converted-ref"></strong>
                </div>
                <form id="form-send-chat-message" style="display: flex; gap: 6px; padding: 8px 12px; border-top: 1px solid #e2e8f0; background: #fff;">
                    <input type="text" id="input-chat-message-text" placeholder="Type a message..." maxlength="2000" style="flex: 1; padding: 6px 10px; font-size: 12px; border: 1px solid #cbd5e1; border-radius: 6px;" required>
                    <button type="submit" id="btn-send-chat-msg" style="background: #0284c7; color: #fff; border: none; padding: 0 14px; font-size: 12px; border-radius: 6px; cursor: pointer; font-weight: 600;">Send</button>
                </form>
            </div>
        </div>
    `;

    document.body.appendChild(root);
}

function bindChannelEvents() {
    const launcherBtn = document.getElementById('btn-inapp-support-launcher');
    const closeBtn = document.getElementById('btn-close-inapp-support');

    if (launcherBtn) {
        launcherBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            toggleInAppSupport();
        });
    }

    if (closeBtn) {
        closeBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            closeInAppSupport();
        });
    }

    // Close on outside click
    document.addEventListener('click', (e) => {
        if (!channelState.isOpen) return;
        const root = document.getElementById('inapp-support-channel');
        if (root && !root.contains(e.target)) {
            closeInAppSupport();
        }
    });

    // Close on Escape key
    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && channelState.isOpen) {
            closeInAppSupport();
            launcherBtn?.focus();
        }
    });
}

export function toggleInAppSupport() {
    if (channelState.isOpen) {
        closeInAppSupport();
    } else {
        openInAppSupport();
    }
}

export function openInAppSupport() {
    const flyout = document.getElementById('inapp-support-flyout');
    const launcherBtn = document.getElementById('btn-inapp-support-launcher');
    if (!flyout) return;

    flyout.style.display = 'flex';
    channelState.isOpen = true;
    launcherBtn?.setAttribute('aria-expanded', 'true');
}

export function closeInAppSupport() {
    const flyout = document.getElementById('inapp-support-flyout');
    const launcherBtn = document.getElementById('btn-inapp-support-launcher');
    if (!flyout) return;

    flyout.style.display = 'none';
    channelState.isOpen = false;
    launcherBtn?.setAttribute('aria-expanded', 'false');
}

async function loadRecentTicketsPreview() {
    const token = storage.getToken();
    if (!token) return;

    try {
        const res = await fetch('/api/v1/support/customer/dashboard/recent-tickets?limit=3', {
            headers: {
                'Authorization': `Bearer ${token}`,
                'Accept': 'application/json'
            }
        });
        if (!res.ok) return;

        const tickets = await res.json();
        if (Array.isArray(tickets) && tickets.length > 0) {
            channelState.recentTickets = tickets;
            renderRecentTickets(tickets);
        }
    } catch (_) {}
}

function renderRecentTickets(tickets) {
    const previewContainer = document.getElementById('inapp-support-recent-preview');
    const listEl = document.getElementById('inapp-support-recent-list');
    if (!previewContainer || !listEl) return;

    previewContainer.style.display = 'flex';
    listEl.innerHTML = tickets.map(t => {
        const ref = escapeHtml(t.publicReference || t.reference || 'TCK');
        const subject = escapeHtml(t.subject || 'Support Ticket');
        const status = escapeHtml(t.status || 'OPEN');
        return `
            <a href="/app/user/help/help.html?ticket=${encodeURIComponent(t.publicReference || t.reference)}" class="inapp-support-recent-item" title="${subject}">
                <span style="font-weight: 600; font-family: monospace; color: #0A66C2;">${ref}</span>
                <span class="inapp-support-chip">${status}</span>
            </a>
        `;
    }).join('');
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/[&<>"']/g, m => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#039;'
    }[m]));
}

let liveChatState = {
    activeSessionId: null,
    pollTimer: null,
    status: 'DISCONNECTED',
    renderedMessageIds: new Set()
};

export function getLiveChatState() {
    return { ...liveChatState };
}

function bindLiveChatEvents() {
    const liveChatBtn = document.getElementById('btn-inapp-live-chat');
    const closeChatBtn = document.getElementById('btn-close-inapp-chat');
    const startChatForm = document.getElementById('form-start-live-chat');
    const sendMsgForm = document.getElementById('form-send-chat-message');
    const endChatBtn = document.getElementById('btn-inapp-chat-end');
    const convertChatBtn = document.getElementById('btn-inapp-chat-convert');

    if (liveChatBtn) {
        liveChatBtn.addEventListener('click', () => {
            closeInAppSupport();
            openLiveChatWindow();
        });
    }

    if (closeChatBtn) {
        closeChatBtn.addEventListener('click', () => {
            closeLiveChatWindow();
        });
    }

    if (startChatForm) {
        startChatForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const topicInput = document.getElementById('input-live-chat-subject');
            const msgInput = document.getElementById('input-live-chat-initial-message');
            const submitBtn = document.getElementById('btn-submit-start-chat');
            const feedbackEl = document.getElementById('inapp-chat-start-feedback');

            const topic = topicInput?.value?.trim();
            const initialMessage = msgInput?.value?.trim();
            if (!topic || !initialMessage) return;

            if (submitBtn) submitBtn.disabled = true;
            if (feedbackEl) {
                feedbackEl.style.display = 'block';
                feedbackEl.style.color = '#64748b';
                feedbackEl.textContent = 'Connecting to live chat agent...';
            }

            try {
                const token = storage.getToken();
                const res = await fetch('/api/v1/support/chat/sessions', {
                    method: 'POST',
                    headers: {
                        'Content-Type': 'application/json',
                        ...(token ? { 'Authorization': `Bearer ${token}` } : {})
                    },
                    body: JSON.stringify({ subject: topic, topic, initialMessage })
                });

                if (!res.ok) {
                    const err = await res.json().catch(() => ({}));
                    throw new Error(err.message || 'Failed to start live chat session');
                }

                const session = await res.json();
                activateLiveChatView(session);
            } catch (err) {
                if (feedbackEl) {
                    feedbackEl.style.color = '#ef4444';
                    feedbackEl.textContent = err.message || 'Unable to connect to live chat right now.';
                }
            } finally {
                if (submitBtn) submitBtn.disabled = false;
            }
        });
    }

    if (sendMsgForm) {
        sendMsgForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const input = document.getElementById('input-chat-message-text');
            const msg = input?.value?.trim();
            if (!msg || !liveChatState.activeSessionId) return;

            input.value = '';
            try {
                const token = storage.getToken();
                const res = await fetch(`/api/v1/support/chat/sessions/${liveChatState.activeSessionId}/messages`, {
                    method: 'POST',
                    headers: {
                        'Content-Type': 'application/json',
                        ...(token ? { 'Authorization': `Bearer ${token}` } : {})
                    },
                    body: JSON.stringify({ message: msg })
                });

                if (res.ok) {
                    const savedMsg = await res.json();
                    appendChatMessage(savedMsg);
                }
            } catch (err) {
                console.warn('Failed to send live chat message:', err);
            }
        });
    }

    if (endChatBtn) {
        endChatBtn.addEventListener('click', async () => {
            if (!liveChatState.activeSessionId) return;
            if (!confirm('Are you sure you want to end this live chat session?')) return;

            try {
                const token = storage.getToken();
                const res = await fetch(`/api/v1/support/chat/sessions/${liveChatState.activeSessionId}/end`, {
                    method: 'POST',
                    headers: {
                        'Content-Type': 'application/json',
                        ...(token ? { 'Authorization': `Bearer ${token}` } : {})
                    },
                    body: JSON.stringify({ reason: 'Ended by customer' })
                });

                if (res.ok) {
                    updateChatSessionBadge('ENDED');
                    disableChatComposer('Session has ended.');
                    stopChatPolling();
                }
            } catch (err) {
                console.warn('Failed to end live chat session:', err);
            }
        });
    }

    if (convertChatBtn) {
        convertChatBtn.addEventListener('click', async () => {
            if (!liveChatState.activeSessionId) return;
            if (!confirm('Convert this chat session into a support ticket for follow-up?')) return;

            try {
                const token = storage.getToken();
                const res = await fetch(`/api/v1/support/chat/sessions/${liveChatState.activeSessionId}/convert-to-ticket`, {
                    method: 'POST',
                    headers: {
                        'Content-Type': 'application/json',
                        ...(token ? { 'Authorization': `Bearer ${token}` } : {})
                    },
                    body: JSON.stringify({ reason: 'Customer requested follow-up ticket' })
                });

                if (res.ok) {
                    const result = await res.json();
                    showConversionBanner(result);
                    updateChatSessionBadge('CONVERTED_TO_TICKET');
                    disableChatComposer('Converted to support ticket.');
                    stopChatPolling();
                }
            } catch (err) {
                console.warn('Failed to convert chat to ticket:', err);
            }
        });
    }
}

export function openLiveChatWindow() {
    const chatWin = document.getElementById('inapp-chat-window');
    if (!chatWin) return;
    chatWin.style.display = 'flex';
}

export function closeLiveChatWindow() {
    const chatWin = document.getElementById('inapp-chat-window');
    if (!chatWin) return;
    chatWin.style.display = 'none';
}

function activateLiveChatView(session) {
    liveChatState.activeSessionId = session.sessionId;
    liveChatState.status = session.status || 'QUEUED';
    liveChatState.renderedMessageIds.clear();

    const intakeForm = document.getElementById('inapp-chat-intake-form');
    const activeView = document.getElementById('inapp-chat-active-view');
    const endBtn = document.getElementById('btn-inapp-chat-end');
    const convertBtn = document.getElementById('btn-inapp-chat-convert');

    if (intakeForm) intakeForm.style.display = 'none';
    if (activeView) activeView.style.display = 'flex';
    if (endBtn) endBtn.style.display = 'inline-block';
    if (convertBtn) convertBtn.style.display = 'inline-block';

    updateChatSessionBadge(session.status);

    // Initial message stream
    const container = document.getElementById('inapp-chat-messages-container');
    if (container) container.innerHTML = '';

    pollChatMessages();
    startChatPolling();
}

function updateChatSessionBadge(status) {
    const badge = document.getElementById('inapp-chat-session-badge');
    if (!badge) return;

    liveChatState.status = status;
    badge.textContent = `Status: ${status || 'QUEUED'}`;
    if (status === 'ACTIVE') {
        badge.style.color = '#10b981';
    } else if (status === 'ENDED' || status === 'CONVERTED_TO_TICKET') {
        badge.style.color = '#94a3b8';
    } else {
        badge.style.color = '#38bdf8';
    }
}

function disableChatComposer(message) {
    const input = document.getElementById('input-chat-message-text');
    const sendBtn = document.getElementById('btn-send-chat-msg');
    const endBtn = document.getElementById('btn-inapp-chat-end');
    const convertBtn = document.getElementById('btn-inapp-chat-convert');

    if (input) {
        input.disabled = true;
        input.placeholder = message || 'Session ended';
    }
    if (sendBtn) sendBtn.disabled = true;
    if (endBtn) endBtn.style.display = 'none';
    if (convertBtn) convertBtn.style.display = 'none';
}

function showConversionBanner(result) {
    const banner = document.getElementById('inapp-chat-conversion-banner');
    const refEl = document.getElementById('inapp-chat-converted-ref');
    if (!banner || !refEl) return;

    refEl.textContent = result.ticketReference || result.ticketId || '';
    banner.style.display = 'block';
}

function appendChatMessage(msg) {
    if (!msg || liveChatState.renderedMessageIds.has(msg.messageId)) return;
    liveChatState.renderedMessageIds.add(msg.messageId);

    const container = document.getElementById('inapp-chat-messages-container');
    if (!container) return;

    const isCustomer = msg.senderType === 'CUSTOMER';
    const isSystem = msg.senderType === 'SYSTEM';

    const row = document.createElement('div');
    row.className = `inapp-chat-msg-row ${isCustomer ? 'msg-customer' : (isSystem ? 'msg-system' : 'msg-agent')}`;
    row.style.display = 'flex';
    row.style.flexDirection = 'column';
    row.style.alignItems = isCustomer ? 'flex-end' : (isSystem ? 'center' : 'flex-start');
    row.style.margin = '4px 0';

    const bubble = document.createElement('div');
    bubble.style.maxWidth = '85%';
    bubble.style.padding = '8px 12px';
    bubble.style.borderRadius = '8px';
    bubble.style.fontSize = '12px';
    bubble.style.lineHeight = '1.4';

    if (isSystem) {
        bubble.style.background = '#f1f5f9';
        bubble.style.color = '#475569';
        bubble.style.fontStyle = 'italic';
        bubble.style.fontSize = '11px';
    } else if (isCustomer) {
        bubble.style.background = '#0284c7';
        bubble.style.color = '#ffffff';
    } else {
        bubble.style.background = '#e2e8f0';
        bubble.style.color = '#0f172a';
    }

    bubble.textContent = msg.content || '';

    const meta = document.createElement('div');
    meta.style.fontSize = '10px';
    meta.style.color = '#94a3b8';
    meta.style.marginTop = '2px';
    meta.textContent = `${msg.senderName || (isCustomer ? 'You' : 'Agent')} • ${msg.createdAt ? new Date(msg.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) : ''}`;

    row.appendChild(bubble);
    row.appendChild(meta);
    container.appendChild(row);

    container.scrollTop = container.scrollHeight;
}

async function pollChatMessages() {
    if (!liveChatState.activeSessionId) return;

    try {
        const token = storage.getToken();
        const [sessionRes, msgsRes] = await Promise.all([
            fetch(`/api/v1/support/chat/sessions/${liveChatState.activeSessionId}`, {
                headers: { ...(token ? { 'Authorization': `Bearer ${token}` } : {}) }
            }),
            fetch(`/api/v1/support/chat/sessions/${liveChatState.activeSessionId}/messages`, {
                headers: { ...(token ? { 'Authorization': `Bearer ${token}` } : {}) }
            })
        ]);

        if (sessionRes.ok) {
            const session = await sessionRes.json();
            if (session.status !== liveChatState.status) {
                updateChatSessionBadge(session.status);
                if (session.status === 'ENDED' || session.status === 'CONVERTED_TO_TICKET') {
                    disableChatComposer(`Session status: ${session.status}`);
                    stopChatPolling();
                }
            }
        }

        if (msgsRes.ok) {
            const messages = await msgsRes.json();
            if (Array.isArray(messages)) {
                messages.forEach(m => appendChatMessage(m));
            }
        }
    } catch (_) {}
}

function startChatPolling() {
    stopChatPolling();
    liveChatState.pollTimer = setInterval(pollChatMessages, 3000);
}

function stopChatPolling() {
    if (liveChatState.pollTimer) {
        clearInterval(liveChatState.pollTimer);
        liveChatState.pollTimer = null;
    }
}

async function checkLiveChatAvailability() {
    try {
        const res = await fetch('/api/v1/support/chat/availability');
        if (!res.ok) return;

        const data = await res.json();
        const pill = document.getElementById('inapp-chat-status-pill');
        if (!pill) return;

        if (data.available) {
            pill.textContent = 'ONLINE';
            pill.style.background = '#ecfdf5';
            pill.style.color = '#059669';
        } else {
            pill.textContent = 'AWAY';
            pill.style.background = '#fef2f2';
            pill.style.color = '#b91c1c';
        }
    } catch (_) {}
}

// Auto-initialize if running in customer portal window
if (typeof window !== 'undefined' && typeof document !== 'undefined') {
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', () => {
            // Mount only on customer-facing pages (excluding dedicated agent workspaces)
            if (!window.location.pathname.includes('/app/support-') &&
                !window.location.pathname.includes('/app/admin/') &&
                !window.location.pathname.includes('/app/superadmin/')) {
                initInAppSupportChannel();
            }
        });
    } else {
        if (!window.location.pathname.includes('/app/support-') &&
            !window.location.pathname.includes('/app/admin/') &&
            !window.location.pathname.includes('/app/superadmin/')) {
            initInAppSupportChannel();
        }
    }
}
