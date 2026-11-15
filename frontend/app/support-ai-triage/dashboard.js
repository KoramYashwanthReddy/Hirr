/**
 * HirrApp Intelligent Ticket Triage Workspace Controller
 * Module 82: Intelligent Ticket Classification, Duplicate Detection & Routing Recommendations
 */
document.addEventListener('DOMContentLoaded', () => {
    loadMetrics();
    loadTicketTriage();

    const decisionSelect = document.getElementById('modal-classification-decision');
    if (decisionSelect) {
        decisionSelect.addEventListener('change', (e) => {
            const group = document.getElementById('group-corrected-cat');
            if (group) group.style.display = e.target.value === 'CORRECTED' ? 'block' : 'none';
        });
    }
});

function getTargetRef() {
    return document.getElementById('target-ticket-ref').value.trim() || 'HIRR-TK-1001';
}

async function loadMetrics() {
    try {
        const metrics = await window.ticketTriageApi.getWorkspaceMetrics();
        document.getElementById('val-total-classifications').textContent = metrics.totalClassifications;
        document.getElementById('val-pending-reviews').textContent = metrics.pendingClassificationReviews;
        document.getElementById('val-accepted-class').textContent = metrics.acceptedClassifications;
        document.getElementById('val-corrected-class').textContent = metrics.correctedClassifications;
        document.getElementById('val-detected-dups').textContent = metrics.totalDuplicateMatchesDetected;
        document.getElementById('val-confirmed-dups').textContent = metrics.confirmedDuplicatesCount;
        document.getElementById('val-total-routings').textContent = metrics.totalRoutingRecommendations;
        document.getElementById('val-accepted-routings').textContent = metrics.acceptedRoutingCount;
    } catch (e) {
        console.warn('Could not load workspace metrics:', e);
    }
}

async function loadTicketTriage() {
    const ref = getTargetRef();
    try {
        const overview = await window.ticketTriageApi.getTriageOverview(ref);
        renderClassification(overview.latestClassification);
        renderDuplicates(overview.duplicateCandidates);
        renderRouting(overview.routingRecommendations);
    } catch (e) {
        console.error('Failed to load triage overview:', e);
    }
}

async function runFullPipeline() {
    const ref = getTargetRef();
    try {
        const overview = await window.ticketTriageApi.runFullTriage(ref);
        renderClassification(overview.latestClassification);
        renderDuplicates(overview.duplicateCandidates);
        renderRouting(overview.routingRecommendations);
        loadMetrics();
    } catch (e) {
        alert('Triage pipeline error: ' + e.message);
    }
}

// --- Classification ---
function renderClassification(c) {
    const box = document.getElementById('classification-content');
    if (!c) {
        box.innerHTML = '<p style="color: var(--text-muted);">No classification recorded for this ticket.</p>';
        return;
    }

    box.innerHTML = `
        <div style="background: #0f172a; padding: 16px; border-radius: 6px; border: 1px solid var(--border-color);">
            <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px;">
                <span style="font-size: 16px; font-weight: 700; color: var(--accent-blue);">${escapeHtml(c.suggestedCategoryName)}</span>
                <span class="badge ${c.status === 'ACCEPTED' ? 'success' : (c.status === 'CORRECTED' ? 'purple' : 'warning')}">${escapeHtml(c.status)}</span>
            </div>
            <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 8px; font-size: 13px; margin-bottom: 12px;">
                <div><strong>Suggested Priority:</strong> <span class="badge danger">${escapeHtml(c.suggestedPriority || 'P2')}</span></div>
                <div><strong>Confidence:</strong> ${(Number(c.confidenceScore) * 100).toFixed(1)}%</div>
                <div><strong>Urgency / Impact:</strong> ${escapeHtml(c.suggestedUrgency || 'MEDIUM')} / ${escapeHtml(c.suggestedImpact || 'MEDIUM')}</div>
                <div><strong>Method:</strong> <code>${escapeHtml(c.classificationMethod)}</code></div>
            </div>
            <p style="font-size: 13px; color: var(--text-muted); margin: 8px 0;"><strong>Rationale:</strong> ${escapeHtml(c.rationale)}</p>
            ${c.status === 'SUGGESTED' ? `
                <div style="margin-top: 14px;">
                    <button class="btn btn-primary" onclick="openReviewClassificationModal(${c.id})">Review & Accept</button>
                </div>
            ` : `<div style="font-size: 12px; color: var(--accent-green); margin-top: 8px;">Reviewed by ${escapeHtml(c.reviewedByUserId || 'Staff')}</div>`}
        </div>
    `;
}

async function requestClassification() {
    const ref = getTargetRef();
    try {
        const c = await window.ticketTriageApi.requestClassification(ref);
        renderClassification(c);
        loadMetrics();
    } catch (e) {
        alert('Classification request failed: ' + e.message);
    }
}

function openReviewClassificationModal(id) {
    document.getElementById('modal-classification-id').value = id;
    document.getElementById('modal-classification-decision').value = 'ACCEPTED';
    document.getElementById('group-corrected-cat').style.display = 'none';
    document.getElementById('modal-classification-notes').value = '';
    document.getElementById('review-classification-modal').style.display = 'flex';
}

async function submitClassificationReview() {
    const ref = getTargetRef();
    const id = document.getElementById('modal-classification-id').value;
    const payload = {
        decision: document.getElementById('modal-classification-decision').value,
        correctedCategoryName: document.getElementById('modal-corrected-category').value,
        reviewNotes: document.getElementById('modal-classification-notes').value
    };

    try {
        const res = await window.ticketTriageApi.reviewClassification(ref, id, payload);
        closeModal('review-classification-modal');
        renderClassification(res);
        loadMetrics();
    } catch (e) {
        alert('Review submission failed: ' + e.message);
    }
}

// --- Duplicates ---
function renderDuplicates(list) {
    const tbody = document.getElementById('duplicate-table-body');
    const banner = document.getElementById('duplicate-warning-banner');
    if (!list || list.length === 0) {
        tbody.innerHTML = '<tr><td colspan="5" style="color: var(--text-muted);">No duplicate candidate tickets found.</td></tr>';
        if (banner) banner.style.display = 'none';
        return;
    }

    if (banner) banner.style.display = 'block';
    tbody.innerHTML = list.map(d => `
        <tr>
            <td>
                <strong>${escapeHtml(d.candidateTicketReference)}</strong><br>
                <small style="color: var(--text-muted);">${escapeHtml(d.candidateSubject)}</small>
            </td>
            <td><strong>${(Number(d.similarityScore) * 100).toFixed(0)}%</strong></td>
            <td><span class="badge ${d.matchType === 'STRONG_DUPLICATE' ? 'danger' : 'info'}">${escapeHtml(d.matchType)}</span></td>
            <td><span class="badge ${d.status === 'CONFIRMED_DUPLICATE' ? 'warning' : 'secondary'}">${escapeHtml(d.status)}</span></td>
            <td>
                ${d.status === 'DETECTED' ? `
                    <button class="btn btn-secondary" onclick="openReviewDuplicateModal(${d.id})">Review</button>
                ` : `<span style="font-size: 11px; color: var(--text-muted);">${escapeHtml(d.status)}</span>`}
            </td>
        </tr>
    `).join('');
}

async function detectDuplicates() {
    const ref = getTargetRef();
    try {
        const dups = await window.ticketTriageApi.detectDuplicates(ref);
        renderDuplicates(dups);
        loadMetrics();
    } catch (e) {
        alert('Duplicate detection failed: ' + e.message);
    }
}

function openReviewDuplicateModal(id) {
    document.getElementById('modal-duplicate-id').value = id;
    document.getElementById('modal-duplicate-decision').value = 'CONFIRMED_DUPLICATE';
    document.getElementById('modal-duplicate-notes').value = '';
    document.getElementById('review-duplicate-modal').style.display = 'flex';
}

async function submitDuplicateReview() {
    const ref = getTargetRef();
    const id = document.getElementById('modal-duplicate-id').value;
    const payload = {
        decision: document.getElementById('modal-duplicate-decision').value,
        reviewNotes: document.getElementById('modal-duplicate-notes').value
    };

    try {
        await window.ticketTriageApi.reviewDuplicate(ref, id, payload);
        closeModal('review-duplicate-modal');
        const dups = await window.ticketTriageApi.getDuplicates(ref);
        renderDuplicates(dups);
        loadMetrics();
    } catch (e) {
        alert('Duplicate review failed: ' + e.message);
    }
}

// --- Routing ---
function renderRouting(list) {
    const tbody = document.getElementById('routing-table-body');
    if (!list || list.length === 0) {
        tbody.innerHTML = '<tr><td colspan="5" style="color: var(--text-muted);">No routing recommendations generated.</td></tr>';
        return;
    }

    tbody.innerHTML = list.map(r => `
        <tr>
            <td>
                <strong>${escapeHtml(r.recommendedQueueName)}</strong><br>
                <small style="color: var(--text-muted);">${escapeHtml(r.recommendedTeamName)}</small>
            </td>
            <td>${(Number(r.routingScore) * 100).toFixed(0)}%</td>
            <td><code>${escapeHtml(r.recommendationBasis)}</code></td>
            <td><span class="badge ${r.status === 'ACCEPTED' ? 'success' : (r.status === 'REJECTED' ? 'danger' : 'info')}">${escapeHtml(r.status)}</span></td>
            <td>
                ${r.status === 'GENERATED' ? `
                    <div style="display: flex; gap: 6px;">
                        <button class="btn btn-success" onclick="decideRouting(${r.id}, 'ACCEPTED')">Accept</button>
                        <button class="btn btn-danger" onclick="decideRouting(${r.id}, 'REJECTED')">Reject</button>
                    </div>
                ` : `<span style="font-size: 11px; color: var(--text-muted);">${escapeHtml(r.status)}</span>`}
            </td>
        </tr>
    `).join('');
}

async function generateRouting() {
    const ref = getTargetRef();
    try {
        const routings = await window.ticketTriageApi.generateRouting(ref);
        renderRouting(routings);
        loadMetrics();
    } catch (e) {
        alert('Routing generation failed: ' + e.message);
    }
}

async function decideRouting(id, decision) {
    const ref = getTargetRef();
    try {
        await window.ticketTriageApi.decideRouting(ref, id, { decision, decisionNotes: 'Reviewer decision from UI' });
        const routings = await window.ticketTriageApi.getRouting(ref);
        renderRouting(routings);
        loadMetrics();
    } catch (e) {
        alert('Routing decision failed: ' + e.message);
    }
}

function closeModal(modalId) {
    const m = document.getElementById(modalId);
    if (m) m.style.display = 'none';
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

