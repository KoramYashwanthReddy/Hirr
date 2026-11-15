import { AgentCopilotApi } from './copilot.api.js';

let currentTicket = 'HIRR-TK-1001';
let currentDraftId = null;

document.addEventListener('DOMContentLoaded', async () => {
    initMetrics();
    initInspector();
    initDraftControls();
    initSummaryControls();
    await loadTicketWorkspace(currentTicket);
});

async function initMetrics() {
    try {
        const metrics = await AgentCopilotApi.getMetrics();
        document.getElementById('m-drafts-total').textContent = metrics.totalDraftsGenerated || 0;
        document.getElementById('m-drafts-inserted').textContent = metrics.totalDraftsInserted || 0;
        document.getElementById('m-draft-rate').textContent = `${metrics.draftAdoptionRatePercentage || 0}%`;
        document.getElementById('m-summaries-total').textContent = metrics.totalSummariesGenerated || 0;
        document.getElementById('m-recs-total').textContent = metrics.totalRecommendationsGenerated || 0;
        document.getElementById('m-recs-rate').textContent = `${metrics.recommendationAcceptanceRatePercentage || 0}%`;
    } catch (e) {
        console.warn('Metrics failed to load:', e);
    }
}

function initInspector() {
    const input = document.getElementById('ticket-ref-input');
    const btn = document.getElementById('btn-load-ticket');

    btn.addEventListener('click', () => {
        const ref = input.value.trim();
        if (ref) {
            currentTicket = ref;
            loadTicketWorkspace(ref);
        }
    });
}

async function loadTicketWorkspace(ticketRef) {
    try {
        const overview = await AgentCopilotApi.getOverview(ticketRef);
        renderOverview(overview);
    } catch (err) {
        console.error('Failed to load copilot workspace:', err);
    }
}

function renderOverview(overview) {
    // 1. Summary
    if (overview.latestSummary) {
        renderSummary(overview.latestSummary);
    }
    const stalenessBadge = document.getElementById('summary-staleness-badge');
    if (overview.isSummaryStale) {
        stalenessBadge.style.display = 'inline-flex';
    } else {
        stalenessBadge.style.display = 'none';
    }

    // 2. Draft
    if (overview.latestDraft) {
        currentDraftId = overview.latestDraft.draftId;
        document.getElementById('ai-draft-textarea').value = overview.latestDraft.draftContent || '';
        document.getElementById('draft-status-badge').textContent = overview.latestDraft.status || 'READY';
    }

    // 3. Troubleshooting Recs
    if (overview.troubleshootingRecommendations) {
        renderRecommendations(overview.troubleshootingRecommendations);
    }
}

function renderSummary(s) {
    document.getElementById('sum-issue').textContent = s.issueOverview || 'N/A';
    document.getElementById('sum-objective').textContent = s.customerObjective || 'N/A';
    document.getElementById('sum-facts').textContent = s.importantFacts || 'N/A';
    document.getElementById('sum-actions').textContent = s.attemptedActions || 'N/A';
    document.getElementById('sum-status').textContent = s.currentStatus || 'OPEN';
    document.getElementById('sum-questions').textContent = s.outstandingQuestions || 'None';
    document.getElementById('sum-steps').textContent = s.suggestedNextSteps || 'N/A';
}

function renderRecommendations(recs) {
    const container = document.getElementById('troubleshooting-list');
    const countBadge = document.getElementById('recs-count-badge');
    container.innerHTML = '';
    countBadge.textContent = `${recs.length} steps`;

    recs.forEach(r => {
        const card = document.createElement('div');
        card.className = 'rec-card';
        card.innerHTML = `
            <div class="rec-card-header">
                <span class="rec-title">${escapeHtml(r.title)}</span>
                <span class="badge ${r.decisionStatus === 'ACCEPTED' ? 'badge-success' : ''}">${r.decisionStatus}</span>
            </div>
            <p class="rec-desc">${escapeHtml(r.description)}</p>
            <div class="rec-meta">
                <span><strong>Rationale:</strong> ${escapeHtml(r.rationale)}</span>
                ${r.isPreviouslyAttempted ? '<span class="tag-attempted">Previously Attempted</span>' : ''}
            </div>
            <div class="rec-actions">
                <button type="button" class="btn-rec accept" data-id="${r.recommendationId}">Accept Step</button>
                <button type="button" class="btn-rec reject" data-id="${r.recommendationId}">Dismiss</button>
            </div>
        `;

        card.querySelector('.btn-rec.accept').addEventListener('click', async () => {
            await AgentCopilotApi.decideRecommendation(currentTicket, r.recommendationId, { decision: 'ACCEPTED', reviewNotes: 'Accepted by agent.' });
            card.querySelector('.badge').textContent = 'ACCEPTED';
            card.querySelector('.badge').className = 'badge badge-success';
        });

        card.querySelector('.btn-rec.reject').addEventListener('click', async () => {
            await AgentCopilotApi.decideRecommendation(currentTicket, r.recommendationId, { decision: 'REJECTED', reviewNotes: 'Rejected by agent.' });
            card.querySelector('.badge').textContent = 'REJECTED';
            card.querySelector('.badge').className = 'badge';
        });

        container.appendChild(card);
    });
}

function initDraftControls() {
    const draftTextarea = document.getElementById('ai-draft-textarea');
    const canonicalComposer = document.getElementById('canonical-composer');
    const insertBtn = document.getElementById('btn-insert-composer');
    const discardBtn = document.getElementById('btn-discard-draft');
    const regenBtn = document.getElementById('btn-regenerate-draft');
    const manualSendBtn = document.getElementById('btn-manual-send');

    // Refinement buttons
    document.querySelectorAll('.btn-refine').forEach(btn => {
        btn.addEventListener('click', async () => {
            const refType = btn.getAttribute('data-type');
            const res = await AgentCopilotApi.generateDraft(currentTicket, { refinementType: refType });
            currentDraftId = res.draftId;
            draftTextarea.value = res.draftContent;
            document.getElementById('draft-status-badge').textContent = 'READY';
        });
    });

    insertBtn.addEventListener('click', async () => {
        if (!draftTextarea.value.trim()) return;
        canonicalComposer.value = draftTextarea.value;
        if (currentDraftId) {
            await AgentCopilotApi.markDraftInserted(currentTicket, currentDraftId);
            document.getElementById('draft-status-badge').textContent = 'INSERTED';
        }
        alert('Draft inserted into reply composer! Please review before manually sending.');
    });

    discardBtn.addEventListener('click', async () => {
        if (currentDraftId) {
            await AgentCopilotApi.discardDraft(currentTicket, currentDraftId);
            document.getElementById('draft-status-badge').textContent = 'DISCARDED';
            draftTextarea.value = '';
        }
    });

    regenBtn.addEventListener('click', async () => {
        const res = await AgentCopilotApi.generateDraft(currentTicket, {});
        currentDraftId = res.draftId;
        draftTextarea.value = res.draftContent;
        document.getElementById('draft-status-badge').textContent = 'READY';
    });

    manualSendBtn.addEventListener('click', () => {
        const msg = canonicalComposer.value.trim();
        if (!msg) {
            alert('Reply composer is empty. Please draft a message before sending.');
            return;
        }
        alert(`Message sent to customer through canonical SupportConversationService:\n\n"${msg.substring(0, 80)}..."`);
        canonicalComposer.value = '';
    });
}

function initSummaryControls() {
    const refreshBtn = document.getElementById('btn-refresh-summary');
    refreshBtn.addEventListener('click', async () => {
        const sum = await AgentCopilotApi.refreshSummary(currentTicket);
        renderSummary(sum);
        document.getElementById('summary-staleness-badge').style.display = 'none';
    });
}

function escapeHtml(str) {
    if (!str) return '';
    const div = document.createElement('div');
    div.textContent = str;
    return div.innerHTML;
}

