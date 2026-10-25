import { messagingApi } from './messaging.api.js';

/**
 * HirrApp Messaging Controller
 * Module 35 — Messaging, InMail & Real-Time Chat Service Integration
 */

class MessagingController {
    constructor() {
        this.token = localStorage.getItem('hyrr_access_token') ||
                     localStorage.getItem('auth_token') ||
                     localStorage.getItem('token') || '';
        this.conversations = [];
        this.activeConversationId = null;
        this.activeFilter = 'all'; // 'all', 'unread', 'inmail'
        this.messages = [];
        this.socket = null;
        this.pollInterval = null;

        this.init();
    }

    async init() {
        if (!this.token) {
            console.warn('[Messaging] No auth token found. Running in read-only/demo mode.');
        }

        this.bindEvents();
        await this.loadConversations();
        await this.loadUnreadCount();
        this.initWebSocket();
    }

    bindEvents() {
        // Compose button
        const btnCompose = document.getElementById('btn-compose-msg');
        if (btnCompose) {
            btnCompose.addEventListener('click', () => this.handleCompose());
        }

        // Send chat button
        const btnSend = document.getElementById('btn-send-chat');
        if (btnSend) {
            btnSend.addEventListener('click', () => this.handleSendMessage());
        }

        // Chat input enter key
        const chatInput = document.getElementById('input-chat-message');
        if (chatInput) {
            chatInput.addEventListener('keydown', (e) => {
                if (e.key === 'Enter' && !e.shiftKey) {
                    e.preventDefault();
                    this.handleSendMessage();
                }
            });
        }

        // Search input
        const searchInput = document.getElementById('msg-search-input');
        if (searchInput) {
            searchInput.addEventListener('input', (e) => this.handleSearch(e.target.value));
        }

        // Filter tabs
        const tabs = document.querySelectorAll('.msg-tab');
        tabs.forEach((tab) => {
            tab.addEventListener('click', (e) => {
                tabs.forEach((t) => t.classList.remove('active'));
                tab.classList.add('active');
                const label = tab.textContent.trim().toLowerCase();
                if (label.includes('inmail')) {
                    this.activeFilter = 'inmail';
                } else if (label.includes('unread')) {
                    this.activeFilter = 'unread';
                } else {
                    this.activeFilter = 'all';
                }
                this.renderConversationsList();
            });
        });

        // Quick reply chips
        const quickChips = document.querySelectorAll('.msg-qr-chip');
        quickChips.forEach((chip) => {
            chip.addEventListener('click', () => {
                const text = chip.getAttribute('data-reply') || chip.textContent;
                const input = document.getElementById('input-chat-message');
                if (input) {
                    input.value = text;
                    input.focus();
                }
            });
        });
    }

    async loadConversations() {
        try {
            const response = await messagingApi.getConversations(0, 30);
            if (response && response.content) {
                this.conversations = response.content;
            } else if (Array.isArray(response)) {
                this.conversations = response;
            }
            this.renderConversationsList();

            // Automatically open first conversation if available
            if (this.conversations.length > 0 && !this.activeConversationId) {
                this.selectConversation(this.conversations[0].id);
            }
        } catch (err) {
            console.error('[Messaging] Failed to load conversations:', err);
            // Fallback: keep existing mock elements in DOM if network fails
        }
    }

    async loadUnreadCount() {
        try {
            const data = await messagingApi.getUnreadCount();
            if (data && typeof data.totalUnreadCount !== 'undefined') {
                const badge = document.querySelector('.msg-unread-badge');
                if (badge) {
                    badge.textContent = `${data.totalUnreadCount} Unread`;
                    badge.style.display = data.totalUnreadCount > 0 ? 'inline-block' : 'none';
                }
            }
        } catch (err) {
            console.warn('[Messaging] Unable to fetch unread count:', err);
        }
    }

    renderConversationsList() {
        const container = document.getElementById('msg-threads-container');
        if (!container) return;

        let filtered = this.conversations;
        if (this.activeFilter === 'inmail') {
            filtered = filtered.filter((c) => c.type === 'INMAIL');
        } else if (this.activeFilter === 'unread') {
            filtered = filtered.filter((c) => (c.unreadCount || 0) > 0);
        }

        if (filtered.length === 0) {
            container.innerHTML = `
                <div style="padding: 24px; text-align: center; color: #64748b; font-size: 0.9rem;">
                    No conversations found.
                </div>
            `;
            return;
        }

        container.innerHTML = filtered.map((c) => {
            const isActive = c.id === this.activeConversationId ? 'active' : '';
            const unreadClass = (c.unreadCount || 0) > 0 ? 'unread' : '';
            const initials = (c.title || 'User')
                .split(' ')
                .map((n) => n[0])
                .slice(0, 2)
                .join('')
                .toUpperCase();
            const isInMail = c.type === 'INMAIL';

            return `
                <div class="msg-thread-item ${isActive}" data-id="${this.escapeHtml(c.id)}">
                    <div class="msg-avatar-box">
                        <div class="msg-avatar" style="background:#0F172A;">${this.escapeHtml(initials)}</div>
                        <span class="msg-online-dot"></span>
                    </div>
                    <div class="msg-thread-info">
                        <div class="msg-thread-top">
                            <span class="msg-sender-name">${this.escapeHtml(c.title || 'Conversation')}</span>
                            ${isInMail ? '<span class="msg-tag-inmail">INMAIL</span>' : ''}
                            <span class="msg-time-text">${this.formatTimestamp(c.lastMessageAt || c.updatedAt)}</span>
                        </div>
                        <div class="msg-snippet-row">
                            <span class="msg-snippet-text ${unreadClass}">
                                ${this.escapeHtml(c.lastMessagePreview || 'No messages yet')}
                            </span>
                            ${(c.unreadCount || 0) > 0 ? `<span class="msg-badge-num">${c.unreadCount}</span>` : ''}
                        </div>
                    </div>
                </div>
            `;
        }).join('');

        // Attach click listeners to threads
        container.querySelectorAll('.msg-thread-item').forEach((item) => {
            item.addEventListener('click', () => {
                const id = item.getAttribute('data-id');
                if (id) {
                    this.selectConversation(id);
                }
            });
        });
    }

    async selectConversation(conversationId) {
        this.activeConversationId = conversationId;

        // Update active class in list
        const items = document.querySelectorAll('.msg-thread-item');
        items.forEach((item) => {
            if (item.getAttribute('data-id') === conversationId) {
                item.classList.add('active');
            } else {
                item.classList.remove('active');
            }
        });

        // Find active conversation details
        const conv = this.conversations.find((c) => c.id === conversationId);
        if (conv) {
            const nameEl = document.getElementById('active-chat-name');
            if (nameEl) nameEl.textContent = conv.title || 'Conversation';
            const avatarEl = document.getElementById('active-chat-avatar');
            if (avatarEl) {
                const initials = (conv.title || 'User')
                    .split(' ')
                    .map((n) => n[0])
                    .slice(0, 2)
                    .join('')
                    .toUpperCase();
                avatarEl.textContent = initials;
            }
        }

        // Fetch messages
        await this.loadMessages(conversationId);
    }

    async loadMessages(conversationId) {
        try {
            const res = await messagingApi.getMessages(conversationId, 0, 50);
            this.messages = (res && res.content) ? res.content : (Array.isArray(res) ? res : []);
            this.renderMessages();
        } catch (err) {
            console.error('[Messaging] Failed to load messages:', err);
        }
    }

    renderMessages() {
        const container = document.getElementById('msg-thread-bubbles');
        if (!container) return;

        if (this.messages.length === 0) {
            container.innerHTML = `
                <div style="padding: 40px; text-align: center; color: #64748b;">
                    No messages yet. Send a greeting to start the conversation!
                </div>
            `;
            return;
        }

        container.innerHTML = `
            <div class="msg-date-divider">
                <span>Recent Messages</span>
            </div>
            ${this.messages.map((m) => {
                const isOutgoing = m.senderId === 'current-user-id' || m.senderName === 'You';
                const groupClass = isOutgoing ? 'outgoing' : 'incoming';
                const initials = (m.senderName || 'U').substring(0, 2).toUpperCase();

                return `
                    <div class="msg-bubble-group ${groupClass}" data-msg-id="${this.escapeHtml(m.id)}">
                        ${!isOutgoing ? `<div class="msg-bubble-avatar">${this.escapeHtml(initials)}</div>` : ''}
                        <div class="msg-bubble-wrapper">
                            ${!isOutgoing ? `<div class="msg-bubble-meta">${this.escapeHtml(m.senderName || 'Sender')} <span>${this.formatTimestamp(m.createdAt)}</span></div>` : ''}
                            <div class="msg-bubble-content ${isOutgoing ? 'outgoing-blue' : ''}">
                                ${this.escapeHtml(m.content)}
                            </div>
                            <div class="msg-bubble-time ${isOutgoing ? 'outgoing-time' : ''}">
                                ${isOutgoing ? `✓ Sent ${this.formatTimestamp(m.createdAt)}` : ''}
                            </div>
                        </div>
                    </div>
                `;
            }).join('')}
        `;

        // Scroll to bottom
        container.scrollTop = container.scrollHeight;
    }

    async handleSendMessage() {
        const input = document.getElementById('input-chat-message');
        if (!input || !this.activeConversationId) return;

        const content = input.value.trim();
        if (!content) return;

        const tempId = 'temp-' + Date.now();
        const optimisticMsg = {
            id: tempId,
            conversationId: this.activeConversationId,
            senderName: 'You',
            content: content,
            messageType: 'TEXT',
            createdAt: new Date().toISOString()
        };

        this.messages.push(optimisticMsg);
        this.renderMessages();
        input.value = '';

        try {
            const saved = await messagingApi.sendMessage(this.activeConversationId, {
                content: content,
                messageType: 'TEXT'
            });

            // Replace optimistic message
            const idx = this.messages.findIndex((m) => m.id === tempId);
            if (idx !== -1 && saved) {
                this.messages[idx] = saved;
                this.renderMessages();
            }
        } catch (err) {
            console.error('[Messaging] Failed to send message:', err);
        }
    }

    handleCompose() {
        const title = prompt('Enter conversation topic or participant ID:');
        if (title) {
            messagingApi.createConversation({
                title: title,
                type: 'DIRECT',
                participantIds: []
            }).then((conv) => {
                if (conv && conv.id) {
                    this.conversations.unshift(conv);
                    this.renderConversationsList();
                    this.selectConversation(conv.id);
                }
            }).catch((err) => {
                console.error('[Messaging] Failed to create conversation:', err);
            });
        }
    }

    handleSearch(query) {
        if (!query) {
            this.renderConversationsList();
            return;
        }
        const q = query.toLowerCase();
        const container = document.getElementById('msg-threads-container');
        if (!container) return;

        const matched = this.conversations.filter((c) =>
            (c.title && c.title.toLowerCase().includes(q)) ||
            (c.lastMessagePreview && c.lastMessagePreview.toLowerCase().includes(q))
        );

        if (matched.length === 0) {
            container.innerHTML = `
                <div style="padding: 24px; text-align: center; color: #64748b; font-size: 0.9rem;">
                    No results found for "${this.escapeHtml(query)}".
                </div>
            `;
            return;
        }

        // Render matched subset
        const oldConversations = this.conversations;
        this.conversations = matched;
        this.renderConversationsList();
        this.conversations = oldConversations;
    }

    initWebSocket() {
        if (!this.token) return;

        try {
            const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
            const wsUrl = `${protocol}//${window.location.host}/ws`;

            // Setup WebSocket connection
            this.socket = new WebSocket(wsUrl);

            this.socket.onopen = () => {
                console.info('[Messaging] WebSocket connection established.');
                // Send STOMP connect frame with JWT
                const connectFrame =
                    'CONNECT\n' +
                    'accept-version:1.2,1.1,1.0\n' +
                    'heart-beat:10000,10000\n' +
                    `Authorization:Bearer ${this.token}\n` +
                    '\n\0';
                this.socket.send(connectFrame);
            };

            this.socket.onmessage = (event) => {
                const message = event.data;
                if (message && message.includes('MESSAGE')) {
                    // Refresh conversation or message list when new event arrives
                    if (this.activeConversationId) {
                        this.loadMessages(this.activeConversationId);
                    }
                    this.loadUnreadCount();
                }
            };

            this.socket.onerror = (err) => {
                console.warn('[Messaging] WebSocket encountered an error, falling back to polling:', err);
                this.setupPollingFallback();
            };

            this.socket.onclose = () => {
                console.info('[Messaging] WebSocket closed, using polling fallback.');
                this.setupPollingFallback();
            };
        } catch (e) {
            console.warn('[Messaging] WebSocket initialization failed:', e);
            this.setupPollingFallback();
        }
    }

    setupPollingFallback() {
        if (this.pollInterval) return;
        this.pollInterval = setInterval(() => {
            if (this.activeConversationId) {
                this.loadMessages(this.activeConversationId);
            }
            this.loadUnreadCount();
        }, 15000);
    }

    formatTimestamp(isoDate) {
        if (!isoDate) return '';
        try {
            const d = new Date(isoDate);
            return d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
        } catch (e) {
            return '';
        }
    }

    escapeHtml(text) {
        if (!text) return '';
        const map = {
            '&': '&amp;',
            '<': '&lt;',
            '>': '&gt;',
            '"': '&quot;',
            "'": '&#039;'
        };
        return String(text).replace(/[&<>"']/g, (m) => map[m]);
    }
}

// Bootstrap on DOM ready
document.addEventListener('DOMContentLoaded', () => {
    new MessagingController();
});
