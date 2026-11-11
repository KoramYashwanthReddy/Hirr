/**
 * Referral API Architecture & Standardized Error Handling UI Controller (Module 04)
 */

import { referralApiDocs } from './api.api.js';
import { ReferralClientError } from './referral-client.js';

let endpointsData = [];
let errorsData = [];

document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initFilterListeners();
    initSandboxListeners();
    initValidatorListeners();
    initDrawer();
    loadApiArchitectureData();

    const refreshBtn = document.getElementById('ref-btn-refresh');
    if (refreshBtn) {
        refreshBtn.addEventListener('click', loadApiArchitectureData);
    }
});

function initTabs() {
    const tabBtns = document.querySelectorAll('.ref-tab-btn');
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            const tabId = btn.getAttribute('data-tab');

            tabBtns.forEach(b => {
                b.classList.remove('active');
                b.setAttribute('aria-selected', 'false');
            });
            btn.classList.add('active');
            btn.setAttribute('aria-selected', 'true');

            document.querySelectorAll('.ref-tab-content').forEach(content => {
                content.style.display = 'none';
            });

            const activeContent = document.getElementById(`tab-content-${tabId}`);
            if (activeContent) {
                activeContent.style.display = 'block';
            }
        });
    });
}

function initFilterListeners() {
    const epSearch = document.getElementById('endpoint-search-input');
    const epMod = document.getElementById('endpoint-module-filter');
    const epMethod = document.getElementById('endpoint-method-filter');

    if (epSearch) epSearch.addEventListener('input', renderEndpointsTable);
    if (epMod) epMod.addEventListener('change', renderEndpointsTable);
    if (epMethod) epMethod.addEventListener('change', renderEndpointsTable);

    const errSearch = document.getElementById('error-search-input');
    const errCat = document.getElementById('error-category-filter');

    if (errSearch) errSearch.addEventListener('input', renderErrorsTable);
    if (errCat) errCat.addEventListener('change', renderErrorsTable);
}

function initSandboxListeners() {
    const simulateButtons = document.querySelectorAll('.btn-simulate');
    simulateButtons.forEach(btn => {
        btn.addEventListener('click', async () => {
            const errorType = btn.getAttribute('data-error-type');
            const targetField = btn.getAttribute('data-field');
            const customMessageInput = document.getElementById('sandbox-custom-message');
            const customMessage = customMessageInput ? customMessageInput.value : '';

            const summary = document.getElementById('sandbox-response-summary');
            const jsonOutput = document.getElementById('sandbox-json-output');
            const statusPill = document.getElementById('sandbox-status-pill');

            if (summary) summary.textContent = `Dispatching simulation: ${errorType}...`;
            if (jsonOutput) jsonOutput.textContent = 'Processing request via /api/v1/referrals/api/simulate-error...';

            try {
                await referralApiDocs.simulateError({
                    errorType,
                    targetField,
                    customMessage: customMessage || undefined
                });

                if (summary) summary.textContent = 'Server unexpectedly returned 200 OK.';
                if (statusPill) {
                    statusPill.style.display = 'inline-block';
                    statusPill.className = 'ref-badge badge-ready';
                    statusPill.textContent = '200 OK';
                }
                if (jsonOutput) jsonOutput.textContent = '{\n  "status": 200,\n  "message": "Error condition was not thrown."\n}';
            } catch (err) {
                const status = err.status || 500;
                if (statusPill) {
                    statusPill.style.display = 'inline-block';
                    statusPill.className = status >= 500 ? 'ref-badge badge-method-delete' : 'ref-badge badge-method-put';
                    statusPill.textContent = `HTTP ${status}`;
                }

                if (summary) {
                    summary.innerHTML = `<strong>Caught Normalized ErrorResponse</strong> | Code: <code>${escapeHtml(err.code || 'N/A')}</code> | Trace ID: <code>${escapeHtml(err.correlationId || 'N/A')}</code>`;
                }

                if (jsonOutput) {
                    const displayObj = err.rawResponse || {
                        status: err.status,
                        code: err.code,
                        message: err.message,
                        correlationId: err.correlationId,
                        fieldErrors: err.fieldErrors
                    };
                    jsonOutput.textContent = JSON.stringify(displayObj, null, 2);
                }
            }
        });
    });
}

function initValidatorListeners() {
    const form = document.getElementById('ref-payload-form');
    const invalidBtn = document.getElementById('btn-load-invalid-payload');

    if (invalidBtn) {
        invalidBtn.addEventListener('click', () => {
            const emailInput = document.getElementById('input-candidate-email');
            const nameInput = document.getElementById('input-candidate-name');
            const channelSelect = document.getElementById('input-channel');

            if (emailInput) emailInput.value = 'invalid-email-without-domain';
            if (nameInput) nameInput.value = 'A'; // Violates @Size(min=2)
            if (channelSelect) channelSelect.value = 'INVALID_CHANNEL';
        });
    }

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();

            const payload = {
                referrerUserId: document.getElementById('input-referrer-id')?.value || '',
                candidateEmail: document.getElementById('input-candidate-email')?.value || '',
                jobId: document.getElementById('input-job-id')?.value || '',
                candidateName: document.getElementById('input-candidate-name')?.value || '',
                attributionChannel: document.getElementById('input-channel')?.value || 'EMPLOYEE'
            };

            const summary = document.getElementById('validator-response-summary');
            const jsonOutput = document.getElementById('validator-json-output');
            const statusPill = document.getElementById('validator-status-pill');

            if (summary) summary.textContent = 'Submitting payload for validation...';
            if (jsonOutput) jsonOutput.textContent = 'Evaluating constraints...';

            try {
                const result = await referralApiDocs.validatePayload(payload);

                if (statusPill) {
                    statusPill.style.display = 'inline-block';
                    statusPill.className = 'ref-badge badge-ready';
                    statusPill.textContent = 'VALID (200 OK)';
                }

                if (summary) {
                    summary.innerHTML = `<span style="color: #10b981; font-weight: 600;">Validation Passed</span> | All 5 Jakarta Bean constraints satisfied.`;
                }

                if (jsonOutput) {
                    jsonOutput.textContent = JSON.stringify(result, null, 2);
                }
            } catch (err) {
                const status = err.status || 400;
                if (statusPill) {
                    statusPill.style.display = 'inline-block';
                    statusPill.className = 'ref-badge badge-method-delete';
                    statusPill.textContent = `FAILED (${status})`;
                }

                if (summary) {
                    summary.innerHTML = `<span style="color: #ef4444; font-weight: 600;">Validation Failed</span> | Code: <code>${escapeHtml(err.code || 'VALIDATION_ERROR')}</code>`;
                }

                if (jsonOutput) {
                    const displayObj = err.rawResponse || {
                        status: err.status,
                        code: err.code,
                        message: err.message,
                        fieldErrors: err.fieldErrors,
                        correlationId: err.correlationId
                    };
                    jsonOutput.textContent = JSON.stringify(displayObj, null, 2);
                }
            }
        });
    }
}

function initDrawer() {
    const backdrop = document.getElementById('ref-drawer-backdrop');
    const closeBtn = document.getElementById('drawer-close-btn');

    if (backdrop) backdrop.addEventListener('click', closeDrawer);
    if (closeBtn) closeBtn.addEventListener('click', closeDrawer);
}

function openDrawer(endpoint) {
    const drawer = document.getElementById('ref-drawer');
    const backdrop = document.getElementById('ref-drawer-backdrop');
    const content = document.getElementById('drawer-content');
    const title = document.getElementById('drawer-title');

    if (!drawer || !backdrop || !content) return;

    if (title) title.textContent = `${endpoint.method} ${endpoint.path}`;

    content.innerHTML = `
        <div style="margin-bottom: 16px;">
            <div style="display: flex; gap: 8px; margin-bottom: 12px; align-items: center;">
                <span class="ref-badge badge-method-${endpoint.method.toLowerCase()}">${endpoint.method}</span>
                <span class="ref-badge badge-module">${endpoint.moduleCode}</span>
                <span class="ref-code-span">${escapeHtml(endpoint.path)}</span>
            </div>
            <p style="font-size: 14px; color: #334155; line-height: 1.5; margin: 0 0 16px 0;">
                ${escapeHtml(endpoint.description || endpoint.summary)}
            </p>
        </div>

        <div style="background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 8px; padding: 16px; margin-bottom: 16px;">
            <h4 style="margin: 0 0 8px 0; font-size: 13px; text-transform: uppercase; color: #64748b;">Security & Access Roles</h4>
            <div style="display: flex; gap: 6px; flex-wrap: wrap;">
                ${(endpoint.roles || []).map(r => `<span class="ref-badge badge-cat-security">${escapeHtml(r)}</span>`).join('')}
            </div>
        </div>

        <div style="background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 8px; padding: 16px; margin-bottom: 16px;">
            <h4 style="margin: 0 0 8px 0; font-size: 13px; text-transform: uppercase; color: #64748b;">Contract Specifications</h4>
            <div style="font-size: 13px; line-height: 1.6;">
                <div><strong>Request Body:</strong> <code>${escapeHtml(endpoint.requestType || 'None (URL params or body-less)')}</code></div>
                <div><strong>Response Payload:</strong> <code>${escapeHtml(endpoint.responseType || 'ApiResponse<Void>')}</code></div>
                <div><strong>Supported HTTP Statuses:</strong> ${(endpoint.statusCodes || []).map(s => `<span class="ref-code-span">${s}</span>`).join(' ')}</div>
            </div>
        </div>

        <div style="background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 8px; padding: 16px;">
            <h4 style="margin: 0 0 8px 0; font-size: 13px; text-transform: uppercase; color: #64748b;">Sample cURL Command</h4>
            <pre class="ref-code-block" style="font-size: 11px;">curl -X ${endpoint.method} "https://hirrapp.example.com${endpoint.path}" \\
  -H "Authorization: Bearer &lt;TOKEN&gt;" \\
  -H "X-Correlation-ID: ref-${Date.now().toString(36)}" \\
  -H "Accept: application/json"</pre>
        </div>
    `;

    backdrop.style.display = 'block';
    drawer.style.display = 'block';
}

function closeDrawer() {
    const drawer = document.getElementById('ref-drawer');
    const backdrop = document.getElementById('ref-drawer-backdrop');
    if (drawer) drawer.style.display = 'none';
    if (backdrop) backdrop.style.display = 'none';
}

async function loadApiArchitectureData() {
    const alertBanner = document.getElementById('ref-alert-banner');
    if (alertBanner) alertBanner.style.display = 'none';

    try {
        const [overview, endpoints, errors] = await Promise.all([
            referralApiDocs.getOverview().catch(() => null),
            referralApiDocs.getEndpoints().catch(() => []),
            referralApiDocs.getErrors().catch(() => [])
        ]);

        if (overview) {
            updateMetrics(overview);
        }

        endpointsData = endpoints || [];
        errorsData = errors || [];

        renderEndpointsTable();
        renderErrorsTable();
    } catch (err) {
        if (alertBanner) {
            alertBanner.className = 'ref-alert ref-alert-error';
            alertBanner.textContent = `Failed to load referral API metadata: ${err.message || 'Unknown error'}`;
            alertBanner.style.display = 'flex';
        }
    }
}

function updateMetrics(overview) {
    const totalEp = document.getElementById('metric-total-endpoints');
    const totalErr = document.getElementById('metric-total-errors');
    const lastAudit = document.getElementById('ref-last-audit-label');
    const statusBadge = document.getElementById('ref-api-status-badge');
    const epCountTab = document.getElementById('tab-endpoints-count');
    const errCountTab = document.getElementById('tab-errors-count');

    if (totalEp) totalEp.textContent = overview.totalEndpoints || '27';
    if (totalErr) totalErr.textContent = overview.totalErrorCodes || '15';
    if (epCountTab) epCountTab.textContent = overview.totalEndpoints || '27';
    if (errCountTab) errCountTab.textContent = overview.totalErrorCodes || '15';
    if (statusBadge) statusBadge.textContent = overview.architectureStatus || 'OPERATIONAL';

    if (lastAudit && overview.auditTimestamp) {
        lastAudit.textContent = new Date(overview.auditTimestamp).toLocaleString();
    }
}

function renderEndpointsTable() {
    const tbody = document.getElementById('endpoints-table-body');
    if (!tbody) return;

    const searchTerm = (document.getElementById('endpoint-search-input')?.value || '').toLowerCase();
    const moduleFilter = document.getElementById('endpoint-module-filter')?.value || '';
    const methodFilter = document.getElementById('endpoint-method-filter')?.value || '';

    const filtered = endpointsData.filter(ep => {
        if (moduleFilter && ep.moduleCode !== moduleFilter) return false;
        if (methodFilter && ep.method !== methodFilter) return false;
        if (searchTerm) {
            const term = searchTerm;
            return (ep.path && ep.path.toLowerCase().includes(term)) ||
                (ep.summary && ep.summary.toLowerCase().includes(term)) ||
                (ep.description && ep.description.toLowerCase().includes(term));
        }
        return true;
    });

    if (filtered.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: #64748b; padding: 24px;">No matching referral endpoints found.</td></tr>`;
        return;
    }

    tbody.innerHTML = filtered.map((ep, idx) => `
        <tr>
            <td>
                <span class="ref-badge badge-method-${ep.method.toLowerCase()}">${ep.method}</span>
            </td>
            <td>
                <span class="ref-code-span">${escapeHtml(ep.path)}</span>
            </td>
            <td>
                <div style="font-weight: 600; color: #0f172a;">${escapeHtml(ep.summary)}</div>
                <div style="font-size: 12px; color: #64748b; margin-top: 2px;">${escapeHtml(ep.description)}</div>
            </td>
            <td>
                <span class="ref-badge badge-module">${ep.moduleCode}</span>
            </td>
            <td>
                <div style="font-size: 11px; color: #334155;">${(ep.roles || []).join(', ')}</div>
            </td>
            <td>
                <div style="font-size: 11px; color: #64748b;">${(ep.statusCodes || []).join(', ')}</div>
            </td>
            <td style="text-align: right;">
                <button class="ref-btn-secondary btn-inspect-ep" data-index="${idx}" style="padding: 4px 10px; font-size: 12px;">
                    Inspect
                </button>
            </td>
        </tr>
    `).join('');

    tbody.querySelectorAll('.btn-inspect-ep').forEach(btn => {
        btn.addEventListener('click', () => {
            const idx = parseInt(btn.getAttribute('data-index'), 10);
            if (!isNaN(idx) && filtered[idx]) {
                openDrawer(filtered[idx]);
            }
        });
    });
}

function renderErrorsTable() {
    const tbody = document.getElementById('errors-table-body');
    if (!tbody) return;

    const searchTerm = (document.getElementById('error-search-input')?.value || '').toLowerCase();
    const catFilter = document.getElementById('error-category-filter')?.value || '';

    const filtered = errorsData.filter(err => {
        if (catFilter && err.category !== catFilter) return false;
        if (searchTerm) {
            return (err.code && err.code.toLowerCase().includes(searchTerm)) ||
                (err.description && err.description.toLowerCase().includes(searchTerm)) ||
                (err.remediationAdvice && err.remediationAdvice.toLowerCase().includes(searchTerm));
        }
        return true;
    });

    if (filtered.length === 0) {
        tbody.innerHTML = `<tr><td colspan="5" style="text-align: center; color: #64748b; padding: 24px;">No matching error codes found.</td></tr>`;
        return;
    }

    tbody.innerHTML = filtered.map(err => {
        const catClass = `badge-cat-${(err.category || 'system').toLowerCase().replace('_', '-')}`;
        return `
            <tr>
                <td>
                    <span class="ref-code-span" style="font-weight: 600;">${escapeHtml(err.code)}</span>
                </td>
                <td>
                    <span class="ref-badge" style="background: #e2e8f0; color: #334155;">${err.httpStatus} ${escapeHtml(err.statusName || '')}</span>
                </td>
                <td>
                    <span class="ref-badge ${catClass}">${escapeHtml(err.category || 'GENERAL')}</span>
                </td>
                <td style="color: #334155; font-size: 13px;">
                    ${escapeHtml(err.description)}
                </td>
                <td style="color: #64748b; font-size: 12px;">
                    ${escapeHtml(err.remediationAdvice)}
                </td>
            </tr>
        `;
    }).join('');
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

