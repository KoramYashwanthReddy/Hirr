import { settingsApi } from '../../settings.api.js';

let activeConsents = [];

export function initDataPermissionsForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-data-permissions');
    const saveBtn = document.getElementById('btn-save-consents');
    const viewHistoryBtn = document.getElementById('btn-view-consent-history');
    const container = document.getElementById('consent-options-container');
    const historyPanel = document.getElementById('consent-history-panel');
    const historyList = document.getElementById('consent-history-list');
    const feedbackMsg = document.getElementById('consent-feedback-msg');

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    async function loadConsents() {
        if (!container) return;
        try {
            const res = await settingsApi.getConsents();
            const list = res?.data || res || [];
            activeConsents = list;
            renderConsents(list);
        } catch (err) {
            console.error('Failed to load consents:', err);
            container.innerHTML = '<div style="color:#EF4444; padding:12px;">Failed to load consent preferences. Please refresh.</div>';
        }
    }

    function renderConsents(list) {
        if (!container) return;
        const optional = list.filter(c => !c.mandatory);
        if (optional.length === 0) {
            container.innerHTML = '<div style="color:#64748B;">No optional consents configured.</div>';
            return;
        }

        container.innerHTML = optional.map(c => `
            <div style="border:1px solid #E2E8F0; border-radius:8px; padding:14px; display:flex; justify-content:space-between; align-items:flex-start; gap:16px;">
                <div style="flex:1;">
                    <div style="font-weight:600; font-size:0.9rem; color:#1E293B;">${escapeHtml(c.displayName || c.consentType)}</div>
                    <div style="font-size:0.8rem; color:#64748B; margin-top:2px;">${escapeHtml(c.description || '')}</div>
                    <div style="font-size:0.75rem; color:#94A3B8; margin-top:4px;">Policy Version: ${escapeHtml(c.policyVersion || '2026.1')}</div>
                </div>
                <label style="position:relative; display:inline-block; width:44px; height:24px; cursor:pointer;">
                    <input type="checkbox" id="consent-toggle-${c.consentType}" ${c.status === 'GRANTED' ? 'checked' : ''} style="opacity:0; width:0; height:0;">
                    <span style="position:absolute; cursor:pointer; top:0; left:0; right:0; bottom:0; background-color:${c.status === 'GRANTED' ? '#0A66C2' : '#CBD5E1'}; transition:.3s; border-radius:24px;"></span>
                </label>
            </div>
        `).join('');

        // Wire toggle styling
        optional.forEach(c => {
            const cb = document.getElementById(`consent-toggle-${c.consentType}`);
            if (cb) {
                cb.addEventListener('change', () => {
                    const span = cb.nextElementSibling;
                    if (span) {
                        span.style.backgroundColor = cb.checked ? '#0A66C2' : '#CBD5E1';
                    }
                });
            }
        });
    }

    if (saveBtn) {
        saveBtn.addEventListener('click', async () => {
            const optional = activeConsents.filter(c => !c.mandatory);
            const preferences = optional.map(c => {
                const cb = document.getElementById(`consent-toggle-${c.consentType}`);
                return {
                    consentType: c.consentType,
                    granted: cb ? cb.checked : (c.status === 'GRANTED'),
                    policyVersion: c.policyVersion || '2026.1'
                };
            });

            saveBtn.disabled = true;
            saveBtn.textContent = 'Saving...';

            try {
                const res = await settingsApi.updateConsents(preferences);
                showFeedback('Consent preferences saved successfully!', '#10B981', '#ECFDF5');
                const list = res?.data || res || [];
                activeConsents = list;
                renderConsents(list);
            } catch (err) {
                console.error('Failed to update consents:', err);
                showFeedback(err?.message || 'Error updating consent preferences', '#EF4444', '#FEF2F2');
            } finally {
                saveBtn.disabled = false;
                saveBtn.textContent = 'Save Preferences';
            }
        });
    }

    if (viewHistoryBtn) {
        viewHistoryBtn.addEventListener('click', async () => {
            if (historyPanel.style.display === 'block') {
                historyPanel.style.display = 'none';
                viewHistoryBtn.textContent = 'View Audit History';
                return;
            }

            viewHistoryBtn.disabled = true;
            viewHistoryBtn.textContent = 'Loading...';
            try {
                const res = await settingsApi.getConsentHistory();
                const history = res?.data || res || [];
                renderHistory(history);
                historyPanel.style.display = 'block';
                viewHistoryBtn.textContent = 'Hide Audit History';
            } catch (err) {
                console.error('Failed to load history:', err);
                showFeedback('Failed to load audit history', '#EF4444', '#FEF2F2');
            } finally {
                viewHistoryBtn.disabled = false;
            }
        });
    }

    function renderHistory(history) {
        if (!historyList) return;
        if (history.length === 0) {
            historyList.innerHTML = '<div style="padding:8px 0; color:#94A3B8;">No prior consent actions recorded.</div>';
            return;
        }

        historyList.innerHTML = history.map(h => `
            <div style="padding:6px 0; border-bottom:1px solid #F1F5F9; display:flex; justify-content:space-between;">
                <div>
                    <span style="font-weight:600;">${escapeHtml(h.consentType)}</span>: 
                    <span style="color:${h.action === 'GRANTED' ? '#10B981' : '#EF4444'}; font-weight:600;">${escapeHtml(h.action)}</span>
                    <span style="color:#94A3B8; font-size:0.75rem;">(v${escapeHtml(h.policyVersion || '1.0')})</span>
                </div>
                <div style="color:#94A3B8; font-size:0.75rem;">${new Date(h.createdAt).toLocaleDateString()} ${new Date(h.createdAt).toLocaleTimeString()}</div>
            </div>
        `).join('');
    }

    function showFeedback(msg, textColor, bgColor) {
        if (!feedbackMsg) return;
        feedbackMsg.textContent = msg;
        feedbackMsg.style.color = textColor;
        feedbackMsg.style.backgroundColor = bgColor;
        feedbackMsg.style.display = 'block';
        setTimeout(() => {
            feedbackMsg.style.display = 'none';
        }, 5000);
    }

    function escapeHtml(text) {
        if (!text) return '';
        const div = document.createElement('div');
        div.textContent = text;
        return div.innerHTML;
    }

    // Auto load on init
    loadConsents();
}
