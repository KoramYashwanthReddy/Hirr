// frontend/app/support-experience-analytics/dashboard.js
// HirrApp Module 89 - Customer Experience Dashboard Controller

import { CustomerExperienceApi } from './dashboard.api.js';

let currentTrendsPeriod = 'DAILY';

document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initFilters();
    initModals();
    loadDashboardData();
    loadTrends(currentTrendsPeriod);
    loadCategoryBreakdowns();
    loadResponses();
    loadSurveys();
    loadInvitations();
    loadRepeatContacts();
});

function initTabs() {
    const tabs = document.querySelectorAll('.cx-tab-btn');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            document.querySelectorAll('.cx-tab-view').forEach(v => v.classList.remove('active'));

            tab.classList.add('active');
            const targetView = document.getElementById(tab.dataset.tab);
            if (targetView) {
                targetView.classList.add('active');
            }
        });
    });

    document.getElementById('btnTrendDaily')?.addEventListener('click', () => loadTrends('DAILY'));
    document.getElementById('btnTrendWeekly')?.addEventListener('click', () => loadTrends('WEEKLY'));
    document.getElementById('btnTrendMonthly')?.addEventListener('click', () => loadTrends('MONTHLY'));
}

function initFilters() {
    document.getElementById('btnRefresh')?.addEventListener('click', refreshAll);
    document.getElementById('btnApplyFilters')?.addEventListener('click', refreshAll);
    document.getElementById('btnResetFilters')?.addEventListener('click', () => {
        document.getElementById('filterStartDate').value = '';
        document.getElementById('filterEndDate').value = '';
        document.getElementById('filterCompanyId').value = '';
        document.getElementById('filterCategory').value = '';
        refreshAll();
    });
}

function getFilterParams() {
    return {
        startDate: document.getElementById('filterStartDate')?.value || undefined,
        endDate: document.getElementById('filterEndDate')?.value || undefined,
        companyId: document.getElementById('filterCompanyId')?.value || undefined,
        category: document.getElementById('filterCategory')?.value || undefined
    };
}

function refreshAll() {
    loadDashboardData();
    loadTrends(currentTrendsPeriod);
    loadCategoryBreakdowns();
    loadResponses();
    loadSurveys();
    loadInvitations();
    loadRepeatContacts();
}

async function loadDashboardData() {
    try {
        const params = getFilterParams();
        const data = await CustomerExperienceApi.getDashboard(params);

        document.getElementById('kpiAvgCsat').textContent = data.averageCsatScore !== null ? `${data.averageCsatScore}%` : '--%';
        document.getElementById('kpiCsatPositive').textContent = data.csatPositiveRate !== null ? `${data.csatPositiveRate}%` : '--%';
        document.getElementById('kpiAvgEffort').textContent = data.averageEffortScore !== null ? `${data.averageEffortScore}%` : '--%';
        document.getElementById('kpiResponseRate').textContent = data.responseRate !== null ? `${data.responseRate}%` : '--%';
        document.getElementById('kpiSentCount').textContent = data.totalInvitationsSent || 0;
        document.getElementById('kpiResponsesCount').textContent = data.totalFeedbackResponses || 0;
        document.getElementById('kpiRepeatRate').textContent = data.repeatContactRate !== null ? `${data.repeatContactRate}%` : '--%';
        document.getElementById('kpiRepeatCount').textContent = data.totalRepeatContacts || 0;
        document.getElementById('kpiResolutionFailures').textContent = data.confirmedResolutionFailures || 0;
    } catch (e) {
        console.error('Error loading CX dashboard metrics:', e);
    }
}

async function loadTrends(period = 'DAILY') {
    currentTrendsPeriod = period;
    const tbody = document.getElementById('tbodyTrends');
    if (!tbody) return;

    try {
        const params = { ...getFilterParams(), period };
        const trends = await CustomerExperienceApi.getTrends(params);

        if (!trends || trends.length === 0) {
            tbody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: var(--cx-text-muted);">No trend data for period</td></tr>';
            return;
        }

        tbody.innerHTML = trends.map(t => `
            <tr>
                <td><strong>${escapeHtml(t.periodIdentifier || '')}</strong></td>
                <td>${t.averageCsat !== null ? t.averageCsat + '%' : '--'}</td>
                <td>${t.csatPositiveRate !== null ? t.csatPositiveRate + '%' : '--'}</td>
                <td>${t.averageEffort !== null ? t.averageEffort + '%' : '--'}</td>
                <td>${t.responseRate !== null ? t.responseRate + '%' : '--'}</td>
                <td>${t.repeatContactRate !== null ? t.repeatContactRate + '%' : '--'}</td>
            </tr>
        `).join('');
    } catch (e) {
        console.error('Error loading CX trends:', e);
        tbody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: var(--cx-accent-red);">Failed to load trends</td></tr>';
    }
}

async function loadCategoryBreakdowns() {
    const tbody = document.getElementById('tbodyCategories');
    if (!tbody) return;

    try {
        const params = getFilterParams();
        const cats = await CustomerExperienceApi.getCategoryBreakdowns(params);

        if (!cats || cats.length === 0) {
            tbody.innerHTML = '<tr><td colspan="5" style="text-align: center; color: var(--cx-text-muted);">No category data</td></tr>';
            return;
        }

        tbody.innerHTML = cats.map(c => `
            <tr>
                <td><strong>${escapeHtml(c.category || '')}</strong></td>
                <td>${c.totalResponses || 0}</td>
                <td>${c.averageCsat !== null ? c.averageCsat + '%' : '--'}</td>
                <td>${c.averageEffort !== null ? c.averageEffort + '%' : '--'}</td>
                <td>${c.repeatContactRate !== null ? c.repeatContactRate + '%' : '--'}</td>
            </tr>
        `).join('');
    } catch (e) {
        console.error('Error loading category breakdown:', e);
        tbody.innerHTML = '<tr><td colspan="5" style="text-align: center; color: var(--cx-accent-red);">Failed to load categories</td></tr>';
    }
}

async function loadResponses() {
    const tbody = document.getElementById('tbodyResponses');
    if (!tbody) return;

    try {
        const params = getFilterParams();
        const data = await CustomerExperienceApi.searchResponses(params);
        const list = Array.isArray(data) ? data : (data.content || []);

        if (!list || list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: var(--cx-text-muted);">No responses matching criteria</td></tr>';
            return;
        }

        tbody.innerHTML = list.map(r => {
            const sentimentBadge = getSentimentBadge(r.sentiment);
            return `
                <tr>
                    <td><code>${escapeHtml(r.ticketReference || '')}</code></td>
                    <td>${escapeHtml(r.customerEmail || 'Anonymous')}</td>
                    <td><strong>${r.normalizedCsatScore !== null ? r.normalizedCsatScore + '%' : (r.csatScore || '--')}</strong></td>
                    <td>${r.normalizedEffortScore !== null ? r.normalizedEffortScore + '%' : (r.effortScore || '--')}</td>
                    <td>${sentimentBadge}</td>
                    <td style="max-width: 300px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;" title="${escapeHtml(r.qualitativeFeedback || '')}">
                        ${escapeHtml(r.qualitativeFeedback || '<em>None</em>')}
                    </td>
                    <td>${r.submittedAt ? new Date(r.submittedAt).toLocaleDateString() : '--'}</td>
                </tr>
            `;
        }).join('');
    } catch (e) {
        console.error('Error loading responses:', e);
        tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: var(--cx-accent-red);">Failed to load responses</td></tr>';
    }
}

async function loadSurveys() {
    const container = document.getElementById('surveysList');
    if (!container) return;

    try {
        const surveys = await CustomerExperienceApi.listSurveys();
        if (!surveys || surveys.length === 0) {
            container.innerHTML = '<div style="color: var(--cx-text-muted); text-align: center; padding: 20px;">No surveys configured.</div>';
            return;
        }

        container.innerHTML = surveys.map(s => `
            <div class="cx-survey-card">
                <div class="cx-survey-header">
                    <div>
                        <span class="cx-survey-title">${escapeHtml(s.title || '')}</span>
                        <code style="margin-left: 8px; color: var(--cx-accent-blue);">${escapeHtml(s.surveyCode || '')}</code>
                    </div>
                    <div>
                        <span class="cx-badge ${s.status === 'PUBLISHED' ? 'badge-responded' : 'badge-sent'}">${s.status}</span>
                        <span style="font-size: 12px; color: var(--cx-text-secondary); margin-left: 8px;">v${s.activeVersion || 1}</span>
                    </div>
                </div>
                <p style="margin: 6px 0 12px 0; color: var(--cx-text-secondary);">${escapeHtml(s.description || 'No description provided')}</p>
                <div style="display: flex; gap: 8px;">
                    ${s.status === 'DRAFT' ? `<button class="cx-btn cx-btn-sm cx-btn-primary" onclick="window.cxPublishSurvey('${s.id}')">Publish Version</button>` : ''}
                    ${s.status === 'PUBLISHED' ? `<button class="cx-btn cx-btn-sm" onclick="window.cxRetireSurvey('${s.id}')">Retire</button>` : ''}
                </div>
            </div>
        `).join('');
    } catch (e) {
        console.error('Error loading surveys:', e);
        container.innerHTML = '<div style="color: var(--cx-accent-red); padding: 20px;">Failed to load surveys.</div>';
    }
}

async function loadInvitations() {
    const tbody = document.getElementById('tbodyInvitations');
    if (!tbody) return;

    try {
        const params = getFilterParams();
        const data = await CustomerExperienceApi.searchInvitations(params);
        const list = Array.isArray(data) ? data : (data.content || []);

        if (!list || list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: var(--cx-text-muted);">No feedback invitations found</td></tr>';
            return;
        }

        tbody.innerHTML = list.map(inv => {
            const statusBadge = getInvitationBadge(inv.status);
            return `
                <tr>
                    <td><code>${escapeHtml(inv.invitationCode || '')}</code></td>
                    <td><code>${escapeHtml(inv.ticketReference || '')}</code></td>
                    <td>${escapeHtml(inv.customerEmail || '')}</td>
                    <td>v${inv.surveyVersionNumber || 1}</td>
                    <td>${statusBadge}</td>
                    <td>${inv.sentAt ? new Date(inv.sentAt).toLocaleDateString() : '--'}</td>
                    <td>${inv.expiresAt ? new Date(inv.expiresAt).toLocaleDateString() : '--'}</td>
                    <td>
                        ${inv.status === 'SENT' || inv.status === 'OPENED' ? `
                            <button class="cx-btn cx-btn-sm" onclick="window.cxCancelInvitation('${inv.id}')">Cancel</button>
                        ` : '--'}
                    </td>
                </tr>
            `;
        }).join('');
    } catch (e) {
        console.error('Error loading invitations:', e);
        tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: var(--cx-accent-red);">Failed to load invitations</td></tr>';
    }
}

async function loadRepeatContacts() {
    const tbody = document.getElementById('tbodyRepeatContacts');
    if (!tbody) return;

    try {
        const params = getFilterParams();
        const data = await CustomerExperienceApi.searchRepeatContacts(params);
        const list = Array.isArray(data) ? data : (data.content || []);

        if (!list || list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: var(--cx-text-muted);">No repeat contacts recorded</td></tr>';
            return;
        }

        tbody.innerHTML = list.map(rc => {
            const confBadge = getConfidenceBadge(rc.matchingConfidence);
            return `
                <tr>
                    <td><code>${escapeHtml(rc.repeatTicketReference || '')}</code></td>
                    <td><code>${escapeHtml(rc.priorTicketReference || '')}</code></td>
                    <td>${escapeHtml(rc.customerEmail || rc.companyId || '--')}</td>
                    <td>${rc.elapsedDays !== null ? rc.elapsedDays + 'd' : '--'}</td>
                    <td>${confBadge}</td>
                    <td>${escapeHtml(rc.matchingDimension || '--')}</td>
                    <td>
                        <span class="cx-badge ${rc.isResolutionFailure ? 'badge-neg' : 'badge-pos'}">
                            ${rc.isResolutionFailure ? 'Failure' : 'Legitimate'}
                        </span>
                    </td>
                    <td>
                        <button class="cx-btn cx-btn-sm" onclick="window.cxOpenCorrectionModal('${rc.id}', '${rc.repeatTicketReference}', ${rc.isRepeatContact}, '${rc.matchingConfidence}', ${rc.isResolutionFailure})">Correct</button>
                    </td>
                </tr>
            `;
        }).join('');
    } catch (e) {
        console.error('Error loading repeat contacts:', e);
        tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: var(--cx-accent-red);">Failed to load repeat contacts</td></tr>';
    }
}

function initModals() {
    // Open modal triggers
    document.getElementById('btnCreateSurvey')?.addEventListener('click', () => {
        document.getElementById('modalCreateSurvey').classList.add('active');
    });

    document.getElementById('btnSendInvitation')?.addEventListener('click', () => {
        document.getElementById('modalSendInvitation').classList.add('active');
    });

    // Close buttons
    document.querySelectorAll('[data-close]').forEach(btn => {
        btn.addEventListener('click', () => {
            const modalId = btn.dataset.close;
            document.getElementById(modalId)?.classList.remove('active');
        });
    });

    // Form submit handlers
    document.getElementById('formCreateSurvey')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            const payload = {
                surveyCode: document.getElementById('inputSurveyCode').value,
                title: document.getElementById('inputSurveyTitle').value,
                description: document.getElementById('inputSurveyDesc').value,
                surveyType: document.getElementById('inputSurveyType').value,
                isAnonymousAllowed: true,
                questions: [
                    {
                        questionCode: 'Q_CSAT',
                        questionText: 'How satisfied are you with the resolution of your support request?',
                        questionType: 'CSAT_5_POINT',
                        scaleType: 'CSAT_1_TO_5',
                        isRequired: true,
                        displayOrder: 1
                    },
                    {
                        questionCode: 'Q_CES',
                        questionText: 'HirrApp made it easy for me to handle my issue.',
                        questionType: 'EFFORT_7_POINT',
                        scaleType: 'CES_1_TO_7',
                        isRequired: false,
                        displayOrder: 2
                    },
                    {
                        questionCode: 'Q_COMMENTS',
                        questionText: 'Do you have any additional feedback or comments?',
                        questionType: 'OPEN_TEXT',
                        isRequired: false,
                        displayOrder: 3
                    }
                ]
            };
            await CustomerExperienceApi.createSurvey(payload);
            document.getElementById('modalCreateSurvey').classList.remove('active');
            loadSurveys();
        } catch (err) {
            alert('Failed to create survey: ' + err.message);
        }
    });

    document.getElementById('formSendInvitation')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            const payload = {
                surveyCode: document.getElementById('invSurveyCode').value,
                ticketReference: document.getElementById('invTicketRef').value,
                customerEmail: document.getElementById('invEmail').value,
                customerName: document.getElementById('invName').value,
                dispatchChannel: document.getElementById('invChannel').value
            };
            await CustomerExperienceApi.createInvitation(payload);
            document.getElementById('modalSendInvitation').classList.remove('active');
            loadInvitations();
            loadDashboardData();
        } catch (err) {
            alert('Failed to send invitation: ' + err.message);
        }
    });

    document.getElementById('formRepeatCorrection')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            const rcId = document.getElementById('rcId').value;
            const payload = {
                isRepeatContact: document.getElementById('rcIsRepeat').value === 'true',
                newConfidence: document.getElementById('rcConfidence').value,
                isResolutionFailure: document.getElementById('rcIsFailure').value === 'true',
                correctionReason: document.getElementById('rcReason').value
            };
            await CustomerExperienceApi.correctRepeatContact(rcId, payload);
            document.getElementById('modalRepeatCorrection').classList.remove('active');
            loadRepeatContacts();
            loadDashboardData();
        } catch (err) {
            alert('Failed to correct repeat contact: ' + err.message);
        }
    });
}

// Global modal triggers
window.cxOpenCorrectionModal = (id, ref, isRepeat, confidence, isFailure) => {
    document.getElementById('rcId').value = id;
    document.getElementById('rcTicketRef').value = ref;
    document.getElementById('rcIsRepeat').value = isRepeat ? 'true' : 'false';
    document.getElementById('rcConfidence').value = confidence || 'HIGH';
    document.getElementById('rcIsFailure').value = isFailure ? 'true' : 'false';
    document.getElementById('rcReason').value = '';
    document.getElementById('modalRepeatCorrection').classList.add('active');
};

window.cxPublishSurvey = async (surveyId) => {
    if (!confirm('Publish this survey version? Existing published versions will be archived.')) return;
    try {
        await CustomerExperienceApi.publishSurvey(surveyId);
        loadSurveys();
    } catch (e) {
        alert('Failed to publish survey: ' + e.message);
    }
};

window.cxRetireSurvey = async (surveyId) => {
    if (!confirm('Retire this survey? No further invitations will be dispatched for it.')) return;
    try {
        await CustomerExperienceApi.retireSurvey(surveyId);
        loadSurveys();
    } catch (e) {
        alert('Failed to retire survey: ' + e.message);
    }
};

window.cxCancelInvitation = async (invId) => {
    const reason = prompt('Cancellation reason:', 'Manual cancellation by supervisor');
    if (reason === null) return;
    try {
        await CustomerExperienceApi.cancelInvitation(invId, reason);
        loadInvitations();
        loadDashboardData();
    } catch (e) {
        alert('Failed to cancel invitation: ' + e.message);
    }
};

function getSentimentBadge(sentiment) {
    if (!sentiment) return '<span class="cx-badge badge-neu">NONE</span>';
    switch (sentiment.toUpperCase()) {
        case 'POSITIVE': return '<span class="cx-badge badge-pos">POSITIVE</span>';
        case 'NEGATIVE': return '<span class="cx-badge badge-neg">NEGATIVE</span>';
        default: return '<span class="cx-badge badge-neu">NEUTRAL</span>';
    }
}

function getInvitationBadge(status) {
    if (!status) return '';
    switch (status.toUpperCase()) {
        case 'SENT': return '<span class="cx-badge badge-sent">SENT</span>';
        case 'RESPONDED': return '<span class="cx-badge badge-responded">RESPONDED</span>';
        case 'EXPIRED': return '<span class="cx-badge badge-expired">EXPIRED</span>';
        case 'CANCELLED': return '<span class="cx-badge badge-cancelled">CANCELLED</span>';
        default: return `<span class="cx-badge badge-sent">${status}</span>`;
    }
}

function getConfidenceBadge(confidence) {
    if (!confidence) return '';
    switch (confidence.toUpperCase()) {
        case 'CONFIRMED_REPEAT': return '<span class="cx-badge badge-confirmed">CONFIRMED</span>';
        case 'HIGH': return '<span class="cx-badge badge-high">HIGH</span>';
        case 'MEDIUM': return '<span class="cx-badge badge-medium">MEDIUM</span>';
        case 'LOW': return '<span class="cx-badge badge-low">LOW</span>';
        default: return `<span class="cx-badge">${confidence}</span>`;
    }
}

function escapeHtml(str) {
    if (typeof str !== 'string') return '';
    return str.replace(/[&<>"']/g, match => {
        switch (match) {
            case '&': return '&amp;';
            case '<': return '&lt;';
            case '>': return '&gt;';
            case '"': return '&quot;';
            case "'": return '&#39;';
            default: return match;
        }
    });
}

