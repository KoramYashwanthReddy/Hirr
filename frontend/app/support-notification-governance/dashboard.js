// HirrApp Support Notification Governance UI Controller
document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModals();
    bindEvents();
    loadAllData();
});

function initTabs() {
    const tabs = document.querySelectorAll('.notif-tab');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            document.querySelectorAll('.notif-tab-content').forEach(c => c.classList.remove('active'));
            tab.classList.add('active');
            const targetId = tab.getAttribute('data-tab');
            const targetEl = document.getElementById(targetId);
            if (targetEl) targetEl.classList.add('active');
        });
    });
}

function initModals() {
    // Preview Modal
    const btnTestPreview = document.getElementById('btnTestPreview');
    const modalPreview = document.getElementById('modalPreview');
    const btnClosePreview = document.getElementById('btnClosePreview');
    if (btnTestPreview && modalPreview) {
        btnTestPreview.addEventListener('click', () => modalPreview.classList.add('active'));
    }
    if (btnClosePreview && modalPreview) {
        btnClosePreview.addEventListener('click', () => modalPreview.classList.remove('active'));
    }

    // Dispatch Modal
    const btnOpenDispatch = document.getElementById('btnOpenDispatchModal');
    const modalDispatch = document.getElementById('modalDispatch');
    const btnCloseDispatch = document.getElementById('btnCloseDispatch');
    if (btnOpenDispatch && modalDispatch) {
        btnOpenDispatch.addEventListener('click', () => modalDispatch.classList.add('active'));
    }
    if (btnCloseDispatch && modalDispatch) {
        btnCloseDispatch.addEventListener('click', () => modalDispatch.classList.remove('active'));
    }

    // Create Template Modal
    const btnCreateTemplate = document.getElementById('btnCreateTemplateModal');
    const modalCreateTemplate = document.getElementById('modalCreateTemplate');
    const btnCloseCreateTemplate = document.getElementById('btnCloseCreateTemplate');
    if (btnCreateTemplate && modalCreateTemplate) {
        btnCreateTemplate.addEventListener('click', () => modalCreateTemplate.classList.add('active'));
    }
    if (btnCloseCreateTemplate && modalCreateTemplate) {
        btnCloseCreateTemplate.addEventListener('click', () => modalCreateTemplate.classList.remove('active'));
    }
}

function bindEvents() {
    const btnRefresh = document.getElementById('btnRefresh');
    if (btnRefresh) {
        btnRefresh.addEventListener('click', loadAllData);
    }

    // Filter templates
    const filterCat = document.getElementById('filterTemplateCategory');
    const filterStat = document.getElementById('filterTemplateStatus');
    if (filterCat) filterCat.addEventListener('change', loadTemplates);
    if (filterStat) filterStat.addEventListener('change', loadTemplates);

    // Execute Preview
    const btnExecutePreview = document.getElementById('btnExecutePreview');
    if (btnExecutePreview) {
        btnExecutePreview.addEventListener('click', handleExecutePreview);
    }

    // Dispatch Form Submit
    const formDispatch = document.getElementById('formDispatch');
    if (formDispatch) {
        formDispatch.addEventListener('submit', handleDispatchSubmit);
    }

    // Create Template Form Submit
    const formCreateTemplate = document.getElementById('formCreateTemplate');
    if (formCreateTemplate) {
        formCreateTemplate.addEventListener('submit', handleCreateTemplateSubmit);
    }

    // Inbox filters & actions
    const chkUnreadOnly = document.getElementById('chkUnreadOnly');
    if (chkUnreadOnly) {
        chkUnreadOnly.addEventListener('change', loadInbox);
    }

    const btnMarkAllRead = document.getElementById('btnMarkAllRead');
    if (btnMarkAllRead) {
        btnMarkAllRead.addEventListener('click', async () => {
            try {
                await window.NotificationApi.markAllAsRead();
                loadInbox();
                loadDashboardMetrics();
            } catch (e) {
                alert('Error marking all as read: ' + e.message);
            }
        });
    }
}

async function loadAllData() {
    await Promise.allSettled([
        loadDashboardMetrics(),
        loadTemplates(),
        loadPreferencesAndPolicies(),
        loadDeliveries(),
        loadInbox()
    ]);
}

async function loadDashboardMetrics() {
    try {
        const metrics = await window.NotificationApi.getDashboard();
        document.getElementById('kpiTotalNotifications').textContent = metrics.totalNotifications ?? 0;
        document.getElementById('kpiTotalDeliveries').textContent = metrics.totalDeliveries ?? 0;
        document.getElementById('kpiSuccessRate').textContent = `${metrics.deliverySuccessRatePercent ?? 100}%`;
        document.getElementById('kpiSuppressed').textContent = metrics.suppressedCount ?? 0;
        document.getElementById('kpiFailed').textContent = metrics.failedCount ?? 0;
    } catch (e) {
        console.error('Failed to load metrics:', e);
    }
}

async function loadTemplates() {
    const cat = document.getElementById('filterTemplateCategory')?.value || '';
    const stat = document.getElementById('filterTemplateStatus')?.value || '';
    const tbody = document.getElementById('templateTableBody');

    try {
        const templates = await window.NotificationApi.getTemplates(cat, stat);
        if (!templates || templates.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7">No templates found matching criteria.</td></tr>';
            return;
        }

        tbody.innerHTML = templates.map(t => `
            <tr>
                <td><code>${escapeHtml(t.templateKey)}</code></td>
                <td><strong>${escapeHtml(t.name)}</strong></td>
                <td>${escapeHtml(t.category)}</td>
                <td>${escapeHtml(t.channel)}</td>
                <td>v${t.version}</td>
                <td><span class="notif-badge badge-${t.status.toLowerCase()}">${t.status}</span></td>
                <td>
                    ${t.status === 'DRAFT' ? `<button class="notif-btn notif-btn-sm notif-btn-primary" onclick="publishTemplate('${t.templateId}')">Publish</button>` : ''}
                    <button class="notif-btn notif-btn-sm" onclick="previewExistingTemplate('${t.templateId}')">Preview</button>
                </td>
            </tr>
        `).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="7" class="notif-text-danger">Failed to load templates: ${e.message}</td></tr>`;
    }
}

async function loadPreferencesAndPolicies() {
    const prefContainer = document.getElementById('preferencesContainer');
    const policyContainer = document.getElementById('policiesContainer');

    try {
        const [prefs, policies] = await Promise.all([
            window.NotificationApi.getPreferences(),
            window.NotificationApi.getPolicies()
        ]);

        prefContainer.innerHTML = prefs.map(p => `
            <div class="notif-pref-card">
                <div class="notif-pref-header">
                    <strong>${p.category}</strong>
                    ${p.mandatory ? '<span class="notif-badge badge-published">MANDATORY</span>' : ''}
                </div>
                <div class="notif-pref-controls">
                    <label>
                        <input type="checkbox" ${p.channelInApp ? 'checked' : ''} ${p.mandatory ? 'disabled' : ''} 
                               onchange="togglePref('${p.category}', 'channelInApp', this.checked)">
                        In-App
                    </label>
                    <label>
                        <input type="checkbox" ${p.channelEmail ? 'checked' : ''} ${p.mandatory ? 'disabled' : ''} 
                               onchange="togglePref('${p.category}', 'channelEmail', this.checked)">
                        Email
                    </label>
                    <label>
                        <input type="checkbox" ${p.quietHoursEnabled ? 'checked' : ''} 
                               onchange="togglePref('${p.category}', 'quietHoursEnabled', this.checked)">
                        Quiet Hours
                    </label>
                </div>
            </div>
        `).join('');

        policyContainer.innerHTML = policies.map(pol => `
            <div class="notif-policy-card">
                <div class="notif-policy-header">
                    <strong>${pol.category}</strong>
                    <span class="notif-badge ${pol.isMandatory ? 'badge-published' : 'badge-suppressed'}">
                        ${pol.isMandatory ? 'MANDATORY' : 'CONFIGURABLE'}
                    </span>
                </div>
                <p class="notif-subtext">${escapeHtml(pol.description || 'No description.')}</p>
                <div style="font-size:12px; color:var(--text-secondary)">Allowed: ${pol.allowedChannels.join(', ')}</div>
            </div>
        `).join('');
    } catch (e) {
        console.error('Error loading preferences/policies:', e);
    }
}

async function togglePref(category, key, value) {
    try {
        const update = { category };
        update[key] = value;
        await window.NotificationApi.updatePreference(update);
        loadPreferencesAndPolicies();
    } catch (e) {
        alert('Failed to update preference: ' + e.message);
        loadPreferencesAndPolicies();
    }
}

async function loadDeliveries() {
    const tbody = document.getElementById('deliveryTableBody');
    try {
        const page = await window.NotificationApi.getDeliveries(0, 25);
        const deliveries = page.content || [];
        if (deliveries.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7">No deliveries recorded yet.</td></tr>';
            return;
        }

        tbody.innerHTML = deliveries.map(d => `
            <tr>
                <td><code>${escapeHtml(d.deliveryId)}</code></td>
                <td><code>${escapeHtml(d.notificationRecordId)}</code></td>
                <td>${escapeHtml(d.channel)}</td>
                <td>${escapeHtml(d.destination)}</td>
                <td><span class="notif-badge badge-${d.status.toLowerCase()}">${d.status}</span></td>
                <td>${d.failureCategory !== 'NONE' ? `<span class="notif-text-danger">${escapeHtml(d.failureCategory)}</span>` : 'NONE'}</td>
                <td>${escapeHtml(d.failureSummary || (d.deliveredAt ? 'Delivered: ' + new Date(d.deliveredAt).toLocaleTimeString() : 'Pending'))}</td>
            </tr>
        `).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="7" class="notif-text-danger">Failed to load deliveries: ${e.message}</td></tr>`;
    }
}

async function loadInbox() {
    const unreadOnly = document.getElementById('chkUnreadOnly')?.checked || false;
    const container = document.getElementById('inboxListContainer');
    const badge = document.getElementById('inboxBadge');

    try {
        const [page, countObj] = await Promise.all([
            window.NotificationApi.getInbox(unreadOnly, 0, 20),
            window.NotificationApi.getUnreadCount()
        ]);

        if (badge) badge.textContent = countObj.unreadCount ?? 0;

        const records = page.content || [];
        if (records.length === 0) {
            container.innerHTML = '<div class="notif-subtext">No notifications in inbox.</div>';
            return;
        }

        container.innerHTML = records.map(r => `
            <div class="notif-inbox-item ${!r.isRead ? 'unread' : ''}">
                <div class="notif-inbox-content">
                    <h4>${escapeHtml(r.title)}</h4>
                    <p>${escapeHtml(r.content)}</p>
                    <div style="font-size:11px; color:var(--text-secondary); margin-top:4px;">
                        Category: ${r.category} &bull; ${new Date(r.createdAt).toLocaleString()}
                    </div>
                </div>
                ${!r.isRead ? `<button class="notif-btn notif-btn-sm" onclick="markRead('${r.recordId}')">Mark as Read</button>` : '<span style="font-size:12px; color:var(--text-secondary)">Read</span>'}
            </div>
        `).join('');
    } catch (e) {
        container.innerHTML = `<div class="notif-text-danger">Failed to load inbox: ${e.message}</div>`;
    }
}

async function markRead(recordId) {
    try {
        await window.NotificationApi.markAsRead(recordId);
        loadInbox();
        loadDashboardMetrics();
    } catch (e) {
        alert('Failed to mark as read: ' + e.message);
    }
}

async function publishTemplate(templateId) {
    if (!confirm('Publish template to an immutable new version?')) return;
    try {
        await window.NotificationApi.publishTemplate(templateId, { changeSummary: 'Published via UI' });
        loadTemplates();
    } catch (e) {
        alert('Failed to publish template: ' + e.message);
    }
}

async function previewExistingTemplate(templateId) {
    const modal = document.getElementById('modalPreview');
    try {
        const tmpl = await window.NotificationApi.getTemplateById(templateId);
        document.getElementById('previewSubjectTmpl').value = tmpl.subjectTemplate;
        document.getElementById('previewTitleTmpl').value = tmpl.titleTemplate;
        document.getElementById('previewBodyTmpl').value = tmpl.bodyTemplate;
        modal.classList.add('active');
        handleExecutePreview();
    } catch (e) {
        alert('Failed to load template details: ' + e.message);
    }
}

async function handleExecutePreview() {
    const subject = document.getElementById('previewSubjectTmpl').value;
    const title = document.getElementById('previewTitleTmpl').value;
    const body = document.getElementById('previewBodyTmpl').value;
    let vars = {};
    try {
        vars = JSON.parse(document.getElementById('previewVarsJson').value || '{}');
    } catch (e) {
        alert('Invalid JSON in variables input');
        return;
    }

    try {
        const res = await window.NotificationApi.previewTemplate({
            subjectTemplate: subject,
            titleTemplate: title,
            bodyTemplate: body,
            sampleVariables: vars
        });

        const box = document.getElementById('previewOutputBox');
        box.style.display = 'block';
        document.getElementById('outRenderedSubject').textContent = res.renderedSubject;
        document.getElementById('outRenderedTitle').textContent = res.renderedTitle;
        document.getElementById('outRenderedBody').textContent = res.renderedBody;
        document.getElementById('previewWarnings').textContent = res.warnings && res.warnings.length > 0
            ? 'Warnings: ' + res.warnings.join('; ')
            : '';
    } catch (e) {
        alert('Preview failed: ' + e.message);
    }
}

async function handleDispatchSubmit(e) {
    e.preventDefault();
    const recipientId = parseInt(document.getElementById('dispRecipientId').value, 10);
    const recipientEmail = document.getElementById('dispRecipientEmail').value;
    const category = document.getElementById('dispCategory').value;
    const templateKey = document.getElementById('dispTemplateKey').value;
    const title = document.getElementById('dispTitle').value;
    const content = document.getElementById('dispContent').value;
    let templateVariables = {};
    try {
        templateVariables = JSON.parse(document.getElementById('dispVars').value || '{}');
    } catch (err) {}

    try {
        await window.NotificationApi.dispatchNotification({
            recipientId,
            recipientEmail,
            category,
            templateKey: templateKey || null,
            title,
            content,
            templateVariables
        });
        document.getElementById('modalDispatch').classList.remove('active');
        loadAllData();
        alert('Notification dispatched successfully!');
    } catch (err) {
        alert('Dispatch failed: ' + err.message);
    }
}

async function handleCreateTemplateSubmit(e) {
    e.preventDefault();
    const templateKey = document.getElementById('tmplKey').value.trim();
    const name = document.getElementById('tmplName').value.trim();
    const category = document.getElementById('tmplCategory').value;
    const channel = document.getElementById('tmplChannel').value;
    const subjectTemplate = document.getElementById('tmplSubject').value;
    const titleTemplate = document.getElementById('tmplTitle').value;
    const bodyTemplate = document.getElementById('tmplBody').value;
    const varsStr = document.getElementById('tmplVariables').value;
    const variableSchema = varsStr ? varsStr.split(',').map(s => s.trim()).filter(Boolean) : [];

    try {
        await window.NotificationApi.createTemplate({
            templateKey,
            name,
            category,
            channel,
            subjectTemplate,
            titleTemplate,
            bodyTemplate,
            variableSchema
        });
        document.getElementById('modalCreateTemplate').classList.remove('active');
        loadTemplates();
        alert('Template draft created successfully!');
    } catch (err) {
        alert('Failed to create template: ' + err.message);
    }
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

window.publishTemplate = publishTemplate;
window.previewExistingTemplate = previewExistingTemplate;
window.togglePref = togglePref;
window.markRead = markRead;

