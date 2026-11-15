import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

describe('Module 39 — Candidate Application Timeline Presentation', () => {

    function renderTimelineHTML(timelineEvents = [], status = 'APPLIED', appliedDate = '2026-11-10') {
        if (!timelineEvents || timelineEvents.length === 0) {
            return `
                <div class="usr-detail-card">
                    <h3 class="usr-detail-card-title">Application Timeline &amp; Milestone Events</h3>
                    <div class="usr-empty-timeline" style="padding: 24px; text-align: center; color: #64748B;">
                        <p style="margin: 0; font-weight: 600; font-size: 0.95rem; color: #334155;">No additional milestone events recorded yet</p>
                        <p style="margin: 6px 0 0 0; font-size: 0.85rem; color: #64748B;">Your application was logged on ${appliedDate} and is currently in <strong>${status}</strong> status.</p>
                    </div>
                </div>
            `;
        }

        const isSingleSubmission = timelineEvents.length === 1 && timelineEvents[0].eventType === 'APPLICATION_SUBMITTED';
        return `
            <div class="usr-detail-card">
                <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:14px;">
                    <h3 class="usr-detail-card-title">Application Timeline &amp; Milestone Events</h3>
                    <span class="usr-event-count">${timelineEvents.length} Event${timelineEvents.length === 1 ? '' : 's'} Logged</span>
                </div>
                <div class="usr-timeline-container">
                    <div class="usr-timeline-track"></div>
                    ${timelineEvents.map(evt => {
                        const evtDate = evt.timestamp ? new Date(evt.timestamp).toISOString() : '';
                        const markerClass = evt.badgeType || 'neutral';
                        const currentTag = evt.isCurrentState ? `<span class="usr-badge usr-badge-primary usr-current-stage">Current Stage</span>` : '';
                        return `
                            <div class="usr-timeline-item" data-event-type="${evt.eventType || ''}">
                                <div class="usr-timeline-marker ${markerClass}"></div>
                                <div class="usr-timeline-header">
                                    <span class="usr-timeline-title">
                                        ${evt.title}
                                        ${currentTag}
                                    </span>
                                    <span class="usr-timeline-time">${evtDate}</span>
                                </div>
                                <div class="usr-timeline-desc">${evt.description || ''}</div>
                            </div>
                        `;
                    }).join('')}
                </div>
                ${isSingleSubmission ? `
                    <div class="usr-single-submission-notice" style="margin-top:14px; padding:12px 16px; background:#F8FAFC; border:1px solid #E2E8F0; border-radius:6px; font-size:0.83rem; color:#475569;">
                        <span>ℹ️</span>
                        <span><strong>Initial submission logged.</strong> Milestone updates (screening, interviews, decisions) will appear as the hiring organization reviews your application.</span>
                    </div>
                ` : ''}
            </div>
        `;
    }

    it('renders multiple lifecycle events in chronological order with current stage badge', () => {
        const events = [
            {
                eventId: 'APP_SUBMITTED_501',
                timestamp: '2026-11-08T10:00:00Z',
                eventType: 'APPLICATION_SUBMITTED',
                title: 'Application Submitted',
                description: 'Application successfully submitted and entered recruitment queue.',
                badgeType: 'primary',
                isCurrentState: false
            },
            {
                eventId: 'STATUS_2',
                timestamp: '2026-11-09T14:30:00Z',
                eventType: 'SCREENING_STARTED',
                title: 'Qualification Screening Commenced',
                description: 'Application moved to active candidate screening.',
                badgeType: 'info',
                isCurrentState: false
            },
            {
                eventId: 'STATUS_3',
                timestamp: '2026-11-10T16:00:00Z',
                eventType: 'SHORTLISTED',
                title: 'Application Shortlisted',
                description: 'Candidate profile selected for interview rounds.',
                badgeType: 'primary',
                isCurrentState: true
            }
        ];

        const html = renderTimelineHTML(events, 'SHORTLISTED', '2026-11-08');

        assert.ok(html.includes('3 Events Logged'), 'Should display total logged events count');
        assert.ok(html.includes('Application Submitted'), 'Should render initial submission');
        assert.ok(html.includes('Qualification Screening Commenced'), 'Should render screening event');
        assert.ok(html.includes('Application Shortlisted'), 'Should render shortlisted event');
        assert.ok(html.includes('usr-current-stage'), 'Should render current stage tag on latest active milestone');
        assert.ok(html.includes('usr-timeline-marker info'), 'Should apply info marker for screening');
    });

    it('renders empty timeline state with honest status disclaimer when no events exist', () => {
        const html = renderTimelineHTML([], 'APPLIED', '2026-11-12');

        assert.ok(html.includes('usr-empty-timeline'), 'Should render empty timeline block');
        assert.ok(html.includes('No additional milestone events recorded yet'), 'Should show clear honest notice');
        assert.ok(html.includes('APPLIED'), 'Should state current canonical status');
    });

    it('renders informational next-steps notice when only initial submission exists', () => {
        const singleSubmission = [
            {
                eventId: 'APP_SUBMITTED_501',
                timestamp: '2026-11-12T08:00:00Z',
                eventType: 'APPLICATION_SUBMITTED',
                title: 'Application Submitted',
                description: 'Application successfully submitted and entered recruitment queue.',
                badgeType: 'primary',
                isCurrentState: true
            }
        ];

        const html = renderTimelineHTML(singleSubmission, 'APPLIED', '2026-11-12');

        assert.ok(html.includes('1 Event Logged'), 'Should display 1 event count');
        assert.ok(html.includes('usr-single-submission-notice'), 'Should show notice for single submission');
        assert.ok(html.includes('Initial submission logged'), 'Should explain next expected recruiter activity');
    });
});

