/**
 * Reusable Support Dashboard Widget System (SRUI-26)
 * Pure Vanilla ES6 Module providing unified rendering, async state handling,
 * metric cards, distribution charts, activity streams, and alert banners.
 */

export const WidgetState = {
    LOADING: 'LOADING',
    SUCCESS: 'SUCCESS',
    EMPTY: 'EMPTY',
    ERROR: 'ERROR',
    UNAVAILABLE: 'UNAVAILABLE'
};

/**
 * Escapes unsafe HTML characters to prevent XSS.
 */
export function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

/**
 * Renders or updates a Standard Metric Card widget.
 * 
 * @param {HTMLElement|string} container - Target container element or ID.
 * @param {Object} options - Metric card parameters.
 * @param {string} options.title - Label / metric title.
 * @param {number|string} options.value - Computed value (differentiates null vs 0).
 * @param {string} [options.subtitle] - Supporting description or trend note.
 * @param {string} [options.color] - Brand/accent hex or CSS color.
 * @param {string} [options.state] - WidgetState: LOADING | SUCCESS | EMPTY | ERROR | UNAVAILABLE.
 * @param {string} [options.errorMessage] - Message if state is ERROR.
 * @param {string} [options.icon] - Optional text symbol or icon label.
 * @param {string} [options.drillDownHref] - Optional URL for interactive drilldown.
 */
export function renderMetricCard(container, options = {}) {
    const el = typeof container === 'string' ? document.getElementById(container) : container;
    if (!el) return;

    const {
        title = 'Metric',
        value = null,
        subtitle = '',
        color = '#38bdf8',
        state = WidgetState.SUCCESS,
        errorMessage = 'Failed to load metric',
        icon = '',
        drillDownHref = null
    } = options;

    el.classList.add('ticket-kpi-card', 'support-widget-card');
    el.setAttribute('role', 'region');
    el.setAttribute('aria-label', title);

    if (state === WidgetState.LOADING) {
        el.innerHTML = `
            <div class="ticket-kpi-label">${escapeHtml(title)}</div>
            <div class="ticket-kpi-value" style="color: #64748b; font-size: 20px;">
                <span class="support-widget-spinner" aria-hidden="true"></span> Loading...
            </div>
            <div class="ticket-kpi-subtitle" style="color: #64748b;">Retrieving operational data...</div>
        `;
        return;
    }

    if (state === WidgetState.ERROR) {
        el.innerHTML = `
            <div class="ticket-kpi-label" style="color: #f87171;">${escapeHtml(title)}</div>
            <div class="ticket-kpi-value" style="color: #ef4444; font-size: 18px;" title="${escapeHtml(errorMessage)}">Unavailable</div>
            <div class="ticket-kpi-subtitle" style="color: #fca5a5;">${escapeHtml(errorMessage)}</div>
        `;
        return;
    }

    if (state === WidgetState.UNAVAILABLE || (value === null && state !== WidgetState.SUCCESS)) {
        el.innerHTML = `
            <div class="ticket-kpi-label">${escapeHtml(title)}</div>
            <div class="ticket-kpi-value" style="color: #94a3b8; font-size: 20px;">N/A</div>
            <div class="ticket-kpi-subtitle">${escapeHtml(subtitle || 'Metric not active in this scope')}</div>
        `;
        return;
    }

    // Display formatted valid value (even if 0)
    const displayVal = value !== null && value !== undefined ? escapeHtml(String(value)) : '0';
    const clickWrapperOpen = drillDownHref ? `<a href="${escapeHtml(drillDownHref)}" style="text-decoration:none;color:inherit;" class="support-widget-drilldown">` : '';
    const clickWrapperClose = drillDownHref ? `</a>` : '';

    el.innerHTML = `
        ${clickWrapperOpen}
        <div style="display:flex; justify-content:space-between; align-items:flex-start;">
            <div class="ticket-kpi-label">${escapeHtml(title)}</div>
            ${icon ? `<span style="font-size:14px; color:${escapeHtml(color)}; opacity:0.8;">${escapeHtml(icon)}</span>` : ''}
        </div>
        <div class="ticket-kpi-value" style="color: ${escapeHtml(color)};">${displayVal}</div>
        <div class="ticket-kpi-subtitle">${escapeHtml(subtitle)}</div>
        ${clickWrapperClose}
    `;
}

/**
 * Renders a Status or Priority Distribution breakdown widget with visual CSS progress bars.
 * 
 * @param {HTMLElement|string} container - Target container element or ID.
 * @param {Object} options - Distribution breakdown parameters.
 * @param {string} options.title - Widget headline.
 * @param {Array<{label: string, count: number, color: string, filterHref: string}>} options.items - Distribution items.
 * @param {string} [options.state] - WidgetState.
 * @param {string} [options.errorMessage] - Error text.
 */
export function renderDistributionWidget(container, options = {}) {
    const el = typeof container === 'string' ? document.getElementById(container) : container;
    if (!el) return;

    const {
        title = 'Distribution',
        items = [],
        state = WidgetState.SUCCESS,
        errorMessage = 'Failed to load distribution breakdown'
    } = options;

    el.classList.add('support-widget-distribution');
    el.setAttribute('role', 'region');
    el.setAttribute('aria-label', title);

    if (state === WidgetState.LOADING) {
        el.innerHTML = `
            <h4 style="font-size:13px; color:#94a3b8; margin:0 0 12px 0; text-transform:uppercase;">${escapeHtml(title)}</h4>
            <div style="text-align:center; padding:20px; color:#64748b; font-size:12px;">Loading distribution metrics...</div>
        `;
        return;
    }

    if (state === WidgetState.ERROR) {
        el.innerHTML = `
            <h4 style="font-size:13px; color:#f87171; margin:0 0 12px 0; text-transform:uppercase;">${escapeHtml(title)}</h4>
            <div style="padding:12px; background:rgba(239,68,68,0.1); border:1px solid #ef4444; border-radius:6px; color:#fca5a5; font-size:12px;">
                ${escapeHtml(errorMessage)}
            </div>
        `;
        return;
    }

    if (!items || items.length === 0) {
        el.innerHTML = `
            <h4 style="font-size:13px; color:#94a3b8; margin:0 0 12px 0; text-transform:uppercase;">${escapeHtml(title)}</h4>
            <div style="text-align:center; padding:20px; color:#64748b; font-size:12px;">No active breakdown items available.</div>
        `;
        return;
    }

    const total = items.reduce((acc, curr) => acc + (Number(curr.count) || 0), 0);

    const renderedBars = items.map(item => {
        const count = Number(item.count) || 0;
        const pct = total > 0 ? Math.round((count / total) * 100) : 0;
        const barColor = item.color || '#38bdf8';
        const linkOpen = item.filterHref ? `<a href="${escapeHtml(item.filterHref)}" style="text-decoration:none; color:inherit; display:block;" class="support-distribution-row">` : '<div class="support-distribution-row">';
        const linkClose = item.filterHref ? `</a>` : '</div>';

        return `
            ${linkOpen}
            <div style="display:flex; justify-content:space-between; font-size:12px; margin-bottom:4px;">
                <span style="color:#e2e8f0; font-weight:500;">${escapeHtml(item.label)}</span>
                <span style="color:#94a3b8;">${count} <small style="color:#64748b;">(${pct}%)</small></span>
            </div>
            <div style="background:#1e293b; height:6px; border-radius:3px; overflow:hidden; margin-bottom:10px;">
                <div style="background:${escapeHtml(barColor)}; width:${pct}%; height:100%; border-radius:3px; transition:width 0.3s ease;"></div>
            </div>
            ${linkClose}
        `;
    }).join('');

    el.innerHTML = `
        <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:12px;">
            <h4 style="font-size:13px; color:#94a3b8; margin:0; text-transform:uppercase;">${escapeHtml(title)}</h4>
            <span style="font-size:11px; color:#64748b; font-weight:600;">Total: ${total}</span>
        </div>
        ${renderedBars}
    `;
}

/**
 * Renders an Operational Alert / SLA Warning widget.
 * 
 * @param {HTMLElement|string} container - Target container element or ID.
 * @param {Object} options - Alert options.
 * @param {string} options.title - Alert title.
 * @param {string} options.message - Alert body text.
 * @param {string} [options.severity] - 'INFO' | 'WARNING' | 'CRITICAL'.
 * @param {string} [options.actionLabel] - Button label.
 * @param {Function|string} [options.actionHandler] - Function or href URL.
 */
export function renderOperationalAlert(container, options = {}) {
    const el = typeof container === 'string' ? document.getElementById(container) : container;
    if (!el) return;

    const {
        title = 'Operational Notice',
        message = '',
        severity = 'INFO',
        actionLabel = '',
        actionHandler = null
    } = options;

    let bg = 'rgba(56, 189, 248, 0.1)';
    let border = '#0284c7';
    let text = '#38bdf8';

    if (severity === 'WARNING') {
        bg = 'rgba(245, 158, 11, 0.1)';
        border = '#d97706';
        text = '#fbbf24';
    } else if (severity === 'CRITICAL') {
        bg = 'rgba(239, 68, 68, 0.1)';
        border = '#dc2626';
        text = '#f87171';
    }

    let actionBtnHtml = '';
    if (actionLabel) {
        if (typeof actionHandler === 'string') {
            actionBtnHtml = `<a href="${escapeHtml(actionHandler)}" class="ticket-btn" style="background:${border}; color:#fff; text-decoration:none; padding:4px 10px; font-size:11px; margin-top:6px; display:inline-block;">${escapeHtml(actionLabel)}</a>`;
        } else {
            actionBtnHtml = `<button type="button" class="ticket-btn" id="btn-alert-action-${Date.now()}" style="background:${border}; color:#fff; padding:4px 10px; font-size:11px; margin-top:6px;">${escapeHtml(actionLabel)}</button>`;
        }
    }

    el.innerHTML = `
        <div style="background:${bg}; border-left:4px solid ${border}; padding:10px 14px; border-radius:4px; margin-bottom:16px;">
            <div style="display:flex; justify-content:space-between; align-items:center;">
                <strong style="color:${text}; font-size:12px; text-transform:uppercase;">${escapeHtml(title)}</strong>
                <span class="ticket-badge-pill" style="background:${bg}; color:${text}; font-size:10px;">${escapeHtml(severity)}</span>
            </div>
            <div style="font-size:12px; color:#cbd5e1; margin-top:4px; line-height:1.4;">${escapeHtml(message)}</div>
            ${actionBtnHtml}
        </div>
    `;

    if (actionLabel && typeof actionHandler === 'function') {
        const btn = el.querySelector('button');
        if (btn) btn.addEventListener('click', actionHandler);
    }
}

/**
 * Formats ISO timestamps into user-friendly localized strings.
 */
export function formatTimestamp(isoStr) {
    if (!isoStr) return '-';
    try {
        const d = new Date(isoStr);
        return isNaN(d.getTime()) ? String(isoStr) : d.toLocaleString('en-US', {
            month: 'short',
            day: 'numeric',
            hour: '2-digit',
            minute: '2-digit'
        });
    } catch (_) {
        return String(isoStr);
    }
}

