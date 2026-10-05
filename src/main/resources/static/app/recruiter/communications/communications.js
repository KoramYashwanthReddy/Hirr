import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { communicationsApi } from './communications.api.js';

let convList = [];
let activeConvId = null;

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    await loadConversations();
    setupEventListeners();
});

async function loadConversations() {
    convList = await communicationsApi.getConversations();
    renderConversations();
    if (convList.length) selectConversation(convList[0].id);
}

function renderConversations() {
    const listEl = document.getElementById('comm-conversations-list');
    if (!listEl) return;

    listEl.innerHTML = convList.map(c => `
        <div class="rc-chat-item ${c.id === activeConvId ? 'active' : ''}" data-id="${c.id}">
            <div style="font-weight:700; font-size:0.9rem; color:#0F172A;">${c.candidate}</div>
            <div style="font-size:0.75rem; color:#64748B;">${c.job}</div>
            <div style="font-size:0.78rem; color:#475569; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; margin-top:4px;">${c.lastMsg}</div>
        </div>
    `).join('');

    document.querySelectorAll('.rc-chat-item').forEach(item => {
        item.addEventListener('click', (e) => {
            const id = item.getAttribute('data-id');
            selectConversation(id);
        });
    });
}

function selectConversation(id) {
    activeConvId = id;
    renderConversations();

    const conv = convList.find(c => c.id === id);
    if (!conv) return;

    document.getElementById('comm-active-title').textContent = `${conv.candidate} — ${conv.job}`;
    const body = document.getElementById('comm-messages-body');
    if (body) {
        body.innerHTML = conv.messages.map(m => `
            <div class="rc-msg-bubble ${m.sender === 'Recruiter' ? 'me' : 'them'}">
                <div>${m.text}</div>
                <div style="font-size:0.68rem; opacity:0.8; margin-top:2px; text-align:right;">${m.time}</div>
            </div>
        `).join('');
    }
}

function setupEventListeners() {
    document.getElementById('form-send-msg')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const input = document.getElementById('comm-msg-input');
        const text = input.value.trim();
        if (!text || !activeConvId) return;

        await communicationsApi.sendMessage(activeConvId, text);
        const conv = convList.find(c => c.id === activeConvId);
        if (conv) {
            conv.messages.push({ sender: 'Recruiter', text, time: 'Just now' });
            conv.lastMsg = text;
        }

        input.value = '';
        selectConversation(activeConvId);
    });
}
