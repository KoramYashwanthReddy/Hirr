/**
 * Module 138 — Omnichannel Support Communication & Conversation Continuity
 * Interactive Controller (omnichannel.js)
 * Security rule: Uses textContent exclusively for all dynamic rendering (never innerHTML).
 */

import { OmnichannelSupportApi } from './omnichannel.api.js';

const state = {
    ticketReference: 'HIRR-7K4P9X2M',
    companyScope: 'COMP-ACME-01',
    conversation: null,
    channels: []
};

function setStatus(message) {
    const banner = document.getElementById('omn-status-banner');
    if (banner) {
        banner.textContent = message;
    }
}

function clearElement(el) {
    if (!el) return;
    while (el.firstChild) {
        el.removeChild(el.firstChild);
    }
}

function createBadge(text, variant = '') {
    const span = document.createElement('span');
    span.className = variant ? `omn-badge ${variant}` : 'omn-badge';
    span.textContent = text;
    return span;
}

function activateTab(tabId) {
    const tabs = Array.from(document.querySelectorAll('[role="tab"]'));
    tabs.forEach((tab) => {
        const isSelected = tab.id === tabId;
        tab.setAttribute('aria-selected', String(isSelected));
        tab.tabIndex = isSelected ? 0 : -1;
        const panelId = tab.getAttribute('aria-controls');
        const panel = panelId ? document.getElementById(panelId) : null;
        if (panel) {
            panel.hidden = !isSelected;
        }
    });
}

function initTabsKeyboardNavigation() {
    const tabs = Array.from(document.querySelectorAll('[role="tab"]'));
    tabs.forEach((tab, idx) => {
        tab.addEventListener('click', () => activateTab(tab.id));
        tab.addEventListener('keydown', (event) => {
            if (event.key === 'ArrowRight' || event.key === 'ArrowLeft') {
                event.preventDefault();
                const delta = event.key === 'ArrowRight' ? 1 : -1;
                const nextIndex = (idx + delta + tabs.length) % tabs.length;
                const nextTab = tabs[nextIndex];
                activateTab(nextTab.id);
                nextTab.focus();
            }
        });
    });
}

function refreshIdempotencyKey() {
    const input = document.getElementById('omn-compose-idempotency');
    if (input) {
        input.value = `OMN-IDEMP-${Date.now()}`;
    }
}

function renderChannelRegistry(channels = []) {
    const list = document.getElementById('omn-channels-registry-list');
    clearElement(list);
    if (!list) return;

    channels.forEach((ch) => {
        const li = document.createElement('li');
        li.className = 'omn-list-item';

        const title = document.createElement('strong');
        title.textContent = `${ch.displayName} (${ch.channelId})`;

        const badges = document.createElement('div');
        badges.style.display = 'flex';
        badges.style.flexWrap = 'wrap';
        badges.style.gap = '0.4rem';
        badges.style.margin = '0.35rem 0';
        badges.appendChild(createBadge(
            ch.providerConfigured ? 'OPERATIONAL' : 'UNCONFIGURED',
            ch.providerConfigured ? 'omn-badge-success' : 'omn-badge-warning'
        ));
        badges.appendChild(createBadge(
            ch.supportsReadReceipts ? 'Read Receipts: Supported' : 'Read Receipts: Unsupported'
        ));
        badges.appendChild(createBadge(`Max Retries: ${ch.maxRetryAttempts}`));

        const detail = document.createElement('p');
        detail.style.margin = '0.25rem 0 0';
        detail.textContent = `Verification: ${ch.identityVerificationMethod} | Provider: ${ch.providerCode}`;

        li.appendChild(title);
        li.appendChild(badges);
        li.appendChild(detail);
        list.appendChild(li);
    });
}

function renderConversationView(view) {
    if (!view) return;
    state.conversation = view;

    const heading = document.getElementById('omn-conv-heading');
    const summary = document.getElementById('omn-conv-summary');
    const badges = document.getElementById('omn-conv-badges');

    if (heading) {
        heading.textContent = `${view.ticketReference} — ${view.ticketSubject || 'Support Conversation'}`;
    }
    if (summary) {
        summary.textContent = `Conversation ID: ${view.conversationId} | Customer: ${view.customerName || ''} (${view.customerEmail || ''}) | Assigned Agent: ${view.assignedAgentEmail || 'Unassigned'}`;
    }

    clearElement(badges);
    if (badges) {
        badges.appendChild(createBadge(`Active Channel: ${view.activeChannel}`, 'omn-badge-success'));
        badges.appendChild(createBadge(`Status: ${view.ticketStatus || 'OPEN'}`));
        badges.appendChild(createBadge(`Scope: ${view.companyId}`));
        (view.participatingChannels || []).forEach((ch) => {
            badges.appendChild(createBadge(`Channel: ${ch}`));
        });
    }

    const recipientInput = document.getElementById('omn-compose-recipient');
    if (recipientInput && view.customerEmail && !recipientInput.value) {
        recipientInput.value = view.customerEmail;
    }
    const handoffEndpoint = document.getElementById('omn-handoff-endpoint');
    if (handoffEndpoint && view.customerEmail && !handoffEndpoint.value) {
        handoffEndpoint.value = view.customerEmail;
    }

    renderMessagesList(view.messages || []);
    renderHandoffsList(view.handoffHistory || []);
    if (Array.isArray(view.availableChannels) && view.availableChannels.length > 0) {
        renderChannelRegistry(view.availableChannels);
    }
}

function renderMessagesList(messages = []) {
    const list = document.getElementById('omn-messages-list');
    clearElement(list);
    if (!list) return;

    messages.forEach((msg) => {
        const li = document.createElement('li');
        li.className = msg.visibility === 'INTERNAL' ? 'omn-list-item omn-internal-note' : 'omn-list-item';

        const header = document.createElement('div');
        header.style.display = 'flex';
        header.style.flexWrap = 'wrap';
        header.style.gap = '0.4rem';
        header.style.marginBottom = '0.4rem';

        header.appendChild(createBadge(msg.channelId));
        header.appendChild(createBadge(msg.direction));
        header.appendChild(createBadge(
            msg.visibility === 'INTERNAL' ? 'INTERNAL NOTE (Staff Only)' : 'PUBLIC',
            msg.visibility === 'INTERNAL' ? 'omn-badge-warning' : ''
        ));
        header.appendChild(createBadge(
            `Status: ${msg.deliveryStatus}`,
            msg.deliveryStatus === 'DELIVERED' || msg.deliveryStatus === 'READ'
                ? 'omn-badge-success'
                : (msg.deliveryStatus === 'FAILED' || msg.deliveryStatus === 'RETRY_PENDING' ? 'omn-badge-danger' : '')
        ));
        header.appendChild(createBadge(`Read Receipt: ${msg.readReceiptSupportStatus || 'UNSUPPORTED_BY_CHANNEL'}`));

        const senderLine = document.createElement('strong');
        senderLine.textContent = `${msg.senderName || msg.senderIdentity} -> ${msg.recipientIdentity}`;

        const body = document.createElement('p');
        body.style.margin = '0.4rem 0';
        body.textContent = msg.content;

        li.appendChild(header);
        li.appendChild(senderLine);
        li.appendChild(body);

        if (msg.failureReason) {
            const failNote = document.createElement('p');
            failNote.style.color = 'var(--omn-warning)';
            failNote.style.margin = '0.25rem 0';
            failNote.textContent = `Delivery Alert (${msg.failureCategory || 'ERROR'}): ${msg.failureReason}`;
            li.appendChild(failNote);
        }

        if (msg.retryEligible || msg.reconciliationRequired) {
            const retryBtn = document.createElement('button');
            retryBtn.type = 'button';
            retryBtn.className = 'omn-btn omn-btn-secondary';
            retryBtn.textContent = msg.reconciliationRequired
                ? 'Reconcile & Safe Retry'
                : `Retry Delivery (${msg.attemptCount}/${msg.maxAttempts})`;
            retryBtn.addEventListener('click', async () => {
                try {
                    await OmnichannelSupportApi.retryOrReconcileDelivery(msg.messageId, true, state.companyScope);
                    await loadConversation();
                    setStatus(`Reconciled and retried message ${msg.messageId}.`);
                } catch (err) {
                    setStatus(`Retry blocked: ${err.message}`);
                }
            });
            li.appendChild(retryBtn);
        }

        list.appendChild(li);
    });
}

function renderHandoffsList(handoffs = []) {
    const list = document.getElementById('omn-handoffs-list');
    clearElement(list);
    if (!list) return;

    if (handoffs.length === 0) {
        const empty = document.createElement('li');
        empty.className = 'omn-list-item';
        empty.textContent = 'No cross-channel handoffs recorded for this conversation yet.';
        list.appendChild(empty);
        return;
    }

    handoffs.forEach((h) => {
        const li = document.createElement('li');
        li.className = 'omn-list-item';

        const title = document.createElement('strong');
        title.textContent = `${h.sourceChannel} -> ${h.targetChannel} (${h.targetEndpoint})`;

        const reason = document.createElement('p');
        reason.style.margin = '0.35rem 0';
        reason.textContent = `Reason: ${h.handoffReason} | Initiated by: ${h.initiatedByEmail}`;

        li.appendChild(title);
        li.appendChild(reason);
        list.appendChild(li);
    });
}

export async function loadChannels() {
    try {
        const channels = await OmnichannelSupportApi.getChannels();
        state.channels = channels || [];
        renderChannelRegistry(state.channels);
    } catch (error) {
        setStatus(`Channel registry status: ${error.message}`);
    }
}

export async function loadConversation() {
    try {
        const refInput = document.getElementById('omn-ticket-ref-input');
        const scopeInput = document.getElementById('omn-company-scope-input');
        state.ticketReference = refInput ? refInput.value.trim() : 'HIRR-7K4P9X2M';
        state.companyScope = scopeInput ? scopeInput.value.trim() : 'COMP-ACME-01';

        const view = await OmnichannelSupportApi.getConversationContinuity(state.ticketReference, state.companyScope);
        renderConversationView(view);
        setStatus(`Loaded unified conversation ${view.conversationId} (${(view.messages || []).length} messages across ${(view.participatingChannels || []).join(', ')}).`);
    } catch (error) {
        setStatus(`Conversation status: ${error.message}`);
    }
}

export async function loadOperationalMetrics() {
    try {
        const metrics = await OmnichannelSupportApi.getOperationalMetrics(state.companyScope);
        const list = document.getElementById('omn-metrics-list');
        clearElement(list);
        if (!list) return;

        const lines = [
            `Operational Channels: ${metrics.totalOperationalChannels} | Unconfigured Channels: ${metrics.totalUnconfiguredChannels}`,
            `Inbound Processed: ${metrics.inboundMessagesProcessed} | Outbound Submitted: ${metrics.outboundMessagesSubmitted}`,
            `Delivered: ${metrics.deliveredMessagesCount} | Failed: ${metrics.failedMessagesCount} | Retry Pending: ${metrics.retryPendingMessagesCount}`,
            `Ambiguous Timeouts Needing Reconciliation: ${metrics.reconciliationRequiredCount}`,
            `Duplicate Webhooks Rejected: ${metrics.duplicateWebhooksRejected} | Quarantined Unverified Senders: ${metrics.quarantinedUnverifiedInboundCount}`,
            `Total Cross-Channel Handoffs: ${metrics.totalChannelHandoffs}`
        ];

        lines.forEach((line) => {
            const li = document.createElement('li');
            li.className = 'omn-list-item';
            li.textContent = line;
            list.appendChild(li);
        });
        setStatus('Loaded real omnichannel operational metrics.');
    } catch (error) {
        setStatus(`Operational metrics error: ${error.message}`);
    }
}

function initEvents() {
    initTabsKeyboardNavigation();
    refreshIdempotencyKey();

    document.getElementById('omn-load-conversation-btn')?.addEventListener('click', loadConversation);

    document.getElementById('omn-composer-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            const attachmentVal = document.getElementById('omn-compose-attachment')?.value?.trim();
            const attachments = attachmentVal
                ? [{ attachmentId: attachmentVal, fileName: attachmentVal, mimeType: 'application/pdf', sizeBytes: 24576, scanStatus: 'CLEAN' }]
                : [];

            const payload = {
                channelId: document.getElementById('omn-compose-channel')?.value || 'IN_APP',
                recipientIdentity: document.getElementById('omn-compose-recipient')?.value || '',
                visibility: document.getElementById('omn-compose-visibility')?.value || 'PUBLIC',
                content: document.getElementById('omn-compose-content')?.value || '',
                idempotencyKey: document.getElementById('omn-compose-idempotency')?.value || `OMN-IDEMP-${Date.now()}`,
                attachments
            };

            const res = await OmnichannelSupportApi.sendOutboundMessage(state.ticketReference, payload, state.companyScope);
            refreshIdempotencyKey();
            await loadConversation();
            activateTab('tab-timeline');
            setStatus(`Dispatched message ${res.messageId} via ${res.channelId} (status: ${res.deliveryStatus}, deduplicated: ${res.deduplicated}).`);
        } catch (err) {
            setStatus(`Outbound send blocked: ${err.message}`);
        }
    });

    document.getElementById('omn-handoff-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            const payload = {
                sourceChannel: document.getElementById('omn-handoff-source')?.value || 'LIVE_CHAT',
                targetChannel: document.getElementById('omn-handoff-target')?.value || 'EMAIL',
                targetEndpoint: document.getElementById('omn-handoff-endpoint')?.value || '',
                handoffReason: document.getElementById('omn-handoff-reason')?.value || ''
            };
            const res = await OmnichannelSupportApi.initiateChannelHandoff(state.ticketReference, payload, state.companyScope);
            await loadConversation();
            activateTab('tab-timeline');
            setStatus(`Completed verified handoff ${res.handoffId}: ${res.sourceChannel} -> ${res.targetChannel}.`);
        } catch (err) {
            setStatus(`Channel handoff blocked: ${err.message}`);
        }
    });

    document.getElementById('omn-preferences-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            const payload = {
                inAppEnabled: Boolean(document.getElementById('omn-pref-inapp')?.checked),
                emailEnabled: Boolean(document.getElementById('omn-pref-email')?.checked),
                liveChatEnabled: Boolean(document.getElementById('omn-pref-chat')?.checked),
                preferredChannel: document.getElementById('omn-pref-preferred-channel')?.value || 'IN_APP',
                consentEvidenceRef: 'USER_PORTAL_PREFERENCE_CENTER'
            };
            const res = await OmnichannelSupportApi.updatePreferences(payload, state.companyScope);
            setStatus(`Updated communication consent preferences (${res.preferenceId}).`);
        } catch (err) {
            setStatus(`Preference update error: ${err.message}`);
        }
    });

    document.getElementById('omn-load-metrics-btn')?.addEventListener('click', loadOperationalMetrics);
}

if (typeof document !== 'undefined') {
    document.addEventListener('DOMContentLoaded', () => {
        initEvents();
        loadChannels();
    });
}

