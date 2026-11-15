import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { storage } from '/js/core/storage.js';
import {
    fetchCustomerDashboard,
    searchCustomerTickets,
    fetchTicketTimeline,
    createSupportTicket,
    fetchCustomerLifecycleOptions,
    reopenTicket,
    cancelTicket,
    submitTicketFollowUp,
    submitResolutionConfirmation,
    fetchCustomerSupportPreferences,
    updateCustomerSupportPreferences,
    checkFeedbackEligibility,
    submitTicketFeedback,
    fetchTicketFeedback,
    fetchTicketConversation,
    fetchTicketMessages,
    postTicketMessage,
    editTicketMessage,
    fetchTicketAttachments,
    uploadTicketAttachment,
    downloadAttachmentBlob
} from './customer-support-portal.api.js';
import { fetchGuidedTicketConfig, fetchDynamicCustomFields, submitGuidedTicketRequest } from './guided-ticket-creation.api.js';

let activeCompanyContext = null;
let activeStatusFilter = '';
let currentDashboardData = null;
let guidedFormConfig = null;
let currentWizardStep = 1;
let currentIdempotencyKey = null;

// Module 29 active timeline state
let currentActiveTimelineTicket = null;
let currentPendingActionType = null;
let selectedFeedbackRating = 0;

// Module 28 search & pagination state
let currentSearchCriteria = {
    query: '',
    status: '',
    priority: '',
    category: '',
    sortField: 'updatedAt',
    sortDirection: 'DESC',
    page: 0,
    size: 10
};
let currentTotalPages = 1;

function startHelpPage() {
    try {
        initTopbar();
        initFooter();
    } catch (e) {
        console.warn('Topbar/Footer render error:', e);
    }

    const user = storage.getUser();
    const userNameEl = document.getElementById('hlp-user-name');
    const userInlines = document.querySelectorAll('.hlp-user-name-inline');

    const name = user ? (user.fullName || user.username || 'Candidate') : 'Candidate';
    const firstName = name.split(' ')[0];

    if (userNameEl) userNameEl.textContent = firstName;
    userInlines.forEach(el => el.textContent = name);

    renderFAQs();
    loadDashboard();
    setupEventListeners();
    handleIncomingDeepLinks();
}

function handleIncomingDeepLinks() {
    const urlParams = new URLSearchParams(window.location.search);
    const hash = window.location.hash || '';

    // 1. Direct Ticket Inspection: ?ticket=HIRR-XXX or #ticket-HIRR-XXX
    const ticketParam = urlParams.get('ticket') || (hash.startsWith('#ticket-') ? hash.replace('#ticket-', '') : null);
    if (ticketParam) {
        setTimeout(() => {
            openTicketTimelineViewer(ticketParam);
        }, 300);
        return;
    }

    // 2. Direct Support Request Creation: ?create=true or #create-ticket
    if (urlParams.get('create') === 'true' || hash === '#create-ticket') {
        setTimeout(() => {
            const btn = document.getElementById('hlp-open-ticket-btn');
            if (btn) btn.click();
        }, 300);
        return;
    }

    // 3. My Tickets tab jump: #my-tickets or ?tab=tickets
    if (hash === '#my-tickets' || urlParams.get('tab') === 'tickets') {
        setTimeout(() => {
            const container = document.getElementById('hlp-tickets-container');
            if (container) {
                container.scrollIntoView({ behavior: 'smooth', block: 'start' });
            }
        }, 300);
        return;
    }

    // 4. Search query: ?q=...
    const query = urlParams.get('q');
    if (query) {
        const input = document.getElementById('hlp-search-input');
        if (input) {
            input.value = query;
            renderFAQs(query);
        }
    }
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', startHelpPage);
} else {
    startHelpPage();
}

const faqs = [
    {
        id: 1,
        question: 'How do recruiters view my profile when "Open to Work" is active?',
        category: 'profile',
        tag: 'Privacy Settings',
        answer: `When you activate 'Open to Work' on HirrApp, you can choose between two strict visibility levels:<br>
        &bull; <strong>Recruiters Only:</strong> Your current employer (e.g. your documented current company) and associated subsidiaries are cryptographically filtered from seeing your open status. Only authenticated recruiters with verified corporate seats can discover your availability.<br>
        &bull; <strong>All HirrApp Members:</strong> Adds the distinctive green career banner to your avatar and surfaces your profile to peer referrals and hiring managers.<br><br>
        You can inspect your active exclusion list under <em>Settings > Privacy > Job Seeking Preferences</em>.`,
        views: '14.2k views',
        votes: '98% Found helpful'
    },
    {
        id: 2,
        question: 'Troubleshooting live Google Meet / Zoom interview links in Application Tracker',
        category: 'applications',
        tag: 'Interviews',
        answer: 'Live interview links activate 10 minutes prior to scheduled start time inside your Candidates Dashboard under the Interviews tab. If a link fails to render, click "Refresh OAuth Sync" or contact your recruiter directly via InMail.',
        views: '9.8k views',
        votes: '94% Found helpful'
    },
    {
        id: 3,
        question: 'Why is my ATS score 84/100 and how can I reach 100?',
        category: 'applications',
        tag: 'ATS Optimization',
        answer: 'Your ATS Vector Score is calculated by comparing your profile skills against target job descriptions. Adding verified project credentials, GitHub repositories, and completing technical skill badges boosts your score to 90+.',
        views: '21.5k views',
        votes: '99% Found helpful'
    },
    {
        id: 4,
        question: 'Difference between "Add Friend" and "Follow" on HirrApp',
        category: 'messaging',
        tag: 'Network Architecture',
        answer: '"Add Friend" requires mutual consent and opens direct candidate messaging. "Follow" subscribes you to a tech lead or recruiter\'s public career posts without requiring reciprocal approval.',
        views: '32.1k views',
        votes: '97% Found helpful'
    },
    {
        id: 5,
        question: 'How to safely withdraw a submitted application without notifying mutual connections',
        category: 'applications',
        tag: 'Career Safeguards',
        answer: 'Open My Applications, select the targeted job card, click the options dropdown, and choose "Withdraw Application". This instantly purges your candidate vector from the employer\'s active funnel.',
        views: '6.4k views',
        votes: '93% Found helpful'
    }
];

export async function loadDashboard() {
    const ticketsContainer = document.getElementById('hlp-tickets-container');
    const refreshTimestamp = document.getElementById('hlp-refresh-timestamp');
    if (ticketsContainer) {
        ticketsContainer.innerHTML = '<div style="padding:24px; text-align:center; color:#64748B;"><span class="hlp-spinner"></span> Loading real-time support data...</div>';
    }

    try {
        const dashboard = await fetchCustomerDashboard(activeCompanyContext, 10);
        currentDashboardData = dashboard;
        renderDashboard(dashboard);
        if (refreshTimestamp) {
            refreshTimestamp.textContent = `Last refreshed: ${new Date().toLocaleTimeString()}`;
        }
    } catch (err) {
        console.warn('Backend dashboard API unavailable, falling back to cached state:', err);
        renderFallbackDashboard();
    }
}

function renderDashboard(data) {
    // 1. Update Metrics
    if (data.metrics) {
        const totalEl = document.getElementById('metric-total-tickets');
        const openEl = document.getElementById('metric-open-tickets');
        const inProgEl = document.getElementById('metric-inprogress-tickets');
        const awaitEl = document.getElementById('metric-awaiting-tickets');
        const resolvedEl = document.getElementById('metric-resolved-tickets');
        const pillEl = document.getElementById('hlp-ticket-summary-pill');

        if (totalEl) totalEl.textContent = data.metrics.totalTickets || 0;
        if (openEl) openEl.textContent = data.metrics.openTickets || 0;
        if (inProgEl) inProgEl.textContent = data.metrics.inProgressTickets || 0;
        if (awaitEl) awaitEl.textContent = data.metrics.awaitingCustomerAction || 0;
        if (resolvedEl) resolvedEl.textContent = data.metrics.resolvedTickets || 0;
        if (pillEl) {
            const active = (data.metrics.openTickets || 0) + (data.metrics.inProgressTickets || 0) + (data.metrics.awaitingCustomerAction || 0);
            pillEl.textContent = `${active} Active / ${data.metrics.totalTickets || 0} Total`;
        }
    }

    // 2. Company Context Dropdown
    const contextSelect = document.getElementById('hlp-company-context-select');
    if (contextSelect && data.availableCompanies && data.availableCompanies.length > 0) {
        contextSelect.style.display = 'inline-block';
        contextSelect.innerHTML = '<option value="">All Contexts (Personal & Organizations)</option>' +
            data.availableCompanies.map(c => `<option value="${c}" ${c === activeCompanyContext ? 'selected' : ''}>Organization: ${c}</option>`).join('');
    }

    // 3. Render Attention Required Banner
    const attentionContainer = document.getElementById('hlp-attention-required-container');
    const attentionList = document.getElementById('hlp-attention-items-list');
    if (attentionContainer && attentionList) {
        if (data.attentionRequiredTickets && data.attentionRequiredTickets.length > 0) {
            attentionContainer.style.display = 'block';
            attentionList.innerHTML = data.attentionRequiredTickets.map(t => `
                <div style="background:#fff; border:1px solid #fecaca; border-radius:6px; padding:10px 12px; display:flex; justify-content:space-between; align-items:center;">
                    <div>
                        <strong>${escapeHtml(t.publicReference)}</strong>: ${escapeHtml(t.subject)}
                        <div style="color:#b91c1c; font-size:12px; margin-top:2px;">
                            <strong>Reason:</strong> ${escapeHtml(t.waitingReason || 'Your input is requested to proceed')}
                        </div>
                    </div>
                    <button class="hlp-btn-attn-action" data-ref="${escapeHtml(t.publicReference)}" style="background:#e11d48; color:#fff; border:none; border-radius:4px; padding:6px 12px; font-size:12px; font-weight:600; cursor:pointer;">
                        Respond Now
                    </button>
                </div>
            `).join('');

            attentionList.querySelectorAll('.hlp-btn-attn-action').forEach(btn => {
                btn.addEventListener('click', () => {
                    const ref = btn.getAttribute('data-ref');
                    if (ref) openTicketTimelineViewer(ref);
                });
            });
        } else {
            attentionContainer.style.display = 'none';
        }
    }

    // 4. Render Ticket List with Active Filter
    renderTicketList(data.recentTickets || []);

    // 5. Render Activity Stream
    renderActivityStream(data.recentActivities || []);
}

function renderTicketList(tickets, pageInfo = null) {
    const container = document.getElementById('hlp-tickets-container');
    if (!container) return;

    let filtered = tickets;
    if (activeStatusFilter && !pageInfo) {
        filtered = tickets.filter(t => t.status === activeStatusFilter);
    }

    if (!filtered || filtered.length === 0) {
        container.innerHTML = '<div style="padding:24px; text-align:center; color:#64748B;">No support tickets found matching current view.</div>';
        updatePaginationDisplay(0, 0, 0);
        return;
    }

    container.innerHTML = filtered.map(t => {
        const statusClass = (t.status || 'open').toLowerCase().replace(/_/g, '');
        const timeAgo = formatTimeAgo(t.updatedAt || t.createdAt);
        const resolutionBlock = t.hasResolution && t.resolutionSummary
            ? `<div style="margin-top:6px; padding:6px 10px; background:#f0fdf4; border-left:3px solid #16a34a; font-size:12px; color:#166534;">
                 <strong>Resolution:</strong> ${escapeHtml(t.resolutionSummary)}
               </div>`
            : '';

        return `
            <div class="hlp-ticket-item-card">
                <div class="hlp-ticket-left">
                    <div class="hlp-ticket-meta">
                        <strong>${escapeHtml(t.publicReference)}</strong> &bull; 
                        <span class="hlp-badge-status ${statusClass}">${escapeHtml(t.status || 'OPEN')}</span> &bull; 
                        <span>Category: ${escapeHtml(t.categoryName || 'General Support')}</span>
                        ${t.priority ? ` &bull; <span style="font-weight:600; color:#475569;">${escapeHtml(t.priority)}</span>` : ''}
                        ${t.companyId ? ` &bull; <span style="color:#64748b;">${escapeHtml(t.companyId)}</span>` : ''}
                    </div>
                    <h4>${escapeHtml(t.subject)}</h4>
                    ${t.description ? `<div class="hlp-ticket-note">${escapeHtml(t.description)}</div>` : ''}
                    ${t.waitingReason ? `<div style="color:#e11d48; font-size:12px; margin-top:4px;">&#9888; ${escapeHtml(t.waitingReason)}</div>` : ''}
                    ${resolutionBlock}
                </div>
                <div class="hlp-ticket-right">
                    <span class="hlp-ticket-time">${timeAgo}</span>
                    <a href="javascript:void(0)" class="hlp-ticket-thread-link" data-ref="${escapeHtml(t.publicReference)}">View Details &rarr;</a>
                </div>
            </div>
        `;
    }).join('');

    container.querySelectorAll('.hlp-ticket-thread-link').forEach(link => {
        link.addEventListener('click', (e) => {
            const ref = link.getAttribute('data-ref');
            openTicketTimelineViewer(ref);
        });
    });

    if (pageInfo) {
        updatePaginationDisplay(pageInfo.page, pageInfo.totalPages, pageInfo.totalElements);
    }
}

function updatePaginationDisplay(page, totalPages, totalElements) {
    const pageInfoEl = document.getElementById('hlp-page-info');
    const prevBtn = document.getElementById('hlp-page-prev-btn');
    const nextBtn = document.getElementById('hlp-page-next-btn');

    currentTotalPages = totalPages || 1;
    if (pageInfoEl) {
        if (totalElements === 0) {
            pageInfoEl.textContent = 'Showing 0 tickets';
        } else {
            pageInfoEl.textContent = `Showing page ${page + 1} of ${currentTotalPages} (${totalElements} tickets)`;
        }
    }
    if (prevBtn) prevBtn.disabled = page <= 0;
    if (nextBtn) nextBtn.disabled = page + 1 >= currentTotalPages;
}

async function executeCustomerTicketSearch(page = 0) {
    const container = document.getElementById('hlp-tickets-container');
    if (container) {
        container.innerHTML = '<div style="padding:20px; text-align:center; color:#64748b;">Searching support tickets...</div>';
    }

    currentSearchCriteria.page = page;
    currentSearchCriteria.companyId = activeCompanyContext;
    currentSearchCriteria.status = activeStatusFilter;

    try {
        const response = await searchCustomerTickets(currentSearchCriteria);
        renderTicketList(response.items || [], {
            page: response.page,
            totalPages: response.totalPages,
            totalElements: response.totalElements
        });
    } catch (err) {
        console.error('Error searching tickets:', err);
        if (container) {
            container.innerHTML = `<div style="padding:20px; text-align:center; color:#dc2626;">Failed to search tickets: ${escapeHtml(err.message)}</div>`;
        }
    }
}

async function openTicketTimelineViewer(reference) {
    const modal = document.getElementById('hlp-timeline-modal');
    if (!modal) return;

    modal.style.display = 'flex';
    document.getElementById('timeline-ticket-ref').textContent = reference;
    document.getElementById('timeline-ticket-subject').textContent = 'Loading details...';
    document.getElementById('timeline-resolution-box').style.display = 'none';
    const eventsContainer = document.getElementById('timeline-events-container');
    eventsContainer.innerHTML = '<div style="text-align:center; color:#64748b; padding:20px;">Fetching activity history...</div>';

    try {
        currentActiveTimelineTicket = reference;
        const data = await fetchTicketTimeline(reference);
        document.getElementById('timeline-ticket-ref').textContent = data.publicReference;
        document.getElementById('timeline-ticket-subject').textContent = data.subject || 'Support Request';
        
        const statusEl = document.getElementById('timeline-status');
        if (statusEl) {
            statusEl.textContent = data.status;
            statusEl.className = `hlp-badge-status ${(data.status || 'open').toLowerCase().replace(/_/g, '')}`;
        }
        const prioEl = document.getElementById('timeline-priority');
        if (prioEl) prioEl.textContent = data.priority || 'NORMAL';
        const catEl = document.getElementById('timeline-category');
        if (catEl) catEl.textContent = data.categoryName || 'General';
        const convEl = document.getElementById('timeline-conversation-status');
        if (convEl) convEl.textContent = data.conversationStatus || 'ACTIVE';

        if (data.resolutionSummary) {
            document.getElementById('timeline-resolution-box').style.display = 'block';
            document.getElementById('timeline-resolution-text').textContent = data.resolutionSummary;
        }

        // Module 29: Load and render lifecycle options
        await refreshLifecycleOptionsUI(reference);

        // Module 30: Load and render satisfaction feedback options
        await refreshFeedbackUI(reference);

        // Module 36: Load and render customer conversation thread
        await loadCustomerConversationMessages(reference);

        // Module 37: Load and render customer-visible ticket attachments
        await loadCustomerTicketAttachments(reference);

        if (!data.events || data.events.length === 0) {
            eventsContainer.innerHTML = '<div style="text-align:center; color:#64748b; padding:16px;">No timeline activities recorded.</div>';
        } else {
            eventsContainer.innerHTML = data.events.map(ev => `
                <div style="background:#F8FAFC; border:1px solid #E2E8F0; border-radius:6px; padding:10px 14px; font-size:13px;">
                    <div style="display:flex; justify-content:space-between; margin-bottom:4px;">
                        <span style="font-weight:600; color:#0F172A;">${escapeHtml(ev.summary || ev.eventType)}</span>
                        <span style="font-size:11px; color:#64748B;">${formatTimeAgo(ev.occurredAt || ev.createdAt)}</span>
                    </div>
                    ${ev.details ? `<div style="color:#475569; font-size:12px; margin-top:2px;">${escapeHtml(ev.details)}</div>` : ''}
                    <div style="font-size:11px; color:#94A3B8; margin-top:4px;">
                        Actor: ${escapeHtml(ev.actorRole || 'System')} &bull; Type: ${escapeHtml(ev.eventType || 'STATUS_CHANGED')}
                    </div>
                </div>
            `).join('');
        }
    } catch (err) {
        console.error('Failed to load timeline:', err);
        eventsContainer.innerHTML = `<div style="text-align:center; color:#DC2626; padding:16px;">Error loading timeline: ${escapeHtml(err.message)}</div>`;
    }
}

async function refreshLifecycleOptionsUI(reference) {
    const btnReopen = document.getElementById('btn-action-reopen');
    const btnFollowUp = document.getElementById('btn-action-followup');
    const btnCancel = document.getElementById('btn-action-cancel');
    const confirmSec = document.getElementById('timeline-resolution-confirmation-section');
    const actionForm = document.getElementById('timeline-action-form-container');

    if (actionForm) actionForm.style.display = 'none';

    try {
        const opts = await fetchCustomerLifecycleOptions(reference);
        if (btnReopen) btnReopen.style.display = opts.canReopen ? 'inline-block' : 'none';
        if (btnFollowUp) btnFollowUp.style.display = opts.canFollowUp ? 'inline-block' : 'none';
        if (btnCancel) btnCancel.style.display = opts.canCancel ? 'inline-block' : 'none';
        if (confirmSec) confirmSec.style.display = opts.canConfirmResolution ? 'block' : 'none';
    } catch (e) {
        console.warn('Could not load lifecycle options:', e);
        if (btnReopen) btnReopen.style.display = 'none';
        if (btnFollowUp) btnFollowUp.style.display = 'none';
        if (btnCancel) btnCancel.style.display = 'none';
        if (confirmSec) confirmSec.style.display = 'none';
    }
}

async function refreshFeedbackUI(reference) {
    const feedbackSec = document.getElementById('timeline-feedback-section');
    const formContainer = document.getElementById('timeline-feedback-form-container');
    const displayContainer = document.getElementById('timeline-feedback-display-container');
    if (!feedbackSec) return;

    try {
        const eligibility = await checkFeedbackEligibility(reference);
        if (eligibility.alreadySubmitted && eligibility.existingFeedback) {
            feedbackSec.style.display = 'block';
            if (formContainer) formContainer.style.display = 'none';
            if (displayContainer) {
                displayContainer.style.display = 'block';
                const fb = eligibility.existingFeedback;
                const rating = fb.rating || 5;
                const starStr = '★'.repeat(rating) + '☆'.repeat(5 - rating);
                const starsEl = document.getElementById('timeline-feedback-display-stars');
                if (starsEl) starsEl.textContent = starStr;
                const ratingEl = document.getElementById('timeline-feedback-display-rating');
                if (ratingEl) ratingEl.textContent = `${rating}/5`;
                const labelEl = document.getElementById('timeline-feedback-display-label');
                if (labelEl) labelEl.textContent = `(${fb.ratingLabel || 'Rated'})`;
                const catEl = document.getElementById('timeline-feedback-display-category');
                if (catEl) catEl.textContent = fb.feedbackCategoryLabel || fb.feedbackCategory || 'General';
                const commentEl = document.getElementById('timeline-feedback-display-comment');
                if (commentEl) {
                    if (fb.comment) {
                        commentEl.style.display = 'block';
                        commentEl.textContent = `"${fb.comment}"`;
                    } else {
                        commentEl.style.display = 'none';
                    }
                }
            }
        } else if (eligibility.eligible) {
            feedbackSec.style.display = 'block';
            if (displayContainer) displayContainer.style.display = 'none';
            if (formContainer) {
                formContainer.style.display = 'block';
                selectedFeedbackRating = 0;
                updateStarRatingUI(0);
                const commentInput = document.getElementById('timeline-feedback-comment-input');
                if (commentInput) commentInput.value = '';
                const errEl = document.getElementById('timeline-feedback-error');
                if (errEl) errEl.style.display = 'none';
            }
        } else {
            feedbackSec.style.display = 'none';
        }
    } catch (e) {
        console.warn('Could not check feedback eligibility:', e);
        feedbackSec.style.display = 'none';
    }
}

function updateStarRatingUI(rating) {
    const stars = document.querySelectorAll('.hlp-feedback-star-btn');
    const labelEl = document.getElementById('timeline-feedback-rating-label');
    const labels = {
        1: '1/5 - Very Dissatisfied',
        2: '2/5 - Dissatisfied',
        3: '3/5 - Neutral',
        4: '4/5 - Satisfied',
        5: '5/5 - Very Satisfied'
    };
    stars.forEach(btn => {
        const r = parseInt(btn.getAttribute('data-rating') || '0', 10);
        if (r <= rating) {
            btn.style.color = '#F59E0B';
        } else {
            btn.style.color = '#CBD5E1';
        }
    });
    if (labelEl) {
        labelEl.textContent = labels[rating] || 'Select a rating';
        labelEl.style.color = rating > 0 ? '#1E293B' : '#64748B';
    }
}

async function handleFeedbackSubmission() {
    const errEl = document.getElementById('timeline-feedback-error');
    const submitBtn = document.getElementById('timeline-submit-feedback-btn');
    if (errEl) errEl.style.display = 'none';

    if (selectedFeedbackRating < 1 || selectedFeedbackRating > 5) {
        if (errEl) {
            errEl.textContent = 'Please select a satisfaction rating (1 to 5 stars).';
            errEl.style.display = 'block';
        }
        return;
    }

    const catSelect = document.getElementById('timeline-feedback-category-select');
    const commentInput = document.getElementById('timeline-feedback-comment-input');
    const category = catSelect ? catSelect.value : 'OTHER';
    const comment = commentInput ? commentInput.value.trim() : '';

    if (comment.length > 1000) {
        if (errEl) {
            errEl.textContent = 'Comment cannot exceed 1000 characters.';
            errEl.style.display = 'block';
        }
        return;
    }

    if (submitBtn) {
        submitBtn.disabled = true;
        submitBtn.textContent = 'Submitting...';
    }

    try {
        const payload = {
            rating: selectedFeedbackRating,
            feedbackCategory: category,
            comment: comment || null,
            idempotencyKey: 'FEEDBACK-' + currentActiveTimelineTicket + '-' + Date.now()
        };

        await submitTicketFeedback(currentActiveTimelineTicket, payload);
        await refreshFeedbackUI(currentActiveTimelineTicket);
        await openTicketTimelineViewer(currentActiveTimelineTicket);
    } catch (err) {
        if (errEl) {
            errEl.textContent = 'Failed to submit feedback: ' + (err.message || 'Unknown error');
            errEl.style.display = 'block';
        }
    } finally {
        if (submitBtn) {
            submitBtn.disabled = false;
            submitBtn.textContent = 'Submit Feedback';
        }
    }
}

async function openPreferencesModal() {
    const modal = document.getElementById('hlp-preferences-modal');
    if (!modal) return;
    modal.style.display = 'flex';
    const statusEl = document.getElementById('hlp-preferences-status');
    if (statusEl) statusEl.style.display = 'none';

    try {
        const prefs = await fetchCustomerSupportPreferences();
        const emailEl = document.getElementById('hlp-pref-email');
        if (emailEl) emailEl.checked = prefs.emailNotificationsEnabled !== false;
        const inAppEl = document.getElementById('hlp-pref-inapp');
        if (inAppEl) inAppEl.checked = prefs.inAppNotificationsEnabled !== false;
        const fbEl = document.getElementById('hlp-pref-feedback');
        if (fbEl) fbEl.checked = prefs.feedbackInvitationsEnabled !== false;
        const chanEl = document.getElementById('hlp-pref-channel');
        if (chanEl && prefs.preferredChannel) chanEl.value = prefs.preferredChannel;
    } catch (err) {
        console.warn('Failed to load preferences:', err);
    }
}

async function savePreferences() {
    const statusEl = document.getElementById('hlp-preferences-status');
    const saveBtn = document.getElementById('hlp-save-preferences-btn');
    if (saveBtn) saveBtn.disabled = true;

    try {
        const emailEl = document.getElementById('hlp-pref-email');
        const inAppEl = document.getElementById('hlp-pref-inapp');
        const fbEl = document.getElementById('hlp-pref-feedback');
        const chanEl = document.getElementById('hlp-pref-channel');

        const payload = {
            emailNotificationsEnabled: emailEl ? emailEl.checked : true,
            inAppNotificationsEnabled: inAppEl ? inAppEl.checked : true,
            feedbackInvitationsEnabled: fbEl ? fbEl.checked : true,
            preferredChannel: chanEl ? chanEl.value : 'IN_APP'
        };

        await updateCustomerSupportPreferences(payload);
        if (statusEl) {
            statusEl.style.display = 'block';
            statusEl.style.color = '#16A34A';
            statusEl.textContent = 'Preferences saved successfully!';
        }
        setTimeout(() => {
            const modal = document.getElementById('hlp-preferences-modal');
            if (modal) modal.style.display = 'none';
            if (saveBtn) saveBtn.disabled = false;
        }, 1200);
    } catch (err) {
        if (statusEl) {
            statusEl.style.display = 'block';
            statusEl.style.color = '#DC2626';
            statusEl.textContent = 'Error saving preferences: ' + (err.message || 'Unknown error');
        }
        if (saveBtn) saveBtn.disabled = false;
    }
}

function renderActivityStream(activities) {
    const streamContainer = document.getElementById('hlp-activity-stream-container');
    const streamSection = document.getElementById('hlp-activity-stream-section');
    if (!streamContainer) return;

    if (!activities || activities.length === 0) {
        if (streamSection) streamSection.style.display = 'none';
        return;
    }

    if (streamSection) streamSection.style.display = 'block';
    streamContainer.innerHTML = activities.map(a => `
        <div style="display:flex; justify-content:space-between; align-items:center; background:#f8fafc; border:1px solid #e2e8f0; border-radius:6px; padding:8px 12px; font-size:12px;">
            <div style="display:flex; align-items:center; gap:8px;">
                <span style="font-weight:700; color:#0A66C2;">${escapeHtml(a.publicReference)}</span>
                <span style="color:#334155;">${escapeHtml(a.summary)}</span>
            </div>
            <div style="color:#64748b; font-size:11px;">
                ${escapeHtml(a.actorName || 'System')} &bull; ${formatTimeAgo(a.createdAt)}
            </div>
        </div>
    `).join('');
}

function renderFallbackDashboard() {
    renderDashboard({
        metrics: {
            totalTickets: 2,
            openTickets: 0,
            inProgressTickets: 1,
            awaitingCustomerAction: 0,
            resolvedTickets: 1
        },
        availableCompanies: [],
        attentionRequiredTickets: [],
        recentTickets: [
            {
                publicReference: 'TICK-89028',
                subject: 'ATS Resume parse error on .docx format',
                categoryName: 'Resume Engine',
                status: 'RESOLVED',
                hasResolution: true,
                resolutionSummary: 'System score recalibrated to 94/100.',
                updatedAt: new Date(Date.now() - 172800000).toISOString()
            },
            {
                publicReference: 'TICK-84043',
                subject: 'Recruiter interview reschedule notification delay',
                categoryName: 'Interview Scheduling',
                status: 'IN_PROGRESS',
                updatedAt: new Date(Date.now() - 2500000).toISOString()
            }
        ],
        recentActivities: []
    });
}

function renderFAQs(filterQuery = '') {
    const container = document.getElementById('hlp-faq-container');
    if (!container) return;

    const filtered = faqs.filter(faq => 
        faq.question.toLowerCase().includes(filterQuery.toLowerCase()) ||
        faq.answer.toLowerCase().includes(filterQuery.toLowerCase()) ||
        faq.tag.toLowerCase().includes(filterQuery.toLowerCase())
    );

    if (filtered.length === 0) {
        container.innerHTML = '<div style="padding:20px; text-align:center; color:#64748B;">No matching articles found. Try searching another keyword or submit a ticket below.</div>';
        return;
    }

    container.innerHTML = filtered.map((faq, index) => `
        <div class="hlp-faq-acc-item ${index === 0 ? 'open' : ''}">
            <button class="hlp-faq-head-btn">
                <span>&#10067; ${faq.question}</span>
                <span class="hlp-faq-arrow">&#9660;</span>
            </button>
            <div class="hlp-faq-body-content">
                <p>${faq.answer}</p>
                <div class="hlp-faq-meta-row">
                    <span>&#128065; ${faq.views}</span>
                    <span>&#128077; ${faq.votes}</span>
                    <span class="hlp-tag-badge">${faq.tag}</span>
                </div>
            </div>
        </div>
    `).join('');

    container.querySelectorAll('.hlp-faq-head-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            const item = btn.closest('.hlp-faq-acc-item');
            const isOpen = item.classList.contains('open');
            container.querySelectorAll('.hlp-faq-acc-item').forEach(i => i.classList.remove('open'));
            if (!isOpen) item.classList.add('open');
        });
    });
}

function setupEventListeners() {
    const searchInput = document.getElementById('hlp-search-input');
    const searchBtn = document.getElementById('hlp-search-btn');

    if (searchInput) {
        searchInput.addEventListener('input', (e) => {
            renderFAQs(e.target.value);
        });
    }

    if (searchBtn && searchInput) {
        searchBtn.addEventListener('click', () => {
            renderFAQs(searchInput.value);
        });
    }

    // Refresh Dashboard button
    const refreshBtn = document.getElementById('hlp-refresh-dashboard-btn');
    if (refreshBtn) {
        refreshBtn.addEventListener('click', () => {
            loadDashboard();
        });
    }

    // Filter tabs
    document.querySelectorAll('.hlp-filter-tab').forEach(tab => {
        tab.addEventListener('click', () => {
            document.querySelectorAll('.hlp-filter-tab').forEach(t => {
                t.style.fontWeight = 'normal';
                t.style.color = '#64748b';
                t.style.borderBottom = 'none';
            });
            tab.style.fontWeight = '600';
            tab.style.color = '#0A66C2';
            tab.style.borderBottom = '2px solid #0A66C2';

            activeStatusFilter = tab.getAttribute('data-status');
            executeCustomerTicketSearch(0);
        });
    });

    // Module 28 Ticket Search & Filter Toolbar Wiring
    const ticketSearchInput = document.getElementById('hlp-ticket-search-input');
    const ticketPriorityFilter = document.getElementById('hlp-ticket-priority-filter');
    const ticketSortFilter = document.getElementById('hlp-ticket-sort-filter');
    const ticketSearchBtn = document.getElementById('hlp-ticket-search-btn');
    const ticketResetBtn = document.getElementById('hlp-ticket-reset-btn');
    const pagePrevBtn = document.getElementById('hlp-page-prev-btn');
    const pageNextBtn = document.getElementById('hlp-page-next-btn');

    if (ticketSearchBtn) {
        ticketSearchBtn.addEventListener('click', () => {
            currentSearchCriteria.query = ticketSearchInput ? ticketSearchInput.value.trim() : '';
            currentSearchCriteria.priority = ticketPriorityFilter ? ticketPriorityFilter.value : '';
            if (ticketSortFilter && ticketSortFilter.value) {
                const [field, dir] = ticketSortFilter.value.split(':');
                currentSearchCriteria.sortField = field;
                currentSearchCriteria.sortDirection = dir;
            }
            executeCustomerTicketSearch(0);
        });
    }

    if (ticketSearchInput) {
        ticketSearchInput.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') {
                e.preventDefault();
                if (ticketSearchBtn) ticketSearchBtn.click();
            }
        });
    }

    if (ticketPriorityFilter) {
        ticketPriorityFilter.addEventListener('change', () => {
            if (ticketSearchBtn) ticketSearchBtn.click();
        });
    }

    if (ticketSortFilter) {
        ticketSortFilter.addEventListener('change', () => {
            if (ticketSearchBtn) ticketSearchBtn.click();
        });
    }

    if (ticketResetBtn) {
        ticketResetBtn.addEventListener('click', () => {
            if (ticketSearchInput) ticketSearchInput.value = '';
            if (ticketPriorityFilter) ticketPriorityFilter.value = '';
            if (ticketSortFilter) ticketSortFilter.value = 'updatedAt:DESC';
            currentSearchCriteria.query = '';
            currentSearchCriteria.priority = '';
            currentSearchCriteria.sortField = 'updatedAt';
            currentSearchCriteria.sortDirection = 'DESC';
            executeCustomerTicketSearch(0);
        });
    }

    if (pagePrevBtn) {
        pagePrevBtn.addEventListener('click', () => {
            if (currentSearchCriteria.page > 0) {
                executeCustomerTicketSearch(currentSearchCriteria.page - 1);
            }
        });
    }

    if (pageNextBtn) {
        pageNextBtn.addEventListener('click', () => {
            if (currentSearchCriteria.page + 1 < currentTotalPages) {
                executeCustomerTicketSearch(currentSearchCriteria.page + 1);
            }
        });
    }

    // Timeline Modal Close Wiring
    const timelineModal = document.getElementById('hlp-timeline-modal');
    const closeTimelineBtn = document.getElementById('hlp-close-timeline-btn');
    const dismissTimelineBtn = document.getElementById('hlp-dismiss-timeline-btn');
    const closeTimeline = () => {
        if (timelineModal) timelineModal.style.display = 'none';
        currentActiveTimelineTicket = null;
        currentPendingActionType = null;
    };
    if (closeTimelineBtn) closeTimelineBtn.addEventListener('click', closeTimeline);
    if (dismissTimelineBtn) dismissTimelineBtn.addEventListener('click', closeTimeline);

    // Module 29 Lifecycle Action Button Wiring
    const btnReopen = document.getElementById('btn-action-reopen');
    const btnFollowUp = document.getElementById('btn-action-followup');
    const btnCancel = document.getElementById('btn-action-cancel');
    const btnConfirmYes = document.getElementById('btn-confirm-resolved');
    const btnConfirmNo = document.getElementById('btn-dispute-resolved');
    const actionForm = document.getElementById('timeline-action-form-container');
    const actionTitle = document.getElementById('timeline-action-form-title');
    const actionInput = document.getElementById('timeline-action-reason-input');
    const actionError = document.getElementById('timeline-action-error');
    const actionSubmit = document.getElementById('timeline-action-submit-btn');
    const actionCancel = document.getElementById('timeline-action-cancel-btn');

    const showActionDrawer = (type, title, placeholder) => {
        currentPendingActionType = type;
        if (actionTitle) actionTitle.textContent = title;
        if (actionInput) {
            actionInput.placeholder = placeholder;
            actionInput.value = '';
        }
        if (actionError) actionError.style.display = 'none';
        if (actionForm) actionForm.style.display = 'block';
    };

    if (btnReopen) {
        btnReopen.addEventListener('click', () => {
            showActionDrawer('REOPEN', 'Reopen Support Ticket', 'Explain why the issue persists or has returned (min 5 chars)...');
        });
    }

    if (btnFollowUp) {
        btnFollowUp.addEventListener('click', () => {
            showActionDrawer('FOLLOW_UP', 'Submit Structured Follow-Up', 'Provide additional details, logs, or context...');
        });
    }

    if (btnCancel) {
        btnCancel.addEventListener('click', () => {
            showActionDrawer('CANCEL', 'Cancel Support Request', 'Provide reason for cancelling this ticket...');
        });
    }

    if (actionCancel) {
        actionCancel.addEventListener('click', () => {
            if (actionForm) actionForm.style.display = 'none';
            currentPendingActionType = null;
        });
    }

    if (btnConfirmYes) {
        btnConfirmYes.addEventListener('click', async () => {
            if (!currentActiveTimelineTicket) return;
            btnConfirmYes.disabled = true;
            try {
                await submitResolutionConfirmation(currentActiveTimelineTicket, {
                    outcome: 'CONFIRMED_RESOLVED',
                    explanation: 'Confirmed resolved by customer via portal'
                });
                await openTicketTimelineViewer(currentActiveTimelineTicket);
                loadDashboard();
            } catch (err) {
                alert(`Failed to confirm resolution: ${err.message}`);
            } finally {
                btnConfirmYes.disabled = false;
            }
        });
    }

    if (btnConfirmNo) {
        btnConfirmNo.addEventListener('click', () => {
            showActionDrawer('RESOLUTION_REJECT', 'Report Unresolved Issue', 'Please describe why the solution did not fix the problem...');
        });
    }

    if (actionSubmit) {
        actionSubmit.addEventListener('click', async () => {
            if (!currentActiveTimelineTicket || !currentPendingActionType) return;
            const text = actionInput ? actionInput.value.trim() : '';
            if (text.length < 5) {
                if (actionError) {
                    actionError.textContent = 'Please provide at least 5 characters.';
                    actionError.style.display = 'block';
                }
                return;
            }

            actionSubmit.disabled = true;
            try {
                if (currentPendingActionType === 'REOPEN') {
                    await reopenTicket(currentActiveTimelineTicket, { reason: text });
                } else if (currentPendingActionType === 'CANCEL') {
                    await cancelTicket(currentActiveTimelineTicket, { reason: text });
                } else if (currentPendingActionType === 'FOLLOW_UP') {
                    await submitTicketFollowUp(currentActiveTimelineTicket, { message: text });
                } else if (currentPendingActionType === 'RESOLUTION_REJECT') {
                    await submitResolutionConfirmation(currentActiveTimelineTicket, {
                        outcome: 'NOT_RESOLVED',
                        explanation: text
                    });
                }
                if (actionForm) actionForm.style.display = 'none';
                await openTicketTimelineViewer(currentActiveTimelineTicket);
                loadDashboard();
            } catch (err) {
                if (actionError) {
                    actionError.textContent = err.message || 'Operation failed.';
                    actionError.style.display = 'block';
                }
            } finally {
                actionSubmit.disabled = false;
            }
        });
    }

    // Company Context Select
    const contextSelect = document.getElementById('hlp-company-context-select');
    if (contextSelect) {
        contextSelect.addEventListener('change', (e) => {
            activeCompanyContext = e.target.value || null;
            loadDashboard();
        });
    }

    const modal = document.getElementById('hlp-ticket-modal');
    const openBtn = document.getElementById('hlp-open-ticket-btn');
    const closeBtn = document.getElementById('hlp-close-modal-btn');
    const cancelBtn = document.getElementById('hlp-cancel-modal-btn');
    const form = document.getElementById('hlp-guided-ticket-form');
    const btnBack = document.getElementById('w-btn-back');
    const btnNext = document.getElementById('w-btn-next');
    const btnSubmit = document.getElementById('w-btn-submit');

    if (openBtn && modal) {
        openBtn.addEventListener('click', async () => {
            modal.classList.add('active');
            resetWizard();
            await initializeGuidedForm();
        });
    }

    const closeModal = () => {
        if (modal) modal.classList.remove('active');
    };

    if (closeBtn) closeBtn.addEventListener('click', closeModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeModal);

    if (btnBack) {
        btnBack.addEventListener('click', () => {
            if (currentWizardStep > 1) {
                goToWizardStep(currentWizardStep - 1);
            }
        });
    }

    if (btnNext) {
        btnNext.addEventListener('click', async () => {
            if (validateStep(currentWizardStep)) {
                if (currentWizardStep === 4) {
                    populateReviewStep();
                }
                goToWizardStep(currentWizardStep + 1);
            }
        });
    }

    // Category Change Listener to update subcategories & custom fields
    const catSelect = document.getElementById('w-category-select');
    if (catSelect) {
        catSelect.addEventListener('change', async (e) => {
            const catId = e.target.value ? Number(e.target.value) : null;
            updateSubcategories(catId);
            await updateCustomFields(catId, null);
        });
    }

    const subSelect = document.getElementById('w-subcategory-select');
    if (subSelect) {
        subSelect.addEventListener('change', async (e) => {
            const catId = catSelect.value ? Number(catSelect.value) : null;
            const subId = e.target.value ? Number(e.target.value) : null;
            await updateCustomFields(catId, subId);
        });
    }

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (btnSubmit) {
                btnSubmit.disabled = true;
                btnSubmit.textContent = 'Submitting...';
            }

            const subject = document.getElementById('w-subject-input')?.value || '';
            const description = document.getElementById('w-description-input')?.value || '';
            const companyId = document.getElementById('w-context-select')?.value || null;
            const catId = document.getElementById('w-category-select')?.value ? Number(document.getElementById('w-category-select').value) : null;
            const subId = document.getElementById('w-subcategory-select')?.value ? Number(document.getElementById('w-subcategory-select').value) : null;
            const urgency = document.getElementById('w-urgency-select')?.value || 'MEDIUM';
            const impact = document.getElementById('w-impact-select')?.value || 'INDIVIDUAL_USER';

            // Gather custom fields
            const customFields = {};
            document.querySelectorAll('.w-dynamic-field').forEach(input => {
                const key = input.getAttribute('data-field-key');
                if (key) {
                    customFields[key] = input.value;
                }
            });

            try {
                if (!currentIdempotencyKey) {
                    currentIdempotencyKey = 'IDEM-' + Date.now() + '-' + Math.floor(Math.random() * 10000);
                }

                const result = await submitGuidedTicketRequest({
                    subject: subject,
                    description: description,
                    companyId: companyId,
                    categoryId: catId,
                    subcategoryId: subId,
                    customerReportedUrgency: urgency,
                    customerReportedImpact: impact,
                    customFields: customFields
                }, currentIdempotencyKey);

                showSuccessScreen(result);
                loadDashboard();
            } catch (err) {
                console.error('Submission failed:', err);
                alert(`Could not submit support request: ${err.message}`);
                if (btnSubmit) {
                    btnSubmit.disabled = false;
                    btnSubmit.textContent = 'Submit Support Request';
                }
            }
        });
    }

    const liveChatBtn = document.getElementById('btn-start-live-chat');
    if (liveChatBtn) {
        liveChatBtn.addEventListener('click', () => {
            alert('🟢 Live Support Desk initialized. Connecting to active candidate specialist...');
        });
    }

    const fbYes = document.getElementById('btn-fb-yes');
    const fbNo = document.getElementById('btn-fb-no');
    if (fbYes) fbYes.addEventListener('click', () => alert('Thank you for rating our candidate support!'));
    if (fbNo) fbNo.addEventListener('click', () => {
        if (openBtn) openBtn.click();
    });

    // Module 30: Preferences modal wiring
    const openPrefBtn = document.getElementById('hlp-open-preferences-btn');
    const closePrefBtn = document.getElementById('hlp-close-preferences-btn');
    const dismissPrefBtn = document.getElementById('hlp-dismiss-preferences-btn');
    const savePrefBtn = document.getElementById('hlp-save-preferences-btn');
    const prefModal = document.getElementById('hlp-preferences-modal');

    if (openPrefBtn) openPrefBtn.addEventListener('click', openPreferencesModal);
    if (closePrefBtn) closePrefBtn.addEventListener('click', () => { if (prefModal) prefModal.style.display = 'none'; });
    if (dismissPrefBtn) dismissPrefBtn.addEventListener('click', () => { if (prefModal) prefModal.style.display = 'none'; });
    if (savePrefBtn) savePrefBtn.addEventListener('click', savePreferences);

    // Module 30: Star rating buttons wiring
    const starButtons = document.querySelectorAll('.hlp-feedback-star-btn');
    starButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            const r = parseInt(btn.getAttribute('data-rating') || '0', 10);
            selectedFeedbackRating = r;
            updateStarRatingUI(r);
        });
    });

    // Module 30: Submit feedback button wiring
    const submitFeedbackBtn = document.getElementById('timeline-submit-feedback-btn');
    if (submitFeedbackBtn) {
        submitFeedbackBtn.addEventListener('click', handleFeedbackSubmission);
    }

    // Module 36: Customer Conversation Composer wiring
    setupCustomerConversationComposer();

    // Module 37: Customer Attachment Controls wiring
    setupCustomerAttachmentControls();
}

async function initializeGuidedForm() {
    try {
        guidedFormConfig = await fetchGuidedTicketConfig();
        populateFormConfig(guidedFormConfig);
    } catch (err) {
        console.warn('Could not load dynamic configuration, using fallbacks:', err);
        populateFormConfig({
            categories: [
                { id: 1, name: 'Applications & Job Tracking', code: 'APPLICATIONS' },
                { id: 2, name: 'Profile & Recruiter Visibility', code: 'PROFILE' },
                { id: 3, name: 'Messaging & InMail', code: 'MESSAGING' },
                { id: 4, name: 'Account & Security', code: 'SECURITY' }
            ],
            subcategoriesByCategory: {
                1: [{ id: 11, name: 'Resume Vector Parser' }, { id: 12, name: 'Meeting Links' }]
            },
            availableCompanyContexts: ['COMP-ACME-CORP']
        });
    }
}

function populateFormConfig(config) {
    // 1. Context options
    const ctxSelect = document.getElementById('w-context-select');
    if (ctxSelect) {
        let html = '<option value="">Personal Scope (Candidate Profile & Applications)</option>';
        if (config.availableCompanyContexts) {
            html += config.availableCompanyContexts.map(c => `<option value="${escapeHtml(c)}">Organization: ${escapeHtml(c)}</option>`).join('');
        }
        ctxSelect.innerHTML = html;
        if (activeCompanyContext) {
            ctxSelect.value = activeCompanyContext;
        }
    }

    // 2. Categories
    const catSelect = document.getElementById('w-category-select');
    if (catSelect && config.categories) {
        catSelect.innerHTML = '<option value="">-- Select an issue category --</option>' +
            config.categories.map(c => `<option value="${c.id}">${escapeHtml(c.name)}</option>`).join('');
    }
}

function updateSubcategories(categoryId) {
    const subSelect = document.getElementById('w-subcategory-select');
    if (!subSelect) return;

    if (!categoryId || !guidedFormConfig || !guidedFormConfig.subcategoriesByCategory || !guidedFormConfig.subcategoriesByCategory[categoryId]) {
        subSelect.innerHTML = '<option value="">-- Select a specific subcategory --</option>';
        return;
    }

    const subs = guidedFormConfig.subcategoriesByCategory[categoryId];
    subSelect.innerHTML = '<option value="">-- Select a specific subcategory --</option>' +
        subs.map(s => `<option value="${s.id}">${escapeHtml(s.name)}</option>`).join('');
}

async function updateCustomFields(categoryId, subcategoryId) {
    const container = document.getElementById('w-custom-fields-container');
    if (!container) return;

    try {
        const fields = await fetchDynamicCustomFields(categoryId, subcategoryId);
        if (!fields || fields.length === 0) {
            container.innerHTML = '<div style="font-size:12px; color:#64748B;">No additional category fields required.</div>';
            return;
        }

        container.innerHTML = fields.map(f => `
            <div class="hlp-form-group">
                <label style="font-weight:600; font-size:13px; color:#334155;">${escapeHtml(f.label || f.fieldName)} ${f.required ? '*' : ''}</label>
                <input type="text" class="w-dynamic-field" data-field-key="${escapeHtml(f.fieldKey || f.fieldName)}" placeholder="${escapeHtml(f.placeholder || '')}" style="width:100%; padding:9px 12px; border-radius:6px; border:1px solid #CBD5E1; font-size:13px;" ${f.required ? 'required' : ''}>
            </div>
        `).join('');
    } catch (e) {
        container.innerHTML = '';
    }
}

function goToWizardStep(step) {
    currentWizardStep = step;
    for (let i = 1; i <= 5; i++) {
        const el = document.getElementById(`wizard-step-${i}`);
        if (el) el.style.display = (i === step) ? 'block' : 'none';
    }

    const ind = document.getElementById('hlp-modal-step-indicator');
    const prog = document.getElementById('hlp-stepper-progress');
    const btnBack = document.getElementById('w-btn-back');
    const btnNext = document.getElementById('w-btn-next');
    const btnSubmit = document.getElementById('w-btn-submit');

    const stepTitles = [
        'Request Context',
        'Choose Issue Category',
        'Describe the Issue',
        'Impact & Details',
        'Review & Submit'
    ];

    if (ind) ind.textContent = `Step ${step} of 5: ${stepTitles[step - 1]}`;
    if (prog) prog.style.width = `${step * 20}%`;

    if (btnBack) btnBack.style.display = (step > 1) ? 'inline-block' : 'none';
    if (btnNext) btnNext.style.display = (step < 5) ? 'inline-block' : 'none';
    if (btnSubmit) btnSubmit.style.display = (step === 5) ? 'inline-block' : 'none';
}

function validateStep(step) {
    if (step === 2) {
        const cat = document.getElementById('w-category-select')?.value;
        if (!cat) {
            alert('Please select an issue category to proceed.');
            return false;
        }
    }
    if (step === 3) {
        const subj = document.getElementById('w-subject-input')?.value?.trim();
        const desc = document.getElementById('w-description-input')?.value?.trim();
        if (!subj || subj.length < 3) {
            alert('Subject must be at least 3 characters long.');
            return false;
        }
        if (!desc || desc.length < 10) {
            alert('Description must be at least 10 characters long.');
            return false;
        }
    }
    return true;
}

function populateReviewStep() {
    const ctx = document.getElementById('w-context-select');
    const cat = document.getElementById('w-category-select');
    const sub = document.getElementById('w-subcategory-select');
    const subj = document.getElementById('w-subject-input');
    const desc = document.getElementById('w-description-input');
    const urg = document.getElementById('w-urgency-select');
    const imp = document.getElementById('w-impact-select');

    if (document.getElementById('rev-context')) {
        document.getElementById('rev-context').textContent = ctx && ctx.value ? ctx.options[ctx.selectedIndex].text : 'Personal Candidate Account';
    }
    if (document.getElementById('rev-category')) {
        document.getElementById('rev-category').textContent = cat && cat.selectedIndex >= 0 ? cat.options[cat.selectedIndex].text : 'General';
    }
    if (document.getElementById('rev-subcategory')) {
        document.getElementById('rev-subcategory').textContent = sub && sub.value ? sub.options[sub.selectedIndex].text : 'None';
    }
    if (document.getElementById('rev-subject')) {
        document.getElementById('rev-subject').textContent = subj?.value || '';
    }
    if (document.getElementById('rev-description')) {
        document.getElementById('rev-description').textContent = desc?.value || '';
    }
    if (document.getElementById('rev-urgency')) {
        document.getElementById('rev-urgency').textContent = urg?.value || 'MEDIUM';
    }
    if (document.getElementById('rev-impact')) {
        document.getElementById('rev-impact').textContent = imp?.value || 'INDIVIDUAL_USER';
    }
}

function showSuccessScreen(result) {
    for (let i = 1; i <= 5; i++) {
        const el = document.getElementById(`wizard-step-${i}`);
        if (el) el.style.display = 'none';
    }
    const successScreen = document.getElementById('wizard-step-success');
    if (successScreen) successScreen.style.display = 'block';

    const refEl = document.getElementById('w-success-ref');
    const msgEl = document.getElementById('w-success-message');
    if (refEl) refEl.textContent = result.publicReference || 'HIRR-CONFIRMED';
    if (msgEl) msgEl.textContent = result.confirmationMessage || 'Support ticket registered successfully.';

    const btnBack = document.getElementById('w-btn-back');
    const btnNext = document.getElementById('w-btn-next');
    const btnSubmit = document.getElementById('w-btn-submit');
    const btnCancel = document.getElementById('hlp-cancel-modal-btn');
    if (btnBack) btnBack.style.display = 'none';
    if (btnNext) btnNext.style.display = 'none';
    if (btnSubmit) btnSubmit.style.display = 'none';
    if (btnCancel) btnCancel.textContent = 'Close';

    const prog = document.getElementById('hlp-stepper-progress');
    if (prog) prog.style.width = '100%';
    const ind = document.getElementById('hlp-modal-step-indicator');
    if (ind) ind.textContent = 'Completed';
}

function resetWizard() {
    currentWizardStep = 1;
    currentIdempotencyKey = null;
    const form = document.getElementById('hlp-guided-ticket-form');
    if (form) form.reset();
    const successScreen = document.getElementById('wizard-step-success');
    if (successScreen) successScreen.style.display = 'none';
    const btnCancel = document.getElementById('hlp-cancel-modal-btn');
    if (btnCancel) btnCancel.textContent = 'Cancel';
    goToWizardStep(1);
}

function formatTimeAgo(dateString) {
    if (!dateString) return 'recently';
    const date = new Date(dateString);
    const seconds = Math.floor((new Date() - date) / 1000);
    if (seconds < 60) return 'Just now';
    const minutes = Math.floor(seconds / 60);
    if (minutes < 60) return `${minutes}m ago`;
    const hours = Math.floor(minutes / 60);
    if (hours < 24) return `${hours}h ago`;
    const days = Math.floor(hours / 24);
    return `${days}d ago`;
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}


// ============================================================================
// MODULE 36: CUSTOMER CONVERSATION & MESSAGE LIFECYCLE
// ============================================================================

async function loadCustomerConversationMessages(reference) {
    const container = document.getElementById('hlp-conversation-messages');
    const countEl = document.getElementById('hlp-message-count-indicator');
    if (!container) return;

    try {
        const response = await fetchTicketMessages(reference, 0, 50);
        const messages = response.messages || [];
        if (countEl) countEl.textContent = `${messages.length} messages`;

        if (messages.length === 0) {
            container.innerHTML = '<div style="text-align: center; color: #64748b; padding: 16px; font-size: 13px;">No messages yet. Send a message to your support specialist below.</div>';
            return;
        }

        container.innerHTML = messages.map(msg => {
            const isCustomer = msg.senderType === 'CUSTOMER';
            const bg = isCustomer ? '#EBF5FF' : '#F0FDF4';
            const align = isCustomer ? 'flex-end' : 'flex-start';
            const authorTag = isCustomer ? 'You (Customer)' : `${escapeHtml(msg.senderName)} (Support Specialist)`;
            const tagColor = isCustomer ? '#1D4ED8' : '#0F766E';

            return `
                <div style="align-self: ${align}; max-width: 82%; background: ${bg}; border: 1px solid #CBD5E1; border-radius: 8px; padding: 10px 14px; font-size: 13px; box-shadow: 0 1px 2px rgba(0,0,0,0.05);">
                    <div style="display: flex; justify-content: space-between; align-items: center; gap: 12px; margin-bottom: 4px;">
                        <span style="font-weight: 600; font-size: 11px; color: ${tagColor};">${authorTag}</span>
                        <span style="font-size: 10px; color: #64748B;">${formatTimeAgo(msg.createdAt)}</span>
                    </div>
                    <div style="color: #1E293B; white-space: pre-wrap; line-height: 1.45;">${escapeHtml(msg.content)}</div>
                    ${msg.isEdited ? '<div style="font-size: 10px; color: #94A3B8; margin-top: 4px;">(edited)</div>' : ''}
                </div>
            `;
        }).join('');

        container.scrollTop = container.scrollHeight;
    } catch (e) {
        console.warn('Failed to load conversation messages:', e);
        container.innerHTML = '<div style="text-align: center; color: #EF4444; padding: 12px; font-size: 12px;">Failed to load messages.</div>';
    }
}

function setupCustomerConversationComposer() {
    const form = document.getElementById('form-customer-post-message');
    const input = document.getElementById('input-customer-message-text');
    const counter = document.getElementById('customer-msg-char-counter');
    const btnSubmit = document.getElementById('btn-customer-send-message');

    if (input && counter) {
        input.addEventListener('input', () => {
            const len = input.value.length;
            counter.textContent = `${len} / 5000`;
            counter.style.color = len > 4800 ? '#EF4444' : '#64748B';
        });
    }

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!currentActiveTimelineTicket) {
                alert('No active ticket selected.');
                return;
            }

            const text = input ? input.value.trim() : '';
            if (!text) {
                alert('Message content cannot be blank.');
                return;
            }

            if (btnSubmit) {
                btnSubmit.disabled = true;
                btnSubmit.textContent = 'Sending...';
            }

            try {
                const idempotencyKey = `MSG-${Date.now()}-${Math.random().toString(36).substring(2, 8)}`;
                const postedMsg = await postTicketMessage(currentActiveTimelineTicket, text, idempotencyKey);

                // If customer attached a file, upload it bound to the ticket & message
                if (currentCustomerSelectedFile) {
                    try {
                        const uploadRes = await uploadTicketAttachment(
                            currentActiveTimelineTicket,
                            currentCustomerSelectedFile,
                            postedMsg ? postedMsg.messageId : null,
                            null,
                            'PUBLIC'
                        );
                        if (uploadRes && (uploadRes.status === 'QUARANTINED' || uploadRes.scanStatus === 'INFECTED')) {
                            alert('Notice: Your attachment was flagged by security scanning and quarantined per file safety policy.');
                        }
                    } catch (attErr) {
                        console.warn('Attachment upload failed:', attErr);
                        alert(`Message posted, but attachment failed to upload: ${attErr.message}`);
                    }
                    // Reset selected file
                    const fileInput = document.getElementById('input-customer-message-file');
                    if (fileInput) fileInput.value = '';
                    const chip = document.getElementById('customer-file-selected-chip');
                    if (chip) chip.style.display = 'none';
                    currentCustomerSelectedFile = null;
                }

                if (input) input.value = '';
                if (counter) counter.textContent = '0 / 5000';
                await loadCustomerConversationMessages(currentActiveTimelineTicket);
                await loadCustomerTicketAttachments(currentActiveTimelineTicket);
            } catch (err) {
                alert(`Failed to send message: ${err.message}`);
            } finally {
                if (btnSubmit) {
                    btnSubmit.disabled = false;
                    btnSubmit.textContent = 'Send Message';
                }
            }
        });
    }
}

// Module 37: Customer Attachment Handling
let currentCustomerSelectedFile = null;

async function loadCustomerTicketAttachments(reference) {
    const listEl = document.getElementById('hlp-attachments-list');
    const badgeEl = document.getElementById('hlp-attachments-badge');
    if (!listEl) return;

    try {
        const attachments = await fetchTicketAttachments(reference);
        const publicAtts = (attachments || []).filter(a => a.visibility === 'PUBLIC' && a.status === 'AVAILABLE' && (a.scanStatus === 'CLEAN' || !a.scanStatus));
        if (badgeEl) badgeEl.textContent = `${publicAtts.length} files`;

        if (publicAtts.length === 0) {
            listEl.innerHTML = '<div style="font-size: 12px; color: #94A3B8; font-style: italic;">No attachments for this ticket.</div>';
            return;
        }

        listEl.innerHTML = publicAtts.map(att => {
            const sizeStr = formatFileSize(att.fileSize);
            const safeName = escapeHtml(att.originalFilename);
            return `
                <div style="display: flex; justify-content: space-between; align-items: center; background: #F8FAFC; border: 1px solid #E2E8F0; padding: 6px 12px; border-radius: 6px; font-size: 12px;">
                    <div style="display: flex; align-items: center; gap: 8px;">
                        <span>📄</span>
                        <span style="font-weight: 500; color: #0F172A;">${safeName}</span>
                        <span style="color: #64748B; font-size: 11px;">(${sizeStr})</span>
                        <span style="font-size: 10px; color: #166534; background: #DCFCE7; border: 1px solid #86EFAC; padding: 2px 6px; border-radius: 4px; font-weight: 500;">✓ Verified Clean</span>
                    </div>
                    <button type="button" class="btn-download-att" data-id="${escapeHtml(att.attachmentId)}" data-name="${escapeHtml(att.sanitizedFilename || att.originalFilename)}" style="background: #0A66C2; color: #FFF; border: none; padding: 4px 10px; border-radius: 4px; font-size: 11px; cursor: pointer;">
                        Download
                    </button>
                </div>
            `;
        }).join('');

        listEl.querySelectorAll('.btn-download-att').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const attId = e.currentTarget.getAttribute('data-id');
                const filename = e.currentTarget.getAttribute('data-name');
                try {
                    btn.disabled = true;
                    btn.textContent = 'Downloading...';
                    const blob = await downloadAttachmentBlob(attId);
                    const url = window.URL.createObjectURL(blob);
                    const a = document.createElement('a');
                    a.style.display = 'none';
                    a.href = url;
                    a.download = filename;
                    document.body.appendChild(a);
                    a.click();
                    window.URL.revokeObjectURL(url);
                    a.remove();
                } catch (err) {
                    alert(`Download failed: ${err.message}`);
                } finally {
                    btn.disabled = false;
                    btn.textContent = 'Download';
                }
            });
        });
    } catch (err) {
        console.warn('Failed to load ticket attachments:', err);
        listEl.innerHTML = '<div style="font-size: 12px; color: #DC2626;">Failed to load attachments.</div>';
    }
}

function setupCustomerAttachmentControls() {
    const attachBtn = document.getElementById('btn-customer-attach-file');
    const fileInput = document.getElementById('input-customer-message-file');
    const chip = document.getElementById('customer-file-selected-chip');
    const nameEl = document.getElementById('customer-file-selected-name');
    const sizeEl = document.getElementById('customer-file-selected-size');
    const clearBtn = document.getElementById('btn-customer-clear-file');

    if (attachBtn && fileInput) {
        attachBtn.addEventListener('click', () => fileInput.click());

        fileInput.addEventListener('change', () => {
            if (fileInput.files && fileInput.files.length > 0) {
                const file = fileInput.files[0];
                if (file.size > 10 * 1024 * 1024) {
                    alert('File size exceeds the 10MB limit.');
                    fileInput.value = '';
                    currentCustomerSelectedFile = null;
                    if (chip) chip.style.display = 'none';
                    return;
                }
                currentCustomerSelectedFile = file;
                if (nameEl) nameEl.textContent = file.name;
                if (sizeEl) sizeEl.textContent = `(${formatFileSize(file.size)})`;
                if (chip) chip.style.display = 'inline-flex';
            }
        });
    }

    if (clearBtn && fileInput) {
        clearBtn.addEventListener('click', () => {
            fileInput.value = '';
            currentCustomerSelectedFile = null;
            if (chip) chip.style.display = 'none';
        });
    }
}

function formatFileSize(bytes) {
    if (!bytes || bytes === 0) return '0 B';
    const k = 1024;
    const sizes = ['B', 'KB', 'MB', 'GB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return parseFloat((bytes / Math.pow(k, i)).toFixed(1)) + ' ' + sizes[i];
}
