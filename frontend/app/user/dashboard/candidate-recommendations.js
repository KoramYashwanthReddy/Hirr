/**
 * Module 31 — Candidate Recommendations, Next-Best-Action & Career Insights Component
 * Plain Vanilla JavaScript, HTML5, CSS3 (No SPA framework, WCAG 2.1 AA compliant).
 */

const CandidateRecommendations = (function () {
    'use strict';

    const BASE_URL = '/api/v1/recommendations/candidate';

    function getAuthHeaders() {
        const token = localStorage.getItem('token') || sessionStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    async function fetchNextActions() {
        try {
            const res = await fetch(`${BASE_URL}/next-actions`, { headers: getAuthHeaders() });
            if (!res.ok) throw new Error(`HTTP ${res.status}`);
            const data = await res.json();
            return data.data || [];
        } catch (err) {
            console.warn('[Module 31] Failed to fetch next actions:', err);
            return [];
        }
    }

    async function fetchCareerInsights() {
        try {
            const res = await fetch(`${BASE_URL}/insights`, { headers: getAuthHeaders() });
            if (!res.ok) throw new Error(`HTTP ${res.status}`);
            const data = await res.json();
            return data.data || [];
        } catch (err) {
            console.warn('[Module 31] Failed to fetch career insights:', err);
            return [];
        }
    }

    async function fetchApplicationNextSteps() {
        try {
            const res = await fetch(`${BASE_URL}/applications/next-steps`, { headers: getAuthHeaders() });
            if (!res.ok) throw new Error(`HTTP ${res.status}`);
            const data = await res.json();
            return data.data || [];
        } catch (err) {
            console.warn('[Module 31] Failed to fetch application next steps:', err);
            return [];
        }
    }

    async function evaluateRelevanceScore(jobId, overrideData = null) {
        try {
            const payload = overrideData ? { jobId, ...overrideData } : { jobId };
            const res = await fetch(`${BASE_URL}/match/evaluate`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            if (!res.ok) throw new Error(`HTTP ${res.status}`);
            const data = await res.json();
            return data.data;
        } catch (err) {
            console.warn('[Module 31] Failed to evaluate relevance score:', err);
            return null;
        }
    }

    function renderPriorityBadge(priority) {
        const p = (priority || 'LOW').toUpperCase();
        let bg = '#64748b';
        let text = '#ffffff';

        if (p === 'URGENT') {
            bg = '#ef4444';
        } else if (p === 'HIGH') {
            bg = '#f59e0b';
            text = '#000000';
        } else if (p === 'MEDIUM') {
            bg = '#3b82f6';
        }

        return `<span style="display:inline-block; padding: 2px 8px; border-radius: 9999px; font-size: 11px; font-weight: 600; background: ${bg}; color: ${text}; text-transform: uppercase;">${p}</span>`;
    }

    function renderRecommendationsWidget(containerId = 'candidate-recommendations-container') {
        const container = document.getElementById(containerId);
        if (!container) return;

        container.innerHTML = `
            <div class="card" style="margin-bottom: 24px; border: 1px solid #e2e8f0; border-radius: 8px; background: #ffffff; padding: 20px;">
                <div style="display: flex; justify-content: space-between; align-items: center; border-bottom: 1px solid #e2e8f0; padding-bottom: 12px; margin-bottom: 16px;">
                    <div>
                        <h3 style="margin: 0; font-size: 18px; font-weight: 600; color: #1e293b;">Next-Best Actions & Career Insights</h3>
                        <p style="margin: 4px 0 0 0; font-size: 13px; color: #64748b;">Deterministic, explainable guidance to advance your job search</p>
                    </div>
                    <button id="btn-refresh-recommendations" class="btn btn-sm btn-outline-secondary" style="font-size: 12px; padding: 4px 10px; cursor: pointer;">
                        Refresh
                    </button>
                </div>

                <div id="rec-actions-section" style="margin-bottom: 20px;">
                    <h4 style="font-size: 14px; text-transform: uppercase; letter-spacing: 0.05em; color: #475569; margin-bottom: 10px;">Prioritized Next Actions</h4>
                    <div id="rec-actions-list" style="display: flex; flex-direction: column; gap: 8px;">
                        <p style="font-size: 13px; color: #94a3b8;">Loading recommended actions...</p>
                    </div>
                </div>

                <div id="rec-insights-section" style="margin-bottom: 20px;">
                    <h4 style="font-size: 14px; text-transform: uppercase; letter-spacing: 0.05em; color: #475569; margin-bottom: 10px;">Career & Profile Insights</h4>
                    <div id="rec-insights-list" style="display: grid; grid-template-columns: repeat(auto-fit, minmax(280px, 1fr)); gap: 12px;">
                        <p style="font-size: 13px; color: #94a3b8;">Loading profile insights...</p>
                    </div>
                </div>

                <div id="rec-steps-section">
                    <h4 style="font-size: 14px; text-transform: uppercase; letter-spacing: 0.05em; color: #475569; margin-bottom: 10px;">Active Application Next Steps</h4>
                    <div id="rec-steps-list" style="display: flex; flex-direction: column; gap: 8px;">
                        <p style="font-size: 13px; color: #94a3b8;">Loading application steps...</p>
                    </div>
                </div>
            </div>
        `;

        document.getElementById('btn-refresh-recommendations')?.addEventListener('click', loadAllData);
        loadAllData();
    }

    async function loadAllData() {
        const [actions, insights, steps] = await Promise.all([
            fetchNextActions(),
            fetchCareerInsights(),
            fetchApplicationNextSteps()
        ]);

        renderActions(actions);
        renderInsights(insights);
        renderSteps(steps);
    }

    function renderActions(actions) {
        const el = document.getElementById('rec-actions-list');
        if (!el) return;

        if (!actions || actions.length === 0) {
            el.innerHTML = '<p style="font-size: 13px; color: #64748b; margin: 4px 0;">All caught up! No urgent pending actions required.</p>';
            return;
        }

        el.innerHTML = actions.map(act => `
            <div style="display: flex; align-items: center; justify-content: space-between; padding: 12px; background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 6px;">
                <div style="flex: 1; padding-right: 12px;">
                    <div style="display: flex; align-items: center; gap: 8px; margin-bottom: 4px;">
                        ${renderPriorityBadge(act.priority)}
                        <strong style="font-size: 14px; color: #1e293b;">${escapeHtml(act.title)}</strong>
                    </div>
                    <p style="margin: 0; font-size: 13px; color: #475569;">${escapeHtml(act.description)}</p>
                    ${act.reason ? `<span style="display: block; margin-top: 4px; font-size: 11px; color: #64748b; font-style: italic;">Reason: ${escapeHtml(act.reason)}</span>` : ''}
                </div>
                <div>
                    <a href="${act.actionUrl || '#'}" class="btn btn-sm btn-primary" style="font-size: 12px; padding: 6px 12px; text-decoration: none; border-radius: 4px; background: #2563eb; color: #ffffff; display: inline-block;">
                        Take Action
                    </a>
                </div>
            </div>
        `).join('');
    }

    function renderInsights(insights) {
        const el = document.getElementById('rec-insights-list');
        if (!el) return;

        if (!insights || insights.length === 0) {
            el.innerHTML = '<p style="font-size: 13px; color: #64748b; margin: 4px 0;">Your profile is completely up-to-date and optimized.</p>';
            return;
        }

        el.innerHTML = insights.map(ins => `
            <div style="padding: 12px; background: #f1f5f9; border-left: 4px solid #3b82f6; border-radius: 4px;">
                <strong style="display: block; font-size: 13px; color: #1e293b; margin-bottom: 4px;">${escapeHtml(ins.title)}</strong>
                <p style="margin: 0 0 8px 0; font-size: 12px; color: #475569;">${escapeHtml(ins.explanation)}</p>
                ${ins.suggestedAction ? `<a href="${ins.actionUrl || '#'}" style="font-size: 12px; font-weight: 500; color: #2563eb; text-decoration: underline;">${escapeHtml(ins.suggestedAction)} &rarr;</a>` : ''}
            </div>
        `).join('');
    }

    function renderSteps(steps) {
        const el = document.getElementById('rec-steps-list');
        if (!el) return;

        if (!steps || steps.length === 0) {
            el.innerHTML = '<p style="font-size: 13px; color: #64748b; margin: 4px 0;">No active job applications found. Explore opportunities to apply!</p>';
            return;
        }

        el.innerHTML = steps.map(step => `
            <div style="display: flex; align-items: center; justify-content: space-between; padding: 10px 14px; background: #ffffff; border: 1px solid #e2e8f0; border-radius: 6px;">
                <div>
                    <div style="display: flex; align-items: center; gap: 8px;">
                        <span style="font-size: 13px; font-weight: 600; color: #0f172a;">${escapeHtml(step.jobTitle)}</span>
                        <span style="font-size: 12px; color: #64748b;">at ${escapeHtml(step.companyName)}</span>
                        <span style="padding: 2px 6px; font-size: 11px; background: #e0f2fe; color: #0369a1; border-radius: 4px;">${escapeHtml(step.applicationStatus)}</span>
                    </div>
                    <p style="margin: 4px 0 0 0; font-size: 12px; color: #334155;">${escapeHtml(step.suggestedAction)}</p>
                </div>
                <div>
                    <a href="${step.actionUrl || '#'}" style="font-size: 12px; color: #2563eb; text-decoration: none; font-weight: 500;">
                        View Status &rarr;
                    </a>
                </div>
            </div>
        `).join('');
    }

    function escapeHtml(str) {
        if (!str) return '';
        const div = document.createElement('div');
        div.textContent = str;
        return div.innerHTML;
    }

    return {
        init: renderRecommendationsWidget,
        evaluateRelevanceScore,
        fetchNextActions,
        fetchCareerInsights,
        fetchApplicationNextSteps
    };
})();

// Attach to window object for module consumption
if (typeof window !== 'undefined') {
    window.CandidateRecommendations = CandidateRecommendations;
}
export default CandidateRecommendations;

