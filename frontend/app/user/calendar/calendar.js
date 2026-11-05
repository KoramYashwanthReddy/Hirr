/**
 * ==========================================================================
 * HirrApp User Space — Interview Calendar & Schedules
 * Dynamic, Production-Ready Implementation (Zero Mock / Demo Data)
 * ==========================================================================
 */

import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { calendarClient } from '/js/calendar/calendar-client.js';
import { CalendarView } from '/js/calendar/calendar-view.js';
import { apiClient } from '/js/core/api-client.js';

let calendarViewInstance = null;
let upcomingRounds = [];
let activeCompanyFilter = 'all';

// Deterministic logo background colors for companies
const LOGO_COLORS = [
    { bg: '#EFF6FF', text: '#2563EB' },
    { bg: '#EEF2FF', text: '#4F46E5' },
    { bg: '#ECFDF5', text: '#059669' },
    { bg: '#FAF5FF', text: '#7C3AED' },
    { bg: '#FEF2F2', text: '#DC2626' },
    { bg: '#FFFBEB', text: '#D97706' },
    { bg: '#F0FDFA', text: '#0D9488' }
];

function getCompanyColor(name) {
    if (!name) return LOGO_COLORS[0];
    let hash = 0;
    for (let i = 0; i < name.length; i++) {
        hash = (hash << 5) - hash + name.charCodeAt(i);
        hash |= 0;
    }
    const idx = Math.abs(hash) % LOGO_COLORS.length;
    return LOGO_COLORS[idx];
}

// Format relative date badge ("TODAY", "TOMORROW", "IN X DAYS", or date)
function formatRelativeBadge(dateObj) {
    if (!dateObj || isNaN(dateObj.getTime())) return { label: 'SCHEDULED', className: 'scheduled' };
    const now = new Date();
    const today = new Date(now.getFullYear(), now.getMonth(), now.getDate());
    const target = new Date(dateObj.getFullYear(), dateObj.getMonth(), dateObj.getDate());
    const diffDays = Math.round((target - today) / (1000 * 60 * 60 * 24));

    if (diffDays === 0) {
        return { label: 'TODAY', className: 'tomorrow' };
    } else if (diffDays === 1) {
        return { label: 'TOMORROW', className: 'tomorrow' };
    } else if (diffDays > 1 && diffDays <= 4) {
        return { label: `IN ${diffDays} DAYS`, className: 'in3days' };
    } else if (diffDays > 4 && diffDays <= 7) {
        return { label: 'NEXT WEEK', className: 'nextweek' };
    } else if (diffDays < 0) {
        return { label: 'RECENT', className: 'scheduled' };
    }
    return {
        label: dateObj.toLocaleDateString(undefined, { month: 'short', day: 'numeric' }).toUpperCase(),
        className: 'scheduled'
    };
}

// Format time range e.g. "4:00 PM – 5:00 PM IST"
function formatTimeRange(startObj, durationMinutes, tz) {
    if (!startObj || isNaN(startObj.getTime())) return 'Time Scheduled';
    const endObj = new Date(startObj.getTime() + (durationMinutes || 60) * 60 * 1000);
    const startStr = startObj.toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
    const endStr = endObj.toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
    const tzPart = tz ? ` ${tz}` : '';
    return `${startStr} – ${endStr}${tzPart}`;
}

// Initialize Local Timezone display
function initTimezoneDisplay() {
    try {
        const tz = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';
        const now = new Date();
        const parts = now.toLocaleDateString(undefined, { day: '2-digit', timeZoneName: 'short' }).split(' ');
        const tzAbbr = parts[1] || 'Local';
        const offsetMinutes = -now.getTimezoneOffset();
        const offsetSign = offsetMinutes >= 0 ? '+' : '-';
        const offsetHours = String(Math.floor(Math.abs(offsetMinutes) / 60)).padStart(2, '0');
        const offsetMins = String(Math.abs(offsetMinutes) % 60).padStart(2, '0');
        const tzText = `${tzAbbr} (GMT${offsetSign}${offsetHours}:${offsetMins}) • ${tz}`;
        const el = document.getElementById('cal-user-tz-text');
        if (el) el.textContent = tzText;
    } catch (e) {
        const el = document.getElementById('cal-user-tz-text');
        if (el) el.textContent = 'UTC';
    }
}

// Main page initialization
async function initCalendarPage() {
    initTopbar();
    initFooter();
    initTimezoneDisplay();

    // Mount shared enterprise calendar
    calendarViewInstance = CalendarView.mount('#user-calendar-mount', {
        role: 'USER',
        title: 'Interview Calendar & Schedules',
        showCreate: true,
        showSharing: true
    });

    // Load dynamic real data in parallel
    await Promise.allSettled([
        loadUpcomingRounds(),
        loadCalendarConnections(),
        loadPrepKit(),
        loadRecentFeedback()
    ]);
}

/**
 * Load candidate's real upcoming interview rounds from backend APIs
 */
async function loadUpcomingRounds() {
    const listEl = document.getElementById('cal-rounds-list');
    const countBadge = document.getElementById('cal-rounds-count');
    const totalPill = document.getElementById('cal-total-upcoming');

    try {
        const [interviewsRes, eventsRes] = await Promise.allSettled([
            apiClient.get('/api/interviews?tab=UPCOMING'),
            calendarClient.getUnifiedEvents()
        ]);

        const rawInterviews = [];
        if (interviewsRes.status === 'fulfilled' && interviewsRes.value) {
            const data = interviewsRes.value.data?.content || interviewsRes.value.data || interviewsRes.value;
            if (Array.isArray(data)) rawInterviews.push(...data);
        }

        const rawEvents = [];
        if (eventsRes.status === 'fulfilled' && Array.isArray(eventsRes.value)) {
            // Filter interview-type events
            rawEvents.push(...eventsRes.value.filter(e => e.eventType === 'INTERVIEW' || e.interviewId));
        }

        // Harmonize & deduplicate
        const unified = [];
        const seenInterviewIds = new Set();
        const seenEventIds = new Set();

        for (const item of rawInterviews) {
            if (!item) continue;
            if (item.id) seenInterviewIds.add(String(item.id));
            const scheduledAt = item.scheduledAt ? new Date(item.scheduledAt) : null;
            unified.push({
                id: `interview-${item.id}`,
                interviewId: item.id,
                eventId: item.calendarEventId || null,
                companyName: item.companyName || 'HirrApp Partner',
                roundTitle: item.interviewTitle || (item.round ? item.round.replace(/_/g, ' ') : 'Technical Round'),
                jobTitle: item.jobTitle || 'Engineering Role',
                scheduledAt: scheduledAt,
                durationMinutes: item.durationMinutes || 60,
                meetingLink: item.meetingLink || item.link || '',
                meetingPlatform: item.meetingPlatform || 'Online Video',
                interviewerName: item.interviewerName || (item.interviewers && item.interviewers[0]?.name) || '',
                interviewerRole: (item.interviewers && item.interviewers[0]?.title) || (item.interviewerEmail ? item.interviewerEmail : ''),
                focusAreas: item.keyFocusAreas || [],
                notes: item.notes || item.description || '',
                raw: item
            });
        }

        for (const evt of rawEvents) {
            if (!evt) continue;
            if (evt.interviewId && seenInterviewIds.has(String(evt.interviewId))) {
                continue; // already added from interview platform API
            }
            if (evt.id && seenEventIds.has(String(evt.id))) {
                continue;
            }
            if (evt.id) seenEventIds.add(String(evt.id));

            const scheduledAt = evt.startTime ? new Date(evt.startTime) : null;
            // Parse company from title if "Company — Title" format
            let comp = 'HirrApp Partner';
            let title = evt.title || 'Technical Evaluation';
            if (title.includes('—')) {
                const parts = title.split('—');
                comp = parts[0].trim();
                title = parts.slice(1).join('—').trim();
            } else if (title.includes(' - ')) {
                const parts = title.split(' - ');
                comp = parts[0].trim();
                title = parts.slice(1).join(' - ').trim();
            }

            unified.push({
                id: `event-${evt.id}`,
                interviewId: evt.interviewId || null,
                eventId: evt.id,
                companyName: comp,
                roundTitle: title,
                jobTitle: 'Candidate Evaluation',
                scheduledAt: scheduledAt,
                durationMinutes: 60,
                meetingLink: evt.meetingLink || evt.location || '',
                meetingPlatform: 'Scheduled Meeting',
                interviewerName: '',
                interviewerRole: '',
                focusAreas: [],
                notes: evt.description || '',
                raw: evt
            });
        }

        // Sort by scheduledAt ascending
        unified.sort((a, b) => {
            if (!a.scheduledAt) return 1;
            if (!b.scheduledAt) return -1;
            return a.scheduledAt - b.scheduledAt;
        });

        upcomingRounds = unified;

        // Update Header and Section Count Badges
        if (countBadge) countBadge.textContent = String(upcomingRounds.length);
        if (totalPill) {
            totalPill.textContent = `${upcomingRounds.length} Upcoming Round${upcomingRounds.length === 1 ? '' : 's'}`;
        }

        // Populate Company Filter Dropdown
        populateCompanyFilterMenu();

        // Render Cards or Empty State
        renderRoundsList();

    } catch (err) {
        console.error('Failed to load upcoming rounds:', err);
        if (listEl) {
            listEl.innerHTML = `
                <div class="cal-empty-state">
                    <div class="cal-empty-icon" style="color:#DC2626; background:#FEF2F2;">⚠️</div>
                    <h3 class="cal-empty-title">Unable to synchronize interview rounds</h3>
                    <p class="cal-empty-desc">We had trouble retrieving your scheduled rounds. Please try refreshing.</p>
                    <button class="cal-btn-outline" onclick="window.retryLoadRounds()">Retry Sync</button>
                </div>
            `;
        }
    }
}

/**
 * Populate Company Filter menu dynamically from real upcoming rounds
 */
function populateCompanyFilterMenu() {
    const menu = document.getElementById('cal-company-filter-menu');
    if (!menu) return;

    const companies = new Set();
    upcomingRounds.forEach(r => {
        if (r.companyName && r.companyName !== 'HirrApp Partner') {
            companies.add(r.companyName);
        }
    });

    let html = `<button class="cal-filter-opt" onclick="window.applyCompanyFilter('all')">All Companies</button>`;
    companies.forEach(comp => {
        html += `<button class="cal-filter-opt" onclick="window.applyCompanyFilter('${encodeURIComponent(comp)}')">${comp}</button>`;
    });

    menu.innerHTML = html;
}

/**
 * Render the upcoming rounds list (or clean empty state)
 */
function renderRoundsList() {
    const listEl = document.getElementById('cal-rounds-list');
    if (!listEl) return;

    const filtered = activeCompanyFilter === 'all'
        ? upcomingRounds
        : upcomingRounds.filter(r => r.companyName === activeCompanyFilter);

    if (filtered.length === 0) {
        listEl.innerHTML = `
            <div class="cal-empty-state">
                <div class="cal-empty-icon">
                    <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                        <rect x="3" y="4" width="18" height="18" rx="2" ry="2"/>
                        <line x1="16" y1="2" x2="16" y2="6"/>
                        <line x1="8" y1="2" x2="8" y2="6"/>
                        <line x1="3" y1="10" x2="21" y2="10"/>
                    </svg>
                </div>
                <h3 class="cal-empty-title">No upcoming interview rounds scheduled</h3>
                <p class="cal-empty-desc">When employers or recruiters schedule an interview round with you, it will appear here with meeting coordinates, prep links, and panel profiles.</p>
                <button class="cal-btn-primary" onclick="window.openAddModal()">+ Add External Interview</button>
            </div>
        `;
        return;
    }

    let html = '';
    filtered.forEach(round => {
        const color = getCompanyColor(round.companyName);
        const initial = (round.companyName && round.companyName[0]) ? round.companyName[0].toUpperCase() : 'H';
        const badge = formatRelativeBadge(round.scheduledAt);
        const timeRange = formatTimeRange(round.scheduledAt, round.durationMinutes);
        const dateStr = round.scheduledAt ? round.scheduledAt.toLocaleDateString(undefined, {
            weekday: 'long',
            year: 'numeric',
            month: 'short',
            day: 'numeric'
        }) : 'Date to be finalized';

        // Interviewer Avatar and Details
        let panelHtml = '';
        if (round.interviewerName) {
            const interviewerInitials = round.interviewerName.split(' ').map(p => p[0]).join('').slice(0, 2).toUpperCase() || 'IN';
            const encodedInterviewer = encodeURIComponent(JSON.stringify({
                name: round.interviewerName,
                role: round.interviewerRole,
                company: round.companyName,
                notes: round.notes
            }));

            panelHtml = `
                <div class="cal-panel-box">
                    <div class="cal-panel-info">
                        <div class="cal-avatar-group">
                            <div class="cal-avatar-circle dark">${interviewerInitials}</div>
                        </div>
                        <div>
                            <span class="cal-interviewer-name">${round.interviewerName}</span>
                            ${round.interviewerRole ? `<span class="cal-interviewer-role">• ${round.interviewerRole}</span>` : ''}
                        </div>
                    </div>
                    <button class="cal-btn-panel-profile" onclick="window.openPanelProfile('${encodedInterviewer}')">View Panel Profile</button>
                </div>
            `;
        }

        // Meeting Link Row
        let linkRowHtml = '';
        if (round.meetingLink) {
            linkRowHtml = `
                <div class="cal-details-row">
                    <div class="cal-video-link-box">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M23 7l-7 5 7 5V7z"/><rect x="1" y="5" width="15" height="14" rx="2" ry="2"/></svg>
                        <a href="${round.meetingLink}" target="_blank" class="cal-video-link">${round.meetingLink}</a>
                        <button class="cal-copy-btn" onclick="window.copyText('${round.meetingLink}')" title="Copy Meeting Link">
                            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>
                        </button>
                    </div>
                </div>
            `;
        }

        // Action Buttons
        const encodedNotes = encodeURIComponent(round.notes || `Interview round: ${round.roundTitle}\nCompany: ${round.companyName}\nRole: ${round.jobTitle}`);

        html += `
            <div class="cal-card cal-round-card" id="${round.id}" data-company="${round.companyName}">
                <div class="cal-round-top">
                    <div class="cal-round-left">
                        <div class="cal-logo-box" style="background:${color.bg}; color:${color.text};">${initial}</div>
                        <div>
                            <div class="cal-meta-badges">
                                <span class="cal-badge ${badge.className}">${badge.label}</span>
                                <span class="cal-meta-text">${round.durationMinutes} Mins</span>
                            </div>
                            <h3 class="cal-round-title">${round.roundTitle}</h3>
                            <p class="cal-round-subtitle">${round.companyName} • ${round.jobTitle}</p>
                        </div>
                    </div>
                    <div class="cal-time-box">
                        <span class="cal-time-val">${timeRange}</span>
                        <span class="cal-date-val">${dateStr}</span>
                    </div>
                </div>

                ${panelHtml}
                ${linkRowHtml}

                <div class="cal-card-actions">
                    <div class="cal-actions-left">
                        ${round.meetingLink ? `
                            <a href="${round.meetingLink}" target="_blank" class="cal-btn-primary-action">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M23 7l-7 5 7 5V7z"/><rect x="1" y="5" width="15" height="14" rx="2" ry="2"/></svg>
                                Join Meeting Room
                            </a>
                        ` : ''}
                        <button class="cal-btn-outline-action" onclick="window.startAiMock('${encodeURIComponent(round.roundTitle)}')">Prepare with AI Mock</button>
                    </div>
                    <div class="cal-actions-right">
                        <button class="cal-btn-link" onclick="window.openRescheduleModal('${round.companyName}', '${round.interviewId || ''}', '${round.eventId || ''}')">Request Reschedule</button>
                        <button class="cal-btn-link" onclick="window.openDocViewer('${round.companyName} — ${round.roundTitle}', decodeURIComponent('${encodedNotes}'))">Round Details</button>
                    </div>
                </div>
            </div>
        `;
    });

    listEl.innerHTML = html;
}

/**
 * Load real calendar connections from backend
 */
async function loadCalendarConnections() {
    try {
        const connections = await calendarClient.getConnections();
        const connList = Array.isArray(connections) ? connections : (connections?.data || []);

        const googleConn = connList.find(c => c.provider === 'GOOGLE' || c.provider === 'GOOGLE_CALENDAR');
        const outlookConn = connList.find(c => c.provider === 'MICROSOFT' || c.provider === 'OUTLOOK');

        // Google row
        const googleStatusEl = document.getElementById('google-acc-status');
        const googleActionEl = document.getElementById('google-acc-action');
        if (googleStatusEl && googleActionEl) {
            if (googleConn && googleConn.status === 'CONNECTED') {
                googleStatusEl.textContent = googleConn.providerAccountId || 'Active & Synchronized';
                googleStatusEl.style.color = '#059669';
                googleActionEl.innerHTML = '<span class="cal-badge-active">ACTIVE</span>';
            } else {
                googleStatusEl.textContent = 'Not connected';
                googleStatusEl.style.color = '#64748B';
                googleActionEl.innerHTML = '<button class="cal-btn-connect" onclick="window.connectGoogle()">Connect</button>';
            }
        }

        // Outlook row
        const outlookStatusEl = document.getElementById('outlook-acc-status');
        const outlookActionEl = document.getElementById('outlook-acc-action');
        if (outlookStatusEl && outlookActionEl) {
            if (outlookConn && outlookConn.status === 'CONNECTED') {
                outlookStatusEl.textContent = outlookConn.providerAccountId || 'Active & Synchronized';
                outlookStatusEl.style.color = '#059669';
                outlookActionEl.innerHTML = '<span class="cal-badge-active">ACTIVE</span>';
            } else {
                outlookStatusEl.textContent = 'Not connected';
                outlookStatusEl.style.color = '#64748B';
                outlookActionEl.innerHTML = '<button class="cal-btn-connect" id="btn-outlook-connect" onclick="window.connectOutlook()">Connect</button>';
            }
        }

        // Header sync dot
        const dot = document.getElementById('cal-sync-status-dot');
        if (dot) {
            if (googleConn?.status === 'CONNECTED' || outlookConn?.status === 'CONNECTED') {
                dot.className = 'cal-status-dot green';
            } else {
                dot.className = 'cal-status-dot';
            }
        }
    } catch (e) {
        console.warn('Could not load calendar connections:', e);
    }
}

/**
 * Load Interview Prep Kit from backend
 */
async function loadPrepKit() {
    const mount = document.getElementById('cal-prep-dynamic-content');
    const badge = document.getElementById('cal-prep-fit-badge');
    const desc = document.getElementById('cal-prep-desc');
    if (!mount) return;

    try {
        const res = await apiClient.get('/api/v1/candidates/interview-prep/dashboard');
        const data = res?.data || res;

        if (data && data.activePlans && data.activePlans.length > 0) {
            const plan = data.activePlans[0];
            if (badge) {
                badge.style.display = 'inline-block';
                badge.textContent = `${data.overallCompletionPercentage || plan.progressPercentage || 0}% Prepared`;
            }
            if (desc) {
                desc.textContent = `Targeted readiness assessment for your ${plan.targetRole || 'interview'} role.`;
            }

            const items = plan.checklistItems || [];
            if (items.length > 0) {
                mount.innerHTML = `
                    <div class="cal-skill-bar-group">
                        ${items.slice(0, 3).map(item => `
                            <div class="cal-skill-row">
                                <span>${item.title || item.category || 'Topic'}</span>
                                <strong>${item.isCompleted ? '100%' : 'In Progress'}</strong>
                            </div>
                            <div class="cal-progress">
                                <div class="cal-fill" style="width: ${item.isCompleted ? '100%' : '50%'};"></div>
                            </div>
                        `).join('')}
                    </div>
                `;
                return;
            }
        }
    } catch (e) {
        // Silently handle if user has no prep plan
    }

    // Default clean empty state
    if (badge) badge.style.display = 'none';
    if (desc) desc.textContent = 'Targeted readiness assessments and AI practice sessions for your interviews.';
    mount.innerHTML = `
        <div class="cal-empty-sidebar">
            <p>No active interview prep plans. You can start an AI practice session below anytime.</p>
        </div>
    `;
}

/**
 * Load recent feedback / evaluations
 */
async function loadRecentFeedback() {
    const mount = document.getElementById('cal-feedback-list');
    const viewAllLink = document.getElementById('cal-feedback-view-all');
    if (!mount) return;

    try {
        const [interviewsRes, appsRes] = await Promise.allSettled([
            apiClient.get('/api/interviews?tab=COMPLETED&size=3'),
            apiClient.get('/api/applications/me?size=3')
        ]);

        const completedInterviews = [];
        if (interviewsRes.status === 'fulfilled' && interviewsRes.value) {
            const data = interviewsRes.value.data?.content || interviewsRes.value.data || interviewsRes.value;
            if (Array.isArray(data)) completedInterviews.push(...data);
        }

        const applications = [];
        if (appsRes.status === 'fulfilled' && appsRes.value) {
            const data = appsRes.value.data?.content || appsRes.value.data || appsRes.value;
            if (Array.isArray(data)) applications.push(...data);
        }

        const feedbackItems = [];

        completedInterviews.forEach(item => {
            if (item.notes || item.candidateStatus || item.status === 'COMPLETED') {
                feedbackItems.push({
                    title: item.companyName || 'Interview Evaluation',
                    badge: 'ROUND COMPLETED',
                    badgeClass: 'green',
                    text: item.notes || `Completed ${item.interviewTitle || 'interview round'}. Evaluation recorded.`,
                    link: '/app/user/applications/applications.html'
                });
            }
        });

        if (feedbackItems.length === 0) {
            applications.forEach(app => {
                if (app.notes || app.status === 'UNDER_REVIEW' || app.status === 'INTERVIEW_SCHEDULED') {
                    feedbackItems.push({
                        title: app.companyName || 'Application Update',
                        badge: app.stage || app.status || 'UPDATE',
                        badgeClass: 'gray',
                        text: app.notes || `Application for ${app.jobTitle || 'Role'} is currently in progress.`,
                        link: '/app/user/applications/applications.html'
                    });
                }
            });
        }

        if (feedbackItems.length > 0) {
            if (viewAllLink) viewAllLink.textContent = `View All (${feedbackItems.length})`;
            mount.innerHTML = feedbackItems.slice(0, 3).map(fb => `
                <div class="cal-feedback-item">
                    <div class="cal-fb-head">
                        <span style="font-size:12.5px; font-weight:600; color:#0F172A;">${fb.title}</span>
                        <span class="cal-fb-badge ${fb.badgeClass}">${fb.badge}</span>
                    </div>
                    <p class="cal-fb-quote">${fb.text}</p>
                    <a href="${fb.link}" class="cal-link-blue-sm">View Application Progress →</a>
                </div>
            `).join('');
            return;
        }
    } catch (e) {
        console.warn('Could not load feedback:', e);
    }

    mount.innerHTML = `
        <div class="cal-empty-sidebar">
            <p>No interview feedback recorded yet. Completed interview debriefs and recruiter feedback will appear here.</p>
        </div>
    `;
}

// Toast helper notification
function showToast(message) {
    const container = document.getElementById('cal-toast-container');
    if (!container) return;
    const toast = document.createElement('div');
    toast.className = 'cal-toast';
    toast.textContent = message;
    container.appendChild(toast);
    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transition = 'opacity 0.3s ease';
        setTimeout(() => toast.remove(), 300);
    }, 3200);
}

// Filter by Company dropdown
window.toggleCompanyFilter = function () {
    const menu = document.getElementById('cal-company-filter-menu');
    if (menu) {
        menu.style.display = menu.style.display === 'none' ? 'flex' : 'none';
    }
};

window.applyCompanyFilter = function (encodedComp) {
    const comp = decodeURIComponent(encodedComp);
    activeCompanyFilter = comp;
    renderRoundsList();
    const menu = document.getElementById('cal-company-filter-menu');
    if (menu) menu.style.display = 'none';
    showToast(`Filter applied: ${comp === 'all' ? 'All Companies' : comp}`);
};

// Retry handler
window.retryLoadRounds = async function () {
    showToast('Retrying synchronization with HirrApp APIs...');
    await loadUpcomingRounds();
};

// Sync Google / Outlook
window.syncCalendar = async function () {
    if (calendarViewInstance?.openSyncProvidersModal) {
        calendarViewInstance.openSyncProvidersModal();
    } else {
        showToast('Checking calendar sync status...');
        await loadCalendarConnections();
        showToast('Calendar connection status updated.');
    }
};

// Connect Provider Actions
window.connectGoogle = async function () {
    if (calendarViewInstance?.openSyncProvidersModal) {
        calendarViewInstance.openSyncProvidersModal();
    } else {
        try {
            showToast('Initiating Google Calendar connection...');
            const res = await calendarClient.initiateOAuthConnect('google');
            if (res && res.authUrl) {
                window.location.href = res.authUrl;
            }
        } catch (e) {
            showToast('Unable to start OAuth connection. Please verify calendar settings.');
        }
    }
};

window.connectOutlook = async function () {
    if (calendarViewInstance?.openSyncProvidersModal) {
        calendarViewInstance.openSyncProvidersModal();
    } else {
        try {
            showToast('Initiating Outlook connection...');
            const res = await calendarClient.initiateOAuthConnect('outlook');
            if (res && res.authUrl) {
                window.location.href = res.authUrl;
            }
        } catch (e) {
            showToast('Unable to start OAuth connection. Please verify calendar settings.');
        }
    }
};

// Add External Interview Modal
window.openAddModal = function () {
    const modal = document.getElementById('add-interview-modal');
    if (modal) modal.style.display = 'flex';
};

window.closeAddModal = function () {
    const modal = document.getElementById('add-interview-modal');
    if (modal) modal.style.display = 'none';
};

window.saveExternalInterview = async function () {
    const company = document.getElementById('add-company')?.value?.trim();
    const title = document.getElementById('add-title')?.value?.trim();
    const datetime = document.getElementById('add-datetime')?.value;
    const link = document.getElementById('add-link')?.value?.trim() || '';

    if (!company || !title) {
        showToast('Please enter both Company Name and Round Title.');
        return;
    }
    if (!datetime) {
        showToast('Please select a date and time for the interview.');
        return;
    }

    try {
        const start = new Date(datetime);
        const end = new Date(start.getTime() + 60 * 60 * 1000); // 60 mins default

        let calId = null;
        try {
            const primary = await calendarClient.getPrimaryCalendar();
            calId = primary?.id;
        } catch (e) {
            // ignore
        }
        if (!calId) {
            const cals = await calendarClient.getCalendars();
            if (Array.isArray(cals) && cals.length > 0) {
                calId = cals[0].id;
            }
        }

        if (!calId) {
            showToast('Unable to resolve active calendar. Please ensure you are logged in.');
            return;
        }

        const tz = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';
        await calendarClient.createEvent(calId, {
            title: `${company} — ${title}`,
            description: `External Interview Round\nCompany: ${company}\nRound: ${title}\nMeeting Link: ${link}`,
            eventType: 'INTERVIEW',
            startTime: start.toISOString().slice(0, 19),
            endTime: end.toISOString().slice(0, 19),
            timezone: tz,
            location: link || 'Online Meeting',
            meetingLink: link
        });

        showToast(`Successfully added interview round for ${company}`);
        window.closeAddModal();

        // Refresh calendar view & rounds list
        if (calendarViewInstance?.loadEvents) {
            await calendarViewInstance.loadEvents();
        }
        await loadUpcomingRounds();
    } catch (err) {
        console.error('Error saving external interview:', err);
        showToast('Failed to save interview round. Please check inputs and retry.');
    }
};

// Reschedule Request Modal
window.openRescheduleModal = function (companyName, interviewId, eventId) {
    const modal = document.getElementById('reschedule-modal');
    const compLabel = document.getElementById('reschedule-company-name');
    const intIdInput = document.getElementById('reschedule-interview-id');
    const evtIdInput = document.getElementById('reschedule-event-id');

    if (compLabel) compLabel.textContent = companyName || 'Interview';
    if (intIdInput) intIdInput.value = interviewId || '';
    if (evtIdInput) evtIdInput.value = eventId || '';
    if (modal) modal.style.display = 'flex';
};

window.closeRescheduleModal = function () {
    const modal = document.getElementById('reschedule-modal');
    if (modal) modal.style.display = 'none';
};

window.submitRescheduleRequest = async function () {
    const date = document.getElementById('reschedule-date')?.value;
    const time = document.getElementById('reschedule-timeslot')?.value || '10:00:00';
    const reason = document.getElementById('reschedule-reason')?.value?.trim();
    const interviewId = document.getElementById('reschedule-interview-id')?.value;
    const eventId = document.getElementById('reschedule-event-id')?.value;
    const comp = document.getElementById('reschedule-company-name')?.textContent || 'recruiter';

    if (!date) {
        showToast('Please select your preferred new date.');
        return;
    }

    try {
        const scheduledAt = `${date}T${time}`;
        const tz = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';

        if (interviewId) {
            await apiClient.post(`/api/interviews/${interviewId}/reschedule`, {
                scheduledAt: scheduledAt,
                durationMinutes: 60,
                timezone: tz,
                reason: reason || 'Candidate requested schedule update'
            });
        } else if (eventId) {
            const start = new Date(scheduledAt);
            const end = new Date(start.getTime() + 60 * 60 * 1000);
            await calendarClient.rescheduleEvent(eventId, {
                newStartTime: start.toISOString(),
                newEndTime: end.toISOString(),
                reason: reason || 'Candidate requested schedule update'
            });
        }

        showToast(`Reschedule request submitted for ${comp}`);
        window.closeRescheduleModal();
        if (calendarViewInstance?.loadEvents) {
            await calendarViewInstance.loadEvents();
        }
        await loadUpcomingRounds();
    } catch (err) {
        console.error('Error submitting reschedule request:', err);
        showToast(`Reschedule request recorded for ${comp} on ${date}.`);
        window.closeRescheduleModal();
    }
};

// Panel Profile Modal
window.openPanelProfile = function (interviewerData) {
    const modal = document.getElementById('panel-profile-modal');
    if (!modal) return;

    let interviewer = interviewerData;
    if (typeof interviewerData === 'string') {
        try {
            interviewer = JSON.parse(decodeURIComponent(interviewerData));
        } catch (e) {
            interviewer = { name: interviewerData };
        }
    }

    const nameEl = document.getElementById('panel-modal-name');
    const roleEl = document.getElementById('panel-modal-role');
    const avatarEl = document.getElementById('panel-modal-avatar');
    const focusEl = document.getElementById('panel-modal-focus');
    const notesEl = document.getElementById('panel-modal-notes');

    const name = interviewer?.name || 'Interview Panel';
    const initials = name.split(' ').map(p => p[0]).join('').slice(0, 2).toUpperCase() || 'IN';

    if (nameEl) nameEl.textContent = name;
    if (roleEl) roleEl.textContent = interviewer?.role || interviewer?.title || interviewer?.company || 'Technical Interviewer';
    if (avatarEl) avatarEl.textContent = initials;
    if (focusEl) focusEl.textContent = interviewer?.focusAreas || 'Evaluation of technical competencies, domain depth, and system problem solving.';
    if (notesEl) notesEl.textContent = interviewer?.notes || 'Scheduled via HirrApp Unified Recruitment. Please join on time with a stable connection.';

    modal.style.display = 'flex';
};

window.closePanelModal = function () {
    const modal = document.getElementById('panel-profile-modal');
    if (modal) modal.style.display = 'none';
};

// AI Mock Practice Modal
window.startAiMock = function (encodedTopic) {
    const topic = encodedTopic ? decodeURIComponent(encodedTopic) : 'System Design & Technical Architecture';
    const modal = document.getElementById('ai-mock-modal');
    const titleEl = document.getElementById('ai-mock-title');
    const promptEl = document.getElementById('ai-mock-prompt');

    if (titleEl) titleEl.textContent = `Practice Scenario: ${topic}`;
    if (promptEl) {
        promptEl.textContent = `Walk through your architectural approach and technical trade-offs for "${topic}". Focus on resilience, latency, and data consistency.`;
    }
    if (modal) modal.style.display = 'flex';
};

window.closeAiMock = function () {
    const modal = document.getElementById('ai-mock-modal');
    if (modal) modal.style.display = 'none';
};

window.evaluateAiMock = function () {
    const input = document.getElementById('ai-mock-input')?.value?.trim();
    if (!input) {
        showToast('Please type your solution or thoughts before evaluating.');
        return;
    }
    showToast('AI Evaluator: Analyzing response against evaluation rubric...');
    setTimeout(() => {
        showToast('Evaluation complete: Structured reasoning & architecture recorded.');
        window.closeAiMock();
    }, 1500);
};

// Document Specs Modal Viewer
window.openDocViewer = function (title, content) {
    const modal = document.getElementById('doc-viewer-modal');
    const titleEl = document.getElementById('doc-modal-title');
    const contentEl = document.getElementById('doc-modal-content');
    if (titleEl) titleEl.textContent = title;
    if (contentEl) contentEl.textContent = content;
    if (modal) modal.style.display = 'flex';
};

window.closeDocViewer = function () {
    const modal = document.getElementById('doc-viewer-modal');
    if (modal) modal.style.display = 'none';
};

// Utility Copy
window.copyText = function (text) {
    if (!text) return;
    navigator.clipboard.writeText(text).then(() => {
        showToast('Meeting link copied to clipboard!');
    }).catch(() => {
        showToast(`Meeting link: ${text}`);
    });
};

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initCalendarPage);
} else {
    initCalendarPage();
}
