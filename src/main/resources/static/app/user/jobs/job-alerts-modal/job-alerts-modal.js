import { jobsApi } from '../jobs.api.js';

export function initJobAlertsModal() {
    let isExpanded = true;
    let loadedAlerts = [];

    window.openJobAlertsModal = async function(event) {
        if (event) {
            event.preventDefault();
            event.stopPropagation();
        }

        // Close Preferences Modal if open
        if (typeof window.closePreferencesModal === 'function') {
            window.closePreferencesModal();
        }

        const overlay = document.getElementById('ja-modal-overlay');
        if (overlay) {
            overlay.classList.add('active');
            document.body.style.overflow = 'hidden';
        }

        await loadJobAlertsFromBackend();
    };

    async function loadJobAlertsFromBackend() {
        const listContainer = document.getElementById('ja-alert-list');
        if (!listContainer) return;

        try {
            const res = await jobsApi.getJobAlerts();
            if (res && res.data) {
                loadedAlerts = res.data;
                renderAlertsList(loadedAlerts);
            }
        } catch (err) {
            console.warn('[JobAlerts] Error fetching job alerts from backend:', err);
        }
    }

    function renderAlertsList(alerts) {
        const listContainer = document.getElementById('ja-alert-list');
        if (!listContainer) return;

        if (!alerts || alerts.length === 0) {
            listContainer.innerHTML = `
                <div style="padding: 32px; text-align: center; color: #64748B;">
                    <p style="margin: 0; font-size: 14px;">No active job alerts configured.</p>
                </div>
            `;
            return;
        }

        listContainer.innerHTML = alerts.map((alert, idx) => {
            const isExtra = idx >= 3;
            const displayStyle = isExtra && !isExpanded ? 'style="display: none;"' : '';
            const extraClass = isExtra ? 'ja-extra-alert' : '';
            const frequencyText = alert.frequency ? alert.frequency[0].toUpperCase() + alert.frequency.slice(1) : 'Daily';
            const notifText = alert.notificationType === 'email' ? 'via email' : (alert.notificationType === 'notification' ? 'via notification' : 'via email and notification');

            return `
                <div class="ja-alert-item ${extraClass}" ${displayStyle} id="ja-alert-item-${alert.id}">
                    <div class="ja-alert-left">
                        <div class="ja-briefcase-icon-box">
                            <svg width="22" height="22" viewBox="0 0 24 24" fill="#FFFFFF"><path d="M20 6h-4V4c0-1.11-.89-2-2-2h-4c-1.11 0-2 .89-2 2v2H4c-1.11 0-1.99.89-1.99 2L2 19c0 1.11.89 2 2 2h16c1.11 0 2-.89 2-2V8c0-1.11-.89-2-2-2zm-6 0h-4V4h4v2z"/></svg>
                        </div>
                        <div class="ja-alert-details">
                            <h3 class="ja-alert-title">${alert.title}</h3>
                            <div class="ja-alert-location">${alert.location}</div>
                            <div class="ja-alert-meta">Frequency: ${frequencyText} ${notifText}</div>
                        </div>
                    </div>
                    <button class="ja-edit-btn" onclick="window.openEditJobAlertModal('${alert.id}', '${alert.title.replace(/'/g, "\\'")}', '${alert.location.replace(/'/g, "\\'")}', '${alert.frequency}', '${alert.notificationType}')" title="Edit job alert">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 20h9"/><path d="M16.5 3.5a2.121 2.121 0 0 1 3 3L7 19l-4 1 1-4L16.5 3.5z"/></svg>
                    </button>
                </div>
            `;
        }).join('');
    }

    window.closeJobAlertsModal = function(event) {
        if (event) {
            event.preventDefault();
            event.stopPropagation();
        }

        const overlay = document.getElementById('ja-modal-overlay');
        if (overlay) {
            overlay.classList.remove('active');
            document.body.style.overflow = '';
        }
    };

    window.toggleJobAlertsList = function() {
        const extraItems = document.querySelectorAll('.ja-extra-alert');
        const txtToggle = document.getElementById('txt-ja-toggle');
        const svgToggle = document.getElementById('svg-ja-toggle');

        isExpanded = !isExpanded;

        extraItems.forEach(item => {
            item.style.display = isExpanded ? 'flex' : 'none';
        });

        if (txtToggle) {
            txtToggle.textContent = isExpanded ? 'Show less' : 'Show more';
        }

        if (svgToggle) {
            svgToggle.style.transform = isExpanded ? 'rotate(0deg)' : 'rotate(180deg)';
        }
    };
}
