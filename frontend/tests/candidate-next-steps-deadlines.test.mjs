import test from 'node:test';
import assert from 'node:assert/strict';

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function renderNextStepsHtml(summary) {
    const nextSteps = summary?.nextSteps || [];
    if (!nextSteps.length) return '';

    return `
        <div class="usr-next-steps-card">
            <div class="usr-next-steps-list">
                ${nextSteps.map(step => {
                    const isCandidate = step.ownerType === 'CANDIDATE';
                    const isCompleted = step.completed || step.status === 'COMPLETED';
                    const isMandatory = step.obligationType === 'MANDATORY';
                    const isOptional = step.obligationType === 'OPTIONAL';
                    
                    let cardClass = isCompleted ? 'step-completed' : (isCandidate ? 'candidate-action' : 'employer-action');
                    let ownerBadge = isCandidate 
                        ? `<span class="usr-badge usr-badge-primary">Candidate Action</span>`
                        : `<span class="usr-badge usr-badge-secondary">Employer Responsibility</span>`;
                    
                    let obligationBadge = isMandatory 
                        ? `<span class="usr-badge usr-badge-danger">Required</span>`
                        : (isOptional ? `<span class="usr-badge usr-badge-warning">Optional</span>` : '');

                    let statusBadge = isCompleted 
                        ? `<span class="usr-badge usr-badge-success">Completed</span>`
                        : (step.status === 'WAITING_ON_EMPLOYER' ? `<span class="usr-badge usr-badge-secondary">Awaiting Employer</span>` : '');

                    return `
                        <div class="usr-next-step-item ${cardClass}">
                            <div class="usr-next-step-title">
                                <span>${escapeHtml(step.title)}</span>
                                ${ownerBadge}
                                ${obligationBadge}
                                ${statusBadge}
                            </div>
                            <div class="usr-next-step-desc">${escapeHtml(step.description)}</div>
                            ${step.actionUrl ? `<a href="${escapeHtml(step.actionUrl)}" class="usr-btn">${escapeHtml(step.actionLabel || 'View')}</a>` : ''}
                        </div>
                    `;
                }).join('')}
            </div>
        </div>
    `;
}

function renderDeadlinesHtml(summary) {
    const deadlines = summary?.deadlines || [];
    const hasConfirmed = summary?.hasConfirmedDeadlines;

    if (!hasConfirmed) {
        return `
            <div class="usr-deadlines-card">
                <div class="usr-deadlines-empty">
                    <strong>No confirmed deadlines currently active.</strong> HirrApp reports authoritative schedules set by the hiring team and never fabricates speculative dates.
                </div>
            </div>
        `;
    }

    return `
        <div class="usr-deadlines-card">
            <div class="usr-deadlines-list">
                ${deadlines.map(d => {
                    if (!d.confirmed) return '';
                    const statusKey = (d.status || 'UPCOMING').toLowerCase();
                    let chipText = d.status || 'UPCOMING';
                    if (d.remainingDays !== null && d.remainingDays !== undefined && (d.status === 'UPCOMING' || d.status === 'APPROACHING')) {
                        chipText = d.remainingDays > 0 ? `${d.remainingDays}d remaining` : `${d.remainingHours || 0}h remaining`;
                    } else if (d.status === 'DUE') {
                        chipText = 'Due Today';
                    } else if (d.status === 'PASSED') {
                        chipText = 'Deadline Passed';
                    }

                    return `
                        <div class="usr-deadline-item">
                            <span class="usr-deadline-title">${escapeHtml(d.deadlineTypeDisplayName || d.deadlineType)}</span>
                            <span class="usr-deadline-chip ${statusKey}">${escapeHtml(chipText)}</span>
                            <span class="usr-deadline-source">${escapeHtml(d.sourceDescription || '')}</span>
                            ${d.associatedActionUrl ? `<a href="${escapeHtml(d.associatedActionUrl)}">${escapeHtml(d.associatedActionLabel || 'Action')}</a>` : ''}
                        </div>
                    `;
                }).join('')}
            </div>
        </div>
    `;
}

function renderProvenanceHtml(summary) {
    const indicators = summary?.provenanceIndicators || [];
    if (!indicators.length) return '';

    return `
        <div class="usr-provenance-card">
            ${indicators.map(ind => {
                const provType = ind.provenanceType || 'NOT_AVAILABLE';
                const badgeClass = provType.toLowerCase().replace(/_/g, '-');
                const labelText = provType.replace(/_/g, ' ');
                return `
                    <div class="usr-provenance-item">
                        <span class="usr-prov-label">${escapeHtml(ind.label)}</span>
                        <span class="usr-prov-badge ${badgeClass}">${escapeHtml(labelText)}</span>
                        <span class="usr-prov-exp">${escapeHtml(ind.explanation)}</span>
                    </div>
                `;
            }).join('')}
        </div>
    `;
}

test('Module 40 — Next Steps & Candidate vs Employer Ownership', () => {
    const summary = {
        applicationId: 401,
        canonicalStatus: 'INTERVIEW',
        nextSteps: [
            {
                id: 'STEP_ATTEND_INTERVIEW_1',
                title: 'Attend System Architecture Round',
                description: 'Review system design concepts and join video conference on time.',
                ownerType: 'CANDIDATE',
                obligationType: 'MANDATORY',
                status: 'PENDING',
                completed: false,
                actionUrl: '/app/user/interviews/interviews.html',
                actionLabel: 'Open Interview Details'
            },
            {
                id: 'STEP_COORDINATOR_FEEDBACK',
                title: 'Panel Evaluation Compilation',
                description: 'The recruitment team is aggregating panel scorecards following your session.',
                ownerType: 'EMPLOYER',
                obligationType: 'INFORMATIONAL',
                status: 'WAITING_ON_EMPLOYER',
                completed: false
            }
        ]
    };

    const html = renderNextStepsHtml(summary);

    assert.ok(html.includes('Candidate Action'), 'Should clearly display Candidate Action for candidate-owned task');
    assert.ok(html.includes('Employer Responsibility'), 'Should clearly display Employer Responsibility for employer duties');
    assert.ok(html.includes('Required'), 'Should display Required badge for mandatory obligation');
    assert.ok(html.includes('Awaiting Employer'), 'Should display Awaiting Employer status badge');
    assert.ok(html.includes('Open Interview Details'), 'Should render deep link for candidate interview task');
});

test('Module 40 — Deadlines Honesty & Unavailable State Handling', () => {
    // 1. With confirmed deadlines
    const summaryWithDeadlines = {
        hasConfirmedDeadlines: true,
        deadlines: [
            {
                deadlineId: 'OFFER_10',
                deadlineType: 'OFFER_EXPIRATION',
                deadlineTypeDisplayName: 'Job Offer Decision Deadline',
                status: 'UPCOMING',
                confirmed: true,
                remainingDays: 3,
                remainingHours: 72,
                sourceDescription: 'Formal expiration date for extended employment offer'
            }
        ]
    };

    const htmlWith = renderDeadlinesHtml(summaryWithDeadlines);
    assert.ok(htmlWith.includes('3d remaining'), 'Should render remaining days countdown');
    assert.ok(htmlWith.includes('Job Offer Decision Deadline'), 'Should render deadline title');

    // 2. Without confirmed deadlines (No fabricated dates!)
    const summaryWithoutDeadlines = {
        hasConfirmedDeadlines: false,
        deadlines: [
            {
                deadlineId: 'NO_CONFIRMED_DEADLINE',
                deadlineType: 'UNAVAILABLE',
                confirmed: false
            }
        ]
    };

    const htmlWithout = renderDeadlinesHtml(summaryWithoutDeadlines);
    assert.ok(htmlWithout.includes('No confirmed deadlines currently active'), 'Must explicitly indicate unavailable deadline');
    assert.ok(htmlWithout.includes('never fabricates speculative dates'), 'Must reinforce data integrity disclaimer');
});

test('Module 40 — Data Provenance Transparency Indicators', () => {
    const summary = {
        provenanceIndicators: [
            {
                fieldKey: 'canonicalStatus',
                label: 'Application Pipeline Status',
                provenanceType: 'CONFIRMED_FACT',
                explanation: 'Authoritative state confirmed directly in hiring organization database.'
            },
            {
                fieldKey: 'activeCommitment',
                label: 'Recruiter Response Commitment',
                provenanceType: 'EMPLOYER_SLA',
                explanation: 'Recruiter-stated response commitment target window for this application.'
            },
            {
                fieldKey: 'historicalResponsiveness',
                label: 'Historical Recruiter Responsiveness',
                provenanceType: 'HISTORICAL_AGGREGATE',
                explanation: 'Aggregated past employer responsiveness metrics.'
            }
        ]
    };

    const html = renderProvenanceHtml(summary);
    assert.ok(html.includes('confirmed-fact'), 'Should render confirmed-fact badge');
    assert.ok(html.includes('employer-sla'), 'Should render employer-sla badge');
    assert.ok(html.includes('historical-aggregate'), 'Should render historical-aggregate badge');
});

